package com.example.scoutface

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.res.AssetManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import com.example.scoutface.brain.ScoutEars
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import kotlin.concurrent.thread
import kotlin.math.sqrt

/**
 * His own ears for his name, on the phone, while he waits to be called. The sound stays in memory
 * for a few seconds and is never saved or sent. Decisions: [ScoutEars].
 * Credits: assets/licenses/NameListener-LICENSES.txt.
 */
class ScoutNameListener(private val onLevel: (Float) -> Unit, private val onHeard: (ScoutEars.Heard, String, ShortArray) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var turn = 0
    private var record: AudioRecord? = null
    val isOn: Boolean get() = record != null

    /** Main thread. False when he has to listen the old way. */
    @SuppressLint("MissingPermission") // checked by maybeStartListening()
    fun start(): Boolean {
        val spotter = spotter ?: return false
        if (record != null) return true
        val rec = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, RATE * 2 * 4
            ).also { it.startRecording() }
        } catch (_: Exception) { return false }
        if (rec.recordingState != AudioRecord.RECORDSTATE_RECORDING) { rec.release(); return false }
        record = rec
        val mine = ++turn
        thread(name = "name-listener") { listen(spotter, rec, mine) }
        return true
    }

    /** Main thread. Lets go of the microphone at once. */
    fun stop() {
        turn++
        try { record?.stop() } catch (_: Exception) {}
        record = null
    }

    private fun listen(spotter: KeywordSpotter, rec: AudioRecord, mine: Int) {
        val ears = ScoutEars()
        val kept = ArrayDeque<ShortArray>()
        val hearing = Hearing(spotter, ears)
        var busyMs = 0L
        var chunks = 0
        try {
            while (turn == mine) {
                val pcm = ShortArray(CHUNK)
                var n = 0
                while (n < CHUNK && turn == mine) {
                    val got = rec.read(pcm, n, CHUNK - n)
                    if (got <= 0) { post(mine) { stop(); onHeard(ScoutEars.Heard.NOTHING, "", ShortArray(0)) }; return }
                    n += got
                }
                if (turn != mine) return
                kept.addLast(pcm)
                if (kept.size > KEEP_CHUNKS) kept.removeFirst()

                val began = System.nanoTime()
                val keep = (ears.soundToKeepMs() / ScoutEars.CHUNK_MS).toInt() + 1
                val heard = hearing.onChunk(pcm)
                busyMs += (System.nanoTime() - began) / 1_000_000L
                if (++chunks == SPEED_CHUNKS) {
                    if (busyMs > SPEED_CHUNKS * ScoutEars.CHUNK_MS * 7 / 10) {
                        Companion.spotter = null
                        tooSlow = true
                        post(mine) { stop(); onHeard(ScoutEars.Heard.NOTHING, "", ShortArray(0)) }
                        return
                    }
                    chunks = 0; busyMs = 0L
                }

                val level = if (ears.isVoice) hearing.loudness else 0f
                post(mine) { onLevel(level) }
                if (heard != ScoutEars.Heard.NOTHING) {
                    val sound = if (heard == ScoutEars.Heard.QUESTION || heard == ScoutEars.Heard.TALK)
                        join(kept.toList().takeLast(keep)) else ShortArray(0)
                    val words = ears.greeting
                    post(mine) { onHeard(heard, words, sound) }
                }
            }
        } catch (_: Exception) {
            post(mine) { stop(); onHeard(ScoutEars.Heard.NOTHING, "", ShortArray(0)) }
        } finally {
            try { hearing.release() } catch (_: Exception) {}
            try { rec.release() } catch (_: Exception) {}
        }
    }

    private fun post(mine: Int, action: () -> Unit) { main.post { if (turn == mine) action() } }

    private fun join(parts: List<ShortArray>): ShortArray {
        val out = ShortArray(parts.size * CHUNK)
        parts.forEachIndexed { i, p -> p.copyInto(out, i * CHUNK) }
        return out
    }

    companion object {
        const val RATE = 16_000
        internal const val CHUNK = 1_600
        private const val KEEP_CHUNKS = 100
        private const val SPEED_CHUNKS = 50
        private const val MIN_RAM_BYTES = 5_000_000_000L

        @Volatile private var spotter: KeywordSpotter? = null
        @Volatile var tooSlow = false
            private set
        private var asked = false

        val isReady: Boolean get() = spotter != null

        /** Main thread, once per run. Smaller phones keep the memory for his brain. */
        fun prepare(context: Context, onDone: (Boolean) -> Unit) {
            if (asked) return
            asked = true
            val app = context.applicationContext
            val ram = ActivityManager.MemoryInfo().also {
                (app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it)
            }.totalMem
            if (ram < MIN_RAM_BYTES) { onDone(false); return }
            thread(name = "name-listener-load") {
                try {
                    spotter = load(app.assets)
                } catch (_: Throwable) { // also a missing native library
                    spotter = null
                }
                Handler(Looper.getMainLooper()).post { onDone(spotter != null) }
            }
        }

        internal fun load(assets: AssetManager): KeywordSpotter = KeywordSpotter(
            assets,
            KeywordSpotterConfig(
                featConfig = FeatureConfig(RATE, 80, 0f),
                modelConfig = OnlineModelConfig(
                    transducer = OnlineTransducerModelConfig(
                        encoder = "ears/encoder.int8.onnx",
                        decoder = "ears/decoder.onnx",
                        joiner = "ears/joiner.int8.onnx"
                    ),
                    tokens = "ears/tokens.txt",
                    numThreads = 1
                ),
                keywordsFile = "ears/words.txt",
                keywordsScore = 1.0f,
                keywordsThreshold = 0.25f
            )
        )
    }

    /** One stretch of listening: sound in, what [ScoutEars] makes of it out. */
    internal class Hearing(private val spotter: KeywordSpotter, private val ears: ScoutEars) {
        private val stream = spotter.createStream("")
        var loudness = 0f
            private set

        fun onChunk(pcm: ShortArray): ScoutEars.Heard {
            stream.acceptWaveform(FloatArray(pcm.size) { pcm[it] / 32768f }, RATE)
            var word: String? = null
            while (spotter.isReady(stream)) {
                spotter.decode(stream)
                val found = spotter.getResult(stream).keyword
                if (found.isNotBlank()) { word = ScoutEars.plain(found); spotter.reset(stream) }
                else if (ears.isResting) spotter.reset(stream)
            }
            var sum = 0.0
            for (s in pcm) sum += s.toDouble() * s
            loudness = sqrt(sum / pcm.size).toFloat()
            return ears.onChunk(loudness, word)
        }

        fun release() = stream.release()
    }
}
