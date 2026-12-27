package ca.territoirelibre.app.points.fichiers

import ca.territoirelibre.app.points.CouleurPoint
import ca.territoirelibre.app.points.Groupe
import ca.territoirelibre.app.points.LONGUEUR_NOM
import ca.territoirelibre.app.points.LONGUEUR_NOTE
import ca.territoirelibre.app.points.PointInteret
import ca.territoirelibre.app.points.contient
import ca.territoirelibre.app.points.coordonnees
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.InputStream
import java.io.SequenceInputStream

class GpxTest {
    private val camps = Groupe(id = 1, nom = "Camps & caches", couleur = CouleurPoint.VERT.code)

    private val complet = PointInteret(
        id = 1,
        nom = "Cache <Nord> 🦌",
        note = "Première ligne\r\nDeuxième \"ligne\" ]]>",
        latitude = 47.235721123456,
        longitude = -0.00001234,
        altitude = 312.5,
        creeLe = 1_798_122_600_123,
        groupeId = 1,
        icone = "CACHE_AU_SOL",
    )
    private val simple = PointInteret(id = 2, nom = "Étang", latitude = 47.0, longitude = -73.0, creeLe = 0)

    private fun lire(gpx: String) = (lireFichier(gpx.byteInputStream()) as ContenuFichier.Points).contenu

    private fun gpx(contenu: String) = "<gpx version=\"1.1\" xmlns=\"http://www.topografix.com/GPX/1/1\">$contenu</gpx>"

    @Test
    fun `un point exporté puis importé reste identique`() {
        val fichier = ecrireGpx(listOf(complet, simple), listOf(camps))
        assertFalse(fichier.contains("E-"))
        val lus = lire(fichier)
        assertFalse(lus.raccourcis)
        assertEquals(
            listOf(
                PointGpx(
                    complet.nom, complet.note, complet.latitude, complet.longitude,
                    complet.altitude, complet.creeLe, camps.nom, complet.icone,
                ),
                PointGpx(simple.nom, "", simple.latitude, simple.longitude, null, 0, null),
            ),
            lus.points,
        )
        assertTrue(sansDoublons(lus.points, listOf(camps), listOf(complet, simple)).isEmpty())
    }

    @Test
    fun `le symbole d'une autre application est ignoré`() {
        assertNull(lire(gpx("<wpt lat='47' lon='-73'><sym>Flag, Blue</sym></wpt>")).points.single().icone)
    }

    @Test
    fun `une icône changée ne crée pas de doublon`() {
        val lus = lire(ecrireGpx(listOf(complet), listOf(camps))).points
        assertTrue(sansDoublons(lus, listOf(camps), listOf(complet.copy(icone = null))).isEmpty())
    }

    @Test
    fun `l'exportation retire les caractères interdits en XML`() {
        val point = simple.copy(nom = "A\u0000B\uD800C\u0007")
        assertEquals("ABC", lire(ecrireGpx(listOf(point), emptyList())).points.single().nom)
    }

    @Test
    fun `seuls les éléments directs d'un point le décrivent`() {
        val lu = lire(
            gpx(
                "<metadata><name>Fichier</name></metadata>" +
                    "<wpt lat=' 47 ' lon='-73'><name>\n  Camp\n nord </name><cmt>Commentaire</cmt>" +
                    "<link href='x'><text>Lien</text></link><extensions><name>Autre</name></extensions></wpt>" +
                    "<rte><rtept lat='1' lon='1'><name>R</name></rtept></rte>" +
                    "<trk><trkseg><trkpt lat='1' lon='1'/></trkseg></trk>",
            ),
        ).points.single()
        assertEquals("Camp nord", lu.nom)
        assertEquals("Commentaire", lu.note)
        assertNull(lu.creeLe)
        assertNull(lu.groupe)
    }

    @Test
    fun `un point sans nom porte ses coordonnées et peut être reconnu à la prochaine importation`() {
        val lus = lire("<gpx version='1.0'><wpt lat='47' lon='-73'/><wpt lat='47.0' lon='-73.0'/></gpx>").points
        assertEquals(coordonnees(47.0, -73.0), lus.first().nom)
        assertEquals(1, sansDoublons(lus, emptyList(), emptyList()).size)
    }

    @Test
    fun `les dates suivent le fuseau du fichier, ou le temps universel`() {
        fun date(texte: String) =
            lire(gpx("<wpt lat='1' lon='1'><time>$texte</time></wpt>")).points.single().creeLe
        assertEquals(3_600_000L, date("1970-01-01T01:00:00Z"))
        assertEquals(3_600_000L, date("1970-01-01T01:00:00"))
        assertEquals(3_600_000L, date("1969-12-31T20:00:00-05:00"))
        assertNull(date("hier"))
        assertNull(date("+999999999-01-01T00:00:00Z"))
    }

