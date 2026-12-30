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
import ca.territoirelibre.app.BuildConfig
import ca.territoirelibre.app.R
import ca.territoirelibre.app.conditions.ReponseConditions
import ca.territoirelibre.app.conditions.VERSION_CONDITIONS
import ca.territoirelibre.app.conditions.reponseEnregistree
import ca.territoirelibre.app.territoire.GroupeStatuts
import ca.territoirelibre.app.territoire.GroupeTerritoires
import ca.territoirelibre.app.territoire.TypeMunicipal
import ca.territoirelibre.app.territoire.Vocation
import ca.territoirelibre.app.ui.Theme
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
    val statut: Boolean = true,
    val affectation: Boolean = false,
    val territoires: Boolean = true,
    /** Propriétés municipales, qui ne font pas partie du territoire public. */
    val municipal: Boolean = false,
    /** Sentiers mis en évidence. La carte de base les montre toujours, en plus discret et sans nom. */
    val sentiers: Boolean = false,
    /** Types que l'utilisateur ne veut pas voir sur la carte. Le statut du lieu, lui, les donne toujours. */
    val statutsMasques: Set<GroupeStatuts> = emptySet(),
    val vocationsMasquees: Set<Vocation> = emptySet(),
    val territoiresMasques: Set<GroupeTerritoires> = emptySet(),
    /** Les terrains non aménagés sont à activer à part : sans leurs limites, il est facile d'en sortir. */
    val municipalMasques: Set<TypeMunicipal> = setOf(TypeMunicipal.NON_AMENAGE),
    /** Couches facultatives cachées. Une couche tout juste installée est donc visible. */
    /** Couches qui ne sont pas dans leur état de départ : cachées, ou affichées si le catalogue les cache d'office. */
    val facultativesInversees: Set<String> = emptySet(),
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

enum class FormatCoordonnees(@param:StringRes val libelle: Int) {
    DECIMAL(R.string.coordonnees_decimal),
    MINUTES(R.string.coordonnees_minutes),
    SECONDES(R.string.coordonnees_secondes),
}

/** Seule partie du menu des couches ouverte au départ. */
const val SECTION_FAVORIS = "favoris"

