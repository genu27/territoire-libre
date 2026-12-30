package ca.territoirelibre.app.carte

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.donnees.CoucheInstallee
import ca.territoirelibre.app.parametres.Affichage
import ca.territoirelibre.app.parametres.SECTION_FAVORIS
import ca.territoirelibre.app.ui.Choix
import ca.territoirelibre.app.ui.Detail
import ca.territoirelibre.app.ui.DialogueMethode
import ca.territoirelibre.app.ui.nomEtLatin

/** Au-delà, les choix côte à côte n'ont plus la place d'écrire leur nom. */
private const val POLICE_LARGE = 1.3f

internal val MARGES_MENU = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)

/**
 * Menu des couches : une ligne par couche, dans des sections qui s'ouvrent et se ferment. Toucher une ligne ouvre la page de la couche, avec sa légende.
 * La carte reste visible derrière, pour voir l'effet de chaque choix.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanneauCouches(
    affichage: Affichage,
    satelliteInstalle: Boolean,
    apercuManquant: Boolean,
    municipalManquant: Boolean,
    facultatives: List<CoucheInstallee>,
    sombre: Boolean,
    /** Couches épinglées, dans l'ordre choisi. Celles qui ne sont plus installées sont ignorées. */
    favoris: List<String>,
    /** Lues à l'ouverture du menu, puis tenues ici : une section s'ouvre sans attendre l'enregistrement. */
    sectionsOuvertes: Set<String>,
    changer: ((Affichage) -> Affichage) -> Unit,
    changerFavoris: ((List<String>) -> List<String>) -> Unit,
    retenirSections: (Set<String>) -> Unit,
    ouvrirInstallation: () -> Unit,
    ouvrirFacultatives: () -> Unit,
    fermer: () -> Unit,
) {
    val satellite = affichage.satellite && satelliteInstalle
    val legende = LegendeCouches(affichage, sombre, satellite, changer)
    val couleurs = listOf(legende.statut(apercuManquant), legende.affectation())
    // Les couches incluses suivent celles du territoire. Les autres se rangent sous le titre donné par le catalogue.
    val (incluses, choisies) = facultatives.partition { it.definition.incluse }
    val toutes = buildList {
        add(
            SectionMenu(
                "territoire",
                stringResource(R.string.couches_famille_territoire),
                listOf(legende.territoires(), legende.municipal(municipalManquant)) + incluses.map { legende.facultative(it) },
                embleme = EMBLEME_TERRITOIRE,
            ),
        )
        val autres = stringResource(R.string.couches_famille_autres)
        // Celles sans famille viennent en dernier.
        val parFamille = choisies.sortedBy { it.definition.famille == null }.groupBy { it.definition.famille ?: autres }
        // Même titre que dans le catalogue : les chemins et les sentiers facultatifs suivent.
        val chemins = stringResource(R.string.couches_famille_chemins)
        add(
            SectionMenu(
                "chemins",
                chemins,
                listOf(legende.sentiers()) + parFamille[chemins].orEmpty().map { legende.facultative(it) },
                embleme = EMBLEME_CHEMINS,
            ),
        )
        for ((famille, couches) in parFamille - chemins) {
            val icone = iconeFamille(couches.first().definition.groupe?.id, famille)
            // Le deux-points évite toute confusion avec les sections intégrées.
            add(SectionMenu(":$famille", famille, couches.map { legende.facultative(it) }, icone))
        }
    }
    val parId = toutes.flatMap { it.couches }.associateBy { it.id }
    val epinglees = favoris.mapNotNull { parId[it] }
    // Une seule ligne par couche : un favori quitte sa famille.
    val familles = toutes
        .map { SectionMenu(it.cle, it.titre, it.couches - epinglees.toSet(), it.icone, it.embleme) }
        .filter { it.couches.isNotEmpty() }
    var ouvertes by remember { mutableStateOf(sectionsOuvertes) }
    val basculer = { cle: String ->
        ouvertes = if (cle in ouvertes) ouvertes - cle else ouvertes + cle
        retenirSections(ouvertes)
    }
    var ouverte by rememberSaveable { mutableStateOf<String?>(null) }
    var expliquee by rememberSaveable { mutableStateOf<String?>(null) }
    var modification by rememberSaveable { mutableStateOf(false) }
    val titreFavoris = stringResource(R.string.favoris_titre)
    // Hors de la page du menu, pour y revenir au même endroit.
    val defilement = rememberLazyListState()
    ModalBottomSheet(
        onDismissRequest = fermer,
        containerColor = MaterialTheme.colorScheme.surface,
        scrimColor = Color.Transparent,
        tonalElevation = 0.dp,
    ) {
        val page = couleurs.find { it.id == ouverte } ?: parId[ouverte]
        if (page != null) {
            BackHandler { ouverte = null }
            PageCouche(
                page,
                actions = {
                    if (page !in couleurs) {
                        Etoile(page, page in epinglees, changerFavoris)
                        Interrupteur(page, Modifier.padding(horizontal = 12.dp))
                    }
                },
                expliquer = { expliquee = page.id },
            ) { ouverte = null }
        } else if (modification) {
            BackHandler { modification = false }
            Entete(R.string.couches_termine) { modification = false }
            ModifierFavoris(epinglees, familles, ouvertes, basculer, changerFavoris)
        } else {
            Entete(R.string.modifier) { modification = true }
            LazyColumn(state = defilement, contentPadding = MARGES_MENU) {
                item("carte") {
                    TitreFamille(stringResource(R.string.couches_type))
                    ChoixCompact(
                        listOf(
                            Option(R.string.couches_standard, !satellite) { changer { it.copy(satellite = false) } },
                            Option(R.string.couches_satellite, satellite, satelliteInstalle) { changer { it.copy(satellite = true) } },
                        ),
                    )
                    if (!satelliteInstalle) {
                        Detail(stringResource(R.string.couches_satellite_absent))
                        TextButton(onClick = ouvrirInstallation) { Text(stringResource(R.string.carte_choisir)) }
                    }
                }
                item("couleurs") {
                    TitreFamille(stringResource(R.string.couches_couleurs))
                    ChoixCompact(
                        listOf(
                            Option(R.string.couches_couleurs_statut, affichage.statut) { changer { it.avecStatut(true) } },
                            Option(R.string.couches_couleurs_affectation, affichage.affectation) { changer { it.avecAffectation(true) } },
                            Option(R.string.couches_couleurs_aucune, !affichage.statut && !affichage.affectation) {
                                changer { it.avecStatut(false).avecAffectation(false) }
                            },
                        ),
                    )
                    couleurs.find { it.active }?.let { couche ->
                        Spacer(Modifier.height(8.dp))
                        Carte(listOf(couche), avecInterrupteur = false, expliquer = { expliquee = it }) { ouverte = it }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                val favorites = SectionMenu(SECTION_FAVORIS, titreFavoris, epinglees, embleme = EMBLEME_FAVORIS)
                sections(listOf(favorites).filter { it.couches.isNotEmpty() } + familles, ouvertes, defilement, basculer) { section ->
                    Carte(section.couches, avecInterrupteur = true, expliquer = { expliquee = it }) { ouverte = it }
                }
                item("ajouter") {
                    TextButton(onClick = ouvrirFacultatives, Modifier.padding(top = 8.dp)) {
                        Text(stringResource(R.string.couches_ajouter))
                    }
                }
            }
        }
    }
    (couleurs + parId.values).find { it.id == expliquee }?.let { couche ->
        couche.methode?.let { DialogueMethode(couche.titre, it) { expliquee = null } }
    }
}

/** « ? » discret après le nom. La zone à toucher, bien plus grande, déborde sans agrandir la ligne. */
@Composable
private fun Aide(couche: CoucheMenu, expliquer: () -> Unit) {
    Box(Modifier.size(30.dp, 20.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.requiredSize(46.dp).clip(CircleShape).clickable(role = Role.Button, onClick = expliquer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_aide),
                stringResource(R.string.couches_methode, couche.titre),
                Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            )
        }
    }
}

/** Hors de la partie qui défile : « Terminé » reste à portée. */
@Composable
private fun Entete(@StringRes libelle: Int, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.couches_titre),
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        TextButton(onClick = action) { Text(stringResource(libelle)) }
    }
}

