package com.example.felicity

import org.json.JSONObject

data class Reading(
    val soc: Double, val volts: Double?, val amps: Double?, val tempC: Double?, val state: String,
    val cellMax: Double?, val cellMin: Double?, val fault: Boolean, val warn: Boolean, val at: Long
) {
    /** Positive = charging, negative = discharging (same assumption as the script; verify on your unit). */
    val powerW: Double? get() = if (volts != null && amps != null) volts * amps else null

    fun toJson(): String = JSONObject().apply {
        put("soc", soc); put("volts", volts ?: JSONObject.NULL); put("amps", amps ?: JSONObject.NULL)
        put("tempC", tempC ?: JSONObject.NULL); put("state", state)
        put("cellMax", cellMax ?: JSONObject.NULL); put("cellMin", cellMin ?: JSONObject.NULL)
        put("fault", fault); put("warn", warn); put("at", at)
    }.toString()

    companion object {
        fun fromJson(s: String): Reading? = try {
            val o = JSONObject(s)
            fun d(k: String): Double? = if (o.isNull(k)) null else o.getDouble(k)
            Reading(o.getDouble("soc"), d("volts"), d("amps"), d("tempC"), o.getString("state"),
                d("cellMax"), d("cellMin"), o.getBoolean("fault"), o.getBoolean("warn"), o.getLong("at"))
        } catch (e: Exception) { null }
    }
}
