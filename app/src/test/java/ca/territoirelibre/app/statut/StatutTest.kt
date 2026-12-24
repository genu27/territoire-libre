package ca.territoirelibre.app.statut

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Voir le tableau « Status of the current position » de `PLAN.md` et « STF » dans `docs/DONNEES.md`. */
class StatutTest {
    private fun public(vararg modes: Int) = modes.map { statutTenure(1, it) }.toSet()

    @Test
    fun `public ne veut pas dire libre`() {
        assertEquals(setOf(Statut.CATEGORIE_I), public(96))
        assertEquals(setOf(Statut.RESERVE_INDIENNE), public(90, 93))
        assertEquals(setOf(Statut.FEDERAL), public(91, 92, 94, 95))
        assertEquals(setOf(Statut.EAU), public(52, 99))
        assertEquals(setOf(Statut.PROTEGE), public(15, 40, 42, 49, 50, 53, 54, 57, 59, 89))
        assertEquals(setOf(Statut.ATTRIBUE), public(30, 41, 51, 60))
        assertEquals(setOf(Statut.LIBRE), public(1, 2, 13, 70, 79))
    }

    @Test
    fun `un code absent ou nouveau n'est jamais libre`() {
        assertEquals(Statut.INCONNU, statutTenure(1, 98))
        assertEquals(Statut.INCONNU, statutTenure(1, null))
        assertEquals(Statut.INCONNU, statutTenure(null, 1))
        assertEquals(Statut.INCONNU, statutTenure(9, 1))
    }

    @Test
    fun `terrains prives, de categorie I et mixtes`() {
        assertEquals(Statut.PRIVE, statutTenure(2, 20))
        assertEquals(Statut.PRIVE, statutTenure(2, null))
        assertEquals(Statut.CATEGORIE_I, statutTenure(2, 26))
        assertEquals(Statut.CATEGORIE_I, statutTenure(2, 36))
        assertEquals(Statut.MIXTE, statutTenure(3, 71))
    }

    @Test
    fun `dans un territoire, libre ne s'affiche pas mais prive s'affiche`() {
        val zec = listOf(Territoire(Categorie.ZEC, "Zec Bessonne", setOf(Droit.CHASSE, Droit.PECHE)))
        assertEquals(null, Lieu(Statut.LIBRE, zec).statutAffiche)
        assertEquals(Statut.PRIVE, Lieu(Statut.PRIVE, zec).statutAffiche)
        assertEquals(Statut.LIBRE, Lieu(Statut.LIBRE).statutAffiche)
    }

    @Test
    fun `les categories suivent les codes des tuiles`() {
        assertEquals(17, Categorie.entries.size)
        assertEquals(Categorie.ZEC, Categorie.selonCode(1))
        assertEquals(Categorie.REFUGE_OISEAUX, Categorie.selonCode(10))
        assertEquals(Categorie.ENTENTE_AUTOCHTONES, Categorie.selonCode(17))
        assertEquals(null, Categorie.selonCode(18))
        assertEquals(null, Categorie.selonCode(0))
    }

    @Test
    fun `la categorie precise les noms qui ne la contiennent pas`() {
        assertTrue(nomSuffit("Zec Bessonne", "Zec"))
        assertTrue(nomSuffit("Pourvoirie Kennedy", "Pourvoirie à droits exclusifs"))
        assertFalse(nomSuffit("ROM de Nicolet", "Refuge d'oiseaux migrateurs"))
        assertFalse(nomSuffit("Lac du Castor", "Petit lac aménagé"))
    }
}
