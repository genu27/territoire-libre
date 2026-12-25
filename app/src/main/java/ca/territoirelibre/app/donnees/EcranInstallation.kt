package ca.territoirelibre.app.donnees

import android.Manifest
import android.content.pm.PackageManager
import android.database.SQLException
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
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
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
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
import ca.territoirelibre.app.statut.COULEUR_PRIVE
import ca.territoirelibre.app.ui.PageSecondaire
import ca.territoirelibre.app.ui.taille
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException

/** Le seul écran des cartes : choix des régions, suivi du téléchargement et retrait. */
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
    var actif by remember { mutableStateOf(false) }
    LaunchedEffect(etat) {
        when (val actuel = etat) {
            is EtatInstallation.EnCours -> {
                suivi = true
                actif = true
                actuel.avancement?.let { dernier = it }
            }
            is EtatInstallation.EnAttente -> {
                suivi = true
                actif = true
                // Un travail tout juste lancé commence de lui-même avant la fin de ce délai.
                delay(2_000)
                installation.reprendre(actuel)
            }
            EtatInstallation.Terminee -> {
                dernier = null
                // Seulement à la fin : une rotation ne doit pas effacer un nouveau choix.
                if (actif) choixRegions.value = emptyList()
                actif = false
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

    // Sans réseau, la liste enregistrée permet encore de suivre un téléchargement et de retirer des cartes.
    val termine = suivi && etat == EtatInstallation.Terminee
    val enregistre by produceState<Manifeste?>(null) { value = installation.manifesteEnregistre() }
    val liste = (manifeste as? EtatManifeste.Pret)?.manifeste ?: enregistre.takeIf { demandes != null || !installes.isNullOrEmpty() }
    val actuel = etat
    val versions = installes
    when {
        actuel == null || liste != null && versions == null ->
            PageSecondaire(stringResource(R.string.installation_titre), retour) {}
        liste != null && versions != null ->
            Selection(
                installation, liste, versions, actuel, demandes, dernier, choixRegions, choixSatellite,
                termine, ouvrirCarte, retour,
                avis = {
                    val etatListe = manifeste
                    if (etatListe is EtatManifeste.Echec && demandes == null) {
                        ListeIndisponible(etatListe, R.string.installation_liste_ancienne) { portee.launch { installation.chargerManifeste() } }
                    }
                },
            )
        else -> PageSecondaire(stringResource(R.string.installation_titre), retour) {
            val etatListe = manifeste
            if (etatListe is EtatManifeste.Echec) {
                ListeIndisponible(etatListe, R.string.installation_liste_echec) { portee.launch { installation.chargerManifeste() } }
            } else {
                Text(stringResource(R.string.installation_chargement), Modifier.padding(16.dp))
            }
        }
    }
}

@Composable
private fun ListeIndisponible(etat: EtatManifeste.Echec, @StringRes sansReseau: Int, reessayer: () -> Unit) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val texte = if (etat.incompatible) R.string.installation_liste_incompatible else sansReseau
        Text(stringResource(texte), Modifier.annonce())
        OutlinedButton(onClick = reessayer) { Text(stringResource(R.string.installation_reessayer)) }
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
    avis: @Composable () -> Unit,
) {
    val contexte = LocalContext.current
    var cochees by choixRegions
    var satellite by choixSatellite
    val wifiSeulement = LocalReglages.current.wifiSeulement
    var confirmer by rememberSaveable { mutableStateOf(false) }

    val offertes = manifeste.regions.associateWith { it.aTelecharger(installes, satellite) }
    val disponibles = offertes.filterValues { it.isNotEmpty() }.keys.map { it.numero }
    val paquets = offertes.filterKeys { it.numero in cochees }.values.flatten()

    val portee = rememberCoroutineScope()
    var aRetirer by rememberSaveable { mutableStateOf<Int?>(null) }
    var retrait by remember { mutableStateOf<Int?>(null) }
    var retraitEchoue by rememberSaveable { mutableStateOf(false) }

    val espaceLibre = remember(installes, retrait) { installation.espaceLibre }
    val espaceUtilise by produceState<Long?>(null, installes, retrait) { value = installation.espaceOccupe() }
    // Le choix est verrouillé jusqu'à la fin, à l'annulation ou à « Modifier la sélection ».
    val verrouille = demandes != null || retrait != null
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
                else -> Total(paquets, disponibles.isEmpty(), espaceLibre, espaceUtilise, permis = retrait == null) {
                    if (!wifiSeulement && installation.reseauLimite) confirmer = true else lancer(donneesCellulaires = false)
                }
            }
        },
    ) {
        avis()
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
            val presents = region.paquets.filter { it.cle in installes }
            LigneRegion(
                region.nom,
                etatRegion(presents, manquants, regions[region.numero], retrait == region.numero),
                cochee = region.numero in cochees,
                installee = regions[region.numero]?.terminee ?: manquants.isEmpty(),
                verrouille = verrouille,
                avancement = regions[region.numero],
                // Le téléchargement et le retrait ne se font jamais en même temps.
                retirer = { aRetirer = region.numero }.takeIf { presents.isNotEmpty() && !etat.active && retrait == null },
            ) { cochee ->
                cochees = if (cochee) cochees + region.numero else cochees - region.numero
            }
        }
    }

    if (confirmer) {
        DialogueCellulaire(paquets.sumOf { it.taille }, fermer = { confirmer = false }, lancer = ::lancer)
    }
    aRetirer?.let { region ->
        val cles = installes.keys.filter { it.region == region }
        DialogueRetrait(
            nom = manifeste.nomRegion(region),
            // Sans carte de base, l'imagerie est tout ce que la région contient.
            imagerieSeparee = cles.any { it.couche == Couche.SATELLITE } && cles.size > 1,
            fermer = { aRetirer = null },
        ) { satelliteSeulement ->
            aRetirer = null
            retrait = region
            // Sinon, la région retirée serait aussitôt choisie pour un nouveau téléchargement.
            cochees = cochees - region
            portee.launch {
                try {
                    installation.retirer(region, satelliteSeulement)
                } catch (_: IOException) {
                    retraitEchoue = true
                } catch (_: SQLException) {
                    retraitEchoue = true
                } finally {
                    retrait = null
                }
            }
        }
    }
    if (retraitEchoue) DialogueRetraitEchoue { retraitEchoue = false }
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

