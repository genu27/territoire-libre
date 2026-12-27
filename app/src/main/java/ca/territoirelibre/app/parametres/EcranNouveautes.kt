package ca.territoirelibre.app.parametres

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.BuildConfig
import ca.territoirelibre.app.R
import ca.territoirelibre.app.ui.Detail
import ca.territoirelibre.app.ui.PageListe
import ca.territoirelibre.app.ui.Puce

/** Changements des dernières versions, inclus dans l'application. */
@Composable
fun EcranNouveautes(retour: () -> Unit) {
    val contexte = LocalContext.current
    val versions by produceState(emptyList<VersionPubliee>()) { value = contexte.lireNouveautes() }
    PageListe(stringResource(R.string.nouveautes_titre), retour) {
        items(versions, key = { it.numero }) { version ->
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column {
                    Text(
                        stringResource(R.string.apropos_version, version.numero),
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Detail(version.date)
                }
                for (rubrique in version.rubriques) {
                    Text(
                        rubrique.titre,
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    for (element in rubrique.elements) Puce(element)
                }
            }
        }
    }
}

/**
 * Annonce ce que la version installée apporte. Rien si elle n'a pas d'entrée au journal.
 * [fermer] : retenir que la version a été vue, dans une portée qui survit à cette annonce.
 */
@Composable
fun DialogueNouveautes(fermer: () -> Unit, voirTout: () -> Unit) {
    val contexte = LocalContext.current
    val versions by produceState<List<VersionPubliee>?>(null) { value = contexte.lireNouveautes() }
    val nouveautes = (versions ?: return).find { it.numero == BuildConfig.VERSION_NAME }?.principales().orEmpty()
    if (nouveautes.isEmpty()) {
        LaunchedEffect(Unit) { fermer() }
        return
    }
    AlertDialog(
        onDismissRequest = fermer,
        title = { Text(stringResource(R.string.nouveautes_version, BuildConfig.VERSION_NAME)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (nouveaute in nouveautes) Puce(nouveaute)
            }
        },
        confirmButton = { TextButton(onClick = fermer) { Text(stringResource(R.string.fermer)) } },
        dismissButton = {
            TextButton(
                onClick = {
                    fermer()
                    voirTout()
                },
            ) { Text(stringResource(R.string.nouveautes_tout)) }
        },
    )
}
