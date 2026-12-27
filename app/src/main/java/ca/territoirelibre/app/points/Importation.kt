package ca.territoirelibre.app.points

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.CancellationSignal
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.points.fichiers.ContenuFichier
import ca.territoirelibre.app.points.fichiers.DELAI_LECTURE_MS
import ca.territoirelibre.app.points.fichiers.FichierInvalide
import ca.territoirelibre.app.points.fichiers.FichierTropGros
import ca.territoirelibre.app.points.fichiers.GpxTropGros
import ca.territoirelibre.app.points.fichiers.ZonesTropGrosses
import ca.territoirelibre.app.points.fichiers.lireAvecDelai
import ca.territoirelibre.app.points.fichiers.lireFichier
import ca.territoirelibre.app.points.fichiers.sansDoublons
import ca.territoirelibre.app.points.fichiers.zonesSansDoublons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream

private sealed interface Apercu {
    /**
     * [total] : points ou zones du fichier. [nouveaux] : ceux qui seront ajoutés. [groupes] : noms des groupes à créer.
     * [ignores] : objets d'un fichier de zones qui n'ont pas de surface.
     */
    data class Pret(
        val contenu: ContenuFichier,
        val total: Int,
        val nouveaux: Int,
        val groupes: List<String>,
        val raccourcis: Boolean,
        val ignores: Int = 0,
    ) : Apercu {
        val zones get() = contenu is ContenuFichier.Zones
    }

    data class Refuse(val raison: Int) : Apercu
}

/** Ouvre le fichier d'une autre application, qui peut répondre par n'importe quelle erreur. */
private fun ouvrir(contexte: Context, fichier: Uri, annulation: CancellationSignal): InputStream = try {
    contexte.contentResolver.openAssetFileDescriptor(fichier, "r", annulation)?.createInputStream()
} catch (e: SecurityException) {
    throw e
} catch (e: RuntimeException) {
    throw IOException(e)
} ?: throw IOException("Fichier vide")

private suspend fun lireApercu(contexte: Context, fichier: Uri): Apercu = withContext(Dispatchers.IO) {
    try {
        // Un autre type d'adresse pourrait désigner un fichier privé de l'application.
        if (fichier.scheme != ContentResolver.SCHEME_CONTENT) throw IOException("Adresse refusée")
        val annulation = CancellationSignal()
        val contenu = lireAvecDelai(
            DELAI_LECTURE_MS, annulation::cancel, { ouvrir(contexte, fichier, annulation) }, ::lireFichier,
        ) ?: return@withContext Apercu.Refuse(R.string.import_trop_long)
        val acces = BasePoints.acces(contexte)
        val groupes = acces.lireGroupes()
        val connus = groupes.map { cleGroupe(it.nom) }.toSet()
        fun aCreer(noms: List<String?>) =
            noms.filterNotNull().distinctBy(::cleGroupe).filter { cleGroupe(it) !in connus }
        when (contenu) {
            is ContenuFichier.Points -> {
                val (lus, raccourcis) = contenu.contenu
                val nouveaux = sansDoublons(lus, groupes, acces.lirePoints())
                Apercu.Pret(contenu, lus.size, nouveaux.size, aCreer(nouveaux.map { it.groupe }), raccourcis)
            }
            is ContenuFichier.Zones -> {
                val (lues, ignores, raccourcis) = contenu.contenu
                val nouvelles = zonesSansDoublons(lues, groupes, acces.lireZones())
                Apercu.Pret(contenu, lues.size, nouvelles.size, aCreer(nouvelles.map { it.groupe }), raccourcis, ignores)
            }
        }
    } catch (_: GpxTropGros) {
        Apercu.Refuse(R.string.import_trop_gros)
    } catch (_: ZonesTropGrosses) {
        Apercu.Refuse(R.string.import_zones_trop_grosses)
    } catch (_: FichierTropGros) {
        Apercu.Refuse(R.string.import_fichier_trop_gros)
    } catch (_: FichierInvalide) {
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
    var apercu by remember { mutableStateOf<Apercu?>(null) }
    var ajoutes by rememberSaveable { mutableStateOf<Int?>(null) }
    var deZones by rememberSaveable { mutableStateOf(false) }
    val execution = rememberExecution()
    LaunchedEffect(fichier) { if (ajoutes == null) apercu = lireApercu(contexte, fichier) }

    if (execution.erreur) {
        DialogueErreur { execution.erreur = false }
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
                    total != null -> Text(
                        pluralStringResource(
                            if (deZones) R.plurals.import_zones_termine else R.plurals.import_termine, total, total,
                        ),
                    )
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
                        execution.lancer {
                            val acces = BasePoints.acces(contexte)
                            val maintenant = System.currentTimeMillis()
                            deZones = lu.zones
                            ajoutes = when (val contenu = lu.contenu) {
                                is ContenuFichier.Points -> acces.importer(contenu.contenu.points, maintenant)
                                is ContenuFichier.Zones -> acces.importerZones(contenu.contenu.zones, maintenant)
                            }
                        }
                    },
                    enabled = !execution.enCours,
                ) { Text(stringResource(R.string.importer)) }
            } else {
                TextButton(onClick = fermer) { Text(stringResource(R.string.fermer)) }
            }
        },
        dismissButton = if (importable) {
            { TextButton(onClick = fermer, enabled = !execution.enCours) { Text(stringResource(R.string.annuler)) } }
        } else {
            null
        },
    )
}

@Composable
private fun Resume(apercu: Apercu.Pret) {
    val total = apercu.total
    val zones = apercu.zones
    if (total == 0) {
        Text(stringResource(if (zones) R.string.import_zones_aucune else R.string.import_aucun))
        return
    }
    Text(pluralStringResource(if (zones) R.plurals.import_zones_contenu else R.plurals.import_contenu, total, total))
    if (apercu.ignores > 0) {
        Text(pluralStringResource(R.plurals.import_zones_ignores, apercu.ignores, apercu.ignores))
    }
    val doublons = total - apercu.nouveaux
    if (apercu.nouveaux == 0) {
        Text(stringResource(if (zones) R.string.import_zones_presentes else R.string.import_tout_present))
    } else {
        Text(
            pluralStringResource(
                if (zones) R.plurals.import_zones_nouvelles else R.plurals.import_nouveaux,
                apercu.nouveaux, apercu.nouveaux,
            ),
        )
        if (doublons > 0) {
            Text(
                pluralStringResource(
                    if (zones) R.plurals.import_zones_doublons else R.plurals.import_doublons, doublons, doublons,
                ),
            )
        }
        if (apercu.groupes.isNotEmpty()) {
            Text(stringResource(R.string.import_groupes, apercu.groupes.joinToString(", ")))
        }
        if (apercu.raccourcis) Text(stringResource(R.string.import_raccourcis))
    }
}
