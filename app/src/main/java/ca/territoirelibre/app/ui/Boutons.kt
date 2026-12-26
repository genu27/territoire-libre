package ca.territoirelibre.app.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp

/** Au-delà de cette taille de texte, deux colonnes seraient trop étroites. */
@Composable
internal fun grandTexte() = LocalDensity.current.fontScale > 1.3f

private class LargeurBouton(val modifier: Modifier)

private val LocalLargeurBouton = staticCompositionLocalOf { LargeurBouton(Modifier) }

/** Boutons de même largeur, côte à côte, ou l'un sous l'autre avec un grand texte. */
@Composable
fun Boutons(contenu: @Composable () -> Unit) {
    if (grandTexte()) {
        CompositionLocalProvider(LocalLargeurBouton provides LargeurBouton(Modifier.fillMaxWidth())) {
            Column { contenu() }
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompositionLocalProvider(LocalLargeurBouton provides LargeurBouton(Modifier.weight(1f))) { contenu() }
        }
    }
}

private val FORME_BOUTON = RoundedCornerShape(8.dp)
private val MARGES_BOUTON = PaddingValues(horizontal = 8.dp)

@Composable
fun BoutonPrincipal(@DrawableRes icone: Int?, @StringRes libelle: Int, action: () -> Unit) {
    Button(action, LocalLargeurBouton.current.modifier, shape = FORME_BOUTON, contentPadding = MARGES_BOUTON) {
        ContenuBouton(icone, libelle)
    }
}

@Composable
fun BoutonSecondaire(@DrawableRes icone: Int?, @StringRes libelle: Int, action: () -> Unit) {
    OutlinedButton(action, LocalLargeurBouton.current.modifier, shape = FORME_BOUTON, contentPadding = MARGES_BOUTON) {
        ContenuBouton(icone, libelle)
    }
}

@Composable
private fun ContenuBouton(@DrawableRes icone: Int?, @StringRes libelle: Int) {
    if (icone != null) {
        Icon(painterResource(icone), contentDescription = null, Modifier.padding(end = 8.dp).size(18.dp))
    }
    Text(stringResource(libelle))
}
