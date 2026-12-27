package ca.territoirelibre.app.points.fichiers

import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.points.Groupe
import ca.territoirelibre.app.points.LONGUEUR_NOTE
import ca.territoirelibre.app.points.MAXIMUM_SOMMETS
import ca.territoirelibre.app.points.Zone
import ca.territoirelibre.app.points.argb
import org.xml.sax.Attributes
import org.xml.sax.ext.DefaultHandler2
import java.time.Instant

/** Un sommet KML s'écrit en moins de 100 caractères. */
private const val MAXIMUM_CARACTERES_CONTOUR = 100 * MAXIMUM_SOMMETS

/** Présent quand la note est codée en HTML : voir [coderHtml]. */
private const val CLE_NOTE_HTML = "noteHtml"

/** Une note de longueur permise, dont chaque caractère peut en prendre cinq une fois codé. */
private const val MAXIMUM_CARACTERES_DESCRIPTION = 5 * LONGUEUR_NOTE + MAXIMUM_CARACTERES

/**
 * Plusieurs lecteurs KML affichent une description comme une page HTML. Une note qui contient des balises, par exemple
 * reçue de quelqu'un d'autre, doit y rester du texte et ne rien charger.
 */
private fun coderHtml(texte: String) = texte.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

private fun decoderHtml(texte: String) = texte.replace("&gt;", ">").replace("&lt;", "<").replace("&amp;", "&")

/** Écrit un fichier KML 2.2 : un dossier par groupe. */
fun ecrireKml(zones: List<Zone>, groupes: List<Groupe>): String = buildString {
    append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
    append("<kml xmlns=\"http://www.opengis.net/kml/2.2\">\n<Document>\n")
    val parId = groupes.associateBy { it.id }
    val parGroupe = zones.groupBy { parId[it.groupeId] }
    for (argb in zones.map { it.argb(parId[it.groupeId]) }.distinct()) {
        // KML écrit ses couleurs dans l'ordre alpha, bleu, vert, rouge.
        val couleur = hexadecimal(argb).chunked(2).reversed().joinToString("")
        append("<Style id=\"c${hexadecimal(argb)}\"><LineStyle><color>ff$couleur</color><width>2</width></LineStyle>")
        append("<PolyStyle><color>33$couleur</color></PolyStyle></Style>\n")
    }
    for ((groupe, contenu) in parGroupe) {
        if (groupe != null) append("<Folder>\n<name>${echapper(groupe.nom)}</name>\n")
        for (zone in contenu) {
            append("<Placemark>\n<name>${echapper(zone.nom)}</name>\n")
            // Une note sans balise possible reste telle quelle, pour les lecteurs qui n'interprètent pas le HTML.
            val enHtml = zone.note.any { it == '<' || it == '&' }
            val note = if (enHtml) coderHtml(zone.note) else zone.note
            if (note.isNotEmpty()) append("<description>${echapper(note)}</description>\n")
            append("<styleUrl>#c${hexadecimal(zone.argb(groupe))}</styleUrl>\n")
            // Pas de TimeStamp : Google Earth cacherait la zone hors de cette date.
            append("<ExtendedData><Data name=\"$CLE_CREATION\"><value>${Instant.ofEpochMilli(zone.creeLe)}</value></Data>")
            zone.couleur?.let { append("<Data name=\"$CLE_COULEUR\"><value>$it</value></Data>") }
            if (enHtml) append("<Data name=\"$CLE_NOTE_HTML\"><value>1</value></Data>")
            append("</ExtendedData>\n")
            val multiple = zone.forme.polygones.size > 1
            if (multiple) append("<MultiGeometry>\n")
            for (polygone in zone.forme.polygones) {
                append("<Polygon>")
                polygone.forEachIndexed { i, contour ->
                    val balise = if (i == 0) "outerBoundaryIs" else "innerBoundaryIs"
                    append("<$balise><LinearRing><coordinates>")
                    (contour + contour.first()).joinTo(this, " ") { "${decimal(it.longitude)},${decimal(it.latitude)}" }
                    append("</coordinates></LinearRing></$balise>")
                }
                append("</Polygon>\n")
            }
            if (multiple) append("</MultiGeometry>\n")
            append("</Placemark>\n")
        }
        if (groupe != null) append("</Folder>\n")
    }
    append("</Document>\n</kml>\n")
}

