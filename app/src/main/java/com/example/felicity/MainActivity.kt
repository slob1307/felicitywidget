package com.example.felicity

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private val ui = Handler(Looper.getMainLooper())
    private var loop: Thread? = null
    @Volatile private var visible = false
    private lateinit var socView: TextView
    private lateinit var stateView: TextView
    private lateinit var detailView: TextView
    private lateinit var statusView: TextView

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    private fun text(size: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.setTypeface(t.typeface, Typeface.BOLD)
        return t
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)

        val bg = getColor(R.color.bg); val ink = getColor(R.color.ink)
        val mute = getColor(R.color.mute); val warn = getColor(R.color.warn)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(24), dp(32), dp(24), dp(32))
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(bg)
        scroll.addView(root)
        setContentView(scroll)

        root.addView(text(20f, ink, true).also { it.text = "Felicity battery" })
        socView = text(60f, ink, true); root.addView(socView)
        stateView = text(18f, ink, true); root.addView(stateView)
        detailView = text(15f, mute); detailView.typeface = Typeface.MONOSPACE; detailView.setPadding(0, dp(12), 0, 0); root.addView(detailView)
        statusView = text(14f, warn, true); statusView.setPadding(0, dp(8), 0, 0); root.addView(statusView)

        val label = text(14f, mute); label.text = "Logger address"; label.setPadding(0, dp(28), 0, 0)
        root.addView(label)
        val hostField = EditText(this)
        hostField.setText(Store.host(this))
        hostField.setTextColor(ink)
        hostField.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        hostField.setSingleLine()
        root.addView(hostField)

        val capLabel = text(14f, mute); capLabel.text = "Battery size (kWh)"; capLabel.setPadding(0, dp(12), 0, 0)
        root.addView(capLabel)
        val capField = EditText(this)
        capField.setText(Store.capacity(this).toString())
        capField.setTextColor(ink)
        capField.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        capField.setSingleLine()
        root.addView(capField)

        val loLabel = text(14f, mute); loLabel.text = "Discharging stops at (%)"; loLabel.setPadding(0, dp(12), 0, 0)
        root.addView(loLabel)
        val loField = EditText(this)
        loField.setText(Store.minSoc(this).toString())
        loField.setTextColor(ink)
        loField.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        loField.setSingleLine()
        root.addView(loField)
        val hiLabel = text(14f, mute); hiLabel.text = "Charging stops at (%)"; hiLabel.setPadding(0, dp(12), 0, 0)
        root.addView(hiLabel)
        val hiField = EditText(this)
        hiField.setText(Store.maxSoc(this).toString())
        hiField.setTextColor(ink)
        hiField.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        hiField.setSingleLine()
        root.addView(hiField)

        val save = Button(this)
        save.text = "Save"
        save.setOnClickListener {
            Store.setHost(this@MainActivity, hostField.text.toString())
            val lo = loField.text.toString().toDoubleOrNull()
            val hi = hiField.text.toString().toDoubleOrNull()
            if (lo != null && hi != null && lo >= 0 && hi <= 100 && lo < hi) Store.setLimits(this@MainActivity, lo, hi)
            capField.text.toString().toDoubleOrNull()?.let { if (it > 0) Store.setCapacity(this@MainActivity, it) }
            Thread { Poller.pollOnce(applicationContext); ui.post { render() } }.start()
        }
        root.addView(save)

        val live = Switch(this)
        live.text = "Live updates (every 10 s)"
        live.setTextColor(ink)
        live.isChecked = Store.live(this)
        live.setPadding(0, dp(16), 0, dp(4))
        live.setOnCheckedChangeListener { _, on ->
            Store.setLive(this@MainActivity, on)
            val i = Intent(this@MainActivity, PollService::class.java)
            if (on) startForegroundService(i) else stopService(i)
        }
        root.addView(live)

        val hint = text(13f, mute)
        hint.text = "Live mode keeps the widget current but shows a permanent notification. " +
            "Without it the widget refreshes about every 30 minutes."
        root.addView(hint)

        val batt = Button(this)
        batt.text = "Allow background running"
        batt.setOnClickListener { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        root.addView(batt)

        val how = text(13f, mute)
        how.text = "Add the widget: long-press the home screen, then Widgets, then Felicity Battery."
        how.setPadding(0, dp(12), 0, 0)
        root.addView(how)
        render()
    }

    override fun onResume() {
        super.onResume()
        visible = true
        render()
        loop = Thread {
            while (visible) {
                Poller.pollOnce(applicationContext)
                ui.post { render() }
                try { Thread.sleep(5000) } catch (e: InterruptedException) { break }
            }
        }.also { it.start() }
    }

    override fun onPause() {
        visible = false
        loop?.interrupt()
        super.onPause()
    }

    private fun render() {
        val r = Store.reading(this)
        val err = Store.error(this)
        if (r == null) {
            socView.text = "–"; stateView.text = "No data yet"; detailView.text = ""
        } else {
            socView.text = "${r.soc.roundToInt()}%"
            stateView.text = r.state
            detailView.text = buildString {
                r.eta(Store.capacity(this@MainActivity), Store.minSoc(this@MainActivity), Store.maxSoc(this@MainActivity))?.let { append(it + "\n") }
                r.volts?.let { append("Voltage: %.2f V\n".format(it)) }
                r.spreadMv?.let { append("Cell spread: $it mV\n") }
                if (r.cells.isNotEmpty()) {
                    append("\nCells (V)\n")
                    r.cells.chunked(4).forEach { row -> append(row.joinToString("  ") { "%.3f".format(it) } + "\n") }
                }
                if (r.fault) append("\nBattery fault reported") else if (r.warn) append("\nBattery warning reported")
            }.trim()
        }
        statusView.text = if (err.isEmpty()) "" else "Can't reach the logger. $err"
        statusView.visibility = if (err.isEmpty()) View.GONE else View.VISIBLE
    }
}
