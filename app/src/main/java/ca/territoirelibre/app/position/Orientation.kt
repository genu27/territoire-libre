package ca.territoirelibre.app.position

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/** Direction du haut de l'écran. [azimut] : degrés depuis le nord magnétique, vers l'est. */
data class Orientation(val azimut: Float, val fiabilite: Fiabilite)

/** [demiAngle] : ouverture du faisceau de chaque côté de la direction, en degrés. */
enum class Fiabilite(val demiAngle: Int) { BONNE(25), MOYENNE(35), FAIBLE(50) }

/** Au-delà de cette erreur en degrés, la direction tromperait plus qu'elle n'aiderait. */
private const val ERREUR_MAXIMALE = 60f

/** Un écart plus petit ne redessine pas la carte. */
private const val ECART_MINIMAL = 2f

/** En dessous, le bord de l'écran est presque vertical et ne donne plus de direction. */
private const val HORIZONTALE_MINIMALE = 0.5f

/**
 * Fiabilité selon l'état du magnétomètre et l'erreur estimée en degrés, si l'appareil la donne.
 * Nulle si la boussole est inutilisable.
 */
internal fun fiabilite(etat: Int, erreur: Float?): Fiabilite? {
    val selonEtat = when (etat) {
        SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> Fiabilite.BONNE
        SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> Fiabilite.MOYENNE
        SensorManager.SENSOR_STATUS_ACCURACY_LOW -> Fiabilite.FAIBLE
        else -> return null
    }
    if (erreur == null) return selonEtat
    if (erreur > ERREUR_MAXIMALE) return null
    val selonErreur = Fiabilite.entries.firstOrNull { erreur <= it.demiAngle } ?: Fiabilite.FAIBLE
    return maxOf(selonEtat, selonErreur)
}

/**
 * Azimut du haut de l'écran, d'après la [matrice] 3 × 3 de l'appareil et la [rotation] de l'écran.
 * Calculé avec le bord horizontal de l'écran : le résultat reste juste que le téléphone soit à plat ou debout.
 */
internal fun azimut(matrice: FloatArray, rotation: Int): Float? {
    // Colonne de l'axe de l'appareil qui pointe vers la droite de l'écran : 0 pour x, 1 pour y.
    val axe = if (rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270) 1 else 0
    val signe = if (rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_180) -1 else 1
    val est = signe * matrice[axe]
    val nord = signe * matrice[3 + axe]
    if (hypot(est, nord) < HORIZONTALE_MINIMALE) return null
    // L'avant est à un quart de tour à gauche de la droite.
    return versAzimut((atan2(-nord, est) * 180 / PI).toFloat())
}

internal fun versAzimut(degres: Float): Float = degres.mod(360f)

/** Plus petit angle entre deux azimuts. */
internal fun ecartAzimut(a: Float, b: Float): Float = abs((a - b + 180f).mod(360f) - 180f)

/**
 * Orientation donnée par les capteurs de l'appareil, sans réseau ni autorisation. Nulle si elle est inconnue ou
 * trop peu fiable. Les capteurs s'arrêtent avec la collecte. À collecter sur le fil principal.
 */
fun Context.suivreOrientation(rotation: () -> Int): Flow<Orientation?> = callbackFlow {
    trySend(null)
    val gestionnaire = getSystemService(SensorManager::class.java)
    val aimant = gestionnaire.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    val vecteur = gestionnaire.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        ?: gestionnaire.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
    val ecouteur = object : SensorEventListener {
        private val matrice = FloatArray(9)
        private var etat = SensorManager.SENSOR_STATUS_UNRELIABLE
        private var derniere: Orientation? = null

        override fun onSensorChanged(evenement: SensorEvent) {
            if (evenement.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
                etat = evenement.accuracy
                return
            }
            SensorManager.getRotationMatrixFromVector(matrice, evenement.values)
            // Zéro ou moins : l'appareil ne connaît pas l'erreur.
            val erreur = evenement.values.getOrNull(4)?.takeIf { it > 0 }?.let { (it * 180 / PI).toFloat() }
            val fiabilite = fiabilite(etat, erreur)
            val azimut = azimut(matrice, rotation())
            val nouvelle = if (fiabilite != null && azimut != null) Orientation(azimut, fiabilite) else null
            val avant = derniere
            val semblable = nouvelle != null && avant != null && nouvelle.fiabilite == avant.fiabilite &&
                ecartAzimut(nouvelle.azimut, avant.azimut) < ECART_MINIMAL
            if (semblable) return
            derniere = nouvelle
            trySend(nouvelle)
        }

        override fun onAccuracyChanged(capteur: Sensor, precision: Int) {
            if (capteur.type == Sensor.TYPE_MAGNETIC_FIELD) etat = precision
        }
    }
    if (aimant != null && vecteur != null) {
        gestionnaire.registerListener(ecouteur, aimant, SensorManager.SENSOR_DELAY_NORMAL)
        gestionnaire.registerListener(ecouteur, vecteur, SensorManager.SENSOR_DELAY_UI)
    }
    awaitClose { gestionnaire.unregisterListener(ecouteur) }
}.conflate().distinctUntilChanged()
