package com.harshit.voiceexpense

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.util.TypedValue
import android.widget.RemoteViews

class ExpenseWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        try {
            for (id in appWidgetIds) manager.updateAppWidget(id, build(context))
        } catch (e: Exception) {
            Log.e("VoiceExpenses", "widget update failed", e)
        }
    }

    companion object {
        private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        private fun openApp(ctx: Context, extra: String): Intent =
            Intent(ctx, MainActivity::class.java)
                .putExtra(extra, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        fun build(ctx: Context): RemoteViews {
            val total = Db(ctx).total(Dates.startOfDay(0), Dates.startOfDay(1))
            val rv = RemoteViews(ctx.packageName, R.layout.widget)
            rv.setTextViewText(R.id.w_label, "Today")
            val text = moneyCompact(total)
            rv.setTextViewText(R.id.w_total, text)
            // Longer amounts get a smaller font so they stay on one line.
            val size = when {
                text.length <= 6 -> 22f
                text.length == 7 -> 20f
                text.length == 8 -> 18f
                else -> 16f
            }
            rv.setTextViewTextSize(R.id.w_total, TypedValue.COMPLEX_UNIT_SP, size)

            // Mic circle / empty areas: speak an expense.
            val voice = PendingIntent.getActivity(ctx, 0, Intent(ctx, VoiceActivity::class.java), FLAGS)
            rv.setOnClickPendingIntent(R.id.w_root, voice)

            // + : open the app with the add form.
            val add = PendingIntent.getActivity(ctx, 1, openApp(ctx, "open_add"), FLAGS)
            rv.setOnClickPendingIntent(R.id.w_add, add)

            // Middle (Today + amount): open the app on today's list to review / fix entries.
            val today = PendingIntent.getActivity(ctx, 2, openApp(ctx, "open_today"), FLAGS)
            rv.setOnClickPendingIntent(R.id.w_center, today)
            return rv
        }

        fun refresh(ctx: Context) {
            try {
                val m = AppWidgetManager.getInstance(ctx)
                val ids = m.getAppWidgetIds(ComponentName(ctx, ExpenseWidget::class.java))
                for (id in ids) m.updateAppWidget(id, build(ctx))
            } catch (e: Exception) {
                Log.e("VoiceExpenses", "widget refresh failed", e)
            }
        }
    }
}
