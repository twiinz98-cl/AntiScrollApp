package com.antiscroll.app

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.widget.Button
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

    private var isSlidersExpanded = false
    private var isExtendedStatsVisible = false

    private lateinit var tvStatusBadge: TextView
    private lateinit var tvHeroTitle: TextView
    private lateinit var tvHeroSubtitle: TextView
    private lateinit var tvProtectionStatus: TextView
    private lateinit var btnPrimaryAction: Button
    private lateinit var switchProtection: Switch

    private lateinit var tvPrepProgress: TextView
    private lateinit var tvBatteryStatus: TextView
    private lateinit var tvAccessibilityStatus: TextView

    private lateinit var tvSummaryScrolls: TextView
    private lateinit var tvSummaryCooldown: TextView
    private lateinit var tvSummaryReset: TextView
    private lateinit var btnToggleSliders: Button
    private lateinit var slidersContainer: LinearLayout

    private lateinit var tvMaxScrollsLabel: TextView
    private lateinit var tvCooldownLabel: TextView
    private lateinit var tvResetWindowLabel: TextView
    private lateinit var seekMaxScrolls: SeekBar
    private lateinit var seekCooldown: SeekBar
    private lateinit var seekResetWindow: SeekBar

    private lateinit var tvStatStreak: TextView
    private lateinit var tvStatPrompts: TextView
    private lateinit var tvStatCuts: TextView
    private lateinit var tvExtendedStats: TextView
    private lateinit var btnToggleStats: Button
    private lateinit var btnResetStats: Button

    private fun getPrefs(): SharedPreferences =
        getSharedPreferences(prefsName, Context.MODE_PRIVATE)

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

    private fun createInfoBadgeButton(onClick: () -> Unit): TextView = TextView(this).apply {
        text = "ⓘ"
        textSize = 15f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(colorAccentLime)
        gravity = Gravity.CENTER
        background = makePillDrawable(colorSurfaceAlt, colorBorder)
        setPadding(18, 6, 18, 6)
        setOnClickListener { onClick() }
    }

    private fun showInfoDialog(
        topicTitle: String,
        currentValue: String? = null,
        whatItDoes: String
    ) {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(colorDialogBg)
            setPadding(44, 38, 44, 28)
        }

        val tvTitle = TextView(this).apply {
            text = topicTitle
            textSize = 19f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            setPadding(0, 0, 0, if (currentValue != null) 10 else 16)
        }

        container.addView(tvTitle)

        if (!currentValue.isNullOrBlank()) {
            val tvValuePill = TextView(this).apply {
                text = currentValue
                textSize = 13f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(colorBg)
                background = makePillDrawable(colorAccentLime, colorAccentLime)
                setPadding(24, 8, 24, 8)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = 18
                }
            }
            container.addView(tvValuePill)
        }

        val tvHeading = TextView(this).apply {
            text = "¿PARA QUÉ SIRVE?"
            textSize = 11f
            letterSpacing = 0.1f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorAccentLime)
            setPadding(0, 0, 0, 6)
        }

        val tvDesc = TextView(this).apply {
            text = whatItDoes
            textSize = 14f
            setLineSpacing(6f, 1.18f)
            setTextColor(colorTextPrimary)
        }

        container.addView(tvHeading)
        container.addView(tvDesc)

        val dialog = AlertDialog.Builder(this)
            .setView(container)
            .setPositiveButton("Entendido", null)
            .create()

        dialog.show()
        dialog.window?.setBackgroundDrawable(
            makeCardDrawable(
                fillColor = colorDialogBg,
                strokeColor = colorBorder,
                cornerRadiusPx = 28f,
                strokeWidthPx = 2
            )
        )
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(colorAccentLime)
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
            setPadding(0, 0, 0, 6)
        }

        val tvSubtitle = TextView(this).apply {
            text = "Guía rápida de funcionamiento"
            textSize = 13f
            setTextColor(colorTextSecondary)
            setPadding(0, 0, 0, 20)
        }

        container.addView(tvHeading)
        container.addView(tvSubtitle)

        val steps = listOf(
            "1. AntiScroll detecta tus deslizamientos." to
                "Observa el movimiento dentro de las aplicaciones seleccionadas para acompañarte sin invadir.",
            "2. Cuenta los movimientos que cumplen las condiciones establecidas." to
                "Filtra toques sueltos, respeta el intervalo entre conteos y reinicia la racha si hay pausa.",
            "3. Cuando alcanzas el límite, muestra una pausa." to
                "Te avisa con una tarjeta clara para que decidas si cortas o sigues de forma consciente.",
            "4. Puedes ajustar el comportamiento desde la pantalla principal." to
                "Cambia el límite de deslizamientos, el intervalo o el tiempo de reinicio cuando lo necesites."
        )

        steps.forEachIndexed { index, (stepTitle, stepDesc) ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.TOP
                setPadding(0, 0, 0, if (index < steps.lastIndex) 16 else 6)
            }

            val badge = TextView(this).apply {
                text = "${index + 1}"
                textSize = 12f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(colorBg)
                gravity = Gravity.CENTER
                background = makePillDrawable(colorAccentLime, colorAccentLime)
                layoutParams = LinearLayout.LayoutParams(44, 44).apply {
                    marginEnd = 16
                    topMargin = 2
                }
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val tvStepTitle = TextView(this).apply {
                text = stepTitle
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(colorTextPrimary)
                setPadding(0, 0, 0, 3)
            }

            val tvStepDesc = TextView(this).apply {
                text = stepDesc
                textSize = 13f
                setLineSpacing(4f, 1.15f)
                setTextColor(colorTextSecondary)
            }

            textCol.addView(tvStepTitle)
            textCol.addView(tvStepDesc)
            row.addView(badge)
            row.addView(textCol)
            container.addView(row)
        }

        val dialog = AlertDialog.Builder(this)
            .setView(container)
            .setPositiveButton("Entendido", null)
            .create()

        dialog.show()
        dialog.window?.setBackgroundDrawable(
            makeCardDrawable(
                fillColor = colorDialogBg,
                strokeColor = colorBorder,
                cornerRadiusPx = 28f,
                strokeWidthPx = 2
            )
        )
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(colorAccentLime)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(colorBg)
            setPadding(26, 34, 26, 48)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val gapParams = { bottom: Int ->
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = bottom
            }
        }

        // 1. Encabezado: AntiScroll + CONTROL INTELIGENTE + badge + ⓘ
        val headerTopRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(4, 0, 4, 4)
        }

        val tvAppName = TextView(this).apply {
            text = "AntiScroll"
            textSize = 27f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        tvStatusBadge = TextView(this).apply {
            text = "PENDIENTE"
            textSize = 11f
            letterSpacing = 0.08f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(20, 8, 20, 8)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = 10
            }
        }

        val btnHowItWorks = createInfoBadgeButton { showHowItWorksDialog() }.apply {
            contentDescription = "¿Cómo funciona AntiScroll?"
        }

        headerTopRow.addView(tvAppName)
        headerTopRow.addView(tvStatusBadge)
        headerTopRow.addView(btnHowItWorks)

        val tvBrandSub = TextView(this).apply {
            text = "CONTROL INTELIGENTE"
            textSize = 11f
            letterSpacing = 0.14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextSecondary)
            setPadding(4, 0, 4, 18)
        }

        root.addView(headerTopRow)
        root.addView(tvBrandSub)

        // 2. Bloque principal: Tu protección + acción directa
        val heroCard = createCard(
            fillColor = colorSurfaceAlt,
            strokeColor = colorBorder,
            paddingHoriz = 28,
            paddingVert = 24
        ).apply {
            layoutParams = gapParams(16)
        }

        tvHeroTitle = TextView(this).apply {
            text = "Tu protección"
            textSize = 21f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            setPadding(0, 0, 0, 6)
        }

        tvHeroSubtitle = TextView(this).apply {
            text = "Mantén el control. Controla cuánto contenido consumes antes de hacer una pausa."
            textSize = 13f
            setLineSpacing(5f, 1.15f)
            setTextColor(colorTextSecondary)
            setPadding(0, 0, 0, 18)
        }

        val protectionStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeCardDrawable(
                fillColor = colorSurface,
                strokeColor = colorBorder,
                cornerRadiusPx = 18f,
                strokeWidthPx = 1
            )
            setPadding(20, 14, 20, 14)
            layoutParams = gapParams(16)
        }

        val protectionTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val tvProtectionLabel = TextView(this).apply {
            text = "Protección"
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
        }

        tvProtectionStatus = TextView(this).apply {
            text = "Servicio no configurado"
            textSize = 12f
            setTextColor(colorTextSecondary)
        }

        protectionTextCol.addView(tvProtectionLabel)
        protectionTextCol.addView(tvProtectionStatus)

        switchProtection = Switch(this).apply {
            isChecked = getPrefs().getBoolean("enabled", true)
            setOnCheckedChangeListener { _, isChecked ->
                getPrefs().edit().putBoolean("enabled", isChecked).apply()
                refreshUi()
            }
        }

        protectionStrip.addView(protectionTextCol)
        protectionStrip.addView(switchProtection)

        btnPrimaryAction = Button(this).apply {
            text = "Configurar protección"
            textSize = 14f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorBg)
            background = makeCardDrawable(
                fillColor = colorAccentLime,
                strokeColor = colorAccentLime,
                cornerRadiusPx = 18f,
                strokeWidthPx = 0
            )
            setPadding(24, 22, 24, 22)
            setOnClickListener { handlePrimaryAction() }
        }

        heroCard.addView(tvHeroTitle)
        heroCard.addView(tvHeroSubtitle)
        heroCard.addView(protectionStrip)
        heroCard.addView(btnPrimaryAction)
        root.addView(heroCard)

        // 3. Preparación inicial (0/2 a 2/2) con burbujas de información al toque
        val prepCard = createCard().apply {
            layoutParams = gapParams(16)
        }

        val prepHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 14)
        }

        val tvPrepTitle = TextView(this).apply {
            text = "Preparación inicial"
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        tvPrepProgress = TextView(this).apply {
            text = "0/2"
            textSize = 12f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorAccentAmber)
            background = makePillDrawable(colorSurfaceAlt, colorAccentAmber)
            setPadding(18, 6, 18, 6)
        }

        prepHeader.addView(tvPrepTitle)
        prepHeader.addView(tvPrepProgress)

        val batteryRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeCardDrawable(
                fillColor = colorSurfaceAlt,
                strokeColor = colorBorder,
                cornerRadiusPx = 18f,
                strokeWidthPx = 1
            )
            setPadding(20, 16, 16, 16)
            layoutParams = gapParams(12)
            setOnClickListener { openBatteryAndAppSettings() }
        }

        val batteryCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 10
            }
        }

        val tvBatteryTitle = TextView(this).apply {
            text = "Batería y restricciones"
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
        }

        tvBatteryStatus = TextView(this).apply {
            text = "Permitir funcionamiento en segundo plano."
            textSize = 12f
            setTextColor(colorTextSecondary)
        }

        batteryCol.addView(tvBatteryTitle)
        batteryCol.addView(tvBatteryStatus)

        val btnInfoBattery = createInfoBadgeButton {
            showInfoDialog(
                topicTitle = "Ajustes restringidos y batería",
                currentValue = "Segundo plano",
                whatItDoes = "Permiten autorizar determinados ajustes de Android cuando el sistema los bloquea y evitan que MIUI/HyperOS detenga AntiScroll en segundo plano."
            )
        }

        batteryRow.addView(batteryCol)
        batteryRow.addView(btnInfoBattery)

        val a11yRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeCardDrawable(
                fillColor = colorSurfaceAlt,
                strokeColor = colorBorder,
                cornerRadiusPx = 18f,
                strokeWidthPx = 1
            )
            setPadding(20, 16, 16, 16)
            setOnClickListener { openAccessibilitySettings() }
        }

        val a11yCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 10
            }
        }

        val tvA11yTitle = TextView(this).apply {
            text = "Accesibilidad"
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
        }

        tvAccessibilityStatus = TextView(this).apply {
            text = "Habilitar el servicio de protección."
            textSize = 12f
            setTextColor(colorTextSecondary)
        }

        a11yCol.addView(tvA11yTitle)
        a11yCol.addView(tvAccessibilityStatus)

        val btnInfoA11y = createInfoBadgeButton {
            showInfoDialog(
                topicTitle = "Accesibilidad",
                currentValue = "Detección de scroll",
                whatItDoes = "Permite detectar los deslizamientos en las aplicaciones seleccionadas para contar tu racha y mostrar la pausa cuando llegues al límite."
            )
        }

        a11yRow.addView(a11yCol)
        a11yRow.addView(btnInfoA11y)

        prepCard.addView(prepHeader)
        prepCard.addView(batteryRow)
        prepCard.addView(a11yRow)
        root.addView(prepCard)

        // 4. Configuración resumida + desplegable + burbujas al toque
        val configCard = createCard().apply {
            layoutParams = gapParams(16)
        }

        val configHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 14)
        }

        val tvConfigTitle = TextView(this).apply {
            text = "Configuración"
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        btnToggleSliders = Button(this).apply {
            text = "Editar configuración"
            textSize = 12f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorAccentLime)
            background = makePillDrawable(colorSurfaceAlt, colorBorder)
            setPadding(20, 10, 20, 10)
            setOnClickListener {
                isSlidersExpanded = !isSlidersExpanded
                slidersContainer.visibility = if (isSlidersExpanded) View.VISIBLE else View.GONE
                btnToggleSliders.text = if (isSlidersExpanded) "Ocultar ajustes" else "Editar configuración"
            }
        }

        configHeader.addView(tvConfigTitle)
        configHeader.addView(btnToggleSliders)

        fun buildSummaryMetricRow(
            labelText: String,
            valueView: TextView,
            onInfoClick: () -> Unit,
            bottomMarginPx: Int
        ): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = makeCardDrawable(
                    fillColor = colorSurfaceAlt,
                    strokeColor = colorBorder,
                    cornerRadiusPx = 16f,
                    strokeWidthPx = 1
                )
                setPadding(18, 12, 14, 12)
                layoutParams = gapParams(bottomMarginPx)

                val tvLbl = TextView(this@MainActivity).apply {
                    text = labelText
                    textSize = 13f
                    setTextColor(colorTextSecondary)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = 8
                    }
                }

                valueView.apply {
                    textSize = 13f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(colorTextPrimary)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginEnd = 10
                    }
                }

                addView(tvLbl)
                addView(valueView)
                addView(createInfoBadgeButton(onInfoClick))
            }
        }

        tvSummaryScrolls = TextView(this)
        tvSummaryCooldown = TextView(this)
        tvSummaryReset = TextView(this)

        val rowLimit = buildSummaryMetricRow(
            labelText = "Límite de deslizamientos",
            valueView = tvSummaryScrolls,
            onInfoClick = {
                showInfoDialog(
                    topicTitle = "Límite de deslizamientos",
                    currentValue = "${getMaxScrolls()} deslizamientos",
                    whatItDoes = "Cuántos deslizamientos se permiten antes de mostrar una pausa."
                )
            },
            bottomMarginPx = 10
        )

        val rowCooldown = buildSummaryMetricRow(
            labelText = "Intervalo entre conteos",
            valueView = tvSummaryCooldown,
            onInfoClick = {
                val ms = getCooldownMs()
                showInfoDialog(
                    topicTitle = "Intervalo entre conteos",
                    currentValue = "$ms ms",
                    whatItDoes = "Establece el tiempo mínimo que debe pasar antes de contar otro deslizamiento. Ayuda a evitar conteos demasiado seguidos."
                )
            },
            bottomMarginPx = 10
        )

        val rowReset = buildSummaryMetricRow(
            labelText = "Reinicio de racha",
            valueView = tvSummaryReset,
            onInfoClick = {
                val sec = getResetWindowMs() / 1_000L
                showInfoDialog(
                    topicTitle = "Reinicio de racha",
                    currentValue = "${sec} s",
                    whatItDoes = "Cuánto tiempo sin actividad hace que la cuenta vuelva a cero."
                )
            },
            bottomMarginPx = 4
        )

        slidersContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(4, 14, 4, 4)
        }

        val initialMaxScrolls = getPrefs().getInt("max_scrolls", 5).coerceIn(2, 30)
        tvMaxScrollsLabel = TextView(this).apply {
            textSize = 13f
            setTextColor(colorTextPrimary)
            setPadding(0, 0, 0, 6)
        }
        seekMaxScrolls = SeekBar(this).apply {
            max = 28
            progress = initialMaxScrolls - 2
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val value = (progress + 2).coerceIn(2, 30)
                    tvMaxScrollsLabel.text = "Límite de deslizamientos: $value"
                    tvSummaryScrolls.text = "$value"
                    getPrefs().edit().putInt("max_scrolls", value).apply()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }

        val initialCooldownMs = getPrefs().getLong("cooldown_ms", 650L).coerceIn(250L, 2_000L)
        tvCooldownLabel = TextView(this).apply {
            textSize = 13f
            setTextColor(colorTextPrimary)
            setPadding(0, 14, 0, 6)
        }
        seekCooldown = SeekBar(this).apply {
            max = 35
            progress = ((initialCooldownMs - 250L) / 50L).toInt().coerceIn(0, 35)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val ms = (250L + progress * 50L).coerceIn(250L, 2_000L)
                    tvCooldownLabel.text = "Intervalo entre conteos: $ms ms"
                    tvSummaryCooldown.text = "$ms ms"
                    getPrefs().edit().putLong("cooldown_ms", ms).apply()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }

        val initialResetWindowMs = getPrefs().getLong("reset_window_ms", 120_000L).coerceIn(15_000L, 600_000L)
        tvResetWindowLabel = TextView(this).apply {
            textSize = 13f
            setTextColor(colorTextPrimary)
            setPadding(0, 14, 0, 6)
        }
        seekResetWindow = SeekBar(this).apply {
            max = 39
            progress = (((initialResetWindowMs / 1_000L) - 15L) / 15L).toInt().coerceIn(0, 39)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val seconds = (15L + progress * 15L).coerceIn(15L, 600L)
                    tvResetWindowLabel.text = "Reinicio de racha: ${seconds} s"
                    tvSummaryReset.text = "${seconds} s"
                    getPrefs().edit().putLong("reset_window_ms", seconds * 1_000L).apply()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }

        slidersContainer.addView(tvMaxScrollsLabel)
        slidersContainer.addView(seekMaxScrolls)
        slidersContainer.addView(tvCooldownLabel)
        slidersContainer.addView(seekCooldown)
        slidersContainer.addView(tvResetWindowLabel)
        slidersContainer.addView(seekResetWindow)

        configCard.addView(configHeader)
        configCard.addView(rowLimit)
        configCard.addView(rowCooldown)
        configCard.addView(rowReset)
        configCard.addView(slidersContainer)
        root.addView(configCard)

        // 5. Actividad compacta + ampliable + reinicio manual
        val activityCard = createCard()

        val activityHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 14)
        }

        val tvActivityTitle = TextView(this).apply {
            text = "Actividad"
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        btnToggleStats = Button(this).apply {
            text = "Ver estadísticas completas →"
            textSize = 12f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorAccentLime)
            background = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
            }
            setPadding(8, 6, 4, 6)
            setOnClickListener {
                isExtendedStatsVisible = !isExtendedStatsVisible
                tvExtendedStats.visibility = if (isExtendedStatsVisible) View.VISIBLE else View.GONE
                btnToggleStats.text = if (isExtendedStatsVisible) {
                    "Ocultar detalles ↑"
                } else {
                    "Ver estadísticas completas →"
                }
            }
        }

        activityHeader.addView(tvActivityTitle)
        activityHeader.addView(btnToggleStats)

        val metricsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = gapParams(12)
        }

        fun buildMetricBox(valueView: TextView, caption: String, marginEndPx: Int): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = makeCardDrawable(
                    fillColor = colorSurfaceAlt,
                    strokeColor = colorBorder,
                    cornerRadiusPx = 16f,
                    strokeWidthPx = 1
                )
                setPadding(12, 14, 12, 14)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = marginEndPx
                }

                valueView.apply {
                    textSize = 20f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(colorTextPrimary)
                    gravity = Gravity.CENTER
                }

                val tvCaption = TextView(this@MainActivity).apply {
                    text = caption
                    textSize = 11f
                    setTextColor(colorTextSecondary)
                    gravity = Gravity.CENTER
                    setPadding(0, 2, 0, 0)
                }

                addView(valueView)
                addView(tvCaption)
            }
        }

        tvStatStreak = TextView(this)
        tvStatPrompts = TextView(this)
        tvStatCuts = TextView(this)

        metricsRow.addView(buildMetricBox(tvStatStreak, "Racha", 8))
        metricsRow.addView(buildMetricBox(tvStatPrompts, "Pausas", 8))
        metricsRow.addView(buildMetricBox(tvStatCuts, "Cortes", 0))

        tvExtendedStats = TextView(this).apply {
            visibility = View.GONE
            textSize = 12f
            setLineSpacing(5f, 1.15f)
            setTextColor(colorTextSecondary)
            background = makeCardDrawable(
                fillColor = colorSurfaceAlt,
                strokeColor = colorBorder,
                cornerRadiusPx = 16f,
                strokeWidthPx = 1
            )
            setPadding(18, 14, 18, 14)
            layoutParams = gapParams(14)
        }

        btnResetStats = Button(this).apply {
            text = "Reiniciar estadísticas"
            textSize = 13f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            background = makeCardDrawable(
                fillColor = colorSurfaceAlt,
                strokeColor = colorBorder,
                cornerRadiusPx = 18f,
                strokeWidthPx = 1
            )
            setPadding(20, 18, 20, 18)
            setOnClickListener { resetStatistics() }
        }

        activityCard.addView(activityHeader)
        activityCard.addView(metricsRow)
        activityCard.addView(tvExtendedStats)
        activityCard.addView(btnResetStats)
        root.addView(activityCard)

        scrollView.addView(root)
        setContentView(scrollView)

        val maxVal = (seekMaxScrolls.progress + 2).coerceIn(2, 30)
        val cdVal = (250L + seekCooldown.progress * 50L).coerceIn(250L, 2_000L)
        val rwVal = (15L + seekResetWindow.progress * 15L).coerceIn(15L, 600L)
        tvMaxScrollsLabel.text = "Límite de deslizamientos: $maxVal"
        tvCooldownLabel.text = "Intervalo entre conteos: $cdVal ms"
        tvResetWindowLabel.text = "Reinicio de racha: ${rwVal} s"

        refreshUi()
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    private fun getMaxScrolls(): Int = getPrefs().getInt("max_scrolls", 5).coerceIn(2, 30)

    private fun getCooldownMs(): Long = getPrefs().getLong("cooldown_ms", 650L).coerceIn(250L, 2_000L)

    private fun getResetWindowMs(): Long = getPrefs().getLong("reset_window_ms", 120_000L).coerceIn(15_000L, 600_000L)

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

    private fun handlePrimaryAction() {
        val a11yOk = isAccessibilityServiceEnabled()
        val batteryOk = isIgnoringBatteryOptimizations()

        when {
            !batteryOk -> openBatteryAndAppSettings()
            !a11yOk -> openAccessibilitySettings()
            else -> {
                val nextEnabled = !getPrefs().getBoolean("enabled", true)
                getPrefs().edit().putBoolean("enabled", nextEnabled).apply()
                refreshUi()
            }
        }
    }

    private fun openBatteryAndAppSettings() {
        try {
            if (!isIgnoringBatteryOptimizations()) {
                val ignoreBatteryIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(ignoreBatteryIntent)
                return
            }
        } catch (_: Exception) {
        }

        try {
            val detailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(detailsIntent)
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

    private fun refreshUi() {
        val prefs = getPrefs()
        val enabled = prefs.getBoolean("enabled", true)
        val a11yOk = isAccessibilityServiceEnabled()
        val batteryOk = isIgnoringBatteryOptimizations()

        if (switchProtection.isChecked != enabled) {
            switchProtection.isChecked = enabled
        }

        val completedSteps = (if (batteryOk) 1 else 0) + (if (a11yOk) 1 else 0)
        tvPrepProgress.text = "$completedSteps/2"
        if (completedSteps == 2) {
            tvPrepProgress.setTextColor(colorBg)
            tvPrepProgress.background = makePillDrawable(colorAccentLime, colorAccentLime)
        } else {
            tvPrepProgress.setTextColor(colorAccentAmber)
            tvPrepProgress.background = makePillDrawable(colorSurfaceAlt, colorAccentAmber)
        }

        tvBatteryStatus.text = if (batteryOk) {
            "Segundo plano permitido."
        } else {
            "Permitir funcionamiento en segundo plano."
        }

        tvAccessibilityStatus.text = if (a11yOk) {
            "Servicio de protección activo."
        } else {
            "Habilitar el servicio de protección."
        }

        when {
            !a11yOk && !batteryOk -> {
                tvStatusBadge.text = "PENDIENTE"
                tvStatusBadge.setTextColor(colorAccentAmber)
                tvStatusBadge.background = makePillDrawable(colorSurfaceAlt, colorAccentAmber)
                tvProtectionStatus.text = "Servicio no configurado"
                btnPrimaryAction.text = "Configurar protección"
                btnPrimaryAction.setTextColor(colorBg)
                btnPrimaryAction.background = makeCardDrawable(colorAccentLime, colorAccentLime, 18f, 0)
            }
            !a11yOk -> {
                tvStatusBadge.text = "PENDIENTE"
                tvStatusBadge.setTextColor(colorAccentAmber)
                tvStatusBadge.background = makePillDrawable(colorSurfaceAlt, colorAccentAmber)
                tvProtectionStatus.text = "Falta activar accesibilidad"
                btnPrimaryAction.text = "Habilitar accesibilidad"
                btnPrimaryAction.setTextColor(colorBg)
                btnPrimaryAction.background = makeCardDrawable(colorAccentLime, colorAccentLime, 18f, 0)
            }
            !enabled -> {
                tvStatusBadge.text = "PAUSADO"
                tvStatusBadge.setTextColor(colorAccentDanger)
                tvStatusBadge.background = makePillDrawable(colorSurfaceAlt, colorAccentDanger)
                tvProtectionStatus.text = "Protección en pausa"
                btnPrimaryAction.text = "Reanudar protección"
                btnPrimaryAction.setTextColor(colorBg)
                btnPrimaryAction.background = makeCardDrawable(colorAccentLime, colorAccentLime, 18f, 0)
            }
            else -> {
                tvStatusBadge.text = "ACTIVO"
                tvStatusBadge.setTextColor(colorBg)
                tvStatusBadge.background = makePillDrawable(colorAccentLime, colorAccentLime)
                tvProtectionStatus.text = "Protección activa y vigilando"
                btnPrimaryAction.text = "Pausar protección"
                btnPrimaryAction.setTextColor(colorTextPrimary)
                btnPrimaryAction.background = makeCardDrawable(colorSurface, colorBorder, 18f, 1)
            }
        }

        val maxVal = getMaxScrolls()
        val cdVal = getCooldownMs()
        val rwVal = getResetWindowMs() / 1_000L

        tvSummaryScrolls.text = "$maxVal"
        tvSummaryCooldown.text = "$cdVal ms"
        tvSummaryReset.text = "${rwVal} s"

        val currentCount = prefs.getInt("current_count", 0)
        val totalPrompts = prefs.getInt("total_prompts", 0)
        val totalCancels = prefs.getInt("total_cancels", 0)
        val totalBlocks = prefs.getInt("total_blocks", 0)
        val lastStatus = prefs.getString("last_status", "Sin actividad aún") ?: "Sin actividad aún"
        val lastTs = formatTimestamp(prefs.getLong("last_ts", 0L))

        tvStatStreak.text = "$currentCount"
        tvStatPrompts.text = "$totalPrompts"
        tvStatCuts.text = "$totalBlocks"

        tvExtendedStats.text =
            "Intentos de cancelar: $totalCancels\n" +
            "Último evento ($lastTs): $lastStatus"
    }
}