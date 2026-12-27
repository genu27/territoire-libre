package ca.territoirelibre.app.points

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.DisplayMetrics
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp

/** Côté de l'image d'une icône, sur la carte et dans l'application. */
const val COTE_ICONE_DP = 36

/** La forme occupe un carré de 48, avec 2 de marge pour le contour blanc. */
private const val COTE_DESSIN = 52f

private fun chemin(trace: String): Path =
    PathParser().parsePathString(trace).toPath().asAndroidPath().apply { fillType = Path.FillType.EVEN_ODD }

/** Icône dans la forme et la couleur de sa famille. Le contour blanc la détache de tous les fonds. */
fun dessinerIcone(icone: IconePoint, ecran: DisplayMetrics): Bitmap {
    val cote = (COTE_ICONE_DP * ecran.density).toInt()
    val image = Bitmap.createBitmap(ecran, cote, cote, Bitmap.Config.ARGB_8888)
    val toile = Canvas(image).apply {
        scale(cote / COTE_DESSIN, cote / COTE_DESSIN)
        translate(2f, 2f)
    }
    val pinceau = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    fun tracer(trace: Path, couleur: Int, style: Paint.Style, trait: Float = 0f) {
        pinceau.color = couleur
        pinceau.style = style
        pinceau.strokeWidth = trait
        toile.drawPath(trace, pinceau)
    }
    val famille = icone.famille
    val forme = chemin(famille.forme)
    tracer(forme, Color.WHITE, Paint.Style.FILL_AND_STROKE, 5f)
    tracer(forme, famille.argb, Paint.Style.FILL_AND_STROKE, 1f)
    toile.translate(famille.x, famille.y)
    toile.scale(famille.echelle, famille.echelle)
    toile.translate(-12f, -12f)
    for (couche in icone.dessin.split('|')) {
        val genre = couche.substringBefore(' ')
        val couleur = if (genre[0] == 'P' || genre[0] == 'T') famille.encre else famille.argb
        val style = if (genre.length == 1) Paint.Style.FILL else Paint.Style.STROKE
        tracer(chemin(couche.substringAfter(' ')), couleur, style, genre.drop(1).toFloatOrNull() ?: 0f)
    }
    return image
}

/** Épingle dont la pointe touche le bas de l'image. Le contour blanc la détache de tous les fonds. */
fun dessinerRepere(argb: Int, ecran: DisplayMetrics): Bitmap {
    val image = Bitmap.createBitmap(ecran, (26 * ecran.density).toInt(), (34 * ecran.density).toInt(), Bitmap.Config.ARGB_8888)
    val toile = Canvas(image).apply { scale(ecran.density, ecran.density) }
    // Les droites qui descendent vers la pointe sont tangentes au cercle.
    val epingle = Path().apply {
        arcTo(RectF(2f, 2f, 24f, 24f), 144.6f, 250.8f)
        lineTo(13f, 32f)
        close()
    }
    val pinceau = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 4f
        strokeJoin = Paint.Join.ROUND
    }
    toile.drawPath(epingle, pinceau)
    pinceau.style = Paint.Style.FILL
    pinceau.color = argb
    toile.drawPath(epingle, pinceau)
    pinceau.color = Color.WHITE
    toile.drawCircle(13f, 13f, 4f, pinceau)
    return image
}

/** Épingle simple, de la couleur [argb] du groupe, si [icone] est nulle. [description] : nulle si le nom de l'icône est déjà écrit à côté. */
@Composable
fun ImageIcone(icone: IconePoint?, argb: Int, description: String?, modifier: Modifier = Modifier) {
    val ecran = LocalResources.current.displayMetrics
    val image = remember(icone, argb, ecran.density) {
        (if (icone == null) dessinerRepere(argb, ecran) else dessinerIcone(icone, ecran)).asImageBitmap()
    }
    Image(image, description, modifier.size(COTE_ICONE_DP.dp), contentScale = ContentScale.Inside)
}
