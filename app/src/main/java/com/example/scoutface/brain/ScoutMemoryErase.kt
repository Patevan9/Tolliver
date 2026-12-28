package com.example.scoutface.brain

import java.io.File

/**
 * Everything the companion has learned, as files, for "Reset Memory". Any new store that
 * holds something learned must be added here; ScoutMemoryEraseTest fails if a database is
 * created without being listed in one of these two sets.
 */
object ScoutMemoryErase {

    val LEARNED_DATABASES = setOf(
        "scout_truth.db",      // facts about people, pets and favourites
        "scout_people.db",     // faces and names
        "scout_convo.db",      // past chats
        "scout_journal.db",    // his journal
        "scout_awareness.db",  // what he noticed
        "scout_brain.db"       // earlier people store
    )

    /** Not memories: technical events with their own button in Settings. */
    val KEPT_DATABASES = setOf("scout_diagnostic.db")

    /**
     * Deletes every learned file. Must run before any of them is opened. Safe to repeat,
     * so a reset cut short by a dead battery is simply finished next time.
     * @return true only if nothing learned is left.
     */
    fun erase(databaseDir: File, filesDir: File, copyDir: File): Boolean {
        targets(databaseDir, filesDir, copyDir).forEach { it.deleteRecursively() }
        return targets(databaseDir, filesDir, copyDir).none { it.exists() }
    }

    private fun targets(databaseDir: File, filesDir: File, copyDir: File): List<File> {
        // Also the -journal, -wal, -shm and .restore files beside each database.
        val databases = databaseDir.listFiles().orEmpty().filter { f ->
            LEARNED_DATABASES.any { f.name.startsWith(it) }
        }
        val files = filesDir.listFiles().orEmpty().filter { f ->
            f.name.startsWith("scout_habits.json") ||
                (f.name.startsWith("scout_export_") && f.name.endsWith(".json"))
        }
        return databases + files + listOf(copyDir).filter { it.exists() }
    }
}
