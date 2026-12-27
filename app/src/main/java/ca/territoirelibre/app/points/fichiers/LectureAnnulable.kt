package ca.territoirelibre.app.points.fichiers

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.io.InputStream

/** Assez long pour un gros fichier, ou pour un fichier en ligne que son application doit d'abord télécharger. */
internal const val DELAI_LECTURE_MS = 60_000L

/**
 * Fils réservés aux fichiers des autres applications. Une application qui ne répond jamais peut en garder un : les
 * autres restent libres pour la prochaine importation, et le reste de l'application n'attend pas.
 */
private const val LECTURES_SIMULTANEES = 3

private val PORTEE = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(LECTURES_SIMULTANEES))

/**
 * Lit le flux donné par [ouvrir], ou retourne nul après [delai] millisecondes. L'ouverture et la lecture peuvent bloquer
 * sans fin : l'appelant ne les attend donc pas quand il est annulé ou que le délai est passé. [annulerOuverture]
 * demande alors à l'autre application d'arrêter, et le flux est fermé, ce qui interrompt une lecture en attente.
 */
internal suspend fun <T : Any> lireAvecDelai(
    delai: Long,
    annulerOuverture: () -> Unit,
    ouvrir: () -> InputStream,
    lire: (InputStream) -> T,
): T? {
    val verrou = Any()
    var flux: InputStream? = null
    var abandon = false
    val lecture = PORTEE.async {
        ouvrir().use { ouvert ->
            synchronized(verrou) {
                if (abandon) throw CancellationException("Lecture abandonnée")
                flux = ouvert
            }
            lire(ouvert)
        }
    }
    try {
        return withTimeoutOrNull(delai) { lecture.await() }
    } finally {
        if (!lecture.isCompleted) {
            lecture.cancel()
            annulerOuverture()
            val aFermer = synchronized(verrou) {
                abandon = true
                flux
            }
            try {
                aFermer?.close()
            } catch (_: IOException) {
                // Le flux ne sert plus.
            }
        }
    }
}
