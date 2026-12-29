package ca.territoirelibre.app.statut

import ca.territoirelibre.app.geo.ObjetEssai
import ca.territoirelibre.app.geo.SourceTuiles
import ca.territoirelibre.app.geo.ecrireTuile
import ca.territoirelibre.app.territoire.Eau
import ca.territoirelibre.app.territoire.GenreEau
import ca.territoirelibre.app.territoire.Lieu
import ca.territoirelibre.app.territoire.Statut
import ca.territoirelibre.app.territoire.avecEau
import ca.territoirelibre.app.territoire.avecSentier
import ca.territoirelibre.app.territoire.surEau
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.sinh

class SentiersTest {
    private val x0 = 9720
    private val y0 = 11440
    private val monde = 32768

    /** Une tuile du zoom 15 mesure environ 860 m à cette latitude : 1 m vaut près de 5 unités sur 4096. */
    private fun longitude(x: Int) = (x0 + x / 4096.0) / monde * 360 - 180
    private val latitude = atan(sinh(PI * (1 - 2 * (y0 + 0.5) / monde))) * 180 / PI

    /** Sentier du nord au sud, à [x] unités du bord ouest de la tuile. */
    private fun sentier(nom: String?, x: Int, genre: String = "path") = ObjetEssai(
        listOfNotNull("kind" to "path", "kind_detail" to genre, nom?.let { "name" to it }).toMap(),
        listOf(listOf(x to 0, x to 4096)),
        genre = 2,
    )

    private fun source(vararg objets: ObjetEssai): SourceTuiles =
        { z, x, y -> if (z == 15 && x == x0 && y == y0) ecrireTuile(mapOf("roads" to objets.toList())) else null }

    private fun touche(x: Int, rayon: Double, source: SourceTuiles) = runBlocking { sentierIci(latitude, longitude(x), rayon, source) }

    @Test
    fun `le sentier le plus proche du doigt donne son nom`() {
        val source = source(sentier("Les Crêtes", 1000), sentier("Le Ruisseau", 1200))
        assertEquals("Les Crêtes", touche(1050, 50.0, source))
        assertEquals("Le Ruisseau", touche(1150, 50.0, source))
        assertNull(touche(2000, 50.0, source))
    }

    @Test
    fun `de loin, un sentier a cote du doigt n'est pas touche`() {
        val source = source(sentier("Les Crêtes", 1000))
        assertEquals("Les Crêtes", touche(1300, 5_000.0, source))
        assertNull(touche(2000, 5_000.0, source))
    }

    @Test
    fun `un sentier de la tuile voisine compte aussi`() {
        assertEquals("Les Crêtes", touche(-20, 30.0, source(sentier("Les Crêtes", 10))))
    }

    @Test
    fun `ni trottoir, ni piste cyclable, ni sentier sans nom`() {
        for (genre in listOf("sidewalk", "crossing", "cycleway", "track")) {
            assertNull(genre, touche(1000, 20.0, source(sentier("Rue Principale", 1000, genre))))
        }
        assertNull(touche(1000, 20.0, source(sentier(null, 1000))))
    }

    @Test
    fun `la position garde son sentier malgre l'erreur du GPS`() = runBlocking {
        val suivi = SuiviSentier(source(sentier("Les Crêtes", 1000), sentier("Le Ruisseau", 1140)))
        suspend fun a(x: Int) = suivi.sentier(latitude, longitude(x))
        assertNull("à 17 m, pas encore dessus", a(920))
        assertEquals("Les Crêtes", a(1000))
        assertEquals("à 17 m, encore dessus", "Les Crêtes", a(920))
        assertNull("trop loin", a(800))
        assertEquals("Les Crêtes", a(1000))
        assertEquals("Le Ruisseau", a(1140))
    }

    @Test
    fun `une lecture ratee est refaite, une tuile lue ne l'est pas`() = runBlocking {
        var lectures = 0
        val bonne = source(sentier("Les Crêtes", 1000))
        val suivi = SuiviSentier { z, x, y -> if (++lectures == 1) throw IOException() else bonne(z, x, y) }
        assertNull(suivi.sentier(latitude, longitude(1000)))
        assertEquals("Les Crêtes", suivi.sentier(latitude, longitude(1000)))
        suivi.sentier(latitude, longitude(1010))
        assertEquals(2, lectures)
    }

    @Test
    fun `le sentier ne cache jamais le statut du terrain`() {
        val prive = Lieu(Statut.PRIVE)
        assertEquals(Statut.PRIVE, prive.avecSentier("Les Crêtes", null).statutAffiche)
        // Le long d'une rivière étroite, le nom de l'eau reste, sans remplacer le statut.
        val riviere = Eau("Rivière Noire", GenreEau.RIVIERE)
        val lieu = prive.avecEau(riviere, "", "").avecSentier("Les Crêtes", riviere)
        assertEquals("Les Crêtes", lieu.sentier)
        assertEquals("Rivière Noire", lieu.ruisseau)
        assertEquals(Statut.PRIVE, lieu.statutAffiche)
        assertFalse(surEau(lieu))
    }

    @Test
    fun `sur un lac, le lac reste en tete`() {
        val lac = Eau("Lac Long", GenreEau.ETENDUE)
        val lieu = Lieu(Statut.PRIVE).avecEau(lac, "", "").avecSentier("Traverse", lac)
        assertNull(lieu.sentier)
        assertTrue(surEau(lieu))
    }
}
