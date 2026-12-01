package com.harshit.voiceexpense

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.Calendar
import java.util.Locale

data class Expense(val id: Long, val amount: Double, val note: String, val ts: Long)

fun money(d: Double): String =
    "₹" + if (d % 1.0 == 0.0) d.toLong().toString() else String.format(Locale.US, "%.2f", d)

object Dates {
    fun startOfDay(offsetDays: Int = 0): Long {
        val c = Calendar.getInstance()
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        c.add(Calendar.DAY_OF_YEAR, offsetDays)
        return c.timeInMillis
    }

    fun startOfMonth(offsetMonths: Int = 0): Long {
        val c = Calendar.getInstance()
        c.set(Calendar.DAY_OF_MONTH, 1)
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        c.add(Calendar.MONTH, offsetMonths)
        return c.timeInMillis
    }
}

class Db(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "expenses.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE expenses(id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "amount REAL NOT NULL, note TEXT NOT NULL, ts INTEGER NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun add(amount: Double, note: String, ts: Long = System.currentTimeMillis()): Long {
        val v = ContentValues()
        v.put("amount", amount); v.put("note", note); v.put("ts", ts)
        return writableDatabase.insert("expenses", null, v)
    }

    fun delete(id: Long) {
        writableDatabase.delete("expenses", "id=?", arrayOf(id.toString()))
    }

    fun between(from: Long, to: Long): List<Expense> {
        val out = ArrayList<Expense>()
        val c = readableDatabase.rawQuery(
            "SELECT id, amount, note, ts FROM expenses WHERE ts>=? AND ts<? ORDER BY ts DESC",
            arrayOf(from.toString(), to.toString())
        )
        c.use {
            while (it.moveToNext()) out.add(Expense(it.getLong(0), it.getDouble(1), it.getString(2), it.getLong(3)))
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
}
