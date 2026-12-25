package ca.territoirelibre.app.conditions

import android.content.res.AssetManager
import ca.territoirelibre.app.donnees.Apercu
import ca.territoirelibre.app.statut.CoucheTuile
import ca.territoirelibre.app.statut.lireTuile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.floor
import kotlin.math.tan

private const val ZOOM_EAUX = 4

/** Coordonnées de Mercator : 0 à 1 d'ouest en est, et du nord au sud. */
internal data class Endroit(val x: Double, val y: Double)

internal fun projeter(latitude: Double, longitude: Double) =
    Endroit((longitude + 180) / 360, (1 - asinh(tan(latitude * PI / 180)) / PI) / 2)

/** Polygones dont les anneaux `x0, y0, x1, y1…` sont relatifs au coin nord-ouest du cadre. */
internal typealias Polygones = List<List<FloatArray>>

/**
 * Forme du Québec, sans aucun renseignement sur les terres.
 * [regions] comprend les eaux du fleuve et du golfe; [eaux], dessinée par-dessus, fait ressortir la côte.
 */
internal class Silhouette(
    private val gauche: Double,
    private val haut: Double,
    val largeur: Double,
    val hauteur: Double,
    val regions: Polygones,
    val eaux: Polygones,
) {
    /** Place dans le cadre, ou nul si l'endroit est en dehors. */
    fun situer(latitude: Double, longitude: Double): Endroit? {
        val (x, y) = projeter(latitude, longitude)
        return Endroit(x - gauche, y - haut).takeIf { it.x in 0.0..largeur && it.y in 0.0..hauteur }
    }
}

internal suspend fun lireSilhouette(fichiers: AssetManager): Silhouette = withContext(Dispatchers.Default) {
    val contours = withContext(Dispatchers.IO) { fichiers.open("regions.mvt").use { it.readBytes() } }
    val apercu = Apercu.carteDeBase(fichiers)
    construireSilhouette(contours) { x, y -> apercu.lire(ZOOM_EAUX, x, y) }
}

internal suspend fun construireSilhouette(contours: ByteArray, lireEaux: suspend (Int, Int) -> ByteArray?): Silhouette {
    // Une seule tuile pour le monde entier.
    val regions = lireTuile(contours, setOf("regions")).getValue("regions")
    val etendue = regions.etendue.toDouble()
    val gauche = regions.objets.minOf { it.gauche } / etendue
    val haut = regions.objets.minOf { it.haut } / etendue
    val droite = regions.objets.maxOf { it.droite } / etendue
    val bas = regions.objets.maxOf { it.bas } / etendue

    fun CoucheTuile.polygones(tuileX: Int, tuileY: Int, tuiles: Int): Polygones = objets.map { objet ->
        objet.parties.map { anneau ->
            FloatArray(anneau.size) { i ->
                val (tuile, origine) = if (i % 2 == 0) tuileX to gauche else tuileY to haut
                ((tuile + anneau[i].toDouble() / this.etendue) / tuiles - origine).toFloat()
            }
        }
    }

    val cote = 1 shl ZOOM_EAUX
    val eaux = buildList {
        for (x in floor(gauche * cote).toInt()..floor(droite * cote).toInt()) {
            for (y in floor(haut * cote).toInt()..floor(bas * cote).toInt()) {
                val tuile = lireEaux(x, y) ?: continue
                lireTuile(tuile, setOf("water"))["water"]?.let { addAll(it.polygones(x, y, cote)) }
            }
        }
    }
    return Silhouette(gauche, haut, droite - gauche, bas - haut, regions.polygones(0, 0, 1), eaux)
}
