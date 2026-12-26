package ca.territoirelibre.app.statut

import ca.territoirelibre.app.geo.ObjetEssai
import ca.territoirelibre.app.geo.ecrireTuile
import ca.territoirelibre.app.geo.lireTuile
import ca.territoirelibre.app.geo.rectangle
import ca.territoirelibre.app.territoire.Affectation
import ca.territoirelibre.app.territoire.Statut
import ca.territoirelibre.app.territoire.Vocation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.sinh

private const val X = 2414
private const val Y = 2875

/** Tuile en Mauricie. Ses unités mesurent environ 0,8 m. */
class RechercheStatutTest {
    private val partout = listOf(rectangle(-80, -80, 4176, 4176))
    private val quebec = ObjetEssai(mapOf("r" to 4), partout)
    private val tuile = ecrireTuile(
        mapOf(
            "regions" to listOf(quebec),
            "tenure" to listOf(
                ObjetEssai(mapOf("d" to 1, "m" to 1), listOf(rectangle(-80, -80, 2000, 4176))),
                ObjetEssai(mapOf("d" to 2, "m" to 20), listOf(rectangle(2000, -80, 4176, 4176))),
            ),
            "trq" to listOf(
                ObjetEssai(mapOf("c" to 1, "nom" to "Zec A", "d" to 8), listOf(rectangle(-80, -80, 4176, 1000))),
            ),
            "patp" to listOf(ObjetEssai(mapOf("v" to 6, "p" to 1, "nom" to "Refuge"), partout)),
            "patp_points" to listOf(
                ObjetEssai(mapOf("v" to 4, "nom" to "Halte"), listOf(listOf(3000 to 3000)), genre = 1),
            ),
        ),
    )

    private fun recherche(
        tuiles: Map<Pair<Int, Int>, ByteArray> = mapOf((X to Y) to tuile),
        installees: Set<Int> = setOf(4),
    ) = RechercheStatut(installees, { File("src/main/assets/regions.mvt").readBytes() }) { z, x, y ->
        assertEquals(13, z)
        tuiles[x to y]
    }

    private fun RechercheStatut.a(u: Int, v: Int, precision: Double? = null, tolerance: Double = 0.0) = runBlocking {
        val longitude = (X + u / 4096.0) / 8192 * 360 - 180
        val latitude = atan(sinh(PI * (1 - 2 * (Y + v / 4096.0) / 8192))) * 180 / PI
        chercher(latitude, longitude, precision, tolerance)
    }

    @Test
    fun `trouve le statut, le territoire et la vocation`() {
        val libre = recherche().a(500, 3000)
        assertEquals(Statut.LIBRE, libre.statut)
        assertTrue(libre.territoires.isEmpty())
        assertEquals(listOf(Affectation(Vocation.PROTECTION_STRICTE, true, "Refuge", false)), libre.affectations)
        val prive = recherche().a(3000, 500)
        assertEquals(Statut.PRIVE, prive.statut)
        assertEquals("Zec A", prive.territoires.single().nom)
        assertTrue(prive.territoires.single().saumonSeulement)
    }

    @Test
    fun `signale une limite seulement dans le rayon de precision`() {
        assertFalse(recherche().a(1900, 3000, precision = 40.0).limiteProche)
        assertTrue(recherche().a(1900, 3000, precision = 120.0).limiteProche)
        assertTrue(recherche().a(500, 1020, precision = 40.0).limiteProche)
        assertFalse(recherche().a(1999, 3000).limiteProche)
    }

    @Test
    fun `cherche les limites dans la tuile voisine`() {
        val voisine = ecrireTuile(
            mapOf(
                "regions" to listOf(quebec),
                "tenure" to listOf(ObjetEssai(mapOf("d" to 1, "m" to 1), partout)),
            ),
        )
        // La tuile voisine est publique, et celle-ci privée jusqu'à son bord.
        val deux = recherche(mapOf((X to Y) to tuile, (X + 1 to Y) to voisine))
        assertTrue(deux.a(4090, 3000, precision = 30.0).limiteProche)
        // Une carte absente ne crée pas de limite.
        assertFalse(recherche(installees = emptySet()).a(4090, 3000, precision = 30.0).limiteProche)
    }

