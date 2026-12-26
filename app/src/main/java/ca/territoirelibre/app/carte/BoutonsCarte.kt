package ca.territoirelibre.app.carte

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.donnees.CoucheInstallee
import ca.territoirelibre.app.parametres.Affichage
import ca.territoirelibre.app.ui.CadreBouton

@Composable
fun BoutonCarte(
    @DrawableRes icone: Int,
    @StringRes libelle: Int,
    modifier: Modifier = Modifier,
    actif: Boolean = false,
    action: () -> Unit,
) {
    CadreBouton(action, modifier.size(52.dp), actif) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icone), stringResource(libelle))
        }
    }
}

/** Mentions exigées par les licences des données affichées. Elles ouvrent la liste complète des sources. */
@Composable
fun MentionSource(
    affichage: Affichage?,
    satellite: Boolean,
    facultatives: List<CoucheInstallee>,
    ouvrirAPropos: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val territoire = affichage != null && (affichage.statut || affichage.affectation || affichage.territoires)
    val mentions = listOfNotNull(
        stringResource(R.string.mention_osm),
        if (territoire) stringResource(R.string.mention_mrnf) else null,
        if (affichage?.municipal == true) stringResource(R.string.mention_mamh) else null,
        if (satellite) stringResource(R.string.mention_satellite) else null,
    ) + facultatives.map { it.definition }.filter { affichage?.montre(it) == true }.map { it.source }
    Box(
        modifier = modifier
            .clickable(onClickLabel = stringResource(R.string.apropos_titre), onClick = ouvrirAPropos)
            .sizeIn(minHeight = 48.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(
            text = mentions.distinct().joinToString(" · "),
            modifier = Modifier
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
