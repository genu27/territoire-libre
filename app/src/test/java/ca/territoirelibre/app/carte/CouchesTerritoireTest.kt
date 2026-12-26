package ca.territoirelibre.app.carte

import ca.territoirelibre.app.parametres.OPACITES
import ca.territoirelibre.app.territoire.GroupeTerritoires
import ca.territoirelibre.app.territoire.Vocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Les codes viennent des tuiles : voir « Tuiles de territoire » dans `docs/DONNEES.md`. */
class CouchesTerritoireTest {
    @Test
    fun `chaque vocation a son code et sa couleur`() {
        assertEquals((1..7).toList(), Vocation.entries.map { it.code })
        assertEquals(7, Vocation.entries.map { it.couleur }.toSet().size)
    }

    @Test
    fun `chaque categorie appartient a un seul groupe`() {
        assertEquals((1..17).toList(), GroupeTerritoires.entries.flatMap { it.codes }.sorted())
    }

    @Test
    fun `l'opacite reste entre 0 et 1, et plus faible sur l'imagerie`() {
        for (opacite in OPACITES) {
            assertTrue(opaciteAffectation(opacite, satellite = false) in 0.1f..1f)
            assertTrue(opaciteAffectation(opacite, satellite = true) < opaciteAffectation(opacite, satellite = false))
            assertTrue(opaciteHachures(opacite) in 0.1f..1f)
        }
    }

    @Test
    fun `les groupes se distinguent aussi sans la couleur`() {
        val groupes = GroupeTerritoires.entries
        assertEquals(groupes.size, groupes.map { it.hachures }.toSet().size)
    }
}
