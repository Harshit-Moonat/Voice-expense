package com.harshit.voiceexpense

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.res.ColorStateList
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.WindowManager
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** One form for both "add" and "edit". */
object ExpenseEditor {

    fun show(act: Activity, db: Db, existing: Expense?, presetDay: Calendar?, onDone: () -> Unit) {
        val p = act.palette()
        val cal = Calendar.getInstance()
        if (existing != null) {
            cal.timeInMillis = existing.ts
        } else if (presetDay != null) {
            cal.set(presetDay.get(Calendar.YEAR), presetDay.get(Calendar.MONTH), presetDay.get(Calendar.DAY_OF_MONTH))
        }
        var catPicked = false
        var selected = Categories.indexOf(existing?.category ?: "Other")

        val box = LinearLayout(act)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(act.dp(22), act.dp(22), act.dp(22), act.dp(10))
        box.addView(act.tv(if (existing == null) "Add expense" else "Edit expense", 20f, p.text, true))

        val amount = EditText(act)
        amount.hint = "Amount (₹)"
        amount.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        amount.setTextColor(p.text)
        amount.setHintTextColor(p.subtext)
        amount.textSize = 28f
        if (existing != null) {
            amount.setText(
                if (existing.amount % 1.0 == 0.0) existing.amount.toLong().toString() else existing.amount.toString()
            )
        }
        box.addView(amount, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = act.dp(12) })

        val note = EditText(act)
        note.hint = "What for? (e.g. Petrol)"
        note.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        note.setSingleLine(true)
        note.setTextColor(p.text)
        note.setHintTextColor(p.subtext)
        if (existing != null) note.setText(existing.note)
        box.addView(note, LinearLayout.LayoutParams(MATCH, WRAP))

        // Category chips with vector icons
        val chipBoxes = ArrayList<LinearLayout>()
        val chipIcons = ArrayList<ImageView>()
        val chipLabels = ArrayList<TextView>()
        val catScroll = HorizontalScrollView(act)
        catScroll.isHorizontalScrollBarEnabled = false

        fun applySelection() {
            for (i in chipBoxes.indices) {
                val on = i == selected
                chipBoxes[i].background = act.btnBg(if (on) p.primary else p.chip, act.dp(16))
                chipLabels[i].setTextColor(if (on) p.onPrimary else p.text)
                chipIcons[i].imageTintList = ColorStateList.valueOf(if (on) p.onPrimary else Categories.all[i].color)
            }
            if (selected in chipBoxes.indices) {
                val left = chipBoxes[selected].left
                catScroll.post { catScroll.smoothScrollTo(maxOf(0, left - act.dp(24)), 0) }
            }
        }

