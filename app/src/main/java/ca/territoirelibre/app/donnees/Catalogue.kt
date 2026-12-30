package ca.territoirelibre.app.donnees

import androidx.core.graphics.toColorInt
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * [PLEIN] convient à toutes les géométries : pour un point, c'est un rond. [BALISE] est un sapin dans un rond dont la pointe
 * suit l'attribut `cap` des tuiles. [ARBRE] est un vieil arbre avec une médaille. [FIN] et [FILET] sont des traits pleins plus minces, pour des lignes nombreuses.
 */
enum class Motif { PLEIN, TIRETS, POINTILLES, FIN, FILET, TRIANGLE, TRIANGLE_CREUX, BALISE, BALISE_CREUSE, ARBRE }

enum class Geometrie(val motifs: Set<Motif>) {
    SURFACE(setOf(Motif.PLEIN)),
    LIGNE(setOf(Motif.PLEIN, Motif.TIRETS, Motif.POINTILLES, Motif.FIN, Motif.FILET)),
    POINT(setOf(Motif.PLEIN, Motif.TRIANGLE, Motif.TRIANGLE_CREUX, Motif.BALISE, Motif.BALISE_CREUSE, Motif.ARBRE)),
}

/** [valeur] : attribut `c` des tuiles. [masquee] : cachée tant que l'utilisateur ne l'affiche pas. */
data class Classe(
    val valeur: Int,
    val nom: String,
    val couleur: Int,
    /** Pour le thème sombre et l'imagerie. */
    val couleurSombre: Int,
    val motif: Motif,
    val masquee: Boolean,
    /** Attribut des tuiles écrit le long des lignes, en mètres. */
    val etiquette: String? = null,
    /** Part de couleur d'une surface, de 0 à 1. Nulle : l'opacité ordinaire et un contour. Permet deux forces d'une même couleur. */
    val opacite: Float? = null,
) {
    init {
        require(opacite == null || opacite in 0.1f..1f) { "Opacité invalide" }
    }
}

/** Attribut des tuiles à montrer quand un objet est touché. */
data class ChampFiche(val champ: String, val nom: String)

/** Couches réunies en un seul téléchargement, et sous un même titre dans le menu des couches. */
data class GroupeCouches(val id: String, val nom: String, val description: String)

/**
 * Couche du catalogue, facultative ou [incluse], entièrement décrite par le catalogue : en ajouter une ne demande aucun changement à l'application.
 * Elle ne sert jamais au statut des terres. Voir « Couches facultatives » dans `docs/DONNEES.md`.
 */
data class CoucheFacultative(
    val couche: Couche,
    val nom: String,
    val description: String,
    val avertissement: String,
    val source: String,
    val licence: String,
    /** Date des données dans la version offerte, comme « 2026-07-03 ». */
    val date: String,
    val geometrie: Geometrie,
    val zoomMin: Int,
    val zoomMax: Int,
    val classes: List<Classe>,
    val fiche: List<ChampFiche>,
    val paquets: List<Paquet>,
    /** Faux si la couche n'est plus au catalogue : elle reste utilisable, mais ne se télécharge plus. */
    val offerte: Boolean = true,
    /** Vrai si elle accompagne chaque région, sans être choisie. Elle se masque, mais ne se retire pas seule. */
    val incluse: Boolean = false,
    /** Faux si la légende montre les classes sans interrupteur : toute la couche s'affiche ou se cache d'un coup. */
    val classesCommutables: Boolean = true,
    val groupe: GroupeCouches? = null,
    /** Titre du menu des couches sous lequel elle est rangée. */
    val famille: String? = groupe?.nom,
    /** Vrai si elle reste cachée jusqu'à ce que l'utilisateur l'affiche. */
    val masquee: Boolean = false,
    /** Comment la couche est calculée, montré par le bouton « ? ». Vide pour des données reprises telles quelles. */
    val methode: String = "",
    /** Nom scientifique, montré plus pâle après [nom]. Vide si la couche n'en a pas. */
    val latin: String = "",
) {
    init {
        require(couche !in Couche.ESSENTIELLES) { "Nom réservé" }
        require(nom.isNotBlank()) { "Nom absent" }
        require(zoomMin in 4..zoomMax && zoomMax <= ZOOM_MAX_FACULTATIF) { "Zooms invalides" }
        require(classes.isNotEmpty() && classes.distinctBy { it.valeur }.size == classes.size) { "Classes invalides" }
        require(classes.size <= CLASSES_MAX) { "Trop de classes" }
        require(classes.all { it.motif in geometrie.motifs }) { "Motif impossible" }
        require(paquets.all { it.cle.couche == couche && it.compresse }) { "Paquet invalide" }
    }

    /** Paquets de [regions] qui sont absents, ou installés dans une autre version. */
    fun aTelecharger(installes: Map<ClePaquet, String>, regions: Set<Int>): List<Paquet> =
        if (offerte) paquets.filter { it.cle.region in regions && installes[it.cle] != it.version } else emptyList()

    private companion object {
        const val ZOOM_MAX_FACULTATIF = 13

        /** Chaque classe ajoute une couche ou deux à la carte, qui devient lente quand il y en a des centaines. */
        const val CLASSES_MAX = 12
    }
}

