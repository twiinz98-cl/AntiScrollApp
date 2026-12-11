package com.antiscroll.app

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var serviceBadge: TextView
    private lateinit var limitLabel: TextView
    private lateinit var telemetryText: TextView
    private lateinit var enableSwitch: Switch

    private fun getPrefs() = getSharedPreferences("antiscroll_config", Context.MODE_PRIVATE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestNotificationPermissionIfNeeded()

        val prefs = getPrefs()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 48)
            setBackgroundColor(Color.parseColor("#111111"))
        }

        val title = TextView(this).apply {
            text = "AntiScroll · Control Rápido"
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
            setPadding(0, 32, 0, 24)
            setOnCheckedChangeListener { _, isChecked ->
                prefs.edit().putBoolean("enabled", isChecked).apply()
            }
        }

        val savedMax = prefs.getInt("max_scrolls", 5).coerceIn(2, 30)
        limitLabel = TextView(this).apply {
            text = "Límite de scrolls seguidos: $savedMax"
            textSize = 16f
            setTextColor(Color.WHITE)
            setPadding(0, 16, 0, 8)
        }

        val seekBar = SeekBar(this).apply {
            max = 28
            progress = savedMax - 2
            setPadding(0, 8, 0, 32)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                    val realLimit = value + 2
                    limitLabel.text = "Límite de scrolls seguidos: $realLimit"
                    prefs.edit().putInt("max_scrolls", realLimit).apply()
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

        telemetryText = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#CCCCCC"))
            setPadding(0, 32, 0, 0)
        }

        root.addView(title)
        root.addView(serviceBadge)
        root.addView(enableSwitch)
        root.addView(limitLabel)
        root.addView(seekBar)
        root.addView(btnAccessibility)
        root.addView(btnAppInfo)
        root.addView(telemetryText)

        setContentView(root)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    200
                )
            }
        }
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
        val lastStatus = prefs.getString("last_status", "Sin actividad registrada")
        val count = prefs.getInt("current_count", 0)
        val blocks = prefs.getInt("total_blocks", 0)
        val ts = prefs.getLong("last_ts", 0L)
        val timeStr = if (ts > 0L) SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(ts)) else "--:--:--"

        telemetryText.text = "Estado ($timeStr): $lastStatus\n" +
            "Conteo actual: $count/${prefs.getInt("max_scrolls", 5)} · Cortes realizados: $blocks"
    }
}