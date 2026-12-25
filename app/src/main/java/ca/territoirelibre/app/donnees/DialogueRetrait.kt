package ca.territoirelibre.app.donnees

import androidx.annotation.StringRes
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import ca.territoirelibre.app.R

/** Retrait d'une région, ou seulement de son imagerie. Sert aussi à une couche facultative, avec une autre [action]. */
@Composable
fun DialogueRetrait(
    nom: String,
    imagerieSeparee: Boolean,
    @StringRes action: Int = R.string.retrait_region,
    fermer: () -> Unit,
    /** Reçoit vrai pour ne retirer que l'imagerie. */
    retirer: (Boolean) -> Unit,
) {
    AlertDialog(
        onDismissRequest = fermer,
        title = { Text(stringResource(R.string.retrait_titre, nom)) },
        text = { Text(stringResource(R.string.retrait_texte), Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = {
            if (imagerieSeparee) {
                TextButton(onClick = { retirer(true) }) { Text(stringResource(R.string.retrait_imagerie)) }
            }
            TextButton(onClick = { retirer(false) }) {
                Text(stringResource(action), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = fermer) { Text(stringResource(R.string.annuler)) } },
    )
}

@Composable
fun DialogueRetraitEchoue(fermer: () -> Unit) {
    AlertDialog(
        onDismissRequest = fermer,
        title = { Text(stringResource(R.string.retrait_echec_titre)) },
        text = { Text(stringResource(R.string.retrait_echec_texte)) },
        confirmButton = { TextButton(onClick = fermer) { Text(stringResource(R.string.fermer)) } },
    )
}
