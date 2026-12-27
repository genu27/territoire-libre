package ca.territoirelibre.app.points

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AjoutTest {
    private val ajout = Ajout(point = 3, creeLe = 0)

    @Test
    fun `le nom, puis l'icone, puis le groupe`() {
        val etapes = generateSequence(ajout) { it.suivante() }.map { it.etape }.toList()
        assertEquals(listOf(EtapeAjout.NOM, EtapeAjout.ICONE, EtapeAjout.GROUPE, EtapeAjout.FIN), etapes)
        assertEquals("choisir dans la recherche mene aussi au groupe", EtapeAjout.GROUPE, ajout.a(EtapeAjout.CHERCHER).suivante()?.etape)
    }

    @Test
    fun `le retour revient d'une etape, puis ferme`() {
        assertEquals(EtapeAjout.ICONE, ajout.a(EtapeAjout.GROUPE).precedente()?.etape)
        assertEquals(EtapeAjout.ICONE, ajout.a(EtapeAjout.CHERCHER).precedente()?.etape)
        assertEquals(EtapeAjout.NOM, ajout.a(EtapeAjout.ICONE).precedente()?.etape)
        assertNull(ajout.precedente())
        assertNull(ajout.a(EtapeAjout.FIN).precedente())
    }

    @Test
    fun `apres le resume, le nom revient au resume au lieu d'annuler le point`() {
        assertFalse(ajout.a(EtapeAjout.GROUPE).revu)
        val revu = ajout.a(EtapeAjout.FIN).a(EtapeAjout.NOM)
        assertTrue(revu.revu)
        assertEquals(EtapeAjout.FIN, revu.precedente()?.etape)
    }

    @Test
    fun `un point sans nom prend celui de son icone, sinon la date`() {
        assertEquals("Camp", ajout.copy(nom = " Camp ").nomComplet("Orignal", "Point du 1er mai"))
        assertEquals("Orignal", ajout.copy(nom = "  ").nomComplet("Orignal", "Point du 1er mai"))
        assertEquals("Point du 1er mai", ajout.nomComplet(null, "Point du 1er mai"))
    }

    @Test
    fun `changer d'etape n'ecrit rien`() {
        assertTrue(ajout.memeContenu(ajout.a(EtapeAjout.FIN)))
        assertFalse(ajout.memeContenu(ajout.copy(nom = "a")))
        assertFalse(ajout.memeContenu(ajout.copy(icone = IconePoint.ORIGNAL)))
    }

    @Test
    fun `les dernieres icones utilisees viennent en premier, sans repetition`() {
        fun point(id: Long, icone: String?) = PointInteret(id, "", latitude = 0.0, longitude = 0.0, creeLe = 0, icone = icone)
        val points = listOf(point(1, "TENTE"), point(4, "ORIGNAL"), point(2, "ORIGNAL"), point(3, null), point(5, "INCONNUE"))
        val proposees = iconesProposees(points, IconePoint.DANGER)
        assertEquals(listOf(IconePoint.DANGER, IconePoint.ORIGNAL, IconePoint.TENTE), proposees.take(3))
        assertEquals(8, proposees.size)
        assertEquals(proposees.distinct(), proposees)
        assertEquals(8, iconesProposees(emptyList(), null).size)
    }
}
