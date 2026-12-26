package ca.territoirelibre.app.statut

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.parametres.LocalReglages
import ca.territoirelibre.app.points.coordonnees
import ca.territoirelibre.app.points.coordonneesACopier
import ca.territoirelibre.app.territoire.Lieu
import ca.territoirelibre.app.territoire.ProprieteMunicipale
import ca.territoirelibre.app.territoire.Vocation
import ca.territoirelibre.app.territoire.numeroLisible
import ca.territoirelibre.app.ui.Detail
import ca.territoirelibre.app.ui.Ligne
import ca.territoirelibre.app.ui.grandTexte

@Composable
internal fun Champs(contenu: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { contenu() }
}

/** Libellé à gauche et valeur à droite, ou l'un sous l'autre avec un grand texte. [couleur] : celle de la légende. */
@Composable
internal fun Champ(
    @StringRes libelle: Int,
    valeur: String,
    important: Boolean = false,
    couleur: Int? = null,
    modifier: Modifier = Modifier,
) = Champ(stringResource(libelle), valeur, important, couleur, modifier)

@Composable
internal fun Champ(
    libelle: String,
    valeur: String,
    important: Boolean = false,
    couleur: Int? = null,
    modifier: Modifier = Modifier,
) {
    val fusion = modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
    if (grandTexte()) {
        Column(fusion) {
            Detail(libelle)
            Valeur(valeur, important, couleur)
        }
    } else {
        Row(fusion, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.width(96.dp)) { Detail(libelle) }
            Box(Modifier.weight(1f)) { Valeur(valeur, important, couleur) }
        }
    }
}

@Composable
private fun Valeur(texte: String, important: Boolean, couleur: Int?) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (couleur != null) {
            val forme = RoundedCornerShape(3.dp)
            Box(
                Modifier
                    .size(14.dp)
                    .background(Color(couleur), forme)
                    .border(1.dp, MaterialTheme.colorScheme.outline, forme),
            )
        }
        Ligne(texte, important)
    }
}

/** Un toucher copie la valeur, pour l'envoyer à quelqu'un ou la chercher ailleurs. */
@Composable
internal fun ChampCoordonnees(@StringRes libelle: Int, latitude: Double, longitude: Double) = ChampCopiable(
    libelle,
    valeur = coordonnees(latitude, longitude, LocalReglages.current.coordonnees),
    aCopier = coordonneesACopier(latitude, longitude),
    action = R.string.coordonnees_copier,
    confirmation = R.string.coordonnees_copiees,
)

/** Le numéro permet de trouver les limites dans le cadastre, que sa licence interdit d'inclure ici. */
@Composable
internal fun ChampLots(propriete: ProprieteMunicipale) {
    val lots = propriete.lots.map {
        val numero = numeroLisible(it.numero)
        if (it.enPartie) stringResource(R.string.lot_en_partie, numero) else numero
    }.joinToString()
    val autres = propriete.autresLots
    ChampCopiable(
        if (propriete.lots.size > 1) R.string.champ_lots else R.string.champ_lot,
        valeur = if (autres > 0) pluralStringResource(R.plurals.lots_autres, autres, lots, autres) else lots,
        aCopier = propriete.lots.joinToString { it.numero },
        action = R.string.lots_copier,
        confirmation = R.string.lots_copies,
    )
}

@Composable
private fun ChampCopiable(
    @StringRes libelle: Int,
    valeur: String,
    aCopier: String,
    @StringRes action: Int,
    @StringRes confirmation: Int,
) {
    val contexte = LocalContext.current
    val etiquette = stringResource(libelle)
    val copie = stringResource(confirmation)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(action)) {
                contexte.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText(etiquette, aCopier))
                // Android 13 et les suivants confirment eux-mêmes la copie.
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    Toast.makeText(contexte, copie, Toast.LENGTH_SHORT).show()
                }
            }
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Champ(libelle, valeur, modifier = Modifier.weight(1f))
        Icon(
            painterResource(R.drawable.ic_copier),
            contentDescription = null,
            Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Près d'une limite, les deux noms : les contours inclus dans l'application sont simplifiés. */
@Composable
internal fun ChampMunicipalite(lieu: Lieu) {
    val premiere = lieu.municipalites.firstOrNull() ?: return
    val noms = lieu.municipalites.map { it.nom }.distinct()
    Champ(
        premiere.genre.libelle,
        if (noms.size == 1) noms[0] else stringResource(R.string.municipalite_limite, noms[0], noms[1]),
    )
}

@Composable
internal fun Affectations(lieu: Lieu) {
    for (affectation in lieu.affectations) {
        Champ(
            if (affectation.projetee) R.string.champ_vocation_projetee else R.string.champ_vocation,
            stringResource(affectation.vocation.libelle),
            important = affectation.vocation == Vocation.PROTECTION_STRICTE,
            couleur = affectation.vocation.couleur,
        )
        if (affectation.nom != null) {
            Champ(if (affectation.site) R.string.champ_site else R.string.champ_zone, affectation.nom)
        }
    }
}
