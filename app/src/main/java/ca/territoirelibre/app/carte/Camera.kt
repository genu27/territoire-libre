package ca.territoirelibre.app.carte

import android.graphics.PointF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.geo.Etendue
import ca.territoirelibre.app.position.EtatPosition
import ca.territoirelibre.app.position.PRECISION_FAIBLE
import ca.territoirelibre.app.position.Position
import kotlinx.coroutines.delay
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import kotlin.math.hypot

/** De Montréal à Québec, tant que la position est inconnue. De plus loin, les couches deviennent illisibles. */
internal val CAMERA_INITIALE = CameraPosition.Builder().target(LatLng(46.8, -72.45)).zoom(6.5).build()

private const val ZOOM_POSITION = 14.0

/** Part de la hauteur de la carte. */
private const val DECALAGE_CIBLE = 0.25f

/** L'imagerie s'arrête à 10 m par pixel : plus près, elle devient floue. */
private const val ZOOM_POSITION_SATELLITE = 13.0

/** Pour une position approximative, dont le cercle couvre quelques kilomètres. */
private const val ZOOM_POSITION_IMPRECISE = 11.0

/** Sans région installée, l'aperçu ne montre presque rien de plus près. */
private const val ZOOM_POSITION_APERCU = 8.0

/** Écart toléré entre la position et le centre pendant le suivi. */
private const val RAYON_SUIVI_DP = 8
private const val DUREE_SUIVI_MS = 800

/** Laisse un zoom finir son élan. */
private const val DELAI_RECENTRAGE = 1_000L

/** Parts de la carte que ni le panneau du bas ni le clavier ne couvrent. */
private const val MARGE_DEGAGEE = 0.15f
private const val BAS_DEGAGE = 0.25f
private const val DUREE_DEGAGEMENT_MS = 300

private const val MARGE_CADRE_DP = 32

/** Les boutons couvrent les deux côtés du bas de la carte. */
private const val COTE_CADRE_DP = 80
private const val HAUTEUR_BANDEAU_DP = 260

/** Déplacement demandé à la carte, une fois. */
sealed interface DemandeCamera {
    /** Attend une position s'il le faut. */
    data object Position : DemandeCamera

    /** [zoom] : nul pour s'approcher comme pour la position. */
    data class Lieu(val endroit: Endroit, val zoom: Double? = null) : DemandeCamera

    /** Déplace la carte juste assez pour que [endroit] se voie au-dessus d'un panneau du bas et du clavier. */
    data class Degagement(val endroit: Endroit) : DemandeCamera

    /** Montre [etendue] en entier. */
    data class Cadre(val etendue: Etendue) : DemandeCamera
}

/** Ce que la carte montre quand elle s'arrête. */
data class VueActuelle(val centre: Endroit, val zoom: Double) {
    internal constructor(camera: CameraPosition) : this(camera.target!!.versEndroit(), camera.zoom)
}

/** La carte peut donner une longitude hors de ±180° après un tour du monde. */
internal fun LatLng.versEndroit() = wrap().let { Endroit(it.latitude, it.longitude) }

internal fun Endroit.versLatLng() = LatLng(latitude, longitude)

/** Ce qui déplace déjà la carte : le suivi attend son tour. */
internal class Mouvement {
    var zoom by mutableStateOf(false)
    private var animation: Any? by mutableStateOf(null)
    val enCours get() = zoom || animation != null

    fun animation() = object : MapLibreMap.CancelableCallback {
        init {
            animation = this
        }

        override fun onCancel() = terminer()
        override fun onFinish() = terminer()

        /** L'animation suivante a pu commencer avant la fin de celle-ci. */
        private fun terminer() {
            if (animation === this) animation = null
        }
    }
}

/** Ramène [position] au centre si elle s'en écarte de plus de [ecart] pixels : le GPS bouge un peu même à l'arrêt. */
private fun MapLibreMap.suivre(position: LatLng, vue: MapView, ecart: Float) {
    val point = projection.toScreenLocation(position)
    if (hypot(point.x - vue.width / 2f, point.y - vue.height / 2f) < ecart) return
    easeCamera(CameraUpdateFactory.newLatLng(position), DUREE_SUIVI_MS)
}

internal fun cameraSur(position: Position, zoomPrecis: Double): CameraPosition {
    val imprecise = (position.precision ?: 0f) > PRECISION_FAIBLE
    return CameraPosition.Builder()
        .target(position.endroit.versLatLng())
        .zoom(if (imprecise) minOf(ZOOM_POSITION_IMPRECISE, zoomPrecis) else zoomPrecis)
        .build()
}

internal fun zoomPrecis(sansRegion: Boolean, satellite: Boolean) = when {
    sansRegion -> ZOOM_POSITION_APERCU
    satellite -> ZOOM_POSITION_SATELLITE
    else -> ZOOM_POSITION
}

/**
 * Répond à une [demande], puis appelle [apresCamera]. Sinon, tant que [suivre] est vrai, garde [position] au centre sans
 * changer le zoom choisi par l'utilisateur.
 */
