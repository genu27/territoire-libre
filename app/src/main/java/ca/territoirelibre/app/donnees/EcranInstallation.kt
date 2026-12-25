package ca.territoirelibre.app.donnees

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.parametres.LocalReglages
import ca.territoirelibre.app.ui.PageSecondaire
import ca.territoirelibre.app.ui.taille
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Choix des régions, puis suivi du téléchargement. */
@Composable
fun EcranInstallation(installation: Installation, retour: () -> Unit, ouvrirCarte: () -> Unit) {
    val etat by installation.etat.collectAsState(null)
    val manifeste by installation.manifeste.collectAsState()
    val installes by installation.installes.collectAsState(null)
    val portee = rememberCoroutineScope()

    LaunchedEffect(installation) {
        installation.ouvrir()
        installation.chargerManifeste()
    }

    // Rien n'est coché au départ : tout le Québec pèse plus de 5 Go. Conservé après une annulation.
    val choixRegions = rememberSaveable { mutableStateOf(listOf<Int>()) }
    val choixSatellite = rememberSaveable { mutableStateOf(true) }

    // La carte s'ouvre à la fin d'un téléchargement suivi ici, mais pas si l'écran est rouvert plus tard.
    var suivi by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(etat) {
        when (val actuel = etat) {
            is EtatInstallation.EnCours -> suivi = true
            is EtatInstallation.EnAttente -> {
                suivi = true
                // Un travail tout juste lancé commence de lui-même avant la fin de ce délai.
                delay(2_000)
                installation.reprendre(actuel)
            }
            EtatInstallation.Terminee -> if (suivi) ouvrirCarte()
            is EtatInstallation.Echec, EtatInstallation.Inactive -> suivi = false
            null -> Unit
        }
    }

    when (val actuel = etat) {
        null -> PageSecondaire(stringResource(R.string.installation_titre), retour) {}
        is EtatInstallation.EnCours -> Suivi(retour) { EnCours(actuel.avancement, installation::annuler) }
        is EtatInstallation.EnAttente -> Suivi(retour) {
            EnAttente(
                actuel,
                utiliserCellulaire = { installation.lancer(actuel.paquets, donneesCellulaires = true) },
                annuler = installation::annuler,
            )
        }
        is EtatInstallation.Echec -> Suivi(retour) {
            Echec(
                actuel.erreur,
                // Sans Wi-Fi, l'écran d'attente offre ensuite les données cellulaires.
                reessayer = { installation.lancer(actuel.paquets, donneesCellulaires = false) },
                modifier = installation::annuler,
            )
        }
        EtatInstallation.Inactive, EtatInstallation.Terminee -> {
            val liste = manifeste
            val versions = installes
            if (liste is EtatManifeste.Pret && versions != null) {
                Selection(installation, liste.manifeste, versions, choixRegions, choixSatellite, retour)
            } else {
                Suivi(retour) {
                    if (liste is EtatManifeste.Echec) {
                        val texte = if (liste.incompatible) {
                            R.string.installation_liste_incompatible
                        } else {
                            R.string.installation_liste_echec
                        }
                        Text(stringResource(texte), Modifier.annonce())
                        Button(onClick = { portee.launch { installation.chargerManifeste() } }) {
                            Text(stringResource(R.string.installation_reessayer))
                        }
                    } else {
                        Text(stringResource(R.string.installation_chargement))
                    }
                }
            }
        }
    }
}

/** TalkBack lit le texte quand il change. */
private fun Modifier.annonce() = semantics { liveRegion = LiveRegionMode.Polite }

@Composable
private fun Suivi(retour: () -> Unit, contenu: @Composable ColumnScope.() -> Unit) {
    PageSecondaire(stringResource(R.string.installation_titre), retour) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = contenu)
    }
}

@Composable
private fun EnCours(avancement: Avancement?, annuler: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Cercle(avancement)
        Text(
            if (avancement == null) {
                stringResource(R.string.installation_preparation)
            } else {
                stringResource(avancement.etape.texte, avancement.nomRegion)
            },
            Modifier.annonce(),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.installation_poursuite),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        OutlinedButton(onClick = annuler) { Text(stringResource(R.string.installation_annuler)) }
    }
}

