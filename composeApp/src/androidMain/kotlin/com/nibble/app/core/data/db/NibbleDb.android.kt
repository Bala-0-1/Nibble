package com.nibble.app.core.data.db

import android.content.Context
import androidx.room.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

private val lock = Any()
private var instance: NibbleDb? = null

/**
 * Framework SQLite (no bundled native libs — the APK stays small). One instance per
 * process: the activity and the WorkManager worker must share a connection pool.
 */
fun nibbleDb(context: Context): NibbleDb =
    instance ?: synchronized(lock) {
        instance ?: Room.databaseBuilder<NibbleDb>(
            context.applicationContext,
            context.getDatabasePath("nibble.db").absolutePath,
        )
            .setDriver(AndroidSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
            .also { instance = it }
    }
