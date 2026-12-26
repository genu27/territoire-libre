package ca.territoirelibre.app.points

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.territoirelibre.app.R
import ca.territoirelibre.app.parametres.LocalReglages
import ca.territoirelibre.app.ui.Choix
import ca.territoirelibre.app.ui.Detail
import ca.territoirelibre.app.ui.DialogueConfirmation
import ca.territoirelibre.app.ui.PageSecondaire
import kotlinx.coroutines.launch

/** [apresAjout] reçoit le numéro du point enregistré. */
@Composable
fun NouveauPoint(latitude: Double, longitude: Double, fermer: () -> Unit, apresAjout: (Long) -> Unit) {
    val creeLe = rememberSaveable { System.currentTimeMillis() }
    val contexte = LocalContext.current
    Formulaire(
        titre = R.string.point_nouveau,
        depart = Saisie(),
        nomDefaut = stringResource(R.string.point_nom_defaut, dateEtHeure(creeLe)),
        enregistrer = {
            val point = PointInteret(
                nom = it.nom, note = it.note, latitude = latitude, longitude = longitude, creeLe = creeLe,
                groupeId = it.groupeId,
            )
            apresAjout(BasePoints.acces(contexte).ajouter(point))
        },
        fermer = fermer,
        details = { Coordonnees(latitude, longitude) },
    )
}

/** [deplacer] ouvre la carte pour choisir une autre place. */
@Composable
fun ModifierPoint(id: Long, fermer: () -> Unit, deplacer: () -> Unit) {
    val contexte = LocalContext.current
    val acces = remember { BasePoints.acces(contexte) }
    var lu by remember { mutableStateOf<PointInteret?>(null) }
    LaunchedEffect(id) {
        val trouve = acces.point(id)
        if (trouve == null) fermer() else lu = trouve
    }
    val point = lu ?: return
    Formulaire(
        titre = R.string.point_modifier,
        depart = Saisie(point.nom, point.note, point.groupeId),
        nomDefaut = stringResource(R.string.point_nom_defaut, dateEtHeure(point.creeLe)),
        enregistrer = { acces.modifier(point.copy(nom = it.nom, note = it.note, groupeId = it.groupeId)) },
        fermer = fermer,
        supprimer = Suppression(R.string.point_supprimer_titre) { acces.supprimerPoint(id) },
        details = {
            Coordonnees(point.latitude, point.longitude)
            Detail(stringResource(R.string.point_cree_le, dateEtHeure(point.creeLe)))
        },
        action = { actif ->
            TextButton(onClick = deplacer, Modifier.padding(horizontal = 4.dp), enabled = actif) {
                Text(stringResource(R.string.point_deplacer))
            }
        },
    )
}

/** [apresAjout] reçoit le numéro de la zone enregistrée. */
@Composable
fun NouvelleZone(forme: Forme, fermer: () -> Unit, apresAjout: (Long) -> Unit) {
    val creeLe = rememberSaveable { System.currentTimeMillis() }
    val contexte = LocalContext.current
    Formulaire(
        titre = R.string.zone_nouvelle,
        depart = Saisie(),
        nomDefaut = stringResource(R.string.zone_nom_defaut, dateEtHeure(creeLe)),
        enregistrer = {
            val zone = Zone(
                nom = it.nom, note = it.note, forme = forme, creeLe = creeLe, groupeId = it.groupeId,
                couleur = it.couleur,
            )
            apresAjout(BasePoints.acces(contexte).ajouter(zone))
        },
        fermer = fermer,
        couleurPropre = true,
        details = { Mesures(forme) },
    )
}

/** Le contour se modifie sur la carte, à partir de la fiche. */
@Composable
fun ModifierZone(id: Long, fermer: () -> Unit) {
    val contexte = LocalContext.current
    val acces = remember { BasePoints.acces(contexte) }
    var lue by remember { mutableStateOf<Zone?>(null) }
    LaunchedEffect(id) {
        val trouvee = acces.zone(id)
        if (trouvee == null) fermer() else lue = trouvee
    }
    val zone = lue ?: return
    Formulaire(
        titre = R.string.zone_modifier,
        depart = Saisie(zone.nom, zone.note, zone.groupeId, zone.couleur),
        nomDefaut = stringResource(R.string.zone_nom_defaut, dateEtHeure(zone.creeLe)),
        enregistrer = { acces.modifierZone(id, it.nom, it.note, it.groupeId, it.couleur) },
        fermer = fermer,
        supprimer = Suppression(R.string.zone_supprimer_titre) { acces.supprimerZone(id) },
        couleurPropre = true,
        details = {
            Mesures(zone.forme)
            Detail(stringResource(R.string.zone_creee_le, dateEtHeure(zone.creeLe)))
        },
    )
}

/** [couleur] : seulement pour une zone; nulle pour suivre celle du groupe. */
private data class Saisie(
    val nom: String = "",
    val note: String = "",
    val groupeId: Long? = null,
    val couleur: Int? = null,
)

