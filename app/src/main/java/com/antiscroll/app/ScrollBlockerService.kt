package com.antiscroll.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class ScrollBlockerService : AccessibilityService() {

    private var scrollCount = 0
    private var totalBlocks = 0
    private var lastResetTime = 0L
    private var lastCountTime = 0L
    private var blockCooldownUntil = 0L

    private val maxScrolls = 5
    private val windowMillis = 60_000L
    private val scrollCooldownMillis = 650L
    private val postBlockCooldownMillis = 2_000L

    private val targetPackages = setOf(
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.instagram.android",
        "com.google.android.youtube"
    )

    private val mainHandler = Handler(Looper.getMainLooper())

    private fun recordState(status: String) {
        try {
            val prefs = getSharedPreferences("antiscroll_debug", Context.MODE_PRIVATE)
            prefs.edit()
                .putString("last_status", status)
                .putInt("scroll_count", scrollCount)
                .putInt("total_blocks", totalBlocks)
                .putLong("last_timestamp", System.currentTimeMillis())
                .apply()
        } catch (_: Exception) {
        }
    }

    private fun showToastSafe(message: String, duration: Int = Toast.LENGTH_SHORT) {
        mainHandler.post {
            try {
                Toast.makeText(applicationContext, message, duration).show()
            } catch (_: Exception) {
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val now = System.currentTimeMillis()
        lastResetTime = now
        scrollCount = 0
        recordState("Servicio conectado y listo")
        showToastSafe("AntiScroll conectado", Toast.LENGTH_SHORT)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        try {
            val evt = event ?: return
            val pkg = evt.packageName?.toString() ?: return
            if (pkg !in targetPackages) return

            val now = System.currentTimeMillis()
            if (now < blockCooldownUntil) return

            if (now - lastResetTime > windowMillis) {
                scrollCount = 0
                lastResetTime = now
            }

            val isCandidateEvent = when (evt.eventType) {
                AccessibilityEvent.TYPE_VIEW_SCROLLED -> true
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> evt.source != null
                AccessibilityEvent.TYPE_VIEW_SELECTED -> true
                else -> false
            }

            if (!isCandidateEvent) return
            if (now - lastCountTime < scrollCooldownMillis) return

            lastCountTime = now
            scrollCount++

            if (scrollCount >= maxScrolls) {
                scrollCount = 0
                lastResetTime = now
                blockCooldownUntil = now + postBlockCooldownMillis
                totalBlocks++

                val homeOk = try {
                    performGlobalAction(GLOBAL_ACTION_HOME)
                } catch (_: Exception) {
                    false
                }

                val msg = if (homeOk) {
                    "Límite alcanzado en $pkg -> Enviado a inicio (Cortes: $totalBlocks)"
                } else {
                    "Límite alcanzado en $pkg -> GLOBAL_ACTION_HOME devolvió false (Cortes: $totalBlocks)"
                }

                recordState(msg)
                showToastSafe("AntiScroll: límite alcanzado. Volviendo al inicio.", Toast.LENGTH_LONG)
            } else {
                recordState("Detectado en $pkg (evento ${evt.eventType}): $scrollCount/$maxScrolls")
                showToastSafe("AntiScroll: $scrollCount/$maxScrolls", Toast.LENGTH_SHORT)
            }
        } catch (e: Exception) {
            recordState("Error en onAccessibilityEvent: ${e.message}")
        }
    }

    override fun onInterrupt() {
        recordState("Servicio interrumpido por el sistema")
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        recordState("Servicio desvinculado por el sistema")
        return super.onUnbind(intent)
    }
}