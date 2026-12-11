package com.antiscroll.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView

class ScrollBlockerService : AccessibilityService() {

    private var scrollCount = 0
    private var totalBlocks = 0
    private var lastCountTime = 0L
    private var lastResetTime = 0L
    private var blockCooldownUntil = 0L
    private var currentApp = ""

    private val mainHandler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var overlayBanner: TextView? = null
    private var hideBannerRunnable: Runnable? = null

    private val targetPackages = setOf(
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.instagram.android",
        "com.google.android.youtube"
    )

    private fun getPrefs() = getSharedPreferences("antiscroll_config", Context.MODE_PRIVATE)

    private fun isProtectionEnabled(): Boolean = getPrefs().getBoolean("enabled", true)

    private fun getMaxScrolls(): Int = getPrefs().getInt("max_scrolls", 5).coerceIn(2, 50)

    private fun getCooldownMs(): Long = getPrefs().getLong("cooldown_ms", 650L)

    private fun getResetWindowMs(): Long = getPrefs().getLong("reset_window_ms", 120_000L)

    private fun saveTelemetry(status: String) {
        try {
            getPrefs().edit()
                .putString("last_status", status)
                .putInt("current_count", scrollCount)
                .putInt("total_blocks", totalBlocks)
                .putLong("last_ts", System.currentTimeMillis())
                .apply()
        } catch (_: Exception) {
        }
    }

    private fun showLiveOverlay(text: String, bgColorHex: String = "#E618181B", durationMs: Long = 1100L) {
        mainHandler.post {
            try {
                if (windowManager == null) {
                    windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
                }

                if (overlayBanner == null) {
                    val tv = TextView(this).apply {
                        setTextColor(Color.WHITE)
                        textSize = 14f
                        setPadding(36, 18, 36, 18)
                        gravity = Gravity.CENTER
                    }

                    val params = WindowManager.LayoutParams(
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT
                    ).apply {
                        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                        y = 95
                    }

                    windowManager?.addView(tv, params)
                    overlayBanner = tv
                }

                val shape = GradientDrawable().apply {
                    setColor(Color.parseColor(bgColorHex))
                    cornerRadius = 40f
                }

                overlayBanner?.apply {
                    background = shape
                    this.text = text
                    visibility = TextView.VISIBLE
                }

                hideBannerRunnable?.let { mainHandler.removeCallbacks(it) }
                val runnable = Runnable {
                    try {
                        overlayBanner?.visibility = TextView.GONE
                    } catch (_: Exception) {
                    }
                }
                hideBannerRunnable = runnable
                mainHandler.postDelayed(runnable, durationMs)
            } catch (_: Exception) {
            }
        }
    }

    private fun removeOverlay() {
        mainHandler.post {
            try {
                hideBannerRunnable?.let { mainHandler.removeCallbacks(it) }
                overlayBanner?.let { windowManager?.removeViewImmediate(it) }
            } catch (_: Exception) {
            } finally {
                overlayBanner = null
            }
        }
    }

    private fun forceHomeScreen(): Boolean {
        val globalOk = try {
            performGlobalAction(GLOBAL_ACTION_HOME)
        } catch (_: Exception) {
            false
        }
        if (globalOk) return true

        return try {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(homeIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        scrollCount = 0
        lastResetTime = System.currentTimeMillis()
        saveTelemetry("Servicio conectado y listo")
        showLiveOverlay("AntiScroll ACTIVO (${getMaxScrolls()} scrolls)", "#E616A34A", 1600L)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        try {
            val evt = event ?: return
            if (!isProtectionEnabled()) return

            val pkg = evt.packageName?.toString() ?: return
            if (pkg !in targetPackages) return

            val now = System.currentTimeMillis()
            if (now < blockCooldownUntil) return

            if (pkg != currentApp || (now - lastResetTime > getResetWindowMs())) {
                currentApp = pkg
                scrollCount = 0
                lastResetTime = now
            }

            if (evt.eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED) return

            if (now - lastCountTime < getCooldownMs()) return

            lastCountTime = now
            lastResetTime = now
            scrollCount++

            val max = getMaxScrolls()

            if (scrollCount >= max) {
                scrollCount = 0
                blockCooldownUntil = now + 2_000L
                totalBlocks++

                showLiveOverlay("LÍMITE ($max/$max) · VOLVIENDO AL INICIO", "#E6DC2626", 1300L)

                mainHandler.postDelayed({
                    removeOverlay()
                    val ok = forceHomeScreen()
                    saveTelemetry(
                        if (ok) "Corte ejecutado en $pkg (Cortes: $totalBlocks)"
                        else "Falló volver al inicio en $pkg"
                    )
                }, 120L)
            } else {
                val color = if (scrollCount >= max - 1) "#E6D97706" else "#E618181B"
                showLiveOverlay("AntiScroll: $scrollCount / $max", color, 1000L)
                saveTelemetry("Scroll $scrollCount/$max en $pkg")
            }
        } catch (e: Exception) {
            saveTelemetry("Error: ${e.message}")
        }
    }

    override fun onInterrupt() {
        removeOverlay()
        saveTelemetry("Servicio interrumpido por el sistema")
    }

    override fun onUnbind(intent: Intent?): Boolean {
        removeOverlay()
        saveTelemetry("Servicio desvinculado")
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }
}