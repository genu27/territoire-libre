package ca.territoirelibre.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import ca.territoirelibre.app.donnees.MagasinTuiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import kotlin.time.measureTime

/**
 * Ajoute ou retire une région sans téléchargement, pour les essais. Voir `outils/carte-essai.sh`.
 * À supprimer quand l'écran d'installation existera (étape 5 de PLAN.md).
 */
class InstallationEssai : BroadcastReceiver() {
    override fun onReceive(contexte: Context, intention: Intent) {
        val region = intention.getIntExtra("region", 0)
        val paquet = intention.getStringExtra("paquet")
        val magasin = MagasinTuiles.carteDeBase(contexte)
        val attente = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val duree = measureTime {
                    if (paquet == null) {
                        magasin.retirer(region)
                    } else {
                        magasin.ajouter(region, "essai", File(contexte.filesDir, paquet))
                    }
                }
                Log.i(JOURNAL, "Région $region terminée en $duree")
            } catch (erreur: Exception) {
                Log.e(JOURNAL, "Échec pour la région $region", erreur)
            } finally {
                attente.finish()
            }
        }
    }

    private companion object {
        const val JOURNAL = "InstallationEssai"
    }
}
