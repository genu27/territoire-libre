package ca.territoirelibre.app.donnees

import ca.territoirelibre.app.carte.avecClasses
import ca.territoirelibre.app.carte.avecFacultative
import ca.territoirelibre.app.carte.margesToucher
import ca.territoirelibre.app.carte.montre
import ca.territoirelibre.app.carte.texteNombre
import ca.territoirelibre.app.parametres.Affichage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private val CHEMINS = Couche("chemins")

private fun paquet(region: Int, version: String = "2", couche: Couche = CHEMINS) =
    Paquet(ClePaquet(region, couche), version, "chemins-$region-$version.mbtiles.xz", 10, 30, 20, "0123456789abcdef".repeat(4))

private fun refuse(bloc: () -> Unit) = try {
    bloc()
    false
} catch (_: IllegalArgumentException) {
    true
}

private fun classe(valeur: Int, masquee: Boolean = false, motif: Motif = Motif.PLEIN) = Classe(valeur, "Classe $valeur", 0, 0, motif, masquee)

private val COUCHE = CoucheFacultative(
    couche = CHEMINS,
    nom = "Chemins multiusages",
    description = "",
    avertissement = "",
    source = "MRNF",
    licence = "CC BY 4.0",
    date = "2026-07-03",
    geometrie = Geometrie.LIGNE,
    zoomMin = 8,
    zoomMax = 13,
    classes = listOf(classe(1), classe(2, motif = Motif.TIRETS), classe(3, masquee = true)),
    fiche = emptyList(),
    paquets = listOf(paquet(4), paquet(14)),
)

class CatalogueTest {
    @Test
    fun `un identifiant qui sortirait du dossier ou prendrait un nom reserve est refuse`() {
        for (nom in listOf("../a", "Chemins", "a", "", "chemins-2", "chemins/")) {
            assertThrows(IllegalArgumentException::class.java) { Couche(nom) }
        }
        for (couche in Couche.ESSENTIELLES) {
            assertThrows(IllegalArgumentException::class.java) { COUCHE.copy(couche = couche, paquets = emptyList()) }
        }
    }

    @Test
    fun `une grande surface sans contour ne repond qu'a l'endroit exact du doigt`() {
        val couverture = COUCHE.copy(geometrie = Geometrie.SURFACE, classes = listOf(classe(1).copy(opacite = 0.3f)))
        assertEquals(listOf(0), margesToucher(couverture))
        // Un chemin ou une petite surface bordée se touche encore avec une marge.
        assertTrue(margesToucher(COUCHE).last() > 0)
        assertTrue(margesToucher(couverture.copy(classes = listOf(classe(1)))).last() > 0)
    }

    @Test
    fun `une couche impossible a dessiner est refusee`() {
        assertThrows(IllegalArgumentException::class.java) { COUCHE.copy(classes = emptyList()) }
        assertThrows(IllegalArgumentException::class.java) { COUCHE.copy(classes = listOf(classe(1), classe(1))) }
        assertThrows(IllegalArgumentException::class.java) { COUCHE.copy(classes = List(13) { classe(it) }) }
        assertThrows(IllegalArgumentException::class.java) { COUCHE.copy(zoomMax = 14) }
        assertThrows(IllegalArgumentException::class.java) { COUCHE.copy(zoomMin = 13, zoomMax = 8) }
        assertThrows(IllegalArgumentException::class.java) { COUCHE.copy(geometrie = Geometrie.SURFACE) }
        assertThrows(IllegalArgumentException::class.java) { COUCHE.copy(classes = listOf(classe(1, motif = Motif.TRIANGLE))) }
        assertThrows(IllegalArgumentException::class.java) { COUCHE.copy(classes = listOf(classe(1, motif = Motif.BALISE))) }
        assertThrows(IllegalArgumentException::class.java) { COUCHE.copy(classes = listOf(classe(1, motif = Motif.ARBRE))) }
        COUCHE.copy(geometrie = Geometrie.POINT, classes = listOf(classe(1, motif = Motif.TRIANGLE_CREUX), classe(2, motif = Motif.BALISE), classe(3, motif = Motif.ARBRE)))
        assertThrows(IllegalArgumentException::class.java) { COUCHE.copy(paquets = listOf(paquet(4, couche = Couche.BASE))) }
    }

    @Test
    fun `seuls les paquets des regions voulues sont telecharges`() {
        assertEquals(listOf(paquet(4)), COUCHE.aTelecharger(emptyMap(), setOf(4, 13)))
        assertEquals(emptyList<Paquet>(), COUCHE.aTelecharger(mapOf(paquet(4).cle to "2"), setOf(4)))
        assertEquals(listOf(paquet(4)), COUCHE.aTelecharger(mapOf(paquet(4).cle to "1"), setOf(4)))
        assertEquals(emptyList<Paquet>(), COUCHE.copy(offerte = false).aTelecharger(emptyMap(), setOf(4)))
    }

