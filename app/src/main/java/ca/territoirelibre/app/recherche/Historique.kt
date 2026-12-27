package ca.territoirelibre.app.recherche

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ca.territoirelibre.app.geo.Etendue
import ca.territoirelibre.app.parametres.FormatCoordonnees
import ca.territoirelibre.app.points.Groupe
import ca.territoirelibre.app.points.PointInteret
import ca.territoirelibre.app.points.Zone
import ca.territoirelibre.app.points.coordonnees
import ca.territoirelibre.app.territoire.Categorie
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToLong

/** Les plus anciennes recherches sont oubliées au-delà. */
internal const val HISTORIQUE_MAXIMUM = 200

/** Recherches passées proposées avant les autres résultats. */
private const val PASSES_PROPOSES = 3

/** Ce qui est retenu d'un résultat choisi. Un point ou une zone reste un numéro : son nom suit ses modifications. */
sealed interface Cible {
    /** Deux cibles de même clé sont le même endroit. */
    val cle: String

    data class Coordonnees(val latitude: Double, val longitude: Double) : Cible {
        override val cle get() = "c ${arrondi(latitude)} ${arrondi(longitude)}"
    }

    data class Point(val id: Long) : Cible {
        override val cle get() = "p $id"
    }

    data class ZoneTrouvee(val id: Long) : Cible {
        override val cle get() = "z $id"
    }

    data class Lieu(val lieu: Resultat.Lieu) : Cible {
        override val cle get() = "l ${arrondi(lieu.latitude)} ${arrondi(lieu.longitude)} ${lieu.nom}"
    }
}

/** Environ un mètre, la précision affichée. */
private fun arrondi(degres: Double) = (degres * 1e5).roundToLong()

/** [moment] : millisecondes depuis 1970. */
data class RecherchePassee(val moment: Long, val cible: Cible)

/** Recherche passée dont l'endroit existe encore. */
data class Retrouvee(val passee: RecherchePassee, val resultat: Resultat)

internal val Resultat.cible: Cible
    get() = when (this) {
        is Resultat.Coordonnees -> Cible.Coordonnees(latitude, longitude)
        is Resultat.Point -> Cible.Point(point.id)
        is Resultat.ZoneTrouvee -> Cible.ZoneTrouvee(zone.id)
        is Resultat.Lieu -> Cible.Lieu(this)
    }

/** La plus récente d'abord, et chaque endroit une seule fois. */
internal fun List<RecherchePassee>.avec(cible: Cible, moment: Long) =
    (listOf(RecherchePassee(moment, cible)) + sans(cible)).take(HISTORIQUE_MAXIMUM)

internal fun List<RecherchePassee>.sans(cible: Cible) = filter { it.cible.cle != cible.cle }

/** Sans les points et les zones supprimés depuis. */
internal fun retrouver(
    historique: List<RecherchePassee>,
    format: FormatCoordonnees,
    groupes: List<Groupe>,
    points: List<PointInteret>,
    zones: List<Zone>,
): List<Retrouvee> {
    val groupeDe = groupes.associateBy { it.id }
    val pointDe = points.associateBy { it.id }
    val zoneDe = zones.associateBy { it.id }
    return historique.mapNotNull { passee ->
        when (val cible = passee.cible) {
            is Cible.Coordonnees -> Resultat.Coordonnees(
                coordonnees(cible.latitude, cible.longitude, format), cible.latitude, cible.longitude,
            )
            is Cible.Point -> pointDe[cible.id]?.let { Resultat.Point(it, groupeDe[it.groupeId]) }
            is Cible.ZoneTrouvee -> zoneDe[cible.id]?.let { Resultat.ZoneTrouvee(it, groupeDe[it.groupeId]) }
            is Cible.Lieu -> cible.lieu
        }?.let { Retrouvee(passee, it) }
    }
}

/** Recherches passées qui répondent à [texte], les mieux nommées d'abord, puis les plus récentes. */
internal fun proposer(passees: List<Retrouvee>, texte: String): List<Retrouvee> {
    val mots = motsCherches(texte)
    // Des coordonnées complètes désignent un seul endroit.
    if (mots.isEmpty() || lireCoordonnees(texte) != null) return emptyList()
    return passees.mapNotNull { passee ->
        val niveau = when (val resultat = passee.resultat) {
            is Resultat.Coordonnees -> niveauNom(resultat.texte, mots)
            is Resultat.Point -> niveauNom(resultat.point.nom, mots)
            is Resultat.ZoneTrouvee -> niveauNom(resultat.zone.nom, mots)
            is Resultat.Lieu -> niveauNom(resultat.nom, mots, listOfNotNull(resultat.type, resultat.municipalite))
        }
        niveau?.let { it to passee }
    }.sortedBy { it.first }.take(PASSES_PROPOSES).map { it.second }
}

