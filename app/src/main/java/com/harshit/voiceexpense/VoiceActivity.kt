package com.harshit.voiceexpense

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.Gravity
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
        box.setPadding(dp(22), dp(22), dp(22), dp(10))
        box.addView(tv("Added ${items.size} expenses$whenText", 20f, p.text, true))

        for (item in items) {
            val cat = Categories.byName(item.category)
            val row = LinearLayout(this)
            row.gravity = Gravity.CENTER_VERTICAL
            row.addView(icon(cat.icon, 20, cat.color))
            row.addView(
                tv(item.title, 16f, p.text),
                LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(10); marginEnd = dp(8) }
            )
            row.addView(tv(money(item.amount), 16f, p.text, true))
            box.addView(row, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })
        }
        box.addView(
            tv("Heard: \"$said\"", 12f, p.subtext),
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(16) }
        )

        val dialog = AlertDialog.Builder(this)
            .setView(box)
            .setPositiveButton("Done", null)
            .setNeutralButton("Undo", null)
            .create()
        dialog.window?.setBackgroundDrawable(rounded(p.surface, dp(24)))
        dialog.setOnDismissListener { finish() }
        dialog.show()

        val done = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        done.setTextColor(p.primary)
        done.setOnClickListener { dialog.dismiss() }

        val undo = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
        undo.setTextColor(0xFFD9534F.toInt())
        undo.setOnClickListener {
            val db = Db(this)
            for (id in ids) db.delete(id)
            ExpenseWidget.refresh(this)
            Toast.makeText(this, "Undone", Toast.LENGTH_SHORT).show()
            dialog.dismiss()
        }
    }
}
