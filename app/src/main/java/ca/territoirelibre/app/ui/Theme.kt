package ca.territoirelibre.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CouleursClaires = lightColorScheme(
    primary = Color(0xFF1B4B8F),
    onPrimary = Color.White,
    background = Color.White,
    onBackground = Color(0xFF1A1C1E),
    surface = Color.White,
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFE9ECEF),
    onSurfaceVariant = Color(0xFF495057),
    outline = Color(0xFF6C757D),
    outlineVariant = Color(0xFFD5D9DD),
)

private val CouleursSombres = darkColorScheme(
    primary = Color(0xFF9DBEF0),
    onPrimary = Color(0xFF0B2A57),
    background = Color(0xFF101214),
    onBackground = Color(0xFFE6E8EA),
    surface = Color(0xFF101214),
    onSurface = Color(0xFFE6E8EA),
    surfaceVariant = Color(0xFF23272B),
    onSurfaceVariant = Color(0xFFB4BAC0),
    outline = Color(0xFF8A9198),
    outlineVariant = Color(0xFF363B40),
)

@Composable
fun ThemeTerritoireLibre(
    sombre: Boolean = isSystemInDarkTheme(),
    contenu: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (sombre) CouleursSombres else CouleursClaires,
        content = contenu,
    )
}
