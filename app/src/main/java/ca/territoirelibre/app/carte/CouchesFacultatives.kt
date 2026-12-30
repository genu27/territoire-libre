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
import ca.territoirelibre.app.territoire.ObjetTouche
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.concat
import org.maplibre.android.style.expressions.Expression.eq
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.interpolate
import org.maplibre.android.style.expressions.Expression.linear
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.expressions.Expression.toString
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
import org.maplibre.android.style.layers.PropertyFactory.symbolPlacement
import org.maplibre.android.style.layers.PropertyFactory.symbolSpacing
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textFont
import org.maplibre.android.style.layers.PropertyFactory.textHaloColor
import org.maplibre.android.style.layers.PropertyFactory.textHaloWidth
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.PropertyFactory.visibility
import org.maplibre.android.style.layers.SymbolLayer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Longueurs du trait et de l'espace, en largeurs de ligne. Nul pour un trait plein. */
val Motif.tirets: FloatArray?
    get() = when (this) {
        Motif.PLEIN, Motif.FIN, Motif.FILET, Motif.TRIANGLE, Motif.TRIANGLE_CREUX, Motif.BALISE, Motif.BALISE_CREUSE,
        Motif.ARBRE -> null
        Motif.TIRETS -> floatArrayOf(3f, 1.5f)
        Motif.POINTILLES -> floatArrayOf(1f, 1.5f)
    }

/** Largeur du trait, en part de celle d'un chemin. */
val Motif.largeur: Float
    get() = when (this) {
        Motif.FIN -> 0.5f
        Motif.FILET -> 0.25f
        else -> 1f
    }

/** Vrai si la forme tourne selon l'attribut `cap`. */
private val Motif.oriente get() = this == Motif.BALISE || this == Motif.BALISE_CREUSE

fun Classe.couleur(fondFonce: Boolean) = if (fondFonce) couleurSombre else couleur

/** Enregistré sur l'appareil : ne pas changer cette forme. */
private fun cle(couche: CoucheFacultative, classe: Classe) = "${couche.couche.id}:${classe.valeur}"

fun Affichage.montre(couche: CoucheFacultative) = couche.masquee == (couche.couche.id in facultativesInversees)

fun Affichage.montre(couche: CoucheFacultative, classe: Classe) =
    classe.masquee == (couche.classesCommutables && cle(couche, classe) in classesInversees)

fun Affichage.avecFacultative(couche: CoucheFacultative, visible: Boolean) = copy(
    facultativesInversees = if (visible == couche.masquee) facultativesInversees + couche.couche.id else facultativesInversees - couche.couche.id,
)

fun Affichage.avecClasses(couche: CoucheFacultative, classes: Collection<Classe>, visible: Boolean): Affichage {
    val (inversees, normales) = classes.partition { it.masquee == visible }
    return copy(
        classesInversees = classesInversees + inversees.map { cle(couche, it) } - normales.map { cle(couche, it) }.toSet(),
    )
}

private const val PREFIXE = "facultative-"
/** Première couche de noms de `style.json`. Un point passe par-dessus les routes : une porte d'entrée est toujours sur l'une d'elles. */
internal const val PREMIER_NOM = "nom-cours-eau"
/** De plus loin, les altitudes couvriraient les lignes. */
private const val ZOOM_ETIQUETTES = 11.5f
private const val OPACITE_SURFACE = 0.45f

val Classe.opaciteSurface: Float get() = opacite ?: OPACITE_SURFACE

private fun identifiant(couche: CoucheFacultative, classe: Classe) = "$PREFIXE${cle(couche, classe)}"

/**
 * Dessine une couche facultative au-dessus du territoire et sous les noms de lieux, avec une couche MapLibre par classe :
 * les tirets ne peuvent pas dépendre d'un attribut.
 */
