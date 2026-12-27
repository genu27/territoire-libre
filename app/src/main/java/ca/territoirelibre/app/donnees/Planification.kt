package ca.territoirelibre.app.donnees

import java.io.Serializable

/** Ce que l'utilisateur a coché. [couches] : identifiants de couches facultatives. */
data class ChoixCartes(
    val regions: List<Int> = emptyList(),
    val satellite: Boolean = true,
    val couches: List<String> = emptyList(),
) : Serializable

/** Ce qui se choisit et se retire d'un coup : une couche seule, ou toutes celles d'un [GroupeCouches]. */
class LotCouches(val couches: List<CoucheFacultative>) {
    private val groupe = couches.first().groupe
    val id = idLot(couches.first())
    val nom = groupe?.nom ?: couches.first().nom
    val description = groupe?.description ?: couches.first().description
    val ids = couches.map { it.couche.id }
    val paquets = couches.flatMap { it.paquets }

    fun installe(installes: Map<ClePaquet, String>) = installes.keys.any { it.couche.id in ids }

    fun aTelecharger(installes: Map<ClePaquet, String>, regions: Set<Int>) = couches.flatMap { it.aTelecharger(installes, regions) }
}

/** Le deux-points ne peut pas être dans l'identifiant d'une couche. */
private fun idLot(couche: CoucheFacultative) = couche.groupe?.let { "groupe:${it.id}" } ?: couche.couche.id

/** Ce que [ChoixCartes] demande de télécharger, et ce qui peut encore être choisi. */
class PlanTelechargement(
    /** À télécharger maintenant. */
    val paquets: List<Paquet>,
    /** Paquets absents ou à mettre à jour de chaque région, avec ses couches incluses, qu'elle soit cochée ou non. */
    val offertes: Map<Region, List<Paquet>>,
    /** Paquets des couches qui accompagnent chaque région sans être choisies. */
    val inclus: List<Paquet>,
    /** Couches qui se choisissent et se retirent. */
    val lots: List<LotCouches>,
    val regionsInstallees: Set<Int>,
    /** Régions que couvrirait une couche choisie : installées ou cochées. */
    val regionsVisees: Set<Int>,
    val toutInstalle: Boolean,
) {
    /** Régions où il reste quelque chose à télécharger. */
    val regionsDisponibles = offertes.filterValues { it.isNotEmpty() }.keys.map { it.numero }
}

fun planifier(
    manifeste: Manifeste,
    catalogue: List<CoucheFacultative>,
    installes: Map<ClePaquet, String>,
    choix: ChoixCartes,
): PlanTelechargement {
    // Une couche incluse fait partie de chaque région. Retirée du catalogue, elle devient une couche ordinaire, qu'on peut retirer.
    val (incluses, couches) = catalogue.partition { it.incluse && it.offerte }
    val offertes = manifeste.regions.associateWith { region ->
        region.aTelecharger(installes, choix.satellite) + incluses.flatMap { it.aTelecharger(installes, setOf(region.numero)) }
    }
    val regionsInstallees = installes.keys.filter { it.couche == Couche.BASE }.map { it.region }.toSet()
    val regionsVisees = regionsInstallees + choix.regions
    val lots = couches.groupBy(::idLot).values.map(::LotCouches)
    // Un lot choisi couvre toutes les régions. Un lot déjà installé suit les régions ajoutées.
    val paquetsCouches = lots.flatMap { lot ->
        val regions = when {
            lot.ids.any { it in choix.couches } -> regionsVisees
            lot.installe(installes) -> choix.regions.toSet()
            else -> emptySet()
        }
        lot.aTelecharger(installes, regions)
    }
    return PlanTelechargement(
        paquets = offertes.filterKeys { it.numero in choix.regions }.values.flatten() + paquetsCouches,
        offertes = offertes,
        inclus = incluses.flatMap { it.paquets },
        lots = lots,
        regionsInstallees = regionsInstallees,
        regionsVisees = regionsVisees,
        toutInstalle = offertes.values.all { it.isEmpty() } &&
            couches.all { it.aTelecharger(installes, regionsInstallees).isEmpty() },
    )
}
