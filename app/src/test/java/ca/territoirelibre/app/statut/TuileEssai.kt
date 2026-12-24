package ca.territoirelibre.app.statut

import java.io.ByteArrayOutputStream

/** Écrit de petites tuiles vectorielles pour les tests. */
class ObjetEssai(val attributs: Map<String, Any>, val parties: List<List<Pair<Int, Int>>>, val genre: Int = 3)

fun rectangle(x1: Int, y1: Int, x2: Int, y2: Int) = listOf(x1 to y1, x2 to y1, x2 to y2, x1 to y2)

fun ecrireTuile(couches: Map<String, List<ObjetEssai>>, etendue: Int = 4096): ByteArray {
    val tuile = Message()
    for ((nom, objets) in couches) {
        val couche = Message().texte(1, nom)
        val cles = mutableListOf<String>()
        val valeurs = mutableListOf<Any>()
        for (objet in objets) {
            val etiquettes = Message()
            for ((cle, valeur) in objet.attributs) {
                if (cle !in cles) cles += cle
                if (valeur !in valeurs) valeurs += valeur
                etiquettes.varint(cles.indexOf(cle)).varint(valeurs.indexOf(valeur))
            }
            val geometrie = Message()
            var x = 0
            var y = 0
            fun tracer(commande: Int, points: List<Pair<Int, Int>>) {
                if (points.isEmpty()) return
                geometrie.varint(points.size shl 3 or commande)
                for ((px, py) in points) {
                    geometrie.varint(zigzag(px - x)).varint(zigzag(py - y))
                    x = px
                    y = py
                }
            }
            for (partie in objet.parties) {
                tracer(1, partie.take(1))
                tracer(2, partie.drop(1))
                if (objet.genre == 3) geometrie.varint(1 shl 3 or 7)
            }
            couche.bloc(2, Message().bloc(2, etiquettes).entier(3, objet.genre).bloc(4, geometrie))
        }
        for (cle in cles) couche.texte(3, cle)
        for (valeur in valeurs) {
            couche.bloc(4, if (valeur is Int) Message().entier(5, valeur) else Message().texte(1, "$valeur"))
        }
        tuile.bloc(3, couche.entier(5, etendue).entier(15, 2))
    }
    return tuile.octets()
}

private fun zigzag(n: Int) = (n shl 1) xor (n shr 31)

private class Message {
    private val sortie = ByteArrayOutputStream()

    fun octets(): ByteArray = sortie.toByteArray()

    fun varint(n: Int) = apply {
        var reste = n
        while (reste ushr 7 != 0) {
            sortie.write(reste and 0x7F or 0x80)
            reste = reste ushr 7
        }
        sortie.write(reste)
    }

    fun entier(champ: Int, n: Int) = varint(champ shl 3).varint(n)

    fun bloc(champ: Int, contenu: Message) = octets(champ, contenu.octets())

    fun texte(champ: Int, texte: String) = octets(champ, texte.toByteArray())

    private fun octets(champ: Int, contenu: ByteArray) = varint(champ shl 3 or 2).varint(contenu.size).apply {
        sortie.write(contenu, 0, contenu.size)
    }
}