    @Test
    fun `une mise a jour ne concerne que les regions ou la couche est installee`() {
        val catalogue = Catalogue(listOf(COUCHE))
        assertEquals(emptyMap<CoucheFacultative, List<Paquet>>(), catalogue.misesAJour(mapOf(ClePaquet(14, Couche.BASE) to "1")))
        assertEquals(mapOf(COUCHE to listOf(paquet(4))), catalogue.misesAJour(mapOf(paquet(4).cle to "1")))
        assertEquals(listOf(paquet(14)), catalogue.paquets(setOf(paquet(14).cle, ClePaquet(4, Couche.BASE))))
    }

    @Test
    fun `une couche incluse est offerte a toute region installee, meme si elle y manque`() {
        val incluse = COUCHE.copy(incluse = true)
        val installes = mapOf(ClePaquet(4, Couche.BASE) to "1", ClePaquet(13, Couche.BASE) to "1")
        assertEquals(mapOf(incluse to listOf(paquet(4))), Catalogue(listOf(incluse)).misesAJour(installes))
        assertEquals(emptyMap<CoucheFacultative, List<Paquet>>(), Catalogue(listOf(incluse)).misesAJour(installes + (paquet(4).cle to "2")))
        assertEquals(emptyMap<CoucheFacultative, List<Paquet>>(), Catalogue(listOf(incluse.copy(offerte = false))).misesAJour(installes))
    }

    @Test
    fun `la date n'est donnee que pour les donnees installees`() {
        assertTrue(CoucheInstallee(COUCHE, mapOf(4 to "2")).aJour)
        assertFalse(CoucheInstallee(COUCHE, mapOf(4 to "2", 14 to "1")).aJour)
    }

    @Test
    fun `une classe masquee par le catalogue peut etre affichee, et l'inverse`() {
        val (route, sentier, hiver) = COUCHE.classes
        val defaut = Affichage()
        assertTrue(defaut.montre(COUCHE))
        assertTrue(defaut.montre(COUCHE, route))
        assertFalse(defaut.montre(COUCHE, hiver))
        val change = defaut.avecClasses(COUCHE, listOf(hiver), true).avecClasses(COUCHE, listOf(sentier), false)
        assertTrue(change.montre(COUCHE, hiver))
        assertFalse(change.montre(COUCHE, sentier))
        // Sans interrupteurs, un ancien choix ne doit pas cacher une classe pour de bon.
        val sansChoix = COUCHE.copy(classesCommutables = false)
        assertEquals(COUCHE.classes.map { !it.masquee }, sansChoix.classes.map { change.montre(sansChoix, it) })
        val tout = change.avecClasses(COUCHE, COUCHE.classes, true)
        assertTrue(COUCHE.classes.all { tout.montre(COUCHE, it) })
        assertEquals(defaut, change.avecClasses(COUCHE, listOf(hiver), false).avecClasses(COUCHE, listOf(sentier), true))
        assertFalse(defaut.avecFacultative(COUCHE, false).montre(COUCHE))
        assertEquals(defaut, defaut.avecFacultative(COUCHE, false).avecFacultative(COUCHE, true))
    }

    @Test
    fun `l'avancement d'une couche ne se mele pas a celui des regions`() {
        val base = paquet(4, couche = Couche.BASE)
        val avancement = Avancement(Etape.TELECHARGEMENT, paquet(4).cle, "", 5, 0, 0)
        assertEquals(AvancementGroupe(null, 0, 10, false), avancementPar(ClePaquet::region, listOf(base), emptyMap(), avancement)[4])
        assertEquals(
            AvancementGroupe(Etape.TELECHARGEMENT, 15, 20, false),
            avancementPar(ClePaquet::couche, COUCHE.paquets, mapOf(paquet(14).cle to "2"), avancement)[CHEMINS],
        )
    }

    @Test
    fun `une annee s'ecrit sans decimale`() {
        assertEquals("2013", texteNombre(2013.0))
        assertEquals("1,5", texteNombre(1.5))
    }

    @Test
    fun `une surface peut avoir sa propre force de couleur`() {
        assertEquals(0.62f, classe(1).copy(opacite = 0.62f).opacite)
        assertTrue(refuse { classe(1).copy(opacite = 0f) })
        assertTrue(refuse { classe(1).copy(opacite = 1.5f) })
    }

    @Test
    fun `une couche cachee d'office s'affiche au choix`() {
        val couche = COUCHE.copy(masquee = true)
        val depart = Affichage()
        assertFalse(depart.montre(couche))
        val affichee = depart.avecFacultative(couche, true)
        assertTrue(affichee.montre(couche))
        assertFalse(affichee.avecFacultative(couche, false).montre(couche))
        assertTrue(depart.montre(COUCHE))
        assertFalse(depart.avecFacultative(COUCHE, false).montre(COUCHE))
    }
}
