package ca.territoirelibre.app.statut

import ca.territoirelibre.app.geo.ObjetEssai
import ca.territoirelibre.app.geo.ecrireTuile
import ca.territoirelibre.app.geo.rectangle
import ca.territoirelibre.app.territoire.COULEUR_EAU
import ca.territoirelibre.app.territoire.COULEUR_PRIVE
import ca.territoirelibre.app.territoire.Eau
import ca.territoirelibre.app.territoire.GenreEau
import ca.territoirelibre.app.territoire.Lieu
import ca.territoirelibre.app.territoire.Statut
import ca.territoirelibre.app.territoire.avecEau
import ca.territoirelibre.app.territoire.couleurLieu
import ca.territoirelibre.app.territoire.surEau
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.sinh

class PlanEauTest {
    private val x0 = 2430
    private val y0 = 2860

    /** Endroit donné en tuiles du zoom 13, à partir de la tuile (x0, y0). */
    private fun longitude(x: Double) = (x0 + x) / 8192 * 360 - 180
    private fun latitude(y: Double) = atan(sinh(PI * (1 - 2 * (y0 + y) / 8192))) * 180 / PI
    private fun lac(nom: String, x: Double, y: Double) = LacNomme(nom, latitude(y), longitude(x))

    private fun nom(
        x: Double,
        y: Double,
        lacs: List<LacNomme> = emptyList(),
        tuiles: Map<Pair<Int, Int>, List<ObjetEssai>>,
    ) = runBlocking {
        eauIci(latitude(y), longitude(x), 0.0, { lacs }) { z, colonne, rangee ->
            tuiles[colonne - x0 to rangee - y0]?.takeIf { z == 13 }?.let { ecrireTuile(mapOf("water" to it)) }
        }?.nom
    }

    private fun eau(vararg anneaux: List<Pair<Int, Int>>) = ObjetEssai(mapOf("kind" to "water"), anneaux.toList())
    private fun etiquette(nom: String, x: Int, y: Int) =
        ObjetEssai(mapOf("kind" to "water", "name" to nom), listOf(listOf(x to y)), genre = 1)

    @Test
    fun `deux lacs du meme objet ne sont pas confondus`() {
        val tuiles = mapOf((0 to 0) to listOf(eau(rectangle(0, 0, 1000, 1000), rectangle(2000, 2000, 3000, 3000))))
        val lacs = listOf(lac("Lac Un", 0.1, 0.1), lac("Lac Deux", 0.6, 0.6))
        assertEquals("Lac Un", nom(0.2, 0.2, lacs, tuiles))
        assertEquals("Lac Deux", nom(0.5, 0.5, lacs, tuiles))
        assertNull(nom(0.35, 0.35, lacs, tuiles))
    }

    @Test
    fun `une ile n'est pas le lac`() {
        val ile = rectangle(1000, 1000, 2000, 2000).reversed()
        val tuiles = mapOf((0 to 0) to listOf(eau(rectangle(100, 100, 3000, 3000), ile)))
        val lacs = listOf(lac("Lac", 0.1, 0.1))
        assertNull(nom(0.37, 0.37, lacs, tuiles))
        assertEquals("Lac", nom(0.6, 0.6, lacs, tuiles))
    }

    @Test
    fun `un lac se suit dans la tuile voisine, seulement ou il continue`() {
        val tuiles = mapOf(
            (0 to 0) to listOf(eau(rectangle(2000, 1000, 4160, 1500))),
            (1 to 0) to listOf(eau(rectangle(-64, 1000, 800, 1500), rectangle(-64, 3000, 800, 3500))),
        )
        val lacs = listOf(lac("Voisin", 1.1, 0.8), lac("Suite", 1.1, 0.3))
        assertEquals("Suite", nom(0.6, 0.3, lacs, tuiles))
        assertNull(nom(0.6, 0.3, lacs.take(1), tuiles))
    }

