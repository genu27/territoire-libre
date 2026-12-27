package ca.territoirelibre.app.carte

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.geo.Etendue
import ca.territoirelibre.app.points.Dessin
import ca.territoirelibre.app.points.EntetePoint
import ca.territoirelibre.app.points.FicheZone
import ca.territoirelibre.app.points.Groupe
import ca.territoirelibre.app.points.PanneauDeplacement
import ca.territoirelibre.app.points.PanneauDessin
import ca.territoirelibre.app.points.PanneauPlacement
import ca.territoirelibre.app.points.PointInteret
import ca.territoirelibre.app.points.Zone
import ca.territoirelibre.app.points.ZoneTracee
import ca.territoirelibre.app.points.ZonesIci
import ca.territoirelibre.app.points.dessinDe
import ca.territoirelibre.app.points.etendue
import ca.territoirelibre.app.points.zonesTracees
import ca.territoirelibre.app.position.DistanceDepuisPosition
import ca.territoirelibre.app.position.EtatPosition
import ca.territoirelibre.app.recherche.FicheTerritoire
import ca.territoirelibre.app.recherche.PanneauRecherche
import ca.territoirelibre.app.recherche.Resultat
import ca.territoirelibre.app.recherche.TitreLieu
import ca.territoirelibre.app.recherche.montagne
import ca.territoirelibre.app.statut.BandeauImprecis
import ca.territoirelibre.app.statut.BandeauPosition
import ca.territoirelibre.app.statut.BandeauRecherche
import ca.territoirelibre.app.statut.FicheEndroit
import ca.territoirelibre.app.statut.section
import ca.territoirelibre.app.territoire.Lieu
import ca.territoirelibre.app.ui.BoutonPrincipal
import ca.territoirelibre.app.ui.BoutonSecondaire
import ca.territoirelibre.app.ui.CadreCarte
import ca.territoirelibre.app.ui.Titre

/** Points et zones de l'utilisateur. [zonesTracees] : celles que la carte montre. */
class ObjetsUtilisateur(
    val groupes: List<Groupe>,
    val points: List<PointInteret>,
    val zones: List<Zone>,
    val zonesTracees: List<ZoneTracee>,
) {
    fun groupe(id: Long?) = groupes.find { it.id == id }
    fun point(id: Long?) = points.find { it.id == id }
}

/**
 * Un seul panneau à la fois, selon ce que fait l'utilisateur, puis selon la fiche ouverte. Sans l'une ni l'autre, le
 * bandeau de la position : jamais deux statuts ensemble, pour ne pas confondre l'endroit touché et la position.
 * [endroit] : repère affiché, et [lieuTouche] ce qu'on en sait. [lieuIci] : lieu de la position.
 */
@Composable
fun PanneauHaut(
    etat: EtatCarte,
    changer: ((EtatCarte) -> EtatCarte) -> Unit,
    actions: ActionsCarte,
    travail: TravailCarte,
    ajouterPoint: (Endroit) -> Unit,
    position: PositionCarte,
    objets: ObjetsUtilisateur,
    lieuIci: Lieu?,
    endroit: Endroit?,
    lieuTouche: Lieu?,
    centre: Endroit?,
    aucuneRegion: Boolean,
    hauteur: Dp,
    /** Lu seulement par [PanneauDessin] : il change à chaque mouvement du doigt. */
    glisse: () -> Dessin?,
    deplie: Boolean,
    basculer: () -> Unit,
    /** Nul si l'endroit où se trouve l'utilisateur n'a pas de contour. */
    voirEtendueIci: (() -> Unit)?,
    voirEtendue: (Etendue) -> Unit,
    allerA: (Resultat) -> Unit,
    exporter: () -> Unit,
) {
    val fermer = { changer { EtatCarte() } }
    when (val mode = etat.mode) {
        Mode.Recherche -> PanneauRecherche(
            groupes = objets.groupes,
            points = objets.points,
            zones = objets.zones,
            position = position.connue?.position?.endroit,
            centre = centre,
            choisir = allerA,
            ouvrirHistorique = actions.ouvrirHistorique,
            fermer = { changer(EtatCarte::terminer) },
            modifier = Modifier.heightIn(max = hauteur),
        )
        is Mode.Deplacement -> objets.point(mode.point)?.let { point ->
            PanneauDeplacement(
                point = point,
                nouvelEndroit = mode.nouvelEndroit,
                positionImprecise = position.imprecise,
                utiliserPosition = {
                    position.demander()
                    val ici = position.connue?.position?.endroit
                    if (ici != null && position.fiable) changer { it.placerIci(ici) }
                },
                annuler = actions.terminerDeplacement,
                confirmer = travail::confirmerDeplacement,
                actif = !travail.enregistrement,
            )
        }
        is Mode.Trace -> PanneauDessin(
            dessin = mode.dessin,
            glisse = glisse,
            changer = { nouveau -> changer { it.dessiner(nouveau) } },
            abandonner = travail::quitterDessin,
            enregistrer = travail::enregistrerDessin,
            actif = !travail.enregistrement,
        )
        // Son panneau est en bas de la carte.
        is Mode.Complement -> Unit
        Mode.Placement -> PanneauPlacement(
            positionImprecise = position.imprecise,
            utiliserPosition = {
                val ici = position.connue?.position?.endroit
                if (ici != null && position.fiable) {
                    ajouterPoint(ici)
                } else {
                    position.demander()
                }
            },
            annuler = { changer(EtatCarte::terminer) },
        )
        Mode.Consultation -> when (val selection = etat.selection) {
            // Leur panneau est en bas de la carte.
            is Selection.Superposes, is Selection.Deplace -> Unit
            Selection.Aucune -> Bandeau(
                position, lieuIci, aucuneRegion, deplie, basculer, voirEtendueIci, actions.ouvrirInstallation, ajouterPoint,
            )
            is Selection.Zone -> objets.zones.find { it.id == selection.id }?.let { zone ->
                FicheZone(
                    zone = zone,
                    groupe = objets.groupe(zone.groupeId),
                    fermer = fermer,
                    voirEtendue = { voirEtendue(etendue(zone.forme)) },
                    modifierContour = dessinDe(zone)?.let { trace -> { changer { it.dessiner(trace) } } },
                    exporter = exporter,
                    modifier = { actions.modifierZone(zone.id) },
                )
            }
            is Selection.Place, is Selection.Propriete, is Selection.Montagne, is Selection.Point, is Selection.Nomme -> if (endroit != null) {
                FicheChoisie(selection, changer, actions, ajouterPoint, position, objets, endroit, lieuTouche, exporter, fermer)
            } else if (selection is Selection.Nomme) {
                val territoire = selection.lieu
                FicheTerritoire(
                    territoire = territoire,
                    voirEtendue = { territoire.etendue?.let(voirEtendue) },
                    fermer = fermer,
                    mesure = { position.connue?.let { DistanceDepuisPosition(it, territoire.latitude, territoire.longitude) } },
                )
            }
        }
    }
}

