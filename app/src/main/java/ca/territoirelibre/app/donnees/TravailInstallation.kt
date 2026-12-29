package ca.territoirelibre.app.donnees

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.sqlite.SQLiteFullException
import android.os.Build
import android.os.SystemClock
import android.system.ErrnoException
import android.system.OsConstants
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import ca.territoirelibre.app.ActivitePrincipale
import ca.territoirelibre.app.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.tukaani.xz.XZIOException
import java.io.File
import java.io.IOException

/**
 * Télécharge, vérifie et installe les paquets un à un. Si Android interrompt le travail, il
 * recommence plus tard : les paquets installés sont sautés et le fichier partiel est complété.
 */
class TravailInstallation(contexte: Context, parametres: WorkerParameters) : CoroutineWorker(contexte, parametres) {

    private val installation = Installation.instance(contexte)
    private val dossier = installation.dossierTemporaire
    private val notifications = contexte.getSystemService(NotificationManager::class.java)
    private var dernierAvis = 0L

    override suspend fun doWork(): Result = installation.verrou.withLock {
        withContext(Dispatchers.IO) {
            try {
                passerAuPremierPlan()
                installerTout()
                Result.success()
            } catch (erreur: CancellationException) {
                throw erreur
            } catch (erreur: Exception) {
                Log.w("Installation", "Échec de l'installation", erreur)
                Result.failure(workDataOf(CLE_ERREUR to classer(erreur).name))
            } finally {
                // WorkManager ne la retire que si le premier plan a été accordé.
                notifications.cancel(NOTIFICATION)
            }
        }
    }

    private suspend fun installerTout() {
        installation.ouvrir()
        val manifeste = installation.relireManifeste()
        val catalogue = installation.catalogue.first { it != null }!!
        val paquets = manifeste.paquets(cles(tags)) + catalogue.paquets(cles(tags))
        val total = paquets.sumOf { it.taille }
        val installes = installation.installes.first { it != null }.orEmpty()
        val (faits, restants) = paquets.partition { installes[it.cle] == it.version }

        // Restes d'une sélection ou d'une version précédente.
        dossier.mkdirs()
        val attendus = restants.map { it.fichier }.toSet()
        dossier.listFiles().orEmpty().filter { it.name !in attendus }.forEach { it.delete() }

        var acquis = faits.sumOf { it.taille }
        for (paquet in restants) {
            val nom = catalogue.trouver(paquet.cle.couche)?.nom ?: manifeste.nomRegion(paquet.cle.region)
            installer(paquet) { etape, recu -> annoncer(Avancement(etape, paquet.cle, nom, recu, acquis + recu, total)) }
            acquis += paquet.taille
        }
        dossier.deleteRecursively()
    }

    private suspend fun installer(paquet: Paquet, avancer: suspend (Etape, Long) -> Unit) {
        val fichier = File(dossier, paquet.fichier)
        if (installation.espaceLibre < espaceRequis(listOf(paquet)) - fichier.length()) throw EspaceInsuffisant()

        obtenir(paquet, fichier, avancer)
        avancer(Etape.INSTALLATION, paquet.taille)
        if (paquet.compresse) {
            val contenu = File(dossier, "contenu.mbtiles")
            try {
                decompresserPaquet(fichier, contenu, paquet.contenu)
                fichier.delete()
                installation.ajouter(paquet, contenu)
            } finally {
                contenu.delete()
            }
        } else {
            installation.ajouter(paquet, fichier)
        }
    }

    /** Un fichier endommagé est téléchargé une seconde fois au complet avant d'abandonner. */
    private suspend fun obtenir(paquet: Paquet, fichier: File, avancer: suspend (Etape, Long) -> Unit) {
        repeat(2) {
            telechargerAvecReprises(paquet, fichier) { avancer(Etape.TELECHARGEMENT, it) }
            avancer(Etape.VERIFICATION, paquet.taille)
            if (empreinte(fichier) == paquet.sha256) return
            fichier.delete()
        }
        throw PaquetInvalide("Empreinte différente : ${paquet.fichier}")
    }

    private suspend fun telechargerAvecReprises(paquet: Paquet, fichier: File, avancer: suspend (Long) -> Unit) {
        var echecs = 0
        while (true) {
            val avant = fichier.length()
            try {
                val adresse = adressePaquet(paquet.recueil?.fichier ?: paquet.fichier)
                return telecharger(adresse, fichier, paquet.taille, paquet.recueil?.debut, avancer)
            } catch (erreur: IOException) {
                if (erreur is PaquetInvalide || erreur.manqueEspace()) throw erreur
                if (fichier.length() > avant) echecs = 0
                if (echecs == DELAIS_REPRISE.size) throw erreur
                delay(DELAIS_REPRISE[echecs++])
            }
        }
    }

