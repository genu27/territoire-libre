package ca.territoirelibre.app.parametres

import androidx.annotation.StringRes
import ca.territoirelibre.app.R
import ca.territoirelibre.app.position.Cadence

/**
 * Équilibre entre la fluidité et la pile. Les noms sont enregistrés sur l'appareil : ne pas les renommer.
 * [faisceau] : millisecondes entre deux mouvements du faisceau de direction, qui redessinent toute la carte. Nul sans faisceau.
 * [imagesParSeconde] : limite de la carte, ou nul. Une limite rend toujours le déplacement moins fluide.
 */
enum class ModePerformance(
    @param:StringRes val libelle: Int,
    @param:StringRes val detail: Int,
    val cadence: Cadence,
    val faisceau: Long?,
    val imagesParSeconde: Int?,
) {
    ELEVEE(R.string.performance_elevee, R.string.performance_elevee_detail, Cadence.RAPIDE, 100, null),
    NORMAL(R.string.performance_normal, R.string.performance_normal_detail, Cadence.NORMALE, 200, null),
    ECONOMIE(R.string.performance_economie, R.string.performance_economie_detail, Cadence.ECONOME, null, 30),
}
