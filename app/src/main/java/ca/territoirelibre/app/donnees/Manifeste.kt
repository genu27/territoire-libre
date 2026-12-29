package ca.territoirelibre.app.donnees

import ca.territoirelibre.app.BuildConfig
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** Contenu d'un paquet : l'une des trois couches [ESSENTIELLES], ou une couche facultative du [Catalogue]. */
@JvmInline
value class Couche(val id: String) {
    init {
        // Sert à former des noms de fichiers et peut venir du réseau.
        require(NOM.matches(id)) { "Couche invalide" }
    }

    companion object {
        private val NOM = Regex("[a-z]{3,20}")
        val BASE = Couche("base")
        val TERRITOIRE = Couche("territoire")
        val SATELLITE = Couche("satellite")

        /** Les trois paquets de chaque région, dans l'ordre où ils sont installés. */
        val ESSENTIELLES = listOf(BASE, TERRITOIRE, SATELLITE)
    }
}

/** Désigne un paquet sans sa version : une région et une couche. */
data class ClePaquet(val region: Int, val couche: Couche)

/** Fichier publié qui met bout à bout les paquets des régions d'une couche. Celui d'une région commence à l'octet [debut]. */
data class Recueil(val fichier: String, val debut: Long)

/** Tailles en octets. Voir « Manifeste » dans `docs/DONNEES.md`. */
data class Paquet(
    val cle: ClePaquet,
    val version: String,
    val fichier: String,
    val taille: Long,
    val contenu: Long,
    val installe: Long,
    val sha256: String,
    /** Nul si le paquet est publié seul, sous le nom [fichier]. Sinon, [fichier] ne sert que sur le téléphone. */
    val recueil: Recueil? = null,
) {
    init {
        // Ces textes viennent du réseau et servent à former des chemins de fichiers.
        require(NOM_SUR.matches(version)) { "Version invalide" }
        require(NOM_SUR.matches(fichier)) { "Nom de fichier invalide" }
        require(EMPREINTE.matches(sha256)) { "Empreinte invalide" }
        require(taille > 0 && contenu > 0 && installe > 0) { "Taille invalide" }
        require(cle.region in 1..17) { "Région inconnue" }
        require(recueil == null || NOM_SUR.matches(recueil.fichier) && recueil.debut >= 0) { "Recueil invalide" }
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

/** [application] : dernière version publiée de l'application, comme « 0.1.12 ». Nulle si elle n'est pas annoncée. */
data class Manifeste(val regions: List<Region>, val application: String? = null) {
    fun paquets(cles: Set<ClePaquet>): List<Paquet> = regions.flatMap { it.paquets }.filter { it.cle in cles }

    fun nomRegion(numero: Int): String = regions.first { it.numero == numero }.nom

    companion object {
        /** Lève [ManifesteIncompatible] ou [ManifesteInvalide]. */
        fun lire(json: String): Manifeste = try {
            val racine = JSONObject(json)
            if (racine.getInt("schema") != 1) throw ManifesteIncompatible()
            val regions = racine.getJSONArray("regions")
            Manifeste(
                regions = List(regions.length()) { lireRegion(regions.getJSONObject(it)) },
                application = racine.optString("application"),
            )
        } catch (erreur: JSONException) {
            throw ManifesteInvalide(erreur)
        } catch (erreur: IllegalArgumentException) {
            throw ManifesteInvalide(erreur)
        }

        private fun lireRegion(region: JSONObject): Region {
            val numero = region.getInt("region")
            val paquets = Couche.ESSENTIELLES.map { lirePaquet(ClePaquet(numero, it), region.getJSONObject(it.id)) }
            return Region(numero, region.getString("nom"), paquets)
        }
    }
}

/** [recueil] : nom du fichier qui réunit les régions de la couche, s'il y en a un. */
internal fun lirePaquet(cle: ClePaquet, fiche: JSONObject, recueil: String? = null) = Paquet(
    cle = cle,
    version = fiche.getString("version"),
    fichier = fiche.getString("fichier"),
    taille = fiche.getLong("taille"),
    contenu = fiche.getLong("contenu"),
    installe = fiche.getLong("installe"),
    sha256 = fiche.getString("sha256"),
    recueil = recueil?.let { Recueil(it, fiche.getLong("debut")) },
)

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

/** Faux si l'une des versions est illisible : un avis inutile dérangerait pour rien. */
internal fun versionPlusRecente(offerte: String?, actuelle: String): Boolean {
    val a = nombres(offerte) ?: return false
    val b = nombres(actuelle) ?: return false
    // « 0.1.10 » suit « 0.1.9 » : comparer les nombres, et non les textes.
    return a.zip(b).firstOrNull { (x, y) -> x != y }?.let { (x, y) -> x > y } == true
}

private fun nombres(version: String?): List<Int>? =
    version?.let(VERSION_APPLICATION::matchEntire)?.groupValues?.drop(1)?.map { it.toInt() }

private val VERSION_APPLICATION = Regex("(\\d{1,4})\\.(\\d{1,4})\\.(\\d{1,4})")

/** Les données sont revues chaque semaine au plus. Une horloge reculée ne doit pas bloquer la vérification. */
internal fun verificationDue(derniere: Long, maintenant: Long) = maintenant - derniere !in 0 until SEMAINE

private const val SEMAINE = 7 * 24 * 3_600_000L

/** Espace libre nécessaire : les paquets sont installés un à un, donc un seul occupe l'espace temporaire. */
fun espaceRequis(paquets: List<Paquet>): Long =
    if (paquets.isEmpty()) 0 else paquets.sumOf { it.installe } + paquets.maxOf { it.temporaire } + MARGE

/** Laisse au téléphone de quoi fonctionner. */
private const val MARGE = 100_000_000L

/** Les paquets et le catalogue sont publiés à côté du manifeste. */
fun adressePaquet(fichier: String): String = BuildConfig.ADRESSE_MANIFESTE.substringBeforeLast('/') + "/" + fichier
