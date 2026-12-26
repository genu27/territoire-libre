package ca.territoirelibre.app.statut

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.parametres.LocalReglages
import ca.territoirelibre.app.points.coordonnees
import ca.territoirelibre.app.points.coordonneesACopier
import ca.territoirelibre.app.position.niveauGps
import ca.territoirelibre.app.territoire.COULEUR_MUNICIPALE
import ca.territoirelibre.app.territoire.Lieu
import ca.territoirelibre.app.territoire.ObjetTouche
import ca.territoirelibre.app.territoire.ProprieteMunicipale
import ca.territoirelibre.app.territoire.Statut
import ca.territoirelibre.app.territoire.Territoire
import ca.territoirelibre.app.territoire.Vocation
import ca.territoirelibre.app.territoire.couleurLieu
import ca.territoirelibre.app.territoire.nomSuffit
import ca.territoirelibre.app.territoire.numeroLisible
import ca.territoirelibre.app.territoire.surEau
import ca.territoirelibre.app.ui.CadreCarte
import ca.territoirelibre.app.ui.fondPourBlanc
import ca.territoirelibre.app.ui.superficie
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

/**
 * À gauche, l'arbre dit par sa [couleur] sur quel terrain on est, gris si elle est nulle. Un poisson le remplace sur
 * l'[eau]. À droite, le GPS dit si on peut s'y fier. [deplie] est nul s'il n'y a rien à déplier.
 */
