package ca.territoirelibre.app.parametres

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ca.territoirelibre.app.R
import ca.territoirelibre.app.carte.GroupeStatuts
import ca.territoirelibre.app.carte.GroupeTerritoires
import ca.territoirelibre.app.carte.TypeMunicipal
import ca.territoirelibre.app.carte.Vocation
import ca.territoirelibre.app.conditions.ReponseConditions
import ca.territoirelibre.app.conditions.VERSION_CONDITIONS
import ca.territoirelibre.app.conditions.reponseEnregistree
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.reglages by preferencesDataStore(
    name = "reglages",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Ce que la carte montre. Conservé d'une utilisation à l'autre. */
data class Affichage(
    val satellite: Boolean = false,
    /** Statut des terres, public ou privé. Jamais en même temps que [affectation] : les couleurs se mêleraient. */
    val statut: Boolean = false,
    val affectation: Boolean = true,
    val territoires: Boolean = true,
    /** Propriétés municipales, qui ne font pas partie du territoire public. */
    val municipal: Boolean = false,
    /** Types que l'utilisateur ne veut pas voir sur la carte. Le statut du lieu, lui, les donne toujours. */
    val statutsMasques: Set<GroupeStatuts> = emptySet(),
    val vocationsMasquees: Set<Vocation> = emptySet(),
    val territoiresMasques: Set<GroupeTerritoires> = emptySet(),
    /** Les terrains non aménagés sont à activer à part : sans leurs limites, il est facile d'en sortir. */
    val municipalMasques: Set<TypeMunicipal> = setOf(TypeMunicipal.NON_AMENAGE),
    /** Couches facultatives cachées. Une couche tout juste installée est donc visible. */
    val facultativesMasquees: Set<String> = emptySet(),
    /** Classes de ces couches dont la visibilité est le contraire de celle prévue par le catalogue. */
    val classesInversees: Set<String> = emptySet(),
    /** Opacité du territoire en pourcentage, parmi [OPACITES]. */
    val opacite: Int = 50,
) {
    fun avecStatut(visible: Boolean) = copy(statut = visible, affectation = affectation && !visible)

    fun avecAffectation(visible: Boolean) = copy(affectation = visible, statut = statut && !visible)
}

/** Jamais 0 : une couche affichée mais invisible ferait croire à une absence de données. */
val OPACITES = 10..100

/** Les noms de ces choix sont enregistrés sur l'appareil : ne pas les renommer. */
enum class Theme(@param:StringRes val libelle: Int) {
    SYSTEME(R.string.theme_systeme),
    CLAIR(R.string.theme_clair),
    SOMBRE(R.string.theme_sombre),
}

enum class FormatCoordonnees(@param:StringRes val libelle: Int) {
    DECIMAL(R.string.coordonnees_decimal),
    MINUTES(R.string.coordonnees_minutes),
    SECONDES(R.string.coordonnees_secondes),
}

/** Choix qui ne dépendent pas de la carte. */
data class Reglages(
    val theme: Theme = Theme.SYSTEME,
    val coordonnees: FormatCoordonnees = FormatCoordonnees.DECIMAL,
    val ecranAllume: Boolean = false,
    val wifiSeulement: Boolean = false,
    val verifierMisesAJour: Boolean = true,
    /** Moment de la dernière vérification terminée, en millisecondes, ou 0. */
    val derniereVerification: Long = 0,
    /** Réponse à l'avis de la première ouverture, ou nul s'il faut le montrer. Changée par [retenirConditions]. */
    val conditions: ReponseConditions? = null,
)

/** Réglages actuels, fournis à tous les écrans par l'activité. */
val LocalReglages = staticCompositionLocalOf { Reglages() }

private val SATELLITE = booleanPreferencesKey("satellite")
private val STATUT = booleanPreferencesKey("statut")
private val AFFECTATION = booleanPreferencesKey("affectation")
private val TERRITOIRES = booleanPreferencesKey("territoires")
private val MUNICIPAL = booleanPreferencesKey("municipal")
// Noms de `GroupeStatuts`, de `Vocation`, de `GroupeTerritoires` et de `TypeMunicipal` : ne pas les renommer.
private val STATUTS_MASQUES = stringSetPreferencesKey("statuts_masques")
private val VOCATIONS_MASQUEES = stringSetPreferencesKey("vocations_masquees")
private val TERRITOIRES_MASQUES = stringSetPreferencesKey("territoires_masques")
private val MUNICIPAL_MASQUES = stringSetPreferencesKey("municipal_masques")
private val FACULTATIVES_MASQUEES = stringSetPreferencesKey("facultatives_masquees")
private val CLASSES_INVERSEES = stringSetPreferencesKey("classes_inversees")
private val OPACITE = intPreferencesKey("opacite")
private val THEME = stringPreferencesKey("theme")
private val COORDONNEES = stringPreferencesKey("coordonnees")
private val ECRAN_ALLUME = booleanPreferencesKey("ecran_allume")
private val WIFI_SEULEMENT = booleanPreferencesKey("wifi_seulement")
private val VERIFIER = booleanPreferencesKey("verifier_mises_a_jour")
private val DERNIERE_VERIFICATION = longPreferencesKey("derniere_verification")
private val CONDITIONS = stringPreferencesKey("conditions")
private val CONDITIONS_VERSION = intPreferencesKey("conditions_version")
private val POSITION_DEMANDEE = booleanPreferencesKey("position_demandee")

private fun Preferences.affichage(): Affichage {
    val defaut = Affichage()
    return Affichage(
        satellite = this[SATELLITE] ?: defaut.satellite,
        statut = this[STATUT] ?: defaut.statut,
        affectation = this[AFFECTATION] ?: defaut.affectation,
        territoires = this[TERRITOIRES] ?: defaut.territoires,
        municipal = this[MUNICIPAL] ?: defaut.municipal,
        statutsMasques = GroupeStatuts.entries.filter { it.name in this[STATUTS_MASQUES].orEmpty() }.toSet(),
        vocationsMasquees = Vocation.entries.filter { it.name in this[VOCATIONS_MASQUEES].orEmpty() }.toSet(),
        territoiresMasques = GroupeTerritoires.entries.filter { it.name in this[TERRITOIRES_MASQUES].orEmpty() }.toSet(),
        municipalMasques = this[MUNICIPAL_MASQUES]?.let { noms -> TypeMunicipal.entries.filter { it.name in noms }.toSet() }
            ?: defaut.municipalMasques,
        facultativesMasquees = this[FACULTATIVES_MASQUEES] ?: defaut.facultativesMasquees,
        classesInversees = this[CLASSES_INVERSEES] ?: defaut.classesInversees,
        opacite = this[OPACITE]?.coerceIn(OPACITES) ?: defaut.opacite,
    )
}

private fun Preferences.reglages(): Reglages {
    val defaut = Reglages()
    return Reglages(
        theme = Theme.entries.find { it.name == this[THEME] } ?: defaut.theme,
        coordonnees = FormatCoordonnees.entries.find { it.name == this[COORDONNEES] } ?: defaut.coordonnees,
        ecranAllume = this[ECRAN_ALLUME] ?: defaut.ecranAllume,
        wifiSeulement = this[WIFI_SEULEMENT] ?: defaut.wifiSeulement,
        verifierMisesAJour = this[VERIFIER] ?: defaut.verifierMisesAJour,
        derniereVerification = this[DERNIERE_VERIFICATION] ?: defaut.derniereVerification,
        conditions = reponseEnregistree(this[CONDITIONS], this[CONDITIONS_VERSION]),
    )
}

private fun <T> Context.lire(extraire: (Preferences) -> T): Flow<T> = reglages.data
    .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
    .map(extraire)
    .distinctUntilChanged()

private suspend fun Context.ecrire(modifier: (MutablePreferences) -> Unit) {
    try {
        reglages.edit { modifier(it) }
    } catch (_: IOException) {
        // Stockage plein : le choix n'est pas retenu, mais l'application reste utilisable.
    }
}

fun Context.lireAffichage(): Flow<Affichage> = lire { it.affichage() }

fun Context.lireReglages(): Flow<Reglages> = lire { it.reglages() }

/** Vrai si l'utilisateur a déjà répondu à la demande d'accès à la position, faite d'office une seule fois. */
suspend fun Context.positionDejaDemandee(): Boolean = lire { it[POSITION_DEMANDEE] == true }.first()

suspend fun Context.retenirDemandePosition() = ecrire { it[POSITION_DEMANDEE] = true }

suspend fun Context.retenirConditions(reponse: ReponseConditions) = ecrire {
    it[CONDITIONS] = reponse.name
    it[CONDITIONS_VERSION] = VERSION_CONDITIONS
}

/** [changer] reçoit les valeurs enregistrées, et non celles de l'écran, pour ne perdre aucun choix rapide. */
suspend fun Context.changerAffichage(changer: (Affichage) -> Affichage) = ecrire {
    val nouveau = changer(it.affichage())
    it[SATELLITE] = nouveau.satellite
    it[STATUT] = nouveau.statut
    it[AFFECTATION] = nouveau.affectation
    it[TERRITOIRES] = nouveau.territoires
    it[MUNICIPAL] = nouveau.municipal
    it[STATUTS_MASQUES] = nouveau.statutsMasques.map { type -> type.name }.toSet()
    it[VOCATIONS_MASQUEES] = nouveau.vocationsMasquees.map { type -> type.name }.toSet()
    it[TERRITOIRES_MASQUES] = nouveau.territoiresMasques.map { type -> type.name }.toSet()
    it[MUNICIPAL_MASQUES] = nouveau.municipalMasques.map { type -> type.name }.toSet()
    it[FACULTATIVES_MASQUEES] = nouveau.facultativesMasquees
    it[CLASSES_INVERSEES] = nouveau.classesInversees
    it[OPACITE] = nouveau.opacite
}

/** Même principe que [changerAffichage]. */
suspend fun Context.changerReglages(changer: (Reglages) -> Reglages) = ecrire {
    val nouveau = changer(it.reglages())
    it[THEME] = nouveau.theme.name
    it[COORDONNEES] = nouveau.coordonnees.name
    it[ECRAN_ALLUME] = nouveau.ecranAllume
    it[WIFI_SEULEMENT] = nouveau.wifiSeulement
    it[VERIFIER] = nouveau.verifierMisesAJour
    it[DERNIERE_VERIFICATION] = nouveau.derniereVerification
}
