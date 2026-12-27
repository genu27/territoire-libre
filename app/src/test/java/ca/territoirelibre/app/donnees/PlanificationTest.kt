package ca.territoirelibre.app.donnees

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanificationTest {
    private val chemins = Couche("chemins")
    private val baux = Couche("baux")

    private fun paquet(region: Int, couche: Couche, version: String = "2") = Paquet(
        ClePaquet(region, couche), version, "${couche.id}-$region-$version" + if (couche == Couche.SATELLITE) ".pmtiles" else ".mbtiles.xz",
        10, 30, 20, "0123456789abcdef".repeat(4),
    )

    private fun facultative(couche: Couche, incluse: Boolean = false, offerte: Boolean = true) = CoucheFacultative(
        couche, couche.id, "", "", "MRNF", "CC BY 4.0", "2026-07-03", Geometrie.LIGNE, 8, 13,
        listOf(Classe(1, "Classe", 0, 0, Motif.PLEIN, masquee = false)), emptyList(),
        listOf(paquet(4, couche), paquet(14, couche)), offerte, incluse,
    )

    private val manifeste = Manifeste(listOf(4, 14).map { r -> Region(r, "Région $r", Couche.ESSENTIELLES.map { paquet(r, it) }) })
    private val catalogue = listOf(facultative(chemins), facultative(baux, incluse = true))

    private fun installes(vararg cles: Pair<Int, Couche>, version: String = "2") = cles.associate { (r, c) -> ClePaquet(r, c) to version }
    private val region4 = installes(4 to Couche.BASE, 4 to Couche.TERRITOIRE, 4 to Couche.SATELLITE, 4 to baux)

    private fun plan(installes: Map<ClePaquet, String>, choix: ChoixCartes, couches: List<CoucheFacultative> = catalogue) =
        planifier(manifeste, couches, installes, choix)

    private fun cles(plan: PlanTelechargement) = plan.paquets.map { it.cle.region to it.cle.couche.id }.toSet()

    @Test
    fun `rien n'est telecharge sans choix`() {
        val plan = plan(emptyMap(), ChoixCartes())
        assertTrue(plan.paquets.isEmpty())
        assertEquals(listOf(4, 14), plan.regionsDisponibles)
        assertFalse(plan.toutInstalle)
    }

    @Test
    fun `une region vient avec ses couches incluses, mais pas avec les facultatives`() {
        val plan = plan(emptyMap(), ChoixCartes(regions = listOf(4)))
        assertEquals(setOf(4 to "base", 4 to "territoire", 4 to "satellite", 4 to "baux"), cles(plan))
        assertEquals(listOf("chemins"), plan.lots.flatMap { it.ids })
    }

    @Test
    fun `sans imagerie, elle n'est ni demandee ni comptee comme manquante`() {
        val plan = plan(emptyMap(), ChoixCartes(regions = listOf(4), satellite = false))
        assertEquals(setOf(4 to "base", 4 to "territoire", 4 to "baux"), cles(plan))
        val sansImagerie = region4 - ClePaquet(4, Couche.SATELLITE)
        assertEquals(listOf(14), plan(sansImagerie, ChoixCartes(satellite = false)).regionsDisponibles)
        assertEquals(listOf(4, 14), plan(sansImagerie, ChoixCartes()).regionsDisponibles)
    }

    @Test
    fun `une couche choisie couvre les regions installees et cochees, sans les autres`() {
        assertEquals(setOf(4 to "chemins"), cles(plan(region4, ChoixCartes(couches = listOf("chemins")))))
        val deux = cles(plan(region4, ChoixCartes(regions = listOf(14), couches = listOf("chemins"))))
        assertTrue(deux.containsAll(setOf(4 to "chemins", 14 to "chemins", 14 to "base")))
        assertFalse(4 to "base" in deux)
    }

    @Test
    fun `une couche installee suit une region ajoutee, sans retelecharger les autres`() {
        val plan = plan(region4 + installes(4 to chemins), ChoixCartes(regions = listOf(14)))
        assertEquals(setOf(14 to "base", 14 to "territoire", 14 to "satellite", 14 to "baux", 14 to "chemins"), cles(plan))
    }

    @Test
    fun `seule une version differente est reprise`() {
        val plan = plan(region4 + installes(4 to Couche.TERRITOIRE, version = "1"), ChoixCartes(regions = listOf(4)))
        assertEquals(setOf(4 to "territoire"), cles(plan))
    }

    @Test
    fun `une couche incluse retiree du catalogue ne se telecharge plus, mais peut etre retiree`() {
        val plan = plan(region4, ChoixCartes(regions = listOf(14)), listOf(facultative(baux, incluse = true, offerte = false)))
        assertEquals(setOf(14 to "base", 14 to "territoire", 14 to "satellite"), cles(plan))
        assertEquals(listOf("baux"), plan.lots.flatMap { it.ids })
        assertTrue(plan.inclus.isEmpty())
    }

    @Test
    fun `tout est installe seulement si les couches facultatives le sont aussi`() {
        val tout = region4 + installes(14 to Couche.BASE, 14 to Couche.TERRITOIRE, 14 to Couche.SATELLITE, 14 to baux)
        assertFalse(plan(tout, ChoixCartes()).toutInstalle)
        assertTrue(plan(tout + installes(4 to chemins, 14 to chemins), ChoixCartes()).toutInstalle)
    }

    @Test
    fun `les couches d'un groupe se choisissent et suivent les regions ensemble`() {
        val groupe = GroupeCouches("forets", "Forêts et tourbières", "")
        val foret = facultative(Couche("foret")).copy(groupe = groupe)
        val chablis = facultative(Couche("chablis")).copy(groupe = groupe)
        val couches = listOf(foret, chablis, facultative(chemins))
        val plan = plan(region4, ChoixCartes(couches = listOf("foret")), couches)
        assertEquals(setOf(4 to "foret", 4 to "chablis"), cles(plan))
        assertEquals(listOf("Forêts et tourbières", "chemins"), plan.lots.map { it.nom })
        // Une couche ajoutée plus tard au groupe suit aussi.
        val suite = cles(plan(region4 + installes(4 to foret.couche), ChoixCartes(regions = listOf(14)), couches))
        assertTrue(suite.containsAll(setOf(14 to "foret", 14 to "chablis")))
        assertFalse(14 to "chemins" in suite)
    }
}
