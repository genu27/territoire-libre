package ca.territoirelibre.app.points

import ca.territoirelibre.app.geo.Endroit
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import org.xml.sax.Attributes
import org.xml.sax.ext.DefaultHandler2
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.time.Instant

/** Au-delà, le fichier est refusé : la carte et la liste deviendraient inutilisables. */
const val MAXIMUM_ZONES = 1_000

/** Pour l'ensemble du fichier. */
private const val MAXIMUM_SOMMETS_FICHIER = 100_000

/** Un fichier GeoJSON est lu en entier avant d'être compris. */
private const val MAXIMUM_OCTETS_JSON = 20_000_000

/** La lecture d'un fichier JSON trop imbriqué arrêterait l'application. */
private const val PROFONDEUR_JSON = 60

/** Un sommet KML s'écrit en moins de 100 caractères. */
private const val MAXIMUM_CARACTERES_CONTOUR = 100 * MAXIMUM_SOMMETS

/** Zone lue dans un fichier. [creeLe] et [groupe] sont nuls si le fichier ne les donne pas. */
data class ZoneLue(
    val nom: String,
    val note: String,
    val forme: Forme,
    val creeLe: Long?,
    val groupe: String?,
    /** Code de [CouleurPoint], seulement dans un fichier de l'application. */
    val couleur: Int?,
)

/** [ignores] : objets sans surface, comme les points et les lignes. [raccourcis] : comme dans [ContenuGpx]. */
data class ContenuZones(val zones: List<ZoneLue>, val ignores: Int, val raccourcis: Boolean)

class ZonesTropGrosses : GpxInvalide("Trop de zones ou de sommets")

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
            if (zone.note.isNotEmpty()) append("<description>${echapper(zone.note)}</description>\n")
            append("<styleUrl>#c${hexadecimal(zone.argb(groupe))}</styleUrl>\n")
            // Pas de TimeStamp : Google Earth cacherait la zone hors de cette date.
            append("<ExtendedData><Data name=\"$CLE_CREATION\"><value>${Instant.ofEpochMilli(zone.creeLe)}</value></Data>")
            zone.couleur?.let { append("<Data name=\"$CLE_COULEUR\"><value>$it</value></Data>") }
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

private fun hexadecimal(argb: Int) = "%06x".format(argb and 0xFFFFFF)

private const val CLE_CREATION = "creeLe"
private const val CLE_COULEUR = "couleur"

/** Écrit un fichier GeoJSON (RFC 7946). Les couleurs suivent la convention « simplestyle ». */
fun ecrireGeoJson(zones: List<Zone>, groupes: List<Groupe>): String = buildString {
    val parId = groupes.associateBy { it.id }
    append("{\"type\":\"FeatureCollection\",\"features\":[")
    zones.forEachIndexed { i, zone ->
        val groupe = parId[zone.groupeId]
        val couleur = "#" + hexadecimal(zone.argb(groupe))
        append(if (i == 0) "\n" else ",\n")
        append("{\"type\":\"Feature\",\"properties\":{\"name\":${json(zone.nom)}")
        if (zone.note.isNotEmpty()) append(",\"description\":${json(zone.note)}")
        if (groupe != null) append(",\"groupe\":${json(groupe.nom)}")
        append(",\"$CLE_CREATION\":\"${Instant.ofEpochMilli(zone.creeLe)}\"")
        zone.couleur?.let { append(",\"$CLE_COULEUR\":$it") }
        append(",\"stroke\":\"$couleur\",\"fill\":\"$couleur\",\"fill-opacity\":0.2},\"geometry\":")
        val polygones = zone.forme.polygones.map { polygone ->
            polygone.mapIndexed { rang, contour ->
                // Le format veut le contour dans le sens inverse des aiguilles d'une montre, et les trous dans l'autre.
                val oriente = if (sensInverse(contour) == (rang == 0)) contour else contour.reversed()
                (oriente + oriente.first())
                    .joinToString(",", "[", "]") { "[${decimal(it.longitude)},${decimal(it.latitude)}]" }
            }.joinToString(",", "[", "]")
        }
        if (polygones.size == 1) {
            append("{\"type\":\"Polygon\",\"coordinates\":${polygones.single()}}}")
        } else {
            append("{\"type\":\"MultiPolygon\",\"coordinates\":${polygones.joinToString(",", "[", "]")}}}")
        }
    }
    append("\n]}\n")
}

