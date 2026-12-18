package com.nibble.app.core.data.db

import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.ConstructedBy
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.Transaction
import androidx.room.Upsert

/**
 * Room (KMP) persistence. Tables mirror the domains that change at different rates:
 * a position change touches ONE row; sessions only ever append; an imported book's
 * full text is written once at import, never again on the save path — the exact
 * weaknesses of the old whole-snapshot JSON file. Derived data (streaks, stats,
 * badges, nibble boundaries) is still never stored (§10).
 */

@Entity(tableName = "prefs")
data class PrefsEntity(
    @PrimaryKey val id: Int = 0,          // single row
    val onboarded: Boolean,
    val tier: String?,                    // enum names; mapping lives in RoomPersistence
    val theme: String,
    val voice: String,
    val textScale: Float,
    val nagEnabled: Boolean,
    val wpm: Int,
    val wittyRotationJson: String,        // tiny map, versioned by the Wit keys themselves
    val lastNudgeMillis: Long,
    val nudgesToday: Int,
    val nudgeDayEpoch: Int,
    val dailyGoalMinutes: Int,
    val audioRate: Float,
    val accountJson: String?,             // one small @Serializable object
    // v2: Google Drive sync
    val driveJson: String? = null,        // DriveTokens, same pattern as accountJson
    @ColumnInfo(defaultValue = "0") val lastSyncMillis: Long = 0,
    // v3: imported books currently backed up in Drive
    @ColumnInfo(defaultValue = "[]") val syncedBookIdsJson: String = "[]",
    // v4: bounded reading navigation history, local to this device
    @ColumnInfo(defaultValue = "'[]'") val readingHistoryJson: String = "[]",
    // v6: reader ink (reading-text colour) mode; backfills existing rows as CREAM
    @ColumnInfo(defaultValue = "CREAM") val readerInk: String = "CREAM",
)

@Entity(tableName = "positions")
data class PositionEntity(
    @PrimaryKey val bookId: String,
    val spineIndex: Int,
    val charOffset: Int,
    val updatedAt: Long,
    val source: String,
)

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey val id: Long,
    val bookId: String,
    val startedAt: Long,
    val activeSeconds: Int,
    val words: Int,
    val mode: String,
)

@Entity(tableName = "saved_lines")
data class SavedLineEntity(
    @PrimaryKey val id: Long,
    val bookId: String,
    val spineIndex: Int,
    val startChar: Int,
    val endChar: Int,
    val text: String,
    val savedAt: Long,
)

@Entity(tableName = "finished_books")
data class FinishedBookEntity(@PrimaryKey val bookId: String)

@Entity(tableName = "ai_cache")
data class AiCacheEntity(@PrimaryKey val key: String, val value: String)

@Entity(tableName = "imported_books")
data class ImportedBookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val shortTitle: String,
    val author: String,
    val coverGround: Long,
    val coverAccent: Long,
    val onCover: Long,
    val blurb: String,
    val coverPath: String?,
    /** BookFormat name; v5. SQL default backfills existing rows as TEXT on the 4→5 auto-migration. */
    @ColumnInfo(defaultValue = "TEXT") val format: String = "TEXT",
)

@Entity(tableName = "imported_chapters", primaryKeys = ["bookId", "idx"])
data class ImportedChapterEntity(
    val bookId: String,
    val idx: Int,
    val title: String,
    val plainText: String,
    val imagesJson: String,               // List<ImageAnchor>, usually "[]"
)

@Dao
interface NibbleDao {

