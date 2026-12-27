package ca.territoirelibre.app.carte

import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.geo.Etendue
import ca.territoirelibre.app.points.Ajout
import ca.territoirelibre.app.points.Dessin
import ca.territoirelibre.app.points.EtapeAjout
import ca.territoirelibre.app.points.IconePoint
import ca.territoirelibre.app.recherche.Resultat
import ca.territoirelibre.app.territoire.Categorie
import ca.territoirelibre.app.territoire.ObjetTouche
import ca.territoirelibre.app.territoire.Sommet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream

class EtatCarteTest {
    private val ici = Endroit(47.2, -74.0)
    private val la = Endroit(47.3, -74.1)
    private val place = Selection.Place(ici, 12.0, listOf(ObjetTouche("Baux", "Villégiature", 1, 2, listOf("a" to "b"), "")))
    private val ville = Resultat.Lieu("La Tuque", "Ville", null, 47.4, -72.8, grand = true)
    private val zec = Resultat.Lieu(
        "Zec Gros-Brochet", "Zec", null, 47.2, -74.0, grand = true, Categorie.ZEC, Etendue(48.0, 47.0, -73.0, -75.0),
    )

    @Test
    fun `une fiche en remplace une autre et termine la recherche`() {
        val etat = EtatCarte().choisir(place).rechercher()
        assertFalse(etat.libre)
        assertEquals("la fiche revient si la recherche est fermee", place, etat.terminer().selection)
        assertEquals(EtatCarte(selection = Selection.Point(3)), etat.choisir(Selection.Point(3)))
    }

    @Test
    fun `un territoire est montre en entier, un autre lieu par un repere`() {
        assertNull(EtatCarte().choisir(zec).endroit)
        assertEquals(Endroit(47.4, -72.8), EtatCarte().choisir(ville).endroit)
        val coordonnees = EtatCarte().rechercher().choisir(Resultat.Coordonnees("", 47.2, -74.0))
        assertEquals(Selection.Place(ici, cherche = true), coordonnees.selection)
        assertEquals(Mode.Consultation, coordonnees.mode)
    }

    @Test
    fun `la fiche d'une montagne est a son sommet, et un travail en cours la remplace`() {
        val montagne = Selection.Montagne(Sommet(47.4, -72.8, "Mont Bleu", 783, approximative = false))
        val etat = EtatCarte().toucher(montagne)
        assertEquals(Endroit(47.4, -72.8), etat.endroit)
        assertNull(etat.placer().endroit)
    }

    @Test
    fun `la place d'un nouveau point se choisit sans fiche ouverte`() {
        val etat = EtatCarte().choisir(place).placer()
        assertTrue(etat.enTravail)
        assertNull(etat.endroit)
        assertTrue(etat.retour().libre)
    }

    @Test
    fun `un point ajoute se complete, puis la carte se libere`() {
        val ajout = Ajout(point = 7, creeLe = 0)
        val etat = EtatCarte().choisir(place).ajouter(ajout)
        assertTrue(etat.enTravail)
        assertEquals(7L, etat.point)
        assertEquals("la base ne l'a pas encore annonce", etat, etat.existant(emptyList(), emptyList()))
        val suite = ajout.copy(nom = "Camp")
        assertEquals(suite, etat.completer(suite).ajout)
        assertTrue(etat.terminer().libre)
        assertEquals("sans effet apres la fermeture", EtatCarte(), etat.terminer().completer(suite))
        val autre = EtatCarte().ajouter(Ajout(point = 8, creeLe = 0))
        assertEquals("sans effet sur un autre ajout", autre, autre.completer(suite))
    }

    @Test
    fun `des points qui se couvrent sont offerts dans une liste`() {
        assertEquals(Selection.Point(3), choixDePoint(listOf(3)))
        val liste = EtatCarte().toucher(choixDePoint(listOf(3, 4)))
        assertEquals(Selection.Superposes(listOf(3, 4)), liste.bas)
        assertFalse(liste.libre)
        assertTrue("un toucher a cote ferme la liste", liste.toucher(place).libre)
        assertEquals(Selection.Point(4), liste.toucher(Selection.Point(4)).selection)
        assertEquals("un seul point restant", Selection.Point(4), liste.existant(listOf(4), emptyList()).selection)
        assertEquals(liste, liste.existant(listOf(3, 4, 5), emptyList()))
    }

