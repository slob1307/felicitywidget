package com.example.felicity

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import kotlin.math.abs
import kotlin.math.roundToInt

/** Optional "live mode": reads every 10 s and keeps the widget fresh. Shows a permanent notification. */
class PollService : Service() {
    @Volatile private var running = false
    private var worker: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("live", "Live monitoring", NotificationManager.IMPORTANCE_LOW))
        val first = note("Starting…")
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, first, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, first)

        if (!running) {
            running = true
            worker = Thread {
                while (running) {
                    Poller.pollOnce(this@PollService)
                    nm.notify(1, note(summary()))
                    try { Thread.sleep(10_000) } catch (e: InterruptedException) { break }
                }
            }.also { it.start() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        worker?.interrupt()
        super.onDestroy()
    }

    private fun summary(): String {
        val r = Store.reading(this) ?: return "No data"
        val v = r.volts?.let { " · %.1f V".format(it) } ?: ""
        val e = r.eta(Store.capacity(this), Store.minSoc(this), Store.maxSoc(this))?.let { " · $it" } ?: ""
        return "${r.soc.roundToInt()}%$v$e"
    }

    private fun note(text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(this, "live")
            .setSmallIcon(R.drawable.ic_battery)
            .setContentTitle("Felicity battery")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(open)
            .build()
    }
}
