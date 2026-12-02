package com.harshit.voiceexpense

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import com.harshit.voiceexpense.parser.ExpenseItem
import com.harshit.voiceexpense.parser.ExpenseParser
import java.util.Calendar

/** Transparent screen: opens the system voice prompt, saves what was said, closes. */
class VoiceActivity : Activity() {

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(themedContext(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "e.g. 200 ka petrol")
        try {
            startActivityForResult(i, 1)
        } catch (e: Exception) {
            Toast.makeText(this, "Voice input not available on this phone", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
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

    private fun showSummary(items: List<ExpenseItem>, ids: List<Long>, said: String, whenText: String) {
        val p = palette()
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(22), dp(22), dp(22), dp(18))

        // header: green check + title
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

        // one row per expense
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

        // total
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

        // buttons in the same style as the main screen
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

        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(box)
        dialog.window?.setBackgroundDrawable(rounded(p.surface, dp(24)))

        val handler = Handler(Looper.getMainLooper())
        dialog.setOnDismissListener {
            handler.removeCallbacksAndMessages(null)
            finish()
        }
        dialog.show()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.9f).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT
        )

        done.setOnClickListener { dialog.dismiss() }
        undo.setOnClickListener {
            val db = Db(this)
            for (id in ids) db.delete(id)
            ExpenseWidget.refresh(this)
            Toast.makeText(this, "Undone", Toast.LENGTH_SHORT).show()
            dialog.dismiss()
        }
        // closes by itself, so the widget flow needs no extra tap
        handler.postDelayed({ if (dialog.isShowing) dialog.dismiss() }, 8000)
    }
}
