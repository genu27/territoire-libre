package ca.territoirelibre.app.carte

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import ca.territoirelibre.app.position.EtatPosition
import ca.territoirelibre.app.position.Position
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.minutes

class CouchesPositionTest {
    private fun distance(y1: Double, x1: Double, y2: Double, x2: Double): Double {
        fun rad(degres: Double) = degres * PI / 180
        val h = sin(rad(y2 - y1) / 2).pow(2) + cos(rad(y1)) * cos(rad(y2)) * sin(rad(x2 - x1) / 2).pow(2)
        return 2 * 6_371_008.8 * asin(sqrt(h))
    }

    private fun connue(latitude: Double, precision: Float? = 8f, minutes: Int? = null) =
        EtatPosition.Connue(Position(latitude, -73.0, precision, 1.minutes), minutes, true)

    @Test
    fun `seul un ecart visible redessine la position`() {
        val ici = connue(47.0)
        // Environ 1,1 m.
        assertTrue(semblables(ici, connue(47.00001), 2.0))
        assertFalse(semblables(ici, connue(47.00001), 1.0))
        assertFalse(semblables(ici, connue(47.0, precision = 12f), 2.0))
        assertFalse(semblables(ici, connue(47.0, precision = null), 2.0))
        assertFalse(semblables(ici, connue(47.0, minutes = 1), 2.0))
        assertTrue(semblables(connue(47.0, minutes = 1), connue(47.0, minutes = 2), 2.0))
    }

    @Test
    fun `le faisceau ne compte que s'il se voit`() {
        val carte = Size(1000f, 2000f)
        val panneau = Rect(40f, 100f, 960f, 1400f)
        assertTrue(faisceauVisible(Offset(500f, 1000f), 100f, carte, null))
        assertFalse(faisceauVisible(Offset(500f, 1000f), 100f, carte, panneau))
        assertTrue(faisceauVisible(Offset(500f, 1350f), 100f, carte, panneau))
        assertTrue(faisceauVisible(Offset(-50f, 1000f), 100f, carte, null))
        assertFalse(faisceauVisible(Offset(-150f, 1000f), 100f, carte, null))
        assertFalse(faisceauVisible(Offset(500f, 2200f), 100f, carte, panneau))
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
