package ca.territoirelibre.app.points

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class IconePointTest {
    /** Les vrais textes de l'application, pour vérifier la recherche telle que l'utilisateur la voit. */
    private val textes = run {
        val racine = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/values/strings.xml")).documentElement.getElementsByTagName("string")
        (0 until racine.length).associate { i ->
            val noeud = racine.item(i)
            noeud.attributes.getNamedItem("name").nodeValue to
                noeud.textContent.replace("\\'", "'").replace("\\u00A0", "\u00A0")
        }
    }

    private val cherchables = IconePoint.entries.map {
        val cle = "icone_${it.name.lowercase()}"
        IconeCherchable(
            it, textes.getValue(cle), textes.getValue("${cle}_mots"),
            textes.getValue("famille_${it.famille.name.lowercase()}"),
        )
    }

    private fun chercher(texte: String) = filtrerIcones(texte, cherchables)

    @Test
    fun `chaque icône a un nom distinct et un dessin lisible`() {
        assertEquals(cherchables.size, cherchables.map { it.nom }.distinct().size)
        val couche = Regex("([PV]|[TU][0-9.]+) M[-0-9., MLHVCQTAZmlhvcqtaz]+")
        for (icone in IconePoint.entries) {
            for (partie in icone.dessin.split('|')) assertTrue("$icone : $partie", couche.matches(partie))
        }
    }

    @Test
    fun `sans texte, toutes les icônes sont offertes`() {
        assertEquals(IconePoint.entries, chercher("  "))
    }

    @Test
    fun `le nom exact d'une icône la donne en premier`() {
        for (c in cherchables) assertTrue(c.nom, c.icone in chercher(c.nom).take(2))
    }

    @Test
    fun `accents, casse, pluriel et petits mots ne comptent pas`() {
        assertEquals(IconePoint.EPAVE, chercher("ÉPAVES").first())
        assertEquals(IconePoint.EPAVE, chercher("epave").first())
        assertEquals(IconePoint.MISE_A_L_EAU, chercher("mise a l'eau").first())
        assertEquals(IconePoint.COUP_DE_COEUR, chercher("cœur").first())
        assertEquals(IconePoint.CHASSEUR_A_L_AFFUT, chercher("chasseur a laffut").first())
    }

    @Test
    fun `les mots courants mènent à la bonne icône`() {
        assertTrue(IconePoint.CERF in chercher("chevreuil"))
        assertTrue(IconePoint.MOTONEIGE in chercher("skidoo"))
        assertTrue(IconePoint.QUAD in chercher("quatre roues"))
        assertTrue(IconePoint.GELINOTTE in chercher("perdrix"))
        assertTrue(IconePoint.TOILETTE_SECHE in chercher("bécosse"))
        assertTrue(chercher("pêche").containsAll(IconePoint.entries.filter { it.famille == FamilleIcones.PECHE }))
        assertTrue(chercher("zzz").isEmpty())
    }

    @Test
    fun `un champignon se trouve par son nom courant, un surnom ou son nom latin`() {
        assertEquals(IconePoint.CHAGA, chercher("inonotus").first())
        assertEquals(IconePoint.CEPE, chercher("Boletus edulis").first())
        assertTrue(IconePoint.TROMPETTE_DES_MORTS in chercher("corne d'abondance"))
        assertTrue(chercher("champignon").containsAll(IconePoint.entries.filter { it.famille == FamilleIcones.MYCOLOGIE }))
        // Seule l'icône de tous les champignons n'a pas de nom latin.
        assertEquals(
            listOf(IconePoint.CHAMPIGNONS),
            IconePoint.entries.filter { it.famille == FamilleIcones.MYCOLOGIE && it.latin == null },
        )
    }

    @Test
    fun `un fruit sauvage se trouve par son nom courant, un surnom ou son nom latin`() {
        assertEquals(IconePoint.CHICOUTAI, chercher("plaquebière").first())
        assertEquals(IconePoint.CANNEBERGES, chercher("atoca").first())
        assertEquals(IconePoint.CERISES_A_GRAPPES, chercher("Prunus virginiana").first())
        assertTrue(IconePoint.NOISETTES in chercher("noix"))
        assertTrue(chercher("fruit").containsAll(IconePoint.entries.filter { it.famille == FamilleIcones.FRUITS }))
        // Les points déjà enregistrés avec ces deux noms gardent leur icône.
        assertEquals(FamilleIcones.FRUITS, IconePoint.deNom("BLEUETS")?.famille)
        assertEquals(FamilleIcones.FRUITS, IconePoint.deNom("FRAMBOISES")?.famille)
    }

    @Test
    fun `une icône inconnue devient une épingle simple`() {
        assertNull(IconePoint.deNom("ANCIENNE_ICONE_RETIREE"))
        assertNull(IconePoint.deNom(null))
        assertEquals(IconePoint.ORIGNAL, IconePoint.deNom("ORIGNAL"))
    }
}
