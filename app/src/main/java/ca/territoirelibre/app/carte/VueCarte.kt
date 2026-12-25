package ca.territoirelibre.app.carte

import android.content.Context
import android.view.HapticFeedbackConstants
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
import ca.territoirelibre.app.R
import ca.territoirelibre.app.donnees.MagasinTuiles
import ca.territoirelibre.app.parametres.Affichage
import ca.territoirelibre.app.points.Repere
import ca.territoirelibre.app.position.EtatPosition
import ca.territoirelibre.app.position.PRECISION_FAIBLE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.sources.CustomVectorSource
import org.maplibre.android.style.sources.CustomVectorTileProvider
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.sources.TileData
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/** Tout le Québec habité, au premier affichage. */
private val CAMERA_INITIALE = CameraPosition.Builder().target(LatLng(47.5, -72.5)).zoom(5.0).build()

private const val ZOOM_MAX_TUILES = 15

/** La carte de base du Nord-du-Québec s'arrête à ce zoom, comme le territoire et l'imagerie. */
private const val ZOOM_COMPLET = 13

private const val ZOOM_MIN_TERRITOIRE = 4

private const val ZOOM_POSITION = 14.0

/** Pour une position approximative, dont le cercle couvre quelques kilomètres. */
private const val ZOOM_POSITION_IMPRECISE = 11.0

/** Rayon du doigt : la moitié d'une cible tactile de 48 dp. */
private const val RAYON_TOUCHER_DP = 24

/** Taille d'une image de `outils/paquets/satellite.py`. */
private const val COTE_IMAGE = 256

/**
 * Carte MapLibre, sans aucun accès au réseau : tuiles, polices et icônes sont sur l'appareil.
 * [images] contient les fichiers satellites à afficher; vide pour la carte standard.
 * [auToucher] reçoit l'endroit touché et le rayon du doigt en mètres; [endroit] y place un repère.
 * [reperes] : points d'intérêt à dessiner. [auToucherRepere] reçoit le numéro de celui qui est touché,
 * sauf si [reperesTouchables] est faux, et [auToucherLong] l'endroit où le doigt est resté appuyé.
 * [cible] : point d'intérêt où se rendre une fois, avant d'appeler [apresCible].
 * Tant que [centrer] est vrai, la carte se centre sur [position] dès qu'elle est connue, puis appelle [apresCentrage].
 */
