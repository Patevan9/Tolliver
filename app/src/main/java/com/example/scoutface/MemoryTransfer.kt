package com.example.scoutface

import android.app.Activity
import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import com.example.scoutface.brain.ScoutMemoryCopy
import com.example.scoutface.brain.ScoutMemoryFile
import com.example.scoutface.brain.ScoutMemorySwap
import java.io.File

/**
 * Saving memories to a file and bringing them back. Nothing present is touched until the file
 * has been opened, checked and agreed to; the exchange itself happens while the app restarts,
 * like Reset Memory, because a running companion would write old memories over the new ones.
 */
object MemoryTransfer {

    private const val TAG = "MemoryTransfer"
    private const val PREF_PENDING = "memory_restore_pending"

    /** The newest version of each database this app understands, and a table it must have. */
    private val KNOWN = mapOf(
        "scout_truth.db" to (1 to "entity_memory"),
        "scout_people.db" to (5 to "people"),
        "scout_convo.db" to (2 to "conversation_log"),
        "scout_journal.db" to (2 to "journal"),
        "scout_awareness.db" to (1 to "awareness_events")
    )

    class Summary(val facts: Int, val chats: Int, val faces: Int)

    enum class Check { GOOD, TOO_NEW, DAMAGED }

    private fun waiting(context: Context) = File(context.noBackupFilesDir, "memory_restore")
    private fun prefs(context: Context) = context.getSharedPreferences("scout_prefs", Context.MODE_PRIVATE)
    private fun place(context: Context, name: String) =
        if (name.endsWith(".db")) context.getDatabasePath(name) else File(context.filesDir, name)

    /** Background thread only. A locked file holding everything, or an exception. */
    fun pack(context: Context, withFaces: Boolean, password: String, nowMs: Long): ByteArray {
        val names = ScoutMemoryFile.ALWAYS + if (withFaces) ScoutMemoryFile.FACES else emptySet()
        val files = linkedMapOf<String, ByteArray>()
        val copy = File(context.noBackupFilesDir, "memory_saving")
        try {
            for (name in names) {
                val source = place(context, name)
                if (!source.exists()) continue
                if (!name.endsWith(".db")) {
                    files[name] = source.readBytes()
                    continue
                }
                SQLiteDatabase.openDatabase(source.path, null, SQLiteDatabase.OPEN_READWRITE, KEEP_DAMAGED).use { db ->
                    db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE);", null).use { it.moveToFirst() }
                    db.beginTransaction() // nothing can write half-way through the copy
                    try {
                        ScoutMemoryCopy.copyFile(source, copy)
                    } finally {
                        db.endTransaction()
                    }
                }
                if (check(name, copy) != Check.GOOD) throw java.io.IOException("$name did not copy cleanly")
                files[name] = copy.readBytes()
            }
        } finally {
            removeDatabase(copy)
        }
        if ("scout_truth.db" !in files) throw java.io.IOException("nothing to save")
        return ScoutMemoryFile.seal(nowMs, files, password)
    }

    /** Background thread only. Sets the opened memories aside, without using them yet. */
    fun setAside(context: Context, opened: ScoutMemoryFile.Opened.Memories): Pair<Check, Summary?> {
        forgetSetAside(context)
        val dir = waiting(context).apply { mkdirs() }
        var result = Check.GOOD
        for ((name, bytes) in opened.files) {
            val file = File(dir, name)
            file.outputStream().use { it.write(bytes); it.fd.sync() }
            if (name.endsWith(".db")) result = check(name, file)
            if (result != Check.GOOD) break
        }
        if (result == Check.GOOD && "scout_truth.db" !in opened.files) result = Check.DAMAGED
        if (result != Check.GOOD) {
            forgetSetAside(context)
            return result to null
        }
        return Check.GOOD to Summary(
            facts = count(File(dir, "scout_truth.db"), "SELECT COUNT(*) FROM entity_memory;"),
            chats = count(File(dir, "scout_convo.db"), "SELECT COUNT(*) FROM conversation_log;"),
            faces = count(File(dir, "scout_people.db"), "SELECT COUNT(DISTINCT name) FROM person_embeddings;")
        )
    }

    fun forgetSetAside(context: Context) {
        waiting(context).deleteRecursively()
    }

    /** Does not return if the request was saved: the app restarts and [finishIfPending] runs. */
    fun restoreAndRestart(activity: Activity): Boolean {
        if (!prefs(activity).edit().putBoolean(PREF_PENDING, true).commit()) return false
        MemoryReset.restart(activity)
    }

    /** Call before any memory is opened. Null if nothing was asked for. */
    fun finishIfPending(context: Context): ScoutMemorySwap.Result? {
        val prefs = prefs(context)
        if (!prefs.getBoolean(PREF_PENDING, false)) {
            forgetSetAside(context) // chosen once, never agreed to
            return null
        }
        val result = ScoutMemorySwap(waiting(context)) { place(context, it) }.finish()
        if (result == ScoutMemorySwap.Result.DONE) {
            // The safety copies hold the old memories.
            File(context.noBackupFilesDir, MemoryGuard.COPY_DIR).deleteRecursively()
        }
        if (result != ScoutMemorySwap.Result.TRY_AGAIN) prefs.edit().remove(PREF_PENDING).commit()
        Log.i(TAG, "restore result=$result")
        return result
    }

    /** Reset Memory must also win over a restore that never finished. */
    fun cancel(context: Context) {
        prefs(context).edit().remove(PREF_PENDING).commit()
        forgetSetAside(context)
    }

    private fun check(name: String, file: File): Check {
        val (newest, table) = KNOWN[name] ?: return Check.DAMAGED
        return try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE, KEEP_DAMAGED).use { db ->
                // So the one file holds everything, with nothing beside it.
                db.rawQuery("PRAGMA journal_mode=DELETE;", null).use { it.moveToFirst() }
                val sound = db.rawQuery("PRAGMA quick_check(1);", null).use { it.moveToFirst() && it.getString(0) == "ok" }
                val known = db.rawQuery(
                    "SELECT 1 FROM sqlite_master WHERE type='table' AND name=?;", arrayOf(table)
                ).use { it.moveToFirst() }
                when {
                    !sound || !known || db.version < 1 -> Check.DAMAGED
                    db.version > newest -> Check.TOO_NEW
                    else -> Check.GOOD
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "$name could not be checked: ${e.javaClass.simpleName}")
            Check.DAMAGED
        }
    }

    private fun count(file: File, sql: String): Int = try {
        if (!file.exists()) 0
        else SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE, KEEP_DAMAGED).use { db ->
            db.rawQuery(sql, null).use { if (it.moveToFirst()) it.getInt(0) else 0 }
        }
    } catch (_: Exception) {
        0
    }

    private fun removeDatabase(f: File) {
        for (side in listOf("", "-journal", "-wal", "-shm")) File(f.path + side).delete()
    }

    // Android's own handler deletes a damaged database.
    private val KEEP_DAMAGED = DatabaseErrorHandler { }
}
