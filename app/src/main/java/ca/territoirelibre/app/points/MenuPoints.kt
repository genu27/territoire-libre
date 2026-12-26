package ca.territoirelibre.app.points

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import ca.territoirelibre.app.R
import ca.territoirelibre.app.ui.CadreCarte

/** Choix ouverts à gauche du bouton des points et des zones, sans déplacer les autres boutons. */
@Composable
fun MenuPoints(fermer: () -> Unit, ajouterPoint: () -> Unit, dessinerZone: () -> Unit, ouvrirListe: () -> Unit) {
    val ecart = with(LocalDensity.current) { 8.dp.roundToPx() }
    val place = remember(ecart) { AGauche(ecart) }
    Popup(place, onDismissRequest = fermer, properties = PopupProperties(focusable = true)) {
        CadreCarte(Modifier.width(IntrinsicSize.Max)) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Choix(R.drawable.ic_points, R.string.point_ajouter, ajouterPoint)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Choix(R.drawable.ic_zone, R.string.zone_dessiner, dessinerZone)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Choix(R.drawable.ic_liste, R.string.points_liste, ouvrirListe)
            }
        }
    }
}

@Composable
private fun Choix(@DrawableRes icone: Int, @StringRes libelle: Int, action: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = action)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(painterResource(icone), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(stringResource(libelle), style = MaterialTheme.typography.bodyLarge)
    }
}

/** À gauche du bouton, centré sur lui, sans sortir de l'écran. */
private class AGauche(private val ecart: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ) = IntOffset(
        (anchorBounds.left - ecart - popupContentSize.width).coerceAtLeast(0),
        (anchorBounds.center.y - popupContentSize.height / 2)
            .coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0)),
    )
}

/** Attend que l'utilisateur touche la place du nouveau point. */
@Composable
fun PanneauPlacement(positionImprecise: Boolean, utiliserPosition: () -> Unit, annuler: () -> Unit) {
    CadreCarte {
        Column {
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(stringResource(R.string.point_nouveau), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.point_placer_aide), style = MaterialTheme.typography.bodyMedium)
            }
            FlowRow(Modifier.fillMaxWidth().padding(end = 8.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = annuler) { Text(stringResource(R.string.annuler)) }
                TextButton(onClick = utiliserPosition, enabled = !positionImprecise) {
                    Text(stringResource(R.string.deplacement_ma_position))
                }
            }
        }
    }
}
