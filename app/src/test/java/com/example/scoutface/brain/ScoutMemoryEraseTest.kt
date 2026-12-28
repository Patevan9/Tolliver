package com.example.scoutface.brain

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ScoutMemoryEraseTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun file(path: String) = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText("x") }
    private fun erase() = ScoutMemoryErase.erase(
        File(tmp.root, "databases"), File(tmp.root, "files"), File(tmp.root, "no_backup/memory_copy")
    )

    @Test fun `erases everything learned and nothing else`() {
        val learned = ScoutMemoryErase.LEARNED_DATABASES.flatMap {
            listOf("databases/$it", "databases/$it-wal", "databases/$it-shm", "databases/$it-journal")
        } + listOf(
            "files/scout_habits.json", "files/scout_habits.json.bak", "files/scout_export_17.json",
            "no_backup/memory_copy/scout_truth.db", "no_backup/memory_copy/scout_people.db"
        )
        val kept = listOf(
            "databases/scout_diagnostic.db", "files/qwen2.5-1.5b-instruct-q4_k_m.gguf",
            "files/diag/diag_report.txt", "shared_prefs/scout_prefs.xml"
        )
        val gone = learned.map(::file)
        val stay = kept.map(::file)
        assertTrue(erase())
        gone.forEach { assertFalse(it.path, it.exists()) }
        stay.forEach { assertTrue(it.path, it.exists()) }
    }

    @Test fun `is safe to repeat and on a phone with no memories`() {
        assertTrue(erase())
        file("databases/scout_truth.db")
        assertTrue(erase())
        assertTrue(erase())
    }

    @Test fun `every database in the app is either erased or knowingly kept`() {
        val named = File("src/main/java").walkTopDown().filter { it.extension == "kt" }
            .flatMap { f -> Regex("\"(scout_\\w+\\.db)\"").findAll(f.readText()).map { it.groupValues[1] } }
            .toSet()
        assertTrue("source files were not found", named.size >= 6)
        assertEquals(ScoutMemoryErase.LEARNED_DATABASES + ScoutMemoryErase.KEPT_DATABASES, named)
    }
}
