package ca.territoirelibre.app.points

import androidx.annotation.StringRes
import ca.territoirelibre.app.R
import java.text.Normalizer

/**
 * Catégorie d'icônes. Sa forme la fait reconnaître sans sa couleur [argb], choisie avec elle.
 * [encre] : couleur du dessin.
 * [forme] : tracé dans un carré de 48. [x], [y] : centre du dessin, agrandi de [echelle].
 */
enum class FamilleIcones(
    @StringRes val libelle: Int,
    val argb: Int,
    val x: Float,
    val y: Float,
    val echelle: Float,
    val forme: String,
    val encre: Int = 0xFFFFFFFF.toInt(),
) {
    REPERES(
        R.string.famille_reperes, 0xFFC62828.toInt(), 24f, 19.5f, 0.96f,
        "M24,46.5L11.5,31.5A17,17 0 1 1 36.5,31.5Z",
    ),
    ACCES(
        R.string.famille_acces, 0xFF3D4A57.toInt(), 24f, 24f, 1.2f,
        "M15,5h18a10,10 0 0 1 10,10v18a10,10 0 0 1 -10,10h-18a10,10 0 0 1 -10,-10v-18a10,10 0 0 1 10,-10Z",
    ),
    EAU(
        R.string.famille_eau, 0xFF00798C.toInt(), 24f, 28f, 1f,
        "M24,1.5C29,9 42.5,18 42.5,28.5A18.5,17.5 0 0 1 5.5,28.5C5.5,18 19,9 24,1.5Z",
    ),
    PECHE(
        R.string.famille_peche, 0xFF3F4EA3.toInt(), 24f, 24f, 1.14f,
        "M4,24a20,20 0 1,0 40,0a20,20 0 1,0 -40,0Z",
    ),
    CAMPEMENT(
        R.string.famille_campement, 0xFFA85508.toInt(), 24f, 28.5f, 1.1f,
        "M24,3L44,18V40Q44,44 40,44H8Q4,44 4,40V18Z",
    ),
    CHASSE(
        R.string.famille_chasse, 0xFF7A3E1D.toInt(), 24f, 24f, 1.16f,
        "M24,2.5L43,13.3V34.7L24,45.5L5,34.7V13.3Z",
    ),
    FORET(
        R.string.famille_foret, 0xFF55751A.toInt(), 24f, 24f, 1.16f,
        "M5,5H27Q43,5 43,21V43H21Q5,43 5,27Z",
    ),
    FRUITS(
        R.string.famille_fruits, 0xFFC2286B.toInt(), 24f, 27.4f, 1.27f,
        "M24,8.6C24.5,4 28.5,1.2 35,1.2C35,4.4 34,6.6 32,8.2C40,9.6 45.5,15.5 45.5,25C45.5,37.5 35,46.5 24,46.5C13,46.5 2.5,37.5 2.5,25C2.5,12 13.5,5 24,8.6Z",
    ),
    MYCOLOGIE(
        R.string.famille_mycologie, 0xFFA68B71.toInt(), 24f, 23.5f, 1.27f,
        "M24,1.5C38,1.5 46.5,11 46.5,23.5Q46.5,32 39,32.5H38V41Q38,46.5 32.5,46.5H15.5Q10,46.5 10,41V32.5H9Q1.5,32 1.5,23.5C1.5,11 10,1.5 24,1.5Z",
    ),
    RELIEF(
        R.string.famille_relief, 0xFF5C5680.toInt(), 24f, 26.5f, 1.08f,
        "M17.5,4.5H30.5Q33,4.5 34,7L46,39.5Q47.2,43.5 43,43.5H5Q0.8,43.5 2,39.5L14,7Q15,4.5 17.5,4.5Z",
    ),
    DANGERS(
        R.string.famille_dangers, 0xFFF4B400.toInt(), 24f, 24f, 0.98f,
        "M24,1.5L46.5,24L24,46.5L1.5,24Z",
        // Du blanc sur ce jaune ne se lirait pas.
        encre = 0xFF1B1B1B.toInt(),
    ),
    SERVICES(
        R.string.famille_services, 0xFF1F2326.toInt(), 24f, 24f, 1.2f,
        "M15.5,4H32.5L44,15.5V32.5L32.5,44H15.5L4,32.5V15.5Z",
    ),
    HISTOIRE(
        R.string.famille_histoire, 0xFF7C2B58.toInt(), 24f, 22.5f, 1.12f,
        "M5,5H43V24Q43,37 24,46Q5,37 5,24Z",
    ),
    ;

    /** Vrai si le bas de la forme, et non son centre, montre l'endroit. */
    val pointue get() = this == REPERES
}

/**
 * Icône d'un point. Les noms sont enregistrés avec les points et écrits dans les fichiers GPX : ne jamais les changer.
 *
 * [dessin] : couches séparées par « | », dans un carré de 24. P : surface; V : surface vidée; T et U : la même chose
 * pour un trait, suivi de son épaisseur. Vient ensuite un tracé SVG.
 */
