package com.antiscroll.app

import android.accessibilityservice.AccessibilityServiceInfo
import android.animation.ValueAnimator
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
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

    private val colorBg = Color.parseColor("#0F1115")
    private val colorSurface = Color.parseColor("#171A21")
    private val colorSurfaceAlt = Color.parseColor("#1E232D")
    private val colorDialogBg = Color.parseColor("#151922")
    private val colorBorder = Color.parseColor("#2A303C")
    private val colorTextPrimary = Color.parseColor("#F4F4F6")
    private val colorTextSecondary = Color.parseColor("#9CA3AF")
    private val colorAccentLime = Color.parseColor("#CCFF00")
    private val colorAccentAmber = Color.parseColor("#FBBF24")
    private val colorAccentDanger = Color.parseColor("#EF4444")

    private var showingStatusScreen = true

    private lateinit var onboardingContainer: LinearLayout
    private lateinit var statusScreenContainer: LinearLayout
    private lateinit var settingsPanelContainer: LinearLayout

    private lateinit var tvOnboardingHint: TextView
    private lateinit var btnOpenBattery: Button
    private lateinit var cbBatteryAndRestrictedVerified: CheckBox
    private lateinit var accessibilityStepContainer: LinearLayout
    private lateinit var tvAccessibilityStepStatus: TextView
    private lateinit var btnOpenAccessibility: Button

    private lateinit var tvStatusScreenBadge: TextView
    private lateinit var tvStatusHeadline: TextView
    private lateinit var tvStatusDetail: TextView
    private lateinit var tvStatusMetricLimit: TextView
    private lateinit var tvStatusMetricCuts: TextView
    private lateinit var tvStatusMetricStreak: TextView
    private lateinit var btnQuickToggleStatus: Button
    private lateinit var radarSphereView: RadarSphereView
    private lateinit var tvRadarCaption: TextView

    private lateinit var btnBackToStatus: Button
    private lateinit var switchProtection: Switch
    private lateinit var tvPanelStateLabel: TextView
    private lateinit var btnPanelBattery: Button
    private lateinit var btnPanelAccessibility: Button

    private lateinit var tvMaxScrollsLabel: TextView
    private lateinit var tvCooldownLabel: TextView
    private lateinit var tvResetWindowLabel: TextView
    private lateinit var seekMaxScrolls: SeekBar
    private lateinit var seekCooldown: SeekBar
    private lateinit var seekResetWindow: SeekBar

    private lateinit var tvStatsDetail: TextView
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
        cornerRadiusPx: Float = 26f,
        strokeWidthPx: Int = 2
    ): GradientDrawable = GradientDrawable().apply {
        setColor(fillColor)
        cornerRadius = cornerRadiusPx
        setStroke(strokeWidthPx, strokeColor)
    }

    private fun makePillDrawable(fillColor: Int, strokeColor: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(fillColor)
            cornerRadius = 999f
            setStroke(2, strokeColor)
        }

    private fun createCard(
        fillColor: Int = colorSurface,
        strokeColor: Int = colorBorder,
        paddingHoriz: Int = 28,
        paddingVert: Int = 24
    ): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = makeCardDrawable(fillColor = fillColor, strokeColor = strokeColor)
        setPadding(paddingHoriz, paddingVert, paddingHoriz, paddingVert)
    }

    private fun createInfoButton(onClick: () -> Unit): TextView = TextView(this).apply {
        text = "ⓘ"
        textSize = 15f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(colorAccentLime)
        gravity = Gravity.CENTER
        background = makePillDrawable(colorSurfaceAlt, colorBorder)
        setPadding(18, 6, 18, 6)
        setOnClickListener { onClick() }
    }

    /**
     * Esfera circular tipo radar en la zona inferior: cuando está activa, los anillos
     * se expanden dentro del límite circular y se desvanecen; al desactivar, pierde
     * movimiento y queda en tono apagado sin color vivo.
     */
    private class RadarSphereView(context: Context) : View(context) {

        private val activeColor = Color.parseColor("#CCFF00")
        private val activeCoreFill = Color.parseColor("#182212")
        private val inactiveFill = Color.parseColor("#14171E")
        private val inactiveStroke = Color.parseColor("#2A303C")
        private val inactiveRingColor = Color.parseColor("#3A4150")

        private val sphereBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val sphereBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.2f
        }
        private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        private val clipCirclePath = Path()
        private var isRadarActive = false
        private var phase = 0f

        private val radarAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2_100L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                phase = anim.animatedValue as Float
                invalidate()
            }
        }

        fun setRadarActive(active: Boolean) {
            if (isRadarActive == active) {
                if (active && !radarAnimator.isStarted) {
                    radarAnimator.start()
                }
                return
            }
            isRadarActive = active
            if (active) {
                if (!radarAnimator.isStarted) {
                    radarAnimator.start()
                } else if (radarAnimator.isPaused) {
                    radarAnimator.resume()
                }
            } else {
                radarAnimator.cancel()
                phase = 0f
            }
            invalidate()
        }

        fun pauseAnimation() {
            if (radarAnimator.isRunning) {
                radarAnimator.pause()
            }
        }

        fun resumeIfActive() {
            if (isRadarActive && radarAnimator.isPaused) {
                radarAnimator.resume()
            } else if (isRadarActive && !radarAnimator.isStarted) {
                radarAnimator.start()
            }
        }

        fun releaseAnimation() {
            radarAnimator.cancel()
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            val cx = w / 2f
            val cy = h / 2f
            val radius = (minOf(w, h) / 2f) - 4f
            clipCirclePath.reset()
            if (radius > 0f) {
                clipCirclePath.addCircle(cx, cy, radius, Path.Direction.CW)
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val maxRadius = (minOf(width, height) / 2f) - 4f
            if (maxRadius <= 4f) return

            sphereBgPaint.color = if (isRadarActive) activeCoreFill else inactiveFill
            canvas.drawCircle(cx, cy, maxRadius, sphereBgPaint)

            val saveCount = canvas.save()
            canvas.clipPath(clipCirclePath)

            if (isRadarActive) {
                val ringCount = 3
                for (i in 0 until ringCount) {
                    val progress = (phase + (i.toFloat() / ringCount)) % 1f
                    val minR = maxRadius * 0.14f
                    val radius = minR + (maxRadius - minR) * progress
                    val alpha = ((1f - progress) * 195f).toInt().coerceIn(0, 255)

                    ringPaint.color = activeColor
                    ringPaint.alpha = alpha
                    ringPaint.strokeWidth = 2.5f + (1f - progress) * 2f
                    canvas.drawCircle(cx, cy, radius, ringPaint)
                }

                corePaint.color = activeColor
                corePaint.alpha = 215
                canvas.drawCircle(cx, cy, maxRadius * 0.11f, corePaint)
            } else {
                ringPaint.color = inactiveRingColor
                ringPaint.alpha = 90
                ringPaint.strokeWidth = 2f
                canvas.drawCircle(cx, cy, maxRadius * 0.55f, ringPaint)

                corePaint.color = inactiveRingColor
                corePaint.alpha = 110
                canvas.drawCircle(cx, cy, maxRadius * 0.10f, corePaint)
            }

            canvas.restoreToCount(saveCount)

            sphereBorderPaint.color = if (isRadarActive) activeColor else inactiveStroke
            sphereBorderPaint.alpha = if (isRadarActive) 220 else 255
            canvas.drawCircle(cx, cy, maxRadius, sphereBorderPaint)
        }

        override fun onDetachedFromWindow() {
            radarAnimator.cancel()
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
            setPadding(0, 0, 0, 16)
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
                setPadding(0, if (idx == 0) 0 else 12, 0, 3)
            }
            val tvStepDesc = TextView(this).apply {
                text = desc
                textSize = 13f
                setTextColor(colorTextSecondary)
                setLineSpacing(4f, 1.15f)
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
            makeCardDrawable(colorDialogBg, colorBorder, 28f, 2)
        )
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(colorAccentLime)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ensureDefaultScrollLimit()

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(colorBg)
            setPadding(26, 34, 26, 48)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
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
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(4, 0, 4, 18)
        }

        val tvTitle = TextView(this).apply {
            text = "AntiScroll"
            textSize = 27f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val btnHelp = createInfoButton { showHowItWorksDialog() }

        headerRow.addView(tvTitle)
        headerRow.addView(btnHelp)

        val mainCard = createCard(
            fillColor = colorSurfaceAlt,
            strokeColor = colorBorder,
            paddingHoriz = 28,
            paddingVert = 26
        )

        val tvSectionTag = TextView(this).apply {
            text = "ACTIVAR TU PROTECCIÓN"
            textSize = 11f
            letterSpacing = 0.12f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorAccentLime)
            setPadding(0, 0, 0, 8)
        }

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
            setLineSpacing(5f, 1.15f)
            setTextColor(colorTextSecondary)
            setPadding(0, 0, 0, 18)
        }

        btnOpenBattery = Button(this).apply {
            text = "Batería sin restricciones y ajustes"
            textSize = 14f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorBg)
            background = makeCardDrawable(colorAccentLime, colorAccentLime, 18f, 0)
            setPadding(22, 22, 22, 22)
            layoutParams = gap(14)
            setOnClickListener { openBatteryAndAppSettings() }
        }

        val verifiedSaved = getPrefs().getBoolean("battery_and_restricted_verified", false)
        cbBatteryAndRestrictedVerified = CheckBox(this).apply {
            text = "Verifico que coloqué la batería sin restricciones y habilité los ajustes restringidos"
            textSize = 13f
            setTextColor(colorTextPrimary)
            setPadding(14, 12, 14, 12)
            background = makeCardDrawable(colorSurface, colorBorder, 16f, 1)
            layoutParams = gap(18)
            isChecked = verifiedSaved
            setOnCheckedChangeListener { _, isChecked ->
                getPrefs().edit().putBoolean("battery_and_restricted_verified", isChecked).apply()
                refreshUi()
            }
        }

        accessibilityStepContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeCardDrawable(colorSurface, colorBorder, 18f, 1)
            setPadding(20, 18, 20, 18)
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
            setTextColor(colorTextSecondary)
            setPadding(0, 0, 0, 14)
        }

        btnOpenAccessibility = Button(this).apply {
            text = "Habilitar en Accesibilidad"
            textSize = 14f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorBg)
            background = makeCardDrawable(colorAccentLime, colorAccentLime, 18f, 0)
            setPadding(22, 20, 22, 20)
            setOnClickListener { openAccessibilitySettings() }
        }

        accessibilityStepContainer.addView(tvStep2Title)
        accessibilityStepContainer.addView(tvAccessibilityStepStatus)
        accessibilityStepContainer.addView(btnOpenAccessibility)

        mainCard.addView(tvSectionTag)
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
            visibility = View.GONE
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(4, 0, 4, 4)
        }

        val tvBrandTitle = TextView(this).apply {
            text = "AntiScroll"
            textSize = 27f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        tvStatusScreenBadge = TextView(this).apply {
            text = "ACTIVO"
            textSize = 11f
            letterSpacing = 0.08f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorBg)
            background = makePillDrawable(colorAccentLime, colorAccentLime)
            setPadding(18, 8, 18, 8)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = 10
            }
        }

        val btnSettingsTopRight = Button(this).apply {
            text = "⚙ Ajustes"
            textSize = 12f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            background = makePillDrawable(colorSurfaceAlt, colorBorder)
            setPadding(22, 10, 22, 10)
            setOnClickListener {
                showingStatusScreen = false
                refreshUi()
            }
        }

        topBar.addView(tvBrandTitle)
        topBar.addView(tvStatusScreenBadge)
        topBar.addView(btnSettingsTopRight)

        val tvControlSubtitle = TextView(this).apply {
            text = "CONTROL INTELIGENTE"
            textSize = 11f
            letterSpacing = 0.14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextSecondary)
            setPadding(4, 0, 4, 16)
        }

        val heroCard = createCard(
            fillColor = colorSurfaceAlt,
            strokeColor = colorAccentLime,
            paddingHoriz = 28,
            paddingVert = 24
        ).apply {
            layoutParams = gap(18)
        }

        val tvShieldBadge = TextView(this).apply {
            text = "✓ SERVICIO OPERATIVO"
            textSize = 11f
            letterSpacing = 0.1f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorAccentLime)
            background = makePillDrawable(colorSurface, colorAccentLime)
            setPadding(20, 8, 20, 8)
            layoutParams = gap(14)
        }

        tvStatusHeadline = TextView(this).apply {
            text = "Servicio funcionando en buen estado"
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            setLineSpacing(4f, 1.12f)
            setPadding(0, 0, 0, 6)
        }

        tvStatusDetail = TextView(this).apply {
            text = "AntiScroll está activo y vigilando tus deslizamientos con límite de 10."
            textSize = 13f
            setLineSpacing(5f, 1.15f)
            setTextColor(colorTextSecondary)
            setPadding(0, 0, 0, 18)
        }

        val summaryStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = gap(18)
        }

        fun makeMiniMetric(valueView: TextView, label: String, marginEndPx: Int): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = makeCardDrawable(colorSurface, colorBorder, 16f, 1)
                setPadding(12, 12, 12, 12)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = marginEndPx
                }

                valueView.apply {
                    textSize = 19f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(colorAccentLime)
                    gravity = Gravity.CENTER
                }

                val tvLbl = TextView(this@MainActivity).apply {
                    text = label
                    textSize = 11f
                    setTextColor(colorTextSecondary)
                    gravity = Gravity.CENTER
                    setPadding(0, 2, 0, 0)
                }

                addView(valueView)
                addView(tvLbl)
            }
        }

        tvStatusMetricLimit = TextView(this)
        tvStatusMetricStreak = TextView(this)
        tvStatusMetricCuts = TextView(this)

        summaryStrip.addView(makeMiniMetric(tvStatusMetricLimit, "Límite", 8))
        summaryStrip.addView(makeMiniMetric(tvStatusMetricStreak, "Racha", 8))
        summaryStrip.addView(makeMiniMetric(tvStatusMetricCuts, "Cortes", 0))

        btnQuickToggleStatus = Button(this).apply {
            text = "Desactivar protección"
            textSize = 14f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            background = makeCardDrawable(colorSurface, colorBorder, 18f, 1)
            setPadding(22, 18, 22, 18)
            setOnClickListener {
                val next = !getPrefs().getBoolean("enabled", true)
                getPrefs().edit().putBoolean("enabled", next).apply()
                refreshUi()
            }
        }

        heroCard.addView(tvShieldBadge)
        heroCard.addView(tvStatusHeadline)
        heroCard.addView(tvStatusDetail)
        heroCard.addView(summaryStrip)
        heroCard.addView(btnQuickToggleStatus)

        // Zona inferior: esfera de radar contenida en su círculo
        val bottomRadarZone = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, 6, 0, 8)
        }

        val sphereSizePx = (resources.displayMetrics.density * 116f).toInt()
        radarSphereView = RadarSphereView(this).apply {
            layoutParams = LinearLayout.LayoutParams(sphereSizePx, sphereSizePx).apply {
                bottomMargin = 8
            }
        }

        tvRadarCaption = TextView(this).apply {
            text = "Radar activo"
            textSize = 12f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorAccentLime)
            gravity = Gravity.CENTER
        }

        bottomRadarZone.addView(radarSphereView)
        bottomRadarZone.addView(tvRadarCaption)

        statusScreenContainer.addView(topBar)
        statusScreenContainer.addView(tvControlSubtitle)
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
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(4, 0, 4, 18)
        }

        val tvPanelTitle = TextView(this).apply {
            text = "Ajustes y actividad"
            textSize = 24f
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
            background = makePillDrawable(colorAccentLime, colorAccentLime)
            setPadding(20, 10, 20, 10)
            setOnClickListener {
                showingStatusScreen = true
                refreshUi()
            }
        }

        headerRow.addView(tvPanelTitle)
        headerRow.addView(btnBackToStatus)

        val controlCard = createCard().apply {
            layoutParams = gap(16)
        }

        tvPanelStateLabel = TextView(this).apply {
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            setPadding(0, 0, 0, 12)
        }

        switchProtection = Switch(this).apply {
            text = "Protección activa"
            textSize = 15f
            setTextColor(colorTextPrimary)
            setPadding(18, 14, 18, 14)
            background = makeCardDrawable(colorSurfaceAlt, colorBorder, 16f, 1)
            layoutParams = gap(14)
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
            background = makeCardDrawable(colorSurfaceAlt, colorBorder, 16f, 1)
            setPadding(18, 18, 18, 18)
            layoutParams = gap(10)
            setOnClickListener { openBatteryAndAppSettings() }
        }

        btnPanelAccessibility = Button(this).apply {
            text = "Acceso a accesibilidad"
            textSize = 13f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            background = makeCardDrawable(colorSurfaceAlt, colorBorder, 16f, 1)
            setPadding(18, 18, 18, 18)
            setOnClickListener { openAccessibilitySettings() }
        }

        controlCard.addView(tvPanelStateLabel)
        controlCard.addView(switchProtection)
        controlCard.addView(btnPanelBattery)
        controlCard.addView(btnPanelAccessibility)

        val configCard = createCard().apply {
            layoutParams = gap(16)
        }

        val tvConfigHeading = TextView(this).apply {
            text = "CONFIGURACIÓN"
            textSize = 11f
            letterSpacing = 0.12f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorAccentLime)
            setPadding(0, 0, 0, 10)
        }

        tvMaxScrollsLabel = TextView(this).apply {
            textSize = 13f
            setTextColor(colorTextPrimary)
            setPadding(0, 4, 0, 6)
        }
        seekMaxScrolls = SeekBar(this).apply {
            max = 28
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val value = (progress + 2).coerceIn(2, 30)
                    tvMaxScrollsLabel.text = "Límite de deslizamientos: $value"
                    getPrefs().edit().putInt("max_scrolls", value).apply()
                    refreshStatusMetricsOnly()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }

        tvCooldownLabel = TextView(this).apply {
            textSize = 13f
            setTextColor(colorTextPrimary)
            setPadding(0, 16, 0, 6)
        }
        seekCooldown = SeekBar(this).apply {
            max = 35
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val ms = (250L + progress * 50L).coerceIn(250L, 2_000L)
                    tvCooldownLabel.text = "Intervalo entre conteos: $ms ms"
                    getPrefs().edit().putLong("cooldown_ms", ms).apply()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }

        tvResetWindowLabel = TextView(this).apply {
            textSize = 13f
            setTextColor(colorTextPrimary)
            setPadding(0, 16, 0, 6)
        }
        seekResetWindow = SeekBar(this).apply {
            max = 39
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val sec = (15L + progress * 15L).coerceIn(15L, 600L)
                    tvResetWindowLabel.text = "Reinicio de racha: ${sec} s"
                    getPrefs().edit().putLong("reset_window_ms", sec * 1_000L).apply()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }

        configCard.addView(tvConfigHeading)
        configCard.addView(tvMaxScrollsLabel)
        configCard.addView(seekMaxScrolls)
        configCard.addView(tvCooldownLabel)
        configCard.addView(seekCooldown)
        configCard.addView(tvResetWindowLabel)
        configCard.addView(seekResetWindow)

        val statsCard = createCard()

        val tvStatsHeading = TextView(this).apply {
            text = "ACTIVIDAD Y ESTADÍSTICAS"
            textSize = 11f
            letterSpacing = 0.12f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorAccentLime)
            setPadding(0, 0, 0, 10)
        }

        tvStatsDetail = TextView(this).apply {
            textSize = 13f
            setLineSpacing(6f, 1.2f)
            setTextColor(colorTextSecondary)
            background = makeCardDrawable(colorSurfaceAlt, colorBorder, 16f, 1)
            setPadding(18, 14, 18, 14)
            layoutParams = gap(14)
        }

        btnResetStats = Button(this).apply {
            text = "Reiniciar estadísticas"
            textSize = 13f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            background = makeCardDrawable(colorSurfaceAlt, colorBorder, 16f, 1)
            setPadding(20, 18, 20, 18)
            setOnClickListener { resetStatistics() }
        }

        statsCard.addView(tvStatsHeading)
        statsCard.addView(tvStatsDetail)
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

        tvMaxScrollsLabel.text = "Límite de deslizamientos: $maxVal"
        tvCooldownLabel.text = "Intervalo entre conteos: $cdVal ms"
        tvResetWindowLabel.text = "Reinicio de racha: ${rwVal} s"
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

    private fun resetStatistics() {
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
            tvStatusScreenBadge.text = "ACTIVO"
            tvStatusScreenBadge.setTextColor(colorBg)
            tvStatusScreenBadge.background = makePillDrawable(colorAccentLime, colorAccentLime)
            tvStatusHeadline.text = "Servicio funcionando en buen estado"
            tvStatusDetail.text = "AntiScroll está activo y vigilando tus deslizamientos con límite de ${getMaxScrolls()}."
            btnQuickToggleStatus.text = "Desactivar protección"
            tvPanelStateLabel.text = "Estado: Activo y funcionando"
            tvRadarCaption.text = "Radar activo"
            tvRadarCaption.setTextColor(colorAccentLime)
        } else {
            tvStatusScreenBadge.text = "PAUSADO"
            tvStatusScreenBadge.setTextColor(colorAccentAmber)
            tvStatusScreenBadge.background = makePillDrawable(colorSurfaceAlt, colorAccentAmber)
            tvStatusHeadline.text = "Protección en pausa"
            tvStatusDetail.text = "El servicio está vinculado, pero la protección está pausada. Puedes reactivarla cuando quieras."
            btnQuickToggleStatus.text = "Activar protección"
            tvPanelStateLabel.text = "Estado: Protección desactivada"
            tvRadarCaption.text = "Radar inactivo"
            tvRadarCaption.setTextColor(colorTextSecondary)
        }

        btnPanelBattery.text = if (batteryOk) {
            "Batería sin restricciones · Configurado"
        } else {
            "Batería sin restricciones y ajustes"
        }

        btnPanelAccessibility.text = if (a11yOk) {
            "Accesibilidad · Activo"
        } else {
            "Acceso a accesibilidad"
        }

        val currentCount = prefs.getInt("current_count", 0)
        val totalPrompts = prefs.getInt("total_prompts", 0)
        val totalCancels = prefs.getInt("total_cancels", 0)
        val totalBlocks = prefs.getInt("total_blocks", 0)
        val lastStatus = prefs.getString("last_status", "Sin actividad aún") ?: "Sin actividad aún"
        val lastTs = formatTimestamp(prefs.getLong("last_ts", 0L))

        tvStatsDetail.text =
            "Racha actual: $currentCount\n" +
            "Pausas mostradas: $totalPrompts\n" +
            "Intentos de cancelar: $totalCancels\n" +
            "Cortes realizados: $totalBlocks\n" +
            "Último evento ($lastTs): $lastStatus"
    }
}