package ca.territoirelibre.app.carte

import android.Manifest.permission.ACCESS_FINE_LOCATION
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.territoirelibre.app.R
import ca.territoirelibre.app.donnees.Installation
import ca.territoirelibre.app.donnees.MagasinSatellite
import ca.territoirelibre.app.donnees.MagasinTuiles
import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.geo.Etendue
import ca.territoirelibre.app.geo.chercherEtendue
import ca.territoirelibre.app.parametres.LocalReglages
import ca.territoirelibre.app.parametres.changerAffichage
import ca.territoirelibre.app.parametres.lireAffichage
import ca.territoirelibre.app.parametres.positionDejaDemandee
import ca.territoirelibre.app.parametres.retenirDemandePosition
import ca.territoirelibre.app.points.BarrePoints
import ca.territoirelibre.app.points.BasePoints
import ca.territoirelibre.app.points.Dessin
import ca.territoirelibre.app.points.DialogueAbandon
import ca.territoirelibre.app.points.DialogueErreur
import ca.territoirelibre.app.points.EntetePoint
import ca.territoirelibre.app.points.ExporterPoint
import ca.territoirelibre.app.points.ExporterZone
import ca.territoirelibre.app.points.FicheZone
import ca.territoirelibre.app.points.PanneauDeplacement
import ca.territoirelibre.app.points.PanneauDessin
import ca.territoirelibre.app.points.PanneauPlacement
import ca.territoirelibre.app.points.ZonesIci
import ca.territoirelibre.app.points.dessinDe
import ca.territoirelibre.app.points.ecrire
import ca.territoirelibre.app.points.etendue
import ca.territoirelibre.app.points.reperes
import ca.territoirelibre.app.points.zonesTracees
import ca.territoirelibre.app.position.AUTORISATIONS_POSITION
import ca.territoirelibre.app.position.AvisPosition
import ca.territoirelibre.app.position.DistanceDepuisPosition
import ca.territoirelibre.app.position.EtatPosition
import ca.territoirelibre.app.position.PRECISION_FAIBLE
import ca.territoirelibre.app.position.suivrePosition
import ca.territoirelibre.app.recherche.FicheTerritoire
import ca.territoirelibre.app.recherche.IndexNoms
import ca.territoirelibre.app.recherche.PanneauRecherche
import ca.territoirelibre.app.recherche.Resultat
import ca.territoirelibre.app.recherche.TitreLieu
import ca.territoirelibre.app.statut.BandeauImprecis
import ca.territoirelibre.app.statut.BandeauPosition
import ca.territoirelibre.app.statut.BandeauRecherche
import ca.territoirelibre.app.statut.FicheEndroit
import ca.territoirelibre.app.statut.RechercheStatut
import ca.territoirelibre.app.statut.SuiviEau
import ca.territoirelibre.app.statut.contours
import ca.territoirelibre.app.statut.eauIci
import ca.territoirelibre.app.territoire.Lieu
import ca.territoirelibre.app.territoire.avecEau
import ca.territoirelibre.app.ui.BoutonPrincipal
import ca.territoirelibre.app.ui.BoutonSecondaire
import ca.territoirelibre.app.ui.CadreBouton
import ca.territoirelibre.app.ui.CadreCarte
import ca.territoirelibre.app.ui.Titre
import kotlinx.coroutines.launch

/** Hauteur des quatre boutons et de leurs marges, à ne pas couvrir sur un écran étroit. */
private val HAUTEUR_BOUTONS = 260.dp

/** Une ville ou un grand lac se montre de plus loin qu'un étang. */
private const val ZOOM_GRAND_LIEU = 11.0
private const val ZOOM_LIEU = 13.0

/** Hauteur du bouton de recherche et de la mention des sources. */
private val HAUTEUR_GAUCHE = 120.dp
private val LARGEUR_PANNEAUX = 480.dp

/**
 * [etat] : mode et fiche ouverte, gardés par `Navigation` pendant qu'un autre écran ou un formulaire remplace la carte.
 * [changer] reçoit une transition, et non un résultat, pour qu'aucune ne parte d'un état dépassé.
 * [deplacerPoint] fait choisir une nouvelle place; [nommerZone] ouvre le formulaire de la zone dessinée.
 * [centrerPoint] : vrai pour amener la carte jusqu'au point ou à la zone choisis, puis appeler [apresCentragePoint].
 */
