package ca.territoirelibre.app.carte

import ca.territoirelibre.app.parametres.Affichage
import ca.territoirelibre.app.territoire.GroupeStatuts
import ca.territoirelibre.app.territoire.Statut
import ca.territoirelibre.app.territoire.groupeStatut
import ca.territoirelibre.app.territoire.statutTenure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CouchesStatutTest {
    @Test
    fun `la carte suit les memes regles que le bandeau`() {
        for (domanialite in 1..3) {
            val (defaut, modes) = statutsParMode(domanialite)
            for (mode in 0..999) assertEquals(statutTenure(domanialite, mode), modes[mode] ?: defaut)
            assertEquals(statutTenure(domanialite, null), defaut)
        }
    }

    @Test
    fun `un mode public nouveau est inconnu, jamais public`() {
        assertEquals(Statut.INCONNU, statutsParMode(1).first)
        assertEquals(GroupeStatuts.INDETERMINE, groupeStatut(Statut.INCONNU))
        assertEquals(setOf(Statut.LIBRE), GroupeStatuts.PUBLIC.statuts)
    }

    @Test
    fun `chaque statut des donnees a un seul groupe, sauf l'eau`() {
        val sansGroupe = setOf(Statut.EAU, Statut.NON_INSTALLE, Statut.HORS_QUEBEC)
        for (statut in Statut.entries) {
            assertEquals(if (statut in sansGroupe) 0 else 1, GroupeStatuts.entries.count { statut in it.statuts })
        }
    }

    @Test
    fun `le statut et l'affectation ne sont jamais affiches ensemble`() {
        val statut = Affichage().avecStatut(true)
        assertTrue(statut.statut && !statut.affectation)
        val affectation = statut.avecAffectation(true)
        assertTrue(affectation.affectation && !affectation.statut)
        // Tout cacher reste possible, et cacher l'un ne ramène pas l'autre.
        assertFalse(statut.avecStatut(false).affectation)
        assertFalse(affectation.avecAffectation(false).statut)
    }

    @Test
    fun `les anciens paquets sont reconnus`() {
        assertTrue(apercuManquant(listOf("20261225", "20261224")))
        assertFalse(apercuManquant(listOf("20261225", "20270101")))
        assertFalse(apercuManquant(emptyList()))
    }
}
