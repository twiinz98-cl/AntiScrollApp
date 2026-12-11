package com.antiscroll.app

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var serviceBadge: TextView
    private lateinit var limitLabel: TextView
    private lateinit var cooldownLabel: TextView
    private lateinit var windowLabel: TextView
    private lateinit var telemetryText: TextView
    private lateinit var enableSwitch: Switch

    private fun getPrefs() = getSharedPreferences("antiscroll_config", Context.MODE_PRIVATE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getPrefs()

        val scrollContainer = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#111111"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 64)
        }

        val title = TextView(this).apply {
            text = "AntiScroll · Ajuste Fino"
            textSize = 22f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 16)
        }

        serviceBadge = TextView(this).apply {
            textSize = 14f
            setPadding(24, 16, 24, 16)
        }

        enableSwitch = Switch(this).apply {
            text = "Protección activa"
            textSize = 16f
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("enabled", true)
            setPadding(0, 28, 0, 20)
            setOnCheckedChangeListener { _, isChecked ->
                prefs.edit().putBoolean("enabled", isChecked).apply()
            }
        }

        val savedMax = prefs.getInt("max_scrolls", 5).coerceIn(2, 30)
        limitLabel = TextView(this).apply {
            text = "Límite de scrolls seguidos: $savedMax"
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(0, 12, 0, 6)
        }

        val limitSeek = SeekBar(this).apply {
            max = 28
            progress = savedMax - 2
            setPadding(0, 4, 0, 24)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                    val realLimit = value + 2
                    limitLabel.text = "Límite de scrolls seguidos: $realLimit"
                    prefs.edit().putInt("max_scrolls", realLimit).apply()
                    refreshDashboard()
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        val savedCooldown = prefs.getLong("cooldown_ms", 650L).coerceIn(250L, 2_000L)
        cooldownLabel = TextView(this).apply {
            text = "Enfriamiento entre scrolls: ${savedCooldown} ms"
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(0, 8, 0, 6)
        }

        val cooldownSeek = SeekBar(this).apply {
            max = 35
            progress = ((savedCooldown - 250L) / 50L).toInt()
            setPadding(0, 4, 0, 24)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                    val ms = 250L + (value * 50L)
                    cooldownLabel.text = "Enfriamiento entre scrolls: $ms ms"
                    prefs.edit().putLong("cooldown_ms", ms).apply()
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        val savedWindowSec = (prefs.getLong("reset_window_ms", 120_000L) / 1_000L).coerceIn(15L, 600L)
        windowLabel = TextView(this).apply {
            text = "Ventana de inactividad (reseteo): ${savedWindowSec} s"
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(0, 8, 0, 6)
        }

        val windowSeek = SeekBar(this).apply {
            max = 117
            progress = ((savedWindowSec - 15L) / 5L).toInt()
            setPadding(0, 4, 0, 28)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                    val secs = 15L + (value * 5L)
                    windowLabel.text = "Ventana de inactividad (reseteo): ${secs} s"
                    prefs.edit().putLong("reset_window_ms", secs * 1_000L).apply()
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        val btnAccessibility = Button(this).apply {
            text = "1. ACTIVAR EN ACCESIBILIDAD"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val btnAppInfo = Button(this).apply {
            text = "2. BATERÍA Y PERMISOS DE LA APP"
            setOnClickListener {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", packageName, null)
                }
                startActivity(intent)
            }
        }

        val btnResetStats = Button(this).apply {
            text = "REINICIAR CONTADORES"
            setOnClickListener {
                prefs.edit()
                    .putBoolean("reset_requested", true)
                    .putInt("current_count", 0)
                    .putInt("total_blocks", 0)
                    .putInt("total_prompts", 0)
                    .putInt("total_cancels", 0)
                    .putString("last_status", "Reinicio solicitado")
                    .putLong("last_ts", System.currentTimeMillis())
                    .apply()
                refreshDashboard()
            }
        }

        telemetryText = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#CCCCCC"))
            setPadding(0, 28, 0, 0)
        }

        root.addView(title)
        root.addView(serviceBadge)
        root.addView(enableSwitch)
        root.addView(limitLabel)
        root.addView(limitSeek)
        root.addView(cooldownLabel)
        root.addView(cooldownSeek)
        root.addView(windowLabel)
        root.addView(windowSeek)
        root.addView(btnAccessibility)
        root.addView(btnAppInfo)
        root.addView(btnResetStats)
        root.addView(telemetryText)

        scrollContainer.addView(root)
        setContentView(scrollContainer)
    }

    override fun onResume() {
        super.onResume()
        refreshDashboard()
    }

    private fun isServiceReallyRunning(): Boolean {
        val am = getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabledServices = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        return enabledServices.any {
            it.resolveInfo.serviceInfo.packageName == packageName &&
                it.resolveInfo.serviceInfo.name == ScrollBlockerService::class.java.name
        }
    }

    private fun refreshDashboard() {
        val running = isServiceReallyRunning()
        if (running) {
            serviceBadge.text = "SERVICIO DE ACCESIBILIDAD: CONECTADO"
            serviceBadge.setTextColor(Color.parseColor("#4ADE80"))
            serviceBadge.setBackgroundColor(Color.parseColor("#14532D"))
        } else {
            serviceBadge.text = "SERVICIO DE ACCESIBILIDAD: DESCONECTADO"
            serviceBadge.setTextColor(Color.parseColor("#FCA5A5"))
            serviceBadge.setBackgroundColor(Color.parseColor("#7F1D1D"))
        }

        val prefs = getPrefs()
        val maxScrolls = prefs.getInt("max_scrolls", 5)
        val lastStatus = prefs.getString("last_status", "Sin actividad registrada")
        val lastMethod = prefs.getString("last_cut_method", "N/A")
        val count = prefs.getInt("current_count", 0)
        val blocks = prefs.getInt("total_blocks", 0)
        val prompts = prefs.getInt("total_prompts", 0)
        val cancels = prefs.getInt("total_cancels", 0)
        val ts = prefs.getLong("last_ts", 0L)
        val timeStr = if (ts > 0L) SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(ts)) else "--:--:--"

        telemetryText.text = "Estado ($timeStr): $lastStatus\n" +
            "Conteo actual: $count/$maxScrolls · Pausas: $prompts · Cancelaciones: $cancels · Cortes: $blocks · Método: $lastMethod"
    }
}