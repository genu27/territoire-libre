package ca.territoirelibre.app.statut

/** Objet d'une tuile. Chaque partie est une suite `x0, y0, x1, y1…`; un anneau n'y est pas refermé. */
class Objet(val attributs: Map<String, Any>, val parties: List<IntArray>) {
    fun entier(cle: String): Int? = (attributs[cle] as? Long)?.toInt()

    fun texte(cle: String): String? = attributs[cle] as? String

    private val cadre = IntArray(4).also {
        it[0] = Int.MAX_VALUE
        it[1] = Int.MAX_VALUE
        it[2] = Int.MIN_VALUE
        it[3] = Int.MIN_VALUE
        for (partie in parties) for (i in partie.indices step 2) {
            it[0] = minOf(it[0], partie[i])
            it[1] = minOf(it[1], partie[i + 1])
            it[2] = maxOf(it[2], partie[i])
            it[3] = maxOf(it[3], partie[i + 1])
        }
    }

    val gauche get() = cadre[0]
    val haut get() = cadre[1]
    val droite get() = cadre[2]
    val bas get() = cadre[3]

    /** Vrai si le point est dans le polygone, trous exclus (règle pair-impair). */
    fun contient(x: Double, y: Double): Boolean {
        if (x < cadre[0] || y < cadre[1] || x > cadre[2] || y > cadre[3]) return false
        var dedans = false
        for (anneau in parties) {
            var precedent = anneau.size - 2
            for (i in anneau.indices step 2) {
                val x1 = anneau[precedent].toDouble()
                val y1 = anneau[precedent + 1].toDouble()
                val x2 = anneau[i].toDouble()
                val y2 = anneau[i + 1].toDouble()
                if ((y1 > y) != (y2 > y) && x < (x2 - x1) * (y - y1) / (y2 - y1) + x1) dedans = !dedans
                precedent = i
            }
        }
        return dedans
    }
}

class CoucheTuile(val etendue: Int, val objets: List<Objet>)

/**
 * Lit les couches [voulues] d'une tuile vectorielle (Mapbox Vector Tile 2) décompressée.
 * Lève une [RuntimeException] si la tuile est endommagée.
 */
fun lireTuile(donnees: ByteArray, voulues: Set<String>): Map<String, CoucheTuile> = buildMap {
    Lecteur(donnees).champs { champ ->
        if (champ == 3) lireCouche(message(), voulues)?.let { (nom, couche) -> put(nom, couche) } else passer()
    }
}

private fun lireCouche(lecteur: Lecteur, voulues: Set<String>): Pair<String, CoucheTuile>? {
    var nom = ""
    var etendue = 4096
    val cles = mutableListOf<String>()
    val valeurs = mutableListOf<Any?>()
    val bruts = mutableListOf<Lecteur>()
    lecteur.champs { champ ->
        when (champ) {
            1 -> nom = texte()
            2 -> bruts += message()
            3 -> cles += texte()
            4 -> valeurs += lireValeur(message())
            5 -> etendue = varint().toInt()
            else -> passer()
        }
    }
    if (nom !in voulues) return null
    require(etendue > 0) { "Étendue invalide" }
    return nom to CoucheTuile(etendue, bruts.map { lireObjet(it, cles, valeurs) })
}

private fun lireObjet(lecteur: Lecteur, cles: List<String>, valeurs: List<Any?>): Objet {
    val attributs = mutableMapOf<String, Any>()
    var parties = emptyList<IntArray>()
    lecteur.champs { champ ->
        when (champ) {
            2 -> message().run {
                while (!fini) {
                    val cle = cles[varint().toInt()]
                    valeurs[varint().toInt()]?.let { attributs[cle] = it }
                }
            }
            4 -> parties = lireGeometrie(message())
            else -> passer()
        }
    }
    return Objet(attributs, parties)
}

private fun lireGeometrie(lecteur: Lecteur): List<IntArray> {
    val parties = mutableListOf<IntArray>()
    var points = IntArray(64)
    var taille = 0
    var x = 0
    var y = 0
    fun terminer() {
        if (taille > 0) parties += points.copyOf(taille)
        taille = 0
    }
    while (!lecteur.fini) {
        val commande = lecteur.varint().toInt()
        val genre = commande and 7
        if (genre == FERMER) continue
        require(genre == DEPLACER || genre == TRACER) { "Géométrie invalide" }
        repeat(commande ushr 3) {
            x += lecteur.varint().signe().toInt()
            y += lecteur.varint().signe().toInt()
            if (genre == DEPLACER) terminer()
            if (taille == points.size) points = points.copyOf(taille * 2)
            points[taille++] = x
            points[taille++] = y
        }
    }
    terminer()
    return parties
}

private const val DEPLACER = 1
private const val TRACER = 2
private const val FERMER = 7

/** Texte ou entier. Les autres types n'existent pas dans les paquets : ils sont ignorés. */
private fun lireValeur(lecteur: Lecteur): Any? {
    var valeur: Any? = null
    lecteur.champs { champ ->
        when (champ) {
            1 -> valeur = texte()
            4, 5 -> valeur = varint()
            6 -> valeur = varint().signe()
            else -> passer()
        }
    }
    return valeur
}

private fun Long.signe() = (this ushr 1) xor -(this and 1)

/** Lecture d'un message protobuf, sans copie. */
private class Lecteur(private val donnees: ByteArray, private var i: Int = 0, private val fin: Int = donnees.size) {
    private var genre = 0

    val fini get() = i >= fin

    /** Appelle [lire] avec le numéro de chaque champ. Elle doit en consommer la valeur. */
    inline fun champs(lire: Lecteur.(Int) -> Unit) {
        while (!fini) {
            val cle = varint().toInt()
            genre = cle and 7
            lire(cle ushr 3)
        }
    }

    fun varint(): Long {
        var valeur = 0L
        var decalage = 0
        while (true) {
            require(i < fin && decalage < 64) { "Tuile tronquée" }
            val octet = donnees[i++].toInt()
            valeur = valeur or ((octet and 0x7F).toLong() shl decalage)
            if (octet >= 0) return valeur
            decalage += 7
        }
    }

    fun message(): Lecteur {
        val debut = avancer(varint())
        return Lecteur(donnees, debut, i)
    }

    fun texte(): String {
        val debut = avancer(varint())
        return String(donnees, debut, i - debut, Charsets.UTF_8)
    }

    fun passer() {
        when (genre) {
            0 -> varint()
            1 -> avancer(8)
            2 -> avancer(varint())
            5 -> avancer(4)
            else -> throw IllegalArgumentException("Tuile invalide")
        }
    }

    /** Position avant l'avance. */
    private fun avancer(longueur: Long): Int {
        require(longueur in 0..(fin - i).toLong()) { "Tuile tronquée" }
        return i.also { i += longueur.toInt() }
    }
}
