package ca.territoirelibre.app.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import ca.territoirelibre.app.carte.EcranCarte
import ca.territoirelibre.app.carte.FondCarte
import ca.territoirelibre.app.donnees.DialogueMiseAJour
import ca.territoirelibre.app.donnees.DialogueNouvelleVersion
import ca.territoirelibre.app.donnees.EcranInstallation
import ca.territoirelibre.app.donnees.EtatInstallation
import ca.territoirelibre.app.donnees.Installation
import ca.territoirelibre.app.parametres.EcranAPropos
import ca.territoirelibre.app.parametres.EcranParametres
import ca.territoirelibre.app.points.AvisRetablissement
import ca.territoirelibre.app.points.Dessin
import ca.territoirelibre.app.points.DialogueImportation
import ca.territoirelibre.app.points.EcranPoints
import ca.territoirelibre.app.points.ModifierPoint
import ca.territoirelibre.app.points.ModifierZone
import ca.territoirelibre.app.points.NouveauPoint
import ca.territoirelibre.app.points.NouvelleZone
import kotlinx.coroutines.flow.first
import org.maplibre.android.geometry.LatLng

/** Chaque écran connaît celui où mène le bouton de retour. La carte est la racine. */
private enum class Ecran(val parent: Ecran?) {
    CARTE(null),
    INSTALLATION(CARTE),
    POINTS(CARTE),
    PARAMETRES(CARTE),
    A_PROPOS(PARAMETRES),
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
    val retour: () -> Unit = {
        (if (ecran == Ecran.INSTALLATION) avantInstallation else ecran?.parent)?.let { ecran = it }
    }
    var versFacultatives by rememberSaveable { mutableStateOf(false) }
    fun ouvrirInstallation(origine: Ecran, facultatives: Boolean = false) {
        avantInstallation = origine
        versFacultatives = facultatives
        ecran = Ecran.INSTALLATION
    }
    // Garde l'endroit affiché par la carte pendant qu'un autre écran la remplace.
    val etatCarte = rememberSaveableStateHolder()
    // Point d'intérêt dont la carte montre la fiche, et vrai tant qu'elle doit se centrer sur lui.
    var pointChoisi by rememberSaveable { mutableStateOf<Long?>(null) }
    // Zone dont la carte montre la fiche. Au plus un point ou une zone est choisi.
    var zoneChoisie by rememberSaveable { mutableStateOf<Long?>(null) }
    val choisirPoint = { id: Long? ->
        pointChoisi = id
        zoneChoisie = null
    }
    val choisirZone = { id: Long ->
        pointChoisi = null
        zoneChoisie = id
    }
    var zoneAModifier by rememberSaveable { mutableStateOf<Long?>(null) }
    // Contour en cours sur la carte. Il est gardé pendant que le formulaire de la nouvelle zone est ouvert.
    var dessin by rememberSaveable { mutableStateOf<Dessin?>(null) }
    var nommerZone by rememberSaveable { mutableStateOf(false) }
    var centrerPoint by rememberSaveable { mutableStateOf(false) }
    // Le formulaire s'ouvre par-dessus l'écran actuel : au plus un des deux n'est pas nul.
    var nouveauPoint by rememberSaveable { mutableStateOf<LatLng?>(null) }
    var pointAModifier by rememberSaveable { mutableStateOf<Long?>(null) }
    // Point dont la nouvelle place se choisit sur la carte. Son formulaire, s'il était ouvert, est caché
    // en attendant et garde ce qui a été tapé. [ecranAvantDeplacement] : écran où revenir ensuite.
    var pointADeplacer by rememberSaveable { mutableStateOf<Long?>(null) }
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

    when (ecran) {
        null -> FondCarte()
        Ecran.CARTE -> etatCarte.SaveableStateProvider(Ecran.CARTE.name) {
            EcranCarte(
                pointChoisi = pointChoisi,
                choisirPoint = choisirPoint,
                zoneChoisie = zoneChoisie,
                choisirZone = choisirZone,
                modifierZone = { zoneAModifier = it },
                dessin = dessin,
                dessiner = { dessin = it },
                nommerZone = { nommerZone = true },
                terminerDessin = { dessin = null },
                deplacement = pointADeplacer,
                deplacerPoint = {
                    pointADeplacer = it
                    ecranAvantDeplacement = Ecran.CARTE
                },
                terminerDeplacement = {
                    pointADeplacer = null
                    centrerPoint = false
                    ecran = ecranAvantDeplacement ?: Ecran.CARTE
                },
                centrerPoint = centrerPoint,
                apresCentragePoint = { centrerPoint = false },
                ajouterPoint = { nouveauPoint = it },
                modifierPoint = { pointAModifier = it },
                ouvrirPoints = { ecran = Ecran.POINTS },
                ouvrirParametres = { ecran = Ecran.PARAMETRES },
                ouvrirAPropos = { ecran = Ecran.A_PROPOS },
                ouvrirInstallation = { ouvrirInstallation(Ecran.CARTE) },
                ouvrirFacultatives = { ouvrirInstallation(Ecran.CARTE, facultatives = true) },
            )
        }
        Ecran.INSTALLATION -> EcranInstallation(installation, versFacultatives, retour, ouvrirCarte = { ecran = Ecran.CARTE })
        Ecran.POINTS -> EcranPoints(
            retour,
            voir = {
                choisirPoint(it)
                centrerPoint = true
                ecran = Ecran.CARTE
            },
            modifier = { pointAModifier = it },
            voirZone = {
                choisirZone(it)
                centrerPoint = true
                ecran = Ecran.CARTE
            },
            modifierZone = { zoneAModifier = it },
            dessinerZone = {
                choisirPoint(null)
                dessin = Dessin()
                ecran = Ecran.CARTE
            },
            importer = { fichierAImporter = it },
        )
        Ecran.PARAMETRES -> EcranParametres(
            installation,
            retour,
            ouvrirInstallation = { ouvrirInstallation(Ecran.PARAMETRES) },
            ouvrirAPropos = { ecran = Ecran.A_PROPOS },
        )
        Ecran.A_PROPOS -> EcranAPropos(retour)
    }
    val endroit = nouveauPoint
    val aModifier = pointAModifier
    if (endroit != null) {
        NouveauPoint(
            latitude = endroit.latitude,
            longitude = endroit.longitude,
            fermer = { nouveauPoint = null },
            // La fiche du point confirme qu'il est enregistré.
            apresAjout = { choisirPoint(it) },
        )
    } else if (nommerZone) {
        dessin?.forme?.let { forme ->
            NouvelleZone(
                forme,
                fermer = { nommerZone = false },
                apresAjout = {
                    dessin = null
                    choisirZone(it)
                },
            )
        }
    } else if (zoneAModifier != null) {
        zoneAModifier?.let { ModifierZone(it, fermer = { zoneAModifier = null }) }
    } else if (aModifier != null && pointADeplacer == null) {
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
                    pointADeplacer = aModifier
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
    val occupe = endroit != null || aModifier != null || pointADeplacer != null || fichierAImporter != null ||
        dessin != null || zoneAModifier != null
    if (!occupe && (ecran == Ecran.CARTE || ecran == Ecran.PARAMETRES)) {
        val cartes = offre
        val version = nouvelleVersion
        if (cartes != null) {
            DialogueMiseAJour(installation, cartes, apresLancement = { ouvrirInstallation(Ecran.CARTE) })
        } else if (version != null) {
            DialogueNouvelleVersion(installation, version)
        }
    }
    AvisRetablissement()
}
