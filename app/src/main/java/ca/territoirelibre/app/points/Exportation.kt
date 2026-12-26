package ca.territoirelibre.app.points

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.annotation.StringRes
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import ca.territoirelibre.app.BuildConfig
import ca.territoirelibre.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.time.LocalDate

/** Les points et les zones vont dans des fichiers séparés : le GPX ne connaît pas les surfaces. */
private enum class FormatFichier(val type: String, val extension: String, @StringRes val libelle: Int) {
    GPX("application/gpx+xml", "gpx", R.string.export_gpx),
    KML("application/vnd.google-earth.kml+xml", "kml", R.string.export_kml),
    GEOJSON("application/geo+json", "geojson", R.string.export_geojson),
}

private const val JOUR = 24 * 60 * 60 * 1000L

/** Choix qui ne correspondent à aucun numéro de groupe, toujours positif. */
private const val TOUS = -1L
private const val SANS_GROUPE = 0L

/** Exporte le point [point]. */
@Composable
fun ExporterPoint(point: PointInteret, groupe: Groupe?, fermer: () -> Unit) {
    DialogueExportation(point.nom, listOf(point), emptyList(), listOfNotNull(groupe), fermer) { Text(point.nom) }
}

@Composable
fun ExporterZone(zone: Zone, groupe: Groupe?, fermer: () -> Unit) {
    DialogueExportation(zone.nom, emptyList(), listOf(zone), listOfNotNull(groupe), fermer) { Text(zone.nom) }
}

/** Exporte les points ou les zones, de tous les groupes ou d'un seul. */
@Composable
fun ExporterPoints(sections: List<Section>, fermer: () -> Unit) {
    var choix by rememberSaveable { mutableLongStateOf(TOUS) }
    val offertes = sections.filter { !it.vide }
    val choisie = offertes.find { (it.groupe?.id ?: SANS_GROUPE) == choix }
    val sansGroupe = stringResource(R.string.points_sans_groupe)
    val points = choisie?.points ?: offertes.flatMap { it.points }
    DialogueExportation(
        sujet = if (choisie == null) "${LocalDate.now()}" else choisie.groupe?.nom ?: sansGroupe,
        points = points,
        zones = choisie?.zones ?: offertes.flatMap { it.zones },
        groupes = offertes.mapNotNull { it.groupe },
        fermer = fermer,
    ) {
        Column(Modifier.selectableGroup()) {
            val total = compte(offertes.sumOf { it.points.size }, offertes.sumOf { it.zones.size })
            Choix("${stringResource(R.string.export_tous)} · $total", choisie == null) { choix = TOUS }
            for ((groupe, contenus, zones) in offertes) {
                val texte = "${groupe?.nom ?: sansGroupe} · ${compte(contenus.size, zones.size)}"
                Choix(texte, choisie != null && choisie.groupe == groupe) {
                    choix = groupe?.id ?: SANS_GROUPE
                }
            }
        }
    }
}

@Composable
private fun Choix(texte: String, choisi: Boolean, choisir: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(choisi, role = Role.RadioButton, onClick = choisir)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(selected = choisi, onClick = null)
        Text(texte, Modifier.weight(1f))
    }
}

