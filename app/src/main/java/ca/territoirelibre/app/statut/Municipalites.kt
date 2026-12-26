package ca.territoirelibre.app.statut

import android.content.Context
import androidx.annotation.StringRes
import ca.territoirelibre.app.R
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** Les codes viennent de `outils/paquets/noms.py`. */
enum class GenreMunicipalite(val code: Int, @param:StringRes val libelle: Int) {
    MUNICIPALITE(1, R.string.champ_municipalite),
    NON_ORGANISE(2, R.string.champ_non_organise),
    AUTOCHTONE(3, R.string.champ_autochtone),
}

data class Municipalite(val nom: String, val genre: GenreMunicipalite)

/** Les contours inclus dans l'application sont simplifiés : plus près d'une limite, elle ne tranche pas. */
private const val MARGE = 100.0
private const val DIRECTIONS = 8
private const val CIRCONFERENCE = 40_075_016.686

/** Municipalités, territoires non organisés et territoires autochtones de tout le Québec. */
class Municipalites(donnees: () -> ByteArray) {
    private val couche by lazy { lireTuile(donnees(), setOf("municipalites")).getValue("municipalites") }

    /** Celle de l'endroit d'abord, puis celles à moins de [MARGE] mètres. Vide hors du Québec. */
    fun chercher(latitude: Double, longitude: Double): List<Municipalite> {
        val x = (longitude + 180) / 360 * couche.etendue
        val y = (1 - asinh(tan(latitude * PI / 180)) / PI) / 2 * couche.etendue
        val marge = MARGE * couche.etendue / (CIRCONFERENCE * cos(latitude * PI / 180))
        // Presque tous les polygones sont loin.
        val proches = couche.objets.filter {
            x >= it.gauche - marge && x <= it.droite + marge && y >= it.haut - marge && y <= it.bas + marge
        }
        val trouves = LinkedHashSet<Municipalite>()
        fun ajouter(u: Double, v: Double) = proches.filter { it.contient(u, v) }.mapNotNullTo(trouves) { objet ->
            val genre = GenreMunicipalite.entries.find { it.code == objet.entier("t") }
            val nom = objet.texte("n")
            if (genre == null || nom == null) null else Municipalite(nom, genre)
        }
        ajouter(x, y)
        for (i in 0 until DIRECTIONS) {
            val angle = 2 * PI * i / DIRECTIONS
            ajouter(x + marge * cos(angle), y + marge * sin(angle))
        }
        return trouves.toList()
    }

    companion object {
        @Volatile
        private var instance: Municipalites? = null

        fun instance(contexte: Context): Municipalites = instance ?: synchronized(this) {
            instance ?: contexte.applicationContext.assets.let { fichiers ->
                Municipalites { fichiers.open("municipalites.mvt").use { it.readBytes() } }
            }.also { instance = it }
        }
    }
}
