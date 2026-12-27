package ca.territoirelibre.app.points

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.ui.PageListe
import kotlinx.coroutines.launch

/**
 * Liste des points et des zones par groupe. [voir] montre un point sur la carte, [modifier] ouvre son formulaire;
 * [voirZone] et [modifierZone] font de même pour une zone. [importer] reçoit le fichier choisi.
 */
@Composable
fun EcranPoints(
    retour: () -> Unit,
    voir: (Long) -> Unit,
    modifier: (Long) -> Unit,
    voirZone: (Long) -> Unit,
    modifierZone: (Long) -> Unit,
    dessinerZone: () -> Unit,
    importer: (Uri) -> Unit,
) {
    val contexte = LocalContext.current
    val acces = remember { BasePoints.acces(contexte) }
    val portee = rememberCoroutineScope()
    // Nul tant que la base n'a pas été lue, pour ne pas annoncer à tort une liste vide.
    val sections by produceState<List<Section>?>(null) {
        acces.sections().collect { value = it }
    }
    var creerGroupe by rememberSaveable { mutableStateOf(false) }
    var groupeAModifier by rememberSaveable { mutableStateOf<Long?>(null) }
    var erreur by rememberSaveable { mutableStateOf(false) }
    var exporter by rememberSaveable { mutableStateOf(false) }
    val choixFichier = rememberLauncherForActivityResult(OpenDocument()) { if (it != null) importer(it) }

    PageListe(stringResource(R.string.points_titre), retour) {
        val lues = sections ?: return@PageListe
        item {
            if (lues.all { it.vide }) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.points_vide), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.points_aide), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            FlowRow(Modifier.padding(4.dp)) {
                TextButton(onClick = dessinerZone) { Text(stringResource(R.string.zone_dessiner)) }
                TextButton(onClick = { creerGroupe = true }) { Text(stringResource(R.string.groupe_nouveau)) }
                // Beaucoup d'applications ne donnent pas le bon type à ces fichiers : tous sont offerts.
                TextButton(onClick = { choixFichier.launch(arrayOf("*/*")) }) {
                    Text(stringResource(R.string.importer))
                }
                TextButton(onClick = { exporter = true }, enabled = lues.any { !it.vide }) {
                    Text(stringResource(R.string.exporter))
                }
            }
            HorizontalDivider()
        }
        for ((groupe, points, zones) in lues) {
            item(key = "groupe-${groupe?.id}") {
                EnteteGroupe(
                    groupe = groupe,
                    compte = compte(points.size, zones.size),
                    montrer = { visible ->
                        if (groupe != null) {
                            portee.launch { if (!ecrire { acces.modifier(groupe.copy(visible = visible)) }) erreur = true }
                        }
                    },
                    modifier = { groupeAModifier = groupe?.id },
                )
            }
            items(points, key = { "point-${it.id}" }) { point ->
                Ligne(
                    point.nom, point.note, null, IconePoint.deNom(point.icone), groupe.argb,
                    voir = { voir(point.id) }, modifier = { modifier(point.id) },
                )
            }
            items(zones, key = { "zone-${it.id}" }) { zone ->
                Ligne(
                    zone.nom, zone.note, zone.argb(groupe), null, groupe.argb,
                    voir = { voirZone(zone.id) }, modifier = { modifierZone(zone.id) },
                )
            }
            item { HorizontalDivider() }
        }
    }

    val groupes = sections.orEmpty().mapNotNull { it.groupe }
    val section = sections?.find { it.groupe != null && it.groupe.id == groupeAModifier }
    if (creerGroupe) {
        DialogueGroupe(null, groupes, fermer = { creerGroupe = false }, apresAjout = {})
    } else if (section?.groupe != null) {
        DialogueGroupe(section.groupe, groupes, compte(section.points.size, section.zones.size), fermer = { groupeAModifier = null })
    }
    if (exporter && sections != null) ExporterPoints(sections.orEmpty(), fermer = { exporter = false })
    if (erreur) DialogueErreur { erreur = false }
}

@Composable
private fun EnteteGroupe(groupe: Groupe?, compte: String?, montrer: (Boolean) -> Unit, modifier: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Pastille(groupe.argb)
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
            Text(
                groupe?.nom ?: stringResource(R.string.points_sans_groupe),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                listOfNotNull(
                    compte ?: pluralStringResource(R.plurals.points_nombre, 0, 0),
                    if (groupe?.visible == false) stringResource(R.string.groupe_masque) else null,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (groupe != null) {
            Row {
                IconToggleButton(checked = groupe.visible, onCheckedChange = montrer) {
                    Icon(
                        painterResource(if (groupe.visible) R.drawable.ic_visible else R.drawable.ic_masque),
                        stringResource(R.string.groupe_afficher, groupe.nom),
                    )
                }
                BoutonModifier(stringResource(R.string.groupe_modifier_nom, groupe.nom), modifier)
            }
        }
    }
}

/** Point, avec son [icone] de la couleur [argb], ou zone si [argbZone] donne la couleur de son symbole. */
@Composable
private fun Ligne(
    nom: String,
    note: String,
    argbZone: Int?,
    icone: IconePoint?,
    argb: Int,
    voir: () -> Unit,
    modifier: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .clickable(onClickLabel = stringResource(R.string.point_voir), onClick = voir)
                .heightIn(min = 56.dp)
                .padding(start = 44.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (argbZone != null) {
                Icon(painterResource(R.drawable.ic_zone), stringResource(R.string.zone), tint = Color(argbZone))
            }
            if (icone != null) ImageIcone(icone, argb, stringResource(icone.libelle))
            Column {
                Text(nom, style = MaterialTheme.typography.bodyLarge)
                if (note.isNotEmpty()) {
                    Text(
                        note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        BoutonModifier(stringResource(R.string.point_modifier_nom, nom), modifier)
    }
}

@Composable
private fun BoutonModifier(description: String, action: () -> Unit) {
    IconButton(onClick = action) {
        Icon(
            painterResource(R.drawable.ic_modifier),
            description,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
