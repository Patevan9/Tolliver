package com.example.scoutface

import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.DefaultDatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import com.example.scoutface.brain.ScoutMemoryCopy
import java.io.File

/**
 * Protects one memory database: keeps a checked copy, and brings it back if the
 * database is damaged or lost. The copy lives in noBackupFilesDir, which Android never
 * includes in cloud backup or in a transfer to another phone.
 */
class MemoryGuard(context: Context, private val dbName: String) : DatabaseErrorHandler {

    private val dbFile: File = context.getDatabasePath(dbName)
    private val copy = ScoutMemoryCopy(File(context.noBackupFilesDir, "$COPY_DIR/$dbName"), ::isSound)

    init {
        if (copy.restoreIfLost(dbFile)) Log.w(TAG, "$dbName was missing; restored the saved copy")
    }

    // Must never take [lock]: this runs while SQLiteOpenHelper is held, and refresh()
    // waits for that helper while holding the lock.
    override fun onCorruption(db: SQLiteDatabase) {
        DefaultDatabaseErrorHandler().onCorruption(db) // closes it and deletes the damaged file
        Log.e(TAG, "$dbName was damaged; copy restored=${copy.restoreTo(dbFile)}")
    }

    /** Background thread only. */
    fun refreshIfDue(open: () -> SQLiteDatabase) = synchronized(lock) {
        val changedMs = maxOf(dbFile.lastModified(), File(dbFile.path + "-wal").lastModified())
        if (!copy.isDue(changedMs, System.currentTimeMillis(), MIN_AGE_MS)) return@synchronized
        val ok = copy.refresh { fresh ->
            val db = open()
            db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE);", null).use { it.moveToFirst() }
            db.beginTransaction() // nothing can write half-way through the copy
            try {
                ScoutMemoryCopy.copyFile(dbFile, fresh)
            } finally {
                db.endTransaction()
            }
        }
        Log.i(TAG, "$dbName copy refreshed=$ok")
    }

    /** Call after anything is deliberately forgotten. */
    fun discardCopy() = synchronized(lock) { copy.discard() }

    private fun isSound(file: File): Boolean = try {
        SQLiteDatabase.openDatabase(
            file.path, null, SQLiteDatabase.OPEN_READWRITE, DatabaseErrorHandler { }
        ).use { db ->
            db.rawQuery("PRAGMA quick_check(1);", null).use { it.moveToFirst() && it.getString(0) == "ok" }
        }
    } catch (_: Exception) {
        false
    }

    companion object {
        const val COPY_DIR = "memory_copy"
        private const val TAG = "MemoryGuard"
        private const val MIN_AGE_MS = 60L * 60L * 1000L
        // Shared, because Settings opens its own instances of the same databases.
        private val lock = Any()
    }
}
