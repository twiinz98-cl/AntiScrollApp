package com.antiscroll.app

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(60, 60, 60, 60)
        }

        val title = TextView(this).apply {
            text = "AntiScroll MVP"
            textSize = 26f
            gravity = Gravity.CENTER
        }

        val info = TextView(this).apply {
            text = "\n1. Activa el servicio 'AntiScroll' en Accesibilidad.\n2. Si Android bloquea el permiso por ser APK externo, ve a Ajustes > Apps > AntiScroll > menú de 3 puntos arriba > Permitir configuración restringida.\n3. Abre TikTok o Instagram y haz más de 10 scrolls seguidos para probar el corte.\n"
            textSize = 15f
        }

        val btnSettings = Button(this).apply {
            text = "Activar Protección en Accesibilidad"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        layout.addView(title)
        layout.addView(info)
        layout.addView(btnSettings)
        setContentView(layout)
    }
}