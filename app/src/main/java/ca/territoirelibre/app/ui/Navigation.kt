package ca.territoirelibre.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import ca.territoirelibre.app.carte.EcranCarte
import ca.territoirelibre.app.donnees.EcranInstallation
import ca.territoirelibre.app.donnees.EtatInstallation
import ca.territoirelibre.app.donnees.Installation
import ca.territoirelibre.app.parametres.EcranAPropos
import ca.territoirelibre.app.parametres.EcranParametres
import ca.territoirelibre.app.points.EcranPoints
import kotlinx.coroutines.flow.first

/** Chaque écran connaît celui où mène le bouton de retour. La carte est la racine. */
private enum class Ecran(val parent: Ecran?) {
    CARTE(null),
    INSTALLATION(CARTE),
    POINTS(CARTE),
    PARAMETRES(CARTE),
    A_PROPOS(PARAMETRES),
}

@Composable
fun Navigation() {
    val contexte = LocalContext.current
    val installation = remember { Installation.instance(contexte) }
    // Conservé pendant une rotation et après un arrêt de l'application par le système.
    // Nul au premier démarrage, le temps de savoir si une carte est installée.
    var ecran by rememberSaveable { mutableStateOf<Ecran?>(null) }
    val retour: () -> Unit = { ecran?.parent?.let { ecran = it } }

    LaunchedEffect(Unit) {
        if (ecran == null) {
            installation.ouvrir()
            val vide = installation.installes.first { it != null }.isNullOrEmpty()
            val aSuivre = when (installation.etat.first()) {
                EtatInstallation.Inactive, EtatInstallation.Terminee -> false
                else -> true
            }
            ecran = if (vide || aSuivre) Ecran.INSTALLATION else Ecran.CARTE
        }
    }
    BackHandler(enabled = ecran?.parent != null, onBack = retour)

    when (ecran) {
        null -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        Ecran.CARTE -> EcranCarte(
            ouvrirPoints = { ecran = Ecran.POINTS },
            ouvrirParametres = { ecran = Ecran.PARAMETRES },
            ouvrirAPropos = { ecran = Ecran.A_PROPOS },
            ouvrirInstallation = { ecran = Ecran.INSTALLATION },
        )
        Ecran.INSTALLATION -> EcranInstallation(installation, retour, ouvrirCarte = { ecran = Ecran.CARTE })
        Ecran.POINTS -> EcranPoints(retour)
        Ecran.PARAMETRES -> EcranParametres(
            retour,
            ouvrirInstallation = { ecran = Ecran.INSTALLATION },
            ouvrirAPropos = { ecran = Ecran.A_PROPOS },
        )
        Ecran.A_PROPOS -> EcranAPropos(retour)
    }
}
