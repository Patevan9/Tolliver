package com.example.scoutface.brain

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.text.Normalizer
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * The file a person saves their companion's memories in. Always locked with their password
 * (AES-256-GCM), because it holds names, chats and, if they choose, faces. Any change to the
 * file, or a wrong password, is noticed before anything is read from it.
 */
object ScoutMemoryFile {

    /** Saved every time. */
    val ALWAYS = setOf("scout_truth.db", "scout_convo.db", "scout_journal.db", "scout_awareness.db", "scout_habits.json")

    /** Face recognition data: only when the person asks for it. */
    val FACES = setOf("scout_people.db")

    /** Learned, but no longer written by the app, so there is nothing to save. */
    val LEFT_OUT = setOf("scout_brain.db")

    const val MIN_PASSWORD = 8
    const val MAX_BYTES = 64 * 1024 * 1024

    sealed class Opened {
        class Memories(val savedAtMs: Long, val files: Map<String, ByteArray>) : Opened()
        /** Some other file. */
        object NotOurs : Opened()
        /** Made by a later version of the app. */
        object TooNew : Opened()
        /** The two cannot be told apart. */
        object WrongPasswordOrDamaged : Opened()
    }

    private val MAGIC = "TOLLIVER-MEMORY".toByteArray(Charsets.US_ASCII)
    private const val VERSION: Byte = 1
    private const val ROUNDS = 210_000
    private const val MAX_ROUNDS = 2_000_000
    private const val SALT = 16
    private const val IV = 12
    private val HEADER = MAGIC.size + 1 + 4 + SALT + IV

    fun tidyPassword(typed: String): String = Normalizer.normalize(typed.trim(), Normalizer.Form.NFC)

    fun seal(savedAtMs: Long, files: Map<String, ByteArray>, password: String, rounds: Int = ROUNDS): ByteArray {
        require(files.keys.all { it in ALWAYS || it in FACES }) { "not a memory file" }
        require(files.values.sumOf { it.size.toLong() } <= MAX_BYTES) { "too large" }
        val packed = ByteArrayOutputStream()
        ZipOutputStream(packed).use { zip ->
            zip.putNextEntry(ZipEntry(SAVED_AT))
            zip.write(savedAtMs.toString().toByteArray())
            zip.closeEntry()
            for ((name, bytes) in files) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        val salt = ByteArray(SALT).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV).also { SecureRandom().nextBytes(it) }
        val header = ByteBuffer.allocate(HEADER).put(MAGIC).put(VERSION).putInt(rounds).put(salt).put(iv).array()
        return header + cipher(Cipher.ENCRYPT_MODE, password, salt, iv, rounds, header).doFinal(packed.toByteArray())
    }

    fun open(file: ByteArray, password: String): Opened {
        if (file.size <= HEADER || !file.copyOf(MAGIC.size).contentEquals(MAGIC)) return Opened.NotOurs
        val head = ByteBuffer.wrap(file, MAGIC.size, HEADER - MAGIC.size)
        if (head.get() > VERSION) return Opened.TooNew
        val rounds = head.int
        if (rounds !in 1..MAX_ROUNDS) return Opened.WrongPasswordOrDamaged
        val salt = ByteArray(SALT).also { head.get(it) }
        val iv = ByteArray(IV).also { head.get(it) }
        return try {
            val packed = cipher(Cipher.DECRYPT_MODE, password, salt, iv, rounds, file.copyOf(HEADER))
                .doFinal(file, HEADER, file.size - HEADER)
            unpack(packed)
        } catch (_: GeneralSecurityException) {
            Opened.WrongPasswordOrDamaged
        }
    }

    private fun unpack(packed: ByteArray): Opened {
        var savedAt = 0L
        var total = 0L
        val files = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(packed)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = zip.read(buffer)
                    if (n < 0) break
                    total += n
                    if (total > MAX_BYTES + 1024L) return Opened.WrongPasswordOrDamaged
                    out.write(buffer, 0, n)
                }
                // Only names on the list: nothing in a file decides where it is written.
                when (entry.name) {
                    SAVED_AT -> savedAt = out.toString("UTF-8").toLongOrNull() ?: 0L
                    in ALWAYS, in FACES -> files[entry.name] = out.toByteArray()
                }
            }
        }
        return if (files.isEmpty()) Opened.WrongPasswordOrDamaged else Opened.Memories(savedAt, files)
    }

    private fun cipher(mode: Int, password: String, salt: ByteArray, iv: ByteArray, rounds: Int, header: ByteArray): Cipher {
        val spec = PBEKeySpec(tidyPassword(password).toCharArray(), salt, rounds, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            updateAAD(header)
        }
    }

    private const val SAVED_AT = "saved_at"
}
