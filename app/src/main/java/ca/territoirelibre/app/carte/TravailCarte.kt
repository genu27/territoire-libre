package ca.territoirelibre.app.carte

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ca.territoirelibre.app.points.AccesPoints
import ca.territoirelibre.app.points.DialogueAbandon
import ca.territoirelibre.app.points.DialogueErreur
import ca.territoirelibre.app.points.ecrire
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Fin d'un dessin ou d'un déplacement : enregistrement, abandon et messages. */
@Stable
class TravailCarte(
    private val etat: EtatCarte,
    private val changer: ((EtatCarte) -> EtatCarte) -> Unit,
    private val actions: ActionsCarte,
    private val acces: AccesPoints,
    private val portee: CoroutineScope,
    enregistrement: MutableState<Boolean>,
    erreur: MutableState<Boolean>,
    abandon: MutableState<Boolean>,
) {
    /** Pendant ce temps, rien ne doit plus bouger. */
    var enregistrement by enregistrement
        private set
    private var erreur by erreur
    private var abandon by abandon

    private fun enregistrer(ecriture: suspend () -> Unit, apres: () -> Unit) {
        if (enregistrement) return
        enregistrement = true
        portee.launch {
            if (ecrire(ecriture)) apres() else erreur = true
            enregistrement = false
        }
    }

    fun confirmerDeplacement() {
        val (point, endroit) = etat.deplacement ?: return
        if (endroit == null) return
        enregistrer({ acces.deplacerPoint(point, endroit.latitude, endroit.longitude) }, actions.terminerDeplacement)
    }

    fun enregistrerDessin() {
        val dessin = etat.dessin ?: return
        if (dessin.zone == 0L) return actions.nommerZone()
        val forme = dessin.takeIf { it.peutEnregistrer }?.forme ?: return
        enregistrer({ acces.modifierForme(dessin.zone, forme) }) { changer(EtatCarte::terminer) }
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
        if (erreur) DialogueErreur { erreur = false }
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
    val portee = rememberCoroutineScope()
    val enregistrement = remember { mutableStateOf(false) }
    val erreur = rememberSaveable { mutableStateOf(false) }
    val abandon = rememberSaveable { mutableStateOf(false) }
    return TravailCarte(etat, changer, actions, acces, portee, enregistrement, erreur, abandon)
}