@Composable
fun EcranCarte(
    etat: EtatCarte,
    changer: ((EtatCarte) -> EtatCarte) -> Unit,
    modifierZone: (Long) -> Unit,
    nommerZone: () -> Unit,
    deplacerPoint: (Long) -> Unit,
    /** Appelé après l'enregistrement de la nouvelle place, ou si l'utilisateur annule. */
    terminerDeplacement: () -> Unit,
    centrerPoint: Boolean,
    apresCentragePoint: () -> Unit,
    ajouterPoint: (Endroit) -> Unit,
    modifierPoint: (Long) -> Unit,
    ouvrirPoints: () -> Unit,
    ouvrirParametres: () -> Unit,
    ouvrirAPropos: () -> Unit,
    ouvrirInstallation: () -> Unit,
    /** Même écran, à la section des couches facultatives. */
    ouvrirFacultatives: () -> Unit,
) {
    val contexte = LocalContext.current
    val base = remember { MagasinTuiles.carteDeBase(contexte) }
    val territoire = remember { MagasinTuiles.territoire(contexte) }
    val satellite = remember { MagasinSatellite.instance(contexte) }
    // Nul tant que le fichier n'a pas été lu, pour ne pas annoncer à tort une carte absente.
    val regions by base.regions.collectAsState()
    val regionsTerritoire by territoire.regions.collectAsState()
    val regionsSatellite by satellite.regions.collectAsState()
    val installation = remember { Installation.instance(contexte) }
    val facultatives by installation.couchesInstallees.collectAsState(null)
    LaunchedEffect(installation) { installation.ouvrir() }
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
    // L'heure et la pile d'Android restent lisibles sur l'imagerie, qui est sombre même avec le thème clair.
    val barres = remember(activite, vue) { activite?.window?.let { WindowCompat.getInsetsController(it, vue) } }
    val fondSombre = sombre || images.isNotEmpty()
    LaunchedEffect(barres, sombre, fondSombre) { barres?.isAppearanceLightStatusBars = !fondSombre }
    DisposableEffect(barres, sombre) {
        onDispose { barres?.isAppearanceLightStatusBars = !sombre }
    }

    // Augmenté à chaque réponse de l'utilisateur, pour relire les autorisations.
    var reponses by remember { mutableIntStateOf(0) }
    val etatPosition by remember(reponses) { contexte.suivrePosition() }.collectAsStateWithLifecycle(null)
    // Vrai du toucher du bouton jusqu'au centrage, ou jusqu'à ce que l'utilisateur déplace la carte.
    var positionDemandee by rememberSaveable { mutableStateOf(false) }
    // En marche dès l'ouverture, jusqu'à ce que l'utilisateur déplace la carte ou se rende ailleurs.
    var suivi by rememberSaveable { mutableStateOf(true) }
    var refusDefinitif by rememberSaveable { mutableStateOf(false) }
    // Vrai si l'autorisation est demandée à l'ouverture, sans que l'utilisateur ait touché le bouton.
    var demandeOffice by rememberSaveable { mutableStateOf(false) }
    val demandeAutorisation = rememberLauncherForActivityResult(RequestMultiplePermissions()) { accordees ->
        refusDefinitif = accordees[ACCESS_FINE_LOCATION] != true &&
            activite?.shouldShowRequestPermissionRationale(ACCESS_FINE_LOCATION) != true
        reponses++
        // Après un refus à l'ouverture, ne pas insister : le bouton de position reste là.
        positionDemandee = !demandeOffice || accordees.containsValue(true)
        demandeOffice = false
        // Vide si la demande a été interrompue : elle reviendra à la prochaine ouverture.
        if (accordees.isNotEmpty()) portee.launch { contexte.retenirDemandePosition() }
        suivi = true
    }
    val autoriser = { demandeAutorisation.launch(AUTORISATIONS_POSITION) }
    val nonAutorisee = etatPosition == EtatPosition.NonAutorisee
    LaunchedEffect(nonAutorisee) {
        // Déjà vrai après une rotation, pendant que la question est à l'écran.
        if (nonAutorisee && !demandeOffice && !contexte.positionDejaDemandee()) {
            demandeOffice = true
            autoriser()
        }
    }

    // Nouvelle recherche à chaque changement de régions : les tuiles qu'elle garde ne seraient plus bonnes.
    val recherche = remember(regionsTerritoire) {
        regionsTerritoire?.let { RechercheStatut(contexte, territoire, it.keys) }
    }
    val suiviEau = remember(regions) { SuiviEau({ IndexNoms.instance(contexte)::lacs }, base::lire) }
    val connue = etatPosition as? EtatPosition.Connue
    val imprecise = connue != null && (connue.position.precision ?: 0f) > PRECISION_FAIBLE
    val fiable = connue?.actuelle == true && !imprecise
    val planEau = stringResource(R.string.eau_etendue)
    val coursEau = stringResource(R.string.eau_riviere)
    val lieuPosition by produceState<Lieu?>(null, recherche, suiviEau, connue?.position, imprecise) {
        val position = connue?.position
        value = if (recherche == null || position == null || imprecise) {
            null
        } else {
            recherche.chercher(position.latitude, position.longitude, position.precision?.toDouble())
                .avecEau(suiviEau.eau(position.latitude, position.longitude), planEau, coursEau)
        }
    }
    var vueCarte by remember { mutableStateOf<VueActuelle?>(null) }
    // Région au centre de la carte, assez agrandie pour que ses couches manquent.
    val regionManquante by produceState<Int?>(null, recherche, vueCarte) {
        val centre = vueCarte?.takeIf { it.zoom >= ZOOM_DETAIL_TERRITOIRE }?.centre
        value = centre?.let { recherche?.regionManquante(it.latitude, it.longitude) }
    }
    val accesPoints = remember { BasePoints.acces(contexte) }
    val groupes by remember { accesPoints.groupes() }.collectAsStateWithLifecycle(emptyList())
    val points by remember { accesPoints.points() }.collectAsStateWithLifecycle(emptyList())
    val reperes = remember(groupes, points) { reperes(groupes, points) }
    val zones by remember { accesPoints.zones() }.collectAsStateWithLifecycle(emptyList())
    // Un point ou une zone qui vient d'être supprimé n'a plus de fiche.
    val actuel = remember(etat, points, zones) { etat.existant(points.map { it.id }, zones.map { it.id }) }
    val dessin = actuel.dessin
    val deplacement = actuel.deplacement
    val zone = remember(zones, actuel) { zones.find { it.id == actuel.zone } }
    val zonesTracees = remember(groupes, zones, zone?.id, dessin?.zone) {
        // Le dessin en cours remplace l'ancien contour.
        zonesTracees(groupes, zones.filter { it.id != dessin?.zone }, zone?.id)
    }

    var bandeauDeplie by rememberSaveable { mutableStateOf(false) }
    var cadre by remember { mutableStateOf<Etendue?>(null) }
    // Endroit trouvé par la recherche, où amener la carte.
    var destination by remember { mutableStateOf<Endroit?>(null) }
    var zoomDestination by remember { mutableStateOf<Double?>(null) }
    var enregistrement by remember { mutableStateOf(false) }
    var exporter by rememberSaveable { mutableStateOf(false) }
    var erreur by rememberSaveable { mutableStateOf(false) }
    var abandonner by rememberSaveable { mutableStateOf(false) }
    val glisse = remember { mutableStateOf<Dessin?>(null) }
    var menuPoints by rememberSaveable { mutableStateOf(false) }
    val point = remember(points, actuel) { points.find { it.id == actuel.point } }
    val endroit = remember(point, actuel) {
        actuel.endroit ?: point?.let { Endroit(it.latitude, it.longitude) }
    }
    val rechercheOuverte = actuel.mode == Mode.Recherche
    val place = actuel.selection as? Selection.Place
    val tolerance = place?.rayon ?: 0.0
    // [produceState] garde sa valeur pendant la recherche suivante : l'endroit l'accompagne, pour ne jamais montrer
    // le statut d'un autre.
    val trouve by produceState<Pair<Endroit, Lieu>?>(null, recherche, endroit, tolerance) {
        value = endroit?.let {
            val eau = eauIci(it.latitude, it.longitude, tolerance, IndexNoms.instance(contexte)::lacs, base::lire)
            recherche?.chercher(it.latitude, it.longitude, toleranceSite = tolerance)
                ?.let { lieu -> it to lieu.avecEau(eau, planEau, coursEau) }
        }
    }
    val lieuTouche = trouve?.takeIf { it.first == endroit }?.second
    val fermerFiche = { changer { EtatCarte() } }
    val confirmerDeplacement: () -> Unit = {
        val choisi = deplacement?.nouvelEndroit
        if (choisi != null && !enregistrement) {
            enregistrement = true
            portee.launch {
                val reussi = ecrire { accesPoints.deplacerPoint(deplacement.point, choisi.latitude, choisi.longitude) }
                if (reussi) terminerDeplacement() else erreur = true
                enregistrement = false
            }
        }
    }
    LaunchedEffect(centrerPoint, zone) {
        if (centrerPoint && zone != null && deplacement == null) cadre = etendue(zone.forme)
    }
    val quitterDessin = { if (dessin?.modifie == true) abandonner = true else changer(EtatCarte::terminer) }
    val enregistrerDessin: () -> Unit = {
        val forme = dessin?.takeIf { it.peutEnregistrer }?.forme
        if (dessin?.zone == 0L) {
            nommerZone()
        } else if (dessin != null && forme != null && !enregistrement) {
            enregistrement = true
            portee.launch {
                if (ecrire { accesPoints.modifierForme(dessin.zone, forme) }) changer(EtatCarte::terminer) else erreur = true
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
            if (connue != null && fiable) {
                changer { it.placerIci(connue.position.endroit) }
            }
        }
    }
    val contoursIci = remember(lieuPosition) { lieuPosition?.let(::contours).orEmpty() }
    val nomme = (actuel.selection as? Selection.Nomme)?.lieu?.takeUnless { actuel.enTravail }
    val contoursMontres = when {
        nomme != null -> listOfNotNull(nomme.contour)
        bandeauDeplie && fiable && actuel.libre -> contoursIci
        else -> emptyList()
    }
    val allerA = { resultat: Resultat ->
        changer { it.choisir(resultat) }
        zoomDestination = null
        when (resultat) {
            is Resultat.Coordonnees -> destination = Endroit(resultat.latitude, resultat.longitude)
            is Resultat.Point -> destination = Endroit(resultat.point.latitude, resultat.point.longitude)
            is Resultat.ZoneTrouvee -> cadre = etendue(resultat.zone.forme)
            is Resultat.Lieu -> if (resultat.etendue != null) {
                cadre = resultat.etendue
            } else {
                zoomDestination = if (resultat.grand) ZOOM_GRAND_LIEU else ZOOM_LIEU
                destination = Endroit(resultat.latitude, resultat.longitude)
            }
        }
    }
    BackHandler(enabled = !actuel.libre) {
        when (actuel.mode) {
            is Mode.Trace -> if (!enregistrement) quitterDessin()
            is Mode.Deplacement -> if (!enregistrement) terminerDeplacement()
            Mode.Consultation, Mode.Recherche, Mode.Placement -> changer(EtatCarte::retour)
        }
    }
    BackHandler(enabled = menuPoints) { menuPoints = false }

    Box(Modifier.fillMaxSize()) {
        FondCarte()
        val choix = affichage
        val installees = facultatives
        if (regions != null && regionsTerritoire != null && regionsSatellite != null && installees != null && choix != null) {
            VueCarte(
                base = base,
                territoire = territoire,
                facultatives = installees,
                images = images,
                affichage = choix,
                sombre = sombre,
                position = connue,
                centrer = positionDemandee,
                apresCentrage = {
                    // Une position périmée ou approximative garde son avis, et la suivante recentrera la carte.
                    if (connue?.actuelle == true) positionDemandee = false
                },
                suivre = suivi && fiable && actuel.libre,
                auDeplacement = {
                    positionDemandee = false
                    suivi = false
                },
                auRepos = { vueCarte = it },
                contours = contoursMontres,
                cadre = cadre,
                apresCadre = {
                    suivi = false
                    cadre = null
                    if (centrerPoint && zone != null) {
                        positionDemandee = false
                        apresCentragePoint()
                    }
                },
                endroit = endroit,
                auToucher = { touche, rayon, objets ->
                    when (actuel.mode) {
                        Mode.Placement -> {
                            changer(EtatCarte::terminer)
                            ajouterPoint(touche)
                        }
                        is Mode.Deplacement -> if (!enregistrement) changer { it.placerIci(touche) }
                        else -> changer { it.choisir(Selection.Place(touche, rayon, objets)) }
                    }
                },
                reperes = reperes,
                reperesTouchables = !actuel.enTravail,
                auToucherRepere = { id -> changer { it.choisir(Selection.Point(id)) } },
                auToucherPropriete = { propriete -> changer { it.choisir(Selection.Propriete(propriete)) } },
                auToucherLong = { touche ->
                    if (deplacement == null) {
                        changer(EtatCarte::terminer)
                        ajouterPoint(touche)
                    } else if (!enregistrement) {
                        changer { it.placerIci(touche) }
                    }
                },
                cible = destination ?: if (centrerPoint && point != null) endroit else null,
                zoomCible = if (destination != null) zoomDestination else null,
                apresCible = {
                    positionDemandee = false
                    suivi = false
                    destination = null
                    apresCentragePoint()
                },
                description = stringResource(R.string.carte_description),
                modifier = Modifier.fillMaxSize(),
                auGlisser = { glisse.value = it },
                apresGlissement = { resultat -> if (!enregistrement) changer { it.dessiner(resultat) } },
                zones = zonesTracees,
                auToucherZone = { id -> changer { it.choisir(Selection.Zone(id)) } },
                dessin = dessin,
                auDessiner = { touche, partie ->
                    if (!enregistrement) changer { avant -> avant.dessin?.let { avant.dessiner(it.toucher(touche, partie)) } ?: avant }
                },
            )
        }
        // Barre des points ouverte : un toucher sur la carte ne fait que la refermer.
        if (menuPoints) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume(); menuPoints = false } })
        }
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
            val etroit = maxWidth < LARGEUR_PANNEAUX + 80.dp
            // Pendant la recherche, le clavier prend la place des boutons, qui sont cachés.
            val hauteurPanneaux = maxHeight - when {
                rechercheOuverte -> 0.dp
                etroit -> HAUTEUR_BOUTONS
                else -> HAUTEUR_GAUCHE
            }
            if (regions != null && !rechercheOuverte) {
                // Laisse la place aux boutons de droite.
                Column(Modifier.align(Alignment.BottomStart).padding(end = 64.dp)) {
                    if (!actuel.enTravail) {
                        BoutonCarte(R.drawable.ic_recherche, R.string.recherche_ouvrir) {
                            menuPoints = false
                            changer(EtatCarte::rechercher)
                        }
                    }
                    MentionSource(
                        territoire = affichage?.let { it.statut || it.affectation || it.territoires } == true,
                        municipal = affichage?.municipal == true,
                        satellite = images.isNotEmpty(),
                        facultatives = facultatives.orEmpty().map { it.definition }
                            .filter { affichage?.montre(it) == true }.map { it.source },
                        ouvrirAPropos = ouvrirAPropos,
                    )
                }
            }
            if (regions != null) {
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
                    if (positionDemandee && etat != null && !rechercheOuverte) {
                        AvisPosition(
                            etat = etat,
                            refusDefinitif = refusDefinitif,
                            autoriser = autoriser,
                            fermer = { positionDemandee = false },
                        )
                    }
                    val ici = lieuPosition
                    // Un seul statut à la fois, pour ne pas confondre l'endroit touché et la position.
                    if (rechercheOuverte) {
                        PanneauRecherche(
                            groupes = groupes,
                            points = points,
                            zones = zones,
                            position = connue?.position?.endroit,
                            centre = vueCarte?.centre,
                            choisir = allerA,
                            fermer = { changer(EtatCarte::terminer) },
                            modifier = Modifier.heightIn(max = hauteurPanneaux),
                        )
                    } else if (deplacement != null) {
                        if (point != null) {
                            PanneauDeplacement(
                                point = point,
                                nouvelEndroit = deplacement.nouvelEndroit,
                                positionImprecise = imprecise,
                                utiliserPosition = utiliserPosition,
                                annuler = terminerDeplacement,
                                confirmer = confirmerDeplacement,
                                actif = !enregistrement,
                            )
                        }
                    } else if (dessin != null) {
                        PanneauDessin(
                            dessin = dessin,
                            glisse = { glisse.value },
                            changer = { nouveau -> changer { it.dessiner(nouveau) } },
                            abandonner = quitterDessin,
                            enregistrer = enregistrerDessin,
                            actif = !enregistrement,
                        )
                    } else if (actuel.mode == Mode.Placement) {
                        PanneauPlacement(
                            positionImprecise = imprecise,
                            utiliserPosition = {
                                if (connue != null && fiable) {
                                    changer(EtatCarte::terminer)
                                    ajouterPoint(connue.position.endroit)
                                } else {
                                    utiliserPosition()
                                }
                            },
                            annuler = { changer(EtatCarte::terminer) },
                        )
                    } else if (zone != null) {
                        FicheZone(
                            zone = zone,
                            groupe = groupes.find { it.id == zone.groupeId },
                            fermer = fermerFiche,
                            voirEtendue = { cadre = etendue(zone.forme) },
                            modifierContour = dessinDe(zone)?.let { trace -> { changer { it.dessiner(trace) } } },
                            exporter = { exporter = true },
                            modifier = { modifierZone(zone.id) },
                        )
                    } else if (endroit != null) {
                        FicheEndroit(
                            lieu = lieuTouche,
                            latitude = endroit.latitude,
                            longitude = endroit.longitude,
                            terrainApart = point != null || nomme != null,
                            nomCherche = nomme?.nom,
                            propriete = (actuel.selection as? Selection.Propriete)?.propriete,
                            objets = place?.objets.orEmpty(),
                            fondFonce = sombre,
                            ouvrirInstallation = ouvrirInstallation,
                            fermer = fermerFiche,
                            entete = {
                                if (nomme != null) {
                                    TitreLieu(nomme)
                                } else if (point == null) {
                                    Titre(
                                        stringResource(
                                            if (place?.cherche == true) {
                                                R.string.statut_endroit_cherche
                                            } else {
                                                R.string.statut_endroit_touche
                                            },
                                        ),
                                    )
                                } else {
                                    EntetePoint(point, groupes.find { it.id == point.groupeId })
                                }
                            },
                            mesure = {
                                if (!point?.note.isNullOrEmpty()) {
                                    Text(point.note, style = MaterialTheme.typography.bodyMedium)
                                }
                                connue?.let { DistanceDepuisPosition(it, endroit.latitude, endroit.longitude) }
                                ZonesIci(zonesTracees, endroit.latitude, endroit.longitude, choisir = { id ->
                                    changer { it.choisir(Selection.Zone(id)) }
                                })
                            },
                            boutons = {
                                if (point == null) {
                                    BoutonPrincipal(R.drawable.ic_ajouter, R.string.point_ajouter) {
                                        ajouterPoint(endroit)
                                    }
                                } else {
                                    BoutonSecondaire(null, R.string.point_deplacer) { deplacerPoint(point.id) }
                                    BoutonSecondaire(null, R.string.exporter) { exporter = true }
                                    BoutonPrincipal(null, R.string.modifier) { modifierPoint(point.id) }
                                }
                            },
                        )
                    } else if (nomme != null) {
                        FicheTerritoire(
                            territoire = nomme,
                            voirEtendue = { cadre = nomme.etendue },
                            fermer = fermerFiche,
                            mesure = {
                                connue?.let {
                                    DistanceDepuisPosition(it, nomme.latitude, nomme.longitude)
                                }
                            },
                        )
                    } else if (regions?.isEmpty() == true) {
                        InvitationTelechargement(ouvrirInstallation)
                    } else if (etat == EtatPosition.Recherche && !positionDemandee) {
                        BandeauRecherche()
                    } else if (imprecise) {
                        BandeauImprecis()
                    } else if (connue != null && ici != null) {
                        BandeauPosition(
                            lieu = ici,
                            latitude = connue.position.latitude,
                            longitude = connue.position.longitude,
                            precision = connue.position.precision,
                            minutes = connue.minutes,
                            deplie = bandeauDeplie,
                            basculer = { bandeauDeplie = !bandeauDeplie },
                            voirEtendue = if (contoursMontres.isEmpty()) {
                                null
                            } else {
                                {
                                    portee.launch {
                                        val (latitude, longitude) = connue.position
                                        cadre = chercherEtendue(contoursMontres, latitude, longitude, territoire::lire)
                                    }
                                }
                            },
                            ouvrirInstallation = ouvrirInstallation,
                            ajouterPoint = {
                                ajouterPoint(connue.position.endroit)
                            },
                        )
                    }
                    val manquante = regionManquante
                    if (manquante != null && !regions.isNullOrEmpty() && actuel.libre) {
                        AvisRegionManquante(manquante, ouvrirInstallation)
                    }
                }
            }
            if (!rechercheOuverte) {
                Column(
                    modifier = Modifier.align(Alignment.BottomEnd),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    if (regions != null) {
                        val suivie = suivi && fiable && !actuel.enTravail
                        BoutonCarte(
                            R.drawable.ic_position,
                            if (suivie) R.string.position_suivi else R.string.position_centrer,
                            actif = suivie,
                        ) {
                            if (etatPosition == EtatPosition.NonAutorisee) {
                                autoriser()
                            } else {
                                positionDemandee = true
                                suivi = true
                            }
                        }
                        BoutonCarte(R.drawable.ic_couches, R.string.couches_titre) {
                            menuPoints = false
                            panneauOuvert = true
                        }
                    }
                    if (!actuel.enTravail) {
                        BarrePoints(
                            ouvert = menuPoints,
                            ouvrir = { menuPoints = true },
                            fermer = { menuPoints = false },
                            ajouterPoint = { changer(EtatCarte::placer) },
                            dessinerZone = { changer { EtatCarte().dessiner(Dessin()) } },
                            ouvrirListe = ouvrirPoints,
                        )
                        BoutonCarte(R.drawable.ic_parametres, R.string.parametres_titre) {
                            menuPoints = false
                            ouvrirParametres()
                        }
                    }
                }
            }
        }
    }

    if (erreur) DialogueErreur { erreur = false }
    if (exporter && point != null) {
        ExporterPoint(point, groupes.find { it.id == point.groupeId }, fermer = { exporter = false })
    } else if (exporter && zone != null) {
        ExporterZone(zone, groupes.find { it.id == zone.groupeId }, fermer = { exporter = false })
    }
    if (abandonner) {
        DialogueAbandon(
            nouvelle = dessin?.zone == 0L,
            fermer = { abandonner = false },
            abandonner = {
                abandonner = false
                changer(EtatCarte::terminer)
            },
        )
    }

    val choix = affichage
    if (panneauOuvert && choix != null && regions != null) {
        PanneauCouches(
            municipalManquant = municipalManquant(regionsTerritoire.orEmpty().values),
            apercuManquant = apercuManquant(regionsTerritoire.orEmpty().values),
            facultatives = facultatives.orEmpty(),
            affichage = choix,
            satelliteInstalle = !regionsSatellite.isNullOrEmpty(),
            sombre = sombre,
            changer = { portee.launch { contexte.changerAffichage(it) } },
            // Au retour, la carte est visible, et non le panneau.
            ouvrirInstallation = {
                panneauOuvert = false
                ouvrirInstallation()
            },
            ouvrirFacultatives = {
                panneauOuvert = false
                ouvrirFacultatives()
            },
            fermer = { panneauOuvert = false },
        )
    }
}

