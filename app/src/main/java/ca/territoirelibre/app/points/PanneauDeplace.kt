package ca.territoirelibre.app.points

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.ui.CadreCarte
import ca.territoirelibre.app.ui.annonce

/** Un point vient d'être déplacé avec le doigt : [annuler] le remet à sa place. */
@Composable
fun PanneauDeplace(nom: String, annuler: () -> Unit, fermer: () -> Unit) {
    CadreCarte {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.point_deplace, nom),
                Modifier.weight(1f).annonce(),
                style = MaterialTheme.typography.titleMedium,
            )
            TextButton(onClick = annuler) { Text(stringResource(R.string.annuler)) }
            TextButton(onClick = fermer) { Text(stringResource(R.string.fermer)) }
        }
    }
}
