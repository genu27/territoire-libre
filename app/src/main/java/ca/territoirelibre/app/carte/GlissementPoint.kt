package ca.territoirelibre.app.carte

import android.annotation.SuppressLint
import android.graphics.PointF
import android.view.MotionEvent
import android.view.View
import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.points.Repere
import org.maplibre.android.maps.MapLibreMap
import kotlin.math.hypot

/**
 * Déplace un point avec le doigt : [prendre] après un appui long, ou dès le premier contact pour le point [direct], tout
 * juste ajouté. Ailleurs, la carte garde tous ses gestes.
 */
internal class GlissementPoint(
    private val carte: MapLibreMap,
    private val densite: Float,
    private val seuil: Int,
    /** Point qui se déplace sans appui long, ou nul. */
    private val direct: () -> Repere?,
    /** Reçoit le point à chaque mouvement. */
    private val montrer: (Repere) -> Unit,
    /** Le point n'a pas bougé : tout redevient comme avant. */
    private val abandonner: () -> Unit,
    /** Appui long sans mouvement. */
    private val toucher: (Repere) -> Unit,
    private val terminer: (Repere) -> Unit,
) : View.OnTouchListener {
    private var pris: Repere? = null
    private var resultat: Repere? = null
    private var apresAppui = false
    private var debut = PointF()

    /** Du doigt à l'endroit du point, pour que celui-ci ne saute pas. */
    private var ecart = PointF()

    fun prendre(repere: Repere, doigt: PointF, apresAppui: Boolean = true) {
        val place = carte.projection.toScreenLocation(Endroit(repere.latitude, repere.longitude).versLatLng())
        pris = repere
        resultat = null
        debut = doigt
        ecart = PointF(place.x - doigt.x, place.y - doigt.y)
        this.apresAppui = apresAppui
        // Agrandi : l'utilisateur voit qu'il le tient.
        if (apresAppui) montrer(repere)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouch(vue: View, geste: MotionEvent): Boolean {
        if (geste.actionMasked == MotionEvent.ACTION_DOWN) {
            pris = null
            val repere = direct() ?: return false
            val doigt = PointF(geste.x, geste.y)
            val centre = carte.centreRepere(repere, densite)
            if (hypot(centre.x - doigt.x, centre.y - doigt.y) > RAYON_PRISE_DP * densite) return false
            prendre(repere, doigt, apresAppui = false)
            return true
        }
        val repere = pris ?: return false
        when (geste.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (resultat == null && hypot(geste.x - debut.x, geste.y - debut.y) < seuil) return true
                val endroit = carte.projection.fromScreenLocation(PointF(geste.x + ecart.x, geste.y + ecart.y)).versEndroit()
                resultat = repere.copy(latitude = endroit.latitude, longitude = endroit.longitude).also(montrer)
            }
            MotionEvent.ACTION_UP -> {
                val fini = resultat
                pris = null
                if (fini != null) {
                    terminer(fini)
                } else {
                    abandonner()
                    if (apresAppui) toucher(repere)
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                pris = null
                abandonner()
            }
        }
        return true
    }
}

private const val RAYON_PRISE_DP = 28
