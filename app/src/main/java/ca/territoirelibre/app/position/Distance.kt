package ca.territoirelibre.app.position

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ca.territoirelibre.app.R
import ca.territoirelibre.app.geo.distance
import ca.territoirelibre.app.geo.relevement
import ca.territoirelibre.app.ui.nombre
import kotlin.math.roundToInt

internal enum class Direction(@StringRes val libelle: Int) {
    NORD(R.string.direction_nord),
    NORD_EST(R.string.direction_nord_est),
    EST(R.string.direction_est),
    SUD_EST(R.string.direction_sud_est),
    SUD(R.string.direction_sud),
    SUD_OUEST(R.string.direction_sud_ouest),
    OUEST(R.string.direction_ouest),
    NORD_OUEST(R.string.direction_nord_ouest),
    ;

    companion object {
        /** La plus proche du [relevement], en degrés. */
        fun de(relevement: Int) = entries[(relevement / 45.0).roundToInt() % entries.size]
    }
}

/** 999,6 m s'arrondirait à « 1000 m ». */
internal fun enKm(metres: Double) = metres >= 999.5

@Composable
internal fun longueur(metres: Double): String =
    if (enKm(metres)) {
        stringResource(R.string.longueur_km, nombre(metres / 1000))
    } else {
        stringResource(R.string.longueur_m, metres.roundToInt())
    }

/**
 * Distance et relèvement d'un endroit à partir de la position.
 * En deçà de la précision du GPS, la direction n'a plus de sens et n'est pas donnée.
 */
@Composable
fun DistanceDepuisPosition(depuis: EtatPosition.Connue, latitude: Double, longitude: Double) {
    val position = depuis.position
    val metres = distance(position.latitude, position.longitude, latitude, longitude)
    val marge = position.precision?.toDouble() ?: 0.0
    val proche = metres <= marge
    val longueur = longueur(if (proche) marge else metres)
    Column {
        Ligne(
            when {
                depuis.minutes != null && proche -> stringResource(R.string.distance_proche_perimee, longueur, depuis.minutes)
                depuis.minutes != null -> stringResource(R.string.distance_perimee, longueur, depuis.minutes)
                proche -> stringResource(R.string.distance_proche, longueur)
                marge > PRECISION_FAIBLE -> stringResource(R.string.distance_approximative, longueur)
                else -> stringResource(R.string.distance, longueur)
            },
        )
        if (!proche) {
            val degres = relevement(position.latitude, position.longitude, latitude, longitude)
            Ligne(stringResource(R.string.relevement, degres, stringResource(Direction.de(degres).libelle)))
        }
    }
}

@Composable
private fun Ligne(texte: String) = Text(texte, style = MaterialTheme.typography.bodyMedium)
