package ca.territoirelibre.app.conditions

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ConditionsTest {
    @Test
    fun `sans reponse valide, les conditions sont demandees`() {
        assertNull(reponseEnregistree(null, null))
        assertNull(reponseEnregistree("ACCEPTEES", null))
        assertNull(reponseEnregistree("ACCEPTEES", VERSION_CONDITIONS - 1))
        assertNull(reponseEnregistree("AUTRE", VERSION_CONDITIONS))
    }

    @Test
    fun `la reponse a la version actuelle est retenue`() {
        for (reponse in ReponseConditions.entries) {
            assertEquals(reponse, reponseEnregistree(reponse.name, VERSION_CONDITIONS))
        }
    }

    @Test
    fun `la silhouette couvre le Quebec et situe la position`() {
        val silhouette = runBlocking {
            construireSilhouette(File("src/main/assets/regions.mvt").readBytes()) { x, y ->
                File("src/main/assets/apercu/base/4/$x/$y.mvt").takeIf { it.exists() }?.readBytes()
            }
        }
        assertEquals(17, silhouette.regions.size)
        assertTrue(silhouette.eaux.isNotEmpty())
        val montreal = silhouette.situer(45.5, -73.6)!!
        val gaspe = silhouette.situer(48.8, -64.5)!!
        val ivujivik = silhouette.situer(62.4, -77.9)!!
        assertTrue(gaspe.x > montreal.x && gaspe.y < montreal.y)
        assertTrue(ivujivik.x < montreal.x && ivujivik.y < gaspe.y)
        assertNull(silhouette.situer(43.7, -79.4))
        assertNull(silhouette.situer(48.9, 2.3))
    }
}