@Composable
private fun Entete(
    couleur: Color?,
    gps: @Composable () -> Unit,
    deplie: Boolean?,
    modifier: Modifier = Modifier,
    eau: Boolean = false,
    texte: @Composable () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Les deux côtés ont la même largeur, marge comprise, pour que le texte soit au centre du bandeau.
        Box(Modifier.width(60.dp)) {
            // L'icône est blanche avec les deux thèmes.
            val fond = fondPourBlanc(couleur ?: Color(0xFF6C757D))
            Box(Modifier.size(32.dp).background(fond, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                val icone = if (eau) R.drawable.ic_poisson else R.drawable.ic_arbre
                Icon(painterResource(icone), contentDescription = null, tint = Color.White)
            }
        }
        TexteCentre(Modifier.weight(1f), texte)
        Row(
            Modifier.width(56.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            gps()
            if (deplie != null) {
                Icon(
                    painterResource(R.drawable.ic_deplier),
                    contentDescription = null,
                    Modifier.size(24.dp).rotate(if (deplie) 180f else 0f),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Un point qui émet des ondes. Leur nombre dit la qualité de la position autant que leur couleur,
 * et un trait barre le symbole quand le signal est perdu.
 */
@Composable
private fun IndicateurGps(niveau: Int) {
    val description = stringResource(
        when (niveau) {
            3 -> R.string.gps_bon
            2 -> R.string.gps_moyen
            1 -> R.string.gps_faible
            else -> R.string.gps_perdu
        },
    )
    val sombre = isSystemInDarkTheme()
    val couleur = when (niveau) {
        3 -> if (sombre) Color(0xFF6FCF8A) else Color(0xFF1B7F3B)
        2 -> if (sombre) Color(0xFFFFC05C) else Color(0xFFA86200)
        else -> if (sombre) Color(0xFFFF8A80) else Color(0xFFC62828)
    }
    val eteinte = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.size(TAILLE_INDICATEUR).semantics { contentDescription = description }) {
        ondes(couleur) { onde -> if (onde < niveau - 1) couleur else eteinte }
        if (niveau == 0) {
            val coin = Offset(size.width / 2 - 7.dp.toPx(), size.height / 2 - 7.dp.toPx())
            val oppose = Offset(size.width / 2 + 7.dp.toPx(), size.height / 2 + 7.dp.toPx())
            drawLine(couleur, coin, oppose, 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

/** Les ondes s'allument l'une après l'autre. Le texte voisin dit déjà ce qui se passe. */
@Composable
private fun IndicateurRecherche() {
    val couleur = MaterialTheme.colorScheme.primary
    val etape by rememberInfiniteTransition(label = "recherche").animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(1_500, easing = LinearEasing)),
        label = "ondes",
    )
    Canvas(Modifier.size(TAILLE_INDICATEUR)) {
        ondes(couleur) { onde -> couleur.copy(alpha = if (etape >= onde + 1) 1f else 0.2f) }
    }
}

private val TAILLE_INDICATEUR = DpSize(24.dp, 16.dp)

/** [couleurOnde] : de l'onde intérieure (0) à l'onde extérieure (1). */
private fun DrawScope.ondes(couleurPoint: Color, couleurOnde: (Int) -> Color) {
    drawCircle(couleurPoint, 2.5.dp.toPx())
    for (onde in 0..1) {
        val rayon = (6 + 4 * onde).dp.toPx()
        for (debut in listOf(-45f, 135f)) {
            drawArc(
                couleurOnde(onde),
                startAngle = debut,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = center - Offset(rayon, rayon),
                size = Size(2 * rayon, 2 * rayon),
                style = Stroke(2.dp.toPx(), cap = StrokeCap.Round),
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

/**
 * Tout ce que les données disent de l'endroit touché sur la carte ou d'un point d'intérêt, avec la même icône que le
 * bandeau. [entete] décrit l'endroit, [mesure] le situe par rapport à la position et [boutons] sont ceux qui lui sont
 * propres. [terrainApart] : vrai si l'en-tête est pris par le nom d'un point, le terrain étant alors décrit dessous.
 * [propriete] : propriété municipale touchée. Pour les données du statut, elle est privée comme tout ce qui n'est pas à
 * l'État; le dire ici serait trompeur. Un autre statut est donné, car il compte pour la personne qui s'y rend.
 * [objets] : objets des couches facultatives touchés, montrés à part : ils ne changent jamais le statut.
 * [lieu] : nul pendant la recherche. La fiche le dit, sans garder le statut de l'endroit précédent.
 */
@Composable
fun FicheEndroit(
    lieu: Lieu?,
    latitude: Double,
    longitude: Double,
    terrainApart: Boolean,
    /** Nom officiel choisi dans la recherche, déjà écrit dans l'entête. */
    nomCherche: String?,
    propriete: ProprieteMunicipale?,
    objets: List<ObjetTouche>,
    fondFonce: Boolean,
    ouvrirInstallation: () -> Unit,
    fermer: () -> Unit,
    modifier: Modifier = Modifier,
    entete: @Composable () -> Unit,
    mesure: @Composable () -> Unit,
    boutons: @Composable () -> Unit,
) {
    CadreCarte(modifier) {
        Column {
            Entete(
                couleur = (if (propriete != null) COULEUR_MUNICIPALE else lieu?.let(::couleurLieu))?.let { Color(it) },
                eau = propriete == null && lieu != null && surEau(lieu),
                gps = {
                    IconButton(onClick = fermer) {
                        Icon(painterResource(R.drawable.ic_fermer), stringResource(R.string.fermer))
                    }
                },
                deplie = null,
            ) {
                Annonce(Alignment.CenterHorizontally) {
                    entete()
                    if (propriete != null) {
                        val type = stringResource(R.string.municipal_propriete)
                        Principal(propriete.nom ?: type)
                        if (propriete.nom != null) Ligne(type)
                    } else if (lieu == null) {
                        Ligne(stringResource(R.string.statut_recherche))
                    } else if (!terrainApart) {
                        Resume(lieu, deplie = true)
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Change à chaque position reçue : TalkBack l'annoncerait sans arrêt.
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { mesure() }
                if (lieu != null) {
                    val lacRepete = lieu.nomEau != null && lieu.nomEau == nomCherche
                    val rienDePlus = lacRepete && lieu.territoires.isEmpty() && lieu.statutAffiche == null
                    if (terrainApart && !rienDePlus ||
                        propriete != null && (lieu.statut != Statut.PRIVE || lieu.territoires.isNotEmpty())
                    ) {
                        Annonce {
                            Titre(stringResource(R.string.point_statut_terrain))
                            Resume(lieu, deplie = true, nomEau = lieu.nomEau.takeUnless { lacRepete })
                            // Une ville ou un canton n'a pas partout le même statut.
                            if (nomCherche != null && lieu.nomEau == null) Detail(stringResource(R.string.recherche_statut_repere))
                        }
                    }
                }
                Champs {
                    if (propriete != null) {
                        Champ(R.string.champ_utilisation, stringResource(propriete.utilisation.libelle))
                        propriete.superficie?.let { Champ(R.string.champ_superficie, superficie(it.toDouble())) }
                        if (propriete.lots.isNotEmpty()) ChampLots(propriete)
                        Champ(
                            R.string.champ_limites,
                            stringResource(
                                if (propriete.lots.isEmpty()) R.string.municipal_limites else R.string.municipal_limites_lot,
                            ),
                        )
                    }
                    ChampCoordonnees(R.string.champ_coordonnees, latitude, longitude)
                    if (lieu != null) {
                        ChampMunicipalite(lieu)
                        Affectations(lieu)
                    }
                }
                if (propriete != null) Ligne(stringResource(R.string.municipal_acces), important = true)
                for (objet in objets) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Annonce {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Titre(objet.couche)
                            Champs {
                                Champ(
                                    stringResource(R.string.champ_type), objet.classe,
                                    couleur = if (fondFonce) objet.couleurSombre else objet.couleur,
                                )
                                for ((nom, valeur) in objet.champs) Champ(nom, valeur)
                            }
                            Detail(objet.avertissement)
                        }
                    }
                }
                if (lieu?.statut == Statut.NON_INSTALLE) {
                    Boutons { BoutonSecondaire(R.drawable.ic_telechargement, R.string.carte_choisir, ouvrirInstallation) }
                }
                Boutons(boutons)
                Avertissement()
            }
        }
    }
}

private val LocalAlignementTexte = staticCompositionLocalOf { TextAlign.Start }

/** Centre les lignes de [contenu], même celles qui se replient. */
@Composable
private fun TexteCentre(modifier: Modifier, contenu: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAlignementTexte provides TextAlign.Center) {
        Column(
            modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) { contenu() }
    }
}

/** TalkBack lit [contenu] quand il change. */
@Composable
private fun Annonce(alignement: Alignment.Horizontal = Alignment.Start, contenu: @Composable () -> Unit) {
    Column(
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = alignement,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) { contenu() }
}

/** Surtitre qui dit de quel endroit on donne le statut. */
@Composable
fun Titre(texte: String) {
    Text(
        texte,
        textAlign = LocalAlignementTexte.current,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** L'endroit, et seulement les avertissements sans lesquels il pourrait être mal compris. */
@Composable
private fun Resume(lieu: Lieu, deplie: Boolean, nomEau: String? = lieu.nomEau) {
    // Dans une zec, c'est d'abord le terrain privé qui compte pour la personne qui s'y trouve.
    val prive = lieu.statut == Statut.PRIVE && lieu.nomEau == null
    if (nomEau != null) Principal(nomEau)
    // Un ruisseau peut traverser un terrain privé : il n'en cache pas le statut.
    if (lieu.ruisseau != null) Principal(lieu.ruisseau)
    val secondaire = lieu.nomEau != null || lieu.ruisseau != null
    if (prive) Nom(stringResource(Statut.PRIVE.libelle), secondaire)
    for (territoire in lieu.territoires) {
        Nom(nomComplet(territoire), prive || secondaire)
        if (territoire.saumonSeulement) Ligne(stringResource(R.string.statut_saumon), important = true)
    }
    if (!prive) lieu.statutAffiche?.let { Nom(stringResource(it.libelle), secondaire) }
    if (lieu.limiteProche) Ligne(stringResource(R.string.statut_limite_proche), important = true)
    // Les détails la donnent aussi.
    if (!deplie && lieu.affectations.any { it.vocation == Vocation.PROTECTION_STRICTE && !it.projetee }) {
        Ligne(stringResource(Vocation.PROTECTION_STRICTE.libelle), important = true)
    }
}

/** Près d'une limite, les deux noms : les contours inclus dans l'application sont simplifiés. */
@Composable
private fun ChampMunicipalite(lieu: Lieu) {
    val premiere = lieu.municipalites.firstOrNull() ?: return
    val noms = lieu.municipalites.map { it.nom }.distinct()
    Champ(
        premiere.genre.libelle,
        if (noms.size == 1) noms[0] else stringResource(R.string.municipalite_limite, noms[0], noms[1]),
    )
}

@Composable
private fun Affectations(lieu: Lieu) {
    for (affectation in lieu.affectations) {
        Champ(
            if (affectation.projetee) R.string.champ_vocation_projetee else R.string.champ_vocation,
            stringResource(affectation.vocation.libelle),
            important = affectation.vocation == Vocation.PROTECTION_STRICTE,
            couleur = affectation.vocation.couleur,
        )
        if (affectation.nom != null) {
            Champ(if (affectation.site) R.string.champ_site else R.string.champ_zone, affectation.nom)
        }
    }
}

@Composable
private fun Champs(contenu: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { contenu() }
}

/** Au-delà de cette taille de texte, deux colonnes seraient trop étroites. */
@Composable
private fun grandTexte() = LocalDensity.current.fontScale > 1.3f

/** Libellé à gauche et valeur à droite, ou l'un sous l'autre avec un grand texte. [couleur] : celle de la légende. */
@Composable
private fun Champ(
    @StringRes libelle: Int,
    valeur: String,
    important: Boolean = false,
    couleur: Int? = null,
    modifier: Modifier = Modifier,
) = Champ(stringResource(libelle), valeur, important, couleur, modifier)

@Composable
private fun Champ(
    libelle: String,
    valeur: String,
    important: Boolean = false,
    couleur: Int? = null,
    modifier: Modifier = Modifier,
) {
    val fusion = modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
    if (grandTexte()) {
        Column(fusion) {
            Detail(libelle)
            Valeur(valeur, important, couleur)
        }
    } else {
        Row(fusion, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.width(96.dp)) { Detail(libelle) }
            Box(Modifier.weight(1f)) { Valeur(valeur, important, couleur) }
        }
    }
}

@Composable
private fun Valeur(texte: String, important: Boolean, couleur: Int?) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (couleur != null) {
            val forme = RoundedCornerShape(3.dp)
            Box(
                Modifier
                    .size(14.dp)
                    .background(Color(couleur), forme)
                    .border(1.dp, MaterialTheme.colorScheme.outline, forme),
            )
        }
        Ligne(texte, important)
    }
}

/** Un toucher copie la valeur, pour l'envoyer à quelqu'un ou la chercher ailleurs. */
@Composable
private fun ChampCoordonnees(@StringRes libelle: Int, latitude: Double, longitude: Double) = ChampCopiable(
    libelle,
    valeur = coordonnees(latitude, longitude, LocalReglages.current.coordonnees),
    aCopier = coordonneesACopier(latitude, longitude),
    action = R.string.coordonnees_copier,
    confirmation = R.string.coordonnees_copiees,
)

/** Le numéro permet de trouver les limites dans le cadastre, que sa licence interdit d'inclure ici. */
@Composable
private fun ChampLots(propriete: ProprieteMunicipale) {
    val lots = propriete.lots.map {
        val numero = numeroLisible(it.numero)
        if (it.enPartie) stringResource(R.string.lot_en_partie, numero) else numero
    }.joinToString()
    val autres = propriete.autresLots
    ChampCopiable(
        if (propriete.lots.size > 1) R.string.champ_lots else R.string.champ_lot,
        valeur = if (autres > 0) pluralStringResource(R.plurals.lots_autres, autres, lots, autres) else lots,
        aCopier = propriete.lots.joinToString { it.numero },
        action = R.string.lots_copier,
        confirmation = R.string.lots_copies,
    )
}

@Composable
private fun ChampCopiable(
    @StringRes libelle: Int,
    valeur: String,
    aCopier: String,
    @StringRes action: Int,
    @StringRes confirmation: Int,
) {
    val contexte = LocalContext.current
    val etiquette = stringResource(libelle)
    val copie = stringResource(confirmation)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(action)) {
                contexte.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText(etiquette, aCopier))
                // Android 13 et les suivants confirment eux-mêmes la copie.
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    Toast.makeText(contexte, copie, Toast.LENGTH_SHORT).show()
                }
            }
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Champ(libelle, valeur, modifier = Modifier.weight(1f))
        Icon(
            painterResource(R.drawable.ic_copier),
            contentDescription = null,
            Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun Avertissement() {
    Text(
        stringResource(R.string.statut_avertissement),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private class LargeurBouton(val modifier: Modifier)

private val LocalLargeurBouton = staticCompositionLocalOf { LargeurBouton(Modifier) }

/** Boutons de même largeur, côte à côte, ou l'un sous l'autre avec un grand texte. */
@Composable
fun Boutons(contenu: @Composable () -> Unit) {
    if (grandTexte()) {
        CompositionLocalProvider(LocalLargeurBouton provides LargeurBouton(Modifier.fillMaxWidth())) {
            Column { contenu() }
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompositionLocalProvider(LocalLargeurBouton provides LargeurBouton(Modifier.weight(1f))) { contenu() }
        }
    }
}

private val FORME_BOUTON = RoundedCornerShape(8.dp)
private val MARGES_BOUTON = PaddingValues(horizontal = 8.dp)

@Composable
fun BoutonPrincipal(@DrawableRes icone: Int?, @StringRes libelle: Int, action: () -> Unit) {
    Button(action, LocalLargeurBouton.current.modifier, shape = FORME_BOUTON, contentPadding = MARGES_BOUTON) {
        ContenuBouton(icone, libelle)
    }
}

@Composable
fun BoutonSecondaire(@DrawableRes icone: Int?, @StringRes libelle: Int, action: () -> Unit) {
    OutlinedButton(action, LocalLargeurBouton.current.modifier, shape = FORME_BOUTON, contentPadding = MARGES_BOUTON) {
        ContenuBouton(icone, libelle)
    }
}

@Composable
private fun ContenuBouton(@DrawableRes icone: Int?, @StringRes libelle: Int) {
    if (icone != null) {
        Icon(painterResource(icone), contentDescription = null, Modifier.padding(end = 8.dp).size(18.dp))
    }
    Text(stringResource(libelle))
}

@Composable
private fun nomComplet(territoire: Territoire): String {
    val categorie = stringResource(territoire.categorie?.libelle ?: R.string.territoires_autre)
    val nom = territoire.nom ?: return categorie
    return if (nomSuffit(nom, categorie)) nom else stringResource(R.string.statut_territoire, categorie, nom)
}

@Composable
private fun Nom(texte: String, secondaire: Boolean) = if (secondaire) Ligne(texte) else Principal(texte)

@Composable
private fun Principal(texte: String) =
    Text(texte, textAlign = LocalAlignementTexte.current, style = MaterialTheme.typography.titleMedium)

@Composable
private fun Ligne(texte: String, important: Boolean = false) {
    Text(
        texte,
        textAlign = LocalAlignementTexte.current,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (important) FontWeight.Bold else null,
    )
}

@Composable
private fun Detail(texte: String) {
    Text(
        texte,
        textAlign = LocalAlignementTexte.current,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
