package com.antiscroll.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 80, 48, 48)
        }

        val title = TextView(this).apply {
            text = "AntiScroll MVP"
            textSize = 24f
            setPadding(0, 0, 0, 24)
        }

        val instructions = TextView(this).apply {
            text = "1. Activa 'AntiScroll' en Accesibilidad.\n" +
                "2. Abre TikTok, Instagram o YouTube y desliza 5 veces.\n" +
                "3. Al llegar a 5, el servicio ejecutará volver al inicio."
            textSize = 15f
            setPadding(0, 0, 0, 32)
        }

        statusText = TextView(this).apply {
            text = "Estado: cargando..."
            textSize = 14f
            setPadding(0, 0, 0, 32)
        }

        val btnAccessibility = Button(this).apply {
            text = "ABRIR ACCESIBILIDAD"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val btnRefresh = Button(this).apply {
            text = "ACTUALIZAR ESTADO"
            setOnClickListener {
                refreshStatus()
            }
        }

        layout.addView(title)
        layout.addView(instructions)
        layout.addView(statusText)
        layout.addView(btnAccessibility)
        layout.addView(btnRefresh)

        setContentView(layout)
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun refreshStatus() {
        val prefs = getSharedPreferences("antiscroll_debug", Context.MODE_PRIVATE)
        val lastStatus = prefs.getString("last_status", "Sin registros todavía")
        val count = prefs.getInt("scroll_count", 0)
        val blocks = prefs.getInt("total_blocks", 0)
        val ts = prefs.getLong("last_timestamp", 0L)

        val timeStr = if (ts > 0L) {
            SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(ts))
        } else {
            "--:--:--"
        }

        statusText.text = "Último registro ($timeStr):\n" +
            "$lastStatus\n" +
            "Contador actual: $count/5 | Cortes totales: $blocks"
    }
}