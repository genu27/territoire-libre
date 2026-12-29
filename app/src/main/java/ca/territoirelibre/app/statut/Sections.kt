package ca.territoirelibre.app.statut

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import ca.territoirelibre.app.R
import ca.territoirelibre.app.territoire.ObjetTouche
import ca.territoirelibre.app.territoire.ProprieteMunicipale
import ca.territoirelibre.app.territoire.Sommet
import ca.territoirelibre.app.territoire.numeroLisible
import ca.territoirelibre.app.ui.nombre
import ca.territoirelibre.app.ui.superficie

/** Renseignements sur un endroit, préparés avant l'affichage. Ils accompagnent le statut et ne le changent jamais. */
data class Section(
    /** Nul si les champs complètent ceux de l'endroit au lieu d'avoir leur propre bloc. */
    val titre: String?,
    val champs: List<Renseignement>,
    val avertissement: String? = null,
    /** Nom scientifique, écrit plus pâle après le titre. */
    val latin: String = "",
)

/** [couleur] : celle de la légende. [copie] : ce qu'un toucher copie, s'il y a lieu. */
data class Renseignement(val nom: String, val valeur: String, val couleur: Int? = null, val copie: Copie? = null)

data class Copie(val texte: String, @param:StringRes val action: Int, @param:StringRes val confirmation: Int)

/** Objet d'une couche facultative : tout vient du catalogue, sauf [type], le libellé de sa classe. */
fun ObjetTouche.section(type: String, fondFonce: Boolean) = Section(
    titre = couche,
    champs = listOf(Renseignement(type, classe, if (fondFonce) couleurSombre else couleur)) +
        champs.map { (nom, valeur) -> Renseignement(nom, valeur) },
    avertissement = avertissement.ifEmpty { null },
    latin = latin,
)

/** Ce que le rôle d'évaluation dit de la propriété. Elle n'a pas de limites, d'où l'avertissement. */
@Composable
fun ProprieteMunicipale.section() = Section(
    titre = null,
    champs = listOfNotNull(
        Renseignement(stringResource(R.string.champ_utilisation), stringResource(utilisation.libelle)),
        superficie?.let { Renseignement(stringResource(R.string.champ_superficie), superficie(it.toDouble())) },
        if (lots.isEmpty()) null else lots(),
        Renseignement(
            stringResource(R.string.champ_limites),
            stringResource(if (lots.isEmpty()) R.string.municipal_limites else R.string.municipal_limites_lot),
        ),
    ),
    avertissement = stringResource(R.string.municipal_acces),
)

@Composable
fun Sommet.section() = altitude?.let {
    val valeur = stringResource(if (approximative) R.string.altitude_environ else R.string.altitude, nombre(it.toDouble()))
    Section(titre = null, champs = listOf(Renseignement(stringResource(R.string.champ_altitude), valeur)))
}

/** Le numéro permet de trouver les limites dans le cadastre, que sa licence interdit d'inclure ici. */
@Composable
private fun ProprieteMunicipale.lots(): Renseignement {
    val liste = lots.map {
        val numero = numeroLisible(it.numero)
        if (it.enPartie) stringResource(R.string.lot_en_partie, numero) else numero
    }.joinToString()
    return Renseignement(
        nom = stringResource(if (lots.size > 1) R.string.champ_lots else R.string.champ_lot),
        valeur = if (autresLots > 0) pluralStringResource(R.plurals.lots_autres, autresLots, liste, autresLots) else liste,
        copie = Copie(lots.joinToString { it.numero }, R.string.lots_copier, R.string.lots_copies),
    )
}
