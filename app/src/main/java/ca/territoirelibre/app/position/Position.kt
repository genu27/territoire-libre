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
     * [deplacement] : mètres que l'utilisateur a pu parcourir depuis, quand les positions sont espacées pour ménager la pile.
     */
    data class Connue(
        val position: Position,
        val minutes: Int?,
        val exacte: Boolean,
        val deplacement: Double = 0.0,
    ) : EtatPosition {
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

/** Android ne donne une position approximative qu'aux dix minutes. */
private val DELAI_PERIMEE_APPROXIMATIVE = 15.minutes

/** Au-delà, une ancienne position induirait en erreur plus qu'elle n'aiderait. */
private val AGE_MAXIMAL = 1.hours

/** [vitesse] : la dernière connue, en mètres par seconde. */
internal fun etatSelonAge(
    derniere: Position?,
    maintenant: Duration,
    exacte: Boolean,
    cadence: Cadence = Cadence.NORMALE,
    vitesse: Double = 0.0,
): EtatPosition {
    val age = derniere?.let { maintenant - it.instant }
    if (age == null || age > AGE_MAXIMAL) return EtatPosition.Recherche
    val perimee = age > if (exacte) cadence.perimee else DELAI_PERIMEE_APPROXIMATIVE
    return EtatPosition.Connue(
        derniere,
        if (perimee) age.inWholeMinutes.toInt().coerceAtLeast(1) else null,
        exacte,
        if (perimee) 0.0 else cadence.deplacementPossible(vitesse, age),
    )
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
 * Une cadence espacée commence par une position immédiate, et en donne une autre à chacune des [demandes].
 */
@SuppressLint("MissingPermission") // Vérifiée au début de chaque collecte.
fun Context.suivrePosition(cadence: Cadence, demandes: Flow<Unit>): Flow<EtatPosition> = callbackFlow {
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
        var vitesse = 0.0
        fun maintenant() = SystemClock.elapsedRealtimeNanos().nanoseconds
        // Moment où une position immédiate a été demandée, ou nul si elle est arrivée.
        var demande: Duration? = maintenant()
        var intervalle: Duration? = null
        fun publier() {
            trySend(if (actif) etatSelonAge(derniere, maintenant(), exacte, cadence, vitesse) else EtatPosition.Desactivee)
        }
        val ecouteur = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val position = location.versPosition()
                vitesse = vitesse(derniere, position, if (location.hasSpeed()) location.speed else null)
                derniere = position
                actif = true
                if (demande?.let { repond(position, it) } == true) demande = null
                ajuster()
                publier()
            }

            /** Une nouvelle demande du même écouteur remplace l'ancienne. */
            @SuppressLint("MissingPermission")
            fun ajuster() {
                val voulu = if (demande != null) minOf(cadence.aPied, Cadence.NORMALE.aPied) else cadence.intervalle(vitesse)
                if (voulu == intervalle) return
                intervalle = voulu
                gestionnaire.requestLocationUpdates(
                    GPS_PROVIDER, voulu.inWholeMilliseconds, 0f, this, Looper.getMainLooper(),
                )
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
        ecouteur.ajuster()
        launch {
            demandes.collect {
                demande = maintenant()
                ecouteur.ajuster()
            }
        }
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
