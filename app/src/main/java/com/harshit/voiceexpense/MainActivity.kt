package com.harshit.voiceexpense

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val T_EXPENSE = 0
private const val T_CAT = 1
private const val T_DAY = 2
private const val T_HEAD = 3

class Row(
    val type: Int,
    val title: String = "",
    val sub: String = "",
    val amount: Double = 0.0,
    val icon: Int = 0,
    val color: Int = 0,
    val fraction: Float = 0f,
    val ts: Long = 0L,
    val expense: Expense? = null
)

class MainActivity : Activity() {
    private lateinit var db: Db
    private lateinit var p: Palette
    private lateinit var dateText: TextView
    private lateinit var totalAmount: TextView
    private lateinit var totalSub: TextView
    private lateinit var dailyTab: TextView
    private lateinit var monthlyTab: TextView
    private lateinit var emptyView: TextView
    private lateinit var scrim: View
    private lateinit var drawer: LinearLayout

    private val rows = ArrayList<Row>()
    private val adapter = RowAdapter()
    private val cur: Calendar = Calendar.getInstance()
    private var monthMode = false
    private var drawerOpen = false
    private val drawerWidth: Int get() = dp(280)

    private fun lp(w: Int, h: Int) = LinearLayout.LayoutParams(w, h)

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(themedContext(base))
    }

    private fun themeLabel(): String = when (Prefs.theme(this)) {
        Prefs.THEME_LIGHT -> "Light"
        Prefs.THEME_DARK -> "Dark"
        else -> "System default"
    }

    private fun voiceLabel(): String = when (Prefs.voiceLang(this)) {
        Prefs.VOICE_HINDI -> "Hindi"
        Prefs.VOICE_BOTH -> "English + Hindi"
        else -> "English (India)"
    }

    private fun voiceUiLabel(): String =
        if (Prefs.voiceUi(this) == Prefs.VOICEUI_GOOGLE) "Google popup" else "In-app listening"

    private fun showVoiceUiDialog() {
        showChoiceDialog(
            "Voice screen", Prefs.voiceUi(this),
            listOf(
                Triple(Prefs.VOICEUI_APP, "In-app listening", "Live words and a level meter"),
                Triple(Prefs.VOICEUI_GOOGLE, "Google popup", "The classic system screen")
            )
        ) { Prefs.saveVoiceUi(this, it) }
    }

    private fun showThemeDialog() {
        showChoiceDialog(
            "Theme", Prefs.theme(this),
            listOf(
                Triple(Prefs.THEME_SYSTEM, "System default", "Follows your phone"),
                Triple(Prefs.THEME_LIGHT, "Light", "Always light"),
                Triple(Prefs.THEME_DARK, "Dark", "Always dark")
            )
        ) { Prefs.saveTheme(this, it) }
    }

    private fun showVoiceDialog() {
        showChoiceDialog(
            "Voice language", Prefs.voiceLang(this),
            listOf(
                Triple(Prefs.VOICE_ENGLISH, "English (India)", "Best for Hinglish in English letters"),
                Triple(Prefs.VOICE_HINDI, "Hindi", "Understands Hindi, may answer in Devanagari"),
                Triple(Prefs.VOICE_BOTH, "English + Hindi", "Listens for both, if your phone supports it")
            )
        ) { Prefs.saveVoiceLang(this, it) }
    }

    /** Small single-choice picker in the app's own style. Saves, then rebuilds the screen. */
    private fun showChoiceDialog(
        title: String,
        current: Int,
        options: List<Triple<Int, String, String>>,
        onPick: (Int) -> Unit
    ) {
        setDrawer(false)
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(20), dp(22), dp(20), dp(14))
        box.addView(tv(title, 20f, p.text, true))
        val dialog = AlertDialog.Builder(this).setView(box).create()
        for ((value, label, sub) in options) {
            val row = LinearLayout(this)
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(dp(14), dp(12), dp(14), dp(12))
            row.background = btnBg(if (value == current) p.chip else p.surface, dp(14))
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.addView(tv(label, 16f, p.text, true))
            col.addView(tv(sub, 12f, p.subtext))
            row.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
            val check = icon(R.drawable.ic_check, 24, p.primary)
            check.visibility = if (value == current) View.VISIBLE else View.INVISIBLE
            row.addView(check)
            row.setOnClickListener {
                dialog.dismiss()
                if (value != current) {
                    onPick(value)
                    recreate()
                }
            }
            box.addView(row, lp(MATCH, WRAP).apply { topMargin = dp(8) })
        }
        dialog.window?.setBackgroundDrawable(rounded(p.surface, dp(24)))
        dialog.show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = Db(this)
        p = palette()
        window.statusBarColor = p.bg
        window.navigationBarColor = p.bg
        if (!p.dark) {
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }

        val content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        content.setBackgroundColor(p.bg)
        content.setPadding(dp(16), dp(8), dp(16), dp(16))

        // Header: hamburger + title
        val header = LinearLayout(this)
        header.gravity = Gravity.CENTER_VERTICAL
        val menu = icon(R.drawable.ic_menu, 40, p.text, 8)
        menu.setOnClickListener { setDrawer(true) }
        header.addView(menu)
        header.addView(tv("Voice Expenses", 20f, p.text, true), lp(WRAP, WRAP).apply { marginStart = dp(6) })
        content.addView(header)

        // Daily / Monthly switch
        val seg = LinearLayout(this)
        seg.background = rounded(p.chip, dp(24))
        seg.setPadding(dp(4), dp(4), dp(4), dp(4))
        dailyTab = tv("Daily", 15f, p.text, true)
        monthlyTab = tv("Monthly", 15f, p.text, true)
        for (t in listOf(dailyTab, monthlyTab)) {
            t.gravity = Gravity.CENTER
            t.setPadding(0, dp(10), 0, dp(10))
            seg.addView(t, LinearLayout.LayoutParams(0, WRAP, 1f))
        }
        dailyTab.setOnClickListener { monthMode = false; refresh() }
        monthlyTab.setOnClickListener { monthMode = true; refresh() }
        content.addView(seg, lp(MATCH, WRAP).apply { topMargin = dp(12) })

        // Date navigation: <  [calendar Today]  >
        val nav = LinearLayout(this)
        nav.gravity = Gravity.CENTER_VERTICAL
        val prev = icon(R.drawable.ic_chevron_left, 44, p.text, 10)
        val next = icon(R.drawable.ic_chevron_right, 44, p.text, 10)
        val pill = LinearLayout(this)
        pill.gravity = Gravity.CENTER
        pill.background = btnBg(p.surface, dp(20))
        pill.setPadding(dp(16), dp(10), dp(16), dp(10))
        pill.addView(icon(R.drawable.ic_calendar, 20, p.primary))
        dateText = tv("", 16f, p.text, true)
        pill.addView(dateText, lp(WRAP, WRAP).apply { marginStart = dp(10) })
        pill.setOnClickListener { pickDate() }
        prev.setOnClickListener {
            cur.add(if (monthMode) Calendar.MONTH else Calendar.DAY_OF_YEAR, -1)
            refresh()
        }
        next.setOnClickListener {
            val now = System.currentTimeMillis()
            if (monthMode) {
                if (Dates.monthStart(cur, 1) <= now) { cur.add(Calendar.MONTH, 1); refresh() }
            } else {
                if (Dates.dayStart(cur, 1) <= now) { cur.add(Calendar.DAY_OF_YEAR, 1); refresh() }
            }
        }
        nav.addView(prev)
        nav.addView(pill, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(4); marginEnd = dp(4) })
        nav.addView(next)
        content.addView(nav, lp(MATCH, WRAP).apply { topMargin = dp(10) })

        // Total card
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.background = rounded(p.card, dp(24))
        card.setPadding(dp(20), dp(16), dp(20), dp(16))
        val cardLabel = tv("Total spent", 13f, p.onCard)
        cardLabel.alpha = 0.8f
        totalAmount = tv("", 38f, p.onCard, true)
        totalSub = tv("", 13f, p.onCard)
        totalSub.alpha = 0.8f
        card.addView(cardLabel)
        card.addView(totalAmount)
        card.addView(totalSub)
        content.addView(card, lp(MATCH, WRAP).apply { topMargin = dp(12) })

        // List
        val frame = FrameLayout(this)
        val listView = ListView(this)
        listView.divider = null
        listView.dividerHeight = 0
        listView.selector = ColorDrawable(0)
        listView.isVerticalScrollBarEnabled = false
        listView.adapter = adapter
        listView.setOnItemClickListener { _, _, pos, _ -> onRowClick(rows[pos]) }
        emptyView = tv("", 15f, p.subtext)
        emptyView.gravity = Gravity.CENTER
        frame.addView(listView, FrameLayout.LayoutParams(MATCH, MATCH))
        frame.addView(emptyView, FrameLayout.LayoutParams(MATCH, MATCH))
        listView.emptyView = emptyView
        content.addView(frame, LinearLayout.LayoutParams(MATCH, 0, 1f))

        // Bottom actions
        val bar = LinearLayout(this)
        val addBtn = actionButton(R.drawable.ic_add, "Add", p.primary, p.chip)
        addBtn.setOnClickListener { openEditor(null) }
        val micBtn = actionButton(R.drawable.ic_mic, "Speak", p.onPrimary, p.primary)
        micBtn.setOnClickListener { startActivity(Intent(this, VoiceActivity::class.java)) }
        bar.addView(addBtn, LinearLayout.LayoutParams(0, WRAP, 1f))
        bar.addView(micBtn, LinearLayout.LayoutParams(0, WRAP, 1.4f).apply { marginStart = dp(10) })
        content.addView(bar, lp(MATCH, WRAP).apply { topMargin = dp(8) })

        // Hamburger drawer
        scrim = View(this)
        scrim.setBackgroundColor(p.scrim)
        scrim.visibility = View.GONE
        scrim.setOnClickListener { setDrawer(false) }

        drawer = LinearLayout(this)
        drawer.orientation = LinearLayout.VERTICAL
        drawer.setBackgroundColor(p.surface)
        drawer.setPadding(dp(20), dp(56), dp(20), dp(20))
        drawer.elevation = dp(16).toFloat()
        drawer.translationX = -drawerWidth.toFloat()
        drawer.addView(tv("Voice Expenses", 20f, p.text, true))
        drawer.addView(tv("Your personal expense tracker", 13f, p.subtext))
        drawer.addView(
            menuItem(R.drawable.ic_theme, "Theme", themeLabel()) { showThemeDialog() },
            lp(MATCH, WRAP).apply { topMargin = dp(28) }
        )
        drawer.addView(
            menuItem(R.drawable.ic_mic, "Voice language", voiceLabel()) { showVoiceDialog() },
            lp(MATCH, WRAP).apply { topMargin = dp(6) }
        )
        drawer.addView(
            menuItem(R.drawable.ic_other, "Voice screen", voiceUiLabel()) { showVoiceUiDialog() },
            lp(MATCH, WRAP).apply { topMargin = dp(6) }
        )
        drawer.addView(
            menuItem(R.drawable.ic_backup, "Backup & restore", "Coming soon") { soon() },
            lp(MATCH, WRAP).apply { topMargin = dp(6) }
        )
        drawer.addView(
            menuItem(R.drawable.ic_settings, "Settings", "Coming soon") { soon() },
            lp(MATCH, WRAP).apply { topMargin = dp(6) }
        )
        drawer.addView(
            menuItem(R.drawable.ic_info, "About", "Version 2.7") {
                Toast.makeText(this, "Voice Expenses 2.7 · data stays on this phone", Toast.LENGTH_SHORT).show()
            },
            lp(MATCH, WRAP).apply { topMargin = dp(6) }
        )

        val root = FrameLayout(this)
        root.addView(content, FrameLayout.LayoutParams(MATCH, MATCH))
        root.addView(scrim, FrameLayout.LayoutParams(MATCH, MATCH))
        root.addView(drawer, FrameLayout.LayoutParams(drawerWidth, MATCH))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        // Widget middle tap: jump straight to today's list.
        if (intent.getBooleanExtra("open_today", false)) {
            intent.removeExtra("open_today")
            cur.timeInMillis = System.currentTimeMillis()
            monthMode = false
        }
        refresh()
        ExpenseWidget.refresh(this)
        if (intent.getBooleanExtra("open_add", false)) {
            intent.removeExtra("open_add")
            openEditor(null)
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onBackPressed() {
        if (drawerOpen) setDrawer(false) else super.onBackPressed()
    }

    private fun soon() {
        Toast.makeText(this, "Coming soon", Toast.LENGTH_SHORT).show()
        setDrawer(false)
    }

    private fun actionButton(iconRes: Int, label: String, fg: Int, bg: Int): LinearLayout {
        val b = LinearLayout(this)
        b.gravity = Gravity.CENTER
        b.setPadding(0, dp(16), 0, dp(16))
        b.background = btnBg(bg, dp(28))
        b.addView(icon(iconRes, 22, fg))
        b.addView(tv(label, 17f, fg, true), lp(WRAP, WRAP).apply { marginStart = dp(10) })
        return b
    }

    private fun menuItem(iconRes: Int, title: String, sub: String, onClick: () -> Unit): LinearLayout {
        val item = LinearLayout(this)
        item.gravity = Gravity.CENTER_VERTICAL
        item.setPadding(dp(12), dp(12), dp(12), dp(12))
        item.background = btnBg(p.surface, dp(14))
        item.addView(icon(iconRes, 24, p.primary))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(tv(title, 16f, p.text, true))
        col.addView(tv(sub, 12f, p.subtext))
        item.addView(col, lp(WRAP, WRAP).apply { marginStart = dp(14) })
        item.setOnClickListener { onClick() }
        return item
    }

    private fun setDrawer(open: Boolean) {
        drawerOpen = open
        if (open) {
            scrim.visibility = View.VISIBLE
            scrim.alpha = 0f
            scrim.animate().alpha(1f).setDuration(180).start()
            drawer.animate().translationX(0f).setDuration(200).start()
        } else {
            scrim.animate().alpha(0f).setDuration(180).withEndAction { scrim.visibility = View.GONE }.start()
            drawer.animate().translationX(-drawerWidth.toFloat()).setDuration(200).start()
        }
    }

    private fun pickDate() {
        val d = DatePickerDialog(
            this,
            DatePickerDialog.OnDateSetListener { _, y, m, day ->
                cur.set(y, m, day)
                refresh()
            },
            cur.get(Calendar.YEAR), cur.get(Calendar.MONTH), cur.get(Calendar.DAY_OF_MONTH)
        )
        d.datePicker.maxDate = System.currentTimeMillis()
        if (monthMode) d.setTitle("Pick any day in the month")
        d.show()
    }

    private fun openEditor(e: Expense?) {
        ExpenseEditor.show(this, db, e, if (monthMode) null else cur) { refresh() }
    }

    private fun onRowClick(r: Row) {
        if (r.type == T_EXPENSE) {
            openEditor(r.expense)
        } else if (r.type == T_DAY) {
            cur.timeInMillis = r.ts
            monthMode = false
            refresh()
        }
    }

    private fun refresh() {
        rows.clear()

        dailyTab.background = if (!monthMode) rounded(p.primary, dp(20)) else ColorDrawable(0)
        dailyTab.setTextColor(if (!monthMode) p.onPrimary else p.text)
        monthlyTab.background = if (monthMode) rounded(p.primary, dp(20)) else ColorDrawable(0)
        monthlyTab.setTextColor(if (monthMode) p.onPrimary else p.text)

        if (!monthMode) {
            val from = Dates.dayStart(cur)
            val to = Dates.dayStart(cur, 1)
            dateText.text = when (from) {
                Dates.startOfDay(0) -> "Today"
                Dates.startOfDay(-1) -> "Yesterday"
                else -> SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(from))
            }
            val list = db.between(from, to)
            totalAmount.text = money(db.total(from, to))
            totalSub.text = if (list.size == 1) "1 expense" else "${list.size} expenses"
            val tf = SimpleDateFormat("h:mm a", Locale.getDefault())
            for (e in list) {
                val c = Categories.byName(e.category)
                rows.add(Row(T_EXPENSE, e.note, c.name + " · " + tf.format(Date(e.ts)), e.amount, c.icon, c.color, expense = e))
            }
            emptyView.text = "No expenses on this day.\nTap Add or Speak."
        } else {
            val from = Dates.monthStart(cur)
            val to = Dates.monthStart(cur, 1)
            dateText.text = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(from))
            val total = db.total(from, to)
            val list = db.between(from, to)
            totalAmount.text = money(total)
            totalSub.text = if (list.size == 1) "1 expense" else "${list.size} expenses"
            if (list.isNotEmpty()) {
                rows.add(Row(T_HEAD, "BY CATEGORY"))
                for ((name, sum) in db.byCategory(from, to)) {
                    val c = Categories.byName(name)
                    val share = (sum / total).toFloat()
                    rows.add(Row(T_CAT, c.name, "${(share * 100).toInt()}%", sum, c.icon, c.color, share))
                }
                rows.add(Row(T_HEAD, "BY DAY"))
                val sums = LinkedHashMap<Long, Double>()
                val counts = HashMap<Long, Int>()
                for (e in list) {
                    val c = Calendar.getInstance()
                    c.timeInMillis = e.ts
                    val k = Dates.dayStart(c)
                    sums[k] = (sums[k] ?: 0.0) + e.amount
                    counts[k] = (counts[k] ?: 0) + 1
                }
                val df = SimpleDateFormat("EEE, d MMM", Locale.getDefault())
                for ((k, v) in sums) {
                    val n = counts[k] ?: 0
                    rows.add(Row(T_DAY, df.format(Date(k)), if (n == 1) "1 expense" else "$n expenses", v, R.drawable.ic_calendar, ts = k))
                }
            }
            emptyView.text = "No expenses this month."
        }
        adapter.notifyDataSetChanged()
    }

    private fun buildRow(r: Row): View {
        val wrap = FrameLayout(this)
        wrap.setPadding(0, dp(4), 0, dp(4))

        if (r.type == T_HEAD) {
            val h = tv(r.title, 12f, p.subtext, true)
            h.setPadding(dp(4), dp(14), 0, dp(4))
            h.letterSpacing = 0.08f
            wrap.addView(h)
            return wrap
        }

        val card = LinearLayout(this)
        card.gravity = Gravity.CENTER_VERTICAL
        card.setPadding(dp(14), dp(12), dp(14), dp(12))
        card.background = btnBg(p.surface, dp(18))

        val glyph = if (r.type == T_DAY) p.primary else r.color
        val tint = if (r.type == T_DAY) p.chip else (r.color and 0x00FFFFFF) or 0x33000000
        val badge = FrameLayout(this)
        badge.background = rounded(tint, dp(14))
        badge.addView(icon(r.icon, 22, glyph), FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
        card.addView(badge, LinearLayout.LayoutParams(dp(44), dp(44)))

        val mid = LinearLayout(this)
        mid.orientation = LinearLayout.VERTICAL
        mid.addView(tv(r.title, 16f, p.text, true))
        mid.addView(tv(r.sub, 13f, p.subtext))
        if (r.type == T_CAT) {
            val bar = LinearLayout(this)
            bar.background = rounded(p.chip, dp(3))
            val fill = View(this)
            fill.background = rounded(r.color, dp(3))
            bar.addView(fill, LinearLayout.LayoutParams(0, dp(6), r.fraction.coerceAtLeast(0.03f)))
            bar.addView(View(this), LinearLayout.LayoutParams(0, dp(6), (1f - r.fraction).coerceAtLeast(0.001f)))
            mid.addView(bar, lp(MATCH, dp(6)).apply { topMargin = dp(6) })
        }
        card.addView(mid, LinearLayout.LayoutParams(0, WRAP, 1f).apply {
            marginStart = dp(12)
            marginEnd = dp(8)
        })
        card.addView(tv(money(r.amount), 16f, p.text, true))
        wrap.addView(card, FrameLayout.LayoutParams(MATCH, WRAP))
        return wrap
    }

    private inner class RowAdapter : BaseAdapter() {
        override fun getCount(): Int = rows.size
        override fun getItem(position: Int): Any = rows[position]
        override fun getItemId(position: Int): Long = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View = buildRow(rows[position])
        override fun areAllItemsEnabled(): Boolean = false
        override fun isEnabled(position: Int): Boolean =
            rows[position].type == T_EXPENSE || rows[position].type == T_DAY
    }
}
