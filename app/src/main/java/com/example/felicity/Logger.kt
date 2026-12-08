package com.example.felicity

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException

/** Read-only: sends only the logger's "get dev real infor" request. */
object Logger {
    private val CMD = "wifilocalMonitor:get dev real infor".toByteArray()

    private fun JSONObject.num(key: String, i: Int, j: Int): Double? {
        val row = optJSONArray(key)?.optJSONArray(i) ?: return null
        return if (j < row.length() && !row.isNull(j)) row.optDouble(j) else null
    }

    fun read(host: String, port: Int = 53970): Reading {
        val buf = ByteArrayOutputStream()
        Socket().use { s ->
            s.connect(InetSocketAddress(host, port), 4000)
            s.soTimeout = 1500
            val out = s.getOutputStream()
            out.write(CMD); out.flush()
            val input = s.getInputStream()
            val tmp = ByteArray(4096)
            try {
                while (true) {
                    val n = input.read(tmp)
                    if (n < 0) break
                    buf.write(tmp, 0, n)
                }
            } catch (e: SocketTimeoutException) { /* reply finished */ }
        }
        val text = buf.toString("UTF-8").trim()
        if (text.isEmpty()) throw IllegalStateException("Logger sent no data")

        // The logger can send several JSON objects back to back; merge them.
        val merged = JSONObject()
        val parts = text.split("}{")
        parts.forEachIndexed { i, p ->
            var piece = p
            if (i < parts.size - 1) piece += "}"
            if (i > 0) piece = "{$piece"
            try {
                val o = JSONObject(piece)
                o.keys().forEach { k -> merged.put(k, o.get(k)) }
            } catch (e: Exception) { /* skip bad piece */ }
        }
        if (merged.length() == 0) throw IllegalStateException("Reply was not valid JSON")

        val socRaw = merged.num("Batsoc", 0, 0) ?: throw IllegalStateException("No charge value in reply")
        if (socRaw == 0.0) throw IllegalStateException("Ignored a zeroed packet")

        val estate = merged.optInt("Estate", -1)
        val state = when (estate) {
            320 -> "Full"; 960 -> "Standby"; 9152 -> "Charging"; 5056 -> "Discharging"
            else -> "State $estate"
        }
        val cellArr = merged.optJSONArray("BatcelList")?.optJSONArray(0)
        val cells = ArrayList<Double>()
        if (cellArr != null) for (i in 0 until cellArr.length()) {
            val v = cellArr.optDouble(i)
            if (v > 0) cells.add(v / 1000.0)
        }
        return Reading(
            soc = socRaw / 100.0,
            volts = merged.num("Batt", 0, 0)?.div(1000.0),
            amps = merged.num("Batt", 1, 0)?.div(10.0),
            tempC = (merged.num("BTemp", 0, 0) ?: merged.num("Temp", 0, 0))?.div(10.0),
            state = state,
            cellMax = if (cells.isNotEmpty()) cells.max() else merged.num("BMaxMin", 0, 0)?.div(1000.0),
            cellMin = if (cells.isNotEmpty()) cells.min() else merged.num("BMaxMin", 0, 1)?.div(1000.0),
            cells = cells,
            fault = merged.optInt("Bfault", 0) > 0,
            warn = merged.optInt("Bwarn", 0) > 0,
            at = System.currentTimeMillis()
        )
    }
}
