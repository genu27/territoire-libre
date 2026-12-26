package ca.territoirelibre.app.carte

import android.graphics.Color
import android.graphics.RectF
import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.points.Dessin
import ca.territoirelibre.app.points.PartieTouchee
import ca.territoirelibre.app.points.ZoneTracee
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.eq
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.sum
import org.maplibre.android.style.expressions.Expression.toColor
import org.maplibre.android.style.expressions.Expression.toNumber
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleBlur
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleOpacity
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.circleTranslate
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineDasharray
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textFont
import org.maplibre.android.style.layers.PropertyFactory.textHaloColor
import org.maplibre.android.style.layers.PropertyFactory.textHaloWidth
import org.maplibre.android.style.layers.PropertyFactory.textMaxWidth
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.MultiPolygon
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import kotlin.math.hypot

private const val SOURCE = "zones"
private const val LISERE = "zones-lisere"
private const val TRAIT = "zones-trait"
private const val NOM = "zones-nom"

private const val DESSIN = "dessin"

/** Absent des couches du territoire et des couleurs de groupes, pour reconnaître le dessin en cours. */
private const val ROSE = 0xFFD81B60.toInt()

/** Autour du doigt, pour toucher le contour ou le nom d'une zone. */
private const val MARGE_TOUCHER_DP = 12
private const val RAYON_COIN_DP = 26
private const val RAYON_MILIEU_DP = 20

/**
 * Zones de l'utilisateur : contour épais et remplissage très léger, pour ne pas les confondre avec le territoire
 * ni cacher le statut des terres.
 */
