package ca.territoirelibre.app.donnees

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.parametres.LocalReglages
import ca.territoirelibre.app.ui.taille

/** Offre de télécharger la nouvelle version des cartes installées. [apresLancement] : montrer le téléchargement. */
@Composable
fun DialogueMiseAJour(installation: Installation, regions: List<Region>, apresLancement: () -> Unit) {
    val reglages = LocalReglages.current
    var nePlusDemander by rememberSaveable { mutableStateOf(false) }
    var confirmerCellulaire by rememberSaveable { mutableStateOf(false) }
    val paquets = regions.flatMap { it.paquets }
    val octets = paquets.sumOf { it.taille }

    fun lancer(donneesCellulaires: Boolean) {
        installation.lancer(paquets.map { it.cle }.toSet(), donneesCellulaires)
        installation.fermerOffre(nePlusDemander)
        apresLancement()
    }

    if (confirmerCellulaire) {
        DialogueCellulaire(octets, fermer = { confirmerCellulaire = false }, lancer = ::lancer)
        return
    }
    val plusTard: () -> Unit = { installation.fermerOffre(nePlusDemander) }
    AlertDialog(
        onDismissRequest = plusTard,
        title = { Text(stringResource(R.string.mise_a_jour_titre)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.mise_a_jour_regions, regions.joinToString { it.nom }))
                Text(stringResource(R.string.installation_total, taille(octets)))
                // Sans objet si l'utilisateur a lui-même demandé la vérification.
                if (reglages.verifierMisesAJour) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(nePlusDemander, role = Role.Checkbox, onValueChange = { nePlusDemander = it })
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Checkbox(checked = nePlusDemander, onCheckedChange = null)
                        Text(stringResource(R.string.mise_a_jour_ne_plus_demander))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!reglages.wifiSeulement && installation.reseauLimite) confirmerCellulaire = true else lancer(false)
                },
            ) { Text(stringResource(R.string.installation_telecharger)) }
        },
        dismissButton = { TextButton(onClick = plusTard) { Text(stringResource(R.string.mise_a_jour_plus_tard)) } },
    )
}
