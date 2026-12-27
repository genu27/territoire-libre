package ca.territoirelibre.app.points

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.territoirelibre.app.R
import ca.territoirelibre.app.ui.DialogueMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Couleur d'un groupe, avec un contour visible sur tous les fonds. */
@Composable
fun Pastille(argb: Int, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(16.dp)
            .background(Color(argb), CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
    )
}

/** Haut de la fiche d'un point. */
@Composable
fun EntetePoint(point: PointInteret, groupe: Groupe?) {
    IconePoint.deNom(point.icone)?.let { ImageIcone(it, groupe.argb, stringResource(it.libelle)) }
    Text(point.nom, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
    if (groupe != null) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pastille(groupe.argb)
            Text(groupe.nom, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/**
 * Crée un groupe si [groupe] est nul, sinon le modifie ou le supprime.
 * [contenu] : description de ce qu'il contient, ou nul s'il est vide. [apresAjout] reçoit le numéro du groupe créé.
 */
@Composable
fun DialogueGroupe(
    groupe: Groupe?,
    groupes: List<Groupe>,
    contenu: String? = null,
    fermer: () -> Unit,
    apresAjout: (Long) -> Unit = {},
) {
    val contexte = LocalContext.current
    val acces = remember { BasePoints.acces(contexte) }
    var nom by rememberSaveable { mutableStateOf(groupe?.nom.orEmpty()) }
    var couleur by rememberSaveable { mutableIntStateOf(groupe?.couleur ?: couleurProposee(groupes).code) }
    var supprimer by rememberSaveable { mutableStateOf(false) }
    val execution = rememberExecution()
    val pris = nomDejaPris(nom, groupes, groupe?.id)

    fun executer(action: suspend () -> Unit) = execution.lancer(apres = fermer, action)

    if (execution.erreur) {
        DialogueErreur { execution.erreur = false }
    } else if (supprimer && groupe != null) {
        AlertDialog(
            onDismissRequest = { supprimer = false },
            title = { Text(stringResource(R.string.groupe_supprimer_titre, groupe.nom)) },
            text = {
                Text(
                    if (contenu == null) {
                        stringResource(R.string.groupe_supprimer_vide)
                    } else {
                        stringResource(R.string.groupe_supprimer_texte, contenu)
                    },
                    Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = { executer { acces.supprimerGroupe(groupe.id) } }) {
                    Text(stringResource(if (contenu == null) R.string.supprimer else R.string.groupe_supprimer_seul))
                }
                if (contenu != null) {
                    TextButton(onClick = { executer { acces.supprimerGroupeEtContenu(groupe.id) } }) {
                        Text(
                            stringResource(R.string.groupe_supprimer_contenu),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { supprimer = false }) { Text(stringResource(R.string.annuler)) }
            },
        )
    } else {
        AlertDialog(
            onDismissRequest = fermer,
            title = { Text(stringResource(if (groupe == null) R.string.groupe_nouveau else R.string.groupe_modifier)) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ChampNomme(
                        R.string.groupe_nom, R.string.groupe_nom_exemple, nom,
                        erreur = if (pris) stringResource(R.string.groupe_nom_pris) else null,
                    ) { nom = it.take(LONGUEUR_NOM_GROUPE) }
                    Text(stringResource(R.string.groupe_couleur), style = MaterialTheme.typography.labelLarge)
                    ChoixCouleur(couleur) { couleur = it }
                    if (groupe != null) {
                        TextButton(onClick = { supprimer = true }) {
                            Text(stringResource(R.string.supprimer), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        executer {
                            if (groupe == null) {
                                apresAjout(acces.ajouter(Groupe(nom = nom.trim(), couleur = couleur)))
                            } else {
                                acces.modifier(groupe.copy(nom = nom.trim(), couleur = couleur))
                            }
                        }
                    },
                    enabled = nom.isNotBlank() && !pris && !execution.enCours,
                ) { Text(stringResource(R.string.enregistrer)) }
            },
            dismissButton = { TextButton(onClick = fermer) { Text(stringResource(R.string.annuler)) } },
        )
    }
}

/**
 * [nom] reste au-dessus du champ, car l'[exemple] en gris disparaît dès que l'utilisateur écrit. Un seul des deux ne suffit
 * pas quand plusieurs champs se suivent. [lignes] : plus d'une pour un long texte.
 */
@Composable
internal fun ChampNomme(
    @StringRes nom: Int,
    @StringRes exemple: Int,
    texte: String,
    lignes: Int = 1,
    erreur: String? = null,
    changer: (String) -> Unit,
) {
    val description = stringResource(nom)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Le champ le dit déjà à TalkBack.
        Text(description, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge)
        OutlinedTextField(
            value = texte,
            onValueChange = changer,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = description },
            placeholder = { Text(stringResource(exemple)) },
            supportingText = erreur?.let { { Text(it) } },
            isError = erreur != null,
            singleLine = lignes == 1,
            minLines = lignes,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
    }
}

@Composable
internal fun ChoixCouleur(choisie: Int?, choisir: (Int) -> Unit) {
    FlowRow(Modifier.selectableGroup()) {
        for (couleur in CouleurPoint.entries) {
            val description = stringResource(couleur.libelle)
            val active = couleur.code == choisie
            Box(
                Modifier
                    .size(48.dp)
                    .selectable(active, role = Role.RadioButton) { choisir(couleur.code) }
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center,
            ) {
                // Un anneau, et non la couleur seule, montre le choix.
                if (active) Box(Modifier.size(42.dp).border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape))
                Pastille(couleur.argb, Modifier.size(30.dp))
            }
        }
    }
}

/** Exemple : « 3 points · 1 zone ». Nul s'il n'y a ni point ni zone. */
@Composable
fun compte(points: Int, zones: Int): String? = listOfNotNull(
    if (points > 0) pluralStringResource(R.plurals.points_nombre, points, points) else null,
    if (zones > 0) pluralStringResource(R.plurals.zones_nombre, zones, zones) else null,
).joinToString(" · ").ifEmpty { null }

@Composable
fun DialogueErreur(fermer: () -> Unit) = DialogueMessage(R.string.points_erreur_titre, R.string.points_erreur_texte, fermer)

/** Prévient que les points viennent de la copie de secours, jusqu'à ce que l'utilisateur ferme l'avis. */
@Composable
fun AvisRetablissement() {
    val portee = rememberCoroutineScope()
    val contexte = LocalContext.current
    val copie = remember { BasePoints.copieSecours(contexte) }
    val nombre = copie.avis.collectAsStateWithLifecycle().value ?: return
    val illisible = nombre == CopieSecours.ILLISIBLE
    AlertDialog(
        // Un toucher à côté ne doit pas faire disparaître l'avis.
        onDismissRequest = {},
        title = { Text(stringResource(if (illisible) R.string.copie_perdue_titre else R.string.copie_retablie_titre)) },
        text = {
            Text(
                if (illisible) {
                    stringResource(R.string.copie_perdue_texte)
                } else {
                    pluralStringResource(R.plurals.copie_retablie_texte, nombre, nombre)
                },
                Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = {
            TextButton(onClick = { portee.launch(Dispatchers.IO) { copie.fermerAvis() } }) {
                Text(stringResource(R.string.fermer))
            }
        },
    )
}