/**
 * Lit les surfaces d'un fichier KML, sans les points, les lignes ni les liens vers d'autres fichiers.
 * Le nom du dossier le plus proche devient celui du groupe.
 */
internal class LecteurKml : DefaultHandler2() {
    private val recolte = Recolte()
    val contenu get() = recolte.contenu

    private val chemin = ArrayList<String>()
    private val dossiers = ArrayList<String?>()
    private val texte = StringBuilder()

    private var nom: String? = null
    private var note: String? = null
    private var noteHtml = false
    private var creeLe: String? = null
    private var couleur: String? = null
    private var donnee: String? = null
    private val polygones = mutableListOf<List<List<Endroit>>>()
    private var exterieur: List<Endroit>? = null
    private val trous = mutableListOf<List<Endroit>>()
    private var sommets = 0

    override fun startElement(uri: String?, localName: String, qName: String?, attributes: Attributes) {
        if (chemin.isEmpty() && localName != "kml") throw FichierInvalide("Racine $localName")
        chemin += localName
        texte.clear()
        when (localName) {
            "Folder" -> dossiers += null
            "Placemark" -> {
                nom = null
                note = null
                noteHtml = false
                creeLe = null
                couleur = null
                polygones.clear()
            }
            "Polygon" -> {
                exterieur = null
                trous.clear()
            }
            "Data" -> donnee = attributes.getValue("name")
        }
    }

    private fun parent(rang: Int = 1) = chemin.getOrNull(chemin.lastIndex - rang)

    override fun characters(ch: CharArray, start: Int, length: Int) {
        val maximum = when (chemin.last()) {
            "name", "value" -> MAXIMUM_CARACTERES
            "description" -> MAXIMUM_CARACTERES_DESCRIPTION
            "coordinates" -> if (parent(3) == "Polygon") MAXIMUM_CARACTERES_CONTOUR else return
            else -> return
        }
        if (texte.length + length > maximum && maximum == MAXIMUM_CARACTERES_CONTOUR) throw ZonesTropGrosses()
        texte.appendRange(ch, start, start + minOf(length, maximum - texte.length))
    }

    override fun endElement(uri: String?, localName: String, qName: String?) {
        val lu = texte.toString().trim()
        when (localName) {
            "name" -> if (parent() == "Placemark") nom = lu else if (parent() == "Folder") {
                dossiers[dossiers.lastIndex] = lu.ifEmpty { null }
            }
            "description" -> if (parent() == "Placemark") note = lu
            "value" -> if (parent() == "Data") {
                when (donnee) {
                    CLE_CREATION -> creeLe = lu
                    CLE_COULEUR -> couleur = lu
                    CLE_NOTE_HTML -> noteHtml = lu == "1"
                }
            }
            "coordinates" -> if (parent(3) == "Polygon") {
                val contour = contour(lu)
                if (parent(2) == "outerBoundaryIs") exterieur = contour else trous += contour
            }
            "Polygon" -> if ("Placemark" in chemin) exterieur?.let { polygones += listOf(it) + trous }
            "Placemark" -> {
                val texteNote = if (noteHtml) note?.let(::decoderHtml) else note
                recolte.ajouter(nom, texteNote, polygones.toList(), creeLe, dossiers.lastOrNull { it != null }, couleur)
            }
            "Folder" -> dossiers.removeAt(dossiers.lastIndex)
        }
        texte.clear()
        chemin.removeAt(chemin.lastIndex)
    }

    /**
     * Sommets « longitude,latitude[,altitude] » séparés par des blancs. Ils sont comptés avant d'être gardés, et un
     * contour vide compte aussi : un seul repère peut en contenir assez pour remplir la mémoire.
     */
    private fun contour(texte: String): List<Endroit> {
        compter()
        return texte.splitToSequence(' ', '\n', '\r', '\t').filter { it.isNotEmpty() }.map {
            compter()
            val valeurs = it.split(',', limit = 4)
            Endroit(degres(valeurs.getOrNull(1), 90.0), degres(valeurs[0], 180.0))
        }.toList()
    }

    private fun compter() {
        if (++sommets > MAXIMUM_SOMMETS_LUS) throw ZonesTropGrosses()
    }
}

