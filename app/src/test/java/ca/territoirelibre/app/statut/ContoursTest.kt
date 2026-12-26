package ca.territoirelibre.app.statut

import ca.territoirelibre.app.geo.Contour
import ca.territoirelibre.app.territoire.Affectation
import ca.territoirelibre.app.territoire.Categorie
import ca.territoirelibre.app.territoire.Lieu
import ca.territoirelibre.app.territoire.Statut
import ca.territoirelibre.app.territoire.Territoire
import ca.territoirelibre.app.territoire.Vocation
import org.junit.Assert.assertEquals
import org.junit.Test

class ContoursTest {
    private val zecA = Contour("trq", "c", 1, "Zec A")

    @Test
    fun `le contour est celui du territoire, sinon de la zone`() {
        val zec = Territoire(Categorie.ZEC, "Zec A", emptySet())
        val zones = listOf(Affectation(Vocation.MULTIPLE, false, "Zone", false), Affectation(Vocation.PROTECTION, true, "Projet", false))
        assertEquals(listOf(zecA), contours(Lieu(Statut.LIBRE, listOf(zec), zones)))
        assertEquals(listOf(zecA), contours(Lieu(Statut.PRIVE, listOf(zec), zones)))
        assertEquals(listOf(Contour("patp", "v", 1, "Zone")), contours(Lieu(Statut.LIBRE, affectations = zones)))
        assertEquals(emptyList<Contour>(), contours(Lieu(Statut.PRIVE, affectations = zones)))
        assertEquals(emptyList<Contour>(), contours(Lieu(Statut.LIBRE)))
    }
}