private fun sensInverse(contour: List<Endroit>): Boolean = contour.indices.sumOf { i ->
    val a = contour[i]
    val b = contour[(i + 1) % contour.size]
    (b.longitude - a.longitude) * (b.latitude + a.latitude)
} < 0

private fun json(texte: String) = buildString {
    append('"')
    for (c in texte) {
        when {
            c == '"' || c == '\\' -> append('\\').append(c)
            c < ' ' -> append("\\u%04x".format(c.code))
            else -> append(c)
        }
    }
    append('"')
}

/** Contenu d'un fichier choisi par l'utilisateur ou reçu d'une autre application. */
sealed interface ContenuFichier {
    data class Points(val contenu: ContenuGpx) : ContenuFichier
    data class Zones(val contenu: ContenuZones) : ContenuFichier
}

/** Reconnaît le format par le contenu : Android ne donne pas toujours le nom ni le bon type du fichier. */
@Throws(GpxInvalide::class, IOException::class)
fun lireFichier(flux: InputStream): ContenuFichier {
    val entree = BufferedInputStream(flux)
    entree.mark(8)
    val debut = ByteArray(3)
    var lus = 0
    while (lus < debut.size) {
        val n = entree.read(debut, lus, debut.size - lus)
        if (n < 0) break
        lus += n
    }
    val marque = debut.map { it.toInt() and 0xFF } == listOf(0xEF, 0xBB, 0xBF)
    entree.reset()
    if (marque) entree.skip(3)
    entree.mark(TAILLE_DEBUT)
    var premier = entree.read()
    var blancs = 1
    while (premier in BLANCS && blancs < TAILLE_DEBUT) {
        premier = entree.read()
        blancs++
    }
    entree.reset()
    if (premier == '{'.code) return ContenuFichier.Zones(lireGeoJson(entree))
    val lecteur = Aiguillage()
    analyserXml(entree, lecteur)
    return lecteur.contenu
}

private const val TAILLE_DEBUT = 4_096
private val BLANCS = setOf(' '.code, '\n'.code, '\r'.code, '\t'.code)

/** Confie le fichier XML au lecteur GPX ou KML, selon son premier élément. */
private class Aiguillage : DefaultHandler2() {
    private var gpx: LecteurGpx? = null
    private var kml: LecteurKml? = null
    private val lecteur get() = kml ?: gpx

    val contenu get() = kml?.let { ContenuFichier.Zones(it.contenu) } ?: ContenuFichier.Points(gpx!!.contenu)

    override fun startDTD(name: String?, publicId: String?, systemId: String?) = throw GpxInvalide("DOCTYPE")

    override fun startElement(uri: String?, localName: String, qName: String?, attributes: Attributes) {
        if (lecteur == null) if (localName == "kml") kml = LecteurKml() else gpx = LecteurGpx()
        lecteur?.startElement(uri, localName, qName, attributes)
    }

    override fun characters(ch: CharArray, start: Int, length: Int) {
        lecteur?.characters(ch, start, length)
    }

    override fun endElement(uri: String?, localName: String, qName: String?) {
        lecteur?.endElement(uri, localName, qName)
    }
}

/** Rassemble les zones d'un fichier en faisant respecter les limites. */
private class Recolte {
    private val zones = mutableListOf<ZoneLue>()
    private var ignores = 0
    private var raccourcis = false
    private var sommets = 0

    val contenu get() = ContenuZones(zones, ignores, raccourcis)

    /** Un objet sans aucune surface utilisable est compté, mais laissé de côté. */
    fun ajouter(
        nom: String?,
        note: String?,
        polygones: List<List<List<Endroit>>>,
        creeLe: String?,
        groupe: String?,
        couleur: String?,
    ) {
        val propres = polygones.mapNotNull { polygone ->
            val contour = polygone.firstOrNull()?.let(::contourPropre) ?: return@mapNotNull null
            listOf(contour) + polygone.drop(1).mapNotNull(::contourPropre)
        }
        if (propres.isEmpty()) {
            ignores++
            return
        }
        val forme = Forme(propres)
        sommets += forme.sommets
        if (zones.size == MAXIMUM_ZONES || forme.sommets > MAXIMUM_SOMMETS || sommets > MAXIMUM_SOMMETS_FICHIER) {
            throw ZonesTropGrosses()
        }
        val premier = propres.first().first().first()
        zones += ZoneLue(
            // Comme pour un point, un nom tiré de l'endroit reste le même à la prochaine importation.
            nom = couper(uneLigne(nom.orEmpty()), LONGUEUR_NOM).ifEmpty { coordonnees(premier.latitude, premier.longitude) },
            note = couper(note.orEmpty().trim(), LONGUEUR_NOTE),
            forme = forme,
            creeLe = creeLe?.let(::moment),
            groupe = couper(uneLigne(groupe.orEmpty()), LONGUEUR_NOM_GROUPE).ifEmpty { null },
            couleur = CouleurPoint.entries.find { "${it.code}" == couleur }?.code,
        )
    }