/** Titre sous lequel une recherche est rangée. */
internal sealed interface Periode {
    data object Aujourdhui : Periode
    data object Hier : Periode
    data class Mois(val mois: YearMonth) : Periode
}

internal fun periode(moment: Long, aujourdhui: LocalDate, fuseau: ZoneId): Periode {
    val jour = Instant.ofEpochMilli(moment).atZone(fuseau).toLocalDate()
    return when {
        // Une date future vient d'une horloge changée.
        jour >= aujourdhui -> Periode.Aujourdhui
        jour == aujourdhui.minusDays(1) -> Periode.Hier
        else -> Periode.Mois(YearMonth.from(jour))
    }
}

private const val SEPARATEUR = '\t'

/** Une ligne par recherche. Ce format est enregistré sur l'appareil. */
internal fun ecrireHistorique(historique: List<RecherchePassee>): String = historique.joinToString("\n") { (moment, cible) ->
    val champs = when (cible) {
        is Cible.Coordonnees -> listOf("c", cible.latitude, cible.longitude)
        is Cible.Point -> listOf("p", cible.id)
        is Cible.ZoneTrouvee -> listOf("z", cible.id)
        is Cible.Lieu -> with(cible.lieu) {
            listOf("l", nom, type, municipalite.orEmpty(), latitude, longitude, grand) +
                (etendue?.let { listOf(categorie?.code ?: 0, it.nord, it.sud, it.est, it.ouest) } ?: emptyList())
        }
    }
    (listOf(moment) + champs).joinToString(SEPARATEUR.toString()) { it.toString().replace(Regex("[\t\n]"), " ") }
}

/** Une ligne illisible est ignorée. */
internal fun lireHistorique(texte: String?): List<RecherchePassee> =
    texte.orEmpty().split('\n').mapNotNull { ligne ->
        val champs = ligne.split(SEPARATEUR)
        val moment = champs[0].toLongOrNull() ?: return@mapNotNull null
        fun nombre(rang: Int) = champs.getOrNull(rang)?.toDoubleOrNull()
        val cible = when (champs.getOrNull(1)) {
            "c" -> Cible.Coordonnees(nombre(2) ?: return@mapNotNull null, nombre(3) ?: return@mapNotNull null)
            "p" -> Cible.Point(champs.getOrNull(2)?.toLongOrNull() ?: return@mapNotNull null)
            "z" -> Cible.ZoneTrouvee(champs.getOrNull(2)?.toLongOrNull() ?: return@mapNotNull null)
            "l" -> {
                if (champs.size != 8 && champs.size != 13) return@mapNotNull null
                val cadre = (9..12).mapNotNull(::nombre)
                Cible.Lieu(
                    Resultat.Lieu(
                        nom = champs[2],
                        type = champs[3],
                        municipalite = champs[4].ifEmpty { null },
                        latitude = nombre(5) ?: return@mapNotNull null,
                        longitude = nombre(6) ?: return@mapNotNull null,
                        grand = champs[7] == "true",
                        categorie = champs.getOrNull(8)?.toIntOrNull()?.let(Categorie::selonCode),
                        etendue = if (cadre.size == 4) Etendue(cadre[0], cadre[1], cadre[2], cadre[3]) else null,
                    ),
                )
            }
            else -> return@mapNotNull null
        }
        RecherchePassee(moment, cible)
    }

private val Context.historique by preferencesDataStore(
    name = "historique",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)
private val RECHERCHES = stringPreferencesKey("recherches")

/** Reste sur le téléphone : ni exporté, ni sauvegardé ailleurs. */
fun Context.lireRecherches(): Flow<List<RecherchePassee>> = historique.data
    .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
    .map { it[RECHERCHES] }
    .distinctUntilChanged()
    .map(::lireHistorique)

private suspend fun Context.changerRecherches(changer: (List<RecherchePassee>) -> List<RecherchePassee>) {
    try {
        historique.edit { it[RECHERCHES] = ecrireHistorique(changer(lireHistorique(it[RECHERCHES]))) }
    } catch (_: IOException) {
        // Stockage plein : la recherche n'est pas retenue, mais elle fonctionne.
    }
}

suspend fun Context.retenirRecherche(resultat: Resultat) =
    changerRecherches { it.avec(resultat.cible, System.currentTimeMillis()) }

suspend fun Context.oublierRecherche(passee: RecherchePassee) = changerRecherches { it.sans(passee.cible) }

suspend fun Context.oublierRecherches() = changerRecherches { emptyList() }
