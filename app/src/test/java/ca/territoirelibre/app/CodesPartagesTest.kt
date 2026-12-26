package ca.territoirelibre.app

import ca.territoirelibre.app.donnees.Geometrie
import ca.territoirelibre.app.territoire.Categorie
import ca.territoirelibre.app.territoire.Droit
import ca.territoirelibre.app.territoire.MODES_LIBRES
import ca.territoirelibre.app.territoire.Statut
import ca.territoirelibre.app.territoire.TypeMunicipal
import ca.territoirelibre.app.territoire.UtilisationMunicipale
import ca.territoirelibre.app.territoire.Vocation
import ca.territoirelibre.app.territoire.statutTenure
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * Compare les codes de l'application à `outils/paquets/codes.json`, que `test_paquets.py` compare à ceux des outils.
 * Une inversion fausserait les cartes installées sans aucune erreur.
 */
class CodesPartagesTest {
    private val codes = File("../outils/paquets/codes.json").reader().use { JsonParser.parseReader(it).asJsonObject }

    private fun liste(nom: String) = codes.getAsJsonArray(nom).map { it.asJsonObject }
    private fun parCode(nom: String) = liste(nom).associate { it.entier("code") to it.texte("application") }
    private fun JsonObject.entier(cle: String) = get(cle).asInt
    private fun JsonObject.texte(cle: String) = get(cle).asString

    @Test
    fun `vocations, categories et droits`() {
        assertEquals(parCode("vocations"), Vocation.entries.associate { it.code to it.name })
        assertEquals(parCode("categories"), (1..Categorie.entries.size).associateWith { Categorie.selonCode(it)?.name })
        val droits = codes.getAsJsonObject("droits").entrySet().associate { it.key to it.value.asInt }
        assertEquals(droits, Droit.entries.associate { it.name to it.bit })
    }

    @Test
    fun `chaque domanialite donne le statut attendu`() {
        for (cas in liste("domanialites")) {
            assertEquals(Statut.valueOf(cas.texte("application")), statutTenure(cas.entier("code"), cas.entier("mode")))
        }
    }

    @Test
    fun `modes publics sans restriction connue`() {
        assertEquals(codes.getAsJsonArray("modes_libres").map { it.asInt }.toSet(), MODES_LIBRES)
    }

    @Test
    fun `utilisations municipales`() {
        val attendues = codes.getAsJsonObject("municipal").entrySet()
            .associate { (type, liste) -> TypeMunicipal.valueOf(type) to liste.asJsonArray.map { it.asInt }.toSet() }
        assertEquals(attendues, UtilisationMunicipale.entries.groupBy({ it.type }, { it.code }).mapValues { it.value.toSet() })
    }

    @Test
    fun `motifs de chaque geometrie`() {
        val attendus = codes.getAsJsonObject("motifs").entrySet()
            .associate { (geometrie, liste) -> geometrie to liste.asJsonArray.map { it.asString }.toSet() }
        assertEquals(attendus, Geometrie.entries.associate { g -> g.name.lowercase() to g.motifs.map { it.name.lowercase() }.toSet() })
    }

    @Test
    fun `noms des regions, dans l'ordre de leur numero`() {
        val ressources = File("src/main/res/values/strings.xml").readText()
        val tableau = ressources.substringAfter("<string-array name=\"regions\"").substringBefore("</string-array>")
        val noms = Regex("<item>(.*?)</item>").findAll(tableau).map { it.groupValues[1] }.toList()
        assertEquals(liste("regions").associate { it.entier("code") to it.texte("nom") }, noms.withIndex().associate { (i, nom) -> i + 1 to nom })
    }
}
