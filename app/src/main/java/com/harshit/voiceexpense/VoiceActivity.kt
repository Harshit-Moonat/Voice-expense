package com.harshit.voiceexpense

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import java.util.Calendar

/** Transparent screen: opens the system voice prompt, saves the expense, closes. */
class VoiceActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
        i.putExtra("android.speech.extra.ADDITIONAL_LANGUAGES", arrayOf("hi-IN"))
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "e.g. 100 rs on petrol")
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
        if (resultCode == RESULT_OK) {
            val heard = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS) ?: arrayListOf()
            val r = heard.firstNotNullOfOrNull { Parser.parse(it) }
            if (r != null) {
                val cal = Calendar.getInstance()
                cal.add(Calendar.DAY_OF_YEAR, r.dayOffset)
                Db(this).add(r.amount, r.note, r.category, cal.timeInMillis)
                ExpenseWidget.refresh(this)
                val when_ = when {
                    r.dayOffset == 0 -> ""
                    r.dayOffset == -1 -> " · Yesterday"
                    else -> " · ${-r.dayOffset} days ago"
                }
                Toast.makeText(
                    this, "Added ${money(r.amount)} · ${r.note} · ${r.category}$when_", Toast.LENGTH_SHORT
                ).show()
            } else {
                val said = heard.firstOrNull() ?: ""
                Toast.makeText(this, "No amount found in: \"$said\"", Toast.LENGTH_LONG).show()
            }
        }
        finish()
    }
}
