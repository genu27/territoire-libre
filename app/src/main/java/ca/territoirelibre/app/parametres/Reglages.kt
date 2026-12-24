package ca.territoirelibre.app.parametres

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.reglages by preferencesDataStore(
    name = "reglages",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Ce que la carte montre. Conservé d'une utilisation à l'autre. */
data class Affichage(
    val satellite: Boolean = false,
    val affectation: Boolean = true,
    val territoires: Boolean = true,
)

private val SATELLITE = booleanPreferencesKey("satellite")
private val AFFECTATION = booleanPreferencesKey("affectation")
private val TERRITOIRES = booleanPreferencesKey("territoires")

private fun Preferences.affichage(): Affichage {
    val defaut = Affichage()
    return Affichage(
        satellite = this[SATELLITE] ?: defaut.satellite,
        affectation = this[AFFECTATION] ?: defaut.affectation,
        territoires = this[TERRITOIRES] ?: defaut.territoires,
    )
}

fun Context.lireAffichage(): Flow<Affichage> = reglages.data
    .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
    .map { it.affichage() }

/** [changer] reçoit les valeurs enregistrées, et non celles de l'écran, pour ne perdre aucun choix rapide. */
suspend fun Context.changerAffichage(changer: (Affichage) -> Affichage) {
    try {
        reglages.edit {
            val nouveau = changer(it.affichage())
            it[SATELLITE] = nouveau.satellite
            it[AFFECTATION] = nouveau.affectation
            it[TERRITOIRES] = nouveau.territoires
        }
    } catch (_: IOException) {
        // Stockage plein : le choix n'est pas retenu, mais la carte reste utilisable.
    }
}
