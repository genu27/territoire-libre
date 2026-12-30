package ca.territoirelibre.app.carte

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import ca.territoirelibre.app.R
import ca.territoirelibre.app.points.FamilleIcones
import ca.territoirelibre.app.points.IconePoint
import ca.territoirelibre.app.points.ImageIcone

/** Dessin blanc sur un carré de couleur, pour une partie du menu sans icône de point qui lui convienne. */
internal class Embleme(@param:DrawableRes val dessin: Int, val argb: Int)

internal val EMBLEME_FAVORIS = Embleme(R.drawable.ic_etoile_pleine, 0xFF1B4B8F.toInt())
internal val EMBLEME_TERRITOIRE = Embleme(R.drawable.ic_zone, 0xFF2E6B4F.toInt())
internal val EMBLEME_CHEMINS = Embleme(R.drawable.ic_randonneur, FamilleIcones.ACCES.argb)
private val EMBLEME_AUTRES = Embleme(R.drawable.ic_couches, FamilleIcones.ACCES.argb)

/** Icône d'une famille du catalogue, selon l'`id` de son groupe, ou selon son titre si elle n'en a pas. */
private val ICONES = mapOf(
    "forets" to IconePoint.CONIFERE,
    "faune" to IconePoint.ORIGNAL,
    "mycologie" to IconePoint.CHAMPIGNONS,
    "fruits" to IconePoint.FRAMBOISES,
    "reseau" to IconePoint.RESEAU_CELLULAIRE,
    "Relief" to IconePoint.SOMMET,
)

internal fun iconeFamille(groupe: String?, titre: String) = ICONES[groupe ?: titre]

/** Partie du menu qui s'ouvre et se ferme. [cle] est enregistrée sur l'appareil : ne pas la renommer. */
internal class SectionMenu(
    val cle: String,
    val titre: String,
    val couches: List<CoucheMenu>,
    val icone: IconePoint? = null,
    val embleme: Embleme = EMBLEME_AUTRES,
) {
    val cleCadre get() = "$cle/couches"
}

/** Un titre par section, qui reste en haut tant que ses couches défilent, puis ses couches si elle est ouverte. */
internal fun LazyListScope.sections(
    sections: List<SectionMenu>,
    ouvertes: Set<String>,
    etat: LazyListState,
    basculer: (String) -> Unit,
    couches: @Composable (SectionMenu) -> Unit,
) {
    sections.forEachIndexed { rang, section ->
        val ouverte = section.cle in ouvertes
        stickyHeader(section.cle) {
            // Après une section ouverte, son cadre sépare déjà.
            TitreSection(section, ouverte, trait = rang > 0 && sections[rang - 1].cle !in ouvertes) {
                if (ouverte) etat.revenirAuTitre(section)
                basculer(section.cle)
            }
        }
        item(section.cleCadre) {
            AnimatedVisibility(ouverte, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Box(Modifier.padding(bottom = 12.dp)) { couches(section) }
            }
        }
    }
}

/** Une section fermée depuis son milieu garde son titre à l'écran, au lieu de laisser voir une autre partie du menu. */
private fun LazyListState.revenirAuTitre(section: SectionMenu) {
    val visibles = layoutInfo.visibleItemsInfo
    val titre = visibles.find { it.key == section.cle } ?: return
    val cadre = visibles.find { it.key == section.cleCadre } ?: return
    if (cadre.offset < titre.offset + titre.size) requestScrollToItem(titre.index)
}

@Composable
private fun TitreSection(section: SectionMenu, ouverte: Boolean, trait: Boolean, basculer: () -> Unit) {
    val rotation by animateFloatAsState(if (ouverte) 180f else 0f, label = "fleche")
    // Opaque : les couches passent dessous.
    Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        if (trait) HorizontalDivider(Modifier.padding(start = 48.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = basculer)
                .semantics {
                    heading()
                    // TalkBack annonce ainsi si la section est ouverte ou fermée.
                    val action = {
                        basculer()
                        true
                    }
                    if (ouverte) collapse(action = action) else expand(action = action)
                }
                .heightIn(min = 56.dp)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box {
                IconeSection(section)
                NombreActives(section.couches.count { it.active }, Modifier.align(Alignment.TopEnd).offset(6.dp, (-5).dp))
            }
            Text(section.titre, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Icon(
                painterResource(R.drawable.ic_deplier),
                contentDescription = null,
                Modifier.size(24.dp).rotate(rotation),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun IconeSection(section: SectionMenu) {
    if (section.icone != null) {
        ImageIcone(section.icone, section.icone.famille.argb, null)
        return
    }
    // Mêmes mesures et même contour blanc que les icônes des points.
    Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(30.dp)
                .background(Color(section.embleme.argb), RoundedCornerShape(9.dp))
                .border(1.7.dp, Color.White, RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(section.embleme.dessin), contentDescription = null, Modifier.size(20.dp), tint = Color.White) }
    }
}

/** Nombre de couches affichées, du même bleu que leurs interrupteurs. Rien si aucune ne l'est. */
@Composable
private fun NombreActives(nombre: Int, modifier: Modifier) {
    if (nombre == 0) return
    val description = pluralStringResource(R.plurals.couches_affichees, nombre, nombre)
    Box(
        modifier
            .background(MaterialTheme.colorScheme.surface, CircleShape)
            .padding(2.dp)
            .background(MaterialTheme.colorScheme.primary, CircleShape)
            .defaultMinSize(16.dp, 16.dp)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            nombre.toString(),
            Modifier.semantics { contentDescription = description },
            // Avec de gros caractères, il cacherait l'icône.
            fontSize = with(LocalDensity.current) { (11.dp * fontScale.coerceAtMost(1.3f)).toSp() },
            lineHeight = 1.2.em,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}
