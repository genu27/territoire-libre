package ca.territoirelibre.app.carte

import android.graphics.Color
import android.graphics.RectF
import ca.territoirelibre.app.parametres.Affichage
import ca.territoirelibre.app.territoire.COULEUR_MUNICIPALE
import ca.territoirelibre.app.territoire.COULEUR_MUNICIPALE_PALE
import ca.territoirelibre.app.territoire.ProprieteMunicipale
import ca.territoirelibre.app.territoire.TypeMunicipal
import ca.territoirelibre.app.territoire.UtilisationMunicipale
import ca.territoirelibre.app.territoire.lireLots
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.interpolate
import org.maplibre.android.style.expressions.Expression.linear
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.match
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.expressions.Expression.zoom
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.visibility
import org.maplibre.geojson.Point
import kotlin.math.hypot

/** Premiers paquets de territoire qui contiennent les propriétés municipales. */
private const val VERSION_MUNICIPAL = "20261226"

/** Vrai si une région installée n'a pas encore les propriétés municipales. */
fun municipalManquant(versions: Collection<String>) = versions.any { it < VERSION_MUNICIPAL }

private const val PREFIXE = "municipal-"
private const val PARCS = "${PREFIXE}parcs"
private const val NON_AMENAGES = "${PREFIXE}non-amenages"

/** Un terrain non aménagé n'apparaît que de près : on ne sait pas où il commence ni où il finit. */
private const val ZOOM_NON_AMENAGES = 12f

/** Marge autour du doigt : la cible fait environ 48 dp. */
private const val MARGE_TOUCHER_DP = 14

/**
 * Un point par propriété, par-dessus les territoires et sous les points d'intérêt. Sans pictogramme : il laisserait
 * croire à des installations, comme une aire de pique-nique ou une rampe de mise à l'eau, que le rôle ne connaît pas.
 */
fun Style.Builder.avecMunicipal(source: String): Style.Builder {
    fun points(nom: String, type: TypeMunicipal, rayon: Expression, fond: Int, bord: Int) =
        CircleLayer(nom, source).withSourceLayer("municipal").withFilter(duType(type)).withProperties(
            circleRadius(rayon), circleColor(fond), circleStrokeColor(bord), circleStrokeWidth(1.5f),
        )
    withLayer(
        points(NON_AMENAGES, TypeMunicipal.NON_AMENAGE, literal(4f), COULEUR_MUNICIPALE_PALE, COULEUR_MUNICIPALE)
            .apply { minZoom = ZOOM_NON_AMENAGES },
    )
    // Plus petits de loin, où ceux d'une ville se couvriraient.
    val rayon = interpolate(linear(), zoom(), stop(10, 3f), stop(13, 6f))
    withLayer(points(PARCS, TypeMunicipal.PARC, rayon, COULEUR_MUNICIPALE, Color.WHITE))
    return this
}

private fun duType(type: TypeMunicipal): Expression = match(
    get("u"),
    literal(false),
    *UtilisationMunicipale.entries.filter { it.type == type }.map { stop(it.code, literal(true)) }.toTypedArray(),
)

/** Montre ou cache les propriétés municipales et leurs types, sans recharger la carte. */
fun Style.appliquerMunicipal(affichage: Affichage) {
    for (couche in layers) {
        if (!couche.id.startsWith(PREFIXE)) continue
        val type = if (couche.id == NON_AMENAGES) TypeMunicipal.NON_AMENAGE else TypeMunicipal.PARC
        val visible = affichage.municipal && type !in affichage.municipalMasques
        couche.setProperties(visibility(if (visible) Property.VISIBLE else Property.NONE))
    }
}

/** Propriété sous le doigt : la plus proche s'il y en a plusieurs, nulle s'il n'y en a pas. */
fun MapLibreMap.proprieteTouchee(touche: LatLng, densite: Float): ProprieteMunicipale? {
    val doigt = projection.toScreenLocation(touche)
    val marge = MARGE_TOUCHER_DP * densite
    val zone = RectF(doigt.x - marge, doigt.y - marge, doigt.x + marge, doigt.y + marge)
    return queryRenderedFeatures(zone, PARCS, NON_AMENAGES).mapNotNull { objet ->
        val point = objet.geometry() as? Point ?: return@mapNotNull null
        val code = objet.getNumberProperty("u")?.toInt()
        val utilisation = UtilisationMunicipale.entries.find { it.code == code } ?: return@mapNotNull null
        val superficie = if (objet.hasProperty("s")) objet.getNumberProperty("s").toInt() else null
        val nom = if (objet.hasProperty("nom")) objet.getStringProperty("nom") else null
        val lots = lireLots(if (objet.hasProperty("lots")) objet.getStringProperty("lots") else null)
        val total = if (objet.hasProperty("nl")) objet.getNumberProperty("nl").toInt() else lots.size
        ProprieteMunicipale(point.latitude(), point.longitude(), utilisation, superficie, nom, lots, total - lots.size)
    }.minByOrNull {
        val centre = projection.toScreenLocation(LatLng(it.latitude, it.longitude))
        hypot(centre.x - doigt.x, centre.y - doigt.y)
    }
}
