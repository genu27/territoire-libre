package ca.territoirelibre.app.donnees

import android.content.res.AssetManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException

/**
 * Tuiles très simplifiées, incluses dans l'application et affichées là où aucune région n'est installée.
 * Carte de base : le monde de loin, le Québec jusqu'au zoom 6. Territoire : le Québec, zooms 4 à 6.
 * Construites par `base.py` et `territoire.py`, dans `outils/paquets/`. Ne jamais y chercher le statut d'un lieu.
 */
class Apercu private constructor(private val fichiers: AssetManager, private val couche: String) {
    /** Tuile en numérotation XYZ, ou nul si l'aperçu ne la contient pas. */
    suspend fun lire(z: Int, x: Int, y: Int): ByteArray? = withContext(Dispatchers.IO) {
        try {
            fichiers.open(cheminApercu(couche, z, x, y)).use { it.readBytes() }
        } catch (_: FileNotFoundException) {
            null
        }
    }

    companion object {
        fun carteDeBase(fichiers: AssetManager) = Apercu(fichiers, "base")
        fun territoire(fichiers: AssetManager) = Apercu(fichiers, "territoire")
    }
}

internal fun cheminApercu(couche: String, z: Int, x: Int, y: Int) = "apercu/$couche/$z/$x/$y.mvt"
