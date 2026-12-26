package ca.territoirelibre.app.position

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.LocationManager.GPS_PROVIDER
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import ca.territoirelibre.app.geo.Endroit
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds

/** [precision] : rayon en mètres, nul si l'appareil ne le donne pas. [instant] : temps écoulé depuis le démarrage. */
data class Position(val latitude: Double, val longitude: Double, val precision: Float?, val instant: Duration) {
    val endroit get() = Endroit(latitude, longitude)
}

sealed interface EtatPosition {
    data object NonAutorisee : EtatPosition
    data object SansGps : EtatPosition
    data object Desactivee : EtatPosition
    data object Recherche : EtatPosition

    /**
     * [minutes] : âge d'une position qui n'est plus à jour, nul si elle l'est.
     * [exacte] : faux si l'utilisateur n'a autorisé que la position approximative.
     */
    data class Connue(val position: Position, val minutes: Int?, val exacte: Boolean) : EtatPosition {
        /** Vrai si elle dit où se trouve l'appareil en ce moment, et non aux environs ou plus tôt. */
        val actuelle get() = exacte && minutes == null
    }
}

val AUTORISATIONS_POSITION = arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION)

/** Au-delà de ce rayon en mètres, la position ne permet plus de dire sur quel terrain on se trouve. */
const val PRECISION_FAIBLE = 500f

/** Qualité de la position, de 3 (précise) à 0 (signal perdu), pour l'indicateur du bandeau. */
fun niveauGps(precision: Float?, perimee: Boolean): Int = when {
    perimee -> 0
    precision == null -> 1
    precision <= 10f -> 3
    precision <= 30f -> 2
    else -> 1
}

private const val INTERVALLE_MS = 2_000L
private val DELAI_PERIMEE = 30.seconds

/** Android ne donne une position approximative qu'aux dix minutes. */
private val DELAI_PERIMEE_APPROXIMATIVE = 15.minutes

/** Au-delà, une ancienne position induirait en erreur plus qu'elle n'aiderait. */
private val AGE_MAXIMAL = 1.hours

internal fun etatSelonAge(derniere: Position?, maintenant: Duration, exacte: Boolean): EtatPosition {
    val age = derniere?.let { maintenant - it.instant }
    if (age == null || age > AGE_MAXIMAL) return EtatPosition.Recherche
    val perimee = age > if (exacte) DELAI_PERIMEE else DELAI_PERIMEE_APPROXIMATIVE
    return EtatPosition.Connue(derniere, if (perimee) age.inWholeMinutes.toInt().coerceAtLeast(1) else null, exacte)
}

/** Dernière position gardée par Android, peu importe son âge : pour cadrer la carte, jamais pour dire où l'on est. */
@SuppressLint("MissingPermission") // Vérifiée ici.
fun Context.dernierePosition(): Position? {
    if (AUTORISATIONS_POSITION.none { checkSelfPermission(it) == PERMISSION_GRANTED }) return null
    val gestionnaire = getSystemService(LocationManager::class.java)
    if (GPS_PROVIDER !in gestionnaire.allProviders) return null
    return gestionnaire.getLastKnownLocation(GPS_PROVIDER)?.versPosition()
}

/**
 * Position donnée par le GPS de l'appareil, sans les services Google ni le réseau.
 * Le GPS s'arrête avec la collecte. À collecter sur le fil principal.
 */
@SuppressLint("MissingPermission") // Vérifiée au début de chaque collecte.
fun Context.suivrePosition(): Flow<EtatPosition> = callbackFlow {
    fun permise(autorisation: String) = checkSelfPermission(autorisation) == PERMISSION_GRANTED
    val exacte = permise(ACCESS_FINE_LOCATION)
    val gestionnaire = getSystemService(LocationManager::class.java)
    if (!exacte && !permise(ACCESS_COARSE_LOCATION)) {
        send(EtatPosition.NonAutorisee)
    } else if (GPS_PROVIDER !in gestionnaire.allProviders) {
        send(EtatPosition.SansGps)
    } else {
        var derniere = dernierePosition()
        var actif = gestionnaire.isProviderEnabled(GPS_PROVIDER)
        fun publier() {
            val maintenant = SystemClock.elapsedRealtimeNanos().nanoseconds
            trySend(if (actif) etatSelonAge(derniere, maintenant, exacte) else EtatPosition.Desactivee)
        }
        val ecouteur = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                derniere = location.versPosition()
                actif = true
                publier()
            }

            override fun onProviderEnabled(provider: String) {
                actif = true
                publier()
            }

            override fun onProviderDisabled(provider: String) {
                actif = false
                publier()
            }

            // Sans ces trois méthodes, Android 10 et les versions antérieures arrêtent l'application.
            @Deprecated("Appelée seulement par Android 9 et les versions antérieures")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        gestionnaire.requestLocationUpdates(GPS_PROVIDER, INTERVALLE_MS, 0f, ecouteur, Looper.getMainLooper())
        // Sous un couvert dense, le GPS se tait sans prévenir : l'âge de la position doit quand même avancer.
        launch {
            while (true) {
                publier()
                delay(5.seconds)
            }
        }
        awaitClose { gestionnaire.removeUpdates(ecouteur) }
    }
    awaitClose()
}.conflate().distinctUntilChanged(::memeEtat)

/** L'heure ne compte pas : à l'arrêt, elle seule change, et tout l'écran serait refait pour rien. L'âge, lui, compte. */
internal fun memeEtat(a: EtatPosition, b: EtatPosition) =
    if (a is EtatPosition.Connue && b is EtatPosition.Connue) {
        a == b.copy(position = b.position.copy(instant = a.position.instant))
    } else {
        a == b
    }

private fun Location.versPosition() =
    Position(latitude, longitude, if (hasAccuracy()) accuracy else null, elapsedRealtimeNanos.nanoseconds)
