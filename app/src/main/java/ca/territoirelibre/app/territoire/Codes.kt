package ca.territoirelibre.app.territoire

import androidx.annotation.StringRes
import ca.territoirelibre.app.R
import java.io.Serializable

/** Vocations du PATP. Les codes sont ceux des tuiles et les couleurs, celles de la légende du gouvernement. */
enum class Vocation(val code: Int, val couleur: Int, @param:StringRes val libelle: Int) {
    MULTIPLE(1, 0xFFFBDD7A.toInt(), R.string.vocation_multiple),
    MULTIPLE_MODULEE(2, 0xFFCFB7A6.toInt(), R.string.vocation_multiple_modulee),
    PRIORITAIRE(3, 0xFFC085DB.toInt(), R.string.vocation_prioritaire),
    SPECIFIQUE(4, 0xFFED6262.toInt(), R.string.vocation_specifique),
    PROTECTION(5, 0xFFFFAA00.toInt(), R.string.vocation_protection),
    PROTECTION_STRICTE(6, 0xFFB3C77E.toInt(), R.string.vocation_protection_stricte),
    DIFFEREE(7, 0xFF7CBDDE.toInt(), R.string.vocation_differee),
}

/** Catégories du TRQ. [code] : attribut `c` des tuiles, décrit dans `docs/DONNEES.md`. Ne jamais les renuméroter. */
enum class Categorie(val code: Int, @param:StringRes val libelle: Int) {
    ZEC(1, R.string.territoires_zec),
    POURVOIRIE(2, R.string.territoires_pourvoirie),
    RESERVE_FAUNIQUE(3, R.string.territoires_reserve_faunique),
    PARC_QUEBEC(4, R.string.categorie_parc_quebec),
    PARC_CANADA(5, R.string.categorie_parc_canada),
    PARC_REGIONAL(6, R.string.categorie_parc_regional),
    RESERVE_ECOLOGIQUE(7, R.string.categorie_reserve_ecologique),
    REFUGE_FAUNIQUE(8, R.string.categorie_refuge_faunique),
    RESERVE_NATIONALE_FAUNE(9, R.string.categorie_reserve_nationale_faune),
    REFUGE_OISEAUX(10, R.string.categorie_refuge_oiseaux),
    PARC_MARIN(11, R.string.categorie_parc_marin),
    AIRE_FAUNIQUE(12, R.string.categorie_aire_faunique),
    PETIT_LAC(13, R.string.categorie_petit_lac),
    FORET_ENSEIGNEMENT(14, R.string.categorie_foret_enseignement),
    STATION_FORESTIERE(15, R.string.categorie_station_forestiere),
    CHASSE_EXCLUSIVE(16, R.string.categorie_chasse_exclusive),
    ENTENTE_AUTOCHTONES(17, R.string.categorie_entente_autochtones);

    companion object {
        fun selonCode(code: Int?): Categorie? = entries.find { it.code == code }
    }
}

enum class Droit(val bit: Int) {
    CHASSE(1),
    PECHE(2),
    PIEGEAGE(4),
    SAUMON(8),
}

enum class Hachures { MONTANTES, DESCENDANTES, HORIZONTALES, VERTICALES, CROISEES, POINTS }

/** Catégories du TRQ réunies pour l'affichage. Les noms sont enregistrés sur l'appareil : ne pas les renommer. */
enum class GroupeTerritoires(
    val categories: List<Categorie>,
    val hachures: Hachures,
    private val surFondClair: Int,
    private val surFondFonce: Int,
    @param:StringRes val libelle: Int,
) {
    ZEC(
        listOf(Categorie.ZEC),
        Hachures.MONTANTES, 0xFF1E6B34.toInt(), 0xFF8FE0A3.toInt(), R.string.territoires_zec,
    ),
    POURVOIRIE(
        listOf(Categorie.POURVOIRIE),
        Hachures.DESCENDANTES, 0xFF8C3B12.toInt(), 0xFFFFB08A.toInt(), R.string.territoires_pourvoirie,
    ),
    RESERVE_FAUNIQUE(
        listOf(Categorie.RESERVE_FAUNIQUE),
        Hachures.HORIZONTALES, 0xFF1B4B8F.toInt(), 0xFF9DC4FF.toInt(), R.string.territoires_reserve_faunique,
    ),
    PARC(
        listOf(Categorie.PARC_QUEBEC, Categorie.PARC_CANADA, Categorie.PARC_REGIONAL, Categorie.PARC_MARIN),
        Hachures.CROISEES, 0xFF6A2C86.toInt(), 0xFFDDB0F5.toInt(), R.string.territoires_parc,
    ),
    CONSERVATION(
        listOf(
            Categorie.RESERVE_ECOLOGIQUE, Categorie.REFUGE_FAUNIQUE, Categorie.RESERVE_NATIONALE_FAUNE,
            Categorie.REFUGE_OISEAUX,
        ),
        Hachures.VERTICALES, 0xFF00666B.toInt(), 0xFF7FE0E0.toInt(), R.string.territoires_conservation,
    ),
    AUTRE(
        listOf(
            Categorie.AIRE_FAUNIQUE, Categorie.PETIT_LAC, Categorie.FORET_ENSEIGNEMENT, Categorie.STATION_FORESTIERE,
            Categorie.CHASSE_EXCLUSIVE, Categorie.ENTENTE_AUTOCHTONES,
        ),
        Hachures.POINTS, 0xFF4A4F55.toInt(), 0xFFD5DADF.toInt(), R.string.territoires_autre,
    );

    /** Valeurs de `c` dans les tuiles. */
    val codes = categories.map { it.code }

    fun couleur(fondFonce: Boolean) = if (fondFonce) surFondFonce else surFondClair
}

