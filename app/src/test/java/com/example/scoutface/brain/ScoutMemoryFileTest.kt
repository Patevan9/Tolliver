package com.example.scoutface.brain

import com.example.scoutface.brain.ScoutMemoryFile.Opened
import org.junit.Assert.*
import org.junit.Test

class ScoutMemoryFileTest {
    private val files = mapOf("scout_truth.db" to ByteArray(5000) { it.toByte() }, "scout_habits.json" to "{}".toByteArray())
    private fun seal(f: Map<String, ByteArray> = files) = ScoutMemoryFile.seal(1234L, f, "blue river 7", rounds = 50)

    @Test fun `comes back exactly as it was saved`() {
        val opened = ScoutMemoryFile.open(seal(), " blue river 7 ") as Opened.Memories
        assertEquals(1234L, opened.savedAtMs)
        assertEquals(files.keys, opened.files.keys)
        files.forEach { (name, bytes) -> assertArrayEquals(bytes, opened.files[name]) }
    }

    @Test fun `a wrong password opens nothing`() =
        assertSame(Opened.WrongPasswordOrDamaged, ScoutMemoryFile.open(seal(), "blue river 8"))

    @Test fun `any damage is noticed`() {
        val good = seal()
        for (at in good.indices step 37) {
            val bad = good.copyOf().also { it[at] = (it[at].toInt() xor 1).toByte() }
            assertFalse("byte $at", ScoutMemoryFile.open(bad, "blue river 7") is Opened.Memories)
        }
        for (cut in listOf(0, 10, 48, good.size - 1)) assertFalse(ScoutMemoryFile.open(good.copyOf(cut), "blue river 7") is Opened.Memories)
    }

    @Test fun `other files and newer files are told apart`() {
        assertSame(Opened.NotOurs, ScoutMemoryFile.open(ByteArray(9000), "blue river 7"))
        val newer = seal().also { it["TOLLIVER-MEMORY".length] = 2 }
        assertSame(Opened.TooNew, ScoutMemoryFile.open(newer, "blue river 7"))
    }

    @Test fun `nothing can be read without the password`() {
        val text = String(seal(mapOf("scout_habits.json" to "favorite color teal".repeat(50).toByteArray())), Charsets.ISO_8859_1)
        assertFalse(text.contains("teal") || text.contains("scout_habits"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `only memories can be put in`() { seal(mapOf("scout_prefs.xml" to ByteArray(1))) }

    @Test fun `every learned database is saved or knowingly left out`() {
        val saved = (ScoutMemoryFile.ALWAYS + ScoutMemoryFile.FACES).filter { it.endsWith(".db") }
        assertEquals(ScoutMemoryErase.LEARNED_DATABASES, saved.toSet() + ScoutMemoryFile.LEFT_OUT)
    }
}
