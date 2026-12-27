package ca.territoirelibre.app.points

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.ui.CadreCarte
import ca.territoirelibre.app.ui.Detail
import ca.territoirelibre.app.ui.annonce

/** Étapes comptées par les repères du bas. La recherche fait partie de l'icône. */
private val ETAPES = listOf(EtapeAjout.NOM, EtapeAjout.ICONE, EtapeAjout.GROUPE)

private const val LIGNES_NOTE = 4

/**
 * Une étape à la fois, en bas de la carte, qui reste visible. Le point est déjà enregistré, et chaque réponse l'est
 * aussitôt par [changer]. [annuler] supprime le point. [hauteur] : la plus grande permise.
 */
@Composable
fun PanneauAjout(
    ajout: Ajout,
    groupes: List<Groupe>,
    points: List<PointInteret>,
    hauteur: Dp,
    changer: (Ajout) -> Unit,
    fermer: () -> Unit,
    annuler: () -> Unit,
) {
    val argb = groupes.find { it.id == ajout.groupeId }.argb
    CadreCarte {
        AnimatedContent(
            targetState = ajout.etape,
            transitionSpec = {
                val sens = if (targetState > initialState) 1 else -1
                (slideInHorizontally { sens * it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -sens * it / 3 } + fadeOut())
            },
            label = "etape",
        ) { etape ->
            // Selon l'étape montrée, et non l'étape actuelle : deux touchers rapides n'en sautent aucune.
            val ici = ajout.copy(etape = etape)
            val avancer = { suite: Ajout -> suite.suivante()?.let(changer) ?: fermer() }
            val reculer = { ici.precedente()?.let(changer) ?: fermer() }
            val titre = stringResource(etape.nom)
            if (etape == EtapeAjout.CHERCHER) {
                Column(Modifier.height(hauteur).semantics { paneTitle = titre }) {
                    GrilleIcones(ajout.icone, argb, reculer) { avancer(ici.copy(icone = it)) }
                }
            } else {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = hauteur).semantics { paneTitle = titre }
                        .verticalScroll(rememberScrollState()).padding(top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (etape) {
                        EtapeAjout.NOM -> {
                            Champ(ajout.nom, R.string.point_nom, R.string.ajout_nom_exemple, LONGUEUR_NOM, { avancer(ici) }) {
                                changer(ici.copy(nom = it))
                            }
                            Etapes(
                                etape,
                                gauche = if (ajout.revu) R.string.retour else R.string.annuler,
                                aGauche = if (ajout.revu) reculer else annuler,
                                droite = R.string.ajout_suivant,
                            ) { avancer(ici) }
                        }
                        EtapeAjout.ICONE -> {
                            Icones(ajout, points, argb, { changer(ici.a(EtapeAjout.CHERCHER)) }) { avancer(ici.copy(icone = it)) }
                            Etapes(etape, R.string.retour, reculer, R.string.ajout_passer) { avancer(ici) }
                        }
                        EtapeAjout.GROUPE -> {
                            ChoixGroupe(groupes, ajout.groupeId) { avancer(ici.copy(groupeId = it)) }
                            Etapes(etape, R.string.retour, reculer, R.string.ajout_terminer) { avancer(ici) }
                        }
                        EtapeAjout.NOTE -> {
                            Champ(ajout.note, R.string.point_note, R.string.ajout_note_exemple, LONGUEUR_NOTE, null) {
                                changer(ici.copy(note = it))
                            }
                            Boutons { TextButton(onClick = { avancer(ici) }) { Text(stringResource(R.string.ajout_terminer)) } }
                        }
                        EtapeAjout.FIN, EtapeAjout.CHERCHER -> {
                            Resume(ajout, groupes.find { it.id == ajout.groupeId })
                            Boutons {
                                TextButton(onClick = { changer(ici.a(EtapeAjout.NOM)) }) { Text(stringResource(R.string.modifier)) }
                                TextButton(onClick = { changer(ici.a(EtapeAjout.NOTE)) }) {
                                    Text(stringResource(if (ajout.note.isBlank()) R.string.ajout_note_ajouter else R.string.ajout_note_modifier))
                                }
                                TextButton(onClick = fermer) { Text(stringResource(R.string.fermer)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Nom lu par TalkBack. À l'écran, le contenu de l'étape suffit : pas de titre ni de question (choix de l'utilisateur). */
private val EtapeAjout.nom
    get() = when (this) {
        EtapeAjout.NOM -> R.string.point_nom
        EtapeAjout.ICONE, EtapeAjout.CHERCHER -> R.string.icone_titre
        EtapeAjout.GROUPE -> R.string.point_groupe
        EtapeAjout.NOTE -> R.string.point_note
        EtapeAjout.FIN -> R.string.ajout_enregistre
    }

/** [exemple] : montré en gris tant que rien n'est tapé. [suite] : action de la touche du clavier, ou nulle pour un texte de plusieurs lignes. */
@Composable
private fun Champ(texte: String, nom: Int, exemple: Int, longueur: Int, suite: (() -> Unit)?, changer: (String) -> Unit) {
    val description = stringResource(nom)
    OutlinedTextField(
        value = texte,
        onValueChange = { changer(it.take(longueur)) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).semantics { contentDescription = description },
        placeholder = { Text(stringResource(exemple)) },
        singleLine = suite != null,
        maxLines = if (suite != null) 1 else LIGNES_NOTE,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = if (suite != null) ImeAction.Next else ImeAction.Default,
        ),
        keyboardActions = KeyboardActions(onNext = { suite?.invoke() }),
    )
}

@Composable
private fun Icones(ajout: Ajout, points: List<PointInteret>, argb: Int, chercher: () -> Unit, choisir: (IconePoint) -> Unit) {
    val proposees = remember(points, ajout.icone) { iconesProposees(points, ajout.icone) }
    val largeur = 84.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.7f)
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
        CaseRecherche(Modifier.width(largeur), chercher)
        Row(Modifier.selectableGroup()) {
            for (icone in proposees) {
                CaseIcone(icone, argb, icone == ajout.icone, Modifier.width(largeur)) { choisir(icone) }
            }
        }
    }
}

@Composable
private fun ChoixGroupe(groupes: List<Groupe>, choisi: Long?, choisir: (Long?) -> Unit) {
    var creer by rememberSaveable { mutableStateOf(false) }
    FlowRow(
        Modifier.padding(horizontal = 16.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CaseGroupe(stringResource(R.string.points_sans_groupe), CouleurPoint.SANS_GROUPE, choisi == null) { choisir(null) }
        for (groupe in classer(groupes, emptyList()).mapNotNull { it.groupe }) {
            CaseGroupe(groupe.nom, groupe.argb, groupe.id == choisi) { choisir(groupe.id) }
        }
        TextButton(onClick = { creer = true }) { Text(stringResource(R.string.groupe_nouveau)) }
    }
    if (creer) DialogueGroupe(null, groupes, fermer = { creer = false }, apresAjout = choisir)
}

@Composable
private fun CaseGroupe(nom: String, argb: Int, choisie: Boolean, choisir: () -> Unit) {
    val couleurs = MaterialTheme.colorScheme
    val coin = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .clip(coin)
            // Un cadre plus épais, et non la couleur seule, montre le choix.
            .border(if (choisie) 2.dp else 1.dp, if (choisie) couleurs.primary else couleurs.outlineVariant, coin)
            .selectable(choisie, role = Role.RadioButton, onClick = choisir)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Pastille(argb)
        Text(nom, Modifier.weight(1f, fill = false))
    }
}

@Composable
private fun Resume(ajout: Ajout, groupe: Groupe?) {
    val icone = ajout.icone
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).annonce(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ImageIcone(icone, groupe.argb, null)
        Column(Modifier.weight(1f)) {
            Text(
                ajout.nomComplet(
                    icone?.let { stringResource(it.libelle) },
                    stringResource(R.string.point_nom_defaut, dateEtHeure(ajout.creeLe)),
                ),
                style = MaterialTheme.typography.titleMedium,
            )
            Detail(
                if (groupe == null) {
                    stringResource(R.string.ajout_enregistre)
                } else {
                    stringResource(R.string.ajout_enregistre_groupe, groupe.nom)
                },
            )
        }
    }
}

@Composable
private fun Etapes(etape: EtapeAjout, gauche: Int, aGauche: () -> Unit, droite: Int, aDroite: () -> Unit) {
    val description = stringResource(R.string.ajout_etape, ETAPES.indexOf(etape) + 1, ETAPES.size)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        TextButton(onClick = aGauche) { Text(stringResource(gauche)) }
        Row(
            Modifier.clearAndSetSemantics { contentDescription = description },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (e in ETAPES) {
                val couleur = if (e == etape) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                Box(Modifier.size(if (e == etape) 20.dp else 8.dp, 8.dp).background(couleur, CircleShape))
            }
        }
        TextButton(onClick = aDroite) { Text(stringResource(droite)) }
    }
}

@Composable
private fun Boutons(contenu: @Composable () -> Unit) =
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.End) { contenu() }
