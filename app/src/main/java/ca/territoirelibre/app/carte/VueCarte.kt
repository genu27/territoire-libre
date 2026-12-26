package ca.territoirelibre.app.carte

import android.annotation.SuppressLint
import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.Surface
import android.view.ViewConfiguration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import ca.territoirelibre.app.R
import ca.territoirelibre.app.donnees.Apercu
import ca.territoirelibre.app.donnees.CoucheInstallee
import ca.territoirelibre.app.donnees.MagasinTuiles
import ca.territoirelibre.app.geo.Contour
import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.parametres.Affichage
import ca.territoirelibre.app.points.Dessin
import ca.territoirelibre.app.points.Repere
import ca.territoirelibre.app.points.ZoneTracee
import ca.territoirelibre.app.position.EtatPosition
import ca.territoirelibre.app.position.Orientation
import ca.territoirelibre.app.position.dernierePosition
import ca.territoirelibre.app.position.suivreOrientation
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.gestures.MoveGestureDetector
import org.maplibre.android.gestures.StandardScaleGestureDetector
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

/** Plus loin, le vide au-delà des pôles deviendrait visible. */
private const val ZOOM_MINIMAL = 3.0

/** Quand l'aperçu est la seule carte permise : plus près, elle serait vide. */
private const val ZOOM_MAX_APERCU_SEUL = 10.0

/** Ce que la carte montre par-dessus la carte de base. [endroit] y place un repère. */
class ContenuCarte(
    val affichage: Affichage,
    val position: EtatPosition.Connue? = null,
    /** Territoires à faire ressortir. */
    val contours: List<Contour> = emptyList(),
    val endroit: Endroit? = null,
    val reperes: List<Repere> = emptyList(),
    val zones: List<ZoneTracee> = emptyList(),
    /** Tant qu'il n'est pas nul, rien d'autre ne peut être touché. */
    val dessin: Dessin? = null,
)

/**
 * Carte MapLibre, sans aucun accès au réseau : tuiles, polices et icônes sont sur l'appareil.
 * Là où aucune région n'est installée, elle montre l'[Apercu] inclus dans l'application.
 * [images] contient les fichiers satellites à afficher; vide pour la carte standard.
 * [facultatives] : couches facultatives installées, que l'affichage de [contenu] montre ou cache.
 * Elle s'ouvre à la dernière position connue de l'appareil, ou de Montréal à Québec, puis répond aux [demande]s et suit
 * la position tant que [suivre] est vrai. [apercuSeulement] : ignore les régions installées et le territoire, pour qui
 * n'a pas accepté les conditions.
 */
