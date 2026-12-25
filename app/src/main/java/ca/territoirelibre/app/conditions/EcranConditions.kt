package ca.territoirelibre.app.conditions

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.territoirelibre.app.R
import ca.territoirelibre.app.carte.VueCarte
import ca.territoirelibre.app.donnees.Installation
import ca.territoirelibre.app.donnees.MagasinTuiles
import ca.territoirelibre.app.parametres.LocalReglages
import ca.territoirelibre.app.parametres.lireAffichage
import ca.territoirelibre.app.parametres.retenirConditions
import ca.territoirelibre.app.parametres.retenirDemandePosition
import ca.territoirelibre.app.points.AvisRetablissement
import ca.territoirelibre.app.points.BasePoints
import ca.territoirelibre.app.points.ExporterPoints
import ca.territoirelibre.app.points.Section
import ca.territoirelibre.app.points.classer
import ca.territoirelibre.app.position.AUTORISATIONS_POSITION
import ca.territoirelibre.app.position.AvisPosition
import ca.territoirelibre.app.position.EtatPosition
import ca.territoirelibre.app.position.suivrePosition
import ca.territoirelibre.app.ui.CadreBouton
import ca.territoirelibre.app.ui.CadreCarte
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/** Ne montre l'[application] qu'à qui a accepté les conditions. Rien n'est demandé à Android avant la réponse. */
@Composable
fun AvecConditions(application: @Composable () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    // Vaut pour cette utilisation même si le stockage plein empêche de l'enregistrer.
    var reponse by rememberSaveable { mutableStateOf<ReponseConditions?>(null) }
    val repondre = { choix: ReponseConditions ->
        reponse = choix
        portee.launch {
            contexte.retenirConditions(choix)
            if (choix == ReponseConditions.REFUSEES) {
                val installation = Installation.instance(contexte)
                if (installation.etat.first().active) installation.annuler()
            }
        }
        Unit
    }
    when (reponse ?: LocalReglages.current.conditions) {
        ReponseConditions.ACCEPTEES -> application()
        ReponseConditions.REFUSEES -> EcranLimite(accepter = { repondre(ReponseConditions.ACCEPTEES) })
        null -> {
            val activite = LocalActivity.current
            ApercuCarte()
            DialogueConditions(
                accepter = { repondre(ReponseConditions.ACCEPTEES) },
                refuser = { repondre(ReponseConditions.REFUSEES) },
                // Le retour quitte l'application, sans tenir lieu de réponse.
                retour = { activite?.finish() },
            )
        }
    }
}

/** Texte commun à l'avis et à « À propos ». */
@Composable
fun TexteConditions() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.conditions_introduction))
        for (condition in stringArrayResource(R.array.conditions)) {
            Row(Modifier.semantics(mergeDescendants = true) {}) {
                Text("•", Modifier.padding(end = 8.dp).clearAndSetSemantics {})
                Text(condition)
            }
        }
    }
}

@Composable
private fun DialogueConditions(accepter: () -> Unit, refuser: () -> Unit, retour: () -> Unit) {
    val defilement = rememberScrollState()
    val portee = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = retour,
        // Un toucher à côté ne doit pas faire disparaître l'avis.
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(stringResource(R.string.conditions_titre)) },
        // Les boutons suivent le texte : sur un petit écran, il faut l'avoir parcouru pour répondre.
        text = {
            Column(Modifier.verticalScroll(defilement), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TexteConditions()
                Button(accepter, Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    Text(stringResource(R.string.conditions_accepter))
                }
                OutlinedButton(refuser, Modifier.fillMaxWidth()) { Text(stringResource(R.string.conditions_refuser)) }
            }
        },
        confirmButton = {
            if (defilement.canScrollForward) {
                TextButton({ portee.launch { defilement.animateScrollBy(defilement.viewportSize * 0.8f) } }) {
                    Text(stringResource(R.string.conditions_suite))
                }
            }
        },
    )
}

/** Carte visible derrière l'avis, sans position ni réaction au toucher. */
@Composable
private fun ApercuCarte() {
    val contexte = LocalContext.current
    val base = remember { MagasinTuiles.carteDeBase(contexte) }
    val territoire = remember { MagasinTuiles.territoire(contexte) }
    val regions by base.regions.collectAsState()
    val regionsTerritoire by territoire.regions.collectAsState()
    val affichage by remember { contexte.lireAffichage() }.collectAsState(null)
    LaunchedEffect(base, territoire) {
        territoire.ouvrir()
        base.ouvrir()
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) {
        val choix = affichage
        if (regions != null && regionsTerritoire != null && choix != null) {
            VueCarte(
                base = base,
                territoire = territoire,
                images = emptyList(),
                affichage = choix,
                sombre = isSystemInDarkTheme(),
                position = null,
                centrer = false,
                apresCentrage = {},
                suivre = false,
                auDeplacement = {},
                auRepos = {},
                contours = emptyList(),
                cadre = null,
                apresCadre = {},
                endroit = null,
                auToucher = { _, _ -> },
                reperes = emptyList(),
                reperesTouchables = false,
                auToucherRepere = {},
                auToucherPropriete = {},
                auToucherLong = {},
                cible = null,
                apresCible = {},
                description = stringResource(R.string.carte_description),
                modifier = Modifier.fillMaxSize(),
            )
        }
        Mention(Modifier.align(Alignment.BottomStart).safeDrawingPadding().padding(16.dp))
    }
}