/** Choix qui ne dépendent pas de la carte. */
data class Reglages(
    val theme: Theme = Theme.SYSTEME,
    val coordonnees: FormatCoordonnees = FormatCoordonnees.DECIMAL,
    val ecranAllume: Boolean = false,
    val performance: ModePerformance = ModePerformance.NORMAL,
    val wifiSeulement: Boolean = false,
    val verifierMisesAJour: Boolean = true,
    /** Couches épinglées en haut du menu, dans l'ordre : les `id` de `CoucheMenu`. */
    val favoris: List<String> = emptyList(),
    /** Parties du menu des couches laissées ouvertes : les `cle` de `SectionMenu`. */
    val sectionsOuvertes: Set<String> = setOf(SECTION_FAVORIS),
    /** Moment de la dernière vérification terminée, en millisecondes, ou 0. */
    val derniereVerification: Long = 0,
    /** `versionCode` dont les nouveautés ont été vues, ou 0. */
    val versionVue: Int = 0,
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
private val SENTIERS = booleanPreferencesKey("sentiers")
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
private val PERFORMANCE = stringPreferencesKey("performance")
private val WIFI_SEULEMENT = booleanPreferencesKey("wifi_seulement")
private val VERIFIER = booleanPreferencesKey("verifier_mises_a_jour")
private val FAVORIS = stringPreferencesKey("favoris")
private val SECTIONS_OUVERTES = stringSetPreferencesKey("sections_ouvertes")
private val DERNIERE_VERIFICATION = longPreferencesKey("derniere_verification")
private val VERSION_VUE = intPreferencesKey("version_vue")
private val CONDITIONS = stringPreferencesKey("conditions")
private val CONDITIONS_VERSION = intPreferencesKey("conditions_version")
private val POSITION_DEMANDEE = booleanPreferencesKey("position_demandee")
private val DERNIER_GROUPE = longPreferencesKey("dernier_groupe")

/** Types enregistrés par leur nom. Un nom que cette version ne connaît pas est ignoré. */
private inline fun <reified T : Enum<T>> Preferences.types(cle: Preferences.Key<Set<String>>, defaut: Set<T>): Set<T> =
    this[cle]?.let { noms -> enumValues<T>().filter { it.name in noms }.toSet() } ?: defaut

private fun <T : Enum<T>> MutablePreferences.retenir(cle: Preferences.Key<Set<String>>, types: Set<T>) {
    this[cle] = types.map { it.name }.toSet()
}

internal fun Preferences.affichage(): Affichage {
    val defaut = Affichage()
    return Affichage(
        satellite = this[SATELLITE] ?: defaut.satellite,
        statut = this[STATUT] ?: defaut.statut,
        affectation = this[AFFECTATION] ?: defaut.affectation,
        territoires = this[TERRITOIRES] ?: defaut.territoires,
        municipal = this[MUNICIPAL] ?: defaut.municipal,
        sentiers = this[SENTIERS] ?: defaut.sentiers,
        statutsMasques = types(STATUTS_MASQUES, defaut.statutsMasques),
        vocationsMasquees = types(VOCATIONS_MASQUEES, defaut.vocationsMasquees),
        territoiresMasques = types(TERRITOIRES_MASQUES, defaut.territoiresMasques),
        municipalMasques = types(MUNICIPAL_MASQUES, defaut.municipalMasques),
        facultativesInversees = this[FACULTATIVES_MASQUEES] ?: defaut.facultativesInversees,
        classesInversees = this[CLASSES_INVERSEES] ?: defaut.classesInversees,
        opacite = this[OPACITE]?.coerceIn(OPACITES) ?: defaut.opacite,
    )
}

internal fun Preferences.reglages(): Reglages {
    val defaut = Reglages()
    return Reglages(
        theme = Theme.entries.find { it.name == this[THEME] } ?: defaut.theme,
        coordonnees = FormatCoordonnees.entries.find { it.name == this[COORDONNEES] } ?: defaut.coordonnees,
        ecranAllume = this[ECRAN_ALLUME] ?: defaut.ecranAllume,
        performance = ModePerformance.entries.find { it.name == this[PERFORMANCE] } ?: defaut.performance,
        wifiSeulement = this[WIFI_SEULEMENT] ?: defaut.wifiSeulement,
        verifierMisesAJour = this[VERIFIER] ?: defaut.verifierMisesAJour,
        // Aucun identifiant ne contient de virgule.
        favoris = this[FAVORIS]?.split(',')?.filter { it.isNotEmpty() }?.distinct() ?: defaut.favoris,
        sectionsOuvertes = this[SECTIONS_OUVERTES] ?: defaut.sectionsOuvertes,
        derniereVerification = this[DERNIERE_VERIFICATION] ?: defaut.derniereVerification,
        versionVue = this[VERSION_VUE] ?: defaut.versionVue,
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

/** Groupe choisi pour le dernier point ajouté, ou nul. Il a pu être supprimé depuis. */
suspend fun Context.dernierGroupe(): Long? = lire { it[DERNIER_GROUPE] }.first()

suspend fun Context.retenirDernierGroupe(groupe: Long?) = ecrire {
    if (groupe == null) it.remove(DERNIER_GROUPE) else it[DERNIER_GROUPE] = groupe
}

suspend fun Context.retenirVersionVue() = changerReglages { it.copy(versionVue = BuildConfig.VERSION_CODE) }

/** À appeler à chaque ouverture, avant la réponse aux conditions. */
suspend fun Context.reconnaitreInstallationNeuve() = ecrire { it.reconnaitreInstallationNeuve(BuildConfig.VERSION_CODE) }

/**
 * Une installation neuve n'a pas de nouveautés à annoncer. Une version d'avant ce réglage n'a rien retenu non plus, mais
 * son utilisateur a déjà répondu aux conditions.
 */
internal fun MutablePreferences.reconnaitreInstallationNeuve(version: Int) {
    if (this[VERSION_VUE] == null && this[CONDITIONS] == null) this[VERSION_VUE] = version
}

suspend fun Context.retenirConditions(reponse: ReponseConditions) = ecrire {
    it[CONDITIONS] = reponse.name
    it[CONDITIONS_VERSION] = VERSION_CONDITIONS
}

/** Chaque champ d'[Affichage] doit être écrit ici et lu dans [affichage] : un test le vérifie. */
internal fun MutablePreferences.retenir(affichage: Affichage) {
    this[SATELLITE] = affichage.satellite
    this[STATUT] = affichage.statut
    this[AFFECTATION] = affichage.affectation
    this[TERRITOIRES] = affichage.territoires
    this[MUNICIPAL] = affichage.municipal
    this[SENTIERS] = affichage.sentiers
    retenir(STATUTS_MASQUES, affichage.statutsMasques)
    retenir(VOCATIONS_MASQUEES, affichage.vocationsMasquees)
    retenir(TERRITOIRES_MASQUES, affichage.territoiresMasques)
    retenir(MUNICIPAL_MASQUES, affichage.municipalMasques)
    this[FACULTATIVES_MASQUEES] = affichage.facultativesInversees
    this[CLASSES_INVERSEES] = affichage.classesInversees
    this[OPACITE] = affichage.opacite
}

/** Tous les champs de [Reglages], sauf la réponse aux conditions. */
internal fun MutablePreferences.retenir(reglages: Reglages) {
    this[THEME] = reglages.theme.name
    this[COORDONNEES] = reglages.coordonnees.name
    this[ECRAN_ALLUME] = reglages.ecranAllume
    this[PERFORMANCE] = reglages.performance.name
    this[WIFI_SEULEMENT] = reglages.wifiSeulement
    this[VERIFIER] = reglages.verifierMisesAJour
    this[FAVORIS] = reglages.favoris.joinToString(",")
    this[SECTIONS_OUVERTES] = reglages.sectionsOuvertes
    this[DERNIERE_VERIFICATION] = reglages.derniereVerification
    this[VERSION_VUE] = reglages.versionVue
}

/** [changer] reçoit les valeurs enregistrées, et non celles de l'écran, pour ne perdre aucun choix rapide. */
suspend fun Context.changerAffichage(changer: (Affichage) -> Affichage) = ecrire { it.retenir(changer(it.affichage())) }

/** Même principe que [changerAffichage]. */
suspend fun Context.changerReglages(changer: (Reglages) -> Reglages) = ecrire { it.retenir(changer(it.reglages())) }
