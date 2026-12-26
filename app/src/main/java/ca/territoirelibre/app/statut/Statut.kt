package ca.territoirelibre.app.statut

import androidx.annotation.StringRes
import ca.territoirelibre.app.R
import ca.territoirelibre.app.carte.GroupeTerritoires
import ca.territoirelibre.app.carte.Vocation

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
private val MODES_LIBRES = setOf(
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

/** Catégories du TRQ, dans l'ordre des codes de l'attribut `c`. */
enum class Categorie(@param:StringRes val libelle: Int) {
    ZEC(R.string.territoires_zec),
    POURVOIRIE(R.string.territoires_pourvoirie),
    RESERVE_FAUNIQUE(R.string.territoires_reserve_faunique),
    PARC_QUEBEC(R.string.categorie_parc_quebec),
    PARC_CANADA(R.string.categorie_parc_canada),
    PARC_REGIONAL(R.string.categorie_parc_regional),
    RESERVE_ECOLOGIQUE(R.string.categorie_reserve_ecologique),
    REFUGE_FAUNIQUE(R.string.categorie_refuge_faunique),
    RESERVE_NATIONALE_FAUNE(R.string.categorie_reserve_nationale_faune),
    REFUGE_OISEAUX(R.string.categorie_refuge_oiseaux),
    PARC_MARIN(R.string.categorie_parc_marin),
    AIRE_FAUNIQUE(R.string.categorie_aire_faunique),
    PETIT_LAC(R.string.categorie_petit_lac),
    FORET_ENSEIGNEMENT(R.string.categorie_foret_enseignement),
    STATION_FORESTIERE(R.string.categorie_station_forestiere),
    CHASSE_EXCLUSIVE(R.string.categorie_chasse_exclusive),
    ENTENTE_AUTOCHTONES(R.string.categorie_entente_autochtones);

    companion object {
        fun selonCode(code: Int?): Categorie? = code?.let { entries.getOrNull(it - 1) }
    }
}

enum class Droit(val bit: Int) {
    CHASSE(1),
    PECHE(2),
    PIEGEAGE(4),
    SAUMON(8),
}

/** Zec, parc, réserve ou autre territoire du TRQ. [droits] est vide s'ils ne sont pas précisés. */
data class Territoire(val categorie: Categorie?, val nom: String?, val droits: Set<Droit>) {
    /** Une zec de pêche au saumon n'est pas une zec de chasse : il faut le dire partout. */
    val saumonSeulement get() = droits == setOf(Droit.SAUMON)
}

/** Vocation prévue par le PATP. [site] : vrai pour un site ponctuel, faux pour une zone. */
data class Affectation(val vocation: Vocation, val projetee: Boolean, val nom: String?, val site: Boolean)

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

/** Un lac ou une rivière garde les autres statuts, par exemple une réserve indienne ou un territoire protégé. */
private val STATUTS_REMPLACES_PAR_L_EAU =
    setOf(Statut.LIBRE, Statut.PRIVE, Statut.MIXTE, Statut.EAU, Statut.INCONNU)

/** Terrain privé : plus foncé que l'« Utilisation spécifique » de la légende. Sert aussi à la corbeille des cartes. */
internal const val COULEUR_PRIVE = 0xFFB3261E.toInt()

/** Lac ou rivière. Plus vif que le bleu de l'application, qui est aussi celui des réserves fauniques. */
internal const val COULEUR_EAU = 0xFF1F7FBF.toInt()

/** Vrai si le bandeau et la fiche parlent d'un lac ou d'une rivière : un poisson y remplace l'arbre. */
fun surEau(lieu: Lieu): Boolean =
    lieu.nomEau != null && lieu.statut in STATUTS_REMPLACES_PAR_L_EAU || lieu.statut == Statut.EAU && !lieu.limiteProche

/**
 * Couleur de l'icône du bandeau : bleu sur un lac ou une rivière, même près de la rive, rouge pour un terrain privé,
 * sinon celle de la zec, du parc ou de la réserve sur la carte, sinon celle de l'affectation. Nulle quand les données
 * ne tranchent pas, pour ne rien laisser croire de faux.
 */
fun couleurLieu(lieu: Lieu): Int? = when {
    surEau(lieu) -> COULEUR_EAU
    lieu.limiteProche -> null
    lieu.statut == Statut.PRIVE -> COULEUR_PRIVE
    lieu.statut !in STATUTS_COLORES -> null
    lieu.territoires.isNotEmpty() ->
        lieu.territoires.map { groupe(it.categorie) }.distinct().singleOrNull()?.couleur(fondFonce = false)
    lieu.statut == Statut.FEDERAL -> null
    else -> lieu.affectations.filter { !it.projetee && !it.site }.map { it.vocation }.distinct().singleOrNull()?.couleur
}

private val STATUTS_COLORES = setOf(Statut.LIBRE, Statut.PROTEGE, Statut.ATTRIBUE, Statut.FEDERAL)

private fun groupe(categorie: Categorie?): GroupeTerritoires {
    val code = categorie?.let { it.ordinal + 1 }
    return GroupeTerritoires.entries.find { code in it.codes } ?: GroupeTerritoires.AUTRE
}

/** « Zec Bessonne » se suffit, mais « ROM de Nicolet » a besoin de sa catégorie. */
internal fun nomSuffit(nom: String, categorie: String) =
    nom.substringBefore(' ').equals(categorie.substringBefore(' '), ignoreCase = true)
