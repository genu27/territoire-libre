package ca.territoirelibre.app.statut

import ca.territoirelibre.app.geo.CoucheTuile
import ca.territoirelibre.app.geo.Etendue
import ca.territoirelibre.app.geo.Mercator
import ca.territoirelibre.app.geo.Objet
import ca.territoirelibre.app.geo.SourceTuiles
import ca.territoirelibre.app.geo.distance
import ca.territoirelibre.app.geo.lireSeule
import ca.territoirelibre.app.territoire.Eau
import ca.territoirelibre.app.territoire.GenreEau
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.floor
import kotlin.math.hypot

/** [grand] : l'un des lacs dont la carte montre le nom de très loin. */
data class LacNomme(val nom: String, val latitude: Double, val longitude: Double, val grand: Boolean = false)

/** Détaillé d'abord. Un très grand lac est repris de plus loin. */
private val ZOOMS = listOf(13, 10)
private const val TUILES_MAXIMALES = 40

/** Plus près d'une rivière nommée, en mètres, l'endroit est peut-être sur elle, et non sur le lac qu'elle rejoint. */
private const val RIVIERE_PROCHE = 1_500.0

/** Part en eau de la ligne droite jusqu'au point officiel du lac, exigée près d'une rivière. */
private const val PART_EAU = 0.8
private const val POINTS_LIGNE = 40

/** Une rivière plus loin que cela, en mètres, n'est plus celle de l'endroit. */
private const val RIVIERE_MAXIMALE = 3_000.0

/** Un lac immense peut avoir son point officiel jusqu'à cette distance, en mètres. */
private const val LAC_MAXIMAL = 60_000.0

/** Un cours d'eau étroit n'est « touché » que si le doigt est vraiment dessus, même sur une carte réduite. */
private const val COURS_EAU_MAXIMAL = 100.0

/** Une rivière étroite est un simple trait sur la carte : l'endroit est dessus à moins de cette distance, en mètres. */
private const val DEMI_RIVIERE = 10.0

/**
 * Eau où se trouve l'endroit, d'après la carte de base installée. Le plan d'eau est suivi de tuile en tuile, puis on
 * y cherche les points officiels de [lacs], sinon la rivière la plus proche, sinon une étiquette d'OpenStreetMap,
 * qui peut être celle d'une simple baie. Ailleurs, un cours d'eau étroit compte à moins de [rayon] mètres, celui du
 * doigt, et une rivière toujours à moins de [DEMI_RIVIERE]. Nul hors de l'eau.
 * [lacs] n'est appelée qu'une fois une étendue d'eau trouvée : elle charge les noms de tout le Québec.
 */
suspend fun eauIci(
    latitude: Double,
    longitude: Double,
    rayon: Double,
    lacs: suspend (Etendue) -> List<LacNomme>,
    lire: SourceTuiles,
): Eau? = chercherEau(latitude, longitude, rayon, lacs, lire).eau

/**
 * [plan] : plan d'eau de l'endroit au zoom détaillé, ou nul s'il n'est pas dans une étendue d'eau.
 * [terre] : dans ce cas, ce qui a servi à le savoir.
 */
private class EauTrouvee(val eau: Eau?, val plan: PlanEau?, val terre: PlanEau? = null) {
    constructor(nom: String?, plan: PlanEau) : this(Eau(nom, GenreEau.ETENDUE), plan)
}

