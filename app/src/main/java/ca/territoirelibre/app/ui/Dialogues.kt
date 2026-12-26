package ca.territoirelibre.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import ca.territoirelibre.app.R

/** Une seule action, à confirmer. [grave] : elle fait perdre quelque chose. */
@Composable
fun DialogueConfirmation(
    titre: String,
    texte: String,
    @StringRes action: Int,
    @StringRes annuler: Int = R.string.annuler,
    grave: Boolean = true,
    fermer: () -> Unit,
    confirmer: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = fermer,
        title = { Text(titre) },
        text = { Text(texte, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = {
            TextButton(onClick = confirmer) {
                Text(stringResource(action), color = if (grave) MaterialTheme.colorScheme.error else Color.Unspecified)
            }
        },
        dismissButton = { TextButton(onClick = fermer) { Text(stringResource(annuler)) } },
    )
}

/** Un message, sans rien à décider. */
@Composable
fun DialogueMessage(@StringRes titre: Int, @StringRes texte: Int, fermer: () -> Unit) {
    AlertDialog(
        onDismissRequest = fermer,
        title = { Text(stringResource(titre)) },
        text = { Text(stringResource(texte), Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = fermer) { Text(stringResource(R.string.fermer)) } },
    )
}
