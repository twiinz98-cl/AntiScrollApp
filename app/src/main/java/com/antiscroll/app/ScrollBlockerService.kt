package com.antiscroll.app

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.sin

class ScrollBlockerService : AccessibilityService() {

    private var scrollCount = 0
    private var totalBlocks = 0
    private var totalPromptsShown = 0
    private var totalCancelsAttempted = 0
    private var lastCountTime = 0L
    private var lastActivityTime = 0L
    private var blockCooldownUntil = 0L
    private var appEntryGraceUntil = 0L
    private var activeTargetPackage = ""
    private var isPromptVisible = false

    private val mainHandler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var statusPillView: TextView? = null
    private var dialogOverlayView: View? = null
    private var hidePillRunnable: Runnable? = null
    private var promptAutoDismissRunnable: Runnable? = null
    private var pillSparkAnimator: ValueAnimator? = null

    private val promptTimeoutMs = 15_000L
    private val entryGraceDurationMs = 1_500L
    private val minScrollDeltaPx = 45f

    private val targetPackages = setOf(
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.instagram.android",
        "com.google.android.youtube"
    )

    private fun getPrefs() = getSharedPreferences("antiscroll_config", Context.MODE_PRIVATE)

    private fun isProtectionEnabled(): Boolean = getPrefs().getBoolean("enabled", true)

    private fun getMaxScrolls(): Int = getPrefs().getInt("max_scrolls", 5).coerceIn(2, 30)

    private fun getCooldownMs(): Long = getPrefs().getLong("cooldown_ms", 650L).coerceIn(250L, 2_000L)

    private fun getResetWindowMs(): Long = getPrefs().getLong("reset_window_ms", 120_000L).coerceIn(15_000L, 600_000L)

    private fun friendlyAppName(pkg: String): String = when (pkg) {
        "com.instagram.android" -> "Instagram"
        "com.zhiliaoapp.musically", "com.ss.android.ugc.trill" -> "TikTok"
        "com.google.android.youtube" -> "YouTube"
        else -> "esta app"
    }

    private fun estimatedSavedMinutes(maxScrolls: Int): Int {
        val secondsSaved = (maxScrolls * 12) + 25
        return (secondsSaved / 60).coerceAtLeast(1)
    }

    private fun isMeaningfulScrollEvent(evt: AccessibilityEvent): Boolean {
        if (evt.eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED) return false
        val dx = abs(evt.scrollDeltaX)
        val dy = abs(evt.scrollDeltaY)
        if (dx > 0f || dy > 0f) {
            return dy >= minScrollDeltaPx || dx >= minScrollDeltaPx
        }
        return true
    }

    private fun syncResetFlagIfRequested(now: Long) {
        val prefs = getPrefs()
        if (prefs.getBoolean("reset_requested", false)) {
            scrollCount = 0
            totalBlocks = 0
            totalPromptsShown = 0
            totalCancelsAttempted = 0
            lastCountTime = 0L
            lastActivityTime = now
            blockCooldownUntil = 0L
            appEntryGraceUntil = 0L
            activeTargetPackage = ""
            prefs.edit()
                .putBoolean("reset_requested", false)
                .putInt("current_count", 0)
                .putInt("total_blocks", 0)
                .putInt("total_prompts", 0)
                .putInt("total_cancels", 0)
                .putString("last_status", "Contadores reiniciados manualmente")
                .putLong("last_ts", now)
                .apply()
        }
    }

    private fun saveTelemetry(status: String, lastMethod: String? = null) {
        try {
            val editor = getPrefs().edit()
                .putString("last_status", status)
                .putInt("current_count", scrollCount)
                .putInt("total_blocks", totalBlocks)
                .putInt("total_prompts", totalPromptsShown)
                .putInt("total_cancels", totalCancelsAttempted)
                .putLong("last_ts", System.currentTimeMillis())

            if (lastMethod != null) {
                editor.putString("last_cut_method", lastMethod)
            }
            editor.apply()
        } catch (_: Exception) {
        }
    }

    private fun cancelPromptTimeout() {
        promptAutoDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        promptAutoDismissRunnable = null
    }

