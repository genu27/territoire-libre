package ca.territoirelibre.app.carte

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.DisplayMetrics
import androidx.annotation.StringRes
import ca.territoirelibre.app.R
import ca.territoirelibre.app.parametres.Affichage
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.expressions.Expression.all
import org.maplibre.android.style.expressions.Expression.color
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.has
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.match
import org.maplibre.android.style.expressions.Expression.not
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.Layer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.fillPattern
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineDasharray
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.visibility

/** Vocations du PATP. Les codes sont ceux des tuiles et les couleurs, celles de la légende du gouvernement. */
enum class Vocation(val code: Int, val couleur: Int, @param:StringRes val libelle: Int) {
    MULTIPLE(1, 0xFFFBDD7A.toInt(), R.string.vocation_multiple),
    MULTIPLE_MODULEE(2, 0xFFCFB7A6.toInt(), R.string.vocation_multiple_modulee),
    PRIORITAIRE(3, 0xFFC085DB.toInt(), R.string.vocation_prioritaire),
    SPECIFIQUE(4, 0xFFED6262.toInt(), R.string.vocation_specifique),
    PROTECTION(5, 0xFFFFAA00.toInt(), R.string.vocation_protection),
    PROTECTION_STRICTE(6, 0xFFB3C77E.toInt(), R.string.vocation_protection_stricte),
    DIFFEREE(7, 0xFF7CBDDE.toInt(), R.string.vocation_differee),
}

enum class Hachures { MONTANTES, DESCENDANTES, HORIZONTALES, VERTICALES, CROISEES, POINTS }

/** Catégories du TRQ réunies pour l'affichage. [codes] : valeurs de `c`, décrites dans `docs/DONNEES.md`. */
enum class GroupeTerritoires(
    val codes: List<Int>,
    val hachures: Hachures,
    private val surFondClair: Int,
    private val surFondFonce: Int,
    @param:StringRes val libelle: Int,
) {
    ZEC(listOf(1), Hachures.MONTANTES, 0xFF1E6B34.toInt(), 0xFF8FE0A3.toInt(), R.string.territoires_zec),
    POURVOIRIE(
        listOf(2), Hachures.DESCENDANTES, 0xFF8C3B12.toInt(), 0xFFFFB08A.toInt(), R.string.territoires_pourvoirie,
    ),
    RESERVE_FAUNIQUE(
        listOf(3), Hachures.HORIZONTALES, 0xFF1B4B8F.toInt(), 0xFF9DC4FF.toInt(), R.string.territoires_reserve_faunique,
    ),
    PARC(listOf(4, 5, 6, 11), Hachures.CROISEES, 0xFF6A2C86.toInt(), 0xFFDDB0F5.toInt(), R.string.territoires_parc),
    CONSERVATION(
        listOf(7, 8, 9, 10), Hachures.VERTICALES, 0xFF00666B.toInt(), 0xFF7FE0E0.toInt(),
        R.string.territoires_conservation,
    ),
    AUTRE(
        listOf(12, 13, 14, 15, 16, 17), Hachures.POINTS, 0xFF4A4F55.toInt(), 0xFFD5DADF.toInt(),
        R.string.territoires_autre,
    );

    fun couleur(fondFonce: Boolean) = if (fondFonce) surFondFonce else surFondClair
}

/** [opacite] en pourcentage. Moins opaque sur l'imagerie, pour laisser voir le terrain. */
fun opaciteAffectation(opacite: Int, satellite: Boolean) = opacite / 100f * if (satellite) 0.7f else 1f

/** Plus opaques que l'affectation : les hachures laissent déjà voir ce qu'elles couvrent. */
internal fun opaciteHachures(opacite: Int) = (opacite / 100f * 1.4f).coerceAtMost(1f)

/** Première couche de `style.json` à dessiner par-dessus l'imagerie et le territoire. */
internal const val COUCHE_AU_DESSUS = "limites"

private const val PREFIXE_AFFECTATION = "affectation-"
private const val PREFIXE_TERRITOIRES = "territoires-"
private const val FOND_AFFECTATION = "${PREFIXE_AFFECTATION}fond"
private const val CONTOUR_AFFECTATION = "${PREFIXE_AFFECTATION}contour"
private const val CONTOUR_PROJETE = "${PREFIXE_AFFECTATION}projetee"
private const val HACHURES_TERRITOIRES = "${PREFIXE_TERRITOIRES}hachures"

