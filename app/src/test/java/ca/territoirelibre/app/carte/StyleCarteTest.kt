package ca.territoirelibre.app.carte

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StyleCarteTest {
    private val modele = File("src/main/assets/style.json").readText()

    @Test
    fun `chaque couleur est definie dans les deux themes`() {
        val clair = construireStyle(modele, sombre = false, satellite = false, source = "base-1")
        val sombre = construireStyle(modele, sombre = true, satellite = false, source = "base-1")
        val satellite = construireStyle(modele, sombre = false, satellite = true, source = "base-1")
        for (style in listOf(clair, sombre, satellite)) assertFalse(style.contains("\"@"))
        assertEquals(3, setOf(clair, sombre, satellite).size)
    }

    @Test
    fun `les couches lisent la source demandee`() {
        val style = construireStyle(modele, sombre = false, satellite = false, source = "base-7")
        assertEquals(modele.split("\"@source\"").size, style.split("\"source\": \"base-7\"").size)
        assertTrue(style.contains("base-7"))
    }

    @Test
    fun `le territoire se place sous une couche qui existe`() {
        assertTrue(modele.contains("\"id\": \"$COUCHE_AU_DESSUS\""))
    }

    @Test
    fun `les sentiers se placent sous des couches qui existent`() {
        for (repere in listOf(COUCHE_CHEMINS, PREMIER_NOM)) assertTrue(repere, modele.contains("\"id\": \"$repere\""))
    }

    @Test
    fun `le statut des terres se place sous toute l'eau`() {
        val couches = Regex("\"id\": \"([^\"]+)\".*?\"type\": \"([^\"]+)\".*").findAll(modele).toList()
        val eau = couches.indexOfFirst { it.groupValues[1] == COUCHE_EAU }
        assertTrue(eau >= 0)
        assertEquals(eau, couches.indexOfFirst { it.value.contains("\"source-layer\": \"water\"") })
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
