package ca.territoirelibre.app.points

import android.content.Context
import android.database.SQLException
import android.database.sqlite.SQLiteDatabaseCorruptException
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteQuery
import ca.territoirelibre.app.points.fichiers.PointGpx
import ca.territoirelibre.app.points.fichiers.ZoneLue
import ca.territoirelibre.app.points.fichiers.sansDoublons
import ca.territoirelibre.app.points.fichiers.zonesSansDoublons
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import java.io.IOException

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
    /** Nom d'une [IconePoint], ou nul pour une épingle simple. */
    val icone: String? = null,
)

/** Surface dessinée par l'utilisateur ou lue dans un fichier. Mêmes groupes que les points. */
@Entity(
    tableName = "zone",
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
data class Zone(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nom: String,
    val note: String = "",
    val forme: Forme,
    val creeLe: Long,
    val groupeId: Long? = null,
    /** Code de [CouleurPoint] choisi pour cette zone, ou nul pour suivre la couleur du groupe. */
    val couleur: Int? = null,
)

@Dao
interface AccesPoints {
    @Query("SELECT * FROM groupe")
    fun groupes(): Flow<List<Groupe>>

    @Query("SELECT * FROM point")
    fun points(): Flow<List<PointInteret>>

    @Query("SELECT * FROM groupe")
    suspend fun lireGroupes(): List<Groupe>

    @Query("SELECT * FROM point")
    suspend fun lirePoints(): List<PointInteret>

    @Query("SELECT * FROM zone")
    fun zones(): Flow<List<Zone>>

    @Query("SELECT * FROM zone")
    suspend fun lireZones(): List<Zone>

    @RawQuery
    suspend fun controler(requete: SupportSQLiteQuery): String

    /** Tous les points, zones et groupes, ou nul si la base est endommagée. */
    @Transaction
    suspend fun lireTout(): ContenuPoints? =
        if (controler(SimpleSQLiteQuery("PRAGMA quick_check(1)")) == "ok") {
            ContenuPoints(lireGroupes(), lirePoints(), lireZones())
        } else {
            null
        }

    @Query("SELECT * FROM point WHERE id = :id")
    suspend fun point(id: Long): PointInteret?

    /** Renvoie le numéro attribué. */
    @Insert
    suspend fun ajouter(point: PointInteret): Long

    @Insert
    suspend fun ajouter(points: List<PointInteret>)

    @Update
    suspend fun modifier(point: PointInteret)

    /** Réponses données pendant l'ajout, sur la carte. Ne touche ni à l'endroit, ni à la date. */
    @Query("UPDATE point SET nom = :nom, note = :note, groupeId = :groupeId, icone = :icone WHERE id = :id")
    suspend fun completerPoint(id: Long, nom: String, note: String, groupeId: Long?, icone: String?)

    /** Ne touche à rien d'autre que l'endroit. [altitude] : nulle pour un nouvel endroit, car elle est propre à l'ancien. */
    @Query("UPDATE point SET latitude = :latitude, longitude = :longitude, altitude = :altitude WHERE id = :id")
    suspend fun deplacerPoint(id: Long, latitude: Double, longitude: Double, altitude: Double?)

    @Query("DELETE FROM point WHERE id = :id")
    suspend fun supprimerPoint(id: Long)

    @Query("SELECT * FROM zone WHERE id = :id")
    suspend fun zone(id: Long): Zone?

    /** Renvoie le numéro attribué. */
    @Insert
    suspend fun ajouter(zone: Zone): Long

    /** Ne touche ni à la forme, ni à la date. */
    @Query("UPDATE zone SET nom = :nom, note = :note, groupeId = :groupeId, couleur = :couleur WHERE id = :id")
    suspend fun modifierZone(id: Long, nom: String, note: String, groupeId: Long?, couleur: Int?)

    @Query("UPDATE zone SET forme = :forme WHERE id = :id")
    suspend fun modifierForme(id: Long, forme: Forme)

    @Query("DELETE FROM zone WHERE id = :id")
    suspend fun supprimerZone(id: Long)

    /** Renvoie le numéro attribué. */
    @Insert
    suspend fun ajouter(groupe: Groupe): Long

    @Update
    suspend fun modifier(groupe: Groupe)

    /** Les points et les zones du groupe deviennent sans groupe. */
    @Query("DELETE FROM groupe WHERE id = :id")
    suspend fun supprimerGroupe(id: Long)

    @Query("DELETE FROM point WHERE groupeId = :id")
    suspend fun supprimerPointsDuGroupe(id: Long)

    @Query("DELETE FROM zone WHERE groupeId = :id")
    suspend fun supprimerZonesDuGroupe(id: Long)

    @Transaction
    suspend fun supprimerGroupeEtContenu(id: Long) {
        supprimerPointsDuGroupe(id)
        supprimerZonesDuGroupe(id)
        supprimerGroupe(id)
    }

    /**
     * Ajoute les points lus dans un fichier, sauf les doublons, et crée les groupes manquants.
     * [maintenant] : date des points qui n'en ont pas. Renvoie le nombre de points ajoutés.
     */
    @Transaction
    suspend fun importer(lus: List<PointGpx>, maintenant: Long): Int {
        val groupes = lireGroupes()
        val nouveaux = sansDoublons(lus, groupes, lirePoints())
        val numeros = creerGroupesManquants(nouveaux.mapNotNull { it.groupe }, groupes)
        ajouter(
            nouveaux.map {
                PointInteret(
                    nom = it.nom,
                    note = it.note,
                    latitude = it.latitude,
                    longitude = it.longitude,
                    altitude = it.altitude,
                    creeLe = it.creeLe ?: maintenant,
                    groupeId = it.groupe?.let { nom -> numeros[cleGroupe(nom)] },
                    icone = it.icone,
                )
            },
        )
        return nouveaux.size
    }

    /** Même règle que [importer], pour les zones. */
    @Transaction
    suspend fun importerZones(lues: List<ZoneLue>, maintenant: Long): Int {
        val groupes = lireGroupes()
        val nouvelles = zonesSansDoublons(lues, groupes, lireZones())
        val numeros = creerGroupesManquants(nouvelles.mapNotNull { it.groupe }, groupes)
        for (zone in nouvelles) {
            ajouter(
                Zone(
                    nom = zone.nom,
                    note = zone.note,
                    forme = zone.forme,
                    creeLe = zone.creeLe ?: maintenant,
                    groupeId = zone.groupe?.let { nom -> numeros[cleGroupe(nom)] },
                    couleur = zone.couleur,
                ),
            )
        }
        return nouvelles.size
    }

    /** Crée les groupes de [noms] absents de [groupes]. Renvoie le numéro de tous les groupes, selon [cleGroupe]. */
    @Transaction
    suspend fun creerGroupesManquants(noms: List<String>, groupes: List<Groupe>): Map<String, Long> {
        val tous = groupes.toMutableList()
        val numeros = groupes.associateTo(HashMap()) { cleGroupe(it.nom) to it.id }
        for (nom in noms) {
            if (cleGroupe(nom) in numeros) continue
            val groupe = Groupe(nom = nom, couleur = couleurProposee(tous).code)
            numeros[cleGroupe(nom)] = ajouter(groupe)
            tous += groupe
        }
        return numeros
    }
}

/** Ajoute les zones. Les groupes et les points ne sont pas touchés. */
internal val CREATION_ZONES = listOf(
    "CREATE TABLE IF NOT EXISTS `zone` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nom` TEXT NOT NULL, " +
        "`note` TEXT NOT NULL, `forme` TEXT NOT NULL, `creeLe` INTEGER NOT NULL, `groupeId` INTEGER, `couleur` INTEGER, " +
        "FOREIGN KEY(`groupeId`) REFERENCES `groupe`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
    "CREATE INDEX IF NOT EXISTS `index_zone_groupeId` ON `zone` (`groupeId`)",
)

private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) = CREATION_ZONES.forEach(db::execSQL)
}

