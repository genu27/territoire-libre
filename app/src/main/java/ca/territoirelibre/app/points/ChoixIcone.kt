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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
                stringResource(icone?.libelle ?: R.string.icone_aucune),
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
    val textes = LocalResources.current
    val cherchables = remember(textes) {
        IconePoint.entries.map {
            IconeCherchable(it, textes.getString(it.libelle), textes.getString(it.mots), textes.getString(it.famille.libelle))
        }
    }
    var texte by rememberSaveable { mutableStateOf("") }
    val trouvees = remember(texte, cherchables) { filtrerIcones(texte, cherchables) }
    val grille = rememberLazyGridState()
    var precedent by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(texte) {
        // Une nouvelle recherche montre ses meilleurs résultats, mais une rotation garde la place.
        if (texte != precedent) grille.scrollToItem(0)
        precedent = texte
    }
    PageGrille(
        titre = stringResource(R.string.icone_choisir),
        retour = fermer,
        etat = grille,
        // Les cases suivent la taille du texte, pour ne pas couper les mots.
        largeur = 100.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.7f),
        haut = { Recherche(texte) { texte = it } },
    ) {
        if (texte.isBlank()) {
            item { Case(null, argb, choisie == null) { choisir(null) } }
            for ((famille, icones) in trouvees.groupBy { it.famille }) {
                titre(famille.libelle)
                cases(icones, argb, choisie, choisir)
            }
        } else if (trouvees.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.icone_introuvable),
                    Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            cases(trouvees, argb, choisie, choisir)
        }
    }
}

@Composable
private fun Recherche(texte: String, changer: (String) -> Unit) {
    val clavier = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        value = texte,
        onValueChange = changer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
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
) = items(icones, key = { it.name }) { icone -> Case(icone, argb, icone == choisie) { choisir(icone) } }

@Composable
private fun Case(icone: IconePoint?, argb: Int, choisie: Boolean, choisir: () -> Unit) {
    val coin = RoundedCornerShape(12.dp)
    Column(
        Modifier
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
            stringResource(icone?.libelle ?: R.string.icone_aucune),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
