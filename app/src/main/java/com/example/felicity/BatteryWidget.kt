package com.example.felicity

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.roundToInt

class BatteryWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        updateAll(context)                       // show cached values straight away
        val pending = goAsync()
        thread {
            try { Poller.pollOnce(context) } finally { pending.finish() }
        }
    }

    companion object {
        fun updateAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, BatteryWidget::class.java))
            if (ids.isEmpty()) return
            val views = build(ctx)
            ids.forEach { mgr.updateAppWidget(it, views) }
        }

        private fun build(ctx: Context): RemoteViews {
            val v = RemoteViews(ctx.packageName, R.layout.widget)
            val r = Store.reading(ctx)
            val err = Store.error(ctx)
            if (r == null) {
                v.setTextViewText(R.id.soc, "–")
                v.setTextViewText(R.id.line, if (err.isEmpty()) "Waiting for data" else "No data")
                v.setTextViewText(R.id.stamp, err)
                v.setProgressBar(R.id.bar, 100, 0, false)
            } else {
                v.setTextViewText(R.id.soc, "${r.soc.roundToInt()}%")
                val p = r.powerW
                val power = if (p == null) "" else " · ${abs(p).roundToInt()} W"
                v.setTextViewText(R.id.line, r.state + power)
                val ageSec = (System.currentTimeMillis() - r.at) / 1000
                val t = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(r.at))
                v.setTextViewText(R.id.stamp, if (err.isNotEmpty() || ageSec > 180) "Offline · last $t" else "Updated $t")
                v.setProgressBar(R.id.bar, 100, r.soc.roundToInt(), false)
            }
            val open = PendingIntent.getActivity(
                ctx, 0, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            v.setOnClickPendingIntent(R.id.root, open)
            return v
        }
    }
}
