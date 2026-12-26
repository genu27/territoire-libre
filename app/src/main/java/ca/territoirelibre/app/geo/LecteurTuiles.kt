package ca.territoirelibre.app.geo

import android.database.sqlite.SQLiteException
import java.io.IOException

/** Contenu décompressé d'une tuile installée, ou nul si elle n'existe pas. */
typealias SourceTuiles = suspend (z: Int, x: Int, y: Int) -> ByteArray?

sealed interface LectureTuile {
    class Lue(val couches: Map<String, CoucheTuile>) : LectureTuile
    data object Absente : LectureTuile

    /** Contenu incompréhensible : la relire ne changerait rien. */
    data object Endommagee : LectureTuile

    /** Erreur peut-être passagère : ne pas la garder en mémoire. */
    data object Echec : LectureTuile
}

/** Lit une tuile et décode ses [couches]. Une annulation n'est jamais prise pour une erreur de lecture. */
internal suspend fun SourceTuiles.lireCouches(z: Int, x: Int, y: Int, couches: Set<String>): LectureTuile {
    val donnees = try {
        this(z, x, y) ?: return LectureTuile.Absente
    } catch (_: SQLiteException) {
        return LectureTuile.Echec
    } catch (_: IOException) {
        return LectureTuile.Echec
    }
    // Seul le décodage, qui ne suspend pas, peut lever n'importe quelle erreur : l'annulation en est une aussi.
    return try {
        LectureTuile.Lue(lireTuile(donnees, couches))
    } catch (_: RuntimeException) {
        LectureTuile.Endommagee
    }
}

/** Une seule couche, ou nul si elle manque pour quelque raison que ce soit. */
internal suspend fun SourceTuiles.lireSeule(z: Int, x: Int, y: Int, couche: String): CoucheTuile? =
    (lireCouches(z, x, y, setOf(couche)) as? LectureTuile.Lue)?.couches?.get(couche)
