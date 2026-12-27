package ca.territoirelibre.app.points

import java.io.Serializable

enum class EtapeAjout { NOM, ICONE, CHERCHER, GROUPE, FIN, NOTE }

/**
 * Nouveau point, déjà enregistré, que l'utilisateur complète une question à la fois sans quitter la carte.
 * Tout est facultatif : il peut s'arrêter à n'importe quelle étape. [nom] : ce qu'il a tapé, peut-être rien.
 * [revu] : vrai dès que le résumé a été montré. Le point ne peut alors plus être annulé par mégarde.
 */
data class Ajout(
    val point: Long,
    val creeLe: Long,
    val groupeId: Long? = null,
    val nom: String = "",
    val icone: IconePoint? = null,
    val note: String = "",
    val etape: EtapeAjout = EtapeAjout.NOM,
    val revu: Boolean = false,
) : Serializable {
    /** Nul quand il ne reste qu'à fermer. */
    fun suivante(): Ajout? = when (etape) {
        EtapeAjout.NOM -> a(EtapeAjout.ICONE)
        EtapeAjout.ICONE, EtapeAjout.CHERCHER -> a(EtapeAjout.GROUPE)
        EtapeAjout.GROUPE, EtapeAjout.NOTE -> a(EtapeAjout.FIN)
        EtapeAjout.FIN -> null
    }

    /** Nul quand il ne reste qu'à fermer. */
    fun precedente(): Ajout? = when (etape) {
        EtapeAjout.NOM -> if (revu) a(EtapeAjout.FIN) else null
        EtapeAjout.ICONE -> a(EtapeAjout.NOM)
        EtapeAjout.CHERCHER, EtapeAjout.GROUPE -> a(EtapeAjout.ICONE)
        EtapeAjout.NOTE -> a(EtapeAjout.FIN)
        EtapeAjout.FIN -> null
    }

    fun a(etape: EtapeAjout) = copy(etape = etape, revu = revu || etape == EtapeAjout.FIN)

    /** Un point sans nom prend celui de son icône, sinon [defaut]. */
    fun nomComplet(nomIcone: String?, defaut: String) = nom.trim().ifEmpty { nomIcone ?: defaut }

    /** Vrai si [autre] demande une nouvelle écriture. */
    fun memeContenu(autre: Ajout) = copy(etape = autre.etape, revu = autre.revu) == autre
}

private const val ICONES_PROPOSEES = 8

/** Proposées tant que l'utilisateur n'en a pas choisi assez. */
private val ICONES_COURANTES = listOf(
    IconePoint.ORIGNAL, IconePoint.MIRADOR, IconePoint.TENTE, IconePoint.POISSON, IconePoint.STATIONNEMENT,
    IconePoint.CHALET, IconePoint.BARRIERE, IconePoint.DANGER,
)

/** L'icône [choisie], puis les dernières utilisées, puis des icônes courantes. */
fun iconesProposees(points: List<PointInteret>, choisie: IconePoint?): List<IconePoint> {
    val recentes = points.sortedByDescending { it.id }.mapNotNull { IconePoint.deNom(it.icone) }
    return (listOfNotNull(choisie) + recentes + ICONES_COURANTES).distinct().take(ICONES_PROPOSEES)
}
