package ca.territoirelibre.app.donnees

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.await
import ca.territoirelibre.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

sealed interface EtatManifeste {
    data object Chargement : EtatManifeste
    data class Pret(val manifeste: Manifeste) : EtatManifeste
    data class Echec(val incompatible: Boolean) : EtatManifeste
}

enum class Etape { TELECHARGEMENT, VERIFICATION, INSTALLATION }

enum class ErreurInstallation { RESEAU, ESPACE, PAQUET, INTERNE }

/** [recu] et [total] comptent les octets téléchargés de tous les paquets demandés. */
data class Avancement(val etape: Etape, val nomRegion: String, val recu: Long, val total: Long) {
    val pourcentage: Int get() = if (total > 0) (recu * 100 / total).toInt() else 0
}

sealed interface EtatInstallation {
    data object Inactive : EtatInstallation
    data object Terminee : EtatInstallation
    data class EnAttente(val paquets: Set<ClePaquet>, val wifi: Boolean) : EtatInstallation

    /** [avancement] est nul pendant la préparation. */
    data class EnCours(val avancement: Avancement?) : EtatInstallation
    data class Echec(val paquets: Set<ClePaquet>, val erreur: ErreurInstallation) : EtatInstallation
}

/** Choix, suivi et annulation des téléchargements. Le travail lui-même est fait par [TravailInstallation]. */
class Installation private constructor(private val contexte: Context) {

    private val travaux = WorkManager.getInstance(contexte)
    private val portee = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val base = MagasinTuiles.carteDeBase(contexte)
    private val territoire = MagasinTuiles.territoire(contexte)
    private val satellite = MagasinSatellite.instance(contexte)

    private val etatManifeste = MutableStateFlow<EtatManifeste>(EtatManifeste.Chargement)
    val manifeste: StateFlow<EtatManifeste> = etatManifeste.asStateFlow()

    val etat: Flow<EtatInstallation> = travaux.getWorkInfosForUniqueWorkFlow(NOM_TRAVAIL).map { lireEtat(it.lastOrNull()) }

    /** Version de chaque paquet installé. Nul tant que les fichiers n'ont pas été lus. */
    val installes: Flow<Map<ClePaquet, String>?> =
        combine(base.regions, territoire.regions, satellite.regions) { b, t, s ->
            if (b == null || t == null || s == null) {
                null
            } else {
                b.mapKeys { ClePaquet(it.key, Couche.BASE) } +
                    t.mapKeys { ClePaquet(it.key, Couche.TERRITOIRE) } +
                    s.mapKeys { ClePaquet(it.key, Couche.SATELLITE) }
            }
        }

    /** Sert au travail et au nettoyage : jamais deux à la fois dans le dossier temporaire. */
    val verrou = Mutex()

    val dossierTemporaire get() = File(contexte.filesDir, "telechargements")
    private val fichierManifeste get() = File(contexte.filesDir, "manifest.json")

    /** Sans compter les caches des autres applications, qu'Android pourrait vider. */
    val espaceLibre: Long @SuppressLint("UsableSpace") get() = contexte.filesDir.usableSpace

    /** Vrai pour les données cellulaires, et pour un réseau Wi-Fi déclaré comme limité. */
    val reseauLimite: Boolean
        get() = contexte.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered

    private fun reseauConvient(wifi: Boolean): Boolean =
        contexte.getSystemService(ConnectivityManager::class.java).activeNetwork != null && !(wifi && reseauLimite)

    /** Après un arrêt forcé, Android attend au moins 30 secondes avant de reprendre : inutile si l'écran est ouvert. */
    fun reprendre(attente: EtatInstallation.EnAttente) {
        if (reseauConvient(attente.wifi)) lancer(attente.paquets, donneesCellulaires = !attente.wifi)
    }

    suspend fun ouvrir() {
        base.ouvrir()
        territoire.ouvrir()
        satellite.ouvrir()
    }

