package ca.territoirelibre.app.points

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.statut.BoutonPrincipal
import ca.territoirelibre.app.statut.BoutonSecondaire
import ca.territoirelibre.app.statut.Boutons
import ca.territoirelibre.app.ui.CadreCarte

/** [modifierContour] est nul si le contour est trop complexe pour être modifié au doigt. */
@Composable
fun FicheZone(
    zone: Zone,
    groupe: Groupe?,
    fermer: () -> Unit,
    voirEtendue: () -> Unit,
    modifierContour: (() -> Unit)?,
    exporter: () -> Unit,
    modifier: () -> Unit,
) {
    CadreCarte {
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Pastille(zone.argb(groupe))
                Column(Modifier.weight(1f).padding(vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                    Text(zone.nom, style = MaterialTheme.typography.titleMedium)
                    if (groupe != null) Text(groupe.nom, style = MaterialTheme.typography.bodyMedium)
                }
                IconButton(onClick = voirEtendue) {
                    Icon(painterResource(R.drawable.ic_etendue), stringResource(R.string.statut_etendue))
                }
                IconButton(onClick = fermer) {
                    Icon(painterResource(R.drawable.ic_fermer), stringResource(R.string.fermer))
                }
            }
            Mesures(zone.forme)
            if (zone.note.isNotEmpty()) Text(zone.note, style = MaterialTheme.typography.bodyMedium)
            if (modifierContour == null) {
                Text(
                    stringResource(R.string.zone_contour_complexe),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Boutons {
                if (modifierContour != null) BoutonSecondaire(null, R.string.zone_contour, modifierContour)
                BoutonSecondaire(null, R.string.exporter, exporter)
                BoutonPrincipal(null, R.string.modifier, modifier)
            }
        }
    }
}

/** Zones visibles qui contiennent l'endroit touché, chacune menant à sa fiche. */
@Composable
fun ZonesIci(zones: List<ZoneTracee>, latitude: Double, longitude: Double, choisir: (Long) -> Unit) {
    val ici = remember(zones, latitude, longitude) { zones.filter { contient(it.forme, latitude, longitude) } }
    for (zone in ici) {
        TextButton(onClick = { choisir(zone.id) }, contentPadding = PaddingValues(vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pastille(zone.argb)
                Text(stringResource(R.string.zone_ici, zone.nom))
            }
        }
    }
}
