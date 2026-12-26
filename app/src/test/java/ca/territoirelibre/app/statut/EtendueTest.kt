package ca.territoirelibre.app.statut

import ca.territoirelibre.app.territoire.Affectation
import ca.territoirelibre.app.territoire.Categorie
import ca.territoirelibre.app.territoire.Lieu
import ca.territoirelibre.app.territoire.Statut
import ca.territoirelibre.app.territoire.Territoire
import ca.territoirelibre.app.territoire.Vocation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.sinh

private const val X = 75
private const val Y = 90

class EtendueTest {
    private val zecA = Contour("trq", "c", 1, "Zec A")

    private fun objet(nom: String, x1: Int, y1: Int, x2: Int, y2: Int) =
        ObjetEssai(mapOf("c" to 1, "nom" to nom), listOf(rectangle(x1, y1, x2, y2)))

    private fun tuile(vararg objets: ObjetEssai) = ecrireTuile(mapOf("trq" to objets.toList()))

    private fun longitude(x: Double) = x / 256 * 360 - 180

    private fun latitude(y: Double) = atan(sinh(PI * (1 - 2 * y / 256))) * 180 / PI

    private fun chercher(zoom: Int, tuiles: Map<Pair<Int, Int>, ByteArray>, contour: Contour = zecA) = runBlocking {
        chercherEtendue(listOf(contour), latitude(Y + 0.5), longitude(X + 0.5)) { z, x, y ->
            if (z == zoom) tuiles[x to y] else null
        }
    }

    @Test
    fun `l'etendue suit la zec dans la tuile voisine, sans les autres`() {
        val etendue = chercher(
            8,
            mapOf(
                // Le second objet porte le même nom, mais ne touche pas au premier.
                (X to Y) to tuile(objet("Zec A", 1024, 1024, 4176, 3072), objet("Zec A", 100, 100, 200, 200)),
                (X + 1 to Y) to tuile(
                    objet("Zec A", -80, 1024, 2048, 3072),
                    objet("Zec A", 3000, 0, 3500, 4000),
                    objet("Zec B", -80, 0, 4000, 4000),
                ),
            ),
        )!!
        assertEquals(longitude(X + 0.25), etendue.ouest, 1e-9)
        assertEquals(longitude(X + 1.5), etendue.est, 1e-9)
        assertEquals(latitude(Y + 0.25), etendue.nord, 1e-9)
        assertEquals(latitude(Y + 0.75), etendue.sud, 1e-9)
    }

    @Test
    fun `une zec absente ou une tuile endommagee ne donne rien`() {
        assertNull(chercher(8, mapOf((X to Y) to tuile(objet("Zec B", 0, 0, 4096, 4096)))))
        assertNull(chercher(8, mapOf((X to Y) to byteArrayOf(0x1A, 0x7F, 1))))
        assertNull(chercher(8, emptyMap()))
    }

    @Test
    fun `le contour est celui du territoire, sinon de la zone`() {
        val zec = Territoire(Categorie.ZEC, "Zec A", emptySet())
        val zones = listOf(Affectation(Vocation.MULTIPLE, false, "Zone", false), Affectation(Vocation.PROTECTION, true, "Projet", false))
        assertEquals(listOf(zecA), contours(Lieu(Statut.LIBRE, listOf(zec), zones)))
        assertEquals(listOf(zecA), contours(Lieu(Statut.PRIVE, listOf(zec), zones)))
        assertEquals(listOf(Contour("patp", "v", 1, "Zone")), contours(Lieu(Statut.LIBRE, affectations = zones)))
        assertEquals(emptyList<Contour>(), contours(Lieu(Statut.PRIVE, affectations = zones)))
        assertEquals(emptyList<Contour>(), contours(Lieu(Statut.LIBRE)))
    }
}
