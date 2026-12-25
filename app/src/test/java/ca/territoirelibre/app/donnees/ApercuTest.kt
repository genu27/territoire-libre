package ca.territoirelibre.app.donnees

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Une tuile oubliée laisserait un rectangle gris autour des régions installées. */
class ApercuTest {
    private fun presente(z: Int, x: Int, y: Int, couche: String = "base") =
        File("src/main/assets", cheminApercu(couche, z, x, y)).length() > 0

    @Test
    fun `le monde entier est couvert de loin`() {
        for (z in 0..2) for (x in 0 until (1 shl z)) for (y in 0 until (1 shl z)) {
            assertTrue("$z/$x/$y", presente(z, x, y))
        }
    }

    @Test
    fun `tout le Quebec est couvert jusqu'au zoom 6`() {
        for (x in 17..21) for (y in 17..23) {
            for (z in 3..6) {
                val ecart = 6 - z
                assertTrue("$z/${x shr ecart}/${y shr ecart}", presente(z, x shr ecart, y shr ecart))
            }
        }
    }

    @Test
    fun `les couches du territoire couvrent le nord comme le sud`() {
        // Montréal, Sept-Îles, Radisson, Kuujjuaq, Ivujivik.
        for ((x, y) in listOf(18 to 22, 20 to 21, 18 to 20, 19 to 19, 18 to 18)) {
            for (z in 4..6) assertTrue("$z", presente(z, x shr (6 - z), y shr (6 - z), "territoire"))
        }
    }
}