private suspend fun chercherEau(
    latitude: Double,
    longitude: Double,
    rayon: Double,
    lacs: suspend (Etendue) -> List<LacNomme>,
    lire: SourceTuiles,
): EauTrouvee = withContext(Dispatchers.Default) {
    var riviere = false
    var detail: PlanEau? = null
    for (zoom in ZOOMS) {
        val eau = PlanEau(zoom, lire)
        if (!eau.suivre(latitude, longitude)) {
            return@withContext detail?.let { EauTrouvee(it.riviere(latitude, longitude), it) }
                ?: EauTrouvee(eau.coursEau(latitude, longitude, minOf(rayon, COURS_EAU_MAXIMAL)), null, eau)
        }
        if (detail == null) detail = eau
        // Seul le zoom détaillé, lu en premier, situe bien les rivières.
        if (zoom == ZOOMS.first()) riviere = eau.rivierePres(latitude, longitude)
        if (!eau.complet) continue
        fun plusProche(noms: List<LacNomme>) = noms
            .filter {
                val metres = distance(latitude, longitude, it.latitude, it.longitude)
                !riviere && (zoom == ZOOMS.first() || it.grand && metres <= LAC_MAXIMAL) ||
                    eau.partEnEau(latitude, longitude, it) >= PART_EAU
            }
            .minByOrNull { distance(latitude, longitude, it.latitude, it.longitude) }?.nom
        val ici = lacs(eau.etendue()).filter(eau::contient)
        // Un lac immense passe avant les étangs qui le touchent.
        val nom = (if (zoom != ZOOMS.first()) plusProche(ici.filter { it.grand }) else null)
            ?: plusProche(ici)
            // Une eau immense sans lac est un fleuve, même si son tracé passe loin de la rive.
            ?: (if (riviere || zoom != ZOOMS.first()) detail.riviere(latitude, longitude) else null)
            ?: (if (zoom == ZOOMS.first()) plusProche(eau.etiquettes) else null)
        return@withContext EauTrouvee(nom ?: detail.riviere(latitude, longitude), detail)
    }
    EauTrouvee(detail!!.riviere(latitude, longitude), detail)
}

/** Au-delà, le lac est cherché de nouveau : la position a pu passer d'une rivière à un lac. */
private const val DISTANCE_MEME_LAC = 300.0

/**
 * [eauIci] pour une position reçue toutes les deux secondes : la réponse sert tant que la position reste sur la même
 * eau, à moins de [DISTANCE_MEME_LAC] mètres. Sur la terre ferme, seule la tuile déjà lue sert de nouveau. Créer une nouvelle instance quand les régions installées changent.
 */
class SuiviEau(
    private val lacs: suspend (Etendue) -> List<LacNomme>,
    private val lire: SourceTuiles,
) {
    private class Reponse(val latitude: Double, val longitude: Double, val trouvee: EauTrouvee)

    private var derniere: Reponse? = null

    suspend fun eau(latitude: Double, longitude: Double): Eau? {
        derniere?.let {
            if (it.trouvee.plan?.contient(latitude, longitude) == true &&
                distance(it.latitude, it.longitude, latitude, longitude) < DISTANCE_MEME_LAC
            ) {
                return it.trouvee.eau
            }
        }
        val terre = derniere?.trouvee?.terre
        if (terre != null && terre.connait(latitude, longitude)) {
            val encore = withContext(Dispatchers.Default) {
                if (terre.suivre(latitude, longitude)) null else EauTrouvee(terre.coursEau(latitude, longitude, 0.0), null, terre)
            }
            if (encore != null) return encore.also { derniere = Reponse(latitude, longitude, it) }.eau
        }
        return chercherEau(latitude, longitude, 0.0, lacs, lire).also { derniere = Reponse(latitude, longitude, it) }.eau
    }
}

/** Eau reliée à un endroit : polygones de tuiles voisines qui se continuent au même endroit de leur bord commun. */
private class PlanEau(private val zoom: Int, private val lire: SourceTuiles) {
    private val projection = Mercator.auZoom(zoom)

    private class Tuile(val etendue: Int, val eaux: List<Objet>, val noms: List<Objet>, val rivieres: List<Objet>)
    private class Morceau(val colonne: Int, val rangee: Int, val tuile: Tuile, val objet: Objet)

    private val tuiles = mutableMapOf<Pair<Int, Int>, Tuile?>()
    private val morceaux = mutableListOf<Morceau>()

    /** Faux si la limite de tuiles a été atteinte avant d'avoir fait le tour. */
    var complet = true
        private set
    val etiquettes = mutableListOf<LacNomme>()

    /** Vrai si la tuile de l'endroit a déjà été lue. Une lecture qui a échoué ne compte pas : elle est à refaire. */
    fun connait(latitude: Double, longitude: Double) =
        tuiles[floor(projection.x(longitude)).toInt() to floor(projection.y(latitude)).toInt()] != null

    /** Faux si l'endroit n'est pas dans l'eau. */
    suspend fun suivre(latitude: Double, longitude: Double): Boolean {
        val x = projection.x(longitude)
        val y = projection.y(latitude)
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
        nord = projection.latitude(morceaux.minOf { it.rangee }.toDouble()),
        sud = projection.latitude(morceaux.maxOf { it.rangee } + 1.0),
        est = projection.longitude(morceaux.maxOf { it.colonne } + 1.0),
        ouest = projection.longitude(morceaux.minOf { it.colonne }.toDouble()),
    )