    @Test
    fun `une riviere qui rejoint un lac n'en prend pas le nom`() {
        val riviere = ObjetEssai(mapOf("kind" to "river", "name" to "Rivière"), listOf(listOf(150 to 0, 150 to 4000)), genre = 2)
        // En L : un bras étroit descend, puis le lac s'étend à droite.
        val enL = eau(listOf(100 to 100, 200 to 100, 200 to 3500, 4000 to 3500, 4000 to 4000, 100 to 4000))
        val lacs = listOf(lac("Lac", 0.9, 0.9))
        assertEquals("Rivière", nom(0.037, 0.1, lacs, mapOf((0 to 0) to listOf(enL, riviere))))
        assertEquals("Lac", nom(0.037, 0.9, lacs, mapOf((0 to 0) to listOf(enL, riviere))))
        assertEquals("Lac", nom(0.037, 0.1, lacs, mapOf((0 to 0) to listOf(enL))))
    }

    @Test
    fun `un affluent ou un ruisseau ne prend pas la place de la riviere`() {
        fun trait(nom: String, genre: String, vararg points: Pair<Int, Int>) =
            ObjetEssai(mapOf("kind" to genre, "name" to nom), listOf(points.toList()), genre = 2)
        val tuiles = mapOf(
            (0 to 0) to listOf(
                eau(rectangle(100, 1000, 4000, 1400)),
                trait("Rivière", "river", 100 to 1200, 2000 to 1200, 4000 to 1200),
                trait("Affluent", "river", 2000 to 1200, 2000 to 2000, 2000 to 3000, 2000 to 4000),
                trait("Ruisseau", "stream", 1000 to 1200, 1000 to 2000, 1000 to 3000),
            ),
        )
        assertEquals("Rivière", nom(0.49, 0.33, tuiles = tuiles))
        assertEquals("Rivière", nom(0.25, 0.33, tuiles = tuiles))
        assertNull(nom(0.495, 0.6, tuiles = tuiles))
        val touche = { x: Double, rayon: Double ->
            runBlocking {
                eauIci(latitude(0.6), longitude(x), rayon, { emptyList() }) { _, _, _ ->
                    ecrireTuile(mapOf("water" to tuiles.getValue(0 to 0)))
                }
            }
        }
        assertEquals(Eau("Affluent", GenreEau.RIVIERE), touche(0.49, 60.0))
        assertNull(touche(0.495, 0.0))
        // Sans doigt, comme pour la position : la rivière seulement, et de tout près.
        assertEquals(Eau("Affluent", GenreEau.RIVIERE), touche(2005 / 4096.0, 0.0))
        assertEquals(Eau("Ruisseau", GenreEau.RUISSEAU), touche(1005 / 4096.0, 20.0))
        assertNull(touche(1005 / 4096.0, 0.0))
        assertNull(touche(0.40, 5000.0))
    }

    @Test
    fun `sans nom officiel, l'etiquette de la carte sert`() {
        val tuiles = mapOf((0 to 0) to listOf(eau(rectangle(0, 0, 1000, 1000)), etiquette("Lac OSM", 500, 500), etiquette("Autre", 3000, 500)))
        assertEquals("Lac OSM", nom(0.2, 0.2, tuiles = tuiles))
        assertEquals("Officiel", nom(0.2, 0.2, listOf(lac("Officiel", 0.1, 0.1)), tuiles))
    }

    @Test
    fun `le suivi ne relit pas la carte sur la meme eau, mais quitte le lac a la rive`() = runBlocking {
        var lectures = 0
        val tuile = ecrireTuile(mapOf("water" to listOf(eau(rectangle(100, 100, 3000, 3000)))))
        val suivi = SuiviEau({ listOf(lac("Lac", 0.5, 0.5)) }) { _, colonne, rangee ->
            lectures++
            tuile.takeIf { colonne == x0 && rangee == y0 }
        }
        assertEquals("Lac", suivi.eau(latitude(0.05), longitude(0.05))?.nom)
        val apres = lectures
        assertEquals("Lac", suivi.eau(latitude(0.06), longitude(0.05))?.nom)
        assertEquals(apres, lectures)
        assertNull(suivi.eau(latitude(0.01), longitude(0.05))?.nom)
        assertEquals("Lac", suivi.eau(latitude(0.05), longitude(0.05))?.nom)
    }

