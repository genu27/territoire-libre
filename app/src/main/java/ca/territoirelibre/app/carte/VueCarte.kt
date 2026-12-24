package ca.territoirelibre.app.carte

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.sources.CustomVectorSource
import org.maplibre.android.style.sources.CustomVectorTileProvider
import org.maplibre.android.style.sources.TileData
import java.util.concurrent.atomic.AtomicInteger

/** Tout le Québec habité, au premier affichage. */
private val CAMERA_INITIALE = CameraPosition.Builder().target(LatLng(47.5, -72.5)).zoom(5.0).build()

private const val ZOOM_MAX_TUILES = 15

/** Carte MapLibre, sans aucun accès au réseau : tuiles, polices et icônes sont sur l'appareil. */
@Composable
fun VueCarte(magasin: MagasinTuiles, sombre: Boolean, description: String, modifier: Modifier = Modifier) {
    val contexte = LocalContext.current
    val ressources = LocalResources.current
    // Conservée pendant une rotation et quand un autre écran remplace la carte.
    var camera by rememberSaveable { mutableStateOf(CAMERA_INITIALE) }
    var carte by remember { mutableStateOf<MapLibreMap?>(null) }
    val vue = remember { creerVue(contexte, camera) }

    CycleDeVie(vue, avantDestruction = { carte?.let { camera = it.cameraPosition } })
    LaunchedEffect(vue) {
        vue.getMapAsync { prete ->
            prete.uiSettings.isRotateGesturesEnabled = false
            prete.uiSettings.isTiltGesturesEnabled = false
            prete.addOnCameraIdleListener { camera = prete.cameraPosition }
            carte = prete
        }
    }
    val regions by magasin.regions.collectAsState()
    val numeroStyle = remember { AtomicInteger() }
    LaunchedEffect(carte, regions, sombre) {
        val prete = carte ?: return@LaunchedEffect
        // Nom unique à chaque style : MapLibre 13.8 confond deux sources du même nom et garderait
        // les tuiles de la précédente, sans jamais en demander à la nouvelle.
        val source = "base-${numeroStyle.incrementAndGet()}"
        val json = withContext(Dispatchers.IO) {
            construireStyle(contexte.assets.open("style.json").bufferedReader().use { it.readText() }, sombre, source)
        }
        // Les lectures se terminent sur le fil principal et s'arrêtent avec cet effet : une tuile
        // en retard n'atteint donc jamais une source que MapLibre a déjà détruite.
        coroutineScope {
            val tuiles = object : CustomVectorTileProvider {
                override suspend fun fetchTile(z: Int, x: Int, y: Int) =
                    TileData.Mvt(magasin.lire(z, x, y) ?: ByteArray(0))
            }
            prete.setStyle(
                Style.Builder()
                    .fromJson(json)
                    .withSource(CustomVectorSource(source, tuiles, this, 0, ZOOM_MAX_TUILES))
                    .withImage("sommet", ressources.getDrawable(R.drawable.ic_carte_sommet, null))
                    .withImage("camping", ressources.getDrawable(R.drawable.ic_carte_camping, null)),
            )
            awaitCancellation()
        }
    }

    AndroidView(factory = { vue }, modifier = modifier, update = { it.contentDescription = description })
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
