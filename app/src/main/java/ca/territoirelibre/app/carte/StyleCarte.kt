package ca.territoirelibre.app.carte

import androidx.compose.ui.graphics.Color
import androidx.core.graphics.toColorInt

private val PALETTE_CLAIRE = mapOf(
    // Avant la lecture des premières tuiles : ni terre ni eau.
    "fond" to "#E3E5E7",
    "eau" to "#A9CBE3",
    "terre" to "#F4F2EC",
    "foret" to "#DCE8D3",
    "milieu_humide" to "#D3E3DF",
    "bati" to "#E9E5DF",
    "parc" to "#D2E4C4",
    "batiment" to "#D3CCC2",
    "limite" to "#8A7F8F",
    "sentier" to "#8C6A45",
    "chemin" to "#8F7350",
    "rail" to "#8D9196",
    "contour_route" to "#B5AC9F",
    "rue" to "#FFFFFF",
    "route" to "#FFF1C2",
    "autoroute" to "#F5C97B",
    "texte" to "#2B2E31",
    "texte_eau" to "#1F5278",
    "numero" to "#6B4A12",
    "adresse" to "#5F6368",
    "halo" to "#FFFFFF",
)

private val PALETTE_SOMBRE = mapOf(
    "fond" to "#2A2D30",
    "eau" to "#234762",
    "terre" to "#1C1F21",
    "foret" to "#1D2A20",
    "milieu_humide" to "#1E3233",
    "bati" to "#26282A",
    "parc" to "#22331F",
    "batiment" to "#35383B",
    "limite" to "#8C8294",
    "sentier" to "#A58763",
    "chemin" to "#A08663",
    "rail" to "#6C7176",
    "contour_route" to "#101214",
    "rue" to "#4A4E52",
    "route" to "#6D6549",
    "autoroute" to "#94713A",
    "texte" to "#E3E5E7",
    "texte_eau" to "#8FBBDD",
    "numero" to "#E8C98F",
    "adresse" to "#B4BAC0",
    "halo" to "#101214",
)

/** Chemins clairs sur l'imagerie, qui est sombre. Là où elle manque, le fond sombre garde les hachures lisibles. */
private val PALETTE_SATELLITE = PALETTE_SOMBRE + mapOf(
    "sentier" to "#E8CFA0",
    "chemin" to "#E8CFA0",
    "rue" to "#FFFFFF",
    "route" to "#FFF1C2",
    "autoroute" to "#F5C97B",
)

/** Eau par-dessus l'imagerie, quand le statut des terres est affiché. */
internal val COULEUR_EAU_SATELLITE = PALETTE_SATELLITE.getValue("eau")

/** Fond des échantillons de la légende. */
fun couleurTerre(sombre: Boolean) =
    Color((if (sombre) PALETTE_SOMBRE else PALETTE_CLAIRE).getValue("terre").toColorInt())

/**
 * Prépare le modèle `style.json` : chaque `@couleur` prend la valeur du thème, ou celle prévue
 * pour l'imagerie, et les couches lisent les tuiles de [source].
 */
fun construireStyle(modele: String, sombre: Boolean, satellite: Boolean, source: String): String {
    val palette = when {
        satellite -> PALETTE_SATELLITE
        sombre -> PALETTE_SOMBRE
        else -> PALETTE_CLAIRE
    }
    return Regex("\"@(\\w+)\"").replace(modele) {
        val nom = it.groupValues[1]
        "\"${if (nom == "source") source else palette.getValue(nom)}\""
    }
}