    /** Limite la fréquence : chaque avis est écrit dans la base de données de WorkManager. */
    private suspend fun annoncer(avancement: Avancement) {
        val maintenant = SystemClock.elapsedRealtime()
        if (avancement.etape == Etape.TELECHARGEMENT && maintenant - dernierAvis < 500) return
        dernierAvis = maintenant
        setProgress(avancement.versDonnees())
        notifications.notify(NOTIFICATION, notification(avancement))
    }

    private suspend fun passerAuPremierPlan() {
        notifications.createNotificationChannel(
            NotificationChannel(
                CANAL,
                applicationContext.getString(R.string.installation_canal),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        val avis = notification(null)
        val premierPlan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION, avis, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION, avis)
        }
        try {
            setForeground(premierPlan)
        } catch (erreur: IllegalStateException) {
            // Refusé quand Android relance le travail en arrière-plan. Il peut alors être interrompu
            // après quelques minutes, puis reprendre.
            Log.i("Installation", "Travail en arrière-plan", erreur)
        }
    }

    private fun notification(avancement: Avancement?): Notification {
        val contexte = applicationContext
        val ouvrir = PendingIntent.getActivity(
            contexte,
            0,
            Intent(contexte, ActivitePrincipale::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(contexte, CANAL)
            .setSmallIcon(R.drawable.ic_telechargement)
            .setContentTitle(contexte.getString(R.string.installation_canal))
            .setContentText(avancement?.let { contexte.getString(it.etape.texte, it.nom) })
            .setProgress(100, avancement?.pourcentage ?: 0, avancement == null)
            .setContentIntent(ouvrir)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private companion object {
        const val CANAL = "installation"
        const val NOTIFICATION = 1
        val DELAIS_REPRISE = longArrayOf(2_000, 5_000, 15_000, 30_000)
    }
}

private class EspaceInsuffisant : IOException()

private fun Throwable.manqueEspace() = this is EspaceInsuffisant || this is SQLiteFullException ||
    generateSequence(this) { it.cause }.any { it is ErrnoException && it.errno == OsConstants.ENOSPC }

private fun classer(erreur: Exception): ErreurInstallation = when {
    erreur.manqueEspace() -> ErreurInstallation.ESPACE
    erreur is PaquetInvalide || erreur is ManifesteInvalide || erreur is XZIOException ->
        ErreurInstallation.PAQUET
    erreur is IOException -> ErreurInstallation.RESEAU
    else -> ErreurInstallation.INTERNE
}

val Etape.texte: Int
    get() = when (this) {
        Etape.TELECHARGEMENT -> R.string.etape_telechargement
        Etape.VERIFICATION -> R.string.etape_verification
        Etape.INSTALLATION -> R.string.etape_installation
    }

private const val CLE_ERREUR = "erreur"
private const val CLE_ETAPE = "etape"
private const val CLE_REGION = "region"
private const val CLE_COUCHE = "couche"
private const val CLE_NOM = "nom"
private const val CLE_RECU_PAQUET = "recuPaquet"
private const val CLE_RECU = "recu"
private const val CLE_TOTAL = "total"

private fun Avancement.versDonnees() = workDataOf(
    CLE_ETAPE to etape.name,
    CLE_REGION to cle.region,
    CLE_COUCHE to cle.couche.id,
    CLE_NOM to nom,
    CLE_RECU_PAQUET to recuPaquet,
    CLE_RECU to recu,
    CLE_TOTAL to total,
)

internal fun Data.versAvancement(): Avancement? {
    val etape = getString(CLE_ETAPE) ?: return null
    val couche = getString(CLE_COUCHE) ?: return null
    return Avancement(
        Etape.valueOf(etape),
        ClePaquet(getInt(CLE_REGION, 0), Couche(couche)),
        getString(CLE_NOM).orEmpty(),
        getLong(CLE_RECU_PAQUET, 0),
        getLong(CLE_RECU, 0),
        getLong(CLE_TOTAL, 0),
    )
}

internal fun Data.versErreur() =
    getString(CLE_ERREUR)?.let(ErreurInstallation::valueOf) ?: ErreurInstallation.INTERNE
