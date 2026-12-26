package ca.territoirelibre.app.statut

import android.database.sqlite.SQLiteException
import ca.territoirelibre.app.position.distance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sinh
import kotlin.math.tan

data class LacNomme(val nom: String, val latitude: Double, val longitude: Double)

/** Détaillé d'abord. Un très grand lac est repris de plus loin. */
private val ZOOMS = listOf(13, 10)
private const val TUILES_MAXIMALES = 40

/** Plus près d'une rivière nommée, en mètres, l'endroit est peut-être sur elle, et non sur le lac qu'elle rejoint. */
private const val RIVIERE_PROCHE = 1_500.0

/** Part en eau de la ligne droite jusqu'au point officiel du lac, exigée près d'une rivière. */
private const val PART_EAU = 0.6
private const val POINTS_LIGNE = 40
private const val CIRCONFERENCE = 40_075_016.686

/**
 * Nom du lac où se trouve l'endroit, d'après la carte de base installée. Le plan d'eau est suivi de tuile en tuile,
 * puis on y cherche les points officiels de [lacs], sinon une étiquette d'OpenStreetMap. Nul hors de l'eau, sans nom
 * connu, sur le fleuve ou une rivière, ou si l'eau continue trop loin.
 */
suspend fun nomLac(
    latitude: Double,
    longitude: Double,
    lacs: (Etendue) -> List<LacNomme>,
    lire: suspend (z: Int, x: Int, y: Int) -> ByteArray?,
): String? = chercherLac(latitude, longitude, lacs, lire).nom

/** [eau] : plan d'eau de l'endroit au zoom détaillé, ou nul hors de l'eau. */
private class LacTrouve(val nom: String?, val eau: PlanEau?)

private suspend fun chercherLac(
    latitude: Double,
    longitude: Double,
    lacs: (Etendue) -> List<LacNomme>,
    lire: suspend (z: Int, x: Int, y: Int) -> ByteArray?,
): LacTrouve = withContext(Dispatchers.Default) {
    var riviere = false
    var detail: PlanEau? = null
    for (zoom in ZOOMS) {
        val eau = PlanEau(zoom, lire)
        if (!eau.suivre(latitude, longitude)) return@withContext LacTrouve(null, detail)
        if (detail == null) detail = eau
        // Seul le zoom détaillé, lu en premier, situe bien les rivières.
        if (zoom == ZOOMS.first()) riviere = eau.rivierePres(latitude, longitude)
        if (!eau.complet) continue
        fun plusProche(noms: List<LacNomme>) = noms
            .filter { !riviere || eau.partEnEau(latitude, longitude, it) >= PART_EAU }
            .minByOrNull { distance(latitude, longitude, it.latitude, it.longitude) }?.nom
        val nom = plusProche(lacs(eau.etendue()).filter(eau::contient)) ?: plusProche(eau.etiquettes)
        return@withContext LacTrouve(nom, detail)
    }
    LacTrouve(null, detail)
}

/** Au-delà, le lac est cherché de nouveau : la position a pu passer d'une rivière à un lac. */
private const val DISTANCE_MEME_LAC = 300.0

/**
 * [nomLac] pour une position reçue toutes les deux secondes : la réponse sert tant que la position reste sur la même
 * eau, à moins de [DISTANCE_MEME_LAC] mètres. Créer une nouvelle instance quand les régions installées changent.
 */
class SuiviLac(
    private val lacs: suspend () -> (Etendue) -> List<LacNomme>,
    private val lire: suspend (z: Int, x: Int, y: Int) -> ByteArray?,
) {
    private class Reponse(val latitude: Double, val longitude: Double, val lac: LacTrouve)

    private var derniere: Reponse? = null

    suspend fun nom(latitude: Double, longitude: Double): String? {
        derniere?.let {
            if (it.lac.eau?.contient(latitude, longitude) == true &&
                distance(it.latitude, it.longitude, latitude, longitude) < DISTANCE_MEME_LAC
            ) {
                return it.lac.nom
            }
        }
        return chercherLac(latitude, longitude, lacs(), lire).also { derniere = Reponse(latitude, longitude, it) }.nom
    }
}

/** Eau reliée à un endroit : polygones de tuiles voisines qui se continuent au même endroit de leur bord commun. */
private class PlanEau(private val zoom: Int, private val lire: suspend (z: Int, x: Int, y: Int) -> ByteArray?) {
    private val cote = 1 shl zoom