    suspend fun chargerManifeste() {
        if (etatManifeste.value is EtatManifeste.Pret) return
        etatManifeste.value = EtatManifeste.Chargement
        etatManifeste.value = withContext(Dispatchers.IO) {
            try {
                val json = telechargerTexte(BuildConfig.ADRESSE_MANIFESTE)
                val manifeste = Manifeste.lire(json)
                // Relu par le travail, qui peut reprendre après un redémarrage du téléphone.
                val partiel = File(contexte.filesDir, "manifest.partiel")
                partiel.writeText(json)
                if (!partiel.renameTo(fichierManifeste)) throw IOException("Déplacement impossible")
                EtatManifeste.Pret(manifeste)
            } catch (erreur: IOException) {
                EtatManifeste.Echec(incompatible = erreur is ManifesteIncompatible)
            }
        }
    }

    fun relireManifeste(): Manifeste = Manifeste.lire(fichierManifeste.readText())

    suspend fun ajouter(paquet: Paquet, fichier: File) {
        val (region, couche) = paquet.cle
        when (couche) {
            Couche.BASE -> base.ajouter(region, paquet.version, fichier)
            Couche.TERRITOIRE -> territoire.ajouter(region, paquet.version, fichier)
            Couche.SATELLITE -> satellite.ajouter(region, paquet.version, fichier)
        }
    }

    /** Remplace le travail en cours. Les fichiers partiels sont repris là où ils étaient rendus. */
    fun lancer(paquets: Set<ClePaquet>, donneesCellulaires: Boolean) {
        val reseau = if (donneesCellulaires) NetworkType.CONNECTED else NetworkType.UNMETERED
        val demande = OneTimeWorkRequestBuilder<TravailInstallation>()
            .setConstraints(Constraints(requiredNetworkType = reseau))
        // Contrairement aux données d'entrée, les étiquettes restent lisibles depuis l'écran.
        paquets.forEach { demande.addTag(etiquette(it)) }
        travaux.enqueueUniqueWork(NOM_TRAVAIL, ExistingWorkPolicy.REPLACE, demande.build())
    }

    /** Arrête le travail ou efface son échec. Les paquets déjà installés sont conservés. */
    fun annuler() {
        portee.launch {
            travaux.cancelUniqueWork(NOM_TRAVAIL).await()
            travaux.pruneWork()
            verrou.withLock { dossierTemporaire.deleteRecursively() }
        }
    }

    private fun lireEtat(info: WorkInfo?): EtatInstallation = when (info?.state) {
        null, WorkInfo.State.CANCELLED -> EtatInstallation.Inactive
        WorkInfo.State.SUCCEEDED -> EtatInstallation.Terminee
        WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> EtatInstallation.EnAttente(
            cles(info.tags),
            wifi = info.constraints.requiredNetworkType == NetworkType.UNMETERED,
        )
        WorkInfo.State.RUNNING -> EtatInstallation.EnCours(info.progress.versAvancement())
        WorkInfo.State.FAILED -> EtatInstallation.Echec(cles(info.tags), info.outputData.versErreur())
    }

    companion object {
        private const val NOM_TRAVAIL = "installation"

        // Ne garde que le contexte de l'application, qui vit aussi longtemps qu'elle.
        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var instance: Installation? = null

        fun instance(contexte: Context): Installation = instance ?: synchronized(this) {
            instance ?: Installation(contexte.applicationContext).also { instance = it }
        }
    }
}

private const val PREFIXE_ETIQUETTE = "paquet:"

internal fun etiquette(cle: ClePaquet) = "$PREFIXE_ETIQUETTE${cle.region}:${cle.couche.name}"

/** WorkManager ajoute ses propres étiquettes : elles sont ignorées. */
internal fun cles(etiquettes: Set<String>): Set<ClePaquet> = etiquettes
    .filter { it.startsWith(PREFIXE_ETIQUETTE) }
    .map { it.removePrefix(PREFIXE_ETIQUETTE).split(":") }
    .map { (region, couche) -> ClePaquet(region.toInt(), Couche.valueOf(couche)) }
    .toSet()
