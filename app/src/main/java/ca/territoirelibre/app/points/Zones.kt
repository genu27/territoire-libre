package ca.territoirelibre.app.points

import androidx.room.TypeConverter
import ca.territoirelibre.app.position.RAYON_TERRE
import ca.territoirelibre.app.position.distance
import ca.territoirelibre.app.statut.Etendue
import java.io.Serializable
import kotlin.math.abs
import kotlin.math.sin

/** Au-delà, la zone est refusée à l'importation : une ligne de la base doit rester lisible d'un seul coup. */
const val MAXIMUM_SOMMETS = 10_000

data class Sommet(val latitude: Double, val longitude: Double) : Serializable

/**
 * Surface d'une zone : un ou plusieurs polygones, faits chacun d'un contour puis de ses trous. Un contour ne répète
 * pas son premier sommet à la fin. L'application ne dessine qu'un polygone sans trou, mais garde tout ce qu'un
 * fichier contient.
 */
data class Forme(val polygones: List<List<List<Sommet>>>) {
    val sommets get() = polygones.sumOf { polygone -> polygone.sumOf { it.size } }
}

fun formeSimple(contour: List<Sommet>) = Forme(listOf(listOf(contour)))

/** Écriture d'une [Forme] dans la base et la copie de secours : ne jamais la changer sans migration. */
class ConversionForme {
    /** Sommets « latitude,longitude » séparés par des espaces, contours par « ; » et polygones par « | ». */
    @TypeConverter
    fun ecrire(forme: Forme): String = forme.polygones.joinToString("|") { polygone ->
        polygone.joinToString(";") { contour -> contour.joinToString(" ") { "${it.latitude},${it.longitude}" } }
    }

    @TypeConverter
    fun lire(texte: String): Forme = Forme(
        texte.split('|').map { polygone ->
            polygone.split(';').map { contour ->
                contour.split(' ').map {
                    val virgule = it.indexOf(',')
                    Sommet(it.substring(0, virgule).toDouble(), it.substring(virgule + 1).toDouble())
                }
            }
        },
    )
}

/**
 * Contour sans sommets répétés de suite, ni retour au premier sommet à la fin.
 * Nul s'il ne reste pas assez de sommets pour entourer une surface.
 */
internal fun contourPropre(sommets: List<Sommet>): List<Sommet>? {
    val propres = sommets.filterIndexed { i, sommet -> i == 0 || sommet != sommets[i - 1] }.toMutableList()
    while (propres.size > 1 && propres.first() == propres.last()) propres.removeAt(propres.lastIndex)
    return propres.takeIf { it.toSet().size >= 3 }
}

/** Superficie en mètres carrés, trous exclus. */
fun superficie(forme: Forme): Double = forme.polygones.sumOf { polygone ->
    (aire(polygone.first()) - polygone.drop(1).sumOf(::aire)).coerceAtLeast(0.0)
}

private fun aire(contour: List<Sommet>): Double {
    var somme = 0.0
    for (i in contour.indices) {
        val a = contour[i]
        val b = contour[(i + 1) % contour.size]
        somme += Math.toRadians(b.longitude - a.longitude) *
            (2 + sin(Math.toRadians(a.latitude)) + sin(Math.toRadians(b.latitude)))
    }
    return abs(somme) * RAYON_TERRE * RAYON_TERRE / 2
}

/** Longueur en mètres du tour de chaque polygone, sans ses trous. */
fun perimetre(forme: Forme): Double = forme.polygones.sumOf { polygone ->
    val contour = polygone.first()
    contour.indices.sumOf { i ->
        val a = contour[i]
        val b = contour[(i + 1) % contour.size]
        distance(a.latitude, a.longitude, b.latitude, b.longitude)
    }
}

/** Vrai si l'endroit est dans la zone, et non dans l'un de ses trous. */
fun contient(forme: Forme, latitude: Double, longitude: Double): Boolean = forme.polygones.any { polygone ->
    // Un endroit dans un trou traverse aussi le tour du trou : le compte redevient pair.
    polygone.sumOf { traversees(it, latitude, longitude) } % 2 == 1
}

