package ca.territoirelibre.app.donnees

import android.database.SQLException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.ui.Detail
import ca.territoirelibre.app.ui.PageSecondaire
import ca.territoirelibre.app.ui.taille
import kotlinx.coroutines.launch
import java.io.IOException

/** Régions installées, espace qu'elles occupent et retrait. */
@Composable
fun EcranCartesInstallees(installation: Installation, retour: () -> Unit) {
    val portee = rememberCoroutineScope()
    val installes by installation.installes.collectAsState(null)
    val etat by installation.etat.collectAsState(null)
    val manifeste by produceState<Manifeste?>(null) { value = installation.manifesteEnregistre() }
    val occupe by produceState<Long?>(null, installes) { value = installation.espaceOccupe() }
    var aRetirer by rememberSaveable { mutableStateOf<Int?>(null) }
    var enCours by remember { mutableStateOf<Int?>(null) }
    var echec by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(installation) { installation.ouvrir() }

    PageSecondaire(stringResource(R.string.cartes_installees_titre), retour) {
        val versions = installes ?: return@PageSecondaire
        val telechargement = etat?.active == true
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (versions.isEmpty()) {
                Text(stringResource(R.string.carte_vide))
            } else {
                occupe?.let {
                    Text(
                        stringResource(R.string.cartes_installees_total, taille(it)),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            if (telechargement) Detail(stringResource(R.string.cartes_installees_attente))
        }
        for ((region, cles) in versions.keys.groupBy { it.region }.toSortedMap()) {
            HorizontalDivider()
            LigneRegion(
                nom = nomRegion(manifeste, region),
                octets = manifeste?.paquets(cles.toSet())?.sumOf { it.installe } ?: 0,
                imagerie = cles.any { it.couche == Couche.SATELLITE },
                retraitEnCours = enCours == region,
                permis = !telechargement && enCours == null,
                retirer = { aRetirer = region },
            )
        }
    }

    aRetirer?.let { region ->
        val cles = installes.orEmpty().keys.filter { it.region == region }
        DialogueRetrait(
            nom = nomRegion(manifeste, region),
            // Sans carte de base, l'imagerie est tout ce que la région contient.
            imagerieSeparee = cles.any { it.couche == Couche.SATELLITE } && cles.size > 1,
            fermer = { aRetirer = null },
        ) { satelliteSeulement ->
            aRetirer = null
            enCours = region
            portee.launch {
                try {
                    installation.retirer(region, satelliteSeulement)
                } catch (_: IOException) {
                    echec = true
                } catch (_: SQLException) {
                    echec = true
                } finally {
                    enCours = null
                }
            }
        }
    }
    if (echec) {
        AlertDialog(
            onDismissRequest = { echec = false },
            title = { Text(stringResource(R.string.retrait_echec_titre)) },
            text = { Text(stringResource(R.string.retrait_echec_texte)) },
            confirmButton = { TextButton(onClick = { echec = false }) { Text(stringResource(R.string.fermer)) } },
        )
    }
}

@Composable
private fun nomRegion(manifeste: Manifeste?, region: Int): String =
    manifeste?.regions?.find { it.numero == region }?.nom ?: stringResource(R.string.region_numero, region)

/** [octets] vient de la liste des cartes; 0 s'il est inconnu. */
@Composable
private fun LigneRegion(
    nom: String,
    octets: Long,
    imagerie: Boolean,
    retraitEnCours: Boolean,
    permis: Boolean,
    retirer: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(nom, style = MaterialTheme.typography.bodyLarge)
            if (retraitEnCours) {
                Detail(
                    stringResource(R.string.retrait_en_cours),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            } else {
                // Approximatif : une tuile à la limite de deux régions n'est enregistrée qu'une fois.
                if (octets > 0) Detail(stringResource(R.string.cartes_installees_region, taille(octets)))
                Detail(stringResource(if (imagerie) R.string.imagerie_incluse else R.string.imagerie_absente))
            }
        }
        val description = stringResource(R.string.retrait_region_nom, nom)
        TextButton(
            onClick = retirer,
            modifier = Modifier.semantics { contentDescription = description },
            enabled = permis,
        ) { Text(stringResource(R.string.retirer)) }
    }
}

@Composable
private fun DialogueRetrait(
    nom: String,
    imagerieSeparee: Boolean,
    fermer: () -> Unit,
    /** Reçoit vrai pour ne retirer que l'imagerie. */
    retirer: (Boolean) -> Unit,
) {
    AlertDialog(
        onDismissRequest = fermer,
        title = { Text(stringResource(R.string.retrait_titre, nom)) },
        text = { Text(stringResource(R.string.retrait_texte), Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = {
            if (imagerieSeparee) {
                TextButton(onClick = { retirer(true) }) { Text(stringResource(R.string.retrait_imagerie)) }
            }
            TextButton(onClick = { retirer(false) }) {
                Text(stringResource(R.string.retrait_region), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = fermer) { Text(stringResource(R.string.annuler)) } },
    )
}