@Composable
internal fun DeplacerCamera(
    carte: MapLibreMap?,
    vue: MapView,
    mouvement: Mouvement,
    zoomPrecis: Double,
    sansRegion: Boolean,
    position: EtatPosition.Connue?,
    suivre: Boolean,
    demande: DemandeCamera?,
    apresCamera: (DemandeCamera) -> Unit,
) {
    val densite = LocalResources.current.displayMetrics.density
    // Au premier suivi, la carte s'approche. Ensuite, le zoom appartient à l'utilisateur.
    // Elle s'approche de nouveau quand la première région est installée.
    var approchee by rememberSaveable(sansRegion) { mutableStateOf(false) }
    val centrer = demande == DemandeCamera.Position
    LaunchedEffect(carte, position, centrer, suivre) {
        if (!(centrer || suivre) || carte == null || position == null) return@LaunchedEffect
        if (!centrer && approchee) {
            if (!mouvement.enCours) carte.suivre(position.position.endroit.versLatLng(), vue, RAYON_SUIVI_DP * densite)
            return@LaunchedEffect
        }
        approchee = true
        val but = cameraSur(position.position, zoomPrecis)
        carte.animateCamera(
            CameraUpdateFactory.newLatLngZoom(but.target!!, maxOf(but.zoom, carte.cameraPosition.zoom)),
            mouvement.animation(),
        )
        if (centrer) apresCamera(DemandeCamera.Position)
    }
    // À l'arrêt, aucune nouvelle position n'arrive : recentrer aussi après un zoom ou une animation.
    val actuelle by rememberUpdatedState(position)
    val enCours = mouvement.enCours
    LaunchedEffect(carte, suivre, enCours) {
        if (carte == null || !suivre || enCours || !approchee) return@LaunchedEffect
        delay(DELAI_RECENTRAGE)
        actuelle?.let { carte.suivre(it.position.endroit.versLatLng(), vue, RAYON_SUIVI_DP * densite) }
    }
    LaunchedEffect(carte, demande) {
        if (carte == null) return@LaunchedEffect
        when (demande) {
            null, DemandeCamera.Position -> return@LaunchedEffect
            is DemandeCamera.Lieu -> carte.allerA(demande, vue, zoomPrecis)
            is DemandeCamera.Degagement -> carte.degager(demande.endroit, vue, mouvement)
            is DemandeCamera.Cadre -> carte.montrerCadre(demande.etendue, vue, densite, zoomPrecis, mouvement)
        }
        apresCamera(demande)
    }
}

private fun MapLibreMap.allerA(lieu: DemandeCamera.Lieu, vue: MapView, zoomPrecis: Double) {
    val zoom = lieu.zoom?.let { minOf(it, zoomPrecis) } ?: maxOf(zoomPrecis, cameraPosition.zoom)
    // Un cadre montré auparavant a pu laisser ses marges.
    val camera = CameraPosition.Builder().target(lieu.endroit.versLatLng()).zoom(zoom).padding(0.0, 0.0, 0.0, 0.0).build()
    moveCamera(CameraUpdateFactory.newCameraPosition(camera))
    // La fiche couvre le haut de la carte : le repère doit rester visible dessous.
    scrollBy(0f, vue.height * DECALAGE_CIBLE)
}

private fun MapLibreMap.degager(endroit: Endroit, vue: MapView, mouvement: Mouvement) {
    val point = projection.toScreenLocation(endroit.versLatLng())
    val dx = point.x - point.x.coerceIn(vue.width * MARGE_DEGAGEE, vue.width * (1 - MARGE_DEGAGEE))
    val dy = point.y - point.y.coerceIn(vue.height * MARGE_DEGAGEE, vue.height * BAS_DEGAGE)
    if (dx == 0f && dy == 0f) return
    val centre = projection.fromScreenLocation(PointF(vue.width / 2f + dx, vue.height / 2f + dy))
    easeCamera(CameraUpdateFactory.newLatLng(centre), DUREE_DEGAGEMENT_MS, mouvement.animation())
}

private fun MapLibreMap.montrerCadre(cadre: Etendue, vue: MapView, densite: Float, zoomPrecis: Double, mouvement: Mouvement) {
    val bornes = LatLngBounds.from(cadre.nord, cadre.est, cadre.sud, cadre.ouest)
    val marge = (MARGE_CADRE_DP * densite).toInt()
    val cote = (COTE_CADRE_DP * densite).toInt()
    // Le bandeau ouvert couvre le haut de la carte.
    val haut = minOf((HAUTEUR_BANDEAU_DP * densite).toInt(), vue.height / 3)
    val camera = getCameraForLatLngBounds(bornes, intArrayOf(cote, haut, cote, marge)) ?: return
    animateCamera(
        CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(camera).zoom(minOf(camera.zoom, zoomPrecis)).build()),
        mouvement.animation(),
    )
}
