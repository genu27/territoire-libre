package ca.territoirelibre.app.statut

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.carte.Vocation

/** Statut de la position, mis à jour en continu. Un toucher montre ou cache les détails. */
@Composable
fun BandeauPosition(
    lieu: Lieu,
    /** Âge d'une position qui n'est plus à jour. */
    minutes: Int?,
    ouvrirInstallation: () -> Unit,
    ajouterPoint: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var deplie by rememberSaveable { mutableStateOf(false) }
    val libelle = if (deplie) R.string.statut_masquer_details else R.string.statut_afficher_details
    Cadre(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(libelle)) { deplie = !deplie }
                .heightIn(min = 48.dp)
                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Titre(
                    if (minutes == null) {
                        stringResource(R.string.statut_ma_position)
                    } else {
                        stringResource(R.string.statut_ma_position_perimee, minutes)
                    },
                )
                Description(lieu, details = deplie)
            }
            Icon(
                painterResource(R.drawable.ic_deplier),
                contentDescription = null,
                Modifier.align(Alignment.CenterVertically).rotate(if (deplie) 180f else 0f),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // L'endroit d'une position périmée n'est peut-être plus celui où se trouve l'utilisateur.
        val installer = lieu.statut == Statut.NON_INSTALLE
        if (deplie && (installer || minutes == null)) {
            Actions {
                if (installer) TextButton(onClick = ouvrirInstallation) { Text(stringResource(R.string.carte_choisir)) }
                if (minutes == null) TextButton(onClick = ajouterPoint) { Text(stringResource(R.string.point_ajouter)) }
            }
        }
    }
}

/** Remplace le statut quand la position est trop vague pour en donner un. */
@Composable
fun BandeauImprecis(modifier: Modifier = Modifier) {
    Cadre(modifier) {
        Text(
            stringResource(R.string.statut_imprecis),
            Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

/**
 * Tout ce que les données disent de l'endroit touché sur la carte ou d'un point d'intérêt.
 * [entete] décrit l'endroit, [mesure] le situe par rapport à la position et [actions] sont les boutons qui lui sont propres.
 */
@Composable
fun FicheEndroit(
    lieu: Lieu,
    ouvrirInstallation: () -> Unit,
    fermer: () -> Unit,
    modifier: Modifier = Modifier,
    entete: @Composable () -> Unit,
    mesure: @Composable () -> Unit,
    actions: @Composable () -> Unit,
) {
    Cadre(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Annonce(entete)
            // Change à chaque position reçue : TalkBack l'annoncerait sans arrêt.
            mesure()
            Annonce { Description(lieu, details = true) }
        }
        Actions {
            TextButton(onClick = fermer) { Text(stringResource(R.string.fermer)) }
            if (lieu.statut == Statut.NON_INSTALLE) {
                TextButton(onClick = ouvrirInstallation) { Text(stringResource(R.string.carte_choisir)) }
            }
            actions()
        }
    }
}

/** TalkBack lit [contenu] quand il change. */
@Composable
private fun Annonce(contenu: @Composable () -> Unit) {
    Column(
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) { contenu() }
}

@Composable
private fun Cadre(modifier: Modifier, contenu: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) { Column { contenu() } }
}

@Composable
private fun Actions(boutons: @Composable () -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(end = 8.dp), horizontalArrangement = Arrangement.End) { boutons() }
}

/** Surtitre qui dit de quel endroit on donne le statut. */
@Composable
fun Titre(texte: String) {
    Text(
        texte,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Description(lieu: Lieu, details: Boolean) {
    for (territoire in lieu.territoires) {
        Principal(nomComplet(territoire))
        if (territoire.saumonSeulement) {
            Ligne(stringResource(R.string.statut_saumon), important = true)
        } else if (details && territoire.droits.isNotEmpty()) {
            Ligne(stringResource(R.string.statut_droits, territoire.droits.map { stringResource(it.libelle) }.joinToString()))
        }
    }
    lieu.statutAffiche?.let { Principal(stringResource(it.libelle)) }
    if (lieu.limiteProche) {
        Ligne(stringResource(R.string.statut_limite_proche), important = true)
        if (details) Detail(stringResource(R.string.statut_limite_proche_detail))
    }
    for (affectation in lieu.affectations) {
        val vocation = stringResource(affectation.vocation.libelle)
        Ligne(
            stringResource(
                if (affectation.projetee) R.string.statut_vocation_projetee else R.string.statut_vocation,
                vocation,
            ),
            important = affectation.vocation == Vocation.PROTECTION_STRICTE,
        )
        if (details && affectation.nom != null) {
            Detail(stringResource(if (affectation.site) R.string.statut_site else R.string.statut_zone, affectation.nom))
        }
    }
    if (details) Detail(stringResource(R.string.statut_avertissement))
}

@Composable
private fun nomComplet(territoire: Territoire): String {
    val categorie = stringResource(territoire.categorie?.libelle ?: R.string.territoires_autre)
    val nom = territoire.nom ?: return categorie
    return if (nomSuffit(nom, categorie)) nom else stringResource(R.string.statut_territoire, categorie, nom)
}

@Composable
private fun Principal(texte: String) = Text(texte, style = MaterialTheme.typography.titleMedium)

@Composable
private fun Ligne(texte: String, important: Boolean = false) {
    Text(
        texte,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (important) FontWeight.Bold else null,
    )
}

@Composable
private fun Detail(texte: String) {
    Text(
        texte,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
