package ca.territoirelibre.app.carte

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StyleCarteTest {
    private val modele = File("src/main/assets/style.json").readText()

    @Test
    fun `chaque couleur est definie dans les deux themes`() {
        val clair = construireStyle(modele, sombre = false, source = "base-1")
        val sombre = construireStyle(modele, sombre = true, source = "base-1")
        assertFalse(clair.contains("\"@"))
        assertFalse(sombre.contains("\"@"))
        assertNotEquals(clair, sombre)
    }

    @Test
    fun `les couches lisent la source demandee`() {
        val style = construireStyle(modele, sombre = false, source = "base-7")
        assertEquals(modele.split("\"@source\"").size, style.split("\"source\": \"base-7\"").size)
        assertTrue(style.contains("base-7"))
    }

    @Test
    fun `le style et les polices ne font appel a aucune adresse Internet`() {
        assertFalse(modele.contains("http"))
        val polices = Regex("Noto Sans \\w+").findAll(modele).map { it.value }.toSet()
        for (police in polices) {
            assertTrue(police, File("src/main/assets/polices/$police/0-255.pbf").exists())
        }
    }
}
