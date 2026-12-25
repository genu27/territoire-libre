package ca.territoirelibre.app.donnees

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.Locale

/**
 * Imagerie satellite : un fichier PMTiles par région. La version fait partie du nom, car MapLibre
 * garde en mémoire l'en-tête d'un chemin déjà ouvert.
 */
class MagasinSatellite(private val dossier: File) {

    private val etatRegions = MutableStateFlow<Map<Int, String>?>(null)

    /** Version installée de chaque région. Nul tant que [ouvrir] n'a pas été appelé. */
    val regions: StateFlow<Map<Int, String>?> = etatRegions.asStateFlow()

    suspend fun ouvrir() = withContext(Dispatchers.IO) { actualiserRegions() }

    /** Déplace [paquet], déjà vérifié, puis supprime l'ancienne version. */
    suspend fun ajouter(region: Int, version: String, paquet: File) = withContext(Dispatchers.IO) {
        dossier.mkdirs()
        val destination = fichier(region, version)
        if (!paquet.renameTo(destination)) throw IOException("Déplacement impossible")
        fichiers().filter { (fichier, numero) -> numero == region && fichier != destination }
            .forEach { (fichier) -> fichier.delete() }
        actualiserRegions()
    }

    suspend fun retirer(region: Int) = withContext(Dispatchers.IO) {
        val restes = fichiers().filter { (fichier, numero) -> numero == region && !fichier.delete() }
        actualiserRegions()
        if (restes.isNotEmpty()) throw IOException("Suppression impossible")
    }

    /** Fichiers à afficher pour les [regions] installées. */
    fun images(regions: Map<Int, String>): List<File> = regions.map { (region, version) -> fichier(region, version) }

    private fun fichier(region: Int, version: String) =
        File(dossier, "satellite-%02d-%s.pmtiles".format(Locale.ROOT, region, version))

    private fun fichiers(): List<Triple<File, Int, String>> = dossier.listFiles().orEmpty().mapNotNull { fichier ->
        NOM.matchEntire(fichier.name)?.let { Triple(fichier, it.groupValues[1].toInt(), it.groupValues[2]) }
    }

    private fun actualiserRegions() {
        etatRegions.value = fichiers().associate { (_, region, version) -> region to version }
    }

    companion object {
        private val NOM = Regex("satellite-(\\d{2})-(.+)\\.pmtiles")

        @Volatile
        private var instance: MagasinSatellite? = null

        fun instance(contexte: Context): MagasinSatellite = instance ?: synchronized(this) {
            instance ?: MagasinSatellite(File(contexte.filesDir, "cartes")).also { instance = it }
        }
    }
}
