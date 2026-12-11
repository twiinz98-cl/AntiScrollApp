package com.antiscroll.app

import android.accessibilityservice.AccessibilityServiceInfo
import android.animation.ValueAnimator
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.CheckBox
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
    private val defaultMaxScrolls = 10

    private val colorBg = Color.parseColor("#0B0D12")
    private val colorSurface = Color.parseColor("#141821")
    private val colorSurfaceElevated = Color.parseColor("#1B202C")
    private val colorInset = Color.parseColor("#10131A")
    private val colorDialogBg = Color.parseColor("#141821")
    private val colorBorder = Color.parseColor("#272E3F")
    private val colorBorderStrong = Color.parseColor("#384259")
    private val colorDivider = Color.parseColor("#212736")

    private val colorTextPrimary = Color.parseColor("#F8FAFC")
    private val colorTextSecondary = Color.parseColor("#94A3B8")
    private val colorTextMuted = Color.parseColor("#64748B")

    private val colorAccentLime = Color.parseColor("#CCFF00")
    private val colorLimeGradientStart = Color.parseColor("#CCFF00")
    private val colorLimeGradientEnd = Color.parseColor("#65A30D")
    private val colorAccentCyan = Color.parseColor("#38BDF8")
    private val colorAccentAmber = Color.parseColor("#FBBF24")

    private var showingStatusScreen = true

    private lateinit var onboardingContainer: LinearLayout
    private lateinit var statusScreenContainer: LinearLayout
    private lateinit var settingsPanelContainer: LinearLayout

    // Controles del flujo inicial
    private lateinit var tvOnboardingHint: TextView
    private lateinit var btnOpenBattery: Button
    private lateinit var cbBatteryAndRestrictedVerified: CheckBox
    private lateinit var accessibilityStepContainer: LinearLayout
    private lateinit var tvAccessibilityStepStatus: TextView
    private lateinit var btnOpenAccessibility: Button

    // Controles de pantalla de estado
    private lateinit var tvOperationalPill: TextView
    private lateinit var tvStatusHeadline: TextView
    private lateinit var tvStatusDetail: TextView
    private lateinit var btnQuickToggleStatus: Button
    private lateinit var radarSphereView: RadarSphereView
    private lateinit var tvRadarActiveBrace: TextView
    private lateinit var tvRadarRealtimeDash: TextView
    private lateinit var tvStatusMetricLimit: TextView
    private lateinit var tvStatusMetricStreak: TextView
    private lateinit var tvStatusMetricCuts: TextView

    // Controles de ajustes y actividad
    private lateinit var btnBackToStatus: Button
    private lateinit var switchProtection: Switch
    private lateinit var tvPanelStateLabel: TextView
    private lateinit var tvPanelStateHint: TextView
    private lateinit var btnPanelBattery: Button
    private lateinit var btnPanelAccessibility: Button

    private lateinit var tvMaxScrollsLabel: TextView
    private lateinit var tvMaxScrollsPill: TextView
    private lateinit var tvCooldownLabel: TextView
    private lateinit var tvCooldownPill: TextView
    private lateinit var tvResetWindowLabel: TextView
    private lateinit var tvResetWindowPill: TextView
    private lateinit var seekMaxScrolls: SeekBar
    private lateinit var seekCooldown: SeekBar
    private lateinit var seekResetWindow: SeekBar

    private lateinit var tvStatCurrentStreak: TextView
    private lateinit var tvStatPrompts: TextView
    private lateinit var tvStatCancels: TextView
    private lateinit var tvStatBlocks: TextView
    private lateinit var tvStatLastEvent: TextView
    private lateinit var btnResetStats: Button

    private fun getPrefs(): SharedPreferences =
        getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    private fun ensureDefaultScrollLimit() {
        val prefs = getPrefs()
        if (!prefs.contains("max_scrolls")) {
            prefs.edit().putInt("max_scrolls", defaultMaxScrolls).apply()
        }
    }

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

    private fun makeGradientCardDrawable(
        topColor: Int,
        bottomColor: Int,
        strokeColor: Int,
        cornerRadiusPx: Float = 28f,
        strokeWidthPx: Int = 2
    ): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(topColor, bottomColor)
    ).apply {
        cornerRadius = cornerRadiusPx
        setStroke(strokeWidthPx, strokeColor)
    }

    private fun makeLimeGradientPillDrawable(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.LEFT_RIGHT,
        intArrayOf(colorLimeGradientStart, colorLimeGradientEnd)
    ).apply {
        cornerRadius = 999f
        setStroke(2, colorAccentLime)
    }

    private fun makePillDrawable(
        fillColor: Int,
        strokeColor: Int,
        strokeWidthPx: Int = 2
    ): GradientDrawable = GradientDrawable().apply {
        setColor(fillColor)
        cornerRadius = 999f
        setStroke(strokeWidthPx, strokeColor)
    }

    private fun createSectionCard(
        fillColor: Int = colorSurface,
        strokeColor: Int = colorBorder
    ): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = makeCardDrawable(
            fillColor = fillColor,
            strokeColor = strokeColor,
            cornerRadiusPx = 28f,
            strokeWidthPx = 2
        )
        setPadding(32, 28, 32, 30)
    }

    private fun createSectionEyebrow(
        textLabel: String,
        accentColor: Int = colorAccentCyan
    ): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, 0, 0, 16)

        val dot = View(this@MainActivity).apply {
            background = makePillDrawable(accentColor, accentColor, 0)
            layoutParams = LinearLayout.LayoutParams(10, 10).apply {
                marginEnd = 10
            }
        }

        val tv = TextView(this@MainActivity).apply {
            text = textLabel.uppercase(Locale.getDefault())
            textSize = 11f
            letterSpacing = 0.14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(accentColor)
        }

        addView(dot)
        addView(tv)
    }

    private fun createDividerView(bottomMarginPx: Int = 14, topMarginPx: Int = 14): View =
        View(this).apply {
            setBackgroundColor(colorDivider)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                2
            ).apply {
                topMargin = topMarginPx
                bottomMargin = bottomMarginPx
            }
        }

    private fun createInfoButton(onClick: () -> Unit): TextView = TextView(this).apply {
        text = "ⓘ"
        textSize = 15f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(colorAccentCyan)
        gravity = Gravity.CENTER
        background = makePillDrawable(colorSurfaceElevated, colorBorderStrong, 1)
        setPadding(20, 8, 20, 8)
        setOnClickListener { onClick() }
    }

    private class RadarSphereView(context: Context) : View(context) {

        private val activeWaveColor = Color.parseColor("#CCFF00")
        private val activeOuterRing = Color.parseColor("#84CC16")
        private val activeFill = Color.parseColor("#111A14")
        private val activeGridColor = Color.parseColor("#2A3B28")

        private val inactiveFill = Color.parseColor("#11141B")
        private val inactiveBorder = Color.parseColor("#252C3B")
        private val inactiveDetail = Color.parseColor("#313A4E")

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        }
        private val dashedRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
            pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
        }
        private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }

        private val clipPath = Path()
        private var isRadarActive = false
        private var phase = 0f

        private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2_400L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                phase = anim.animatedValue as Float
                invalidate()
            }
        }

        fun setRadarActive(active: Boolean) {
            if (isRadarActive == active) {
                if (active && !animator.isStarted) {
                    animator.start()
                }
                return
            }
            isRadarActive = active
            if (active) {
                if (!animator.isStarted) {
                    animator.start()
                } else if (animator.isPaused) {
                    animator.resume()
                }
            } else {
                animator.cancel()
                phase = 0f
            }
            invalidate()
        }

        fun pauseAnimation() {
            if (animator.isRunning) animator.pause()
        }

        fun resumeIfActive() {
            if (isRadarActive && animator.isPaused) {
                animator.resume()
            } else if (isRadarActive && !animator.isStarted) {
                animator.start()
            }
        }

        fun releaseAnimation() {
            animator.cancel()
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            val cx = w / 2f
            val cy = h / 2f
            val r = (minOf(w, h) / 2f) - 4f
            clipPath.reset()
            if (r > 0f) {
                clipPath.addCircle(cx, cy, r, Path.Direction.CW)
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val maxR = (minOf(width, height) / 2f) - 4f
            if (maxR <= 6f) return

            bgPaint.color = if (isRadarActive) activeFill else inactiveFill
            canvas.drawCircle(cx, cy, maxR, bgPaint)

            val saved = canvas.save()
            canvas.clipPath(clipPath)

            gridPaint.color = if (isRadarActive) activeGridColor else inactiveDetail
            gridPaint.alpha = if (isRadarActive) 150 else 95
            canvas.drawLine(cx - maxR, cy, cx + maxR, cy, gridPaint)
            canvas.drawLine(cx, cy - maxR, cx, cy + maxR, gridPaint)

            dashedRingPaint.color = if (isRadarActive) activeGridColor else inactiveDetail
            dashedRingPaint.alpha = if (isRadarActive) 165 else 95
            canvas.drawCircle(cx, cy, maxR * 0.62f, dashedRingPaint)

            if (isRadarActive) {
                val waves = 3
                for (i in 0 until waves) {
                    val p = (phase + i.toFloat() / waves) % 1f
                    val minR = maxR * 0.14f
                    val radius = minR + (maxR - minR) * p
                    val alpha = ((1f - p) * 200f).toInt().coerceIn(0, 255)

                    wavePaint.color = activeWaveColor
                    wavePaint.alpha = alpha
                    wavePaint.strokeWidth = 2.4f + (1f - p) * 2f
                    canvas.drawCircle(cx, cy, radius, wavePaint)
                }

                corePaint.color = activeWaveColor
                corePaint.alpha = 45
                canvas.drawCircle(cx, cy, maxR * 0.20f, corePaint)

                corePaint.color = activeWaveColor
                corePaint.alpha = 230
                canvas.drawCircle(cx, cy, maxR * 0.095f, corePaint)
            } else {
                corePaint.color = inactiveDetail
                corePaint.alpha = 120
                canvas.drawCircle(cx, cy, maxR * 0.095f, corePaint)
            }

            canvas.restoreToCount(saved)

            borderPaint.color = if (isRadarActive) activeOuterRing else inactiveBorder
            borderPaint.alpha = if (isRadarActive) 210 else 255
            canvas.drawCircle(cx, cy, maxR, borderPaint)
        }

        override fun onDetachedFromWindow() {
            animator.cancel()
            super.onDetachedFromWindow()
        }
    }

    private fun showHowItWorksDialog() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(colorDialogBg)
            setPadding(44, 38, 44, 24)
        }

        val tvHeading = TextView(this).apply {
            text = "¿Cómo funciona AntiScroll?"
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            setPadding(0, 0, 0, 18)
        }
        container.addView(tvHeading)

        val steps = listOf(
            "1. AntiScroll detecta tus deslizamientos." to
                "Observa los movimientos en las apps configuradas de forma discreta.",
            "2. Cuenta los movimientos que cumplen las condiciones establecidas." to
                "Aplica intervalo mínimo, filtro de movimiento y reinicio por inactividad.",
            "3. Cuando alcanzas el límite, muestra una pausa." to
                "Te presenta una pausa clara para decidir si cortas o continúas.",
            "4. Puedes ajustar el comportamiento desde Ajustes." to
                "Cambia el límite (10 por defecto), revisa actividad o pausa la protección."
        )

        steps.forEachIndexed { idx, (title, desc) ->
            val tvStepTitle = TextView(this).apply {
                text = title
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(colorTextPrimary)
                setPadding(0, if (idx == 0) 0 else 14, 0, 4)
            }
            val tvStepDesc = TextView(this).apply {
                text = desc
                textSize = 13f
                setTextColor(colorTextSecondary)
                setLineSpacing(5f, 1.15f)
            }
            container.addView(tvStepTitle)
            container.addView(tvStepDesc)
        }

        val dialog = AlertDialog.Builder(this)
            .setView(container)
            .setPositiveButton("Entendido", null)
            .create()

        dialog.show()
        dialog.window?.setBackgroundDrawable(
            makeCardDrawable(colorDialogBg, colorBorderStrong, 28f, 2)
        )
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(colorAccentLime)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ensureDefaultScrollLimit()

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(colorBg)
            setPadding(28, 38, 28, 56)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val gap = { bottom: Int ->
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = bottom
            }
        }

        buildOnboardingSection(root, gap)
        buildStatusScreenSection(root, gap)
        buildSettingsPanelSection(root, gap)

        scrollView.addView(root)
        setContentView(scrollView)

        syncSlidersFromPrefs()
        refreshUi()
    }

    override fun onResume() {
        super.onResume()
        ensureDefaultScrollLimit()
        syncSlidersFromPrefs()
        refreshUi()
        if (::radarSphereView.isInitialized && showingStatusScreen) {
            radarSphereView.resumeIfActive()
        }
    }

    override fun onPause() {
        if (::radarSphereView.isInitialized) {
            radarSphereView.pauseAnimation()
        }
        super.onPause()
    }

    override fun onDestroy() {
        if (::radarSphereView.isInitialized) {
            radarSphereView.releaseAnimation()
        }
        super.onDestroy()
    }

    private fun buildOnboardingSection(
        root: LinearLayout,
        gap: (Int) -> LinearLayout.LayoutParams
    ) {
        onboardingContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = gap(0)
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(4, 0, 4, 24)
        }

        val tvTitle = TextView(this).apply {
            text = "AntiScroll"
            textSize = 28f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val btnHelp = createInfoButton { showHowItWorksDialog() }

        headerRow.addView(tvTitle)
        headerRow.addView(btnHelp)

        val mainCard = createSectionCard(
            fillColor = colorSurface,
            strokeColor = colorBorderStrong
        )

        val tvCardTitle = TextView(this).apply {
            text = "Activa tu protección"
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            setPadding(0, 0, 0, 8)
        }

        tvOnboardingHint = TextView(this).apply {
            text = "Coloca la batería sin restricciones (ahorro de batería) y habilita los ajustes restringidos para la app. Verifica ambos cuando lo hayas hecho para pasar a Accesibilidad."
            textSize = 13f
            setLineSpacing(5f, 1.18f)
            setTextColor(colorTextSecondary)
            setPadding(0, 0, 0, 20)
        }

        btnOpenBattery = Button(this).apply {
            text = "Batería sin restricciones y ajustes"
            textSize = 14f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorBg)
            background = makeCardDrawable(colorAccentLime, colorAccentLime, 20f, 0)
            setPadding(24, 24, 24, 24)
            layoutParams = gap(16)
            setOnClickListener { openBatteryAndAppSettings() }
        }

        val verifiedSaved = getPrefs().getBoolean("battery_and_restricted_verified", false)
        cbBatteryAndRestrictedVerified = CheckBox(this).apply {
            text = "Verifico que coloqué la batería sin restricciones y habilité los ajustes restringidos"
            textSize = 13f
            setLineSpacing(4f, 1.15f)
            setTextColor(colorTextPrimary)
            setPadding(18, 16, 18, 16)
            background = makeCardDrawable(colorInset, colorBorder, 18f, 1)
            layoutParams = gap(20)
            isChecked = verifiedSaved
            setOnCheckedChangeListener { _, isChecked ->
                getPrefs().edit().putBoolean("battery_and_restricted_verified", isChecked).apply()
                refreshUi()
            }
        }

        accessibilityStepContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeCardDrawable(colorInset, colorBorder, 20f, 1)
            setPadding(22, 20, 22, 20)
        }

        val tvStep2Title = TextView(this).apply {
            text = "Habilitar Accesibilidad"
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            setPadding(0, 0, 0, 4)
        }

        tvAccessibilityStepStatus = TextView(this).apply {
            text = "Primero verifica la batería sin restricciones y los ajustes restringidos."
            textSize = 12f
            setLineSpacing(4f, 1.15f)
            setTextColor(colorTextSecondary)
            setPadding(0, 0, 0, 16)
        }

        btnOpenAccessibility = Button(this).apply {
            text = "Habilitar en Accesibilidad"
            textSize = 14f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorBg)
            background = makeCardDrawable(colorAccentLime, colorAccentLime, 20f, 0)
            setPadding(24, 22, 24, 22)
            setOnClickListener { openAccessibilitySettings() }
        }

        accessibilityStepContainer.addView(tvStep2Title)
        accessibilityStepContainer.addView(tvAccessibilityStepStatus)
        accessibilityStepContainer.addView(btnOpenAccessibility)

        mainCard.addView(createSectionEyebrow("Configuración inicial", colorAccentCyan))
        mainCard.addView(tvCardTitle)
        mainCard.addView(tvOnboardingHint)
        mainCard.addView(btnOpenBattery)
        mainCard.addView(cbBatteryAndRestrictedVerified)
        mainCard.addView(accessibilityStepContainer)

        onboardingContainer.addView(headerRow)
        onboardingContainer.addView(mainCard)
        root.addView(onboardingContainer)
    }

    private fun buildStatusScreenSection(
        root: LinearLayout,
        gap: (Int) -> LinearLayout.LayoutParams
    ) {
        statusScreenContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            layoutParams = gap(22)
        }

        val btnSettingsTopRight = Button(this).apply {
            text = "⚙ Ajustes"
            textSize = 12f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            background = makePillDrawable(colorSurfaceElevated, colorBorderStrong, 2)
            setPadding(24, 12, 24, 12)
            setOnClickListener {
                showingStatusScreen = false
                refreshUi()
            }
        }

        topBar.addView(btnSettingsTopRight)

        val heroCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = makeGradientCardDrawable(
                topColor = colorSurfaceElevated,
                bottomColor = colorSurface,
                strokeColor = colorBorderStrong,
                cornerRadiusPx = 28f,
                strokeWidthPx = 2
            )
            setPadding(30, 28, 30, 28)
            layoutParams = gap(26)
        }

        tvOperationalPill = TextView(this).apply {
            text = "SERVICIO OPERATIVO"
            textSize = 11f
            letterSpacing = 0.1f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(24, 10, 24, 10)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 18
            }
        }

        tvStatusHeadline = TextView(this).apply {
            text = "Servicio funcionando"
            textSize = 23f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 8)
        }

        tvStatusDetail = TextView(this).apply {
            text = "AntiScroll está activo y vigilando tus deslizamientos con límite de 10."
            textSize = 13f
            setLineSpacing(5f, 1.18f)
            setTextColor(colorTextSecondary)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 22)
        }

        btnQuickToggleStatus = Button(this).apply {
            text = "Desactivar protección"
            textSize = 14f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            background = makeCardDrawable(colorInset, colorBorderStrong, 20f, 2)
            setPadding(24, 20, 24, 20)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener {
                val next = !getPrefs().getBoolean("enabled", true)
                getPrefs().edit().putBoolean("enabled", next).apply()
                refreshUi()
            }
        }

        heroCard.addView(tvOperationalPill)
        heroCard.addView(tvStatusHeadline)
        heroCard.addView(tvStatusDetail)
        heroCard.addView(btnQuickToggleStatus)

        val bottomRadarZone = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, 4, 0, 12)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val sphereSizePx = (resources.displayMetrics.density * 124f).toInt()
        radarSphereView = RadarSphereView(this).apply {
            layoutParams = LinearLayout.LayoutParams(sphereSizePx, sphereSizePx).apply {
                bottomMargin = 14
            }
        }

        tvRadarActiveBrace = TextView(this).apply {
            text = "AntiScroll activo"
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorAccentLime)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 4)
        }

        tvRadarRealtimeDash = TextView(this).apply {
            text = "-monitoreo en tiempo real-"
            textSize = 12f
            setTextColor(colorTextSecondary)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 22
            }
        }

        val summaryStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        fun makeMiniMetric(
            valueView: TextView,
            label: String,
            accentColor: Int,
            marginEndPx: Int
        ): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = makeCardDrawable(colorSurface, colorBorder, 18f, 1)
                setPadding(12, 16, 12, 16)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = marginEndPx
                }

                valueView.apply {
                    textSize = 20f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(accentColor)
                    gravity = Gravity.CENTER
                }

                val tvLbl = TextView(this@MainActivity).apply {
                    text = label
                    textSize = 11f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(colorTextSecondary)
                    gravity = Gravity.CENTER
                    setPadding(0, 4, 0, 0)
                }

                addView(valueView)
                addView(tvLbl)
            }
        }

        tvStatusMetricLimit = TextView(this)
        tvStatusMetricStreak = TextView(this)
        tvStatusMetricCuts = TextView(this)

        summaryStrip.addView(makeMiniMetric(tvStatusMetricLimit, "LIMITE", colorAccentCyan, 10))
        summaryStrip.addView(makeMiniMetric(tvStatusMetricStreak, "RACHA", colorAccentLime, 10))
        summaryStrip.addView(makeMiniMetric(tvStatusMetricCuts, "CORTES", colorAccentAmber, 0))

        bottomRadarZone.addView(radarSphereView)
        bottomRadarZone.addView(tvRadarActiveBrace)
        bottomRadarZone.addView(tvRadarRealtimeDash)
        bottomRadarZone.addView(summaryStrip)

        statusScreenContainer.addView(topBar)
        statusScreenContainer.addView(heroCard)
        statusScreenContainer.addView(bottomRadarZone)
        root.addView(statusScreenContainer)
    }

    private fun buildSettingsPanelSection(
        root: LinearLayout,
        gap: (Int) -> LinearLayout.LayoutParams
    ) {
        settingsPanelContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = gap(0)
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(4, 0, 4, 24)
        }

        val tvPanelTitle = TextView(this).apply {
            text = "Ajustes y actividad"
            textSize = 25f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        btnBackToStatus = Button(this).apply {
            text = "Estado ✓"
            textSize = 12f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorBg)
            background = makeLimeGradientPillDrawable()
            setPadding(22, 10, 22, 10)
            setOnClickListener {
                showingStatusScreen = true
                refreshUi()
            }
        }

        headerRow.addView(tvPanelTitle)
        headerRow.addView(btnBackToStatus)

        val controlCard = createSectionCard().apply {
            layoutParams = gap(26)
        }

        tvPanelStateLabel = TextView(this).apply {
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            setPadding(0, 0, 0, 4)
        }

        tvPanelStateHint = TextView(this).apply {
            textSize = 12f
            setTextColor(colorTextSecondary)
            setPadding(0, 0, 0, 18)
        }

        switchProtection = Switch(this).apply {
            text = "Protección activa"
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            setPadding(20, 18, 20, 18)
            background = makeCardDrawable(colorInset, colorBorderStrong, 18f, 1)
            layoutParams = gap(18)
            isChecked = getPrefs().getBoolean("enabled", true)
            setOnCheckedChangeListener { _, isChecked ->
                getPrefs().edit().putBoolean("enabled", isChecked).apply()
                refreshUi()
            }
        }

        btnPanelBattery = Button(this).apply {
            text = "Batería y ajustes restringidos"
            textSize = 13f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            background = makeCardDrawable(colorSurfaceElevated, colorBorder, 18f, 1)
            setPadding(20, 18, 20, 18)
            layoutParams = gap(12)
            setOnClickListener { openBatteryAndAppSettings() }
        }

        btnPanelAccessibility = Button(this).apply {
            text = "Acceso a accesibilidad"
            textSize = 13f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            background = makeCardDrawable(colorSurfaceElevated, colorBorder, 18f, 1)
            setPadding(20, 18, 20, 18)
            setOnClickListener { openAccessibilitySettings() }
        }

        controlCard.addView(createSectionEyebrow("Estado y permisos", colorAccentCyan))
        controlCard.addView(tvPanelStateLabel)
        controlCard.addView(tvPanelStateHint)
        controlCard.addView(switchProtection)
        controlCard.addView(btnPanelBattery)
        controlCard.addView(btnPanelAccessibility)

        val configCard = createSectionCard().apply {
            layoutParams = gap(26)
        }

        fun makeSliderHeaderRow(labelView: TextView, pillView: TextView, topPadPx: Int): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, topPadPx, 0, 10)

                labelView.apply {
                    textSize = 14f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(colorTextPrimary)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = 12
                    }
                }

                pillView.apply {
                    textSize = 12f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(colorAccentCyan)
                    background = makePillDrawable(colorInset, colorBorderStrong, 1)
                    setPadding(18, 6, 18, 6)
                }

                addView(labelView)
                addView(pillView)
            }
        }

        tvMaxScrollsLabel = TextView(this)
        tvMaxScrollsPill = TextView(this)
        seekMaxScrolls = SeekBar(this).apply {
            max = 28
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val value = (progress + 2).coerceIn(2, 30)
                    tvMaxScrollsLabel.text = "Límite de deslizamientos"
                    tvMaxScrollsPill.text = "$value"
                    getPrefs().edit().putInt("max_scrolls", value).apply()
                    refreshStatusMetricsOnly()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }

        tvCooldownLabel = TextView(this)
        tvCooldownPill = TextView(this)
        seekCooldown = SeekBar(this).apply {
            max = 35
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val ms = (250L + progress * 50L).coerceIn(250L, 2_000L)
                    tvCooldownLabel.text = "Intervalo entre conteos"
                    tvCooldownPill.text = "$ms ms"
                    getPrefs().edit().putLong("cooldown_ms", ms).apply()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }

        tvResetWindowLabel = TextView(this)
        tvResetWindowPill = TextView(this)
        seekResetWindow = SeekBar(this).apply {
            max = 39
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val sec = (15L + progress * 15L).coerceIn(15L, 600L)
                    tvResetWindowLabel.text = "Reinicio de racha"
                    tvResetWindowPill.text = "${sec} s"
                    getPrefs().edit().putLong("reset_window_ms", sec * 1_000L).apply()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }

        configCard.addView(createSectionEyebrow("Parámetros de detección", colorAccentAmber))
        configCard.addView(makeSliderHeaderRow(tvMaxScrollsLabel, tvMaxScrollsPill, 0))
        configCard.addView(seekMaxScrolls)
        configCard.addView(createDividerView(16, 16))
        configCard.addView(makeSliderHeaderRow(tvCooldownLabel, tvCooldownPill, 0))
        configCard.addView(seekCooldown)
        configCard.addView(createDividerView(16, 16))
        configCard.addView(makeSliderHeaderRow(tvResetWindowLabel, tvResetWindowPill, 0))
        configCard.addView(seekResetWindow)

        val statsCard = createSectionCard()

        val statsBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeCardDrawable(colorInset, colorBorder, 20f, 1)
            setPadding(20, 18, 20, 18)
            layoutParams = gap(20)
        }

        fun makeStatLine(title: String, valueView: TextView, valueColor: Int): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL

                val tvKey = TextView(this@MainActivity).apply {
                    text = title
                    textSize = 13f
                    setTextColor(colorTextSecondary)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = 10
                    }
                }

                valueView.apply {
                    textSize = 13f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(valueColor)
                }

                addView(tvKey)
                addView(valueView)
            }
        }

        tvStatCurrentStreak = TextView(this)
        tvStatPrompts = TextView(this)
        tvStatCancels = TextView(this)
        tvStatBlocks = TextView(this)
        tvStatLastEvent = TextView(this)

        statsBox.addView(makeStatLine("Racha actual", tvStatCurrentStreak, colorAccentLime))
        statsBox.addView(createDividerView(10, 10))
        statsBox.addView(makeStatLine("Pausas mostradas", tvStatPrompts, colorAccentCyan))
        statsBox.addView(createDividerView(10, 10))
        statsBox.addView(makeStatLine("Intentos de cancelar", tvStatCancels, colorAccentAmber))
        statsBox.addView(createDividerView(10, 10))
        statsBox.addView(makeStatLine("Cortes realizados", tvStatBlocks, colorTextPrimary))
        statsBox.addView(createDividerView(12, 12))

        val tvLastEventCaption = TextView(this).apply {
            text = "Último evento"
            textSize = 11f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextMuted)
            setPadding(0, 0, 0, 4)
        }

        tvStatLastEvent.apply {
            textSize = 12f
            setLineSpacing(4f, 1.15f)
            setTextColor(colorTextSecondary)
        }

        statsBox.addView(tvLastEventCaption)
        statsBox.addView(tvStatLastEvent)

        btnResetStats = Button(this).apply {
            text = "Reiniciar estadísticas"
            textSize = 14f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            background = makeCardDrawable(colorSurfaceElevated, colorBorderStrong, 20f, 1)
            setPadding(22, 20, 22, 20)
            setOnClickListener { resetStatistics() }
        }

        statsCard.addView(createSectionEyebrow("Actividad y estadísticas", colorAccentLime))
        statsCard.addView(statsBox)
        statsCard.addView(btnResetStats)

        settingsPanelContainer.addView(headerRow)
        settingsPanelContainer.addView(controlCard)
        settingsPanelContainer.addView(configCard)
        settingsPanelContainer.addView(statsCard)
        root.addView(settingsPanelContainer)
    }

    private fun syncSlidersFromPrefs() {
        val maxVal = getMaxScrolls()
        val cdVal = getCooldownMs()
        val rwVal = getResetWindowMs() / 1_000L

        seekMaxScrolls.progress = (maxVal - 2).coerceIn(0, 28)
        seekCooldown.progress = ((cdVal - 250L) / 50L).toInt().coerceIn(0, 35)
        seekResetWindow.progress = ((rwVal - 15L) / 15L).toInt().coerceIn(0, 39)

        tvMaxScrollsLabel.text = "Límite de deslizamientos"
        tvMaxScrollsPill.text = "$maxVal"

        tvCooldownLabel.text = "Intervalo entre conteos"
        tvCooldownPill.text = "$cdVal ms"

        tvResetWindowLabel.text = "Reinicio de racha"
        tvResetWindowPill.text = "${rwVal} s"
    }

    private fun getMaxScrolls(): Int =
        getPrefs().getInt("max_scrolls", defaultMaxScrolls).coerceIn(2, 30)

    private fun getCooldownMs(): Long =
        getPrefs().getLong("cooldown_ms", 650L).coerceIn(250L, 2_000L)

    private fun getResetWindowMs(): Long =
        getPrefs().getLong("reset_window_ms", 120_000L).coerceIn(15_000L, 600_000L)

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
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
                return
            }
        } catch (_: Exception) {
        }

        try {
            val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(details)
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

    private fun styleAlertDialog(dialog: AlertDialog, positiveColor: Int) {
        dialog.window?.setBackgroundDrawable(
            makeCardDrawable(colorDialogBg, colorBorderStrong, 28f, 2)
        )
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(positiveColor)
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(colorTextSecondary)
    }

    private fun showStrictFinalResetDialog() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(colorDialogBg)
            setPadding(24, 16, 24, 8)
        }

        val dialog = AlertDialog.Builder(this)
            .setView(container)
            .setCancelable(false)
            .setPositiveButton("Aceptar") { _, _ ->
                executeStatisticsResetNow()
            }
            .setNegativeButton("Cancelar", null)
            .create()

        dialog.show()
        styleAlertDialog(dialog, colorAccentAmber)
    }

    private fun showSecondResetConfirmationDialog() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(colorDialogBg)
            setPadding(44, 38, 44, 24)
        }

        val tvHeading = TextView(this).apply {
            text = "Segunda confirmación"
            textSize = 19f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            setPadding(0, 0, 0, 12)
        }

        val tvBody = TextView(this).apply {
            text = "Si continúas, se borrarán tu racha, pausas, intentos de cancelar y cortes registrados. Perderás la referencia de cómo ha ido evolucionando tu uso."
            textSize = 14f
            setLineSpacing(5f, 1.18f)
            setTextColor(colorTextSecondary)
        }

        container.addView(tvHeading)
        container.addView(tvBody)

        val dialog = AlertDialog.Builder(this)
            .setView(container)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Continuar") { _, _ ->
                showStrictFinalResetDialog()
            }
            .create()

        dialog.show()
        styleAlertDialog(dialog, colorAccentAmber)
    }

    private fun resetStatistics() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(colorDialogBg)
            setPadding(44, 38, 44, 24)
        }

        val tvHeading = TextView(this).apply {
            text = "Reiniciar estadísticas"
            textSize = 19f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            setPadding(0, 0, 0, 12)
        }

        val tvBody = TextView(this).apply {
            text = "Si reinicias las estadísticas no sabrás tu avance sobre cómo has usado bien la app. Es esencial contar con esta información para conocer el avance de cada usuario."
            textSize = 14f
            setLineSpacing(5f, 1.18f)
            setTextColor(colorTextSecondary)
        }

        container.addView(tvHeading)
        container.addView(tvBody)

        val dialog = AlertDialog.Builder(this)
            .setView(container)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Reiniciar") { _, _ ->
                showSecondResetConfirmationDialog()
            }
            .create()

        dialog.show()
        styleAlertDialog(dialog, colorAccentAmber)
    }

    private fun executeStatisticsResetNow() {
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

    private fun refreshStatusMetricsOnly() {
        val prefs = getPrefs()
        tvStatusMetricLimit.text = "${getMaxScrolls()}"
        tvStatusMetricStreak.text = "${prefs.getInt("current_count", 0)}"
        tvStatusMetricCuts.text = "${prefs.getInt("total_blocks", 0)}"
    }

    private fun refreshUi() {
        val prefs = getPrefs()
        val enabled = prefs.getBoolean("enabled", true)
        val a11yOk = isAccessibilityServiceEnabled()
        val batteryOk = isIgnoringBatteryOptimizations()
        val verifiedChecked = cbBatteryAndRestrictedVerified.isChecked ||
            prefs.getBoolean("battery_and_restricted_verified", false)

        if (cbBatteryAndRestrictedVerified.isChecked != verifiedChecked) {
            cbBatteryAndRestrictedVerified.isChecked = verifiedChecked
        }

        if (a11yOk && (verifiedChecked || batteryOk)) {
            prefs.edit().putBoolean("setup_completed", true).apply()
        }

        val setupCompleted = prefs.getBoolean("setup_completed", false) && a11yOk

        if (!setupCompleted) {
            onboardingContainer.visibility = View.VISIBLE
            statusScreenContainer.visibility = View.GONE
            settingsPanelContainer.visibility = View.GONE
            radarSphereView.setRadarActive(false)

            val canEnableAccessibility = verifiedChecked || batteryOk
            btnOpenAccessibility.isEnabled = canEnableAccessibility
            btnOpenAccessibility.alpha = if (canEnableAccessibility) 1.0f else 0.45f
            tvAccessibilityStepStatus.text = if (canEnableAccessibility) {
                "Verificación lista. Toca aquí y activa AntiScroll en Accesibilidad."
            } else {
                "Primero coloca la batería sin restricciones y habilita los ajustes restringidos, luego marca la verificación."
            }
            return
        }

        onboardingContainer.visibility = View.GONE
        if (showingStatusScreen) {
            statusScreenContainer.visibility = View.VISIBLE
            settingsPanelContainer.visibility = View.GONE
        } else {
            statusScreenContainer.visibility = View.GONE
            settingsPanelContainer.visibility = View.VISIBLE
        }

        if (switchProtection.isChecked != enabled) {
            switchProtection.isChecked = enabled
        }

        refreshStatusMetricsOnly()

        val radarActive = enabled && showingStatusScreen
        radarSphereView.setRadarActive(radarActive)

        if (enabled) {
            tvOperationalPill.text = "SERVICIO OPERATIVO"
            tvOperationalPill.setTextColor(colorBg)
            tvOperationalPill.background = makeLimeGradientPillDrawable()
            tvStatusHeadline.text = "Servicio funcionando"
            tvStatusDetail.text = "AntiScroll está activo y vigilando tus deslizamientos con límite de ${getMaxScrolls()}."
            btnQuickToggleStatus.text = "Desactivar protección"
            tvPanelStateLabel.text = "Protección activa y funcionando"
            tvPanelStateHint.text = "Servicio vinculado · Límite actual: ${getMaxScrolls()} deslizamientos"
            tvRadarActiveBrace.text = "{AntiScroll activo}"
            tvRadarActiveBrace.setTextColor(colorAccentLime)
            tvRadarRealtimeDash.text = "-monitoreo en tiempo real-"
            tvRadarRealtimeDash.setTextColor(colorTextSecondary)
        } else {
            tvOperationalPill.text = "PROTECCIÓN EN PAUSA"
            tvOperationalPill.setTextColor(colorAccentAmber)
            tvOperationalPill.background = makePillDrawable(colorInset, colorAccentAmber, 2)
            tvStatusHeadline.text = "Servicio en pausa"
            tvStatusDetail.text = "AntiScroll está en pausa y no está vigilando deslizamientos con límite de ${getMaxScrolls()}."
            btnQuickToggleStatus.text = "Activar protección"
            tvPanelStateLabel.text = "Protección en pausa"
            tvPanelStateHint.text = "El conteo y las pausas están detenidos temporalmente"
            tvRadarActiveBrace.text = "{AntiScroll inactivo}"
            tvRadarActiveBrace.setTextColor(colorTextMuted)
            tvRadarRealtimeDash.text = "-monitoreo detenido-"
            tvRadarRealtimeDash.setTextColor(colorTextMuted)
        }

        btnPanelBattery.text = if (batteryOk) {
            "✓ Batería sin restricciones · Configurado"
        } else {
            "Batería y ajustes restringidos"
        }

        btnPanelAccessibility.text = if (a11yOk) {
            "✓ Accesibilidad · Activo"
        } else {
            "Acceso a accesibilidad"
        }

        val currentCount = prefs.getInt("current_count", 0)
        val totalPrompts = prefs.getInt("total_prompts", 0)
        val totalCancels = prefs.getInt("total_cancels", 0)
        val totalBlocks = prefs.getInt("total_blocks", 0)
        val lastStatus = prefs.getString("last_status", "Sin actividad aún") ?: "Sin actividad aún"
        val lastTs = formatTimestamp(prefs.getLong("last_ts", 0L))

        tvStatCurrentStreak.text = "$currentCount"
        tvStatPrompts.text = "$totalPrompts"
        tvStatCancels.text = "$totalCancels"
        tvStatBlocks.text = "$totalBlocks"
        tvStatLastEvent.text = "[$lastTs] $lastStatus"
    }
}