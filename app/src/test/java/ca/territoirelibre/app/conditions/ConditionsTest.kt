package ca.territoirelibre.app.conditions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConditionsTest {
    @Test
    fun `sans reponse valide, les conditions sont demandees`() {
        assertNull(reponseEnregistree(null, null))
        assertNull(reponseEnregistree("ACCEPTEES", null))
        assertNull(reponseEnregistree("ACCEPTEES", VERSION_CONDITIONS - 1))
        assertNull(reponseEnregistree("AUTRE", VERSION_CONDITIONS))
    }

    @Test
    fun `la reponse a la version actuelle est retenue`() {
        for (reponse in ReponseConditions.entries) {
            assertEquals(reponse, reponseEnregistree(reponse.name, VERSION_CONDITIONS))
        }
    }
}
