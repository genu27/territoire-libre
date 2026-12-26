package ca.territoirelibre.app.statut

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.position.niveauGps
import ca.territoirelibre.app.territoire.Lieu
import ca.territoirelibre.app.territoire.Statut
import ca.territoirelibre.app.territoire.couleurLieu
import ca.territoirelibre.app.territoire.surEau
import ca.territoirelibre.app.ui.Annonce
import ca.territoirelibre.app.ui.BoutonPrincipal
import ca.territoirelibre.app.ui.BoutonSecondaire
import ca.territoirelibre.app.ui.Boutons
import ca.territoirelibre.app.ui.CadreCarte
import ca.territoirelibre.app.ui.Detail
import ca.territoirelibre.app.ui.Titre
import kotlin.math.ceil

/**
 * Statut de la position, mis à jour en continu. Fermé, il ne dit que l'endroit et ce qui pourrait tromper;
 * un toucher montre ou cache le reste.
 */
@Composable
fun BandeauPosition(
    lieu: Lieu,
    latitude: Double,
    longitude: Double,
    /** Rayon d'erreur du GPS, en mètres. */
    precision: Float?,
    /** Âge d'une position qui n'est plus à jour. */
    minutes: Int?,
    deplie: Boolean,
    basculer: () -> Unit,
    /** Nul si le lieu n'a pas de contour à montrer. */
    voirEtendue: (() -> Unit)?,
    ouvrirInstallation: () -> Unit,
    ajouterPoint: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val libelle = if (deplie) R.string.statut_masquer_details else R.string.statut_afficher_details
    CadreCarte(modifier) {
        Column {
            // Une ancienne position ne dit plus sur quel terrain se trouve l'utilisateur.
            Entete(
                couleur = if (minutes == null) couleurLieu(lieu)?.let { Color(it) } else null,
                eau = minutes == null && surEau(lieu),
                gps = { IndicateurGps(niveauGps(precision, perimee = minutes != null)) },
                deplie = deplie,
                modifier = Modifier.clickable(onClickLabel = stringResource(libelle)) { basculer() },
            ) {
                if (minutes != null) Titre(stringResource(R.string.statut_ma_position_age, minutes))
                Annonce(Alignment.CenterHorizontally) { Resume(lieu, deplie) }
            }
            if (deplie) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (lieu.limiteProche) Detail(stringResource(R.string.statut_limite_proche_detail))
                    Champs {
                        ChampCoordonnees(
                            if (minutes == null) R.string.champ_coordonnees else R.string.champ_derniere_position,
                            latitude,
                            longitude,
                        )
                        ChampMunicipalite(lieu)
                        if (minutes == null && precision != null) {
                            Champ(R.string.champ_precision, stringResource(R.string.precision, ceil(precision).toInt()))
                        }
                        Affectations(lieu)
                    }
                    Boutons {
                        if (lieu.statut == Statut.NON_INSTALLE) {
                            BoutonSecondaire(R.drawable.ic_telechargement, R.string.carte_choisir, ouvrirInstallation)
                        } else if (voirEtendue != null) {
                            BoutonSecondaire(R.drawable.ic_etendue, R.string.statut_etendue, voirEtendue)
                        }
                        // L'endroit d'une position périmée n'est peut-être plus celui où se trouve l'utilisateur.
                        if (minutes == null) BoutonPrincipal(R.drawable.ic_ajouter, R.string.point_ajouter, ajouterPoint)
                    }
                    Avertissement()
                }
            }
        }
    }
}

/** Avant la première position. */
@Composable
fun BandeauRecherche(modifier: Modifier = Modifier) {
    CadreCarte(modifier) {
        Entete(couleur = null, gps = { IndicateurRecherche() }, deplie = null) {
            Text(
                stringResource(R.string.gps_recherche),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

/** Remplace le statut quand la position est trop vague pour en donner un. */
@Composable
fun BandeauImprecis(modifier: Modifier = Modifier) {
    CadreCarte(modifier) {
        Column {
            Text(
                stringResource(R.string.statut_imprecis),
                Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}