enum class IconePoint(
    val famille: FamilleIcones,
    @StringRes val libelle: Int,
    /** Autres mots qui la font trouver. */
    @StringRes val mots: Int,
    val dessin: String,
    /** Nom scientifique, le même dans toutes les langues, montré plus pâle après le nom. */
    val latin: String? = null,
) {
    FAVORI(
        FamilleIcones.REPERES, R.string.icone_favori, R.string.icone_favori_mots,
        "P M12,1.8L15.1,8.4L22.3,9.2L17,14.2L18.4,21.4L12,17.8L5.6,21.4L7,14.2L1.7,9.2L8.9,8.4Z",
    ),
    COUP_DE_COEUR(
        FamilleIcones.REPERES, R.string.icone_coup_de_coeur, R.string.icone_coup_de_coeur_mots,
        "P M12,21.4Q2,14 2,8.4Q2,3.4 6.8,3.4Q10.4,3.4 12,6.6Q13.6,3.4 17.2,3.4Q22,3.4 22,8.4Q22,14 12,21.4Z",
    ),
    DRAPEAU(
        FamilleIcones.REPERES, R.string.icone_drapeau, R.string.icone_drapeau_mots,
        "T2.4 M5.4,2.6V21.6|P M6.6,3.4Q11,1.6 14.4,3.8T21,4V13.4Q17.6,15.4 14.4,13.2T6.6,13Z",
    ),
    MON_VEHICULE(
        FamilleIcones.REPERES, R.string.icone_mon_vehicule, R.string.icone_mon_vehicule_mots,
        "P M1.6,16.8V11.4L3,10.6H11V5.4H16.4L19.6,10.6L22.4,11.6V16.8Z|V M12.8,7.2H15.4L17.4,10.6H12.8Z|V M3.3,17a3.3,3.3 0 1,0 6.6,0a3.3,3.3 0 1,0 -6.6,0ZM14.099999999999998,17a3.3,3.3 0 1,0 6.6,0a3.3,3.3 0 1,0 -6.6,0Z|P M4.199999999999999,17.2a2.4,2.4 0 1,0 4.8,0a2.4,2.4 0 1,0 -4.8,0Z|P M14.999999999999998,17.2a2.4,2.4 0 1,0 4.8,0a2.4,2.4 0 1,0 -4.8,0Z",
    ),
    MON_CAMP(
        FamilleIcones.REPERES, R.string.icone_mon_camp, R.string.icone_mon_camp_mots,
        "P M12,2.6L22.6,12.4H19.6V21H14.6V15H9.4V21H4.4V12.4H1.4Z",
    ),
    OBSERVATION(
        FamilleIcones.REPERES, R.string.icone_observation, R.string.icone_observation_mots,
        "P M1,12Q6,4.4 12,4.4T23,12Q18,19.6 12,19.6T1,12Z|V M7.4,12a4.6,4.6 0 1,0 9.2,0a4.6,4.6 0 1,0 -9.2,0Z|P M9.6,12a2.4,2.4 0 1,0 4.8,0a2.4,2.4 0 1,0 -4.8,0Z",
    ),
    NOTE(
        FamilleIcones.REPERES, R.string.icone_note, R.string.icone_note_mots,
        "P M15.8,2.6L21.4,8.2L8.6,21L2.4,21.6L3,15.4Z|U1.6 M13,5.4L18.6,11",
    ),
    A_VERIFIER(
        FamilleIcones.REPERES, R.string.icone_a_verifier, R.string.icone_a_verifier_mots,
        "T3.2 M7,8A5,5 0 1 1 14.4,12.2Q12,13.4 12,15.4|P M9.9,20a2.1,2.1 0 1,0 4.2,0a2.1,2.1 0 1,0 -4.2,0Z",
    ),
    VISITE(
        FamilleIcones.REPERES, R.string.icone_visite, R.string.icone_visite_mots,
        "T3.6 M3.8,12.8L9.4,18.4L20.2,6.4",
    ),
    OBJET_PERDU_OU_TROUVE(
        FamilleIcones.REPERES, R.string.icone_objet_perdu_ou_trouve, R.string.icone_objet_perdu_ou_trouve_mots,
        "T2.7 M3.8,10a6.2,6.2 0 1,0 12.4,0a6.2,6.2 0 1,0 -12.4,0Z|T3.6 M15,15L20.4,20.4",
    ),

    STATIONNEMENT(
        FamilleIcones.ACCES, R.string.icone_stationnement, R.string.icone_stationnement_mots,
        "T3.2 M8.5,20.5V4.5H13a4.6,4.6 0 0 1 0,9.2H8.5",
    ),
    BARRIERE(
        FamilleIcones.ACCES, R.string.icone_barriere, R.string.icone_barriere_mots,
        "P M3,7h18a1,1 0 0 1 1,1v3a1,1 0 0 1 -1,1h-18a1,1 0 0 1 -1,-1v-3a1,1 0 0 1 1,-1Z|U2 M7,13L10,6M12,13L15,6M17,13L20,6|P M4,12h2.6v9h-2.6Z|P M17.4,12h2.6v9h-2.6Z",
    ),
    CHAINE(
        FamilleIcones.ACCES, R.string.icone_chaine, R.string.icone_chaine_mots,
        "P M3,5h1a1,1 0 0 1 1,1v14a1,1 0 0 1 -1,1h-1a1,1 0 0 1 -1,-1v-14a1,1 0 0 1 1,-1Z|P M20,5h1a1,1 0 0 1 1,1v14a1,1 0 0 1 -1,1h-1a1,1 0 0 1 -1,-1v-14a1,1 0 0 1 1,-1Z|T1.7 M5.5,10.2a1.9,1.5 0 1,0 3.8,0a1.9,1.5 0 1,0 -3.8,0ZM9.8,12.2a2.2,1.5 0 1,0 4.4,0a2.2,1.5 0 1,0 -4.4,0ZM14.700000000000001,10.2a1.9,1.5 0 1,0 3.8,0a1.9,1.5 0 1,0 -3.8,0Z",
    ),
    PONT(
        FamilleIcones.ACCES, R.string.icone_pont, R.string.icone_pont_mots,
        "P M2,9.5H22V12.5H20.5V19H18A6,6 0 0 0 6,19H3.5V12.5H2Z|T1.6 M3,5.5H21M4,9V5.5M9.3,9V5.5M14.7,9V5.5M20,9V5.5",
    ),
    PONT_FERME_OU_EMPORTE(
        FamilleIcones.ACCES, R.string.icone_pont_ferme_ou_emporte, R.string.icone_pont_ferme_ou_emporte_mots,
        "P M2,10H9.5L8,12.4L9.8,14A6,6 0 0 0 6,19.5H3.5V13H2Z|P M22,10H14.5L13,12L14.4,14A6,6 0 0 1 18,19.5H20.5V13H22Z|T2.2 M9.5,2.5L14.5,7.5M14.5,2.5L9.5,7.5",
    ),
    PASSAGE_A_GUE(
        FamilleIcones.ACCES, R.string.icone_passage_a_gue, R.string.icone_passage_a_gue_mots,
        "P M2.5,12.5V8H9.5V4H15.5L18.5,8H21.5V12.5Z|V M11.3,5.6H14.7L16.4,8H11.3Z|T2 M2.5,16.5q2.4,-2.4 4.75,0t4.75,0t4.75,0t4.75,0|T2 M2.5,20.7q2.4,-2.4 4.75,0t4.75,0t4.75,0t4.75,0",
    ),
    DEMI_TOUR_POSSIBLE(
        FamilleIcones.ACCES, R.string.icone_demi_tour_possible, R.string.icone_demi_tour_possible_mots,
        "T2.8 M7,20.5V9.5a4.7,4.7 0 0 1 9.4,0V13|P M11.6,12.5H21.2L16.4,18.6Z",
    ),
    CUL_DE_SAC(
        FamilleIcones.ACCES, R.string.icone_cul_de_sac, R.string.icone_cul_de_sac_mots,
        "P M4.5,3.5h15a1,1 0 0 1 1,1v3.5a1,1 0 0 1 -1,1h-15a1,1 0 0 1 -1,-1v-3.5a1,1 0 0 1 1,-1Z|P M10.299999999999999,11h3.3999999999999995a0.6,0.6 0 0 1 0.6,0.6v9.3a0.6,0.6 0 0 1 -0.6,0.6h-3.3999999999999995a0.6,0.6 0 0 1 -0.6,-0.6v-9.3a0.6,0.6 0 0 1 0.6,-0.6Z",
    ),
    QUAD(
        FamilleIcones.ACCES, R.string.icone_quad, R.string.icone_quad_mots,
        "P M2.5,11.2L7,9H11L13,11L15.6,9.2L14.6,6.2H11.8V4.2H16L18,9.4L22,11.8L20.8,13A5.2,5.2 0 0 0 12.9,15.8H11.1A5.2,5.2 0 0 0 3.4,12.8Z|P M2.3,17a3.7,3.7 0 1,0 7.4,0a3.7,3.7 0 1,0 -7.4,0ZM4.7,17a1.3,1.3 0 1,0 2.6,0a1.3,1.3 0 1,0 -2.6,0Z|P M14.3,17a3.7,3.7 0 1,0 7.4,0a3.7,3.7 0 1,0 -7.4,0ZM16.7,17a1.3,1.3 0 1,0 2.6,0a1.3,1.3 0 1,0 -2.6,0Z",
    ),
    MOTONEIGE(
        FamilleIcones.ACCES, R.string.icone_motoneige, R.string.icone_motoneige_mots,
        "P M2,14L3.5,10.5H11L13.4,8.5L12.2,5.5H15.2L17,9.6L21.5,14L18,15.2H3Z|P M4.8,16.3h6.9a2.3,2.3 0 0 1 2.3,2.3v0a2.3,2.3 0 0 1 -2.3,2.3h-6.9a2.3,2.3 0 0 1 -2.3,-2.3v0a2.3,2.3 0 0 1 2.3,-2.3Z|T1.6 M17,15L18,20|T2 M14.8,20.4H20Q22,20.4 22.3,18.2",
    ),
    VELO(
        FamilleIcones.ACCES, R.string.icone_velo, R.string.icone_velo_mots,
        "T1.9 M2,15.8a3.8,3.8 0 1,0 7.6,0a3.8,3.8 0 1,0 -7.6,0ZM14.399999999999999,15.8a3.8,3.8 0 1,0 7.6,0a3.8,3.8 0 1,0 -7.6,0Z|T1.8 M5.8,15.8L9.2,9H15.6L11.6,15.8ZM8.6,7L11.6,15.8M18.2,15.8L15,6H17.6M7,6.8H10.4",
    ),
    VOIE_FERREE(
        FamilleIcones.ACCES, R.string.icone_voie_ferree, R.string.icone_voie_ferree_mots,
        "T2 M9.2,3L5,21M14.8,3L19,21|T2 M7.5,6.5H16.5M6,12H18M4,17.8H20",
    ),
    TRAVERSIER(
        FamilleIcones.ACCES, R.string.icone_traversier, R.string.icone_traversier_mots,
        "P M1.5,13.5H22.5L20,18.5H4Z|P M5.5,8.5h13v4h-13ZM7.5,9.7h2v1.6h-2ZM11,9.7h2v1.6h-2ZM14.5,9.7h2v1.6h-2Z|P M9,4.5h3.5v3.2h-3.5Z|T1.8 M2.5,21.4q2.4,-2.4 4.75,0t4.75,0t4.75,0t4.75,0",
    ),
    AERODROME(
        FamilleIcones.ACCES, R.string.icone_aerodrome, R.string.icone_aerodrome_mots,
        "P M12,1.8C13.3,1.8 13.9,3.5 13.9,5V9L22,13.6V15.8L13.9,13.5V18L16.2,19.8V21.6L12,20.4L7.8,21.6V19.8L10.1,18V13.5L2,15.8V13.6L10.1,9V5C10.1,3.5 10.7,1.8 12,1.8Z",
    ),
    HYDRAVION(
        FamilleIcones.ACCES, R.string.icone_hydravion, R.string.icone_hydravion_mots,
        "P M1.8,5.5H4.6L7,9H17Q21.4,9 21.8,11.5Q21,13.8 17,13.8H8Q5,13.5 4,10.8Z|P M9.4,5h7.3a1.1,1.1 0 0 1 1.1,1.1v0a1.1,1.1 0 0 1 -1.1,1.1h-7.3a1.1,1.1 0 0 1 -1.1,-1.1v0a1.1,1.1 0 0 1 1.1,-1.1Z|T1.6 M10.5,13.5L9.8,17.5M16,13.5L16.7,17.5M13,7V9|P M5,17H20.5Q22,17 22,18.2Q20.5,20.4 18.5,20.4H8Z",
    ),
    HELIPORT(
        FamilleIcones.ACCES, R.string.icone_heliport, R.string.icone_heliport_mots,
        "T3.2 M7,4.5V19.5M17,4.5V19.5M7,12H17",
    ),
    ESSENCE(
        FamilleIcones.ACCES, R.string.icone_essence, R.string.icone_essence_mots,
        "P M5,3h7.5a1.5,1.5 0 0 1 1.5,1.5v15.5a1.5,1.5 0 0 1 -1.5,1.5h-7.5a1.5,1.5 0 0 1 -1.5,-1.5v-15.5a1.5,1.5 0 0 1 1.5,-1.5ZM5.7,5.3h6.1v4.7h-6.1Z|T1.9 M14,12.5H15.7Q17,12.5 17,14V17.2a1.8,1.8 0 0 0 3.6,0V8.8L17.2,5.4",
    ),

    MISE_A_L_EAU(
        FamilleIcones.EAU, R.string.icone_mise_a_l_eau, R.string.icone_mise_a_l_eau_mots,
        "P M2.5,3.5H21.5L18.5,8.7H5.5Z|P M10.7,10.2H13.3V13H16.4L12,17.4L7.6,13H10.7Z|T2.1 M2.5,20.7q2.4,-2.4 4.75,0t4.75,0t4.75,0t4.75,0",
    ),
    CANOT(
        FamilleIcones.EAU, R.string.icone_canot, R.string.icone_canot_mots,
        "T1.8 M17.5,4L11.5,13|P M17,1.4Q21,2 19.6,5.8L17.2,8.6L14.6,6.8Z|P M1.5,10Q5,13 12,13T22.5,10Q22,17.4 17,17.4H7Q2,17.4 1.5,10Z|T1.9 M2.5,21q2.4,-2.4 4.75,0t4.75,0t4.75,0t4.75,0",
    ),
    PORTAGE(
        FamilleIcones.EAU, R.string.icone_portage, R.string.icone_portage_mots,
        "P M1.8,8.8Q4,2.8 12,2.8T22.2,8.8Q17,7 12,7T1.8,8.8Z|P M9.9,10.3a2.1,2.1 0 1,0 4.2,0a2.1,2.1 0 1,0 -4.2,0Z|T1.7 M12,14L7.8,12V8M12,14L16.2,12V8|T2.7 M12,14V16.5L9.4,21.2M12,16.5L14.6,21.2",
    ),
    RAPIDES(
        FamilleIcones.EAU, R.string.icone_rapides, R.string.icone_rapides_mots,
        "T2.2 M2.5,8L6,4.2L9.2,8L12.6,4.2L15.8,8L19.2,4.2L21.5,7|T2.2 M2.5,14.2L6,10.4L9.2,14.2L12.6,10.4L15.8,14.2L19.2,10.4L21.5,13.2|T2.2 M2.5,20.4L6,16.6L9.2,20.4L12.6,16.6L15.8,20.4L19.2,16.6L21.5,19.4",
    ),
    CHUTE(
        FamilleIcones.EAU, R.string.icone_chute, R.string.icone_chute_mots,
        "T2.4 M2.5,4H16Q19,4 19,7V15.5M14.4,8V15.5M9.8,8V15.5M5.2,8V15.5|T2.2 M2.5,20q2.4,-2.4 4.75,0t4.75,0t4.75,0t4.75,0",
    ),
    BARRAGE(
        FamilleIcones.EAU, R.string.icone_barrage, R.string.icone_barrage_mots,
        "P M10,3.5H14.5L18.5,20.5H10Z|T2 M1.8,7.6q1.6,-1.8 3.2,0t3.2,0M1.8,12.4q1.6,-1.8 3.2,0t3.2,0M1.8,17.2q1.6,-1.8 3.2,0t3.2,0|T2 M19.5,17.5L22.3,19.8",
    ),
    BAIGNADE(
        FamilleIcones.EAU, R.string.icone_baignade, R.string.icone_baignade_mots,
        "P M15.3,8.6a2.5,2.5 0 1,0 5,0a2.5,2.5 0 1,0 -5,0Z|T2.8 M4,13L9.8,6.8L15,13|T2 M2.5,17q2.4,-2.4 4.75,0t4.75,0t4.75,0t4.75,0|T2 M2.5,21q2.4,-2.4 4.75,0t4.75,0t4.75,0t4.75,0",
    ),
    SOURCE(
        FamilleIcones.EAU, R.string.icone_source, R.string.icone_source_mots,
        "P M12,1.8C14,5 16.8,7.8 16.8,10.7A4.8,4.8 0 0 1 7.2,10.7C7.2,7.8 10,5 12,1.8Z|T2 M7,15.8Q2.6,17 3,18.8Q5,21.6 12,21.6T21,18.8Q21.4,17 17,15.8",
    ),
    QUAI(
        FamilleIcones.EAU, R.string.icone_quai, R.string.icone_quai_mots,
        "P M2.5,8h14a0.5,0.5 0 0 1 0.5,0.5v2a0.5,0.5 0 0 1 -0.5,0.5h-14a0.5,0.5 0 0 1 -0.5,-0.5v-2a0.5,0.5 0 0 1 0.5,-0.5Z|P M4.6,5.5h0.6000000000000001a1,1 0 0 1 1,1v13.5a1,1 0 0 1 -1,1h-0.6000000000000001a1,1 0 0 1 -1,-1v-13.5a1,1 0 0 1 1,-1Z|P M13,5.5h0.6000000000000001a1,1 0 0 1 1,1v13.5a1,1 0 0 1 -1,1h-0.6000000000000001a1,1 0 0 1 -1,-1v-13.5a1,1 0 0 1 1,-1Z|T1.9 M17,16.5q1.4,-1.6 2.7,0t2.7,0M17,20.5q1.4,-1.6 2.7,0t2.7,0",
    ),
    MOUILLAGE(
        FamilleIcones.EAU, R.string.icone_mouillage, R.string.icone_mouillage_mots,
        "T2.1 M9.7,4.8a2.3,2.3 0 1,0 4.6,0a2.3,2.3 0 1,0 -4.6,0Z|T2.4 M12,7.5V20.8M7.5,11H16.5M3.5,13.5Q4.5,20.8 12,20.8T20.5,13.5",
    ),
    PHARE(
        FamilleIcones.EAU, R.string.icone_phare, R.string.icone_phare_mots,
        "P M9.6,9.2H14.4L16.6,21.5H7.4Z|U2 M7,16.8L17,13.6|P M9.8,5.2h4.4v3h-4.4Z|P M12,1.6L15.4,4.6H8.6Z|T1.8 M6.8,5.8L2.4,4.2M6.8,7.6L2.4,9.2M17.2,5.8L21.6,4.2M17.2,7.6L21.6,9.2",
    ),
    ILE(
        FamilleIcones.EAU, R.string.icone_ile, R.string.icone_ile_mots,
        "P M12,2L15.5,7H14L17,11.5H13V14H11V11.5H7L10,7H8.5Z|P M3,17.2Q6,13.2 12,13.2T21,17.2Z|T2 M2.5,20.8q2.4,-2.4 4.75,0t4.75,0t4.75,0t4.75,0",
    ),
    LAVAGE_D_EMBARCATIONS(
        FamilleIcones.EAU, R.string.icone_lavage_d_embarcations, R.string.icone_lavage_d_embarcations_mots,
        "P M2.5,14H21.5L18.5,20.5H5.5Z|P M6.5,6Q8.5,8.6 8.5,9.6a2,2 0 0 1 -4,0Q4.5,8.6 6.5,6Z|P M12,3.2600000000000007Q14.3,6.25 14.3,7.4a2.3,2.3 0 0 1 -4.6,0Q9.7,6.25 12,3.2600000000000007Z|P M17.5,6Q19.5,8.6 19.5,9.6a2,2 0 0 1 -4,0Q15.5,8.6 17.5,6Z",
    ),
    MARAIS(
        FamilleIcones.EAU, R.string.icone_marais, R.string.icone_marais_mots,
        "T1.8 M7,9V20M12.5,7V20M18,11V20|P M7,3.5h0a1.7,1.7 0 0 1 1.7,1.7v4.6a1.7,1.7 0 0 1 -1.7,1.7h0a1.7,1.7 0 0 1 -1.7,-1.7v-4.6a1.7,1.7 0 0 1 1.7,-1.7Z|P M12.5,2h0a1.7,1.7 0 0 1 1.7,1.7v4.6a1.7,1.7 0 0 1 -1.7,1.7h0a1.7,1.7 0 0 1 -1.7,-1.7v-4.6a1.7,1.7 0 0 1 1.7,-1.7Z|P M18,6h0a1.7,1.7 0 0 1 1.7,1.7v4.1a1.7,1.7 0 0 1 -1.7,1.7h0a1.7,1.7 0 0 1 -1.7,-1.7v-4.1a1.7,1.7 0 0 1 1.7,-1.7Z|T2 M2.5,20.8q2.4,-2.4 4.75,0t4.75,0t4.75,0t4.75,0",
    ),

    POISSON(
        FamilleIcones.PECHE, R.string.icone_poisson, R.string.icone_poisson_mots,
        "P M1.8,12C5,6.2 12,5.4 16.8,10.6L22,6.8C20.9,10.3 20.9,13.7 22,17.2L16.8,13.4C12,18.6 5,17.8 1.8,12ZM5.75,10.9a1.15,1.15 0 1,0 2.3,0a1.15,1.15 0 1,0 -2.3,0Z",
    ),
    BON_COIN_DE_PECHE(
        FamilleIcones.PECHE, R.string.icone_bon_coin_de_peche, R.string.icone_bon_coin_de_peche_mots,
        "T2.1 M3.5,21.5L15.5,2.8|T1.4 M15.5,2.8Q20.5,6 19.8,14|T1.7 M19.8,13.5v2.6a2.5,2.5 0 0 1-5,0V15|P M7.000000000000001,17.2a2.3,2.3 0 1,0 4.6,0a2.3,2.3 0 1,0 -4.6,0Z",
    ),
    HAMECON(
        FamilleIcones.PECHE, R.string.icone_hamecon, R.string.icone_hamecon_mots,
        "T1.9 M14.1,4.2a1.9,1.9 0 1,0 3.8,0a1.9,1.9 0 1,0 -3.8,0Z|T2.5 M16,6.5V15.8a4.8,4.8 0 0 1-9.6,0V11|P M5.2,7.5L10.6,13.2L5.2,13.4Z",
    ),
    FOSSE(
        FamilleIcones.PECHE, R.string.icone_fosse, R.string.icone_fosse_mots,
        "P M4.5,7Q9,2 15,5.6L19.5,2.8V11.2L15,8.4Q9,12 4.5,7Z|T2.4 M1.8,12.5Q5,12.5 6.5,16.5T12,21T17.5,16.5T22.2,12.5",
    ),
    FRAYERE(
        FamilleIcones.PECHE, R.string.icone_frayere, R.string.icone_frayere_mots,
        "P M3.5,8Q8.5,2.6 15,6.4L20.5,3.3V12.7L15,9.6Q8.5,13.4 3.5,8Z|P M4.2,16.5a1.8,1.8 0 1,0 3.6,0a1.8,1.8 0 1,0 -3.6,0ZM9.2,15.8a1.8,1.8 0 1,0 3.6,0a1.8,1.8 0 1,0 -3.6,0ZM14.2,16.5a1.8,1.8 0 1,0 3.6,0a1.8,1.8 0 1,0 -3.6,0ZM6.8,20.3a1.8,1.8 0 1,0 3.6,0a1.8,1.8 0 1,0 -3.6,0ZM11.799999999999999,20.3a1.8,1.8 0 1,0 3.6,0a1.8,1.8 0 1,0 -3.6,0Z",
    ),
    PECHE_BLANCHE(
        FamilleIcones.PECHE, R.string.icone_peche_blanche, R.string.icone_peche_blanche_mots,
        "T2.4 M1.8,9.5H8.5M15.5,9.5H22.2|T1.6 M12,2V13.5|P M12,2L18,4.3L12,6.6Z|P M4.5,17.4Q9,12.8 15,16L19.5,13.6V21.2L15,18.8Q9,22 4.5,17.4Z",
    ),

    TENTE(
        FamilleIcones.CAMPEMENT, R.string.icone_tente, R.string.icone_tente_mots,
        "P M12,3.5L22.5,20.5H1.5ZM12,10.5L7.2,20.5H16.8Z",
    ),
    ROULOTTE(
        FamilleIcones.CAMPEMENT, R.string.icone_roulotte, R.string.icone_roulotte_mots,
        "P M2,7Q2,5 4,5H16.5Q20,5 20,9V17H2ZM4.6,7.6h6v4.2h-6ZM13.2,7.6h4v9.4h-4Z|V M4.6,17.6a3.4,3.4 0 1,0 6.8,0a3.4,3.4 0 1,0 -6.8,0Z|P M5.6,17.6a2.4,2.4 0 1,0 4.8,0a2.4,2.4 0 1,0 -4.8,0Z|T2 M20,16H22.6",
    ),
    CHALET(
        FamilleIcones.CAMPEMENT, R.string.icone_chalet, R.string.icone_chalet_mots,
        "P M12,2.8L22.5,12H19.8V21H4.2V12H1.5ZM9.8,14h4.4v7h-4.4Z|P M16.8,3h2.6v5.5h-2.6Z",
    ),
    REFUGE(
        FamilleIcones.CAMPEMENT, R.string.icone_refuge, R.string.icone_refuge_mots,
        "T2.5 M2.2,11L12,3L21.8,11|T2.1 M4.8,13V21M4.8,18.5H19.2V21|P M6.6,15.3a1.6,1.6 0 1,0 3.2,0a1.6,1.6 0 1,0 -3.2,0Z|P M12,13.4h6.8a1.4,1.4 0 0 1 1.4,1.4v0.8000000000000003a1.4,1.4 0 0 1 -1.4,1.4h-6.8a1.4,1.4 0 0 1 -1.4,-1.4v-0.8000000000000003a1.4,1.4 0 0 1 1.4,-1.4Z",
    ),
    ABRI_SOMMAIRE(
        FamilleIcones.CAMPEMENT, R.string.icone_abri_sommaire, R.string.icone_abri_sommaire_mots,
        "P M2,9.6L20.5,3L22,6.6L3,13.4Z|T2.2 M5.5,12.5V20.5M18.8,8V20.5M2.5,20.7H21.5",
    ),
    TIPI(
        FamilleIcones.CAMPEMENT, R.string.icone_tipi, R.string.icone_tipi_mots,
        "T1.9 M9.6,2L14,9M14.4,2L10,9|P M12,5.5L20.5,21H3.5ZM12,13L9.3,21H14.7Z",
    ),
    BIVOUAC(
        FamilleIcones.CAMPEMENT, R.string.icone_bivouac, R.string.icone_bivouac_mots,
        "P M17.6,2A4.6,4.6 0 1 0 22,8.4A5,5 0 0 1 17.6,2Z|P M1.5,20.5L8.5,9.5L22,20.5ZM8.5,14.2L6,20.5H12.6Z",
    ),
    HAMAC(
        FamilleIcones.CAMPEMENT, R.string.icone_hamac, R.string.icone_hamac_mots,
        "T2.8 M3.4,3V21M20.6,3V21|P M3.5,7.5Q12,24 20.5,7.5Q12,16 3.5,7.5Z",
    ),
    FEU_DE_CAMP(
        FamilleIcones.CAMPEMENT, R.string.icone_feu_de_camp, R.string.icone_feu_de_camp_mots,
        "P M12.6,1.6Q13,5 16,7.8T17.4,13Q16.4,16.4 12,16.4T6.6,13Q6.2,10 8.8,7.8Q9.3,9.6 10.4,9.6Q10,5 12.6,1.6Z|T2.4 M4,21L20,17.6M4,17.6L20,21",
    ),
    BOIS_DE_CHAUFFAGE(
        FamilleIcones.CAMPEMENT, R.string.icone_bois_de_chauffage, R.string.icone_bois_de_chauffage_mots,
        "T2 M8.4,6.8a3.6,3.6 0 1,0 7.2,0a3.6,3.6 0 1,0 -7.2,0ZM3.8000000000000003,15.9a3.6,3.6 0 1,0 7.2,0a3.6,3.6 0 1,0 -7.2,0ZM13.000000000000002,15.9a3.6,3.6 0 1,0 7.2,0a3.6,3.6 0 1,0 -7.2,0Z|P M10.7,6.8a1.3,1.3 0 1,0 2.6,0a1.3,1.3 0 1,0 -2.6,0ZM6.1000000000000005,15.9a1.3,1.3 0 1,0 2.6,0a1.3,1.3 0 1,0 -2.6,0ZM15.3,15.9a1.3,1.3 0 1,0 2.6,0a1.3,1.3 0 1,0 -2.6,0Z",
    ),
    EAU_POTABLE(
        FamilleIcones.CAMPEMENT, R.string.icone_eau_potable, R.string.icone_eau_potable_mots,
        "P M2.5,8H9.7V6H7V3.6H15V6H12.3V8H14Q19.5,8 19.5,13.6H15.6Q15.6,12.4 14,12.4H2.5Z|P M17.5,15.64Q19.7,18.5 19.7,19.6a2.2,2.2 0 0 1 -4.4,0Q15.3,18.5 17.5,15.64Z",
    ),
    TOILETTE_SECHE(
        FamilleIcones.CAMPEMENT, R.string.icone_toilette_seche, R.string.icone_toilette_seche_mots,
        "P M4,7.5L12,2.8L20,7.5V9H18.5V21.5H5.5V9H4ZM13.4,9.6A3.1,3.1 0 1 0 13.4,15.4A3.8,3.8 0 0 1 13.4,9.6Z",
    ),
    TABLE_A_PIQUE_NIQUE(
        FamilleIcones.CAMPEMENT, R.string.icone_table_a_pique_nique, R.string.icone_table_a_pique_nique_mots,
        "T2.5 M5,6H19M2,12.5H22|T2.3 M8.8,6L5,20M15.2,6L19,20",
    ),
    NOURRITURE_SUSPENDUE(
        FamilleIcones.CAMPEMENT, R.string.icone_nourriture_suspendue, R.string.icone_nourriture_suspendue_mots,
        "T2.8 M4,3V21.5|T2.2 M4,4H21|T1.6 M14.5,4V9|P M12.8,8.5H16.2Q20.8,13 20.2,17Q19.6,21 14.5,21T8.8,17Q8.2,13 12.8,8.5Z",
    ),

    ORIGNAL(
        FamilleIcones.CHASSE, R.string.icone_orignal, R.string.icone_orignal_mots,
        "P M9.6,12Q4.6,12.4 2.6,8.8L1,2.8L4,5L5,1.6L6.8,5L9,2.8L8.8,7Q9,8.8 11,9.4Z|P M14.4,12Q19.4,12.4 21.4,8.8L23,2.8L20,5L19,1.6L17.2,5L15,2.8L15.2,7Q15,8.8 13,9.4Z|P M8.6,10H15.4L14.8,16Q15.4,22.4 12,22.4T9.2,16Z",
    ),
    CERF(
        FamilleIcones.CHASSE, R.string.icone_cerf, R.string.icone_cerf_mots,
        "T1.8 M10.2,11Q4.6,9.4 5,2.4M5,6.4L2,4.4M7,9L9,3.8|T1.8 M13.8,11Q19.4,9.4 19,2.4M19,6.4L22,4.4M17,9L15,3.8|P M9.5,11L4.4,11.6Q6,15 9.8,14.4Z|P M14.5,11L19.6,11.6Q18,15 14.2,14.4Z|P M8.8,10.4H15.2L14.2,17Q14,21.6 12,21.6T9.8,17Z",
    ),
    OURS(
        FamilleIcones.CHASSE, R.string.icone_ours, R.string.icone_ours_mots,
        "P M2.1999999999999997,6.6a3.4,3.4 0 1,0 6.8,0a3.4,3.4 0 1,0 -6.8,0Z|P M14.999999999999998,6.6a3.4,3.4 0 1,0 6.8,0a3.4,3.4 0 1,0 -6.8,0Z|P M3.5999999999999996,12.8a8.4,8.4 0 1,0 16.8,0a8.4,8.4 0 1,0 -16.8,0Z|V M7.3999999999999995,11a1.2,1.2 0 1,0 2.4,0a1.2,1.2 0 1,0 -2.4,0Z|V M14.200000000000001,11a1.2,1.2 0 1,0 2.4,0a1.2,1.2 0 1,0 -2.4,0Z|V M8.1,16.4a3.9,3 0 1,0 7.8,0a3.9,3 0 1,0 -7.8,0Z|P M10.1,15.4a1.9,1.3 0 1,0 3.8,0a1.9,1.3 0 1,0 -3.8,0Z",
    ),
    LOUP_OU_COYOTE(
        FamilleIcones.CHASSE, R.string.icone_loup_ou_coyote, R.string.icone_loup_ou_coyote_mots,
        "P M3.6,1.8L9,6.5H15L20.4,1.8L21,11.5L16.6,16L13.8,21.8H10.2L7.4,16L3,11.5Z|V M6.6,10.4L10.6,12.8L7.6,13.2Z|V M17.4,10.4L13.4,12.8L16.4,13.2Z|V M10.6,18.6H13.4L12,20.4Z",
    ),
    LIEVRE(
        FamilleIcones.CHASSE, R.string.icone_lievre, R.string.icone_lievre_mots,
        "P M6.700000000000001,6.6a2.1,5.2 0 1,0 4.2,0a2.1,5.2 0 1,0 -4.2,0Z|P M13.1,6.6a2.1,5.2 0 1,0 4.2,0a2.1,5.2 0 1,0 -4.2,0Z|P M6,15.6a6,6 0 1,0 12,0a6,6 0 1,0 -12,0Z|V M8.6,14.6a1,1 0 1,0 2,0a1,1 0 1,0 -2,0Z|V M13.4,14.6a1,1 0 1,0 2,0a1,1 0 1,0 -2,0Z|V M10.9,17H13.1L12,18.5Z",
    ),
    GELINOTTE(
        FamilleIcones.CHASSE, R.string.icone_gelinotte, R.string.icone_gelinotte_mots,
        "P M1.8,8.2L4,6.6L4.6,2.8L6.4,4.8Q9.6,5.4 10.4,9Q14,8.4 17,10.4L22.4,6L22.6,14.6Q18,18.8 12.5,18.4Q6,17.6 5.6,9.6Z|V M5.699999999999999,7.2a0.9,0.9 0 1,0 1.8,0a0.9,0.9 0 1,0 -1.8,0Z|T1.7 M10.8,18V21.6M14.4,18V21.6",
    ),
    DINDON_SAUVAGE(
        FamilleIcones.CHASSE, R.string.icone_dindon_sauvage, R.string.icone_dindon_sauvage_mots,
        "P M1.4,14.6A10.6,11.6 0 0 1 22.6,14.6L17,18H7Z|U1.4 M12,15L4.2,7.6M12,15L8.6,3M12,15L15.4,3M12,15L19.8,7.6|V M5.6,16a6.4,6.4 0 1,0 12.8,0a6.4,6.4 0 1,0 -12.8,0Z|V M8.6,9.4a3.4,3.4 0 1,0 6.8,0a3.4,3.4 0 1,0 -6.8,0Z|P M7,16.8a5,5 0 1,0 10,0a5,5 0 1,0 -10,0Z|P M9.8,9.2a2.2,2.2 0 1,0 4.4,0a2.2,2.2 0 1,0 -4.4,0Z|P M10.8,9.2h2.4v5h-2.4Z|V M12,9.4L13.4,11.6H10.6Z",
    ),
    SAUVAGINE(
        FamilleIcones.CHASSE, R.string.icone_sauvagine, R.string.icone_sauvagine_mots,
        "P M1.8,8.6L4.6,7.4A3.8,3.8 0 0 1 12,7.8Q12,10 11,11.4Q16,12.6 22,9Q22.2,18 14.5,18H10Q5.2,18 5.2,14.2Q5.2,12.4 6.6,11Q5,10.4 4.6,9.6Z|V M7.199999999999999,7.4a1,1 0 1,0 2,0a1,1 0 1,0 -2,0Z|T1.9 M2.5,21.2q2.4,-2.4 4.75,0t4.75,0t4.75,0t4.75,0",
    ),
    CASTOR(
        FamilleIcones.CHASSE, R.string.icone_castor, R.string.icone_castor_mots,
        "P M1.8,13Q2.2,8.6 6,8Q13,5 16.4,11.4Q17.6,15 16.6,19H5.4Q5.8,16.8 4.4,16Q1.8,15.4 1.8,13Z|V M4.8,11.4a1,1 0 1,0 2,0a1,1 0 1,0 -2,0Z|P M17.4,14.6Q23,13.6 23,17.4Q22.6,20.8 17.2,19Z",
    ),
    OISEAUX(
        FamilleIcones.CHASSE, R.string.icone_oiseaux, R.string.icone_oiseaux_mots,
        "P M1.6,8.4L5.2,6.4A4,4 0 0 1 12.6,6.6Q19,8.6 22.4,18.4L16.4,15.6Q14.4,17.6 11,17.2Q5.2,16 5,9.8Z|V M7.6,6.8a1,1 0 1,0 2,0a1,1 0 1,0 -2,0Z|U1.5 M10,11Q13,13.6 16.6,13.4|T1.6 M10.4,17V20.4M13.4,17V20.4|T2.1 M3,21H21",
    ),
    PISTES_A_COUSSINETS(
        FamilleIcones.CHASSE, R.string.icone_pistes_a_coussinets, R.string.icone_pistes_a_coussinets_mots,
        "P M12,11.2Q16,11.2 17.8,15.6Q18.8,20.4 15,20.4Q12,19.2 9,20.4Q5.2,20.4 6.2,15.6Q8,11.2 12,11.2Z|P M2.5999999999999996,10.8a2,2.6 0 1,0 4,0a2,2.6 0 1,0 -4,0Z|P M6.9,6a2.1,2.9 0 1,0 4.2,0a2.1,2.9 0 1,0 -4.2,0Z|P M12.9,6a2.1,2.9 0 1,0 4.2,0a2.1,2.9 0 1,0 -4.2,0Z|P M17.4,10.8a2,2.6 0 1,0 4,0a2,2.6 0 1,0 -4,0Z",
    ),
    PISTES_A_SABOTS(
        FamilleIcones.CHASSE, R.string.icone_pistes_a_sabots, R.string.icone_pistes_a_sabots_mots,
        "P M10.8,2.6Q4.6,8 5,15.4Q5.6,20.6 9,20.6Q11.4,19.6 11,14Z|P M13.2,2.6Q19.4,8 19,15.4Q18.4,20.6 15,20.6Q12.6,19.6 13,14Z",
    ),
    FROTTAGE(
        FamilleIcones.CHASSE, R.string.icone_frottage, R.string.icone_frottage_mots,
        "P M8.3,1.5h7.4a0.8,0.8 0 0 1 0.8,0.8v19.4a0.8,0.8 0 0 1 -0.8,0.8h-7.4a0.8,0.8 0 0 1 -0.8,-0.8v-19.4a0.8,0.8 0 0 1 0.8,-0.8Z|U1.8 M9,8.2L15,6M9,12.2L15,10M9,16.2L15,14|T1.8 M4,5.5V9M4,13V16.5M20,5.5V9M20,13V16.5",
    ),
    COUCHE(
        FamilleIcones.CHASSE, R.string.icone_couche, R.string.icone_couche_mots,
        "T2.2 M2.4000000000000004,16.6a9.6,4.4 0 1,0 19.2,0a9.6,4.4 0 1,0 -19.2,0Z|P M6.6,16.6a5.4,1.9 0 1,0 10.8,0a5.4,1.9 0 1,0 -10.8,0Z|T1.9 M6,9.5L4,4.5M10.4,8.6L9.8,3M13.8,8.6L15.2,3M18,9.5L20.6,4.5",
    ),
    MIRADOR(
        FamilleIcones.CHASSE, R.string.icone_mirador, R.string.icone_mirador_mots,
        "P M4,6.4L12,1.8L20,6.4Z|P M5.5,7h13v6.6h-13ZM8,8.6h8v2.6h-8Z|T2.1 M7.6,13.5L4.8,21.6M16.4,13.5L19.2,21.6M6.4,17.8H17.6",
    ),
    CACHE_AU_SOL(
        FamilleIcones.CHASSE, R.string.icone_cache_au_sol, R.string.icone_cache_au_sol_mots,
        "P M5,4.6H19L22.2,20.8H1.8ZM7,8.4h10a0.6,0.6 0 0 1 0.6,0.6v2.5999999999999996a0.6,0.6 0 0 1 -0.6,0.6h-10a0.6,0.6 0 0 1 -0.6,-0.6v-2.5999999999999996a0.6,0.6 0 0 1 0.6,-0.6Z|U1.7 M12,15V21|T1.8 M1.6,16.4L0.8,12M22.4,16.4L23.2,12",
    ),
    CHASSEUR_A_L_AFFUT(
        FamilleIcones.CHASSE, R.string.icone_chasseur_a_l_affut, R.string.icone_chasseur_a_l_affut_mots,
        "P M2.6,1h18.8a1.6,1.6 0 0 1 1.6,1.6v18.8a1.6,1.6 0 0 1 -1.6,1.6h-18.8a1.6,1.6 0 0 1 -1.6,-1.6v-18.8a1.6,1.6 0 0 1 1.6,-1.6Z|V M4.4,7.4Q4.6,3.2 8.4,3.2Q11.8,3.2 12.2,6.2H14.6V7.4Z|V M5.4,8.4H12Q12,12.6 8.7,12.6T5.4,8.4Z|V M3,21.4V17.4Q3,13.6 7.6,13.6Q10.4,13.6 11.8,16L15.2,13.4L17,15.6L12.4,19.6V21.4Z|T3.6 M7.4,12.6L10.6,11.4H21|U1.7 M10,11.4H21|V M5.8,12.2L11,10.4V12.6L6.6,14.8Z",
    ),
    CAMERA_DE_CHASSE(
        FamilleIcones.CHASSE, R.string.icone_camera_de_chasse, R.string.icone_camera_de_chasse_mots,
        "P M7,2.5h10a2,2 0 0 1 2,2v15a2,2 0 0 1 -2,2h-10a2,2 0 0 1 -2,-2v-15a2,2 0 0 1 2,-2ZM8,14.2a4,4 0 1,0 8,0a4,4 0 1,0 -8,0ZM7.800000000000001,6.6a1,1 0 1,0 2,0a1,1 0 1,0 -2,0ZM11,6.6a1,1 0 1,0 2,0a1,1 0 1,0 -2,0ZM14.2,6.6a1,1 0 1,0 2,0a1,1 0 1,0 -2,0Z|P M10,14.2a2,2 0 1,0 4,0a2,2 0 1,0 -4,0Z|T2.4 M1.8,11H5M19,11H22.2",
    ),
    SALINE(
        FamilleIcones.CHASSE, R.string.icone_saline, R.string.icone_saline_mots,
        "P M12,2.2L20.8,6.8L12,11.4L3.2,6.8Z|P M2.6,8.9L11,13.2V21.8L2.6,17.4Z|P M21.4,8.9L13,13.2V21.8L21.4,17.4Z",
    ),
    CHAMP_DE_TIR(
        FamilleIcones.CHASSE, R.string.icone_champ_de_tir, R.string.icone_champ_de_tir_mots,
        "T2.1 M5.2,12a6.8,6.8 0 1,0 13.6,0a6.8,6.8 0 1,0 -13.6,0Z|T2.1 M12,1.8V8M12,16V22.2M1.8,12H8M16,12H22.2|P M10.5,12a1.5,1.5 0 1,0 3,0a1.5,1.5 0 1,0 -3,0Z",
    ),
    PIEGE(
        FamilleIcones.CHASSE, R.string.icone_piege, R.string.icone_piege_mots,
        "P M1.5999999999999996,12a10.4,10.4 0 1,0 20.8,0a10.4,10.4 0 1,0 -20.8,0ZM12.00,7.60L14.35,4.77L14.59,8.44L18.15,7.53L16.18,10.64L19.60,12.00L16.18,13.36L18.15,16.47L14.59,15.56L14.35,19.23L12.00,16.40L9.65,19.23L9.41,15.56L5.85,16.47L7.82,13.36L4.40,12.00L7.82,10.64L5.85,7.53L9.41,8.44L9.65,4.77Z|P M9.7,12a2.3,2.3 0 1,0 4.6,0a2.3,2.3 0 1,0 -4.6,0Z",
    ),
    ENREGISTREMENT_DU_GIBIER(
        FamilleIcones.CHASSE, R.string.icone_enregistrement_du_gibier, R.string.icone_enregistrement_du_gibier_mots,
        "P M1.8,12L9,4.5H20Q22,4.5 22,6.5V17.5Q22,19.5 20,19.5H9ZM6,12a1.6,1.6 0 1,0 3.2,0a1.6,1.6 0 1,0 -3.2,0Z|U2.1 M12,12.2L14.6,14.8L19,9.2",
    ),

    CONIFERE(
        FamilleIcones.FORET, R.string.icone_conifere, R.string.icone_conifere_mots,
        "P M12,2L17.2,9.5H14.9L19.5,16.5H13.4V21.5H10.6V16.5H4.5L9.1,9.5H6.8Z",
    ),
    ARBRE_REMARQUABLE(
        FamilleIcones.FORET, R.string.icone_arbre_remarquable, R.string.icone_arbre_remarquable_mots,
        "P M2.6000000000000005,10.4a4.8,4.8 0 1,0 9.6,0a4.8,4.8 0 1,0 -9.6,0Z|P M11.8,10.4a4.8,4.8 0 1,0 9.6,0a4.8,4.8 0 1,0 -9.6,0Z|P M7,6.8a5,5 0 1,0 10,0a5,5 0 1,0 -10,0Z|P M10.6,11H13.4V18.6L16,21.8H8L10.6,18.6Z",
    ),
    ERABLIERE(
        FamilleIcones.FORET, R.string.icone_erabliere, R.string.icone_erabliere_mots,
        "P M12,1.5L14,5.4L16.6,4.2L15.9,9.4L18.6,7.2L19.3,8.8L22.5,8.4L21.2,12L22.6,13.3L16.8,16.6L17.3,18.6L12.8,17.9V22.5H11.2V17.9L6.7,18.6L7.2,16.6L1.4,13.3L2.8,12L1.5,8.4L4.7,8.8L5.4,7.2L8.1,9.4L7.4,4.2L10,5.4Z",
    ),
    EAU_D_ERABLE(
        FamilleIcones.FORET, R.string.icone_eau_d_erable, R.string.icone_eau_d_erable_mots,
        "T1.9 M5.6,9.5Q12,-2.5 18.4,9.5|P M4.4,9.5H19.6L17.8,21.5H6.2Z|V M12,12.079999999999998Q14.4,15.2 14.4,16.4a2.4,2.4 0 0 1 -4.8,0Q9.6,15.2 12,12.079999999999998Z",
    ),
    TETES_DE_VIOLON(
        FamilleIcones.FORET, R.string.icone_tetes_de_violon, R.string.icone_tetes_de_violon_mots,
        "T2.7 M8,22Q17.5,18.5 18.4,10.4A6.6,6.6 0 1 0 6,12.2A4.4,4.4 0 0 0 14,10.6A2.4,2.4 0 0 0 10.2,9.4|P M12.6,19.4Q17.4,17.6 20.6,20.8Q16.4,23 12.6,19.4Z",
    ),
    VIEUX_VERGER(
        FamilleIcones.FORET, R.string.icone_vieux_verger, R.string.icone_vieux_verger_mots,
        "P M12,7.4Q8.4,5 5.2,7.4Q2.2,10.4 3.8,15.6Q5.6,21.6 9.4,21.6Q11,20.8 12,20.8T14.6,21.6Q18.4,21.6 20.2,15.6Q21.8,10.4 18.8,7.4Q15.6,5 12,7.4Z|T1.9 M12,7Q12,3.6 14.8,2",
    ),
    NOIX_ET_GLANDS(
        FamilleIcones.FORET, R.string.icone_noix_et_glands, R.string.icone_noix_et_glands_mots,
        "T2 M12,4.5V1.8|P M3.8,10.4Q4,4 12,4T20.2,10.4Z|P M5.4,12H18.6Q18.6,18.6 12,22Q5.4,18.6 5.4,12Z",
    ),
    FLEUR_OU_PLANTE(
        FamilleIcones.FORET, R.string.icone_fleur_ou_plante, R.string.icone_fleur_ou_plante_mots,
        "P M9.1,4.6a2.9,2.9 0 1,0 5.8,0a2.9,2.9 0 1,0 -5.8,0Z|P M13.28,7.64a2.9,2.9 0 1,0 5.8,0a2.9,2.9 0 1,0 -5.8,0Z|P M11.69,12.56a2.9,2.9 0 1,0 5.8,0a2.9,2.9 0 1,0 -5.8,0Z|P M6.51,12.56a2.9,2.9 0 1,0 5.8,0a2.9,2.9 0 1,0 -5.8,0Z|P M4.92,7.64a2.9,2.9 0 1,0 5.8,0a2.9,2.9 0 1,0 -5.8,0Z|V M9.8,9a2.2,2.2 0 1,0 4.4,0a2.2,2.2 0 1,0 -4.4,0Z|T2 M12,16V22|P M12,21.4Q12.4,17.4 18.4,17.4Q17.4,21.6 12,21.4Z",
    ),
    COUPE_FORESTIERE(
        FamilleIcones.FORET, R.string.icone_coupe_forestiere, R.string.icone_coupe_forestiere_mots,
        "P M5.5,8V17.6L2,21.5H9L12,19.4L15,21.5H22L18.5,17.6V8Z|P M5.5,7a6.5,3.6 0 1,0 13,0a6.5,3.6 0 1,0 -13,0Z|V M7.4,7a4.6,2.1 0 1,0 9.2,0a4.6,2.1 0 1,0 -9.2,0Z|P M9.6,7a2.4,0.9 0 1,0 4.8,0a2.4,0.9 0 1,0 -4.8,0Z",
    ),
    BRULIS(
        FamilleIcones.FORET, R.string.icone_brulis, R.string.icone_brulis_mots,
        "T2.3 M12,14V2.5M12,11L6.6,6.4M12,7.6L16.6,3.6M12,13.4L18.4,8.6|P M12,12.6Q13.4,14.4 14.6,15.6Q15.4,14.8 15.4,13.6Q18.4,16 17.6,19Q16.6,22 12,22T6.4,19Q5.8,16.4 8.2,14.4Q8.8,15.8 9.8,15.8Q10.2,13.8 12,12.6Z",
    ),
    CLAIRIERE(
        FamilleIcones.FORET, R.string.icone_clairiere, R.string.icone_clairiere_mots,
        "P M5,6L8,11H6.8L9,15.5H6V18H4V15.5H1L3.2,11H2Z|P M19,6L22,11H20.8L23,15.5H20V18H18V15.5H15L17.2,11H16Z|P M9.4,5.8a2.6,2.6 0 1,0 5.2,0a2.6,2.6 0 1,0 -5.2,0Z|T2.1 M2,20.8H22",
    ),
    PETITS_FRUITS(
        FamilleIcones.FRUITS, R.string.icone_petits_fruits, R.string.icone_petits_fruits_mots,
        "T1.5 M12.4,3Q8.4,6 7,11M12.4,3Q15.6,7 16.6,12|P M12.8,4.4Q15.4,.8 21.4,2.4Q19.4,7.6 12.8,4.4Z|V M1.1,15.4a5.9,5.9 0 1,0 11.8,0a5.9,5.9 0 1,0 -11.8,0Z|P M1.8,15.4a5.2,5.2 0 1,0 10.4,0a5.2,5.2 0 1,0 -10.4,0Z|V M10.3,16.8a6.3,6.3 0 1,0 12.6,0a6.3,6.3 0 1,0 -12.6,0Z|P M11,16.8a5.6,5.6 0 1,0 11.2,0a5.6,5.6 0 1,0 -11.2,0Z|V M5.7,17.6a1.3,1.3 0 1,0 2.6,0a1.3,1.3 0 1,0 -2.6,0Z|V M15.2,19.2a1.4,1.4 0 1,0 2.8,0a1.4,1.4 0 1,0 -2.8,0Z",
    ),
    BLEUETS(
        FamilleIcones.FRUITS, R.string.icone_bleuets, R.string.icone_bleuets_mots,
        "V M6.3,7a5.7,5.7 0 1,0 11.4,0a5.7,5.7 0 1,0 -11.4,0Z|P M7,7a5,5 0 1,0 10,0a5,5 0 1,0 -10,0Z|V M12,4.4L12.9,6.1L14.6,6.6L13.2,7.9L13.5,9.6L12,8.7L10.5,9.6L10.8,7.9L9.4,6.6L11.1,6.1Z|V M1.2999999999999998,16a5.7,5.7 0 1,0 11.4,0a5.7,5.7 0 1,0 -11.4,0Z|P M2,16a5,5 0 1,0 10,0a5,5 0 1,0 -10,0Z|V M7,13.4L7.9,15.1L9.6,15.6L8.2,16.9L8.5,18.6L7,17.7L5.5,18.6L5.8,16.9L4.4,15.6L6.1,15.1Z|V M11.3,16a5.7,5.7 0 1,0 11.4,0a5.7,5.7 0 1,0 -11.4,0Z|P M12,16a5,5 0 1,0 10,0a5,5 0 1,0 -10,0Z|V M17,13.4L17.9,15.1L19.6,15.6L18.2,16.9L18.5,18.6L17,17.7L15.5,18.6L15.8,16.9L14.4,15.6L16.1,15.1Z",
        latin = "Vaccinium spp.",
    ),
    FRAMBOISES(
        FamilleIcones.FRUITS, R.string.icone_framboises, R.string.icone_framboises_mots,
        "P M4.65,10a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM8.45,10a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM12.15,10a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM15.850000000000001,10a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM6.449999999999999,13.6a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM10.25,13.6a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM14.05,13.6a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM8.25,17.1a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM12.25,17.1a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM10.25,20.4a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0Z|P M12,7.8L5,7L8.8,5.2L7.4,2L12,4.4L16.6,2L15.2,5.2L19,7Z",
        latin = "Rubus idaeus",
    ),
    FRAISES_DES_CHAMPS(
        FamilleIcones.FRUITS, R.string.icone_fraises_des_champs, R.string.icone_fraises_des_champs_mots,
        "P M12,22.6Q3,16.4 3,10.8Q3,6.6 7,6.6Q9.8,6.6 12,8.2Q14.2,6.6 17,6.6Q21,6.6 21,10.8Q21,16.4 12,22.6Z|V M12,9.6L4.4,7.6L8,4.8L6.6,1L12,3L17.4,1L16,4.8L19.6,7.6Z|P M12,8L6.4,6.8L9.4,4.8L8.4,2.2L12,3.8L15.6,2.2L14.6,4.8L17.6,6.8Z|V M6.2,12a0.8,1.1 0 1,0 1.6,0a0.8,1.1 0 1,0 -1.6,0ZM11.2,12.6a0.8,1.1 0 1,0 1.6,0a0.8,1.1 0 1,0 -1.6,0ZM16.2,12a0.8,1.1 0 1,0 1.6,0a0.8,1.1 0 1,0 -1.6,0ZM8.6,16a0.8,1.1 0 1,0 1.6,0a0.8,1.1 0 1,0 -1.6,0ZM13.8,16a0.8,1.1 0 1,0 1.6,0a0.8,1.1 0 1,0 -1.6,0ZM11.3,19.2a0.7,1 0 1,0 1.4,0a0.7,1 0 1,0 -1.4,0Z",
        latin = "Fragaria spp.",
    ),
    MURES(
        FamilleIcones.FRUITS, R.string.icone_mures, R.string.icone_mures_mots,
        "T1.5 M12,5.4V1.4|P M12,6.8L5.4,6.6L8.8,4.8L12,3.8L15.2,4.8L18.6,6.6Z|P M5.75,9.2a2.05,2.05 0 1,0 4.1,0a2.05,2.05 0 1,0 -4.1,0ZM9.95,9.2a2.05,2.05 0 1,0 4.1,0a2.05,2.05 0 1,0 -4.1,0ZM14.15,9.2a2.05,2.05 0 1,0 4.1,0a2.05,2.05 0 1,0 -4.1,0ZM3.85,13a2.05,2.05 0 1,0 4.1,0a2.05,2.05 0 1,0 -4.1,0ZM7.9,13a2.05,2.05 0 1,0 4.1,0a2.05,2.05 0 1,0 -4.1,0ZM12,13a2.05,2.05 0 1,0 4.1,0a2.05,2.05 0 1,0 -4.1,0ZM16.05,13a2.05,2.05 0 1,0 4.1,0a2.05,2.05 0 1,0 -4.1,0ZM5.75,16.8a2.05,2.05 0 1,0 4.1,0a2.05,2.05 0 1,0 -4.1,0ZM9.95,16.8a2.05,2.05 0 1,0 4.1,0a2.05,2.05 0 1,0 -4.1,0ZM14.15,16.8a2.05,2.05 0 1,0 4.1,0a2.05,2.05 0 1,0 -4.1,0ZM7.9,20.5a2.05,2.05 0 1,0 4.1,0a2.05,2.05 0 1,0 -4.1,0ZM12,20.5a2.05,2.05 0 1,0 4.1,0a2.05,2.05 0 1,0 -4.1,0Z",
        latin = "Rubus spp.",
    ),
    AMELANCHES(
        FamilleIcones.FRUITS, R.string.icone_amelanches, R.string.icone_amelanches_mots,
        "T1.3 M12,1.4V9M12,3.4Q6,4.6 5.6,9M12,3.4Q18,4.6 18.4,9|V M0.8,12.4a4.6,4.6 0 1,0 9.2,0a4.6,4.6 0 1,0 -9.2,0Z|P M1.5,12.4a3.9,3.9 0 1,0 7.8,0a3.9,3.9 0 1,0 -7.8,0Z|V M14,12.4a4.6,4.6 0 1,0 9.2,0a4.6,4.6 0 1,0 -9.2,0Z|P M14.7,12.4a3.9,3.9 0 1,0 7.8,0a3.9,3.9 0 1,0 -7.8,0Z|V M6.6,16.6a5.4,5.4 0 1,0 10.8,0a5.4,5.4 0 1,0 -10.8,0Z|P M7.3,16.6a4.7,4.7 0 1,0 9.4,0a4.7,4.7 0 1,0 -9.4,0Z|V M5.4,12L5.93,13.27L7.3,13.38L6.26,14.28L6.58,15.62L5.4,14.9L4.22,15.62L4.54,14.28L3.5,13.38L4.87,13.27Z|V M18.6,12L19.13,13.27L20.5,13.38L19.46,14.28L19.78,15.62L18.6,14.9L17.42,15.62L17.74,14.28L16.7,13.38L18.07,13.27Z|V M12,16.4L12.63,17.93L14.28,18.06L13.03,19.13L13.41,20.74L12,19.88L10.59,20.74L10.97,19.13L9.72,18.06L11.37,17.93Z",
        latin = "Amelanchier spp.",
    ),
    CERISES_A_GRAPPES(
        FamilleIcones.FRUITS, R.string.icone_cerises_a_grappes, R.string.icone_cerises_a_grappes_mots,
        "T1.3 M12,1V20M12,4L8,6M12,4L16,6M12,9L7.4,11M12,9L16.6,11M12,14L8.4,16M12,14L15.6,16|P M4.9,6.2a2.3,2.3 0 1,0 4.6,0a2.3,2.3 0 1,0 -4.6,0ZM14.5,6.2a2.3,2.3 0 1,0 4.6,0a2.3,2.3 0 1,0 -4.6,0ZM4.3,11.4a2.3,2.3 0 1,0 4.6,0a2.3,2.3 0 1,0 -4.6,0ZM15.1,11.4a2.3,2.3 0 1,0 4.6,0a2.3,2.3 0 1,0 -4.6,0ZM5.6,16.6a2.2,2.2 0 1,0 4.4,0a2.2,2.2 0 1,0 -4.4,0ZM14,16.6a2.2,2.2 0 1,0 4.4,0a2.2,2.2 0 1,0 -4.4,0ZM9.9,21a2.1,2.1 0 1,0 4.2,0a2.1,2.1 0 1,0 -4.2,0Z",
        latin = "Prunus virginiana",
    ),
    PETITES_MERISES(
        FamilleIcones.FRUITS, R.string.icone_petites_merises, R.string.icone_petites_merises_mots,
        "T1.4 M13,2Q7,8 6,15M13,2Q17,7 18,13.6|P M12.4,2.8Q7.4,.2 2.6,4.4Q8.4,7.4 12.4,2.8Z|V M1.1,17.2a5.1,5.1 0 1,0 10.2,0a5.1,5.1 0 1,0 -10.2,0Z|P M1.8,17.2a4.4,4.4 0 1,0 8.8,0a4.4,4.4 0 1,0 -8.8,0Z|V M12.7,15.8a5.1,5.1 0 1,0 10.2,0a5.1,5.1 0 1,0 -10.2,0Z|P M13.4,15.8a4.4,4.4 0 1,0 8.8,0a4.4,4.4 0 1,0 -8.8,0Z|U1.1 M4,17Q4.2,15.4 5.6,14.9M15.6,15.6Q15.8,14 17.2,13.5",
        latin = "Prunus pensylvanica",
    ),
    CERISES_TARDIVES(
        FamilleIcones.FRUITS, R.string.icone_cerises_tardives, R.string.icone_cerises_tardives_mots,
        "T1.3 M12,2V19M12,9L7.4,11M12,9L16.6,11M12,13.6L8,16M12,13.6L16,16|P M11.2,3Q5.4,1 1.6,7.6Q8.6,9.2 11.2,3Z|P M12.8,3Q18.6,1 22.4,7.6Q15.4,9.2 12.8,3Z|P M3.7,12.4a2.7,2.7 0 1,0 5.4,0a2.7,2.7 0 1,0 -5.4,0ZM14.9,12.4a2.7,2.7 0 1,0 5.4,0a2.7,2.7 0 1,0 -5.4,0ZM5,18.4a2.6,2.6 0 1,0 5.2,0a2.6,2.6 0 1,0 -5.2,0ZM13.8,18.4a2.6,2.6 0 1,0 5.2,0a2.6,2.6 0 1,0 -5.2,0ZM9.7,20.8a2.3,2.3 0 1,0 4.6,0a2.3,2.3 0 1,0 -4.6,0Z",
        latin = "Prunus serotina",
    ),
    CHICOUTAI(
        FamilleIcones.FRUITS, R.string.icone_chicoutai, R.string.icone_chicoutai_mots,
        "P M9.3,3.9a2.7,2.7 0 1,0 5.4,0a2.7,2.7 0 1,0 -5.4,0ZM4.9,6.6a2.7,2.7 0 1,0 5.4,0a2.7,2.7 0 1,0 -5.4,0ZM13.7,6.6a2.7,2.7 0 1,0 5.4,0a2.7,2.7 0 1,0 -5.4,0ZM9.1,9.3a2.9,2.9 0 1,0 5.8,0a2.9,2.9 0 1,0 -5.8,0ZM4.9,11.6a2.5,2.5 0 1,0 5,0a2.5,2.5 0 1,0 -5,0ZM14.1,11.6a2.5,2.5 0 1,0 5,0a2.5,2.5 0 1,0 -5,0Z|P M12,16.8L3.2,15.2L6.6,13.2L12,14.6L17.4,13.2L20.8,15.2Z|T1.5 M12,15V22.8|P M11.4,22.4Q8.4,17.6 2.4,18.6Q4,23.4 11.4,22.4Z|P M12.6,22.4Q15.6,17.6 21.6,18.6Q20,23.4 12.6,22.4Z",
        latin = "Rubus chamaemorus",
    ),
    AIRELLES_ROUGES(
        FamilleIcones.FRUITS, R.string.icone_airelles_rouges, R.string.icone_airelles_rouges_mots,
        "T1.4 M2,5.4Q12,1.4 22,5.4M8,4.2V9M12.4,3.6V11M16.8,4.2V9|P M1.8,8.4a1.8,2.8 0 1,0 3.6,0a1.8,2.8 0 1,0 -3.6,0Z|P M18.8,8.4a1.8,2.8 0 1,0 3.6,0a1.8,2.8 0 1,0 -3.6,0Z|V M3.2,12.6a4.4,4.4 0 1,0 8.8,0a4.4,4.4 0 1,0 -8.8,0Z|P M3.9,12.6a3.7,3.7 0 1,0 7.4,0a3.7,3.7 0 1,0 -7.4,0Z|V M12.2,12.6a4.4,4.4 0 1,0 8.8,0a4.4,4.4 0 1,0 -8.8,0Z|P M12.9,12.6a3.7,3.7 0 1,0 7.4,0a3.7,3.7 0 1,0 -7.4,0Z|V M7.5,18a4.6,4.6 0 1,0 9.2,0a4.6,4.6 0 1,0 -9.2,0Z|P M8.2,18a3.9,3.9 0 1,0 7.8,0a3.9,3.9 0 1,0 -7.8,0Z|V M6.6,14.6a1,1 0 1,0 2,0a1,1 0 1,0 -2,0Z|V M15.6,14.6a1,1 0 1,0 2,0a1,1 0 1,0 -2,0Z|V M11,20a1.1,1.1 0 1,0 2.2,0a1.1,1.1 0 1,0 -2.2,0Z",
        latin = "Vaccinium vitis-idaea",
    ),
    CANNEBERGES(
        FamilleIcones.FRUITS, R.string.icone_canneberges, R.string.icone_canneberges_mots,
        "T1.3 M1.4,6.4Q12,.6 22.6,6.4M8,3.9Q6.6,7 7.6,10M16.4,3.9Q18,7 16.8,9|P M2.9,8.6a1.1,2 0 1,0 2.2,0a1.1,2 0 1,0 -2.2,0ZM10.9,6.4a1.1,2 0 1,0 2.2,0a1.1,2 0 1,0 -2.2,0ZM19.3,8.8a1.1,2 0 1,0 2.2,0a1.1,2 0 1,0 -2.2,0Z|V M1.7,15.4a5.7,6.5 0 1,0 11.4,0a5.7,6.5 0 1,0 -11.4,0Z|P M2.4,15.4a5,5.8 0 1,0 10,0a5,5.8 0 1,0 -10,0Z|V M11.9,14.4a5.3,5.9 0 1,0 10.6,0a5.3,5.9 0 1,0 -10.6,0Z|P M12.6,14.4a4.6,5.2 0 1,0 9.2,0a4.6,5.2 0 1,0 -9.2,0Z|U1.2 M4.6,15.4Q4.8,12.6 6.8,11.8M14.8,14.4Q15,12 16.6,11.4",
        latin = "Vaccinium oxycoccos",
    ),
    AIRELLES_DES_MARECAGES(
        FamilleIcones.FRUITS, R.string.icone_airelles_des_marecages, R.string.icone_airelles_des_marecages_mots,
        "T1.4 M12,9V1.6|P M11.2,8Q3.6,9 1.4,3.6Q8.6,.6 11.2,8Z|P M12.8,8Q20.4,9 22.6,3.6Q15.4,.6 12.8,8Z|V M4.3,15.4a7.7,7.7 0 1,0 15.4,0a7.7,7.7 0 1,0 -15.4,0Z|P M5,15.4a7,7 0 1,0 14,0a7,7 0 1,0 -14,0Z|V M12,13.8L12.9,15.96L15.23,16.15L13.46,17.67L14,19.95L12,18.73L10,19.95L10.54,17.67L8.77,16.15L11.1,15.96Z",
        latin = "Vaccinium uliginosum",
    ),
    CAMARINES(
        FamilleIcones.FRUITS, R.string.icone_camarines, R.string.icone_camarines_mots,
        "T1.4 M12,22.6V1.6|T1.7 M12,7.4L7.4,3.8M12,7.4L16.6,3.8M12,11L6,7.4M12,11L18,7.4M12,21L8.6,18.6M12,21L15.4,18.6|V M2,14.4a4.6,4.6 0 1,0 9.2,0a4.6,4.6 0 1,0 -9.2,0Z|P M2.7,14.4a3.9,3.9 0 1,0 7.8,0a3.9,3.9 0 1,0 -7.8,0Z|V M12.8,14.4a4.6,4.6 0 1,0 9.2,0a4.6,4.6 0 1,0 -9.2,0Z|P M13.5,14.4a3.9,3.9 0 1,0 7.8,0a3.9,3.9 0 1,0 -7.8,0Z",
        latin = "Empetrum spp.",
    ),
    PETIT_THE(
        FamilleIcones.FRUITS, R.string.icone_petit_the, R.string.icone_petit_the_mots,
        "T1.4 M1.2,6.4Q8,3.4 13,6T22.8,6|P M2.1,9.2a1.9,2.2 0 1,0 3.8,0a1.9,2.2 0 1,0 -3.8,0ZM4.9,2.6a1.7,1.9 0 1,0 3.4,0a1.7,1.9 0 1,0 -3.4,0ZM10.3,2.8a1.7,1.9 0 1,0 3.4,0a1.7,1.9 0 1,0 -3.4,0ZM15.9,3.4a1.7,1.9 0 1,0 3.4,0a1.7,1.9 0 1,0 -3.4,0ZM18.5,9a1.9,2.2 0 1,0 3.8,0a1.9,2.2 0 1,0 -3.8,0Z|T1.2 M12,6V10|V M6.3,15.8a5.7,6.7 0 1,0 11.4,0a5.7,6.7 0 1,0 -11.4,0Z|P M7,15.8a5,6 0 1,0 10,0a5,6 0 1,0 -10,0Z|U0.9 M10,14.2V17.6M12,13.6V18.2M14,14.2V17.6",
        latin = "Gaultheria hispidula",
    ),
    THE_DES_BOIS(
        FamilleIcones.FRUITS, R.string.icone_the_des_bois, R.string.icone_the_des_bois_mots,
        "T1.4 M12,8V13|P M11.6,9Q1.4,12.4 1.2,3.4Q9.4,.4 11.6,9Z|P M12.4,9Q22.6,12.4 22.8,3.4Q14.6,.4 12.4,9Z|U1 M3.4,4.6L9.4,8M20.6,4.6L14.6,8|V M6.1,16.8a5.9,5.9 0 1,0 11.8,0a5.9,5.9 0 1,0 -11.8,0Z|P M6.8,16.8a5.2,5.2 0 1,0 10.4,0a5.2,5.2 0 1,0 -10.4,0Z|V M12,16.4L12.58,17.8L14.09,17.92L12.94,18.91L13.29,20.38L12,19.59L10.71,20.38L11.06,18.91L9.91,17.92L11.42,17.8Z",
        latin = "Gaultheria procumbens",
    ),
    CATHERINETTES(
        FamilleIcones.FRUITS, R.string.icone_catherinettes, R.string.icone_catherinettes_mots,
        "P M6.3,16.8a2.9,2.9 0 1,0 5.8,0a2.9,2.9 0 1,0 -5.8,0ZM11.9,16.8a2.9,2.9 0 1,0 5.8,0a2.9,2.9 0 1,0 -5.8,0ZM9.1,20.4a2.9,2.9 0 1,0 5.8,0a2.9,2.9 0 1,0 -5.8,0ZM9.4,14.2a2.6,2.6 0 1,0 5.2,0a2.6,2.6 0 1,0 -5.2,0Z|T1.3 M12,12.8V8|P M12,8.8Q8.8,5 12,.8Q15.2,5 12,8.8Z|P M11,9.8Q6,10.6 1.6,6Q7.6,3.6 11,9.8Z|P M13,9.8Q18,10.6 22.4,6Q16.4,3.6 13,9.8Z",
        latin = "Rubus pubescens",
    ),
    GADELLES(
        FamilleIcones.FRUITS, R.string.icone_gadelles, R.string.icone_gadelles_mots,
        "T1.3 M12,1V19M12,4.6H8M12,4.6H16|V M3.1,7.4a3.9,3.9 0 1,0 7.8,0a3.9,3.9 0 1,0 -7.8,0Z|P M3.6,7.4a3.4,3.4 0 1,0 6.8,0a3.4,3.4 0 1,0 -6.8,0Z|V M13.1,7.4a3.9,3.9 0 1,0 7.8,0a3.9,3.9 0 1,0 -7.8,0Z|P M13.6,7.4a3.4,3.4 0 1,0 6.8,0a3.4,3.4 0 1,0 -6.8,0Z|V M8.1,11.4a3.9,3.9 0 1,0 7.8,0a3.9,3.9 0 1,0 -7.8,0Z|P M8.6,11.4a3.4,3.4 0 1,0 6.8,0a3.4,3.4 0 1,0 -6.8,0Z|V M4.9,16a3.5,3.5 0 1,0 7,0a3.5,3.5 0 1,0 -7,0Z|P M5.4,16a3,3 0 1,0 6,0a3,3 0 1,0 -6,0Z|V M12.1,16a3.5,3.5 0 1,0 7,0a3.5,3.5 0 1,0 -7,0Z|P M12.6,16a3,3 0 1,0 6,0a3,3 0 1,0 -6,0Z|V M8.9,20.4a3.1,3.1 0 1,0 6.2,0a3.1,3.1 0 1,0 -6.2,0Z|P M9.4,20.4a2.6,2.6 0 1,0 5.2,0a2.6,2.6 0 1,0 -5.2,0Z|U0.8 M7,4.8V10M17,4.8V10M12,8.8V14M8.4,13.8V18.2M15.6,13.8V18.2",
        latin = "Ribes spp.",
    ),
    PIMBINA(
        FamilleIcones.FRUITS, R.string.icone_pimbina, R.string.icone_pimbina_mots,
        "T1.3 M12,22.6V16M12,17L5,9M12,17L9,7.4M12,17L15,7.4M12,17L19,9|V M1.1,9.6a3.3,3.9 0 1,0 6.6,0a3.3,3.9 0 1,0 -6.6,0Z|P M1.7,9.6a2.7,3.3 0 1,0 5.4,0a2.7,3.3 0 1,0 -5.4,0Z|V M16.3,9.6a3.3,3.9 0 1,0 6.6,0a3.3,3.9 0 1,0 -6.6,0Z|P M16.9,9.6a2.7,3.3 0 1,0 5.4,0a2.7,3.3 0 1,0 -5.4,0Z|V M5.7,6a3.3,3.9 0 1,0 6.6,0a3.3,3.9 0 1,0 -6.6,0Z|P M6.3,6a2.7,3.3 0 1,0 5.4,0a2.7,3.3 0 1,0 -5.4,0Z|V M11.7,6a3.3,3.9 0 1,0 6.6,0a3.3,3.9 0 1,0 -6.6,0Z|P M12.3,6a2.7,3.3 0 1,0 5.4,0a2.7,3.3 0 1,0 -5.4,0Z|V M8.7,12.2a3.3,3.9 0 1,0 6.6,0a3.3,3.9 0 1,0 -6.6,0Z|P M9.3,12.2a2.7,3.3 0 1,0 5.4,0a2.7,3.3 0 1,0 -5.4,0Z",
        latin = "Viburnum spp.",
    ),
    SUREAU_BLANC(
        FamilleIcones.FRUITS, R.string.icone_sureau_blanc, R.string.icone_sureau_blanc_mots,
        "T1.2 M12,22.8V17M12,18L4,10M12,18L8,9M12,18V8M12,18L16,9M12,18L20,10|P M0.85,9.4a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM4.45,10.8a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM8.15,11.8a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM12.35,11.8a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM16.05,10.8a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM19.65,9.4a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM3.05,6a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM6.65,7.2a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM10.25,7.9a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM13.85,7.2a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM17.45,6a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM6.65,3.2a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM10.25,3.9a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0ZM13.85,3.2a1.75,1.75 0 1,0 3.5,0a1.75,1.75 0 1,0 -3.5,0Z",
        latin = "Sambucus canadensis",
    ),
    ARONIES(
        FamilleIcones.FRUITS, R.string.icone_aronies, R.string.icone_aronies_mots,
        "T1.3 M12,1.4V8M12,4Q5,5 4.8,10M12,4Q19,5 19.2,10M12,5Q8.4,8 8.6,14M12,5Q15.6,8 15.4,14|V M0.7,11.4a3.9,3.9 0 1,0 7.8,0a3.9,3.9 0 1,0 -7.8,0Z|P M1.4,11.4a3.2,3.2 0 1,0 6.4,0a3.2,3.2 0 1,0 -6.4,0Z|V M15.5,11.4a3.9,3.9 0 1,0 7.8,0a3.9,3.9 0 1,0 -7.8,0Z|P M16.2,11.4a3.2,3.2 0 1,0 6.4,0a3.2,3.2 0 1,0 -6.4,0Z|V M8.1,10.6a3.9,3.9 0 1,0 7.8,0a3.9,3.9 0 1,0 -7.8,0Z|P M8.8,10.6a3.2,3.2 0 1,0 6.4,0a3.2,3.2 0 1,0 -6.4,0Z|V M4.2,17.6a4,4 0 1,0 8,0a4,4 0 1,0 -8,0Z|P M4.9,17.6a3.3,3.3 0 1,0 6.6,0a3.3,3.3 0 1,0 -6.6,0Z|V M11.8,17.6a4,4 0 1,0 8,0a4,4 0 1,0 -8,0Z|P M12.5,17.6a3.3,3.3 0 1,0 6.6,0a3.3,3.3 0 1,0 -6.6,0Z|V M3.8,13a0.8,0.8 0 1,0 1.6,0a0.8,0.8 0 1,0 -1.6,0ZM18.6,13a0.8,0.8 0 1,0 1.6,0a0.8,0.8 0 1,0 -1.6,0ZM11.2,12.2a0.8,0.8 0 1,0 1.6,0a0.8,0.8 0 1,0 -1.6,0ZM7.4,19.4a0.8,0.8 0 1,0 1.6,0a0.8,0.8 0 1,0 -1.6,0ZM15,19.4a0.8,0.8 0 1,0 1.6,0a0.8,0.8 0 1,0 -1.6,0Z",
        latin = "Aronia melanocarpa",
    ),
    CAMERISES(
        FamilleIcones.FRUITS, R.string.icone_camerises, R.string.icone_camerises_mots,
        "T1.4 M12,7V1.4M12,6Q8,6.4 7.4,9M12,6Q16,6.4 16.6,9|P M11,4.6Q5,7.4 1.6,2.6Q7,-.4 11,4.6Z|P M13,4.6Q19,7.4 22.4,2.6Q17,-.4 13,4.6Z|P M3.6,15.6a3.6,6.4 0 1,0 7.2,0a3.6,6.4 0 1,0 -7.2,0Z|P M13.2,15.6a3.6,6.4 0 1,0 7.2,0a3.6,6.4 0 1,0 -7.2,0Z|V M6.1,20a1.1,0.8 0 1,0 2.2,0a1.1,0.8 0 1,0 -2.2,0ZM15.7,20a1.1,0.8 0 1,0 2.2,0a1.1,0.8 0 1,0 -2.2,0Z|U1 M5.2,15Q5.3,12.6 6.6,11.4M14.8,15Q14.9,12.6 16.2,11.4",
        latin = "Lonicera villosa",
    ),
    RAISINS_DES_RIVAGES(
        FamilleIcones.FRUITS, R.string.icone_raisins_des_rivages, R.string.icone_raisins_des_rivages_mots,
        "T1.4 M12,7V1.4|P M11.6,6.6L7.6,7.2L6.8,5.4L2.6,5.8L4,3.4L2.4,1L6.4,1.4L8.4,.4L9.6,2.6Z|T1.2 M12,4Q15,.8 18,2.2T19.4,5.6Q17.8,6.4 17.2,5|V M1.95,9.6a2.85,2.85 0 1,0 5.7,0a2.85,2.85 0 1,0 -5.7,0Z|P M2.45,9.6a2.35,2.35 0 1,0 4.7,0a2.35,2.35 0 1,0 -4.7,0Z|V M6.75,9.6a2.85,2.85 0 1,0 5.7,0a2.85,2.85 0 1,0 -5.7,0Z|P M7.25,9.6a2.35,2.35 0 1,0 4.7,0a2.35,2.35 0 1,0 -4.7,0Z|V M11.55,9.6a2.85,2.85 0 1,0 5.7,0a2.85,2.85 0 1,0 -5.7,0Z|P M12.05,9.6a2.35,2.35 0 1,0 4.7,0a2.35,2.35 0 1,0 -4.7,0Z|V M16.35,9.6a2.85,2.85 0 1,0 5.7,0a2.85,2.85 0 1,0 -5.7,0Z|P M16.85,9.6a2.35,2.35 0 1,0 4.7,0a2.35,2.35 0 1,0 -4.7,0Z|V M4.35,13.8a2.85,2.85 0 1,0 5.7,0a2.85,2.85 0 1,0 -5.7,0Z|P M4.85,13.8a2.35,2.35 0 1,0 4.7,0a2.35,2.35 0 1,0 -4.7,0Z|V M9.15,13.8a2.85,2.85 0 1,0 5.7,0a2.85,2.85 0 1,0 -5.7,0Z|P M9.65,13.8a2.35,2.35 0 1,0 4.7,0a2.35,2.35 0 1,0 -4.7,0Z|V M13.95,13.8a2.85,2.85 0 1,0 5.7,0a2.85,2.85 0 1,0 -5.7,0Z|P M14.45,13.8a2.35,2.35 0 1,0 4.7,0a2.35,2.35 0 1,0 -4.7,0Z|V M6.75,17.9a2.85,2.85 0 1,0 5.7,0a2.85,2.85 0 1,0 -5.7,0Z|P M7.25,17.9a2.35,2.35 0 1,0 4.7,0a2.35,2.35 0 1,0 -4.7,0Z|V M11.55,17.9a2.85,2.85 0 1,0 5.7,0a2.85,2.85 0 1,0 -5.7,0Z|P M12.05,17.9a2.35,2.35 0 1,0 4.7,0a2.35,2.35 0 1,0 -4.7,0Z|V M9.15,21.6a2.85,2.85 0 1,0 5.7,0a2.85,2.85 0 1,0 -5.7,0Z|P M9.65,21.6a2.35,2.35 0 1,0 4.7,0a2.35,2.35 0 1,0 -4.7,0Z",
        latin = "Vitis riparia",
    ),
    NOISETTES(
        FamilleIcones.FRUITS, R.string.icone_noisettes, R.string.icone_noisettes_mots,
        "P M12,8.6Q18.6,9 18.4,14.6Q18.2,19.4 12,22.4Q5.8,19.4 5.6,14.6Q5.4,9 12,8.6Z|V M4.6,14.2Q5.6,6.6 9.8,6L10.6,.6H13.4L14.2,6Q18.4,6.6 19.4,14.2Q16.8,12.4 15.2,14.8Q13.6,12.6 12,14.8Q10.4,12.6 8.8,14.8Q7.2,12.4 4.6,14.2Z|P M5.8,12.2Q6.6,7.4 10.4,6.8L11.2,1.2H12.8L13.6,6.8Q17.4,7.4 18.2,12.2Q16.4,11.4 15.2,13.2Q13.6,11.2 12,13.2Q10.4,11.2 8.8,13.2Q7.6,11.4 5.8,12.2Z|U1 M10.4,8.4V11M13.6,8.4V11",
        latin = "Corylus cornuta",
    ),

    CHAMPIGNONS(
        FamilleIcones.MYCOLOGIE, R.string.icone_champignons, R.string.icone_champignons_mots,
        "P M1.8,12Q2.2,2.8 12,2.8T22.2,12Q22.2,13.6 20.6,13.6H3.4Q1.8,13.6 1.8,12Z|V M6.4,8.6a1.6,1.6 0 1,0 3.2,0a1.6,1.6 0 1,0 -3.2,0Z|V M12.299999999999999,6.4a1.3,1.3 0 1,0 2.6,0a1.3,1.3 0 1,0 -2.6,0Z|V M15.3,10.2a1.5,1.5 0 1,0 3,0a1.5,1.5 0 1,0 -3,0Z|P M9,14.8H15L15.9,19.6Q15.9,21.4 12,21.4T8.1,19.6Z",
    ),
    CHANTERELLE(
        FamilleIcones.MYCOLOGIE, R.string.icone_chanterelle, R.string.icone_chanterelle_mots,
        "P M1.8,6.4Q4.4,2.8 7.4,4.8Q9.6,2.6 12,4.6Q14.4,2.6 16.6,4.8Q19.6,2.8 22.2,6.4Q19.8,11 16.2,13.4Q14.6,15.8 14.8,20.4Q14.8,22.2 12,22.2T9.2,20.4Q9.4,15.8 7.8,13.4Q4.2,11 1.8,6.4Z|U1.2 M6.4,8Q9.8,12 10.4,18M12,7.6V18M17.6,8Q14.2,12 13.6,18",
        latin = "Cantharellus spp.",
    ),
    CHANTERELLE_EN_TUBE(
        FamilleIcones.MYCOLOGIE, R.string.icone_chanterelle_en_tube, R.string.icone_chanterelle_en_tube_mots,
        "P M1.4,4.8Q3.2,2.2 5.6,3.8Q7.5,5.2 9.4,3.8Q11.8,2.2 13.6,4.8Q12.4,8.6 9.2,10.2Q8.6,15 9.4,22.2H5.6Q6.4,15 5.8,10.2Q2.6,8.6 1.4,4.8Z|P M12.6,11.8Q14,9.8 15.8,11Q17.4,12.2 19,11Q20.8,9.8 22.4,11.8Q21.4,14.8 18.9,16Q18.4,18.8 19,22.2H15.8Q16.4,18.8 16.1,16Q13.6,14.8 12.6,11.8Z",
        latin = "Craterellus tubaeformis",
    ),
    TROMPETTE_DES_MORTS(
        FamilleIcones.MYCOLOGIE, R.string.icone_trompette_des_morts, R.string.icone_trompette_des_morts_mots,
        "P M2,6Q3,1.6 12,1.6T22,6Q21,9.2 16.8,11Q14.2,15 13.8,22.4H10.2Q9.8,15 7.2,11Q3,9.2 2,6Z|V M5.6,5.4a6.4,2 0 1,0 12.8,0a6.4,2 0 1,0 -12.8,0Z",
        latin = "Craterellus fallax",
    ),
    CEPE(
        FamilleIcones.MYCOLOGIE, R.string.icone_cepe, R.string.icone_cepe_mots,
        "P M1.8,11.2Q2.2,2.6 12,2.6T22.2,11.2Q22.2,13.2 20,13.2H4Q1.8,13.2 1.8,11.2Z|P M8.2,14.4H15.8Q18.4,18.2 17.4,20.6Q16.2,22.2 12,22.2T6.6,20.6Q5.6,18.2 8.2,14.4Z",
        latin = "Boletus edulis",
    ),
    BOLET_RUDE(
        FamilleIcones.MYCOLOGIE, R.string.icone_bolet_rude, R.string.icone_bolet_rude_mots,
        "P M4,8.6Q4.4,1.6 12,1.6T20,8.6Q20,10.2 18.2,10.2H5.8Q4,10.2 4,8.6Z|P M9.4,11.4H14.6L16.2,20.6Q16,22.4 12,22.4T7.8,20.6Z|V M10.25,13.6a0.75,0.75 0 1,0 1.5,0a0.75,0.75 0 1,0 -1.5,0ZM12.55,15.2a0.75,0.75 0 1,0 1.5,0a0.75,0.75 0 1,0 -1.5,0ZM9.65,16.6a0.75,0.75 0 1,0 1.5,0a0.75,0.75 0 1,0 -1.5,0ZM12.85,18.4a0.75,0.75 0 1,0 1.5,0a0.75,0.75 0 1,0 -1.5,0ZM9.85,19.8a0.75,0.75 0 1,0 1.5,0a0.75,0.75 0 1,0 -1.5,0Z",
        latin = "Leccinum spp.",
    ),
    MATSUTAKE(
        FamilleIcones.MYCOLOGIE, R.string.icone_matsutake, R.string.icone_matsutake_mots,
        "P M3,8.6Q3.8,1.8 12,1.8T21,8.6Q21,10 19.4,10H4.6Q3,10 3,8.6Z|P M8.2,11.2H15.8L14,22.6H10Z|V M4.2,12.6Q12,10.2 19.8,12.6L18.8,18.4Q12,16.2 5.2,18.4Z|P M5.8,13.8Q12,11.8 18.2,13.8L17.4,17Q12,15.2 6.6,17Z",
        latin = "Tricholoma magnivelare",
    ),
    CHAMPIGNON_HOMARD(
        FamilleIcones.MYCOLOGIE, R.string.icone_champignon_homard, R.string.icone_champignon_homard_mots,
        "P M1.6,8.2Q2,3.8 6.4,5.2Q8.6,2 12.2,4.4Q15.6,1.6 18,4.8Q22.8,4.2 22.4,8.8Q21,12.8 17.2,14.2L16.6,20.2Q15.6,22.4 12,22.4T7.6,20.2L7,14.2Q2.8,12.4 1.6,8.2Z|V M5,8.6a1,1 0 1,0 2,0a1,1 0 1,0 -2,0ZM9,7.4a1,1 0 1,0 2,0a1,1 0 1,0 -2,0ZM13.2,7.8a1,1 0 1,0 2,0a1,1 0 1,0 -2,0ZM17.2,8.4a1,1 0 1,0 2,0a1,1 0 1,0 -2,0ZM7.6,11.6a1,1 0 1,0 2,0a1,1 0 1,0 -2,0ZM11.4,11.4a1,1 0 1,0 2,0a1,1 0 1,0 -2,0ZM15,11.8a1,1 0 1,0 2,0a1,1 0 1,0 -2,0ZM9.5,15.6a0.9,0.9 0 1,0 1.8,0a0.9,0.9 0 1,0 -1.8,0ZM12.9,15.8a0.9,0.9 0 1,0 1.8,0a0.9,0.9 0 1,0 -1.8,0ZM11.1,19a0.9,0.9 0 1,0 1.8,0a0.9,0.9 0 1,0 -1.8,0Z",
        latin = "Hypomyces lactifluorum",
    ),
    PIED_DE_MOUTON(
        FamilleIcones.MYCOLOGIE, R.string.icone_pied_de_mouton, R.string.icone_pied_de_mouton_mots,
        "P M1.6,8.4Q3.4,2.6 9.6,3.8Q15.4,1.8 20,4.6Q23.2,7 22,9.2Q21,10.2 19.2,10.2H4Q1.8,10.2 1.6,8.4Z|P M2.8,11.2H4.8L3.8,15.8ZM5.2,11.2H7.2L6.2,15.8ZM7.5,11.2H9.5L8.5,15.8ZM14.6,11.2H16.6L15.6,15.8ZM17,11.2H19L18,15.8ZM19.3,11.2H21.3L20.3,15.8Z|P M10,11.2H14.1L15,20.8Q14.8,22.4 12,22.4T9,20.8Z",
        latin = "Hydnum spp.",
    ),
    LACTAIRE(
        FamilleIcones.MYCOLOGIE, R.string.icone_lactaire, R.string.icone_lactaire_mots,
        "P M1.8,4.8Q12,9.4 22.2,4.8Q22,11.4 15.4,12.8H8.6Q2,11.4 1.8,4.8Z|P M9.4,14H14.6V20.4Q14.6,22.4 12,22.4T9.4,20.4Z|P M5,14.6Q7.4,18 7.1,19.4Q6.6,21 5,21T2.9,19.4Q2.6,18 5,14.6Z|P M19,14.6Q21.4,18 21.1,19.4Q20.6,21 19,21T16.9,19.4Q16.6,18 19,14.6Z",
        latin = "Lactarius spp.",
    ),
    MORILLE(
        FamilleIcones.MYCOLOGIE, R.string.icone_morille, R.string.icone_morille_mots,
        "P M12,1.6Q18.6,5 18.4,11.2Q18.2,15.2 14.8,15.6H9.2Q5.8,15.2 5.6,11.2Q5.4,5 12,1.6Z|V M10.8,5.4a1.2,1.6 0 1,0 2.4,0a1.2,1.6 0 1,0 -2.4,0ZM7.9,8.3a1.1,1.5 0 1,0 2.2,0a1.1,1.5 0 1,0 -2.2,0ZM13.9,8.3a1.1,1.5 0 1,0 2.2,0a1.1,1.5 0 1,0 -2.2,0ZM10.8,10a1.2,1.6 0 1,0 2.4,0a1.2,1.6 0 1,0 -2.4,0ZM7.6,12.3a1,1.3 0 1,0 2,0a1,1.3 0 1,0 -2,0ZM14.4,12.3a1,1.3 0 1,0 2,0a1,1.3 0 1,0 -2,0Z|P M9.6,16.6H14.4L15.2,21Q15,22.4 12,22.4T8.8,21Z",
        latin = "Morchella spp.",
    ),
    MORILLE_DE_FEU(
        FamilleIcones.MYCOLOGIE, R.string.icone_morille_de_feu, R.string.icone_morille_de_feu_mots,
        "P M6.48,1.74Q12.02,4.6 11.86,9.81Q11.69,13.17 8.83,13.5H4.13Q1.27,13.17 1.1,9.81Q0.94,4.6 6.48,1.74Z|V M5.47,4.94a1.01,1.34 0 1,0 2.02,0a1.01,1.34 0 1,0 -2.02,0ZM3.04,7.37a0.92,1.26 0 1,0 1.85,0a0.92,1.26 0 1,0 -1.85,0ZM8.08,7.37a0.92,1.26 0 1,0 1.85,0a0.92,1.26 0 1,0 -1.85,0ZM5.47,8.8a1.01,1.34 0 1,0 2.02,0a1.01,1.34 0 1,0 -2.02,0ZM2.78,10.73a0.84,1.09 0 1,0 1.68,0a0.84,1.09 0 1,0 -1.68,0ZM8.5,10.73a0.84,1.09 0 1,0 1.68,0a0.84,1.09 0 1,0 -1.68,0Z|P M4.46,16.94H8.5L9.17,20.64Q9,21.82 6.48,21.82T3.79,20.64Z|V M17.6,5Q24.8,11.6 24,17.2Q23.2,23.8 17.8,23.8T11.9,17.4Q12,13.6 14.6,11.2Z|P M17.8,7.4Q23,12.6 22.6,17.2Q22,22.4 17.8,22.4T13.2,17.6Q13.4,14.8 15.2,13Q15.6,15 16.8,15.2Q18.6,12 17.8,7.4Z",
        latin = "Morchella spp.",
    ),
    CHAGA(
        FamilleIcones.MYCOLOGIE, R.string.icone_chaga, R.string.icone_chaga_mots,
        "P M9.4,1.4H19V22.6H9.4Z|U1.4 M15.4,4.6H19M13.6,8.4H16.6M15.8,13.4H19M13.4,18.6H16.8|V M.6,12L3.4,7.6L6.6,8L8.4,5.6L12.8,7.8L12.6,11.4L14.4,14.2L11.4,17L10,20.6L6.2,19.4L2.4,19.6L2.4,15.6Z|P M2.2,12.2L4.2,9L7.2,9.4L8.8,7.4L11.4,8.8L11.2,11.8L12.6,14L10.2,16.2L9,18.8L6.4,18L3.8,18.2L3.8,15Z|U1 M6.2,11.4L8,13.4L6.4,15.4M8,13.4L10,12.4",
        latin = "Inonotus obliquus",
    ),
    PLEUROTE(
        FamilleIcones.MYCOLOGIE, R.string.icone_pleurote, R.string.icone_pleurote_mots,
        "P M1.6,1.4H6.4V22.6H1.6Z|P M7.6,3.2Q15.6,.8 20.6,4.8Q19.8,8.8 7.6,9Z|P M7.6,10.2Q17.8,7.8 22.6,12Q21.8,16 7.6,16Z|P M7.6,17.2Q14.8,15.6 18.8,18.6Q17.8,22 7.6,22Z",
        latin = "Pleurotus spp.",
    ),
    HYDNE_CORALLOIDE(
        FamilleIcones.MYCOLOGIE, R.string.icone_hydne_coralloide, R.string.icone_hydne_coralloide_mots,
        "P M1.4,1.4H6V22.6H1.4Z|P M7.2,9Q7.6,2.6 15,2.6T22.8,9Z|P M7.2,10H9.9L8.55,16ZM10.4,10H13.1L11.75,19.6ZM13.65,10H16.35L15,22ZM16.9,10H19.6L18.25,19.6ZM20.1,10H22.8L21.45,16Z",
        latin = "Hericium spp.",
    ),
    POLYPORE_SOUFRE(
        FamilleIcones.MYCOLOGIE, R.string.icone_polypore_soufre, R.string.icone_polypore_soufre_mots,
        "P M5,6.4Q5.84,1.4 12,1.4T19,6.4Q16.67,9 14.33,6.4Q12,9 9.67,6.4Q7.33,9 5,6.4Z|V M0.6,13.8Q1.97,6.6 12,6.6T23.4,13.8Q19.6,16.4 15.8,13.8Q12,16.4 8.2,13.8Q4.4,16.4 0.6,13.8Z|P M1.6,13.6Q2.85,7.8 12,7.8T22.4,13.6Q18.93,16.2 15.47,13.6Q12,16.2 8.53,13.6Q5.07,16.2 1.6,13.6Z|V M2.8,21Q3.9,14 12,14T21.2,21Q18.13,23.6 15.07,21Q12,23.6 8.93,21Q5.87,23.6 2.8,21Z|P M3.8,20.8Q4.78,15.2 12,15.2T20.2,20.8Q17.47,23.4 14.73,20.8Q12,23.4 9.27,20.8Q6.53,23.4 3.8,20.8Z",
        latin = "Laetiporus sulphureus",
    ),
    MAITAKE(
        FamilleIcones.MYCOLOGIE, R.string.icone_maitake, R.string.icone_maitake_mots,
        "V M2.2,6.4a4.8,4.8 0 1,0 9.6,0a4.8,4.8 0 1,0 -9.6,0Z|P M3,6.4a4,4 0 1,0 8,0a4,4 0 1,0 -8,0Z|V M12.2,6.4a4.8,4.8 0 1,0 9.6,0a4.8,4.8 0 1,0 -9.6,0Z|P M13,6.4a4,4 0 1,0 8,0a4,4 0 1,0 -8,0Z|V M7,5a5,5 0 1,0 10,0a5,5 0 1,0 -10,0Z|P M7.8,5a4.2,4.2 0 1,0 8.4,0a4.2,4.2 0 1,0 -8.4,0Z|V M0.2,11.6a4.2,4.2 0 1,0 8.4,0a4.2,4.2 0 1,0 -8.4,0Z|P M1,11.6a3.4,3.4 0 1,0 6.8,0a3.4,3.4 0 1,0 -6.8,0Z|V M15.4,11.6a4.2,4.2 0 1,0 8.4,0a4.2,4.2 0 1,0 -8.4,0Z|P M16.2,11.6a3.4,3.4 0 1,0 6.8,0a3.4,3.4 0 1,0 -6.8,0Z|V M4.4,10.6a4.6,4.6 0 1,0 9.2,0a4.6,4.6 0 1,0 -9.2,0Z|P M5.2,10.6a3.8,3.8 0 1,0 7.6,0a3.8,3.8 0 1,0 -7.6,0Z|V M10.4,10.6a4.6,4.6 0 1,0 9.2,0a4.6,4.6 0 1,0 -9.2,0Z|P M11.2,10.6a3.8,3.8 0 1,0 7.6,0a3.8,3.8 0 1,0 -7.6,0Z|V M2.8,15.6a4.2,4.2 0 1,0 8.4,0a4.2,4.2 0 1,0 -8.4,0Z|P M3.6,15.6a3.4,3.4 0 1,0 6.8,0a3.4,3.4 0 1,0 -6.8,0Z|V M12.8,15.6a4.2,4.2 0 1,0 8.4,0a4.2,4.2 0 1,0 -8.4,0Z|P M13.6,15.6a3.4,3.4 0 1,0 6.8,0a3.4,3.4 0 1,0 -6.8,0Z|V M7.4,15a4.6,4.6 0 1,0 9.2,0a4.6,4.6 0 1,0 -9.2,0Z|P M8.2,15a3.8,3.8 0 1,0 7.6,0a3.8,3.8 0 1,0 -7.6,0Z|P M8.6,18.4Q12,20.4 15.4,18.4L14,22.6H10Z",
        latin = "Grifola frondosa",
    ),
    COPRIN_CHEVELU(
        FamilleIcones.MYCOLOGIE, R.string.icone_coprin_chevelu, R.string.icone_coprin_chevelu_mots,
        "P M12,1.4Q17,2 17.4,9V16H6.6V9Q7,2 12,1.4Z|U1.2 M8.6,7.6L10.6,9.4M13.2,5.4L15.2,7.2M12.2,9.8L14.2,11.6M8.4,12L10.4,13.8M14,13L15.8,14.6|P M10.4,17.2H13.6V22.6H10.4Z",
        latin = "Coprinus comatus",
    ),
    VESSE_DE_LOUP(
        FamilleIcones.MYCOLOGIE, R.string.icone_vesse_de_loup, R.string.icone_vesse_de_loup_mots,
        "P M2.6,11a9.4,9.4 0 1,0 18.8,0a9.4,9.4 0 1,0 -18.8,0Z|U1.4 M6,8.4Q8,4.8 11.6,4.4|P M8,20.6Q12,22 16,20.6L15.2,22.8H8.8Z",
        latin = "Calvatia gigantea",
    ),
    ARMILLAIRE(
        FamilleIcones.MYCOLOGIE, R.string.icone_armillaire, R.string.icone_armillaire_mots,
        "T2.2 M6,9Q7,16 10.4,21.4M18,9Q17,16 13.6,21.4|T2.6 M12,7V21.4|V M.4,11.8Q.4,4.4 6.2,4.4T12,11.8ZM12,11.8Q12,4.4 17.8,4.4T23.6,11.8Z|P M1.4,10.6Q1.6,5.6 6,5.6T10.8,10.6ZM13.2,10.6Q13.4,5.6 18,5.6T22.6,10.6Z|V M5.6,8.6Q5.8,.6 12,.6T18.4,8.6Z|P M6.8,7.4Q7,1.8 12,1.8T17.2,7.4Z",
        latin = "Armillaria spp.",
    ),
    PHOLIOTE_RIDEE(
        FamilleIcones.MYCOLOGIE, R.string.icone_pholiote_ridee, R.string.icone_pholiote_ridee_mots,
        "P M2,11.2Q3.6,2.4 12,2.4T22,11.2Q21.8,12.8 20,12.8H4Q2.2,12.8 2,11.2Z|U1.1 M6.6,11.4Q7,7.4 9,5.2M10.4,11.4Q10.4,7.6 11,5M13.6,11.4Q13.6,7.6 13,5M17.4,11.4Q17,7.4 15,5.2|P M10,14H14V15.4H10Z|P M7,16.2H17V18H7Z|P M10,18.8H14V20.8Q14,22.4 12,22.4T10,20.8Z",
        latin = "Cortinarius caperatus",
    ),

    SOMMET(
        FamilleIcones.RELIEF, R.string.icone_sommet, R.string.icone_sommet_mots,
        "P M1,20.5L9,4.5L13.6,13L16,9.6L23,20.5Z|U1.7 M5,12L7.6,10.6L9.6,12.8L12.4,10.6",
    ),
    BELVEDERE(
        FamilleIcones.RELIEF, R.string.icone_belvedere, R.string.icone_belvedere_mots,
        "P M4.6,10.6L6.4,4.4H10.2L11,8.6H13L13.8,4.4H17.6L19.4,10.6Z|P M1.4000000000000004,15.6a5,5 0 1,0 10,0a5,5 0 1,0 -10,0ZM4.1000000000000005,15.6a2.3,2.3 0 1,0 4.6,0a2.3,2.3 0 1,0 -4.6,0Z|P M12.600000000000001,15.6a5,5 0 1,0 10,0a5,5 0 1,0 -10,0ZM15.3,15.6a2.3,2.3 0 1,0 4.6,0a2.3,2.3 0 1,0 -4.6,0Z|P M10.4,10h3.2v4.4h-3.2Z",
    ),
    FALAISE(
        FamilleIcones.RELIEF, R.string.icone_falaise, R.string.icone_falaise_mots,
        "P M1.8,3.5H12.4L11.2,8L13.6,11.6L12,16L14,21.5H1.8Z|P M17.6,8.4L20.4,10L19.8,13L16.8,12.6Z|T2.2 M14,20.4H22.2",
    ),
    ESCALADE(
        FamilleIcones.RELIEF, R.string.icone_escalade, R.string.icone_escalade_mots,
        "T2.8 M7,9.5V7a4.4,4.4 0 0 1 4.4,-4.2H13a4.6,4.6 0 0 1 4.6,4.8L17,16.6a5,5 0 0 1-10,0V15|T1.9 M7,14.6L9.6,8.8",
    ),
    GROTTE(
        FamilleIcones.RELIEF, R.string.icone_grotte, R.string.icone_grotte_mots,
        "P M1,20.8Q2.6,9 7,6.6L11,3.2L16.4,5.4Q21.6,9.6 23,20.8ZM7.4,20.8Q7.4,11.6 12,11.6T16.6,20.8Z",
    ),
    BLOC_ERRATIQUE(
        FamilleIcones.RELIEF, R.string.icone_bloc_erratique, R.string.icone_bloc_erratique_mots,
        "P M3,18.6Q0.6,11 5.4,7T16.4,3.8Q23.6,8 21.4,18.6Z|U1.6 M9.4,4.4Q10.4,9 7.4,12.6M10,8.4L14.4,10.4|T2.1 M1.5,21.6H22.5",
    ),
    DUNE_OU_SABLE(
        FamilleIcones.RELIEF, R.string.icone_dune_ou_sable, R.string.icone_dune_ou_sable_mots,
        "P M1,20.5Q7,8.6 13.4,9.6Q11.4,14 15.4,16Q20,17 23,20.5Z|P M15.399999999999999,6.2a3,3 0 1,0 6,0a3,3 0 1,0 -6,0Z",
    ),
    MINERAUX(
        FamilleIcones.RELIEF, R.string.icone_mineraux, R.string.icone_mineraux_mots,
        "P M12,1.8L16.2,7V21.5H7.8V7Z|U1.5 M12,2V22M7.6,7.4L12,9.6L16.4,7.4|P M6.4,10.6L2,13.4V21.5H6.4Z|P M17.6,12.4L22,15V21.5H17.6Z",
    ),
    CIEL_ETOILE(
        FamilleIcones.RELIEF, R.string.icone_ciel_etoile, R.string.icone_ciel_etoile_mots,
        "P M10.6,4.2A8.6,8.6 0 1 0 19.8,16.6A8.4,8.4 0 0 1 10.6,4.2Z|P M17.6,2L18.8,5.6L22.4,6.8L18.8,8L17.6,11.6L16.4,8L12.8,6.8L16.4,5.6Z",
    ),
    PHOTO(
        FamilleIcones.RELIEF, R.string.icone_photo, R.string.icone_photo_mots,
        "P M3.5,7H7.5L9,4.5H15L16.5,7H20.5Q22,7 22,8.5V18Q22,19.5 20.5,19.5H3.5Q2,19.5 2,18V8.5Q2,7 3.5,7Z|V M7.7,13a4.3,4.3 0 1,0 8.6,0a4.3,4.3 0 1,0 -8.6,0Z|P M9.6,13a2.4,2.4 0 1,0 4.8,0a2.4,2.4 0 1,0 -4.8,0Z",
    ),

    DANGER(
        FamilleIcones.DANGERS, R.string.icone_danger, R.string.icone_danger_mots,
        "P M9.6,2.5H14.4L13.4,14.6H10.6Z|P M9.6,19a2.4,2.4 0 1,0 4.8,0a2.4,2.4 0 1,0 -4.8,0Z",
    ),
    ACCES_REFUSE(
        FamilleIcones.DANGERS, R.string.icone_acces_refuse, R.string.icone_acces_refuse_mots,
        "P M2.1999999999999993,12a9.8,9.8 0 1,0 19.6,0a9.8,9.8 0 1,0 -19.6,0ZM6.199999999999999,9.8h11.600000000000001a0.6,0.6 0 0 1 0.6,0.6v3.2a0.6,0.6 0 0 1 -0.6,0.6h-11.600000000000001a0.6,0.6 0 0 1 -0.6,-0.6v-3.2a0.6,0.6 0 0 1 0.6,-0.6Z",
    ),
    EMBOURBEMENT(
        FamilleIcones.DANGERS, R.string.icone_embourbement, R.string.icone_embourbement_mots,
        "P M4.6,9.2a7.4,7.4 0 1,0 14.8,0a7.4,7.4 0 1,0 -14.8,0ZM8,9.2a4,4 0 1,0 8,0a4,4 0 1,0 -8,0Z|P M10.1,9.2a1.9,1.9 0 1,0 3.8,0a1.9,1.9 0 1,0 -3.8,0Z|V M1,14.4Q5,12 8,14.4T15,14.4T23,14.4V23H1Z|P M1,17.6Q4.4,14.6 8,16.8T15.4,16.8T23,17.6V21.8H1Z|P M1.4999999999999998,10.6a1.3,1.3 0 1,0 2.6,0a1.3,1.3 0 1,0 -2.6,0Z|P M19.9,10.6a1.3,1.3 0 1,0 2.6,0a1.3,1.3 0 1,0 -2.6,0Z|P M2.6,6.4a1,1 0 1,0 2,0a1,1 0 1,0 -2,0Z|P M19.4,6.4a1,1 0 1,0 2,0a1,1 0 1,0 -2,0Z",
    ),
    CHEMIN_INONDE(
        FamilleIcones.DANGERS, R.string.icone_chemin_inonde, R.string.icone_chemin_inonde_mots,
        "P M9.2,2.5H14.8L18,12.4H6Z|U1.7 M12,3.5V6M12,8.6V11.4|T2.2 M2.5,16.4q2.4,-2.4 4.75,0t4.75,0t4.75,0t4.75,0|T2.2 M2.5,21q2.4,-2.4 4.75,0t4.75,0t4.75,0t4.75,0",
    ),
    ARBRE_TOMBE(
        FamilleIcones.DANGERS, R.string.icone_arbre_tombe, R.string.icone_arbre_tombe_mots,
        "P M1.27,9.60L9.53,14.80L9.53,12.50L17.23,17.10L17.23,11.00L22.73,11.00L22.73,8.20L17.23,8.20L17.23,2.10L9.53,6.70L9.53,4.40Z|T2.2 M1.6,20.6H6.4M9.6,20.6H14.4M17.6,20.6H22.4",
    ),
    GLACE_MINCE(
        FamilleIcones.DANGERS, R.string.icone_glace_mince, R.string.icone_glace_mince_mots,
        "P M5.4,3H18.6L22.6,14.6H1.4Z|U1.6 M12,8.6L10.6,2M12,8.6L18.6,5.6M12,8.6L16.4,15.6M12,8.6L8,15.6M12,8.6L4,7.4|V M10,8.8a2,2 0 1,0 4,0a2,2 0 1,0 -4,0Z|T2.1 M2.5,19.6q2.4,-2.4 4.75,0t4.75,0t4.75,0t4.75,0",
    ),
    EBOULIS_OU_AVALANCHE(
        FamilleIcones.DANGERS, R.string.icone_eboulis_ou_avalanche, R.string.icone_eboulis_ou_avalanche_mots,
        "P M1.8,4V21.5H20.5Z|P M9,2.5L12.6,3.4L12.2,7L8.6,6.4Z|P M15,8L19.4,8.6L20,13L15.8,13.4L13.6,10.6Z",
    ),
    LIGNE_ELECTRIQUE(
        FamilleIcones.DANGERS, R.string.icone_ligne_electrique, R.string.icone_ligne_electrique_mots,
        "P M14.2,1.5L4.6,13.4H10.8L9.2,22.5L19.4,9.8H13Z",
    ),
    TIQUES(
        FamilleIcones.DANGERS, R.string.icone_tiques, R.string.icone_tiques_mots,
        "P M6.8,14.4a5.2,6.4 0 1,0 10.4,0a5.2,6.4 0 1,0 -10.4,0Z|P M9.5,6.4a2.5,2.5 0 1,0 5,0a2.5,2.5 0 1,0 -5,0Z|T1.8 M8,11L3.4,7.4M7,14H2M7.6,17.2L3.4,20.8M16,11L20.6,7.4M17,14H22M16.4,17.2L20.6,20.8",
    ),
    HERBE_A_PUCE(
        FamilleIcones.DANGERS, R.string.icone_herbe_a_puce, R.string.icone_herbe_a_puce_mots,
        "P M12,1.5Q17.4,6.4 12,13.4Q6.6,6.4 12,1.5Z|P M11,14.4Q3,14.6 2,8.4Q9,7.4 11,14.4Z|P M13,14.4Q21,14.6 22,8.4Q15,7.4 13,14.4Z|T2.1 M12,12.5V22",
    ),
    EAU_NON_POTABLE(
        FamilleIcones.DANGERS, R.string.icone_eau_non_potable, R.string.icone_eau_non_potable_mots,
        "P M12,2.5C15,7 18.5,10.8 18.5,14.5A6.5,6.5 0 0 1 5.5,14.5C5.5,10.8 9,7 12,2.5Z|U5 M4,4L20,20.5|T2.4 M4,4L20,20.5",
    ),
    TRANSPORT_FORESTIER(
        FamilleIcones.DANGERS, R.string.icone_transport_forestier, R.string.icone_transport_forestier_mots,
        "P M16.4,7H20L22.6,11.6V17H16.4ZM18,8.8V11.6H20.8L19.4,8.8Z|P M1.4,14.4h14v2.6h-14Z|P M1.6999999999999997,11.4a2.1,2.1 0 1,0 4.2,0a2.1,2.1 0 1,0 -4.2,0ZM6.200000000000001,11.4a2.1,2.1 0 1,0 4.2,0a2.1,2.1 0 1,0 -4.2,0ZM10.700000000000001,11.4a2.1,2.1 0 1,0 4.2,0a2.1,2.1 0 1,0 -4.2,0ZM3.9,7.4a2.1,2.1 0 1,0 4.2,0a2.1,2.1 0 1,0 -4.2,0ZM8.4,7.4a2.1,2.1 0 1,0 4.2,0a2.1,2.1 0 1,0 -4.2,0Z|V M2.2,18.4a3,3 0 1,0 6,0a3,3 0 1,0 -6,0ZM15.600000000000001,18.4a3,3 0 1,0 6,0a3,3 0 1,0 -6,0Z|P M3,18.6a2.2,2.2 0 1,0 4.4,0a2.2,2.2 0 1,0 -4.4,0Z|P M16.400000000000002,18.6a2.2,2.2 0 1,0 4.4,0a2.2,2.2 0 1,0 -4.4,0Z",
    ),

    PREMIERS_SOINS(
        FamilleIcones.SERVICES, R.string.icone_premiers_soins, R.string.icone_premiers_soins_mots,
        "P M8.6,2.5H15.4V8.6H21.5V15.4H15.4V21.5H8.6V15.4H2.5V8.6H8.6Z",
    ),
    URGENCE_MEDICALE(
        FamilleIcones.SERVICES, R.string.icone_urgence_medicale, R.string.icone_urgence_medicale_mots,
        "P M12,21.4Q2,14 2,8.4Q2,3.4 6.8,3.4Q10.4,3.4 12,6.6Q13.6,3.4 17.2,3.4Q22,3.4 22,8.4Q22,14 12,21.4Z|U1.8 M1,11.6H7.6L9.6,8L12.6,15.4L14.6,11.6H23",
    ),
    TELEPHONE_D_URGENCE(
        FamilleIcones.SERVICES, R.string.icone_telephone_d_urgence, R.string.icone_telephone_d_urgence_mots,
        "P M6.4,2.4H9.8L11.4,8L8.8,10Q10.6,13.6 14,15.2L16,12.6L21.6,14.2V17.6Q21.6,21.6 17.6,21.6Q11,21.2 6.9,17.1T2.4,6.4Q2.4,2.4 6.4,2.4Z",
    ),
    RESEAU_CELLULAIRE(
        FamilleIcones.SERVICES, R.string.icone_reseau_cellulaire, R.string.icone_reseau_cellulaire_mots,
        "T2.1 M12,8L7.4,21.4M12,8L16.6,21.4M9.2,16.2H14.8|P M9.9,7a2.1,2.1 0 1,0 4.2,0a2.1,2.1 0 1,0 -4.2,0Z|T1.9 M8,3.4Q5.6,7 8,10.6M16,3.4Q18.4,7 16,10.6M4.6,1.6Q0.8,7 4.6,12.4M19.4,1.6Q23.2,7 19.4,12.4",
    ),
    RADIO(
        FamilleIcones.SERVICES, R.string.icone_radio, R.string.icone_radio_mots,
        "T2.3 M8.4,8V1.8|P M7.8,7h8.4a1.8,1.8 0 0 1 1.8,1.8v11.4a1.8,1.8 0 0 1 -1.8,1.8h-8.4a1.8,1.8 0 0 1 -1.8,-1.8v-11.4a1.8,1.8 0 0 1 1.8,-1.8ZM8.4,9.4h7.2v3.8h-7.2Z|U1.5 M9,16H15M9,18.8H15",
    ),
    MECANICIEN(
        FamilleIcones.SERVICES, R.string.icone_mecanicien, R.string.icone_mecanicien_mots,
        "T4.4 M5,19L14,10|P M10,8a6,6 0 1,0 12,0a6,6 0 1,0 -12,0Z|U4 M16.6,7.4L23,1|V M4.25,18.8a0.95,0.95 0 1,0 1.9,0a0.95,0.95 0 1,0 -1.9,0Z",
    ),
    MAGASIN(
        FamilleIcones.SERVICES, R.string.icone_magasin, R.string.icone_magasin_mots,
        "P M4,3H20L22.4,9.6H1.6Z|P M3.6,11H20.4V21H3.6ZM6,13h6.2v4.4h-6.2ZM14.4,13h3.6v8h-3.6Z",
    ),
    RESTAURANT(
        FamilleIcones.SERVICES, R.string.icone_restaurant, R.string.icone_restaurant_mots,
        "T1.8 M4.6,2.8V8Q4.6,10.4 7.6,10.4T10.6,8V2.8M7.6,2.8V10|T2.5 M7.6,10.6V21.2M17,13V21.2|P M18.2,1.8V14.4H13.8Q13.6,5 18.2,1.8Z",
    ),
    INFORMATION(
        FamilleIcones.SERVICES, R.string.icone_information, R.string.icone_information_mots,
        "P M9.5,4.6a2.5,2.5 0 1,0 5,0a2.5,2.5 0 1,0 -5,0Z|P M8.6,9.2H14V18.6H16.2V21.6H8V18.6H10.2V12.2H8.6Z",
    ),
    POINT_DE_RENCONTRE(
        FamilleIcones.SERVICES, R.string.icone_point_de_rencontre, R.string.icone_point_de_rencontre_mots,
        "P M3.8,7.2a3.2,3.2 0 1,0 6.4,0a3.2,3.2 0 1,0 -6.4,0Z|P M13.8,7.2a3.2,3.2 0 1,0 6.4,0a3.2,3.2 0 1,0 -6.4,0Z|P M1.4,20Q1.4,12 7,12Q10.4,12 11.4,15V20Z|P M22.6,20Q22.6,12 17,12Q13.6,12 12.6,15V20Z",
    ),
    DECHETS(
        FamilleIcones.SERVICES, R.string.icone_dechets, R.string.icone_dechets_mots,
        "P M4.2,5h15.6a0.8,0.8 0 0 1 0.8,0.8v1.1999999999999997a0.8,0.8 0 0 1 -0.8,0.8h-15.6a0.8,0.8 0 0 1 -0.8,-0.8v-1.1999999999999997a0.8,0.8 0 0 1 0.8,-0.8Z|P M9.6,2.4h4.8a0.6,0.6 0 0 1 0.6,0.6v0.8a0.6,0.6 0 0 1 -0.6,0.6h-4.8a0.6,0.6 0 0 1 -0.6,-0.6v-0.8a0.6,0.6 0 0 1 0.6,-0.6Z|P M5,9H19L17.8,21.6H6.2Z|U1.6 M9.4,11.5L9.8,19M14.6,11.5L14.2,19",
    ),
    ACCES_ADAPTE(
        FamilleIcones.SERVICES, R.string.icone_acces_adapte, R.string.icone_acces_adapte_mots,
        "P M7.8999999999999995,3.8a2.3,2.3 0 1,0 4.6,0a2.3,2.3 0 1,0 -4.6,0Z|T2.5 M10.2,8V13.6H15.4L18,19.6L20.4,18.6M10.4,10.4H15|T2 M7.4,11.2A5.4,5.4 0 1 0 14.6,17.6",
    ),

    MINE_OU_CARRIERE(
        FamilleIcones.HISTOIRE, R.string.icone_mine_ou_carriere, R.string.icone_mine_ou_carriere_mots,
        "T2.6 M4.6,20.8L15,7.4|P M6,3.6Q16.6,1.6 21.4,14.4Q17.4,8.4 14.8,7.4Q12,5.2 6,3.6Z",
    ),
    MOULIN(
        FamilleIcones.HISTOIRE, R.string.icone_moulin, R.string.icone_moulin_mots,
        "P M9.4,10H14.6L17,22H7ZM10.8,18V22H13.2V18Z|T2.4 M12,9L4.6,2.6M12,9L19.4,2.6M12,9L4.6,15.4M12,9L19.4,15.4|V M11,9a1,1 0 1,0 2,0a1,1 0 1,0 -2,0Z",
    ),
    PONT_COUVERT(
        FamilleIcones.HISTOIRE, R.string.icone_pont_couvert, R.string.icone_pont_couvert_mots,
        "P M1.2,10L4.8,3.6H19.2L22.8,10H20.8V20.8H17V15.4Q17,12 12,12T7,15.4V20.8H3.2V10Z",
    ),
    CROIX_DE_CHEMIN(
        FamilleIcones.HISTOIRE, R.string.icone_croix_de_chemin, R.string.icone_croix_de_chemin_mots,
        "P M10.5,1.8H13.5V6.4H18.4V9.4H13.5V18H16.4V21.6H7.6V18H10.5V9.4H5.6V6.4H10.5Z",
    ),
    CIMETIERE(
        FamilleIcones.HISTOIRE, R.string.icone_cimetiere, R.string.icone_cimetiere_mots,
        "P M5,19V9Q5,2.4 12,2.4T19,9V19Z|U2 M12,6V14.6M8.8,9H15.2|P M3.1,19.4h17.8a0.5,0.5 0 0 1 0.5,0.5v1.6a0.5,0.5 0 0 1 -0.5,0.5h-17.8a0.5,0.5 0 0 1 -0.5,-0.5v-1.6a0.5,0.5 0 0 1 0.5,-0.5Z",
    ),
    FORT(
        FamilleIcones.HISTOIRE, R.string.icone_fort, R.string.icone_fort_mots,
        "P M2.6,3.6H7V6.8H9.8V3.6H14.2V6.8H17V3.6H21.4V21H15V16.4Q15,13.4 12,13.4T9,16.4V21H2.6Z",
    ),
    EPAVE(
        FamilleIcones.HISTOIRE, R.string.icone_epave, R.string.icone_epave_mots,
        "P M2.4,8.4L18.8,15.4L16.6,17.4H6Z|T2.1 M10.4,11.6L14,2.4|P M14.4,3.6L19.8,9.4L12.6,8.6Z|T2.1 M2.5,20.6q2.4,-2.4 4.75,0t4.75,0t4.75,0t4.75,0",
    ),
    BATIMENT_EN_RUINE(
        FamilleIcones.HISTOIRE, R.string.icone_batiment_en_ruine, R.string.icone_batiment_en_ruine_mots,
        "P M2.6,21V10.6L9,4.4L11.6,6.8L10,9.6L13,11.8L11.4,15L14,17.4V21ZM5.6,12.6V16H8.4V12.6Z|P M16,21V15.4L18.4,16.6L21.4,12.8V21Z",
    ),
    TOUR_A_FEU(
        FamilleIcones.HISTOIRE, R.string.icone_tour_a_feu, R.string.icone_tour_a_feu_mots,
        "P M6.6,5L12,1.4L17.4,5Z|P M7.8,5.6h8.4v3.6h-8.4Z|T1.9 M9.2,9L6,22M14.8,9L18,22M8.4,13L16.6,17.4M15.6,13L7.4,17.4",
    ),
    CABANE_A_SUCRE(
        FamilleIcones.HISTOIRE, R.string.icone_cabane_a_sucre, R.string.icone_cabane_a_sucre_mots,
        "P M12,8.4L22,14.6V21.6H2V14.6ZM9.8,16.4V21.6H14.2V16.4Z|P M9.4,6.6h5.2v3.6h-5.2Z|T1.9 M10,4.8Q8,3.4 10,1.6M14,4.8Q12,3.4 14,1.6",
    ),
    ANCIENNE_GARE(
        FamilleIcones.HISTOIRE, R.string.icone_ancienne_gare, R.string.icone_ancienne_gare_mots,
        "P M7.6,2h8.8a3,3 0 0 1 3,3v9.4a3,3 0 0 1 -3,3h-8.8a3,3 0 0 1 -3,-3v-9.4a3,3 0 0 1 3,-3ZM7.8,4.8h8.4a0.8,0.8 0 0 1 0.8,0.8v3.1999999999999997a0.8,0.8 0 0 1 -0.8,0.8h-8.4a0.8,0.8 0 0 1 -0.8,-0.8v-3.1999999999999997a0.8,0.8 0 0 1 0.8,-0.8ZM6.799999999999999,13.4a1.4,1.4 0 1,0 2.8,0a1.4,1.4 0 1,0 -2.8,0ZM14.4,13.4a1.4,1.4 0 1,0 2.8,0a1.4,1.4 0 1,0 -2.8,0Z|T2.2 M8,18.2L5,22M16,18.2L19,22M7.4,20H16.6",
    ),
    PANNEAU_D_INTERPRETATION(
        FamilleIcones.HISTOIRE, R.string.icone_panneau_d_interpretation, R.string.icone_panneau_d_interpretation_mots,
        "P M3.2,3h17.6a1.2,1.2 0 0 1 1.2,1.2v9.6a1.2,1.2 0 0 1 -1.2,1.2h-17.6a1.2,1.2 0 0 1 -1.2,-1.2v-9.6a1.2,1.2 0 0 1 1.2,-1.2Z|U1.7 M5.4,7H18.6M5.4,11H14.6|P M5,15h2.7v7h-2.7Z|P M16.3,15h2.7v7h-2.7Z",
    ),
    ;

    companion object {
        private val parNom = entries.associateBy { it.name }

        /** Nul sans icône, ou si [nom] est inconnu, par exemple dans le fichier d'une autre application. */
        fun deNom(nom: String?) = parNom[nom]
    }
}

