package ca.territoirelibre.app.points

import ca.territoirelibre.app.parametres.FormatCoordonnees
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PointsTest {
    private val camps = Groupe(id = 1, nom = "Camps", couleur = CouleurPoint.VERT.code)
    private val eau = Groupe(id = 2, nom = "Eau", couleur = CouleurPoint.BLEU.code, visible = false)

    private fun point(id: Long, nom: String, groupeId: Long? = null) =
        PointInteret(id = id, nom = nom, latitude = 47.0, longitude = -73.0, creeLe = 0, groupeId = groupeId)

    @Test
    fun `les groupes et les points suivent l'ordre alphabétique français, sans groupe à la fin`() {
        val points = listOf(point(1, "Zec"), point(2, "Érablière", 2), point(3, "Étang", 2), point(4, "Chute", 2))
        val sections = classer(listOf(eau, camps), points)
        assertEquals(listOf(camps, eau, null), sections.map { it.groupe })
        assertEquals(listOf("Chute", "Érablière", "Étang"), sections[1].points.map { it.nom })
        assertEquals(listOf("Zec"), sections[2].points.map { it.nom })
    }

    @Test
    fun `un groupe vide reste dans la liste, mais pas la section sans groupe`() {
        assertEquals(listOf(Section(camps, emptyList())), classer(listOf(camps), emptyList()))
    }

    @Test
    fun `un point dont le groupe est inconnu n'est jamais caché`() {
        val points = listOf(point(1, "A", 99), point(2, "B"))
        assertEquals(points, classer(listOf(camps), points).single { it.groupe == null }.points)
        assertEquals(2, reperes(listOf(camps), points).size)
    }

    @Test
    fun `la carte ne montre pas les groupes masqués`() {
        val reperes = reperes(listOf(camps, eau), listOf(point(1, "A", 1), point(2, "B", 2), point(3, "C")))
        assertEquals(listOf(1L to CouleurPoint.VERT.argb, 3L to CouleurPoint.SANS_GROUPE), reperes.map { it.id to it.argb })
    }

    @Test
    fun `le nom sur la carte ne garde que les caractères des polices`() {
        assertEquals("Cache à l’orignal", nomSurCarte("Cache 🦌 à l’orignal"))
        assertEquals("Été", nomSurCarte("E\u0301te\u0301"))
        assertEquals("", nomSurCarte("🦌ᐃ鹿"))
    }

    @Test
    fun `les codes de couleur sont uniques`() {
        assertEquals(CouleurPoint.entries.size, CouleurPoint.entries.map { it.code }.toSet().size)
    }

    @Test
    fun `un nom de groupe est refusé s'il désigne déjà un autre groupe`() {
        assertTrue(nomDejaPris(" camps ", listOf(camps, eau), saufId = null))
        assertFalse(nomDejaPris("Camps", listOf(camps, eau), saufId = 1))
        assertFalse(nomDejaPris("Chutes", listOf(camps, eau), saufId = null))
    }

    @Test
    fun `les coordonnées ont une virgule et les points cardinaux français`() {
        assertEquals("47,23572°\u00A0N 74,01337°\u00A0O", coordonnees(47.235721, -74.013368))
        assertEquals("1,50000°\u00A0S 2,00000°\u00A0E", coordonnees(-1.5, 2.0))
    }

    @Test
    fun `les minutes et les secondes arrondies ne donnent jamais 60`() {
        val minutes = FormatCoordonnees.MINUTES
        val secondes = FormatCoordonnees.SECONDES
        assertEquals("47°\u00A014,143′\u00A0N 74°\u00A00,802′\u00A0O", coordonnees(47.235721, -74.013368, minutes))
        assertEquals("47°\u00A014′\u00A08,6″\u00A0N 74°\u00A00′\u00A048,1″\u00A0O", coordonnees(47.235721, -74.013368, secondes))
        assertEquals("47°\u00A00,000′\u00A0N 74°\u00A00,000′\u00A0O", coordonnees(46.9999999, -73.9999999, minutes))
        assertEquals("47°\u00A00′\u00A00,0″\u00A0N 74°\u00A00′\u00A00,0″\u00A0O", coordonnees(46.9999999, -73.9999999, secondes))
    }

    @Test
    fun `la date suit l'usage québécois`() {
        val utc = ZoneId.of("UTC")
        assertEquals("1er janvier 1970, 0\u00A0h\u00A000", dateEtHeure(0, utc))
        assertEquals("24 décembre 2026, 14\u00A0h\u00A030", dateEtHeure(1_798_122_600_000, utc))
    }
}
