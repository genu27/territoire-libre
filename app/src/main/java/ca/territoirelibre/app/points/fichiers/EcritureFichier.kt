package ca.territoirelibre.app.points.fichiers

import ca.territoirelibre.app.points.argb
import java.math.BigDecimal

/** Nom proposé pour un fichier, sans les caractères refusés par les systèmes de fichiers. */
fun nomFichier(sujet: String, extension: String): String {
    val propre = sujet.map { if (it.isISOControl() || it in "\\/:*?\"<>|") ' ' else it }.joinToString("")
        .replace(Regex(" {2,}"), " ").trim()
    return "Territoire Libre - $propre.$extension"
}

internal const val CLE_CREATION = "creeLe"
internal const val CLE_COULEUR = "couleur"

/** Sans exposant, que le format interdit, ni perte de précision. */
internal fun decimal(valeur: Double) = BigDecimal(valeur.toString()).toPlainString()

/** Retire aussi les caractères qu'un fichier XML ne peut pas contenir. */
internal fun echapper(texte: String) = buildString {
    var i = 0
    while (i < texte.length) {
        val code = texte.codePointAt(i)
        i += Character.charCount(code)
        when {
            code == '&'.code -> append("&amp;")
            code == '<'.code -> append("&lt;")
            code == '>'.code -> append("&gt;")
            // Un retour de chariot non codé deviendrait un saut de ligne à la lecture.
            code == '\r'.code -> append("&#13;")
            code == '\t'.code || code == '\n'.code || code in 0x20..0xD7FF || code in 0xE000..0xFFFD ||
                code > 0xFFFF -> appendCodePoint(code)
        }
    }
}

internal fun hexadecimal(argb: Int) = "%06x".format(argb and 0xFFFFFF)
