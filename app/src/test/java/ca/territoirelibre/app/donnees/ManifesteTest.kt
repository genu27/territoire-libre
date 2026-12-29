package ca.territoirelibre.app.donnees

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private const val SHA = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"

private fun paquet(
    couche: Couche,
    region: Int = 4,
    version: String = "1",
    fichier: String = "a.mbtiles.xz",
    taille: Long = 10,
    contenu: Long = 30,
    installe: Long = 20,
    sha256: String = SHA,
    recueil: Recueil? = null,
) = Paquet(ClePaquet(region, couche), version, fichier, taille, contenu, installe, sha256, recueil)

class ManifesteTest {
    private val base = paquet(Couche.BASE)
    private val territoire = paquet(Couche.TERRITOIRE, contenu = 5, installe = 4, taille = 3)
    private val satellite = paquet(Couche.SATELLITE, fichier = "a.pmtiles", taille = 50, contenu = 50, installe = 50)
    private val region = Region(4, "Mauricie", listOf(base, territoire, satellite))

    @Test
    fun `un nom qui sortirait du dossier est refuse`() {
        for (nom in listOf("../a", "a/b", ".cache", "", "a\\b", "a b")) {
            assertThrows(IllegalArgumentException::class.java) { paquet(Couche.BASE, fichier = nom) }
            assertThrows(IllegalArgumentException::class.java) { paquet(Couche.BASE, version = nom) }
            assertThrows(IllegalArgumentException::class.java) { paquet(Couche.BASE, recueil = Recueil(nom, 0)) }
        }
    }

    @Test
    fun `seule une version plus recente est annoncee`() {
        assertTrue(versionPlusRecente("0.1.12", "0.1.11"))
        assertTrue(versionPlusRecente("0.1.10", "0.1.9"))
        assertTrue(versionPlusRecente("1.0.0", "0.9.9"))
        assertFalse(versionPlusRecente("0.1.11", "0.1.11"))
        assertFalse(versionPlusRecente("0.1.9", "0.1.10"))
        for (illisible in listOf(null, "", "v0.1.12", "0.1", "0.1.12-essai", "0.1.99999999999")) {
            assertFalse(versionPlusRecente(illisible, "0.1.11"))
        }
    }

    @Test
    fun `une fiche incoherente est refusee`() {
        assertThrows(IllegalArgumentException::class.java) { paquet(Couche.BASE, taille = 0) }
        assertThrows(IllegalArgumentException::class.java) { paquet(Couche.BASE, region = 18) }
        assertThrows(IllegalArgumentException::class.java) { paquet(Couche.BASE, sha256 = "abc") }
        assertThrows(IllegalArgumentException::class.java) { paquet(Couche.BASE, recueil = Recueil("a.recueil", -1)) }
    }

    @Test
    fun `seuls les paquets absents ou d'une autre version sont telecharges`() {
        assertEquals(listOf(base, territoire, satellite), region.aTelecharger(emptyMap(), satellite = true))
        assertEquals(listOf(base, territoire), region.aTelecharger(emptyMap(), satellite = false))
        val installes = mapOf(base.cle to "1", territoire.cle to "0")
        assertEquals(listOf(territoire), region.aTelecharger(installes, satellite = false))
    }

    @Test
    fun `une mise a jour ne concerne que les paquets installes dans une autre version`() {
        val autre = Region(14, "Lanaudière", listOf(paquet(Couche.BASE, region = 14)))
        val manifeste = Manifeste(listOf(region, autre))
        assertEquals(emptyList<Region>(), manifeste.misesAJour(emptyMap()))
        assertEquals(emptyList<Region>(), manifeste.misesAJour(mapOf(base.cle to "1")))
        // L'imagerie, jamais installée, n'est pas offerte.
        val installes = mapOf(base.cle to "1", territoire.cle to "0", ClePaquet(14, Couche.BASE) to "1")
        assertEquals(listOf(region.copy(paquets = listOf(territoire))), manifeste.misesAJour(installes))
    }

    @Test
    fun `la verification a lieu une fois par semaine`() {
        val jour = 24 * 3_600_000L
        val maintenant = 1_000 * jour
        assertTrue(verificationDue(0, maintenant))
        assertFalse(verificationDue(maintenant - 6 * jour, maintenant))
        assertTrue(verificationDue(maintenant - 7 * jour, maintenant))
        // Horloge reculée depuis la dernière vérification.
        assertTrue(verificationDue(maintenant + jour, maintenant))
    }

    @Test
    fun `l'espace requis comprend un seul paquet temporaire`() {
        assertEquals(0, espaceRequis(emptyList()))
        // Installés : 20 + 4 + 50. Temporaire le plus grand : 30 + 20.
        assertEquals(100_000_000L + 74 + 50, espaceRequis(region.paquets))
        assertEquals(100_000_000L + 50, espaceRequis(listOf(satellite)))
    }

    @Test
    fun `les etiquettes redonnent les memes paquets`() {
        val voulus = setOf(ClePaquet(4, Couche.BASE), ClePaquet(16, Couche.SATELLITE))
        assertEquals(voulus, cles(voulus.map(::etiquette).toSet() + "ca.territoirelibre.app.Autre"))
        // Forme des versions antérieures à 0.1.19.
        assertEquals(setOf(ClePaquet(4, Couche.BASE)), cles(setOf("paquet:4:BASE")))
    }

    @Test
    fun `l'avancement est reparti par region`() {
        val autre = paquet(Couche.BASE, region = 14, taille = 40)
        val paquets = listOf(base, territoire, satellite, autre)
        fun avancement(etape: Etape, cle: ClePaquet, recu: Long) = Avancement(etape, cle, "", recu, 0, 0)

        assertEquals(
            mapOf(4 to AvancementGroupe(null, 0, 63, false), 14 to AvancementGroupe(null, 0, 40, false)),
            avancementPar(ClePaquet::region, paquets, emptyMap(), null),
        )
        val faits = mapOf(base.cle to "1", territoire.cle to "1")
        val enCours = avancementPar(ClePaquet::region, paquets, faits, avancement(Etape.TELECHARGEMENT, satellite.cle, 25))
        assertEquals(AvancementGroupe(Etape.TELECHARGEMENT, 38, 63, false), enCours[4])
        assertEquals(60, enCours.getValue(4).pourcentage)
        // Le territoire est installé, mais encore annoncé : il ne compte qu'une fois.
        val double = avancementPar(ClePaquet::region, paquets, faits, avancement(Etape.INSTALLATION, territoire.cle, 3))
        assertEquals(AvancementGroupe(Etape.INSTALLATION, 13, 63, false), double[4])
        // Une ancienne version installée reste à télécharger.
        assertFalse(avancementPar(ClePaquet::region, listOf(autre), mapOf(autre.cle to "0"), null).getValue(14).terminee)
        val fini = avancementPar(ClePaquet::region, listOf(autre), mapOf(autre.cle to "1"), avancement(Etape.INSTALLATION, autre.cle, 40))
        assertEquals(AvancementGroupe(null, 40, 40, true), fini[14])
    }
}
