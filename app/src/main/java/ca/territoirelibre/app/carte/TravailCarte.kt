package ca.territoirelibre.app.carte

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ca.territoirelibre.app.points.AccesPoints
import ca.territoirelibre.app.points.DialogueAbandon
import ca.territoirelibre.app.points.DialogueErreur
import ca.territoirelibre.app.points.Execution
import ca.territoirelibre.app.points.rememberExecution

/** Fin d'un dessin ou d'un déplacement : enregistrement, abandon et messages. */
@Stable
class TravailCarte(
    private val etat: EtatCarte,
    private val changer: ((EtatCarte) -> EtatCarte) -> Unit,
    private val actions: ActionsCarte,
    private val acces: AccesPoints,
    private val execution: Execution,
    abandon: MutableState<Boolean>,
) {
    private var abandon by abandon

    /** Pendant ce temps, rien ne doit plus bouger. */
    val enregistrement get() = execution.enCours

    fun confirmerDeplacement() {
        val (point, endroit) = etat.deplacement ?: return
        if (endroit == null) return
        execution.lancer(apres = actions.terminerDeplacement) {
            acces.deplacerPoint(point, endroit.latitude, endroit.longitude)
        }
    }

    fun enregistrerDessin() {
        val dessin = etat.dessin ?: return
        if (dessin.zone == 0L) return actions.nommerZone()
        val forme = dessin.takeIf { it.peutEnregistrer }?.forme ?: return
        execution.lancer(apres = { changer(EtatCarte::terminer) }) { acces.modifierForme(dessin.zone, forme) }
    }

    fun quitterDessin() {
        if (etat.dessin?.modifie == true) abandon = true else changer(EtatCarte::terminer)
    }

    fun retour() = when (etat.mode) {
        is Mode.Trace -> if (!enregistrement) quitterDessin() else Unit
        is Mode.Deplacement -> if (!enregistrement) actions.terminerDeplacement() else Unit
        Mode.Consultation, Mode.Recherche, Mode.Placement -> changer(EtatCarte::retour)
    }

    @Composable
    fun Dialogues() {
        if (execution.erreur) DialogueErreur { execution.erreur = false }
        if (abandon) {
            DialogueAbandon(
                nouvelle = etat.dessin?.zone == 0L,
                fermer = { abandon = false },
                abandonner = {
                    abandon = false
                    changer(EtatCarte::terminer)
                },
            )
        }
    }
}

@Composable
fun rememberTravailCarte(
    etat: EtatCarte,
    changer: ((EtatCarte) -> EtatCarte) -> Unit,
    actions: ActionsCarte,
    acces: AccesPoints,
): TravailCarte {
    val execution = rememberExecution()
    val abandon = rememberSaveable { mutableStateOf(false) }
    return TravailCarte(etat, changer, actions, acces, execution, abandon)
}
