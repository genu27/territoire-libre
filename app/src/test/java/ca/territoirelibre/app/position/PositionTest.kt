package ca.territoirelibre.app.position

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class PositionTest {
    private val position = Position(47.6, -73.9, 8f, 100.minutes)

    private fun etat(age: Duration, exacte: Boolean = true) = etatSelonAge(position, position.instant + age, exacte)

    @Test
    fun `sans position, la recherche continue`() {
        assertEquals(EtatPosition.Recherche, etatSelonAge(null, 5.minutes, true))
    }

    @Test
    fun `une position recente est a jour`() {
        assertEquals(EtatPosition.Connue(position, null, true), etat(2.seconds))
    }

    @Test
    fun `une position sans nouvelles est signalee avec son age`() {
        assertEquals(EtatPosition.Connue(position, 1, true), etat(31.seconds))
        assertEquals(EtatPosition.Connue(position, 12, true), etat(12.minutes + 40.seconds))
    }

    @Test
    fun `une position approximative reste a jour plus longtemps`() {
        assertEquals(EtatPosition.Connue(position, null, false), etat(11.minutes, exacte = false))
        assertEquals(EtatPosition.Connue(position, 16, false), etat(16.minutes, exacte = false))
    }

    @Test
    fun `le niveau du signal suit la precision`() {
        assertEquals(listOf(3, 3, 2, 1, 1), listOf(4f, 10f, 11f, 31f, null).map { niveauGps(it, perimee = false) })
        assertEquals(0, niveauGps(4f, perimee = true))
    }

    @Test
    fun `une position identique mais plus recente n'est pas un changement`() {
        fun connue(instant: Duration, minutes: Int? = null, latitude: Double = 47.6) =
            EtatPosition.Connue(position.copy(latitude = latitude, instant = instant), minutes, true)
        assertTrue(memeEtat(connue(1.minutes), connue(2.minutes)))
        assertFalse(memeEtat(connue(1.minutes), connue(1.minutes, minutes = 1)))
        assertFalse(memeEtat(connue(1.minutes, minutes = 1), connue(1.minutes, minutes = 2)))
        assertFalse(memeEtat(connue(1.minutes), connue(2.minutes, latitude = 47.60001)))
        assertFalse(memeEtat(connue(1.minutes), EtatPosition.Recherche))
        assertTrue(memeEtat(EtatPosition.Recherche, EtatPosition.Recherche))
    }

    @Test
    fun `une position trop ancienne est oubliee`() {
        assertEquals(EtatPosition.Recherche, etat(61.minutes))
    }
}