    fun contient(lac: LacNomme) = contient(lac.latitude, lac.longitude)

    fun partEnEau(latitude: Double, longitude: Double, lac: LacNomme) = (1..POINTS_LIGNE).count {
        val part = it.toDouble() / POINTS_LIGNE
        contient(latitude + (lac.latitude - latitude) * part, longitude + (lac.longitude - longitude) * part)
    }.toDouble() / POINTS_LIGNE

    fun rivierePres(latitude: Double, longitude: Double): Boolean {
        return traits(latitude, longitude).any { it.nom != null && it.riviere && it.metres <= RIVIERE_PROCHE }
    }

    /**
     * Sur la carte, un affluent se rend jusqu'au milieu de la rivière. Il passe donc après elle : c'est un ruisseau,
     * ou son tracé est surtout hors de cette eau.
     */
    fun riviere(latitude: Double, longitude: Double): String? {
        val proches = traits(latitude, longitude).filter { it.nom != null && it.metres <= RIVIERE_MAXIMALE }.sortedBy { it.metres }
        val rivieres = proches.filter { it.riviere }
        // Loin de tout tracé, un affluent serait un faux nom : mieux vaut n'en donner aucun.
        return rivieres.mapNotNull { it.nom }.distinct().firstOrNull(::surtoutDansLEau)
            ?: (rivieres + proches).firstOrNull { it.metres <= RIVIERE_PROCHE }?.nom
    }

    private fun surtoutDansLEau(riviere: String): Boolean {
        var dedans = 0
        var total = 0
        for ((cle, tuile) in tuiles) {
            val eaux = morceaux.filter { it.colonne == cle.first && it.rangee == cle.second }
            for (trait in tuile?.rivieres.orEmpty()) {
                if (trait.texte("name") != riviere) continue
                for (ligne in trait.parties) for (i in ligne.indices step 2) {
                    total++
                    if (eaux.any { it.objet.contient(ligne[i].toDouble(), ligne[i + 1].toDouble()) }) dedans++
                }
            }
        }
        return dedans * 2 >= total
    }

    /** Après [suivre], qui a lu la tuile de l'endroit. */
    fun coursEau(latitude: Double, longitude: Double, rayon: Double): Eau? = traits(latitude, longitude)
        .filter { it.metres <= if (it.riviere) maxOf(rayon, DEMI_RIVIERE) else rayon }
        .filter { it.riviere || it.nom != null }
        .minByOrNull { it.metres }
        ?.let { Eau(it.nom, if (it.riviere) GenreEau.RIVIERE else GenreEau.RUISSEAU) }

    private class Trait(val nom: String?, val riviere: Boolean, val metres: Double)

    /** Cours d'eau des tuiles déjà lues, avec leur distance. */
    private fun traits(latitude: Double, longitude: Double): List<Trait> {
        val x = projection.x(longitude)
        val y = projection.y(latitude)
        val metres = projection.metres(latitude)
        return tuiles.flatMap { (cle, tuile) ->
            tuile?.rivieres.orEmpty().map { trait ->
                val u = (x - cle.first) * tuile!!.etendue
                val v = (y - cle.second) * tuile.etendue
                val ecart = trait.parties.minOf { ecart(it, u, v) }
                val nom = trait.texte("name")
                // OpenStreetMap classe parfois une petite rivière parmi les ruisseaux.
                val riviere = trait.texte("kind") == "river" || nom?.contains("rivière", ignoreCase = true) == true
                Trait(nom, riviere, ecart / tuile.etendue * metres)
            }
        }
    }

    fun contient(latitude: Double, longitude: Double): Boolean {
        val x = projection.x(longitude)
        val y = projection.y(latitude)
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
                nom.texte("name")!!,
                projection.latitude(m.rangee + py / m.tuile.etendue),
                projection.longitude(m.colonne + px / m.tuile.etendue),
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
            tuiles[cle] = lire.lireSeule(zoom, colonne, rangee, "water")?.let(::trier)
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
                if (objet.texte("name") != null || objet.texte("kind") == "river") rivieres += objet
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
internal fun ecart(ligne: IntArray, u: Double, v: Double): Double = (2 until ligne.size step 2).minOfOrNull { i ->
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