@Composable
internal fun TitreFamille(texte: String) = Text(
    texte,
    Modifier.padding(top = 16.dp, bottom = 8.dp).semantics { heading() },
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.primary,
)

private class Option(@param:StringRes val libelle: Int, val choisie: Boolean, val permise: Boolean = true, val choisir: () -> Unit)

/** Choix côte à côte, ou l'un sous l'autre avec de gros caractères. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoixCompact(options: List<Option>) {
    if (LocalDensity.current.fontScale > POLICE_LARGE) {
        Column(Modifier.selectableGroup()) {
            for (option in options) {
                Choix(stringResource(option.libelle), option.choisie, option.permise, marge = 0.dp, choisir = option.choisir)
            }
        }
        return
    }
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { rang, option ->
            SegmentedButton(
                selected = option.choisie,
                onClick = option.choisir,
                shape = SegmentedButtonDefaults.itemShape(rang, options.size),
                enabled = option.permise,
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                    activeContentColor = MaterialTheme.colorScheme.onSurface,
                ),
                // Sans crochet : il ferait bouger le texte à chaque choix.
                icon = {},
            ) { Text(stringResource(option.libelle), maxLines = 1) }
        }
    }
}

@Composable
private fun Carte(couches: List<CoucheMenu>, avecInterrupteur: Boolean, expliquer: (String) -> Unit, ouvrir: (String) -> Unit) {
    CadreCouches {
        couches.forEachIndexed { rang, couche ->
            if (rang > 0) HorizontalDivider(Modifier.padding(horizontal = 12.dp))
            key(couche.id) { LigneCouche(couche, avecInterrupteur, { expliquer(couche.id) }) { ouvrir(couche.id) } }
        }
    }
}

/** Trois zones à toucher : la ligne ouvre la page, « ? » explique le calcul, l'interrupteur affiche ou cache la couche. */
@Composable
private fun LigneCouche(couche: CoucheMenu, avecInterrupteur: Boolean, expliquer: () -> Unit, ouvrir: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .clickable(onClickLabel = stringResource(R.string.couches_ouvrir), role = Role.Button, onClick = ouvrir)
                .heightIn(min = 52.dp)
                .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NomCouche(couche, Modifier.weight(1f), expliquer) {
                // Dès le menu : des types masqués ne doivent pas passer pour une absence de données.
                if (couche.active && couche.masques > 0) {
                    Detail(pluralStringResource(R.plurals.couches_masquees, couche.masques, couche.masques))
                }
                if (couche.alerte != null) Detail(couche.alerte)
            }
            Icon(
                painterResource(R.drawable.ic_deplier),
                contentDescription = null,
                Modifier.size(20.dp).rotate(-90f),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (avecInterrupteur) {
            VerticalDivider(Modifier.padding(vertical = 14.dp))
            Interrupteur(couche, Modifier.fillMaxHeight().padding(horizontal = 12.dp))
        }
    }
}

