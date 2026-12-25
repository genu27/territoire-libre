package ca.territoirelibre.app.carte

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.parametres.Affichage
import ca.territoirelibre.app.ui.Bascule
import ca.territoirelibre.app.ui.Choix
import ca.territoirelibre.app.ui.Detail

/** Teinte moyenne de la forêt sur l'imagerie. */
private val FOND_IMAGERIE = Color(0xFF3B4A3A)

/** Choix des couches et légende. La carte reste visible derrière, pour voir l'effet de chaque choix. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanneauCouches(
    affichage: Affichage,
    satelliteInstalle: Boolean,
    apercuManquant: Boolean,
    municipalManquant: Boolean,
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
                    Detail(stringResource(R.string.couches_satellite_absent))
                    TextButton(onClick = ouvrirInstallation) { Text(stringResource(R.string.carte_choisir)) }
                }
            }
            HorizontalDivider()
            val fond = if (satellite) FOND_IMAGERIE else couleurTerre(sombre)
            Bascule(R.string.terres_titre, R.string.terres_detail, affichage.statut) { choix ->
                changer { it.avecStatut(choix) }
            }
            if (affichage.statut) {
                TypesMasques(affichage.statutsMasques.size) { changer { it.copy(statutsMasques = emptySet()) } }
                Legende {
                    for (groupe in GroupeStatuts.entries) {
                        TypeLegende(
                            groupe.libelle,
                            visible = groupe !in affichage.statutsMasques,
                            changer = { visible ->
                                changer { it.copy(statutsMasques = it.statutsMasques.avec(groupe, !visible)) }
                            },
                        ) {
                            drawRect(fond)
                            drawRect(Color(groupe.couleur), alpha = opaciteAffectation(affichage.opacite, satellite))
                            drawRect(Color(groupe.couleur), style = Stroke(2.dp.toPx()))
                        }
                    }
                    Column(
                        Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (apercuManquant) Detail(stringResource(R.string.terres_apercu_manquant))
                        Detail(stringResource(R.string.terres_avertissement))
                    }
                }
            }
            HorizontalDivider()
            Bascule(R.string.affectation_titre, R.string.affectation_detail, affichage.affectation) { choix ->
                changer { it.avecAffectation(choix) }
            }
            if (affichage.affectation) {
                TypesMasques(affichage.vocationsMasquees.size) { changer { it.copy(vocationsMasquees = emptySet()) } }
                Legende {
                    for (vocation in Vocation.entries) {
                        TypeLegende(
                            vocation.libelle,
                            visible = vocation !in affichage.vocationsMasquees,
                            changer = { visible ->
                                changer { it.copy(vocationsMasquees = it.vocationsMasquees.avec(vocation, !visible)) }
                            },
                        ) {
                            drawRect(fond)
                            drawRect(Color(vocation.couleur), alpha = opaciteAffectation(affichage.opacite, satellite))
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
                    Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
                        Detail(stringResource(R.string.affectation_avertissement))
                    }
                }
            }
            HorizontalDivider()
            Bascule(R.string.territoires_titre, R.string.territoires_detail, affichage.territoires) { choix ->
                changer { it.copy(territoires = choix) }
            }
            if (affichage.territoires) {
                TypesMasques(affichage.territoiresMasques.size) { changer { it.copy(territoiresMasques = emptySet()) } }
                val ecran = LocalResources.current.displayMetrics
                Legende {
                    for (groupe in GroupeTerritoires.entries) {
                        val couleur = groupe.couleur(fondFonce = sombre || satellite)
                        val motif = remember(couleur, ecran.density) {
                            val image = dessinerHachures(groupe.hachures, couleur, ecran).asImageBitmap()
                            ShaderBrush(ImageShader(image, TileMode.Repeated, TileMode.Repeated))
                        }
                        TypeLegende(
                            groupe.libelle,
                            visible = groupe !in affichage.territoiresMasques,
                            changer = { visible ->
                                changer { it.copy(territoiresMasques = it.territoiresMasques.avec(groupe, !visible)) }
                            },
                        ) {
                            drawRect(fond)
                            drawRect(motif)
                            drawRect(Color(couleur), style = Stroke(2.dp.toPx()))
                        }
                    }
                }
            }
            HorizontalDivider()
            Bascule(R.string.municipal_titre, R.string.municipal_detail, affichage.municipal) { choix ->
                changer { it.copy(municipal = choix) }
            }
            if (affichage.municipal) {
                val ecran = LocalResources.current.displayMetrics
                val parc = remember(ecran.density) { dessinerParc(ecran).asImageBitmap() }
                Legende {
                    for (type in TypeMunicipal.entries) {
                        TypeLegende(
                            type.libelle,
                            visible = type !in affichage.municipalMasques,
                            changer = { visible ->
                                changer { it.copy(municipalMasques = it.municipalMasques.avec(type, !visible)) }
                            },
                        ) {
                            if (type == TypeMunicipal.PARC) {
                                drawImage(parc, center - Offset(parc.width / 2f, parc.height / 2f))
                            } else {
                                drawCircle(Color(COULEUR_MUNICIPALE), radius = 5.5.dp.toPx())
                                drawCircle(Color(COULEUR_MUNICIPALE_PALE), radius = 4.dp.toPx())
                            }
                        }
                    }
                    Column(
                        Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (municipalManquant) Detail(stringResource(R.string.municipal_manquant))
                        Detail(stringResource(R.string.municipal_avertissement))
                    }
                }
            }
        }
    }
}

@Composable
private fun Legende(contenu: @Composable () -> Unit) {
    Column(
        Modifier.padding(bottom = 16.dp),
    ) { contenu() }
}

private fun <T> Set<T>.avec(element: T, present: Boolean) = if (present) this + element else this - element

/** Rappelle que des types sont masqués, pour que leur absence ne passe pas pour une absence de données. */
@Composable
private fun TypesMasques(nombre: Int, toutAfficher: () -> Unit) {
    if (nombre == 0) return
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            pluralStringResource(R.plurals.couches_masquees, nombre, nombre),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
        )
        TextButton(onClick = toutAfficher) { Text(stringResource(R.string.couches_tout_afficher)) }
    }
}

/** Ligne de légende avec un petit interrupteur, qui montre ou cache ce type sur la carte. */
@Composable
private fun TypeLegende(
    @StringRes libelle: Int,
    visible: Boolean,
    changer: (Boolean) -> Unit,
    dessin: DrawScope.() -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(visible, role = Role.Switch, onValueChange = changer)
            .heightIn(min = 48.dp)
            .padding(start = 16.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Canvas(Modifier.size(36.dp, 22.dp).alpha(if (visible) 1f else 0.35f), dessin)
        Text(
            stringResource(libelle),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = with(MaterialTheme.colorScheme) { if (visible) onSurface else onSurfaceVariant },
        )
        // Plus petit que l'interrupteur de la couche, dont il dépend. Toute la ligne se touche.
        Box(Modifier.size(38.dp, 24.dp), contentAlignment = Alignment.Center) {
            Switch(visible, onCheckedChange = null, Modifier.requiredSize(52.dp, 32.dp).scale(0.7f))
        }
    }
}

@Composable
private fun LigneLegende(@StringRes libelle: Int, dessin: DrawScope.() -> Unit) {
    Row(
        Modifier.heightIn(min = 36.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Canvas(Modifier.size(36.dp, 22.dp), dessin)
        Text(stringResource(libelle), style = MaterialTheme.typography.bodyMedium)
    }
}
