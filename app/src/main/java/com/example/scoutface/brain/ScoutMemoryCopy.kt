package com.example.scoutface.brain

import java.io.File
import java.io.FileOutputStream

/**
 * One known-good copy of a memory file, kept on the phone.
 *
 * Android's answer to a damaged database is to delete it and start empty, which would
 * cost someone everything they ever taught their companion. This keeps the last copy
 * that passed a check, so there is something to go back to.
 *
 * Pure file handling: [isSound] is supplied by the caller, which knows how to test a
 * database.
 */
class ScoutMemoryCopy(private val copy: File, private val isSound: (File) -> Boolean) {

    /** Due when there is no copy, or the memories changed and the copy is over [minAgeMs] old. */
    fun isDue(sourceChangedMs: Long, nowMs: Long, minAgeMs: Long): Boolean {
        if (!copy.exists()) return true
        val madeMs = copy.lastModified()
        // A copy dated in the future means the clock was moved; do not wait for it.
        return sourceChangedMs > madeMs && (nowMs - madeMs >= minAgeMs || madeMs > nowMs)
    }

    /**
     * Replaces the copy with [write]'s output, but only once that has been checked. A bad
     * or interrupted copy never replaces a good one.
     */
    fun refresh(write: (File) -> Unit): Boolean {
        val fresh = File(copy.path + ".new")
        return try {
            copy.parentFile?.mkdirs()
            removeWithSideFiles(fresh)
            write(fresh)
            fresh.length() > 0L && isSound(fresh) && fresh.renameTo(copy)
        } catch (_: Exception) {
            false
        } finally {
            removeWithSideFiles(fresh)
        }
    }

    /** Puts the copy in place of a lost or damaged file. False if there is no sound copy. */
    fun restoreTo(dest: File): Boolean {
        if (!copy.exists()) return false
        val part = File(dest.path + ".restore")
        return try {
            if (copy.length() == 0L || !isSound(copy)) {
                discard()
                return false
            }
            copyFile(copy, part)
            removeWithSideFiles(dest)
            part.renameTo(dest)
        } catch (_: Exception) {
            false
        } finally {
            part.delete()
        }
    }

    /** A file that is gone or empty would silently become a brand new, blank memory. */
    fun restoreIfLost(dest: File): Boolean =
        copy.exists() && dest.length() == 0L && File(dest.path + "-wal").length() == 0L && restoreTo(dest)

    /** Forgetting must be real: nothing the user removed may live on in the copy. */
    fun discard() {
        removeWithSideFiles(copy)
        removeWithSideFiles(File(copy.path + ".new"))
    }

    companion object {
        fun copyFile(from: File, to: File) {
            from.inputStream().use { input ->
                FileOutputStream(to).use { out ->
                    input.copyTo(out)
                    out.fd.sync()
                }
            }
        }

        private fun removeWithSideFiles(f: File) {
            for (suffix in listOf("", "-journal", "-wal", "-shm")) File(f.path + suffix).delete()
        }
    }
}
