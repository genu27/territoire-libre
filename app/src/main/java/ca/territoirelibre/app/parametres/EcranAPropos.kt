package ca.territoirelibre.app.parametres

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.BuildConfig
import ca.territoirelibre.app.R
import ca.territoirelibre.app.ui.Faune
import ca.territoirelibre.app.ui.Logo
import ca.territoirelibre.app.ui.PageSecondaire

@Composable
fun EcranAPropos(retour: () -> Unit) {
    PageSecondaire(stringResource(R.string.apropos_titre), retour) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Logo()
                Column {
                    Text(stringResource(R.string.nom_app), style = MaterialTheme.typography.headlineSmall)
                    Text(
                        stringResource(R.string.apropos_version, BuildConfig.VERSION_NAME),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(stringResource(R.string.apropos_independance), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.apropos_avertissement))
            Text(stringResource(R.string.apropos_confidentialite))
            Text(stringResource(R.string.apropos_sources))
            Text(stringResource(R.string.apropos_licence))
            Faune(Modifier.padding(top = 12.dp))
        }
    }
}