    @Test
    fun `les textes trop longs sont raccourcis sans couper un émoji`() {
        val nom = "a".repeat(LONGUEUR_NOM - 1) + "🦌"
        val lus = lire(gpx("<wpt lat='1' lon='1'><name>$nom</name><desc>${"b".repeat(50_000)}</desc></wpt>"))
        assertTrue(lus.raccourcis)
        assertEquals("a".repeat(LONGUEUR_NOM - 1), lus.points.single().nom)
        assertEquals(LONGUEUR_NOTE, lus.points.single().note.length)
    }

    @Test
    fun `un fichier malformé est refusé en entier`() {
        val fichiers = listOf(
            "",
            "PK\u0003\u0004",
            "<html></html>",
            "<gpx><wpt lat='47' lon='-73'>",
            gpx("<wpt lat='47'/>"),
            gpx("<wpt lat='91' lon='-73'/>"),
            gpx("<wpt lat='NaN' lon='-73'/>"),
            gpx("<wpt lat='nord' lon='-73'/>"),
            gpx("<wpt lat='1' lon='1'><name>&inconnue;</name></wpt>"),
        )
        for (fichier in fichiers) assertThrows(fichier, FichierInvalide::class.java) { lire(fichier) }
    }

    @Test
    fun `une déclaration DOCTYPE est refusée, donc aucune entité n'est lue`() {
        val corps = gpx("<wpt lat='1' lon='1'><name>&x;</name></wpt>")
        for (dtd in listOf("[<!ENTITY x SYSTEM 'file:///etc/hosts'>]", "SYSTEM 'http://localhost:1/x.dtd'")) {
            val erreur = assertThrows(FichierInvalide::class.java) { lire("<!DOCTYPE gpx $dtd>$corps") }
            assertEquals("DOCTYPE", erreur.message)
        }
    }

    @Test
    fun `un fichier de plus de 10 000 points est refusé`() {
        val point = "<wpt lat='1' lon='1'/>"
        assertEquals(MAXIMUM_POINTS_GPX, lire(gpx(point.repeat(MAXIMUM_POINTS_GPX))).points.size)
        assertThrows(GpxTropGros::class.java) { lire(gpx(point.repeat(MAXIMUM_POINTS_GPX + 1))) }
    }

    @Test
    fun `un élément inutilisé n'est ni gardé ni annoncé comme raccourci`() {
        val lus = lire(gpx("<wpt lat='1' lon='1'><src>${"b".repeat(50_000)}</src><name>A</name></wpt>"))
        assertFalse(lus.raccourcis)
        assertEquals("A", lus.points.single().nom)
    }

    @Test
    fun `un fichier trop imbriqué est refusé, mais pas juste avant la limite`() {
        fun imbrique(niveaux: Int) = gpx("<a>".repeat(niveaux) + "</a>".repeat(niveaux) + "<wpt lat='1' lon='1'/>")
        assertEquals(1, lire(imbrique(PROFONDEUR_MAXIMALE - 1)).points.size)
        assertThrows(FichierTropGros::class.java) { lire(imbrique(PROFONDEUR_MAXIMALE)) }
    }

    @Test
    fun `un fichier au contenu sans fin est refusé`() {
        val debut = "<gpx><trk>".byteInputStream()
        val sansFin = object : InputStream() {
            override fun read() = ' '.code
        }
        assertThrows(FichierTropGros::class.java) { lireFichier(SequenceInputStream(debut, sansFin)) }
    }

    @Test
    fun `la limite d'octets est exacte`() {
        assertEquals(10, FluxBorne(ByteArray(10).inputStream(), 10).readBytes().size)
        assertThrows(FichierTropGros::class.java) { FluxBorne(ByteArray(11).inputStream(), 10).readBytes() }
    }

    @Test(timeout = 5_000)
    fun `les blancs d'un nom sont réduits sans ralentir`() {
        assertEquals("A  B C", uneLigne(" A  B \n\t C\n"))
        assertEquals("A B", uneLigne("A" + " ".repeat(1_000_000) + "\nB"))
        assertEquals(1_000_002, uneLigne("A" + " ".repeat(1_000_000) + "B").length)
    }

    @Test
    fun `un doublon est reconnu malgré la casse du groupe et la date, mais pas malgré la note`() {
        val lu = PointGpx(
            complet.nom, complet.note, complet.latitude, complet.longitude, complet.altitude, null, "CAMPS & CACHES",
        )
        val existants = listOf(complet)
        assertTrue(sansDoublons(listOf(lu), listOf(camps), existants).isEmpty())
        assertEquals(1, sansDoublons(listOf(lu.copy(note = "Autre")), listOf(camps), existants).size)
        assertEquals(1, sansDoublons(listOf(lu.copy(groupe = null)), listOf(camps), existants).size)
    }

    @Test
    fun `le nom de fichier ne contient aucun caractère refusé`() {
        assertEquals("Territoire Libre - Camp 1 2.gpx", nomFichier("Camp 1/2:?", "gpx"))
    }
}
