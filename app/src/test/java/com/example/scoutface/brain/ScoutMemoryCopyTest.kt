package com.example.scoutface.brain

import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ScoutMemoryCopyTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var memory: File
    private lateinit var copyFile: File
    private lateinit var copy: ScoutMemoryCopy

    @Before fun setUp() {
        memory = File(tmp.root, "truth.db").apply { writeText("ok teal") }
        copyFile = File(tmp.root, "copies/truth.db")
        copy = ScoutMemoryCopy(copyFile) { it.readText().startsWith("ok") }
    }

    private fun refresh() = copy.refresh { ScoutMemoryCopy.copyFile(memory, it) }

    @Test fun `damaged memories come back`() {
        assertTrue(refresh())
        memory.writeText("garbage")
        File(memory.path + "-wal").writeText("stale")
        assertTrue(copy.restoreTo(memory))
        assertEquals("ok teal", memory.readText())
        assertFalse("old side file must not be replayed onto the copy", File(memory.path + "-wal").exists())
        assertTrue("copy is kept for next time", copyFile.exists())
    }

    @Test fun `a damaged file never replaces a good copy`() {
        refresh()
        memory.writeText("garbage")
        assertFalse(refresh())
        assertEquals("ok teal", copyFile.readText())
    }

    @Test fun `an empty file never replaces a good copy`() {
        refresh()
        memory.writeText("")
        assertFalse(refresh())
        assertEquals("ok teal", copyFile.readText())
    }

    @Test fun `an interrupted copy leaves the good one alone`() {
        refresh()
        assertFalse(copy.refresh { it.writeText("ok ha"); throw java.io.IOException("full") })
        assertEquals("ok teal", copyFile.readText())
        assertEquals(1, copyFile.parentFile!!.list()!!.size)
    }

    @Test fun `a damaged copy is thrown away and never put in place`() {
        refresh()
        copyFile.writeText("garbage")
        memory.writeText("ok newer")
        assertFalse(copy.restoreTo(memory))
        assertEquals("ok newer", memory.readText())
        assertFalse(copyFile.exists())
    }

    @Test fun `lost or emptied memories come back but healthy ones are untouched`() {
        refresh()
        memory.writeText("ok newer")
        assertFalse(copy.restoreIfLost(memory))
        assertEquals("ok newer", memory.readText())
        memory.writeText("")
        assertTrue(copy.restoreIfLost(memory))
        assertEquals("ok teal", memory.readText())
        memory.delete()
        assertTrue(copy.restoreIfLost(memory))
        assertEquals("ok teal", memory.readText())
    }

    @Test fun `first run has nothing to restore`() {
        memory.delete()
        assertFalse(copy.restoreIfLost(memory))
        assertFalse(memory.exists())
    }

    @Test fun `forgotten things do not come back`() {
        refresh()
        copy.discard()
        memory.delete()
        assertFalse(copy.restoreIfLost(memory))
        assertFalse(copyFile.exists())
    }

    @Test fun `copy is due when missing or when memories changed long enough ago`() {
        assertTrue(copy.isDue(0L, 1_000_000L, 3_600L))
        refresh()
        copyFile.setLastModified(1_000_000L)
        assertFalse("nothing changed", copy.isDue(900_000L, 9_000_000L, 3_600_000L))
        assertFalse("too soon", copy.isDue(1_500_000L, 2_000_000L, 3_600_000L))
        assertTrue(copy.isDue(1_500_000L, 9_000_000L, 3_600_000L))
        copyFile.setLastModified(8_000_000L)
        assertTrue("clock moved back", copy.isDue(8_500_000L, 2_000_000L, 3_600_000L))
    }
}
