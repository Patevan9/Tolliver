package com.example.scoutface

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.scoutface.brain.ScoutMemoryErase
import java.io.File
import kotlin.system.exitProcess

/**
 * "Reset Memory": erase everything learned. The running app still holds memories in its
 * head and would write some of them back, so the reset is only marked here, the app is
 * restarted, and MainActivity erases before it opens any memory.
 */
object MemoryReset {

    private const val PREF_PENDING = "memory_reset_pending"

    private fun prefs(context: Context) = context.getSharedPreferences("scout_prefs", Context.MODE_PRIVATE)

    /** Does not return if the request was saved: the app restarts. */
    fun requestAndRestart(activity: Activity): Boolean {
        if (!prefs(activity).edit().putBoolean(PREF_PENDING, true).commit()) return false
        restart(activity)
    }

    fun restart(activity: Activity): Nothing {
        activity.startActivity(
            Intent(activity, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        exitProcess(0)
    }

    /**
     * Call before any memory is opened. Null if no reset was asked for, otherwise whether
     * everything is gone. An unfinished reset stays marked and is tried again next time.
     */
    fun eraseIfPending(context: Context): Boolean? {
        val prefs = prefs(context)
        if (!prefs.getBoolean(PREF_PENDING, false)) return null
        MemoryTransfer.cancel(context)
        context.getSharedPreferences("scout_weather_cache", Context.MODE_PRIVATE).edit().clear().commit()
        val done = ScoutMemoryErase.erase(
            databaseDir = context.getDatabasePath("scout_truth.db").parentFile!!,
            filesDir = context.filesDir,
            copyDir = File(context.noBackupFilesDir, MemoryGuard.COPY_DIR)
        )
        if (done) prefs.edit().remove(PREF_PENDING).commit()
        Log.i("MemoryReset", "Everything learned erased=$done")
        return done
    }
}
