package com.example.scoutface.brain

import com.example.scoutface.brain.ScoutMemorySwap.Result
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ScoutMemorySwapTest {
    @get:Rule val tmp = TemporaryFolder()
    private val waiting get() = File(tmp.root, "waiting")
    private fun live(name: String) = File(tmp.root, "live/$name")
    private fun put(f: File, s: String) { f.parentFile!!.mkdirs(); f.writeText(s) }
    private fun swap() = ScoutMemorySwap(waiting, ::live).finish()

    @Test fun `new memories replace old ones and the rest stays`() {
        put(live("scout_truth.db"), "old"); put(live("scout_truth.db-wal"), "old changes"); put(live("scout_people.db"), "faces")
        put(File(waiting, "scout_truth.db"), "new"); put(File(waiting, "scout_habits.json"), "habits")
        assertEquals(Result.DONE, swap())
        assertEquals("new", live("scout_truth.db").readText())
        assertEquals("habits", live("scout_habits.json").readText())
        assertEquals("faces", live("scout_people.db").readText())
        assertFalse(live("scout_truth.db-wal").exists())
        assertFalse(waiting.exists())
        assertEquals(3, File(tmp.root, "live").list()!!.size)
    }

    @Test fun `if one cannot be copied none are changed`() {
        put(live("scout_truth.db"), "old"); put(live("scout_convo.db"), "old chats")
        put(File(waiting, "scout_truth.db"), "new"); put(File(waiting, "scout_convo.db"), "new chats")
        File(live("scout_convo.db").path + ".incoming").mkdirs() // blocks that copy
        assertEquals(Result.NOTHING_CHANGED, swap())
        assertEquals("old", live("scout_truth.db").readText())
        assertEquals("old chats", live("scout_convo.db").readText())
    }

    @Test fun `a swap cut short is finished, never abandoned half way`() {
        put(live("scout_truth.db"), "new"); put(live("scout_convo.db"), "old chats")
        put(File(waiting, "scout_truth.db"), "new"); put(File(waiting, "scout_convo.db"), "new chats"); put(File(waiting, "swap_started"), "")
        val block = File(live("scout_convo.db").path + ".incoming/x").apply { mkdirs() }
        assertEquals(Result.TRY_AGAIN, swap())
        assertTrue(File(waiting, "scout_convo.db").exists())
        block.parentFile!!.deleteRecursively()
        assertEquals(Result.DONE, swap())
        assertEquals("new chats", live("scout_convo.db").readText())
    }

    @Test fun `nothing waiting changes nothing`() {
        put(live("scout_truth.db"), "old")
        assertEquals(Result.NOTHING_CHANGED, swap())
        assertEquals("old", live("scout_truth.db").readText())
    }
}
