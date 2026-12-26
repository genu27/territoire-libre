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
import ca.territoirelibre.app.points.Sommet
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
import ca.territoirelibre.app.statut.BoutonPrincipal
import ca.territoirelibre.app.statut.BoutonSecondaire
import ca.territoirelibre.app.statut.Etendue
import ca.territoirelibre.app.statut.FicheEndroit
import ca.territoirelibre.app.statut.RechercheStatut
import ca.territoirelibre.app.statut.SuiviEau
import ca.territoirelibre.app.statut.Titre
import ca.territoirelibre.app.statut.chercherEtendue
import ca.territoirelibre.app.statut.contours
import ca.territoirelibre.app.statut.eauIci
import ca.territoirelibre.app.territoire.Lieu
import ca.territoirelibre.app.territoire.ObjetTouche
import ca.territoirelibre.app.territoire.ProprieteMunicipale
import ca.territoirelibre.app.territoire.avecEau
import ca.territoirelibre.app.ui.CadreBouton
import ca.territoirelibre.app.ui.CadreCarte
import kotlinx.coroutines.launch
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng

/** Hauteur des quatre boutons et de leurs marges, à ne pas couvrir sur un écran étroit. */
private val HAUTEUR_BOUTONS = 260.dp

/** Une ville ou un grand lac se montre de plus loin qu'un étang. */
private const val ZOOM_GRAND_LIEU = 11.0
private const val ZOOM_LIEU = 13.0

/** Hauteur du bouton de recherche et de la mention des sources. */
private val HAUTEUR_GAUCHE = 120.dp
private val LARGEUR_PANNEAUX = 480.dp

/**
 * [zoneChoisie] : zone dont la fiche est ouverte. Au plus une zone ou un point est choisi à la fois.
 * [dessin] : contour en cours; il remplace les fiches. [nommerZone] ouvre le formulaire d'une nouvelle zone,
 * et [terminerDessin] abandonne le contour ou suit son enregistrement.
 * [deplacement] : point dont l'utilisateur choisit la nouvelle place; sa fiche est alors remplacée.
 * [centrerPoint] : vrai pour amener la carte jusqu'à ce point, au [pointChoisi] ou à la [zoneChoisie], puis appeler [apresCentragePoint].
 */