    private fun couper(texte: String, longueur: Int): String {
        if (texte.length > longueur) raccourcis = true
        return raccourcir(texte, longueur)
    }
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
    private var creeLe: String? = null
    private var couleur: String? = null
    private var donnee: String? = null
    private val polygones = mutableListOf<List<List<Endroit>>>()
    private var exterieur: List<Endroit>? = null
    private val trous = mutableListOf<List<Endroit>>()

    override fun startElement(uri: String?, localName: String, qName: String?, attributes: Attributes) {
        if (chemin.isEmpty() && localName != "kml") throw GpxInvalide("Racine $localName")
        chemin += localName
        texte.clear()
        when (localName) {
            "Folder" -> dossiers += null
            "Placemark" -> {
                nom = null
                note = null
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
            "name", "description", "value" -> MAXIMUM_CARACTERES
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
                if (donnee == CLE_CREATION) creeLe = lu else if (donnee == CLE_COULEUR) couleur = lu
            }
            "coordinates" -> if (parent(3) == "Polygon") {
                if (parent(2) == "outerBoundaryIs") exterieur = sommetsKml(lu) else trous += sommetsKml(lu)
            }
            "Polygon" -> if ("Placemark" in chemin) exterieur?.let { polygones += listOf(it) + trous }
            "Placemark" ->
                recolte.ajouter(nom, note, polygones.toList(), creeLe, dossiers.lastOrNull { it != null }, couleur)
            "Folder" -> dossiers.removeAt(dossiers.lastIndex)
        }
        texte.clear()
        chemin.removeAt(chemin.lastIndex)
    }
}

/** Sommets « longitude,latitude[,altitude] » séparés par des blancs. */
private fun sommetsKml(texte: String): List<Endroit> = texte.split(Regex("\\s+")).filter { it.isNotEmpty() }.map {
    val valeurs = it.split(',')
    Endroit(degres(valeurs.getOrNull(1), 90.0), degres(valeurs[0], 180.0))
}

/** `org.json` n'existe pas dans les tests unitaires : seule cette fonction, très courte, s'en sert. */
private fun lireGeoJson(flux: InputStream): ContenuZones {
    val octets = lireAuPlus(flux, MAXIMUM_OCTETS_JSON) ?: throw ZonesTropGrosses()
    val texte = String(octets)
    if (tropImbrique(texte)) throw GpxInvalide("JSON trop imbriqué")
    val objet = try {
        JSONTokener(texte).nextValue() as? JSONObject
    } catch (e: JSONException) {
        throw GpxInvalide(e.toString())
    }
    return zonesGeoJson(objet?.let(::enKotlin))
}

private fun lireAuPlus(flux: InputStream, maximum: Int): ByteArray? {
    val sortie = ByteArrayOutputStream()
    val tampon = ByteArray(64 * 1024)
    while (true) {
        val n = flux.read(tampon)
        if (n < 0) return sortie.toByteArray()
        if (sortie.size() + n > maximum) return null
        sortie.write(tampon, 0, n)
    }
}

private fun enKotlin(valeur: Any?): Any? = when (valeur) {
    is JSONObject -> valeur.keys().asSequence().associateWith { enKotlin(valeur.opt(it)) }
    is JSONArray -> List(valeur.length()) { enKotlin(valeur.opt(it)) }
    JSONObject.NULL -> null
    else -> valeur
}

