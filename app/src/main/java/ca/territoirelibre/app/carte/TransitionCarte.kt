package ca.territoirelibre.app.carte

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.maps.MapLibreMap
import kotlin.coroutines.resume

/**
 * Garde une image de la carte affichée pendant qu'un autre écran en crée une nouvelle.
 * MapLibre ne montre rien avant sa première image : sans elle, l'écran devient vide un instant.
 */
class TransitionCarte {
    /** Carte à l'écran, dès qu'elle est entièrement dessinée. */
    var carte: MapLibreMap? = null
    var image by mutableStateOf<Bitmap?>(null)

    /** À appeler avant de remplacer la carte. Sans réponse rapide de MapLibre, on se passe de l'image. */
    suspend fun figer() {
        val affichee = carte ?: return
        image = withTimeoutOrNull(DELAI_IMAGE) {
            suspendCancellableCoroutine { suite -> affichee.snapshot { if (suite.isActive) suite.resume(it) } }
        }
    }

    private companion object {
        const val DELAI_IMAGE = 500L
    }
}

val LocalTransitionCarte = staticCompositionLocalOf { TransitionCarte() }

/** Ce qui tient lieu de carte avant qu'elle soit dessinée : la carte précédente, sinon la couleur de la terre. */
@Composable
fun FondCarte() {
    Box(Modifier.fillMaxSize().background(couleurTerre(isSystemInDarkTheme()))) {
        LocalTransitionCarte.current.image?.let {
            Image(it.asImageBitmap(), contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}
