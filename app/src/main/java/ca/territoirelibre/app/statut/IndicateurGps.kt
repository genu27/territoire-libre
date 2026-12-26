package ca.territoirelibre.app.statut

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R

/**
 * Un point qui émet des ondes. Leur nombre dit la qualité de la position autant que leur couleur,
 * et un trait barre le symbole quand le signal est perdu.
 */
@Composable
internal fun IndicateurGps(niveau: Int) {
    val description = stringResource(
        when (niveau) {
            3 -> R.string.gps_bon
            2 -> R.string.gps_moyen
            1 -> R.string.gps_faible
            else -> R.string.gps_perdu
        },
    )
    val sombre = isSystemInDarkTheme()
    val couleur = when (niveau) {
        3 -> if (sombre) Color(0xFF6FCF8A) else Color(0xFF1B7F3B)
        2 -> if (sombre) Color(0xFFFFC05C) else Color(0xFFA86200)
        else -> if (sombre) Color(0xFFFF8A80) else Color(0xFFC62828)
    }
    val eteinte = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.size(TAILLE_INDICATEUR).semantics { contentDescription = description }) {
        ondes(couleur) { onde -> if (onde < niveau - 1) couleur else eteinte }
        if (niveau == 0) {
            val coin = Offset(size.width / 2 - 7.dp.toPx(), size.height / 2 - 7.dp.toPx())
            val oppose = Offset(size.width / 2 + 7.dp.toPx(), size.height / 2 + 7.dp.toPx())
            drawLine(couleur, coin, oppose, 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

/** Les ondes s'allument l'une après l'autre. Le texte voisin dit déjà ce qui se passe. */
@Composable
internal fun IndicateurRecherche() {
    val couleur = MaterialTheme.colorScheme.primary
    val etape by rememberInfiniteTransition(label = "recherche").animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(1_500, easing = LinearEasing)),
        label = "ondes",
    )
    Canvas(Modifier.size(TAILLE_INDICATEUR)) {
        ondes(couleur) { onde -> couleur.copy(alpha = if (etape >= onde + 1) 1f else 0.2f) }
    }
}

private val TAILLE_INDICATEUR = DpSize(24.dp, 16.dp)

/** [couleurOnde] : de l'onde intérieure (0) à l'onde extérieure (1). */
private fun DrawScope.ondes(couleurPoint: Color, couleurOnde: (Int) -> Color) {
    drawCircle(couleurPoint, 2.5.dp.toPx())
    for (onde in 0..1) {
        val rayon = (6 + 4 * onde).dp.toPx()
        for (debut in listOf(-45f, 135f)) {
            drawArc(
                couleurOnde(onde),
                startAngle = debut,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = center - Offset(rayon, rayon),
                size = Size(2 * rayon, 2 * rayon),
                style = Stroke(2.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}