internal fun tropImbrique(json: String): Boolean {
    var niveau = 0
    var dansTexte = false
    var i = 0
    while (i < json.length) {
        val c = json[i]
        when {
            dansTexte && c == '\\' -> i++
            c == '"' -> dansTexte = !dansTexte
            dansTexte -> Unit
            c == '{' || c == '[' -> if (++niveau > PROFONDEUR_JSON) return true
            c == '}' || c == ']' -> niveau--
        }
        i++
    }
    return false
}

/** [racine] : contenu du fichier en `Map`, `List`, `String` et `Number`. */
internal fun zonesGeoJson(racine: Any?): ContenuZones {
    val recolte = Recolte()
    fun objet(valeur: Any?) {
        val objet = valeur as? Map<*, *> ?: throw GpxInvalide("Objet attendu")
        val proprietes = (objet["properties"] as? Map<*, *>).orEmpty()
        fun texte(vararg cles: String) = cles.firstNotNullOfOrNull { cle ->
            proprietes.entries.firstOrNull { (it.key as? String).equals(cle, ignoreCase = true) }
                ?.value?.takeIf { it is String || it is Number }?.toString()?.trim()?.ifEmpty { null }
        }
        recolte.ajouter(
            nom = texte("name", "nom", "title", "titre"),
            note = texte("description", "note", "desc"),
            polygones = polygonesGeoJson(objet["geometry"]),
            creeLe = texte(CLE_CREATION),
            groupe = texte("groupe", "group"),
            couleur = texte(CLE_COULEUR),
        )
    }
    val contenu = racine as? Map<*, *> ?: throw GpxInvalide("GeoJSON")
    when (contenu["type"]) {
        "FeatureCollection" -> (contenu["features"] as? List<*> ?: throw GpxInvalide("features")).forEach(::objet)
        "Feature" -> objet(contenu)
        in GEOMETRIES -> objet(mapOf("geometry" to contenu))
        else -> throw GpxInvalide("Type ${contenu["type"]}")
    }
    return recolte.contenu
}

private val GEOMETRIES = setOf(
    "Point", "MultiPoint", "LineString", "MultiLineString", "Polygon", "MultiPolygon", "GeometryCollection",
)

private fun polygonesGeoJson(geometrie: Any?): List<List<List<Endroit>>> {
    val objet = geometrie as? Map<*, *> ?: return emptyList()
    fun polygone(valeur: Any?) = liste(valeur).map { contour ->
        liste(contour).map { sommet ->
            val (longitude, latitude) = liste(sommet).also { if (it.size < 2) throw GpxInvalide("Sommet") }
            Endroit(degresJson(latitude, 90.0), degresJson(longitude, 180.0))
        }
    }
    return when (objet["type"]) {
        "Polygon" -> listOf(polygone(objet["coordinates"]))
        "MultiPolygon" -> liste(objet["coordinates"]).map(::polygone)
        "GeometryCollection" -> liste(objet["geometries"]).flatMap(::polygonesGeoJson)
        else -> emptyList()
    }
}

private fun liste(valeur: Any?) = valeur as? List<*> ?: throw GpxInvalide("Liste attendue")

/** Un fichier dans une autre projection, en mètres, est refusé ici plutôt que mal placé. */
private fun degresJson(valeur: Any?, maximum: Double): Double =
    (valeur as? Number)?.toDouble()?.takeIf { it >= -maximum && it <= maximum }
        ?: throw GpxInvalide("Coordonnée $valeur")

/** Comme [sansDoublons] : la date de création ne compte pas. */
fun zonesSansDoublons(lues: List<ZoneLue>, groupes: List<Groupe>, zones: List<Zone>): List<ZoneLue> {
    data class Cle(val nom: String, val note: String, val sommets: Set<Set<Set<Endroit>>>, val groupe: String?)

    // Un contour peut revenir dans l'autre sens : le GeoJSON impose le sien.
    fun sommets(forme: Forme) = forme.polygones.mapTo(HashSet<Set<Set<Endroit>>>()) { polygone ->
        polygone.mapTo(HashSet<Set<Endroit>>()) { it.toHashSet() }
    }
    val noms = groupes.associate { it.id to cleGroupe(it.nom) }
    val connues = zones.mapTo(HashSet()) { Cle(it.nom, it.note, sommets(it.forme), noms[it.groupeId]) }
    return lues.filter { connues.add(Cle(it.nom, it.note, sommets(it.forme), it.groupe?.let(::cleGroupe))) }
}
