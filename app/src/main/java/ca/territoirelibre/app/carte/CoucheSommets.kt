package ca.territoirelibre.app.carte

import android.graphics.RectF
import ca.territoirelibre.app.territoire.Sommet
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.geojson.Point
import kotlin.math.hypot

/** Couche de `style.json`. Ses tuiles viennent de `outils/paquets/sommets.py`. */
internal const val COUCHE_SOMMETS = "sommets"

/** Marge autour du doigt : la cible fait environ 48 dp avec l'icône. */
private const val MARGE_TOUCHER_DP = 14

/** Montagne dont l'icône ou le nom est sous le doigt : la plus proche s'il y en a plusieurs. */
fun MapLibreMap.sommetTouche(touche: LatLng, densite: Float): Sommet? {
    val doigt = projection.toScreenLocation(touche)
    val marge = MARGE_TOUCHER_DP * densite
    val zone = RectF(doigt.x - marge, doigt.y - marge, doigt.x + marge, doigt.y + marge)
    return queryRenderedFeatures(zone, COUCHE_SOMMETS).mapNotNull { objet ->
        val point = objet.geometry() as? Point ?: return@mapNotNull null
        Sommet(
            point.latitude(),
            point.longitude(),
            nom = if (objet.hasProperty("name")) objet.getStringProperty("name") else null,
            altitude = if (objet.hasProperty("h")) objet.getNumberProperty("h").toInt() else null,
            approximative = objet.hasProperty("a"),
        )
    }.minByOrNull {
        val centre = projection.toScreenLocation(LatLng(it.latitude, it.longitude))
        hypot(centre.x - doigt.x, centre.y - doigt.y)
    }
}
