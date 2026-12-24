package ca.territoirelibre.app.carte

import org.junit.Assert.assertEquals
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
    fun `les groupes se distinguent aussi sans la couleur`() {
        val groupes = GroupeTerritoires.entries
        assertEquals(groupes.size, groupes.map { it.hachures }.toSet().size)
    }
}
