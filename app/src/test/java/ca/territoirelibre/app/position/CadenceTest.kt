package ca.territoirelibre.app.position

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class CadenceTest {
    private val position = Position(47.6, -73.9, 8f, 100.minutes)

    private fun etat(age: Duration, vitesse: Double = 0.0) =
        etatSelonAge(position, position.instant + age, true, Cadence.ECONOME, vitesse) as EtatPosition.Connue

    @Test
    fun `l'economie rapproche les positions en vehicule`() {
        assertEquals(30.seconds, Cadence.ECONOME.intervalle(1.4))
        assertEquals(10.seconds, Cadence.ECONOME.intervalle(8.0))
        assertEquals(2.seconds, Cadence.NORMALE.intervalle(8.0))
    }

    @Test
    fun `une position espacee reste a jour plus longtemps`() {
        assertNull(etat(89.seconds).minutes)
        assertEquals(1, etat(91.seconds).minutes)
    }

    @Test
    fun `le deplacement possible suit la vitesse et le retard`() {
        assertEquals(42.0, etat(2.seconds).deplacement, 0.01)
        assertEquals(42.0, etat(34.seconds).deplacement, 0.01)
        assertEquals(84.0, etat(40.seconds).deplacement, 0.01)
        assertEquals(110.0, etat(2.seconds, vitesse = 11.0).deplacement, 0.01)
        assertEquals(0.0, Cadence.NORMALE.deplacementPossible(11.0, 20.seconds), 0.0)
    }

    @Test
    fun `une position immediate doit etre nouvelle et assez precise`() {
        assertFalse(repond(position, position.instant + 1.seconds))
        assertTrue(repond(position, position.instant - 1.seconds))
        assertFalse(repond(position.copy(precision = 80f), position.instant - 5.seconds))
        assertTrue(repond(position.copy(precision = 80f), position.instant - 20.seconds))
    }

    @Test
    fun `la vitesse vient du GPS ou du chemin parcouru`() {
        // Environ 333 m plus au nord.
        val loin = position.copy(latitude = 47.603, instant = position.instant + 30.seconds)
        assertEquals(10.6, vitesse(position, loin, null), 0.2)
        assertEquals(15.0, vitesse(position, loin, 15f), 0.0)
        assertEquals(0.0, vitesse(null, position, null), 0.0)
        // L'erreur du GPS n'est pas un déplacement.
        assertEquals(0.0, vitesse(position, position.copy(latitude = 47.6001, instant = loin.instant), null), 0.0)
        assertEquals(0.0, vitesse(position, loin.copy(instant = position.instant + 2.seconds), null), 0.0)
    }
}
