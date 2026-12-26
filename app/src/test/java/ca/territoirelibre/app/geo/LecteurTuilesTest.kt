package ca.territoirelibre.app.geo

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class LecteurTuilesTest {
    private fun lire(source: SourceTuiles) = runBlocking { source.lireCouches(13, 1, 2, setOf("trq")) }

    @Test
    fun `chaque echec est distingue`() {
        assertEquals(LectureTuile.Absente, lire { _, _, _ -> null })
        assertEquals(LectureTuile.Endommagee, lire { _, _, _ -> byteArrayOf(0x1A, 0x7F, 1) })
        assertEquals(LectureTuile.Echec, lire { _, _, _ -> throw IOException() })
    }

    @Test
    fun `une annulation arrete la recherche au lieu de passer pour une tuile absente`() {
        assertThrows(CancellationException::class.java) { lire { _, _, _ -> throw CancellationException() } }
        assertThrows(CancellationException::class.java) {
            runBlocking {
                chercherEtendue(listOf(Contour("trq", "c", 1, "Zec A")), 47.0, -73.0) { _, _, _ -> throw CancellationException() }
            }
        }
    }
}
