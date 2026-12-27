package ca.territoirelibre.app.points.fichiers

import ca.territoirelibre.app.points.LONGUEUR_NOTE
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.ext.DefaultHandler2
import java.io.BufferedInputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import javax.xml.parsers.ParserConfigurationException
import javax.xml.parsers.SAXParserFactory

/** Espace gardé pour les blancs autour d'un texte, retirés ensuite. */
internal const val MAXIMUM_CARACTERES = 2 * LONGUEUR_NOTE

/** Un fichier XML est lu au fil de l'eau : la limite est plus haute que pour le GeoJSON, à cause des longs tracés GPX. */
internal const val MAXIMUM_OCTETS_XML = 50_000_000

/** Éléments ou valeurs les uns dans les autres. Un fichier normal n'en a qu'une dizaine. */
internal const val PROFONDEUR_MAXIMALE = 60

/** Le fichier n'est pas un fichier GPX, KML ou GeoJSON valide. */
open class FichierInvalide(message: String) : SAXException(message)

/** Trop d'octets, d'éléments imbriqués ou de valeurs pour être lu sans épuiser la mémoire. */
class FichierTropGros : FichierInvalide("Fichier trop gros ou trop complexe")

/** Refuse le fichier dès que plus de [maximum] octets sont lus. */
internal class FluxBorne(flux: InputStream, private val maximum: Int) : FilterInputStream(flux) {
    private var lus = 0L

    private fun compter(n: Int) {
        lus += n
        if (lus > maximum) throw FichierTropGros()
    }

    override fun read(): Int = super.read().also { if (it >= 0) compter(1) }

    override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { if (it > 0) compter(it) }

    // Les octets sautés comptent aussi, et un retour en arrière fausserait le compte.
    override fun skip(n: Long): Long = super.skip(n).also { compter(it.toInt()) }

    override fun markSupported() = false
}

/** Contenu d'un fichier choisi par l'utilisateur ou reçu d'une autre application. */
sealed interface ContenuFichier {
    data class Points(val contenu: ContenuGpx) : ContenuFichier
    data class Zones(val contenu: ContenuZones) : ContenuFichier
}

/** Reconnaît le format par le contenu : Android ne donne pas toujours le nom ni le bon type du fichier. */
@Throws(FichierInvalide::class, IOException::class)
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
    analyserXml(FluxBorne(entree, MAXIMUM_OCTETS_XML), lecteur)
    return lecteur.contenu
}

private const val TAILLE_DEBUT = 4_096
private val BLANCS = setOf(' '.code, '\n'.code, '\r'.code, '\t'.code)

/** Confie le fichier XML au lecteur GPX ou KML, selon son premier élément. */
private class Aiguillage : DefaultHandler2() {
    private var gpx: LecteurGpx? = null
    private var kml: LecteurKml? = null
    private val lecteur get() = kml ?: gpx
    private var profondeur = 0

    val contenu get() = kml?.let { ContenuFichier.Zones(it.contenu) } ?: ContenuFichier.Points(gpx!!.contenu)

    override fun startDTD(name: String?, publicId: String?, systemId: String?) = throw FichierInvalide("DOCTYPE")

    override fun startElement(uri: String?, localName: String, qName: String?, attributes: Attributes) {
        if (++profondeur > PROFONDEUR_MAXIMALE) throw FichierTropGros()
        if (lecteur == null) if (localName == "kml") kml = LecteurKml() else gpx = LecteurGpx()
        lecteur?.startElement(uri, localName, qName, attributes)
    }

    override fun characters(ch: CharArray, start: Int, length: Int) {
        lecteur?.characters(ch, start, length)
    }

    override fun endElement(uri: String?, localName: String, qName: String?) {
        lecteur?.endElement(uri, localName, qName)
        profondeur--
    }
}

/** Lecture prudente d'un fichier XML venu de n'importe où. [lecteur] doit refuser toute déclaration DOCTYPE. */
private fun analyserXml(flux: InputStream, lecteur: DefaultHandler2) {
    try {
        val xml = SAXParserFactory.newInstance().apply { isNamespaceAware = true }.newSAXParser().xmlReader
        xml.contentHandler = lecteur
        xml.errorHandler = lecteur
        xml.entityResolver = lecteur
        xml.setProperty("http://xml.org/sax/properties/lexical-handler", lecteur)
        xml.parse(InputSource(flux))
    } catch (e: FichierInvalide) {
        throw e
    } catch (e: SAXException) {
        throw FichierInvalide(e.toString())
    } catch (e: ParserConfigurationException) {
        throw FichierInvalide(e.toString())
    }
}

internal fun degres(valeur: String?, maximum: Double): Double =
    valeur?.trim()?.toDoubleOrNull()?.takeIf { it >= -maximum && it <= maximum }
        ?: throw FichierInvalide("Coordonnée $valeur")

private val BLANCS_SUIVIS = Regex("\\s+")

/** Chaque suite de blancs n'est lue qu'une fois : un texte fait de milliers d'espaces ne ralentit pas la lecture. */
internal fun uneLigne(texte: String) = BLANCS_SUIVIS.replace(texte) { blancs ->
    if (blancs.value.any { it in "\r\n\t" }) " " else blancs.value
}.trim()

internal fun raccourcir(texte: String, longueur: Int): String {
    if (texte.length <= longueur) return texte
    // Ne coupe pas un émoji en deux.
    val fin = if (texte[longueur - 1].isHighSurrogate()) longueur - 1 else longueur
    return texte.substring(0, fin).trim()
}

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
