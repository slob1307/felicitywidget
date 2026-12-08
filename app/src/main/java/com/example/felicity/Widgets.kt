package com.example.felicity

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.roundToInt

/** Draws both home-screen widgets: 2x2 (BatteryWidget) and wide strip (BatteryStripWidget). */
object Widgets {
    fun refresh(ctx: Context, pending: BroadcastReceiver.PendingResult) {
        updateAll(ctx)  // show cached values straight away
        thread {
            try { Poller.pollOnce(ctx) } finally { pending.finish() }
        }
    }

    fun updateAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        push(ctx, mgr, BatteryWidget::class.java) { square(ctx) }
        push(ctx, mgr, BatteryStripWidget::class.java) { strip(ctx) }
    }

    private fun push(ctx: Context, mgr: AppWidgetManager, cls: Class<*>, build: () -> RemoteViews) {
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, cls))
        if (ids.isEmpty()) return
        val views = build()
        ids.forEach { mgr.updateAppWidget(it, views) }
    }

    private fun open(ctx: Context) = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun clock(r: Reading) = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(r.at))
    private fun offline(ctx: Context, r: Reading) =
        Store.error(ctx).isNotEmpty() || System.currentTimeMillis() - r.at > 180_000

    private fun eta(ctx: Context, r: Reading) = r.eta(Store.capacity(ctx), Store.minSoc(ctx), Store.maxSoc(ctx))
    private fun volts(r: Reading) = r.volts?.let { "%.1f V".format(it) } ?: ""
    private fun timeLine(ctx: Context, r: Reading) =
        if (offline(ctx, r)) "Offline · last ${clock(r)}" else (eta(ctx, r) ?: "Idle")

    private fun square(ctx: Context): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.widget)
        val r = Store.reading(ctx)
        if (r == null) {
            v.setTextViewText(R.id.soc, "–")
            v.setTextViewText(R.id.line, "No data")
            v.setTextViewText(R.id.stamp, Store.error(ctx))
            v.setProgressBar(R.id.bar, 100, 0, false)
        } else {
            v.setTextViewText(R.id.soc, "${r.soc.roundToInt()}%")
            v.setTextViewText(R.id.line, volts(r))
            v.setTextViewText(R.id.stamp, timeLine(ctx, r))
            v.setProgressBar(R.id.bar, 100, r.soc.roundToInt(), false)
        }
        v.setOnClickPendingIntent(R.id.root, open(ctx))
        return v
    }

    private fun strip(ctx: Context): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.widget_strip)
        val r = Store.reading(ctx)
        if (r == null) {
            v.setTextViewText(R.id.s_soc, "–")
            v.setTextViewText(R.id.s_line, "No data")
            v.setTextViewText(R.id.s_line2, Store.error(ctx))
        } else {
            v.setTextViewText(R.id.s_soc, "${r.soc.roundToInt()}%")
            v.setTextViewText(R.id.s_line, volts(r))
            v.setTextViewText(R.id.s_line2, timeLine(ctx, r))
        }
        v.setOnClickPendingIntent(R.id.s_root, open(ctx))
        return v
    }
}
