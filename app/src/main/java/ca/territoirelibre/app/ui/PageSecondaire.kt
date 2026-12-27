package ca.territoirelibre.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import ca.territoirelibre.app.R

/** Gabarit des écrans autres que la carte : titre, retour et contenu défilant. [bas] reste toujours visible. */
@Composable
fun PageSecondaire(
    titre: String,
    retour: () -> Unit,
    bas: @Composable () -> Unit = {},
    contenu: @Composable ColumnScope.() -> Unit,
) {
    Page(titre, retour, bas) { marges ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(marges),
            content = contenu,
        )
    }
}

/** Même gabarit pour une longue liste, dont seules les lignes visibles sont dessinées. */
@Composable
fun PageListe(
    titre: String,
    retour: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    contenu: LazyListScope.() -> Unit,
) {
    Page(titre, retour, actions = actions) { marges ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = marges, content = contenu)
    }
}

/** Même gabarit pour une grille de cases d'au moins [largeur]. [haut] reste toujours visible, sous le titre. */
@Composable
fun PageGrille(
    titre: String,
    retour: () -> Unit,
    etat: LazyGridState,
    largeur: Dp,
    haut: @Composable () -> Unit,
    contenu: LazyGridScope.() -> Unit,
) {
    Page(titre, retour, haut = haut) { marges ->
        LazyVerticalGrid(GridCells.Adaptive(largeur), Modifier.fillMaxSize(), etat, contentPadding = marges, content = contenu)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Page(
    titre: String,
    retour: () -> Unit,
    bas: @Composable () -> Unit = {},
    haut: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    contenu: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            // Le contenu défile derrière.
            Surface {
                Column {
                    TopAppBar(
                        title = { Text(titre) },
                        navigationIcon = {
                            IconButton(onClick = retour) {
                                Icon(painterResource(R.drawable.ic_retour), stringResource(R.string.retour))
                            }
                        },
                        actions = actions,
                    )
                    haut()
                    HorizontalDivider()
                }
            }
        },
        bottomBar = bas,
        content = contenu,
    )
}
