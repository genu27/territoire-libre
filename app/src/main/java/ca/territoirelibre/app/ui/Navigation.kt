package ca.territoirelibre.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ca.territoirelibre.app.carte.EcranCarte
import ca.territoirelibre.app.parametres.EcranAPropos
import ca.territoirelibre.app.parametres.EcranParametres
import ca.territoirelibre.app.points.EcranPoints

/** Chaque écran connaît celui où mène le bouton de retour. La carte est la racine. */
private enum class Ecran(val parent: Ecran?) {
    CARTE(null),
    POINTS(CARTE),
    PARAMETRES(CARTE),
    A_PROPOS(PARAMETRES),
}

@Composable
fun Navigation() {
    // Conservé pendant une rotation et après un arrêt de l'application par le système.
    var ecran by rememberSaveable { mutableStateOf(Ecran.CARTE) }
    val retour: () -> Unit = { ecran.parent?.let { ecran = it } }

    BackHandler(enabled = ecran.parent != null, onBack = retour)

    when (ecran) {
        Ecran.CARTE -> EcranCarte(
            ouvrirPoints = { ecran = Ecran.POINTS },
            ouvrirParametres = { ecran = Ecran.PARAMETRES },
            ouvrirAPropos = { ecran = Ecran.A_PROPOS },
        )
        Ecran.POINTS -> EcranPoints(retour)
        Ecran.PARAMETRES -> EcranParametres(retour, ouvrirAPropos = { ecran = Ecran.A_PROPOS })
        Ecran.A_PROPOS -> EcranAPropos(retour)
    }
}
