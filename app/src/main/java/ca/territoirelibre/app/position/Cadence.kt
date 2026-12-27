package ca.territoirelibre.app.position

import ca.territoirelibre.app.geo.distance
import kotlin.math.ceil
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit

/**
 * Fréquence des positions demandées au GPS. [perimee] : âge à partir duquel une position exacte n'est plus à jour.
 * [espacee] : assez lente pour que l'utilisateur ait pu changer de terrain entre deux positions.
 */
enum class Cadence(val aPied: Duration, val enVehicule: Duration, val perimee: Duration, val espacee: Boolean) {
    RAPIDE(1.seconds, 1.seconds, 30.seconds, false),
    NORMALE(2.seconds, 2.seconds, 30.seconds, false),
    ECONOME(30.seconds, 10.seconds, 90.seconds, true),
    ;

    /** [vitesse] en mètres par seconde. */
    fun intervalle(vitesse: Double) = if (vitesse >= VITESSE_VEHICULE) enVehicule else aPied

    /**
     * Mètres que l'utilisateur a pu parcourir avant la prochaine position, à compter d'une position de cet [age].
     * Avance par intervalle entier : une valeur qui change sans arrêt ferait tout recalculer.
     */
    fun deplacementPossible(vitesse: Double, age: Duration): Double {
        if (!espacee) return 0.0
        val intervalle = intervalle(vitesse)
        val intervalles = ceil((age - RETARD_NORMAL) / intervalle).coerceAtLeast(1.0)
        // À l'arrêt, il peut se mettre à marcher sans que l'application le sache.
        return maxOf(vitesse, VITESSE_MARCHE) * intervalle.toDouble(DurationUnit.SECONDS) * intervalles
    }
}

/** Environ 11 km/h : personne ne marche aussi vite. */
internal const val VITESSE_VEHICULE = 3.0

/** Environ 5 km/h. */
internal const val VITESSE_MARCHE = 1.4

/** Le GPS répond souvent quelques secondes après le moment prévu. */
private val RETARD_NORMAL = 5.seconds

/** Assez bonne pour que le GPS se repose jusqu'à la prochaine. */
private const val PRECISION_SUFFISANTE = 30f

/** Au-delà, le GPS ne fera sans doute pas mieux. */
private val ATTENTE_PRECISION = 20.seconds

/** Vrai si [position] répond à la [demande] d'une position immédiate : plus récente, et la meilleure à espérer. */
internal fun repond(position: Position, demande: Duration): Boolean {
    val attente = position.instant - demande
    if (attente < Duration.ZERO) return false
    return position.precision?.let { it <= PRECISION_SUFFISANTE } == true || attente >= ATTENTE_PRECISION
}

/** Vitesse en mètres par seconde : celle du GPS, ou celle entre les deux positions si elle est plus grande. */
internal fun vitesse(avant: Position?, position: Position, mesuree: Float?): Double {
    val ecart = avant?.let { (position.instant - it.instant).toDouble(DurationUnit.SECONDS) } ?: 0.0
    // Entre deux positions rapprochées, l'erreur du GPS passerait pour un déplacement.
    val parcourue = if (avant != null && ecart >= 5) {
        val metres = distance(avant.latitude, avant.longitude, position.latitude, position.longitude)
        (metres - (avant.precision ?: 0f) - (position.precision ?: 0f)).coerceAtLeast(0.0) / ecart
    } else {
        0.0
    }
    return maxOf(parcourue, mesuree?.toDouble() ?: 0.0)
}