    // ---- read everything once at bootstrap ----
    @Query("SELECT * FROM prefs WHERE id = 0") suspend fun prefs(): PrefsEntity?
    @Query("SELECT * FROM positions") suspend fun positions(): List<PositionEntity>
    @Query("SELECT * FROM sessions ORDER BY startedAt") suspend fun sessions(): List<SessionEntity>
    @Query("SELECT * FROM saved_lines") suspend fun savedLines(): List<SavedLineEntity>
    @Query("SELECT bookId FROM finished_books") suspend fun finishedBookIds(): List<String>
    @Query("SELECT * FROM ai_cache") suspend fun aiCache(): List<AiCacheEntity>
    @Query("SELECT * FROM imported_books") suspend fun importedBooks(): List<ImportedBookEntity>
    @Query("SELECT * FROM imported_chapters WHERE bookId = :bookId ORDER BY idx")
    suspend fun chaptersOf(bookId: String): List<ImportedChapterEntity>

    // ---- the hot save path (small rows only; book text is NOT here) ----
    @Upsert suspend fun upsertPrefs(prefs: PrefsEntity)
    @Upsert suspend fun upsertPositions(positions: List<PositionEntity>)
    /** Sessions are append-only; existing ids are already on disk. */
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertSessions(sessions: List<SessionEntity>)
    @Query("DELETE FROM saved_lines") suspend fun clearSavedLines()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertSavedLines(lines: List<SavedLineEntity>)
    @Query("DELETE FROM finished_books") suspend fun clearFinished()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertFinished(rows: List<FinishedBookEntity>)
    /** The cache is capped (~80 entries) upstream; replacing wholesale keeps the table capped too. */
    @Query("DELETE FROM ai_cache") suspend fun clearAiCache()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAiCache(rows: List<AiCacheEntity>)

    @Transaction
    suspend fun saveSnapshot(
        prefs: PrefsEntity,
        positions: List<PositionEntity>,
        sessions: List<SessionEntity>,
        savedLines: List<SavedLineEntity>,
        finished: List<FinishedBookEntity>,
        aiCache: List<AiCacheEntity>,
    ) {
        upsertPrefs(prefs)
        upsertPositions(positions)
        insertSessions(sessions)
        clearSavedLines()                 // dozens of rows at most — replace is simplest
        insertSavedLines(savedLines)
        clearFinished()
        insertFinished(finished)
        clearAiCache()
        insertAiCache(aiCache)
    }

    // ---- imported books: written once at import, deleted on removal ----
    @Upsert suspend fun upsertImportedBook(book: ImportedBookEntity)
    /** One-time mimetype backfill: promote a mis-labelled TEXT row to its real format. */
    @Query("UPDATE imported_books SET format = :format WHERE id = :id")
    suspend fun updateImportedBookFormat(id: String, format: String)
    @Upsert suspend fun upsertChapters(chapters: List<ImportedChapterEntity>)
    @Query("DELETE FROM imported_chapters WHERE bookId = :bookId") suspend fun deleteChapters(bookId: String)
    @Query("DELETE FROM imported_books WHERE id = :bookId") suspend fun deleteImportedBook(bookId: String)

    @Transaction
    suspend fun saveImportedBook(book: ImportedBookEntity, chapters: List<ImportedChapterEntity>) {
        upsertImportedBook(book)
        deleteChapters(book.id)           // re-import may have fewer chapters
        upsertChapters(chapters)
    }

    @Transaction
    suspend fun removeImportedBook(bookId: String) {
        deleteChapters(bookId)
        deleteImportedBook(bookId)
    }
}

@Database(
    entities = [
        PrefsEntity::class, PositionEntity::class, SessionEntity::class,
        SavedLineEntity::class, FinishedBookEntity::class, AiCacheEntity::class,
        ImportedBookEntity::class, ImportedChapterEntity::class,
    ],
    version = 6,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6),
    ],
)
@ConstructedBy(NibbleDbConstructor::class)
abstract class NibbleDb : RoomDatabase() {
    abstract fun dao(): NibbleDao
}

/** Room KMP: the KSP processor generates the per-platform actuals. */
@Suppress("KotlinNoActualForExpect", "EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")
expect object NibbleDbConstructor : RoomDatabaseConstructor<NibbleDb> {
    override fun initialize(): NibbleDb
}
