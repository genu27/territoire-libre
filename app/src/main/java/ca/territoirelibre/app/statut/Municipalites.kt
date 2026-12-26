package ca.territoirelibre.app.statut

import android.content.Context
import ca.territoirelibre.app.geo.Mercator
import ca.territoirelibre.app.geo.lireTuile
import ca.territoirelibre.app.territoire.GenreMunicipalite
import ca.territoirelibre.app.territoire.Municipalite
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Les contours inclus dans l'application sont simplifiés : plus près d'une limite, elle ne tranche pas. */
private const val MARGE = 100.0
private const val DIRECTIONS = 8

/** Municipalités, territoires non organisés et territoires autochtones de tout le Québec. */
class Municipalites(donnees: () -> ByteArray) {
    private val couche by lazy { lireTuile(donnees(), setOf("municipalites")).getValue("municipalites") }

    /** Celle de l'endroit d'abord, puis celles à moins de [MARGE] mètres. Vide hors du Québec. */
    fun chercher(latitude: Double, longitude: Double): List<Municipalite> {
        val projection = Mercator(couche.etendue)
        val x = projection.x(longitude)
        val y = projection.y(latitude)
        val marge = MARGE / projection.metres(latitude)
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
