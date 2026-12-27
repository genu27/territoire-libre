package ca.territoirelibre.app.parametres

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.donnees.Couche
import ca.territoirelibre.app.donnees.Installation
import ca.territoirelibre.app.donnees.ResultatVerification
import ca.territoirelibre.app.ui.Bascule
import ca.territoirelibre.app.ui.Choix
import ca.territoirelibre.app.ui.Detail
import ca.territoirelibre.app.ui.PageSecondaire
import ca.territoirelibre.app.ui.Theme
import ca.territoirelibre.app.ui.annonce
import ca.territoirelibre.app.ui.taille
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class Dialogue { THEME, COORDONNEES, PERFORMANCE }

@Composable
fun EcranParametres(
    installation: Installation,
    retour: () -> Unit,
    ouvrirInstallation: () -> Unit,
    ouvrirCouches: () -> Unit,
    ouvrirAPropos: () -> Unit,
) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    val reglages = LocalReglages.current
    val affichage by remember { contexte.lireAffichage() }.collectAsState(null)
    val installes by installation.installes.collectAsState(null)
    val occupe by produceState<Long?>(null, installes) { value = installation.espaceOccupe() }
    var dialogue by rememberSaveable { mutableStateOf<Dialogue?>(null) }
    var verification by rememberSaveable { mutableStateOf<ResultatVerification?>(null) }
    var verificationEnCours by remember { mutableStateOf(false) }

    fun regler(changer: (Reglages) -> Reglages) {
        portee.launch { contexte.changerReglages(changer) }
    }

    fun montrer(changer: (Affichage) -> Affichage) {
        portee.launch { contexte.changerAffichage(changer) }
    }

    PageSecondaire(stringResource(R.string.parametres_titre), retour) {
        Section(R.string.parametres_cartes)
        val regions = installes?.keys?.map { it.region }?.toSet()?.size
        Ligne(
            R.string.installation_titre,
            when {
                regions == null -> null
                regions == 0 -> stringResource(R.string.carte_vide)
                else -> occupe?.let {
                    pluralStringResource(R.plurals.cartes_installees_resume, regions, regions, taille(it))
                }
            },
            action = ouvrirInstallation,
        )
        Ligne(R.string.couches_titre, stringResource(R.string.parametres_couches), action = ouvrirCouches)
        Bascule(R.string.wifi_titre, R.string.wifi_detail, reglages.wifiSeulement) { choix ->
            portee.launch {
                contexte.changerReglages { it.copy(wifiSeulement = choix) }
                if (choix) installation.limiterAuWifi()
            }
        }
        Bascule(R.string.verification_titre, R.string.verification_detail, reglages.verifierMisesAJour) { choix ->
            regler { it.copy(verifierMisesAJour = choix) }
        }
        if (regions != null && regions > 0) {
            Ligne(
                R.string.verification_maintenant,
                when {
                    verificationEnCours -> stringResource(R.string.verification_en_cours)
                    verification == ResultatVerification.A_JOUR -> stringResource(R.string.verification_a_jour)
                    verification == ResultatVerification.ECHEC -> stringResource(R.string.installation_liste_echec)
                    verification == ResultatVerification.INCOMPATIBLE ->
                        stringResource(R.string.installation_liste_incompatible)
                    else -> null
                },
                annoncer = true,
            ) {
                if (!verificationEnCours) {
                    verificationEnCours = true
                    portee.launch {
                        // Une mise à jour offerte s'affiche dans une boîte de dialogue, par-dessus cet écran.
                        verification = installation.chercherMisesAJour()
                        verificationEnCours = false
                    }
                }
            }
        }
        HorizontalDivider()

        Section(R.string.parametres_affichage)
        val choixCarte = affichage
        if (choixCarte != null && installes != null) {
            val imagerie = installes.orEmpty().keys.any { it.couche == Couche.SATELLITE }
            Bascule(
                R.string.couches_satellite,
                if (imagerie) R.string.parametres_satellite else R.string.couches_satellite_absent,
                active = choixCarte.satellite && imagerie,
                permis = imagerie,
            ) { choix -> montrer { it.copy(satellite = choix) } }
            Opacite(choixCarte.opacite) { choix -> montrer { it.copy(opacite = choix) } }
        }
        Ligne(R.string.theme_titre, stringResource(reglages.theme.libelle)) { dialogue = Dialogue.THEME }
        Ligne(R.string.coordonnees_titre, stringResource(reglages.coordonnees.libelle)) {
            dialogue = Dialogue.COORDONNEES
        }
        Bascule(R.string.ecran_titre, R.string.ecran_detail, reglages.ecranAllume) { choix ->
            regler { it.copy(ecranAllume = choix) }
        }
        Ligne(R.string.performance_titre, stringResource(reglages.performance.libelle)) {
            dialogue = Dialogue.PERFORMANCE
        }
        HorizontalDivider()
        Ligne(R.string.apropos_titre, null, action = ouvrirAPropos)
    }

    when (dialogue) {
        Dialogue.THEME -> DialogueChoix(
            R.string.theme_titre, Theme.entries, reglages.theme, Theme::libelle, fermer = { dialogue = null },
        ) { choix -> regler { it.copy(theme = choix) } }
        Dialogue.COORDONNEES -> DialogueChoix(
            R.string.coordonnees_titre,
            FormatCoordonnees.entries,
            reglages.coordonnees,
            FormatCoordonnees::libelle,
            fermer = { dialogue = null },
        ) { choix -> regler { it.copy(coordonnees = choix) } }
        Dialogue.PERFORMANCE -> DialogueChoix(
            R.string.performance_titre,
            ModePerformance.entries,
            reglages.performance,
            ModePerformance::libelle,
            fermer = { dialogue = null },
            detail = ModePerformance::detail,
        ) { choix -> regler { it.copy(performance = choix) } }
        null -> Unit
    }
}

