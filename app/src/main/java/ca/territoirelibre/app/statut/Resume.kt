package ca.territoirelibre.app.statut

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.territoire.Lieu
import ca.territoirelibre.app.territoire.Statut
import ca.territoirelibre.app.territoire.Territoire
import ca.territoirelibre.app.territoire.Vocation
import ca.territoirelibre.app.territoire.nomSuffit
import ca.territoirelibre.app.territoire.surEau
import ca.territoirelibre.app.ui.Ligne
import ca.territoirelibre.app.ui.Principal
import ca.territoirelibre.app.ui.TexteCentre
import ca.territoirelibre.app.ui.fondPourBlanc

/**
 * À gauche, l'arbre dit par sa [couleur] sur quel terrain on est, gris si elle est nulle. Une autre [icone] le remplace
 * sur l'eau, sur un sentier ou pour une montagne. À droite, le GPS dit si on peut s'y fier. [deplie] est nul s'il n'y a rien à déplier.
 */
@Composable
internal fun Entete(
    couleur: Color?,
    gps: @Composable () -> Unit,
    deplie: Boolean?,
    modifier: Modifier = Modifier,
    @DrawableRes icone: Int = R.drawable.ic_arbre,
    texte: @Composable () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Les deux côtés ont la même largeur, marge comprise, pour que le texte soit au centre du bandeau.
        Box(Modifier.width(60.dp)) {
            // L'icône est blanche avec les deux thèmes.
            val fond = fondPourBlanc(couleur ?: Color(0xFF6C757D))
            Box(Modifier.size(32.dp).background(fond, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                Icon(painterResource(icone), contentDescription = null, tint = Color.White)
            }
        }
        TexteCentre(Modifier.weight(1f), texte)
        Row(
            Modifier.width(56.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            gps()
            if (deplie != null) {
                Icon(
                    painterResource(R.drawable.ic_deplier),
                    contentDescription = null,
                    Modifier.size(24.dp).rotate(if (deplie) 180f else 0f),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@DrawableRes
internal fun iconeLieu(lieu: Lieu) = when {
    lieu.sentier != null -> R.drawable.ic_randonneur
    surEau(lieu) -> R.drawable.ic_poisson
    else -> R.drawable.ic_arbre
}

/**
 * L'endroit, et seulement les avertissements sans lesquels il pourrait être mal compris. [sousUnNom] : vrai si un nom
 * est déjà écrit au-dessus, le statut venant alors en second.
 */
@Composable
internal fun Resume(lieu: Lieu, deplie: Boolean, nomEau: String? = lieu.nomEau, sousUnNom: Boolean = false) {
    // Dans une zec, c'est d'abord le terrain privé qui compte pour la personne qui s'y trouve.
    val prive = lieu.statut == Statut.PRIVE && lieu.nomEau == null
    if (lieu.sentier != null) Nom(lieu.sentier, sousUnNom)
    if (nomEau != null) Principal(nomEau)
    // Un ruisseau peut traverser un terrain privé : il n'en cache pas le statut.
    if (lieu.ruisseau != null) Nom(lieu.ruisseau, lieu.sentier != null)
    val secondaire = sousUnNom || lieu.nomEau != null || lieu.ruisseau != null || lieu.sentier != null
    if (prive) Nom(stringResource(Statut.PRIVE.libelle), secondaire)
    for (territoire in lieu.territoires) {
        Nom(nomComplet(territoire), prive || secondaire)
        if (territoire.saumonSeulement) Ligne(stringResource(R.string.statut_saumon), important = true)
    }
    if (!prive) lieu.statutAffiche?.let { Nom(stringResource(it.libelle), secondaire) }
    if (lieu.limiteProche) Ligne(stringResource(R.string.statut_limite_proche), important = true)
    // Les détails la donnent aussi.
    if (!deplie && lieu.affectations.any { it.vocation == Vocation.PROTECTION_STRICTE && !it.projetee }) {
        Ligne(stringResource(Vocation.PROTECTION_STRICTE.libelle), important = true)
    }
}

@Composable
private fun nomComplet(territoire: Territoire): String {
    val categorie = stringResource(territoire.categorie?.libelle ?: R.string.territoires_autre)
    val nom = territoire.nom ?: return categorie
    return if (nomSuffit(nom, categorie)) nom else stringResource(R.string.statut_territoire, categorie, nom)
}

@Composable
private fun Nom(texte: String, secondaire: Boolean) = if (secondaire) Ligne(texte) else Principal(texte)

@Composable
internal fun Avertissement() {
    Text(
        stringResource(R.string.statut_avertissement),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
