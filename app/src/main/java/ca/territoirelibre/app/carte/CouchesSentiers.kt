package ca.territoirelibre.app.carte

import ca.territoirelibre.app.parametres.Affichage
import ca.territoirelibre.app.statut.GENRES_SENTIER
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.interpolate
import org.maplibre.android.style.expressions.Expression.linear
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.match
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.expressions.Expression.zoom
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineDasharray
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

private const val PREFIXE_SENTIERS = "sentiers-evidence-"

/** Les sentiers restent sous les chemins et les rues, comme sur la carte de base. */
internal const val COUCHE_CHEMINS = "chemins"

/** La carte de base ne montre pas les sentiers de plus loin. */
private const val ZOOM_SENTIERS = 11f

/** Tirets, en largeurs de trait : partagés avec la légende. */
internal val TIRETS_SENTIER = floatArrayOf(3f, 1.2f)

internal fun couleurSentier(fondFonce: Boolean) = if (fondFonce) 0xFFFFC27A.toInt() else 0xFF7B3F00.toInt()

internal fun bordSentier(fondFonce: Boolean) = if (fondFonce) 0xFF101214.toInt() else 0xFFFFFFFF.toInt()

/** Sentiers de la carte de base, en plus visible et avec leur nom. [source] : tuiles de la carte de base. */
fun Style.Builder.avecSentiers(source: String, fondFonce: Boolean): Style.Builder {
    val couleur = couleurSentier(fondFonce)
    val bord = bordSentier(fondFonce)
    val sentiers = match(get("kind_detail"), literal(false), *GENRES_SENTIER.map { stop(it, literal(true)) }.toTypedArray())
    fun largeur(bordure: Float) =
        interpolate(linear(), zoom(), stop(11, 1f + bordure), stop(14, 2.4f + bordure), stop(18, 5f + bordure))
    // Le bord garde le trait lisible sur les couleurs du territoire.
    val traits = listOf(
        LineLayer("${PREFIXE_SENTIERS}bord", source).withProperties(lineColor(bord), lineWidth(largeur(2f))),
        LineLayer("${PREFIXE_SENTIERS}trait", source)
            .withProperties(lineColor(couleur), lineWidth(largeur(0f)), lineDasharray(TIRETS_SENTIER.toTypedArray())),
    )
    for (trait in traits) {
        trait.minZoom = ZOOM_SENTIERS
        withLayerBelow(trait.withSourceLayer("roads").withFilter(sentiers), COUCHE_CHEMINS)
    }
    val noms = SymbolLayer("${PREFIXE_SENTIERS}noms", source).withSourceLayer("roads").withFilter(sentiers).withProperties(
        symbolPlacement(Property.SYMBOL_PLACEMENT_LINE),
        symbolSpacing(300f),
        textField(get("name")),
        textFont(arrayOf("Noto Sans Medium")),
        textSize(12f),
        textColor(couleur),
        textHaloColor(bord),
        textHaloWidth(1.6f),
    )
    return withLayerBelow(noms, PREMIER_NOM)
}

/** Montre ou cache les sentiers, sans recharger la carte. Le trait mince de la carte de base reste toujours. */
fun Style.appliquerSentiers(affichage: Affichage) {
    for (couche in layers) {
        if (!couche.id.startsWith(PREFIXE_SENTIERS)) continue
        couche.setProperties(visibility(if (affichage.sentiers) Property.VISIBLE else Property.NONE))
    }
}