    @Test
    fun `des polygones voisins de meme statut ne forment pas une limite`() {
        val lots = listOf(rectangle(-80, -80, 2000, 4176), rectangle(2000, -80, 4176, 4176))
            .mapIndexed { i, lot -> ObjetEssai(mapOf("d" to 2, "m" to 20 + 2 * i), listOf(lot)) }
        val privee = ecrireTuile(mapOf("regions" to listOf(quebec), "tenure" to lots))
        assertFalse(recherche(mapOf((X to Y) to privee)).a(1999, 2000, precision = 50.0).limiteProche)
    }

    @Test
    fun `le statut le plus prudent l'emporte si deux polygones se chevauchent`() {
        val double = ecrireTuile(
            mapOf(
                "regions" to listOf(quebec),
                "tenure" to listOf(1 to 1, 1 to 98, 1 to 90).map { (d, m) -> ObjetEssai(mapOf("d" to d, "m" to m), partout) },
            ),
        )
        assertEquals(Statut.RESERVE_INDIENNE, recherche(mapOf((X to Y) to double)).a(9, 9).statut)
    }

    @Test
    fun `un site ponctuel est trouve pres du doigt seulement`() {
        assertEquals(2, recherche().a(3010, 3010, tolerance = 50.0).affectations.size)
        assertTrue(recherche().a(3010, 3010, tolerance = 50.0).affectations.last().site)
        assertEquals(1, recherche().a(3500, 3010, tolerance = 50.0).affectations.size)
        assertEquals(1, recherche().a(3010, 3010).affectations.size)
    }

    @Test
    fun `une tuile sans region est hors du Quebec, une tuile illisible est inconnue`() {
        val ailleurs = ecrireTuile(mapOf("regions" to emptyList()))
        assertEquals(Statut.HORS_QUEBEC, recherche(mapOf((X to Y) to ailleurs)).a(9, 9).statut)
        val vide = ecrireTuile(mapOf("regions" to listOf(quebec)))
        assertEquals(Statut.INCONNU, recherche(mapOf((X to Y) to vide)).a(9, 9).statut)
        assertEquals(Statut.INCONNU, recherche(mapOf((X to Y) to tuile.copyOf(50))).a(9, 9).statut)
        val erreur = RechercheStatut(setOf(4), { ByteArray(0) }) { _, _, _ -> throw IOException() }
        assertEquals(Statut.INCONNU, erreur.a(9, 9).statut)
    }

    @Test
    fun `une erreur passagere n'est pas gardee`() = runBlocking {
        var essais = 0
        val recherche = RechercheStatut(setOf(4), { ByteArray(0) }) { _, _, _ ->
            if (essais++ == 0) throw IOException() else tuile
        }
        assertEquals(Statut.INCONNU, recherche.a(9, 9).statut)
        assertEquals(recherche().a(9, 9), recherche.a(9, 9))
        assertEquals(2, essais)
    }

    @Test
    fun `sans tuile, les contours distinguent hors Quebec et non installe`() = runBlocking {
        fun statut(latitude: Double, longitude: Double, vararg installees: Int) = runBlocking {
            recherche(emptyMap(), installees.toSet()).chercher(latitude, longitude).statut
        }
        assertEquals(Statut.HORS_QUEBEC, statut(43.7, -79.4)) // Toronto
        assertEquals(Statut.HORS_QUEBEC, statut(45.41, -75.69)) // Ottawa
        assertEquals(Statut.HORS_QUEBEC, statut(53.5, -60.0)) // Labrador
        assertEquals(Statut.NON_INSTALLE, statut(45.44, -75.71, 4)) // Gatineau
        assertEquals(Statut.NON_INSTALLE, statut(57.0, -74.0, 4)) // Nunavik
        assertEquals(Statut.NON_INSTALLE, statut(45.5, -73.57, 16)) // Montréal
        assertEquals(Statut.NON_INSTALLE, statut(49.0, -64.0, 4)) // Au large de Gaspé
        assertEquals(Statut.INCONNU, statut(49.0, -64.0, *(1..17).toList().toIntArray()))
    }

    @Test
    fun `nomme la region a telecharger, sauf si elle est installee ou hors du Quebec`() = runBlocking {
        val recherche = recherche(emptyMap(), setOf(6))
        assertEquals(10, recherche.regionManquante(55.0, -75.0))
        assertEquals(null, recherche.regionManquante(45.55, -73.6))
        assertEquals(null, recherche.regionManquante(43.7, -79.4))
    }

    @Test
    fun `les contours couvrent les 17 regions`() {
        val contours = lireTuile(File("src/main/assets/regions.mvt").readBytes(), setOf("regions"))
        assertEquals((1..17).toList(), contours.getValue("regions").objets.map { it.entier("r") })
    }
}
