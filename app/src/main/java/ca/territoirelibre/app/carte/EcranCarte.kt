package ca.territoirelibre.app.carte

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.territoirelibre.app.R
import ca.territoirelibre.app.donnees.Installation
import ca.territoirelibre.app.donnees.MagasinSatellite
import ca.territoirelibre.app.donnees.MagasinTuiles
import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.geo.chercherEtendue
import ca.territoirelibre.app.parametres.LocalReglages
import ca.territoirelibre.app.parametres.changerAffichage
import ca.territoirelibre.app.parametres.changerReglages
import ca.territoirelibre.app.parametres.lireAffichage
import ca.territoirelibre.app.points.Ajout
import ca.territoirelibre.app.points.BarrePoints
import ca.territoirelibre.app.points.BasePoints
import ca.territoirelibre.app.points.Dessin
import ca.territoirelibre.app.points.ExporterPoint
import ca.territoirelibre.app.points.ExporterZone
import ca.territoirelibre.app.points.PanneauAjout
import ca.territoirelibre.app.points.PanneauDeplace
import ca.territoirelibre.app.points.PanneauSuperposes
import ca.territoirelibre.app.points.etendue
import ca.territoirelibre.app.points.reperes
import ca.territoirelibre.app.points.zonesTracees
import ca.territoirelibre.app.position.AvisPosition
import ca.territoirelibre.app.recherche.IndexNoms
import ca.territoirelibre.app.recherche.Resultat
import ca.territoirelibre.app.recherche.retenirRecherche
import ca.territoirelibre.app.statut.RechercheStatut
import ca.territoirelibre.app.statut.SuiviEau
import ca.territoirelibre.app.statut.SuiviSentier
import ca.territoirelibre.app.statut.contours
import ca.territoirelibre.app.statut.eauIci
import ca.territoirelibre.app.statut.sentierIci
import ca.territoirelibre.app.territoire.Lieu
import ca.territoirelibre.app.territoire.avecEau
import ca.territoirelibre.app.territoire.avecSentier
import kotlinx.coroutines.launch

/** Hauteur des quatre boutons et de leurs marges, à ne pas couvrir sur un écran étroit. */
private val HAUTEUR_BOUTONS = 260.dp

/** Une ville ou un grand lac se montre de plus loin qu'un étang. */
private const val ZOOM_GRAND_LIEU = 11.0
private const val ZOOM_LIEU = 13.0

/** Hauteur du bouton de recherche et de la mention des sources. */
private val HAUTEUR_GAUCHE = 120.dp
private val LARGEUR_PANNEAUX = 480.dp

/** Le haut de la carte montre le nouveau point, sauf si le clavier ne laisse pas assez de place aux deux. */
private const val PART_AJOUT = 0.65f
private val HAUTEUR_AJOUT = 300.dp

private fun camera(resultat: Resultat): DemandeCamera = when (resultat) {
    is Resultat.Coordonnees -> DemandeCamera.Lieu(Endroit(resultat.latitude, resultat.longitude))
    is Resultat.Point -> DemandeCamera.Lieu(Endroit(resultat.point.latitude, resultat.point.longitude))
    is Resultat.ZoneTrouvee -> DemandeCamera.Cadre(etendue(resultat.zone.forme))
    is Resultat.Lieu -> resultat.etendue?.let { DemandeCamera.Cadre(it) } ?: DemandeCamera.Lieu(
        Endroit(resultat.latitude, resultat.longitude), if (resultat.grand) ZOOM_GRAND_LIEU else ZOOM_LIEU,
    )
}

/**
 * [etat] : mode et fiche ouverte, gardés par `Navigation` pendant qu'un autre écran ou un formulaire remplace la carte.
 * [changer] reçoit une transition, et non un résultat, pour qu'aucune ne parte d'un état dépassé.
 * [couverte] : vrai si un formulaire cache toute la carte.
 * [centrerPoint] : vrai pour amener la carte jusqu'au point ou à la zone choisis, puis appeler [apresCentragePoint].
 * [aMontrer] : recherche passée, déjà choisie dans [etat], où amener la carte avant d'appeler [apresMontrer].
 * [ouvrirCouches] : vrai pour ouvrir le menu des couches, puis appeler [apresOuvertureCouches].
 */
