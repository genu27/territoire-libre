package ca.territoirelibre.app.geo

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Rayon moyen de la Terre. La traiter comme une sphère fausse les distances d'au plus 0,5 %. */
internal const val RAYON_TERRE = 6_371_008.8

/** Distance à vol d'oiseau, en mètres. */
internal fun distance(latitude1: Double, longitude1: Double, latitude2: Double, longitude2: Double): Double {
    val phi1 = Math.toRadians(latitude1)
    val phi2 = Math.toRadians(latitude2)
    val ecartLongitude = Math.toRadians(longitude2 - longitude1)
    val h = sin((phi2 - phi1) / 2).pow(2) + cos(phi1) * cos(phi2) * sin(ecartLongitude / 2).pow(2)
    return 2 * RAYON_TERRE * asin(sqrt(h.coerceAtMost(1.0)))
}

/** Direction du second endroit vu du premier : degrés entiers de 0 à 359, à partir du nord géographique. */
internal fun relevement(latitude1: Double, longitude1: Double, latitude2: Double, longitude2: Double): Int {
    val phi1 = Math.toRadians(latitude1)
    val phi2 = Math.toRadians(latitude2)
    val ecartLongitude = Math.toRadians(longitude2 - longitude1)
    val angle = atan2(
        sin(ecartLongitude) * cos(phi2),
        cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(ecartLongitude),
    )
    return Math.floorMod((angle * 180 / PI).roundToInt(), 360)
}
