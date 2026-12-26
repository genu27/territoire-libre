package ca.territoirelibre.app.carte

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.DisplayMetrics
import ca.territoirelibre.app.donnees.Classe
import ca.territoirelibre.app.donnees.CoucheFacultative
import ca.territoirelibre.app.donnees.CoucheInstallee
import ca.territoirelibre.app.donnees.Geometrie
import ca.territoirelibre.app.donnees.Motif
import ca.territoirelibre.app.parametres.Affichage
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.eq
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.interpolate
import org.maplibre.android.style.expressions.Expression.linear
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.expressions.Expression.zoom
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
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.iconSize
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineDasharray
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.visibility
import org.maplibre.android.style.layers.SymbolLayer
import java.io.Serializable

/** Longueurs du trait et de l'espace, en largeurs de ligne. Nul pour un trait plein. */
val Motif.tirets: FloatArray?
    get() = when (this) {
        Motif.PLEIN, Motif.TRIANGLE, Motif.TRIANGLE_CREUX -> null
        Motif.TIRETS -> floatArrayOf(3f, 1.5f)
        Motif.POINTILLES -> floatArrayOf(1f, 1.5f)
    }

fun Classe.couleur(fondFonce: Boolean) = if (fondFonce) couleurSombre else couleur

/** Enregistré sur l'appareil : ne pas changer cette forme. */
private fun cle(couche: CoucheFacultative, classe: Classe) = "${couche.couche.id}:${classe.valeur}"

fun Affichage.montre(couche: CoucheFacultative) = couche.couche.id !in facultativesMasquees

fun Affichage.montre(couche: CoucheFacultative, classe: Classe) =
    classe.masquee == (cle(couche, classe) in classesInversees)

fun Affichage.avecFacultative(couche: CoucheFacultative, visible: Boolean) = copy(
    facultativesMasquees = if (visible) facultativesMasquees - couche.couche.id else facultativesMasquees + couche.couche.id,
)

fun Affichage.avecClasses(couche: CoucheFacultative, classes: Collection<Classe>, visible: Boolean): Affichage {
    val (inversees, normales) = classes.partition { it.masquee == visible }
    return copy(
        classesInversees = classesInversees + inversees.map { cle(couche, it) } - normales.map { cle(couche, it) }.toSet(),
    )
}

private const val PREFIXE = "facultative-"
private const val OPACITE_SURFACE = 0.45f

private fun identifiant(couche: CoucheFacultative, classe: Classe) = "$PREFIXE${cle(couche, classe)}"

/**
 * Dessine une couche facultative au-dessus du territoire et sous les noms de lieux, avec une couche MapLibre par classe :
 * les tirets ne peuvent pas dépendre d'un attribut.
 */
fun Style.Builder.avecFacultative(
    couche: CoucheFacultative,
    source: String,
    fondFonce: Boolean,
    ecran: DisplayMetrics,
): Style.Builder {
    fun ajouter(dessin: Layer) = withLayerBelow(dessin, COUCHE_AU_DESSUS)
    // Les premières classes, d'habitude les plus utiles, passent par-dessus les autres.
    for (classe in couche.classes.asReversed()) {
        val nom = identifiant(couche, classe)
        val filtre = eq(get("c"), literal(classe.valeur))
        val couleur = classe.couleur(fondFonce)
        when (couche.geometrie) {
            Geometrie.LIGNE -> ajouter(
                LineLayer(nom, source).withSourceLayer(OBJETS).withFilter(filtre).withProperties(
                    lineColor(couleur),
                    lineWidth(interpolate(linear(), zoom(), stop(8, 0.5f), stop(11, 1.2f), stop(14, 2.6f), stop(17, 5f))),
                    lineJoin(Property.LINE_JOIN_ROUND),
                ).apply { classe.motif.tirets?.let { setProperties(lineDasharray(it.toTypedArray())) } },
            )
            Geometrie.SURFACE -> {
                ajouter(
                    FillLayer(nom, source).withSourceLayer(OBJETS).withFilter(filtre)
                        .withProperties(fillColor(couleur), fillOpacity(OPACITE_SURFACE)),
                )
                ajouter(
                    LineLayer("$nom-bord", source).withSourceLayer(OBJETS).withFilter(filtre)
                        .withProperties(lineColor(couleur), lineWidth(1.2f)),
                )
            }
            Geometrie.POINT if classe.motif != Motif.PLEIN -> {
                withImage(nom, dessinerTriangle(classe, fondFonce, ecran))
                ajouter(
                    SymbolLayer(nom, source).withSourceLayer(OBJETS).withFilter(filtre).withProperties(
                        iconImage(nom),
                        iconSize(interpolate(linear(), zoom(), stop(8, 0.45f), stop(13, 1f))),
                        // Sinon, MapLibre cacherait les triangles trop rapprochés, et des noms de lieux.
                        iconAllowOverlap(true),
                        iconIgnorePlacement(true),
                    ),
                )
            }
            Geometrie.POINT -> ajouter(
                CircleLayer(nom, source).withSourceLayer(OBJETS).withFilter(filtre).withProperties(
                    circleColor(couleur),
                    circleRadius(interpolate(linear(), zoom(), stop(8, 2.5f), stop(13, 6f))),
                    circleStrokeColor(if (fondFonce) NOIR else BLANC),
                    circleStrokeWidth(1.5f),
                ),
            )
        }
    }
    return this
}

