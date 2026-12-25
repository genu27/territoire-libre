package ca.territoirelibre.app.donnees

import android.annotation.SuppressLint
import android.content.Context
import android.database.SQLException
import android.net.ConnectivityManager
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.await
import ca.territoirelibre.app.BuildConfig
import ca.territoirelibre.app.parametres.changerReglages
import ca.territoirelibre.app.parametres.lireReglages
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface EtatManifeste {
    data object Chargement : EtatManifeste
    data class Pret(val manifeste: Manifeste) : EtatManifeste
    data class Echec(val incompatible: Boolean) : EtatManifeste
}

enum class Etape { TELECHARGEMENT, VERIFICATION, INSTALLATION }

enum class ErreurInstallation { RESEAU, ESPACE, PAQUET, INTERNE }

/** [recuPaquet] compte les octets téléchargés du paquet [cle]; [recu] et [total], ceux de tous les paquets demandés. */
data class Avancement(
    val etape: Etape,
    val cle: ClePaquet,
    val nomRegion: String,
    val recuPaquet: Long,
    val recu: Long,
    val total: Long,
) {
    val pourcentage: Int get() = pourcentage(recu, total)
}

/** Octets téléchargés d'une région. [etape] est nulle pour une région qui attend son tour ou qui est [terminee]. */
data class AvancementRegion(val etape: Etape?, val recu: Long, val total: Long, val terminee: Boolean) {
    val pourcentage: Int get() = pourcentage(recu, total)
}

private fun pourcentage(recu: Long, total: Long) = if (total > 0) (recu * 100 / total).toInt() else 0

/** Répartit par région l'avancement des [paquets] demandés. */
fun avancementRegions(
    paquets: List<Paquet>,
    installes: Map<ClePaquet, String>,
    avancement: Avancement?,
): Map<Int, AvancementRegion> = paquets.groupBy { it.cle.region }.mapValues { (region, demandes) ->
    val faits = demandes.filter { installes[it.cle] == it.version }
    val terminee = faits.size == demandes.size
    // Un paquet tout juste installé peut encore être annoncé en cours : ne pas le compter deux fois.
    val enCours = if (faits.any { it.cle == avancement?.cle }) 0 else avancement?.recuPaquet ?: 0
    val active = !terminee && avancement?.cle?.region == region
    AvancementRegion(
        etape = if (active) avancement.etape else null,
        recu = faits.sumOf { it.taille } + if (active) enCours else 0,
        total = demandes.sumOf { it.taille },
        terminee = terminee,
    )
}

sealed interface EtatInstallation {
    data object Inactive : EtatInstallation
    data object Terminee : EtatInstallation
    data class EnAttente(val paquets: Set<ClePaquet>, val wifi: Boolean) : EtatInstallation

    /** [avancement] est nul pendant la préparation. */
    data class EnCours(val paquets: Set<ClePaquet>, val avancement: Avancement?) : EtatInstallation
    data class Echec(val paquets: Set<ClePaquet>, val erreur: ErreurInstallation) : EtatInstallation

    val active: Boolean get() = this is EnAttente || this is EnCours
}