// Le toucher sans mouvement passe par [Glissement], qui n'a pas besoin de performClick.
@SuppressLint("ClickableViewAccessibility")
@Composable
fun VueCarte(
    base: MagasinTuiles,
    territoire: MagasinTuiles,
    sombre: Boolean,
    contenu: ContenuCarte,
    modifier: Modifier = Modifier,
    facultatives: List<CoucheInstallee> = emptyList(),
    images: List<File> = emptyList(),
    gestes: GestesCarte = GestesCarte(),
    suivre: Boolean = false,
    demande: DemandeCamera? = null,
    apresCamera: (DemandeCamera) -> Unit = {},
    apercuSeulement: Boolean = false,
) {
    val contexte = LocalContext.current
    val densite = LocalResources.current.displayMetrics.density
    val regions by base.regions.collectAsState()
    val sansRegion = apercuSeulement || regions.isNullOrEmpty()
    val zoomPrecis = zoomPrecis(sansRegion, images.isNotEmpty())
    // Conservée pendant une rotation et quand un autre écran remplace la carte.
    var camera by rememberSaveable {
        mutableStateOf(contexte.dernierePosition()?.let { cameraSur(it, zoomPrecis) } ?: CAMERA_INITIALE)
    }
    var carte by remember { mutableStateOf<MapLibreMap?>(null) }
    val vue = remember { creerVue(contexte, camera) }
    val mouvement = remember { Mouvement() }
    // Vrai dès que la carte est entièrement dessinée une première fois. Avant, [FondCarte] la couvre.
    var dessinee by remember { mutableStateOf(false) }
    var styleCharge by remember { mutableStateOf(false) }
    val transition = LocalTransitionCarte.current

    CycleDeVie(vue, avantDestruction = { carte?.let { camera = it.cameraPosition } })
    val gestesActuels by rememberUpdatedState(gestes)
    val contenuActuel by rememberUpdatedState(contenu)
    val facultativesActuelles by rememberUpdatedState(facultatives)
    DisposableEffect(vue, carte) {
        val prete = carte
        if (prete != null) {
            vue.setOnTouchListener(
                Glissement(
                    prete, densite, ViewConfiguration.get(contexte).scaledTouchSlop,
                    dessin = { contenuActuel.dessin },
                    toucher = { endroit, partie -> gestesActuels.dessiner(endroit, partie) },
                    glisser = {
                        // Après le geste, le nouvel état du dessin redessine la carte lui-même.
                        if (it != null) prete.style?.montrerDessin(it)
                        gestesActuels.glisser(it)
                    },
                    terminer = { gestesActuels.finirGlissement(it) },
                ),
            )
        }
        onDispose { vue.setOnTouchListener(null) }
    }
    LaunchedEffect(vue) {
        vue.getMapAsync { prete ->
            prete.setMinZoomPreference(ZOOM_MINIMAL)
            if (apercuSeulement) prete.setMaxZoomPreference(ZOOM_MAX_APERCU_SEUL)
            prete.uiSettings.isRotateGesturesEnabled = false
            prete.uiSettings.isTiltGesturesEnabled = false
            prete.addOnCameraIdleListener {
                camera = prete.cameraPosition
                gestesActuels.reposer(VueActuelle(prete.cameraPosition))
            }
            gestesActuels.reposer(VueActuelle(prete.cameraPosition))
            prete.ecouterMouvements(mouvement) { gestesActuels.deplacer() }
            prete.addOnMapLongClickListener { touche ->
                // Un doigt gardé trop longtemps sur la carte ne doit pas ajouter un coin.
                if (contenuActuel.dessin == null) {
                    vue.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    gestesActuels.toucherLong(touche.versEndroit())
                }
                true
            }
            prete.addOnMapClickListener { touche ->
                val dessin = contenuActuel.dessin
                if (dessin != null) {
                    gestesActuels.dessiner(touche.versEndroit(), prete.partieTouchee(touche, dessin, densite))
                } else {
                    gestesActuels.toucher(
                        prete.selectionSous(touche, densite, gestesActuels.objetsTouchables, facultativesActuelles),
                    )
                }
                true
            }
            carte = prete
        }
    }
    val regionsTerritoire by territoire.regions.collectAsState()
    // Lue seulement par les effets : elle change trop souvent pour recomposer l'écran.
    val orientation = remember { mutableStateOf<Orientation?>(null) }
    val numeroStyle = remember { AtomicInteger() }
    LaunchedEffect(carte, regions, regionsTerritoire, facultatives, images, sombre) {
        val prete = carte ?: return@LaunchedEffect
        val c = ContexteStyle(
            contexte, numeroStyle.incrementAndGet(), sombre, images, facultatives, contenuActuel.affichage.opacite,
        )
        val modele = c.modele()
        coroutineScope {
            prete.setStyle(styleComplet(modele, c, this, base, territoire, apercuSeulement)) {
                styleCharge = true
                it.appliquer(contenuActuel.affichage, c.satellite)
                it.appliquerStatut(contenuActuel.affichage, c.satellite)
                it.appliquerMunicipal(contenuActuel.affichage)
                it.appliquerFacultatives(contenuActuel.affichage, facultatives)
                it.montrerContours(contenuActuel.contours)
                it.montrerZones(contenuActuel.zones)
                it.montrerPoints(contenuActuel.reperes)
                it.montrerDessin(contenuActuel.dessin)
                it.montrerEndroit(contenuActuel.endroit)
                it.montrerPosition(contenuActuel.position)
                it.montrerOrientation(orientation.value, contenuActuel.position?.position)
            }
            awaitCancellation()
        }
    }
    LaunchedEffect(vue, styleCharge) {
        if (!styleCharge || dessinee) return@LaunchedEffect
        // Une tuile qui tarde ne doit pas cacher la carte longtemps.
        withTimeoutOrNull(DELAI_DESSIN) { vue.attendreDessin() }
        dessinee = true
        transition.image = null
        transition.carte = carte
    }
    DisposableEffect(transition) {
        onDispose { if (transition.carte == carte) transition.carte = null }
    }
    LaunchedEffect(carte, contenu.affichage) {
        carte?.style?.appliquer(contenu.affichage, images.isNotEmpty())
        carte?.style?.appliquerStatut(contenu.affichage, images.isNotEmpty())
        carte?.style?.appliquerMunicipal(contenu.affichage)
        carte?.style?.appliquerFacultatives(contenu.affichage, facultatives)
    }
    LaunchedEffect(carte, contenu.contours) { carte?.style?.montrerContours(contenu.contours) }
    LaunchedEffect(carte, contenu.reperes) { carte?.style?.montrerPoints(contenu.reperes) }
    LaunchedEffect(carte, contenu.zones) { carte?.style?.montrerZones(contenu.zones) }
    LaunchedEffect(carte, contenu.dessin) { carte?.style?.montrerDessin(contenu.dessin) }
    LaunchedEffect(carte, contenu.endroit) { carte?.style?.montrerEndroit(contenu.endroit) }
    LaunchedEffect(carte, contenu.position) { carte?.style?.montrerPosition(contenu.position) }
    // Pas de faisceau sur une position ancienne ou approximative.
    val orientable = contenu.position?.actuelle == true
    val cycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(carte, orientable, cycle) {
        val prete = carte ?: return@LaunchedEffect
        if (!orientable) {
            orientation.value = null
            prete.style?.montrerOrientation(null, null)
            return@LaunchedEffect
        }
        cycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            contexte.suivreOrientation { vue.display?.rotation ?: Surface.ROTATION_0 }.collect {
                orientation.value = it
                prete.style?.montrerOrientation(it, contenuActuel.position?.position)
            }
        }
    }
    DeplacerCamera(carte, vue, mouvement, zoomPrecis, sansRegion, contenu.position, suivre, demande, apresCamera)

    val description = stringResource(R.string.carte_description)
    Box(modifier) {
        AndroidView(factory = { vue }, modifier = Modifier.fillMaxSize(), update = { it.contentDescription = description })
        if (!dessinee) FondCarte()
    }
}