    private fun schedulePromptTimeout() {
        cancelPromptTimeout()
        val runnable = Runnable {
            if (isPromptVisible) {
                scrollCount = 0
                blockCooldownUntil = System.currentTimeMillis() + 1_000L
                dismissAllDialogs()
                saveTelemetry("Alerta cerrada automáticamente por inactividad")
            }
        }
        promptAutoDismissRunnable = runnable
        mainHandler.postDelayed(runnable, promptTimeoutMs)
    }

    private fun stopPillSparkAnimation() {
        pillSparkAnimator?.cancel()
        pillSparkAnimator = null
    }

    private fun hideStatusPillImmediately() {
        stopPillSparkAnimation()
        hidePillRunnable?.let { mainHandler.removeCallbacks(it) }
        hidePillRunnable = null
        statusPillView?.visibility = View.GONE
    }

    /**
     * Drawable nativo con borde base sutil y destellos breves que brotan y se apagan
     * a lo largo del perímetro de la píldora sin afectar la legibilidad del texto.
     */
    private class BorderSparkPillDrawable(
        fillColorHex: String,
        baseBorderHex: String,
        sparkColorHex: String,
        private val cornerRadiusPx: Float = 40f
    ) : Drawable() {

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor(fillColorHex)
        }

        private val baseBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor(baseBorderHex)
        }

        private val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.2f
            strokeCap = Paint.Cap.ROUND
            color = Color.parseColor(sparkColorHex)
        }

        private val pillRect = RectF()
        private val outlinePath = Path()
        private val segmentPath = Path()
        private val pathMeasure = PathMeasure()

        private var progress = 0f
        private var sparkSeed = 0
        private var currentAlpha = 255

        // Posiciones normalizadas (0..1) donde brotan pequeños destellos alrededor del perímetro
        private val anchorFractions = floatArrayOf(0.14f, 0.50f, 0.84f)

        fun updateSpark(newProgress: Float, seed: Int) {
            progress = newProgress.coerceIn(0f, 1f)
            sparkSeed = seed
            invalidateSelf()
        }

        override fun onBoundsChange(bounds: Rect) {
            super.onBoundsChange(bounds)
            val inset = 2.5f
            pillRect.set(
                bounds.left + inset,
                bounds.top + inset,
                bounds.right - inset,
                bounds.bottom - inset
            )
            outlinePath.reset()
            outlinePath.addRoundRect(pillRect, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW)
            pathMeasure.setPath(outlinePath, true)
        }

        override fun draw(canvas: Canvas) {
            if (pillRect.isEmpty) return

            fillPaint.alpha = multiplyAlpha(Color.alpha(fillPaint.color), currentAlpha)
            baseBorderPaint.alpha = multiplyAlpha(Color.alpha(baseBorderPaint.color), currentAlpha)
            canvas.drawRoundRect(pillRect, cornerRadiusPx, cornerRadiusPx, fillPaint)
            canvas.drawRoundRect(pillRect, cornerRadiusPx, cornerRadiusPx, baseBorderPaint)

            val totalLength = pathMeasure.length
            if (totalLength <= 0f || progress <= 0f || progress >= 1f) return

            // Campana suave: brota al inicio, alcanza pico y se oculta antes del final
            val envelope = sin(progress * Math.PI).toFloat().coerceIn(0f, 1f)
            if (envelope <= 0.02f) return

            val baseSparkAlpha = multiplyAlpha(Color.alpha(sparkPaint.color), currentAlpha)
            val maxSegmentLen = (totalLength * 0.11f).coerceAtLeast(18f)
            val activeSegmentLen = maxSegmentLen * (0.35f + 0.65f * envelope)
            val driftLen = totalLength * 0.045f * progress

            val offsetShift = ((sparkSeed % 5) * 0.07f)

            for (i in anchorFractions.indices) {
                val localDelay = i * 0.10f
                val localProgress = ((progress - localDelay) / (1f - localDelay)).coerceIn(0f, 1f)
                val localPulse = if (localProgress > 0f && localProgress < 1f) {
                    sin(localProgress * Math.PI).toFloat()
                } else {
                    0f
                }

                if (localPulse <= 0.05f) continue

                val startDist = ((anchorFractions[i] + offsetShift) * totalLength + driftLen) % totalLength
                val endDist = startDist + activeSegmentLen * (0.45f + 0.55f * localPulse)

                sparkPaint.alpha = (baseSparkAlpha * envelope * localPulse).toInt().coerceIn(0, 255)

                if (endDist <= totalLength) {
                    segmentPath.reset()
                    pathMeasure.getSegment(startDist, endDist, segmentPath, true)
                    canvas.drawPath(segmentPath, sparkPaint)
                } else {
                    segmentPath.reset()
                    pathMeasure.getSegment(startDist, totalLength, segmentPath, true)
                    canvas.drawPath(segmentPath, sparkPaint)

                    val wrappedEnd = endDist - totalLength
                    segmentPath.reset()
                    pathMeasure.getSegment(0f, wrappedEnd, segmentPath, true)
                    canvas.drawPath(segmentPath, sparkPaint)
                }
            }
        }

        override fun setAlpha(alpha: Int) {
            currentAlpha = alpha.coerceIn(0, 255)
            invalidateSelf()
        }

        override fun getAlpha(): Int = currentAlpha

        override fun setColorFilter(colorFilter: ColorFilter?) {
            fillPaint.colorFilter = colorFilter
            baseBorderPaint.colorFilter = colorFilter
            sparkPaint.colorFilter = colorFilter
            invalidateSelf()
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

        private fun multiplyAlpha(baseAlpha: Int, factorAlpha: Int): Int {
            return ((baseAlpha * factorAlpha) / 255).coerceIn(0, 255)
        }
    }

    private fun showStatusPill(
        text: String,
        bgColorHex: String = "#E618181B",
        borderColorHex: String = "#38FFFFFF",
        sparkColorHex: String = "#CCFDE047",
        durationMs: Long = 950L
    ) {
        if (isPromptVisible) return
        mainHandler.post {
            try {
                if (windowManager == null) {
                    windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
                }

                if (statusPillView == null) {
                    val tv = TextView(this).apply {
                        setTextColor(Color.WHITE)
                        textSize = 13f
                        setTypeface(typeface, Typeface.BOLD)
                        setPadding(36, 16, 36, 16)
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
                    statusPillView = tv
                }

                stopPillSparkAnimation()

                val pillDrawable = BorderSparkPillDrawable(
                    fillColorHex = bgColorHex,
                    baseBorderHex = borderColorHex,
                    sparkColorHex = sparkColorHex,
                    cornerRadiusPx = 40f
                )

                statusPillView?.apply {
                    background = pillDrawable
                    this.text = text
                    visibility = View.VISIBLE
                }

                // Destello breve: brota y se oculta dentro de la propia ventana de la notificación
                val sparkDurationMs = (durationMs * 0.65f).toLong().coerceIn(380L, 700L)
                val seed = scrollCount + totalPromptsShown
                val animator = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = sparkDurationMs
                    interpolator = DecelerateInterpolator()
                    addUpdateListener { anim ->
                        val frac = anim.animatedValue as Float
                        pillDrawable.updateSpark(frac, seed)
                    }
                }
                pillSparkAnimator = animator
                animator.start()

                hidePillRunnable?.let { mainHandler.removeCallbacks(it) }
                val runnable = Runnable {
                    try {
                        hideStatusPillImmediately()
                    } catch (_: Exception) {
                    }
                }
                hidePillRunnable = runnable
                mainHandler.postDelayed(runnable, durationMs)
            } catch (_: Exception) {
            }
        }
    }

    private fun removeDialogCardOnly() {
        try {
            dialogOverlayView?.let { windowManager?.removeViewImmediate(it) }
        } catch (_: Exception) {
        } finally {
            dialogOverlayView = null
        }
    }

    private fun dismissAllDialogs() {
        cancelPromptTimeout()
        mainHandler.post {
            removeDialogCardOnly()
            isPromptVisible = false
        }
    }

    private fun buildHighlightedBody(
        fullText: String,
        highlightPhrase: String?,
        highlightColorHex: String
    ): CharSequence {
        if (highlightPhrase.isNullOrEmpty()) return fullText
        val start = fullText.indexOf(highlightPhrase)
        if (start < 0) return fullText
        val end = start + highlightPhrase.length
        return SpannableString(fullText).apply {
            setSpan(
                ForegroundColorSpan(Color.parseColor(highlightColorHex)),
                start,
                end,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            setSpan(
                StyleSpan(Typeface.BOLD),
                start,
                end,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
    }

    private fun presentCenteredCard(
        badgeText: String,
        badgeColorHex: String,
        titleText: String,
        bodyCharSequence: CharSequence,
        acceptLabel: String,
        cancelLabel: String,
        accentColorHex: String,
        onAccept: () -> Unit,
        onCancel: () -> Unit
    ) {
        if (windowManager == null) {
            windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        }

        removeDialogCardOnly()
        schedulePromptTimeout()

        val backdrop = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#8C000000"))
            setPadding(56, 56, 56, 56)
        }

        val cardShape = GradientDrawable().apply {
            setColor(Color.parseColor("#F518181B"))
            cornerRadius = 40f
            setStroke(2, Color.parseColor("#2EFFFFFF"))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.START
            background = cardShape
            setPadding(44, 42, 44, 36)
        }

        val badgeShape = GradientDrawable().apply {
            setColor(Color.parseColor("#22FFFFFF"))
            cornerRadius = 999f
            setStroke(1, Color.parseColor(badgeColorHex))
        }

        val badgeView = TextView(this).apply {
            text = badgeText
            textSize = 11f
            letterSpacing = 0.08f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(badgeColorHex))
            background = badgeShape
            setPadding(22, 8, 22, 8)
        }

        val badgeParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = 18
        }

        val titleView = TextView(this).apply {
            text = titleText
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.START
            setPadding(0, 0, 0, 12)
        }

        val bodyView = TextView(this).apply {
            text = bodyCharSequence
            textSize = 15f
            setLineSpacing(7f, 1.18f)
            setTextColor(Color.parseColor("#D4D4D8"))
            gravity = Gravity.START
            setPadding(0, 0, 0, 28)
        }

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val cancelShape = GradientDrawable().apply {
            setColor(Color.parseColor("#27272A"))
            cornerRadius = 24f
            setStroke(1, Color.parseColor("#3F3F46"))
        }

        val acceptShape = GradientDrawable().apply {
            setColor(Color.parseColor(accentColorHex))
            cornerRadius = 24f
        }

        val btnCancel = Button(this).apply {
            text = cancelLabel
            maxLines = 1
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#E4E4E7"))
            background = cancelShape
            setPadding(24, 22, 24, 22)
            setOnClickListener { onCancel() }
        }

        val btnAccept = Button(this).apply {
            text = acceptLabel
            maxLines = 1
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = acceptShape
            setPadding(24, 22, 24, 22)
            setOnClickListener { onAccept() }
        }

        val leftParams = LinearLayout.LayoutParams(
            0,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            1f
        ).apply {
            marginEnd = 10
        }

        val rightParams = LinearLayout.LayoutParams(
            0,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            1f
        ).apply {
            marginStart = 10
        }

        buttonRow.addView(btnCancel, leftParams)
        buttonRow.addView(btnAccept, rightParams)

        card.addView(badgeView, badgeParams)
        card.addView(titleView)
        card.addView(bodyView)
        card.addView(
            buttonRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        backdrop.addView(
            card,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_DIM_BEHIND,
            PixelFormat.TRANSLUCENT
        ).apply {
            dimAmount = 0.45f
            gravity = Gravity.CENTER
        }

        windowManager?.addView(backdrop, params)
        dialogOverlayView = backdrop
    }

    private fun showStepOnePrompt(pkg: String, maxScrolls: Int) {
        mainHandler.post {
            try {
                if (isPromptVisible) return@post
                isPromptVisible = true
                totalPromptsShown++
                saveTelemetry("Alerta #1 mostrada en ${friendlyAppName(pkg)}")

                hideStatusPillImmediately()

                val appLabel = friendlyAppName(pkg)
                val variantIndex = totalPromptsShown % 3
                val highlight: String
                val title: String
                val bodyText: String

                when (variantIndex) {
                    1 -> {
                        highlight = "$maxScrolls deslizamientos seguidos"
                        title = "Corte en $appLabel"
                        bodyText = "Ya llevas $highlight en $appLabel. ¿Cortamos ahora o sigues un rato más?"
                    }
                    2 -> {
                        highlight = "piloto automático"
                        title = "Freno en $appLabel"
                        bodyText = "Llegaste a $maxScrolls giros en $appLabel antes de caer en $highlight. ¿Salimos?"
                    }
                    else -> {
                        highlight = "$maxScrolls scrolls"
                        title = "Pausa en $appLabel"
                        bodyText = "Completaste $highlight en $appLabel. Buen momento para soltar o elegir seguir."
                    }
                }

                presentCenteredCard(
                    badgeText = "PAUSA · $maxScrolls/$maxScrolls",
                    badgeColorHex = "#4ADE80",
                    titleText = title,
                    bodyCharSequence = buildHighlightedBody(bodyText, highlight, "#4ADE80"),
                    acceptLabel = "Cerrar",
                    cancelLabel = "Cancelar",
                    accentColorHex = "#16A34A",
                    onAccept = {
                        performCloseToHome(pkg, "Aceptó en alerta #1")
                    },
                    onCancel = {
                        totalCancelsAttempted++
                        showStepTwoStrictPrompt(pkg, maxScrolls)
                    }
                )
            } catch (e: Exception) {
                isPromptVisible = false
                cancelPromptTimeout()
                saveTelemetry("Error en alerta #1: ${e.message}")
            }
        }
    }

    private fun showStepTwoStrictPrompt(pkg: String, maxScrolls: Int) {
        try {
            val appLabel = friendlyAppName(pkg)
            val savedMin = estimatedSavedMinutes(maxScrolls)
            val variantIndex = totalCancelsAttempted % 3
            val highlight: String
            val title: String
            val strictMessage: String

            when (variantIndex) {
                1 -> {
                    highlight = "~$savedMin min libre"
                    title = "¿Seguro que quieres seguir?"
                    strictMessage = "Si sueltas ahora ganas $highlight en vez de alargar el feed en $appLabel. Tú decides."
                }
                2 -> {
                    highlight = "decisión o inercia"
                    title = "Último chequeo"
                    strictMessage = "¿Esto es $highlight? Un cierre a tiempo en $appLabel te devuelve ~$savedMin min."
                }
                else -> {
                    highlight = "tu ritmo"
                    title = "Piénsalo un segundo"
                    strictMessage = "Seguir en $appLabel suma minutos que no vuelven. Cuida $highlight y decide tú."
                }
            }

            presentCenteredCard(
                badgeText = "SEGUNDO AVISO",
                badgeColorHex = "#FBBF24",
                titleText = title,
                bodyCharSequence = buildHighlightedBody(strictMessage, highlight, "#FBBF24"),
                acceptLabel = "Cerrar ahora",
                cancelLabel = "Seguir",
                accentColorHex = "#DC2626",
                onAccept = {
                    performCloseToHome(pkg, "Cerró tras segunda advertencia")
                },
                onCancel = {
                    val now = System.currentTimeMillis()
                    scrollCount = 0
                    lastCountTime = now
                    lastActivityTime = now
                    blockCooldownUntil = now + 1_200L
                    dismissAllDialogs()
                    saveTelemetry("Canceló cierre en $appLabel (decisión del usuario)")
                }
            )
            saveTelemetry("Alerta #2 rigurosa mostrada en $appLabel")
        } catch (e: Exception) {
            isPromptVisible = false
            cancelPromptTimeout()
            saveTelemetry("Error en alerta #2: ${e.message}")
        }
    }

    private fun performCloseToHome(pkg: String, reasonPrefix: String) {
        val now = System.currentTimeMillis()
        scrollCount = 0
        blockCooldownUntil = now + 2_500L
        totalBlocks++
        dismissAllDialogs()

        mainHandler.postDelayed({
            try {
                val (ok, method) = executeHomeCut()
                saveTelemetry(
                    if (ok) "$reasonPrefix · Corte #$totalBlocks en $pkg ($method)"
                    else "Fallo al volver al inicio ($method)",
                    method
                )
            } catch (e: Exception) {
                saveTelemetry("Error al cerrar: ${e.message}")
            }
        }, 180L)
    }

    private fun removeAllOverlays() {
        cancelPromptTimeout()
        mainHandler.post {
            try {
                hideStatusPillImmediately()
                statusPillView?.let { windowManager?.removeViewImmediate(it) }
            } catch (_: Exception) {
            } finally {
                statusPillView = null
            }
            removeDialogCardOnly()
            isPromptVisible = false
        }
    }

    private fun executeHomeCut(): Pair<Boolean, String> {
        return try {
            val globalOk = performGlobalAction(GLOBAL_ACTION_HOME)
            if (globalOk) {
                true to "GLOBAL_ACTION_HOME"
            } else {
                val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(homeIntent)
                true to "HOME_INTENT"
            }
        } catch (_: Exception) {
            false to "FAILED"
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val now = System.currentTimeMillis()
        scrollCount = 0
        lastActivityTime = now
        activeTargetPackage = ""
        isPromptVisible = false
        saveTelemetry("Servicio conectado y listo")
        showStatusPill(
            text = "AntiScroll ACTIVO (${getMaxScrolls()} scrolls)",
            bgColorHex = "#E616A34A",
            borderColorHex = "#804ADE80",
            sparkColorHex = "#E6DCFCE7",
            durationMs = 1500L
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        try {
            val evt = event ?: return
            val now = System.currentTimeMillis()

            syncResetFlagIfRequested(now)

            if (!isProtectionEnabled()) {
                if (isPromptVisible) dismissAllDialogs()
                return
            }

            val pkg = evt.packageName?.toString() ?: return

            if (isPromptVisible) {
                if (pkg != activeTargetPackage && evt.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                    scrollCount = 0
                    activeTargetPackage = if (pkg in targetPackages) pkg else ""
                    blockCooldownUntil = now + 800L
                    dismissAllDialogs()
                    saveTelemetry("Alerta cerrada al salir de la app")
                    return
                }
                return
            }

            if (pkg !in targetPackages) {
                if (activeTargetPackage.isNotEmpty() && scrollCount > 0 && now >= blockCooldownUntil) {
                    scrollCount = 0
                    activeTargetPackage = ""
                    saveTelemetry("Racha reiniciada al salir de app objetivo")
                }
                return
            }

            if (now < blockCooldownUntil) return

            val packageChangedOrExpired = activeTargetPackage != pkg ||
                (lastActivityTime > 0L && now - lastActivityTime > getResetWindowMs())

            if (packageChangedOrExpired) {
                scrollCount = 0
                activeTargetPackage = pkg
                appEntryGraceUntil = now + entryGraceDurationMs
                lastActivityTime = now
                if (evt.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                    return
                }
            } else if (evt.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                appEntryGraceUntil = now + entryGraceDurationMs
                lastActivityTime = now
                return
            }

            if (now < appEntryGraceUntil) return

            if (!isMeaningfulScrollEvent(evt)) return

            if (now - lastCountTime < getCooldownMs()) return

            lastCountTime = now
            lastActivityTime = now
            activeTargetPackage = pkg
            scrollCount++

            val max = getMaxScrolls()

            if (scrollCount >= max) {
                scrollCount = 0
                blockCooldownUntil = now + 1_500L
                showStepOnePrompt(pkg, max)
            } else {
                val nearLimit = scrollCount >= max - 1
                val bgColor = if (nearLimit) "#E6D97706" else "#E618181B"
                val borderColor = if (nearLimit) "#80FBBF24" else "#38FFFFFF"
                val sparkColor = if (nearLimit) "#F2FEF3C7" else "#D9FDE047"
                showStatusPill(
                    text = "AntiScroll: $scrollCount / $max",
                    bgColorHex = bgColor,
                    borderColorHex = borderColor,
                    sparkColorHex = sparkColor,
                    durationMs = 950L
                )
                saveTelemetry("Scroll $scrollCount/$max en $pkg")
            }
        } catch (e: Exception) {
            saveTelemetry("Error: ${e.message}")
        }
    }

    override fun onInterrupt() {
        removeAllOverlays()
        saveTelemetry("Servicio interrumpido por el sistema")
    }

    override fun onUnbind(intent: Intent?): Boolean {
        removeAllOverlays()
        saveTelemetry("Servicio desvinculado")
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        removeAllOverlays()
        super.onDestroy()
    }
}