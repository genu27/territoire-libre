package ca.territoirelibre.app.donnees

import ca.territoirelibre.app.BuildConfig
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** Les trois paquets d'une région, dans l'ordre où ils sont installés. */
enum class Couche { BASE, TERRITOIRE, SATELLITE }

/** Désigne un paquet sans sa version : une région et une couche. */
data class ClePaquet(val region: Int, val couche: Couche)

/** Tailles en octets. Voir « Manifeste » dans `docs/DONNEES.md`. */
data class Paquet(
    val cle: ClePaquet,
    val version: String,
    val fichier: String,
    val taille: Long,
    val contenu: Long,
    val installe: Long,
    val sha256: String,
) {
    init {
        // Ces textes viennent du réseau et servent à former des chemins de fichiers.
        require(NOM_SUR.matches(version)) { "Version invalide" }
        require(NOM_SUR.matches(fichier)) { "Nom de fichier invalide" }
        require(EMPREINTE.matches(sha256)) { "Empreinte invalide" }
        require(taille > 0 && contenu > 0 && installe > 0) { "Taille invalide" }
        require(cle.region in 1..17) { "Région inconnue" }
    }

    val compresse: Boolean get() = fichier.endsWith(".xz")

    /** Espace occupé seulement pendant l'installation, en plus de la taille installée. */
    val temporaire: Long
        // Le paquet est supprimé après la décompression. SQLite écrit ensuite les tuiles deux fois :
        // dans son journal, puis dans le fichier.
        get() = if (compresse) contenu + maxOf(taille, installe) else 0

    private companion object {
        val NOM_SUR = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,99}")
        val EMPREINTE = Regex("[0-9a-f]{64}")
    }
}

data class Region(val numero: Int, val nom: String, val paquets: List<Paquet>)

data class Manifeste(val regions: List<Region>) {
    fun paquets(cles: Set<ClePaquet>): List<Paquet> = regions.flatMap { it.paquets }.filter { it.cle in cles }

    fun nomRegion(numero: Int): String = regions.first { it.numero == numero }.nom

    companion object {
        /** Lève [ManifesteIncompatible] ou [ManifesteInvalide]. */
        fun lire(json: String): Manifeste = try {
            val racine = JSONObject(json)
            if (racine.getInt("schema") != 1) throw ManifesteIncompatible()
            val regions = racine.getJSONArray("regions")
            Manifeste(List(regions.length()) { lireRegion(regions.getJSONObject(it)) })
        } catch (erreur: JSONException) {
            throw ManifesteInvalide(erreur)
        } catch (erreur: IllegalArgumentException) {
            throw ManifesteInvalide(erreur)
        }

        private fun lireRegion(region: JSONObject): Region {
            val numero = region.getInt("region")
            val paquets = Couche.entries.map { couche ->
                val fiche = region.getJSONObject(couche.name.lowercase())
                Paquet(
                    cle = ClePaquet(numero, couche),
                    version = fiche.getString("version"),
                    fichier = fiche.getString("fichier"),
                    taille = fiche.getLong("taille"),
                    contenu = fiche.getLong("contenu"),
                    installe = fiche.getLong("installe"),
                    sha256 = fiche.getString("sha256"),
                )
            }
            return Region(numero, region.getString("nom"), paquets)
        }
    }
}

class ManifesteInvalide(cause: Throwable) : IOException(cause)

/** Le manifeste a été publié pour une version plus récente de l'application. */
class ManifesteIncompatible : IOException()

/** Paquets de la région qui sont absents, ou installés dans une autre version. */
fun Region.aTelecharger(installes: Map<ClePaquet, String>, satellite: Boolean): List<Paquet> =
    paquets.filter { (satellite || it.cle.couche != Couche.SATELLITE) && installes[it.cle] != it.version }

/** Paquets installés dont une autre version est offerte. Les régions à jour sont omises. */
fun Manifeste.misesAJour(installes: Map<ClePaquet, String>): List<Region> = regions
    .map { region -> region.copy(paquets = region.paquets.filter { it.cle in installes && installes[it.cle] != it.version }) }
    .filter { it.paquets.isNotEmpty() }

/** Les données sont revues chaque semaine au plus. Une horloge reculée ne doit pas bloquer la vérification. */
internal fun verificationDue(derniere: Long, maintenant: Long) = maintenant - derniere !in 0 until SEMAINE

private const val SEMAINE = 7 * 24 * 3_600_000L

/** Espace libre nécessaire : les paquets sont installés un à un, donc un seul occupe l'espace temporaire. */
fun espaceRequis(paquets: List<Paquet>): Long =
    if (paquets.isEmpty()) 0 else paquets.sumOf { it.installe } + paquets.maxOf { it.temporaire } + MARGE

/** Laisse au téléphone de quoi fonctionner. */
private const val MARGE = 100_000_000L

/** Les paquets sont publiés à côté du manifeste. */
fun adressePaquet(fichier: String): String = BuildConfig.ADRESSE_MANIFESTE.substringBeforeLast('/') + "/" + fichier
