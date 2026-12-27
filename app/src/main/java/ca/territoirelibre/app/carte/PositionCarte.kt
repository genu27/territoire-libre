package ca.territoirelibre.app.carte

import android.Manifest.permission.ACCESS_FINE_LOCATION
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.territoirelibre.app.R
import ca.territoirelibre.app.parametres.LocalReglages
import ca.territoirelibre.app.parametres.positionDejaDemandee
import ca.territoirelibre.app.parametres.retenirDemandePosition
import ca.territoirelibre.app.position.AUTORISATIONS_POSITION
import ca.territoirelibre.app.position.AvisPosition
import ca.territoirelibre.app.position.EtatPosition
import ca.territoirelibre.app.position.PRECISION_FAIBLE
import ca.territoirelibre.app.position.suivrePosition
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

/** Position, autorisation et suivi, partagés par la carte complète et celle qui reste après un refus des conditions. */
@Stable
class PositionCarte(
    /** Nul avant la première réponse d'Android. */
    val etat: EtatPosition?,
    /** Vrai si Android n'affichera plus sa demande. */
    val refusDefinitif: Boolean,
    demandee: MutableState<Boolean>,
    suivi: MutableState<Boolean>,
    val autoriser: () -> Unit,
    /** Demande au GPS une position immédiate, sans attendre la prochaine. */
    private val rafraichir: () -> Unit,
) {
    /** Du toucher du bouton jusqu'au centrage, ou jusqu'à ce que l'utilisateur déplace la carte. */
    var demandee by demandee

    /** En marche dès l'ouverture, jusqu'à ce que l'utilisateur déplace la carte ou se rende ailleurs. */
    var suivi by suivi
    val connue = etat as? EtatPosition.Connue
    val imprecise = connue != null && (connue.position.precision ?: 0f) > PRECISION_FAIBLE

    /** Exacte, actuelle et assez précise pour être suivie. */
    val fiable = connue?.actuelle == true && !imprecise

    /** Centre la carte, ou explique pourquoi la position manque. */
    fun demander() {
        if (etat == EtatPosition.NonAutorisee) {
            autoriser()
        } else {
            demandee = true
            rafraichir()
        }
    }

    fun suivre() {
        demander()
        if (etat != EtatPosition.NonAutorisee) suivi = true
    }

    fun lacher() {
        demandee = false
        suivi = false
    }

    /** Une position périmée ou approximative garde son avis, et la suivante recentrera la carte. */
    fun centree() {
        if (connue?.actuelle == true) demandee = false
    }
}

/** [demanderAOuverture] : demande l'autorisation une fois, sans que l'utilisateur ait touché le bouton. */
@Composable
fun rememberPositionCarte(demanderAOuverture: Boolean): PositionCarte {
    val contexte = LocalContext.current
    val activite = LocalActivity.current
    val portee = rememberCoroutineScope()
    // Augmenté à chaque réponse de l'utilisateur, pour relire les autorisations.
    var reponses by remember { mutableIntStateOf(0) }
    val cadence = LocalReglages.current.performance.cadence
    val demandes = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    val etat by remember(reponses, cadence) { contexte.suivrePosition(cadence, demandes) }.collectAsStateWithLifecycle(null)
    val demandee = rememberSaveable { mutableStateOf(false) }
    val suivi = rememberSaveable { mutableStateOf(true) }
    var refusDefinitif by rememberSaveable { mutableStateOf(false) }
    var demandeOffice by rememberSaveable { mutableStateOf(false) }
    val demandeAutorisation = rememberLauncherForActivityResult(RequestMultiplePermissions()) { accordees ->
        refusDefinitif = accordees[ACCESS_FINE_LOCATION] != true &&
            activite?.shouldShowRequestPermissionRationale(ACCESS_FINE_LOCATION) != true
        reponses++
        // Après un refus à l'ouverture, ne pas insister : le bouton de position reste là.
        demandee.value = !demandeOffice || accordees.containsValue(true)
        demandeOffice = false
        // Vide si la demande a été interrompue : elle reviendra à la prochaine ouverture.
        if (accordees.isNotEmpty()) portee.launch { contexte.retenirDemandePosition() }
        suivi.value = true
    }
    val autoriser = { demandeAutorisation.launch(AUTORISATIONS_POSITION) }
    val nonAutorisee = etat == EtatPosition.NonAutorisee
    LaunchedEffect(nonAutorisee) {
        // Déjà vrai après une rotation, pendant que la question est à l'écran.
        if (demanderAOuverture && nonAutorisee && !demandeOffice && !contexte.positionDejaDemandee()) {
            demandeOffice = true
            autoriser()
        }
    }
    return PositionCarte(etat, refusDefinitif, demandee, suivi, autoriser, rafraichir = { demandes.tryEmit(Unit) })
}

/** Rien si la position n'a pas été demandée ou si elle est bonne. */
@Composable
fun AvisPosition(position: PositionCarte) {
    val etat = position.etat ?: return
    if (!position.demandee) return
    AvisPosition(etat, position.refusDefinitif, position.autoriser, fermer = { position.demandee = false })
}

@Composable
fun BoutonPosition(position: PositionCarte, suivie: Boolean, modifier: Modifier = Modifier) = BoutonCarte(
    R.drawable.ic_position,
    if (suivie) R.string.position_suivi else R.string.position_centrer,
    modifier,
    actif = suivie,
    action = position::suivre,
)