@Composable
fun EcranCarte(
    etat: EtatCarte,
    changer: ((EtatCarte) -> EtatCarte) -> Unit,
    actions: ActionsCarte,
    couverte: Boolean,
    centrerPoint: Boolean,
    apresCentragePoint: () -> Unit,
    aMontrer: Resultat?,
    apresMontrer: () -> Unit,
    ouvrirCouches: Boolean,
    apresOuvertureCouches: () -> Unit,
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
    LaunchedEffect(ouvrirCouches) {
        if (ouvrirCouches) {
            panneauOuvert = true
            apresOuvertureCouches()
        }
    }

    val activite = LocalActivity.current
    // L'heure et la pile d'Android restent lisibles sur l'imagerie, qui est sombre même avec le thème clair.
    val barres = remember(activite, vue) { activite?.window?.let { WindowCompat.getInsetsController(it, vue) } }
    val fondSombre = sombre || images.isNotEmpty()
    LaunchedEffect(barres, sombre, fondSombre) { barres?.isAppearanceLightStatusBars = !fondSombre }
    DisposableEffect(barres, sombre) {
        onDispose { barres?.isAppearanceLightStatusBars = !sombre }
    }

    val position = rememberPositionCarte(demanderAOuverture = true)

    // Nouvelle recherche à chaque changement de régions : les tuiles qu'elle garde ne seraient plus bonnes.
    val recherche = remember(regionsTerritoire) {
        regionsTerritoire?.let { RechercheStatut(contexte, territoire, it.keys) }
    }
    val suiviEau = remember(regions) { SuiviEau({ IndexNoms.instance(contexte).lacs(it) }, base::lire) }
    val suiviSentier = remember(regions) { SuiviSentier(base::lire) }
    val planEau = stringResource(R.string.eau_etendue)
    val coursEau = stringResource(R.string.eau_riviere)
    val lieuPosition by produceState<Lieu?>(
        null, recherche, suiviEau, suiviSentier, position.connue?.position, position.connue?.deplacement, position.imprecise,
    ) {
        val ici = position.connue?.position
        val deplacement = position.connue?.deplacement ?: 0.0
        value = if (recherche == null || ici == null || position.imprecise) {
            null
        } else {
            val eau = suiviEau.eau(ici.latitude, ici.longitude)
            recherche.chercher(ici.latitude, ici.longitude, ici.precision?.let { it + deplacement })
                .avecEau(eau, planEau, coursEau)
                .avecSentier(suiviSentier.sentier(ici.latitude, ici.longitude), eau)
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
    val pointsLus by remember { accesPoints.points() }.collectAsStateWithLifecycle(emptyList())
    // Un point lâché reste sous le doigt en attendant que la base annonce sa nouvelle place.
    var lache by remember { mutableStateOf<Pair<Long, Endroit>?>(null) }
    val points = remember(pointsLus, lache) {
        val (id, place) = lache ?: return@remember pointsLus
        pointsLus.map { if (it.id == id) it.copy(latitude = place.latitude, longitude = place.longitude) else it }
    }
    val zones by remember { accesPoints.zones() }.collectAsStateWithLifecycle(emptyList())
    // Un point ou une zone qui vient d'être supprimé n'a plus de fiche.
    val actuel = remember(etat, points, zones) { etat.existant(points.map { it.id }, zones.map { it.id }) }
    val travail = rememberTravailCarte(actuel, changer, actions, accesPoints)
    val dessin = actuel.dessin
    LaunchedEffect(pointsLus, travail.erreur) { lache = null }
    val zone = remember(zones, actuel) { zones.find { it.id == actuel.zone } }
    val objets = remember(groupes, points, zones, zone?.id, dessin?.zone) {
        // Le dessin en cours remplace l'ancien contour.
        ObjetsUtilisateur(groupes, points, zones, zonesTracees(groupes, zones.filter { it.id != dessin?.zone }, zone?.id))
    }

    var bandeauDeplie by rememberSaveable { mutableStateOf(false) }
    // Endroit ou territoire où amener la carte, une fois.
    var demande by remember { mutableStateOf<DemandeCamera?>(null) }
    var exporter by rememberSaveable { mutableStateOf(false) }
    val glisse = remember { mutableStateOf<Dessin?>(null) }
    // Lu seulement par la carte, pour savoir si le faisceau de la position se voit.
    val cadrePanneau = remember { mutableStateOf<Rect?>(null) }
    var menuPoints by rememberSaveable { mutableStateOf(false) }
    val point = remember(points, actuel) { points.find { it.id == actuel.point } }
    val endroit = remember(point, actuel) {
        actuel.endroit ?: point?.let { Endroit(it.latitude, it.longitude) }
    }
    val reperes = remember(groupes, points, actuel.point) {
        reperes(groupes, points).map { if (it.id == actuel.point) it.copy(choisi = true) else it }
    }
    // Une icône centrée sur l'endroit est mise en évidence autrement : le repère la cacherait.
    val endroitMontre = endroit.takeUnless { actuel.endroit == null && reperes.any { it.choisi && it.centre } }
    val place = actuel.selection as? Selection.Place
    val tolerance = place?.rayon ?: 0.0
    // [produceState] garde sa valeur pendant la recherche suivante : l'endroit l'accompagne, pour ne jamais montrer
    // le statut d'un autre.
    val trouve by produceState<Pair<Endroit, Lieu>?>(null, recherche, endroit, tolerance) {
        value = endroit?.let {
            val eau = eauIci(it.latitude, it.longitude, tolerance, { cadre -> IndexNoms.instance(contexte).lacs(cadre) }, base::lire)
            val sentier = sentierIci(it.latitude, it.longitude, tolerance, base::lire)
            recherche?.chercher(it.latitude, it.longitude, toleranceSite = tolerance)
                ?.let { lieu -> it to lieu.avecEau(eau, planEau, coursEau).avecSentier(sentier, eau) }
        }
    }
    val lieuTouche = trouve?.takeIf { it.first == endroit }?.second
    LaunchedEffect(centrerPoint, zone) {
        if (centrerPoint && zone != null && actuel.deplacement == null) demande = DemandeCamera.Cadre(etendue(zone.forme))
    }
    val contoursIci = remember(lieuPosition) { lieuPosition?.let(::contours).orEmpty() }
    val nomme = (actuel.selection as? Selection.Nomme)?.lieu?.takeUnless { actuel.enTravail }
    val contoursMontres = when {
        nomme != null -> listOfNotNull(nomme.contour)
        bandeauDeplie && position.fiable && actuel.libre -> contoursIci
        else -> emptyList()
    }
    val allerA = { resultat: Resultat ->
        changer { it.choisir(resultat) }
        demande = camera(resultat)
        portee.launch { contexte.retenirRecherche(resultat) }
        Unit
    }
    LaunchedEffect(aMontrer) {
        if (aMontrer != null) {
            demande = camera(aMontrer)
            apresMontrer()
        }
    }
    val ajouterPoint = { touche: Endroit -> travail.ajouterPoint(touche) { demande = DemandeCamera.Degagement(touche) } }
    // Un endroit choisi du doigt sert au point qu'on déplace, sinon à un nouveau point.
    val placerIci = { touche: Endroit ->
        if (actuel.deplacement == null) {
            ajouterPoint(touche)
        } else if (!travail.enregistrement) {
            changer { it.placerIci(touche) }
        }
    }
    val demandeActuelle = when {
        demande != null -> demande
        centrerPoint && point != null && endroit != null -> DemandeCamera.Lieu(endroit)
        position.demandee -> DemandeCamera.Position
        else -> null
    }
    BackHandler(enabled = !actuel.libre) { travail.retour() }
    BackHandler(enabled = menuPoints) { menuPoints = false }

    Box(Modifier.fillMaxSize()) {
        FondCarte()
        val choix = affichage
        val installees = facultatives
        if (regions != null && regionsTerritoire != null && regionsSatellite != null && installees != null && choix != null) {
            VueCarte(
                base = base,
                territoire = territoire,
                sombre = sombre,
                contenu = ContenuCarte(
                    choix, position.connue, contoursMontres, endroitMontre, reperes, objets.zonesTracees, dessin,
                ),
                modifier = Modifier.fillMaxSize(),
                facultatives = installees,
                images = images,
                gestes = GestesCarte(
                    toucher = { selection ->
                        if (actuel.ajout != null) {
                            changer(EtatCarte::terminer)
                        } else if (actuel.enTravail) {
                            if (selection is Selection.Place) placerIci(selection.endroit)
                        } else {
                            changer { it.toucher(selection) }
                        }
                    },
                    objetsTouchables = !actuel.enTravail,
                    pointsDeplacables = actuel.mode == Mode.Consultation || actuel.ajout != null,
                    pointDirect = actuel.ajout?.point,
                    lacherPoint = { id, place ->
                        points.find { it.id == id }?.let {
                            travail.lacherPoint(it, place)
                            lache = id to place
                        }
                    },
                    toucherLong = placerIci,
                    dessiner = { touche, partie ->
                        if (!travail.enregistrement) {
                            changer { avant -> avant.dessin?.let { avant.dessiner(it.toucher(touche, partie)) } ?: avant }
                        }
                    },
                    glisser = { glisse.value = it },
                    finirGlissement = { resultat -> if (!travail.enregistrement) changer { it.dessiner(resultat) } },
                    deplacer = position::lacher,
                    reposer = { vueCarte = it },
                ),
                suivre = position.suivi && position.fiable && actuel.libre,
                orienter = !panneauOuvert && !couverte,
                cache = { cadrePanneau.value },
                demande = demandeActuelle,
                apresCamera = {
                    if (it == DemandeCamera.Position) {
                        position.centree()
                    } else {
                        // Le suivi reprend quand le panneau d'ajout se ferme.
                        if (it !is DemandeCamera.Degagement) position.lacher()
                        demande = null
                        apresCentragePoint()
                    }
                },
            )
        }
        // Barre des points ouverte : un toucher sur la carte ne fait que la refermer.
        if (menuPoints) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume(); menuPoints = false } })
        }
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
            // Le clavier ou le panneau du bas prend leur place.
            val boutonsVisibles = actuel.mode != Mode.Recherche && actuel.bas == null
            val etroit = maxWidth < LARGEUR_PANNEAUX + 80.dp
            // Pendant la recherche, le clavier prend la place des boutons, qui sont cachés.
            val hauteurPanneaux = maxHeight - when {
                actuel.mode == Mode.Recherche -> 0.dp
                etroit -> HAUTEUR_BOUTONS
                else -> HAUTEUR_GAUCHE
            }
            if (regions != null && boutonsVisibles) {
                // Laisse la place aux boutons de droite.
                Column(Modifier.align(Alignment.BottomStart).padding(end = 64.dp)) {
                    if (!actuel.enTravail) {
                        BoutonCarte(R.drawable.ic_recherche, R.string.recherche_ouvrir) {
                            menuPoints = false
                            changer(EtatCarte::rechercher)
                        }
                    }
                    MentionSource(affichage, images.isNotEmpty(), facultatives.orEmpty(), actions.ouvrirAPropos)
                }
            }
            if (regions != null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        // En mode paysage, ne couvre pas les boutons.
                        .widthIn(max = LARGEUR_PANNEAUX)
                        .heightIn(max = hauteurPanneaux)
                        .onGloballyPositioned { cadrePanneau.value = it.boundsInRoot() }
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (boutonsVisibles) AvisPosition(position)
                    PanneauHaut(
                        etat = actuel,
                        changer = changer,
                        actions = actions,
                        travail = travail,
                        ajouterPoint = ajouterPoint,
                        position = position,
                        objets = objets,
                        lieuIci = lieuPosition,
                        endroit = endroit,
                        lieuTouche = lieuTouche,
                        centre = vueCarte?.centre,
                        aucuneRegion = regions?.isEmpty() == true,
                        hauteur = hauteurPanneaux,
                        glisse = { glisse.value },
                        deplie = bandeauDeplie,
                        basculer = { bandeauDeplie = !bandeauDeplie },
                        voirEtendueIci = position.connue?.position?.takeIf { contoursMontres.isNotEmpty() }?.let { ici ->
                            {
                                portee.launch {
                                    chercherEtendue(contoursMontres, ici.latitude, ici.longitude, territoire::lire)
                                        ?.let { demande = DemandeCamera.Cadre(it) }
                                }
                            }
                        },
                        voirEtendue = { demande = DemandeCamera.Cadre(it) },
                        allerA = allerA,
                        exporter = { exporter = true },
                    )
                    val manquante = regionManquante
                    if (manquante != null && !regions.isNullOrEmpty() && actuel.libre) {
                        AvisRegionManquante(manquante, actions.ouvrirInstallation)
                    }
                }
            }
            if (boutonsVisibles) {
                Column(
                    modifier = Modifier.align(Alignment.BottomEnd),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    if (regions != null) {
                        BoutonPosition(position, suivie = position.suivi && position.fiable && !actuel.enTravail)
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
                            ouvrirListe = actions.ouvrirPoints,
                        )
                        BoutonCarte(R.drawable.ic_parametres, R.string.parametres_titre) {
                            menuPoints = false
                            actions.ouvrirParametres()
                        }
                    }
                }
            }
            AnimatedContent(
                targetState = actuel.bas,
                modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = LARGEUR_PANNEAUX),
                transitionSpec = {
                    (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { it } + fadeOut()) using
                        SizeTransform(clip = false)
                },
                contentAlignment = Alignment.BottomCenter,
                label = "bas",
                contentKey = { if (it is Ajout) it.point else it },
            ) { bas ->
                val hauteur = maxOf(this@BoxWithConstraints.maxHeight * PART_AJOUT, HAUTEUR_AJOUT)
                    .coerceAtMost(this@BoxWithConstraints.maxHeight)
                when (bas) {
                    is Selection.Superposes -> PanneauSuperposes(
                        points = bas.ids.mapNotNull(objets::point),
                        groupes = groupes,
                        hauteur = hauteur,
                        choisir = { id -> changer { it.choisir(Selection.Point(id)) } },
                        fermer = { changer { EtatCarte() } },
                    )
                    is Selection.Deplace -> PanneauDeplace(
                        nom = objets.point(bas.id)?.nom.orEmpty(),
                        annuler = { travail.remettre(bas) },
                        fermer = { changer { EtatCarte() } },
                    )
                    is Ajout -> PanneauAjout(
                        ajout = bas,
                        groupes = groupes,
                        points = points,
                        hauteur = hauteur,
                        changer = travail::completer,
                        fermer = { changer(EtatCarte::terminer) },
                        annuler = travail::annulerAjout,
                    )
                }
            }
        }
    }

    travail.Dialogues()
    if (exporter && point != null) {
        ExporterPoint(point, groupes.find { it.id == point.groupeId }, fermer = { exporter = false })
    } else if (exporter && zone != null) {
        ExporterZone(zone, groupes.find { it.id == zone.groupeId }, fermer = { exporter = false })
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
            favoris = LocalReglages.current.favoris,
            sectionsOuvertes = LocalReglages.current.sectionsOuvertes,
            changer = { portee.launch { contexte.changerAffichage(it) } },
            changerFavoris = { choix -> portee.launch { contexte.changerReglages { it.copy(favoris = choix(it.favoris)) } } },
            retenirSections = { ouvertes -> portee.launch { contexte.changerReglages { it.copy(sectionsOuvertes = ouvertes) } } },
            // Au retour, la carte est visible, et non le panneau.
            ouvrirInstallation = {
                panneauOuvert = false
                actions.ouvrirInstallation()
            },
            ouvrirFacultatives = {
                panneauOuvert = false
                actions.ouvrirFacultatives()
            },
            fermer = { panneauOuvert = false },
        )
    }
}
