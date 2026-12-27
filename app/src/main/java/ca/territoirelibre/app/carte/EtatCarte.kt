package ca.territoirelibre.app.carte

import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.points.Ajout
import ca.territoirelibre.app.points.Dessin
import ca.territoirelibre.app.recherche.Resultat
import ca.territoirelibre.app.territoire.ObjetTouche
import ca.territoirelibre.app.territoire.ProprieteMunicipale
import ca.territoirelibre.app.territoire.Sommet
import java.io.Serializable

/** Ce que l'utilisateur est en train de faire sur la carte. */
sealed interface Mode : Serializable {
    data object Consultation : Mode
    data object Recherche : Mode

    /** Le prochain toucher donne la place d'un nouveau point. */
    data object Placement : Mode

    /** Le point est déjà enregistré : l'utilisateur le complète, s'il le veut. */
    data class Complement(val ajout: Ajout) : Mode

    /** [nouvelEndroit] : place choisie, pas encore enregistrée. */
    data class Deplacement(val point: Long, val nouvelEndroit: Endroit? = null) : Mode

    /** Le coin qui glisse n'est pas ici : il change à chaque mouvement du doigt. */
    data class Trace(val dessin: Dessin) : Mode
}

/** Ce dont la fiche est ouverte. */
sealed interface Selection : Serializable {
    data object Aucune : Selection

    /** [rayon] du doigt, en mètres. [cherche] : coordonnées écrites dans la recherche, et non touchées. */
    data class Place(
        val endroit: Endroit,
        val rayon: Double = 0.0,
        val objets: List<ObjetTouche> = emptyList(),
        val cherche: Boolean = false,
    ) : Selection

    data class Propriete(val propriete: ProprieteMunicipale) : Selection
    data class Montagne(val sommet: Sommet) : Selection
    data class Point(val id: Long) : Selection
    data class Zone(val id: Long) : Selection

    /** Points dont les repères se couvrent : l'utilisateur choisit dans une liste. */
    data class Superposes(val ids: List<Long>) : Selection

    /** Point que le doigt vient de déplacer. [avant], [altitude] : pour le remettre à sa place. */
    data class Deplace(val id: Long, val avant: Endroit, val altitude: Double?) : Selection

    /** Nom officiel trouvé par la recherche : un territoire est montré en entier, un autre lieu par un repère. */
    data class Nomme(val lieu: Resultat.Lieu) : Selection
}

/** Pas de liste pour un seul point. */
fun choixDePoint(ids: List<Long>) = when (ids.size) {
    0 -> Selection.Aucune
    1 -> Selection.Point(ids[0])
    else -> Selection.Superposes(ids)
}

/**
 * Une seule chose à la fois : chaque transition remplace ce qui ne va plus, sans que l'écran ait à y penser.
 * La fiche reste choisie pendant une recherche ou un travail, pour revenir ensuite.
 */
data class EtatCarte(
    val mode: Mode = Mode.Consultation,
    val selection: Selection = Selection.Aucune,
) : Serializable {
    /** Rien n'est ouvert : la carte peut suivre la position et montrer le bandeau. */
    val libre get() = mode == Mode.Consultation && selection == Selection.Aucune

    /** La carte sert à choisir une place ou à compléter un point : les fiches et les autres écrans attendent. */
    val enTravail get() = mode is Mode.Placement || mode is Mode.Deplacement || mode is Mode.Trace || mode is Mode.Complement
    val ajout get() = (mode as? Mode.Complement)?.ajout
    val dessin get() = (mode as? Mode.Trace)?.dessin
    val deplacement get() = mode as? Mode.Deplacement

    /** Point décrit par la fiche, en cours de déplacement ou tout juste ajouté. */
    val point get() = deplacement?.point ?: ajout?.point ?: (selection as? Selection.Point)?.id ?: (selection as? Selection.Deplace)?.id

    /** Ce que montre le panneau du bas de la carte, qui prend la place des boutons. */
    val bas: Serializable?
        get() = ajout ?: selection.takeIf { mode == Mode.Consultation && (it is Selection.Superposes || it is Selection.Deplace) }
    val zone get() = (selection as? Selection.Zone)?.id

    /** Repère à montrer, sauf pour un point, dont la place est dans la base de données. */
    val endroit: Endroit?
        get() = if (mode is Mode.Deplacement) {
            mode.nouvelEndroit
        } else {
            when (selection) {
                is Selection.Place -> selection.endroit
                is Selection.Propriete -> Endroit(selection.propriete.latitude, selection.propriete.longitude)
                is Selection.Montagne -> Endroit(selection.sommet.latitude, selection.sommet.longitude)
                is Selection.Nomme -> selection.lieu.takeIf { it.etendue == null }?.let { Endroit(it.latitude, it.longitude) }
                is Selection.Point, is Selection.Zone, is Selection.Superposes, is Selection.Deplace,
                Selection.Aucune,
                -> null
            }
        }

    /** Ouvre une fiche, et termine la recherche ou le travail en cours. */
    fun choisir(selection: Selection) = EtatCarte(selection = selection)

    /** Un toucher à côté du panneau du bas le ferme, sans rien ouvrir d'autre. */
    fun toucher(selection: Selection) =
        if (bas != null && selection is Selection.Place) EtatCarte() else choisir(selection)

    fun choisir(resultat: Resultat) = choisir(
        when (resultat) {
            is Resultat.Coordonnees -> Selection.Place(Endroit(resultat.latitude, resultat.longitude), cherche = true)
            is Resultat.Point -> Selection.Point(resultat.point.id)
            is Resultat.ZoneTrouvee -> Selection.Zone(resultat.zone.id)
            is Resultat.Lieu -> Selection.Nomme(resultat)
        },
    )

    fun rechercher() = copy(mode = Mode.Recherche)

    fun placer() = EtatCarte(Mode.Placement)

    fun ajouter(ajout: Ajout) = EtatCarte(Mode.Complement(ajout))

    /** Sans effet si l'utilisateur a déjà quitté cet ajout. */
    fun completer(suite: Ajout) = if (ajout?.point == suite.point) copy(mode = Mode.Complement(suite)) else this

    fun deplacer(point: Long) = copy(mode = Mode.Deplacement(point))

    /** Sans effet hors d'un déplacement. */
    fun placerIci(endroit: Endroit) = if (mode is Mode.Deplacement) copy(mode = mode.copy(nouvelEndroit = endroit)) else this

    /** Seule la fiche de la zone modifiée revient après le dessin. */
    fun dessiner(dessin: Dessin) = EtatCarte(Mode.Trace(dessin), selection.takeIf { it is Selection.Zone } ?: Selection.Aucune)

    /** Quitte la recherche ou le travail en cours, et retrouve la fiche d'avant. */
    fun terminer() = copy(mode = Mode.Consultation)

    /** Bouton de retour. Un dessin ou un déplacement demande d'abord une confirmation, ou change d'écran. */
    fun retour() = if (mode == Mode.Consultation) EtatCarte() else terminer()

    /** Sans la fiche d'un point ou d'une zone qui n'existe plus. */
    fun existant(points: Collection<Long>, zones: Collection<Long>) = when (selection) {
        is Selection.Point -> if (selection.id in points) this else copy(selection = Selection.Aucune)
        is Selection.Deplace -> if (selection.id in points) this else copy(selection = Selection.Aucune)
        is Selection.Zone -> if (selection.id in zones) this else copy(selection = Selection.Aucune)
        is Selection.Superposes -> choixDePoint(selection.ids.filter { it in points }).let { if (it == selection) this else copy(selection = it) }
        else -> this
    }
}
