package ca.territoirelibre.app.recherche

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.territoirelibre.app.R
import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.geo.distance
import ca.territoirelibre.app.parametres.LocalReglages
import ca.territoirelibre.app.points.Groupe
import ca.territoirelibre.app.points.PointInteret
import ca.territoirelibre.app.points.Zone
import ca.territoirelibre.app.points.argb
import ca.territoirelibre.app.position.longueur
import ca.territoirelibre.app.ui.CadreCarte
import ca.territoirelibre.app.ui.annonce
import kotlinx.coroutines.launch

/** Recherches passées montrées avant la saisie. */
private const val RECENTES = 5

/** Lieux trouvés pour [texte], qui n'est peut-être plus celui du champ. */
private data class Trouves(val texte: String, val lieux: List<Resultat.Lieu>)

/**
 * Champ de recherche, à la place du bandeau. Les résultats s'affichent pendant la saisie, les recherches passées d'abord.
 * [ouvrirHistorique] reçoit la position, si elle est connue.
 * [position] sert à classer les lieux du même nom et à donner leur distance. Sans elle, [centre] de la carte les classe.
 */
@Composable
fun PanneauRecherche(
    groupes: List<Groupe>,
    points: List<PointInteret>,
    zones: List<Zone>,
    position: Endroit?,
    centre: Endroit?,
    choisir: (Resultat) -> Unit,
    ouvrirHistorique: (Endroit?) -> Unit,
    fermer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contexte = LocalContext.current
    // Avec le curseur, qui reviendrait sinon au début du texte au retour de l'historique.
    var saisie by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val texte = saisie.text
    // Pendant la saisie, un texte incomplet n'est pas une erreur.
    var refuse by rememberSaveable { mutableStateOf(false) }
    val format = LocalReglages.current.coordonnees
    // Fixée à l'ouverture : la liste ne doit pas bouger sous le doigt à chaque position reçue.
    // Gardée au retour de l'historique, quand la position n'est pas encore connue.
    val origine by rememberSaveable { mutableStateOf(position ?: centre) }
    val avecDistance = rememberSaveable { position != null }
    val directs = remember(texte, format, groupes, points, zones) { rechercher(texte, format, groupes, points, zones) }
    val trouves by produceState(Trouves("", emptyList()), texte) {
        val index = IndexNoms.instance(contexte)
        value = Trouves(texte, if (lireCoordonnees(texte) == null) index.chercher(texte, origine) else emptyList())
    }
    // Jusqu'à la réponse, les lieux de la lettre précédente restent affichés : la liste ne clignote pas.
    val autres = directs + if (directs.firstOrNull() is Resultat.Coordonnees) emptyList() else trouves.lieux
    val portee = rememberCoroutineScope()
    // Nul tant qu'il n'est pas lu, pour ne pas montrer un instant les exemples.
    val historique by remember { contexte.lireRecherches() }.collectAsStateWithLifecycle(null)
    val passees = remember(historique, format, groupes, points, zones) {
        retrouver(historique.orEmpty(), format, groupes, points, zones)
    }
    val proposees = remember(passees, texte) { proposer(passees, texte) }
    val dejaProposes = proposees.map { it.passee.cible.cle }.toSet()
    val nouveaux = autres.filter { it.cible.cle !in dejaProposes }
    val resultats = proposees.map { it.resultat } + nouveaux
    val pourDistance = origine.takeIf { avecDistance }
    val termine = trouves.texte == texte
    val champ = remember { FocusRequester() }
    LaunchedEffect(Unit) { champ.requestFocus() }
    CadreCarte(modifier) {
        Column {
            TextField(
                value = saisie,
                onValueChange = {
                    // Un texte collé peut contenir un saut de ligne.
                    val net = it.copy(text = it.text.replace('\n', ' '))
                    if (net.text != texte) refuse = false
                    saisie = net
                },
                modifier = Modifier.fillMaxWidth().focusRequester(champ),
                placeholder = { Text(stringResource(R.string.recherche_champ)) },
                leadingIcon = {
                    FilledTonalIconButton(
                        onClick = { ouvrirHistorique(pourDistance) },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                    ) {
                        Icon(painterResource(R.drawable.ic_historique), stringResource(R.string.historique_ouvrir))
                    }
                },
                trailingIcon = {
                    IconButton(onClick = fermer) {
                        Icon(painterResource(R.drawable.ic_fermer), stringResource(R.string.recherche_fermer))
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = { if (termine) resultats.firstOrNull()?.let(choisir) ?: run { refuse = true } },
                ),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            // Le champ reste visible pendant que la liste défile.
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                val recentes = if (texte.isBlank()) passees.take(RECENTES) else emptyList()
                if (recentes.isNotEmpty()) {
                    if (refuse) Message(stringResource(R.string.recherche_refus), annoncer = true, erreur = true)
                    TitreRecherches(stringResource(R.string.historique_recentes))
                }
                for ((passee, resultat) in recentes + proposees) {
                    LigneResultat(
                        resultat, pourDistance,
                        retirer = { portee.launch { contexte.oublierRecherche(passee) } },
                        choisir = { choisir(resultat) },
                    )
                }
                if (recentes.isNotEmpty() || proposees.isNotEmpty() && nouveaux.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                if (recentes.isNotEmpty()) {
                    TextButton(onClick = { ouvrirHistorique(pourDistance) }, Modifier.padding(horizontal = 4.dp)) {
                        Text(stringResource(R.string.historique_tout))
                    }
                }
                for (resultat in nouveaux) LigneResultat(resultat, pourDistance) { choisir(resultat) }
                if (trouves.lieux.size >= RESULTATS_MAXIMUM && resultats.isNotEmpty()) {
                    Message(stringResource(R.string.recherche_plus))
                } else if (resultats.isEmpty() && recentes.isEmpty() && historique != null) {
                    val introuvable = termine && motsCherches(texte).isNotEmpty() && texte.any { it.isLetter() }
                    if (introuvable) {
                        Message(stringResource(R.string.recherche_aucun), annoncer = true)
                    } else {
                        if (refuse) Message(stringResource(R.string.recherche_refus), annoncer = true, erreur = true)
                        Message(stringResource(R.string.recherche_exemples))
                    }
                }
            }
        }
    }
}

@Composable
internal fun Message(texte: String, annoncer: Boolean = false, erreur: Boolean = false) {
    Text(
        texte,
        Modifier
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .then(if (annoncer) Modifier.annonce() else Modifier),
        color = if (erreur) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** [retirer] : pour une recherche passée, montrée par une horloge, que l'utilisateur peut oublier. */
@Composable
internal fun LigneResultat(resultat: Resultat, origine: Endroit?, retirer: (() -> Unit)? = null, choisir: () -> Unit) {
    @Composable
    fun loin(latitude: Double, longitude: Double) = origine?.let { (y, x) ->
        stringResource(R.string.recherche_distance, longueur(distance(y, x, latitude, longitude)))
    }
    when (resultat) {
        is Resultat.Coordonnees -> Ligne(R.drawable.ic_position, null, resultat.texte, emptyList(), retirer, choisir)
        is Resultat.Point -> Ligne(
            R.drawable.ic_points, resultat.groupe.argb, resultat.point.nom,
            listOf(
                stringResource(R.string.recherche_votre_point), resultat.groupe?.nom,
                loin(resultat.point.latitude, resultat.point.longitude),
            ),
            retirer, choisir,
        )
        is Resultat.ZoneTrouvee -> Ligne(
            R.drawable.ic_zone, resultat.zone.argb(resultat.groupe), resultat.zone.nom,
            listOf(stringResource(R.string.recherche_votre_zone), resultat.groupe?.nom), retirer, choisir,
        )
        is Resultat.Lieu -> Ligne(
            if (resultat.etendue != null) R.drawable.ic_arbre else R.drawable.ic_recherche, null, resultat.nom,
            precisions(resultat) + loin(resultat.latitude, resultat.longitude), retirer, choisir,
        )
    }
}

/** Type, puis municipalité si elle n'est pas le lieu lui-même. */
private fun precisions(lieu: Resultat.Lieu): List<String?> =
    listOf(lieu.type, lieu.municipalite?.takeIf { it != lieu.nom })

@Composable
private fun Ligne(
    @DrawableRes icone: Int,
    couleur: Int?,
    titre: String,
    details: List<String?>,
    retirer: (() -> Unit)?,
    choisir: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.recherche_aller)) { choisir() }
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(if (retirer != null) R.drawable.ic_historique else icone),
            contentDescription = null,
            tint = couleur?.takeIf { retirer == null }?.let { Color(it) } ?: MaterialTheme.colorScheme.primary,
        )
        Column(Modifier.weight(1f)) {
            Text(titre, style = MaterialTheme.typography.bodyLarge)
            Details(details)
        }
        if (retirer != null) {
            IconButton(onClick = retirer) {
                Icon(painterResource(R.drawable.ic_fermer), stringResource(R.string.historique_retirer, titre))
            }
        }
    }
}

