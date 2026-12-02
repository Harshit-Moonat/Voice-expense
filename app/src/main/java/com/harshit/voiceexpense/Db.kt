package com.harshit.voiceexpense

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.Calendar
import java.util.Locale

class Expense(val id: Long, val amount: Double, val note: String, val category: String, val ts: Long)

private fun indian(n: Long): String {
    val s = n.toString()
    if (s.length <= 3) return s
    val last3 = s.takeLast(3)
    var rest = s.dropLast(3)
    val parts = ArrayList<String>()
    while (rest.length > 2) {
        parts.add(0, rest.takeLast(2))
        rest = rest.dropLast(2)
    }
    if (rest.isNotEmpty()) parts.add(0, rest)
    parts.add(last3)
    return parts.joinToString(",")
}

/** 1250 -> ₹1,250 ; 125000.5 -> ₹1,25,000.50 */
fun money(d: Double): String {
    val whole = d.toLong()
    val frac = Math.round((d - whole) * 100).toInt()
    return "₹" + indian(whole) + if (frac == 0) "" else String.format(Locale.US, ".%02d", frac)
}

/** Short form for tight spaces (widget): 126000 -> ₹1.26 L */
fun moneyCompact(d: Double): String {
    fun t(x: Double) = String.format(Locale.US, "%.2f", x).trimEnd('0').trimEnd('.')
    if (d >= 10000000.0) return "₹" + t(d / 10000000.0) + " Cr"
    if (d >= 100000.0) return "₹" + t(d / 100000.0) + " L"
    return money(d)
}

object Dates {
    fun startOfDay(offsetDays: Int = 0): Long = dayStart(Calendar.getInstance(), offsetDays)

    fun dayStart(c: Calendar, addDays: Int = 0): Long {
        val x = c.clone() as Calendar
        x.set(Calendar.HOUR_OF_DAY, 0); x.set(Calendar.MINUTE, 0)
        x.set(Calendar.SECOND, 0); x.set(Calendar.MILLISECOND, 0)
        x.add(Calendar.DAY_OF_YEAR, addDays)
        return x.timeInMillis
    }

    fun monthStart(c: Calendar, addMonths: Int = 0): Long {
        val x = c.clone() as Calendar
        x.set(Calendar.DAY_OF_MONTH, 1)
        x.set(Calendar.HOUR_OF_DAY, 0); x.set(Calendar.MINUTE, 0)
        x.set(Calendar.SECOND, 0); x.set(Calendar.MILLISECOND, 0)
        x.add(Calendar.MONTH, addMonths)
        return x.timeInMillis
    }
}

class Db(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "expenses.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE expenses(id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "amount REAL NOT NULL, note TEXT NOT NULL, " +
                "category TEXT NOT NULL DEFAULT 'Other', ts INTEGER NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE expenses ADD COLUMN category TEXT NOT NULL DEFAULT 'Other'")
            val updates = ArrayList<Pair<Long, String>>()
            val c = db.rawQuery("SELECT id, note FROM expenses", null)
            c.use {
                while (it.moveToNext()) updates.add(Pair(it.getLong(0), Categories.guess(it.getString(1))))
            }
            for ((id, cat) in updates) {
                db.execSQL("UPDATE expenses SET category=? WHERE id=?", arrayOf<Any>(cat, id))
            }
        }
    }

    fun add(amount: Double, note: String, category: String, ts: Long = System.currentTimeMillis()): Long {
        val v = ContentValues()
        v.put("amount", amount); v.put("note", note); v.put("category", category); v.put("ts", ts)
        return writableDatabase.insert("expenses", null, v)
    }

    fun update(id: Long, amount: Double, note: String, category: String, ts: Long) {
        val v = ContentValues()
        v.put("amount", amount); v.put("note", note); v.put("category", category); v.put("ts", ts)
        writableDatabase.update("expenses", v, "id=?", arrayOf(id.toString()))
    }

    fun delete(id: Long) {
        writableDatabase.delete("expenses", "id=?", arrayOf(id.toString()))
    }

    fun between(from: Long, to: Long): List<Expense> {
        val out = ArrayList<Expense>()
        val c = readableDatabase.rawQuery(
            "SELECT id, amount, note, category, ts FROM expenses WHERE ts>=? AND ts<? ORDER BY ts DESC",
            arrayOf(from.toString(), to.toString())
        )
        c.use {
            while (it.moveToNext()) {
                out.add(Expense(it.getLong(0), it.getDouble(1), it.getString(2), it.getString(3), it.getLong(4)))
            }
        }
        return out
    }

    fun total(from: Long, to: Long): Double {
        val c = readableDatabase.rawQuery(
            "SELECT COALESCE(SUM(amount), 0) FROM expenses WHERE ts>=? AND ts<?",
            arrayOf(from.toString(), to.toString())
        )
        c.use {
            it.moveToFirst()
            return it.getDouble(0)
        }
    }

    fun byCategory(from: Long, to: Long): List<Pair<String, Double>> {
        val out = ArrayList<Pair<String, Double>>()
        val c = readableDatabase.rawQuery(
            "SELECT category, SUM(amount) AS s FROM expenses WHERE ts>=? AND ts<? GROUP BY category ORDER BY s DESC",
            arrayOf(from.toString(), to.toString())
        )
        c.use {
            while (it.moveToNext()) out.add(Pair(it.getString(0), it.getDouble(1)))
        }
        return out
    }

    /** Most recently used distinct items, for quick-pick chips. */
    fun recent(limit: Int): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        val c = readableDatabase.rawQuery(
            "SELECT note, category FROM expenses GROUP BY note ORDER BY MAX(ts) DESC LIMIT $limit", null
        )
        c.use {
            while (it.moveToNext()) out.add(Pair(it.getString(0), it.getString(1)))
        }
        return out
    }
}
