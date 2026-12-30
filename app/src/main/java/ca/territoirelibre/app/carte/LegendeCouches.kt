package ca.territoirelibre.app.carte

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.donnees.Classe
import ca.territoirelibre.app.donnees.CoucheFacultative
import ca.territoirelibre.app.donnees.CoucheInstallee
import ca.territoirelibre.app.donnees.Geometrie
import ca.territoirelibre.app.donnees.Motif
import ca.territoirelibre.app.parametres.Affichage
import ca.territoirelibre.app.territoire.COULEUR_MUNICIPALE
import ca.territoirelibre.app.territoire.COULEUR_MUNICIPALE_PALE
import ca.territoirelibre.app.territoire.GroupeStatuts
import ca.territoirelibre.app.territoire.GroupeTerritoires
import ca.territoirelibre.app.territoire.TypeMunicipal
import ca.territoirelibre.app.territoire.Vocation
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/** Teinte moyenne de la forêt sur l'imagerie. */
private val FOND_IMAGERIE = Color(0xFF3B4A3A)

/** Ligne de légende. [changer] est nul pour un signe qui ne se cache pas séparément. */
class TypeCouche(
    val libelle: String,
    val dessin: DrawScope.() -> Unit,
    val visible: Boolean = true,
    /** Faux pour un contour, qui ne se lirait pas dans la pastille du menu. */
    val enPastille: Boolean = true,
    val changer: ((Boolean) -> Unit)? = null,
)

/** Ce que le menu montre d'une couche, intégrée ou facultative : une ligne, et une page qui s'ouvre au toucher. */
class CoucheMenu(
    val id: String,
    val titre: String,
    val detail: String,
    val active: Boolean,
    val basculer: (Boolean) -> Unit,
    val types: List<TypeCouche>,
    /** Types masqués à rappeler, pour que leur absence ne passe pas pour une absence de données. */
    val masques: Int = 0,
    val toutAfficher: () -> Unit = {},
    /** Visible dès le menu, sans ouvrir la page. */
    val alerte: String? = null,
    val notes: List<String> = emptyList(),
    /** Texte du bouton « ? », pour une couche que nous calculons. */
    val methode: String? = null,
    /** Nom scientifique, écrit plus pâle après le titre. */
    val latin: String = "",
    /** Vrai pour des lignes : leurs types se montrent l'un sous l'autre, sinon leurs tirets ne se verraient pas. */
    val enLignes: Boolean = false,
)

