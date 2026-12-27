package ca.territoirelibre.app.carte

import android.graphics.RectF
import android.util.DisplayMetrics
import ca.territoirelibre.app.points.CouleurPoint
import ca.territoirelibre.app.points.IconePoint
import ca.territoirelibre.app.points.Repere
import ca.territoirelibre.app.points.dessinerIcone
import ca.territoirelibre.app.points.dessinerRepere
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.eq
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.switchCase
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconAnchor
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.textAnchor
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textFont
import org.maplibre.android.style.layers.PropertyFactory.textHaloColor
import org.maplibre.android.style.layers.PropertyFactory.textHaloWidth
import org.maplibre.android.style.layers.PropertyFactory.textMaxWidth
import org.maplibre.android.style.layers.PropertyFactory.textOffset
import org.maplibre.android.style.layers.PropertyFactory.textOptional
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import kotlin.math.hypot

private const val SOURCE = "points"
private const val COUCHE = "points-reperes"

/** Marge autour du doigt : avec elle, un repère de 26 dp de large offre une cible d'environ 48 dp. */
private const val MARGE_TOUCHER_DP = 11

/** Repères des points d'intérêt et leurs noms, qui s'effacent s'ils se chevauchent. Les repères restent tous visibles. */
fun Style.Builder.avecPoints(fondFonce: Boolean, ecran: DisplayMetrics): Style.Builder {
    for (argb in CouleurPoint.entries.map { it.argb } + CouleurPoint.SANS_GROUPE) {
        withImage(image(argb), dessinerRepere(argb, ecran))
    }
    withSource(GeoJsonSource(SOURCE))
    // Derrière l'icône du point choisi : le repère d'un endroit la cacherait.
    withLayer(
        CircleLayer("points-choisi", SOURCE)
            .withFilter(eq(get("choisi"), literal(true)))
            .withProperties(circleRadius(23f), circleColor(BLANC), circleStrokeColor(ENCRE), circleStrokeWidth(2.5f)),
    )
    withLayer(
        SymbolLayer(COUCHE, SOURCE).withProperties(
            iconImage(get("image")),
            iconAnchor(get("ancre")),
            iconAllowOverlap(true),
            textField(get("nom")),
            textFont(arrayOf("Noto Sans Medium")),
            textSize(13f),
            textAnchor(Property.TEXT_ANCHOR_TOP),
            // Sous l'icône, si elle est centrée. Sinon, sous le rond de la position ou de l'endroit choisi, qui peut
            // se trouver au même endroit.
            textOffset(
                switchCase(
                    eq(get("ancre"), literal(Property.ICON_ANCHOR_CENTER)), literal(arrayOf(0f, 1.4f)),
                    literal(arrayOf(0f, 0.7f)),
                ),
            ),
            textMaxWidth(9f),
            textOptional(true),
            textColor(couleurTexte(fondFonce)),
            textHaloColor(couleurHalo(fondFonce)),
            textHaloWidth(1.6f),
        ),
    )
    return this
}

/** Remplace tous les points dessinés. Seules les images d'icônes utilisées sont créées, une fois par style. */
fun Style.montrerPoints(reperes: List<Repere>, ecran: DisplayMetrics) {
    for ((icone, argb) in reperes.mapNotNull { repere -> repere.icone?.let { it to repere.argb } }.distinct()) {
        val nom = image(argb, icone)
        if (getImage(nom) == null) addImage(nom, dessinerIcone(icone, argb, ecran))
    }
    val formes = reperes.map {
        Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude)).apply {
            addNumberProperty("id", it.id)
            addStringProperty("nom", it.nom)
            addStringProperty("image", image(it.argb, it.icone))
            addBooleanProperty("choisi", it.choisi && it.centre)
            addStringProperty("ancre", if (it.centre) Property.ICON_ANCHOR_CENTER else Property.ICON_ANCHOR_BOTTOM)
        }
    }
    getSourceAs<GeoJsonSource>(SOURCE)?.setGeoJson(FeatureCollection.fromFeatures(formes))
}

/** Numéro du point d'intérêt sous le doigt : le plus proche s'il y en a plusieurs, nul s'il n'y en a pas. */
fun MapLibreMap.repereTouche(touche: LatLng, densite: Float): Long? {
    val doigt = projection.toScreenLocation(touche)
    val marge = MARGE_TOUCHER_DP * densite
    val zone = RectF(doigt.x - marge, doigt.y - marge, doigt.x + marge, doigt.y + marge)
    return queryRenderedFeatures(zone, COUCHE).minByOrNull {
        val point = it.geometry() as Point
        val pointe = projection.toScreenLocation(LatLng(point.latitude(), point.longitude()))
        hypot(pointe.x - doigt.x, pointe.y - doigt.y)
    }?.getNumberProperty("id")?.toLong()
}

private fun image(argb: Int, icone: IconePoint? = null) =
    "point-${argb.toUInt().toString(16)}" + icone?.let { "-${it.name}" }.orEmpty()
