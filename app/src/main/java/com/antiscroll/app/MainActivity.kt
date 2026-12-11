package com.antiscroll.app

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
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

    private val prefsName = "antiscroll_config"
    private val refreshIntervalMs = 10_000L

    private val refreshHandler = Handler(Looper.getMainLooper())
    private var isScreenActive = false

    private val autoRefreshRunnable = object : Runnable {
        override fun run() {
            if (!isScreenActive || isFinishing || isDestroyed) return
            refreshUi()
            refreshHandler.removeCallbacks(this)
            refreshHandler.postDelayed(this, refreshIntervalMs)
        }
    }

    private lateinit var tvServiceState: TextView
    private lateinit var tvPermissionsHint: TextView
    private lateinit var tvStatsSummary: TextView
    private lateinit var tvAutoRefreshNote: TextView
    private lateinit var tvMaxScrollsLabel: TextView
    private lateinit var tvCooldownLabel: TextView
    private lateinit var tvResetWindowLabel: TextView

    private lateinit var switchEnabled: Switch
    private lateinit var seekMaxScrolls: SeekBar
    private lateinit var seekCooldown: SeekBar
    private lateinit var seekResetWindow: SeekBar

    private lateinit var btnStepBattery: Button
    private lateinit var btnStepAccessibility: Button
    private lateinit var btnResetStats: Button

    private fun getPrefs(): SharedPreferences =
        getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scrollView = ScrollView(this).apply {
            setPadding(36, 36, 36, 48)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val tvTitle = TextView(this).apply {
            text = "AntiScroll"
            textSize = 24f
            setPadding(0, 0, 0, 8)
        }

        tvServiceState = TextView(this).apply {
            textSize = 14f
            setPadding(0, 0, 0, 12)
        }

        switchEnabled = Switch(this).apply {
            text = "Protección activa"
            textSize = 16f
            setPadding(0, 12, 0, 20)
            isChecked = getPrefs().getBoolean("enabled", true)
            setOnCheckedChangeListener { _, isChecked ->
                getPrefs().edit().putBoolean("enabled", isChecked).apply()
                refreshUi()
            }
        }

        val tvStepsHeading = TextView(this).apply {
            text = "Pasos iniciales (MIUI / HyperOS)"
            textSize = 17f
            setPadding(0, 8, 0, 6)
        }

        tvPermissionsHint = TextView(this).apply {
            text = "1. Primero toca \"Batería y ajustes restringidos\" para dejar la app sin restricciones y habilitar ajustes restringidos si el sistema lo pide.\n" +
                "2. Después toca \"Acceso a accesibilidad\" y activa AntiScroll."
            textSize = 13f
            setPadding(0, 0, 0, 14)
        }

        btnStepBattery = Button(this).apply {
            text = "1. Batería y ajustes restringidos"
            setOnClickListener {
                openBatteryAndAppSettings()
            }
        }

        btnStepAccessibility = Button(this).apply {
            text = "2. Acceso a accesibilidad"
            setOnClickListener {
                openAccessibilitySettings()
            }
        }

        val tvConfigHeading = TextView(this).apply {
            text = "Ajustes de deslizamiento"
            textSize = 17f
            setPadding(0, 24, 0, 10)
        }

        val initialMaxScrolls = getPrefs().getInt("max_scrolls", 5).coerceIn(2, 30)
        tvMaxScrollsLabel = TextView(this).apply {
            textSize = 14f
            setPadding(0, 8, 0, 4)
        }
        seekMaxScrolls = SeekBar(this).apply {
            max = 28 // rango 2..30
            progress = initialMaxScrolls - 2
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val value = (progress + 2).coerceIn(2, 30)
                    tvMaxScrollsLabel.text = "Límite de deslizamientos: $value"
                    getPrefs().edit().putInt("max_scrolls", value).apply()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }

        val initialCooldownMs = getPrefs().getLong("cooldown_ms", 650L).coerceIn(250L, 2_000L)
        tvCooldownLabel = TextView(this).apply {
            textSize = 14f
            setPadding(0, 16, 0, 4)
        }
        seekCooldown = SeekBar(this).apply {
            max = 35 // pasos de 50 ms: 250 ms .. 2000 ms
            progress = ((initialCooldownMs - 250L) / 50L).toInt().coerceIn(0, 35)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val ms = (250L + progress * 50L).coerceIn(250L, 2_000L)
                    tvCooldownLabel.text = "Intervalo mínimo entre conteos: $ms ms"
                    getPrefs().edit().putLong("cooldown_ms", ms).apply()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }

        val initialResetWindowMs = getPrefs().getLong("reset_window_ms", 120_000L).coerceIn(15_000L, 600_000L)
        tvResetWindowLabel = TextView(this).apply {
            textSize = 14f
            setPadding(0, 16, 0, 4)
        }
        seekResetWindow = SeekBar(this).apply {
            max = 39 // pasos de 15 s: 15 s .. 600 s
            progress = (((initialResetWindowMs / 1_000L) - 15L) / 15L).toInt().coerceIn(0, 39)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val seconds = (15L + progress * 15L).coerceIn(15L, 600L)
                    tvResetWindowLabel.text = "Reinicio de racha por inactividad: ${seconds}s"
                    getPrefs().edit().putLong("reset_window_ms", seconds * 1_000L).apply()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }

        val tvStatsHeading = TextView(this).apply {
            text = "Estadísticas"
            textSize = 17f
            setPadding(0, 24, 0, 6)
        }

        tvAutoRefreshNote = TextView(this).apply {
            text = "Las estadísticas se actualizan automáticamente cada 10 segundos."
            textSize = 12f
            setPadding(0, 0, 0, 10)
        }

        tvStatsSummary = TextView(this).apply {
            textSize = 13f
            setPadding(0, 0, 0, 14)
        }

        btnResetStats = Button(this).apply {
            text = "Reiniciar estadísticas"
            setOnClickListener {
                resetStatistics()
            }
        }

        root.addView(tvTitle)
        root.addView(tvServiceState)
        root.addView(switchEnabled)
        root.addView(tvStepsHeading)
        root.addView(tvPermissionsHint)
        root.addView(btnStepBattery)
        root.addView(btnStepAccessibility)
        root.addView(tvConfigHeading)
        root.addView(tvMaxScrollsLabel)
        root.addView(seekMaxScrolls)
        root.addView(tvCooldownLabel)
        root.addView(seekCooldown)
        root.addView(tvResetWindowLabel)
        root.addView(seekResetWindow)
        root.addView(tvStatsHeading)
        root.addView(tvAutoRefreshNote)
        root.addView(tvStatsSummary)
        root.addView(btnResetStats)

        scrollView.addView(root)
        setContentView(scrollView)

        val maxVal = (seekMaxScrolls.progress + 2).coerceIn(2, 30)
        val cdVal = (250L + seekCooldown.progress * 50L).coerceIn(250L, 2_000L)
        val rwVal = (15L + seekResetWindow.progress * 15L).coerceIn(15L, 600L)
        tvMaxScrollsLabel.text = "Límite de deslizamientos: $maxVal"
        tvCooldownLabel.text = "Intervalo mínimo entre conteos: $cdVal ms"
        tvResetWindowLabel.text = "Reinicio de racha por inactividad: ${rwVal}s"

        refreshUi()
    }

    override fun onStart() {
        super.onStart()
        isScreenActive = true
        refreshUi()
        startAutoRefresh()
    }

    override fun onResume() {
        super.onResume()
        isScreenActive = true
        refreshUi()
        startAutoRefresh()
    }

    override fun onPause() {
        isScreenActive = false
        stopAutoRefresh()
        super.onPause()
    }

    override fun onStop() {
        isScreenActive = false
        stopAutoRefresh()
        super.onStop()
    }

    override fun onDestroy() {
        isScreenActive = false
        stopAutoRefresh()
        super.onDestroy()
    }

    private fun startAutoRefresh() {
        refreshHandler.removeCallbacks(autoRefreshRunnable)
        refreshHandler.postDelayed(autoRefreshRunnable, refreshIntervalMs)
    }

    private fun stopAutoRefresh() {
        refreshHandler.removeCallbacks(autoRefreshRunnable)
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val am = getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager ?: return false
        val enabledServices = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        return enabledServices.any { info ->
            info.resolveInfo?.serviceInfo?.packageName == packageName &&
                info.resolveInfo?.serviceInfo?.name == ScrollBlockerService::class.java.name
        }
    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(packageName)
    }

    private fun openBatteryAndAppSettings() {
        try {
            if (!isIgnoringBatteryOptimizations()) {
                val ignoreBatteryIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(ignoreBatteryIntent)
                return
            }
        } catch (_: Exception) {
        }

        try {
            val detailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(detailsIntent)
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun openAccessibilitySettings() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun resetStatistics() {
        val now = System.currentTimeMillis()
        getPrefs().edit()
            .putBoolean("reset_requested", true)
            .putInt("current_count", 0)
            .putInt("total_blocks", 0)
            .putInt("total_prompts", 0)
            .putInt("total_cancels", 0)
            .putString("last_status", "Estadísticas reiniciadas")
            .putLong("last_ts", now)
            .apply()
        refreshUi()
    }

    private fun formatTimestamp(ts: Long): String {
        if (ts <= 0L) return "Sin registro"
        val formatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        return formatter.format(Date(ts))
    }

    private fun refreshUi() {
        val prefs = getPrefs()
        val enabled = prefs.getBoolean("enabled", true)
        val a11yOk = isAccessibilityServiceEnabled()
        val batteryOk = isIgnoringBatteryOptimizations()

        if (switchEnabled.isChecked != enabled) {
            switchEnabled.isChecked = enabled
        }

        val statusText = when {
            !a11yOk && !batteryOk -> "Estado: Falta batería/ajustes restringidos y accesibilidad"
            !a11yOk -> "Estado: Accesibilidad desactivada"
            !enabled -> "Estado: Protección pausada"
            else -> "Estado: Activo y monitoreando"
        }
        tvServiceState.text = statusText

        btnStepBattery.text = if (batteryOk) {
            "1. Batería y ajustes restringidos (revisado)"
        } else {
            "1. Batería y ajustes restringidos (hacer primero)"
        }

        btnStepAccessibility.text = if (a11yOk) {
            "2. Acceso a accesibilidad (activo)"
        } else {
            "2. Acceso a accesibilidad (activar después)"
        }

        val currentCount = prefs.getInt("current_count", 0)
        val totalPrompts = prefs.getInt("total_prompts", 0)
        val totalCancels = prefs.getInt("total_cancels", 0)
        val totalBlocks = prefs.getInt("total_blocks", 0)
        val lastStatus = prefs.getString("last_status", "Sin actividad aún") ?: "Sin actividad aún"
        val lastTs = formatTimestamp(prefs.getLong("last_ts", 0L))
        val checkedAt = formatTimestamp(System.currentTimeMillis())

        tvAutoRefreshNote.text =
            "Las estadísticas se actualizan automáticamente cada 10 segundos · Última lectura: $checkedAt"

        tvStatsSummary.text =
            "Racha actual: $currentCount\n" +
            "Pausas mostradas: $totalPrompts\n" +
            "Intentos de cancelar: $totalCancels\n" +
            "Cortes realizados: $totalBlocks\n" +
            "Último evento ($lastTs): $lastStatus"
    }
}