    @Test
    fun `un point deplace au doigt peut etre remis a sa place`() {
        val etat = EtatCarte().choisir(Selection.Deplace(3, ici, 250.0))
        assertEquals(3L, etat.point)
        assertEquals(etat.selection, etat.bas)
        assertTrue(etat.toucher(place).libre)
        assertTrue(etat.existant(listOf(4), emptyList()).libre)
        assertNull("une fiche ordinaire est en haut", EtatCarte().choisir(Selection.Point(3)).bas)
    }

    @Test
    fun `un deplacement montre la nouvelle place, puis rend la fiche`() {
        val etat = EtatCarte().choisir(place).deplacer(7)
        assertEquals(7L, etat.point)
        assertNull("la place touchee avant n'est pas celle du point", etat.endroit)
        assertEquals(la, etat.placerIci(la).endroit)
        assertEquals(EtatCarte(selection = place), etat.placerIci(la).terminer())
        assertEquals("sans effet hors d'un deplacement", EtatCarte(), EtatCarte().placerIci(la))
    }

    @Test
    fun `apres un dessin, seule la fiche de la zone revient`() {
        val dessin = Dessin().toucher(ici, null)
        assertEquals(dessin, EtatCarte().dessiner(dessin).dessin)
        assertTrue(EtatCarte().choisir(place).dessiner(dessin).terminer().libre)
        val zone = EtatCarte().choisir(Selection.Zone(4))
        assertEquals(zone, zone.dessiner(dessin).dessiner(dessin.toucher(la, null)).terminer())
    }

    @Test
    fun `le retour ferme d'abord la recherche, puis la fiche`() {
        val etat = EtatCarte().choisir(place).rechercher()
        assertEquals(EtatCarte(selection = place), etat.retour())
        assertTrue(etat.retour().retour().libre)
    }

    @Test
    fun `un point ou une zone supprimes n'ont plus de fiche`() {
        assertTrue(EtatCarte().choisir(Selection.Point(3)).existant(listOf(4), listOf(3)).libre)
        assertTrue(EtatCarte().choisir(Selection.Zone(3)).existant(listOf(3), emptyList()).libre)
        val present = EtatCarte().choisir(Selection.Point(3))
        assertEquals(present, present.existant(listOf(3), emptyList()))
        assertEquals(EtatCarte(selection = place), EtatCarte(selection = place).existant(emptyList(), emptyList()))
    }

    /** Une rotation ou un arrêt par Android ne doit rien faire perdre, surtout pas un dessin. */
    @Test
    fun `tout etat survit a son enregistrement`() {
        val dessin = Dessin().toucher(ici, null).toucher(la, null)
        val etats = listOf(
            EtatCarte(), EtatCarte().rechercher(), EtatCarte().placer(), EtatCarte().choisir(place).deplacer(3).placerIci(la),
            EtatCarte().ajouter(Ajout(1, 2, 3, "Camp", IconePoint.TENTE, "note", EtapeAjout.GROUPE)),
            EtatCarte().choisir(Selection.Zone(2)).dessiner(dessin), EtatCarte().choisir(zec), EtatCarte().choisir(Selection.Point(1)),
            EtatCarte().choisir(Selection.Superposes(listOf(1, 2))), EtatCarte().choisir(Selection.Deplace(1, ici, null)),
        )
        for (etat in etats) {
            val octets = ByteArrayOutputStream().also { ObjectOutputStream(it).writeObject(etat) }.toByteArray()
            val relu = ObjectInputStream(ByteArrayInputStream(octets)).readObject() as EtatCarte
            assertEquals(etat, relu)
            assertEquals(etat.libre, relu.libre)
        }
    }
}
