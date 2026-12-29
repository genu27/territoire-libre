package ca.territoirelibre.app.carte

import ca.territoirelibre.app.donnees.MagasinTuiles
import org.maplibre.android.maps.Style
import org.maplibre.android.style.sources.CustomVectorSource

/**
 * Couche de l'application, inscrite une seule fois dans [COUCHES_CARTE].
 * [donnees] : ce dont elle dépend. Elle n'est redessinée que si cette valeur change, sinon chaque position GPS
 * redessinerait toutes les zones.
 */
internal class CoucheCarte(
    val ajouter: Style.Builder.(ContexteStyle) -> Unit,
    val donnees: (ContenuCarte) -> Any?,
    val actualiser: Style.(ContenuCarte, ContexteStyle) -> Unit,
)

/**
 * Du bas vers le haut : l'ordre compte. Celui des touchers est à part, dans [selectionSous].
 * L'orientation et le coin qui glisse n'y sont pas : ils changent trop souvent et se dessinent directement.
 */
internal val COUCHES_CARTE = listOf(
    CoucheCarte(
        ajouter = { avecStatut(it.sourceTerritoire, it.source, it.satellite, it.opacite) },
        donnees = { it.affichage },
        actualiser = { contenu, c -> appliquerStatut(contenu.affichage, c.satellite) },
    ),
    CoucheCarte(
        ajouter = { avecTerritoire(it.sourceTerritoire, it.satellite, it.opacite, it.fondFonce, it.ecran) },
        donnees = { it.affichage },
        actualiser = { contenu, c -> appliquer(contenu.affichage, c.satellite) },
    ),
    CoucheCarte(
        ajouter = { ajouterFacultatives(it) },
        donnees = { it.affichage },
        actualiser = { contenu, c -> appliquerFacultatives(contenu.affichage, c.facultatives) },
    ),
    CoucheCarte(
        ajouter = { avecSentiers(it.source, it.fondFonce) },
        donnees = { it.affichage },
        actualiser = { contenu, _ -> appliquerSentiers(contenu.affichage) },
    ),
    CoucheCarte(
        ajouter = { avecContours(it.sourceTerritoire) },
        donnees = { it.contours },
        actualiser = { contenu, _ -> montrerContours(contenu.contours) },
    ),
    CoucheCarte(
        ajouter = { avecZones(it.fondFonce) },
        donnees = { it.zones },
        actualiser = { contenu, _ -> montrerZones(contenu.zones) },
    ),
    CoucheCarte(
        ajouter = { avecMunicipal(it.sourceTerritoire) },
        donnees = { it.affichage },
        actualiser = { contenu, _ -> appliquerMunicipal(contenu.affichage) },
    ),
    CoucheCarte(
        ajouter = { avecPoints(it.fondFonce, it.ecran) },
        donnees = { it.reperes },
        actualiser = { contenu, c -> montrerPoints(contenu.reperes, c.ecran) },
    ),
    CoucheCarte(
        ajouter = { avecDessin() },
        donnees = { it.dessin },
        actualiser = { contenu, _ -> montrerDessin(contenu.dessin) },
    ),
    CoucheCarte(
        ajouter = { avecEndroit() },
        donnees = { it.endroit },
        actualiser = { contenu, _ -> montrerEndroit(contenu.endroit) },
    ),
    CoucheCarte(
        ajouter = { avecPosition(it.ecran) },
        donnees = { it.position },
        actualiser = { contenu, c -> c.position.montrer(this, contenu.position) },
    ),
)

/** Les points passent par-dessus les lignes, et les lignes par-dessus les surfaces. */
private fun Style.Builder.ajouterFacultatives(c: ContexteStyle) {
    for ((definition) in c.facultatives.sortedBy { it.definition.geometrie }) {
        val nom = "${definition.couche.id}-${c.numero}"
        val fournisseur = FournisseurFacultatif(MagasinTuiles.facultative(c.contexte, definition.couche))
        withSource(CustomVectorSource(nom, fournisseur, c.portee, definition.zoomMin, definition.zoomMax))
        avecFacultative(definition, nom, c.fondFonce, c.satellite, c.ecran)
    }
}
