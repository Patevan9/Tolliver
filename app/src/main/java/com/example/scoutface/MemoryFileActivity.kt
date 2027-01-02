package com.example.scoutface

import android.app.AlertDialog
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.text.InputType
import android.util.Log
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.example.scoutface.brain.ScoutMemoryFile
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Two big buttons: save his memories to a file, and bring them back from one. */
class MemoryFileActivity : AppCompatActivity() {

    private lateinit var saveButton: Button
    private lateinit var restoreButton: Button
    private lateinit var status: TextView

    // Already locked with the password, so it is safe to wait here while a place is chosen.
    private val packed get() = File(cacheDir, "memories_to_save")

    private val choosePlace = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri == null) {
            packed.delete()
            tell("Nothing was saved.")
        } else writeTo(uri)
    }

    private val chooseFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) askPasswordFor(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BG)
            setPadding(dp(24), dp(40), dp(24), dp(32))
        }
        page.addView(text("His memories", 26f, Color.WHITE))
        page.addView(text("Keep a copy somewhere safe, or move him to a new phone.", 18f, SOFT))
        status = text("", 18f, Color.WHITE).apply { accessibilityLiveRegion = TextView.ACCESSIBILITY_LIVE_REGION_POLITE }
        page.addView(status)
        saveButton = bigButton("Save his memories") { askWhatToSave() }
        restoreButton = bigButton("Bring memories back") { chooseFile.launch(arrayOf("*/*")) }
        page.addView(saveButton)
        page.addView(restoreButton)
        page.addView(text(
            "The file is locked with a password you choose. Nothing is sent anywhere unless you pick an online place to keep it.",
            15f, SOFT
        ))
        page.addView(Button(this).apply {
            text = "Back"; textSize = 18f; isAllCaps = false
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(16) })
        setContentView(ScrollView(this).apply { setBackgroundColor(BG); isFillViewport = true; addView(page) })
    }

    // ── Saving ────────────────────────────────────────────────────

    private fun askWhatToSave(typed: String = "", withFaces: Boolean = false) {
        val field = passwordField("Choose a password").apply { setText(typed) }
        val faces = CheckBox(this).apply { text = "Also save the faces he knows"; textSize = 17f; isChecked = withFaces }
        val form = form(
            field, faces,
            text("Use 8 or more letters or numbers.", 16f),
            text("Faces are private. Only save them if you will keep the file safe.", 15f),
            text("This saves the facts you taught him, past chats, his journal and habits. API keys are never saved.", 15f)
        )
        dialog("Save his memories", form, "Next") { close ->
            val password = ScoutMemoryFile.tidyPassword(field.text.toString())
            if (password.length < ScoutMemoryFile.MIN_PASSWORD) field.error = "Use 8 or more"
            else {
                close()
                askToWriteDown(password, faces.isChecked)
            }
        }
    }

    // Shown large instead of asking for it twice: easier, and it gets written down.
    private fun askToWriteDown(password: String, withFaces: Boolean) {
        AlertDialog.Builder(this)
            .setTitle("Write this password down")
            .setView(form(
                text(password, 28f),
                text("Nobody can recover it. Without it, the file cannot be opened.", 17f)
            ))
            .setPositiveButton("I wrote it down") { _, _ -> pack(password, withFaces) }
            .setNegativeButton("Change it") { _, _ -> askWhatToSave(password, withFaces) }
            .show()
    }

    private fun pack(password: String, withFaces: Boolean) = work("Getting his memories ready…", "His memories could not be saved. Please try again.") {
        val now = System.currentTimeMillis()
        packed.writeBytes(MemoryTransfer.pack(applicationContext, withFaces, password, now))
        val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))
        onScreen {
            say("Now choose where to keep the file.")
            try {
                choosePlace.launch("Memories $day.tolliver")
            } catch (_: Exception) {
                packed.delete()
                tell("This phone has no app for choosing a place to save.")
            }
        }
    }

    private fun writeTo(uri: Uri) = work("Saving…", "The file could not be saved there. Please try another place.") {
        try {
            val bytes = packed.readBytes()
            contentResolver.openOutputStream(uri, "wt")!!.use { it.write(bytes) }
            // Read back: a file that only looks saved is worse than none.
            if (!read(uri).contentEquals(bytes)) throw java.io.IOException("read back differs")
            onScreen { tell("✓ His memories are saved. Keep the file and your password safe.") }
        } catch (e: Exception) {
            try { DocumentsContract.deleteDocument(contentResolver, uri) } catch (_: Exception) { }
            throw e
        } finally {
            packed.delete()
        }
    }

    // ── Bringing back ─────────────────────────────────────────────

    private fun askPasswordFor(uri: Uri) {
        val field = passwordField("Password")
        dialog("Open the file", form(text("Type the password this file was saved with.", 16f), field), "Open") { close ->
            if (field.text.isNotBlank()) {
                close()
                open(uri, field.text.toString())
            }
        }
    }

    private fun open(uri: Uri, password: String) = work("Opening the file…", "That file could not be read. Nothing has changed.") {
        when (val opened = ScoutMemoryFile.open(read(uri), password)) {
            ScoutMemoryFile.Opened.NotOurs -> onScreen { tell("That is not one of his memory files. Nothing has changed.") }
            ScoutMemoryFile.Opened.TooNew -> onScreen { tell(TOO_NEW) }
            ScoutMemoryFile.Opened.WrongPasswordOrDamaged -> onScreen {
                tell("That password did not open the file. Check it and try again. Nothing has changed.")
            }
            is ScoutMemoryFile.Opened.Memories -> {
                val (check, summary) = MemoryTransfer.setAside(applicationContext, opened)
                onScreen {
                    when {
                        check == MemoryTransfer.Check.TOO_NEW -> tell(TOO_NEW)
                        summary == null -> tell("That file is damaged. Nothing has changed.")
                        else -> confirm(opened.savedAtMs, summary)
                    }
                }
            }
        }
    }

    private fun confirm(savedAtMs: Long, found: MemoryTransfer.Summary) {
        say("")
        val day = DateFormat.getDateInstance(DateFormat.LONG, Locale.US).format(Date(savedAtMs))
        val faces = if (found.faces > 0) "  · Faces of ${found.faces} people\n" else ""
        AlertDialog.Builder(this)
            .setTitle("Bring these memories back?")
            .setMessage(
                "Saved on $day:\n  · ${found.facts} facts\n  · ${found.chats} lines of past chats\n$faces\n" +
                    "These replace what he remembers now. " +
                    (if (found.faces > 0) "" else "This file has no faces, so the faces he knows now stay. ") +
                    "To keep today's memories too, go back and save them first.\n\nHe will restart."
            )
            .setPositiveButton("Bring them back") { _, _ ->
                if (!MemoryTransfer.restoreAndRestart(this)) tell("That did not work. Nothing has changed.")
            }
            .setNegativeButton("Go back") { _, _ ->
                MemoryTransfer.forgetSetAside(applicationContext)
                tell("Nothing has changed.")
            }
            .setCancelable(false)
            .show()
    }

    // ── Helpers ───────────────────────────────────────────────────

    private fun read(uri: Uri): ByteArray = contentResolver.openInputStream(uri)!!.use { input ->
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            if (out.size() > ScoutMemoryFile.MAX_BYTES + 1024 * 1024) throw java.io.IOException("too large")
        }
        out.toByteArray()
    }

    private fun work(doing: String, failed: String, job: () -> Unit) {
        busy(true)
        say(doing)
        Thread {
            try {
                job()
            } catch (e: Throwable) {
                Log.e("MemoryTransfer", "failed: ${e.javaClass.simpleName}")
                onScreen { tell(failed) }
            }
            onScreen { busy(false) }
        }.start()
    }

    private fun onScreen(block: () -> Unit) = runOnUiThread { if (!isFinishing && !isDestroyed) block() }

    private fun busy(b: Boolean) {
        saveButton.isEnabled = !b
        restoreButton.isEnabled = !b
    }

    private fun say(message: String) { status.text = message }

    /** How it ended. A pop-up, because on a small screen a line on the page can be out of sight. */
    private fun tell(message: String) {
        say("")
        AlertDialog.Builder(this).setMessage(message).setPositiveButton("OK", null).show()
    }

    /** Stays open until [onNext] calls its close function, so a typing mistake loses nothing. */
    private fun dialog(title: String, content: ScrollView, next: String, onNext: (close: () -> Unit) -> Unit) {
        val d = AlertDialog.Builder(this).setTitle(title).setView(content)
            .setPositiveButton(next, null).setNegativeButton("Cancel", null).show()
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { onNext { d.dismiss() } }
    }

    private fun form(vararg views: android.view.View) = ScrollView(this).apply {
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(8))
            views.forEach { addView(it) }
        })
    }

    // Shown as it is typed: easier to get right, and to write down.
    private fun passwordField(hint: String) = EditText(this).apply {
        this.hint = hint
        textSize = 20f
        isSingleLine = true
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        importantForAutofill = android.view.View.IMPORTANT_FOR_AUTOFILL_NO
        isSaveEnabled = false
        // Sideways, some keyboards otherwise cover the whole screen and hide the question.
        imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI or android.view.inputmethod.EditorInfo.IME_ACTION_DONE or android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN
    }

    private fun text(words: String, size: Float, color: Int? = null) = TextView(this).apply {
        text = words
        textSize = size
        if (color != null) setTextColor(color)
        setPadding(0, dp(6), 0, dp(6))
        setLineSpacing(0f, 1.25f)
    }

    private fun bigButton(words: String, onTap: () -> Unit) = Button(this).apply {
        text = words
        textSize = 24f
        isAllCaps = false
        gravity = Gravity.CENTER
        minHeight = dp(88)
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(14) }
        setOnClickListener { onTap() }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private companion object {
        val BG = Color.parseColor("#0D1728")
        val SOFT = Color.parseColor("#B8D0E2")
        const val TOO_NEW = "This file was made by a newer version of the app. Update the app, then try again. Nothing has changed."
    }
}
