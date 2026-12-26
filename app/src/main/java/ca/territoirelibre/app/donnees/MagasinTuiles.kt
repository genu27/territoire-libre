package ca.territoirelibre.app.donnees

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabaseCorruptException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Fichier MBTiles local qui réunit les tuiles vectorielles de toutes les régions installées.
 *
 * Une tuile partagée par plusieurs régions n'est enregistrée qu'une fois : la colonne `regions`
 * contient un bit par région. La carte peut lire pendant qu'une région est ajoutée ou retirée.
 *
 * Ce fichier ne doit jamais être ouvert par la source `mbtiles://` de MapLibre, qui utilise une
 * autre copie de SQLite : les verrous ne sont pas partagés et l'application s'arrête brutalement.
 */
class MagasinTuiles(private val fichier: File) {

    private val etatRegions = MutableStateFlow<Map<Int, String>?>(null)

    /** Version installée de chaque région. Nul tant que [ouvrir] n'a pas été appelé. */
    val regions: StateFlow<Map<Int, String>?> = etatRegions.asStateFlow()

    private var connexion: SQLiteDatabase? = null

    /** Android supprime et ferme un fichier endommagé : on repart alors d'un fichier vide. */
    private val base: SQLiteDatabase
        @Synchronized get() = connexion?.takeIf { it.isOpen } ?: ouvrirFichier().also { connexion = it }

    private fun ouvrirFichier(): SQLiteDatabase {
        fichier.parentFile?.mkdirs()
        val options = SQLiteDatabase.CREATE_IF_NECESSARY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
        return SQLiteDatabase.openDatabase(fichier.path, null, options).apply {
            // Doit précéder la création des tables. Permet de rendre l'espace d'une région retirée.
            execSQL("PRAGMA auto_vacuum = INCREMENTAL")
            execSQL(
                "CREATE TABLE IF NOT EXISTS tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, " +
                    "tile_data BLOB NOT NULL, regions INTEGER NOT NULL, " +
                    "PRIMARY KEY (zoom_level, tile_column, tile_row))",
            )
            execSQL("CREATE TABLE IF NOT EXISTS regions (region INTEGER PRIMARY KEY, version TEXT NOT NULL)")
            enableWriteAheadLogging()
        }
    }

    /** Ne crée pas le fichier : une couche facultative peut ne jamais être téléchargée. */
    suspend fun ouvrir() = withContext(Dispatchers.IO) {
        if (fichier.exists()) actualiserRegions() else etatRegions.value = emptyMap()
    }

    /** Tuile décompressée, en numérotation XYZ, ou nul si elle n'est pas installée. */
    suspend fun lire(z: Int, x: Int, y: Int): ByteArray? = withContext(Dispatchers.IO) {
        // Comme [ouvrir], ne crée pas le fichier.
        if (!fichier.exists()) return@withContext null
        try {
            base.rawQuery(
                "SELECT tile_data FROM tiles WHERE zoom_level = ? AND tile_column = ? AND tile_row = ?",
                arrayOf("$z", "$x", "${rangeeTms(z, y)}"),
            ).use { if (it.moveToFirst()) decompresser(it.getBlob(0)) else null }
        } catch (_: SQLiteDatabaseCorruptException) {
            actualiserRegions()
            null
        }
    }

    /** Ajoute ou remplace une région. Tout est enregistré, ou rien si l'opération est interrompue. */
    suspend fun ajouter(region: Int, version: String, paquet: File) = withContext(Dispatchers.IO) {
        val bit = bitRegion(region)
        transaction {
            effacerBit(bit)
            copierTuiles(paquet, bit)
            execSQL("DELETE FROM tiles WHERE regions = 0")
            execSQL("INSERT OR REPLACE INTO regions VALUES (?, ?)", arrayOf<Any>(region, version))
        }
        libererEspace()
        actualiserRegions()
    }

    suspend fun retirer(region: Int) = withContext(Dispatchers.IO) {
        transaction {
            effacerBit(bitRegion(region))
            execSQL("DELETE FROM tiles WHERE regions = 0")
            execSQL("DELETE FROM regions WHERE region = ?", arrayOf(region))
        }
        libererEspace()
        actualiserRegions()
    }

    private fun SQLiteDatabase.effacerBit(bit: Int) =
        execSQL("UPDATE tiles SET regions = regions & ~? WHERE regions & ? != 0", arrayOf(bit, bit))

    /** Copie ligne par ligne, car ATTACH désactiverait la lecture pendant l'écriture. */
    private fun SQLiteDatabase.copierTuiles(paquet: File, bit: Int) {
        val options = SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
        SQLiteDatabase.openDatabase(paquet.path, null, options).use { source ->
            // UPSERT n'existe pas dans la version de SQLite d'Android 8 à 10.
            val cle = "zoom_level = ?3 AND tile_column = ?4 AND tile_row = ?5"
            val modifier = compileStatement("UPDATE tiles SET tile_data = ?1, regions = regions | ?2 WHERE $cle")
            val inserer = compileStatement(
                "INSERT INTO tiles (tile_data, regions, zoom_level, tile_column, tile_row) VALUES (?1, ?2, ?3, ?4, ?5)",
            )
            source.rawQuery("SELECT tile_data, zoom_level, tile_column, tile_row FROM tiles", null).use { lignes ->
                while (lignes.moveToNext()) {
                    val donnees = compresser(lignes.getBlob(0))
                    for (requete in listOf(modifier, inserer)) {
                        requete.bindBlob(1, donnees)
                        requete.bindLong(2, bit.toLong())
                        for (colonne in 1..3) requete.bindLong(colonne + 2, lignes.getLong(colonne))
                    }
                    if (modifier.executeUpdateDelete() == 0) inserer.executeInsert()
                }
            }
        }
    }

    private fun transaction(operations: SQLiteDatabase.() -> Unit) {
        base.beginTransactionNonExclusive()
        try {
            base.operations()
            base.setTransactionSuccessful()
        } finally {
            base.endTransaction()
        }
    }

    private fun libererEspace() {
        // Ces commandes ne s'exécutent au complet que si leurs résultats sont lus.
        for (commande in listOf("PRAGMA incremental_vacuum", "PRAGMA wal_checkpoint(TRUNCATE)")) {
            base.rawQuery(commande, null).use { while (it.moveToNext()) Unit }
        }
    }

    private fun actualiserRegions() {
        etatRegions.value = base.rawQuery("SELECT region, version FROM regions ORDER BY region", null).use {
            buildMap { while (it.moveToNext()) put(it.getInt(0), it.getString(1)) }
        }
    }

    companion object {
        private val magasins = mutableMapOf<String, MagasinTuiles>()

        /** Une seule instance par fichier : elle coordonne les lectures et les écritures. */
        private fun magasin(contexte: Context, nom: String): MagasinTuiles = synchronized(magasins) {
            magasins.getOrPut(nom) { MagasinTuiles(File(contexte.filesDir, "cartes/$nom.mbtiles")) }
        }

        fun carteDeBase(contexte: Context): MagasinTuiles = magasin(contexte, "base")

        fun territoire(contexte: Context): MagasinTuiles = magasin(contexte, "territoire")

        fun facultative(contexte: Context, couche: Couche): MagasinTuiles = magasin(contexte, "facultative-${couche.id}")
    }
}
