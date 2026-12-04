package com.harshit.voiceexpense

import android.Manifest
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.harshit.voiceexpense.parser.ExpenseItem
import com.harshit.voiceexpense.parser.ExpenseParser
import com.harshit.voiceexpense.parser.ParseResult
import java.util.Calendar

/**
 * Transparent screen behind the widget / Speak button. Shows the app's own listening card
 * (live words, level meter), saves what was said, then closes. Falls back to Google's popup if
 * the in-app recogniser is switched off, unavailable, or the microphone permission is refused.
 */
class VoiceActivity : Activity() {

    private val reqClassic = 1
    private val reqAudio = 7

    private lateinit var p: Palette
    private var recognizer: SpeechRecognizer? = null
    private var dialog: Dialog? = null
    private var handled = false   // results were taken: dismissing the card must not cancel anything
    private var closing = false   // shutting down: ignore late recogniser callbacks
    private var errorState = false

    private lateinit var statusView: TextView
    private lateinit var heardView: TextView
    private lateinit var previewView: TextView
    private lateinit var primaryBtn: TextView
    private lateinit var ring: View

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(themedContext(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        p = palette()
        val inApp = Prefs.voiceUi(this) == Prefs.VOICEUI_APP && SpeechRecognizer.isRecognitionAvailable(this)
        if (!inApp) {
            startClassic()
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            openListening()
        } else {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), reqAudio)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != reqAudio) return
        if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            openListening()
        } else {
            Toast.makeText(this, "Microphone permission is off, using the Google voice popup", Toast.LENGTH_LONG).show()
            startClassic()
        }
    }

    override fun onStop() {
        super.onStop()
        // user left while we were listening: stop quietly
        if (!handled && !closing && recognizer != null) {
            closing = true
            recognizer?.cancel()
            finish()
        }
    }

    override fun onDestroy() {
        closing = true
        recognizer?.destroy()
        recognizer = null
        dialog?.setOnDismissListener(null)
        dialog?.dismiss()
        super.onDestroy()
    }

    // ------------------------------------------------------------------ shared

    private fun languageLabel(): String = when (Prefs.voiceLang(this)) {
        Prefs.VOICE_HINDI -> "Hindi"
        Prefs.VOICE_BOTH -> "English + Hindi"
        else -> "English (India)"
    }

    private fun recognizerIntent(classic: Boolean): Intent {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        when (Prefs.voiceLang(this)) {
            Prefs.VOICE_HINDI -> i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            Prefs.VOICE_BOTH -> {
                i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                i.putExtra("android.speech.extra.ADDITIONAL_LANGUAGES", arrayOf("hi-IN"))
            }
            else -> i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
        }
        if (classic) {
            i.putExtra(RecognizerIntent.EXTRA_PROMPT, "e.g. 200 ka petrol")
        } else {
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            // allow short pauses between items ("petrol 200 ... chai 20"); Google may ignore these
            i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
            i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
        }
        return i
    }

    /** Saves the parsed expenses and shows a toast (one item) or the summary card (several). */
    private fun saveAndShow(r: ParseResult, said: String) {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, r.dayOffset)
        val db = Db(this)
        val ids = ArrayList<Long>()
        for ((idx, item) in r.items.withIndex()) {
            ids.add(db.add(item.amount, item.title, item.category, cal.timeInMillis - idx))
        }
        ExpenseWidget.refresh(this)

        val whenText = when {
            r.dayOffset == 0 -> ""
            r.dayOffset == -1 -> " · Yesterday"
            else -> " · ${-r.dayOffset} days ago"
        }
        if (r.items.size == 1) {
            val item = r.items[0]
            Toast.makeText(
                this,
                "Added ${money(item.amount)} · ${item.title} · ${item.category}$whenText\nHeard: $said",
                Toast.LENGTH_LONG
            ).show()
            finish()
        } else {
            showSummary(r.items, ids, said, whenText)
        }
    }

    // ------------------------------------------------------------------ classic Google popup

    private fun startClassic() {
        try {
            startActivityForResult(recognizerIntent(true), reqClassic)
        } catch (e: Exception) {
            Toast.makeText(this, "Voice input not available on this phone", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != reqClassic) return
        if (resultCode != RESULT_OK) {
            finish()
            return
        }
        val heard = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS) ?: arrayListOf()
        val said = heard.firstOrNull() ?: ""
        val r = ExpenseParser.parseBest(heard)
        if (r == null) {
            Toast.makeText(this, "No amount found. Heard: \"$said\"", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        saveAndShow(r, said)
    }

    // ------------------------------------------------------------------ in-app listening card

    private fun openListening() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER_HORIZONTAL
        box.setPadding(dp(24), dp(24), dp(24), dp(20))

        statusView = tv("Starting…", 14f, p.subtext)
        statusView.gravity = Gravity.CENTER
        box.addView(statusView, LinearLayout.LayoutParams(MATCH, WRAP))

        // mic with a ring that grows with your voice
        val stage = FrameLayout(this)
        ring = View(this)
        ring.background = rounded(p.chip, dp(55))
        ring.scaleX = 0.75f
        ring.scaleY = 0.75f
        stage.addView(ring, FrameLayout.LayoutParams(dp(110), dp(110), Gravity.CENTER))
        val mic = FrameLayout(this)
        mic.background = rounded(p.primary, dp(36))
        mic.addView(icon(R.drawable.ic_mic, 34, p.onPrimary), FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER))
        stage.addView(mic, FrameLayout.LayoutParams(dp(72), dp(72), Gravity.CENTER))
        box.addView(
            stage,
            LinearLayout.LayoutParams(dp(120), dp(120)).apply {
                topMargin = dp(12)
                gravity = Gravity.CENTER_HORIZONTAL
            }
        )

        heardView = tv("", 20f, p.subtext, true)
        heardView.gravity = Gravity.CENTER
        box.addView(heardView, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(16) })

        previewView = tv("", 13f, p.primary)
        previewView.gravity = Gravity.CENTER
        box.addView(previewView, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })

        val chip = tv(languageLabel(), 12f, p.subtext)
        chip.setPadding(dp(12), dp(6), dp(12), dp(6))
        chip.background = rounded(p.chip, dp(14))
        box.addView(
            chip,
            LinearLayout.LayoutParams(WRAP, WRAP).apply {
                topMargin = dp(14)
                gravity = Gravity.CENTER_HORIZONTAL
            }
        )

        val cancel = tv("Cancel", 16f, p.text, true)
        cancel.gravity = Gravity.CENTER
        cancel.setPadding(0, dp(14), 0, dp(14))
        cancel.background = btnBg(p.chip, dp(24))
        primaryBtn = tv("Done", 16f, p.onPrimary, true)
        primaryBtn.gravity = Gravity.CENTER
        primaryBtn.setPadding(0, dp(14), 0, dp(14))
        primaryBtn.background = btnBg(p.primary, dp(24))
        val buttons = LinearLayout(this)
        buttons.addView(cancel, LinearLayout.LayoutParams(0, WRAP, 1f))
        buttons.addView(primaryBtn, LinearLayout.LayoutParams(0, WRAP, 1.4f).apply { marginStart = dp(10) })
        box.addView(buttons, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(20) })

        val d = Dialog(this)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        d.setContentView(box)
        d.window?.setBackgroundDrawable(rounded(p.surface, dp(24)))
        d.setOnDismissListener {
            if (!handled) {
                closing = true
                recognizer?.cancel()
                finish()
            }
        }
        dialog = d
        d.show()
        d.window?.setLayout((resources.displayMetrics.widthPixels * 0.9f).toInt(), WindowManager.LayoutParams.WRAP_CONTENT)

        cancel.setOnClickListener { d.dismiss() }
        primaryBtn.setOnClickListener {
            if (errorState) {
                startRecognizer()
            } else {
                statusView.text = "Understanding…"
                recognizer?.stopListening()
            }
        }
        startRecognizer()
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            if (!closing) statusView.text = "Listening…"
        }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {
            if (!closing && !errorState) pulse(rmsdB)
        }
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {
            if (closing) return
            statusView.text = "Understanding…"
            settleRing()
        }
        override fun onError(error: Int) {
            if (closing) return
            showError(errorText(error))
        }
        override fun onResults(results: Bundle?) {
            if (closing) return
            val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: arrayListOf()
            val said = heard.firstOrNull() ?: ""
            val r = ExpenseParser.parseBest(heard)
            if (r == null) {
                showError(if (said.isEmpty()) "Didn't catch that." else "No amount found in \u201C$said\u201D.")
                return
            }
            handled = true
            dialog?.dismiss()
            saveAndShow(r, said)
        }
        override fun onPartialResults(partialResults: Bundle?) {
            if (closing) return
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
            heardView.setTextColor(p.text)
            heardView.text = text
            val r = ExpenseParser.parse(text)
            previewView.text = r?.items?.joinToString("  ·  ") { "${it.title} ${money(it.amount)}" } ?: ""
        }
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private fun startRecognizer() {
        errorState = false
        primaryBtn.text = "Done"
        statusView.text = "Starting…"
        statusView.setTextColor(p.subtext)
        heardView.setTextColor(p.subtext)
        heardView.text = "Try: \u201C200 ka petrol\u201D"
        previewView.text = ""
        settleRing()
        recognizer?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = r
        r.setRecognitionListener(listener)
        r.startListening(recognizerIntent(false))
    }

    private fun pulse(rms: Float) {
        val level = ((rms + 2f) / 12f).coerceIn(0f, 1f)
        val s = 0.75f + level * 0.3f
        ring.animate().scaleX(s).scaleY(s).setDuration(80).start()
    }

    private fun settleRing() {
        ring.animate().scaleX(0.75f).scaleY(0.75f).setDuration(150).start()
    }

    private fun showError(msg: String) {
        errorState = true
        statusView.text = msg
        statusView.setTextColor(0xFFD9534F.toInt())
        primaryBtn.text = "Try again"
        settleRing()
    }

    private fun errorText(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Didn't catch that."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_SERVER -> "Network problem. Check your internet."
        SpeechRecognizer.ERROR_AUDIO -> "Microphone problem."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice service is busy."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is off."
        else -> "Something went wrong."
    }

    // ------------------------------------------------------------------ summary card (several items)

    private fun showSummary(items: List<ExpenseItem>, ids: List<Long>, said: String, whenText: String) {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(22), dp(22), dp(22), dp(18))

        val head = LinearLayout(this)
        head.gravity = Gravity.CENTER_VERTICAL
        val checkBadge = FrameLayout(this)
        checkBadge.background = rounded(p.primary, dp(16))
        checkBadge.addView(icon(R.drawable.ic_check, 20, p.onPrimary), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
        head.addView(checkBadge, LinearLayout.LayoutParams(dp(32), dp(32)))
        head.addView(
            tv("Added ${items.size} expenses$whenText", 19f, p.text, true),
            LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(12) }
        )
        box.addView(head)

        var total = 0.0
        for (item in items) {
            total += item.amount
            val cat = Categories.byName(item.category)
            val row = LinearLayout(this)
            row.gravity = Gravity.CENTER_VERTICAL
            val badge = FrameLayout(this)
            badge.background = rounded((cat.color and 0x00FFFFFF) or 0x33000000, dp(12))
            badge.addView(icon(cat.icon, 20, cat.color), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
            row.addView(badge, LinearLayout.LayoutParams(dp(36), dp(36)))
            row.addView(
                tv(item.title, 16f, p.text),
                LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(12); marginEnd = dp(8) }
            )
            row.addView(tv(money(item.amount), 16f, p.text, true))
            box.addView(row, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })
        }

        val line = View(this)
        line.setBackgroundColor(p.chip)
        box.addView(line, LinearLayout.LayoutParams(MATCH, dp(1)).apply { topMargin = dp(14) })
        val totalRow = LinearLayout(this)
        totalRow.addView(tv("Total", 14f, p.subtext), LinearLayout.LayoutParams(0, WRAP, 1f))
        totalRow.addView(tv(money(total), 16f, p.text, true))
        box.addView(totalRow, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })

        box.addView(
            tv("Heard: \"$said\"", 12f, p.subtext),
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) }
        )

        val undo = tv("Undo", 16f, 0xFFD9534F.toInt(), true)
        undo.gravity = Gravity.CENTER
        undo.setPadding(0, dp(14), 0, dp(14))
        undo.background = btnBg(p.chip, dp(24))
        val done = tv("Done", 16f, p.onPrimary, true)
        done.gravity = Gravity.CENTER
        done.setPadding(0, dp(14), 0, dp(14))
        done.background = btnBg(p.primary, dp(24))
        val buttons = LinearLayout(this)
        buttons.addView(undo, LinearLayout.LayoutParams(0, WRAP, 1f))
        buttons.addView(done, LinearLayout.LayoutParams(0, WRAP, 1.4f).apply { marginStart = dp(10) })
        box.addView(buttons, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(18) })

        val d = Dialog(this)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        d.setContentView(box)
        d.window?.setBackgroundDrawable(rounded(p.surface, dp(24)))
        dialog = d

        val handler = Handler(Looper.getMainLooper())
        d.setOnDismissListener {
            handler.removeCallbacksAndMessages(null)
            finish()
        }
        d.show()
        d.window?.setLayout((resources.displayMetrics.widthPixels * 0.9f).toInt(), WindowManager.LayoutParams.WRAP_CONTENT)

        done.setOnClickListener { d.dismiss() }
        undo.setOnClickListener {
            val db = Db(this)
            for (id in ids) db.delete(id)
            ExpenseWidget.refresh(this)
            Toast.makeText(this, "Undone", Toast.LENGTH_SHORT).show()
            d.dismiss()
        }
        handler.postDelayed({ if (d.isShowing) d.dismiss() }, 8000)
    }
}
