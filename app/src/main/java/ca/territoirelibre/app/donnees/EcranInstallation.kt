package ca.territoirelibre.app.donnees

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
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

    // Rien n'est coché au départ : tout le Québec pèse plus de 5 Go.
    val choixRegions = rememberSaveable { mutableStateOf(listOf<Int>()) }
    val choixSatellite = rememberSaveable { mutableStateOf(true) }

    // Un téléchargement suivi ici annonce sa fin, mais pas si l'écran est rouvert plus tard.
    var suivi by rememberSaveable { mutableStateOf(false) }
    // Garde les anneaux où ils étaient rendus pendant une coupure du réseau.
    var dernier by remember { mutableStateOf<Avancement?>(null) }
    LaunchedEffect(etat) {
        when (val actuel = etat) {
            is EtatInstallation.EnCours -> {
                suivi = true
                actuel.avancement?.let { dernier = it }
            }
            is EtatInstallation.EnAttente -> {
                suivi = true
                // Un travail tout juste lancé commence de lui-même avant la fin de ce délai.
                delay(2_000)
                installation.reprendre(actuel)
            }
            EtatInstallation.Terminee -> {
                dernier = null
                choixRegions.value = emptyList()
            }
            is EtatInstallation.Echec, EtatInstallation.Inactive -> {
                suivi = false
                dernier = null
            }
            null -> Unit
        }
    }

    val demandes = when (val actuel = etat) {
        is EtatInstallation.EnCours -> actuel.paquets
        is EtatInstallation.EnAttente -> actuel.paquets
        is EtatInstallation.Echec -> actuel.paquets
        else -> null
    }
    // Après une annulation, la même sélection reste cochée.
    LaunchedEffect(demandes) {
        if (demandes != null) choixRegions.value = demandes.map { it.region }.distinct()
    }

    // Un écran ouvert sans réseau n'a pas pu lire la liste : réessayer dès que le téléchargement avance.
    val avance = etat is EtatInstallation.EnCours
    LaunchedEffect(avance) { if (avance) installation.chargerManifeste() }

    // Le téléchargement suit la liste enregistrée, qui reste lisible sans réseau.
    val termine = suivi && etat == EtatInstallation.Terminee
    val enregistre by produceState<Manifeste?>(null) { value = installation.manifesteEnregistre() }
    val liste = (manifeste as? EtatManifeste.Pret)?.manifeste ?: enregistre.takeIf { demandes != null || termine }
    val actuel = etat
    val versions = installes
    when {
        actuel == null || liste != null && versions == null ->
            PageSecondaire(stringResource(R.string.installation_titre), retour) {}
        liste != null && versions != null ->
            Selection(
                installation, liste, versions, actuel, demandes, dernier, choixRegions, choixSatellite,
                termine, ouvrirCarte, retour,
            )
        else -> PageSecondaire(stringResource(R.string.installation_titre), retour) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                val etatListe = manifeste
                if (etatListe is EtatManifeste.Echec) {
                    val texte = if (etatListe.incompatible) {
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

/** TalkBack lit le texte quand il change. */
private fun Modifier.annonce() = semantics { liveRegion = LiveRegionMode.Polite }

/** Bas de l'écran. Il défile si les caractères agrandis le rendent trop haut. */
@Composable
private fun Bas(contenu: @Composable ColumnScope.() -> Unit) {
    Surface {
        Column(
            Modifier.windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
            ),
        ) {
            HorizontalDivider()
            Column(
                Modifier.fillMaxWidth().heightIn(max = 340.dp).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                content = contenu,
            )
        }
    }
}

@Composable
private fun TitreBas(texte: String, modifier: Modifier = Modifier) =
    Text(texte, modifier, style = MaterialTheme.typography.titleMedium)

@Composable
private fun DetailBas(texte: String, modifier: Modifier = Modifier) = Text(
    texte,
    modifier,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

private val PleineLargeur = Modifier.fillMaxWidth().padding(top = 8.dp)

@Composable
private fun BasEnCours(avancement: Avancement?, regions: Collection<AvancementRegion>, annuler: () -> Unit) = Bas {
    TitreBas(
        if (avancement == null) {
            stringResource(R.string.installation_preparation)
        } else {
            stringResource(R.string.installation_avancement, avancement.pourcentage)
        },
    )
    // Seule cette ligne est annoncée : le pourcentage change sans arrêt.
    DetailBas(
        stringResource(R.string.installation_regions_faites, regions.count { it.terminee }, regions.size),
        Modifier.annonce(),
    )
    DetailBas(stringResource(R.string.installation_poursuite))
    OutlinedButton(annuler, PleineLargeur) { Text(stringResource(R.string.installation_annuler)) }
}

@Composable
private fun BasEnAttente(etat: EtatInstallation.EnAttente, utiliserCellulaire: () -> Unit, annuler: () -> Unit) {
    // Un travail tout juste lancé passe par cet état un court instant.
    var attendre by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1_000)
        attendre = true
    }
    Bas {
        if (attendre) {
            val texte = if (etat.wifi) R.string.installation_attente_wifi else R.string.installation_attente_reseau
            TitreBas(stringResource(texte), Modifier.annonce())
            DetailBas(stringResource(R.string.installation_attente_detail))
            if (etat.wifi && !LocalReglages.current.wifiSeulement) {
                OutlinedButton(utiliserCellulaire, PleineLargeur) {
                    Text(stringResource(R.string.installation_utiliser_cellulaire))
                }
            }
        } else {
            TitreBas(stringResource(R.string.installation_preparation))
        }
        OutlinedButton(annuler, PleineLargeur) { Text(stringResource(R.string.installation_annuler)) }
    }
}

@Composable
private fun BasEchec(erreur: ErreurInstallation, reessayer: () -> Unit, modifier: () -> Unit) = Bas {
    val texte = when (erreur) {
        ErreurInstallation.RESEAU -> R.string.erreur_reseau
        ErreurInstallation.ESPACE -> R.string.erreur_espace
        ErreurInstallation.PAQUET -> R.string.erreur_paquet
        ErreurInstallation.INTERNE -> R.string.erreur_interne
    }
    TitreBas(stringResource(texte), Modifier.annonce())
    Button(reessayer, PleineLargeur) { Text(stringResource(R.string.installation_reessayer)) }
    OutlinedButton(modifier, Modifier.fillMaxWidth()) { Text(stringResource(R.string.installation_modifier)) }
}

@Composable
private fun BasTermine(ouvrirCarte: () -> Unit) = Bas {
    TitreBas(stringResource(R.string.installation_terminee), Modifier.annonce())
    Button(ouvrirCarte, PleineLargeur) { Text(stringResource(R.string.installation_voir_carte)) }
}

@Composable
private fun Selection(
    installation: Installation,
    manifeste: Manifeste,
    installes: Map<ClePaquet, String>,
    etat: EtatInstallation,
    demandes: Set<ClePaquet>?,
    avancement: Avancement?,
    choixRegions: MutableState<List<Int>>,
    choixSatellite: MutableState<Boolean>,
    termine: Boolean,
    ouvrirCarte: () -> Unit,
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
    // Le choix est verrouillé jusqu'à la fin, à l'annulation ou à « Modifier la sélection ».
    val verrouille = demandes != null
    val regions = if (etat.active) {
        avancementRegions(manifeste.paquets(demandes.orEmpty()), installes, avancement)
    } else {
        emptyMap()
    }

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
            when {
                etat is EtatInstallation.EnCours -> BasEnCours(etat.avancement, regions.values, installation::annuler)
                etat is EtatInstallation.EnAttente -> BasEnAttente(
                    etat,
                    utiliserCellulaire = { installation.lancer(etat.paquets, donneesCellulaires = true) },
                    annuler = installation::annuler,
                )
                etat is EtatInstallation.Echec -> BasEchec(
                    etat.erreur,
                    // Sans Wi-Fi, l'attente offre ensuite les données cellulaires.
                    reessayer = { installation.lancer(etat.paquets, donneesCellulaires = false) },
                    modifier = installation::annuler,
                )
                termine && paquets.isEmpty() -> BasTermine(ouvrirCarte)
                else -> Total(paquets, disponibles.isEmpty(), espaceLibre) {
                    if (!wifiSeulement && installation.reseauLimite) confirmer = true else lancer(donneesCellulaires = false)
                }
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
                .toggleable(satellite, enabled = !verrouille, role = Role.Switch, onValueChange = { satellite = it })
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
            // En gris, il semblerait désactivé : l'imagerie choisie fait partie du téléchargement.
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
                    .triStateToggleable(tout, enabled = !verrouille, role = Role.Checkbox) {
                        cochees = if (tout == ToggleableState.On) emptyList() else disponibles
                    }
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TriStateCheckbox(state = tout, onClick = null, enabled = !verrouille)
                Text(stringResource(R.string.installation_toutes), style = MaterialTheme.typography.titleMedium)
            }
            HorizontalDivider()
        }
        offertes.forEach { (region, manquants) ->
            LigneRegion(region, manquants, region.numero in cochees, verrouille, regions[region.numero]) { cochee ->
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

/** [avancement] est nul pour une région qui ne fait pas partie du téléchargement en cours. */
@Composable
private fun LigneRegion(
    region: Region,
    manquants: List<Paquet>,
    cochee: Boolean,
    verrouille: Boolean,
    avancement: AvancementRegion?,
    changer: (Boolean) -> Unit,
) {
    val installee = avancement?.terminee ?: manquants.isEmpty()
    val modifiable = !installee && !verrouille
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(cochee || installee, enabled = modifiable, role = Role.Checkbox, onValueChange = changer)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Checkbox(cochee || installee, onCheckedChange = null, enabled = modifiable || cochee && !installee)
        val detail = when {
            installee -> stringResource(R.string.installation_region_installee)
            avancement == null -> taille(manquants.sumOf { it.installe })
            else -> when (avancement.etape) {
                null -> stringResource(R.string.installation_region_attente)
                Etape.TELECHARGEMENT -> stringResource(R.string.installation_avancement, avancement.pourcentage)
                Etape.VERIFICATION -> stringResource(R.string.installation_region_verification)
                Etape.INSTALLATION -> stringResource(R.string.installation_region_installation)
            }
        }
        Titre(region.nom, detail, Modifier.weight(1f))
        if (installee) {
            Icon(painterResource(R.drawable.ic_coche), null, Modifier.size(28.dp), MaterialTheme.colorScheme.primary)
        } else if (avancement != null) {
            Anneau(avancement.pourcentage)
        }
    }
}

/** Contour qui se remplit avec le pourcentage réel, déjà écrit sous le nom : TalkBack l'ignore. */
@Composable
private fun Anneau(pourcentage: Int) {
    val part by animateFloatAsState(pourcentage / 100f, label = "avancement")
    CircularProgressIndicator(
        progress = { part },
        modifier = Modifier.size(28.dp).clearAndSetSemantics {},
        color = MaterialTheme.colorScheme.primary,
        strokeWidth = 4.dp,
        trackColor = MaterialTheme.colorScheme.outlineVariant,
        gapSize = 0.dp,
    )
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
private fun Total(paquets: List<Paquet>, toutInstalle: Boolean, espaceLibre: Long, telecharger: () -> Unit) = Bas {
    val manque = espaceRequis(paquets) - espaceLibre
    if (toutInstalle) {
        Text(stringResource(R.string.installation_tout_installe))
    } else {
        TitreBas(
            if (paquets.isEmpty()) {
                stringResource(R.string.installation_aucune)
            } else {
                stringResource(R.string.installation_espace, taille(paquets.sumOf { it.installe }))
            },
        )
        if (manque > 0) {
            Text(
                stringResource(R.string.installation_espace_insuffisant, taille(manque)),
                Modifier.annonce(),
                color = MaterialTheme.colorScheme.error,
            )
        } else {
            DetailBas(stringResource(R.string.installation_espace_libre, taille(espaceLibre)))
        }
        Button(telecharger, PleineLargeur, enabled = paquets.isNotEmpty() && manque <= 0) {
            Text(stringResource(R.string.installation_telecharger))
        }
    }
}
