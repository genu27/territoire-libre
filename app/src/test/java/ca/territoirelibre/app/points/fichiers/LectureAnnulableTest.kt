package ca.territoirelibre.app.points.fichiers

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class LectureAnnulableTest {
    /** Comme le canal d'une application qui n'écrit rien : seule la fermeture débloque la lecture. */
    private class FluxBloque : InputStream() {
        val commence = CompletableDeferred<Unit>()
        val ferme = CountDownLatch(1)

        override fun read(): Int {
            commence.complete(Unit)
            ferme.await()
            throw IOException("Fermé")
        }

        override fun close() = ferme.countDown()
    }

    private suspend fun lire(delai: Long, ouvrir: () -> InputStream, annuler: () -> Unit = {}) =
        lireAvecDelai(delai, annuler, ouvrir) { it.readBytes().size }

    private suspend fun verifierSuivante() = assertEquals(3, lire(5_000, { ByteArray(3).inputStream() }))

    @Test(timeout = 20_000)
    fun `une lecture trop longue est interrompue et la suivante fonctionne`() = runBlocking {
        // Plus de fois que de fils réservés : chacun doit donc être rendu.
        repeat(8) {
            val flux = FluxBloque()
            var annulations = 0
            assertNull(lire(50, { flux }, { annulations++ }))
            assertTrue(flux.ferme.await(0, TimeUnit.SECONDS))
            assertEquals(1, annulations)
        }
        verifierSuivante()
    }

    @Test(timeout = 20_000)
    fun `fermer l'aperçu interrompt la lecture`() = runBlocking {
        val flux = FluxBloque()
        val apercu = launch(Dispatchers.IO) { lire(60_000, { flux }) }
        flux.commence.await()
        apercu.cancelAndJoin()
        assertTrue(flux.ferme.await(0, TimeUnit.SECONDS))
        verifierSuivante()
    }

    @Test(timeout = 20_000)
    fun `un flux ouvert après l'abandon est fermé sans être lu`() = runBlocking {
        val ouverture = CountDownLatch(1)
        val flux = FluxBloque()
        assertNull(lire(50, { ouverture.await(); flux }))
        verifierSuivante()
        ouverture.countDown()
        assertTrue(flux.ferme.await(5, TimeUnit.SECONDS))
        assertTrue(!flux.commence.isCompleted)
    }

    @Test
    fun `une erreur de lecture est transmise`() {
        assertThrows(IOException::class.java) { runBlocking<Unit> { lire(5_000, { throw IOException("Refus") }) } }
    }
}
