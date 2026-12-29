package ca.territoirelibre.app.statut

import ca.territoirelibre.app.geo.CoucheTuile
import ca.territoirelibre.app.geo.Mercator
import ca.territoirelibre.app.geo.SourceTuiles
import ca.territoirelibre.app.geo.lireSeule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.floor

/** Ce que la carte de base (attribut `kind_detail`) appelle un sentier à pied : ni trottoir, ni piste cyclable, ni chemin. */
internal val GENRES_SENTIER = listOf("path", "footway", "steps", "bridleway")

/** Le seul zoom où la carte de base donne le nom des sentiers. Le Nord-du-Québec, qui s'arrête au zoom 13, n'en a donc aucun. */
private const val ZOOM_NOMS = 15

/** Même sur une carte réduite, un sentier n'est « touché » que si le doigt est vraiment dessus, en mètres. */
private const val TOUCHER_MAXIMAL = 100.0

/** La position est sur un sentier à moins de cette distance, en mètres. */
private const val SUR_SENTIER = 10.0

/** Elle n'en sort que plus loin : l'erreur du GPS ferait sinon clignoter le nom. */
private const val HORS_SENTIER = 25.0

private class Trace(val nom: String, val metres: Double)

/** Nom du sentier le plus proche, à moins de [rayon] mètres, celui du doigt. Nul s'il n'y en a pas, ou s'il n'a pas de nom. */
suspend fun sentierIci(latitude: Double, longitude: Double, rayon: Double, lire: SourceTuiles): String? =
    withContext(Dispatchers.Default) {
        val maximum = rayon.coerceIn(SUR_SENTIER, TOUCHER_MAXIMAL)
        traces(latitude, longitude, maximum) { x, y -> lire.lireSeule(ZOOM_NOMS, x, y, "roads") }.firstOrNull()?.nom
    }

/** [sentierIci] pour une position qui change sans cesse. Créer une nouvelle instance quand les régions installées changent. */
class SuiviSentier(private val lire: SourceTuiles) {
    private var nom: String? = null
    private var tuiles = emptyMap<Pair<Int, Int>, CoucheTuile>()

    suspend fun sentier(latitude: Double, longitude: Double): String? = withContext(Dispatchers.Default) {
        val lues = mutableMapOf<Pair<Int, Int>, CoucheTuile>()
        val proches = traces(latitude, longitude, HORS_SENTIER) { x, y ->
            // Une lecture qui a échoué n'est pas gardée : elle est à refaire.
            (tuiles[x to y] ?: lire.lireSeule(ZOOM_NOMS, x, y, "roads"))?.also { lues[x to y] = it }
        }
        tuiles = lues
        val actuel = proches.find { it.nom == nom }
        val dessus = proches.firstOrNull()?.takeIf { it.metres <= SUR_SENTIER }
        // À un croisement, le sentier suivi garde son nom tant qu'on est dessus.
        nom = (actuel?.takeIf { it.metres <= SUR_SENTIER } ?: dessus ?: actuel)?.nom
        nom
    }
}

/** Sentiers nommés à moins de [rayon] mètres, du plus proche au plus loin. Lit aussi les tuiles voisines que ce rayon atteint. */
private suspend fun traces(
    latitude: Double,
    longitude: Double,
    rayon: Double,
    tuile: suspend (x: Int, y: Int) -> CoucheTuile?,
): List<Trace> {
    val projection = Mercator.auZoom(ZOOM_NOMS)
    val x = projection.x(longitude)
    val y = projection.y(latitude)
    val metres = projection.metres(latitude)
    val marge = rayon / metres
    val resultat = mutableListOf<Trace>()
    for (colonne in floor(x - marge).toInt()..floor(x + marge).toInt()) {
        for (rangee in floor(y - marge).toInt()..floor(y + marge).toInt()) {
            val couche = tuile(colonne, rangee) ?: continue
            val u = (x - colonne) * couche.etendue
            val v = (y - rangee) * couche.etendue
            for (objet in couche.objets) {
                if (objet.texte("kind_detail") !in GENRES_SENTIER) continue
                val nom = objet.texte("name") ?: continue
                val ecart = objet.parties.minOfOrNull { ecart(it, u, v) } ?: continue
                resultat += Trace(nom, ecart / couche.etendue * metres)
            }
        }
    }
    return resultat.filter { it.metres <= rayon }.sortedBy { it.metres }
}
