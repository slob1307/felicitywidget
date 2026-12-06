package com.example.felicity

import android.content.Context

object Store {
    private fun p(c: Context) = c.getSharedPreferences("battery", Context.MODE_PRIVATE)
    fun host(c: Context): String = p(c).getString("host", "") ?: ""
    fun setHost(c: Context, h: String) = p(c).edit().putString("host", h.trim()).apply()
    fun live(c: Context): Boolean = p(c).getBoolean("live", false)
    fun setLive(c: Context, v: Boolean) = p(c).edit().putBoolean("live", v).apply()
    fun reading(c: Context): Reading? = p(c).getString("reading", null)?.let { Reading.fromJson(it) }
    fun error(c: Context): String = p(c).getString("error", "") ?: ""
    fun save(c: Context, r: Reading?, err: String) {
        val e = p(c).edit()
        if (r != null) e.putString("reading", r.toJson())
        e.putString("error", err).apply()
    }
}
