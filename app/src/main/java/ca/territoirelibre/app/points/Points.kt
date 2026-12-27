package ca.territoirelibre.app.points

import androidx.annotation.StringRes
import ca.territoirelibre.app.R
import ca.territoirelibre.app.parametres.FormatCoordonnees
import java.text.Collator
import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

internal const val LONGUEUR_NOM = 100
internal const val LONGUEUR_NOTE = 5_000
internal const val LONGUEUR_NOM_GROUPE = 60

/** Couleur d'un groupe. Les codes sont enregistrés avec les groupes : ne jamais les changer. */
enum class CouleurPoint(val code: Int, val argb: Int, @StringRes val libelle: Int) {
    ROUGE(1, 0xFFC62828.toInt(), R.string.couleur_rouge),
    ORANGE(2, 0xFFD9600A.toInt(), R.string.couleur_orange),
    JAUNE(3, 0xFFB98900.toInt(), R.string.couleur_jaune),
    VERT(4, 0xFF2E7D32.toInt(), R.string.couleur_vert),
    TURQUOISE(5, 0xFF00838F.toInt(), R.string.couleur_turquoise),
    BLEU(6, 0xFF1B4B8F.toInt(), R.string.couleur_bleu),
    VIOLET(7, 0xFF7B1FA2.toInt(), R.string.couleur_violet),
    BRUN(8, 0xFF6D4C41.toInt(), R.string.couleur_brun),
    ;

    companion object {
        /** Points sans groupe. */
        const val SANS_GROUPE = 0xFF495057.toInt()

        fun deCode(code: Int) = entries.find { it.code == code } ?: ROUGE
    }
}

val Groupe?.argb get() = if (this == null) CouleurPoint.SANS_GROUPE else CouleurPoint.deCode(couleur).argb

/** Couleur d'un nouveau groupe, de préférence encore libre. */
fun couleurProposee(groupes: List<Groupe>): CouleurPoint {
    val prises = groupes.map { it.couleur }
    return CouleurPoint.entries.find { it.code !in prises } ?: CouleurPoint.ROUGE
}

/** [groupe] est nul pour les points et les zones sans groupe. */
data class Section(val groupe: Groupe?, val points: List<PointInteret>, val zones: List<Zone> = emptyList()) {
    val vide get() = points.isEmpty() && zones.isEmpty()
}

/** Un groupe vide a sa section; les points et les zones sans groupe viennent à la fin, s'il y en a. */
fun classer(groupes: List<Groupe>, points: List<PointInteret>, zones: List<Zone> = emptyList()): List<Section> {
    val ordre = Collator.getInstance(Locale.CANADA_FRENCH)
    val connus = groupes.map { it.id }.toSet()
    val pointsParGroupe = points.sortedWith(compareBy(ordre) { it.nom }).groupBy { it.groupeId.takeIf(connus::contains) }
    val zonesParGroupe = zones.sortedWith(compareBy(ordre) { it.nom }).groupBy { it.groupeId.takeIf(connus::contains) }
    val sections = (groupes.sortedWith(compareBy(ordre) { it.nom }) + null).map {
        Section(it, pointsParGroupe[it?.id].orEmpty(), zonesParGroupe[it?.id].orEmpty())
    }
    return sections.filter { it.groupe != null || !it.vide }
}

/** Point à dessiner sur la carte. [argb] : couleur de l'épingle, sans effet sur une icône. [choisi] : sa fiche est ouverte. */
data class Repere(
    val id: Long,
    val nom: String,
    val latitude: Double,
    val longitude: Double,
    val argb: Int,
    val icone: IconePoint? = null,
    val choisi: Boolean = false,
) {
    /** Vrai si l'icône est centrée sur l'endroit, au lieu de le montrer par sa pointe. */
    val centre get() = icone?.famille?.pointue == false
}

/** Repères de tous les points, sauf ceux des groupes masqués. */
fun reperes(groupes: List<Groupe>, points: List<PointInteret>): List<Repere> {
    val parId = groupes.associateBy { it.id }
    return points.mapNotNull { point ->
        val groupe = parId[point.groupeId]
        if (groupe?.visible == false) return@mapNotNull null
        Repere(point.id, nomSurCarte(point.nom), point.latitude, point.longitude, groupe.argb, IconePoint.deNom(point.icone))
    }
}

/**
 * Retire les caractères absents des polices de la carte, comme les émojis. Pour un seul caractère
 * introuvable, MapLibre pourrait ne plus dessiner aucun point.
 */
internal fun nomSurCarte(nom: String): String = Normalizer.normalize(nom, Normalizer.Form.NFC)
    .filter { !it.isISOControl() && (it.code < 512 || it.code in 0x2000..0x20FF) }
    .replace(Regex(" {2,}"), " ")
    .trim()

/** Vrai si [nom] désigne déjà un autre groupe. Les noms doivent rester distincts pour l'échange de fichiers GPX. */
fun nomDejaPris(nom: String, groupes: List<Groupe>, saufId: Long?) =
    groupes.any { it.id != saufId && it.nom.equals(nom.trim(), ignoreCase = true) }

/**
 * Exemples : 47,23572° N 74,01337° O; 47° 14,143′ N; 47° 14′ 8,6″ N. Chacun est précis à deux mètres près.
 * Le format décimal, par défaut, sert aussi de nom aux points importés sans nom : il ne doit pas changer.
 */
fun coordonnees(
    latitude: Double,
    longitude: Double,
    format: FormatCoordonnees = FormatCoordonnees.DECIMAL,
): String {
    fun degres(valeur: Double) = when (format) {
        FormatCoordonnees.DECIMAL -> "%.5f°".format(Locale.CANADA_FRENCH, abs(valeur))
        // Arrondi avant la séparation, pour ne jamais donner 60 minutes ou 60 secondes.
        FormatCoordonnees.MINUTES -> {
            val milliemes = (abs(valeur) * 60_000).roundToLong()
            "%d°\u00A0%.3f′".format(Locale.CANADA_FRENCH, milliemes / 60_000, milliemes % 60_000 / 1e3)
        }
        FormatCoordonnees.SECONDES -> {
            val dixiemes = (abs(valeur) * 36_000).roundToLong()
            "%d°\u00A0%d′\u00A0%.1f″".format(
                Locale.CANADA_FRENCH, dixiemes / 36_000, dixiemes % 36_000 / 600, dixiemes % 600 / 10.0,
            )
        }
    }
    return "${degres(latitude)}\u00A0${if (latitude < 0) "S" else "N"} " +
        "${degres(longitude)}\u00A0${if (longitude < 0) "O" else "E"}"
}

/** Écriture comprise partout, dont Google Maps et la recherche de l'application : 47.23572, -74.01337. */
fun coordonneesACopier(latitude: Double, longitude: Double) = "%.5f, %.5f".format(Locale.ROOT, latitude, longitude)

/** Exemple : 24 décembre 2026, 14 h 30. */
fun dateEtHeure(millisecondes: Long, fuseau: ZoneId = ZoneId.systemDefault()): String {
    val moment = Instant.ofEpochMilli(millisecondes).atZone(fuseau)
    val jour = if (moment.dayOfMonth == 1) "1er" else "${moment.dayOfMonth}"
    return jour + moment.format(DateTimeFormatter.ofPattern(" MMMM uuuu, H'\u00A0h\u00A0'mm", Locale.CANADA_FRENCH))
}

/** Deux noms de groupe qui ne diffèrent que par la casse désignent le même groupe. */
fun cleGroupe(nom: String): String = nom.trim().map { it.uppercaseChar().lowercaseChar() }.joinToString("")
