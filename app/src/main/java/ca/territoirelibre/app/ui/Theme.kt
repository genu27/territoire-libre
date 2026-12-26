package ca.territoirelibre.app.ui

import android.content.res.Configuration
import android.view.ContextThemeWrapper
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import ca.territoirelibre.app.R
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Les noms de ces choix sont enregistrés sur l'appareil : ne pas les renommer. */
enum class Theme(@param:StringRes val libelle: Int) {
    SYSTEME(R.string.theme_systeme),
    CLAIR(R.string.theme_clair),
    SOMBRE(R.string.theme_sombre),
}

/**
 * Fonce [couleur] juste assez pour qu'un dessin blanc y ressorte (contraste de 3 pour 1). Retire autant à chaque
 * composante : la teinte reste vive, alors qu'un mélange avec du noir la ternirait.
 */
fun fondPourBlanc(couleur: Color): Color = (0..50).asSequence()
    .map { it / 50f }
    .map { Color((couleur.red - it).coerceAtLeast(0f), (couleur.green - it).coerceAtLeast(0f), (couleur.blue - it).coerceAtLeast(0f)) }
    .first { contraste(it, Color.White) >= 3f }

internal fun contraste(a: Color, b: Color): Float {
    val (sombre, clair) = listOf(a.luminance(), b.luminance()).sorted()
    return (clair + 0.05f) / (sombre + 0.05f)
}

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

/**
 * Applique le [theme] choisi. La configuration est remplacée pour tous les écrans : `isSystemInDarkTheme()`
 * et les ressources de `values-night` suivent donc ce choix, et non celui d'Android.
 */
@Composable
fun ThemeTerritoireLibre(theme: Theme, contenu: @Composable () -> Unit) {
    val nuit = when (theme) {
        Theme.SYSTEME -> null
        Theme.CLAIR -> Configuration.UI_MODE_NIGHT_NO
        Theme.SOMBRE -> Configuration.UI_MODE_NIGHT_YES
    }
    val contexteSysteme = LocalContext.current
    val configurationSysteme = LocalConfiguration.current
    val configuration = remember(configurationSysteme, nuit) {
        if (nuit == null) {
            configurationSysteme
        } else {
            Configuration(configurationSysteme).apply {
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or nuit
            }
        }
    }
    val contexte = remember(contexteSysteme, configuration, nuit) {
        if (nuit == null) {
            contexteSysteme
        } else {
            ContextThemeWrapper(contexteSysteme, R.style.Theme_TerritoireLibre)
                .apply { applyOverrideConfiguration(configuration) }
        }
    }
    CompositionLocalProvider(LocalConfiguration provides configuration, LocalContext provides contexte) {
        MaterialTheme(
            colorScheme = if (isSystemInDarkTheme()) CouleursSombres else CouleursClaires,
            content = contenu,
        )
    }
}
