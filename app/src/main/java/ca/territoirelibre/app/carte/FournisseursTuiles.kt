package ca.territoirelibre.app.carte

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import ca.territoirelibre.app.donnees.Apercu
import ca.territoirelibre.app.donnees.MagasinTuiles
import org.maplibre.android.MapLibre
import org.maplibre.android.style.sources.CustomVectorTileProvider
import org.maplibre.android.style.sources.TileData

/** Dernier zoom des tuiles d'[Apercu], puis dernier zoom où celles du territoire peuvent être agrandies. */
private const val ZOOM_APERCU = 6
private const val ZOOM_APERCU_AGRANDI = 9

/** À partir de ce zoom, les couches du territoire ne s'affichent que dans les régions installées. */
const val ZOOM_DETAIL_TERRITOIRE = ZOOM_APERCU_AGRANDI + 1.0

internal class FournisseurBase(
    private val magasin: MagasinTuiles?,
    private val apercu: Apercu,
) : CustomVectorTileProvider {
    /**
     * Une erreur, contrairement à une tuile vide, amène MapLibre à agrandir la tuile d'un zoom inférieur.
     * C'est ce qui affiche le Nord-du-Québec aux zooms 14 et 15, et l'aperçu autour des régions installées.
     * Une tuile vide y laisserait un grand rectangle gris.
     */
    override suspend fun fetchTile(z: Int, x: Int, y: Int): TileData =
        TileData.Mvt(magasin?.lire(z, x, y) ?: apercu.lire(z, x, y) ?: throw TuileAbsente())
}

internal object FournisseurVide : CustomVectorTileProvider {
    override suspend fun fetchTile(z: Int, x: Int, y: Int): TileData = TileData.Mvt(ByteArray(0))
}

/**
 * L'aperçu est agrandi un peu, comme pour la carte de base. Plus près, une tuile absente reste vide : ses limites,
 * décalées de plusieurs centaines de mètres, feraient passer un terrain privé pour public.
 */
internal class FournisseurTerritoire(
    private val magasin: MagasinTuiles,
    private val apercu: Apercu,
) : CustomVectorTileProvider {
    override suspend fun fetchTile(z: Int, x: Int, y: Int): TileData {
        val tuile = magasin.lire(z, x, y) ?: apercu.lire(z, x, y)
        if (tuile == null && z in ZOOM_APERCU + 1..ZOOM_APERCU_AGRANDI) throw TuileAbsente()
        return TileData.Mvt(tuile ?: ByteArray(0))
    }
}

internal class FournisseurFacultatif(private val magasin: MagasinTuiles) : CustomVectorTileProvider {
    override suspend fun fetchTile(z: Int, x: Int, y: Int): TileData = TileData.Mvt(magasin.lire(z, x, y) ?: ByteArray(0))
}

private class TuileAbsente : Exception("Tuile absente")
