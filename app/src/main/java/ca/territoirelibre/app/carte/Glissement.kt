package ca.territoirelibre.app.carte

import android.annotation.SuppressLint
import android.graphics.PointF
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.points.Dessin
import ca.territoirelibre.app.points.PartieTouchee
import org.maplibre.android.maps.MapLibreMap
import kotlin.math.hypot

/**
 * Fait glisser les coins du dessin. Le geste n'est pris que s'il commence sur un coin ou le milieu d'un côté : ailleurs,
 * la carte se déplace comme d'habitude. Un geste sans mouvement reste un toucher.
 */
internal class Glissement(
    private val carte: MapLibreMap,
    private val densite: Float,
    private val seuil: Int,
    private val dessin: () -> Dessin?,
    private val toucher: (Endroit, PartieTouchee) -> Unit,
    private val glisser: (Dessin?) -> Unit,
    private val terminer: (Dessin) -> Unit,
) : View.OnTouchListener {
    private var depart: Dessin? = null
    private var partie = PartieTouchee(0)
    private var debut = PointF()

    /** Du doigt au centre du coin, pour que celui-ci ne saute pas sous le doigt. */
    private var ecart = PointF()
    private var resultat: Dessin? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouch(vue: View, geste: MotionEvent): Boolean {
        if (geste.actionMasked == MotionEvent.ACTION_DOWN) {
            depart = null
            resultat = null
            val actuel = dessin() ?: return false
            debut = PointF(geste.x, geste.y)
            partie = carte.partieTouchee(carte.projection.fromScreenLocation(debut), actuel, densite) ?: return false
            val sommet = if (partie.milieu) actuel.milieu(partie.rang) else actuel.coins[partie.rang]
            val centre = carte.projection.toScreenLocation(sommet.versLatLng())
            ecart = PointF(centre.x - debut.x, centre.y - debut.y)
            depart = actuel
            return true
        }
        val origine = depart ?: return false
        when (geste.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (resultat == null && hypot(geste.x - debut.x, geste.y - debut.y) < seuil) return true
                val endroit = carte.projection.fromScreenLocation(PointF(geste.x + ecart.x, geste.y + ecart.y)).versEndroit()
                resultat = origine.glisser(partie, endroit).also(glisser)
            }
            MotionEvent.ACTION_UP -> {
                val fini = resultat
                depart = null
                if (fini == null) {
                    toucher(carte.projection.fromScreenLocation(debut).versEndroit(), partie)
                } else {
                    terminer(fini.copy(choisi = null))
                    glisser(null)
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                depart = null
                if (resultat != null) {
                    glisser(origine)
                    glisser(null)
                }
            }
        }
        return true
    }
}
