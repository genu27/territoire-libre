package ca.territoirelibre.app.statut

import android.content.Context
import android.database.sqlite.SQLiteException
import ca.territoirelibre.app.donnees.MagasinTuiles
import ca.territoirelibre.app.territoire.Affectation
import ca.territoirelibre.app.territoire.Categorie
import ca.territoirelibre.app.territoire.Droit
import ca.territoirelibre.app.territoire.Lieu
import ca.territoirelibre.app.territoire.Municipalite
import ca.territoirelibre.app.territoire.Statut
import ca.territoirelibre.app.territoire.Territoire
import ca.territoirelibre.app.territoire.Vocation
import ca.territoirelibre.app.territoire.statutTenure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

/** Seul zoom sans aucune simplification, donc le seul qui permet de situer une limite. */
private const val ZOOM = 13
private const val TUILES_PAR_COTE = 1 shl ZOOM
private const val CIRCONFERENCE = 40_075_016.686

private val COUCHES = setOf("tenure", "trq", "patp", "patp_points", "regions")

/** Garde les tuiles autour de la position, relues toutes les deux secondes. */
private const val TUILES_GARDEES = 12

/** Au-delà, un site ponctuel n'est plus « à l'endroit touché », même sur une carte très réduite. */
private const val TOLERANCE_SITE_MAXIMALE = 500.0

private const val CERCLES = 3
private const val POINTS_PAR_CERCLE = 48

/**
 * Trouve le statut d'un endroit dans les tuiles de territoire, sans dépendre de ce que la carte affiche.
 *
 * Les tuiles lues sont gardées : créer une nouvelle instance quand les régions installées changent.
 */
