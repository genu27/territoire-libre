package ca.territoirelibre.app.donnees

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** Les fichiers MBTiles numérotent les rangées du sud au nord, MapLibre du nord au sud. */
internal fun rangeeTms(z: Int, y: Int): Int = (1 shl z) - 1 - y

/** Bit qui représente une région administrative (1 à 17) dans la colonne `regions`. */
internal fun bitRegion(region: Int): Int {
    require(region in 1..17) { "Région inconnue : $region" }
    return 1 shl region
}

private fun ByteArray.estCompresse() = size > 2 && this[0] == 0x1f.toByte() && this[1] == 0x8b.toByte()

internal fun compresser(donnees: ByteArray): ByteArray {
    if (donnees.estCompresse()) return donnees
    val sortie = ByteArrayOutputStream(donnees.size)
    GZIPOutputStream(sortie).use { it.write(donnees) }
    return sortie.toByteArray()
}

internal fun decompresser(donnees: ByteArray): ByteArray =
    if (donnees.estCompresse()) GZIPInputStream(ByteArrayInputStream(donnees)).use { it.readBytes() } else donnees
