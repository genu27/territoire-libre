package ca.territoirelibre.app.carte

import android.content.Context
import android.util.DisplayMetrics
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import ca.territoirelibre.app.R
import ca.territoirelibre.app.donnees.Apercu
import ca.territoirelibre.app.donnees.CoucheInstallee
import ca.territoirelibre.app.donnees.MagasinTuiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.PropertyFactory.rasterBrightnessMin
import org.maplibre.android.style.layers.PropertyFactory.rasterContrast
import org.maplibre.android.style.layers.PropertyFactory.rasterSaturation
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.sources.CustomVectorSource
import org.maplibre.android.style.sources.RasterSource
import java.io.File

private const val ZOOM_MAX_TUILES = 15

private const val ZOOM_MIN_TERRITOIRE = 4
private const val ZOOM_MAX_TERRITOIRE = 13

/** Taille d'une image de `outils/paquets/satellite.py`. */
private const val COTE_IMAGE = 256

/** Ce qui oblige à refaire tout le style. */
internal class ContexteStyle(
    val contexte: Context,
    /**
     * Nom unique à chaque style : MapLibre 13.8 confond deux sources du même nom et garderait les tuiles de la
     * précédente, sans jamais en demander à la nouvelle.
     */
    val numero: Int,
    val sombre: Boolean,
    val images: List<File>,
    val facultatives: List<CoucheInstallee>,
    val opacite: Int,
) {
    val source = "base-$numero"
    val sourceTerritoire = "territoire-$numero"
    val satellite = images.isNotEmpty()
    val fondFonce = sombre || satellite
    val ecran: DisplayMetrics = contexte.resources.displayMetrics

    /** Style de la carte de base, sans les couches de l'application. */
    suspend fun modele() = withContext(Dispatchers.IO) {
        val modele = contexte.assets.open("style.json").bufferedReader().use { it.readText() }
        construireStyle(modele, sombre, satellite, source)
    }
}

/**
 * Les lectures se terminent sur le fil principal et s'arrêtent avec [portee] : une tuile en retard n'atteint donc jamais
 * une source que MapLibre a déjà détruite.
 */
internal fun styleComplet(
    modele: String,
    c: ContexteStyle,
    portee: CoroutineScope,
    base: MagasinTuiles,
    territoire: MagasinTuiles,
    apercuSeulement: Boolean,
): Style.Builder {
    val style = Style.Builder()
        .fromJson(modele)
        .withSource(
            CustomVectorSource(
                c.source,
                FournisseurBase(base.takeUnless { apercuSeulement }, Apercu.carteDeBase(c.contexte.assets)),
                portee, 0, ZOOM_MAX_TUILES,
            ),
        )
        .withSource(
            CustomVectorSource(
                c.sourceTerritoire,
                if (apercuSeulement) {
                    FournisseurVide
                } else {
                    FournisseurTerritoire(territoire, Apercu.territoire(c.contexte.assets))
                },
                portee,
                ZOOM_MIN_TERRITOIRE, ZOOM_MAX_TERRITOIRE,
            ),
        )
        .withImage("sommet", c.contexte.resources.getDrawable(R.drawable.ic_carte_sommet, null))
        .withImage("camping", c.contexte.resources.getDrawable(R.drawable.ic_carte_camping, null))
    // L'imagerie couvre les surfaces de la carte standard, qui reste visible là où elle manque.
    for (image in c.images) {
        val nom = "${image.name}-${c.numero}"
        style.withSource(RasterSource(nom, "pmtiles://file://${image.path}", COTE_IMAGE))
        // Appliqués à l'affichage : les mêmes effets doubleraient la taille des fichiers.
        val couche = RasterLayer(nom, nom).withProperties(
            rasterContrast(0.2f), rasterSaturation(0.25f), rasterBrightnessMin(0.07f),
        )
        style.withLayerBelow(couche, COUCHE_AU_DESSUS)
    }
    style.avecStatut(c.sourceTerritoire, c.satellite, c.opacite)
    style.avecTerritoire(
        c.sourceTerritoire, c.satellite, c.opacite, c.fondFonce, c.ecran,
    )
    // Les points passent par-dessus les lignes, et les lignes par-dessus les surfaces.
    for ((definition) in c.facultatives.sortedBy { it.definition.geometrie }) {
        val nom = "${definition.couche.id}-${c.numero}"
        style.withSource(
            CustomVectorSource(
                nom,
                FournisseurFacultatif(MagasinTuiles.facultative(c.contexte, definition.couche)),
                portee, definition.zoomMin, definition.zoomMax,
            ),
        )
        style.avecFacultative(definition, nom, c.fondFonce, c.ecran)
    }
    style.avecContours(c.sourceTerritoire)
    style.avecZones(c.fondFonce)
    style.avecMunicipal(c.sourceTerritoire)
    style.avecPoints(c.fondFonce, c.ecran)
    style.avecDessin()
    style.avecEndroit()
    style.avecPosition(c.ecran)
    return style
}
