package ca.territoirelibre.app.territoire

/** Terrain privé : plus foncé que l'« Utilisation spécifique » de la légende. Sert aussi à la corbeille des cartes. */
internal const val COULEUR_PRIVE = 0xFFB3261E.toInt()

/** Lac ou rivière. Plus vif que le bleu de l'application, qui est aussi celui des réserves fauniques. */
internal const val COULEUR_EAU = 0xFF1F7FBF.toInt()

/** Aucune autre couche ni aucun groupe de points n'a cette couleur. */
const val COULEUR_MUNICIPALE = 0xFFC2187A.toInt()

/** Fond des terrains non aménagés, plus discret que celui des parcs. */
const val COULEUR_MUNICIPALE_PALE = 0xFFF8CFE4.toInt()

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

private fun groupe(categorie: Categorie?) =
    GroupeTerritoires.entries.find { categorie in it.categories } ?: GroupeTerritoires.AUTRE
