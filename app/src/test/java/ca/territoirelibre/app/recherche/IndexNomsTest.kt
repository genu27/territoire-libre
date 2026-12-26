package ca.territoirelibre.app.recherche

import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.geo.Etendue
import ca.territoirelibre.app.parametres.FormatCoordonnees
import ca.territoirelibre.app.points.Groupe
import ca.territoirelibre.app.points.PointInteret
import ca.territoirelibre.app.territoire.Categorie
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class IndexNomsTest {
    private fun libelle(categorie: Categorie) = if (categorie == Categorie.ZEC) "Zec" else categorie.name

    private companion object {
        /** Le vrai fichier, inclus dans l'application. */
        val INDEX by lazy {
            File("src/main/assets/noms.xz").inputStream().use {
                IndexNoms.lire(it) { c -> if (c == Categorie.ZEC) "Zec" else c.name }
            }
        }
        val LA_TUQUE = Endroit(47.44, -72.78)
    }

    private fun chercher(texte: String, origine: Endroit? = LA_TUQUE) =
        runBlocking { INDEX.chercher(texte, origine) }

    @Test
    fun `le format ecrit par noms_py est relu`() = runBlocking {
        // Même contenu que test_encoder, dans test_paquets.py.
        val octets = (
            "00000001000000034c616300000001000000084c61205475717565000000020000000f5a656320c3890a4c6163204c6f6e67" +
                "000000010100075300" + "00072bf0" + "fff4dc70" + "fff4b560" + "0000000000" + "00073f78000735b4" + "fff4c8e8fff4d2ac"
            ).chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val index = IndexNoms.lireContenu(octets.inputStream(), ::libelle)
        assertEquals(
            Resultat.Lieu("Zec É", "Zec", null, 47.5, -73.5, true, Categorie.ZEC, Etendue(48.0, 47.0, -73.0, -74.0)),
            index.chercher("zec e", null).single(),
        )
        assertEquals(
            Resultat.Lieu("Lac Long", "Lac", "La Tuque", 47.25, -73.25, false),
            index.chercher("lac long", null).single(),
        )
        assertEquals(listOf("Lac Long"), index.lacs(Etendue(48.0, 47.0, -73.0, -74.0)).map { it.nom })
    }

    @Test
    fun `accents, traits d'union, ordre et petits mots ne comptent pas`() {
        assertEquals("ile aux coeurs", plier("Île-aux-Cœurs"))
        for (texte in listOf("zec wessonneau", "WESSONNEAU ZEC", "Zec Wess")) {
            assertEquals(texte, "Zec Wessonneau", chercher(texte).first().nom)
        }
        assertEquals("Zec Chapeau-de-Paille", chercher("zec du chapeau de paille").first().nom)
        assertTrue(chercher("lac truite").first().nom in listOf("Lac à la Truite", "Lac de la Truite"))
        assertEquals("Saint-Tite", chercher("st-tite").first().nom)
    }

    @Test
    fun `une ville passe avant une colline du meme nom`() {
        val premier = chercher("la tuque").first()
        assertEquals("Ville", premier.type)
        assertEquals("Shawinigan", chercher("shawinigan").first().nom)
        assertEquals("Ville", chercher("shawinigan").first().type)
    }

    @Test
    fun `toutes les sortes de lieux se trouvent`() {
        assertTrue(chercher("lac-normand").any { it.type == "Territoire non organisé" })
        assertTrue(chercher("canton laverlochère").any { it.type == "Canton" })
        assertTrue(chercher("reserve faunique mastigouche").any { it.categorie == Categorie.RESERVE_FAUNIQUE })
        assertTrue(chercher("parc national mauricie").any { it.categorie == Categorie.PARC_CANADA })
        assertTrue(chercher("club odanak").any { it.categorie == Categorie.POURVOIRIE })
        assertTrue(chercher("bureau de poste").none { it.type == "Bureau de poste" })
    }

    @Test
    fun `les homonymes sont classes par distance et la municipalite les distingue`() {
        val lacs = chercher("lac long")
        assertEquals(RESULTATS_MAXIMUM, lacs.size)
        assertTrue(lacs.all { it.nom == "Lac Long" })
        assertTrue(chercher("lac long la tuque").first().run { nom == "Lac Long" && municipalite == "La Tuque" })
        assertEquals("Lac Archambault", chercher("lac archambault cartier").first().nom)
        // Le grand lac d'abord, même vu de La Tuque.
        assertEquals(48.6, chercher("lac saint-jean").first().latitude, 0.2)
    }

    @Test
    fun `rien pour un texte trop court ou inconnu`() {
        for (texte in listOf("", " ", "l", "-", "xqzxqz")) assertEquals(texte, 0, chercher(texte).size)
    }

    @Test
    fun `les points de l'utilisateur sont trouves par leur nom`() {
        val groupe = Groupe(1, "Chasse", 1)
        val points = listOf("Cache du lac", "Lac", "Camp").mapIndexed { i, nom ->
            PointInteret(i + 1L, nom, latitude = 47.0, longitude = -73.0, creeLe = 0, groupeId = 1)
        }
        val trouves = rechercher("lac", FormatCoordonnees.DECIMAL, listOf(groupe), points)
        assertEquals(listOf("Lac", "Cache du lac"), trouves.map { (it as Resultat.Point).point.nom })
        assertEquals(groupe, (trouves[0] as Resultat.Point).groupe)
        assertTrue(rechercher("46,5 -73,5", FormatCoordonnees.DECIMAL).single() is Resultat.Coordonnees)
    }

    @Test
    fun `niveaux`() {
        fun niveau(nom: String, texte: String) = niveauNom(nom, motsCherches(texte))
        assertEquals(0, niveau("Lac à la Truite", "truite lac"))
        assertEquals(1, niveau("Petit lac Long", "lac long"))
        assertEquals(2, niveau("Lac Longue", "lac long"))
        assertNull(niveau("Lac Rond", "lac long"))
    }
}
