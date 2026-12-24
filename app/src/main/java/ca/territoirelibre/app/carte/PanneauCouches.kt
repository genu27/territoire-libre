package ca.territoirelibre.app.carte

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.parametres.Affichage

/** Teinte moyenne de la forêt sur l'imagerie. */
private val FOND_IMAGERIE = Color(0xFF3B4A3A)

/** Choix des couches et légende. La carte reste visible derrière, pour voir l'effet de chaque choix. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanneauCouches(
    affichage: Affichage,
    satelliteInstalle: Boolean,
    sombre: Boolean,
    changer: ((Affichage) -> Affichage) -> Unit,
    ouvrirInstallation: () -> Unit,
    fermer: () -> Unit,
) {
    val satellite = affichage.satellite && satelliteInstalle
    ModalBottomSheet(
        onDismissRequest = fermer,
        containerColor = MaterialTheme.colorScheme.surface,
        scrimColor = Color.Transparent,
        tonalElevation = 0.dp,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Text(
                stringResource(R.string.couches_type),
                Modifier.padding(horizontal = 16.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            Column(Modifier.selectableGroup()) {
                Choix(R.string.couches_standard, !satellite) { changer { it.copy(satellite = false) } }
                Choix(R.string.couches_satellite, satellite, satelliteInstalle) { changer { it.copy(satellite = true) } }
            }
            if (!satelliteInstalle) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Detail(R.string.couches_satellite_absent)
                    TextButton(onClick = ouvrirInstallation) { Text(stringResource(R.string.carte_choisir)) }
                }
            }
            HorizontalDivider()
            val fond = if (satellite) FOND_IMAGERIE else couleurTerre(sombre)
            Bascule(R.string.affectation_titre, R.string.affectation_detail, affichage.affectation) { choix ->
                changer { it.copy(affectation = choix) }
            }
            if (affichage.affectation) {
                Legende {
                    for (vocation in Vocation.entries) {
                        LigneLegende(vocation.libelle) {
                            drawRect(fond)
                            drawRect(Color(vocation.couleur), alpha = opaciteAffectation(satellite))
                            drawRect(Color(vocation.couleur), style = Stroke(2.dp.toPx()))
                        }
                    }
                    val trait = MaterialTheme.colorScheme.onSurface
                    LigneLegende(R.string.affectation_projetee) {
                        val tirets = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx()))
                        drawRect(trait, style = Stroke(1.5.dp.toPx(), pathEffect = tirets))
                    }
                    LigneLegende(R.string.affectation_point) {
                        drawCircle(trait, radius = 5.dp.toPx(), style = Stroke(1.5.dp.toPx()))
                    }
                    Detail(R.string.affectation_avertissement)
                }
            }
            HorizontalDivider()
            Bascule(R.string.territoires_titre, R.string.territoires_detail, affichage.territoires) { choix ->
                changer { it.copy(territoires = choix) }
            }
            if (affichage.territoires) {
                val ecran = LocalResources.current.displayMetrics
                Legende {
                    for (groupe in GroupeTerritoires.entries) {
                        val couleur = groupe.couleur(fondFonce = sombre || satellite)
                        val motif = remember(couleur, ecran.density) {
                            val image = dessinerHachures(groupe.hachures, couleur, ecran).asImageBitmap()
                            ShaderBrush(ImageShader(image, TileMode.Repeated, TileMode.Repeated))
                        }
                        LigneLegende(groupe.libelle) {
                            drawRect(fond)
                            drawRect(motif)
                            drawRect(Color(couleur), style = Stroke(2.dp.toPx()))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Choix(@StringRes libelle: Int, choisi: Boolean, permis: Boolean = true, choisir: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(choisi, enabled = permis, role = Role.RadioButton, onClick = choisir)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RadioButton(selected = choisi, onClick = null, enabled = permis)
        Text(
            stringResource(libelle),
            color = with(MaterialTheme.colorScheme) { if (permis) onSurface else onSurfaceVariant },
        )
    }
}

@Composable
private fun Bascule(@StringRes titre: Int, @StringRes detail: Int, active: Boolean, changer: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(active, role = Role.Switch, onValueChange = changer)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(titre), style = MaterialTheme.typography.titleMedium)
            Detail(detail)
        }
        Switch(checked = active, onCheckedChange = null)
    }
}

@Composable
private fun Legende(contenu: @Composable () -> Unit) {
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { contenu() }
}

@Composable
private fun LigneLegende(@StringRes libelle: Int, dessin: DrawScope.() -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Canvas(Modifier.size(36.dp, 22.dp), dessin)
        Text(stringResource(libelle), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Detail(@StringRes texte: Int) {
    Text(
        stringResource(texte),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