fun Style.Builder.avecFacultative(
    couche: CoucheFacultative,
    source: String,
    fondFonce: Boolean,
    satellite: Boolean,
    ecran: DisplayMetrics,
): Style.Builder {
    val repere = if (couche.geometrie == Geometrie.POINT) PREMIER_NOM else COUCHE_AU_DESSUS
    fun ajouter(dessin: Layer, sous: String = repere) = withLayerBelow(dessin, sous)
    // Les premières classes, d'habitude les plus utiles, passent par-dessus les autres.
    for (classe in couche.classes.asReversed()) {
        val nom = identifiant(couche, classe)
        val filtre = eq(get("c"), literal(classe.valeur))
        val couleur = classe.couleur(fondFonce)
        when (couche.geometrie) {
            Geometrie.LIGNE -> {
                val part = classe.motif.largeur
                fun largeur(zoom: Int, points: Float) = stop(zoom, points * part)
                ajouter(
                    LineLayer(nom, source).withSourceLayer(OBJETS).withFilter(filtre).withProperties(
                        lineColor(couleur),
                        lineWidth(
                            interpolate(linear(), zoom(), largeur(8, 0.5f), largeur(11, 1.2f), largeur(14, 2.6f), largeur(17, 5f)),
                        ),
                        lineJoin(Property.LINE_JOIN_ROUND),
                    ).apply { classe.motif.tirets?.let { setProperties(lineDasharray(it.toTypedArray())) } },
                )
                classe.etiquette?.let { champ ->
                    // Sous les noms de lieux, qui passent avant une altitude.
                    withLayerBelow(
                        SymbolLayer("$nom-texte", source).withSourceLayer(OBJETS).withFilter(filtre).withProperties(
                            symbolPlacement(Property.SYMBOL_PLACEMENT_LINE),
                            symbolSpacing(300f),
                            textField(concat(toString(get(champ)), literal(" m"))),
                            textFont(arrayOf("Noto Sans Regular")),
                            textSize(10f),
                            textColor(couleur),
                            textHaloColor(couleurHalo(fondFonce)),
                            textHaloWidth(1.4f),
                        ).apply { minZoom = ZOOM_ETIQUETTES },
                        PREMIER_NOM,
                    )
                }
            }
            Geometrie.SURFACE -> {
                ajouter(
                    FillLayer(nom, source).withSourceLayer(OBJETS).withFilter(filtre)
                        .withProperties(fillColor(couleur), fillOpacity(classe.opaciteSurface)),
                    // Une surface sans contour couvre de grandes étendues : les lacs restent bleus. L'imagerie cache la couche d'eau.
                    if (classe.opacite != null && !satellite) COUCHE_EAU else repere,
                )
                // Sans contour, plusieurs couches qui se superposent restent lisibles.
                if (classe.opacite == null) {
                    ajouter(
                        LineLayer("$nom-bord", source).withSourceLayer(OBJETS).withFilter(filtre)
                            .withProperties(lineColor(couleur), lineWidth(1.2f)),
                    )
                }
            }
            Geometrie.POINT if classe.motif != Motif.PLEIN -> {
                if (classe.motif.oriente) {
                    for (cap in 0 until CAPS) withImage("$nom-$cap", dessinerForme(classe, fondFonce, ecran, cap))
                } else {
                    withImage(nom, dessinerForme(classe, fondFonce, ecran))
                }
                ajouter(
                    SymbolLayer(nom, source).withSourceLayer(OBJETS).withFilter(filtre).withProperties(
                        if (classe.motif.oriente) iconImage(concat(literal("$nom-"), toString(get("cap")))) else iconImage(nom),
                        iconSize(interpolate(linear(), zoom(), stop(8, 0.45f), stop(13, 1f))),
                        // Sinon, MapLibre cacherait les formes trop rapprochés, et des noms de lieux.
                        iconAllowOverlap(true),
                        iconIgnorePlacement(true),
                    ),
                )
            }
            Geometrie.POINT -> ajouter(
                CircleLayer(nom, source).withSourceLayer(OBJETS).withFilter(filtre).withProperties(
                    circleColor(couleur),
                    circleRadius(interpolate(linear(), zoom(), stop(8, 2.5f), stop(13, 6f))),
                    circleStrokeColor(couleurHalo(fondFonce)),
                    circleStrokeWidth(1.5f),
                ),
            )
        }
    }
    return this
}

/** Directions de l'attribut `cap`, écrit par `outils/paquets/portes.py` : 0 est le nord, 4 l'est. */
private const val CAPS = 16

/** Forme d'un point, sauf le rond. [cap] : direction de la pointe d'une balise. */
fun dessinerForme(classe: Classe, fondFonce: Boolean, ecran: DisplayMetrics, cap: Int = 0): Bitmap = when {
    classe.motif.oriente -> dessinerBalise(classe, fondFonce, ecran, cap)
    classe.motif == Motif.ARBRE -> dessinerArbre(classe, fondFonce, ecran)
    else -> dessinerTriangle(classe, fondFonce, ecran)
}

