package ca.territoirelibre.app.points

import ca.territoirelibre.app.geo.Endroit
import java.io.Serializable

/** Une zone dessinée au doigt n'en a jamais besoin d'autant. Au-delà, le contour ne peut pas être modifié. */
const val MAXIMUM_COINS = 500

/** Étapes gardées pour « Défaire », limitées aussi par leur taille : Android refuse un état d'écran trop gros. */
private const val MAXIMUM_ETAPES = 50
private const val MAXIMUM_COINS_ETAPES = 4_000

/** Ce que le doigt a touché : le coin [rang], ou le milieu du côté qui part de ce coin. */
data class PartieTouchee(val rang: Int, val milieu: Boolean = false)

/**
 * Contour en cours de dessin, un coin à la fois. [zone] : numéro de la zone modifiée, ou 0 pour une nouvelle.
 * Tant qu'il n'est pas [ferme], chaque toucher ajoute un coin. Les coins se déplacent en les faisant glisser.
 * [choisi] : coin mis en évidence, que l'utilisateur peut supprimer.
 */
data class Dessin(
    val zone: Long = 0,
    val coins: List<Endroit> = emptyList(),
    val ferme: Boolean = false,
    val choisi: Int? = null,
    private val etapes: List<Etape> = emptyList(),
) : Serializable {
    data class Etape(val coins: List<Endroit>, val ferme: Boolean) : Serializable

    val modifie get() = etapes.isNotEmpty()
    val croise get() = coins.size > 3 && seCroise(coins)

    /** Nulle tant que les coins n'entourent pas une surface. */
    val forme get() = contourPropre(coins)?.let(::formeSimple)
    val peutFermer get() = !ferme && coins.size >= 3
    val peutEnregistrer get() = ferme && forme != null && !croise
    val peutSupprimerCoin get() = choisi != null && (!ferme || coins.size > 3)

    /** Toucher bref. Toucher le premier coin ferme la zone; toucher un autre coin le choisit, pour le supprimer. */
    fun toucher(endroit: Endroit, partie: PartieTouchee?): Dessin {
        val coin = partie?.takeIf { !it.milieu }?.rang
        return when {
            coin == 0 && peutFermer -> fermer()
            coin != null -> copy(choisi = coin.takeIf { it != choisi })
            partie != null && ferme -> glisser(partie, milieu(partie.rang))
            !ferme && coins.size < MAXIMUM_COINS -> suite(coins + endroit)
            else -> copy(choisi = null)
        }
    }

    /**
     * Amène [partie] à [endroit]. Le milieu d'un côté devient un nouveau coin. Tout le geste compte pour une seule
     * étape s'il part toujours du même dessin.
     */
    fun glisser(partie: PartieTouchee, endroit: Endroit): Dessin {
        if (partie.milieu && coins.size >= MAXIMUM_COINS) return this
        val nouveaux = coins.toMutableList()
        val rang = if (partie.milieu) partie.rang + 1 else partie.rang
        if (partie.milieu) nouveaux.add(rang, endroit) else nouveaux[rang] = endroit
        return suite(nouveaux).copy(choisi = rang)
    }

    fun fermer() = if (peutFermer) suite(coins, ferme = true) else this

    fun supprimerCoin() =
        if (peutSupprimerCoin) suite(coins.filterIndexed { i, _ -> i != choisi }) else this

    fun defaire(): Dessin {
        val derniere = etapes.lastOrNull() ?: return this
        return copy(coins = derniere.coins, ferme = derniere.ferme, choisi = null, etapes = ArrayList(etapes.dropLast(1)))
    }

    /** Milieu du côté qui part du coin [rang]. */
    fun milieu(rang: Int): Endroit {
        val a = coins[rang]
        val b = coins[(rang + 1) % coins.size]
        return Endroit((a.latitude + b.latitude) / 2, (a.longitude + b.longitude) / 2)
    }

    private fun suite(nouveaux: List<Endroit>, ferme: Boolean = this.ferme): Dessin {
        val toutes = etapes + Etape(coins, this.ferme)
        var total = 0
        // La plus récente est toujours gardée.
        val gardees = toutes.takeLast(MAXIMUM_ETAPES).takeLastWhile {
            total += it.coins.size
            total <= MAXIMUM_COINS_ETAPES
        }
        return copy(coins = ArrayList(nouveaux), ferme = ferme, choisi = null, etapes = ArrayList(gardees))
    }
}

/** Reprend le contour d'une zone. Nul s'il est trop complexe pour être modifié au doigt : trous, parties multiples. */
fun dessinDe(zone: Zone): Dessin? {
    val contour = zone.forme.polygones.singleOrNull()?.singleOrNull() ?: return null
    return if (contour.size <= MAXIMUM_COINS) Dessin(zone.id, ArrayList(contour), ferme = true) else null
}
