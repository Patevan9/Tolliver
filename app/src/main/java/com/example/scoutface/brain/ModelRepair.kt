package com.example.scoutface.brain

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Mends a downloaded brain file that has the right size but damaged contents, by finding the
 * bad pieces and fetching only those again. [pieceHashes] are the SHA-256 of each
 * [pieceBytes]-sized piece of the genuine file. The caller must still check the whole file.
 */
class ModelRepair(private val pieceHashes: List<String>, private val pieceBytes: Int = PIECE_BYTES) {
    enum class Result { MENDED, NEEDS_INTERNET, NOT_THIS_FILE }

    fun damagedPieces(file: File): List<Int> = RandomAccessFile(file, "r").use { f ->
        val buffer = ByteArray(pieceBytes)
        pieceHashes.indices.filter { sha256(buffer, readPiece(f, it, buffer)) != pieceHashes[it] }
    }

    /** [fetch] returns the bytes at (offset, length) of the genuine file, or throws. */
    fun mend(file: File, expectedBytes: Long, onProgress: (Int, Int) -> Unit = { _, _ -> },
             fetch: (Long, Int) -> ByteArray): Result {
        if (file.length() != expectedBytes) return Result.NOT_THIS_FILE
        val bad = damagedPieces(file)
        // Mostly wrong means a different file, not a damaged one.
        if (bad.size > pieceHashes.size / 2) return Result.NOT_THIS_FILE
        RandomAccessFile(file, "rw").use { f ->
            bad.forEachIndexed { n, piece ->
                onProgress(n + 1, bad.size)
                val from = piece.toLong() * pieceBytes
                val length = minOf(pieceBytes.toLong(), expectedBytes - from).toInt()
                val good = fetchChecked(piece, from, length, fetch) ?: return Result.NEEDS_INTERNET
                f.seek(from)
                f.write(good)
            }
            f.fd.sync()
        }
        return Result.MENDED
    }

    private fun fetchChecked(piece: Int, from: Long, length: Int, fetch: (Long, Int) -> ByteArray): ByteArray? {
        repeat(3) {
            val bytes = try { fetch(from, length) } catch (_: IOException) { null }
            if (bytes != null && bytes.size == length && sha256(bytes, length) == pieceHashes[piece]) return bytes
        }
        return null
    }

    private fun readPiece(f: RandomAccessFile, piece: Int, into: ByteArray): Int {
        f.seek(piece.toLong() * pieceBytes)
        var got = 0
        while (got < into.size) {
            val n = f.read(into, got, into.size - got)
            if (n < 0) break
            got += n
        }
        return got
    }

    private fun sha256(bytes: ByteArray, length: Int): String =
        MessageDigest.getInstance("SHA-256").apply { update(bytes, 0, length) }
            .digest().joinToString("") { "%02x".format(it) }

    companion object {
        const val PIECE_BYTES = 8 * 1024 * 1024

        /** Downloads just one stretch of the file at [url]. */
        fun fetchRange(url: String, from: Long, length: Int): ByteArray {
            val c = URL(url).openConnection() as HttpURLConnection
            try {
                c.connectTimeout = 20_000
                c.readTimeout = 30_000
                c.setRequestProperty("Range", "bytes=$from-${from + length - 1}")
                c.setRequestProperty("Accept-Encoding", "identity")
                if (c.responseCode != HttpURLConnection.HTTP_PARTIAL) throw IOException("HTTP ${c.responseCode}")
                val out = ByteArray(length)
                var got = 0
                c.inputStream.use { s ->
                    while (got < length) {
                        val n = s.read(out, got, length - got)
                        if (n < 0) throw IOException("connection ended early")
                        got += n
                    }
                }
                return out
            } finally {
                c.disconnect()
            }
        }
    }
}
