package ca.territoirelibre.app.carte

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.Surface
import android.view.ViewConfiguration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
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
import ca.territoirelibre.app.parametres.LocalReglages
import ca.territoirelibre.app.points.Dessin
import ca.territoirelibre.app.points.Repere
import ca.territoirelibre.app.points.ZoneTracee
import ca.territoirelibre.app.position.EtatPosition
import ca.territoirelibre.app.position.Orientation
import ca.territoirelibre.app.position.dernierePosition
import ca.territoirelibre.app.position.suivreOrientation
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.gestures.MoveGestureDetector
import org.maplibre.android.gestures.StandardScaleGestureDetector
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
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
 * [orienter] : faux si le faisceau de la position ne doit pas se voir. [cache] : cadre du panneau opaque posé sur la carte.
 * Les capteurs s'arrêtent dès que rien ne laisse voir le faisceau.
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
    orienter: Boolean = true,
    cache: () -> Rect? = { null },
    demande: DemandeCamera? = null,
    apresCamera: (DemandeCamera) -> Unit = {},
    apercuSeulement: Boolean = false,
) {
    val contexte = LocalContext.current
    val densite = LocalResources.current.displayMetrics.density
    val performance = LocalReglages.current.performance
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
    // Style affiché et ce qui a servi à le construire.
    var charge by remember { mutableStateOf<Pair<Style, ContexteStyle>?>(null) }
    val transition = LocalTransitionCarte.current

    CycleDeVie(vue, avantDestruction = { carte?.let { camera = it.cameraPosition } })
    // Augmenté à chaque mouvement ou changement de taille de la carte, pour savoir si la position est encore à l'écran.
    val deplacements = remember { mutableIntStateOf(0) }
    val gestesActuels by rememberUpdatedState(gestes)
    val contenuActuel by rememberUpdatedState(contenu)
    val cacheActuel by rememberUpdatedState(cache)
    val facultativesActuelles by rememberUpdatedState(facultatives)
    var glissementPoint by remember { mutableStateOf<GlissementPoint?>(null) }
    // Point que le doigt tient, ou nul.
    var tenu by remember { mutableStateOf<Long?>(null) }
    fun Style.poserPoint(reperes: List<Repere>, c: ContexteStyle) {
        tenu = null
        montrerPoints(reperes, c.ecran)
        montrerPointGlisse(null)
        montrerEndroit(contenuActuel.endroit)
    }
    DisposableEffect(vue, carte) {
        val prete = carte
        if (prete != null) {
            val points = GlissementPoint(
                prete, densite, ViewConfiguration.get(contexte).scaledTouchSlop,
                direct = { contenuActuel.reperes.find { it.id == gestesActuels.pointDirect } },
                montrer = { repere ->
                    charge?.let { (style, c) ->
                        if (tenu != repere.id) {
                            tenu = repere.id
                            // Le suivi de la position déplacerait la carte sous le doigt.
                            gestesActuels.deplacer()
                            style.montrerPoints(contenuActuel.reperes.filter { it.id != repere.id }, c.ecran)
                            style.montrerEndroit(null)
                        }
                        style.montrerPointGlisse(repere)
                    }
                },
                abandonner = { charge?.let { (style, c) -> style.poserPoint(contenuActuel.reperes, c) } },
                toucher = { gestesActuels.toucher(Selection.Point(it.id)) },
                terminer = { fini ->
                    charge?.let { (style, c) -> style.poserPoint(contenuActuel.reperes.map { if (it.id == fini.id) fini else it }, c) }
                    gestesActuels.lacherPoint(fini.id, Endroit(fini.latitude, fini.longitude))
                },
            )
            glissementPoint = points
            val coins = Glissement(
                prete, densite, ViewConfiguration.get(contexte).scaledTouchSlop,
                dessin = { contenuActuel.dessin },
                toucher = { endroit, partie -> gestesActuels.dessiner(endroit, partie) },
                glisser = {
                    // Après le geste, le nouvel état du dessin redessine la carte lui-même.
                    if (it != null) prete.style?.montrerDessin(it)
                    gestesActuels.glisser(it)
                },
                terminer = { gestesActuels.finirGlissement(it) },
            )
            vue.setOnTouchListener { v, geste -> coins.onTouch(v, geste) || points.onTouch(v, geste) }
        }
        onDispose { vue.setOnTouchListener(null) }
    }
    LaunchedEffect(vue) {
        vue.getMapAsync { prete ->
            performance.imagesParSeconde?.let(vue::setMaximumFps)
            prete.setMinZoomPreference(ZOOM_MINIMAL)
            if (apercuSeulement) prete.setMaxZoomPreference(ZOOM_MAX_APERCU_SEUL)
            prete.uiSettings.isRotateGesturesEnabled = false
            prete.uiSettings.isTiltGesturesEnabled = false
            prete.addOnCameraIdleListener {
                camera = prete.cameraPosition
                // Un écart ignoré de loin peut se voir de près.
                charge?.let { (style, c) -> if (style.isFullyLoaded) c.position.montrer(style, contenuActuel.position) }
                gestesActuels.reposer(VueActuelle(prete.cameraPosition))
            }
            gestesActuels.reposer(VueActuelle(prete.cameraPosition))
            prete.addOnCameraMoveListener { deplacements.intValue++ }
            vue.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> deplacements.intValue++ }
            prete.ecouterMouvements(mouvement) { gestesActuels.deplacer() }
            prete.addOnMapLongClickListener { touche ->
                // Un doigt gardé trop longtemps sur la carte ne doit pas ajouter un coin.
                if (contenuActuel.dessin == null) {
                    vue.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    val id = if (gestesActuels.pointsDeplacables) prete.reperesTouches(touche, densite).firstOrNull() else null
                    val repere = contenuActuel.reperes.find { it.id == id }
                    if (repere != null) {
                        glissementPoint?.prendre(repere, prete.projection.toScreenLocation(touche))
                        // Le reste du geste appartient au point : la carte ne doit plus l'attendre.
                        val moment = SystemClock.uptimeMillis()
                        val fin = MotionEvent.obtain(moment, moment, MotionEvent.ACTION_CANCEL, 0f, 0f, 0)
                        vue.onTouchEvent(fin)
                        fin.recycle()
                    } else {
                        gestesActuels.toucherLong(touche.versEndroit())
                    }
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
        coroutineScope {
            val c = ContexteStyle(
                contexte, numeroStyle.incrementAndGet(), this, sombre, images, facultatives, contenuActuel.affichage.opacite,
                metresParPoint = prete.projection::getMetersPerPixelAtLatitude,
            )
            prete.setStyle(styleComplet(c.modele(), c, base, territoire, apercuSeulement)) {
                charge = it to c
                for (couche in COUCHES_CARTE) couche.actualiser(it, contenuActuel, c)
                it.montrerOrientation(orientation.value, contenuActuel.position?.position)
            }
            awaitCancellation()
        }
    }
    LaunchedEffect(vue, charge != null) {
        if (charge == null || dessinee) return@LaunchedEffect
        // Une tuile qui tarde ne doit pas cacher la carte longtemps.
        withTimeoutOrNull(DELAI_DESSIN) { vue.attendreDessin() }
        dessinee = true
        transition.image = null
        transition.carte = carte
    }
    DisposableEffect(transition) {
        onDispose { if (transition.carte == carte) transition.carte = null }
    }
    for (couche in COUCHES_CARTE) {
        // Un style remplacé pendant ce temps s'actualise lui-même quand il est prêt.
        LaunchedEffect(couche.donnees(contenu)) {
            charge?.let { (style, c) -> if (style.isFullyLoaded) couche.actualiser(style, contenuActuel, c) }
        }
    }
    // Pas de faisceau sur une position ancienne ou approximative.
    val faisceau = performance.faisceau
    val orientable = faisceau != null && orienter && contenu.position?.actuelle == true
    val cycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(carte, orientable, faisceau, cycle) {
        val prete = carte ?: return@LaunchedEffect
        if (!orientable || faisceau == null) {
            orientation.value = null
            prete.style?.montrerOrientation(null, null)
            return@LaunchedEffect
        }
        cycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            snapshotFlow {
                deplacements.intValue
                val point = contenuActuel.position?.position?.endroit?.versLatLng()?.let(prete.projection::toScreenLocation)
                point != null && faisceauVisible(
                    Offset(point.x, point.y), RAYON_FAISCEAU_DP * densite,
                    Size(vue.width.toFloat(), vue.height.toFloat()), cacheActuel(),
                )
            }.distinctUntilChanged().collectLatest { visible ->
                val orientations = if (visible) {
                    contexte.suivreOrientation { vue.display?.rotation ?: Surface.ROTATION_0 }
                } else {
                    flowOf(null)
                }
                orientations.collect {
                    orientation.value = it
                    prete.style?.montrerOrientation(it, contenuActuel.position?.position)
                    delay(faisceau)
                }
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
