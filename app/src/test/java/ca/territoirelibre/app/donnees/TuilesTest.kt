package ca.territoirelibre.app.donnees

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class TuilesTest {
    @Test
    fun `la rangee TMS est inversee`() {
        assertEquals(0, rangeeTms(0, 0))
        assertEquals(4095, rangeeTms(12, 0))
        // Mauricie : tuile vérifiée dans un fichier produit par tile-join.
        assertEquals(2648, rangeeTms(12, 1447))
        assertEquals(1447, rangeeTms(12, rangeeTms(12, 1447)))
    }

    @Test
    fun `chaque region a son propre bit`() {
        val bits = (1..17).map(::bitRegion)
        assertEquals(17, bits.toSet().size)
        assertEquals(17, Integer.bitCount(bits.reduce(Int::or)))
        assertThrows(IllegalArgumentException::class.java) { bitRegion(0) }
        assertThrows(IllegalArgumentException::class.java) { bitRegion(18) }
    }

    @Test
    fun `une tuile retrouve son contenu apres compression`() {
        val tuile = ByteArray(5000) { (it % 7).toByte() }
        val compressee = compresser(tuile)
        assert(compressee.size < tuile.size)
        assertArrayEquals(tuile, decompresser(compressee))
    }

    @Test
    fun `une tuile n'est jamais compressee deux fois`() {
        val compressee = compresser(byteArrayOf(1, 2, 3))
        assertSame(compressee, compresser(compressee))
        assertArrayEquals(byteArrayOf(1, 2, 3), decompresser(byteArrayOf(1, 2, 3)))
        assertEquals(0, decompresser(ByteArray(0)).size)
    }
}
