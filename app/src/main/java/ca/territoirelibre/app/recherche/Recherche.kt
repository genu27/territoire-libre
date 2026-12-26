package ca.territoirelibre.app.recherche

import ca.territoirelibre.app.geo.Contour
import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.geo.Etendue
import ca.territoirelibre.app.parametres.FormatCoordonnees
import ca.territoirelibre.app.points.Groupe
import ca.territoirelibre.app.points.PointInteret
import ca.territoirelibre.app.points.Zone
import ca.territoirelibre.app.points.coordonnees
import ca.territoirelibre.app.territoire.Categorie
import java.io.Serializable

/** Endroit proposé par la recherche. */
sealed interface Resultat {
    data class Coordonnees(val texte: String, val latitude: Double, val longitude: Double) : Resultat

    data class Point(val point: PointInteret, val groupe: Groupe?) : Resultat

    data class ZoneTrouvee(val zone: Zone, val groupe: Groupe?) : Resultat

    /**
     * Nom officiel, ou territoire du TRQ s'il a une [etendue]. [municipalite] est nulle pour un territoire.
     * [grand] : ville, territoire ou grand lac, à montrer de plus loin.
     */
    data class Lieu(
        val nom: String,
        val type: String,
        val municipalite: String?,
        val latitude: Double,
        val longitude: Double,
        val grand: Boolean,
        val categorie: Categorie? = null,
        val etendue: Etendue? = null,
    ) : Resultat, Serializable {
        /** Trait bleu du territoire sur la carte. */
        val contour get() = categorie?.let { Contour("trq", "c", it.code, nom) }
    }
}

/** Des coordonnées, sinon les points et les zones de l'utilisateur. Les noms officiels viennent d'[IndexNoms]. */
fun rechercher(
    texte: String,
    format: FormatCoordonnees,
    groupes: List<Groupe> = emptyList(),
    points: List<PointInteret> = emptyList(),
    zones: List<Zone> = emptyList(),
): List<Resultat> {
    lireCoordonnees(texte)?.let { (latitude, longitude) ->
        return listOf(Resultat.Coordonnees(coordonnees(latitude, longitude, format), latitude, longitude))
    }
    val mots = motsCherches(texte)
    if (mots.isEmpty()) return emptyList()
    val parId = groupes.associateBy { it.id }
    val trouves = points.mapNotNull { p -> niveauNom(p.nom, mots)?.let { it to Resultat.Point(p, parId[p.groupeId]) } } +
        zones.mapNotNull { z -> niveauNom(z.nom, mots)?.let { it to Resultat.ZoneTrouvee(z, parId[z.groupeId]) } }
    return trouves.sortedBy { it.first }.take(PERSONNELS_MAXIMUM).map { it.second }
}

/** Au-delà, ils cacheraient les noms officiels. */
private const val PERSONNELS_MAXIMUM = 10

private val MOTS = listOf("nord" to "N", "north" to "N", "sud" to "S", "south" to "S", "ouest" to "O", "west" to "O", "est" to "E", "east" to "E")
private val JETON = Regex("""-?\d+(?:\.\d+)?|[NSEO]""")
private val LATITUDES_QUEBEC = 44.0..63.0
private val LONGITUDES_QUEBEC = 57.0..80.0

/**
 * Lit une latitude et une longitude, en degrés décimaux, en minutes ou en secondes, avec virgule ou point.
 * Sans signe ni lettre, une longitude du Québec est à l'ouest. Nul si [texte] n'est pas entièrement compris.
 */
fun lireCoordonnees(texte: String): Endroit? {
    var net = texte.trim().removePrefix("geo:").uppercase().replace('\u2212', '-').replace('–', '-')
    for ((mot, lettre) in MOTS) net = net.replace(Regex("\\b${mot.uppercase()}\\b"), lettre)
    net = net.replace('W', 'O')
    // Avec un point décimal, la virgule sépare. Sinon, elle est décimale entre deux chiffres.
    if ('.' !in net) net = net.replace(Regex("""(?<=\d),(?=\d)"""), ".")
    // Un tiret collé à un chiffre sépare, comme dans 46-28-12.
    net = net.replace(Regex("""(?<=\d)-"""), " ")
    val jetons = JETON.findAll(net).map { it.value }.toList()
    if (JETON.replace(net, "").any { it !in " \u00A0\u202F\t\n,;/()°º'’′\"”″+" }) return null

    val nombres = jetons.filter { it.last().isDigit() }
    val lettres = jetons.filterNot { it.last().isDigit() }
    if (lettres.isEmpty()) {
        if (nombres.size !in setOf(2, 4, 6)) return null
        val a = angle(nombres.take(nombres.size / 2)) ?: return null
        val b = angle(nombres.drop(nombres.size / 2)) ?: return null
        return sansLettres(a, b)
    }
    if (lettres.size != 2) return null
    val lettreAvant = jetons.first() == lettres[0]
    if (!lettreAvant && jetons.last() != lettres[1]) return null
    val coupure = if (lettreAvant) jetons.lastIndexOf(lettres[1]) else jetons.indexOf(lettres[0]) + 1
    val (a, b) = listOf(jetons.take(coupure), jetons.drop(coupure)).map { partie ->
        val lettre = partie.singleOrNull { !it.last().isDigit() } ?: return null
        val valeur = kotlin.math.abs(angle(partie - lettre) ?: return null)
        lettre to if (lettre == "S" || lettre == "O") -valeur else valeur
    }
    return when {
        a.first in "NS" && b.first in "EO" -> valides(a.second, b.second)
        a.first in "EO" && b.first in "NS" -> valides(b.second, a.second)
        else -> null
    }
}

private fun sansLettres(a: Double, b: Double): Endroit? = when {
    a in LATITUDES_QUEBEC && b in LONGITUDES_QUEBEC -> Endroit(a, -b)
    // Longitude en premier, comme dans certains logiciels de cartographie.
    b in LATITUDES_QUEBEC && kotlin.math.abs(a) in LONGITUDES_QUEBEC -> Endroit(b, -kotlin.math.abs(a))
    else -> valides(a, b)
}

private fun valides(latitude: Double, longitude: Double) =
    Endroit(latitude, longitude).takeIf { latitude in -90.0..90.0 && longitude in -180.0..180.0 }

/** Degrés, puis minutes et secondes s'il y en a. Seule la dernière valeur peut avoir des décimales. */
private fun angle(valeurs: List<String>): Double? {
    if (valeurs.size !in 1..3 || valeurs.dropLast(1).any { '.' in it }) return null
    val nombres = valeurs.map { it.toDouble() }
    if (nombres.drop(1).any { it < 0 || it >= 60 }) return null
    val total = nombres.foldRight(0.0) { valeur, reste -> kotlin.math.abs(valeur) + reste / 60 }
    return if (valeurs[0].startsWith("-")) -total else total
}
