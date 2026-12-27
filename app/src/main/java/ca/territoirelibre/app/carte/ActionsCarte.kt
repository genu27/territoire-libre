package ca.territoirelibre.app.carte

import ca.territoirelibre.app.geo.Endroit

/** Ce que la carte demande à `Navigation` : ouvrir un formulaire ou un autre écran. */
class ActionsCarte(
    val modifierPoint: (Long) -> Unit,
    /** Fait choisir une nouvelle place. */
    val deplacerPoint: (Long) -> Unit,
    /** Appelé après l'enregistrement de la nouvelle place, ou si l'utilisateur annule. */
    val terminerDeplacement: () -> Unit,
    val modifierZone: (Long) -> Unit,
    /** Ouvre le formulaire de la zone dessinée. */
    val nommerZone: () -> Unit,
    val ouvrirPoints: () -> Unit,
    val ouvrirParametres: () -> Unit,
    val ouvrirAPropos: () -> Unit,
    val ouvrirInstallation: () -> Unit,
    /** Même écran, à la section des couches facultatives. */
    val ouvrirFacultatives: () -> Unit,
    /** Recherches passées. Reçoit la position, si elle est connue, pour les distances. */
    val ouvrirHistorique: (Endroit?) -> Unit,
)
