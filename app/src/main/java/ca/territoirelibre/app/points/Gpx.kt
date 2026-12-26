package ca.territoirelibre.app.points

import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.ext.DefaultHandler2
import java.io.IOException
import java.io.InputStream
import java.math.BigDecimal
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import javax.xml.parsers.ParserConfigurationException
import javax.xml.parsers.SAXParserFactory

/** Au-delà, le fichier est refusé : la carte et la liste deviendraient inutilisables. */
const val MAXIMUM_POINTS_GPX = 10_000

/** Espace gardé pour les blancs autour d'un texte, retirés ensuite. */
internal const val MAXIMUM_CARACTERES = 2 * LONGUEUR_NOTE

/** Point lu dans un fichier GPX. [creeLe] et [groupe] sont nuls si le fichier ne les donne pas. */
data class PointGpx(
    val nom: String,
    val note: String,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double?,
    val creeLe: Long?,
    val groupe: String?,
)

/** [raccourcis] : vrai si un texte dépassait la longueur permise. */
data class ContenuGpx(val points: List<PointGpx>, val raccourcis: Boolean)

/** Le fichier n'est pas un fichier GPX, KML ou GeoJSON valide. */
open class GpxInvalide(message: String) : SAXException(message)

class GpxTropGros : GpxInvalide("Plus de $MAXIMUM_POINTS_GPX points")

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
        noms[point.groupeId]?.let { append("    <type>${echapper(it)}</type>\n") }
        append("  </wpt>\n")
    }
    append("</gpx>\n")
}

/** Sans exposant, que le format interdit, ni perte de précision. */
internal fun decimal(valeur: Double) = BigDecimal(valeur.toString()).toPlainString()

/** Retire aussi les caractères qu'un fichier XML ne peut pas contenir. */
internal fun echapper(texte: String) = buildString {
    var i = 0
    while (i < texte.length) {
        val code = texte.codePointAt(i)
        i += Character.charCount(code)
        when {
            code == '&'.code -> append("&amp;")
            code == '<'.code -> append("&lt;")
            code == '>'.code -> append("&gt;")
            // Un retour de chariot non codé deviendrait un saut de ligne à la lecture.
            code == '\r'.code -> append("&#13;")
            code == '\t'.code || code == '\n'.code || code in 0x20..0xD7FF || code in 0xE000..0xFFFD ||
                code > 0xFFFF -> appendCodePoint(code)
        }
    }
}

/**
 * Lit les points d'intérêt (`wpt`) d'un fichier GPX 1.0 ou 1.1, sans les tracés ni les itinéraires.
 * Le fichier peut venir de n'importe où : toute déclaration DOCTYPE est refusée, donc aucune entité
 * externe ou récursive n'est lue.
 *
 * SAX plutôt que `XmlPullParser` : il existe aussi sur le Mac, où les tests unitaires s'exécutent.
 */
@Throws(GpxInvalide::class, IOException::class)
fun lireGpx(flux: InputStream): ContenuGpx {
    val lecteur = LecteurGpx()
    analyserXml(flux, lecteur)
    return lecteur.contenu
}

/** Lecture prudente d'un fichier XML venu de n'importe où. [lecteur] doit refuser toute déclaration DOCTYPE. */
internal fun analyserXml(flux: InputStream, lecteur: DefaultHandler2) {
    try {
        val xml = SAXParserFactory.newInstance().apply { isNamespaceAware = true }.newSAXParser().xmlReader
        xml.contentHandler = lecteur
        xml.errorHandler = lecteur
        xml.entityResolver = lecteur
        xml.setProperty("http://xml.org/sax/properties/lexical-handler", lecteur)
        xml.parse(InputSource(flux))
    } catch (e: GpxInvalide) {
        throw e
    } catch (e: SAXException) {
        throw GpxInvalide(e.toString())
    } catch (e: ParserConfigurationException) {
        throw GpxInvalide(e.toString())
    }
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

    override fun startDTD(name: String?, publicId: String?, systemId: String?) = throw GpxInvalide("DOCTYPE")

    override fun startElement(uri: String?, localName: String, qName: String?, attributes: Attributes) {
        niveau++
        when (niveau) {
            1 -> if (localName != "gpx") throw GpxInvalide("Racine $localName")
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
    )

    private fun couper(texte: String, longueur: Int): String {
        if (texte.length > longueur) raccourcis = true
        return raccourcir(texte, longueur)
    }
}

internal fun raccourcir(texte: String, longueur: Int): String {
    if (texte.length <= longueur) return texte
    // Ne coupe pas un émoji en deux.
    val fin = if (texte[longueur - 1].isHighSurrogate()) longueur - 1 else longueur
    return texte.substring(0, fin).trim()
}

internal fun degres(valeur: String?, maximum: Double): Double =
    valeur?.trim()?.toDoubleOrNull()?.takeIf { it >= -maximum && it <= maximum }
        ?: throw GpxInvalide("Coordonnée $valeur")

internal fun uneLigne(texte: String) = texte.replace(Regex("\\s*[\\r\\n\\t]\\s*"), " ").trim()

/** Sans fuseau, l'heure est en temps universel, comme le veut le format. Nul si la date est illisible. */
internal fun moment(texte: String): Long? = try {
    val instant = try {
        OffsetDateTime.parse(texte).toInstant()
    } catch (_: DateTimeParseException) {
        LocalDateTime.parse(texte).toInstant(ZoneOffset.UTC)
    }
    instant.toEpochMilli()
} catch (_: DateTimeException) {
    null
} catch (_: ArithmeticException) {
    null
}

/** Deux noms de groupe qui ne diffèrent que par la casse désignent le même groupe. */
fun cleGroupe(nom: String): String = nom.trim().map { it.uppercaseChar().lowercaseChar() }.joinToString("")

/** Tout sauf la date de création, que certaines applications retirent ou arrondissent. */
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

/** Nom proposé pour un fichier, sans les caractères refusés par les systèmes de fichiers. */
fun nomFichier(sujet: String, extension: String): String {
    val propre = sujet.map { if (it.isISOControl() || it in "\\/:*?\"<>|") ' ' else it }.joinToString("")
        .replace(Regex(" {2,}"), " ").trim()
    return "Territoire Libre - $propre.$extension"
}
