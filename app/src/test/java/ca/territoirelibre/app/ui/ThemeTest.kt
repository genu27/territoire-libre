package ca.territoirelibre.app.ui

import androidx.compose.ui.graphics.Color
import ca.territoirelibre.app.territoire.GroupeTerritoires
import ca.territoirelibre.app.territoire.Vocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {
    @Test
    fun `l'arbre blanc ressort sur chaque couleur de la carte`() {
        val couleurs = Vocation.entries.map { it.couleur } + GroupeTerritoires.entries.map { it.couleur(fondFonce = false) }
        for (couleur in couleurs) assertTrue(contraste(fondPourBlanc(Color(couleur)), Color.White) >= 3f)
    }

    @Test
    fun `une couleur deja lisible ne change pas`() {
        assertEquals(Color(0xFF1E6B34), fondPourBlanc(Color(0xFF1E6B34)))
    }
}
