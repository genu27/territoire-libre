package ca.territoirelibre.app.points.fichiers

import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.points.CouleurPoint
import ca.territoirelibre.app.points.Forme
import ca.territoirelibre.app.points.Groupe
import ca.territoirelibre.app.points.LONGUEUR_NOTE
import ca.territoirelibre.app.points.Zone
import ca.territoirelibre.app.points.coordonnees
import ca.territoirelibre.app.points.formeSimple
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FichiersZonesTest {
    private val carre = listOf(Endroit(47.0, -73.0), Endroit(47.0, -72.99), Endroit(47.01, -72.99), Endroit(47.01, -73.123456789012))
    private val trou = listOf(Endroit(47.004, -72.996), Endroit(47.006, -72.996), Endroit(47.006, -72.994))
    private val groupe = Groupe(1, "Chasse & pêche", CouleurPoint.VERT.code)
    private val zones = listOf(
        Zone(1, "Secteur <Nord> 🦌", "Ligne 1\nLigne \"2\"", formeSimple(carre), 1_798_122_600_123, 1, CouleurPoint.BLEU.code),
        Zone(2, "Îles", "", Forme(listOf(listOf(carre, trou), listOf(trou.reversed()))), 0),
    )

    private fun lire(texte: String) = lireFichier(texte.byteInputStream())
    private fun kml(contenu: String) =
        (lire("<kml xmlns=\"http://www.opengis.net/kml/2.2\"><Document>$contenu</Document></kml>") as ContenuFichier.Zones).contenu

    private fun polygone(coordonnees: String) =
        "<Polygon><outerBoundaryIs><LinearRing><coordinates>$coordonnees</coordinates></LinearRing></outerBoundaryIs></Polygon>"

    private val triangle = "-73,47,0\n -72,47,0 -72,48 -73,47,0"

    @Test
    fun `une zone exportée en KML puis importée reste identique`() {
        val contenu = (lire(ecrireKml(zones, listOf(groupe))) as ContenuFichier.Zones).contenu
        assertEquals(
            ContenuZones(
                listOf(
                    ZoneLue(zones[0].nom, zones[0].note, zones[0].forme, zones[0].creeLe, groupe.nom, CouleurPoint.BLEU.code),
                    ZoneLue(zones[1].nom, "", zones[1].forme, 0, null, null),
                ),
                0, false,
            ),
            contenu,
        )
        assertTrue(zonesSansDoublons(contenu.zones, listOf(groupe), zones).isEmpty())
    }

    @Test
    fun `une note exportée en KML reste du texte dans un lecteur qui interprète le HTML`() {
        fun description(kml: String) = kml.substringAfter("<description>").substringBefore("</description>")
        for (note in listOf("<img src=\"http://localhost:1/a\">", "&lt;b&gt; &amp;amp; A & B", "]]><b>", "<".repeat(LONGUEUR_NOTE))) {
            val fichier = ecrireKml(listOf(zones[0].copy(note = note)), emptyList())
            // Après la lecture du XML, il ne reste aucun chevron, et chaque « & » est lui-même codé.
            val texte = description(fichier).replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
            assertFalse(texte, '<' in texte || Regex("&(?!amp;|lt;|gt;)") in texte)
            val contenu = (lire(fichier) as ContenuFichier.Zones).contenu
            assertEquals(note, contenu.zones.single().note)
            assertFalse(contenu.raccourcis)
        }
        val simple = ecrireKml(listOf(zones[0]), emptyList())
        assertEquals(zones[0].note, description(simple))
        assertFalse("noteHtml" in simple)
    }

    @Test
    fun `la description d'une autre application est gardée telle quelle`() {
        val lue = kml("<Placemark><description>A &amp;lt; B</description>${polygone(triangle)}</Placemark>").zones.single()
        assertEquals("A &lt; B", lue.note)
    }

    @Test
    fun `le KML d'une autre application est lu, sans ses points ni ses lignes`() {
        val contenu = kml(
            "<name>Document</name><Folder><name>Camp</name><Folder><Placemark><name>A</name>" +
                "<MultiGeometry>${polygone(triangle)}</MultiGeometry></Placemark></Folder></Folder>" +
                "<Placemark><name>P</name><Point><coordinates>-73,47</coordinates></Point></Placemark>" +
                "<Placemark>${polygone(triangle)}</Placemark>",
        )
        assertEquals(listOf("A", coordonnees(47.0, -73.0)), contenu.zones.map { it.nom })
        assertEquals(listOf("Camp", null), contenu.zones.map { it.groupe })
        assertEquals(3, contenu.zones[0].forme.sommets)
        assertEquals(1, contenu.ignores)
    }

    @Test
    fun `un KML dangereux ou invalide est refusé`() {
        for (mauvais in listOf("400,47 -72,47 -72,48", "-73 -72,47 -72,48", "a,b")) {
            assertThrows(FichierInvalide::class.java) { kml("<Placemark>${polygone(mauvais)}</Placemark>") }
        }
        assertThrows(FichierInvalide::class.java) { lire("<!DOCTYPE kml [<!ENTITY a \"b\">]><kml>&a;</kml>") }
        assertThrows(FichierInvalide::class.java) { lire("<html></html>") }
        assertThrows(FichierInvalide::class.java) { lire("") }
        assertThrows(ZonesTropGrosses::class.java) {
            kml("<Placemark>${polygone(triangle)}</Placemark>".repeat(MAXIMUM_ZONES + 1))
        }
    }

    @Test
    fun `les sommets d'un seul repère sont comptés avant d'être gardés`() {
        // Beaucoup de petits contours, puis des contours vides : aucun ne dépasse seul une limite.
        for (contour in listOf("-73,47 -72,47 -72,48 -73,47", "")) {
            assertThrows(ZonesTropGrosses::class.java) {
                kml("<Placemark><MultiGeometry>${polygone(contour).repeat(200_001)}</MultiGeometry></Placemark>")
            }
        }
    }

    @Test
    fun `un fichier KML près des limites est accepté`() {
        // 100 zones de 1 000 sommets, avec le premier répété à la fin.
        val cercle = (0..1_000).joinToString(" ") {
            val angle = 2 * Math.PI * (it % 1_000) / 1_000
            "${-73 + Math.cos(angle)},${47 + Math.sin(angle)}"
        }
        val zones = kml("<Placemark>${polygone(cercle)}</Placemark>".repeat(100)).zones
        assertEquals(100_000, zones.sumOf { it.forme.sommets })
    }

    @Test
    fun `un fichier GPX est toujours reconnu`() {
        val contenu = lire("\uFEFF<?xml version=\"1.0\"?>\n<gpx><wpt lat=\"47\" lon=\"-73\"/></gpx>")
        assertEquals(1, (contenu as ContenuFichier.Points).contenu.points.size)
    }

    private fun objet(geometrie: Any?, vararg proprietes: Pair<String, Any?>) =
        mapOf("type" to "Feature", "properties" to mapOf(*proprietes), "geometry" to geometrie)

    private val anneau = listOf(listOf(-73, 47), listOf(-72.0, 47.0, 12), listOf(-72, 48), listOf(-73, 47))
    private val surface = mapOf("type" to "Polygon", "coordinates" to listOf(anneau))

    @Test
    fun `le GeoJSON donne ses surfaces, ses noms et ses groupes`() {
        val contenu = zonesGeoJson(
            mapOf(
                "type" to "FeatureCollection",
                "features" to listOf(
                    objet(surface, "Nom" to "A", "note" to "N", "groupe" to "G", "couleur" to 3),
                    objet(mapOf("type" to "MultiPolygon", "coordinates" to listOf(listOf(anneau), listOf(anneau))), "name" to 12),
                    objet(mapOf("type" to "Point", "coordinates" to listOf(-73, 47))),
                    objet(null),
                ),
            ),
        )
        assertEquals(listOf("A", "12"), contenu.zones.map { it.nom })
        assertEquals("N", contenu.zones[0].note)
        assertEquals("G", contenu.zones[0].groupe)
        assertEquals(CouleurPoint.JAUNE.code, contenu.zones[0].couleur)
        assertEquals(2, contenu.zones[1].forme.polygones.size)
        assertEquals(2, contenu.ignores)
        assertEquals(1, zonesGeoJson(surface).zones.size)
    }

    @Test
    fun `un GeoJSON en mètres, ou mal formé est refusé`() {
        val metres = mapOf("type" to "Polygon", "coordinates" to listOf(listOf(listOf(300_000, 5_200_000))))
        for (mauvais in listOf(metres, null, emptyMap<String, Any>(), mapOf("type" to "FeatureCollection"), mapOf("type" to "Polygon"))) {
            assertThrows(FichierInvalide::class.java) { zonesGeoJson(mauvais) }
        }
    }

    @Test
    fun `le GeoJSON écrit suit le format`() {
        val texte = ecrireGeoJson(zones, listOf(groupe))
        assertTrue("\"name\":\"Secteur <Nord> 🦌\",\"description\":\"Ligne 1\\u000aLigne \\\"2\\\"\"" in texte)
        assertTrue("\"groupe\":\"Chasse & pêche\"" in texte)
        assertTrue("[-73.123456789012,47.01]" in texte)
        assertTrue("\"stroke\":\"#1b4b8f\"" in texte)
        // Le premier sommet est répété, et le contour tourne dans le sens inverse des aiguilles d'une montre.
        assertTrue("[[[-73.0,47.0],[-72.99,47.0],[-72.99,47.01],[-73.123456789012,47.01],[-73.0,47.0]]]" in texte)
    }

    @Test
    fun `une zone au contour inversé est un doublon`() {
        val lue = ZoneLue("Îles", "", Forme(zones[1].forme.polygones.map { p -> p.map { it.reversed() } }), null, null, null)
        assertTrue(zonesSansDoublons(listOf(lue), emptyList(), zones).isEmpty())
        assertEquals(1, zonesSansDoublons(listOf(lue.copy(nom = "X"), lue.copy(nom = "X")), emptyList(), zones).size)
        assertNull(lue.groupe)
    }
}
