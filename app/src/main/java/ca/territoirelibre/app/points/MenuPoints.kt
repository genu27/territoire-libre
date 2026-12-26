package ca.territoirelibre.app.points

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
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

private const val OUVERTURE_MS = 220
private const val FERMETURE_MS = 120
private const val ECHELLE_FERMEE = 0.7f

/** Départ vif, arrivée douce, sans rebond. */
private val OUVERTURE = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/**
 * Choix ouverts à gauche du bouton des points et des zones, sans déplacer les autres boutons. Le menu grandit à partir du
 * bouton et y retourne. Un choix ne s'exécute qu'une fois le menu refermé, sinon le bouton et le menu disparaîtraient
 * d'un coup avec lui.
 */
@Composable
fun MenuPoints(
    ouvert: Boolean,
    fermer: () -> Unit,
    ajouterPoint: () -> Unit,
    dessinerZone: () -> Unit,
    ouvrirListe: () -> Unit,
) {
    val etat = remember { MutableTransitionState(ouvert) }
    etat.targetState = ouvert
    var choix by remember { mutableStateOf<(() -> Unit)?>(null) }
    val transition = rememberTransition(etat, label = "menu")
    val avancement by transition.animateFloat(
        transitionSpec = {
            if (targetState) tween(OUVERTURE_MS, easing = OUVERTURE) else tween(FERMETURE_MS, easing = FastOutLinearInEasing)
        },
        label = "avancement",
    ) { if (it) 1f else 0f }
    val ferme = etat.isIdle && !etat.currentState
    LaunchedEffect(ferme) {
        if (ferme) {
            val action = choix
            choix = null
            action?.invoke()
        }
    }
    if (ferme) return

    val place = remember { AGauche() }
    val choisir = { action: () -> Unit ->
        // Un deuxième toucher pendant la fermeture ne compte pas.
        if (ouvert) {
            choix = action
            fermer()
        }
    }
    Popup(place, onDismissRequest = fermer, properties = PopupProperties(focusable = ouvert)) {
        // La marge sépare le menu du bouton et laisse à l'ombre la place d'être dessinée pendant le fondu.
        Box(
            Modifier
                .graphicsLayer {
                    alpha = avancement
                    scaleX = ECHELLE_FERMEE + (1 - ECHELLE_FERMEE) * avancement
                    scaleY = scaleX
                    transformOrigin = TransformOrigin(1f, place.pivot)
                }
                .padding(8.dp),
        ) {
            CadreCarte(Modifier.width(IntrinsicSize.Max)) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Choix(R.drawable.ic_points, R.string.point_ajouter) { choisir(ajouterPoint) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Choix(R.drawable.ic_zone, R.string.zone_dessiner) { choisir(dessinerZone) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Choix(R.drawable.ic_liste, R.string.points_liste) { choisir(ouvrirListe) }
                }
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
private class AGauche : PopupPositionProvider {
    /** Hauteur du centre du bouton dans le menu, de 0 à 1 : le menu grandit à partir de là. */
    var pivot by mutableFloatStateOf(0.5f)
        private set

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val haut = (anchorBounds.center.y - popupContentSize.height / 2)
            .coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0))
        if (popupContentSize.height > 0) pivot = (anchorBounds.center.y - haut).toFloat() / popupContentSize.height
        return IntOffset((anchorBounds.left - popupContentSize.width).coerceAtLeast(0), haut)
    }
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
