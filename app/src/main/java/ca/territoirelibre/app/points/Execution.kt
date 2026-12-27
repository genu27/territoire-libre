package ca.territoirelibre.app.points

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Une seule écriture à la fois : deux touchers rapides ne doivent pas créer deux fois la même chose. */
@Stable
class Execution(
    private val portee: CoroutineScope,
    /** Faux si l'action a échoué. */
    private val tenter: suspend (suspend () -> Unit) -> Boolean,
    erreur: MutableState<Boolean>,
    enCours: MutableState<Boolean>,
) {
    var enCours by enCours
        private set

    /** Vrai après un échec, jusqu'à ce que l'utilisateur ferme le message ou recommence. */
    var erreur by erreur

    private val file = Mutex()

    /**
     * Pour ce qui s'enregistre pendant que l'utilisateur continue, comme un texte qu'il tape : rien n'est refusé, et tout
     * s'écrit dans l'ordre demandé.
     */
    fun enchainer(action: suspend () -> Unit) {
        portee.launch { file.withLock { if (!tenter(action)) erreur = true } }
    }

    fun lancer(apres: () -> Unit = {}, action: suspend () -> Unit) {
        if (enCours) return
        enCours = true
        erreur = false
        portee.launch {
            if (tenter(action)) apres() else erreur = true
            enCours = false
        }
    }
}

/** L'erreur survit à une rotation. */
@Composable
fun rememberExecution(tenter: suspend (suspend () -> Unit) -> Boolean = ::ecrire): Execution {
    val portee = rememberCoroutineScope()
    val erreur = rememberSaveable { mutableStateOf(false) }
    val enCours = remember { mutableStateOf(false) }
    return remember { Execution(portee, tenter, erreur, enCours) }
}
