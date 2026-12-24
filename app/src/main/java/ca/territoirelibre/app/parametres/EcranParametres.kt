package ca.territoirelibre.app.parametres

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.ui.PageSecondaire

@Composable
fun EcranParametres(retour: () -> Unit, ouvrirAPropos: () -> Unit) {
    PageSecondaire(stringResource(R.string.parametres_titre), retour) {
        Text(
            text = stringResource(R.string.apropos_titre),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClick = ouvrirAPropos)
                .padding(16.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
        HorizontalDivider()
    }
}
