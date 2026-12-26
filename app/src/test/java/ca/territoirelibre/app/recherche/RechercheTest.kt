package ca.territoirelibre.app.recherche

import ca.territoirelibre.app.parametres.FormatCoordonnees
import ca.territoirelibre.app.points.coordonnees
import ca.territoirelibre.app.points.coordonneesACopier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RechercheTest {
    private fun verifier(latitude: Double, longitude: Double, vararg textes: String) {
        for (texte in textes) {
            val lu = lireCoordonnees(texte)
            assertNotNull(texte, lu)
            assertEquals(texte, latitude, lu!!.latitude, 1e-4)
            assertEquals(texte, longitude, lu.longitude, 1e-4)
        }
    }

    @Test
    fun `les ecritures courantes sont lues`() = verifier(
        46.47, -73.62,
        "46.47, -73.62", "46.47,-73.62", " 46.47 -73.62\n", "46,47, -73,62", "46,47 -73,62", "46,47,-73,62",
        "46,47;-73,62", "(46.47, −73.62)", "geo:46.47,-73.62", "+46.47 -73.62",
        "46.47 N 73.62 W", "N46.47 W73.62", "46,47° N, 73,62° O", "46,47° nord, 73,62° ouest", "73.62 O 46.47 N",
        "46° 28.2' N 73° 37.2' O", "N 46 28.2 W 73 37.2", "46 28.2, -73 37.2",
        "46°28'12.0\"N 73°37'12.0\"W", "46° 28′ 12″ N 73° 37′ 12″ O", "46-28-12 N 73-37-12 O", "46 28 12 73 37 12",
    )

    @Test
    fun `au Quebec, le signe et l'ordre peuvent manquer`() = verifier(46.47, -73.62, "46.47 73.62", "-73.62, 46.47")

    @Test
    fun `ailleurs, le signe est respecte`() {
        verifier(48.85, 2.35, "48.85, 2.35")
        verifier(-33.86, 151.2, "-33.86, 151.2", "33.86 S 151.2 E")
    }

    @Test
    fun `chaque format affiche par l'application se relit`() {
        for (format in FormatCoordonnees.entries) {
            verifier(47.23572, -74.01337, coordonnees(47.23572, -74.01337, format))
            verifier(46.0, -73.0, coordonnees(46.0, -73.0, format))
        }
    }

    @Test
    fun `les coordonnees copiees se relisent`() {
        assertEquals("47.23572, -74.01337", coordonneesACopier(47.23572, -74.01337))
        verifier(47.23572, -74.01337, coordonneesACopier(47.23572, -74.01337))
    }

    @Test
    fun `ce qui n'est pas compris est refuse`() {
        val textes = listOf(
            "", "46.47", "Lac Taureau", "Lac 46.47 -73.62", "46.47 -73.62 12", "95, -73", "46.47, -190",
            "46° 75' N 73° 10' O", "46.5 28 N 73 37 O", "46 N 47 N", "46 N 73", "N O", "46.47 N O 73.62",
        )
        for (texte in textes) assertNull(texte, lireCoordonnees(texte))
    }
}
