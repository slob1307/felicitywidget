package com.example.felicity

import android.content.Context

object Poller {
    /** Synchronized: the logger usually accepts only one connection at a time. */
    @Synchronized
    fun pollOnce(ctx: Context) {
        val app = ctx.applicationContext
        try {
            val host = Store.host(app)
            if (host.isBlank()) throw IllegalStateException("Enter the logger address in the app")
            Store.save(app, Logger.read(host), "")
        } catch (e: Exception) {
            Store.save(app, null, e.javaClass.simpleName + ": " + (e.message ?: ""))
        }
        BatteryWidget.updateAll(app)
    }
}
