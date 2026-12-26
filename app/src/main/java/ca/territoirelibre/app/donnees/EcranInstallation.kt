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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.parametres.LocalReglages
import ca.territoirelibre.app.territoire.COULEUR_PRIVE
import ca.territoirelibre.app.ui.PageSecondaire
import ca.territoirelibre.app.ui.taille
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException

/** Le seul écran des cartes : choix, suivi du téléchargement et retrait. [versFacultatives] : s'ouvre aux couches facultatives. */
@Composable
fun EcranInstallation(installation: Installation, versFacultatives: Boolean, retour: () -> Unit, ouvrirCarte: () -> Unit) {
    val etat by installation.etat.collectAsState(null)
    val manifeste by installation.manifeste.collectAsState()
    val catalogue by installation.catalogue.collectAsState()
    val installes by installation.installes.collectAsState(null)
    val portee = rememberCoroutineScope()

    LaunchedEffect(installation) {
        installation.ouvrir()
        installation.chargerManifeste()
    }

    // Rien n'est coché au départ : tout le Québec pèse plus de 5 Go.
    val choixRegions = rememberSaveable { mutableStateOf(listOf<Int>()) }
    val choixSatellite = rememberSaveable { mutableStateOf(true) }
    // Couches facultatives, par identifiant.
    val choixCouches = rememberSaveable { mutableStateOf(listOf<String>()) }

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
                if (actif) {
                    choixRegions.value = emptyList()
                    choixCouches.value = emptyList()
                }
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
    LaunchedEffect(demandes, catalogue) {
        // Sans le catalogue, une couche incluse passerait pour un choix.
        if (demandes != null && catalogue != null) {
            // Une couche peut être demandée seule : ses régions sont alors déjà installées.
            val incluses = catalogue?.couches.orEmpty().filter { it.incluse }.map { it.couche }
            val (essentiels, facultatifs) = demandes.partition { it.couche in Couche.ESSENTIELLES || it.couche in incluses }
            choixRegions.value = essentiels.map { it.region }.distinct()
            choixCouches.value = facultatifs.map { it.couche.id }.distinct()
        }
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
    // Une couche retirée du catalogue reste ici tant qu'elle est installée, pour pouvoir être retirée.
    val couches = catalogue?.couches.orEmpty().filter { couche -> couche.offerte || versions.orEmpty().keys.any { it.couche == couche.couche } }
    when {
        actuel == null || liste != null && versions == null ->
            PageSecondaire(stringResource(R.string.installation_titre), retour) {}
        liste != null && versions != null ->
            Selection(
                installation, liste, couches, versions, actuel, demandes, dernier, choixRegions, choixSatellite,
                choixCouches, versFacultatives,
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

/** Plus haut que tout écran : la section est alors placée en haut, ou aussi haut que la liste le permet. */
private const val HAUTEUR_VISEE = 10_000f

private val PleineLargeur = Modifier.fillMaxWidth().padding(top = 8.dp)

@Composable
private fun BasEnCours(avancement: Avancement?, regions: Collection<AvancementGroupe>, annuler: () -> Unit) = Bas {
    TitreBas(
        if (avancement == null) {
            stringResource(R.string.installation_preparation)
        } else {
            stringResource(R.string.installation_avancement, avancement.pourcentage)
        },
    )
    // Seule cette ligne est annoncée : le pourcentage change sans arrêt.
    if (regions.isNotEmpty()) {
        DetailBas(
            stringResource(R.string.installation_regions_faites, regions.count { it.terminee }, regions.size),
            Modifier.annonce(),
        )
    }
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
    catalogue: List<CoucheFacultative>,
    installes: Map<ClePaquet, String>,
    etat: EtatInstallation,
    demandes: Set<ClePaquet>?,
    avancement: Avancement?,
    choixRegions: MutableState<List<Int>>,
    choixSatellite: MutableState<Boolean>,
    choixCouches: MutableState<List<String>>,
    versFacultatives: Boolean,
    termine: Boolean,
    ouvrirCarte: () -> Unit,
    retour: () -> Unit,
    avis: @Composable () -> Unit,
) {
    val contexte = LocalContext.current
    var cochees by choixRegions
    var satellite by choixSatellite
    var couchesCochees by choixCouches
    val wifiSeulement = LocalReglages.current.wifiSeulement
    var confirmer by rememberSaveable { mutableStateOf(false) }

    // Une couche incluse fait partie de chaque région. Retirée du catalogue, elle devient une couche ordinaire, qu'on peut retirer.
    val (incluses, couches) = catalogue.partition { it.incluse && it.offerte }
    val paquetsInclus = incluses.flatMap { it.paquets }
    val offertes = manifeste.regions.associateWith { region ->
        region.aTelecharger(installes, satellite) + incluses.flatMap { it.aTelecharger(installes, setOf(region.numero)) }
    }
    val disponibles = offertes.filterValues { it.isNotEmpty() }.keys.map { it.numero }
    val regionsInstallees = installes.keys.filter { it.couche == Couche.BASE }.map { it.region }.toSet()
    val regionsVisees = regionsInstallees + cochees
    // Une couche choisie couvre toutes les régions. Une couche déjà installée suit les régions ajoutées.
    val paquetsCouches = couches.flatMap { couche ->
        val regions = when {
            couche.couche.id in couchesCochees -> regionsVisees
            installes.keys.any { it.couche == couche.couche } -> cochees.toSet()
            else -> emptySet()
        }
        couche.aTelecharger(installes, regions)
    }
    val paquets = offertes.filterKeys { it.numero in cochees }.values.flatten() + paquetsCouches
    val toutInstalle = disponibles.isEmpty() && couches.all { it.aTelecharger(installes, regionsInstallees).isEmpty() }

    val portee = rememberCoroutineScope()
    var aRetirer by rememberSaveable { mutableStateOf<Int?>(null) }
    var retrait by remember { mutableStateOf<Int?>(null) }
    var coucheARetirer by rememberSaveable { mutableStateOf<String?>(null) }
    var retraitCouche by remember { mutableStateOf<Couche?>(null) }
    var retraitEchoue by rememberSaveable { mutableStateOf(false) }

    val espaceLibre = remember(installes, retrait, retraitCouche) { installation.espaceLibre }
    val espaceUtilise by produceState<Long?>(null, installes, retrait, retraitCouche) { value = installation.espaceOccupe() }
    // Le choix est verrouillé jusqu'à la fin, à l'annulation ou à « Modifier la sélection ».
    val enRetrait = retrait != null || retraitCouche != null
    val verrouille = demandes != null || enRetrait
    val regions = if (etat.active) {
        val demandees = manifeste.paquets(demandes.orEmpty()) + paquetsInclus.filter { it.cle in demandes.orEmpty() }
        avancementPar(ClePaquet::region, demandees, installes, avancement)
    } else {
        emptyMap()
    }
    val avancementCouches = if (etat.active) {
        val demandees = couches.flatMap { it.paquets }.filter { it.cle in demandes.orEmpty() }
        avancementPar(ClePaquet::couche, demandees, installes, avancement)
    } else {
        emptyMap()
    }

    // Se poursuit si l'écran est quitté : seul l'avis d'échec serait alors perdu.
    fun retirer(debut: () -> Unit, fin: () -> Unit, operation: suspend () -> Unit) {
        debut()
        portee.launch {
            try {
                operation()
            } catch (_: IOException) {
                retraitEchoue = true
            } catch (_: SQLException) {
                retraitEchoue = true
            } finally {
                fin()
            }
        }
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
                else -> Total(paquets, toutInstalle, espaceLibre, espaceUtilise, permis = !enRetrait) {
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
            val presents = (region.paquets + paquetsInclus.filter { it.cle.region == region.numero }).filter { it.cle in installes }
            LigneRegion(
                region.nom,
                etatRegion(presents, manquants, regions[region.numero], retrait == region.numero),
                cochee = region.numero in cochees,
                installee = regions[region.numero]?.terminee ?: manquants.isEmpty(),
                verrouille = verrouille,
                avancement = regions[region.numero],
                // Le téléchargement et le retrait ne se font jamais en même temps.
                retirer = { aRetirer = region.numero }.takeIf { presents.isNotEmpty() && !etat.active && !enRetrait },
            ) { cochee ->
                cochees = if (cochee) cochees + region.numero else cochees - region.numero
            }
        }
        if (couches.isNotEmpty()) {
            HorizontalDivider()
            val section = remember { BringIntoViewRequester() }
            // Une seule fois : une rotation ou un retrait ne doit pas ramener la liste ici.
            var montree by rememberSaveable { mutableStateOf(!versFacultatives) }
            LaunchedEffect(Unit) {
                if (!montree) {
                    // Haut de l'écran, pour voir aussi les couches qui suivent.
                    section.bringIntoView(Rect(0f, 0f, 1f, HAUTEUR_VISEE))
                    montree = true
                }
            }
            Column(Modifier.bringIntoViewRequester(section).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.facultatives_titre),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                )
                DetailBas(stringResource(R.string.facultatives_intro))
            }
        }
        for (couche in couches) {
            val presents = couche.paquets.filter { it.cle in installes }
            val installee = installes.keys.any { it.couche == couche.couche }
            val manquants = couche.aTelecharger(installes, if (installee) regionsInstallees else regionsVisees)
            val avancementCouche = avancementCouches[couche.couche]
            LigneRegion(
                couche.nom,
                couche.description + "\n" + when {
                    !installee && regionsVisees.isEmpty() -> stringResource(R.string.facultative_sans_region)
                    !installee && manquants.isEmpty() && avancementCouche == null -> stringResource(R.string.facultative_vide)
                    else -> etatRegion(presents, manquants, avancementCouche, retraitCouche == couche.couche, imagerieSeparee = false)
                },
                cochee = couche.couche.id in couchesCochees,
                installee = avancementCouche?.terminee ?: (installee && manquants.isEmpty()),
                verrouille = verrouille || !installee && manquants.isEmpty(),
                avancement = avancementCouche,
                retirer = { coucheARetirer = couche.couche.id }.takeIf { installee && !etat.active && !enRetrait },
            ) { cochee ->
                couchesCochees = if (cochee) couchesCochees + couche.couche.id else couchesCochees - couche.couche.id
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
            // Sinon, la région retirée serait aussitôt choisie pour un nouveau téléchargement.
            cochees = cochees - region
            retirer({ retrait = region }, { retrait = null }) { installation.retirer(region, satelliteSeulement) }
        }
    }
    couches.find { it.couche.id == coucheARetirer }?.let { couche ->
        DialogueRetrait(
            nom = couche.nom,
            imagerieSeparee = false,
            action = R.string.retrait_couche,
            fermer = { coucheARetirer = null },
        ) {
            coucheARetirer = null
            couchesCochees = couchesCochees - couche.couche.id
            retirer({ retraitCouche = couche.couche }, { retraitCouche = null }) { installation.retirerCouche(couche.couche) }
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

/**
 * Texte écrit sous le nom d'une région ou d'une couche, avec l'espace qu'elle occupe ou qu'elle demande.
 * [imagerieSeparee] : précise si l'imagerie manque.
 */
@Composable
private fun etatRegion(
    presents: List<Paquet>,
    manquants: List<Paquet>,
    avancement: AvancementGroupe?,
    retrait: Boolean,
    imagerieSeparee: Boolean = true,
): String {
    // Approximatif une fois installé : une tuile à la limite de deux régions n'est enregistrée qu'une fois.
    val occupe = taille(presents.sumOf { it.installe })
    val demande = taille(manquants.sumOf { it.installe })
    val imagerie = !imagerieSeparee || presents.any { it.cle.couche == Couche.SATELLITE }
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
 * Région, ou couche facultative. [avancement] est nul pour une région qui ne fait pas partie du téléchargement en cours,
 * et [retirer], quand rien ne peut être retiré.
 */
@Composable
private fun LigneRegion(
    nom: String,
    detail: String,
    cochee: Boolean,
    installee: Boolean,
    verrouille: Boolean,
    avancement: AvancementGroupe?,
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
