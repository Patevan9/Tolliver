package com.example.scoutface.brain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.io.IOException
import java.security.MessageDigest

class ModelRepairTest {
    private val piece = 100
    private val genuine = ByteArray(1050) { (it * 31 + it / 7).toByte() }
    private val hashes = genuine.toList().chunked(piece).map { p ->
        MessageDigest.getInstance("SHA-256").digest(p.toByteArray()).joinToString("") { "%02x".format(it) }
    }
    private val repair = ModelRepair(hashes, piece)
    private val asked = mutableListOf<Long>()
    private val fetch = { from: Long, n: Int ->
        asked += from
        genuine.copyOfRange(from.toInt(), from.toInt() + n)
    }

    private fun fileWith(change: (ByteArray) -> Unit): File =
        File.createTempFile("brain", ".bin").apply {
            deleteOnExit()
            writeBytes(genuine.copyOf().also(change))
        }

    @Test fun `only damaged pieces are fetched and the file comes out genuine`() {
        val f = fileWith { it.fill(0, 250, 420); it[1049] = 9 }
        assertEquals(listOf(2, 3, 4, 10), repair.damagedPieces(f))
        assertEquals(ModelRepair.Result.MENDED, repair.mend(f, 1050, fetch = fetch))
        assertArrayEquals(genuine, f.readBytes())
        assertEquals(listOf(200L, 300L, 400L, 1000L), asked)
    }

    @Test fun `no internet keeps the file so mending can carry on later`() {
        val f = fileWith { it.fill(0, 0, 50) }
        assertEquals(ModelRepair.Result.NEEDS_INTERNET, repair.mend(f, 1050) { _, _ -> throw IOException("offline") })
        assertEquals(1050L, f.length())
        assertEquals(ModelRepair.Result.MENDED, repair.mend(f, 1050, fetch = fetch))
    }

    @Test fun `wrong bytes from the internet are never written`() {
        val f = fileWith { it.fill(0, 0, 50) }
        val before = f.readBytes()
        assertEquals(ModelRepair.Result.NEEDS_INTERNET, repair.mend(f, 1050) { _, n -> ByteArray(n) })
        assertArrayEquals(before, f.readBytes())
    }

    @Test fun `a different file is not mended`() {
        assertEquals(ModelRepair.Result.NOT_THIS_FILE, repair.mend(fileWith { it.fill(1) }, 1050, fetch = fetch))
        assertEquals(ModelRepair.Result.NOT_THIS_FILE, repair.mend(fileWith { }, 999, fetch = fetch))
    }

    @Test fun `the bundled piece list covers the whole brain file`() {
        val lines = File("src/main/assets/brain_pieces.txt").readLines().filter { it.isNotBlank() }
        assertEquals(((1_117_320_736L + ModelRepair.PIECE_BYTES - 1) / ModelRepair.PIECE_BYTES).toInt(), lines.size)
        assertEquals(emptyList<String>(), lines.filterNot { it.matches(Regex("[0-9a-f]{64}")) })
    }
}
