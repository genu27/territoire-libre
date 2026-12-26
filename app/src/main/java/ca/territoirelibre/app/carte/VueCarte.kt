package ca.territoirelibre.app.carte

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PointF
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.Surface
import android.view.View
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
import ca.territoirelibre.app.geo.Etendue
import ca.territoirelibre.app.parametres.Affichage
import ca.territoirelibre.app.points.Dessin
import ca.territoirelibre.app.points.PartieTouchee
import ca.territoirelibre.app.points.Repere
import ca.territoirelibre.app.points.ZoneTracee
import ca.territoirelibre.app.position.EtatPosition
import ca.territoirelibre.app.position.Orientation
import ca.territoirelibre.app.position.PRECISION_FAIBLE
import ca.territoirelibre.app.position.Position
import ca.territoirelibre.app.position.dernierePosition
import ca.territoirelibre.app.position.suivreOrientation
import ca.territoirelibre.app.territoire.ObjetTouche
import ca.territoirelibre.app.territoire.ProprieteMunicipale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.gestures.MoveGestureDetector
import org.maplibre.android.gestures.StandardScaleGestureDetector
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.PropertyFactory.rasterBrightnessMin
import org.maplibre.android.style.layers.PropertyFactory.rasterContrast
import org.maplibre.android.style.layers.PropertyFactory.rasterSaturation
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.sources.CustomVectorSource
import org.maplibre.android.style.sources.CustomVectorTileProvider
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.sources.TileData
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.math.hypot

/** De Montréal à Québec, tant que la position est inconnue. De plus loin, les couches deviennent illisibles. */
private val CAMERA_INITIALE = CameraPosition.Builder().target(LatLng(46.8, -72.45)).zoom(6.5).build()

private const val ZOOM_MAX_TUILES = 15

/** Plus loin, le vide au-delà des pôles deviendrait visible. */
private const val ZOOM_MINIMAL = 3.0

private const val ZOOM_MIN_TERRITOIRE = 4
private const val ZOOM_MAX_TERRITOIRE = 13

/** Dernier zoom des tuiles d'[Apercu], puis dernier zoom où celles du territoire peuvent être agrandies. */
private const val ZOOM_APERCU = 6
private const val ZOOM_APERCU_AGRANDI = 9

/** À partir de ce zoom, les couches du territoire ne s'affichent que dans les régions installées. */
const val ZOOM_DETAIL_TERRITOIRE = ZOOM_APERCU_AGRANDI + 1.0

private const val ZOOM_POSITION = 14.0

/** Part de la hauteur de la carte. */
private const val DECALAGE_CIBLE = 0.25f

/** L'imagerie s'arrête à 10 m par pixel : plus près, elle devient floue. */
private const val ZOOM_POSITION_SATELLITE = 13.0

/** Pour une position approximative, dont le cercle couvre quelques kilomètres. */
private const val ZOOM_POSITION_IMPRECISE = 11.0

/** Sans région installée, l'aperçu ne montre presque rien de plus près. */
private const val ZOOM_POSITION_APERCU = 8.0

/** Quand l'aperçu est la seule carte permise : plus près, elle serait vide. */
private const val ZOOM_MAX_APERCU_SEUL = 10.0

/** Écart toléré entre la position et le centre pendant le suivi. */
private const val RAYON_SUIVI_DP = 8
private const val DUREE_SUIVI_MS = 800

private const val MARGE_CADRE_DP = 32

/** Les boutons couvrent les deux côtés du bas de la carte. */
private const val COTE_CADRE_DP = 80
private const val HAUTEUR_BANDEAU_DP = 260

/** Rayon du doigt : la moitié d'une cible tactile de 48 dp. */
private const val RAYON_TOUCHER_DP = 24

/** Taille d'une image de `outils/paquets/satellite.py`. */
private const val COTE_IMAGE = 256