/** Le sapin du bandeau, toujours droit. Une image par direction : une seule couche les dessine donc sans mêler deux balises. */
private fun dessinerBalise(classe: Classe, fondFonce: Boolean, ecran: DisplayMetrics, cap: Int): Bitmap {
    val cote = (32 * ecran.density).toInt()
    val image = Bitmap.createBitmap(ecran, cote, cote, Bitmap.Config.ARGB_8888)
    val toile = Canvas(image)
    // Centre en (0, 0), une unité par point d'écran.
    toile.translate(cote / 2f, cote / 2f)
    toile.scale(ecran.density, ecran.density)
    val halo = couleurHalo(fondFonce)
    val couleur = classe.couleur(fondFonce)
    val fond = if (classe.motif == Motif.BALISE) couleur else halo
    val rond = Path().apply {
        moveTo(0f, -13.2f)
        lineTo(5.4f, -7.4f)
        arcTo(RectF(-9.2f, -9.2f, 9.2f, 9.2f), -54f, 288f)
        close()
    }
    val pinceau = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND }
    fun tracer(forme: Path, teinte: Int, trait: Float) {
        pinceau.color = teinte
        pinceau.style = if (trait == 0f) Paint.Style.FILL else Paint.Style.FILL_AND_STROKE
        pinceau.strokeWidth = trait
        toile.drawPath(forme, pinceau)
    }
    toile.save()
    toile.rotate(cap * 360f / CAPS)
    tracer(rond, halo, 4.4f)
    tracer(rond, couleur, 1.7f)
    if (fond != couleur) {
        toile.scale(0.84f, 0.84f)
        tracer(rond, fond, 0f)
    }
    toile.restore()
    // Même tracé que ic_arbre, ramené au centre.
    toile.scale(0.6f, 0.6f)
    tracer(SAPIN, if (fond == couleur) halo else couleur, 0f)
    return image
}

private val SAPIN by lazy {
    Path().apply {
        val points = listOf(
            0f to -9.75f, 5.2f to -2.25f, 2.9f to -2.25f, 7.5f to 4.75f, 1.4f to 4.75f, 1.4f to 9.75f,
            -1.4f to 9.75f, -1.4f to 4.75f, -7.5f to 4.75f, -2.9f to -2.25f, -5.2f to -2.25f,
        )
        points.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x, y) else lineTo(x, y) }
        close()
    }
}

/** Vieil arbre aux branches visibles, avec une médaille étoilée. Seul le feuillage prend la couleur de la classe. */
private fun dessinerArbre(classe: Classe, fondFonce: Boolean, ecran: DisplayMetrics): Bitmap {
    val cote = (32 * ecran.density).toInt()
    val image = Bitmap.createBitmap(ecran, cote, cote, Bitmap.Config.ARGB_8888)
    val toile = Canvas(image)
    // Centre en (0, 0), une unité par point d'écran.
    toile.translate(cote / 2f, cote / 2f)
    toile.scale(ecran.density, ecran.density)
    val halo = couleurHalo(fondFonce)
    val pinceau = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 4.2f
    }
    fun tracer(forme: Path, teinte: Int, bordure: Boolean = false) {
        pinceau.color = teinte
        pinceau.style = if (bordure) Paint.Style.FILL_AND_STROKE else Paint.Style.FILL
        toile.drawPath(forme, pinceau)
    }
    toile.save()
    toile.translate(-1.4f, -0.4f)
    toile.scale(0.94f, 0.94f)
    tracer(FEUILLAGE, halo, bordure = true)
    tracer(TRONC, halo, bordure = true)
    tracer(FEUILLAGE, classe.couleur(fondFonce))
    tracer(TRONC, if (fondFonce) BOIS_CLAIR else BOIS)
    toile.restore()
    pinceau.color = halo
    toile.drawCircle(MEDAILLE_X, MEDAILLE_Y, 7f, pinceau)
    pinceau.color = if (fondFonce) OR_CLAIR else OR
    toile.drawCircle(MEDAILLE_X, MEDAILLE_Y, 5.7f, pinceau)
    tracer(ETOILE, halo)
    return image
}

private const val BOIS = 0xFF4E342E.toInt()
private const val BOIS_CLAIR = 0xFF5D4037.toInt()
private const val OR = 0xFFB86E00.toInt()
private const val OR_CLAIR = 0xFFFFD166.toInt()
private const val MEDAILLE_X = 8.8f
private const val MEDAILLE_Y = 8.4f