enum class ResultatVerification { A_JOUR, OFFERTE, INCOMPATIBLE, ECHEC }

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

    private val verrouManifeste = Mutex()

    private val etatVersion = MutableStateFlow<String?>(null)

    /** Nouvelle version de l'application, jusqu'à la réponse de l'utilisateur. Elle s'installe à partir du navigateur. */
    val nouvelleVersion: StateFlow<String?> = etatVersion.asStateFlow()

    private val etatOffre = MutableStateFlow<List<Region>?>(null)

    /** Régions et paquets à mettre à jour, jusqu'à la réponse de l'utilisateur. */
    val offre: StateFlow<List<Region>?> = etatOffre.asStateFlow()

    /** Sert au travail, au retrait et au nettoyage : jamais deux à la fois. */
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
        etatManifeste.value = obtenirManifeste()
    }

    private suspend fun obtenirManifeste(): EtatManifeste = verrouManifeste.withLock {
        withContext(Dispatchers.IO) {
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

    /** À appeler quand l'application vient à l'écran. Ne fait rien si l'utilisateur ne veut pas de vérification. */
    suspend fun verifierAutomatiquement() {
        val reglages = contexte.lireReglages().first()
        if (!reglages.verifierMisesAJour) return
        if (!verificationDue(reglages.derniereVerification, System.currentTimeMillis())) return
        if (!reseauConvient(reglages.wifiSeulement) || etat.first().active) return
        ouvrir()
        // Un échec reste silencieux : la vérification sera refaite à la prochaine ouverture.
        if (!installes.first { it != null }.isNullOrEmpty()) chercherMisesAJour()
    }

    /** Compare la liste publiée aux cartes installées. Le résultat [ResultatVerification.OFFERTE] remplit [offre] ou [nouvelleVersion]. */
    suspend fun chercherMisesAJour(): ResultatVerification {
        ouvrir()
        val nouveau = when (val resultat = obtenirManifeste()) {
            is EtatManifeste.Pret -> resultat
            is EtatManifeste.Echec if resultat.incompatible -> return ResultatVerification.INCOMPATIBLE
            else -> return ResultatVerification.ECHEC
        }
        etatManifeste.value = nouveau
        val regions = nouveau.manifeste.misesAJour(installes.first { it != null }.orEmpty())
        val version = nouveau.manifeste.application?.takeIf { versionPlusRecente(it, BuildConfig.VERSION_NAME) }
        etatVersion.value = version
        if (regions.isEmpty() && version == null) {
            noterVerification()
            return ResultatVerification.A_JOUR
        }
        if (regions.isNotEmpty()) etatOffre.value = regions
        return ResultatVerification.OFFERTE
    }

    /**
     * L'utilisateur a répondu à l'offre. [nePlusDemander] arrête les vérifications automatiques.
     * L'enregistrement ne dépend pas de la boîte de dialogue, qui disparaît aussitôt.
     */
    fun fermerOffre(nePlusDemander: Boolean) {
        etatOffre.value = null
        portee.launch { noterVerification(arreter = nePlusDemander) }
    }

    /** Même principe que [fermerOffre]. */
    fun fermerNouvelleVersion(nePlusDemander: Boolean) {
        etatVersion.value = null
        portee.launch { noterVerification(arreter = nePlusDemander) }
    }

    private suspend fun noterVerification(arreter: Boolean = false) = contexte.changerReglages {
        it.copy(
            derniereVerification = System.currentTimeMillis(),
            verifierMisesAJour = it.verifierMisesAJour && !arreter,
        )
    }

    /** Dernière liste obtenue, lisible hors ligne. */
    suspend fun manifesteEnregistre(): Manifeste? = withContext(Dispatchers.IO) {
        try {
            relireManifeste()
        } catch (_: IOException) {
            null
        }
    }

    /** Octets occupés par toutes les cartes installées. */
    suspend fun espaceOccupe(): Long = withContext(Dispatchers.IO) {
        File(contexte.filesDir, "cartes").walk().filter { it.isFile }.sumOf { it.length() }
    }

    /**
     * Retire une région, ou seulement son imagerie. Se poursuit si l'écran est quitté.
     * Lève [IOException] ou [SQLException], par exemple si le stockage est plein.
     */
    suspend fun retirer(region: Int, satelliteSeulement: Boolean) = portee.async {
        verrou.withLock {
            satellite.retirer(region)
            if (!satelliteSeulement) {
                territoire.retirer(region)
                base.retirer(region)
            }
        }
    }.await()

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

    /** Un téléchargement déjà permis sur les données cellulaires attend désormais le Wi-Fi. */
    suspend fun limiterAuWifi() {
        val info = travaux.getWorkInfosForUniqueWorkFlow(NOM_TRAVAIL).first().lastOrNull() ?: return
        if (!info.state.isFinished && info.constraints.requiredNetworkType != NetworkType.UNMETERED) {
            lancer(cles(info.tags), donneesCellulaires = false)
        }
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
        WorkInfo.State.RUNNING -> EtatInstallation.EnCours(cles(info.tags), info.progress.versAvancement())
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
