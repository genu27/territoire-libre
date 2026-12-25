package ca.territoirelibre.app.carte

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.territoirelibre.app.R
import ca.territoirelibre.app.donnees.MagasinSatellite
import ca.territoirelibre.app.donnees.MagasinTuiles
import ca.territoirelibre.app.parametres.LocalReglages
import ca.territoirelibre.app.parametres.changerAffichage
import ca.territoirelibre.app.parametres.lireAffichage
import ca.territoirelibre.app.points.BasePoints
import ca.territoirelibre.app.points.DialogueErreur
import ca.territoirelibre.app.points.EntetePoint
import ca.territoirelibre.app.points.ExporterPoint
import ca.territoirelibre.app.points.PanneauDeplacement
import ca.territoirelibre.app.points.ecrire
import ca.territoirelibre.app.points.reperes
import ca.territoirelibre.app.position.AUTORISATIONS_POSITION
import ca.territoirelibre.app.position.AvisPosition
import ca.territoirelibre.app.position.DistanceDepuisPosition
import ca.territoirelibre.app.position.EtatPosition
import ca.territoirelibre.app.position.PRECISION_FAIBLE
import ca.territoirelibre.app.position.suivrePosition
import ca.territoirelibre.app.statut.BandeauImprecis
import ca.territoirelibre.app.statut.BandeauPosition
import ca.territoirelibre.app.statut.FicheEndroit
import ca.territoirelibre.app.statut.Lieu
import ca.territoirelibre.app.statut.RechercheStatut
import ca.territoirelibre.app.statut.Titre
import kotlinx.coroutines.launch
import org.maplibre.android.geometry.LatLng

/** Hauteur des quatre boutons et de leurs marges, à ne pas couvrir sur un écran étroit. */
private val HAUTEUR_BOUTONS = 260.dp
private val HAUTEUR_MENTION = 56.dp
private val LARGEUR_PANNEAUX = 480.dp

/**
 * [deplacement] : point dont l'utilisateur choisit la nouvelle place; sa fiche est alors remplacée.
 * [centrerPoint] : vrai pour amener la carte jusqu'à ce point ou au [pointChoisi], puis appeler [apresCentragePoint].
 */