/** Ajoute l'icône. Les points existants gardent leur épingle. */
internal const val AJOUT_ICONE = "ALTER TABLE `point` ADD COLUMN `icone` TEXT"

private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) = db.execSQL(AJOUT_ICONE)
}

/**
 * Points d'intérêt et zones de l'utilisateur. Ils n'existent nulle part ailleurs : toute nouvelle version exige une
 * migration, et `fallbackToDestructiveMigration`, qui efface tout, ne doit jamais être utilisé.
 */
@Database(entities = [Groupe::class, PointInteret::class, Zone::class], version = 3)
@TypeConverters(ConversionForme::class)
abstract class BasePoints : RoomDatabase() {
    abstract fun acces(): AccesPoints

    companion object {
        @Volatile
        private var instance: BasePoints? = null

        @Volatile
        private var copie: CopieSecours? = null

        fun acces(contexte: Context): AccesPoints = (
            instance ?: synchronized(this) { instance ?: ouvrir(contexte.applicationContext).also { instance = it } }
            ).acces()

        fun copieSecours(contexte: Context): CopieSecours = copie ?: synchronized(this) {
            copie ?: contexte.applicationContext.let { application ->
                // Ce dossier est exclu de toute sauvegarde d'Android.
                CopieSecours { application.noBackupFilesDir }.also { copie = it }
            }
        }

        private fun ouvrir(contexte: Context): BasePoints {
            val copie = copieSecours(contexte)
            val base = Room.databaseBuilder(contexte, BasePoints::class.java, "points.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .addCallback(Retablissement(copie))
                .build()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { base.acces().tenirCopie(copie) }
            return base
        }
    }
}

/**
 * Une base créée alors qu'une copie existe remplace une base perdue. La copie y est versée dans la
 * transaction qui crée les tables : si elle échoue, tout est repris à la prochaine ouverture.
 */
private class Retablissement(private val copie: CopieSecours) : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        val contenu = try {
            copie.lire() ?: return
        } catch (_: IOException) {
            copie.signaler(CopieSecours.ILLISIBLE)
            return
        }
        for (groupe in contenu.groupes) {
            db.execSQL(
                "INSERT INTO groupe (id, nom, couleur, visible) VALUES (?, ?, ?, ?)",
                arrayOf<Any?>(groupe.id, groupe.nom, groupe.couleur, if (groupe.visible) 1 else 0),
            )
        }
        for (point in contenu.points) {
            db.execSQL(
                "INSERT INTO point (id, nom, note, latitude, longitude, altitude, creeLe, groupeId, icone) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any?>(
                    point.id, point.nom, point.note, point.latitude, point.longitude, point.altitude,
                    point.creeLe, point.groupeId, point.icone,
                ),
            )
        }
        for (zone in contenu.zones) {
            db.execSQL(
                "INSERT INTO zone (id, nom, note, forme, creeLe, groupeId, couleur) VALUES (?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any?>(
                    zone.id, zone.nom, zone.note, ConversionForme().ecrire(zone.forme), zone.creeLe, zone.groupeId,
                    zone.couleur,
                ),
            )
        }
        copie.signaler(contenu.points.size + contenu.zones.size)
    }
}

