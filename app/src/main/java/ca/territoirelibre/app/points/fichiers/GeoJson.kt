package ca.territoirelibre.app.points.fichiers

import android.util.JsonReader
import android.util.JsonToken
import android.util.MalformedJsonException
import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.points.Groupe
import ca.territoirelibre.app.points.Zone
import ca.territoirelibre.app.points.argb
import java.io.EOFException
import java.io.InputStream
import java.time.Instant

/** Le contenu est gardé en mémoire avant d'être compris. */
private const val MAXIMUM_OCTETS_JSON = 20_000_000

/** Plus du double de ce que demande un fichier au maximum de sommets : 100 000 listes d'au plus trois nombres. */
private const val MAXIMUM_VALEURS_JSON = 1_000_000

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

/** Lecteur strict d'Android, absent des tests unitaires : [ValeursJson] et cette fonction sont les seules à s'en servir. */
internal fun lireGeoJson(flux: InputStream): ContenuZones {
    val lecteur = JsonReader(FluxBorne(flux, MAXIMUM_OCTETS_JSON).reader())
    val racine = try {
        ValeursJson(lecteur).lire().also {
            if (lecteur.peek() != JsonToken.END_DOCUMENT) throw FichierInvalide("Texte après le JSON")
        }
    } catch (e: MalformedJsonException) {
        throw FichierInvalide(e.toString())
    } catch (e: EOFException) {
        throw FichierInvalide(e.toString())
    }
    return zonesGeoJson(racine)
}

/** Convertit le JSON en `Map`, `List`, `String` et `Number`. La profondeur est vérifiée avant chaque descente. */
private class ValeursJson(private val json: JsonReader) {
    private var valeurs = 0

    fun lire(profondeur: Int = 0): Any? {
        if (++valeurs > MAXIMUM_VALEURS_JSON) throw FichierTropGros()
        return when (json.peek()) {
            JsonToken.BEGIN_OBJECT -> {
                if (profondeur == PROFONDEUR_MAXIMALE) throw FichierTropGros()
                val objet = LinkedHashMap<String, Any?>()
                json.beginObject()
                while (json.hasNext()) objet[json.nextName()] = lire(profondeur + 1)
                json.endObject()
                objet
            }
            JsonToken.BEGIN_ARRAY -> {
                if (profondeur == PROFONDEUR_MAXIMALE) throw FichierTropGros()
                val liste = ArrayList<Any?>()
                json.beginArray()
                while (json.hasNext()) liste += lire(profondeur + 1)
                json.endArray()
                liste
            }
            JsonToken.STRING -> json.nextString()
            JsonToken.NUMBER -> json.nextString().let { it.toLongOrNull() ?: it.toDoubleOrNull() }
            JsonToken.BOOLEAN -> json.nextBoolean()
            JsonToken.NULL -> {
                json.nextNull()
                null
            }
            else -> throw FichierInvalide("JSON")
        }
    }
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