        val catRow = LinearLayout(act)
        for ((i, c) in Categories.all.withIndex()) {
            val chip = LinearLayout(act)
            chip.gravity = Gravity.CENTER_VERTICAL
            chip.setPadding(act.dp(12), act.dp(8), act.dp(14), act.dp(8))
            val ic = act.icon(c.icon, 18, c.color)
            val lb = act.tv(c.name, 14f, p.text, true)
            chip.addView(ic)
            chip.addView(lb, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = act.dp(6) })
            chip.setOnClickListener {
                catPicked = true
                selected = i
                applySelection()
            }
            catRow.addView(chip, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginEnd = act.dp(8) })
            chipBoxes.add(chip)
            chipIcons.add(ic)
            chipLabels.add(lb)
        }
        catScroll.addView(catRow)
        applySelection()

        note.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                if (!catPicked) {
                    selected = Categories.indexOf(Categories.guess(s?.toString() ?: ""))
                    applySelection()
                }
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        // Quick-pick chips of recently used items (new expenses only)
        val recent = db.recent(8)
        if (existing == null && recent.isNotEmpty()) {
            val hs = HorizontalScrollView(act)
            hs.isHorizontalScrollBarEnabled = false
            val row = LinearLayout(act)
            for ((n, c) in recent) {
                val chip = act.tv(n, 14f, p.text)
                chip.setPadding(act.dp(14), act.dp(8), act.dp(14), act.dp(8))
                chip.background = act.btnBg(p.chip, act.dp(16))
                chip.setOnClickListener {
                    note.setText(n)
                    selected = Categories.indexOf(c)
                    applySelection()
                }
                row.addView(chip, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginEnd = act.dp(8) })
            }
            hs.addView(row)
            box.addView(hs, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = act.dp(6) })
        }

        box.addView(act.tv("Category", 12f, p.subtext), LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = act.dp(14) })
        box.addView(catScroll, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = act.dp(6) })

        // Date + time
        val dateLabel = act.tv("", 15f, p.text, true)
        val timeLabel = act.tv("", 15f, p.text, true)
        fun whenButton(iconRes: Int, label: TextView): LinearLayout {
            val b = LinearLayout(act)
            b.gravity = Gravity.CENTER_VERTICAL
            b.setPadding(act.dp(14), act.dp(12), act.dp(14), act.dp(12))
            b.background = act.btnBg(p.chip, act.dp(14))
            b.addView(act.icon(iconRes, 18, p.primary))
            b.addView(label, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = act.dp(8) })
            return b
        }
        val dateBtn = whenButton(R.drawable.ic_calendar, dateLabel)
        val timeBtn = whenButton(R.drawable.ic_clock, timeLabel)
        fun refreshButtons() {
            dateLabel.text = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(cal.time)
            timeLabel.text = SimpleDateFormat("h:mm a", Locale.getDefault()).format(cal.time)
        }
        refreshButtons()
        dateBtn.setOnClickListener {
            val d = DatePickerDialog(
                act,
                DatePickerDialog.OnDateSetListener { _, y, m, day ->
                    cal.set(y, m, day)
                    refreshButtons()
                },
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
            )
            d.datePicker.maxDate = System.currentTimeMillis()
            d.show()
        }
        timeBtn.setOnClickListener {
            TimePickerDialog(
                act,
                TimePickerDialog.OnTimeSetListener { _, h, min ->
                    cal.set(Calendar.HOUR_OF_DAY, h)
                    cal.set(Calendar.MINUTE, min)
                    refreshButtons()
                },
                cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false
            ).show()
        }
        val whenRow = LinearLayout(act)
        whenRow.addView(dateBtn, LinearLayout.LayoutParams(0, WRAP, 1f))
        whenRow.addView(timeBtn, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = act.dp(10) })
        box.addView(whenRow, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = act.dp(14) })

        val builder = AlertDialog.Builder(act)
            .setView(box)
            .setPositiveButton("Save", null)
            .setNegativeButton("Cancel", null)
        if (existing != null) builder.setNeutralButton("Delete", null)
        val dialog = builder.create()
        dialog.window?.setBackgroundDrawable(rounded(p.surface, act.dp(24)))
        dialog.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )
        dialog.show()

        val save = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        save.setTextColor(p.primary)
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(p.subtext)
        save.setOnClickListener {
            val a = amount.text.toString().toDoubleOrNull()
            if (a == null || a <= 0) {
                amount.error = "Enter an amount"
                return@setOnClickListener
            }
            val n = note.text.toString().trim().ifEmpty { "Misc" }.replaceFirstChar { it.uppercase() }
            val cat = Categories.all[selected].name
            if (existing == null) db.add(a, n, cat, cal.timeInMillis)
            else db.update(existing.id, a, n, cat, cal.timeInMillis)
            ExpenseWidget.refresh(act)
            dialog.dismiss()
            onDone()
        }
        if (existing != null) {
            val del = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
            del.setTextColor(0xFFD9534F.toInt())
            del.setOnClickListener {
                AlertDialog.Builder(act)
                    .setMessage("Delete this expense?")
                    .setPositiveButton("Delete") { _, _ ->
                        db.delete(existing.id)
                        ExpenseWidget.refresh(act)
                        dialog.dismiss()
                        onDone()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }
        amount.requestFocus()
    }
}