    @Test
    fun `sur la terre ferme, ni les noms ni la meme tuile ne sont relus`() = runBlocking {
        var lectures = 0
        var recherches = 0
        val riviere = ObjetEssai(mapOf("kind" to "river", "name" to "Rivière"), listOf(listOf(3500 to 0, 3500 to 4000)), genre = 2)
        val tuile = ecrireTuile(mapOf("water" to listOf(eau(rectangle(100, 100, 1000, 1000)), riviere)))
        var panne = true
        val suivi = SuiviEau({ recherches++; listOf(lac("Lac", 0.1, 0.1)) }) { _, _, _ ->
            lectures++
            if (panne) null else tuile
        }
        assertNull(suivi.eau(latitude(0.5), longitude(0.5)))
        panne = false
        // Une tuile qui manquait est demandée de nouveau.
        assertNull(suivi.eau(latitude(0.5), longitude(0.5)))
        assertEquals(2, lectures)
        assertNull(suivi.eau(latitude(0.5), longitude(0.6)))
        assertEquals("Rivière", suivi.eau(latitude(0.5), longitude(3500 / 4096.0))?.nom)
        assertEquals(2 to 0, lectures to recherches)
        assertEquals("Lac", suivi.eau(latitude(0.1), longitude(0.12))?.nom)
        assertEquals(1, recherches)
        assertNull(suivi.eau(latitude(1.5), longitude(0.5)))
    }

    @Test
    fun `une eau sans fin n'a pas de nom`() {
        val partout = (-30..30).flatMap { x -> (-30..30).map { (x to it) to listOf(eau(rectangle(-64, -64, 4160, 4160))) } }.toMap()
        assertNull(nom(0.5, 0.5, listOf(lac("Lac", 0.5, 0.5)), partout))
    }

    @Test
    fun `une eau n'est jamais un terrain prive, meme sans nom`() {
        val prive = Lieu(Statut.PRIVE)
        for (genre in listOf(GenreEau.ETENDUE, GenreEau.RIVIERE)) {
            for (nom in listOf(null, "Nom")) {
                val lieu = prive.avecEau(Eau(nom, genre), "Étendue", "Rivière")
                assertNull(lieu.statutAffiche)
                assertEquals(COULEUR_EAU, couleurLieu(lieu))
            }
        }
        assertEquals("Rivière", prive.avecEau(Eau(null, GenreEau.RIVIERE), "Étendue", "Rivière").nomEau)
        assertEquals(Statut.LIBRE, Lieu(Statut.LIBRE).avecEau(Eau(null, GenreEau.ETENDUE), "Étendue", "Rivière").statutAffiche)
        assertEquals(Statut.PRIVE, prive.avecEau(Eau("Ruisseau", GenreEau.RUISSEAU), "Étendue", "Rivière").statutAffiche)
        assertEquals(Statut.PRIVE, prive.avecEau(null, "Étendue", "Rivière").statutAffiche)
    }

    @Test
    fun `le nom d'un lac remplace seulement libre et prive`() {
        assertNull(Lieu(Statut.LIBRE, nomEau = "Lac").statutAffiche)
        assertNull(Lieu(Statut.PRIVE, nomEau = "Lac").statutAffiche)
        assertEquals(Statut.RESERVE_INDIENNE, Lieu(Statut.RESERVE_INDIENNE, nomEau = "Lac").statutAffiche)
        assertEquals(COULEUR_PRIVE, couleurLieu(Lieu(Statut.PRIVE)))
        assertEquals(COULEUR_EAU, couleurLieu(Lieu(Statut.PRIVE, nomEau = "Lac", limiteProche = true)))
        assertEquals(COULEUR_EAU, couleurLieu(Lieu(Statut.EAU)))
        assertNull(couleurLieu(Lieu(Statut.RESERVE_INDIENNE, nomEau = "Lac")))
        assertEquals(COULEUR_PRIVE, couleurLieu(Lieu(Statut.PRIVE, ruisseau = "Ruisseau")))
    }

    @Test
    fun `le poisson remplace l'arbre seulement sur l'eau`() {
        assertTrue(surEau(Lieu(Statut.LIBRE, nomEau = "Lac")))
        assertTrue(surEau(Lieu(Statut.PRIVE, nomEau = "Lac", limiteProche = true)))
        assertTrue(surEau(Lieu(Statut.EAU)))
        assertFalse(surEau(Lieu(Statut.EAU, limiteProche = true)))
        assertFalse(surEau(Lieu(Statut.LIBRE)))
        assertFalse(surEau(Lieu(Statut.RESERVE_INDIENNE, nomEau = "Lac")))
        assertFalse(surEau(Lieu(Statut.PRIVE, ruisseau = "Ruisseau")))
    }
}