@Composable
private fun Section(@StringRes titre: Int) {
    Text(
        stringResource(titre),
        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

/** [annoncer] : TalkBack lit le détail quand il change. */
@Composable
private fun Ligne(@StringRes titre: Int, detail: String?, annoncer: Boolean = false, action: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = action)
            .heightIn(min = 56.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(stringResource(titre), style = MaterialTheme.typography.titleMedium)
        if (detail != null) {
            Detail(detail, if (annoncer) Modifier.annonce() else Modifier)
        }
    }
}

/** La valeur est enregistrée quand le doigt quitte le curseur. */
@Composable
private fun Opacite(opacite: Int, changer: (Int) -> Unit) {
    var valeur by remember(opacite) { mutableFloatStateOf(opacite.toFloat()) }
    val titre = stringResource(R.string.opacite_titre)
    val pourcentage = stringResource(R.string.pourcentage, valeur.roundToInt())
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(titre, style = MaterialTheme.typography.titleMedium)
        Detail(stringResource(R.string.opacite_detail, pourcentage))
        Slider(
            value = valeur,
            onValueChange = { valeur = it },
            modifier = Modifier.semantics {
                contentDescription = titre
                stateDescription = pourcentage
            },
            valueRange = OPACITES.first.toFloat()..OPACITES.last.toFloat(),
            // Une valeur tous les 10 %, sans compter les deux extrémités.
            steps = (OPACITES.last - OPACITES.first) / 10 - 1,
            onValueChangeFinished = { changer(valeur.roundToInt()) },
        )
    }
}

@Composable
private fun <T> DialogueChoix(
    @StringRes titre: Int,
    choix: List<T>,
    actuel: T,
    libelle: (T) -> Int,
    fermer: () -> Unit,
    detail: ((T) -> Int)? = null,
    choisir: (T) -> Unit,
) {
    AlertDialog(
        onDismissRequest = fermer,
        title = { Text(stringResource(titre)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                for (valeur in choix) {
                    Choix(stringResource(libelle(valeur)), valeur == actuel, detail = detail?.let { stringResource(it(valeur)) }) {
                        choisir(valeur)
                        fermer()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = fermer) { Text(stringResource(R.string.annuler)) } },
    )
}
