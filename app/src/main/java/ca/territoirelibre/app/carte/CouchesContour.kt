package ca.territoirelibre.app.carte

import ca.territoirelibre.app.geo.Contour
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.all
import org.maplibre.android.style.expressions.Expression.any
import org.maplibre.android.style.expressions.Expression.eq
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.interpolate
import org.maplibre.android.style.expressions.Expression.linear
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.expressions.Expression.zoom
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.visibility

/** Couches de tuiles et celle des [Contour]s à y chercher. De loin, seule `patp_zones` garde le nom des zones. */
private val COUCHES = mapOf("trq" to "trq", "patp" to "patp", "patp_zones" to "patp")
private const val LISERE = "contour-lisere-"
private const val TRAIT = "contour-trait-"

/** Le bleu de la position : « le territoire où vous êtes ». Le liseré blanc le détache de l'imagerie. */

/** Plus mince de loin, où les petites enclaves d'une zone se toucheraient. */
private fun largeur(supplement: Float) = interpolate(
    linear(), zoom(), stop(7, 1.2f + supplement / 3), stop(12, 3.5f + supplement),
)

/** Prépare le contour du territoire où se trouve l'utilisateur, caché jusqu'à [montrerContours]. */
fun Style.Builder.avecContours(source: String): Style.Builder {
    for ((prefixe, couleur, supplement) in listOf(Triple(LISERE, BLANC, 3f), Triple(TRAIT, BLEU, 0f))) {
        for (couche in COUCHES.keys) {
            withLayer(
                LineLayer(prefixe + couche, source).withSourceLayer(couche).withProperties(
                    lineColor(couleur), lineWidth(largeur(supplement)), lineJoin(Property.LINE_JOIN_ROUND),
                    visibility(Property.NONE),
                ),
            )
        }
    }
    return this
}

fun Style.montrerContours(contours: List<Contour>) {
    for ((couche, origine) in COUCHES) {
        val voulus = contours.filter { it.couche == origine }
        for (prefixe in listOf(LISERE, TRAIT)) {
            val ligne = getLayerAs<LineLayer>(prefixe + couche) ?: continue
            if (voulus.isNotEmpty()) {
                ligne.setFilter(
                    any(
                        *voulus.map {
                            all(eq(get(it.cle), literal(it.code)), eq(get("nom"), literal(it.nom)))
                        }.toTypedArray(),
                    ),
                )
            }
            ligne.setProperties(visibility(if (voulus.isEmpty()) Property.NONE else Property.VISIBLE))
        }
    }
}
