package ca.territoirelibre.app.points

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

private sealed interface Apercu {
    /** [nouveaux] : points qui seront ajoutés. [groupes] : noms des groupes à créer. */
    data class Pret(val contenu: ContenuGpx, val nouveaux: Int, val groupes: List<String>) : Apercu

    data class Refuse(val raison: Int) : Apercu
}

private suspend fun lireApercu(contexte: Context, fichier: Uri): Apercu = withContext(Dispatchers.IO) {
    try {
        // Un autre type d'adresse pourrait désigner un fichier privé de l'application.
        if (fichier.scheme != ContentResolver.SCHEME_CONTENT) throw IOException("Adresse refusée")
        val flux = contexte.contentResolver.openInputStream(fichier) ?: throw IOException("Fichier vide")
        val contenu = flux.use(::lireGpx)
        val acces = BasePoints.acces(contexte)
        val groupes = acces.lireGroupes()
        val nouveaux = sansDoublons(contenu.points, groupes, acces.lirePoints())
        val connus = groupes.map { cleGroupe(it.nom) }.toSet()
        Apercu.Pret(
            contenu,
            nouveaux.size,
            nouveaux.mapNotNull { it.groupe }.distinctBy(::cleGroupe).filter { cleGroupe(it) !in connus },
        )
    } catch (_: GpxTropGros) {
        Apercu.Refuse(R.string.import_trop_gros)
    } catch (_: GpxInvalide) {
        Apercu.Refuse(R.string.import_invalide)
    } catch (_: IOException) {
        Apercu.Refuse(R.string.import_illisible)
    } catch (_: SecurityException) {
        // L'autorisation de lire le fichier a pris fin.
        Apercu.Refuse(R.string.import_illisible)
    }
}

/** Montre ce que [fichier] contient, puis l'importe si l'utilisateur confirme. */
@Composable
fun DialogueImportation(fichier: Uri, fermer: () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var apercu by remember { mutableStateOf<Apercu?>(null) }
    var ajoutes by rememberSaveable { mutableStateOf<Int?>(null) }
    var erreur by rememberSaveable { mutableStateOf(false) }
    var enCours by remember { mutableStateOf(false) }
    LaunchedEffect(fichier) { if (ajoutes == null) apercu = lireApercu(contexte, fichier) }

    if (erreur) {
        DialogueErreur { erreur = false }
        return
    }
    val lu = apercu
    val total = ajoutes
    val importable = total == null && lu is Apercu.Pret && lu.nouveaux > 0
    AlertDialog(
        // Un toucher à côté ne doit pas faire perdre l'aperçu.
        onDismissRequest = { if (!importable) fermer() },
        title = { Text(stringResource(R.string.import_titre)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    total != null -> Text(pluralStringResource(R.plurals.import_termine, total, total))
                    lu == null -> Text(stringResource(R.string.import_lecture))
                    lu is Apercu.Refuse -> Text(stringResource(lu.raison))
                    lu is Apercu.Pret -> Resume(lu)
                }
            }
        },
        confirmButton = {
            if (importable) {
                TextButton(
                    onClick = {
                        enCours = true
                        portee.launch {
                            val reussi = ecrire {
                                ajoutes = BasePoints.acces(contexte)
                                    .importer(lu.contenu.points, System.currentTimeMillis())
                            }
                            if (!reussi) erreur = true
                            enCours = false
                        }
                    },
                    enabled = !enCours,
                ) { Text(stringResource(R.string.importer)) }
            } else {
                TextButton(onClick = fermer) { Text(stringResource(R.string.fermer)) }
            }
        },
        dismissButton = if (importable) {
            { TextButton(onClick = fermer, enabled = !enCours) { Text(stringResource(R.string.annuler)) } }
        } else {
            null
        },
    )
}

@Composable
private fun Resume(apercu: Apercu.Pret) {
    val total = apercu.contenu.points.size
    if (total == 0) {
        Text(stringResource(R.string.import_aucun))
        return
    }
    Text(pluralStringResource(R.plurals.import_contenu, total, total))
    val doublons = total - apercu.nouveaux
    if (apercu.nouveaux == 0) {
        Text(stringResource(R.string.import_tout_present))
    } else {
        Text(pluralStringResource(R.plurals.import_nouveaux, apercu.nouveaux, apercu.nouveaux))
        if (doublons > 0) Text(pluralStringResource(R.plurals.import_doublons, doublons, doublons))
        if (apercu.groupes.isNotEmpty()) {
            Text(stringResource(R.string.import_groupes, apercu.groupes.joinToString(", ")))
        }
        if (apercu.contenu.raccourcis) Text(stringResource(R.string.import_raccourcis))
    }
}
