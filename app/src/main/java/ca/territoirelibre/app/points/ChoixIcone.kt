package ca.territoirelibre.app.points

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.ui.PageGrille
import ca.territoirelibre.app.ui.nomEtLatin

/** Ligne du formulaire : l'icône choisie, à toucher pour en changer. */
@Composable
internal fun LigneIcone(icone: IconePoint?, argb: Int, ouvrir: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.icone_choisir), role = Role.Button, onClick = ouvrir)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ImageIcone(icone, argb, null)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.icone_titre), style = MaterialTheme.typography.titleMedium)
            Text(
                nomEtLatin(stringResource(icone?.libelle ?: R.string.icone_aucune), icone?.latin),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(painterResource(R.drawable.ic_modifier), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Toutes les icônes par catégorie, avec une recherche toujours visible. [argb] : couleur du groupe du point. */
@Composable
internal fun ChoixIcone(choisie: IconePoint?, argb: Int, fermer: () -> Unit, choisir: (IconePoint?) -> Unit) {
    BackHandler(onBack = fermer)
    val recherche = rememberRechercheIcone()
    PageGrille(
        titre = stringResource(R.string.icone_choisir),
        retour = fermer,
        etat = recherche.grille,
        largeur = largeurCase(),
        haut = {
            Recherche(recherche.texte, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) { recherche.texte = it }
        },
    ) { icones(recherche, argb, choisie, choisir) }
}

/** Même choix, dans le panneau d'un nouveau point : le clavier s'ouvre aussitôt. */
@Composable
internal fun GrilleIcones(choisie: IconePoint?, argb: Int, retour: () -> Unit, choisir: (IconePoint?) -> Unit) {
    val recherche = rememberRechercheIcone()
    val champ = remember { FocusRequester() }
    LaunchedEffect(Unit) { champ.requestFocus() }
    Column {
        Row(Modifier.padding(top = 8.dp, end = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = retour) { Icon(painterResource(R.drawable.ic_retour), stringResource(R.string.retour)) }
            Recherche(recherche.texte, Modifier.weight(1f).focusRequester(champ)) { recherche.texte = it }
        }
        HorizontalDivider()
        LazyVerticalGrid(GridCells.Adaptive(largeurCase()), Modifier.weight(1f), recherche.grille) {
            icones(recherche, argb, choisie, choisir)
        }
    }
}

/** Les cases suivent la taille du texte, pour ne pas couper les mots. */
@Composable
private fun largeurCase() = 100.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.7f)

@Stable
private class RechercheIcone(texte: MutableState<String>, val grille: LazyGridState, trouvees: State<List<IconePoint>>) {
    var texte by texte
    val trouvees by trouvees
}

@Composable
private fun rememberRechercheIcone(): RechercheIcone {
    val textes = LocalResources.current
    val cherchables = remember(textes) {
        IconePoint.entries.map {
            IconeCherchable(it, textes.getString(it.libelle), textes.getString(it.mots), textes.getString(it.famille.libelle))
        }
    }
    val texte = rememberSaveable { mutableStateOf("") }
    val trouvees = remember(cherchables) { derivedStateOf { filtrerIcones(texte.value, cherchables) } }
    val grille = rememberLazyGridState()
    var precedent by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(texte.value) {
        // Une nouvelle recherche montre ses meilleurs résultats, mais une rotation garde la place.
        if (texte.value != precedent) grille.scrollToItem(0)
        precedent = texte.value
    }
    return remember(trouvees, grille) { RechercheIcone(texte, grille, trouvees) }
}

private fun LazyGridScope.icones(recherche: RechercheIcone, argb: Int, choisie: IconePoint?, choisir: (IconePoint?) -> Unit) {
    if (recherche.texte.isBlank()) {
        item { CaseIcone(null, argb, choisie == null) { choisir(null) } }
        for ((famille, icones) in recherche.trouvees.groupBy { it.famille }) {
            titre(famille.libelle)
            cases(icones, argb, choisie, choisir)
        }
    } else if (recherche.trouvees.isEmpty()) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                stringResource(R.string.icone_introuvable),
                Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        cases(recherche.trouvees, argb, choisie, choisir)
    }
}

@Composable
private fun Recherche(texte: String, modifier: Modifier, changer: (String) -> Unit) {
    val clavier = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        value = texte,
        onValueChange = changer,
        modifier = modifier,
        placeholder = { Text(stringResource(R.string.icone_recherche)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_recherche), null) },
        trailingIcon = if (texte.isEmpty()) {
            null
        } else {
            {
                IconButton(onClick = { changer("") }) {
                    Icon(painterResource(R.drawable.ic_fermer), stringResource(R.string.icone_effacer))
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { clavier?.hide() }),
    )
}

private fun LazyGridScope.titre(@StringRes libelle: Int) = item(key = libelle, span = { GridItemSpan(maxLineSpan) }) {
    Text(
        stringResource(libelle),
        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
    )
}

private fun LazyGridScope.cases(
    icones: List<IconePoint>,
    argb: Int,
    choisie: IconePoint?,
    choisir: (IconePoint) -> Unit,
) = items(icones, key = { it.name }) { icone -> CaseIcone(icone, argb, icone == choisie) { choisir(icone) } }

@Composable
internal fun CaseIcone(
    icone: IconePoint?,
    argb: Int,
    choisie: Boolean,
    modifier: Modifier = Modifier,
    choisir: () -> Unit,
) {
    val coin = RoundedCornerShape(12.dp)
    Column(
        modifier
            .padding(4.dp)
            // Un cadre, et non la couleur seule, montre le choix.
            .then(if (choisie) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, coin) else Modifier)
            .selectable(choisie, role = Role.RadioButton, onClick = choisir)
            .fillMaxWidth()
            .heightIn(min = 88.dp)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ImageIcone(icone, argb, null)
        Text(
            nomEtLatin(stringResource(icone?.libelle ?: R.string.icone_aucune), icone?.latin),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** Première case de la rangée d'un nouveau point : ouvre toutes les icônes. */
@Composable
internal fun CaseRecherche(modifier: Modifier, ouvrir: () -> Unit) {
    Column(
        modifier
            .padding(4.dp)
            .clickable(role = Role.Button, onClick = ouvrir)
            .fillMaxWidth()
            .heightIn(min = 88.dp)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            painterResource(R.drawable.ic_recherche),
            null,
            Modifier.size(COTE_ICONE_DP.dp).padding(4.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(stringResource(R.string.ajout_chercher), style = MaterialTheme.typography.bodySmall)
    }
}
