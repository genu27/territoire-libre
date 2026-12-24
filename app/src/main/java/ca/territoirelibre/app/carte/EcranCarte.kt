package ca.territoirelibre.app.carte

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.donnees.MagasinTuiles

@Composable
fun EcranCarte(
    ouvrirPoints: () -> Unit,
    ouvrirParametres: () -> Unit,
    ouvrirAPropos: () -> Unit,
    ouvrirInstallation: () -> Unit,
) {
    val contexte = LocalContext.current
    val magasin = remember { MagasinTuiles.carteDeBase(contexte) }
    // Nul tant que le fichier n'a pas été lu, pour ne pas annoncer à tort une carte absente.
    val regions by magasin.regions.collectAsState()
    LaunchedEffect(magasin) { magasin.ouvrir() }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (!regions.isNullOrEmpty()) {
            VueCarte(magasin, isSystemInDarkTheme(), stringResource(R.string.carte_description), Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
            if (!regions.isNullOrEmpty()) {
                MentionSource(ouvrirAPropos, Modifier.align(Alignment.BottomStart))
            } else if (regions != null) {
                BandeauStatut(
                    texte = stringResource(R.string.statut_non_installe),
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.carte_vide),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = ouvrirInstallation) { Text(stringResource(R.string.carte_choisir)) }
                }
            }
            Column(
                modifier = Modifier.align(Alignment.BottomEnd),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BoutonCarte(R.drawable.ic_points, R.string.points_titre, ouvrirPoints)
                BoutonCarte(R.drawable.ic_parametres, R.string.parametres_titre, ouvrirParametres)
            }
        }
    }
}

/** Mention exigée par la licence ODbL. Elle ouvre la liste complète des sources. */
@Composable
private fun MentionSource(ouvrirAPropos: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clickable(onClickLabel = stringResource(R.string.apropos_titre), onClick = ouvrirAPropos)
            .sizeIn(minHeight = 48.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(
            text = stringResource(R.string.carte_mention),
            modifier = Modifier
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun BandeauStatut(texte: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            text = texte,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun BoutonCarte(@DrawableRes icone: Int, @StringRes libelle: Int, action: () -> Unit) {
    Surface(
        onClick = action,
        modifier = Modifier.size(52.dp),
        shape = RoundedCornerShape(8.dp),
        contentColor = MaterialTheme.colorScheme.primary,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icone), stringResource(libelle))
        }
    }
}
