package ca.territoirelibre.app.recherche

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.parametres.LocalReglages
import ca.territoirelibre.app.ui.CadreCarte

/** Champ de recherche, à la place du bandeau. Les résultats s'affichent pendant la saisie. */
@Composable
fun PanneauRecherche(choisir: (Resultat) -> Unit, fermer: () -> Unit, modifier: Modifier = Modifier) {
    var texte by rememberSaveable { mutableStateOf("") }
    // Pendant la saisie, des coordonnées incomplètes ne sont pas une erreur.
    var refuse by rememberSaveable { mutableStateOf(false) }
    val format = LocalReglages.current.coordonnees
    val resultats = remember(texte, format) { rechercher(texte, format) }
    val champ = remember { FocusRequester() }
    LaunchedEffect(Unit) { champ.requestFocus() }
    CadreCarte(modifier) {
        Column {
            TextField(
                value = texte,
                onValueChange = {
                    // Un texte collé peut contenir un saut de ligne.
                    texte = it.replace('\n', ' ')
                    refuse = false
                },
                modifier = Modifier.fillMaxWidth().focusRequester(champ),
                placeholder = { Text(stringResource(R.string.recherche_champ)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_recherche), contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = fermer) {
                        Icon(painterResource(R.drawable.ic_fermer), stringResource(R.string.recherche_fermer))
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = { resultats.firstOrNull()?.let(choisir) ?: run { refuse = true } },
                ),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            for (resultat in resultats) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClickLabel = stringResource(R.string.recherche_aller)) { choisir(resultat) }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_points),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(resultat.titre, style = MaterialTheme.typography.bodyLarge)
                }
            }
            if (resultats.isEmpty()) {
                Column(
                    Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (refuse) {
                        Text(
                            stringResource(R.string.recherche_refus),
                            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Text(
                        stringResource(R.string.recherche_exemples),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}