    private class Tuile(val etendue: Int, val eaux: List<Objet>, val noms: List<Objet>, val rivieres: List<Objet>)
    private class Morceau(val colonne: Int, val rangee: Int, val tuile: Tuile, val objet: Objet)

    private val tuiles = mutableMapOf<Pair<Int, Int>, Tuile?>()
    private val morceaux = mutableListOf<Morceau>()

    /** Faux si la limite de tuiles a été atteinte avant d'avoir fait le tour. */
    var complet = true
        private set
    val etiquettes = mutableListOf<LacNomme>()

    private fun x(longitude: Double) = (longitude + 180) / 360 * cote
    private fun y(latitude: Double) = (1 - asinh(tan(latitude * PI / 180)) / PI) / 2 * cote
    private fun longitude(x: Double) = x / cote * 360 - 180
    private fun latitude(y: Double) = atan(sinh(PI * (1 - 2 * y / cote))) * 180 / PI

    /** Faux si l'endroit n'est pas dans l'eau. */
    suspend fun suivre(latitude: Double, longitude: Double): Boolean {
        val x = x(longitude)
        val y = y(latitude)
        val colonne = floor(x).toInt()
        val rangee = floor(y).toInt()
        val depart = tuile(colonne, rangee) ?: return false
        val touche = depart.eaux.find { it.contient((x - colonne) * depart.etendue, (y - rangee) * depart.etendue) }
            ?: return false
        val vus = mutableSetOf(touche)
        morceaux += Morceau(colonne, rangee, depart, touche)
        var i = 0
        while (i < morceaux.size) {
            val m = morceaux[i++]
            retenirEtiquettes(m)
            for ((dx, dy) in VOISINES) {
                val bord = passages(m.objet, m.tuile.etendue, dx, dy)
                if (bord.isEmpty()) continue
                val voisine = tuile(m.colonne + dx, m.rangee + dy) ?: continue
                for (eau in voisine.eaux) {
                    if (eau !in vus && seTouchent(bord, passages(eau, voisine.etendue, -dx, -dy))) {
                        vus += eau
                        morceaux += Morceau(m.colonne + dx, m.rangee + dy, voisine, eau)
                    }
                }
            }
            if (!complet) return true
        }
        return true
    }

    fun etendue() = Etendue(
        nord = latitude(morceaux.minOf { it.rangee }.toDouble()),
        sud = latitude(morceaux.maxOf { it.rangee } + 1.0),
        est = longitude(morceaux.maxOf { it.colonne } + 1.0),
        ouest = longitude(morceaux.minOf { it.colonne }.toDouble()),
    )

    fun contient(lac: LacNomme) = contient(lac.latitude, lac.longitude)

    fun partEnEau(latitude: Double, longitude: Double, lac: LacNomme) = (1..POINTS_LIGNE).count {
        val part = it.toDouble() / POINTS_LIGNE
        contient(latitude + (lac.latitude - latitude) * part, longitude + (lac.longitude - longitude) * part)
    }.toDouble() / POINTS_LIGNE

    fun rivierePres(latitude: Double, longitude: Double): Boolean {
        val x = x(longitude)
        val y = y(latitude)
        val rayon = RIVIERE_PROCHE * cote / (CIRCONFERENCE * cos(latitude * PI / 180))
        return tuiles.any { (cle, tuile) ->
            tuile?.rivieres.orEmpty().any { riviere ->
                val u = (x - cle.first) * tuile!!.etendue
                val v = (y - cle.second) * tuile.etendue
                riviere.parties.any { ecart(it, u, v) <= rayon * tuile.etendue }
            }
        }
    }

    fun contient(latitude: Double, longitude: Double): Boolean {
        val x = x(longitude)
        val y = y(latitude)
        return morceaux.any {
            it.colonne == floor(x).toInt() && it.rangee == floor(y).toInt() &&
                it.objet.contient((x - it.colonne) * it.tuile.etendue, (y - it.rangee) * it.tuile.etendue)
        }
    }

    private fun retenirEtiquettes(m: Morceau) {
        for (nom in m.tuile.noms) {
            val (px, py) = nom.parties.first().map { it.toDouble() }
            if (!m.objet.contient(px, py)) continue
            etiquettes += LacNomme(
                nom.texte("name")!!, latitude(m.rangee + py / m.tuile.etendue), longitude(m.colonne + px / m.tuile.etendue),
            )
        }
    }

