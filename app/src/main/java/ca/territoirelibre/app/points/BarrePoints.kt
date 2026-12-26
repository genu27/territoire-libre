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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.ui.CadreCarte
import kotlin.math.roundToInt

private const val OUVERTURE_MS = 260
private const val FERMETURE_MS = 140
private const val CHOIX = 3
private val COTE = 52.dp

/** Départ vif, arrivée douce, sans rebond. */
private val OUVERTURE = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/**
 * Bouton des points et des zones. Il s'allonge vers la gauche et découvre trois icônes, dans un seul cadre. Un choix ne
 * s'exécute qu'une fois la barre refermée, sinon elle disparaîtrait d'un coup avec le bouton.
 *
 * [avancement] n'est lu que pendant la mise en place et le dessin : rien n'est recomposé à chaque image.
 */
@Composable
fun BarrePoints(
    ouvert: Boolean,
    ouvrir: () -> Unit,
    fermer: () -> Unit,
    ajouterPoint: () -> Unit,
    dessinerZone: () -> Unit,
    ouvrirListe: () -> Unit,
) {
    val etat = remember { MutableTransitionState(ouvert) }
    etat.targetState = ouvert
    var choix by remember { mutableStateOf<(() -> Unit)?>(null) }
    val avancement = rememberTransition(etat, label = "barre").animateFloat(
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
    val choisir = { action: () -> Unit ->
        // Un deuxième toucher pendant la fermeture ne compte pas.
        if (ouvert) {
            choix = action
            fermer()
        }
    }
    CadreCarte(
        Modifier.height(COTE).layout { mesurable, _ ->
            val largeur = (COTE.toPx() * (1 + CHOIX * avancement.value)).roundToInt()
            val place = mesurable.measure(Constraints.fixed(largeur, COTE.roundToPx()))
            layout(place.width, place.height) { place.place(0, 0) }
        },
    ) {
        // Toujours de pleine largeur : le cadre en découvre une partie, à partir de la droite.
        Row(Modifier.wrapContentWidth(Alignment.End, unbounded = true)) {
            if (!ferme) {
                Choix(R.drawable.ic_liste, R.string.points_liste, 2, avancement) { choisir(ouvrirListe) }
                Choix(R.drawable.ic_zone, R.string.zone_dessiner, 1, avancement) { choisir(dessinerZone) }
                Choix(R.drawable.ic_point_ajouter, R.string.point_ajouter, 0, avancement) { choisir(ajouterPoint) }
            }
            Principal(ouvert, avancement, if (ouvert) fermer else ouvrir)
        }
    }
}

/** Le repère, qui devient une croix sur fond plein quand la barre est ouverte. */
@Composable
private fun Principal(ouvert: Boolean, avancement: State<Float>, action: () -> Unit) {
    val plein = MaterialTheme.colorScheme.primary
    val libelle = stringResource(if (ouvert) R.string.fermer else R.string.points_titre)
    Box(
        Modifier
            .size(COTE)
            .drawBehind { drawRect(plein, alpha = avancement.value) }
            .clickable(role = Role.Button, onClick = action)
            .semantics { contentDescription = libelle },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_points),
            contentDescription = null,
            modifier = Modifier.graphicsLayer {
                alpha = 1 - avancement.value
                rotationZ = 90 * avancement.value
            },
            tint = plein,
        )
        Icon(
            painterResource(R.drawable.ic_fermer),
            contentDescription = null,
            modifier = Modifier.graphicsLayer {
                alpha = avancement.value
                rotationZ = -90 * (1 - avancement.value)
            },
            tint = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

/** Icône seule (choix de l'utilisateur) : son nom s'affiche quand on la maintient. [rang] : nombre de cases la séparant du bouton. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Choix(
    @DrawableRes icone: Int,
    @StringRes libelle: Int,
    rang: Int,
    avancement: State<Float>,
    action: () -> Unit,
) {
    val nom = stringResource(libelle)
    val trait = MaterialTheme.colorScheme.outlineVariant
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(nom) } },
        state = rememberTooltipState(),
    ) {
        Box(
            Modifier
                .size(COTE)
                .drawBehind {
                    val x = size.width - 0.5.dp.toPx()
                    drawLine(trait, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                }
                .clickable(role = Role.Button, onClick = action),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(icone),
                contentDescription = nom,
                modifier = Modifier.graphicsLayer {
                    // Chaque icône apparaît quand le cadre découvre sa case.
                    alpha = ((CHOIX * avancement.value - rang - 0.3f) / 0.7f).coerceIn(0f, 1f)
                    translationX = 10.dp.toPx() * (1 - alpha)
                },
                tint = MaterialTheme.colorScheme.primary,
            )
        }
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
