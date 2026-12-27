package ca.territoirelibre.app.points

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.ui.CadreCarte
import ca.territoirelibre.app.ui.Detail

/** Des repères se couvrent sur la carte : l'utilisateur dit lequel il voulait toucher. */
@Composable
fun PanneauSuperposes(points: List<PointInteret>, groupes: List<Groupe>, hauteur: Dp, choisir: (Long) -> Unit, fermer: () -> Unit) {
    CadreCarte {
        val titre = stringResource(R.string.points_superposes)
        Column(Modifier.heightIn(max = hauteur).semantics { paneTitle = titre }.padding(top = 8.dp)) {
            LazyColumn(Modifier.weight(1f, fill = false)) {
                items(points, key = { it.id }) { point ->
                    val groupe = groupes.find { it.id == point.groupeId }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { choisir(point.id) }
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ImageIcone(IconePoint.deNom(point.icone), groupe.argb, null)
                        Column(Modifier.weight(1f)) {
                            Text(point.nom)
                            if (groupe != null) Detail(groupe.nom)
                        }
                    }
                }
            }
            TextButton(onClick = fermer, Modifier.align(Alignment.End).padding(horizontal = 4.dp)) {
                Text(stringResource(R.string.fermer))
            }
        }
    }
}
