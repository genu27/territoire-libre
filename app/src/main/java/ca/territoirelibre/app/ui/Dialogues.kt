package ca.territoirelibre.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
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

/** Texte long à lire. Une ligne qui commence par « ## » est un titre, et par « - » une puce. */
@Composable
fun DialogueMethode(titre: String, texte: String, fermer: () -> Unit) {
    AlertDialog(
        onDismissRequest = fermer,
        title = { Text(titre) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (ligne in texte.lines().filter { it.isNotBlank() }) {
                    when {
                        ligne.startsWith("## ") -> Text(
                            ligne.drop(3),
                            Modifier.padding(top = 8.dp).semantics { heading() },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        ligne.startsWith("- ") -> Puce(ligne.drop(2))
                        else -> Text(ligne)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = fermer) { Text(stringResource(R.string.fermer)) } },
    )
}