private class Suppression(@StringRes val titre: Int, val executer: suspend () -> Unit)

/** [nomDefaut] remplace un nom laissé vide. [couleurPropre] : offre une couleur différente de celle du groupe. */
@Composable
private fun Formulaire(
    @StringRes titre: Int,
    depart: Saisie,
    nomDefaut: String,
    enregistrer: suspend (Saisie) -> Unit,
    fermer: () -> Unit,
    supprimer: Suppression? = null,
    couleurPropre: Boolean = false,
    details: @Composable () -> Unit,
    /** Bouton propre à ce formulaire. Reçoit faux pendant l'enregistrement. */
    action: @Composable (Boolean) -> Unit = {},
) {
    val contexte = LocalContext.current
    val acces = remember { BasePoints.acces(contexte) }
    val groupes by remember { acces.groupes() }.collectAsStateWithLifecycle(emptyList())
    val portee = rememberCoroutineScope()
    var nom by rememberSaveable { mutableStateOf(depart.nom) }
    var note by rememberSaveable { mutableStateOf(depart.note) }
    var groupeId by rememberSaveable { mutableStateOf(depart.groupeId) }
    var couleur by rememberSaveable { mutableStateOf(depart.couleur) }
    var creerGroupe by rememberSaveable { mutableStateOf(false) }
    var confirmer by rememberSaveable { mutableStateOf(false) }
    var erreur by rememberSaveable { mutableStateOf(false) }
    // Empêche deux touchers rapides de créer deux fois la même chose.
    var enCours by remember { mutableStateOf(false) }

    fun executer(action: suspend () -> Unit) {
        if (enCours) return
        enCours = true
        portee.launch {
            if (ecrire(action)) fermer() else erreur = true
            enCours = false
        }
    }
    BackHandler(onBack = fermer)

    PageSecondaire(
        titre = stringResource(titre),
        retour = fermer,
        bas = {
            // Le contenu défile derrière.
            Surface {
                Column(
                    Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                    ),
                ) {
                    HorizontalDivider()
                    Button(
                        onClick = {
                            executer {
                                enregistrer(Saisie(nom.trim().ifEmpty { nomDefaut }, note.trim(), groupeId, couleur))
                            }
                        },
                        enabled = !enCours,
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                    ) { Text(stringResource(R.string.enregistrer)) }
                }
            }
        },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = nom,
                onValueChange = { nom = it.take(LONGUEUR_NOM) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.point_nom)) },
                supportingText = { Text(stringResource(R.string.point_nom_aide)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(LONGUEUR_NOTE) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.point_note)) },
                minLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            Column { details() }
        }
        action(!enCours)
        HorizontalDivider()
        Text(
            stringResource(R.string.point_groupe),
            Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        Column(Modifier.selectableGroup()) {
            for ((groupe) in classer(groupes, emptyList())) {
                Choix(groupe?.nom.orEmpty(), groupe?.id == groupeId, icone = { Pastille(groupe.argb) }) {
                    groupeId = groupe?.id
                }
            }
            Choix(
                stringResource(R.string.points_sans_groupe),
                groupeId == null,
                icone = { Pastille(CouleurPoint.SANS_GROUPE) },
            ) {
                groupeId = null
            }
        }
        TextButton(onClick = { creerGroupe = true }, Modifier.padding(horizontal = 4.dp)) {
            Text(stringResource(R.string.groupe_nouveau))
        }
        if (couleurPropre) {
            HorizontalDivider()
            Text(
                stringResource(R.string.zone_couleur),
                Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            Choix(
                stringResource(R.string.zone_couleur_groupe),
                couleur == null,
                icone = { Pastille(groupes.find { it.id == groupeId }.argb) },
            ) { couleur = null }
            Column(Modifier.padding(horizontal = 8.dp)) { ChoixCouleur(couleur) { couleur = it } }
        }
        if (supprimer != null) {
            HorizontalDivider()
            TextButton(onClick = { confirmer = true }, Modifier.padding(4.dp)) {
                Text(stringResource(R.string.supprimer), color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (creerGroupe) {
        DialogueGroupe(null, groupes, fermer = { creerGroupe = false }, apresAjout = { groupeId = it })
    }
    if (confirmer && supprimer != null) {
        DialogueConfirmation(
            titre = stringResource(supprimer.titre),
            texte = stringResource(R.string.suppression_texte, depart.nom),
            action = R.string.supprimer,
            fermer = { confirmer = false },
        ) {
            confirmer = false
            executer { supprimer.executer() }
        }
    }
    if (erreur) DialogueErreur { erreur = false }
}

@Composable
private fun Coordonnees(latitude: Double, longitude: Double) {
    val format = LocalReglages.current.coordonnees
    Detail(stringResource(R.string.point_position, coordonnees(latitude, longitude, format)))
}
