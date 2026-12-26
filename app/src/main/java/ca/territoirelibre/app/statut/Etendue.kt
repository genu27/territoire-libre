package ca.territoirelibre.app.statut

import android.database.sqlite.SQLiteException
import ca.territoirelibre.app.territoire.Lieu
import ca.territoirelibre.app.territoire.Statut
import ca.territoirelibre.app.territoire.Territoire
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.Serializable
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.floor
import kotlin.math.sinh
import kotlin.math.tan

/** Territoire ou zone à faire ressortir sur la carte : ses objets portent tous ce [code] et ce [nom] dans les tuiles. */
data class Contour(val couche: String, val cle: String, val code: Int, val nom: String)

/** Zecs, parcs et réserves de cet endroit, sinon la zone d'affectation. Vide si rien n'y a de nom. */
fun contours(lieu: Lieu): List<Contour> {
    val territoires = lieu.territoires.mapNotNull { territoire ->
        val nom = territoire.nom ?: return@mapNotNull null
        territoire.categorie?.let { Contour("trq", "c", it.code, nom) }
    }
    if (territoires.isNotEmpty() || lieu.statut == Statut.PRIVE) return territoires
    return lieu.affectations.filter { !it.projetee && !it.site && it.nom != null }
        .map { Contour("patp", "v", it.vocation.code, it.nom!!) }
}

data class Etendue(val nord: Double, val sud: Double, val est: Double, val ouest: Double) : Serializable {
    operator fun plus(autre: Etendue) = Etendue(
        maxOf(nord, autre.nord), minOf(sud, autre.sud), maxOf(est, autre.est), minOf(ouest, autre.ouest),
    )
}

/** D'abord un zoom réduit, où peu de tuiles suffisent. Les très petits territoires n'existent qu'aux suivants. */
private val ZOOMS = listOf(8, 10, 13)
private const val TUILES_MAXIMALES = 60

/**
 * Cadre de la partie de [contours] où se trouve l'endroit, en la suivant de tuile en tuile.
 * Une autre zone du même nom, ailleurs au Québec, n'est pas comptée.
 */
suspend fun chercherEtendue(
    contours: List<Contour>,
    latitude: Double,
    longitude: Double,
    lire: suspend (z: Int, x: Int, y: Int) -> ByteArray?,
): Etendue? = withContext(Dispatchers.Default) {
    contours.mapNotNull { contour ->
        ZOOMS.firstNotNullOfOrNull { suivre(contour, it, latitude, longitude, lire) }
    }.reduceOrNull(Etendue::plus)
}

/** Un objet touche ce côté de sa tuile : la suite est chez la voisine, qui le touche du côté opposé. */
private enum class Cote(val dx: Int, val dy: Int) {
    OUEST(-1, 0), EST(1, 0), NORD(0, -1), SUD(0, 1);

    val oppose get() = entries.first { it.dx == -dx && it.dy == -dy }

    fun touche(objet: Objet, etendue: Int) = when (this) {
        OUEST -> objet.gauche <= 0
        EST -> objet.droite >= etendue
        NORD -> objet.haut <= 0
        SUD -> objet.bas >= etendue
    }
}

private suspend fun suivre(
    contour: Contour,
    zoom: Int,
    latitude: Double,
    longitude: Double,
    lire: suspend (z: Int, x: Int, y: Int) -> ByteArray?,
): Etendue? {
    val cote = 1 shl zoom
    val x = (longitude + 180) / 360 * cote
    val y = (1 - asinh(tan(latitude * PI / 180)) / PI) / 2 * cote
    val lues = mutableMapOf<Pair<Int, Int>, CoucheTuile?>()
    suspend fun tuile(colonne: Int, rangee: Int): CoucheTuile? {
        val cle = colonne to rangee
        if (cle !in lues && lues.size < TUILES_MAXIMALES) {
            lues[cle] = try {
                lire(zoom, colonne, rangee)?.let { lireTuile(it, setOf(contour.couche))[contour.couche] }
            } catch (_: SQLiteException) {
                null
            } catch (_: IOException) {
                null
            } catch (_: RuntimeException) {
                null
            }
        }
        return lues[cle]
    }
    fun CoucheTuile.semblables() =
        objets.filter { it.entier(contour.cle) == contour.code && it.texte("nom") == contour.nom }

    class Morceau(val colonne: Int, val rangee: Int, val etendue: Int, val objet: Objet)

    val colonne = floor(x).toInt()
    val rangee = floor(y).toInt()
    val depart = tuile(colonne, rangee) ?: return null
    val aSuivre = ArrayDeque<Morceau>()
    val vus = mutableSetOf<Objet>()
    fun ajouter(c: Int, r: Int, couche: CoucheTuile, objets: List<Objet>) {
        for (objet in objets) if (vus.add(objet)) aSuivre += Morceau(c, r, couche.etendue, objet)
    }
    val semblables = depart.semblables()
    val touches = semblables.filter { it.contient((x - colonne) * depart.etendue, (y - rangee) * depart.etendue) }
    // Près d'une limite, le contour simplifié peut passer à côté de l'endroit.
    ajouter(colonne, rangee, depart, touches.ifEmpty { semblables })

    var gauche = Double.MAX_VALUE
    var haut = Double.MAX_VALUE
    var droite = -Double.MAX_VALUE
    var bas = -Double.MAX_VALUE
    while (aSuivre.isNotEmpty()) {
        val m = aSuivre.removeFirst()
        // La marge des tuiles déborde chez la voisine : elle ne compte pas.
        fun borne(valeur: Int) = valeur.coerceIn(0, m.etendue).toDouble() / m.etendue
        gauche = minOf(gauche, m.colonne + borne(m.objet.gauche))
        droite = maxOf(droite, m.colonne + borne(m.objet.droite))
        haut = minOf(haut, m.rangee + borne(m.objet.haut))
        bas = maxOf(bas, m.rangee + borne(m.objet.bas))
        for (c in Cote.entries) {
            if (!c.touche(m.objet, m.etendue)) continue
            val voisine = tuile(m.colonne + c.dx, m.rangee + c.dy) ?: continue
            ajouter(
                m.colonne + c.dx, m.rangee + c.dy, voisine,
                voisine.semblables().filter { c.oppose.touche(it, voisine.etendue) },
            )
        }
    }
    if (gauche > droite) return null
    fun latitude(rang: Double) = atan(sinh(PI * (1 - 2 * rang / cote))) * 180 / PI
    return Etendue(latitude(haut), latitude(bas), droite / cote * 360 - 180, gauche / cote * 360 - 180)
}
