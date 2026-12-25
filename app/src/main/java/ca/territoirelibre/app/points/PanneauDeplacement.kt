package ca.territoirelibre.app.points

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
import ca.territoirelibre.app.parametres.LocalReglages
import org.maplibre.android.geometry.LatLng

/**
 * Remplace la fiche d'un point pendant que l'utilisateur choisit sa nouvelle place.
 * [nouvelEndroit] est nul tant qu'il n'a rien choisi. Rien n'est enregistré avant [confirmer].
 */
@Composable
fun PanneauDeplacement(
    point: PointInteret,
    nouvelEndroit: LatLng?,
    positionImprecise: Boolean,
    utiliserPosition: () -> Unit,
    annuler: () -> Unit,
    confirmer: () -> Unit,
    /** Faux pendant l'enregistrement. */
    actif: Boolean,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column {
            Column(
                Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    stringResource(R.string.deplacement_titre, point.nom),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    if (nouvelEndroit == null) {
                        stringResource(R.string.deplacement_aide)
                    } else {
                        stringResource(
                            R.string.deplacement_nouvelle_position,
                            coordonnees(nouvelEndroit.latitude, nouvelEndroit.longitude, LocalReglages.current.coordonnees),
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (positionImprecise) {
                    Text(
                        stringResource(R.string.deplacement_imprecis),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            FlowRow(Modifier.fillMaxWidth().padding(end = 8.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = annuler, enabled = actif) { Text(stringResource(R.string.annuler)) }
                TextButton(onClick = utiliserPosition, enabled = actif && !positionImprecise) {
                    Text(stringResource(R.string.deplacement_ma_position))
                }
                if (nouvelEndroit != null) {
                    TextButton(onClick = confirmer, enabled = actif) {
                        Text(stringResource(R.string.deplacement_confirmer))
                    }
                }
            }
        }
    }
}
