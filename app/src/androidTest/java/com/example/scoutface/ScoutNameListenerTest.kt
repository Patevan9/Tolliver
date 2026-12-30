package com.example.scoutface

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.scoutface.brain.ScoutEars
import com.example.scoutface.brain.ScoutEars.Heard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The name listener on a real Android system. Sounds: computer voices, see ears/CREDITS.txt. */
@RunWith(AndroidJUnit4::class)
class ScoutNameListenerTest {
    private val tools = InstrumentationRegistry.getInstrumentation()

    @Test fun hearsHisNameAndNotOtherWords() {
        val spotter = ScoutNameListener.load(tools.targetContext.assets)
        val files = tools.context.assets.list("ears")!!.filter { it.endsWith(".raw") }.sorted()
        val wrong = mutableListOf<String>()
        for (file in files) {
            val bytes = tools.context.assets.open("ears/$file").readBytes()
            val sound = ShortArray(bytes.size / 2)
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(sound)
            val hearing = ScoutNameListener.Hearing(spotter, ScoutEars())
            val began = System.nanoTime()
            val heard = (0 until sound.size / ScoutNameListener.CHUNK)
                .map { hearing.onChunk(sound.copyOfRange(it * ScoutNameListener.CHUNK, (it + 1) * ScoutNameListener.CHUNK)) }
                .filter { it != Heard.NOTHING && it != Heard.NAME }
            hearing.release()
            Log.i("EarsTest", "$file -> $heard, ${(System.nanoTime() - began) / 1_000_000} ms for ${sound.size / 16} ms of sound")
            if (heard.map { it.name.lowercase() } != listOf(file.substringBefore('-'))) wrong += "$file: $heard"
        }
        assertEquals(9, files.size)
        assertTrue(wrong.toString(), wrong.isEmpty())
    }

    @Test fun startsAndStopsWithTheMicrophone() {
        var ready: Boolean? = null
        tools.runOnMainSync { ScoutNameListener.prepare(tools.targetContext) { ready = it } }
        var waited = 0
        while (ready == null && waited++ < 300) Thread.sleep(100)
        Log.i("EarsTest", "ready=$ready")
        if (ready != true) return // a small emulator: he listens the old way
        var pieces = 0
        lateinit var ears: ScoutNameListener
        tools.runOnMainSync {
            ears = ScoutNameListener(onLevel = { pieces++ }, onHeard = { _, _, _ -> })
        }
        repeat(5) {
            val before = pieces
            tools.runOnMainSync { assertTrue(ears.start()); assertTrue(ears.isOn) }
            Thread.sleep(2_000)
            tools.runOnMainSync { ears.stop() }
            assertTrue("round $it: ${pieces - before} pieces", pieces - before in 5..30)
            val stopped = pieces
            Thread.sleep(300)
            assertEquals("nothing after stop", stopped, pieces)
        }
    }

    @Test fun startsAgainStraightAfterStopping() {
        if (!ScoutNameListener.isReady) return
        lateinit var ears: ScoutNameListener
        tools.runOnMainSync { ears = ScoutNameListener(onLevel = {}, onHeard = { _, _, _ -> }) }
        repeat(20) {
            tools.runOnMainSync { ears.start(); ears.stop(); ears.start() }
            Thread.sleep(50)
            tools.runOnMainSync { ears.stop() }
        }
    }
}