class RechercheStatut(
    private val installees: Set<Int>,
    /** Contours simplifiés des 17 régions : une seule tuile, pour le monde entier. */
    private val contours: () -> ByteArray,
    private val municipalites: (latitude: Double, longitude: Double) -> List<Municipalite> = { _, _ -> emptyList() },
    private val lire: suspend (z: Int, x: Int, y: Int) -> ByteArray?,
) {
    constructor(contexte: Context, magasin: MagasinTuiles, installees: Set<Int>) : this(
        installees,
        { contexte.assets.open("regions.mvt").use { it.readBytes() } },
        Municipalites.instance(contexte)::chercher,
        magasin::lire,
    )

    private class Tuile(val couches: Map<String, CoucheTuile>)

    private val verrou = Mutex()
    private val tuiles = object : LinkedHashMap<Pair<Int, Int>, Tuile?>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<Pair<Int, Int>, Tuile?>) = size > TUILES_GARDEES
    }
    private val regions by lazy { lireTuile(contours(), setOf("regions")).getValue("regions") }

    /**
     * [precision] : rayon en mètres où chercher une limite, nul pour ne pas en chercher.
     * [toleranceSite] : distance en mètres où un site ponctuel compte comme touché.
     */
    suspend fun chercher(
        latitude: Double,
        longitude: Double,
        precision: Double? = null,
        toleranceSite: Double = 0.0,
    ): Lieu = withContext(Dispatchers.Default) {
        verrou.withLock {
            val x = colonne(longitude)
            val y = rangee(latitude)
            // Largeur d'un mètre à cette latitude, en tuiles.
            val metre = TUILES_PAR_COTE / (CIRCONFERENCE * cos(latitude * PI / 180))
            val lieu = examiner(x, y)
            lieu.copy(
                affectations = lieu.affectations + sites(x, y, minOf(toleranceSite, TOLERANCE_SITE_MAXIMALE) * metre),
                municipalites = municipalites(latitude, longitude),
                limiteProche = precision != null && limiteProche(lieu, x, y, precision * metre),
            )
        }
    }

    /** Compare l'endroit à des points répartis dans le cercle de précision. */
    private suspend fun limiteProche(lieu: Lieu, x: Double, y: Double, rayon: Double): Boolean {
        if (lieu.statut == Statut.NON_INSTALLE) return false
        for (cercle in CERCLES downTo 1) {
            for (point in 0 until POINTS_PAR_CERCLE) {
                val angle = 2 * PI * point / POINTS_PAR_CERCLE
                val r = rayon * cercle / CERCLES
                val voisin = examiner(x + r * cos(angle), y + r * sin(angle))
                // Une carte absente ne révèle rien sur les limites.
                if (voisin.statut == Statut.NON_INSTALLE) continue
                if (voisin.statut != lieu.statut || voisin.territoires.toSet() != lieu.territoires.toSet()) return true
            }
        }
        return false
    }

    private suspend fun examiner(x: Double, y: Double): Lieu {
        val colonne = floor(x).toInt()
        val rangee = floor(y).toInt()
        val tuile = tuile(colonne, rangee) ?: return Lieu(sansTuile(x, y))
        fun a(couche: String) = tuile.couches[couche]?.let { c ->
            val u = (x - colonne) * c.etendue
            val v = (y - rangee) * c.etendue
            c.objets.filter { it.contient(u, v) }
        }.orEmpty()

        if (tuile === ILLISIBLE) return Lieu(Statut.INCONNU)
        if (a("regions").isEmpty()) return Lieu(Statut.HORS_QUEBEC)
        return Lieu(
            statut = a("tenure").minOfOrNull { statutTenure(it.entier("d"), it.entier("m")) } ?: Statut.INCONNU,
            territoires = a("trq").map { objet ->
                val droits = objet.entier("d") ?: 0
                Territoire(
                    Categorie.selonCode(objet.entier("c")),
                    objet.texte("nom"),
                    Droit.entries.filter { droits and it.bit != 0 }.toSet(),
                )
            }.distinct(),
            affectations = a("patp").mapNotNull { affectation(it, site = false) }.distinct(),
        )
    }

    /** Sites ponctuels du PATP à moins de [rayon], en tuiles. */
    private suspend fun sites(x: Double, y: Double, rayon: Double): List<Affectation> {
        if (rayon <= 0) return emptyList()
        val trouves = mutableListOf<Affectation>()
        for (colonne in floor(x - rayon).toInt()..floor(x + rayon).toInt()) {
            for (rangee in floor(y - rayon).toInt()..floor(y + rayon).toInt()) {
                val couche = tuile(colonne, rangee)?.couches?.get("patp_points") ?: continue
                couche.objets.filterTo(mutableListOf()) { objet ->
                    objet.parties.any {
                        val dx = colonne + it[0].toDouble() / couche.etendue - x
                        val dy = rangee + it[1].toDouble() / couche.etendue - y
                        hypot(dx, dy) <= rayon
                    }
                }.mapNotNullTo(trouves) { affectation(it, site = true) }
            }
        }
        // La marge des tuiles répète un même site dans deux tuiles voisines.
        return trouves.distinct()
    }

    private fun affectation(objet: Objet, site: Boolean): Affectation? {
        val vocation = Vocation.entries.find { it.code == objet.entier("v") } ?: return null
        return Affectation(vocation, objet.entier("p") == 1, objet.texte("nom"), site)
    }

    private fun regionsA(x: Double, y: Double): List<Int?> {
        val echelle = regions.etendue.toDouble() / TUILES_PAR_COTE
        return regions.objets.filter { it.contient(x * echelle, y * echelle) }.map { it.entier("r") }
    }

    /** Région à télécharger pour cet endroit, ou nul s'il est déjà couvert ou hors du Québec. */
    suspend fun regionManquante(latitude: Double, longitude: Double): Int? = withContext(Dispatchers.Default) {
        val ici = regionsA(colonne(longitude), rangee(latitude))
        // Les contours se chevauchent un peu : près d'une limite, une région installée suffit.
        if (ici.any { it in installees }) null else ici.firstOrNull()
    }

    /** Une tuile existe partout où une région installée a de la terre ferme. */
    private fun sansTuile(x: Double, y: Double): Statut {
        val ici = regionsA(x, y)
        return when {
            ici.isEmpty() -> Statut.HORS_QUEBEC
            // Au large, par exemple : la région est installée, mais n'y a aucune donnée.
            installees.containsAll(ici) -> Statut.INCONNU
            else -> Statut.NON_INSTALLE
        }
    }

    private suspend fun tuile(x: Int, y: Int): Tuile? {
        val cle = x to y
        if (cle !in tuiles) tuiles[cle] = charger(x, y)
        return tuiles[cle]
    }

    private suspend fun charger(x: Int, y: Int): Tuile? {
        val donnees = try {
            lire(ZOOM, x, y) ?: return null
        } catch (_: SQLiteException) {
            return ILLISIBLE
        } catch (_: IOException) {
            return ILLISIBLE
        }
        return try {
            Tuile(lireTuile(donnees, COUCHES))
        } catch (_: RuntimeException) {
            ILLISIBLE
        }
    }

    private companion object {
        /** Tuile endommagée : le statut est inconnu, plutôt que « hors Québec ». */
        val ILLISIBLE = Tuile(emptyMap())
    }
}

private fun colonne(longitude: Double) = (longitude + 180) / 360 * TUILES_PAR_COTE

private fun rangee(latitude: Double) = (1 - asinh(tan(latitude * PI / 180)) / PI) / 2 * TUILES_PAR_COTE

private fun Set<Int>.containsAll(numeros: List<Int?>) = numeros.all { it in this }
