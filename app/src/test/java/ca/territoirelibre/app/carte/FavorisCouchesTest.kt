package ca.territoirelibre.app.carte

import org.junit.Assert.assertEquals
import org.junit.Test

class FavorisCouchesTest {
    private val favoris = listOf("a", "b", "c")

    @Test
    fun `une étoile ajoute à la fin, puis retire`() {
        assertEquals(listOf("a", "b", "c", "d"), favoris.epingler("d"))
        assertEquals(listOf("a", "c"), favoris.epingler("b"))
    }

    @Test
    fun `un favori prend le rang voulu`() {
        assertEquals(listOf("c", "a", "b"), favoris.deplacer("c", 0))
        assertEquals(listOf("b", "c", "a"), favoris.deplacer("a", 2))
        assertEquals(favoris, favoris.deplacer("b", 1))
    }

    @Test
    fun `une ligne glissée passe sa voisine à la moitié de sa hauteur`() {
        val hauteurs = listOf(100, 200, 100)
        assertEquals(0, rangVise(hauteurs, 0, 100f))
        assertEquals(1, rangVise(hauteurs, 0, 101f))
        assertEquals(2, rangVise(hauteurs, 0, 251f))
        assertEquals(0, rangVise(hauteurs, 2, -900f))
        assertEquals(1, rangVise(hauteurs, 1, 0f))
    }

    @Test
    fun `une couche désinstallée garde sa place`() {
        assertEquals(listOf("c", "b", "a"), favoris.ranger(listOf("c", "a")))
    }

    @Test
    fun `un favori retiré pendant le geste ne revient pas`() {
        assertEquals(listOf("c", "a"), listOf("a", "c").ranger(listOf("c", "b", "a")))
    }
}
