package ca.territoirelibre.app.territoire

import androidx.annotation.StringRes
import ca.territoirelibre.app.R

/**
 * Statut d'un terrain. L'ordre compte : si deux polygones se chevauchent, le premier de la liste l'emporte.
 * [LIBRE] est donc le dernier.
 */
enum class Statut(@param:StringRes val libelle: Int) {
    NON_INSTALLE(R.string.statut_non_installe),
    HORS_QUEBEC(R.string.statut_hors_quebec),
    CATEGORIE_I(R.string.statut_categorie_i),
    RESERVE_INDIENNE(R.string.statut_reserve_indienne),
    FEDERAL(R.string.statut_federal),
    PRIVE(R.string.statut_prive),
    MIXTE(R.string.statut_mixte),
    ATTRIBUE(R.string.statut_attribue),
    PROTEGE(R.string.statut_protege),
    EAU(R.string.statut_eau),
    INCONNU(R.string.statut_inconnu),
    LIBRE(R.string.statut_libre),
}

/** Modes de gestion publics sans restriction connue : voir « STF » dans `docs/DONNEES.md`. */
internal val MODES_LIBRES = setOf(
    1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 12, 13, 14, 28, 48, 55, 58, 64, 65, 66, 68, 69, 70, 79, 80, 81,
)

/** [domanialite] et [mode] : attributs `d` et `m` de la couche `tenure`. */
fun statutTenure(domanialite: Int?, mode: Int?): Statut = when (domanialite) {
    1 -> when (mode) {
        96 -> Statut.CATEGORIE_I
        90, 93 -> Statut.RESERVE_INDIENNE
        91, 92, 94, 95 -> Statut.FEDERAL
        52, 99 -> Statut.EAU
        15, 40, 42, 49, 50, 53, 54, 57, 59, 89 -> Statut.PROTEGE
        30, 41, 51, 60 -> Statut.ATTRIBUE
        in MODES_LIBRES -> Statut.LIBRE
        // Le ministère peut ajouter un mode restrictif : ne jamais annoncer « libre » par défaut.
        else -> Statut.INCONNU
    }
    2 -> if (mode == 26 || mode == 36) Statut.CATEGORIE_I else Statut.PRIVE
    3 -> Statut.MIXTE
    else -> Statut.INCONNU
}

/** Zec, parc, réserve ou autre territoire du TRQ. [droits] est vide s'ils ne sont pas précisés. */
data class Territoire(val categorie: Categorie?, val nom: String?, val droits: Set<Droit>) {
    /** Une zec de pêche au saumon n'est pas une zec de chasse : il faut le dire partout. */
    val saumonSeulement get() = droits == setOf(Droit.SAUMON)
}

/** Vocation prévue par le PATP. [site] : vrai pour un site ponctuel, faux pour une zone. */
data class Affectation(val vocation: Vocation, val projetee: Boolean, val nom: String?, val site: Boolean)

/** Les codes viennent de `outils/paquets/noms.py`. */
enum class GenreMunicipalite(val code: Int, @param:StringRes val libelle: Int) {
    MUNICIPALITE(1, R.string.champ_municipalite),
    NON_ORGANISE(2, R.string.champ_non_organise),
    AUTOCHTONE(3, R.string.champ_autochtone),
}

data class Municipalite(val nom: String, val genre: GenreMunicipalite)

enum class GenreEau { ETENDUE, RIVIERE, RUISSEAU }

/** Eau à un endroit. [nom] est nul si la carte ne le donne pas. */
data class Eau(val nom: String?, val genre: GenreEau)

/** Tout ce que les données disent d'un endroit. */
data class Lieu(
    val statut: Statut,
    val territoires: List<Territoire> = emptyList(),
    val affectations: List<Affectation> = emptyList(),
    val limiteProche: Boolean = false,
    /** Plusieurs près d'une limite : la première est la plus probable. */
    val municipalites: List<Municipalite> = emptyList(),
    /** Nom du lac ou de la rivière à cet endroit. Il remplace « libre » ou « privé » : seule la rive a un tel statut. */
    val nomEau: String? = null,
    /** Ruisseau dessiné d'un simple trait. Le statut du terrain reste affiché. */
    val ruisseau: String? = null,
    /** Nom du sentier à cet endroit. Il peut traverser un terrain privé : le statut reste affiché. */
    val sentier: String? = null,
) {
    /**
     * Dans une zec ou un autre territoire, « libre » induirait en erreur : des règles d'accès s'y appliquent.
     * Tout autre statut, par exemple un terrain privé, s'affiche avec le territoire.
     */
    val statutAffiche get() = if (nomEau != null && statut in STATUTS_REMPLACES_PAR_L_EAU) null else statut.takeUnless { it == Statut.LIBRE && territoires.isNotEmpty() }
}

/** Une eau sans nom sur la carte ne s'annonce jamais « Terrain privé » : [etendue] ou [riviere] le remplace. */
fun Lieu.avecEau(eau: Eau?, etendue: String, riviere: String): Lieu = when (eau?.genre) {
    null -> this
    GenreEau.RUISSEAU -> copy(ruisseau = eau.nom)
    GenreEau.ETENDUE -> copy(nomEau = eau.nom ?: etendue.takeIf { statut == Statut.PRIVE })
    GenreEau.RIVIERE -> copy(nomEau = eau.nom ?: riviere.takeIf { statut == Statut.PRIVE })
}

/**
 * À appeler après [avecEau]. Le long d'une rivière étroite, c'est le sentier qui est sous les pieds : l'eau garde son nom,
 * mais ne remplace plus le statut. Sur un lac, le lac l'emporte.
 */
fun Lieu.avecSentier(nom: String?, eau: Eau?): Lieu =
    if (nom == null || eau?.genre == GenreEau.ETENDUE) this else copy(sentier = nom, nomEau = null, ruisseau = eau?.nom)

/** Un lac ou une rivière garde les autres statuts, par exemple une réserve indienne ou un territoire protégé. */
internal val STATUTS_REMPLACES_PAR_L_EAU =
    setOf(Statut.LIBRE, Statut.PRIVE, Statut.MIXTE, Statut.EAU, Statut.INCONNU)

/** « Zec Bessonne » se suffit, mais « ROM de Nicolet » a besoin de sa catégorie. */
internal fun nomSuffit(nom: String, categorie: String) =
    nom.substringBefore(' ').equals(categorie.substringBefore(' '), ignoreCase = true)
