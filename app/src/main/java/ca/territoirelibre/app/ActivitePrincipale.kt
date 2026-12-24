package ca.territoirelibre.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ca.territoirelibre.app.ui.Navigation
import ca.territoirelibre.app.ui.ThemeTerritoireLibre

class ActivitePrincipale : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ThemeTerritoireLibre {
                Navigation()
            }
        }
    }
}
