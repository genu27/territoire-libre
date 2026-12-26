package ca.territoirelibre.app.carte

internal const val BLANC = 0xFFFFFFFF.toInt()

/** Texte et contours sur un fond clair. */
internal const val ENCRE = 0xFF1A1C1E.toInt()

/** Halo et contours sur un fond foncé. */
internal const val NUIT = 0xFF101214.toInt()

/** Position et territoire entouré. */
internal const val BLEU = 0xFF1668D6.toInt()

/** Noms des points et des zones, lisibles sur la carte et sur l'imagerie. */
internal fun couleurTexte(fondFonce: Boolean) = if (fondFonce) BLANC else ENCRE

internal fun couleurHalo(fondFonce: Boolean) = if (fondFonce) NUIT else BLANC