/** Texte écrit sous le nom d'une région, avec l'espace qu'elle occupe ou qu'elle demande. */
@Composable
private fun etatRegion(
    presents: List<Paquet>,
    manquants: List<Paquet>,
    avancement: AvancementRegion?,
    retrait: Boolean,
): String {
    // Approximatif une fois installé : une tuile à la limite de deux régions n'est enregistrée qu'une fois.
    val occupe = taille(presents.sumOf { it.installe })
    val demande = taille(manquants.sumOf { it.installe })
    val imagerie = presents.any { it.cle.couche == Couche.SATELLITE }
    return when {
        retrait -> stringResource(R.string.retrait_en_cours)
        avancement != null && !avancement.terminee -> when (avancement.etape) {
            null -> stringResource(R.string.installation_region_attente)
            Etape.TELECHARGEMENT -> stringResource(R.string.installation_avancement, avancement.pourcentage)
            Etape.VERIFICATION -> stringResource(R.string.installation_region_verification)
            Etape.INSTALLATION -> stringResource(R.string.installation_region_installation)
        }
        presents.isEmpty() -> demande
        manquants.isEmpty() || avancement != null ->
            stringResource(if (imagerie) R.string.region_installee else R.string.region_sans_imagerie, occupe)
        manquants.any { m -> presents.any { it.cle == m.cle } } -> stringResource(R.string.region_a_mettre_a_jour, demande)
        manquants.all { it.cle.couche == Couche.SATELLITE } -> stringResource(R.string.region_ajouter_imagerie, demande)
        else -> stringResource(R.string.region_a_completer, demande)
    }
}

/**
 * [avancement] est nul pour une région qui ne fait pas partie du téléchargement en cours,
 * et [retirer], quand rien ne peut être retiré.
 */
@Composable
private fun LigneRegion(
    nom: String,
    detail: String,
    cochee: Boolean,
    installee: Boolean,
    verrouille: Boolean,
    avancement: AvancementRegion?,
    retirer: (() -> Unit)?,
    changer: (Boolean) -> Unit,
) {
    val modifiable = !installee && !verrouille
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .weight(1f)
                .toggleable(cochee || installee, enabled = modifiable, role = Role.Checkbox, onValueChange = changer)
                .heightIn(min = 60.dp)
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Checkbox(cochee || installee, onCheckedChange = null, enabled = modifiable || cochee && !installee)
            Titre(nom, detail, Modifier.weight(1f))
        }
        // La même place sert à l'anneau, puis à la corbeille.
        Box(Modifier.padding(end = 4.dp).size(48.dp), contentAlignment = Alignment.Center) {
            if (avancement != null && !avancement.terminee) {
                Anneau(avancement.pourcentage)
            } else if (retirer != null) {
                IconButton(onClick = retirer) {
                    Icon(
                        painterResource(R.drawable.ic_retirer),
                        stringResource(R.string.retrait_region_nom, nom),
                        tint = Color(COULEUR_PRIVE),
                    )
                }
            }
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

/** [permis] est faux pendant un retrait. */
@Composable
private fun Total(
    paquets: List<Paquet>,
    toutInstalle: Boolean,
    espaceLibre: Long,
    espaceUtilise: Long?,
    permis: Boolean,
    telecharger: () -> Unit,
) = Bas {
    val manque = espaceRequis(paquets) - espaceLibre
    TitreBas(
        when {
            toutInstalle -> stringResource(R.string.installation_tout_installe)
            paquets.isEmpty() -> stringResource(R.string.installation_aucune)
            else -> stringResource(R.string.installation_espace, taille(paquets.sumOf { it.installe }))
        },
    )
    if (paquets.isNotEmpty() && manque > 0) {
        Text(
            stringResource(R.string.installation_espace_insuffisant, taille(manque)),
            Modifier.annonce(),
            color = MaterialTheme.colorScheme.error,
        )
    } else {
        val libre = stringResource(R.string.installation_espace_libre, taille(espaceLibre))
        val utilise = espaceUtilise?.takeIf { paquets.isEmpty() && it > 0 }
            ?.let { stringResource(R.string.installation_espace_utilise, taille(it)) }
        DetailBas(listOfNotNull(utilise, libre).joinToString("\n"))
    }
    if (!toutInstalle) {
        Button(telecharger, PleineLargeur, enabled = permis && paquets.isNotEmpty() && manque <= 0) {
            Text(stringResource(R.string.installation_telecharger))
        }
    }
}
