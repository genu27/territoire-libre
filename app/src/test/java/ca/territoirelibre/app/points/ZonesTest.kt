package ca.territoirelibre.app.points

import ca.territoirelibre.app.geo.Endroit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ZonesTest {
    /** Environ 1 112 m de haut sur 758 m de large à cette latitude. */
    private val carre = listOf(Endroit(47.0, -73.0), Endroit(47.0, -72.99), Endroit(47.01, -72.99), Endroit(47.01, -73.0))
    private val trou = listOf(Endroit(47.004, -72.996), Endroit(47.004, -72.994), Endroit(47.006, -72.994), Endroit(47.006, -72.996))

    @Test
    fun `la superficie et le périmètre sont justes`() {
        val aire = superficie(formeSimple(carre))
        assertEquals(1111.95 * 758.27, aire, 500.0)
        assertEquals(aire, superficie(formeSimple(carre.reversed())), 1e-3)
        assertEquals(aire * 0.96, superficie(Forme(listOf(listOf(carre, trou)))), aire * 0.001)
        assertEquals(2 * (1111.95 + 758.3), perimetre(formeSimple(carre)), 2.0)
    }

    @Test
    fun `un trou et une autre partie comptent pour savoir si un endroit est dans la zone`() {
        val loin = carre.map { Endroit(it.latitude + 1, it.longitude) }
        val forme = Forme(listOf(listOf(carre, trou), listOf(loin)))
        assertTrue(contient(forme, 47.002, -72.998))
        assertFalse(contient(forme, 47.005, -72.995))
        assertTrue(contient(forme, 48.005, -72.995))
        assertFalse(contient(forme, 47.5, -72.995))
        assertFalse(contient(forme, 47.005, -73.001))
    }

    @Test
    fun `un contour qui se croise est reconnu`() {
        assertFalse(seCroise(carre))
        assertFalse(seCroise(carre.take(3)))
        assertTrue(seCroise(listOf(carre[0], carre[2], carre[1], carre[3])))
        // Un coin qui revient sur le côté précédent, ou posé sur un autre côté.
        assertTrue(seCroise(listOf(Endroit(0.0, 0.0), Endroit(0.0, 2.0), Endroit(0.0, 1.0), Endroit(1.0, 1.0))))
        assertTrue(seCroise(listOf(Endroit(0.0, 0.0), Endroit(0.0, 4.0), Endroit(2.0, 4.0), Endroit(0.0, 2.0), Endroit(2.0, 0.0))))
    }

    @Test
    fun `les sommets répétés sont retirés`() {
        assertEquals(carre, contourPropre(listOf(carre[0]) + carre + carre[0]))
        assertNull(contourPropre(listOf(carre[0], carre[1], carre[0])))
        assertNull(contourPropre(emptyList()))
    }

    @Test
    fun `la forme enregistrée est rendue exactement`() {
        val forme = Forme(listOf(listOf(carre, trou), listOf(carre.map { Endroit(it.latitude / 3, -1.2e-7) })))
        assertEquals(forme, ConversionForme().lire(ConversionForme().ecrire(forme)))
    }

    @Test
    fun `une zone suit la couleur du groupe, sauf si elle a la sienne`() {
        val groupe = Groupe(1, "Chasse", CouleurPoint.VERT.code, visible = false)
        val zone = Zone(5, "A", forme = formeSimple(carre), creeLe = 0, groupeId = 1)
        assertEquals(CouleurPoint.VERT.argb, zone.argb(groupe))
        assertEquals(CouleurPoint.BLEU.argb, zone.copy(couleur = CouleurPoint.BLEU.code).argb(groupe))
        assertTrue(zonesTracees(listOf(groupe), listOf(zone), null).isEmpty())
        assertTrue(zonesTracees(listOf(groupe), listOf(zone), 5).single().choisie)
    }

    /** Room refuse d'ouvrir la base si la migration ne donne pas exactement cette structure. */
    @Test
    fun `la migration crée la table attendue par Room`() {
        val schema = File("schemas/ca.territoirelibre.app.points.BasePoints/2.json").readText()
        for (commande in CREATION_ZONES) {
            assertTrue(commande, commande.replace("EXISTS `zone`", "EXISTS `\${TABLE_NAME}`").replace("ON `zone`", "ON `\${TABLE_NAME}`") in schema)
        }
    }

    private fun dessin(vararg coins: Endroit) = coins.fold(Dessin()) { dessin, coin -> dessin.toucher(coin, null) }

    @Test
    fun `chaque toucher ajoute un coin et toucher le premier ferme la zone`() {
        val deux = dessin(carre[0], carre[1])
        assertFalse(deux.peutFermer)
        // Avec deux coins, le premier ne peut pas fermer : il est choisi.
        assertEquals(0, deux.toucher(carre[0], PartieTouchee(0)).choisi)
        val ferme = deux.toucher(carre[2], null).toucher(carre[3], null).toucher(carre[0], PartieTouchee(0))
        assertTrue(ferme.peutEnregistrer)
        assertEquals(formeSimple(carre), ferme.forme)
        // Une fois fermée, un toucher ailleurs ne change rien.
        assertEquals(ferme, ferme.toucher(Endroit(48.0, -73.0), null))
    }

    @Test
    fun `un coin se déplace, s'ajoute et se supprime`() {
        val ferme = dessin(*carre.toTypedArray()).fermer()
        val ailleurs = Endroit(47.02, -72.98)
        val glisse = ferme.glisser(PartieTouchee(2), Endroit(47.5, -72.5))
        assertEquals(2, glisse.choisi)
        // Chaque mouvement part du même dessin : tout le geste se défait d'un coup.
        val fini = ferme.glisser(PartieTouchee(2), ailleurs)
        assertEquals(ailleurs, fini.coins[2])
        assertEquals(carre, fini.defaire().coins)
        val ajoute = ferme.glisser(PartieTouchee(3, milieu = true), ailleurs)
        assertEquals(carre + ailleurs, ajoute.coins)
        assertEquals(carre, ajoute.supprimerCoin().coins)
        // Un simple toucher sur un milieu y ajoute un coin; ailleurs, il ne déplace jamais le coin choisi.
        val milieu = ferme.toucher(ailleurs, PartieTouchee(3, milieu = true))
        assertEquals(ferme.milieu(3), milieu.coins[4])
        assertEquals(milieu.copy(choisi = null), milieu.toucher(ailleurs, null))
        // Le premier coin glisse aussi avant la fermeture.
        assertEquals(ailleurs, dessin(*carre.toTypedArray()).glisser(PartieTouchee(0), ailleurs).coins[0])
        val triangle = dessin(*carre.take(3).toTypedArray()).fermer().toucher(carre[0], PartieTouchee(0))
        assertFalse(triangle.peutSupprimerCoin)
        assertEquals(triangle, triangle.supprimerCoin())
    }

    @Test
    fun `défaire revient sur chaque étape`() {
        val ferme = dessin(*carre.toTypedArray()).fermer()
        assertEquals(carre, ferme.defaire().coins)
        assertFalse(ferme.defaire().ferme)
        assertEquals(carre.take(2), ferme.defaire().defaire().defaire().coins)
        val vide = generateSequence(ferme) { it.defaire() }.take(10).last()
        assertTrue(vide.coins.isEmpty())
        assertFalse(vide.modifie)
    }

    @Test
    fun `un contour croisé ne peut pas être enregistré`() {
        assertFalse(dessin(carre[0], carre[2], carre[1], carre[3]).fermer().peutEnregistrer)
    }

    @Test
    fun `seul un polygone simple peut être redessiné`() {
        val zone = Zone(5, "A", forme = formeSimple(carre), creeLe = 0)
        assertEquals(carre, dessinDe(zone)?.coins)
        assertFalse(dessinDe(zone)!!.modifie)
        assertNull(dessinDe(zone.copy(forme = Forme(listOf(listOf(carre, trou))))))
    }
}
