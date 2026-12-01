package com.harshit.voiceexpense

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var db: Db
    private lateinit var titleView: TextView
    private lateinit var totalView: TextView
    private lateinit var adapter: ArrayAdapter<String>
    private val labels = ArrayList<String>()
    private val ids = ArrayList<Long>()
    private var monthMode = false
    private var offset = 0

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = Db(this)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(16), dp(32), dp(16), dp(16))

        val tabs = LinearLayout(this)
        val dailyBtn = Button(this); dailyBtn.text = "Daily"
        val monthBtn = Button(this); monthBtn.text = "Monthly"
        tabs.addView(dailyBtn, LinearLayout.LayoutParams(0, WRAP, 1f))
        tabs.addView(monthBtn, LinearLayout.LayoutParams(0, WRAP, 1f))
        root.addView(tabs)

        val nav = LinearLayout(this)
        nav.gravity = Gravity.CENTER_VERTICAL
        val prev = Button(this); prev.text = "‹"
        val next = Button(this); next.text = "›"
        titleView = TextView(this)
        titleView.textSize = 18f
        titleView.gravity = Gravity.CENTER
        nav.addView(prev)
        nav.addView(titleView, LinearLayout.LayoutParams(0, WRAP, 1f))
        nav.addView(next)
        root.addView(nav)

        totalView = TextView(this)
        totalView.textSize = 40f
        totalView.typeface = Typeface.DEFAULT_BOLD
        totalView.gravity = Gravity.CENTER
        totalView.setPadding(0, dp(8), 0, dp(8))
        root.addView(totalView)

        val frame = FrameLayout(this)
        val listView = ListView(this)
        val empty = TextView(this)
        empty.text = "No expenses yet.\nTap the mic and say “100 rs on petrol”"
        empty.gravity = Gravity.CENTER
        empty.setTextColor(Color.GRAY)
        frame.addView(listView, FrameLayout.LayoutParams(MATCH, MATCH))
        frame.addView(empty, FrameLayout.LayoutParams(MATCH, MATCH))
        listView.emptyView = empty
        root.addView(frame, LinearLayout.LayoutParams(MATCH, 0, 1f))

        val mic = Button(this)
        mic.text = "🎤  Add by voice"
        mic.textSize = 18f
        root.addView(mic, LinearLayout.LayoutParams(MATCH, WRAP))

        setContentView(root)

        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, labels)
        listView.adapter = adapter

        dailyBtn.setOnClickListener { monthMode = false; offset = 0; refresh() }
        monthBtn.setOnClickListener { monthMode = true; offset = 0; refresh() }
        prev.setOnClickListener { offset--; refresh() }
        next.setOnClickListener { if (offset < 0) { offset++; refresh() } }
        mic.setOnClickListener { startActivity(Intent(this, VoiceActivity::class.java)) }

        listView.setOnItemLongClickListener { _, _, pos, _ ->
            val id = ids.getOrNull(pos) ?: -1L
            if (id > 0) {
                AlertDialog.Builder(this)
                    .setMessage("Delete this expense?")
                    .setPositiveButton("Delete") { _, _ ->
                        db.delete(id)
                        ExpenseWidget.refresh(this)
                        refresh()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
            true
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        labels.clear()
        ids.clear()
        if (!monthMode) {
            val from = Dates.startOfDay(offset)
            val to = Dates.startOfDay(offset + 1)
            titleView.text = when (offset) {
                0 -> "Today"
                -1 -> "Yesterday"
                else -> SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(from))
            }
            totalView.text = money(db.total(from, to))
            val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
            for (e in db.between(from, to)) {
                labels.add("${money(e.amount)}  ·  ${e.note}      ${timeFmt.format(Date(e.ts))}")
                ids.add(e.id)
            }
        } else {
            val from = Dates.startOfMonth(offset)
            val to = Dates.startOfMonth(offset + 1)
            titleView.text = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(from))
            totalView.text = money(db.total(from, to))
            val dayFmt = SimpleDateFormat("EEE, d MMM", Locale.getDefault())
            val byDay = LinkedHashMap<String, Double>()
            for (e in db.between(from, to)) {
                val k = dayFmt.format(Date(e.ts))
                byDay[k] = (byDay[k] ?: 0.0) + e.amount
            }
            for ((k, v) in byDay) {
                labels.add("$k      ${money(v)}")
                ids.add(-1L)
            }
        }
        adapter.notifyDataSetChanged()
    }
}
