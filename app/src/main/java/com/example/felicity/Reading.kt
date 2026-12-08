package com.example.felicity

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

data class Reading(
    val soc: Double, val volts: Double?, val amps: Double?, val tempC: Double?, val state: String,
    val cellMax: Double?, val cellMin: Double?, val cells: List<Double>,
    val fault: Boolean, val warn: Boolean, val at: Long
) {
    /** Positive = charging, negative = discharging. */
    val powerW: Double? get() = if (volts != null && amps != null) volts * amps else null

    /** Gap between the highest and lowest cell, in millivolts. */
    val spreadMv: Int? get() {
        val lo = cellMin ?: return null
        val hi = cellMax ?: return null
        return ((hi - lo) * 1000).roundToInt()
    }

    /** "~2 h 5 min to full" / "~40 min to empty", counted to the usable limits; null when idle or >48 h away. */
    fun eta(capKwh: Double, minSoc: Double, maxSoc: Double): String? {
        val p = powerW ?: return null
        val hours = when {
            p > 10 && soc < maxSoc - 0.5 -> (maxSoc - soc) / 100 * capKwh * 1000 / p
            p < -10 && soc > minSoc + 0.5 -> (soc - minSoc) / 100 * capKwh * 1000 / -p
            else -> return null
        }
        if (hours > 48) return null
        var m = (hours * 60).roundToInt()
        if (m >= 60) m = (m / 5.0).roundToInt() * 5
        val t = if (m >= 60) "${m / 60} h" + (if (m % 60 != 0) " ${m % 60} min" else "") else "$m min"
        return "~$t " + (if (p > 0) "to full" else "to empty")
    }

    fun toJson(): String = JSONObject().apply {
        put("soc", soc); put("volts", volts ?: JSONObject.NULL); put("amps", amps ?: JSONObject.NULL)
        put("tempC", tempC ?: JSONObject.NULL); put("state", state)
        put("cellMax", cellMax ?: JSONObject.NULL); put("cellMin", cellMin ?: JSONObject.NULL)
        put("cells", JSONArray(cells)); put("fault", fault); put("warn", warn); put("at", at)
    }.toString()

    companion object {
        fun fromJson(s: String): Reading? = try {
            val o = JSONObject(s)
            fun d(k: String): Double? = if (o.isNull(k)) null else o.getDouble(k)
            val arr = o.optJSONArray("cells")
            val cells = ArrayList<Double>()
            if (arr != null) for (i in 0 until arr.length()) cells.add(arr.getDouble(i))
            Reading(o.getDouble("soc"), d("volts"), d("amps"), d("tempC"), o.getString("state"),
                d("cellMax"), d("cellMin"), cells, o.getBoolean("fault"), o.getBoolean("warn"), o.getLong("at"))
        } catch (e: Exception) { null }
    }
}
