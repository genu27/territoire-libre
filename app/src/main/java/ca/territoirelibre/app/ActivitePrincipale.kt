package ca.territoirelibre.app

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ca.territoirelibre.app.parametres.LocalReglages
import ca.territoirelibre.app.parametres.lireReglages
import ca.territoirelibre.app.ui.Navigation
import ca.territoirelibre.app.ui.ThemeTerritoireLibre

/** Voiles par défaut d'`enableEdgeToEdge`, derrière les trois boutons de navigation. */
private val VOILE_CLAIR = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
private val VOILE_SOMBRE = Color.argb(0x80, 0x1B, 0x1B, 0x1B)

class ActivitePrincipale : ComponentActivity() {
    /** Fichier reçu d'une autre application par « Ouvrir avec », jusqu'à ce que l'écran le prenne en charge. */
    private var fichierRecu by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Après une rotation, l'écran se souvient lui-même du fichier.
        if (savedInstanceState == null) recevoir(intent)
        setContent {
            // Le fond de la fenêtre reste seul à l'écran le temps de lire les réglages.
            val reglages = remember { lireReglages() }.collectAsState(null).value ?: return@setContent
            ThemeTerritoireLibre(reglages.theme) {
                BarresSysteme(sombre = isSystemInDarkTheme())
                CompositionLocalProvider(LocalReglages provides reglages) {
                    Navigation(fichierRecu, apresReception = { fichierRecu = null })
                }
            }
        }
    }

    /** Garde les icônes des barres d'Android lisibles quand le thème choisi n'est pas celui du système. */
    @Composable
    private fun BarresSysteme(sombre: Boolean) {
        LaunchedEffect(sombre) {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { sombre },
                navigationBarStyle = SystemBarStyle.auto(VOILE_CLAIR, VOILE_SOMBRE) { sombre },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        recevoir(intent)
    }

    private fun recevoir(intent: Intent) {
        // Rouvrir l'application depuis la liste des applications récentes renvoie le même fichier.
        val dejaVu = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (intent.action == Intent.ACTION_VIEW && !dejaVu) intent.data?.let { fichierRecu = it }
    }
}
