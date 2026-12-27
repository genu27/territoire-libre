package ca.territoirelibre.app.carte

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.donnees.CoucheFacultative
import ca.territoirelibre.app.donnees.CoucheInstallee
import ca.territoirelibre.app.donnees.Geometrie
import ca.territoirelibre.app.donnees.GroupeCouches
import ca.territoirelibre.app.donnees.Motif
import ca.territoirelibre.app.parametres.Affichage
import ca.territoirelibre.app.territoire.COULEUR_MUNICIPALE
import ca.territoirelibre.app.territoire.COULEUR_MUNICIPALE_PALE
import ca.territoirelibre.app.territoire.GroupeStatuts
import ca.territoirelibre.app.territoire.GroupeTerritoires
import ca.territoirelibre.app.territoire.TypeMunicipal
import ca.territoirelibre.app.territoire.Vocation
import ca.territoirelibre.app.ui.Bascule
import ca.territoirelibre.app.ui.Choix
import ca.territoirelibre.app.ui.Detail
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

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
    facultatives: List<CoucheInstallee>,
    sombre: Boolean,
    changer: ((Affichage) -> Affichage) -> Unit,
    ouvrirInstallation: () -> Unit,
    ouvrirFacultatives: () -> Unit,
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
            SectionCouche(
                R.string.terres_titre, R.string.terres_detail, affichage.statut,
                basculer = { choix -> changer { it.avecStatut(choix) } },
                masques = affichage.statutsMasques.size,
                toutAfficher = { changer { it.copy(statutsMasques = emptySet()) } },
                avertissements = listOfNotNull(
                    if (apercuManquant) stringResource(R.string.terres_apercu_manquant) else null,
                    stringResource(R.string.terres_avertissement),
                ),
            ) {
                for (groupe in GroupeStatuts.entries) {
                    TypeLegende(
                        stringResource(groupe.libelle),
                        visible = groupe !in affichage.statutsMasques,
                        changer = { visible -> changer { it.copy(statutsMasques = it.statutsMasques.avec(groupe, !visible)) } },
                        dessin = surface(fond, Color(groupe.couleur), affichage.opacite, satellite),
                    )
                }
            }
            HorizontalDivider()
            SectionCouche(
                R.string.affectation_titre, R.string.affectation_detail, affichage.affectation,
                basculer = { choix -> changer { it.avecAffectation(choix) } },
                masques = affichage.vocationsMasquees.size,
                toutAfficher = { changer { it.copy(vocationsMasquees = emptySet()) } },
                avertissements = listOf(stringResource(R.string.affectation_avertissement)),
            ) {
                for (vocation in Vocation.entries) {
                    TypeLegende(
                        stringResource(vocation.libelle),
                        visible = vocation !in affichage.vocationsMasquees,
                        changer = { visible ->
                            changer { it.copy(vocationsMasquees = it.vocationsMasquees.avec(vocation, !visible)) }
                        },
                        dessin = surface(fond, Color(vocation.couleur), affichage.opacite, satellite),
                    )
                }
                val trait = MaterialTheme.colorScheme.onSurface
                LigneLegende(R.string.affectation_projetee) {
                    val tirets = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx()))
                    drawRect(trait, style = Stroke(1.5.dp.toPx(), pathEffect = tirets))
                }
                LigneLegende(R.string.affectation_point) {
                    drawCircle(trait, radius = 5.dp.toPx(), style = Stroke(1.5.dp.toPx()))
                }
            }
            HorizontalDivider()
            SectionCouche(
                R.string.territoires_titre, R.string.territoires_detail, affichage.territoires,
                basculer = { choix -> changer { it.copy(territoires = choix) } },
                masques = affichage.territoiresMasques.size,
                toutAfficher = { changer { it.copy(territoiresMasques = emptySet()) } },
            ) {
                val ecran = LocalResources.current.displayMetrics
                for (groupe in GroupeTerritoires.entries) {
                    val couleur = groupe.couleur(fondFonce = sombre || satellite)
                    val motif = remember(couleur, ecran.density) {
                        val image = dessinerHachures(groupe.hachures, couleur, ecran).asImageBitmap()
                        ShaderBrush(ImageShader(image, TileMode.Repeated, TileMode.Repeated))
                    }
                    TypeLegende(
                        stringResource(groupe.libelle),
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
            HorizontalDivider()
            // Sans rappel des types masqués : les terrains non aménagés le sont d'office.
            SectionCouche(
                R.string.municipal_titre, R.string.municipal_detail, affichage.municipal,
                basculer = { choix -> changer { it.copy(municipal = choix) } },
                avertissements = listOfNotNull(
                    if (municipalManquant) stringResource(R.string.municipal_manquant) else null,
                    stringResource(R.string.facultative_zoom),
                    stringResource(R.string.municipal_avertissement),
                ),
            ) {
                for (type in TypeMunicipal.entries) {
                    TypeLegende(
                        stringResource(type.libelle),
                        visible = type !in affichage.municipalMasques,
                        changer = { visible -> changer { it.copy(municipalMasques = it.municipalMasques.avec(type, !visible)) } },
                    ) {
                        if (type == TypeMunicipal.PARC) {
                            drawCircle(Color(COULEUR_MUNICIPALE), radius = 6.dp.toPx())
                        } else {
                            drawCircle(Color(COULEUR_MUNICIPALE), radius = 5.5.dp.toPx())
                            drawCircle(Color(COULEUR_MUNICIPALE_PALE), radius = 4.dp.toPx())
                        }
                    }
                }
            }
            // Les couches incluses suivent celles du territoire.
            val lots = facultatives.sortedByDescending { it.definition.incluse }
                .groupBy { it.definition.groupe?.id ?: ":${it.definition.couche.id}" }.values
            for (lot in lots) {
                HorizontalDivider()
                val groupe = lot.first().definition.groupe
                if (groupe == null) {
                    Facultative(lot.first(), affichage, fond, fondFonce = sombre || satellite, changer)
                } else {
                    Groupe(groupe, lot, affichage, fond, fondFonce = sombre || satellite, changer)
                }
            }
            HorizontalDivider()
            TextButton(onClick = ouvrirFacultatives, Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                Text(stringResource(R.string.couches_ajouter))
            }
        }
    }
}