/** Endroit touché, propriété municipale, montagne, point de l'utilisateur ou lieu trouvé par son nom. */
@Composable
private fun FicheChoisie(
    selection: Selection,
    changer: ((EtatCarte) -> EtatCarte) -> Unit,
    actions: ActionsCarte,
    ajouterPoint: (Endroit) -> Unit,
    position: PositionCarte,
    objets: ObjetsUtilisateur,
    endroit: Endroit,
    lieu: Lieu?,
    exporter: () -> Unit,
    fermer: () -> Unit,
) {
    val point = (selection as? Selection.Point)?.let { objets.point(it.id) }
    val nomme = (selection as? Selection.Nomme)?.lieu
    val place = selection as? Selection.Place
    val propriete = (selection as? Selection.Propriete)?.propriete
    val sommet = (selection as? Selection.Montagne)?.sommet
    FicheEndroit(
        lieu = lieu,
        latitude = endroit.latitude,
        longitude = endroit.longitude,
        terrainApart = point != null || nomme != null,
        nomCherche = nomme?.nom,
        propriete = propriete,
        sommet = sommet,
        montagne = sommet != null || nomme?.montagne == true,
        sections = listOfNotNull(propriete?.section(), sommet?.section()) +
            place?.objets.orEmpty().map { it.section(stringResource(R.string.champ_type), isSystemInDarkTheme()) },
        ouvrirInstallation = actions.ouvrirInstallation,
        fermer = fermer,
        entete = {
            if (nomme != null) {
                TitreLieu(nomme)
            } else if (point != null) {
                EntetePoint(point, objets.groupe(point.groupeId))
            } else if (sommet == null) {
                val cherche = place?.cherche == true
                Titre(stringResource(if (cherche) R.string.statut_endroit_cherche else R.string.statut_endroit_touche))
            }
        },
        mesure = {
            if (!point?.note.isNullOrEmpty()) Text(point.note, style = MaterialTheme.typography.bodyMedium)
            position.connue?.let { DistanceDepuisPosition(it, endroit.latitude, endroit.longitude) }
            ZonesIci(objets.zonesTracees, endroit.latitude, endroit.longitude) { id ->
                changer { it.choisir(Selection.Zone(id)) }
            }
        },
        boutons = {
            if (point == null) {
                BoutonPrincipal(R.drawable.ic_ajouter, R.string.point_ajouter) { ajouterPoint(endroit) }
            } else {
                BoutonSecondaire(null, R.string.point_deplacer) { actions.deplacerPoint(point.id) }
                BoutonSecondaire(null, R.string.exporter, exporter)
                BoutonPrincipal(null, R.string.modifier) { actions.modifierPoint(point.id) }
            }
        },
    )
}

@Composable
private fun Bandeau(
    position: PositionCarte,
    lieu: Lieu?,
    aucuneRegion: Boolean,
    deplie: Boolean,
    basculer: () -> Unit,
    voirEtendue: (() -> Unit)?,
    ouvrirInstallation: () -> Unit,
    ajouterPoint: (Endroit) -> Unit,
) {
    val connue = position.connue
    if (aucuneRegion) {
        InvitationTelechargement(ouvrirInstallation)
    } else if (position.etat == EtatPosition.Recherche && !position.demandee) {
        BandeauRecherche()
    } else if (position.imprecise) {
        BandeauImprecis()
    } else if (connue != null && lieu != null) {
        BandeauPosition(
            lieu = lieu,
            latitude = connue.position.latitude,
            longitude = connue.position.longitude,
            precision = connue.position.precision,
            minutes = connue.minutes,
            deplie = deplie,
            basculer = basculer,
            voirEtendue = voirEtendue,
            ouvrirInstallation = ouvrirInstallation,
            ajouterPoint = { ajouterPoint(connue.position.endroit) },
        )
    }
}

/** Explique pourquoi les couches s'arrêtent, au lieu de laisser croire que l'endroit n'a aucune donnée. */
@Composable
fun AvisRegionManquante(region: Int, choisir: () -> Unit) {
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