/** [sujet] : nom proposé pour le fichier. [description] dit ce qui sera exporté. */
@Composable
private fun DialogueExportation(
    sujet: String,
    points: List<PointInteret>,
    zones: List<Zone>,
    groupes: List<Groupe>,
    fermer: () -> Unit,
    description: @Composable () -> Unit,
) {
    val contexte = LocalContext.current
    val portee: CoroutineScope = rememberCoroutineScope()
    val formats = FormatFichier.entries.filter { if (it == FormatFichier.GPX) points.isNotEmpty() else zones.isNotEmpty() }
    var choisi by rememberSaveable { mutableStateOf<FormatFichier?>(null) }
    // Le groupe choisi peut ne pas contenir ce qui était demandé.
    val format = choisi?.takeIf { it in formats } ?: formats.firstOrNull() ?: FormatFichier.GPX
    val nomFichier = nomFichier(sujet, format.extension)
    suspend fun contenu() = withContext(Dispatchers.Default) {
        when (format) {
            FormatFichier.GPX -> ecrireGpx(points, groupes)
            FormatFichier.KML -> ecrireKml(zones, groupes)
            FormatFichier.GEOJSON -> ecrireGeoJson(zones, groupes)
        }
    }
    var exportes by rememberSaveable { mutableStateOf<Int?>(null) }
    var erreur by rememberSaveable { mutableStateOf(false) }
    var enCours by remember { mutableStateOf(false) }

    fun executer(action: suspend () -> Unit) {
        enCours = true
        erreur = false
        portee.launch {
            try {
                action()
            } catch (_: IOException) {
                erreur = true
            } catch (_: SecurityException) {
                erreur = true
            } catch (_: ActivityNotFoundException) {
                erreur = true
            }
            enCours = false
        }
    }

    val enregistrement = rememberLauncherForActivityResult(CreateDocument(format.type)) { destination ->
        if (destination != null) {
            executer {
                contexte.ecrireFichier(destination, contenu())
                exportes = if (format == FormatFichier.GPX) points.size else zones.size
            }
        }
    }

    val nombre = exportes
    AlertDialog(
        onDismissRequest = fermer,
        title = { Text(stringResource(R.string.export_titre)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (nombre != null) {
                    Text(
                        pluralStringResource(
                            if (format == FormatFichier.GPX) R.plurals.export_termine else R.plurals.export_zones_termine,
                            nombre, nombre,
                        ),
                    )
                } else {
                    if (erreur) Text(stringResource(R.string.export_echec))
                    description()
                    if (formats.size > 1) {
                        HorizontalDivider()
                        Column(Modifier.selectableGroup()) {
                            for (offert in formats) {
                                Choix(stringResource(offert.libelle), offert == format) { choisi = offert }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (nombre != null) {
                TextButton(onClick = fermer) { Text(stringResource(R.string.fermer)) }
            } else {
                TextButton(
                    onClick = {
                        executer {
                            contexte.partager(nomFichier, format.type, contenu())
                            fermer()
                        }
                    },
                    enabled = !enCours && formats.isNotEmpty(),
                ) { Text(stringResource(R.string.partager)) }
                TextButton(
                    onClick = {
                        try {
                            enregistrement.launch(nomFichier)
                        } catch (_: ActivityNotFoundException) {
                            erreur = true
                        }
                    },
                    enabled = !enCours && formats.isNotEmpty(),
                ) { Text(stringResource(R.string.enregistrer)) }
            }
        },
        dismissButton = if (nombre == null) {
            { TextButton(onClick = fermer) { Text(stringResource(R.string.annuler)) } }
        } else {
            null
        },
    )
}

private suspend fun Context.ecrireFichier(destination: Uri, contenu: String) = withContext(Dispatchers.IO) {
    try {
        val flux = contentResolver.openOutputStream(destination, "wt") ?: throw IOException("Fichier inaccessible")
        flux.use { it.write(contenu.toByteArray()) }
    } catch (e: IOException) {
        // Un fichier incomplet passerait pour une bonne copie.
        try {
            DocumentsContract.deleteDocument(contentResolver, destination)
        } catch (_: FileNotFoundException) {
        } catch (_: UnsupportedOperationException) {
        } catch (_: SecurityException) {
        }
        throw e
    }
}

private suspend fun Context.partager(nom: String, type: String, contenu: String) {
    val adresse = withContext(Dispatchers.IO) {
        val dossier = File(cacheDir, "partage").apply { mkdirs() }
        // Les fichiers récents peuvent encore être lus par l'application qui les a reçus.
        dossier.listFiles()?.filter { it.lastModified() < System.currentTimeMillis() - JOUR }?.forEach { it.delete() }
        val fichier = File(dossier, nom).apply { writeText(contenu) }
        FileProvider.getUriForFile(this@partager, "${BuildConfig.APPLICATION_ID}.partage", fichier)
    }
    val envoi = Intent(Intent.ACTION_SEND)
        .setType(type)
        .putExtra(Intent.EXTRA_STREAM, adresse)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    envoi.clipData = ClipData.newRawUri(null, adresse)
    startActivity(Intent.createChooser(envoi, null))
}