/** Refait la copie peu après chaque changement, et au démarrage si l'application s'est arrêtée avant. */
private suspend fun AccesPoints.tenirCopie(copie: CopieSecours) {
    copie.chargerAvis()
    combine(groupes(), points(), zones()) { _, _, _ -> }.collectLatest {
        delay(1_000)
        try {
            lireTout()?.let(copie::enregistrer)
        } catch (e: SQLiteDatabaseCorruptException) {
            // Android vient d'effacer la base et Room garderait une connexion fermée. L'application s'arrête :
            // la copie sera rétablie à la prochaine ouverture.
            throw e
        } catch (_: SQLException) {
            // Lecture impossible : la dernière bonne copie est gardée.
        } catch (_: IOException) {
            // Stockage plein : la copie sera refaite au prochain changement ou démarrage.
        }
    }
}

/** Faux si l'écriture a échoué, par exemple parce que le stockage est plein. Rien n'est alors modifié. */
suspend fun ecrire(action: suspend () -> Unit): Boolean = try {
    action()
    true
} catch (_: SQLException) {
    false
}

/** Tout ce que l'utilisateur a enregistré, classé par groupe et tenu à jour. */
fun AccesPoints.sections(): Flow<List<Section>> =
    combine(groupes(), points(), zones(), ::classer).flowOn(Dispatchers.Default)
