package ca.territoirelibre.app.statut

import ca.territoirelibre.app.geo.Contour
import ca.territoirelibre.app.territoire.Lieu
import ca.territoirelibre.app.territoire.Statut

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
