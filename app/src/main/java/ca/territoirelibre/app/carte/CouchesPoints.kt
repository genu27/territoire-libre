package ca.territoirelibre.app.carte

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.DisplayMetrics
import ca.territoirelibre.app.points.CouleurPoint
import ca.territoirelibre.app.points.Repere
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.layers.Property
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
    withLayer(
        SymbolLayer(COUCHE, SOURCE).withProperties(
            iconImage(get("image")),
            iconAnchor(Property.ICON_ANCHOR_BOTTOM),
            iconAllowOverlap(true),
            textField(get("nom")),
            textFont(arrayOf("Noto Sans Medium")),
            textSize(13f),
            textAnchor(Property.TEXT_ANCHOR_TOP),
            // Sous le rond de la position ou de l'endroit choisi, qui peut se trouver au même endroit.
            textOffset(arrayOf(0f, 0.7f)),
            textMaxWidth(9f),
            textOptional(true),
            textColor(if (fondFonce) Color.WHITE else 0xFF1A1C1E.toInt()),
            textHaloColor(if (fondFonce) 0xFF101214.toInt() else Color.WHITE),
            textHaloWidth(1.6f),
        ),
    )
    return this
}

/** Remplace tous les points dessinés. */
fun Style.montrerPoints(reperes: List<Repere>) {
    val formes = reperes.map {
        Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude)).apply {
            addNumberProperty("id", it.id)
            addStringProperty("nom", it.nom)
            addStringProperty("image", image(it.argb))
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

private fun image(argb: Int) = "point-${argb.toUInt().toString(16)}"

/** Épingle dont la pointe touche le bas de l'image. Le contour blanc la détache de tous les fonds. */
private fun dessinerRepere(argb: Int, ecran: DisplayMetrics): Bitmap {
    val image = Bitmap.createBitmap(ecran, (26 * ecran.density).toInt(), (34 * ecran.density).toInt(), Bitmap.Config.ARGB_8888)
    val toile = Canvas(image).apply { scale(ecran.density, ecran.density) }
    // Les droites qui descendent vers la pointe sont tangentes au cercle.
    val epingle = Path().apply {
        arcTo(RectF(2f, 2f, 24f, 24f), 144.6f, 250.8f)
        lineTo(13f, 32f)
        close()
    }
    val pinceau = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 4f
        strokeJoin = Paint.Join.ROUND
    }
    toile.drawPath(epingle, pinceau)
    pinceau.style = Paint.Style.FILL
    pinceau.color = argb
    toile.drawPath(epingle, pinceau)
    pinceau.color = Color.WHITE
    toile.drawCircle(13f, 13f, 4f, pinceau)
    return image
}
