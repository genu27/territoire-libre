package ca.territoirelibre.app.position

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R

/** Dit pourquoi la position manque ou n'est pas fiable, et comment y remédier. Rien si elle est bonne. */
@Composable
fun AvisPosition(
    etat: EtatPosition,
    /** Vrai si Android n'affichera plus sa demande : il ne reste que les paramètres de l'application. */
    refusDefinitif: Boolean,
    autoriser: () -> Unit,
    ouvrirParametresApplication: () -> Unit,
    ouvrirParametresPosition: () -> Unit,
    fermer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val autorisation = if (refusDefinitif) {
        R.string.position_ouvrir_parametres to ouvrirParametresApplication
    } else {
        R.string.position_autoriser to autoriser
    }
    val (texte, action) = when (etat) {
        EtatPosition.NonAutorisee -> stringResource(R.string.position_non_autorisee) to autorisation
        EtatPosition.SansGps -> stringResource(R.string.position_sans_gps) to null
        EtatPosition.Desactivee -> stringResource(R.string.position_desactivee) to
            (R.string.position_activer to ouvrirParametresPosition)
        EtatPosition.Recherche -> stringResource(R.string.position_recherche) to null
        is EtatPosition.Connue -> when {
            !etat.exacte -> stringResource(R.string.position_approximative) to autorisation
            etat.minutes != null -> stringResource(R.string.position_perimee, etat.minutes) to null
            else -> return
        }
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp)) {
            Text(
                texte,
                Modifier.padding(end = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyLarge,
            )
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = fermer) { Text(stringResource(R.string.fermer)) }
                action?.let { (libelle, agir) -> TextButton(onClick = agir) { Text(stringResource(libelle)) } }
            }
        }
    }
}