/** Triangle bordé d'un trait qui le détache du fond. Le triangle creux se distingue du plein sans la couleur. */
fun dessinerTriangle(classe: Classe, fondFonce: Boolean, ecran: DisplayMetrics): Bitmap {
    val cote = 18 * ecran.density
    val image = Bitmap.createBitmap(ecran, cote.toInt(), cote.toInt(), Bitmap.Config.ARGB_8888)
    val toile = Canvas(image)
    val pinceau = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND }
    val triangle = Path().apply {
        moveTo(cote * 0.5f, cote * 0.18f)
        lineTo(cote * 0.84f, cote * 0.80f)
        lineTo(cote * 0.16f, cote * 0.80f)
        close()
    }
    fun tracer(couleur: Int, largeur: Float) {
        pinceau.color = couleur
        pinceau.strokeWidth = largeur * ecran.density
        toile.drawPath(triangle, pinceau)
    }
    val contour = if (fondFonce) NOIR else BLANC
    val couleur = classe.couleur(fondFonce)
    pinceau.style = Paint.Style.FILL_AND_STROKE
    tracer(contour, 5f)
    if (classe.motif == Motif.TRIANGLE_CREUX) pinceau.style = Paint.Style.STROKE
    tracer(couleur, 2f)
    return image
}

/** Couche unique des tuiles, écrite par `outils/paquets/facultatives.py`. */
private const val OBJETS = "objets"
private const val BLANC = 0xFFFFFFFF.toInt()
private const val NOIR = 0xFF101214.toInt()

/** Montre ou cache les couches facultatives et leurs classes, sans recharger la carte. */
fun Style.appliquerFacultatives(affichage: Affichage, couches: List<CoucheInstallee>) {
    for ((definition) in couches) {
        for (classe in definition.classes) {
            val visible = affichage.montre(definition) && affichage.montre(definition, classe)
            val nom = identifiant(definition, classe)
            for (dessin in listOfNotNull(getLayer(nom), getLayer("$nom-bord"))) {
                dessin.setProperties(visibility(if (visible) Property.VISIBLE else Property.NONE))
            }
        }
    }
}

/** Objet d'une couche facultative, touché sur la carte. [champs] : nom et valeur, dans l'ordre de la fiche. */
data class ObjetTouche(
    val couche: String,
    val classe: String,
    val couleur: Int,
    val couleurSombre: Int,
    val champs: List<Pair<String, String>>,
    val avertissement: String,
) : Serializable

/** Du plus près au plus loin du doigt, pour choisir le bon chemin là où il y en a plusieurs. */
private val MARGES_TOUCHER_DP = listOf(3, 8, 14)

/** Un objet au plus par couche visible, le plus proche de [touche]. */
fun MapLibreMap.objetsTouches(touche: LatLng, densite: Float, couches: List<CoucheInstallee>): List<ObjetTouche> {
    val doigt = projection.toScreenLocation(touche)
    return couches.mapNotNull { (definition) ->
        val noms = definition.classes.map { identifiant(definition, it) }.toTypedArray()
        val objet = MARGES_TOUCHER_DP.firstNotNullOfOrNull {
            val marge = it * densite
            queryRenderedFeatures(RectF(doigt.x - marge, doigt.y - marge, doigt.x + marge, doigt.y + marge), *noms).firstOrNull()
        } ?: return@mapNotNull null
        val classe = definition.classes.find { it.valeur == objet.getNumberProperty("c")?.toInt() } ?: return@mapNotNull null
        ObjetTouche(
            couche = definition.nom,
            classe = classe.nom,
            couleur = classe.couleur,
            couleurSombre = classe.couleurSombre,
            champs = definition.fiche.mapNotNull { (champ, nom) ->
                val valeur = objet.getProperty(champ)?.takeIf { it.isJsonPrimitive } ?: return@mapNotNull null
                // Un nombre entier est lu comme un réel : 2013.0.
                nom to if (valeur.asJsonPrimitive.isNumber) texteNombre(valeur.asDouble) else valeur.asString
            },
            avertissement = definition.avertissement,
        )
    }
}

internal fun texteNombre(valeur: Double) =
    if (valeur % 1.0 == 0.0) valeur.toLong().toString() else valeur.toString().replace('.', ',')
