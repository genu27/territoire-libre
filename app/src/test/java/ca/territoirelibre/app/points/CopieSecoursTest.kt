package ca.territoirelibre.app.points

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class CopieSecoursTest {
    @get:Rule
    val dossier = TemporaryFolder()

    private val contenu = ContenuPoints(
        listOf(Groupe(3, "Érablière 🍁", CouleurPoint.BRUN.code, visible = false), Groupe(9, "Vide", 1)),
        listOf(
            PointInteret(5, "Camp", "Note\nlongue", 47.1, -73.2, 312.5, 1_798_122_600_123, 3),
            PointInteret(8, "Sans groupe", "", -1.0, 2.0, null, 0, null),
        ),
    )

    private fun copie() = CopieSecours { dossier.root }

    @Test
    fun `la copie rend exactement les points et les groupes`() {
        assertNull(copie().lire())
        copie().enregistrer(contenu)
        assertEquals(contenu, copie().lire())
        val suite = contenu.copy(points = contenu.points.take(1))
        copie().enregistrer(suite)
        assertEquals(suite, copie().lire())
    }

    @Test
    fun `une liste vide ne remplace pas une bonne copie`() {
        copie().enregistrer(contenu)
        copie().enregistrer(ContenuPoints(emptyList(), emptyList()))
        assertEquals(contenu, copie().lire())
    }

    @Test
    fun `toute copie modifiée ou tronquée est refusée`() {
        val octets = encoder(contenu)
        for (i in octets.indices) {
            val abimes = octets.copyOf().also { it[i] = (it[i] + 1).toByte() }
            assertThrows(IOException::class.java) { decoder(abimes) }
            assertThrows(IOException::class.java) { decoder(octets.copyOf(i)) }
        }
        assertArrayEquals(octets, encoder(decoder(octets)))
    }

    @Test
    fun `l'avis survit à un arrêt de l'application jusqu'à sa fermeture`() {
        copie().signaler(12)
        val suivante = copie()
        assertNull(suivante.avis.value)
        suivante.chargerAvis()
        assertEquals(12, suivante.avis.value)
        suivante.fermerAvis()
        assertNull(copie().also { it.chargerAvis() }.avis.value)
    }
}
