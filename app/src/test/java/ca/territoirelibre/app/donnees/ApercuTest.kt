package ca.territoirelibre.app.donnees

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Une tuile oubliée laisserait un rectangle gris autour des régions installées. */
class ApercuTest {
    private fun presente(z: Int, x: Int, y: Int) = File("src/main/assets", cheminApercu(z, x, y)).length() > 0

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
}
