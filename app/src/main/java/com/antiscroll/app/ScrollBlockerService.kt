package com.antiscroll.app

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class ScrollBlockerService : AccessibilityService() {

    private var scrollCount = 0
    private var lastResetTime = 0L
    private var lastScrollEventTime = 0L
    private val maxScrolls = 5
    private val windowMillis = 60_000L
    private val debounceMillis = 500L

    private val targetPackages = setOf(
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.instagram.android",
        "com.google.android.youtube"
    )

    private val mainHandler = Handler(Looper.getMainLooper())

    private fun notifyUser(message: String, length: Int = Toast.LENGTH_SHORT) {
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
        notifyUser("AntiScroll conectado", Toast.LENGTH_SHORT)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        try {
            val evt = event ?: return
            val pkg = evt.packageName?.toString() ?: return
            if (pkg !in targetPackages) return

            if (evt.eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED) return

            val now = System.currentTimeMillis()
            if (now - lastScrollEventTime < debounceMillis) return
            lastScrollEventTime = now

            if (now - lastResetTime > windowMillis) {
                scrollCount = 0
                lastResetTime = now
            }

            scrollCount++
            notifyUser("Scroll $scrollCount/$maxScrolls")

            if (scrollCount >= maxScrolls) {
                scrollCount = 0
                lastResetTime = now
                notifyUser("AntiScroll: Límite alcanzado. Tómate un respiro.", Toast.LENGTH_LONG)
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
        } catch (_: Exception) {
        }
    }

    override fun onInterrupt() {
    }
}