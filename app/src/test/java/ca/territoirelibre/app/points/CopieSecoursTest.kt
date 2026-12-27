package ca.territoirelibre.app.points

import ca.territoirelibre.app.geo.Endroit
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class CopieSecoursTest {
    @get:Rule
    val dossier = TemporaryFolder()

    private val contenu = ContenuPoints(
        listOf(Groupe(3, "Érablière 🍁", CouleurPoint.BRUN.code, visible = false), Groupe(9, "Vide", 1)),
        listOf(
            PointInteret(5, "Camp", "Note\nlongue", 47.1, -73.2, 312.5, 1_798_122_600_123, 3, IconePoint.ORIGNAL.name),
            PointInteret(8, "Sans groupe", "", -1.0, 2.0, null, 0, null),
        ),
        listOf(
            Zone(4, "Secteur", "Note", formeSimple(listOf(Endroit(47.0, -73.0), Endroit(47.1, -73.0), Endroit(47.0, -72.9))), 7, 3, 6),
            Zone(6, "Autre", "", formeSimple(listOf(Endroit(1.0, 1.0), Endroit(1.0, 2.0), Endroit(2.0, 1.0))), 8),
        ),
    )

    private fun copie() = CopieSecours { dossier.root }

    @Test
    fun `la copie rend exactement les points et les groupes`() {
        assertNull(copie().lire())
        copie().enregistrer(contenu)
        assertEquals(contenu, copie().lire())
        val suite = contenu.copy(points = contenu.points.take(1))
        copie().enregistrer(suite)
        assertEquals(suite, copie().lire())
    }

    /** Sans ce test, un champ ajouté à une entité mais oublié dans la copie serait perdu en silence. */
    @Test
    fun `l'exemple donne à chaque champ une autre valeur que celle par défaut`() {
        val vide = formeSimple(emptyList())
        val paires = listOf(
            contenu.groupes[0] to Groupe(nom = "", couleur = 0),
            contenu.points[0] to PointInteret(nom = "", latitude = 0.0, longitude = 0.0, creeLe = 0),
            contenu.zones[0] to Zone(nom = "", forme = vide, creeLe = 0),
        )
        for ((exemple, defaut) in paires) {
            for (champ in exemple.javaClass.declaredFields.filter { !it.isSynthetic && '$' !in it.name }) {
                champ.isAccessible = true
                assertNotEquals("Donner une valeur à ${champ.name}", champ.get(defaut), champ.get(exemple))
            }
        }
    }

    /** Même suite d'octets que celle de la version 0.1.20 de l'application. */
    @Test
    fun `une copie faite avant les zones est encore lue`() {
        val ancienne = java.util.Base64.getDecoder().decode("VExQUwAAAAEAAAABAAAAAAAAAAMAAAAFw4l0w6kAAAAIAAAAAAEAAAAAAAAABQAAAARDYW1wAAAABE5vdGVAR4zMzMzMzcBSTMzMzMzNAUBziAAAAAAAAAABoqh1drsBAAAAAAAAAAMAAAAAZAVykA==")
        assertEquals(
            ContenuPoints(
                listOf(Groupe(3, "Été", 8, visible = false)),
                listOf(PointInteret(5, "Camp", "Note", 47.1, -73.2, 312.5, 1_798_122_600_123, 3)),
            ),
            decoder(ancienne),
        )
    }

    /** Même suite d'octets que celle de la version 0.1.29 de l'application. */
    @Test
    fun `une copie faite avant les icônes est encore lue`() {
        val sansIcones = contenu.copy(points = contenu.points.map { it.copy(icone = null) })
        assertEquals(sansIcones, decoder(java.util.Base64.getDecoder().decode(COPIE_0_1_29)))
    }

    @Test
    fun `une liste vide ne remplace pas une bonne copie`() {
        copie().enregistrer(contenu)
        copie().enregistrer(ContenuPoints(emptyList(), emptyList()))
        assertEquals(contenu, copie().lire())
    }

    @Test
    fun `toute copie modifiée ou tronquée est refusée`() {
        val octets = encoder(contenu)
        for (i in octets.indices) {
            val abimes = octets.copyOf().also { it[i] = (it[i] + 1).toByte() }
            assertThrows(IOException::class.java) { decoder(abimes) }
            assertThrows(IOException::class.java) { decoder(octets.copyOf(i)) }
        }
        assertArrayEquals(octets, encoder(decoder(octets)))
    }

    @Test
    fun `l'avis survit à un arrêt de l'application jusqu'à sa fermeture`() {
        copie().signaler(12)
        val suivante = copie()
        assertNull(suivante.avis.value)
        suivante.chargerAvis()
        assertEquals(12, suivante.avis.value)
        suivante.fermerAvis()
        assertNull(copie().also { it.chargerAvis() }.avis.value)
    }
}

private const val COPIE_0_1_29 =
    "VExQUwAAAAIAAAACAAAAAAAAAAMAAAAQw4lyYWJsacOocmUg8J+NgQAAAAgAAAAAAAAAAAkAAAAEVmlkZQAAAAEBAAAAAgAAAAAA" +
        "AAAFAAAABENhbXAAAAALTm90ZQpsb25ndWVAR4zMzMzMzcBSTMzMzMzNAUBziAAAAAAAAAABoqh1drsBAAAAAAAAAAMAAAAAAAAA" +
        "CAAAAAtTYW5zIGdyb3VwZQAAAAC/8AAAAAAAAEAAAAAAAAAAAAAAAAAAAAAAAAAAAAIAAAAAAAAABAAAAAdTZWN0ZXVyAAAABE5v" +
        "dGUAAAAgNDcuMCwtNzMuMCA0Ny4xLC03My4wIDQ3LjAsLTcyLjkAAAAAAAAABwEAAAAAAAAAAwAAAAYAAAAAAAAABgAAAAVBdXRy" +
        "ZQAAAAAAAAAXMS4wLDEuMCAxLjAsMi4wIDIuMCwxLjAAAAAAAAAACAAAAAAAAAAAAKfw1cU="
