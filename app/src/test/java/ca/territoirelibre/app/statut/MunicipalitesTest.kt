package ca.territoirelibre.app.statut

import ca.territoirelibre.app.territoire.GenreMunicipalite
import ca.territoirelibre.app.territoire.Municipalite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MunicipalitesTest {
    private val municipalites = Municipalites { File("src/main/assets/municipalites.mvt").readBytes() }

    private fun verifier(nom: String, genre: GenreMunicipalite, latitude: Double, longitude: Double) =
        assertEquals(listOf(Municipalite(nom, genre)), municipalites.chercher(latitude, longitude))

    @Test
    fun `municipalites, territoires non organises et autochtones`() {
        verifier("Shawinigan", GenreMunicipalite.MUNICIPALITE, 46.541, -72.745)
        verifier("Lac-Normand", GenreMunicipalite.NON_ORGANISE, 47.083, -73.233)
        assertTrue(municipalites.chercher(47.905161, -73.784394).any { it.genre == GenreMunicipalite.AUTOCHTONE })
    }

    @Test
    fun `rien hors du Quebec`() = assertEquals(emptyList<Municipalite>(), municipalites.chercher(43.7, -79.4))
}
