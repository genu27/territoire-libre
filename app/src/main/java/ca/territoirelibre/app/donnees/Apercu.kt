package ca.territoirelibre.app.donnees

import android.content.res.AssetManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException

/**
 * Carte de base très simplifiée, incluse dans l'application : le monde de loin, le Québec jusqu'au zoom 6.
 * Elle s'affiche là où aucune région n'est installée. Construite par `outils/paquets/base.py`.
 */
class Apercu(private val fichiers: AssetManager) {
    /** Tuile en numérotation XYZ, ou nul si l'aperçu ne la contient pas. */
    suspend fun lire(z: Int, x: Int, y: Int): ByteArray? = withContext(Dispatchers.IO) {
        try {
            fichiers.open(cheminApercu(z, x, y)).use { it.readBytes() }
        } catch (_: FileNotFoundException) {
            null
        }
    }
}

internal fun cheminApercu(z: Int, x: Int, y: Int) = "apercu/$z/$x/$y.mvt"