/** Couleurs et nom de la couche, suivis de [suite]. [expliquer] : ce que fait le « ? », absent si les données sont reprises telles quelles. */
@Composable
internal fun NomCouche(
    couche: CoucheMenu,
    modifier: Modifier,
    expliquer: (() -> Unit)? = null,
    suite: @Composable () -> Unit = {},
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Pastille(couche)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(couche.titre, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyLarge)
                if (expliquer != null && couche.methode != null) Aide(couche, expliquer)
            }
            if (couche.latin.isNotEmpty()) {
                Text(
                    "(${couche.latin})",
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            suite()
        }
    }
}

@Composable
private fun Interrupteur(couche: CoucheMenu, modifier: Modifier) {
    Box(
        Modifier
            .toggleable(couche.active, role = Role.Switch, onValueChange = couche.basculer)
            .semantics { contentDescription = couche.titre }
            .heightIn(min = 48.dp)
            .then(modifier),
        contentAlignment = Alignment.Center,
    ) { PetitInterrupteur(couche.active) }
}

/** La légende réduite à un petit carré, où chaque type a sa bande. TalkBack l'ignore : la page de la couche nomme chaque type. */
@Composable
private fun Pastille(couche: CoucheMenu) {
    val types = couche.types.filter { it.enPastille }
    val cadre = Modifier.size(26.dp).clip(RoundedCornerShape(7.dp))
    if (couche.enLignes) {
        Column(cadre) { for (type in types) Bande(type, couche.active, Modifier.weight(1f).fillMaxWidth()) }
    } else {
        Row(cadre) { for (type in types) Bande(type, couche.active, Modifier.weight(1f).fillMaxHeight()) }
    }
}

/** Le milieu du dessin de la légende, sans le réduire. */
@Composable
private fun Bande(type: TypeCouche, active: Boolean, modifier: Modifier) {
    Canvas(modifier.clipToBounds().alpha(if (active && type.visible) 1f else 0.35f)) {
        inset((size.width - 36.dp.toPx()) / 2, (size.height - 26.dp.toPx()) / 2) { type.dessin(this) }
    }
}

@Composable
private fun PageCouche(couche: CoucheMenu, actions: @Composable () -> Unit, expliquer: () -> Unit, retour: () -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = retour) { Icon(painterResource(R.drawable.ic_retour), stringResource(R.string.retour)) }
            Text(
                nomEtLatin(couche.titre, couche.latin),
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            actions()
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { Detail(couche.detail) }
        if (couche.active) TypesMasques(couche.masques, couche.toutAfficher)
        for (type in couche.types) LigneType(type, couche.active)
        if (couche.methode != null) {
            OutlinedButton(onClick = expliquer, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Icon(painterResource(R.drawable.ic_aide), contentDescription = null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.couches_methode_bouton))
            }
        }
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { for (texte in listOfNotNull(couche.alerte) + couche.notes) Detail(texte) }
    }
}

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

/** Ligne de légende. Son petit interrupteur montre ou cache ce type sur la carte. Il ne sert à rien si la couche est cachée. */
@Composable
private fun LigneType(type: TypeCouche, active: Boolean) {
    val claire = active && type.visible
    Row(
        Modifier
            .fillMaxWidth()
            .then(
                if (type.changer == null) {
                    Modifier
                } else {
                    Modifier.toggleable(type.visible, enabled = active, role = Role.Switch, onValueChange = type.changer)
                },
            )
            .heightIn(min = if (type.changer == null) 36.dp else 48.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Canvas(Modifier.size(36.dp, 22.dp).alpha(if (claire) 1f else 0.35f), type.dessin)
        Text(
            type.libelle,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = with(MaterialTheme.colorScheme) { if (claire) onSurface else onSurfaceVariant },
        )
        if (type.changer != null) PetitInterrupteur(type.visible, active)
    }
}

@Composable
private fun PetitInterrupteur(active: Boolean, permis: Boolean = true) {
    Box(Modifier.size(38.dp, 24.dp), contentAlignment = Alignment.Center) {
        Switch(active, onCheckedChange = null, Modifier.requiredSize(52.dp, 32.dp).scale(0.7f), enabled = permis)
    }
}
