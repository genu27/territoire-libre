package ca.territoirelibre.app.conditions

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.position.EtatPosition

/** Mêmes couleurs que le point de la carte : bleu, ou gris si la position n'est plus à jour. */
private val BLEU = Color(0xFF1668D6)
private val GRIS = Color(0xFF6C757D)

/** Contour du Québec et point de la position, sans carte ni geste. */
@Composable
internal fun VueSilhouette(
    silhouette: Silhouette,
    position: EtatPosition.Connue?,
    description: String,
    modifier: Modifier = Modifier,
) {
    val fond = MaterialTheme.colorScheme.background
    val terre = MaterialTheme.colorScheme.surfaceVariant
    val trait = MaterialTheme.colorScheme.outline
    Box(modifier.semantics { contentDescription = description }) {
        // À part : le contour n'est pas redessiné chaque fois que la position change.
        Canvas(Modifier.fillMaxSize()) {
            val cadrage = Cadrage(silhouette, size)
            val regions = silhouette.regions.map(cadrage::chemin)
            val eaux = silhouette.eaux.map(cadrage::chemin)
            val contour = Stroke(2.dp.toPx(), join = StrokeJoin.Round)
            clipRect {
                // Les remplissages cachent les traits entre deux régions ou deux tuiles : seule reste la limite du Québec.
                for (region in regions) drawPath(region, trait, style = contour)
                for (region in regions) drawPath(region, terre)
                for (region in regions) clipPath(region) { for (eau in eaux) drawPath(eau, trait, style = contour) }
                for (eau in eaux) drawPath(eau, fond)
            }
        }
        val endroit = position?.position?.let { silhouette.situer(it.latitude, it.longitude) }
        if (position != null && endroit != null) {
            Canvas(Modifier.fillMaxSize()) {
                point(Cadrage(silhouette, size).placer(endroit), if (position.minutes == null) BLEU else GRIS)
            }
        }
    }
}

private fun DrawScope.point(centre: Offset, couleur: Color) {
    drawCircle(couleur.copy(alpha = 0.25f), 16.dp.toPx(), centre)
    drawCircle(Color.White, 9.dp.toPx(), centre)
    drawCircle(couleur, 6.5.dp.toPx(), centre)
}

/** Montre toute la silhouette, centrée dans [taille]. */
private class Cadrage(silhouette: Silhouette, taille: Size) {
    private val echelle = minOf(taille.width / silhouette.largeur, taille.height / silhouette.hauteur).toFloat()
    private val gauche = (taille.width - silhouette.largeur.toFloat() * echelle) / 2
    private val haut = (taille.height - silhouette.hauteur.toFloat() * echelle) / 2

    fun placer(endroit: Endroit) = Offset(gauche + endroit.x.toFloat() * echelle, haut + endroit.y.toFloat() * echelle)

    fun chemin(anneaux: List<FloatArray>) = Path().apply {
        fillType = PathFillType.EvenOdd
        for (anneau in anneaux) {
            for (i in anneau.indices step 2) {
                val x = gauche + anneau[i] * echelle
                val y = haut + anneau[i + 1] * echelle
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
    }
}