/** Contour qui se remplit avec le pourcentage réel. Il tourne pendant la préparation, qui n'a pas de durée connue. */
@Composable
private fun Cercle(avancement: Avancement?) {
    val taille = Modifier.size(176.dp)
    val trait = 12.dp
    val piste = MaterialTheme.colorScheme.outlineVariant
    if (avancement == null) {
        CircularProgressIndicator(taille, strokeWidth = trait, trackColor = piste)
        return
    }
    val part by animateFloatAsState(avancement.pourcentage / 100f, label = "avancement")
    Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(progress = { part }, modifier = taille, strokeWidth = trait, trackColor = piste)
        // TalkBack lit déjà le pourcentage du cercle.
        Text(
            stringResource(R.string.installation_pourcentage, avancement.pourcentage),
            Modifier.clearAndSetSemantics {},
            style = MaterialTheme.typography.headlineMedium,
        )
    }
}

@Composable
private fun EnAttente(etat: EtatInstallation.EnAttente, utiliserCellulaire: () -> Unit, annuler: () -> Unit) {
    val texte = if (etat.wifi) R.string.installation_attente_wifi else R.string.installation_attente_reseau
    Text(stringResource(texte), Modifier.annonce(), style = MaterialTheme.typography.titleMedium)
    Text(
        stringResource(R.string.installation_attente_detail),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (etat.wifi && !LocalReglages.current.wifiSeulement) {
        OutlinedButton(onClick = utiliserCellulaire) {
            Text(stringResource(R.string.installation_utiliser_cellulaire))
        }
    }
    OutlinedButton(onClick = annuler) { Text(stringResource(R.string.installation_annuler)) }
}

@Composable
private fun Echec(erreur: ErreurInstallation, reessayer: () -> Unit, modifier: () -> Unit) {
    val texte = when (erreur) {
        ErreurInstallation.RESEAU -> R.string.erreur_reseau
        ErreurInstallation.ESPACE -> R.string.erreur_espace
        ErreurInstallation.PAQUET -> R.string.erreur_paquet
        ErreurInstallation.INTERNE -> R.string.erreur_interne
    }
    Text(stringResource(texte), Modifier.annonce(), style = MaterialTheme.typography.titleMedium)
    Button(onClick = reessayer) { Text(stringResource(R.string.installation_reessayer)) }
    OutlinedButton(onClick = modifier) { Text(stringResource(R.string.installation_modifier)) }
}

@Composable
private fun Selection(
    installation: Installation,
    manifeste: Manifeste,
    installes: Map<ClePaquet, String>,
    choixRegions: MutableState<List<Int>>,
    choixSatellite: MutableState<Boolean>,
    retour: () -> Unit,
) {
    val contexte = LocalContext.current
    var cochees by choixRegions
    var satellite by choixSatellite
    val wifiSeulement = LocalReglages.current.wifiSeulement
    var confirmer by rememberSaveable { mutableStateOf(false) }

    val offertes = manifeste.regions.associateWith { it.aTelecharger(installes, satellite) }
    val disponibles = offertes.filterValues { it.isNotEmpty() }.keys.map { it.numero }
    val paquets = offertes.filterKeys { it.numero in cochees }.values.flatten()
    val espaceLibre = remember(installes) { installation.espaceLibre }

    // Le téléchargement a lieu même en cas de refus : seule la notification sera absente.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    fun lancer(donneesCellulaires: Boolean) {
        installation.lancer(paquets.map { it.cle }.toSet(), donneesCellulaires)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            contexte.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    PageSecondaire(
        titre = stringResource(R.string.installation_titre),
        retour = retour,
        bas = {
            Total(paquets, disponibles.isEmpty(), espaceLibre) {
                if (!wifiSeulement && installation.reseauLimite) confirmer = true else lancer(donneesCellulaires = false)
            }
        },
    ) {
        Text(stringResource(R.string.installation_intro), Modifier.padding(16.dp))
        HorizontalDivider()
        val octetsSatellite = manifeste.regions.filter { it.numero in cochees }
            .flatMap { it.aTelecharger(installes, satellite = true) }
            .filter { it.cle.couche == Couche.SATELLITE }
            .sumOf { it.installe }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(satellite, role = Role.Switch, onValueChange = { satellite = it })
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Titre(
                stringResource(R.string.installation_satellite),
                if (octetsSatellite > 0) {
                    stringResource(R.string.installation_satellite_taille, taille(octetsSatellite))
                } else {
                    stringResource(R.string.installation_satellite_detail)
                },
                Modifier.weight(1f),
            )
            Switch(checked = satellite, onCheckedChange = null)
        }
        HorizontalDivider()
        if (disponibles.isNotEmpty()) {
            val tout = when (disponibles.count { it in cochees }) {
                0 -> ToggleableState.Off
                disponibles.size -> ToggleableState.On
                else -> ToggleableState.Indeterminate
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .triStateToggleable(tout, role = Role.Checkbox) {
                        cochees = if (tout == ToggleableState.On) emptyList() else disponibles
                    }
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TriStateCheckbox(state = tout, onClick = null)
                Text(stringResource(R.string.installation_toutes), style = MaterialTheme.typography.titleMedium)
            }
            HorizontalDivider()
        }
        offertes.forEach { (region, manquants) ->
            LigneRegion(region, manquants, region.numero in cochees) { cochee ->
                cochees = if (cochee) cochees + region.numero else cochees - region.numero
            }
        }
    }

    if (confirmer) {
        DialogueCellulaire(paquets.sumOf { it.taille }, fermer = { confirmer = false }, lancer = ::lancer)
    }
}

