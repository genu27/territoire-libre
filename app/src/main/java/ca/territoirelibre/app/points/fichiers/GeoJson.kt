package ca.territoirelibre.app.points.fichiers

import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.points.Groupe
import ca.territoirelibre.app.points.Zone
import ca.territoirelibre.app.points.argb
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.Instant

/** Un fichier GeoJSON est lu en entier avant d'être compris. */
private const val MAXIMUM_OCTETS_JSON = 20_000_000

/** La lecture d'un fichier JSON trop imbriqué arrêterait l'application. */
private const val PROFONDEUR_JSON = 60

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

/** `org.json` n'existe pas dans les tests unitaires : seule cette fonction, très courte, s'en sert. */
internal fun lireGeoJson(flux: InputStream): ContenuZones {
    val octets = lireAuPlus(flux, MAXIMUM_OCTETS_JSON) ?: throw ZonesTropGrosses()
    val texte = String(octets)
    if (tropImbrique(texte)) throw FichierInvalide("JSON trop imbriqué")
    val objet = try {
        JSONTokener(texte).nextValue() as? JSONObject
    } catch (e: JSONException) {
        throw FichierInvalide(e.toString())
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
        val objet = valeur as? Map<*, *> ?: throw FichierInvalide("Objet attendu")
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
    val contenu = racine as? Map<*, *> ?: throw FichierInvalide("GeoJSON")
    when (contenu["type"]) {
        "FeatureCollection" -> (contenu["features"] as? List<*> ?: throw FichierInvalide("features")).forEach(::objet)
        "Feature" -> objet(contenu)
        in GEOMETRIES -> objet(mapOf("geometry" to contenu))
        else -> throw FichierInvalide("Type ${contenu["type"]}")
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
            val (longitude, latitude) = liste(sommet).also { if (it.size < 2) throw FichierInvalide("Sommet") }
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

private fun liste(valeur: Any?) = valeur as? List<*> ?: throw FichierInvalide("Liste attendue")

/** Un fichier dans une autre projection, en mètres, est refusé ici plutôt que mal placé. */
private fun degresJson(valeur: Any?, maximum: Double): Double =
    (valeur as? Number)?.toDouble()?.takeIf { it >= -maximum && it <= maximum }
        ?: throw FichierInvalide("Coordonnée $valeur")