/** Après un refus : le contour du Québec, la position et l'exportation des points, qui restent à l'utilisateur. */
@Composable
private fun EcranLimite(accepter: () -> Unit) {
    val contexte = LocalContext.current
    val activite = LocalActivity.current
    val portee = rememberCoroutineScope()
    var relire by rememberSaveable { mutableStateOf(false) }
    var exporter by rememberSaveable { mutableStateOf(false) }
    // Augmenté à chaque réponse de l'utilisateur, pour relire les autorisations.
    var reponses by remember { mutableIntStateOf(0) }
    var positionDemandee by rememberSaveable { mutableStateOf(false) }
    var refusDefinitif by rememberSaveable { mutableStateOf(false) }
    val etat by remember(reponses) { contexte.suivrePosition() }.collectAsStateWithLifecycle(null)
    val demandeAutorisation = rememberLauncherForActivityResult(RequestMultiplePermissions()) { accordees ->
        refusDefinitif = accordees[ACCESS_FINE_LOCATION] != true &&
            activite?.shouldShowRequestPermissionRationale(ACCESS_FINE_LOCATION) != true
        reponses++
        positionDemandee = true
        if (accordees.isNotEmpty()) portee.launch { contexte.retenirDemandePosition() }
    }
    val autoriser = { demandeAutorisation.launch(AUTORISATIONS_POSITION) }
    val silhouette by produceState<Silhouette?>(null) { value = lireSilhouette(contexte.assets) }
    val sections by produceState(emptyList<Section>()) {
        val acces = BasePoints.acces(contexte)
        combine(acces.groupes(), acces.points(), ::classer).flowOn(Dispatchers.Default).collect { value = it }
    }
    val connue = etat as? EtatPosition.Connue
    val horsCadre = connue != null && silhouette?.situer(connue.position.latitude, connue.position.longitude) == null

    BoxWithConstraints(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(16.dp),
    ) {
        val hauteurPanneau = if (maxWidth > maxHeight) maxHeight else maxHeight * 0.55f
        val carte = @Composable { place: Modifier ->
            Column(place, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    silhouette?.let {
                        val description = when {
                            connue == null -> R.string.limite_description
                            horsCadre -> R.string.limite_hors_carte
                            else -> R.string.limite_description_position
                        }
                        VueSilhouette(it, connue, stringResource(description), Modifier.fillMaxSize())
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Mention(Modifier.weight(1f).padding(end = 12.dp))
                    CadreBouton(
                        { if (etat == EtatPosition.NonAutorisee) autoriser() else positionDemandee = true },
                        Modifier.size(52.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.ic_position), stringResource(R.string.limite_position))
                        }
                    }
                }
            }
        }
        val panneau = @Composable { place: Modifier ->
            Column(
                place
                    .widthIn(max = 480.dp)
                    .heightIn(max = hauteurPanneau)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val actuel = etat
                if (positionDemandee && actuel != null) {
                    AvisPosition(
                        etat = actuel,
                        refusDefinitif = refusDefinitif,
                        autoriser = autoriser,
                        ouvrirParametresApplication = {
                            contexte.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", contexte.packageName, null),
                                ),
                            )
                        },
                        ouvrirParametresPosition = {
                            contexte.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                        },
                        fermer = { positionDemandee = false },
                    )
                }
                CadreCarte {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.limite_titre), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.limite_detail), style = MaterialTheme.typography.bodyMedium)
                        if (horsCadre && silhouette != null) {
                            Text(stringResource(R.string.limite_hors_carte), style = MaterialTheme.typography.bodyMedium)
                        }
                        Button({ relire = true }) { Text(stringResource(R.string.limite_relire)) }
                        if (sections.any { it.points.isNotEmpty() }) {
                            OutlinedButton({ exporter = true }) { Text(stringResource(R.string.limite_exporter)) }
                        }
                    }
                }
            }
        }
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                carte(Modifier.weight(1f))
                panneau(Modifier.weight(1f))
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                carte(Modifier.weight(1f))
                panneau(Modifier)
            }
        }
    }
    if (exporter && sections.isNotEmpty()) ExporterPoints(sections, fermer = { exporter = false })
    if (relire) DialogueConditions(accepter, refuser = { relire = false }, retour = { relire = false })
    AvisRetablissement()
}

/** Mentions exigées par les licences des données affichées. */
@Composable
private fun Mention(modifier: Modifier) {
    Text(
        stringResource(R.string.mention_osm) + " · " + stringResource(R.string.mention_mrnf),
        modifier,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
