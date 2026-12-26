package ca.territoirelibre.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Un choix parmi plusieurs, à placer dans un `selectableGroup`. */
@Composable
fun Choix(@StringRes libelle: Int, choisi: Boolean, permis: Boolean = true, choisir: () -> Unit) =
    Choix(stringResource(libelle), choisi, permis, choisir = choisir)

/** [marge] : de chaque côté, nulle dans une boîte de dialogue. [icone] vient avant le texte. */
@Composable
fun Choix(
    texte: String,
    choisi: Boolean,
    permis: Boolean = true,
    marge: Dp = 16.dp,
    icone: @Composable () -> Unit = {},
    choisir: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(choisi, enabled = permis, role = Role.RadioButton, onClick = choisir)
            .heightIn(min = 48.dp)
            .padding(horizontal = marge, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RadioButton(selected = choisi, onClick = null, enabled = permis)
        icone()
        Text(
            texte,
            Modifier.weight(1f),
            color = with(MaterialTheme.colorScheme) { if (permis) onSurface else onSurfaceVariant },
        )
    }
}

/** Interrupteur sur toute la largeur. */
@Composable
fun Bascule(
    @StringRes titre: Int,
    @StringRes detail: Int,
    active: Boolean,
    permis: Boolean = true,
    changer: (Boolean) -> Unit,
) = Bascule(stringResource(titre), stringResource(detail), active, permis, changer)

/** Pour les textes qui viennent du catalogue des couches. */
@Composable
fun Bascule(titre: String, detail: String, active: Boolean, permis: Boolean = true, changer: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(active, enabled = permis, role = Role.Switch, onValueChange = changer)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(titre, style = MaterialTheme.typography.titleMedium)
            Detail(detail)
        }
        Switch(checked = active, onCheckedChange = null, enabled = permis)
    }
}