/** Tout vient du catalogue, y compris les textes. */
@Composable
private fun Facultative(
    couche: CoucheInstallee,
    affichage: Affichage,
    fond: Color,
    fondFonce: Boolean,
    changer: ((Affichage) -> Affichage) -> Unit,
) {
    val definition = couche.definition
    SectionCouche(
        definition.nom, definition.description, affichage.montre(definition),
        basculer = { choix -> changer { it.avecFacultative(definition, choix) } },
        masques = definition.classes.count { !affichage.montre(definition, it) },
        toutAfficher = { changer { it.avecClasses(definition, definition.classes, visible = true) } },
        avertissements = listOfNotNull(
            stringResource(R.string.facultative_zoom),
            definition.avertissement.ifEmpty { null },
            if (couche.aJour) {
                stringResource(R.string.facultative_source_date, definition.source, definition.licence, dateLisible(definition.date))
            } else {
                // La date du catalogue n'est pas celle des données installées.
                stringResource(R.string.facultative_source, definition.source, definition.licence)
            },
        ),
    ) { Legende(definition, affichage, fond, fondFonce, definition.classesCommutables, changer) }
}

/** Couches réunies : un interrupteur pour toutes, puis une ligne par couche, dont la légende s'ouvre au toucher. */
@Composable
private fun Groupe(
    groupe: GroupeCouches,
    couches: List<CoucheInstallee>,
    affichage: Affichage,
    fond: Color,
    fondFonce: Boolean,
    changer: ((Affichage) -> Affichage) -> Unit,
) {
    SectionCouche(
        groupe.nom, groupe.description, affichage.montre(groupe),
        basculer = { choix -> changer { it.avecGroupe(groupe, choix) } },
        masques = 0,
        toutAfficher = {},
        avertissements = listOf(stringResource(R.string.facultatives_zoom)) +
            couches.map { stringResource(R.string.facultative_source, it.definition.source, it.definition.licence) }.distinct(),
    ) {
        for (couche in couches) {
            key(couche.definition.couche.id) { SousCouche(couche, affichage, fond, fondFonce, changer) }
        }
    }
}

@Composable
private fun SousCouche(
    couche: CoucheInstallee,
    affichage: Affichage,
    fond: Color,
    fondFonce: Boolean,
    changer: ((Affichage) -> Affichage) -> Unit,
) {
    val definition = couche.definition
    val choisie = affichage.choisie(definition)
    var ouverte by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val etat = stringResource(if (ouverte) R.string.legende_ouverte else R.string.legende_fermee)
        Row(
            Modifier
                .weight(1f)
                .clickable(role = Role.Button) { ouverte = !ouverte }
                .semantics { stateDescription = etat }
                .heightIn(min = 48.dp)
                .padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                painterResource(R.drawable.ic_deplier),
                contentDescription = null,
                Modifier.size(24.dp).rotate(if (ouverte) 0f else -90f),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                definition.nom,
                style = MaterialTheme.typography.bodyLarge,
                color = with(MaterialTheme.colorScheme) { if (choisie) onSurface else onSurfaceVariant },
            )
        }
        Box(
            Modifier
                .toggleable(choisie, role = Role.Switch) { choix -> changer { it.avecFacultative(definition, choix) } }
                .semantics { contentDescription = definition.nom }
                .heightIn(min = 48.dp)
                .padding(start = 12.dp, end = 16.dp),
            contentAlignment = Alignment.Center,
        ) { PetitInterrupteur(choisie) }
    }
    // Même fermée : des types masqués ne doivent pas passer pour une absence de données.
    if (choisie) {
        TypesMasques(definition.classes.count { !affichage.montre(definition, it) }) {
            changer { it.avecClasses(definition, definition.classes, visible = true) }
        }
    }
    if (!ouverte) return
    Column(Modifier.padding(start = 32.dp, bottom = 8.dp)) {
        Legende(definition, affichage, fond, fondFonce, choisie && definition.classesCommutables, changer)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (definition.avertissement.isNotEmpty()) Detail(definition.avertissement)
            // La date du catalogue n'est pas toujours celle des données installées.
            if (couche.aJour) Detail(stringResource(R.string.facultative_date, dateLisible(definition.date)))
        }
    }
}

