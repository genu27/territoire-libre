package ca.territoirelibre.app.carte

import ca.territoirelibre.app.geo.Endroit
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

private const val SOURCE = "endroit"

/** Repère de l'endroit touché : l'inverse de celui de la position, pour ne pas les confondre. */
fun Style.Builder.avecEndroit(): Style.Builder {
    withSource(GeoJsonSource(SOURCE))
    withLayer(
        CircleLayer("endroit-point", SOURCE)
            .withProperties(circleRadius(4f), circleColor(BLANC), circleStrokeColor(ENCRE), circleStrokeWidth(4f)),
    )
    return this
}

/** Déplace le repère, ou l'efface si [endroit] est nul. */
fun Style.montrerEndroit(endroit: Endroit?) {
    val points = listOfNotNull(endroit?.let { Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude)) })
    getSourceAs<GeoJsonSource>(SOURCE)?.setGeoJson(FeatureCollection.fromFeatures(points))
}
