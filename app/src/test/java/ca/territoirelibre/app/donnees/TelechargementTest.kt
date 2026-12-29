package ca.territoirelibre.app.donnees

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.tukaani.xz.LZMA2Options
import org.tukaani.xz.XZOutputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class TelechargementTest {
    @get:Rule
    val dossier = TemporaryFolder()

    private val contenu = ByteArray(200_000) { (it * 31 % 251).toByte() }
    private val serveur = ServerSocket(0, 5, InetAddress.getLoopbackAddress())
    private val adresse get() = "http://${serveur.inetAddress.hostAddress}:${serveur.localPort}/paquet"
    private val demandes = mutableListOf<Map<String, String>>()

    /** Reçoit le début demandé, retourne les lignes d'en-tête et le corps. */
    private var reponse: (Int?) -> Pair<String, ByteArray> = { debut ->
        if (debut == null) {
            "200 OK\r\nContent-Length: ${contenu.size}" to contenu
        } else {
            "206 Partial Content\r\nContent-Range: bytes $debut-${contenu.size - 1}/${contenu.size}\r\n" +
                "Content-Length: ${contenu.size - debut}" to contenu.copyOfRange(debut, contenu.size)
        }
    }

    @Before
    fun demarrer() {
        thread(isDaemon = true) {
            while (!serveur.isClosed) {
                try {
                    serveur.accept().use { client ->
                        val lignes = client.getInputStream().bufferedReader().lineSequence().takeWhile { it.isNotEmpty() }
                        val entetes = lignes.drop(1).associate { it.substringBefore(": ") to it.substringAfter(": ") }
                        synchronized(demandes) { demandes += entetes }
                        val (entete, corps) = reponse(entetes["Range"]?.removePrefix("bytes=")?.substringBefore("-")?.toInt())
                        client.getOutputStream().apply {
                            write("HTTP/1.1 $entete\r\nConnection: close\r\n\r\n".toByteArray())
                            write(corps)
                            flush()
                        }
                    }
                } catch (_: IOException) {
                    // Connexion fermée par le test.
                }
            }
        }
    }

    @After
    fun arreter() = serveur.close()

    private fun recuperer(fichier: File, taille: Int = contenu.size, debut: Long? = null) =
        runBlocking { telecharger(adresse, fichier, taille.toLong(), debut) {} }

    /** Comme GitHub : seulement les octets demandés, de [debut] à [fin] compris. */
    private fun tranche(debut: Int, fin: Int) =
        "206 Partial Content\r\nContent-Range: bytes $debut-$fin/${contenu.size}\r\nContent-Length: ${fin - debut + 1}" to
            contenu.copyOfRange(debut, fin + 1)

    @Test
    fun `telecharge le fichier au complet sans reveler l'appareil`() {
        val fichier = File(dossier.root, "a")
        recuperer(fichier)
        assertArrayEquals(contenu, fichier.readBytes())
        assertEquals("TerritoireLibre", demandes.single()["User-Agent"])
    }

    @Test
    fun `reprend apres les octets deja recus`() {
        val fichier = File(dossier.root, "a").apply { writeBytes(contenu.copyOf(70_000)) }
        recuperer(fichier)
        assertEquals("bytes=70000-", demandes.single()["Range"])
        assertArrayEquals(contenu, fichier.readBytes())
    }

    @Test
    fun `recommence si le serveur ignore la reprise`() {
        reponse = { "200 OK\r\nContent-Length: ${contenu.size}" to contenu }
        val fichier = File(dossier.root, "a").apply { writeBytes(ByteArray(70_000)) }
        recuperer(fichier)
        assertArrayEquals(contenu, fichier.readBytes())
    }

    @Test
    fun `ne demande que la tranche de la region dans un recueil`() {
        reponse = { tranche(it!!, 89_999) }
        val fichier = File(dossier.root, "a")
        recuperer(fichier, taille = 30_000, debut = 60_000)
        assertEquals("bytes=60000-89999", demandes.single()["Range"])
        assertArrayEquals(contenu.copyOfRange(60_000, 90_000), fichier.readBytes())
    }

    @Test
    fun `la premiere region d'un recueil est aussi une tranche`() {
        reponse = { tranche(it!!, 29_999) }
        val fichier = File(dossier.root, "a")
        recuperer(fichier, taille = 30_000, debut = 0)
        assertEquals("bytes=0-29999", demandes.single()["Range"])
        assertArrayEquals(contenu.copyOf(30_000), fichier.readBytes())
    }

    @Test
    fun `reprend au milieu d'une tranche`() {
        reponse = { tranche(it!!, 89_999) }
        val fichier = File(dossier.root, "a").apply { writeBytes(contenu.copyOfRange(60_000, 72_000)) }
        recuperer(fichier, taille = 30_000, debut = 60_000)
        assertEquals("bytes=72000-89999", demandes.single()["Range"])
        assertArrayEquals(contenu.copyOfRange(60_000, 90_000), fichier.readBytes())
    }

    @Test
    fun `refuse un recueil envoye au complet, sans perdre la partie recue`() {
        reponse = { "200 OK\r\nContent-Length: ${contenu.size}" to contenu }
        val fichier = File(dossier.root, "a").apply { writeBytes(contenu.copyOfRange(60_000, 72_000)) }
        assertThrows(IOException::class.java) { recuperer(fichier, taille = 30_000, debut = 60_000) }
        assertArrayEquals(contenu.copyOfRange(60_000, 72_000), fichier.readBytes())
    }

    @Test
    fun `un fichier complet n'est pas redemande`() {
        val fichier = File(dossier.root, "a").apply { writeBytes(contenu) }
        recuperer(fichier)
        assertEquals(0, demandes.size)
    }

    @Test
    fun `une coupure conserve la partie recue`() {
        reponse = { "200 OK" to contenu.copyOf(50_000) }
        val fichier = File(dossier.root, "a")
        assertThrows(EOFException::class.java) { recuperer(fichier) }
        assertEquals(50_000, fichier.length())
    }

    @Test
    fun `un fichier absent ou trop long est refuse`() {
        reponse = { "404 Not Found\r\nContent-Length: 0" to ByteArray(0) }
        assertThrows(PaquetInvalide::class.java) { recuperer(File(dossier.root, "a")) }
        reponse = { "200 OK" to contenu }
        assertThrows(PaquetInvalide::class.java) { recuperer(File(dossier.root, "b"), taille = 1000) }
    }

    @Test
    fun `l'empreinte est celle de shasum`() {
        val fichier = dossier.newFile().apply { writeText("abc") }
        val attendue = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        assertEquals(attendue, runBlocking { empreinte(fichier) })
    }

    private fun compresse(dictionnaire: Int) = dossier.newFile().apply {
        val options = LZMA2Options(1).apply { dictSize = dictionnaire }
        XZOutputStream(outputStream(), options).use { it.write(contenu) }
    }

    @Test
    fun `decompresse exactement la taille annoncee`() {
        val paquet = compresse(8 shl 20)
        val sortie = File(dossier.root, "sortie")
        runBlocking { decompresserPaquet(paquet, sortie, contenu.size.toLong()) }
        assertArrayEquals(contenu, sortie.readBytes())
        for (taille in listOf(contenu.size - 1L, contenu.size + 1L)) {
            assertThrows(PaquetInvalide::class.java) { runBlocking { decompresserPaquet(paquet, sortie, taille) } }
        }
    }

    @Test
    fun `refuse un paquet qui exigerait trop de memoire`() {
        val paquet = compresse(64 shl 20)
        assertThrows(IOException::class.java) {
            runBlocking { decompresserPaquet(paquet, File(dossier.root, "sortie"), contenu.size.toLong()) }
        }
    }
}