@Composable
fun VueCarte(
    base: MagasinTuiles,
    territoire: MagasinTuiles,
    images: List<File>,
    affichage: Affichage,
    sombre: Boolean,
    position: EtatPosition.Connue?,
    centrer: Boolean,
    apresCentrage: () -> Unit,
    auDeplacement: () -> Unit,
    endroit: LatLng?,
    auToucher: (LatLng, Double) -> Unit,
    reperes: List<Repere>,
    reperesTouchables: Boolean,
    auToucherRepere: (Long) -> Unit,
    auToucherLong: (LatLng) -> Unit,
    cible: LatLng?,
    apresCible: () -> Unit,
    description: String,
    modifier: Modifier = Modifier,
) {
    val contexte = LocalContext.current
    val ressources = LocalResources.current
    // Conservée pendant une rotation et quand un autre écran remplace la carte.
    var camera by rememberSaveable { mutableStateOf(CAMERA_INITIALE) }
    var carte by remember { mutableStateOf<MapLibreMap?>(null) }
    val vue = remember { creerVue(contexte, camera) }

    CycleDeVie(vue, avantDestruction = { carte?.let { camera = it.cameraPosition } })
    val auDeplacementActuel by rememberUpdatedState(auDeplacement)
    val auToucherActuel by rememberUpdatedState(auToucher)
    val auToucherRepereActuel by rememberUpdatedState(auToucherRepere)
    val reperesTouchablesActuel by rememberUpdatedState(reperesTouchables)
    val auToucherLongActuel by rememberUpdatedState(auToucherLong)
    LaunchedEffect(vue) {
        vue.getMapAsync { prete ->
            prete.uiSettings.isRotateGesturesEnabled = false
            prete.uiSettings.isTiltGesturesEnabled = false
            prete.addOnCameraIdleListener { camera = prete.cameraPosition }
            prete.addOnCameraMoveStartedListener { raison ->
                if (raison == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) auDeplacementActuel()
            }
            prete.addOnMapLongClickListener { touche ->
                vue.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                auToucherLongActuel(touche.wrap())
                true
            }
            prete.addOnMapClickListener { touche ->
                val repere = if (reperesTouchablesActuel) {
                    prete.repereTouche(touche, ressources.displayMetrics.density)
                } else {
                    null
                }
                if (repere != null) {
                    auToucherRepereActuel(repere)
                    return@addOnMapClickListener true
                }
                val bord = prete.projection.toScreenLocation(touche)
                bord.x += RAYON_TOUCHER_DP * ressources.displayMetrics.density
                auToucherActuel(touche.wrap(), touche.distanceTo(prete.projection.fromScreenLocation(bord)))
                true
            }
            carte = prete
        }
    }
    val regions by base.regions.collectAsState()
    val regionsTerritoire by territoire.regions.collectAsState()
    val affichageActuel by rememberUpdatedState(affichage)
    val positionActuelle by rememberUpdatedState(position)
    val endroitActuel by rememberUpdatedState(endroit)
    val reperesActuels by rememberUpdatedState(reperes)
    val numeroStyle = remember { AtomicInteger() }
    LaunchedEffect(carte, regions, regionsTerritoire, images, sombre) {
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
                .withSource(CustomVectorSource(source, Fournisseur(base), this, 0, ZOOM_MAX_TUILES))
                .withSource(
                    CustomVectorSource(
                        sourceTerritoire, Fournisseur(territoire), this, ZOOM_MIN_TERRITOIRE, ZOOM_COMPLET,
                    ),
                )
                .withImage("sommet", ressources.getDrawable(R.drawable.ic_carte_sommet, null))
                .withImage("camping", ressources.getDrawable(R.drawable.ic_carte_camping, null))
            // L'imagerie couvre les surfaces de la carte standard, qui reste visible là où elle manque.
            for (image in images) {
                val nom = "${image.name}-$numero"
                style.withSource(RasterSource(nom, "pmtiles://file://${image.path}", COTE_IMAGE))
                style.withLayerBelow(RasterLayer(nom, nom), COUCHE_AU_DESSUS)
            }
            style.avecTerritoire(
                sourceTerritoire, satellite, affichageActuel.opacite, sombre || satellite, ressources.displayMetrics,
            )
            style.avecPoints(sombre || satellite, ressources.displayMetrics)
            style.avecEndroit()
            style.avecPosition()
            prete.setStyle(style) {
                it.appliquer(affichageActuel, satellite)
                it.montrerPoints(reperesActuels)
                it.montrerEndroit(endroitActuel)
                it.montrerPosition(positionActuelle)
            }
            awaitCancellation()
        }
    }
    LaunchedEffect(carte, affichage) { carte?.style?.appliquer(affichage, images.isNotEmpty()) }
    LaunchedEffect(carte, reperes) { carte?.style?.montrerPoints(reperes) }
    LaunchedEffect(carte, endroit) { carte?.style?.montrerEndroit(endroit) }
    LaunchedEffect(carte, position) { carte?.style?.montrerPosition(position) }
    LaunchedEffect(carte, position, centrer) {
        val prete = carte
        if (!centrer || prete == null || position == null) return@LaunchedEffect
        val (latitude, longitude, precision) = position.position
        val zoom = if ((precision ?: 0f) > PRECISION_FAIBLE) ZOOM_POSITION_IMPRECISE else ZOOM_POSITION
        prete.animateCamera(
            CameraUpdateFactory.newLatLngZoom(LatLng(latitude, longitude), maxOf(zoom, prete.cameraPosition.zoom)),
        )
        apresCentrage()
    }
    LaunchedEffect(carte, cible) {
        val prete = carte
        if (cible == null || prete == null) return@LaunchedEffect
        prete.moveCamera(CameraUpdateFactory.newLatLngZoom(cible, maxOf(ZOOM_POSITION, prete.cameraPosition.zoom)))
        apresCible()
    }

    AndroidView(factory = { vue }, modifier = modifier, update = { it.contentDescription = description })
}

private class Fournisseur(private val magasin: MagasinTuiles) : CustomVectorTileProvider {
    /**
     * Une erreur, contrairement à une tuile vide, amène MapLibre à agrandir la tuile d'un zoom inférieur.
     * C'est ce qui affiche le Nord-du-Québec aux zooms 14 et 15.
     */
    override suspend fun fetchTile(z: Int, x: Int, y: Int): TileData {
        val tuile = magasin.lire(z, x, y)
        if (tuile == null && z > ZOOM_COMPLET) throw TuileAbsente()
        return TileData.Mvt(tuile ?: ByteArray(0))
    }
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
