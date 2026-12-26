package ca.territoirelibre.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FORME = RoundedCornerShape(12.dp)
private val OMBRE = 3.dp

/** Panneau posé sur la carte. Opaque : un tracé qui passerait derrière le texte le rendrait moins lisible. */
@Composable
fun CadreCarte(modifier: Modifier = Modifier, contenu: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = FORME,
        color = fond,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = OMBRE,
        border = contour,
        content = contenu,
    )
}

/** Bouton posé sur la carte, assorti à [CadreCarte]. [actif] : rempli, pour une fonction en marche. */
@Composable
fun CadreBouton(
    action: () -> Unit,
    modifier: Modifier = Modifier,
    actif: Boolean = false,
    contenu: @Composable () -> Unit,
) {
    val couleur by animateColorAsState(if (actif) MaterialTheme.colorScheme.primary else fond, label = "fond")
    val contraste by animateColorAsState(
        if (actif) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
        label = "contenu",
    )
    Surface(
        onClick = action,
        modifier = modifier,
        shape = FORME,
        color = couleur,
        contentColor = contraste,
        shadowElevation = OMBRE,
        border = contour,
        content = contenu,
    )
}

/** Un blanc à peine cassé, moins éblouissant que le blanc pur. */
private val fond: Color
    @Composable get() = if (isSystemInDarkTheme()) MaterialTheme.colorScheme.surface else Color(0xFFF8F9FA)

private val contour: BorderStroke
    @Composable get() = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