private fun traversees(contour: List<Sommet>, latitude: Double, longitude: Double): Int = contour.indices.count { i ->
    val a = contour[i]
    val b = contour[(i + 1) % contour.size]
    (a.latitude > latitude) != (b.latitude > latitude) &&
        longitude < a.longitude + (latitude - a.latitude) / (b.latitude - a.latitude) * (b.longitude - a.longitude)
}

fun etendue(forme: Forme): Etendue {
    val sommets = forme.polygones.flatten().flatten()
    return Etendue(
        nord = sommets.maxOf { it.latitude },
        sud = sommets.minOf { it.latitude },
        est = sommets.maxOf { it.longitude },
        ouest = sommets.minOf { it.longitude },
    )
}

/** Vrai si le contour, une fois fermé, se croise ou se touche lui-même. */
fun seCroise(contour: List<Sommet>): Boolean {
    val n = contour.size
    for (i in 0 until n) {
        val a = contour[i]
        val b = contour[(i + 1) % n]
        // Deux côtés voisins partagent un sommet : ils ne se gênent que s'ils reviennent l'un sur l'autre.
        val c = contour[(i + 2) % n]
        if (n >= 3 && cote(a, b, c) == 0.0 && (surSegment(a, b, c) || surSegment(b, c, a))) return true
        for (j in i + 2 until n) {
            if (i == 0 && j == n - 1) continue
            if (seTouchent(a, b, contour[j], contour[(j + 1) % n])) return true
        }
    }
    return false
}

/** Positif, négatif ou nul selon que [p] est d'un côté de la droite [a]-[b], de l'autre ou dessus. */
private fun cote(a: Sommet, b: Sommet, p: Sommet) =
    (b.longitude - a.longitude) * (p.latitude - a.latitude) - (b.latitude - a.latitude) * (p.longitude - a.longitude)

/** Pour un [p] déjà sur la droite [a]-[b]. */
private fun surSegment(a: Sommet, b: Sommet, p: Sommet) =
    p.latitude in minOf(a.latitude, b.latitude)..maxOf(a.latitude, b.latitude) &&
        p.longitude in minOf(a.longitude, b.longitude)..maxOf(a.longitude, b.longitude)

private fun seTouchent(a: Sommet, b: Sommet, c: Sommet, d: Sommet): Boolean {
    val c1 = cote(a, b, c)
    val d1 = cote(a, b, d)
    val a1 = cote(c, d, a)
    val b1 = cote(c, d, b)
    if (c1 * d1 < 0 && a1 * b1 < 0) return true
    return c1 == 0.0 && surSegment(a, b, c) || d1 == 0.0 && surSegment(a, b, d) ||
        a1 == 0.0 && surSegment(c, d, a) || b1 == 0.0 && surSegment(c, d, b)
}

/** Sa propre couleur si elle en a une, sinon celle de son groupe. */
fun Zone.argb(groupe: Groupe?) = couleur?.let { CouleurPoint.deCode(it).argb } ?: groupe.argb

/** Zone à dessiner sur la carte. [choisie] : sa fiche est ouverte. */
data class ZoneTracee(val id: Long, val nom: String, val forme: Forme, val argb: Int, val choisie: Boolean)

/** Toutes les zones, sauf celles des groupes masqués. Celle dont la fiche est ouverte est toujours montrée. */
fun zonesTracees(groupes: List<Groupe>, zones: List<Zone>, choisie: Long?): List<ZoneTracee> {
    val parId = groupes.associateBy { it.id }
    return zones.mapNotNull { zone ->
        val groupe = parId[zone.groupeId]
        if (groupe?.visible == false && zone.id != choisie) return@mapNotNull null
        ZoneTracee(zone.id, nomSurCarte(zone.nom), zone.forme, zone.argb(groupe), zone.id == choisie)
    }
}