fun Style.Builder.avecZones(fondFonce: Boolean): Style.Builder {
    withSource(GeoJsonSource(SOURCE))
    withLayer(
        FillLayer("zones-fond", SOURCE).withProperties(fillColor(toColor(get("couleur"))), fillOpacity(0.12f)),
    )
    withLayer(
        LineLayer(LISERE, SOURCE).withProperties(
            lineColor(Color.WHITE), lineWidth(sum(toNumber(get("largeur")), literal(2.5f))),
            lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    withLayer(
        LineLayer(TRAIT, SOURCE).withProperties(
            lineColor(toColor(get("couleur"))), lineWidth(toNumber(get("largeur"))),
            lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    withLayer(
        SymbolLayer(NOM, SOURCE).withProperties(
            textField(get("nom")),
            textFont(arrayOf("Noto Sans Medium")),
            textSize(13f),
            textMaxWidth(9f),
            textColor(if (fondFonce) Color.WHITE else 0xFF1A1C1E.toInt()),
            textHaloColor(if (fondFonce) 0xFF101214.toInt() else Color.WHITE),
            textHaloWidth(1.6f),
        ),
    )
    return this
}

/** Remplace toutes les zones dessinées. */
fun Style.montrerZones(zones: List<ZoneTracee>) {
    // Celle dont la fiche est ouverte passe par-dessus les autres.
    val formes = zones.sortedBy { it.choisie }.map { zone ->
        val polygones = zone.forme.polygones.map { polygone -> Polygon.fromLngLats(polygone.map(::anneau)) }
        Feature.fromGeometry(polygones.singleOrNull() ?: MultiPolygon.fromPolygons(polygones)).apply {
            addNumberProperty("id", zone.id)
            addStringProperty("nom", zone.nom)
            addStringProperty("couleur", "#%06x".format(zone.argb and 0xFFFFFF))
            addNumberProperty("largeur", if (zone.choisie) 5 else 3)
        }
    }
    getSourceAs<GeoJsonSource>(SOURCE)?.setGeoJson(FeatureCollection.fromFeatures(formes))
}

/**
 * Numéro de la zone dont le contour ou le nom est sous le doigt. L'intérieur n'est pas compté : y toucher montre
 * la fiche de l'endroit, comme ailleurs sur la carte.
 */
fun MapLibreMap.zoneTouchee(touche: LatLng, densite: Float): Long? {
    val doigt = projection.toScreenLocation(touche)
    val marge = MARGE_TOUCHER_DP * densite
    val cible = RectF(doigt.x - marge, doigt.y - marge, doigt.x + marge, doigt.y + marge)
    return queryRenderedFeatures(cible, NOM, TRAIT).firstOrNull()?.getNumberProperty("id")?.toLong()
}

/** Dessin en cours, au-dessus des points. */
fun Style.Builder.avecDessin(): Style.Builder {
    withSource(GeoJsonSource(DESSIN))
    fun genre(nom: String) = eq(get("genre"), literal(nom))
    withLayer(
        FillLayer("dessin-fond", DESSIN).withFilter(genre("fond"))
            .withProperties(fillColor(ROSE), fillOpacity(0.14f)),
    )
    withLayer(
        LineLayer("dessin-lisere", DESSIN).withFilter(genre("trait")).withProperties(
            lineColor(Color.WHITE), lineWidth(4.25f), lineOpacity(0.75f), lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    withLayer(
        LineLayer("dessin-trait", DESSIN).withFilter(genre("trait")).withProperties(
            lineColor(ROSE), lineWidth(2.25f), lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    // Côté qui fermera la zone.
    withLayer(
        LineLayer("dessin-fermeture", DESSIN).withFilter(genre("fermeture")).withProperties(
            lineColor(ROSE), lineWidth(2f), lineDasharray(arrayOf(2f, 2f)),
        ),
    )
    // Plus petits que la surface sensible au doigt, qui dépend de RAYON_COIN_DP et de RAYON_MILIEU_DP.
    fun halo(nom: String, rayon: Float, opacite: Float) = withLayer(
        CircleLayer("dessin-$nom-halo", DESSIN).withFilter(genre(nom))
            .withProperties(circleRadius(rayon), circleColor(ROSE), circleOpacity(opacite)),
    )
    fun rond(nom: String, rayon: Float, fond: Int, bord: Int, epaisseur: Float) {
        withLayer(
            CircleLayer("dessin-$nom-ombre", DESSIN).withFilter(genre(nom)).withProperties(
                circleRadius(rayon + epaisseur + 2f), circleColor(Color.BLACK), circleOpacity(0.35f), circleBlur(0.8f),
                circleTranslate(arrayOf(0f, 1f)),
            ),
        )
        withLayer(
            CircleLayer("dessin-$nom", DESSIN).withFilter(genre(nom)).withProperties(
                circleRadius(rayon), circleColor(fond), circleStrokeColor(bord), circleStrokeWidth(epaisseur),
            ),
        )
    }
    rond("milieu", 3f, Color.WHITE, ROSE, 0.75f)
    rond("coin", 5.5f, Color.WHITE, ROSE, 2f)
    halo("depart", 15f, 0.25f)
    rond("depart", 6.5f, Color.WHITE, ROSE, 2.5f)
    halo("choisi", 18f, 0.25f)
    rond("choisi", 7.5f, ROSE, Color.WHITE, 2f)
    return this
}

fun Style.montrerDessin(dessin: Dessin?) {
    val source = getSourceAs<GeoJsonSource>(DESSIN) ?: return
    val formes = mutableListOf<Feature>()
    if (dessin != null && dessin.coins.isNotEmpty()) {
        val coins = dessin.coins
        fun ligne(points: List<Point>, genre: String) {
            formes += Feature.fromGeometry(LineString.fromLngLats(points)).apply { addStringProperty("genre", genre) }
        }
        if (coins.size >= 3) {
            formes += Feature.fromGeometry(Polygon.fromLngLats(listOf(anneau(coins))))
                .apply { addStringProperty("genre", "fond") }
        }
        if (dessin.ferme) {
            ligne(anneau(coins), "trait")
        } else if (coins.size >= 2) {
            ligne(coins.map(::point), "trait")
            if (coins.size >= 3) ligne(listOf(point(coins.last()), point(coins.first())), "fermeture")
        }
        if (dessin.ferme) {
            for (i in coins.indices) {
                formes += Feature.fromGeometry(point(dessin.milieu(i))).apply { addStringProperty("genre", "milieu") }
            }
        }
        coins.forEachIndexed { i, coin ->
            val genre = when {
                i == dessin.choisi -> "choisi"
                i == 0 && dessin.peutFermer -> "depart"
                else -> "coin"
            }
            formes += Feature.fromGeometry(point(coin)).apply { addStringProperty("genre", genre) }
        }
    }
    source.setGeoJson(FeatureCollection.fromFeatures(formes))
}

/** Coin sous le doigt, sinon milieu d'un côté si la zone est fermée. */
fun MapLibreMap.partieTouchee(touche: LatLng, dessin: Dessin, densite: Float): PartieTouchee? {
    val doigt = projection.toScreenLocation(touche)
    fun proche(sommets: List<Endroit>, rayonDp: Int): Int? {
        val ecarts = sommets.map {
            val ecran = projection.toScreenLocation(LatLng(it.latitude, it.longitude))
            hypot(ecran.x - doigt.x, ecran.y - doigt.y)
        }
        return ecarts.indices.minByOrNull { ecarts[it] }?.takeIf { ecarts[it] <= rayonDp * densite }
    }
    proche(dessin.coins, RAYON_COIN_DP)?.let { return PartieTouchee(it) }
    if (!dessin.ferme) return null
    return proche(dessin.coins.indices.map(dessin::milieu), RAYON_MILIEU_DP)?.let { PartieTouchee(it, milieu = true) }
}

private fun point(sommet: Endroit) = Point.fromLngLat(sommet.longitude, sommet.latitude)

/** Un anneau GeoJSON répète son premier sommet à la fin. */
private fun anneau(contour: List<Endroit>) = (contour + contour.first()).map(::point)
