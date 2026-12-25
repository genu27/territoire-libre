package ca.territoirelibre.app.carte

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.DisplayMetrics
import androidx.annotation.StringRes
import ca.territoirelibre.app.R
import ca.territoirelibre.app.parametres.Affichage
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.match
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.visibility
import org.maplibre.android.style.layers.SymbolLayer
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

/** Propriété touchée sur la carte. Ses limites sont inconnues : le rôle ne donne que ce point. */
data class ProprieteMunicipale(
    val latitude: Double,
    val longitude: Double,
    val utilisation: UtilisationMunicipale,
    /** En mètres carrés, nulle si le rôle ne la donne pas. */
    val superficie: Int?,
) : Serializable

/** Premiers paquets de territoire qui contiennent les propriétés municipales. */
private const val VERSION_MUNICIPAL = "20261226"

/** Vrai si une région installée n'a pas encore les propriétés municipales. */
fun municipalManquant(versions: Collection<String>) = versions.any { it < VERSION_MUNICIPAL }

private const val PREFIXE = "municipal-"
private const val POINTS_PARCS = "${PREFIXE}parcs-loin"
private const val PARCS = "${PREFIXE}parcs"
private const val NON_AMENAGES = "${PREFIXE}non-amenages"
private const val IMAGE_PARC = "municipal-parc"

/** De plus loin, les pictogrammes d'une ville se couvriraient : de simples points les remplacent. */
private const val ZOOM_PICTOGRAMMES = 12.5f

/** Un terrain non aménagé n'apparaît que de près : on ne sait pas où il commence ni où il finit. */
private const val ZOOM_NON_AMENAGES = 12f

/** Marge autour du doigt : la cible fait environ 48 dp. */
private const val MARGE_TOUCHER_DP = 14

/** Un point par propriété, par-dessus les territoires et sous les points d'intérêt. */
fun Style.Builder.avecMunicipal(source: String, ecran: DisplayMetrics): Style.Builder {
    withImage(IMAGE_PARC, dessinerParc(ecran))
    fun points(nom: String, rayon: Float, fond: Int, bord: Int, epaisseur: Float) =
        CircleLayer(nom, source).withSourceLayer("municipal").withProperties(
            circleRadius(rayon), circleColor(fond), circleStrokeColor(bord), circleStrokeWidth(epaisseur),
        )
    withLayer(
        points(NON_AMENAGES, 4f, COULEUR_MUNICIPALE_PALE, COULEUR_MUNICIPALE, 1.5f).apply {
            minZoom = ZOOM_NON_AMENAGES
            setFilter(duType(TypeMunicipal.NON_AMENAGE))
        },
    )
    withLayer(
        points(POINTS_PARCS, 3.5f, COULEUR_MUNICIPALE, Color.WHITE, 1f).apply {
            maxZoom = ZOOM_PICTOGRAMMES
            setFilter(duType(TypeMunicipal.PARC))
        },
    )
    withLayer(
        SymbolLayer(PARCS, source).withSourceLayer("municipal")
            .withProperties(iconImage(IMAGE_PARC), iconAllowOverlap(true)).apply {
                minZoom = ZOOM_PICTOGRAMMES
                setFilter(duType(TypeMunicipal.PARC))
            },
    )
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
    return queryRenderedFeatures(zone, POINTS_PARCS, PARCS, NON_AMENAGES).mapNotNull { objet ->
        val point = objet.geometry() as? Point ?: return@mapNotNull null
        val code = objet.getNumberProperty("u")?.toInt()
        val utilisation = UtilisationMunicipale.entries.find { it.code == code } ?: return@mapNotNull null
        val superficie = if (objet.hasProperty("s")) objet.getNumberProperty("s").toInt() else null
        ProprieteMunicipale(point.latitude(), point.longitude(), utilisation, superficie)
    }.minByOrNull {
        val centre = projection.toScreenLocation(LatLng(it.latitude, it.longitude))
        hypot(centre.x - doigt.x, centre.y - doigt.y)
    }
}

/** Banc blanc dans un rond, pour la carte et la légende. L'arbre est réservé au statut du lieu. */
fun dessinerParc(ecran: DisplayMetrics): Bitmap {
    val cote = (22 * ecran.density).toInt()
    val image = Bitmap.createBitmap(ecran, cote, cote, Bitmap.Config.ARGB_8888)
    val toile = Canvas(image).apply { scale(cote / 22f, cote / 22f) }
    val pinceau = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    toile.drawCircle(11f, 11f, 11f, pinceau)
    pinceau.color = COULEUR_MUNICIPALE
    toile.drawCircle(11f, 11f, 9.5f, pinceau)
    pinceau.color = Color.WHITE
    pinceau.strokeWidth = 1.5f
    pinceau.strokeCap = Paint.Cap.ROUND
    // Dossier, siège, puis pattes.
    toile.drawLine(6.5f, 7f, 15.5f, 7f, pinceau)
    toile.drawLine(6.5f, 9.3f, 15.5f, 9.3f, pinceau)
    toile.drawLine(5.5f, 12.2f, 16.5f, 12.2f, pinceau)
    toile.drawLine(7.3f, 12.2f, 7.3f, 15.5f, pinceau)
    toile.drawLine(14.7f, 12.2f, 14.7f, 15.5f, pinceau)
    return image
}
