package com.example.scoutface.brain

import java.io.File

/**
 * Puts checked memory files, waiting in [waiting], in place of the present ones. All or nothing:
 * every file is first copied beside its destination, and only when that has worked for all of
 * them are they swapped in. If the phone dies during the swap, [finish] completes it next time.
 *
 * Must run before any memory is opened. Files that are not waiting are left as they are.
 */
class ScoutMemorySwap(private val waiting: File, private val placeFor: (String) -> File) {

    enum class Result { DONE, NOTHING_CHANGED, TRY_AGAIN }

    private val started = File(waiting, "swap_started")

    fun finish(): Result {
        val names = waiting.listFiles().orEmpty().map { it.name }
            .filter { it in ScoutMemoryFile.ALWAYS || it in ScoutMemoryFile.FACES }
        if (names.isEmpty()) return cleared(Result.NOTHING_CHANGED)
        try {
            for (name in names) {
                val beside = incoming(name)
                beside.parentFile?.mkdirs()
                ScoutMemoryCopy.copyFile(File(waiting, name), beside)
                if (beside.length() != File(waiting, name).length()) throw java.io.IOException("short copy")
            }
            if (!started.exists() && !started.createNewFile()) throw java.io.IOException("no marker")
        } catch (_: Exception) {
            names.forEach { incoming(it).delete() }
            // Once swapping has begun, giving up would leave a mixture of old and new.
            return if (started.exists()) Result.TRY_AGAIN else cleared(Result.NOTHING_CHANGED)
        }
        for (name in names) {
            val place = placeFor(name)
            // Left behind, these would be replayed into the new memories.
            for (side in listOf("-journal", "-wal", "-shm")) File(place.path + side).delete()
            if (!incoming(name).renameTo(place)) return Result.TRY_AGAIN
        }
        return cleared(Result.DONE)
    }

    private fun incoming(name: String) = File(placeFor(name).path + ".incoming")

    private fun cleared(result: Result): Result {
        // The marker goes last: without the waiting files it means nothing.
        waiting.listFiles().orEmpty().filter { it != started }.forEach { it.deleteRecursively() }
        waiting.deleteRecursively()
        return result
    }
}
