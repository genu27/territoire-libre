package ca.territoirelibre.app.carte

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

class CouchesPositionTest {
    private fun distance(y1: Double, x1: Double, y2: Double, x2: Double): Double {
        fun rad(degres: Double) = degres * PI / 180
        val h = sin(rad(y2 - y1) / 2).pow(2) + cos(rad(y1)) * cos(rad(y2)) * sin(rad(x2 - x1) / 2).pow(2)
        return 2 * 6_371_008.8 * asin(sqrt(h))
    }

    @Test
    fun `le cercle est ferme et a le bon rayon partout au Quebec`() {
        for (latitude in listOf(45.0, 53.0, 62.5)) for (rayon in listOf(5.0, 2_000.0)) {
            val sommets = cercle(latitude, -73.0, rayon)
            assertEquals(sommets.first(), sommets.last())
            for ((y, x) in sommets) assertEquals(rayon, distance(latitude, -73.0, y, x), rayon * 0.01)
        }
    }
}
