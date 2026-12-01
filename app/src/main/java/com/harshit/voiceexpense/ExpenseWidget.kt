package com.harshit.voiceexpense

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class ExpenseWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) manager.updateAppWidget(id, build(context))
    }

    companion object {
        private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        fun build(ctx: Context): RemoteViews {
            val total = Db(ctx).total(Dates.startOfDay(0), Dates.startOfDay(1))
            val rv = RemoteViews(ctx.packageName, R.layout.widget)
            rv.setTextViewText(R.id.w_label, "Today")
            rv.setTextViewText(R.id.w_total, money(total))

            // Tap anywhere on the widget: speak an expense.
            val voice = PendingIntent.getActivity(ctx, 0, Intent(ctx, VoiceActivity::class.java), FLAGS)
            rv.setOnClickPendingIntent(R.id.w_root, voice)

            // Tap the +: open the app with the add form.
            val addIntent = Intent(ctx, MainActivity::class.java).putExtra("open_add", true)
            val add = PendingIntent.getActivity(ctx, 1, addIntent, FLAGS)
            rv.setOnClickPendingIntent(R.id.w_add, add)
            return rv
        }

        fun refresh(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            val ids = m.getAppWidgetIds(ComponentName(ctx, ExpenseWidget::class.java))
            for (id in ids) m.updateAppWidget(id, build(ctx))
        }
    }
}