/** Avertit des frais possibles. [lancer] reçoit vrai si l'utilisateur accepte les données cellulaires. */
@Composable
fun DialogueCellulaire(octets: Long, fermer: () -> Unit, lancer: (Boolean) -> Unit) {
    AlertDialog(
        onDismissRequest = fermer,
        title = { Text(stringResource(R.string.cellulaire_titre)) },
        text = { Text(stringResource(R.string.cellulaire_texte, taille(octets))) },
        confirmButton = {
            TextButton(onClick = { fermer(); lancer(true) }) { Text(stringResource(R.string.cellulaire_continuer)) }
        },
        dismissButton = {
            TextButton(onClick = { fermer(); lancer(false) }) { Text(stringResource(R.string.cellulaire_attendre)) }
        },
    )
}

@Composable
private fun LigneRegion(region: Region, manquants: List<Paquet>, cochee: Boolean, changer: (Boolean) -> Unit) {
    val installee = manquants.isEmpty()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(cochee || installee, enabled = !installee, role = Role.Checkbox, onValueChange = changer)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Checkbox(checked = cochee || installee, onCheckedChange = null, enabled = !installee)
        val detail = if (installee) {
            stringResource(R.string.installation_region_installee)
        } else {
            taille(manquants.sumOf { it.installe })
        }
        Titre(region.nom, detail, Modifier.weight(1f))
    }
}

@Composable
private fun Titre(titre: String, detail: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(titre, style = MaterialTheme.typography.bodyLarge)
        Text(
            detail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Total(paquets: List<Paquet>, toutInstalle: Boolean, espaceLibre: Long, telecharger: () -> Unit) {
    val manque = espaceRequis(paquets) - espaceLibre
    Surface {
        Column(
            Modifier.windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
            ),
        ) {
            HorizontalDivider()
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (toutInstalle) {
                    Text(stringResource(R.string.installation_tout_installe))
                } else {
                    Text(
                        if (paquets.isEmpty()) {
                            stringResource(R.string.installation_aucune)
                        } else {
                            stringResource(R.string.installation_espace, taille(paquets.sumOf { it.installe }))
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (manque > 0) {
                        Text(
                            stringResource(R.string.installation_espace_insuffisant, taille(manque)),
                            Modifier.annonce(),
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        Text(
                            stringResource(R.string.installation_espace_libre, taille(espaceLibre)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = telecharger,
                        enabled = paquets.isNotEmpty() && manque <= 0,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    ) { Text(stringResource(R.string.installation_telecharger)) }
                }
            }
        }
    }
}