@Composable
fun EcranCarte(
    pointChoisi: Long?,
    choisirPoint: (Long?) -> Unit,
    zoneChoisie: Long?,
    choisirZone: (Long) -> Unit,
    modifierZone: (Long) -> Unit,
    dessin: Dessin?,
    dessiner: (Dessin) -> Unit,
    nommerZone: () -> Unit,
    terminerDessin: () -> Unit,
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
    var vueCarte by remember { mutableStateOf<CameraPosition?>(null) }
    // Région au centre de la carte, assez agrandie pour que ses couches manquent.
    val regionManquante by produceState<Int?>(null, recherche, vueCarte) {
        val centre = vueCarte?.takeIf { it.zoom >= ZOOM_DETAIL_TERRITOIRE }?.target
        value = centre?.let { recherche?.regionManquante(it.latitude, it.longitude) }
    }
    val accesPoints = remember { BasePoints.acces(contexte) }
    val groupes by remember { accesPoints.groupes() }.collectAsStateWithLifecycle(emptyList())
    val points by remember { accesPoints.points() }.collectAsStateWithLifecycle(emptyList())
    val reperes = remember(groupes, points) { reperes(groupes, points) }
    val zones by remember { accesPoints.zones() }.collectAsStateWithLifecycle(emptyList())
    val zone = remember(zones, zoneChoisie) { zones.find { it.id == zoneChoisie } }
    val zonesTracees = remember(groupes, zones, zoneChoisie, dessin?.zone) {
        // Le dessin en cours remplace l'ancien contour.
        zonesTracees(groupes, zones.filter { it.id != dessin?.zone }, zoneChoisie)
    }

    var bandeauDeplie by rememberSaveable { mutableStateOf(false) }
    var cadre by remember { mutableStateOf<Etendue?>(null) }
    var rechercheOuverte by rememberSaveable { mutableStateOf(false) }
    // Endroit trouvé par la recherche, où amener la carte.
    var destination by remember { mutableStateOf<LatLng?>(null) }
    var zoomDestination by remember { mutableStateOf<Double?>(null) }
    var endroitCherche by rememberSaveable { mutableStateOf(false) }
    // Nom officiel choisi dans la recherche : un territoire est montré en entier, un autre lieu par un repère.
    var lieuChoisi by rememberSaveable { mutableStateOf<Resultat.Lieu?>(null) }
    var endroitTouche by rememberSaveable { mutableStateOf<LatLng?>(null) }
    var proprieteChoisie by rememberSaveable { mutableStateOf<ProprieteMunicipale?>(null) }
    // Objets des couches facultatives à [endroitTouche].
    var objetsTouches by rememberSaveable { mutableStateOf<List<ObjetTouche>>(emptyList()) }
    var rayonToucher by rememberSaveable { mutableDoubleStateOf(0.0) }
    // Nouvelle place choisie pour le point à déplacer, pas encore enregistrée.
    var nouvelEndroit by rememberSaveable { mutableStateOf<LatLng?>(null) }
    var enregistrement by remember { mutableStateOf(false) }
    var exporter by rememberSaveable { mutableStateOf(false) }
    var erreur by rememberSaveable { mutableStateOf(false) }
    var abandonner by rememberSaveable { mutableStateOf(false) }
    val enDeplacement = deplacement != null
    val enDessin = dessin != null
    val glisse = remember { mutableStateOf<Dessin?>(null) }
    var menuPoints by rememberSaveable { mutableStateOf(false) }
    // Vrai tant que l'utilisateur doit toucher la place d'un nouveau point.
    var enPlacement by rememberSaveable { mutableStateOf(false) }
    // La carte sert alors à choisir une place : les fiches et les autres écrans attendent.
    val enTravail = enDeplacement || enDessin || enPlacement
    val idPoint = deplacement ?: pointChoisi
    val point = remember(points, idPoint) { points.find { it.id == idPoint } }
    val endroit = remember(point, endroitTouche, nouvelEndroit) {
        nouvelEndroit ?: point?.let { LatLng(it.latitude, it.longitude) } ?: endroitTouche
    }
    // Oubliée dès qu'un autre endroit est choisi, de quelque façon que ce soit.
    val propriete = proprieteChoisie?.takeIf { point == null && endroit == LatLng(it.latitude, it.longitude) }
    val lieuNomme = lieuChoisi?.takeIf { point == null && endroit == LatLng(it.latitude, it.longitude) }
    val territoireNomme = lieuChoisi?.takeIf { it.etendue != null && endroit == null && zone == null && !enTravail }
    // Un territoire choisi ne revient pas quand la fiche suivante se ferme.
    LaunchedEffect(endroit, zone, enTravail) { if (territoireNomme == null && lieuNomme == null) lieuChoisi = null }
    val tolerance = if (point == null) rayonToucher else 0.0
    // [produceState] garde sa valeur pendant la recherche suivante : l'endroit l'accompagne, pour ne jamais montrer
    // le statut d'un autre.
    val trouve by produceState<Pair<LatLng, Lieu>?>(null, recherche, endroit, tolerance) {
        value = endroit?.let {
            val eau = eauIci(it.latitude, it.longitude, tolerance, IndexNoms.instance(contexte)::lacs, base::lire)
            recherche?.chercher(it.latitude, it.longitude, toleranceSite = tolerance)
                ?.let { lieu -> it to lieu.avecEau(eau, planEau, coursEau) }
        }
    }
    val lieuTouche = trouve?.takeIf { it.first == endroit }?.second
    val fermerFiche = {
        endroitTouche = null
        lieuChoisi = null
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
    LaunchedEffect(centrerPoint, zone) { if (centrerPoint && zone != null) cadre = etendue(zone.forme) }
    LaunchedEffect(enDessin) { if (enDessin) endroitTouche = null }
    val quitterDessin = { if (dessin?.modifie == true) abandonner = true else terminerDessin() }
    val enregistrerDessin: () -> Unit = {
        val forme = dessin?.takeIf { it.peutEnregistrer }?.forme
        if (dessin?.zone == 0L) {
            nommerZone()
        } else if (dessin != null && forme != null && !enregistrement) {
            enregistrement = true
            portee.launch {
                if (ecrire { accesPoints.modifierForme(dessin.zone, forme) }) terminerDessin() else erreur = true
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
                nouvelEndroit = LatLng(connue.position.latitude, connue.position.longitude)
            }
        }
    }
    val contoursIci = remember(lieuPosition) { lieuPosition?.let(::contours).orEmpty() }
    val contoursMontres = territoireNomme?.let { listOfNotNull(it.contour) }
        ?: if (bandeauDeplie && fiable && endroit == null && zone == null && !enTravail && !rechercheOuverte) contoursIci else emptyList()
    val allerA = { resultat: Resultat ->
        rechercheOuverte = false
        lieuChoisi = resultat as? Resultat.Lieu
        zoomDestination = null
        objetsTouches = emptyList()
        rayonToucher = 0.0
        endroitCherche = true
        fun marquer(latitude: Double, longitude: Double) {
            choisirPoint(null)
            endroitTouche = LatLng(latitude, longitude)
            destination = endroitTouche
        }
        when (resultat) {
            is Resultat.Coordonnees -> marquer(resultat.latitude, resultat.longitude)
            is Resultat.Point -> {
                endroitTouche = null
                choisirPoint(resultat.point.id)
                destination = LatLng(resultat.point.latitude, resultat.point.longitude)
            }
            is Resultat.ZoneTrouvee -> {
                endroitTouche = null
                choisirZone(resultat.zone.id)
                cadre = etendue(resultat.zone.forme)
            }
            is Resultat.Lieu -> if (resultat.etendue != null) {
                endroitTouche = null
                choisirPoint(null)
                cadre = resultat.etendue
            } else {
                zoomDestination = if (resultat.grand) ZOOM_GRAND_LIEU else ZOOM_LIEU
                marquer(resultat.latitude, resultat.longitude)
            }
        }
    }
    BackHandler(enabled = rechercheOuverte) { rechercheOuverte = false }
    BackHandler(enabled = !rechercheOuverte && (endroit != null || zone != null || territoireNomme != null || enTravail)) {
        when {
            enDessin -> if (!enregistrement) quitterDessin()
            enPlacement -> enPlacement = false
            !enDeplacement -> fermerFiche()
            !enregistrement -> quitterDeplacement()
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
                suivre = suivi && fiable && endroit == null && zone == null && territoireNomme == null && !enTravail && !rechercheOuverte,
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
                    if (enPlacement) {
                        enPlacement = false
                        ajouterPoint(touche)
                    } else if (enDeplacement) {
                        if (!enregistrement) nouvelEndroit = touche
                    } else {
                        choisirPoint(null)
                        rechercheOuverte = false
                        endroitTouche = touche
                        objetsTouches = objets
                        endroitCherche = false
                        rayonToucher = rayon
                    }
                },
                reperes = reperes,
                reperesTouchables = !enTravail,
                auToucherRepere = {
                    rechercheOuverte = false
                    endroitTouche = null
                    choisirPoint(it)
                },
                auToucherPropriete = {
                    choisirPoint(null)
                    rechercheOuverte = false
                    proprieteChoisie = it
                    objetsTouches = emptyList()
                    endroitTouche = LatLng(it.latitude, it.longitude)
                    endroitCherche = false
                    rayonToucher = 0.0
                },
                auToucherLong = {
                    enPlacement = false
                    if (!enDeplacement) ajouterPoint(it) else if (!enregistrement) nouvelEndroit = it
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
                apresGlissement = { if (!enregistrement) dessiner(it) },
                zones = zonesTracees,
                auToucherZone = {
                    rechercheOuverte = false
                    endroitTouche = null
                    choisirZone(it)
                },
                dessin = dessin,
                auDessiner = { touche, partie ->
                    if (dessin != null && !enregistrement) {
                        dessiner(dessin.toucher(Sommet(touche.latitude, touche.longitude), partie))
                    }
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
                    if (!enTravail) {
                        BoutonCarte(R.drawable.ic_recherche, R.string.recherche_ouvrir) {
                            menuPoints = false
                            rechercheOuverte = true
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
                    val ici = lieuPosition
                    // Un seul statut à la fois, pour ne pas confondre l'endroit touché et la position.
                    if (rechercheOuverte) {
                        PanneauRecherche(
                            groupes = groupes,
                            points = points,
                            zones = zones,
                            position = connue?.position?.let { it.latitude to it.longitude },
                            centre = vueCarte?.target?.let { it.latitude to it.longitude },
                            choisir = allerA,
                            fermer = { rechercheOuverte = false },
                            modifier = Modifier.heightIn(max = hauteurPanneaux),
                        )
                    } else if (enDeplacement) {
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
                    } else if (dessin != null) {
                        PanneauDessin(
                            dessin = dessin,
                            glisse = { glisse.value },
                            changer = dessiner,
                            abandonner = quitterDessin,
                            enregistrer = enregistrerDessin,
                            actif = !enregistrement,
                        )
                    } else if (enPlacement) {
                        PanneauPlacement(
                            positionImprecise = imprecise,
                            utiliserPosition = {
                                if (connue != null && fiable) {
                                    enPlacement = false
                                    ajouterPoint(LatLng(connue.position.latitude, connue.position.longitude))
                                } else {
                                    utiliserPosition()
                                }
                            },
                            annuler = { enPlacement = false },
                        )
                    } else if (zone != null) {
                        FicheZone(
                            zone = zone,
                            groupe = groupes.find { it.id == zone.groupeId },
                            fermer = fermerFiche,
                            voirEtendue = { cadre = etendue(zone.forme) },
                            modifierContour = dessinDe(zone)?.let { { dessiner(it) } },
                            exporter = { exporter = true },
                            modifier = { modifierZone(zone.id) },
                        )
                    } else if (endroit != null) {
                        FicheEndroit(
                            lieu = lieuTouche,
                            latitude = endroit.latitude,
                            longitude = endroit.longitude,
                            terrainApart = point != null || lieuNomme != null,
                            nomCherche = lieuNomme?.nom,
                            propriete = propriete,
                            objets = if (point == null) objetsTouches else emptyList(),
                            fondFonce = sombre,
                            ouvrirInstallation = ouvrirInstallation,
                            fermer = fermerFiche,
                            entete = {
                                if (lieuNomme != null) {
                                    TitreLieu(lieuNomme)
                                } else if (point == null) {
                                    Titre(
                                        stringResource(
                                            if (endroitCherche) {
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
                                ZonesIci(zonesTracees, endroit.latitude, endroit.longitude, choisir = {
                                    endroitTouche = null
                                    choisirZone(it)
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
                    } else if (territoireNomme != null) {
                        FicheTerritoire(
                            territoire = territoireNomme,
                            voirEtendue = { cadre = territoireNomme.etendue },
                            fermer = fermerFiche,
                            mesure = {
                                connue?.let {
                                    DistanceDepuisPosition(it, territoireNomme.latitude, territoireNomme.longitude)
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
                                ajouterPoint(LatLng(connue.position.latitude, connue.position.longitude))
                            },
                        )
                    }
                    val manquante = regionManquante
                    if (manquante != null && !regions.isNullOrEmpty() && endroit == null && zone == null && territoireNomme == null && !enTravail &&
                        !rechercheOuverte
                    ) {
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
                        val suivie = suivi && fiable && !enTravail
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
                    if (!enTravail) {
                        BarrePoints(
                            ouvert = menuPoints,
                            ouvrir = { menuPoints = true },
                            fermer = { menuPoints = false },
                            ajouterPoint = {
                                fermerFiche()
                                enPlacement = true
                            },
                            dessinerZone = {
                                fermerFiche()
                                dessiner(Dessin())
                            },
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
                terminerDessin()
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
