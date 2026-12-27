package ca.territoirelibre.app

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import ca.territoirelibre.app.carte.ActionsCarte
import ca.territoirelibre.app.carte.EcranCarte
import ca.territoirelibre.app.carte.EtatCarte
import ca.territoirelibre.app.carte.FondCarte
import ca.territoirelibre.app.carte.Mode
import ca.territoirelibre.app.carte.Selection
import ca.territoirelibre.app.donnees.DialogueMiseAJour
import ca.territoirelibre.app.donnees.DialogueNouvelleVersion
import ca.territoirelibre.app.donnees.EcranInstallation
import ca.territoirelibre.app.donnees.EtatInstallation
import ca.territoirelibre.app.donnees.Installation
import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.parametres.DialogueNouveautes
import ca.territoirelibre.app.parametres.EcranAPropos
import ca.territoirelibre.app.parametres.EcranNouveautes
import ca.territoirelibre.app.parametres.EcranParametres
import ca.territoirelibre.app.parametres.LocalReglages
import ca.territoirelibre.app.parametres.retenirVersionVue
import ca.territoirelibre.app.points.AvisRetablissement
import ca.territoirelibre.app.points.BasePoints
import ca.territoirelibre.app.points.Dessin
import ca.territoirelibre.app.points.DialogueImportation
import ca.territoirelibre.app.points.EcranPoints
import ca.territoirelibre.app.points.ModifierPoint
import ca.territoirelibre.app.points.ModifierZone
import ca.territoirelibre.app.points.NouvelleZone
import ca.territoirelibre.app.recherche.EcranHistorique
import ca.territoirelibre.app.recherche.Resultat
import ca.territoirelibre.app.recherche.retenirRecherche
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Chaque écran connaît celui où mène le bouton de retour. La carte est la racine. */
private enum class Ecran(val parent: Ecran?) {
    CARTE(null),
    INSTALLATION(CARTE),
    POINTS(CARTE),
    HISTORIQUE(CARTE),
    PARAMETRES(CARTE),
    A_PROPOS(PARAMETRES),
    NOUVEAUTES(A_PROPOS),
}

