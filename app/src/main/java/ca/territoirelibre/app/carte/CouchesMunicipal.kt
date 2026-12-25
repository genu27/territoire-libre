package ca.territoirelibre.app.carte

import android.graphics.Color
import android.graphics.RectF
import androidx.annotation.StringRes
import ca.territoirelibre.app.R
import ca.territoirelibre.app.parametres.Affichage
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
import java.io.Serializable
import kotlin.math.hypot

/** Aucune autre couche ni aucun groupe de points n'a cette couleur. */
const val COULEUR_MUNICIPALE = 0xFFC2187A.toInt()

/** Fond des terrains non aménagés, plus discret que celui des parcs. */
const val COULEUR_MUNICIPALE_PALE = 0xFFF8CFE4.toInt()

/** Types de propriétés municipales. Les noms sont enregistrés sur l'appareil : ne pas les renommer. */
enum class TypeMunicipal(@param:StringRes val libelle: Int) {
    PARC(R.string.municipal_parcs),
    NON_AMENAGE(R.string.municipal_non_amenages),
}

/** [code] : utilisation inscrite au rôle d'évaluation foncière (`u` dans les tuiles, voir `docs/DONNEES.md`). */
enum class UtilisationMunicipale(val code: Int, @param:StringRes val libelle: Int, val type: TypeMunicipal) {
    TERRAIN_AMUSEMENT(7421, R.string.utilisation_terrain_amusement, TypeMunicipal.PARC),
    TERRAIN_JEUX(7422, R.string.utilisation_terrain_jeux, TypeMunicipal.PARC),
    TERRAIN_SPORT(7423, R.string.utilisation_terrain_sport, TypeMunicipal.PARC),
    PARC(7610, R.string.utilisation_parc, TypeMunicipal.PARC),
    PARC_RECREATION(7611, R.string.utilisation_parc_recreation, TypeMunicipal.PARC),
    BELVEDERE(7612, R.string.utilisation_belvedere, TypeMunicipal.PARC),
    PARC_ANIMAUX(7613, R.string.utilisation_parc_animaux, TypeMunicipal.PARC),
    PARC_ORNEMENTAL(7620, R.string.utilisation_parc_ornemental, TypeMunicipal.PARC),
    JARDIN(7631, R.string.utilisation_jardin, TypeMunicipal.PARC),
    AUTRE_PARC(7639, R.string.utilisation_autre_parc, TypeMunicipal.PARC),
    TERRAIN_VAGUE(9100, R.string.utilisation_terrain_vague, TypeMunicipal.NON_AMENAGE),
    FORET(9220, R.string.utilisation_foret, TypeMunicipal.NON_AMENAGE),
}

/** Lot du cadastre du Québec. [enPartie] : la propriété n'en occupe qu'une partie. */
data class Lot(val numero: String, val enPartie: Boolean) : Serializable

/** Lit `lots` : des numéros séparés par des espaces, suivis de « P » pour une partie de lot. */
internal fun lireLots(texte: String?): List<Lot> =
    texte.orEmpty().split(' ').filter { it.isNotEmpty() }.map { Lot(it.removeSuffix("P"), it.endsWith('P')) }

/** Exemple : 3 461 856, comme sur les documents du cadastre. */
internal fun numeroLisible(numero: String) = numero.reversed().chunked(3).joinToString("\u00A0").reversed()

/** Propriété touchée sur la carte. Ses limites sont inconnues : le rôle ne donne que ce point. */
data class ProprieteMunicipale(
    val latitude: Double,
    val longitude: Double,
    val utilisation: UtilisationMunicipale,
    /** En mètres carrés, nulle si le rôle ne la donne pas. */
    val superficie: Int?,
    /** Nom officiel du parc, retrouvé par la distance; nul au moindre doute. Jamais écrit sur la carte. */
    val nom: String?,
    /** Premiers lots du cadastre, vide si le rôle n'en donne pas. */
    val lots: List<Lot>,
    /** Lots qui ne sont pas dans [lots]. */
    val autresLots: Int,
) : Serializable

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
