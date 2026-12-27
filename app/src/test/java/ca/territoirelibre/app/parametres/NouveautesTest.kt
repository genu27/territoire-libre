package ca.territoirelibre.app.parametres

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NouveautesTest {
    private val journal = """
        # Journal

        ## 0.2.1 (3 mars 2027)

        ### Ajouté

        - Un.
        - Deux.

        ### À savoir

        - Attention.

        ### Corrigé

        - Trois.
        - Quatre.

        ## 0.2.0 (1er mars 2027)

        ### Modifié

        - Ancien.
    """.trimIndent()

    @Test
    fun `chaque version garde ses rubriques`() {
        val (recente, ancienne) = lireJournal(journal)
        assertEquals("0.2.1" to "3 mars 2027", recente.numero to recente.date)
        assertEquals(listOf("Ajouté", "À savoir", "Corrigé"), recente.rubriques.map { it.titre })
        assertEquals(listOf(Rubrique("Modifié", listOf("Ancien."))), ancienne.rubriques)
    }

    @Test
    fun `l'annonce donne trois nouveautes au plus, sans mise en garde`() {
        val (recente, ancienne) = lireJournal(journal)
        assertEquals(listOf("Un.", "Deux.", "Trois."), recente.principales())
        assertEquals(listOf("Ancien."), ancienne.principales())
    }

    @Test
    fun `le vrai journal se lit en entier`() {
        val texte = File("../CHANGELOG.md").readText()
        val versions = lireJournal(texte)
        assertEquals(texte.lines().count { it.startsWith("## ") }, versions.size)
        assertEquals(texte.lines().count { it.startsWith("- ") }, versions.sumOf { v -> v.rubriques.sumOf { it.elements.size } })
        assertTrue(versions.all { it.principales().isNotEmpty() })
    }
}
