package ca.territoirelibre.app.carte

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import ca.territoirelibre.app.R
import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.parametres.dernierGroupe
import ca.territoirelibre.app.parametres.retenirDernierGroupe
import ca.territoirelibre.app.points.AccesPoints
import ca.territoirelibre.app.points.Ajout
import ca.territoirelibre.app.points.DialogueAbandon
import ca.territoirelibre.app.points.DialogueErreur
import ca.territoirelibre.app.points.Execution
import ca.territoirelibre.app.points.PointInteret
import ca.territoirelibre.app.points.dateEtHeure
import ca.territoirelibre.app.points.rememberExecution

/** Ajout d'un point, fin d'un dessin ou d'un déplacement : enregistrement, abandon et messages. */
@Stable
class TravailCarte(
    private val contexte: Context,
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
    val erreur get() = execution.erreur

    /** Enregistre aussitôt le point, dans le dernier groupe choisi, puis laisse l'utilisateur le compléter. */
    fun ajouterPoint(endroit: Endroit, apres: () -> Unit) = execution.lancer(apres) {
        val creeLe = System.currentTimeMillis()
        val groupe = contexte.dernierGroupe()?.takeIf { dernier -> acces.lireGroupes().any { it.id == dernier } }
        val point = PointInteret(
            nom = nomParDefaut(creeLe), latitude = endroit.latitude, longitude = endroit.longitude, creeLe = creeLe,
            groupeId = groupe,
        )
        val ajout = Ajout(acces.ajouter(point), creeLe, groupe)
        changer { it.ajouter(ajout) }
    }

    /** Chaque réponse est enregistrée aussitôt : fermer le panneau ne perd rien. */
    fun completer(suite: Ajout) {
        val avant = etat.ajout
        changer { it.completer(suite) }
        if (avant != null && avant.memeContenu(suite)) return
        val nom = suite.nomComplet(suite.icone?.let { contexte.getString(it.libelle) }, nomParDefaut(suite.creeLe))
        execution.enchainer {
            acces.completerPoint(suite.point, nom, suite.note.trim(), suite.groupeId, suite.icone?.name)
            if (avant?.groupeId != suite.groupeId) contexte.retenirDernierGroupe(suite.groupeId)
        }
    }

    fun annulerAjout() {
        val point = etat.ajout?.point ?: return
        changer(EtatCarte::terminer)
        execution.enchainer { acces.supprimerPoint(point) }
    }

    /** Le doigt vient de lâcher [point] sur [endroit]. Celui qu'on ajoute reste ouvert; un autre peut être remis à sa place. */
    fun lacherPoint(point: PointInteret, endroit: Endroit) {
        if (etat.ajout?.point != point.id) {
            val avant = Endroit(point.latitude, point.longitude)
            changer { it.choisir(Selection.Deplace(point.id, avant, point.altitude)) }
        }
        execution.enchainer { acces.deplacerPoint(point.id, endroit.latitude, endroit.longitude, altitude = null) }
    }

    fun remettre(deplace: Selection.Deplace) {
        changer { EtatCarte() }
        execution.enchainer {
            acces.deplacerPoint(deplace.id, deplace.avant.latitude, deplace.avant.longitude, deplace.altitude)
        }
    }

    private fun nomParDefaut(creeLe: Long) = contexte.getString(R.string.point_nom_defaut, dateEtHeure(creeLe))

    fun confirmerDeplacement() {
        val (point, endroit) = etat.deplacement ?: return
        if (endroit == null) return
        execution.lancer(apres = actions.terminerDeplacement) {
            acces.deplacerPoint(point, endroit.latitude, endroit.longitude, altitude = null)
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

    fun retour() = when (val mode = etat.mode) {
        is Mode.Complement -> mode.ajout.precedente()?.let(::completer) ?: changer(EtatCarte::terminer)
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
    val contexte = LocalContext.current
    val execution = rememberExecution()
    val abandon = rememberSaveable { mutableStateOf(false) }
    return TravailCarte(contexte, etat, changer, actions, acces, execution, abandon)
}