/** Icône et les textes où la chercher, en plus de son nom scientifique. */
data class IconeCherchable(val icone: IconePoint, val nom: String, val mots: String, val famille: String)

private val SEPARATEUR = Regex("[^a-z0-9]+")
private val ACCENTS = Regex("\\p{Mn}+")

private fun decouper(texte: String): List<String> =
    Normalizer.normalize(texte.lowercase().replace("œ", "oe"), Normalizer.Form.NFD)
        .replace(ACCENTS, "").split(SEPARATEUR).filter { it.isNotEmpty() }

/**
 * Icônes dont chaque mot de [texte] commence un mot du nom, puis des autres mots, puis de la catégorie.
 * Sans égard aux accents, à la casse, au pluriel, ni aux petits mots. Toutes si [texte] est vide.
 */
fun filtrerIcones(texte: String, icones: List<IconeCherchable>): List<IconePoint> {
    val tous = decouper(texte)
    val cherches = tous.filter { it.length > 2 }.ifEmpty { tous }.map { if (it.length > 3) it.trimEnd('s', 'x') else it }
    // « laffut » : l'apostrophe est souvent oubliée.
    fun List<String>.contient(mot: String) =
        any { it.startsWith(mot) || (mot.length > 4 && mot[0] in "ld" && it.startsWith(mot.drop(1))) }
    return icones.mapNotNull { (icone, nom, mots, famille) ->
        val duNom = decouper(nom)
        val desMots = duNom + decouper(mots) + decouper(icone.latin.orEmpty())
        val tousLesMots = desMots + decouper(famille)
        val rang = when {
            cherches.all(duNom::contient) -> 0
            cherches.all(desMots::contient) -> 1
            cherches.all(tousLesMots::contient) -> 2
            else -> return@mapNotNull null
        }
        rang to icone
    }.sortedBy { it.first }.map { it.second }
}