/** [versions] : version installée de chaque région. */
data class CoucheInstallee(val definition: CoucheFacultative, val versions: Map<Int, String>) {
    /** Vrai si [CoucheFacultative.date] est bien celle des données installées. */
    val aJour: Boolean
        get() = versions.all { (region, version) ->
            definition.paquets.any { it.cle.region == region && it.version == version }
        }
}

data class Catalogue(val couches: List<CoucheFacultative>) {
    fun paquets(cles: Set<ClePaquet>): List<Paquet> = couches.flatMap { it.paquets }.filter { it.cle in cles }

    fun trouver(couche: Couche): CoucheFacultative? = couches.find { it.couche == couche }

    /** Paquets installés dont une autre version est offerte, par couche. Une couche incluse est due à toute région installée. */
    fun misesAJour(installes: Map<ClePaquet, String>): Map<CoucheFacultative, List<Paquet>> = couches
        .associateWith { couche ->
            val repere = if (couche.incluse) Couche.BASE else couche.couche
            couche.aTelecharger(installes, installes.keys.filter { it.couche == repere }.map { it.region }.toSet())
        }
        .filterValues { it.isNotEmpty() }

    companion object {
        /**
         * Une couche qui utilise une nouveauté inconnue de cette version est ignorée, sans nuire aux autres.
         * Lève [ManifesteInvalide] ou [ManifesteIncompatible] si rien n'est lisible.
         */
        fun lire(json: String): Catalogue = try {
            Catalogue(couches(json).mapNotNull(::lireCouche).distinctBy { it.couche })
        } catch (erreur: JSONException) {
            throw ManifesteInvalide(erreur)
        }

        /**
         * Texte à enregistrer : le [nouveau] catalogue, plus les couches [installees] qui n'y sont plus ou que cette version
         * ne sait plus lire. Sans leur description, elles occuperaient de l'espace sans pouvoir être vues ni retirées.
         */
        fun fusionner(nouveau: String, ancien: String?, installees: Set<Couche>): String = try {
            val lisibles = lire(nouveau).couches.map { it.couche }.toSet()
            val aGarder = (installees - lisibles).map { it.id }
            val gardees = if (ancien == null || aGarder.isEmpty()) {
                emptyList()
            } else {
                couches(ancien).filter { it.optString("id") in aGarder }.onEach { it.put("offerte", false) }
            }
            val valides = couches(nouveau).filter { it.optString("id") !in aGarder }
            JSONObject().put("schema", SCHEMA).put("couches", JSONArray(valides + gardees)).toString()
        } catch (erreur: JSONException) {
            throw ManifesteInvalide(erreur)
        }

        private const val SCHEMA = 1

        private fun couches(json: String): List<JSONObject> {
            val racine = JSONObject(json)
            if (racine.getInt("schema") != SCHEMA) throw ManifesteIncompatible()
            return racine.getJSONArray("couches").objets()
        }

        private fun JSONArray.objets() = List(length()) { getJSONObject(it) }

        private fun lireCouche(fiche: JSONObject): CoucheFacultative? = try {
            val couche = Couche(fiche.getString("id"))
            val zooms = fiche.getJSONArray("zooms")
            val groupe = fiche.optJSONObject("groupe")?.let {
                GroupeCouches(it.getString("id"), it.getString("nom"), it.getString("description"))
            }
            val recueil = fiche.optJSONObject("recueil")?.getString("fichier")
            CoucheFacultative(
                couche = couche,
                nom = fiche.getString("nom"),
                description = fiche.getString("description"),
                avertissement = fiche.getString("avertissement"),
                source = fiche.getString("source"),
                licence = fiche.getString("licence"),
                date = fiche.getString("date"),
                geometrie = Geometrie.valueOf(fiche.getString("geometrie").uppercase()),
                zoomMin = zooms.getInt(0),
                zoomMax = zooms.getInt(1),
                classes = fiche.getJSONArray("classes").objets().map {
                    Classe(
                        valeur = it.getInt("valeur"),
                        nom = it.getString("nom"),
                        couleur = it.getString("couleur").toColorInt(),
                        couleurSombre = it.getString("couleurSombre").toColorInt(),
                        motif = Motif.valueOf(it.getString("motif").uppercase()),
                        masquee = it.getBoolean("masquee"),
                        etiquette = it.optString("etiquette").ifEmpty { null },
                        opacite = if (it.has("opacite")) it.getInt("opacite") / 100f else null,
                    )
                },
                fiche = fiche.getJSONArray("fiche").objets().map { ChampFiche(it.getString("champ"), it.getString("nom")) },
                paquets = fiche.getJSONArray("paquets").objets().map { lirePaquet(ClePaquet(it.getInt("region"), couche), it, recueil) },
                offerte = fiche.optBoolean("offerte", true),
                incluse = fiche.optBoolean("incluse"),
                classesCommutables = fiche.optBoolean("classesCommutables", true),
                masquee = fiche.optBoolean("masquee", false),
                methode = fiche.optString("methode"),
                latin = fiche.optString("latin"),
                groupe = groupe,
                famille = fiche.optString("famille").ifEmpty { groupe?.nom },
            )
        } catch (_: JSONException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
