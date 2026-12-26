package ca.territoirelibre.app.carte

import ca.territoirelibre.app.parametres.Affichage
import ca.territoirelibre.app.territoire.Lot
import ca.territoirelibre.app.territoire.TypeMunicipal
import ca.territoirelibre.app.territoire.UtilisationMunicipale
import ca.territoirelibre.app.territoire.lireLots
import ca.territoirelibre.app.territoire.numeroLisible
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CouchesMunicipalTest {
    @Test
    fun `un code d'utilisation n'a qu'un libelle`() {
        val codes = UtilisationMunicipale.entries.map { it.code }
        assertEquals(codes.size, codes.toSet().size)
    }

    @Test
    fun `la couche est cachee au depart, et les terrains non amenages restent a activer`() {
        val depart = Affichage()
        assertFalse(depart.municipal)
        assertEquals(setOf(TypeMunicipal.NON_AMENAGE), depart.municipalMasques)
    }

    @Test
    fun `les lots gardent leur numero et disent s'ils sont en partie`() {
        assertEquals(listOf(Lot("3461856", true), Lot("3461900", false)), lireLots("3461856P 3461900"))
        assertEquals(emptyList<Lot>(), lireLots(null))
        assertEquals("3\u00A0461\u00A0856", numeroLisible("3461856"))
    }

    @Test
    fun `des cartes anterieures a la couche sont signalees`() {
        assertTrue(municipalManquant(listOf("20261226", "20261225")))
        assertFalse(municipalManquant(listOf("20261226", "20270104")))
        assertFalse(municipalManquant(emptyList()))
    }
}
