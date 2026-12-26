package ca.territoirelibre.app.points

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.position.longueur
import ca.territoirelibre.app.ui.CadreCarte
import ca.territoirelibre.app.ui.superficie

/** Guide le dessin d'une zone, coin par coin. Rien n'est enregistré avant [enregistrer]. */
@Composable
fun PanneauDessin(
    dessin: Dessin,
    /** État provisoire pendant qu'un coin glisse. Lu ici seulement : il change à chaque mouvement du doigt. */
    glisse: () -> Dessin?,
    changer: (Dessin) -> Unit,
    abandonner: () -> Unit,
    enregistrer: () -> Unit,
    /** Faux pendant l'enregistrement. */
    actif: Boolean,
) {
    val montre = glisse() ?: dessin
    val croise = remember(montre.coins) { montre.croise }
    CadreCarte {
        Column {
            Column(
                Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    stringResource(if (dessin.zone == 0L) R.string.zone_nouvelle else R.string.zone_modifier_contour),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(
                        when {
                            dessin.choisi != null -> R.string.dessin_aide_choisi
                            dessin.ferme -> R.string.dessin_aide_ferme
                            dessin.coins.isEmpty() -> R.string.dessin_aide_debut
                            dessin.coins.size < 3 -> R.string.dessin_aide_suite
                            else -> R.string.dessin_aide_fermer
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                val forme = montre.forme
                if (croise) {
                    Text(
                        stringResource(R.string.dessin_croise),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (forme != null) {
                    Mesures(forme)
                }
            }
            FlowRow(Modifier.fillMaxWidth().padding(end = 8.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = abandonner, enabled = actif) { Text(stringResource(R.string.dessin_abandonner)) }
                if (dessin.modifie) {
                    TextButton(onClick = { changer(dessin.defaire()) }, enabled = actif) {
                        Text(stringResource(R.string.dessin_defaire))
                    }
                }
                if (dessin.choisi != null) {
                    TextButton(
                        onClick = { changer(dessin.supprimerCoin()) },
                        enabled = actif && dessin.peutSupprimerCoin,
                    ) { Text(stringResource(R.string.dessin_supprimer_coin)) }
                } else if (dessin.peutFermer) {
                    TextButton(onClick = { changer(dessin.fermer()) }, enabled = actif) {
                        Text(stringResource(R.string.dessin_fermer))
                    }
                } else if (dessin.ferme) {
                    TextButton(onClick = enregistrer, enabled = actif && !croise && dessin.forme != null) {
                        Text(stringResource(if (dessin.zone == 0L) R.string.dessin_continuer else R.string.enregistrer))
                    }
                }
            }
        }
    }
}

/** Exemple : « 42,3 ha · périmètre de 2,7 km ». */
@Composable
fun Mesures(forme: Forme) {
    Text(
        stringResource(
            R.string.zone_mesures,
            superficie(remember(forme) { superficie(forme) }),
            longueur(remember(forme) { perimetre(forme) }),
        ),
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
fun DialogueAbandon(nouvelle: Boolean, fermer: () -> Unit, abandonner: () -> Unit) {
    AlertDialog(
        onDismissRequest = fermer,
        title = { Text(stringResource(R.string.dessin_abandonner_titre)) },
        text = {
            Text(
                stringResource(
                    if (nouvelle) R.string.dessin_abandonner_nouvelle else R.string.dessin_abandonner_modification,
                ),
            )
        },
        confirmButton = {
            TextButton(onClick = abandonner) {
                Text(stringResource(R.string.dessin_abandonner), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = fermer) { Text(stringResource(R.string.dessin_poursuivre)) } },
    )
}