/**
 * Statuts réunis pour l'affichage. Aucun ne s'appelle « libre » : la carte ne sait pas si l'endroit est dans une zec ou
 * un parc, où des règles d'accès s'appliquent. Les noms sont enregistrés sur l'appareil : ne pas les renommer.
 */
enum class GroupeStatuts(val statuts: Set<Statut>, val couleur: Int, @param:StringRes val libelle: Int) {
    PUBLIC(setOf(Statut.LIBRE), 0xFF35B58A.toInt(), R.string.terres_public),
    PUBLIC_PARTICULIER(setOf(Statut.PROTEGE, Statut.ATTRIBUE), 0xFFF0B429.toInt(), R.string.terres_public_particulier),
    PRIVE(setOf(Statut.PRIVE), COULEUR_PRIVE, R.string.terres_prive),
    AUTRE_REGIME(
        setOf(Statut.FEDERAL, Statut.CATEGORIE_I, Statut.RESERVE_INDIENNE), 0xFF8A63C9.toInt(),
        R.string.terres_autre_regime,
    ),
    INDETERMINE(setOf(Statut.MIXTE, Statut.INCONNU), 0xFF80868C.toInt(), R.string.terres_indetermine),
}

/** Nul pour un plan d'eau, qui n'est pas coloré. */
internal fun groupeStatut(statut: Statut) = GroupeStatuts.entries.find { statut in it.statuts }

/** Types de propriétés municipales. Les noms sont enregistrés sur l'appareil : ne pas les renommer. */
enum class TypeMunicipal(@param:StringRes val libelle: Int) {
    PARC(R.string.municipal_parcs),
    NON_AMENAGE(R.string.municipal_non_amenages),
}

/** [code] : utilisation inscrite au rôle d'évaluation foncière (`u` dans les tuiles, voir `docs/DONNEES.md`). */
enum class UtilisationMunicipale(val code: Int, @param:StringRes val libelle: Int, val type: TypeMunicipal) {
    TERRAIN_AMUSEMENT(7421, R.string.utilisation_terrain_amusement, TypeMunicipal.PARC),
    TERRAIN_JEUX(7422, R.string.utilisation_terrain_jeux, TypeMunicipal.PARC),
    TERRAIN_SPORT(7423, R.string.utilisation_terrain_sport, TypeMunicipal.PARC),
    PARC(7610, R.string.utilisation_parc, TypeMunicipal.PARC),
    PARC_RECREATION(7611, R.string.utilisation_parc_recreation, TypeMunicipal.PARC),
    BELVEDERE(7612, R.string.utilisation_belvedere, TypeMunicipal.PARC),
    PARC_ANIMAUX(7613, R.string.utilisation_parc_animaux, TypeMunicipal.PARC),
    PARC_ORNEMENTAL(7620, R.string.utilisation_parc_ornemental, TypeMunicipal.PARC),
    JARDIN(7631, R.string.utilisation_jardin, TypeMunicipal.PARC),
    AUTRE_PARC(7639, R.string.utilisation_autre_parc, TypeMunicipal.PARC),
    TERRAIN_VAGUE(9100, R.string.utilisation_terrain_vague, TypeMunicipal.NON_AMENAGE),
    FORET(9220, R.string.utilisation_foret, TypeMunicipal.NON_AMENAGE),
}

/** Lot du cadastre du Québec. [enPartie] : la propriété n'en occupe qu'une partie. */
data class Lot(val numero: String, val enPartie: Boolean) : Serializable

/** Lit `lots` : des numéros séparés par des espaces, suivis de « P » pour une partie de lot. */
internal fun lireLots(texte: String?): List<Lot> =
    texte.orEmpty().split(' ').filter { it.isNotEmpty() }.map { Lot(it.removeSuffix("P"), it.endsWith('P')) }

/** Exemple : 3 461 856, comme sur les documents du cadastre. */
internal fun numeroLisible(numero: String) = numero.reversed().chunked(3).joinToString("\u00A0").reversed()

/** Montagne touchée sur la carte. [nom] ou [altitude], en mètres, peut manquer, mais jamais les deux. */
data class Sommet(
    val latitude: Double,
    val longitude: Double,
    val nom: String?,
    val altitude: Int?,
    /** Altitude tirée d'un modèle de terrain, à une dizaine de mètres près. */
    val approximative: Boolean,
) : Serializable

/** Propriété touchée sur la carte. Ses limites sont inconnues : le rôle ne donne que ce point. */
data class ProprieteMunicipale(
    val latitude: Double,
    val longitude: Double,
    val utilisation: UtilisationMunicipale,
    /** En mètres carrés, nulle si le rôle ne la donne pas. */
    val superficie: Int?,
    /** Nom officiel du parc, retrouvé par la distance; nul au moindre doute. Jamais écrit sur la carte. */
    val nom: String?,
    /** Premiers lots du cadastre, vide si le rôle n'en donne pas. */
    val lots: List<Lot>,
    /** Lots qui ne sont pas dans [lots]. */
    val autresLots: Int,
) : Serializable

/** Objet d'une couche facultative, touché sur la carte. [champs] : nom et valeur, dans l'ordre de la fiche. */
data class ObjetTouche(
    val couche: String,
    val classe: String,
    val couleur: Int,
    val couleurSombre: Int,
    val champs: List<Pair<String, String>>,
    val avertissement: String,
    /** Nom scientifique, vide si la couche n'en a pas. */
    val latin: String = "",
) : Serializable
