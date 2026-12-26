package ca.territoirelibre.app.geo

import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sinh
import kotlin.math.tan

/** Tour de la Terre à l'équateur, en mètres, dans la projection des tuiles. */
private const val CIRCONFERENCE = 40_075_016.686

/**
 * Projection des cartes en tuiles : le monde y est un carré de [cote] unités, à partir du coin nord-ouest.
 * L'unité est une tuile si [cote] est le nombre de tuiles d'un zoom.
 */
internal class Mercator(private val cote: Int) {
    fun x(longitude: Double) = (longitude + 180) / 360 * cote

    fun y(latitude: Double) = (1 - asinh(tan(latitude * PI / 180)) / PI) / 2 * cote

    fun longitude(x: Double) = x / cote * 360 - 180

    fun latitude(y: Double) = atan(sinh(PI * (1 - 2 * y / cote))) * 180 / PI

    /** Longueur d'une unité à cette latitude, en mètres. */
    fun metres(latitude: Double) = CIRCONFERENCE * cos(latitude * PI / 180) / cote

    companion object {
        fun auZoom(zoom: Int) = Mercator(1 shl zoom)
    }
}
