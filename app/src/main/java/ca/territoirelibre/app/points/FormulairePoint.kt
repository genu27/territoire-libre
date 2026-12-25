package ca.territoirelibre.app.points

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.territoirelibre.app.R
import ca.territoirelibre.app.parametres.LocalReglages
import ca.territoirelibre.app.ui.PageSecondaire
import kotlinx.coroutines.launch

/** [apresAjout] reçoit le numéro du point enregistré. */
@Composable
fun NouveauPoint(latitude: Double, longitude: Double, fermer: () -> Unit, apresAjout: (Long) -> Unit) {
    val creeLe = rememberSaveable { System.currentTimeMillis() }
    Formulaire(
        PointInteret(nom = "", latitude = latitude, longitude = longitude, creeLe = creeLe),
        fermer,
        apresAjout,
    )
}

/** [deplacer] ouvre la carte pour choisir une autre place. */
@Composable
fun ModifierPoint(id: Long, fermer: () -> Unit, deplacer: () -> Unit) {
    val contexte = LocalContext.current
    var point by remember { mutableStateOf<PointInteret?>(null) }
    LaunchedEffect(id) {
        val lu = BasePoints.acces(contexte).point(id)
        if (lu == null) fermer() else point = lu
    }
    point?.let { Formulaire(it, fermer, apresAjout = {}, deplacer) }
}

/** Un point dont le numéro est 0 n'est pas encore enregistré. */
@Composable
private fun Formulaire(
    point: PointInteret,
    fermer: () -> Unit,
    apresAjout: (Long) -> Unit,
    deplacer: () -> Unit = {},
) {
    val contexte = LocalContext.current
    val ressources = LocalResources.current
    val acces = remember { BasePoints.acces(contexte) }
    val groupes by remember { acces.groupes() }.collectAsStateWithLifecycle(emptyList())
    val portee = rememberCoroutineScope()
    val nouveau = point.id == 0L
    var nom by rememberSaveable { mutableStateOf(point.nom) }
    var note by rememberSaveable { mutableStateOf(point.note) }
    var groupeId by rememberSaveable { mutableStateOf(point.groupeId) }
    var creerGroupe by rememberSaveable { mutableStateOf(false) }
    var confirmer by rememberSaveable { mutableStateOf(false) }
    var erreur by rememberSaveable { mutableStateOf(false) }
    // Empêche deux touchers rapides de créer deux points.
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
        titre = stringResource(if (nouveau) R.string.point_nouveau else R.string.point_modifier),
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
                                val aEnregistrer = point.copy(
                                    nom = nom.trim().ifEmpty {
                                        ressources.getString(R.string.point_nom_defaut, dateEtHeure(point.creeLe))
                                    },
                                    note = note.trim(),
                                    groupeId = groupeId,
                                )
                                if (nouveau) apresAjout(acces.ajouter(aEnregistrer)) else acces.modifier(aEnregistrer)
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
            Column {
                val format = LocalReglages.current.coordonnees
                Detail(stringResource(R.string.point_position, coordonnees(point.latitude, point.longitude, format)))
                if (!nouveau) Detail(stringResource(R.string.point_cree_le, dateEtHeure(point.creeLe)))
            }
        }
        if (!nouveau) {
            TextButton(onClick = deplacer, Modifier.padding(horizontal = 4.dp), enabled = !enCours) {
                Text(stringResource(R.string.point_deplacer))
            }
        }
        HorizontalDivider()
        Text(
            stringResource(R.string.point_groupe),
            Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        Column(Modifier.selectableGroup()) {
            for ((groupe) in classer(groupes, emptyList())) {
                ChoixGroupe(groupe, groupe?.id == groupeId) { groupeId = groupe?.id }
            }
            ChoixGroupe(null, groupeId == null) { groupeId = null }
        }
        TextButton(onClick = { creerGroupe = true }, Modifier.padding(horizontal = 4.dp)) {
            Text(stringResource(R.string.groupe_nouveau))
        }
        if (!nouveau) {
            HorizontalDivider()
            TextButton(onClick = { confirmer = true }, Modifier.padding(4.dp)) {
                Text(stringResource(R.string.supprimer), color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (creerGroupe) {
        DialogueGroupe(null, groupes, fermer = { creerGroupe = false }, apresAjout = { groupeId = it })
    }
    if (confirmer) {
        AlertDialog(
            onDismissRequest = { confirmer = false },
            title = { Text(stringResource(R.string.point_supprimer_titre)) },
            text = { Text(stringResource(R.string.point_supprimer_texte, point.nom)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmer = false
                        executer { acces.supprimerPoint(point.id) }
                    },
                ) { Text(stringResource(R.string.supprimer), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmer = false }) { Text(stringResource(R.string.annuler)) }
            },
        )
    }
    if (erreur) DialogueErreur { erreur = false }
}

@Composable
private fun ChoixGroupe(groupe: Groupe?, choisi: Boolean, choisir: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(choisi, role = Role.RadioButton, onClick = choisir)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RadioButton(selected = choisi, onClick = null)
        Pastille(groupe.argb)
        Text(groupe?.nom ?: stringResource(R.string.points_sans_groupe), Modifier.weight(1f))
    }
}

@Composable
private fun Detail(texte: String) {
    Text(texte, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
