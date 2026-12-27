package ca.territoirelibre.app.carte

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class SuperposesTest {
    private val centres = mapOf(1L to Offset(0f, 0f), 2L to Offset(20f, 0f), 3L to Offset(45f, 0f), 4L to Offset(200f, 0f))

    @Test
    fun `seuls les reperes qui couvrent le plus proche sont offerts, du plus pres au plus loin`() {
        assertEquals(listOf(1L, 2L), superposes(centres, Offset(2f, 0f), 32f))
        assertEquals(listOf(2L, 1L, 3L), superposes(centres, Offset(19f, 0f), 32f))
        assertEquals("un point isole s'ouvre directement", listOf(4L), superposes(centres, Offset(190f, 0f), 32f))
        assertEquals(emptyList<Long>(), superposes(emptyMap(), Offset.Zero, 32f))
    }

    @Test
    fun `des points au meme endroit sont tous offerts`() {
        assertEquals(setOf(1L, 2L), superposes(mapOf(1L to Offset(5f, 5f), 2L to Offset(5f, 5f)), Offset(6f, 5f), 32f).toSet())
    }
}