private const val DELAI_DESSIN = 1_500L

/** Attend une image où toutes les tuiles visibles sont dessinées. */
private suspend fun MapView.attendreDessin() = suspendCancellableCoroutine { suite ->
    val ecouteur = object : MapView.OnDidFinishRenderingFrameListener {
        override fun onDidFinishRenderingFrame(complete: Boolean, preparation: Double, dessin: Double) {
            if (!complete) return
            removeOnDidFinishRenderingFrameListener(this)
            if (suite.isActive) suite.resume(Unit)
        }
    }
    addOnDidFinishRenderingFrameListener(ecouteur)
    suite.invokeOnCancellation { post { removeOnDidFinishRenderingFrameListener(ecouteur) } }
}

private fun creerVue(contexte: Context, camera: CameraPosition): MapView {
    MapLibre.getInstance(contexte)
    // Les mentions de source sont affichées par EcranCarte.
    val options = MapLibreMapOptions.createFromAttributes(contexte)
        .camera(camera)
        .logoEnabled(false)
        .attributionEnabled(false)
        .compassEnabled(false)
    return MapView(contexte, options).apply { onCreate(null) }
}

/** Transmet à la vue le cycle de vie de l'écran, puis la détruit quand elle quitte la composition. */
@Composable
private fun CycleDeVie(vue: MapView, avantDestruction: () -> Unit) {
    val cycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(vue, cycle) {
        val observateur = LifecycleEventObserver { _, evenement ->
            when (evenement) {
                Lifecycle.Event.ON_START -> vue.onStart()
                Lifecycle.Event.ON_RESUME -> vue.onResume()
                Lifecycle.Event.ON_PAUSE -> vue.onPause()
                Lifecycle.Event.ON_STOP -> vue.onStop()
                else -> Unit
            }
        }
        cycle.addObserver(observateur)
        onDispose {
            avantDestruction()
            cycle.removeObserver(observateur)
            if (cycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) vue.onPause()
            if (cycle.currentState.isAtLeast(Lifecycle.State.STARTED)) vue.onStop()
            vue.onDestroy()
        }
    }
}

/** [deplacer] : appelé pendant qu'un seul doigt bouge la carte. */
private fun MapLibreMap.ecouterMouvements(mouvement: Mouvement, deplacer: () -> Unit) {
    addOnMoveListener(object : MapLibreMap.OnMoveListener {
        override fun onMoveBegin(detecteur: MoveGestureDetector) = onMove(detecteur)
        override fun onMove(detecteur: MoveGestureDetector) {
            if (detecteur.pointersCount == 1) deplacer()
        }
        override fun onMoveEnd(detecteur: MoveGestureDetector) = Unit
    })
    addOnScaleListener(object : MapLibreMap.OnScaleListener {
        override fun onScaleBegin(detecteur: StandardScaleGestureDetector) {
            mouvement.zoom = true
        }
        override fun onScale(detecteur: StandardScaleGestureDetector) = Unit
        override fun onScaleEnd(detecteur: StandardScaleGestureDetector) {
            mouvement.zoom = false
        }
    })
}
