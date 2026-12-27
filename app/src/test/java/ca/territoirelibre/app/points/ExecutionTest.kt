package ca.territoirelibre.app.points

import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExecutionTest {
    /** La dernière lettre tapée doit gagner, même si une écriture précédente est plus lente. */
    @Test
    fun `les ecritures enchainees gardent leur ordre, et un echec ne bloque pas la suite`() {
        val ecrit = mutableListOf<Int>()
        val erreur = mutableStateOf(false)
        runBlocking {
            val execution = Execution(CoroutineScope(coroutineContext), { it(); ecrit.last() != 2 }, erreur, mutableStateOf(false))
            for (n in 1..4) {
                execution.enchainer {
                    delay(20L / n)
                    ecrit += n
                }
            }
        }
        assertEquals(listOf(1, 2, 3, 4), ecrit)
        assertTrue(erreur.value)
    }
}