@Composable
fun EcranCarte(
    pointChoisi: Long?,
    choisirPoint: (Long?) -> Unit,
    deplacement: Long?,
    deplacerPoint: (Long) -> Unit,
    /** Appelé après l'enregistrement de la nouvelle place, ou si l'utilisateur annule. */
    terminerDeplacement: () -> Unit,
    centrerPoint: Boolean,
    apresCentragePoint: () -> Unit,
    ajouterPoint: (LatLng) -> Unit,
    modifierPoint: (Long) -> Unit,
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
    val vue = LocalView.current
    val ecranAllume = LocalReglages.current.ecranAllume
    DisposableEffect(vue, ecranAllume) {
        vue.keepScreenOn = ecranAllume
        onDispose { vue.keepScreenOn = false }
    }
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

    // Nouvelle recherche à chaque changement de régions : les tuiles qu'elle garde ne seraient plus bonnes.
    val recherche = remember(regionsTerritoire) {
        regionsTerritoire?.let { RechercheStatut(contexte, territoire, it.keys) }
    }
    val connue = etatPosition as? EtatPosition.Connue
    val imprecise = connue != null && (connue.position.precision ?: 0f) > PRECISION_FAIBLE
    val lieuPosition by produceState<Lieu?>(null, recherche, connue?.position, imprecise) {
        val position = connue?.position
        value = if (recherche == null || position == null || imprecise) {
            null
        } else {
            recherche.chercher(position.latitude, position.longitude, position.precision?.toDouble())
        }
    }
    val accesPoints = remember { BasePoints.acces(contexte) }
    val groupes by remember { accesPoints.groupes() }.collectAsStateWithLifecycle(emptyList())
    val points by remember { accesPoints.points() }.collectAsStateWithLifecycle(emptyList())
    val reperes = remember(groupes, points) { reperes(groupes, points) }

    var endroitTouche by rememberSaveable { mutableStateOf<LatLng?>(null) }
    var rayonToucher by rememberSaveable { mutableDoubleStateOf(0.0) }
    // Nouvelle place choisie pour le point à déplacer, pas encore enregistrée.
    var nouvelEndroit by rememberSaveable { mutableStateOf<LatLng?>(null) }
    var enregistrement by remember { mutableStateOf(false) }
    var exporter by rememberSaveable { mutableStateOf(false) }
    var erreur by rememberSaveable { mutableStateOf(false) }
    val enDeplacement = deplacement != null
    val idPoint = deplacement ?: pointChoisi
    val point = remember(points, idPoint) { points.find { it.id == idPoint } }
    val endroit = remember(point, endroitTouche, nouvelEndroit) {
        nouvelEndroit ?: point?.let { LatLng(it.latitude, it.longitude) } ?: endroitTouche
    }
    val tolerance = if (point == null) rayonToucher else 0.0
    val lieuTouche by produceState<Lieu?>(null, recherche, endroit, tolerance) {
        value = endroit?.let { recherche?.chercher(it.latitude, it.longitude, toleranceSite = tolerance) }
    }
    val fermerFiche = {
        endroitTouche = null
        choisirPoint(null)
    }
    // Efface d'abord la place choisie : la carte la garderait pour le prochain déplacement.
    val quitterDeplacement = {
        nouvelEndroit = null
        terminerDeplacement()
    }
    val confirmerDeplacement: () -> Unit = {
        val choisi = nouvelEndroit
        if (deplacement != null && choisi != null && !enregistrement) {
            enregistrement = true
            portee.launch {
                val reussi = ecrire { accesPoints.deplacerPoint(deplacement, choisi.latitude, choisi.longitude) }
                if (reussi) quitterDeplacement() else erreur = true
                enregistrement = false
            }
        }
    }
    val utiliserPosition = {
        if (etatPosition == EtatPosition.NonAutorisee) {
            autoriser()
        } else {
            // Centre la carte sur la position, ou explique pourquoi elle manque.
            positionDemandee = true
            if (connue != null && connue.exacte && connue.minutes == null && !imprecise) {
                nouvelEndroit = LatLng(connue.position.latitude, connue.position.longitude)
            }
        }
    }
    BackHandler(enabled = endroit != null || enDeplacement) {
        when {
            !enDeplacement -> fermerFiche()
            !enregistrement -> quitterDeplacement()
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) {
        val choix = affichage
        if (!regions.isNullOrEmpty() && regionsTerritoire != null && regionsSatellite != null && choix != null) {
            VueCarte(
                base = base,
                territoire = territoire,
                images = images,
                affichage = choix,
                sombre = sombre,
                position = connue,
                centrer = positionDemandee,
                apresCentrage = {
                    // Une position périmée ou approximative garde son avis, et la suivante recentrera la carte.
                    if (connue != null && connue.exacte && connue.minutes == null) positionDemandee = false
                },
                auDeplacement = { positionDemandee = false },
                endroit = endroit,
                auToucher = { touche, rayon ->
                    if (enDeplacement) {
                        if (!enregistrement) nouvelEndroit = touche
                    } else {
                        choisirPoint(null)
                        endroitTouche = touche
                        rayonToucher = rayon
                    }
                },
                reperes = reperes,
                reperesTouchables = !enDeplacement,
                auToucherRepere = {
                    endroitTouche = null
                    choisirPoint(it)
                },
                auToucherLong = {
                    if (!enDeplacement) ajouterPoint(it) else if (!enregistrement) nouvelEndroit = it
                },
                cible = if (centrerPoint && point != null) endroit else null,
                apresCible = {
                    positionDemandee = false
                    apresCentragePoint()
                },
                description = stringResource(R.string.carte_description),
                modifier = Modifier.fillMaxSize(),
            )
        }
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
            val etroit = maxWidth < LARGEUR_PANNEAUX + 80.dp
            val hauteurPanneaux = maxHeight - if (etroit) HAUTEUR_BOUTONS else HAUTEUR_MENTION
            if (!regions.isNullOrEmpty()) {
                MentionSource(
                    territoire = affichage?.let { it.affectation || it.territoires } == true,
                    satellite = images.isNotEmpty(),
                    ouvrirAPropos = ouvrirAPropos,
                    // Laisse la place aux boutons.
                    modifier = Modifier.align(Alignment.BottomStart).padding(end = 64.dp),
                )
            }
            // Sans carte, un point peut quand même être déplacé à la position.
            if (!regions.isNullOrEmpty() || enDeplacement) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        // En mode paysage, ne couvre pas les boutons.
                        .widthIn(max = LARGEUR_PANNEAUX)
                        .heightIn(max = hauteurPanneaux)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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
                        )
                    }
                    val touche = lieuTouche
                    val ici = lieuPosition
                    // Un seul statut à la fois, pour ne pas confondre l'endroit touché et la position.
                    if (enDeplacement) {
                        if (point != null) {
                            PanneauDeplacement(
                                point = point,
                                nouvelEndroit = nouvelEndroit,
                                positionImprecise = imprecise,
                                utiliserPosition = utiliserPosition,
                                annuler = quitterDeplacement,
                                confirmer = confirmerDeplacement,
                                actif = !enregistrement,
                            )
                        }
                    } else if (endroit != null) {
                        if (touche != null) {
                            FicheEndroit(
                                lieu = touche,
                                ouvrirInstallation = ouvrirInstallation,
                                fermer = fermerFiche,
                                entete = {
                                    if (point == null) {
                                        Titre(stringResource(R.string.statut_endroit_touche))
                                    } else {
                                        EntetePoint(point, groupes.find { it.id == point.groupeId })
                                    }
                                },
                                mesure = {
                                    connue?.let { DistanceDepuisPosition(it, endroit.latitude, endroit.longitude) }
                                    if (point != null) {
                                        Box(Modifier.padding(top = 8.dp)) {
                                            Titre(stringResource(R.string.point_statut_terrain))
                                        }
                                    }
                                },
                                actions = {
                                    if (point != null) {
                                        TextButton(onClick = { deplacerPoint(point.id) }) {
                                            Text(stringResource(R.string.point_deplacer))
                                        }
                                        TextButton(onClick = { exporter = true }) {
                                            Text(stringResource(R.string.exporter))
                                        }
                                    }
                                    TextButton(
                                        onClick = {
                                            if (point == null) ajouterPoint(endroit) else modifierPoint(point.id)
                                        },
                                    ) {
                                        Text(
                                            stringResource(
                                                if (point == null) R.string.point_ajouter else R.string.modifier,
                                            ),
                                        )
                                    }
                                },
                            )
                        }
                    } else if (imprecise) {
                        BandeauImprecis()
                    } else if (connue != null && ici != null) {
                        BandeauPosition(
                            lieu = ici,
                            minutes = connue.minutes,
                            ouvrirInstallation = ouvrirInstallation,
                            ajouterPoint = {
                                ajouterPoint(LatLng(connue.position.latitude, connue.position.longitude))
                            },
                        )
                    }
                }
            }
            if (regions?.isEmpty() == true) {
                if (!enDeplacement) {
                    BandeauStatut(
                        texte = stringResource(R.string.statut_non_installe),
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                }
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
                if (!enDeplacement) {
                    BoutonCarte(R.drawable.ic_points, R.string.points_titre, ouvrirPoints)
                    BoutonCarte(R.drawable.ic_parametres, R.string.parametres_titre, ouvrirParametres)
                }
            }
        }
    }

    if (erreur) DialogueErreur { erreur = false }
    if (exporter && point != null) {
        ExporterPoint(point, groupes.find { it.id == point.groupeId }, fermer = { exporter = false })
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
