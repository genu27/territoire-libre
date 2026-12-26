package ca.territoirelibre.app.position

import ca.territoirelibre.app.geo.distance
import ca.territoirelibre.app.geo.relevement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DistanceTest {
    @Test
    fun `la distance suit un méridien, un parallèle et l'antiméridien`() {
        assertEquals(111_195.0, distance(46.0, -73.0, 47.0, -73.0), 1.0)
        assertEquals(111_195.0 / 2, distance(60.0, -73.0, 60.0, -72.0), 10.0)
        assertEquals(111_195.0, distance(0.0, 179.5, 0.0, -179.5), 1.0)
        assertEquals(0.0, distance(47.0, -73.0, 47.0, -73.0), 0.0)
    }

    @Test
    fun `une courte distance reste juste`() {
        assertEquals(11.1, distance(47.0, -73.0, 47.0001, -73.0), 0.1)
    }

    @Test
    fun `de Montréal à Québec`() {
        assertEquals(233_000.0, distance(45.5019, -73.5674, 46.8139, -71.2080), 2_000.0)
        assertEquals(Direction.NORD_EST, Direction.de(relevement(45.5019, -73.5674, 46.8139, -71.2080)))
    }

    @Test
    fun `le relèvement part du nord et tourne vers l'est`() {
        assertEquals(0, relevement(47.0, -73.0, 48.0, -73.0))
        assertEquals(90, relevement(0.0, -73.0, 0.0, -72.0))
        assertEquals(180, relevement(47.0, -73.0, 46.0, -73.0))
        assertEquals(270, relevement(0.0, -73.0, 0.0, -74.0))
    }

    @Test
    fun `le relèvement n'atteint jamais 360`() {
        assertEquals(0, relevement(47.0, -73.0, 48.0, -73.001))
    }

    @Test
    fun `la direction est la plus proche des huit`() {
        assertEquals(Direction.NORD, Direction.de(22))
        assertEquals(Direction.NORD_EST, Direction.de(23))
        assertEquals(Direction.SUD_OUEST, Direction.de(245))
        assertEquals(Direction.NORD_OUEST, Direction.de(337))
        assertEquals(Direction.NORD, Direction.de(359))
    }

    @Test
    fun `jamais 1000 m`() {
        assertFalse(enKm(999.4))
        assertTrue(enKm(999.5))
    }
}
