package ca.territoirelibre.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ca.territoirelibre.app.ui.Navigation
import ca.territoirelibre.app.ui.ThemeTerritoireLibre

class ActivitePrincipale : ComponentActivity() {
    /** Fichier reçu d'une autre application par « Ouvrir avec », jusqu'à ce que l'écran le prenne en charge. */
    private var fichierRecu by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Après une rotation, l'écran se souvient lui-même du fichier.
        if (savedInstanceState == null) recevoir(intent)
        setContent {
            ThemeTerritoireLibre {
                Navigation(fichierRecu, apresReception = { fichierRecu = null })
            }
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