    private suspend fun tuile(colonne: Int, rangee: Int): Tuile? {
        val cle = colonne to rangee
        if (cle !in tuiles) {
            if (tuiles.size == TUILES_MAXIMALES) {
                complet = false
                return null
            }
            tuiles[cle] = try {
                lire(zoom, colonne, rangee)?.let { lireTuile(it, setOf("water"))["water"] }?.let(::trier)
            } catch (_: SQLiteException) {
                null
            } catch (_: IOException) {
                null
            } catch (_: RuntimeException) {
                null
            }
        }
        return tuiles[cle]
    }

    /** La carte de base réunit tous les lacs d'une tuile en un seul objet : les séparer, chacun avec ses îles. */
    private fun trier(couche: CoucheTuile): Tuile {
        val eaux = mutableListOf<Objet>()
        val noms = mutableListOf<Objet>()
        val rivieres = mutableListOf<Objet>()
        for (objet in couche.objets) {
            val premiere = objet.parties.firstOrNull() ?: continue
            if (premiere.size == 2) {
                if (objet.texte("name") != null) noms += objet
            } else if (objet.texte("kind") in LIGNES) {
                if (objet.texte("kind") == "river" && objet.texte("name") != null) rivieres += objet
            } else {
                var lac = mutableListOf<IntArray>()
                for (anneau in objet.parties) {
                    if (aire(anneau) > 0 && lac.isNotEmpty()) {
                        eaux += Objet(emptyMap(), lac)
                        lac = mutableListOf()
                    }
                    lac += anneau
                }
                eaux += Objet(emptyMap(), lac)
            }
        }
        return Tuile(couche.etendue, eaux, noms, rivieres)
    }

    private companion object {
        val VOISINES = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)

        /** Cours d'eau dessinés comme des lignes. */
        val LIGNES = setOf("stream", "river", "canal", "ditch", "drain")
    }
}

/** Double de l'aire signée : négative pour une île. */
private fun aire(anneau: IntArray): Long {
    var somme = 0L
    var j = anneau.size - 2
    for (i in anneau.indices step 2) {
        somme += anneau[j].toLong() * anneau[i + 1] - anneau[i].toLong() * anneau[j + 1]
        j = i
    }
    return somme
}

/** Distance de l'endroit à la [ligne], dans l'unité de la tuile. */
private fun ecart(ligne: IntArray, u: Double, v: Double): Double = (2 until ligne.size step 2).minOfOrNull { i ->
    val x = ligne[i - 2].toDouble()
    val y = ligne[i - 1].toDouble()
    val dx = ligne[i] - x
    val dy = ligne[i + 1] - y
    val longueur = dx * dx + dy * dy
    val t = if (longueur == 0.0) 0.0 else (((u - x) * dx + (v - y) * dy) / longueur).coerceIn(0.0, 1.0)
    hypot(x + t * dx - u, y + t * dy - v)
} ?: Double.MAX_VALUE

/** Où [objet] traverse le bord de la tuile situé dans cette direction : suite de débuts et de fins, en ordre. */
private fun passages(objet: Objet, etendue: Int, dx: Int, dy: Int): List<Double> {
    // Juste en dedans, pour qu'un polygone coupé exactement au bord compte aussi.
    val ligne = if (dx + dy > 0) etendue - 0.5 else 0.5
    val axe = if (dx != 0) 0 else 1
    val traversees = mutableListOf<Double>()
    for (anneau in objet.parties) {
        var j = anneau.size - 2
        for (i in anneau.indices step 2) {
            val a = anneau[j + axe]
            val b = anneau[i + axe]
            if ((a > ligne) != (b > ligne)) {
                val c = anneau[j + 1 - axe].toDouble()
                val d = anneau[i + 1 - axe].toDouble()
                traversees += (c + (d - c) * (ligne - a) / (b - a)) / etendue
            }
            j = i
        }
    }
    return traversees.sorted()
}

private fun seTouchent(a: List<Double>, b: List<Double>): Boolean =
    a.chunked(2).any { (debut, fin) -> b.chunked(2).any { (autreDebut, autreFin) -> debut < autreFin && autreDebut < fin } }
