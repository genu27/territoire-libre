package ca.territoirelibre.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em

internal val LocalAlignementTexte = staticCompositionLocalOf { TextAlign.Start }

/** Centre les lignes de [contenu], même celles qui se replient. */
@Composable
fun TexteCentre(modifier: Modifier, contenu: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAlignementTexte provides TextAlign.Center) {
        Column(
            modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) { contenu() }
    }
}

/** TalkBack lit le texte quand il change. À éviter pour ce qui change à chaque position reçue. */
fun Modifier.annonce() = semantics { liveRegion = LiveRegionMode.Polite }

/** TalkBack lit [contenu] quand il change. */
@Composable
fun Annonce(alignement: Alignment.Horizontal = Alignment.Start, contenu: @Composable () -> Unit) {
    Column(
        Modifier.annonce(),
        horizontalAlignment = alignement,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) { contenu() }
}

/** « Chaga (Inonotus obliquus) », le nom scientifique plus pâle et plus petit que le nom courant. */
@Composable
fun nomEtLatin(nom: String, latin: String?): AnnotatedString = if (latin.isNullOrEmpty()) {
    AnnotatedString(nom)
} else {
    buildAnnotatedString {
        append(nom)
        val pale = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
        withStyle(SpanStyle(pale, fontSize = 0.82.em, fontWeight = FontWeight.Normal)) {
            append(" (")
            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(latin) }
            append(")")
        }
    }
}

/** Surtitre qui dit de quel endroit on donne le statut. */
@Composable
fun Titre(texte: String) = Titre(AnnotatedString(texte))

@Composable
fun Titre(texte: AnnotatedString) {
    Text(
        texte,
        textAlign = LocalAlignementTexte.current,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun Detail(texte: String, modifier: Modifier = Modifier) {
    Text(
        texte,
        modifier,
        textAlign = LocalAlignementTexte.current,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun Principal(texte: String) =
    Text(texte, textAlign = LocalAlignementTexte.current, style = MaterialTheme.typography.titleMedium)

@Composable
fun Ligne(texte: String, important: Boolean = false) {
    Text(
        texte,
        textAlign = LocalAlignementTexte.current,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (important) FontWeight.Bold else null,
    )
}