private val FEUILLAGE by lazy {
    Path().apply {
        addCircle(-8.6f, -2.2f, 4.4f, Path.Direction.CW)
        addCircle(-6.2f, -7.2f, 4.6f, Path.Direction.CW)
        addCircle(-0.8f, -9.6f, 4.6f, Path.Direction.CW)
        addCircle(4.6f, -7.4f, 4.6f, Path.Direction.CW)
        addCircle(8.2f, -2.6f, 4.4f, Path.Direction.CW)
        addCircle(-3f, -3.4f, 5f, Path.Direction.CW)
        addCircle(3f, -3f, 5f, Path.Direction.CW)
        addCircle(0f, -1.6f, 4.2f, Path.Direction.CW)
    }
}

private val TRONC by lazy {
    Path().apply {
        moveTo(-2.6f, 13.4f)
        cubicTo(-1.9f, 10.2f, -1.9f, 7.4f, -2.2f, 4.8f)
        lineTo(-7.6f, -1.2f)
        lineTo(-6.4f, -2.2f)
        lineTo(-1.4f, 1.8f)
        lineTo(-1f, -6.4f)
        lineTo(0.6f, -6.4f)
        lineTo(1f, 0.6f)
        lineTo(5.4f, -3.8f)
        lineTo(6.6f, -2.8f)
        lineTo(2.2f, 3.6f)
        cubicTo(2f, 7.2f, 2.2f, 10.4f, 3.2f, 13.4f)
        close()
    }
}

private val ETOILE by lazy {
    Path().apply {
        for (i in 0 until 10) {
            val rayon = if (i % 2 == 0) 4.5 else 2.0
            val x = MEDAILLE_X + (rayon * sin(i * PI / 5)).toFloat()
            val y = MEDAILLE_Y + 0.2f - (rayon * cos(i * PI / 5)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

/** Triangle bordé d'un trait qui le détache du fond. Le triangle creux se distingue du plein sans la couleur. */
private fun dessinerTriangle(classe: Classe, fondFonce: Boolean, ecran: DisplayMetrics): Bitmap {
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
    val contour = couleurHalo(fondFonce)
    val couleur = classe.couleur(fondFonce)
    pinceau.style = Paint.Style.FILL_AND_STROKE
    tracer(contour, 5f)
    if (classe.motif == Motif.TRIANGLE_CREUX) pinceau.style = Paint.Style.STROKE
    tracer(couleur, 2f)
    return image
}

/** Couche unique des tuiles, écrite par `outils/paquets/facultatives.py`. */
private const val OBJETS = "objets"

/** Montre ou cache les couches facultatives et leurs classes, sans recharger la carte. */
fun Style.appliquerFacultatives(affichage: Affichage, couches: List<CoucheInstallee>) {
    for ((definition) in couches) {
        for (classe in definition.classes) {
            val visible = affichage.montre(definition) && affichage.montre(definition, classe)
            val nom = identifiant(definition, classe)
            for (dessin in listOfNotNull(getLayer(nom), getLayer("$nom-bord"), getLayer("$nom-texte"))) {
                dessin.setProperties(visibility(if (visible) Property.VISIBLE else Property.NONE))
            }
        }
    }
}

/** Du plus près au plus loin du doigt, pour choisir le bon chemin là où il y en a plusieurs. */
private val MARGES_TOUCHER_DP = listOf(0, 3, 8, 14)

/**
 * Une surface sans contour couvre de grandes étendues : seul compte l'endroit exact du doigt. De loin, une marge ferait dire à la fiche
 * qu'un endroit sans couleur est couvert, à des kilomètres près.
 */
internal fun margesToucher(couche: CoucheFacultative): List<Int> =
    if (couche.geometrie == Geometrie.SURFACE && couche.classes.all { it.opacite != null }) listOf(0) else MARGES_TOUCHER_DP

/** Un objet au plus par couche visible, le plus proche de [touche]. */
fun MapLibreMap.objetsTouches(touche: LatLng, densite: Float, couches: List<CoucheInstallee>): List<ObjetTouche> {
    val doigt = projection.toScreenLocation(touche)
    return couches.mapNotNull { (definition) ->
        val noms = definition.classes.map { identifiant(definition, it) }.toTypedArray()
        val objet = margesToucher(definition).firstNotNullOfOrNull {
            val marge = it * densite
            if (it == 0) {
                queryRenderedFeatures(doigt, *noms).firstOrNull()
            } else {
                queryRenderedFeatures(RectF(doigt.x - marge, doigt.y - marge, doigt.x + marge, doigt.y + marge), *noms).firstOrNull()
            }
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
            latin = definition.latin,
        )
    }
}

internal fun texteNombre(valeur: Double) =
    if (valeur % 1.0 == 0.0) valeur.toLong().toString() else valeur.toString().replace('.', ',')
