package ca.territoirelibre.app.statut

import ca.territoirelibre.app.territoire.ObjetTouche
import org.junit.Assert.assertEquals
import org.junit.Test

class SectionsTest {
    private val objet = ObjetTouche(
        couche = "Chemins multiusages", classe = "Carrossable", couleur = 1, couleurSombre = 2,
        champs = listOf("Classement" to "2019", "Numéro" to "12"), avertissement = "L'état a pu changer.",
    )

    @Test
    fun `la classe vient en premier, avec la couleur de la légende`() {
        val section = objet.section("Type", fondFonce = false)
        assertEquals("Chemins multiusages", section.titre)
        assertEquals(
            listOf(Renseignement("Type", "Carrossable", 1), Renseignement("Classement", "2019"), Renseignement("Numéro", "12")),
            section.champs,
        )
        assertEquals("L'état a pu changer.", section.avertissement)
    }

    @Test
    fun `le nom latin suit la couche`() = assertEquals("Inonotus obliquus", objet.copy(latin = "Inonotus obliquus").section("Type", false).latin)

    @Test
    fun `la couleur suit le fond`() = assertEquals(2, objet.section("Type", fondFonce = true).champs.first().couleur)
}