@Composable
private fun Details(details: List<String?>, alignement: TextAlign? = null) {
    val presents = details.filterNot { it.isNullOrEmpty() }
    if (presents.isEmpty()) return
    Text(
        presents.joinToString(stringResource(R.string.recherche_separateur)),
        textAlign = alignement,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** Entête de la fiche d'un lieu trouvé par son nom. */
@Composable
fun TitreLieu(lieu: Resultat.Lieu) {
    Text(lieu.nom, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
    Details(precisions(lieu), TextAlign.Center)
}

/**
 * Fiche d'une zec, d'un parc ou d'une réserve trouvés par leur nom, entourés sur la carte.
 * Aucun statut : il peut varier d'un endroit à l'autre du territoire.
 */
@Composable
fun FicheTerritoire(
    territoire: Resultat.Lieu,
    voirEtendue: () -> Unit,
    fermer: () -> Unit,
    mesure: @Composable () -> Unit,
) {
    CadreCarte {
        Column(
            Modifier.padding(start = 16.dp, end = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = 12.dp).annonce()) {
                    Text(territoire.nom, style = MaterialTheme.typography.titleMedium)
                    Details(listOf(territoire.type))
                }
                IconButton(onClick = voirEtendue) {
                    Icon(painterResource(R.drawable.ic_etendue), stringResource(R.string.statut_etendue))
                }
                IconButton(onClick = fermer) {
                    Icon(painterResource(R.drawable.ic_fermer), stringResource(R.string.fermer))
                }
            }
            mesure()
            Text(
                stringResource(R.string.recherche_territoire_statut),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