/**
 * Carte MapLibre, sans aucun accès au réseau : tuiles, polices et icônes sont sur l'appareil.
 * Là où aucune région n'est installée, elle montre l'[Apercu] inclus dans l'application.
 * [images] contient les fichiers satellites à afficher; vide pour la carte standard.
 * [facultatives] : couches facultatives installées, que [affichage] montre ou cache.
 * [auToucher] reçoit l'endroit touché, le rayon du doigt en mètres et les objets des couches facultatives sous le doigt;
 * [endroit] y place un repère.
 * [reperes] : points d'intérêt à dessiner. [auToucherRepere] reçoit le numéro de celui qui est touché,
 * et [auToucherPropriete] la propriété municipale touchée, sauf si [reperesTouchables] est faux.
 * [zones] : zones de l'utilisateur. [auToucherZone] reçoit le numéro de celle dont le contour ou le nom est touché.
 * Tant que [dessin] n'est pas nul, [auDessiner] reçoit chaque toucher et la partie du dessin qui est sous le doigt;
 * rien d'autre ne peut alors être touché. Pendant qu'un coin glisse, [auGlisser] reçoit chaque état provisoire, puis nul
 * à la fin du geste; [apresGlissement] reçoit le résultat.
 * [auToucherLong] reçoit l'endroit où le doigt est resté appuyé.
 * [cible] : point d'intérêt où se rendre une fois, avant d'appeler [apresCible].
 * [contours] : territoires à faire ressortir. [cadre] : étendue à montrer en entier, avant d'appeler [apresCadre].
 * Elle s'ouvre à la dernière position connue de l'appareil, ou de Montréal à Québec.
 * Tant que [suivre] est vrai, la carte reste centrée sur [position], sans changer le zoom choisi. [auDeplacement] est
 * appelé quand un doigt déplace la carte, mais pas quand deux doigts changent le zoom. [auRepos] reçoit la vue
 * à l'ouverture, puis chaque fois que la carte s'arrête.
 * [apercuSeulement] : ignore les régions installées et le territoire, pour qui n'a pas accepté les conditions.
 * Tant que [centrer] est vrai, la carte se centre sur [position] dès qu'elle est connue, puis appelle [apresCentrage].
 */
