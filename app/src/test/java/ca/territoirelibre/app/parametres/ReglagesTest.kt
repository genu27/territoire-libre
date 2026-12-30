package ca.territoirelibre.app.parametres

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import ca.territoirelibre.app.territoire.GroupeStatuts
import ca.territoirelibre.app.territoire.GroupeTerritoires
import ca.territoirelibre.app.territoire.TypeMunicipal
import ca.territoirelibre.app.territoire.Vocation
import ca.territoirelibre.app.ui.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ReglagesTest {
    private val affichage = Affichage(
        satellite = true,
        statut = false,
        affectation = true,
        territoires = false,
        municipal = true,
        sentiers = true,
        statutsMasques = setOf(GroupeStatuts.entries.last()),
        vocationsMasquees = setOf(Vocation.entries.last()),
        territoiresMasques = setOf(GroupeTerritoires.entries.last()),
        municipalMasques = setOf(TypeMunicipal.PARC),
        facultativesInversees = setOf("chemins"),
        classesInversees = setOf("chemins/1"),
        opacite = 80,
    )
    private val reglages = Reglages(
        theme = Theme.SOMBRE,
        coordonnees = FormatCoordonnees.SECONDES,
        ecranAllume = true,
        performance = ModePerformance.ECONOMIE,
        wifiSeulement = true,
        verifierMisesAJour = false,
        favoris = listOf(":chemins", "municipal", ":courbes"),
        sectionsOuvertes = setOf("territoire", ":Relief"),
        derniereVerification = 5,
        versionVue = 34,
    )

    /** Un champ ajouté sans exemple ici ferait passer le test sans rien vérifier. */
    private fun toutDiffere(exemple: Any, defaut: Any, sauf: Set<String> = emptySet()) {
        for (champ in exemple.javaClass.declaredFields.filter { !it.isSynthetic && '$' !in it.name && it.name !in sauf }) {
            champ.isAccessible = true
            assertNotEquals("Donner une autre valeur à ${champ.name}", champ.get(defaut), champ.get(exemple))
        }
    }

    @Test
    fun `chaque choix d'affichage est relu tel qu'il a été écrit`() {
        toutDiffere(affichage, Affichage())
        assertEquals(affichage, mutablePreferencesOf().apply { retenir(affichage) }.affichage())
    }

    @Test
    fun `chaque réglage est relu tel qu'il a été écrit`() {
        toutDiffere(reglages, Reglages(), sauf = setOf("conditions"))
        assertEquals(reglages, mutablePreferencesOf().apply { retenir(reglages) }.reglages())
    }

    @Test
    fun `rien d'enregistré donne les valeurs prévues`() {
        assertEquals(Affichage(), mutablePreferencesOf().affichage())
        assertEquals(Reglages(), mutablePreferencesOf().reglages())
    }

    @Test
    fun `seule une installation neuve passe les nouveautes`() {
        val neuve = mutablePreferencesOf().apply { reconnaitreInstallationNeuve(34) }
        assertEquals(34, neuve.reglages().versionVue)
        // Mise à jour suivante : la version déjà retenue ne change pas.
        assertEquals(34, neuve.apply { reconnaitreInstallationNeuve(35) }.reglages().versionVue)
        // Version d'avant ce réglage, dont l'utilisateur a répondu aux conditions.
        val ancienne = mutablePreferencesOf(stringPreferencesKey("conditions") to "ACCEPTEES")
        assertEquals(0, ancienne.apply { reconnaitreInstallationNeuve(34) }.reglages().versionVue)
    }

    @Test
    fun `tout montrer n'est pas confondu avec l'absence de choix`() {
        val tout = Affichage(municipalMasques = emptySet())
        assertEquals(tout, mutablePreferencesOf().apply { retenir(tout) }.affichage())
    }
}