/** [commutables] : un interrupteur par classe. */
@Composable
private fun Legende(
    definition: CoucheFacultative,
    affichage: Affichage,
    fond: Color,
    fondFonce: Boolean,
    commutables: Boolean,
    changer: ((Affichage) -> Affichage) -> Unit,
) {
    for (classe in definition.classes) {
        val couleur = Color(classe.couleur(fondFonce))
        val ecran = LocalResources.current.displayMetrics
        val forme = remember(classe, fondFonce, ecran.density) {
            if (definition.geometrie == Geometrie.POINT && classe.motif != Motif.PLEIN) {
                dessinerForme(classe, fondFonce, ecran).asImageBitmap()
            } else {
                null
            }
        }
        val dessin: DrawScope.() -> Unit = {
            drawRect(fond)
            when (definition.geometrie) {
                Geometrie.LIGNE -> {
                    val largeur = 3.dp.toPx()
                    val tirets = classe.motif.tirets?.let { t -> PathEffect.dashPathEffect(FloatArray(t.size) { t[it] * largeur }) }
                    drawLine(couleur, Offset(0f, center.y), Offset(size.width, center.y), largeur, pathEffect = tirets)
                }
                Geometrie.SURFACE -> {
                    drawRect(couleur, alpha = 0.45f)
                    drawRect(couleur, style = Stroke(2.dp.toPx()))
                }
                Geometrie.POINT -> if (forme == null) {
                    drawCircle(couleur, radius = 6.dp.toPx())
                } else {
                    drawImage(forme, Offset(center.x - forme.width / 2, center.y - forme.height / 2))
                }
            }
        }
        if (commutables) {
            TypeLegende(
                classe.nom,
                visible = affichage.montre(definition, classe),
                changer = { choix -> changer { it.avecClasses(definition, listOf(classe), choix) } },
                dessin,
            )
        } else {
            LigneLegende(classe.nom, dessin)
        }
    }
}

/** « 2026-07-03 » devient « 3 juillet 2026 ». Une date illisible est montrée telle quelle. */
private fun dateLisible(date: String): String = try {
    LocalDate.parse(date).format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.CANADA_FRENCH))
} catch (_: DateTimeParseException) {
    date
}

@Composable
private fun SectionCouche(
    @StringRes titre: Int,
    @StringRes detail: Int,
    active: Boolean,
    basculer: (Boolean) -> Unit,
    masques: Int = 0,
    toutAfficher: () -> Unit = {},
    avertissements: List<String> = emptyList(),
    types: @Composable () -> Unit,
) = SectionCouche(stringResource(titre), stringResource(detail), active, basculer, masques, toutAfficher, avertissements, types)

/** Couche intégrée ou facultative : son interrupteur puis, si elle est active, sa légende et ses avertissements. */
@Composable
private fun SectionCouche(
    titre: String,
    detail: String,
    active: Boolean,
    basculer: (Boolean) -> Unit,
    masques: Int,
    toutAfficher: () -> Unit,
    avertissements: List<String>,
    types: @Composable () -> Unit,
) {
    Bascule(titre, detail, active, changer = basculer)
    if (!active) return
    TypesMasques(masques, toutAfficher)
    Column(Modifier.padding(bottom = 16.dp)) {
        types()
        if (avertissements.isNotEmpty()) {
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) { for (texte in avertissements) Detail(texte) }
        }
    }
}

/** Surface telle que la carte la montre, sur la couleur de la terre ou de l'imagerie. */
private fun surface(fond: Color, couleur: Color, opacite: Int, satellite: Boolean): DrawScope.() -> Unit = {
    drawRect(fond)
    drawRect(couleur, alpha = opaciteAffectation(opacite, satellite))
    drawRect(couleur, style = Stroke(2.dp.toPx()))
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
    libelle: String,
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
            libelle,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = with(MaterialTheme.colorScheme) { if (visible) onSurface else onSurfaceVariant },
        )
        // Plus petit que l'interrupteur de la couche, dont il dépend. Toute la ligne se touche.
        PetitInterrupteur(visible)
    }
}

@Composable
private fun PetitInterrupteur(active: Boolean) {
    Box(Modifier.size(38.dp, 24.dp), contentAlignment = Alignment.Center) {
        Switch(active, onCheckedChange = null, Modifier.requiredSize(52.dp, 32.dp).scale(0.7f))
    }
}

@Composable
private fun LigneLegende(@StringRes libelle: Int, dessin: DrawScope.() -> Unit) = LigneLegende(stringResource(libelle), dessin)

@Composable
private fun LigneLegende(libelle: String, dessin: DrawScope.() -> Unit) {
    Row(
        Modifier.heightIn(min = 36.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Canvas(Modifier.size(36.dp, 22.dp), dessin)
        Text(libelle, style = MaterialTheme.typography.bodyMedium)
    }
}
