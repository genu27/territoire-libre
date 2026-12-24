package ca.territoirelibre.app.carte

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.territoirelibre.app.R
import ca.territoirelibre.app.donnees.MagasinSatellite
import ca.territoirelibre.app.donnees.MagasinTuiles
import ca.territoirelibre.app.parametres.changerAffichage
import ca.territoirelibre.app.parametres.lireAffichage
import ca.territoirelibre.app.position.AUTORISATIONS_POSITION
import ca.territoirelibre.app.position.AvisPosition
import ca.territoirelibre.app.position.EtatPosition
import ca.territoirelibre.app.position.suivrePosition
import kotlinx.coroutines.launch

@Composable
fun EcranCarte(
    ouvrirPoints: () -> Unit,
    ouvrirParametres: () -> Unit,
    ouvrirAPropos: () -> Unit,
    ouvrirInstallation: () -> Unit,
) {
    val contexte = LocalContext.current
    val base = remember { MagasinTuiles.carteDeBase(contexte) }
    val territoire = remember { MagasinTuiles.territoire(contexte) }
    val satellite = remember { MagasinSatellite.instance(contexte) }
    // Nul tant que le fichier n'a pas été lu, pour ne pas annoncer à tort une carte absente.
    val regions by base.regions.collectAsState()
    val regionsTerritoire by territoire.regions.collectAsState()
    val regionsSatellite by satellite.regions.collectAsState()
    LaunchedEffect(base, territoire, satellite) {
        territoire.ouvrir()
        satellite.ouvrir()
        base.ouvrir()
    }
    val affichage by remember { contexte.lireAffichage() }.collectAsState(null)
    val images = remember(regionsSatellite, affichage?.satellite) {
        if (affichage?.satellite == true) satellite.images(regionsSatellite.orEmpty()) else emptyList()
    }
    val sombre = isSystemInDarkTheme()
    val portee = rememberCoroutineScope()
    var panneauOuvert by rememberSaveable { mutableStateOf(false) }

    val activite = LocalActivity.current
    // Augmenté à chaque réponse de l'utilisateur, pour relire les autorisations.
    var reponses by remember { mutableIntStateOf(0) }
    val etatPosition by remember(reponses) { contexte.suivrePosition() }.collectAsStateWithLifecycle(null)
    // Vrai du toucher du bouton jusqu'au centrage, ou jusqu'à ce que l'utilisateur déplace la carte.
    var positionDemandee by rememberSaveable { mutableStateOf(false) }
    var refusDefinitif by rememberSaveable { mutableStateOf(false) }
    val demandeAutorisation = rememberLauncherForActivityResult(RequestMultiplePermissions()) { accordees ->
        refusDefinitif = accordees[ACCESS_FINE_LOCATION] != true &&
            activite?.shouldShowRequestPermissionRationale(ACCESS_FINE_LOCATION) != true
        reponses++
        positionDemandee = true
    }
    val autoriser = { demandeAutorisation.launch(AUTORISATIONS_POSITION) }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) {
        val choix = affichage
        if (!regions.isNullOrEmpty() && regionsTerritoire != null && regionsSatellite != null && choix != null) {
            VueCarte(
                base = base,
                territoire = territoire,
                images = images,
                affichage = choix,
                sombre = sombre,
                position = etatPosition as? EtatPosition.Connue,
                centrer = positionDemandee,
                apresCentrage = {
                    // Une position périmée ou approximative garde son avis, et la suivante recentrera la carte.
                    val connue = etatPosition as? EtatPosition.Connue
                    if (connue != null && connue.exacte && connue.minutes == null) positionDemandee = false
                },
                auDeplacement = { positionDemandee = false },
                description = stringResource(R.string.carte_description),
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
            if (!regions.isNullOrEmpty()) {
                MentionSource(
                    territoire = affichage?.let { it.affectation || it.territoires } == true,
                    satellite = images.isNotEmpty(),
                    ouvrirAPropos = ouvrirAPropos,
                    // Laisse la place aux boutons.
                    modifier = Modifier.align(Alignment.BottomStart).padding(end = 64.dp),
                )
                val etat = etatPosition
                if (positionDemandee && etat != null) {
                    AvisPosition(
                        etat = etat,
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
                        // En mode paysage, ne couvre pas les boutons.
                        modifier = Modifier.align(Alignment.TopStart).widthIn(max = 480.dp),
                    )
                }
            } else if (regions != null) {
                BandeauStatut(
                    texte = stringResource(R.string.statut_non_installe),
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.carte_vide),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = ouvrirInstallation) { Text(stringResource(R.string.carte_choisir)) }
                }
            }
            Column(
                modifier = Modifier.align(Alignment.BottomEnd),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!regions.isNullOrEmpty()) {
                    BoutonCarte(R.drawable.ic_position, R.string.position_centrer) {
                        if (etatPosition == EtatPosition.NonAutorisee) autoriser() else positionDemandee = true
                    }
                    BoutonCarte(R.drawable.ic_couches, R.string.couches_titre) { panneauOuvert = true }
                }
                BoutonCarte(R.drawable.ic_points, R.string.points_titre, ouvrirPoints)
                BoutonCarte(R.drawable.ic_parametres, R.string.parametres_titre, ouvrirParametres)
            }
        }
    }

    val choix = affichage
    if (panneauOuvert && choix != null && !regions.isNullOrEmpty()) {
        PanneauCouches(
            affichage = choix,
            satelliteInstalle = !regionsSatellite.isNullOrEmpty(),
            sombre = sombre,
            changer = { portee.launch { contexte.changerAffichage(it) } },
            ouvrirInstallation = ouvrirInstallation,
            fermer = { panneauOuvert = false },
        )
    }
}

/** Mentions exigées par les licences des données affichées. Elles ouvrent la liste complète des sources. */
@Composable
private fun MentionSource(
    territoire: Boolean,
    satellite: Boolean,
    ouvrirAPropos: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clickable(onClickLabel = stringResource(R.string.apropos_titre), onClick = ouvrirAPropos)
            .sizeIn(minHeight = 48.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(
            text = listOfNotNull(
                stringResource(R.string.mention_osm),
                if (territoire) stringResource(R.string.mention_mrnf) else null,
                if (satellite) stringResource(R.string.mention_satellite) else null,
            ).joinToString(" · "),
            modifier = Modifier
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun BandeauStatut(texte: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            text = texte,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun BoutonCarte(@DrawableRes icone: Int, @StringRes libelle: Int, action: () -> Unit) {
    Surface(
        onClick = action,
        modifier = Modifier.size(52.dp),
        shape = RoundedCornerShape(8.dp),
        contentColor = MaterialTheme.colorScheme.primary,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icone), stringResource(libelle))
        }
    }
}
