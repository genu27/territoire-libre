package ca.territoirelibre.app.donnees

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.tukaani.xz.XZInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest

/** Le fichier n'existe plus à cette adresse ou n'a pas le contenu annoncé : réessayer aussitôt est inutile. */
class PaquetInvalide(message: String) : IOException(message)

private const val BLOC = 1 shl 16
private const val TAILLE_MAX_MANIFESTE = 1 shl 20

/** Les paquets sont compressés avec un dictionnaire de 8 Mio. */
private const val MEMOIRE_XZ_KIO = 16 * 1024

private fun connecter(adresse: String) = (URI(adresse).toURL().openConnection() as HttpURLConnection).apply {
    connectTimeout = 20_000
    readTimeout = 30_000
    // Par défaut, Android enverrait ici le modèle du téléphone.
    setRequestProperty("User-Agent", "TerritoireLibre")
}

fun telechargerTexte(adresse: String): String {
    val connexion = connecter(adresse)
    try {
        if (connexion.responseCode != HttpURLConnection.HTTP_OK) throw IOException("Réponse ${connexion.responseCode}")
        val sortie = ByteArrayOutputStream()
        val tampon = ByteArray(BLOC)
        connexion.inputStream.use { entree ->
            while (true) {
                val lus = entree.read(tampon)
                if (lus < 0) break
                sortie.write(tampon, 0, lus)
                if (sortie.size() > TAILLE_MAX_MANIFESTE) throw IOException("Manifeste trop volumineux")
            }
        }
        return sortie.toString("UTF-8")
    } finally {
        connexion.disconnect()
    }
}

/**
 * Télécharge [taille] octets dans [destination], à la suite de ceux qui s'y trouvent déjà.
 * Après une erreur, la partie reçue est conservée. [avancer] reçoit le nombre d'octets présents.
 *
 * [debut] : premier octet à demander, si seule une tranche du fichier publié est voulue (voir [Recueil]).
 */
suspend fun telecharger(
    adresse: String,
    destination: File,
    taille: Long,
    debut: Long? = null,
    avancer: suspend (Long) -> Unit,
) {
    if (destination.length() > taille) destination.delete()
    var recu = destination.length()
    avancer(recu)
    if (recu == taille) return

    val connexion = connecter(adresse)
    try {
        connexion.setRequestProperty("Accept-Encoding", "identity")
        val position = (debut ?: 0) + recu
        if (debut != null) {
            connexion.setRequestProperty("Range", "bytes=$position-${debut + taille - 1}")
        } else if (recu > 0) {
            connexion.setRequestProperty("Range", "bytes=$position-")
        }
        when (val code = connexion.responseCode) {
            HttpURLConnection.HTTP_PARTIAL ->
                if (connexion.getHeaderField("Content-Range")?.startsWith("bytes $position-") != true) {
                    destination.delete()
                    throw IOException("Reprise au mauvais endroit")
                }
            // Le serveur ne permet pas la reprise et renvoie tout le fichier : trop gros si seule une tranche est voulue.
            HttpURLConnection.HTTP_OK -> if (debut == null) recu = 0 else throw IOException("Tranche refusée")
            HttpURLConnection.HTTP_NOT_FOUND, HttpURLConnection.HTTP_GONE -> throw PaquetInvalide("Réponse $code")
            else -> throw IOException("Réponse $code")
        }
        FileOutputStream(destination, recu > 0).use { sortie ->
            connexion.inputStream.use { entree ->
                copier(entree, sortie, taille - recu) { avancer(recu + it) }
            }
        }
        if (destination.length() < taille) throw EOFException("Téléchargement interrompu")
    } finally {
        connexion.disconnect()
    }
}

suspend fun empreinte(fichier: File): String {
    val calcul = MessageDigest.getInstance("SHA-256")
    fichier.inputStream().use { entree ->
        val tampon = ByteArray(BLOC)
        while (true) {
            currentCoroutineContext().ensureActive()
            val lus = entree.read(tampon)
            if (lus < 0) break
            calcul.update(tampon, 0, lus)
        }
    }
    return calcul.digest().joinToString("") { "%02x".format(it) }
}

/** Décompresse un fichier `xz` dont la taille finale doit être exactement [contenu]. */
suspend fun decompresserPaquet(paquet: File, destination: File, contenu: Long) {
    XZInputStream(paquet.inputStream().buffered(BLOC), MEMOIRE_XZ_KIO).use { entree ->
        FileOutputStream(destination).use { sortie -> copier(entree, sortie, contenu) {} }
    }
    if (destination.length() != contenu) throw PaquetInvalide("Contenu incomplet")
}

private suspend fun copier(entree: InputStream, sortie: OutputStream, limite: Long, avancer: suspend (Long) -> Unit) {
    val tampon = ByteArray(BLOC)
    var total = 0L
    while (true) {
        currentCoroutineContext().ensureActive()
        val lus = entree.read(tampon)
        if (lus < 0) return
        total += lus
        if (total > limite) throw PaquetInvalide("Contenu plus long que prévu")
        sortie.write(tampon, 0, lus)
        avancer(total)
    }
}