// Le toucher sans mouvement passe par [Glissement], qui n'a pas besoin de performClick.
@SuppressLint("ClickableViewAccessibility")
@Composable
fun VueCarte(
    base: MagasinTuiles,
    territoire: MagasinTuiles,
    facultatives: List<CoucheInstallee>,
    images: List<File>,
    affichage: Affichage,
    sombre: Boolean,
    position: EtatPosition.Connue?,
    centrer: Boolean,
    apresCentrage: () -> Unit,
    suivre: Boolean,
    auDeplacement: () -> Unit,
    auRepos: (VueActuelle) -> Unit,
    contours: List<Contour>,
    cadre: Etendue?,
    apresCadre: () -> Unit,
    endroit: Endroit?,
    auToucher: (Endroit, Double, List<ObjetTouche>) -> Unit,
    reperes: List<Repere>,
    reperesTouchables: Boolean,
    auToucherRepere: (Long) -> Unit,
    auToucherPropriete: (ProprieteMunicipale) -> Unit,
    auToucherLong: (Endroit) -> Unit,
    cible: Endroit?,
    /** Zoom à cet endroit, ou nul pour s'approcher comme pour un point. */
    zoomCible: Double?,
    apresCible: () -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    apercuSeulement: Boolean = false,
    zones: List<ZoneTracee> = emptyList(),
    auToucherZone: (Long) -> Unit = {},
    dessin: Dessin? = null,
    auDessiner: (Endroit, PartieTouchee?) -> Unit = { _, _ -> },
    auGlisser: (Dessin?) -> Unit = {},
    apresGlissement: (Dessin) -> Unit = {},
) {
    val contexte = LocalContext.current
    val ressources = LocalResources.current
    val regions by base.regions.collectAsState()
    val sansRegion = apercuSeulement || regions.isNullOrEmpty()
    val zoomPrecis = when {
        sansRegion -> ZOOM_POSITION_APERCU
        images.isEmpty() -> ZOOM_POSITION
        else -> ZOOM_POSITION_SATELLITE
    }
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
    // Au premier suivi, la carte s'approche. Ensuite, le zoom appartient à l'utilisateur.
    // Elle s'approche de nouveau quand la première région est installée.
    var approchee by rememberSaveable(sansRegion) { mutableStateOf(false) }

    CycleDeVie(vue, avantDestruction = { carte?.let { camera = it.cameraPosition } })
    val facultativesActuelles by rememberUpdatedState(facultatives)
    val auReposActuel by rememberUpdatedState(auRepos)
    val auDeplacementActuel by rememberUpdatedState(auDeplacement)
    val auToucherActuel by rememberUpdatedState(auToucher)
    val auToucherRepereActuel by rememberUpdatedState(auToucherRepere)
    val auToucherProprieteActuel by rememberUpdatedState(auToucherPropriete)
    val reperesTouchablesActuel by rememberUpdatedState(reperesTouchables)
    val auToucherLongActuel by rememberUpdatedState(auToucherLong)
    val auToucherZoneActuel by rememberUpdatedState(auToucherZone)
    val dessinActuel by rememberUpdatedState(dessin)
    val auDessinerActuel by rememberUpdatedState(auDessiner)
    val auGlisserActuel by rememberUpdatedState(auGlisser)
    val apresGlissementActuel by rememberUpdatedState(apresGlissement)
    DisposableEffect(vue, carte) {
        val prete = carte
        if (prete != null) {
            vue.setOnTouchListener(
                Glissement(
                    prete, ressources.displayMetrics.density, ViewConfiguration.get(contexte).scaledTouchSlop,
                    dessin = { dessinActuel },
                    toucher = { endroit, partie -> auDessinerActuel(endroit, partie) },
                    glisser = {
                        // Après le geste, le nouvel état du dessin redessine la carte lui-même.
                        if (it != null) prete.style?.montrerDessin(it)
                        auGlisserActuel(it)
                    },
                    terminer = { apresGlissementActuel(it) },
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
                auReposActuel(VueActuelle(prete.cameraPosition))
            }
            auReposActuel(VueActuelle(prete.cameraPosition))
            prete.addOnMoveListener(object : MapLibreMap.OnMoveListener {
                override fun onMoveBegin(detecteur: MoveGestureDetector) = onMove(detecteur)
                override fun onMove(detecteur: MoveGestureDetector) {
                    if (detecteur.pointersCount == 1) auDeplacementActuel()
                }
                override fun onMoveEnd(detecteur: MoveGestureDetector) = Unit
            })
            prete.addOnScaleListener(object : MapLibreMap.OnScaleListener {
                override fun onScaleBegin(detecteur: StandardScaleGestureDetector) {
                    mouvement.zoom = true
                }
                override fun onScale(detecteur: StandardScaleGestureDetector) = Unit
                override fun onScaleEnd(detecteur: StandardScaleGestureDetector) {
                    mouvement.zoom = false
                }
            })
            prete.addOnMapLongClickListener { touche ->
                // Un doigt gardé trop longtemps sur la carte ne doit pas ajouter un coin.
                if (dessinActuel != null) return@addOnMapLongClickListener true
                vue.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                auToucherLongActuel(touche.versEndroit())
                true
            }
            prete.addOnMapClickListener { touche ->
                val enCours = dessinActuel
                if (enCours != null) {
                    val partie = prete.partieTouchee(touche, enCours, ressources.displayMetrics.density)
                    auDessinerActuel(touche.versEndroit(), partie)
                    return@addOnMapClickListener true
                }
                val repere = if (reperesTouchablesActuel) {
                    prete.repereTouche(touche, ressources.displayMetrics.density)
                } else {
                    null
                }
                if (repere != null) {
                    auToucherRepereActuel(repere)
                    return@addOnMapClickListener true
                }
                val propriete = if (reperesTouchablesActuel) {
                    prete.proprieteTouchee(touche, ressources.displayMetrics.density)
                } else {
                    null
                }
                if (propriete != null) {
                    auToucherProprieteActuel(propriete)
                    return@addOnMapClickListener true
                }
                val zone = if (reperesTouchablesActuel) {
                    prete.zoneTouchee(touche, ressources.displayMetrics.density)
                } else {
                    null
                }
                if (zone != null) {
                    auToucherZoneActuel(zone)
                    return@addOnMapClickListener true
                }
                val bord = prete.projection.toScreenLocation(touche)
                bord.x += RAYON_TOUCHER_DP * ressources.displayMetrics.density
                val objets = prete.objetsTouches(touche, ressources.displayMetrics.density, facultativesActuelles)
                auToucherActuel(touche.versEndroit(), touche.distanceTo(prete.projection.fromScreenLocation(bord)), objets)
                true
            }
            carte = prete
        }
    }
    val regionsTerritoire by territoire.regions.collectAsState()
    val affichageActuel by rememberUpdatedState(affichage)
    val positionActuelle by rememberUpdatedState(position)
    val contoursActuels by rememberUpdatedState(contours)
    val endroitActuel by rememberUpdatedState(endroit)
    val reperesActuels by rememberUpdatedState(reperes)
    val zonesActuelles by rememberUpdatedState(zones)
    // Lue seulement par les effets : elle change trop souvent pour recomposer l'écran.
    val orientation = remember { mutableStateOf<Orientation?>(null) }
    val numeroStyle = remember { AtomicInteger() }
    LaunchedEffect(carte, regions, regionsTerritoire, facultatives, images, sombre) {
        val prete = carte ?: return@LaunchedEffect
        // Nom unique à chaque style : MapLibre 13.8 confond deux sources du même nom et garderait
        // les tuiles de la précédente, sans jamais en demander à la nouvelle.
        val numero = numeroStyle.incrementAndGet()
        val source = "base-$numero"
        val sourceTerritoire = "territoire-$numero"
        val satellite = images.isNotEmpty()
        val json = withContext(Dispatchers.IO) {
            val modele = contexte.assets.open("style.json").bufferedReader().use { it.readText() }
            construireStyle(modele, sombre, satellite, source)
        }
        // Les lectures se terminent sur le fil principal et s'arrêtent avec cet effet : une tuile
        // en retard n'atteint donc jamais une source que MapLibre a déjà détruite.
        coroutineScope {
            val style = Style.Builder()
                .fromJson(json)
                .withSource(
                    CustomVectorSource(
                        source,
                        FournisseurBase(base.takeUnless { apercuSeulement }, Apercu.carteDeBase(contexte.assets)),
                        this, 0, ZOOM_MAX_TUILES,
                    ),
                )
                .withSource(
                    CustomVectorSource(
                        sourceTerritoire,
                        if (apercuSeulement) {
                            FournisseurVide
                        } else {
                            FournisseurTerritoire(territoire, Apercu.territoire(contexte.assets))
                        },
                        this,
                        ZOOM_MIN_TERRITOIRE, ZOOM_MAX_TERRITOIRE,
                    ),
                )
                .withImage("sommet", ressources.getDrawable(R.drawable.ic_carte_sommet, null))
                .withImage("camping", ressources.getDrawable(R.drawable.ic_carte_camping, null))
            // L'imagerie couvre les surfaces de la carte standard, qui reste visible là où elle manque.
            for (image in images) {
                val nom = "${image.name}-$numero"
                style.withSource(RasterSource(nom, "pmtiles://file://${image.path}", COTE_IMAGE))
                // Appliqués à l'affichage : les mêmes effets doubleraient la taille des fichiers.
                val couche = RasterLayer(nom, nom).withProperties(
                    rasterContrast(0.2f), rasterSaturation(0.25f), rasterBrightnessMin(0.07f),
                )
                style.withLayerBelow(couche, COUCHE_AU_DESSUS)
            }
            style.avecStatut(sourceTerritoire, satellite, affichageActuel.opacite)
            style.avecTerritoire(
                sourceTerritoire, satellite, affichageActuel.opacite, sombre || satellite, ressources.displayMetrics,
            )
            // Les points passent par-dessus les lignes, et les lignes par-dessus les surfaces.
            for ((definition) in facultatives.sortedBy { it.definition.geometrie }) {
                val nom = "${definition.couche.id}-$numero"
                style.withSource(
                    CustomVectorSource(
                        nom,
                        FournisseurFacultatif(MagasinTuiles.facultative(contexte, definition.couche)),
                        this, definition.zoomMin, definition.zoomMax,
                    ),
                )
                style.avecFacultative(definition, nom, sombre || satellite, ressources.displayMetrics)
            }
            style.avecContours(sourceTerritoire)
            style.avecZones(sombre || satellite)
            style.avecMunicipal(sourceTerritoire)
            style.avecPoints(sombre || satellite, ressources.displayMetrics)
            style.avecDessin()
            style.avecEndroit()
            style.avecPosition(ressources.displayMetrics)
            prete.setStyle(style) {
                styleCharge = true
                it.appliquer(affichageActuel, satellite)
                it.appliquerStatut(affichageActuel, satellite)
                it.appliquerMunicipal(affichageActuel)
                it.appliquerFacultatives(affichageActuel, facultatives)
                it.montrerContours(contoursActuels)
                it.montrerZones(zonesActuelles)
                it.montrerPoints(reperesActuels)
                it.montrerDessin(dessinActuel)
                it.montrerEndroit(endroitActuel)
                it.montrerPosition(positionActuelle)
                it.montrerOrientation(orientation.value, positionActuelle?.position)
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
    LaunchedEffect(carte, affichage) {
        carte?.style?.appliquer(affichage, images.isNotEmpty())
        carte?.style?.appliquerStatut(affichage, images.isNotEmpty())
        carte?.style?.appliquerMunicipal(affichage)
        carte?.style?.appliquerFacultatives(affichage, facultatives)
    }
    LaunchedEffect(carte, contours) { carte?.style?.montrerContours(contours) }
    LaunchedEffect(carte, reperes) { carte?.style?.montrerPoints(reperes) }
    LaunchedEffect(carte, zones) { carte?.style?.montrerZones(zones) }
    LaunchedEffect(carte, dessin) { carte?.style?.montrerDessin(dessin) }
    LaunchedEffect(carte, endroit) { carte?.style?.montrerEndroit(endroit) }
    LaunchedEffect(carte, position) { carte?.style?.montrerPosition(position) }
    // Pas de faisceau sur une position ancienne ou approximative.
    val orientable = position?.actuelle == true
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
                prete.style?.montrerOrientation(it, positionActuelle?.position)
            }
        }
    }
    LaunchedEffect(carte, position, centrer, suivre) {
        val prete = carte
        if (!(centrer || suivre) || prete == null || position == null) return@LaunchedEffect
        if (!centrer && approchee) {
            val ecart = RAYON_SUIVI_DP * ressources.displayMetrics.density
            if (!mouvement.enCours) prete.suivre(position.position.endroit.versLatLng(), vue, ecart)
            return@LaunchedEffect
        }
        approchee = true
        val but = cameraSur(position.position, zoomPrecis)
        prete.animateCamera(
            CameraUpdateFactory.newLatLngZoom(but.target!!, maxOf(but.zoom, prete.cameraPosition.zoom)),
            mouvement.animation(),
        )
        if (centrer) apresCentrage()
    }
    LaunchedEffect(carte, cible) {
        val prete = carte
        if (cible == null || prete == null) return@LaunchedEffect
        val zoom = zoomCible?.let { minOf(it, zoomPrecis) } ?: maxOf(zoomPrecis, prete.cameraPosition.zoom)
        // Un cadre montré auparavant a pu laisser ses marges.
        val camera = CameraPosition.Builder().target(cible.versLatLng()).zoom(zoom).padding(0.0, 0.0, 0.0, 0.0).build()
        prete.moveCamera(CameraUpdateFactory.newCameraPosition(camera))
        // La fiche couvre le haut de la carte : le repère doit rester visible dessous.
        prete.scrollBy(0f, vue.height * DECALAGE_CIBLE)
        apresCible()
    }

    LaunchedEffect(carte, cadre) {
        val prete = carte
        if (cadre == null || prete == null) return@LaunchedEffect
        val bornes = LatLngBounds.from(cadre.nord, cadre.est, cadre.sud, cadre.ouest)
        val marge = (MARGE_CADRE_DP * ressources.displayMetrics.density).toInt()
        val cote = (COTE_CADRE_DP * ressources.displayMetrics.density).toInt()
        // Le bandeau ouvert couvre le haut de la carte.
        val haut = minOf((HAUTEUR_BANDEAU_DP * ressources.displayMetrics.density).toInt(), vue.height / 3)
        val camera = prete.getCameraForLatLngBounds(bornes, intArrayOf(cote, haut, cote, marge))
        if (camera != null) {
            val zoom = minOf(camera.zoom, zoomPrecis)
            prete.animateCamera(
                CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(camera).zoom(zoom).build()),
                mouvement.animation(),
            )
        }
        apresCadre()
    }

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

/** Ce que la carte montre quand elle s'arrête. */
data class VueActuelle(val centre: Endroit, val zoom: Double) {
    internal constructor(camera: CameraPosition) : this(camera.target!!.versEndroit(), camera.zoom)
}

/** La carte peut donner une longitude hors de ±180° après un tour du monde. */
internal fun LatLng.versEndroit() = wrap().let { Endroit(it.latitude, it.longitude) }

internal fun Endroit.versLatLng() = LatLng(latitude, longitude)

/** Ce qui déplace déjà la carte : le suivi attend son tour. */
private class Mouvement {
    var zoom = false
    private var animation: Any? = null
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

/**
 * Fait glisser les coins du dessin. Le geste n'est pris que s'il commence sur un coin ou le milieu d'un côté : ailleurs,
 * la carte se déplace comme d'habitude. Un geste sans mouvement reste un toucher.
 */
private class Glissement(
    private val carte: MapLibreMap,
    private val densite: Float,
    private val seuil: Int,
    private val dessin: () -> Dessin?,
    private val toucher: (Endroit, PartieTouchee) -> Unit,
    private val glisser: (Dessin?) -> Unit,
    private val terminer: (Dessin) -> Unit,
) : View.OnTouchListener {
    private var depart: Dessin? = null
    private var partie = PartieTouchee(0)
    private var debut = PointF()

    /** Du doigt au centre du coin, pour que celui-ci ne saute pas sous le doigt. */
    private var ecart = PointF()
    private var resultat: Dessin? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouch(vue: View, geste: MotionEvent): Boolean {
        if (geste.actionMasked == MotionEvent.ACTION_DOWN) {
            depart = null
            resultat = null
            val actuel = dessin() ?: return false
            debut = PointF(geste.x, geste.y)
            partie = carte.partieTouchee(carte.projection.fromScreenLocation(debut), actuel, densite) ?: return false
            val sommet = if (partie.milieu) actuel.milieu(partie.rang) else actuel.coins[partie.rang]
            val centre = carte.projection.toScreenLocation(sommet.versLatLng())
            ecart = PointF(centre.x - debut.x, centre.y - debut.y)
            depart = actuel
            return true
        }
        val origine = depart ?: return false
        when (geste.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (resultat == null && hypot(geste.x - debut.x, geste.y - debut.y) < seuil) return true
                val endroit = carte.projection.fromScreenLocation(PointF(geste.x + ecart.x, geste.y + ecart.y)).versEndroit()
                resultat = origine.glisser(partie, endroit).also(glisser)
            }
            MotionEvent.ACTION_UP -> {
                val fini = resultat
                depart = null
                if (fini == null) {
                    toucher(carte.projection.fromScreenLocation(debut).versEndroit(), partie)
                } else {
                    terminer(fini.copy(choisi = null))
                    glisser(null)
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                depart = null
                if (resultat != null) {
                    glisser(origine)
                    glisser(null)
                }
            }
        }
        return true
    }
}

/** Ramène [position] au centre si elle s'en écarte de plus de [ecart] pixels : le GPS bouge un peu même à l'arrêt. */
private fun MapLibreMap.suivre(position: LatLng, vue: MapView, ecart: Float) {
    val point = projection.toScreenLocation(position)
    if (hypot(point.x - vue.width / 2f, point.y - vue.height / 2f) < ecart) return
    easeCamera(CameraUpdateFactory.newLatLng(position), DUREE_SUIVI_MS)
}

private class FournisseurBase(
    private val magasin: MagasinTuiles?,
    private val apercu: Apercu,
) : CustomVectorTileProvider {
    /**
     * Une erreur, contrairement à une tuile vide, amène MapLibre à agrandir la tuile d'un zoom inférieur.
     * C'est ce qui affiche le Nord-du-Québec aux zooms 14 et 15, et l'aperçu autour des régions installées.
     * Une tuile vide y laisserait un grand rectangle gris.
     */
    override suspend fun fetchTile(z: Int, x: Int, y: Int): TileData =
        TileData.Mvt(magasin?.lire(z, x, y) ?: apercu.lire(z, x, y) ?: throw TuileAbsente())
}

private object FournisseurVide : CustomVectorTileProvider {
    override suspend fun fetchTile(z: Int, x: Int, y: Int): TileData = TileData.Mvt(ByteArray(0))
}

/**
 * L'aperçu est agrandi un peu, comme pour la carte de base. Plus près, une tuile absente reste vide : ses limites,
 * décalées de plusieurs centaines de mètres, feraient passer un terrain privé pour public.
 */
private class FournisseurTerritoire(
    private val magasin: MagasinTuiles,
    private val apercu: Apercu,
) : CustomVectorTileProvider {
    override suspend fun fetchTile(z: Int, x: Int, y: Int): TileData {
        val tuile = magasin.lire(z, x, y) ?: apercu.lire(z, x, y)
        if (tuile == null && z in ZOOM_APERCU + 1..ZOOM_APERCU_AGRANDI) throw TuileAbsente()
        return TileData.Mvt(tuile ?: ByteArray(0))
    }
}

private class FournisseurFacultatif(private val magasin: MagasinTuiles) : CustomVectorTileProvider {
    override suspend fun fetchTile(z: Int, x: Int, y: Int): TileData = TileData.Mvt(magasin.lire(z, x, y) ?: ByteArray(0))
}

private fun cameraSur(position: Position, zoomPrecis: Double): CameraPosition {
    val imprecise = (position.precision ?: 0f) > PRECISION_FAIBLE
    return CameraPosition.Builder()
        .target(position.endroit.versLatLng())
        .zoom(if (imprecise) minOf(ZOOM_POSITION_IMPRECISE, zoomPrecis) else zoomPrecis)
        .build()
}

private class TuileAbsente : Exception("Tuile absente")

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
