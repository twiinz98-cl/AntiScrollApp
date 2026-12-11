package com.antiscroll.app

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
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

    private val colorBg = Color.parseColor("#0F1115")
    private val colorSurface = Color.parseColor("#171A21")
    private val colorSurfaceAlt = Color.parseColor("#1E232D")
    private val colorBorder = Color.parseColor("#2A303C")
    private val colorTextPrimary = Color.parseColor("#F4F4F6")
    private val colorTextSecondary = Color.parseColor("#9CA3AF")
    private val colorAccentLime = Color.parseColor("#CCFF00")
    private val colorAccentAmber = Color.parseColor("#FBBF24")
    private val colorAccentDanger = Color.parseColor("#EF4444")

    private lateinit var tvStatusBadge: TextView
    private lateinit var tvServiceState: TextView
    private lateinit var tvPermissionsHint: TextView
    private lateinit var tvStatsSummary: TextView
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

    private fun makeCardDrawable(
        fillColor: Int = colorSurface,
        strokeColor: Int = colorBorder,
        cornerRadiusPx: Float = 28f,
        strokeWidthPx: Int = 2
    ): GradientDrawable = GradientDrawable().apply {
        setColor(fillColor)
        cornerRadius = cornerRadiusPx
        setStroke(strokeWidthPx, strokeColor)
    }

    private fun makePillDrawable(fillColor: Int, strokeColor: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(fillColor)
            cornerRadius = 999f
            setStroke(2, strokeColor)
        }

    private fun createSectionCard(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = makeCardDrawable()
        setPadding(32, 28, 32, 28)
    }

    private fun createSectionTitle(title: String): TextView = TextView(this).apply {
        text = title.uppercase(Locale.getDefault())
        textSize = 11f
        letterSpacing = 0.12f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(colorAccentLime)
        setPadding(0, 0, 0, 14)
    }

    private fun createActionButton(
        label: String,
        fillColor: Int,
        textColor: Int,
        strokeColor: Int = Color.TRANSPARENT
    ): Button = Button(this).apply {
        text = label
        textSize = 14f
        isAllCaps = false
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(textColor)
        background = makeCardDrawable(
            fillColor = fillColor,
            strokeColor = if (strokeColor == Color.TRANSPARENT) fillColor else strokeColor,
            cornerRadiusPx = 20f,
            strokeWidthPx = if (strokeColor == Color.TRANSPARENT) 0 else 2
        )
        setPadding(24, 24, 24, 24)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(colorBg)
            setPadding(28, 36, 28, 48)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val sectionSpacing = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = 22
        }

        // Encabezado principal con badge de estado
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(4, 0, 4, 18)
        }

        val tvTitle = TextView(this).apply {
            text = "AntiScroll"
            textSize = 28f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        tvStatusBadge = TextView(this).apply {
            text = "LISTO"
            textSize = 11f
            letterSpacing = 0.08f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(22, 10, 22, 10)
        }

        headerRow.addView(tvTitle)
        headerRow.addView(tvStatusBadge)

        // Tarjeta 1: Interruptor y estado general
        val cardControl = createSectionCard().apply {
            layoutParams = sectionSpacing
        }

        tvServiceState = TextView(this).apply {
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            setPadding(0, 0, 0, 14)
        }

        switchEnabled = Switch(this).apply {
            text = "Protección activa"
            textSize = 15f
            setTextColor(colorTextPrimary)
            setPadding(18, 14, 18, 14)
            background = makeCardDrawable(
                fillColor = colorSurfaceAlt,
                strokeColor = colorBorder,
                cornerRadiusPx = 18f,
                strokeWidthPx = 1
            )
            isChecked = getPrefs().getBoolean("enabled", true)
            setOnCheckedChangeListener { _, isChecked ->
                getPrefs().edit().putBoolean("enabled", isChecked).apply()
                refreshUi()
            }
        }

        cardControl.addView(createSectionTitle("Control del servicio"))
        cardControl.addView(tvServiceState)
        cardControl.addView(switchEnabled)

        // Tarjeta 2: Permisos y orden en MIUI / HyperOS
        val cardSteps = createSectionCard().apply {
            layoutParams = sectionSpacing
        }

        tvPermissionsHint = TextView(this).apply {
            text = "En MIUI / HyperOS, configura primero batería y ajustes restringidos; luego activa el servicio en accesibilidad."
            textSize = 13f
            setLineSpacing(5f, 1.15f)
            setTextColor(colorTextSecondary)
            setPadding(0, 0, 0, 16)
        }

        btnStepBattery = createActionButton(
            label = "1. Batería y ajustes restringidos",
            fillColor = colorSurfaceAlt,
            textColor = colorTextPrimary,
            strokeColor = colorAccentAmber
        ).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 12
            }
            setOnClickListener { openBatteryAndAppSettings() }
        }

        btnStepAccessibility = createActionButton(
            label = "2. Acceso a accesibilidad",
            fillColor = colorAccentLime,
            textColor = colorBg
        ).apply {
            setOnClickListener { openAccessibilitySettings() }
        }

        cardSteps.addView(createSectionTitle("Preparación del sistema"))
        cardSteps.addView(tvPermissionsHint)
        cardSteps.addView(btnStepBattery)
        cardSteps.addView(btnStepAccessibility)

        // Tarjeta 3: Parámetros de deslizamiento
        val cardConfig = createSectionCard().apply {
            layoutParams = sectionSpacing
        }

        val initialMaxScrolls = getPrefs().getInt("max_scrolls", 5).coerceIn(2, 30)
        tvMaxScrollsLabel = TextView(this).apply {
            textSize = 14f
            setTextColor(colorTextPrimary)
            setPadding(0, 4, 0, 6)
        }
        seekMaxScrolls = SeekBar(this).apply {
            max = 28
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
            setTextColor(colorTextPrimary)
            setPadding(0, 18, 0, 6)
        }
        seekCooldown = SeekBar(this).apply {
            max = 35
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
            setTextColor(colorTextPrimary)
            setPadding(0, 18, 0, 6)
        }
        seekResetWindow = SeekBar(this).apply {
            max = 39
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

        cardConfig.addView(createSectionTitle("Ritmo y umbral"))
        cardConfig.addView(tvMaxScrollsLabel)
        cardConfig.addView(seekMaxScrolls)
        cardConfig.addView(tvCooldownLabel)
        cardConfig.addView(seekCooldown)
        cardConfig.addView(tvResetWindowLabel)
        cardConfig.addView(seekResetWindow)

        // Tarjeta 4: Estadísticas y reinicio manual
        val cardStats = createSectionCard()

        tvStatsSummary = TextView(this).apply {
            textSize = 13f
            setLineSpacing(6f, 1.2f)
            setTextColor(colorTextSecondary)
            setPadding(18, 16, 18, 16)
            background = makeCardDrawable(
                fillColor = colorSurfaceAlt,
                strokeColor = colorBorder,
                cornerRadiusPx = 18f,
                strokeWidthPx = 1
            )
        }

        val statsSpacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                14
            )
        }

        btnResetStats = createActionButton(
            label = "Reiniciar estadísticas",
            fillColor = colorSurfaceAlt,
            textColor = colorTextPrimary,
            strokeColor = colorBorder
        ).apply {
            setOnClickListener { resetStatistics() }
        }

        cardStats.addView(createSectionTitle("Estadísticas"))
        cardStats.addView(tvStatsSummary)
        cardStats.addView(statsSpacer)
        cardStats.addView(btnResetStats)

        root.addView(headerRow)
        root.addView(cardControl)
        root.addView(cardSteps)
        root.addView(cardConfig)
        root.addView(cardStats)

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

    override fun onResume() {
        super.onResume()
        refreshUi()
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

        val isHealthy = a11yOk && enabled
        if (isHealthy) {
            tvStatusBadge.text = "ACTIVO"
            tvStatusBadge.setTextColor(colorBg)
            tvStatusBadge.background = makePillDrawable(colorAccentLime, colorAccentLime)
        } else if (!a11yOk || !batteryOk) {
            tvStatusBadge.text = "PENDIENTE"
            tvStatusBadge.setTextColor(colorAccentAmber)
            tvStatusBadge.background = makePillDrawable(colorSurfaceAlt, colorAccentAmber)
        } else {
            tvStatusBadge.text = "PAUSADO"
            tvStatusBadge.setTextColor(colorAccentDanger)
            tvStatusBadge.background = makePillDrawable(colorSurfaceAlt, colorAccentDanger)
        }

        val statusText = when {
            !a11yOk && !batteryOk -> "Falta batería/ajustes restringidos y accesibilidad"
            !a11yOk -> "Accesibilidad desactivada"
            !enabled -> "Protección pausada"
            else -> "Activo y monitoreando"
        }
        tvServiceState.text = statusText

        btnStepBattery.text = if (batteryOk) {
            "1. Batería y ajustes restringidos · Listo"
        } else {
            "1. Batería y ajustes restringidos · Hacer primero"
        }

        btnStepAccessibility.text = if (a11yOk) {
            "2. Acceso a accesibilidad · Activo"
        } else {
            "2. Acceso a accesibilidad · Activar después"
        }

        val currentCount = prefs.getInt("current_count", 0)
        val totalPrompts = prefs.getInt("total_prompts", 0)
        val totalCancels = prefs.getInt("total_cancels", 0)
        val totalBlocks = prefs.getInt("total_blocks", 0)
        val lastStatus = prefs.getString("last_status", "Sin actividad aún") ?: "Sin actividad aún"
        val lastTs = formatTimestamp(prefs.getLong("last_ts", 0L))

        tvStatsSummary.text =
            "Racha actual: $currentCount\n" +
            "Pausas mostradas: $totalPrompts\n" +
            "Intentos de cancelar: $totalCancels\n" +
            "Cortes realizados: $totalBlocks\n" +
            "Último evento ($lastTs): $lastStatus"
    }
}