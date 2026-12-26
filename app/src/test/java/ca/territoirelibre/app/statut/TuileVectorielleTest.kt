package ca.territoirelibre.app.statut

import ca.territoirelibre.app.geo.ObjetEssai
import ca.territoirelibre.app.geo.ecrireTuile
import ca.territoirelibre.app.geo.lireTuile
import ca.territoirelibre.app.geo.rectangle
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TuileVectorielleTest {
    private val troue = ObjetEssai(
        mapOf("d" to 2, "nom" to "Lac à l'Île"),
        listOf(rectangle(-80, -80, 3000, 3000), rectangle(1000, 1000, 2000, 2000).reversed()),
    )
    private val donnees = ecrireTuile(mapOf("tenure" to listOf(troue), "autre" to listOf(troue)))

    @Test
    fun `lit les attributs et la geometrie des couches voulues`() {
        val couches = lireTuile(donnees, setOf("tenure"))
        assertEquals(setOf("tenure"), couches.keys)
        val objet = couches.getValue("tenure").objets.single()
        assertEquals(2, objet.entier("d"))
        assertEquals("Lac à l'Île", objet.texte("nom"))
        assertEquals(null, objet.entier("absent"))
        assertArrayEquals(intArrayOf(-80, -80, 3000, -80, 3000, 3000, -80, 3000), objet.parties.first())
    }

    @Test
    fun `un trou n'appartient pas au polygone`() {
        val objet = lireTuile(donnees, setOf("tenure")).getValue("tenure").objets.single()
        assertTrue(objet.contient(500.0, 500.0))
        assertFalse(objet.contient(1500.0, 1500.0))
        assertTrue(objet.contient(2500.0, 1500.0))
        assertFalse(objet.contient(3500.0, 1500.0))
    }

    @Test
    fun `une tuile tronquee est refusee`() {
        assertThrows(RuntimeException::class.java) { lireTuile(donnees.copyOf(donnees.size - 5), setOf("tenure")) }
        assertThrows(RuntimeException::class.java) { lireTuile(ByteArray(20) { -1 }, setOf("tenure")) }
        assertTrue(lireTuile(ByteArray(0), setOf("tenure")).isEmpty())
    }
}