/** Mentions exigées par les licences des données affichées. Elles ouvrent la liste complète des sources. */
@Composable
private fun MentionSource(
    territoire: Boolean,
    municipal: Boolean,
    satellite: Boolean,
    facultatives: List<String>,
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
            text = (listOfNotNull(
                stringResource(R.string.mention_osm),
                if (territoire) stringResource(R.string.mention_mrnf) else null,
                if (municipal) stringResource(R.string.mention_mamh) else null,
                if (satellite) stringResource(R.string.mention_satellite) else null,
            ) + facultatives).distinct().joinToString(" · "),
            modifier = Modifier
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Explique pourquoi les couches s'arrêtent, au lieu de laisser croire que l'endroit n'a aucune donnée. */
@Composable
private fun AvisRegionManquante(region: Int, choisir: () -> Unit) {
    CadreCarte {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.region_manquante_titre, stringArrayResource(R.array.regions)[region - 1]),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(stringResource(R.string.region_manquante_detail), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = choisir) { Text(stringResource(R.string.carte_choisir)) }
        }
    }
}

/** Au premier démarrage, la carte n'est qu'un aperçu : invite à télécharger des régions. */
@Composable
private fun InvitationTelechargement(choisir: () -> Unit) {
    CadreCarte {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.accueil_titre), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.accueil_detail), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = choisir) { Text(stringResource(R.string.carte_choisir)) }
        }
    }
}

@Composable
private fun BoutonCarte(
    @DrawableRes icone: Int,
    @StringRes libelle: Int,
    actif: Boolean = false,
    action: () -> Unit,
) {
    CadreBouton(action, Modifier.size(52.dp), actif) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icone), stringResource(libelle))
        }
    }
}
