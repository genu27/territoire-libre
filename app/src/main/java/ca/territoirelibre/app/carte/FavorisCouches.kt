package ca.territoirelibre.app.carte

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import ca.territoirelibre.app.R
import ca.territoirelibre.app.ui.Detail
import kotlin.math.abs
import kotlin.math.sign

/** Les voisines font place à la ligne glissée, en millisecondes. */
private const val DUREE_ECART = 120

/** Ajoute une couche à la fin des favoris, ou l'en retire. */
internal fun List<String>.epingler(id: String) = if (id in this) this - id else this + id

/** Place [id] au [rang] voulu. */
internal fun List<String>.deplacer(id: String, rang: Int) = (this - id).toMutableList().apply { add(rang.coerceIn(0, size), id) }

/** Rang où tomberait la ligne [depart], glissée de [decalage] : elle passe une voisine dès la moitié de sa hauteur. */
internal fun rangVise(hauteurs: List<Int>, depart: Int, decalage: Float): Int {
    val pas = sign(decalage).toInt()
    var rang = depart
    var reste = abs(decalage)
    while (pas != 0) {
        val hauteur = hauteurs.getOrNull(rang + pas) ?: break
        if (reste <= hauteur / 2f) break
        reste -= hauteur
        rang += pas
    }
    return rang
}

/** Donne aux favoris l'[ordre] vu à l'écran. Celui d'une couche désinstallée garde sa place, pour son retour. */
internal fun List<String>.ranger(ordre: List<String>): List<String> {
    val connus = ordre.filter { it in this }
    val suite = connus.iterator()
    return map { if (it in connus) suite.next() else it }
}

/** Page « Modifier » du menu : une étoile par couche, et une poignée pour ranger les favoris. */
@Composable
internal fun ModifierFavoris(
    favoris: List<CoucheMenu>,
    familles: List<SectionMenu>,
    ouvertes: Set<String>,
    basculer: (String) -> Unit,
    changer: ((List<String>) -> List<String>) -> Unit,
) {
    val defilement = rememberLazyListState()
    LazyColumn(state = defilement, contentPadding = MARGES_MENU) {
        // Toujours ouverts ici : c'est pour les ranger qu'on ouvre cette page.
        item("favoris") {
            if (favoris.isEmpty()) {
                Detail(stringResource(R.string.favoris_aide))
            } else {
                TitreFamille(stringResource(R.string.favoris_titre))
                FavorisARanger(favoris, changer)
            }
            Spacer(Modifier.height(8.dp))
        }
        sections(familles, ouvertes, defilement, basculer) { section ->
            CadreCouches {
                section.couches.forEachIndexed { rang, couche ->
                    if (rang > 0) HorizontalDivider(Modifier.padding(horizontal = 12.dp))
                    key(couche.id) { LigneAEpingler(couche, favori = false, changer) }
                }
            }
        }
    }
}

@Composable
private fun FavorisARanger(favoris: List<CoucheMenu>, changer: ((List<String>) -> List<String>) -> Unit) {
    val enregistre = favoris.map { it.id }
    // Le nouvel ordre se voit dès que le doigt se lève, sans attendre l'enregistrement.
    var ordre by remember(enregistre) { mutableStateOf(enregistre) }
    // Pendant le geste, les lignes sont seulement dessinées ailleurs : en déplacer une vraiment couperait le geste.
    var saisie by remember { mutableStateOf<String?>(null) }
    var decalage by remember { mutableFloatStateOf(0f) }
    val hauteurs = remember { mutableStateMapOf<String, Int>() }
    val rangees = ordre.map { hauteurs[it] ?: 0 }
    val depart = ordre.indexOf(saisie)
    val vise by remember(rangees, depart) { derivedStateOf { if (depart < 0) -1 else rangVise(rangees, depart, decalage) } }

    CadreCouches {
        for ((rang, id) in ordre.withIndex()) {
            val couche = favoris.find { it.id == id } ?: continue
            key(id) {
                val levee = rang == depart
                val ecart by animateFloatAsState(
                    when {
                        depart < 0 || levee -> 0
                        rang in (depart + 1)..vise -> -rangees[depart]
                        rang in vise..<depart -> rangees[depart]
                        else -> 0
                    }.toFloat(),
                    // Au lâcher, chaque ligne est déjà à sa nouvelle place.
                    if (depart < 0) snap() else tween(DUREE_ECART),
                    label = "ecart",
                )
                Column(
                    Modifier
                        .zIndex(if (levee) 1f else 0f)
                        .onSizeChanged { hauteurs[id] = it.height }
                        .graphicsLayer {
                            // Lu seulement au dessin. La ligne ne sort pas du cadre.
                            translationY = if (levee) {
                                decalage.coerceIn(-rangees.take(rang).sum().toFloat(), rangees.drop(rang + 1).sum().toFloat())
                            } else {
                                ecart
                            }
                        }
                        .then(
                            if (levee) {
                                Modifier
                                    .shadow(6.dp, MaterialTheme.shapes.medium)
                                    .background(MaterialTheme.colorScheme.surface)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    if (rang > 0) HorizontalDivider(Modifier.padding(horizontal = 12.dp))
                    LigneAEpingler(couche, favori = true, changer) {
                        val nom = stringResource(R.string.favoris_deplacer, couche.titre)
                        val monter = stringResource(R.string.favoris_monter)
                        val descendre = stringResource(R.string.favoris_descendre)
                        fun action(texte: String, vers: Int) = CustomAccessibilityAction(texte) {
                            val suite = ordre.deplacer(id, vers)
                            changer { it.ranger(suite) }
                            true
                        }
                        Box(
                            Modifier
                                .size(48.dp)
                                .draggable(
                                    rememberDraggableState { decalage += it },
                                    Orientation.Vertical,
                                    startDragImmediately = true,
                                    onDragStarted = {
                                        decalage = 0f
                                        saisie = id
                                    },
                                    onDragStopped = {
                                        val suite = if (vise < 0) ordre else ordre.deplacer(id, vise)
                                        ordre = suite
                                        saisie = null
                                        decalage = 0f
                                        changer { it.ranger(suite) }
                                    },
                                )
                                .semantics {
                                    contentDescription = nom
                                    customActions = listOfNotNull(
                                        action(monter, rang - 1).takeIf { rang > 0 },
                                        action(descendre, rang + 1).takeIf { rang < ordre.lastIndex },
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_poignee),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LigneAEpingler(
    couche: CoucheMenu,
    favori: Boolean,
    changer: ((List<String>) -> List<String>) -> Unit,
    poignee: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NomCouche(couche, Modifier.weight(1f).padding(vertical = 6.dp))
        Etoile(couche, favori, changer)
        poignee()
    }
}

/** Pleine ou vide : la couleur n'est pas le seul signe. */
@Composable
internal fun Etoile(couche: CoucheMenu, favori: Boolean, changer: ((List<String>) -> List<String>) -> Unit) {
    IconToggleButton(favori, onCheckedChange = { changer { it.epingler(couche.id) } }) {
        Icon(
            painterResource(if (favori) R.drawable.ic_etoile_pleine else R.drawable.ic_etoile),
            stringResource(R.string.favoris_etoile, couche.titre),
            tint = with(MaterialTheme.colorScheme) { if (favori) primary else onSurfaceVariant },
        )
    }
}

@Composable
internal fun CadreCouches(contenu: @Composable () -> Unit) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)) {
        Column { contenu() }
    }
}
