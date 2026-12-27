package ca.territoirelibre.app.carte

import android.graphics.RectF
import android.util.DisplayMetrics
import androidx.compose.ui.geometry.Offset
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
import org.maplibre.android.style.layers.PropertyFactory.iconSize
import org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap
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

private const val SOURCE = "points"
private const val COUCHE = "points-reperes"
private const val GLISSE = "point-glisse"

/** Marge autour du doigt : avec elle, un repère de 26 dp de large offre une cible d'environ 48 dp. */
private const val MARGE_TOUCHER_DP = 11

/** Deux repères plus proches se couvrent en partie : une icône a 36 dp de côté. */
private const val ECART_SUPERPOSES_DP = 32
private const val CENTRE_EPINGLE_DP = 17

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
    withLayer(reperes(COUCHE, SOURCE, fondFonce))
    // Au-dessus des autres pendant qu'il suit le doigt.
    withSource(GeoJsonSource(GLISSE))
    withLayer(reperes(GLISSE, GLISSE, fondFonce).withProperties(iconSize(1.5f), textAllowOverlap(true)))
    return this
}

private fun reperes(nom: String, source: String, fondFonce: Boolean): SymbolLayer =
    SymbolLayer(nom, source).withProperties(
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
    )

/** Remplace tous les points dessinés. Seules les images d'icônes utilisées sont créées, une fois par style. */
fun Style.montrerPoints(reperes: List<Repere>, ecran: DisplayMetrics) {
    for (icone in reperes.mapNotNull { it.icone }.distinct()) {
        if (getImage(image(icone)) == null) addImage(image(icone), dessinerIcone(icone, ecran))
    }
    getSourceAs<GeoJsonSource>(SOURCE)?.setGeoJson(collection(reperes))
}

/** Point qui suit le doigt, ou nul à la fin. [montrerPoints] dessine les autres. */
fun Style.montrerPointGlisse(repere: Repere?) {
    getSourceAs<GeoJsonSource>(GLISSE)?.setGeoJson(collection(listOfNotNull(repere)))
}

private fun collection(reperes: List<Repere>) = FeatureCollection.fromFeatures(
    reperes.map {
        Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude)).apply {
            addNumberProperty("id", it.id)
            addStringProperty("nom", it.nom)
            addStringProperty("image", it.icone?.let(::image) ?: image(it.argb))
            addBooleanProperty("choisi", it.choisi && it.centre)
            addStringProperty("ancre", if (it.centre) Property.ICON_ANCHOR_CENTER else Property.ICON_ANCHOR_BOTTOM)
        }
    },
)

/** Milieu du repère à l'écran. Une épingle est dessinée au-dessus de l'endroit que sa pointe montre. */
internal fun MapLibreMap.centreRepere(repere: Repere, densite: Float): Offset {
    val place = projection.toScreenLocation(LatLng(repere.latitude, repere.longitude))
    return Offset(place.x, place.y - if (repere.centre) 0f else CENTRE_EPINGLE_DP * densite)
}

/** Numéros des points d'intérêt sous le doigt : un seul, sauf si d'autres repères le couvrent. */
fun MapLibreMap.reperesTouches(touche: LatLng, densite: Float): List<Long> {
    val ici = projection.toScreenLocation(touche)
    fun centres(rayon: Float) = queryRenderedFeatures(
        RectF(ici.x - rayon, ici.y - rayon, ici.x + rayon, ici.y + rayon), COUCHE,
    ).associate {
        val point = it.geometry() as Point
        val place = projection.toScreenLocation(LatLng(point.latitude(), point.longitude()))
        // Une épingle est dessinée au-dessus de l'endroit que sa pointe montre.
        val haut = if (it.getStringProperty("ancre") == Property.ICON_ANCHOR_BOTTOM) CENTRE_EPINGLE_DP * densite else 0f
        it.getNumberProperty("id").toLong() to Offset(place.x, place.y - haut)
    }
    val doigt = Offset(ici.x, ici.y)
    val premier = superposes(centres(MARGE_TOUCHER_DP * densite), doigt, 0.01f).firstOrNull() ?: return emptyList()
    // Un voisin peut couvrir le repère touché sans être sous le doigt.
    val voisins = centres((MARGE_TOUCHER_DP + 2 * ECART_SUPERPOSES_DP) * densite)
    val centre = voisins[premier] ?: return listOf(premier)
    return superposes(voisins, centre, ECART_SUPERPOSES_DP * densite)
}

/** Le point le plus proche du doigt, puis ceux dont le repère en couvre une partie. */
internal fun superposes(centres: Map<Long, Offset>, doigt: Offset, ecart: Float): List<Long> {
    val plusProche = centres.values.minByOrNull { (it - doigt).getDistance() } ?: return emptyList()
    return centres.filterValues { (it - plusProche).getDistance() < ecart }.entries
        .sortedBy { (it.value - doigt).getDistance() }.map { it.key }
}

private fun image(argb: Int) = "point-${argb.toUInt().toString(16)}"

private fun image(icone: IconePoint) = "point-${icone.name}"
