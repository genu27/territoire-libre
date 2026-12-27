package ca.territoirelibre.app.recherche

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.territoirelibre.app.R
import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.parametres.LocalReglages
import ca.territoirelibre.app.points.BasePoints
import ca.territoirelibre.app.ui.DialogueConfirmation
import ca.territoirelibre.app.ui.PageListe
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Toutes les recherches passées, par date. [position] : pour donner les distances, si elle est connue. */
@Composable
fun EcranHistorique(position: Endroit?, retour: () -> Unit, choisir: (Resultat) -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    val format = LocalReglages.current.coordonnees
    // Nul le temps de tout lire : ne pas annoncer à tort un historique vide.
    val passees by remember(format) {
        val acces = BasePoints.acces(contexte)
        combine(contexte.lireRecherches(), acces.groupes(), acces.points(), acces.zones()) { historique, groupes, points, zones ->
            retrouver(historique, format, groupes, points, zones)
        }
    }.collectAsStateWithLifecycle(null)
    var confirmer by rememberSaveable { mutableStateOf(false) }
    val parPeriode = remember(passees) {
        val aujourdhui = LocalDate.now()
        val fuseau = ZoneId.systemDefault()
        passees.orEmpty().groupBy { periode(it.passee.moment, aujourdhui, fuseau) }
    }
    PageListe(
        stringResource(R.string.historique_titre),
        retour,
        actions = {
            if (parPeriode.isNotEmpty()) {
                TextButton(onClick = { confirmer = true }) {
                    Text(stringResource(R.string.historique_effacer), color = MaterialTheme.colorScheme.error)
                }
            }
        },
    ) {
        if (passees?.isEmpty() == true) item { Message(stringResource(R.string.historique_vide)) }
        for ((periode, lignes) in parPeriode) {
            item(key = periode.toString()) { TitreRecherches(nom(periode)) }
            items(lignes, key = { it.passee.cible.cle }) { (passee, resultat) ->
                LigneResultat(
                    resultat, position,
                    retirer = { portee.launch { contexte.oublierRecherche(passee) } },
                    choisir = { choisir(resultat) },
                )
            }
        }
    }
    if (confirmer) {
        DialogueConfirmation(
            titre = stringResource(R.string.historique_effacer_titre),
            texte = stringResource(R.string.historique_effacer_texte),
            action = R.string.historique_effacer_action,
            fermer = { confirmer = false },
            confirmer = {
                confirmer = false
                portee.launch { contexte.oublierRecherches() }
            },
        )
    }
}

@Composable
private fun nom(periode: Periode): String = when (periode) {
    Periode.Aujourdhui -> stringResource(R.string.historique_aujourdhui)
    Periode.Hier -> stringResource(R.string.historique_hier)
    is Periode.Mois -> periode.mois.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale.CANADA_FRENCH))
        .replaceFirstChar { it.titlecase(Locale.CANADA_FRENCH) }
}

@Composable
internal fun TitreRecherches(titre: String) {
    Text(
        titre,
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.titleSmall,
    )
}