/** Construit les couches du menu avec les couleurs et les motifs que la carte dessine en ce moment. */
class LegendeCouches(
    private val affichage: Affichage,
    private val sombre: Boolean,
    private val satellite: Boolean,
    private val changer: ((Affichage) -> Affichage) -> Unit,
) {
    private val fond = if (satellite) FOND_IMAGERIE else couleurTerre(sombre)
    private val fondFonce = sombre || satellite

    @Composable
    fun statut(apercuManquant: Boolean) = CoucheMenu(
        "statut", stringResource(R.string.terres_titre), stringResource(R.string.terres_detail), affichage.statut,
        basculer = { choix -> changer { it.avecStatut(choix) } },
        types = GroupeStatuts.entries.map { groupe ->
            TypeCouche(
                stringResource(groupe.libelle), surface(fond, Color(groupe.couleur), affichage.opacite, satellite),
                visible = groupe !in affichage.statutsMasques,
            ) { visible -> changer { it.copy(statutsMasques = it.statutsMasques.avec(groupe, !visible)) } }
        },
        masques = affichage.statutsMasques.size,
        toutAfficher = { changer { it.copy(statutsMasques = emptySet()) } },
        alerte = stringResource(R.string.terres_avertissement),
        notes = listOfNotNull(if (apercuManquant) stringResource(R.string.terres_apercu_manquant) else null),
        methode = stringResource(R.string.terres_methode),
    )

    @Composable
    fun affectation(): CoucheMenu {
        val trait = MaterialTheme.colorScheme.onSurface
        return CoucheMenu(
            "affectation", stringResource(R.string.affectation_titre), stringResource(R.string.affectation_detail),
            affichage.affectation,
            basculer = { choix -> changer { it.avecAffectation(choix) } },
            types = Vocation.entries.map { vocation ->
                TypeCouche(
                    stringResource(vocation.libelle), surface(fond, Color(vocation.couleur), affichage.opacite, satellite),
                    visible = vocation !in affichage.vocationsMasquees,
                ) { visible -> changer { it.copy(vocationsMasquees = it.vocationsMasquees.avec(vocation, !visible)) } }
            } + TypeCouche(stringResource(R.string.affectation_projetee), {
                val tirets = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx()))
                drawRect(trait, style = Stroke(1.5.dp.toPx(), pathEffect = tirets))
            }, enPastille = false) + TypeCouche(stringResource(R.string.affectation_point), {
                drawCircle(trait, radius = 5.dp.toPx(), style = Stroke(1.5.dp.toPx()))
            }, enPastille = false),
            masques = affichage.vocationsMasquees.size,
            toutAfficher = { changer { it.copy(vocationsMasquees = emptySet()) } },
            notes = listOf(stringResource(R.string.affectation_avertissement)),
        )
    }

    @Composable
    fun territoires(): CoucheMenu {
        val ecran = LocalResources.current.displayMetrics
        return CoucheMenu(
            "territoires", stringResource(R.string.territoires_titre), stringResource(R.string.territoires_detail),
            affichage.territoires,
            basculer = { choix -> changer { it.copy(territoires = choix) } },
            types = GroupeTerritoires.entries.map { groupe ->
                val couleur = groupe.couleur(fondFonce)
                val motif = remember(couleur, ecran.density) {
                    val image = dessinerHachures(groupe.hachures, couleur, ecran).asImageBitmap()
                    ShaderBrush(ImageShader(image, TileMode.Repeated, TileMode.Repeated))
                }
                TypeCouche(
                    stringResource(groupe.libelle),
                    {
                        drawRect(fond)
                        drawRect(motif)
                        drawRect(Color(couleur), style = Stroke(2.dp.toPx()))
                    },
                    visible = groupe !in affichage.territoiresMasques,
                ) { visible -> changer { it.copy(territoiresMasques = it.territoiresMasques.avec(groupe, !visible)) } }
            },
            masques = affichage.territoiresMasques.size,
            toutAfficher = { changer { it.copy(territoiresMasques = emptySet()) } },
        )
    }

    /** Sans rappel des types masqués : les terrains non aménagés le sont d'office. */
    @Composable
    fun municipal(manquant: Boolean) = CoucheMenu(
        "municipal", stringResource(R.string.municipal_titre), stringResource(R.string.municipal_detail), affichage.municipal,
        basculer = { choix -> changer { it.copy(municipal = choix) } },
        types = TypeMunicipal.entries.map { type ->
            TypeCouche(
                stringResource(type.libelle),
                {
                    if (type == TypeMunicipal.PARC) {
                        drawCircle(Color(COULEUR_MUNICIPALE), radius = 6.dp.toPx())
                    } else {
                        drawCircle(Color(COULEUR_MUNICIPALE), radius = 5.5.dp.toPx())
                        drawCircle(Color(COULEUR_MUNICIPALE_PALE), radius = 4.dp.toPx())
                    }
                },
                visible = type !in affichage.municipalMasques,
            ) { visible -> changer { it.copy(municipalMasques = it.municipalMasques.avec(type, !visible)) } }
        },
        notes = listOfNotNull(
            if (manquant) stringResource(R.string.municipal_manquant) else null,
            stringResource(R.string.facultative_zoom),
            stringResource(R.string.municipal_avertissement),
        ),
        methode = stringResource(R.string.municipal_methode),
    )

    @Composable
    fun sentiers() = CoucheMenu(
        "sentiers", stringResource(R.string.sentiers_titre), stringResource(R.string.sentiers_detail), affichage.sentiers,
        basculer = { choix -> changer { it.copy(sentiers = choix) } },
        types = listOf(
            TypeCouche(stringResource(R.string.sentiers_trait), {
                val largeur = 3.dp.toPx()
                val tirets = PathEffect.dashPathEffect(FloatArray(TIRETS_SENTIER.size) { TIRETS_SENTIER[it] * largeur })
                val fin = Offset(size.width, center.y)
                drawRect(fond)
                drawLine(Color(bordSentier(fondFonce)), Offset(0f, center.y), fin, largeur + 2.dp.toPx())
                drawLine(Color(couleurSentier(fondFonce)), Offset(0f, center.y), fin, largeur, pathEffect = tirets)
            }),
        ),
        notes = listOf(stringResource(R.string.sentiers_zoom), stringResource(R.string.sentiers_avertissement)),
        enLignes = true,
    )

    /** Tout vient du catalogue, y compris les textes. */
    @Composable
    fun facultative(couche: CoucheInstallee): CoucheMenu {
        val definition = couche.definition
        return CoucheMenu(
            // Le deux-points ne peut pas être dans un identifiant : aucune confusion avec les couches intégrées.
            ":${definition.couche.id}", definition.nom, definition.description, affichage.montre(definition),
            basculer = { choix -> changer { it.avecFacultative(definition, choix) } },
            types = definition.classes.map { classe ->
                TypeCouche(
                    classe.nom, dessin(definition, classe), affichage.montre(definition, classe),
                    changer = if (definition.classesCommutables) {
                        { choix -> changer { it.avecClasses(definition, listOf(classe), choix) } }
                    } else {
                        null
                    },
                )
            },
            masques = definition.classes.count { !affichage.montre(definition, it) },
            toutAfficher = { changer { it.avecClasses(definition, definition.classes, visible = true) } },
            notes = listOfNotNull(
                stringResource(R.string.facultative_zoom),
                definition.avertissement.ifEmpty { null },
                if (couche.aJour) {
                    stringResource(R.string.facultative_source_date, definition.source, definition.licence, dateLisible(definition.date))
                } else {
                    // La date du catalogue n'est pas celle des données installées.
                    stringResource(R.string.facultative_source, definition.source, definition.licence)
                },
            ),
            methode = definition.methode.ifEmpty { null },
            latin = definition.latin,
            enLignes = definition.geometrie == Geometrie.LIGNE,
        )
    }

    @Composable
    private fun dessin(definition: CoucheFacultative, classe: Classe): DrawScope.() -> Unit {
        val couleur = Color(classe.couleur(fondFonce))
        val ecran = LocalResources.current.displayMetrics
        val forme = remember(classe, fondFonce, ecran.density) {
            if (definition.geometrie == Geometrie.POINT && classe.motif != Motif.PLEIN) {
                dessinerForme(classe, fondFonce, ecran).asImageBitmap()
            } else {
                null
            }
        }
        return {
            drawRect(fond)
            when (definition.geometrie) {
                Geometrie.LIGNE -> {
                    val largeur = 3.dp.toPx() * classe.motif.largeur
                    val tirets = classe.motif.tirets?.let { t -> PathEffect.dashPathEffect(FloatArray(t.size) { t[it] * largeur }) }
                    drawLine(couleur, Offset(0f, center.y), Offset(size.width, center.y), largeur, pathEffect = tirets)
                }
                Geometrie.SURFACE -> {
                    drawRect(couleur, alpha = classe.opaciteSurface)
                    if (classe.opacite == null) drawRect(couleur, style = Stroke(2.dp.toPx()))
                }
                Geometrie.POINT -> if (forme == null) {
                    drawCircle(couleur, radius = 6.dp.toPx())
                } else {
                    drawImage(forme, Offset(center.x - forme.width / 2, center.y - forme.height / 2))
                }
            }
        }
    }
}

/** « 2026-07-03 » devient « 3 juillet 2026 ». Une date illisible est montrée telle quelle. */
private fun dateLisible(date: String): String = try {
    LocalDate.parse(date).format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.CANADA_FRENCH))
} catch (_: DateTimeParseException) {
    date
}

/** Surface telle que la carte la montre, sur la couleur de la terre ou de l'imagerie. */
private fun surface(fond: Color, couleur: Color, opacite: Int, satellite: Boolean): DrawScope.() -> Unit = {
    drawRect(fond)
    drawRect(couleur, alpha = opaciteAffectation(opacite, satellite))
    drawRect(couleur, style = Stroke(2.dp.toPx()))
}

private fun <T> Set<T>.avec(element: T, present: Boolean) = if (present) this + element else this - element
