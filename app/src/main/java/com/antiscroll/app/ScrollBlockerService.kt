package com.antiscroll.app

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class ScrollBlockerService : AccessibilityService() {

    private var scrollCount = 0
    private var lastResetTime = System.currentTimeMillis()
    private val maxScrolls = 10
    private val windowMillis = 60_000L // 1 minuto

    private val targetPackages = setOf(
        "com.zhiliaoapp.musically", // TikTok
        "com.ss.android.ugc.trill", // TikTok alt
        "com.instagram.android",    // Instagram
        "com.google.android.youtube"// YouTube
    )

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (pkg !in targetPackages) return

        val now = System.currentTimeMillis()
        if (now - lastResetTime > windowMillis) {
            scrollCount = 0
            lastResetTime = now
        }

        if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            scrollCount++
            if (scrollCount >= maxScrolls) {
                scrollCount = 0
                lastResetTime = now
                Toast.makeText(
                    this,
                    "AntiScroll: Límite alcanzado. Tómate un respiro.",
                    Toast.LENGTH_LONG
                ).show()
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
        }
    }

    override fun onInterrupt() {
        // Servicio interrumpido
    }
}