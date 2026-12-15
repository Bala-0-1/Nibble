package com.nibble.app.core.dict

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import com.nibble.app.resources.Res
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.zip.GZIPInputStream

/**
 * Offline dictionary over a bundled SQLite DB (wordset-dictionary, MIT). The DB ships
 * GZIPped (~7 MB) in composeResources and is inflated to filesDir once on first use,
 * then opened read-only. ~108k words / 163k senses.
 */
class AndroidDictionary(private val context: Context) : Dictionary {

    private val mutex = Mutex()
    @Volatile private var db: SQLiteDatabase? = null

    private suspend fun open(): SQLiteDatabase = db ?: mutex.withLock {
        db ?: run {
            val file = File(context.filesDir, "dictionary.db")
            if (!file.exists() || file.length() == 0L) {
                val temporary = File.createTempFile("dictionary-", ".tmp", context.filesDir)
                try {
                    // The non-".gz" extension prevents AGP from automatically inflating the asset.
                    val gz = Res.readBytes("files/dictionary.db.bin")
                    GZIPInputStream(gz.inputStream()).use { input ->
                        temporary.outputStream().use { input.copyTo(it) }
                    }
                    // Publish only a complete extraction; failed/cancelled attempts leave no partial DB.
                    if (!temporary.renameTo(file)) throw IOException()
                } finally {
                    temporary.delete()
                }
            }
            try {
                SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).also { opened ->
                    try {
                        // Validate the expected schema before caching an existing installation.
                        opened.rawQuery("SELECT word, pos, def, example FROM entries LIMIT 1", null)
                            .use { it.moveToFirst() }
                    } catch (failure: Exception) {
                        opened.close()
                        throw failure
                    }
                }
            } catch (failure: SQLiteException) {
                // Older builds could leave a partial file. Let an explicit retry inflate it afresh.
                file.delete()
                throw failure
            }
        }.also { db = it }
    }

    override suspend fun define(word: String): WordEntry? = withContext(Dispatchers.IO) {
        val base = normalizeWord(word)
        if (base.isBlank()) return@withContext null
        val d = open()

        fun query(w: String): List<WordSense> =
            d.rawQuery("SELECT pos, def, example FROM entries WHERE word = ? LIMIT 12", arrayOf(w)).use { cur ->
                buildList {
                    while (cur.moveToNext()) {
                        add(WordSense(cur.getString(0) ?: "", cur.getString(1) ?: "", cur.getString(2)))
                    }
                }
            }

        // Exact, then a couple of cheap lemma fallbacks for plurals / -ed / -ing.
        val senses = query(base).ifEmpty {
            when {
                base.endsWith("ies") && base.length > 4 -> query(base.dropLast(3) + "y")
                base.endsWith("es") && base.length > 3 -> query(base.dropLast(2))
                base.endsWith("s") && base.length > 2 -> query(base.dropLast(1))
                base.endsWith("ing") && base.length > 5 -> query(base.dropLast(3)).ifEmpty { query(base.dropLast(3) + "e") }
                base.endsWith("ed") && base.length > 4 -> query(base.dropLast(2)).ifEmpty { query(base.dropLast(1)) }
                else -> emptyList()
            }
        }
        if (senses.isEmpty()) null else WordEntry(base, senses)
    }
}
