package ca.territoirelibre.app.points

import android.content.Context
import android.database.SQLException
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** [couleur] : code de [CouleurPoint]. [visible] : faux si les points du groupe sont masqués sur la carte. */
@Entity(tableName = "groupe")
data class Groupe(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nom: String,
    val couleur: Int,
    val visible: Boolean = true,
)

/** [creeLe] : millisecondes depuis 1970. [groupeId] : nul pour un point sans groupe. */
@Entity(
    tableName = "point",
    foreignKeys = [
        ForeignKey(
            entity = Groupe::class,
            parentColumns = ["id"],
            childColumns = ["groupeId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("groupeId")],
)
data class PointInteret(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nom: String,
    val note: String = "",
    val latitude: Double,
    val longitude: Double,
    /**
     * En mètres au-dessus du niveau de la mer, comme dans un fichier GPX. Nulle pour un point créé dans
     * l'application : Android donne l'altitude selon l'ellipsoïde, décalée de quelques dizaines de mètres.
     */
    val altitude: Double? = null,
    val creeLe: Long,
    val groupeId: Long? = null,
)

@Dao
interface AccesPoints {
    @Query("SELECT * FROM groupe")
    fun groupes(): Flow<List<Groupe>>

    @Query("SELECT * FROM point")
    fun points(): Flow<List<PointInteret>>

    @Query("SELECT * FROM point WHERE id = :id")
    suspend fun point(id: Long): PointInteret?

    /** Renvoie le numéro attribué. */
    @Insert
    suspend fun ajouter(point: PointInteret): Long

    @Update
    suspend fun modifier(point: PointInteret)

    /** Ne touche à rien d'autre que l'endroit. L'altitude, propre à l'ancien, est effacée. */
    @Query("UPDATE point SET latitude = :latitude, longitude = :longitude, altitude = NULL WHERE id = :id")
    suspend fun deplacerPoint(id: Long, latitude: Double, longitude: Double)

    @Query("DELETE FROM point WHERE id = :id")
    suspend fun supprimerPoint(id: Long)

    /** Renvoie le numéro attribué. */
    @Insert
    suspend fun ajouter(groupe: Groupe): Long

    @Update
    suspend fun modifier(groupe: Groupe)

    /** Les points du groupe deviennent sans groupe. */
    @Query("DELETE FROM groupe WHERE id = :id")
    suspend fun supprimerGroupe(id: Long)

    @Query("DELETE FROM point WHERE groupeId = :id")
    suspend fun supprimerPointsDuGroupe(id: Long)

    @Transaction
    suspend fun supprimerGroupeEtPoints(id: Long) {
        supprimerPointsDuGroupe(id)
        supprimerGroupe(id)
    }
}

/**
 * Points d'intérêt de l'utilisateur. Ils n'existent nulle part ailleurs : toute nouvelle version exige une
 * migration, et `fallbackToDestructiveMigration`, qui efface tout, ne doit jamais être utilisé.
 */
@Database(entities = [Groupe::class, PointInteret::class], version = 1)
abstract class BasePoints : RoomDatabase() {
    abstract fun acces(): AccesPoints

    companion object {
        @Volatile
        private var instance: BasePoints? = null

        fun acces(contexte: Context): AccesPoints = (
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(contexte.applicationContext, BasePoints::class.java, "points.db")
                    .build()
                    .also { instance = it }
            }
            ).acces()
    }
}

/** Faux si l'écriture a échoué, par exemple parce que le stockage est plein. Rien n'est alors modifié. */
suspend fun ecrire(action: suspend () -> Unit): Boolean = try {
    action()
    true
} catch (_: SQLException) {
    false
}
