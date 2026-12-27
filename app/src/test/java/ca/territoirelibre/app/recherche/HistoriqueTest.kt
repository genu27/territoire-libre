package ca.territoirelibre.app.recherche

import ca.territoirelibre.app.geo.Etendue
import ca.territoirelibre.app.parametres.FormatCoordonnees
import ca.territoirelibre.app.points.PointInteret
import ca.territoirelibre.app.territoire.Categorie
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class HistoriqueTest {
    private fun lac(nom: String, latitude: Double = 47.0, municipalite: String? = "Saint-Zénon") =
        Resultat.Lieu(nom, "Lac", municipalite, latitude, -73.5, grand = false)

    private val zec = Resultat.Lieu(
        "Zec Wessonneau", "Zec", null, 47.3, -73.2, grand = true,
        categorie = Categorie.entries.first(), etendue = Etendue(47.5, 47.1, -73.0, -73.4),
    )

    private fun historique(vararg resultats: Resultat) =
        resultats.foldIndexed(emptyList<RecherchePassee>()) { i, liste, resultat -> liste.avec(resultat.cible, i.toLong()) }

    private fun retrouver(historique: List<RecherchePassee>, points: List<PointInteret> = emptyList()) =
        retrouver(historique, FormatCoordonnees.DECIMAL, emptyList(), points, emptyList())

    private fun noms(retrouvees: List<Retrouvee>) = retrouvees.map {
        when (val r = it.resultat) {
            is Resultat.Lieu -> r.nom
            is Resultat.Point -> r.point.nom
            is Resultat.Coordonnees -> r.texte
            is Resultat.ZoneTrouvee -> r.zone.nom
        }
    }

    @Test
    fun `tout se relit comme il a ete ecrit`() {
        val tout = listOf(
            Cible.Coordonnees(46.81228, -71.21454), Cible.Point(4), Cible.ZoneTrouvee(7),
            Cible.Lieu(lac("Lac à l'Épaule")), Cible.Lieu(lac("Lac Long", municipalite = null)), Cible.Lieu(zec),
        ).mapIndexed { i, cible -> RecherchePassee(1_798_000_000_000 + i, cible) }
        assertEquals(tout, lireHistorique(ecrireHistorique(tout)))
    }

    @Test
    fun `une ligne illisible n'emporte pas les autres`() {
        val bonne = ecrireHistorique(historique(zec))
        for (mauvaise in listOf("", "x", "5", "5\tq\t1", "5\tp\tabc", "5\tc\t46", "5\tl\tLac", "5\tl\tLac\tLac\t\tx\ty\ttrue")) {
            assertEquals(mauvaise, 1, lireHistorique("$mauvaise\n$bonne").size)
        }
        assertEquals(emptyList<RecherchePassee>(), lireHistorique(null))
    }

    @Test
    fun `un endroit choisi de nouveau remonte sans se repeter`() {
        val liste = historique(lac("A"), lac("B"), lac("A"))
        assertEquals(listOf("A", "B"), noms(retrouver(liste)))
        assertEquals(2L, liste[0].moment)
        // Deux lacs du même nom restent deux endroits.
        assertEquals(2, historique(lac("Lac Long"), lac("Lac Long", latitude = 48.0)).size)
        assertEquals(1, historique(Resultat.Coordonnees("", 46.47, -73.62), Resultat.Coordonnees("", 46.470001, -73.62)).size)
    }

    @Test
    fun `les plus anciennes sont oubliees`() {
        val liste = historique(*Array(HISTORIQUE_MAXIMUM + 5) { lac("Lac $it", latitude = 45 + it / 100.0) })
        assertEquals(HISTORIQUE_MAXIMUM, liste.size)
        assertEquals("Lac ${HISTORIQUE_MAXIMUM + 4}", noms(retrouver(liste)).first())
    }

    @Test
    fun `un point suit son nouveau nom et disparait avec lui`() {
        val point = PointInteret(id = 3, nom = "Camp", latitude = 47.0, longitude = -73.0, creeLe = 0)
        val liste = historique(Resultat.Point(point, null))
        assertEquals(listOf("Chalet"), noms(retrouver(liste, listOf(point.copy(nom = "Chalet")))))
        assertEquals(emptyList<String>(), noms(retrouver(liste)))
    }

    @Test
    fun `les recherches qui repondent au texte sont proposees`() {
        val passees = retrouver(
            historique(lac("Lac Mastigouche"), zec, lac("Petit lac Mastigouche", 46.0), Resultat.Coordonnees("", 46.81228, -71.21454)),
        )
        // Le nom exact d'abord, sinon le plus récent.
        assertEquals(listOf("Lac Mastigouche", "Petit lac Mastigouche"), noms(proposer(passees, "lac mastigouche")))
        assertEquals(listOf("Petit lac Mastigouche", "Lac Mastigouche"), noms(proposer(passees, "masti")))
        assertEquals(listOf("Petit lac Mastigouche", "Lac Mastigouche"), noms(proposer(passees, "MASTIGOUCHE saint-zenon")))
        assertEquals(1, proposer(passees, "46,81").size)
        for (texte in listOf("", "m", "saint-zénon", "46,81228 -71,21454")) assertEquals(texte, 0, proposer(passees, texte).size)
    }

    @Test
    fun `trois propositions au plus`() {
        val passees = retrouver(historique(*Array(6) { lac("Lac Long", latitude = 45.0 + it) }))
        assertEquals(3, proposer(passees, "long").size)
    }

    @Test
    fun `les recherches sont rangees par date`() {
        val fuseau = ZoneId.of("America/Toronto")
        val jour = LocalDate.of(2027, 1, 1)
        fun de(date: LocalDate, heure: Int) = periode(date.atTime(heure, 0).atZone(fuseau).toInstant().toEpochMilli(), jour, fuseau)
        assertEquals(Periode.Aujourdhui, de(jour, 0))
        assertEquals(Periode.Aujourdhui, de(jour.plusDays(3), 12))
        assertEquals(Periode.Hier, de(jour.minusDays(1), 23))
        assertEquals(Periode.Mois(YearMonth.of(2026, 12)), de(jour.minusDays(2), 12))
    }
}
