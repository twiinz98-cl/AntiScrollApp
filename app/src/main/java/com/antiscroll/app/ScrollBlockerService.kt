package com.antiscroll.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class ScrollBlockerService : AccessibilityService() {

    private var scrollCount = 0
    private var lastResetTime = 0L
    private var lastCountedGestureTime = 0L
    private var lastSignature = ""

    private val maxScrolls = 5
    private val windowMillis = 60_000L
    private val gestureCooldownMillis = 1_100L

    private val targetPackages = setOf(
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.instagram.android",
        "com.google.android.youtube"
    )

    private val mainHandler = Handler(Looper.getMainLooper())

    private fun saveDebugStatus(status: String) {
        try {
            val prefs = getSharedPreferences("antiscroll_debug", Context.MODE_PRIVATE)
            prefs.edit()
                .putString("last_status", status)
                .putLong("last_timestamp", System.currentTimeMillis())
                .apply()
        } catch (_: Exception) {
        }
    }

    private fun notifyUser(message: String, length: Int = Toast.LENGTH_SHORT) {
        saveDebugStatus(message)
        mainHandler.post {
            try {
                Toast.makeText(applicationContext, message, length).show()
            } catch (_: Exception) {
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        lastResetTime = System.currentTimeMillis()
        notifyUser("SERVICIO CONECTADO OK", Toast.LENGTH_LONG)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        try {
            val evt = event ?: return
            val pkg = evt.packageName?.toString() ?: return
            if (pkg !in targetPackages) return

            val type = evt.eventType
            val isScrollLike =
                type == AccessibilityEvent.TYPE_VIEW_SCROLLED ||
                type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ||
                type == AccessibilityEvent.TYPE_VIEW_SELECTED

            if (!isScrollLike) return

            val now = System.currentTimeMillis()

            if (now - lastResetTime > windowMillis) {
                scrollCount = 0
                lastResetTime = now
            }

            // Evita contar múltiples sub-eventos de una misma animación o reproducción de video
            if (now - lastCountedGestureTime < gestureCooldownMillis) return

            // Para TYPE_WINDOW_CONTENT_CHANGED exigimos que cambie la firma de vista/texto o índice
            val signature = "${pkg}|${evt.className}|${evt.fromIndex}|${evt.toIndex}|${evt.text?.joinToString()}"
            if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED && signature == lastSignature) {
                return
            }

            lastSignature = signature
            lastCountedGestureTime = now
            scrollCount++

            notifyUser("Detectado ($pkg): $scrollCount/$maxScrolls")

            if (scrollCount >= maxScrolls) {
                scrollCount = 0
                lastResetTime = now
                notifyUser("LIMITE ALCANZADO - SALIENDO", Toast.LENGTH_LONG)
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
        } catch (e: Exception) {
            saveDebugStatus("ERROR: ${e.message}")
        }
    }

    override fun onInterrupt() {
        saveDebugStatus("SERVICIO INTERRUMPIDO")
    }
}