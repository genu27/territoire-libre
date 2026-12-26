package ca.territoirelibre.app.carte

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.hardware.GeomagneticField
import android.util.DisplayMetrics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withRotation
import ca.territoirelibre.app.geo.distance
import ca.territoirelibre.app.position.EtatPosition
import ca.territoirelibre.app.position.Fiabilite
import ca.territoirelibre.app.position.Orientation
import ca.territoirelibre.app.position.Position
import ca.territoirelibre.app.position.versAzimut
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.eq
import org.maplibre.android.style.expressions.Expression.geometryType
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.iconRotate
import org.maplibre.android.style.layers.PropertyFactory.iconRotationAlignment
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.visibility
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val SOURCE = "position"
private const val DISQUE = "position-precision"
private const val CONTOUR = "position-precision-contour"
private const val FAISCEAU = "position-faisceau"
private const val POINT = "position-point"

/** Position qui n'est plus à jour. */
private const val GRIS = 0xFF6C757D.toInt()

internal const val RAYON_FAISCEAU_DP = 48

private const val METRES_PAR_DEGRE = 111_320.0
private const val COTES_CERCLE = 72

/** Ajoute la position au-dessus de toutes les autres couches. */
fun Style.Builder.avecPosition(ecran: DisplayMetrics): Style.Builder {
    for (fiabilite in Fiabilite.entries) withImage(imageFaisceau(fiabilite), faisceau(fiabilite, ecran))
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
        SymbolLayer(FAISCEAU, SOURCE).withFilter(eq(geometryType(), literal("Point"))).withProperties(
            visibility(Property.NONE),
            iconAllowOverlap(true),
            iconIgnorePlacement(true),
            iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
        ),
    )
    withLayer(
        CircleLayer(POINT, SOURCE).withFilter(eq(geometryType(), literal("Point")))
            .withProperties(circleRadius(7f), circleStrokeColor(BLANC), circleStrokeWidth(3f)),
    )
    return this
}

/** Un déplacement plus petit, en points d'écran (dp), ne se voit pas : le GPS bouge un peu même à l'arrêt. */
private const val ECART_VISIBLE = 1.0

/**
 * Position dessinée dans un style. Redessiner la carte pour un écart invisible userait la pile. Le même écart peut
 * devenir visible après un zoom : appeler [montrer] aussi quand la carte s'arrête.
 */
internal class PositionDessinee(private val metresParPoint: (latitude: Double) -> Double) {
    private var derniere: EtatPosition.Connue? = null

    fun montrer(style: Style, connue: EtatPosition.Connue?) {
        val avant = derniere
        if (avant == null && connue == null) return
        if (avant != null && connue != null &&
            semblables(avant, connue, ECART_VISIBLE * metresParPoint(connue.position.latitude))
        ) {
            return
        }
        style.montrerPosition(connue)
        derniere = connue
    }
}

/** Vrai si les deux se dessinent pareil, à [ecart] mètres près. */
internal fun semblables(a: EtatPosition.Connue, b: EtatPosition.Connue, ecart: Double): Boolean {
    if ((a.minutes == null) != (b.minutes == null)) return false
    val (latitude, longitude, precision) = a.position
    val autre = b.position.precision
    val rayons = if (precision == null || autre == null) precision == autre else abs(precision - autre) < ecart
    return rayons && distance(latitude, longitude, b.position.latitude, b.position.longitude) < ecart
}

/** Vrai si une partie du faisceau autour de [point] se voit dans la [carte], hors du panneau qui en [cache] une partie. */
internal fun faisceauVisible(point: Offset, rayon: Float, carte: Size, cache: Rect?): Boolean {
    val faisceau = Rect(point, rayon)
    if (!faisceau.overlaps(Rect(Offset.Zero, carte))) return false
    return cache == null || faisceau.intersect(cache) != faisceau
}

/** Déplace la position, ou l'efface si elle est inconnue. */
private fun Style.montrerPosition(connue: EtatPosition.Connue?) {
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

/** Tourne le faisceau vers l'[orientation], corrigée pour le nord géographique, ou le cache si elle est inconnue. */
fun Style.montrerOrientation(orientation: Orientation?, position: Position?) {
    val couche = getLayer(FAISCEAU) ?: return
    if (orientation == null || position == null) {
        couche.setProperties(visibility(Property.NONE))
        return
    }
    couche.setProperties(
        visibility(Property.VISIBLE),
        iconImage(imageFaisceau(orientation.fiabilite)),
        iconRotate(versAzimut(orientation.azimut + declinaison(position))),
    )
}

/** Écart entre le nord magnétique et le nord géographique, calculé sans réseau par Android. */
private fun declinaison(position: Position): Float = GeomagneticField(
    position.latitude.toFloat(), position.longitude.toFloat(), 0f, System.currentTimeMillis(),
).declination

private fun imageFaisceau(fiabilite: Fiabilite) = "$FAISCEAU-${fiabilite.demiAngle}"

/** Faisceau vers le nord, qui pâlit en s'éloignant. Le point bleu est au centre de l'image. */
private fun faisceau(fiabilite: Fiabilite, ecran: DisplayMetrics): Bitmap {
    val rayon = RAYON_FAISCEAU_DP * ecran.density
    val cote = (2 * rayon).toInt()
    val image = createBitmap(cote, cote)
    image.density = ecran.densityDpi
    val peinture = Paint(Paint.ANTI_ALIAS_FLAG)
    peinture.shader = RadialGradient(
        rayon, rayon, rayon,
        intArrayOf(BLEU, BLEU and 0xFFFFFF or (0xB0 shl 24), BLEU and 0xFFFFFF), floatArrayOf(0f, 0.5f, 1f),
        Shader.TileMode.CLAMP,
    )
    // Bords blancs, comme celui du point : le bleu seul se perd sur l'imagerie.
    val bord = Paint(Paint.ANTI_ALIAS_FLAG)
    bord.strokeWidth = 1.5f * ecran.density
    bord.shader = RadialGradient(
        rayon, rayon, rayon, intArrayOf(BLANC, BLANC, BLANC and 0xFFFFFF), floatArrayOf(0f, 0.5f, 1f),
        Shader.TileMode.CLAMP,
    )
    val demi = fiabilite.demiAngle.toFloat()
    val toile = Canvas(image)
    // Android compte les angles depuis la droite : le haut est à -90°.
    toile.drawArc(0f, 0f, 2 * rayon, 2 * rayon, -90f - demi, 2 * demi, true, peinture)
    for (angle in listOf(-demi, demi)) {
        toile.withRotation(angle, rayon, rayon) { drawLine(rayon, rayon, rayon, 0f, bord) }
    }
    return image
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
