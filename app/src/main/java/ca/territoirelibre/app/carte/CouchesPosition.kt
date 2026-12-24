package ca.territoirelibre.app.carte

import ca.territoirelibre.app.position.EtatPosition
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.eq
import org.maplibre.android.style.expressions.Expression.geometryType
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val SOURCE = "position"
private const val DISQUE = "position-precision"
private const val CONTOUR = "position-precision-contour"
private const val POINT = "position-point"

private const val BLEU = 0xFF1668D6.toInt()

/** Position qui n'est plus à jour. */
private const val GRIS = 0xFF6C757D.toInt()
private const val BLANC = 0xFFFFFFFF.toInt()

private const val METRES_PAR_DEGRE = 111_320.0
private const val COTES_CERCLE = 72

/** Ajoute la position au-dessus de toutes les autres couches. */
fun Style.Builder.avecPosition(): Style.Builder {
    withSource(GeoJsonSource(SOURCE))
    withLayer(
        FillLayer(DISQUE, SOURCE).withFilter(eq(geometryType(), literal("Polygon")))
            .withProperties(fillOpacity(0.15f)),
    )
    withLayer(
        LineLayer(CONTOUR, SOURCE).withFilter(eq(geometryType(), literal("Polygon")))
            .withProperties(lineWidth(1.5f)),
    )
    withLayer(
        CircleLayer(POINT, SOURCE).withFilter(eq(geometryType(), literal("Point")))
            .withProperties(circleRadius(7f), circleStrokeColor(BLANC), circleStrokeWidth(3f)),
    )
    return this
}

/** Déplace la position, ou l'efface si elle est inconnue. */
fun Style.montrerPosition(connue: EtatPosition.Connue?) {
    val source = getSourceAs<GeoJsonSource>(SOURCE) ?: return
    if (connue == null) {
        source.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
        return
    }
    val couleur = if (connue.minutes == null) BLEU else GRIS
    getLayer(DISQUE)?.setProperties(fillColor(couleur))
    getLayer(CONTOUR)?.setProperties(lineColor(couleur))
    getLayer(POINT)?.setProperties(circleColor(couleur))
    val (latitude, longitude, precision) = connue.position
    val formes = mutableListOf(Feature.fromGeometry(Point.fromLngLat(longitude, latitude)))
    if (precision != null) {
        val cercle = cercle(latitude, longitude, precision.toDouble()).map { (y, x) -> Point.fromLngLat(x, y) }
        formes += Feature.fromGeometry(Polygon.fromLngLats(listOf(cercle)))
    }
    source.setGeoJson(FeatureCollection.fromFeatures(formes))
}

/** Sommets (latitude, longitude) d'un cercle fermé de [rayon] mètres. Exact à moins de 1 % jusqu'à quelques kilomètres. */
internal fun cercle(latitude: Double, longitude: Double, rayon: Double): List<Pair<Double, Double>> {
    val hauteur = rayon / METRES_PAR_DEGRE
    val largeur = hauteur / cos(latitude * PI / 180)
    return List(COTES_CERCLE + 1) {
        val angle = 2 * PI * (it % COTES_CERCLE) / COTES_CERCLE
        latitude + hauteur * sin(angle) to longitude + largeur * cos(angle)
    }
}
