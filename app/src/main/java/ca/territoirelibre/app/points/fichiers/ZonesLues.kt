package ca.territoirelibre.app.points.fichiers

import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.points.CouleurPoint
import ca.territoirelibre.app.points.Forme
import ca.territoirelibre.app.points.Groupe
import ca.territoirelibre.app.points.LONGUEUR_NOM
import ca.territoirelibre.app.points.LONGUEUR_NOM_GROUPE
import ca.territoirelibre.app.points.LONGUEUR_NOTE
import ca.territoirelibre.app.points.MAXIMUM_SOMMETS
import ca.territoirelibre.app.points.Zone
import ca.territoirelibre.app.points.cleGroupe
import ca.territoirelibre.app.points.compte
import ca.territoirelibre.app.points.contourPropre
import ca.territoirelibre.app.points.coordonnees

/** Au-delà, le fichier est refusé : la carte et la liste deviendraient inutilisables. */
const val MAXIMUM_ZONES = 1_000

/** Pour l'ensemble du fichier. */
private const val MAXIMUM_SOMMETS_FICHIER = 100_000

/** Avant le nettoyage des contours, où le premier sommet est répété à la fin et compte donc deux fois. */
internal const val MAXIMUM_SOMMETS_LUS = 2 * MAXIMUM_SOMMETS_FICHIER

/** Zone lue dans un fichier. [creeLe] et [groupe] sont nuls si le fichier ne les donne pas. */
data class ZoneLue(
    val nom: String,
    val note: String,
    val forme: Forme,
    val creeLe: Long?,
    val groupe: String?,
    /** Code de [CouleurPoint], seulement dans un fichier de l'application. */
    val couleur: Int?,
)

/** [ignores] : objets sans surface, comme les points et les lignes. [raccourcis] : comme dans [ContenuGpx]. */
data class ContenuZones(val zones: List<ZoneLue>, val ignores: Int, val raccourcis: Boolean)

class ZonesTropGrosses : FichierInvalide("Trop de zones ou de sommets")

/** Rassemble les zones d'un fichier en faisant respecter les limites. */
internal class Recolte {
    private val zones = mutableListOf<ZoneLue>()
    private var ignores = 0
    private var raccourcis = false
    private var sommets = 0

    val contenu get() = ContenuZones(zones, ignores, raccourcis)

    /** Un objet sans aucune surface utilisable est compté, mais laissé de côté. */
    fun ajouter(
        nom: String?,
        note: String?,
        polygones: List<List<List<Endroit>>>,
        creeLe: String?,
        groupe: String?,
        couleur: String?,
    ) {
        val propres = polygones.mapNotNull { polygone ->
            val contour = polygone.firstOrNull()?.let(::contourPropre) ?: return@mapNotNull null
            listOf(contour) + polygone.drop(1).mapNotNull(::contourPropre)
        }
        if (propres.isEmpty()) {
            ignores++
            return
        }
        val forme = Forme(propres)
        sommets += forme.sommets
        if (zones.size == MAXIMUM_ZONES || forme.sommets > MAXIMUM_SOMMETS || sommets > MAXIMUM_SOMMETS_FICHIER) {
            throw ZonesTropGrosses()
        }
        val premier = propres.first().first().first()
        zones += ZoneLue(
            // Comme pour un point, un nom tiré de l'endroit reste le même à la prochaine importation.
            nom = couper(uneLigne(nom.orEmpty()), LONGUEUR_NOM).ifEmpty { coordonnees(premier.latitude, premier.longitude) },
            note = couper(note.orEmpty().trim(), LONGUEUR_NOTE),
            forme = forme,
            creeLe = creeLe?.let(::moment),
            groupe = couper(uneLigne(groupe.orEmpty()), LONGUEUR_NOM_GROUPE).ifEmpty { null },
            couleur = CouleurPoint.entries.find { "${it.code}" == couleur }?.code,
        )
    }

    private fun couper(texte: String, longueur: Int): String {
        if (texte.length > longueur) raccourcis = true
        return raccourcir(texte, longueur)
    }
}

/** Comme [sansDoublons] : la date de création ne compte pas. */
fun zonesSansDoublons(lues: List<ZoneLue>, groupes: List<Groupe>, zones: List<Zone>): List<ZoneLue> {
    data class Cle(val nom: String, val note: String, val sommets: Set<Set<Set<Endroit>>>, val groupe: String?)

    // Un contour peut revenir dans l'autre sens : le GeoJSON impose le sien.
    fun sommets(forme: Forme) = forme.polygones.mapTo(HashSet<Set<Set<Endroit>>>()) { polygone ->
        polygone.mapTo(HashSet<Set<Endroit>>()) { it.toHashSet() }
    }
    val noms = groupes.associate { it.id to cleGroupe(it.nom) }
    val connues = zones.mapTo(HashSet()) { Cle(it.nom, it.note, sommets(it.forme), noms[it.groupeId]) }
    return lues.filter { connues.add(Cle(it.nom, it.note, sommets(it.forme), it.groupe?.let(::cleGroupe))) }
}
