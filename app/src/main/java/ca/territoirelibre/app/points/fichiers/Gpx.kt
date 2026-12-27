package ca.territoirelibre.app.points.fichiers

import ca.territoirelibre.app.points.Groupe
import ca.territoirelibre.app.points.IconePoint
import ca.territoirelibre.app.points.LONGUEUR_NOM
import ca.territoirelibre.app.points.LONGUEUR_NOM_GROUPE
import ca.territoirelibre.app.points.LONGUEUR_NOTE
import ca.territoirelibre.app.points.PointInteret
import ca.territoirelibre.app.points.cleGroupe
import ca.territoirelibre.app.points.coordonnees
import org.xml.sax.Attributes
import org.xml.sax.ext.DefaultHandler2
import java.io.IOException
import java.io.InputStream
import java.time.Instant

/** Au-delà, le fichier est refusé : la carte et la liste deviendraient inutilisables. */
const val MAXIMUM_POINTS_GPX = 10_000

/** Point lu dans un fichier GPX. [creeLe] et [groupe] sont nuls si le fichier ne les donne pas. */
data class PointGpx(
    val nom: String,
    val note: String,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double?,
    val creeLe: Long?,
    val groupe: String?,
    /** Nom d'une [IconePoint]. Nul pour un symbole d'une autre application. */
    val icone: String? = null,
)

/** [raccourcis] : vrai si un texte dépassait la longueur permise. */
data class ContenuGpx(val points: List<PointGpx>, val raccourcis: Boolean)

class GpxTropGros : FichierInvalide("Plus de $MAXIMUM_POINTS_GPX points")

/** Écrit un fichier GPX 1.1. [groupes] sert à trouver le nom du groupe de chaque point. */
fun ecrireGpx(points: List<PointInteret>, groupes: List<Groupe>): String = buildString {
    val noms = groupes.associate { it.id to it.nom }
    append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
    append("<gpx version=\"1.1\" creator=\"Territoire Libre\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n")
    for (point in points) {
        append("  <wpt lat=\"${decimal(point.latitude)}\" lon=\"${decimal(point.longitude)}\">\n")
        // Le format impose cet ordre.
        point.altitude?.let { append("    <ele>${decimal(it)}</ele>\n") }
        append("    <time>${Instant.ofEpochMilli(point.creeLe)}</time>\n")
        append("    <name>${echapper(point.nom)}</name>\n")
        if (point.note.isNotEmpty()) append("    <desc>${echapper(point.note)}</desc>\n")
        point.icone?.let { append("    <sym>${echapper(it)}</sym>\n") }
        noms[point.groupeId]?.let { append("    <type>${echapper(it)}</type>\n") }
        append("  </wpt>\n")
    }
    append("</gpx>\n")
}

/**
 * Lit les points d'intérêt (`wpt`) d'un fichier GPX 1.0 ou 1.1, sans les tracés ni les itinéraires.
 * Le fichier peut venir de n'importe où : toute déclaration DOCTYPE est refusée, donc aucune entité
 * externe ou récursive n'est lue.
 *
 * SAX plutôt que `XmlPullParser` : il existe aussi sur le Mac, où les tests unitaires s'exécutent.
 */
@Throws(FichierInvalide::class, IOException::class)
fun lireGpx(flux: InputStream): ContenuGpx {
    val lecteur = LecteurGpx()
    analyserXml(flux, lecteur)
    return lecteur.contenu
}

internal class LecteurGpx : DefaultHandler2() {
    private val points = mutableListOf<PointGpx>()
    private var raccourcis = false
    val contenu get() = ContenuGpx(points, raccourcis)

    private var niveau = 0
    private var latitude = 0.0
    private var longitude = 0.0
    private var dansPoint = false
    private val textes = mutableMapOf<String, String>()
    private val texte = StringBuilder()

    override fun startDTD(name: String?, publicId: String?, systemId: String?) = throw FichierInvalide("DOCTYPE")

    override fun startElement(uri: String?, localName: String, qName: String?, attributes: Attributes) {
        niveau++
        when (niveau) {
            1 -> if (localName != "gpx") throw FichierInvalide("Racine $localName")
            2 -> if (localName == "wpt") {
                if (points.size == MAXIMUM_POINTS_GPX) throw GpxTropGros()
                latitude = degres(attributes.getValue("lat"), 90.0)
                longitude = degres(attributes.getValue("lon"), 180.0)
                textes.clear()
                dansPoint = true
            }
            3 -> texte.clear()
        }
    }

    // Les éléments plus profonds, comme le nom d'un lien, ne décrivent pas le point.
    override fun characters(ch: CharArray, start: Int, length: Int) {
        if (!dansPoint || niveau != 3) return
        val gardes = minOf(length, MAXIMUM_CARACTERES - texte.length)
        texte.appendRange(ch, start, start + gardes)
        if (gardes < length) raccourcis = true
    }

    override fun endElement(uri: String?, localName: String, qName: String?) {
        if (dansPoint && niveau == 3) textes.putIfAbsent(localName, texte.toString().trim())
        if (dansPoint && niveau == 2) {
            points += point()
            dansPoint = false
        }
        niveau--
    }

    private fun point() = PointGpx(
        // Un nom tiré de l'endroit reste le même si le fichier est importé de nouveau.
        nom = couper(uneLigne(textes["name"].orEmpty()), LONGUEUR_NOM)
            .ifEmpty { coordonnees(latitude, longitude) },
        note = couper(textes["desc"].orEmpty().ifEmpty { textes["cmt"].orEmpty() }, LONGUEUR_NOTE),
        latitude = latitude,
        longitude = longitude,
        altitude = textes["ele"]?.toDoubleOrNull()?.takeIf { it.isFinite() },
        creeLe = textes["time"]?.let(::moment),
        groupe = couper(uneLigne(textes["type"].orEmpty()), LONGUEUR_NOM_GROUPE).ifEmpty { null },
        icone = IconePoint.deNom(textes["sym"])?.name,
    )

    private fun couper(texte: String, longueur: Int): String {
        if (texte.length > longueur) raccourcis = true
        return raccourcir(texte, longueur)
    }
}

/** Tout sauf la date de création et l'icône, que certaines applications retirent ou modifient. */
private data class Cle(
    val nom: String,
    val note: String,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double?,
    val groupe: String?,
)

/** Points de [lus] qui ne sont ni déjà enregistrés, ni répétés dans le fichier. */
fun sansDoublons(lus: List<PointGpx>, groupes: List<Groupe>, points: List<PointInteret>): List<PointGpx> {
    val noms = groupes.associate { it.id to cleGroupe(it.nom) }
    val connus = points.mapTo(HashSet()) {
        Cle(it.nom, it.note, it.latitude, it.longitude, it.altitude, noms[it.groupeId])
    }
    return lus.filter {
        connus.add(Cle(it.nom, it.note, it.latitude, it.longitude, it.altitude, it.groupe?.let(::cleGroupe)))
    }
}