/** Ajoute l'affectation, puis les territoires récréatifs. Ces derniers sont hachurés : les deux restent lisibles. */
fun Style.Builder.avecTerritoire(
    source: String,
    satellite: Boolean,
    opacite: Int,
    fondFonce: Boolean,
    ecran: DisplayMetrics,
): Style.Builder {
    val vocation = match(
        get("v"),
        color(GroupeTerritoires.AUTRE.couleur(fondFonce)),
        *Vocation.entries.map { stop(it.code, color(it.couleur)) }.toTypedArray(),
    )
    val couleurTerritoire = parCategorie(color(GroupeTerritoires.AUTRE.couleur(fondFonce))) {
        color(it.couleur(fondFonce))
    }
    for (groupe in GroupeTerritoires.entries) {
        withImage(groupe.motif, dessinerHachures(groupe.hachures, groupe.couleur(fondFonce), ecran))
    }

    fun ajouter(couche: Layer) = withLayerBelow(couche, COUCHE_AU_DESSUS)
    ajouter(
        FillLayer(FOND_AFFECTATION, source).withSourceLayer("patp")
            .withProperties(fillColor(vocation), fillOpacity(opaciteAffectation(opacite, satellite))),
    )
    ajouter(
        LineLayer(CONTOUR_AFFECTATION, source).withSourceLayer("patp").withFilter(not(has("p")))
            .withProperties(lineColor(vocation), lineWidth(1.2f)),
    )
    ajouter(
        LineLayer(CONTOUR_PROJETE, source).withSourceLayer("patp").withFilter(has("p"))
            .withProperties(lineColor(vocation), lineWidth(2f), lineDasharray(arrayOf(3f, 2f))),
    )
    ajouter(
        FillLayer(HACHURES_TERRITOIRES, source).withSourceLayer("trq").withProperties(
            fillPattern(parCategorie(literal(GroupeTerritoires.AUTRE.motif)) { literal(it.motif) }),
            fillOpacity(opaciteHachures(opacite)),
        ),
    )
    ajouter(
        LineLayer("${PREFIXE_TERRITOIRES}contour", source).withSourceLayer("trq")
            .withProperties(lineColor(couleurTerritoire), lineWidth(1.8f)),
    )
    ajouter(
        CircleLayer("${PREFIXE_AFFECTATION}points", source).withSourceLayer("patp_points").withProperties(
            circleColor(vocation),
            circleRadius(5f),
            circleStrokeColor(GroupeTerritoires.AUTRE.couleur(fondFonce)),
            circleStrokeWidth(1.2f),
        ),
    )
    return this
}

/** Vrai pour les objets dont la vocation n'est pas masquée. */
private fun vocationsVisibles(masquees: Set<Vocation>) = match(
    get("v"), literal(true), *Vocation.entries.map { stop(it.code, literal(it !in masquees)) }.toTypedArray(),
)

/** Montre ou cache les couches et les types, et change leur opacité, sans recharger la carte. */
fun Style.appliquer(affichage: Affichage, satellite: Boolean) {
    val vocations = vocationsVisibles(affichage.vocationsMasquees)
    val territoires = parCategorie(literal(GroupeTerritoires.AUTRE !in affichage.territoiresMasques)) {
        literal(it !in affichage.territoiresMasques)
    }
    for (couche in layers) {
        val visible = when {
            couche.id.startsWith(PREFIXE_AFFECTATION) -> affichage.affectation
            couche.id.startsWith(PREFIXE_TERRITOIRES) -> affichage.territoires
            else -> continue
        }
        couche.setProperties(visibility(if (visible) Property.VISIBLE else Property.NONE))
        val filtre = when {
            couche.id.startsWith(PREFIXE_TERRITOIRES) -> territoires
            couche.id == CONTOUR_AFFECTATION -> all(not(has("p")), vocations)
            couche.id == CONTOUR_PROJETE -> all(has("p"), vocations)
            else -> vocations
        }
        when (couche) {
            is FillLayer -> couche.setFilter(filtre)
            is LineLayer -> couche.setFilter(filtre)
            is CircleLayer -> couche.setFilter(filtre)
        }
        when (couche.id) {
            FOND_AFFECTATION -> couche.setProperties(fillOpacity(opaciteAffectation(affichage.opacite, satellite)))
            HACHURES_TERRITOIRES -> couche.setProperties(fillOpacity(opaciteHachures(affichage.opacite)))
        }
    }
}

private val GroupeTerritoires.motif get() = "hachures-$name"

private fun parCategorie(defaut: Expression, valeur: (GroupeTerritoires) -> Expression) = match(
    get("c"),
    defaut,
    *GroupeTerritoires.entries.flatMap { groupe -> groupe.codes.map { stop(it, valeur(groupe)) } }.toTypedArray(),
)

/** Carreau répétable sans raccord, pour la carte et la légende. */
fun dessinerHachures(hachures: Hachures, couleur: Int, ecran: DisplayMetrics): Bitmap {
    val cote = (10 * ecran.density).toInt()
    val image = Bitmap.createBitmap(ecran, cote, cote, Bitmap.Config.ARGB_8888)
    val toile = Canvas(image)
    val trait = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = couleur
        strokeWidth = 1.2f * ecran.density
    }
    val c = cote.toFloat()
    fun diagonales(montantes: Boolean) {
        // Trois traits : ceux des côtés complètent les coins du carreau voisin.
        for (decalage in listOf(-c, 0f, c)) {
            val (y1, y2) = if (montantes) 2 * c to -c else -c to 2 * c
            toile.drawLine(decalage - c, y1, decalage + 2 * c, y2, trait)
        }
    }
    when (hachures) {
        Hachures.MONTANTES -> diagonales(montantes = true)
        Hachures.DESCENDANTES -> diagonales(montantes = false)
        Hachures.CROISEES -> {
            diagonales(montantes = true)
            diagonales(montantes = false)
        }
        Hachures.HORIZONTALES -> toile.drawLine(0f, c / 2, c, c / 2, trait)
        Hachures.VERTICALES -> toile.drawLine(c / 2, 0f, c / 2, c, trait)
        Hachures.POINTS -> toile.drawCircle(c / 2, c / 2, 1.4f * ecran.density, trait)
    }
    return image
}
