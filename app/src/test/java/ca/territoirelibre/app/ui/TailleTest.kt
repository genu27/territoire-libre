package ca.territoirelibre.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TailleTest {
    @Test
    fun `une decimale au plus, avec une virgule`() {
        assertEquals("83,4", nombre(83.402))
        assertEquals("160", nombre(159.98))
        assertEquals("0", nombre(0.0))
    }

    @Test
    fun `jamais 1000 Mo`() {
        assertFalse(enGo(999_949_999))
        assertTrue(enGo(999_950_000))
    }
}