/** [fichierRecu] : fichier GPX, KML ou GeoJSON ouvert depuis une autre application, à oublier après [apresReception]. */
@Composable
fun Navigation(fichierRecu: Uri?, apresReception: () -> Unit) {
    val contexte = LocalContext.current
    val installation = remember { Installation.instance(contexte) }
    // Conservé pendant une rotation et après un arrêt de l'application par le système.
    // Nul au premier démarrage, le temps de savoir si un téléchargement est en cours.
    var ecran by rememberSaveable { mutableStateOf<Ecran?>(null) }
    // Les cartes s'ouvrent à partir de la carte ou des paramètres : y revenir.
    var avantInstallation by rememberSaveable { mutableStateOf(Ecran.CARTE) }
    // Les nouveautés s'ouvrent à partir de leur annonce, sur la carte, ou d'« À propos ».
    var avantNouveautes by rememberSaveable { mutableStateOf(Ecran.A_PROPOS) }
    val retour: () -> Unit = {
        when (ecran) {
            Ecran.INSTALLATION -> avantInstallation
            Ecran.NOUVEAUTES -> avantNouveautes
            else -> ecran?.parent
        }?.let { ecran = it }
    }
    fun ouvrirNouveautes(origine: Ecran) {
        avantNouveautes = origine
        ecran = Ecran.NOUVEAUTES
    }
    var versFacultatives by rememberSaveable { mutableStateOf(false) }
    fun ouvrirInstallation(origine: Ecran, facultatives: Boolean = false) {
        avantInstallation = origine
        versFacultatives = facultatives
        ecran = Ecran.INSTALLATION
    }
    // Garde l'endroit affiché par la carte pendant qu'un autre écran la remplace.
    val vueCarte = rememberSaveableStateHolder()
    // Ce que l'utilisateur fait sur la carte, et la fiche ouverte. Gardé ici, le dessin d'une zone survit au formulaire
    // de son nom, et aucun avis ne s'ouvre par-dessus un travail en cours.
    var etatCarte by rememberSaveable { mutableStateOf(EtatCarte()) }
    val choisir = { selection: Selection -> etatCarte = etatCarte.choisir(selection) }
    var zoneAModifier by rememberSaveable { mutableStateOf<Long?>(null) }
    var nommerZone by rememberSaveable { mutableStateOf(false) }
    // Vrai tant que la carte doit se centrer sur le point ou la zone choisis.
    var centrerPoint by rememberSaveable { mutableStateOf(false) }
    // Recherche passée où amener la carte, une fois.
    var aMontrer by remember { mutableStateOf<Resultat?>(null) }
    // Le menu des couches demandé dans les paramètres s'ouvre sur la carte, pour voir l'effet de chaque choix.
    var ouvrirCouches by rememberSaveable { mutableStateOf(false) }
    var positionHistorique by rememberSaveable { mutableStateOf<Endroit?>(null) }
    val portee = rememberCoroutineScope()
    // Le formulaire s'ouvre par-dessus l'écran actuel.
    var pointAModifier by rememberSaveable { mutableStateOf<Long?>(null) }
    // La nouvelle place d'un point se choisit sur la carte. Son formulaire, s'il était ouvert, est caché en attendant et
    // garde ce qui a été tapé. [ecranAvantDeplacement] : écran où revenir ensuite.
    var ecranAvantDeplacement by rememberSaveable { mutableStateOf<Ecran?>(null) }
    val etatFormulaire = rememberSaveableStateHolder()
    var fichierAImporter by rememberSaveable { mutableStateOf<Uri?>(null) }
    LaunchedEffect(fichierRecu) {
        if (fichierRecu != null) {
            fichierAImporter = fichierRecu
            apresReception()
        }
    }

    LaunchedEffect(Unit) {
        if (ecran == null) {
            installation.ouvrir()
            val aSuivre = when (installation.etat.first()) {
                EtatInstallation.Inactive, EtatInstallation.Terminee -> false
                else -> true
            }
            ecran = if (aSuivre) Ecran.INSTALLATION else Ecran.CARTE
        }
    }
    val cycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(cycle) {
        cycle.repeatOnLifecycle(Lifecycle.State.STARTED) { installation.verifierAutomatiquement() }
    }
    BackHandler(enabled = ecran?.parent != null, onBack = retour)

    // Pendant un déplacement, le formulaire du point est caché et la carte se voit.
    val formulaireOuvert = nommerZone || zoneAModifier != null ||
        pointAModifier != null && etatCarte.deplacement == null
    when (ecran) {
        null -> FondCarte()
        Ecran.CARTE -> vueCarte.SaveableStateProvider(Ecran.CARTE.name) {
            EcranCarte(
                etat = etatCarte,
                changer = { etatCarte = it(etatCarte) },
                actions = ActionsCarte(
                    modifierZone = { zoneAModifier = it },
                    nommerZone = { nommerZone = true },
                    deplacerPoint = {
                        etatCarte = etatCarte.deplacer(it)
                        ecranAvantDeplacement = Ecran.CARTE
                    },
                    terminerDeplacement = {
                        etatCarte = etatCarte.terminer()
                        centrerPoint = false
                        ecran = ecranAvantDeplacement ?: Ecran.CARTE
                    },
                    modifierPoint = { pointAModifier = it },
                    ouvrirPoints = { ecran = Ecran.POINTS },
                    ouvrirParametres = { ecran = Ecran.PARAMETRES },
                    ouvrirAPropos = { ecran = Ecran.A_PROPOS },
                    ouvrirInstallation = { ouvrirInstallation(Ecran.CARTE) },
                    ouvrirFacultatives = { ouvrirInstallation(Ecran.CARTE, facultatives = true) },
                    ouvrirHistorique = {
                        positionHistorique = it
                        ecran = Ecran.HISTORIQUE
                    },
                ),
                couverte = formulaireOuvert,
                centrerPoint = centrerPoint,
                apresCentragePoint = { centrerPoint = false },
                aMontrer = aMontrer,
                apresMontrer = { aMontrer = null },
                ouvrirCouches = ouvrirCouches,
                apresOuvertureCouches = { ouvrirCouches = false },
            )
        }
        Ecran.INSTALLATION -> EcranInstallation(installation, versFacultatives, retour, ouvrirCarte = { ecran = Ecran.CARTE })
        Ecran.POINTS -> EcranPoints(
            retour,
            voir = {
                choisir(Selection.Point(it))
                centrerPoint = true
                ecran = Ecran.CARTE
            },
            modifier = { pointAModifier = it },
            voirZone = {
                choisir(Selection.Zone(it))
                centrerPoint = true
                ecran = Ecran.CARTE
            },
            modifierZone = { zoneAModifier = it },
            dessinerZone = {
                etatCarte = EtatCarte().dessiner(Dessin())
                ecran = Ecran.CARTE
            },
            importer = { fichierAImporter = it },
        )
        Ecran.HISTORIQUE -> EcranHistorique(
            positionHistorique,
            retour,
            choisir = {
                etatCarte = etatCarte.choisir(it)
                aMontrer = it
                ecran = Ecran.CARTE
                portee.launch { contexte.retenirRecherche(it) }
            },
        )
        Ecran.PARAMETRES -> EcranParametres(
            installation,
            retour,
            ouvrirInstallation = { ouvrirInstallation(Ecran.PARAMETRES) },
            ouvrirCouches = {
                ouvrirCouches = true
                ecran = Ecran.CARTE
            },
            ouvrirAPropos = { ecran = Ecran.A_PROPOS },
        )
        Ecran.A_PROPOS -> EcranAPropos(retour, ouvrirNouveautes = { ouvrirNouveautes(Ecran.A_PROPOS) })
        Ecran.NOUVEAUTES -> EcranNouveautes(retour)
    }
    val aModifier = pointAModifier
    if (nommerZone) {
        etatCarte.dessin?.forme?.let { forme ->
            NouvelleZone(
                forme,
                fermer = { nommerZone = false },
                apresAjout = { choisir(Selection.Zone(it)) },
            )
        }
    } else if (zoneAModifier != null) {
        zoneAModifier?.let { ModifierZone(it, fermer = { zoneAModifier = null }) }
    } else if (aModifier != null && etatCarte.deplacement == null) {
        val cle = "point-$aModifier"
        etatFormulaire.SaveableStateProvider(cle) {
            ModifierPoint(
                aModifier,
                fermer = {
                    pointAModifier = null
                    // Sinon, le formulaire rouvert plus tard montrerait des modifications abandonnées.
                    etatFormulaire.removeState(cle)
                },
                deplacer = {
                    // Depuis la liste, le point n'est pas forcément à l'écran.
                    centrerPoint = ecran != Ecran.CARTE
                    ecranAvantDeplacement = ecran
                    etatCarte = etatCarte.deplacer(aModifier)
                    ecran = Ecran.CARTE
                },
            )
        }
    }
    fichierAImporter?.let { fichier ->
        key(fichier) { DialogueImportation(fichier, fermer = { fichierAImporter = null }) }
    }
    // Attend que l'utilisateur ait fini ce qu'il fait ailleurs que sur ces deux écrans.
    val offre by installation.offre.collectAsState()
    val nouvelleVersion by installation.nouvelleVersion.collectAsState()
    val occupe = aModifier != null || fichierAImporter != null || zoneAModifier != null ||
        etatCarte.mode != Mode.Consultation
    val copie = remember { BasePoints.copieSecours(contexte) }
    val avisRetablissement by copie.avis.collectAsState()
    val annoncer = LocalReglages.current.versionVue < BuildConfig.VERSION_CODE &&
        ecran == Ecran.CARTE && etatCarte.libre && avisRetablissement == null
    if (!occupe && (ecran == Ecran.CARTE || ecran == Ecran.PARAMETRES)) {
        val cartes = offre
        val version = nouvelleVersion
        if (annoncer) {
            // Les offres attendent leur tour.
            DialogueNouveautes(
                fermer = { portee.launch { contexte.retenirVersionVue() } },
                voirTout = { ouvrirNouveautes(Ecran.CARTE) },
            )
        } else if (cartes != null) {
            DialogueMiseAJour(installation, cartes, apresLancement = { ouvrirInstallation(Ecran.CARTE) })
        } else if (version != null) {
            DialogueNouvelleVersion(installation, version)
        }
    }
    AvisRetablissement()
}
