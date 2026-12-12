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
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputFilter
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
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

    // Secuencia oculta de toques en el radar
    private var radarTapStreak = 0
    private var lastRadarTapMs = 0L
    private val radarTapWindowMs = 1_200L
    private val radarSecretTargetTaps = 50
    private val radarSecretBonusPoints = 500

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

    // Controles de pantalla de estado y mini lobby
    private lateinit var tvOperationalPill: TextView
    private lateinit var tvStatusHeadline: TextView
    private lateinit var tvStatusDetail: TextView
    private lateinit var btnQuickToggleStatus: Button
    private lateinit var radarSphereView: RadarSphereView
    private lateinit var tvRadarActiveBrace: TextView
    private lateinit var tvRadarRealtimeDash: TextView
    private lateinit var miniLobbyView: MiniLobbyView
    private lateinit var tvLobbyCharacterName: TextView
    private lateinit var tvLobbyPointsBadge: TextView
    private lateinit var tvLobbyEquippedSummary: TextView
    private lateinit var btnOpenLobbyStudio: Button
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

    private data class LobbyItem(
        val id: String,
        val category: String,
        val name: String,
        val cost: Int,
        val accentHex: String,
        val shapeStyle: String
    )

    private data class EquippedVisuals(
        val ropaColor: Int? = null,
        val ropaShape: String = "hoodie",
        val accesorioColor: Int? = null,
        val accesorioShape: String = "visor",
        val mascotaColor: Int? = null,
        val mascotaShape: String = "bot",
        val lobbyColor: Int? = null,
        val lobbyShape: String = "lamp"
    )

    // 25 ítems únicos disponibles con scroll vertical
    private val lobbyCatalog: List<LobbyItem> = listOf(
        LobbyItem("hoodie_lime", "Ropa", "Polerón Lima", 30, "#CCFF00", "hoodie"),
        LobbyItem("visor_cyan", "Accesorio", "Visor Cian", 45, "#38BDF8", "visor"),
        LobbyItem("pet_bot", "Mascota", "Compañero Chip", 70, "#FBBF24", "bot"),
        LobbyItem("lamp_zen", "Lobby", "Lámpara Ámbar", 95, "#F59E0B", "lamp"),
        LobbyItem("windbreaker_mint", "Ropa", "Cortavientos Menta", 110, "#34D399", "jacket"),

        LobbyItem("mask_prism", "Accesorio", "Antifaz Prismático", 125, "#A78BFA", "mask"),
        LobbyItem("fox_spark", "Mascota", "Zorro Chispa", 140, "#FB923C", "fox"),
        LobbyItem("bonsai_calm", "Lobby", "Bonsái Tranquilo", 155, "#4ADE80", "bonsai"),
        LobbyItem("cardigan_cobalt", "Ropa", "Cardigan Cobalto", 170, "#60A5FA", "cardigan"),
        LobbyItem("headset_sonic", "Accesorio", "Auricular Sónico", 185, "#22D3EE", "headset"),

        LobbyItem("owl_pixel", "Mascota", "Búho Píxel", 200, "#FACC15", "owl"),
        LobbyItem("shelf_oak", "Lobby", "Estante Roble", 215, "#D97706", "shelf"),
        LobbyItem("parka_ember", "Ropa", "Parka Brasas", 230, "#F87171", "parka"),
        LobbyItem("monocle_quartz", "Accesorio", "Monóculo Cuarzo", 245, "#E879F9", "monocle"),
        LobbyItem("gecko_drift", "Mascota", "Gecko Deriva", 260, "#2DD4BF", "gecko"),

        LobbyItem("rug_dune", "Lobby", "Tapete Duna", 275, "#EAB308", "rug"),
        LobbyItem("poncho_aurora", "Ropa", "Poncho Aurora", 290, "#C084FC", "poncho"),
        LobbyItem("band_orbit", "Accesorio", "Cintillo Órbita", 305, "#38BDF8", "band"),
        LobbyItem("panda_mochi", "Mascota", "Panda Mochi", 320, "#F8FAFC", "panda"),
        LobbyItem("clock_solstice", "Lobby", "Reloj Solsticio", 335, "#FBBF24", "clock"),

        LobbyItem("trench_slate", "Ropa", "Gabardina Pizarra", 350, "#94A3B8", "trench"),
        LobbyItem("collar_pulse", "Accesorio", "Collar Pulso", 365, "#F472B6", "collar"),
        LobbyItem("lynx_zeta", "Mascota", "Lince Zeta", 380, "#A3E635", "lynx"),
        LobbyItem("lantern_breeze", "Lobby", "Farol Brisa", 395, "#67E8F9", "lantern"),
        LobbyItem("vest_nova", "Ropa", "Chaleco Nova", 410, "#FBBF24", "vest")
    )

    private fun getPrefs(): SharedPreferences =
        getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    private fun ensureDefaultScrollLimit() {
        val prefs = getPrefs()
        val editor = prefs.edit()
        var dirty = false
        if (!prefs.contains("max_scrolls")) {
            editor.putInt("max_scrolls", defaultMaxScrolls)
            dirty = true
        }
        if (!prefs.contains("character_name")) {
            editor.putString("character_name", "Nexo")
            dirty = true
        }
        if (!prefs.contains("usable_points")) {
            editor.putInt("usable_points", 0)
            dirty = true
        }
        if (!prefs.contains("awarded_blocks_count")) {
            editor.putInt("awarded_blocks_count", prefs.getInt("total_blocks", 0))
            dirty = true
        }
        if (!prefs.contains("prev_streak_for_points")) {
            editor.putInt("prev_streak_for_points", prefs.getInt("current_count", 0))
            dirty = true
        }
        if (dirty) editor.apply()
    }

    /**
     * Otorga puntos exclusivamente por buen uso real de la app:
     * - +15 pts por cada nuevo corte realizado (total_blocks).
     * - +10 pts al cerrar una racha activa sin superar el límite (current_count vuelve a 0 tras haber sido > 0).
     * No otorga puntos por tiempo abierto ni inactividad.
     */
    private fun syncPointsFromGoodUsage() {
        val prefs = getPrefs()
        val enabled = prefs.getBoolean("enabled", true)
        val currentBlocks = prefs.getInt("total_blocks", 0).coerceAtLeast(0)
        val awardedBlocks = prefs.getInt("awarded_blocks_count", 0).coerceAtLeast(0)
        val currentStreak = prefs.getInt("current_count", 0).coerceAtLeast(0)
        val prevStreak = prefs.getInt("prev_streak_for_points", 0).coerceAtLeast(0)
        var points = prefs.getInt("usable_points", 0).coerceAtLeast(0)

        var earned = 0
        if (enabled && currentBlocks > awardedBlocks) {
            earned += (currentBlocks - awardedBlocks) * 15
        }
        if (enabled && prevStreak > 0 && currentStreak == 0) {
            earned += 10
        }

        val editor = prefs.edit()
        if (currentBlocks != awardedBlocks) {
            editor.putInt("awarded_blocks_count", currentBlocks)
        }
        if (prevStreak != currentStreak) {
            editor.putInt("prev_streak_for_points", currentStreak)
        }
        if (earned > 0) {
            points += earned
            editor.putInt("usable_points", points)
        }
        editor.apply()
    }

    private fun handleRadarSecretTap() {
        val now = System.currentTimeMillis()
        if (lastRadarTapMs > 0L && (now - lastRadarTapMs) > radarTapWindowMs) {
            radarTapStreak = 0
        }
        lastRadarTapMs = now
        radarTapStreak += 1

        if (radarTapStreak >= radarSecretTargetTaps) {
            radarTapStreak = 0
            lastRadarTapMs = 0L
            val nextPoints = getUsablePoints() + radarSecretBonusPoints
            getPrefs().edit().putInt("usable_points", nextPoints).apply()
            refreshLobbyUi(getPrefs().getBoolean("enabled", true))
        }
    }

    private fun getCharacterName(): String {
        val raw = getPrefs().getString("character_name", "Nexo")?.trim().orEmpty()
        return if (raw.isEmpty()) "Nexo" else raw
    }

    private fun getUsablePoints(): Int = getPrefs().getInt("usable_points", 0).coerceAtLeast(0)

    private fun isItemUnlocked(itemId: String): Boolean =
        getPrefs().getBoolean("item_unlocked_$itemId", false)

    private fun isItemEquipped(itemId: String): Boolean =
        getPrefs().getBoolean("item_equipped_$itemId", false)

    private fun getEquippedItems(): List<LobbyItem> =
        lobbyCatalog.filter { isItemUnlocked(it.id) && isItemEquipped(it.id) }

    private fun buildEquippedVisuals(equipped: List<LobbyItem>): EquippedVisuals {
        val ropa = equipped.lastOrNull { it.category == "Ropa" }
        val accesorio = equipped.lastOrNull { it.category == "Accesorio" }
        val mascota = equipped.lastOrNull { it.category == "Mascota" }
        val lobby = equipped.lastOrNull { it.category == "Lobby" }

        return EquippedVisuals(
            ropaColor = ropa?.let { Color.parseColor(it.accentHex) },
            ropaShape = ropa?.shapeStyle ?: "hoodie",
            accesorioColor = accesorio?.let { Color.parseColor(it.accentHex) },
            accesorioShape = accesorio?.shapeStyle ?: "visor",
            mascotaColor = mascota?.let { Color.parseColor(it.accentHex) },
            mascotaShape = mascota?.shapeStyle ?: "bot",
            lobbyColor = lobby?.let { Color.parseColor(it.accentHex) },
            lobbyShape = lobby?.shapeStyle ?: "lamp"
        )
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

    private fun createFloatingAccordionCard(
        titleUpper: String,
        accentColor: Int,
        initiallyExpanded: Boolean = false,
        contentBuilder: (LinearLayout) -> Unit
    ): LinearLayout {
        val outerCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeGradientCardDrawable(
                topColor = colorSurfaceElevated,
                bottomColor = colorSurface,
                strokeColor = colorBorderStrong,
                cornerRadiusPx = 28f,
                strokeWidthPx = 2
            )
            setPadding(28, 22, 28, 22)
        }

        val bodyContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (initiallyExpanded) View.VISIBLE else View.GONE
            setPadding(0, 18, 0, 4)
        }

        val tvChevron = TextView(this).apply {
            text = if (initiallyExpanded) "▾" else "▸"
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(accentColor)
        }

        val headerButton = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeCardDrawable(colorInset, colorBorder, 18f, 1)
            setPadding(20, 16, 20, 16)

            val dot = View(this@MainActivity).apply {
                background = makePillDrawable(accentColor, accentColor, 0)
                layoutParams = LinearLayout.LayoutParams(10, 10).apply {
                    marginEnd = 12
                }
            }

            val tvTitle = TextView(this@MainActivity).apply {
                text = titleUpper
                textSize = 12f
                letterSpacing = 0.1f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(colorTextPrimary)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            addView(dot)
            addView(tvTitle)
            addView(tvChevron)

            setOnClickListener {
                val expand = bodyContainer.visibility != View.VISIBLE
                bodyContainer.visibility = if (expand) View.VISIBLE else View.GONE
                tvChevron.text = if (expand) "▾" else "▸"
            }
        }

        contentBuilder(bodyContainer)

        outerCard.addView(headerButton)
        outerCard.addView(bodyContainer)
        return outerCard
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

    private class MiniLobbyView(context: Context) : View(context) {

        private enum class HopTarget {
            CHARACTER,
            PET,
            SCENE
        }

        private val roomWallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val floorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val floorPlankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
            color = Color.parseColor("#2A3242")
        }
        private val ambientShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val surfacePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        private val contourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.0f
            color = Color.parseColor("#111622")
        }

        private var activeState = true
        private var visuals: EquippedVisuals = EquippedVisuals()
        private var breathPhase = 0f

        private var hopLiftPx = 0f
        private var activeHopTarget: HopTarget = HopTarget.SCENE

        private var characterHitRect = RectF()
        private var petHitRect = RectF()

        private var fallbackToneGenerator: ToneGenerator? = try {
            ToneGenerator(AudioManager.STREAM_MUSIC, 75)
        } catch (_: Exception) {
            null
        }

        private val breathAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2_400L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                breathPhase = anim.animatedValue as Float
                invalidate()
            }
        }

        private val hopAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 210L
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                val arc = kotlin.math.sin(t * Math.PI).toFloat()
                hopLiftPx = arc * 22f
                invalidate()
            }
        }

        private fun shadeColor(color: Int, factor: Float): Int {
            val a = Color.alpha(color)
            val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
            val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
            val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
            return Color.argb(a, r, g, b)
        }

        private fun playGamerPixelJumpSound(target: HopTarget) {
            val sampleRate = 22_050
            val durationMs = 95
            val sampleCount = (sampleRate * durationMs) / 1_000
            val startFreq = when (target) {
                HopTarget.CHARACTER -> 740.0
                HopTarget.PET -> 920.0
                HopTarget.SCENE -> 820.0
            }
            val endFreq = when (target) {
                HopTarget.CHARACTER -> 1_680.0
                HopTarget.PET -> 2_120.0
                HopTarget.SCENE -> 1_860.0
            }

            Thread {
                var track: AudioTrack? = null
                try {
                    val minBuf = AudioTrack.getMinBufferSize(
                        sampleRate,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                    )
                    val bufferSize = maxOf(minBuf, sampleCount * 2)
                    track = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(bufferSize)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()

                    val pcm = ShortArray(sampleCount)
                    var phaseAcc = 0.0
                    for (i in 0 until sampleCount) {
                        val progress = i.toDouble() / sampleCount.toDouble()
                        val freq = startFreq + (endFreq - startFreq) * progress
                        phaseAcc += (2.0 * Math.PI * freq) / sampleRate
                        val squareWave = if (Math.sin(phaseAcc) >= 0.0) 1.0 else -1.0
                        val envelope = 1.0 - progress * 0.72
                        pcm[i] = (squareWave * envelope * Short.MAX_VALUE * 0.34).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            .toShort()
                    }
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    Thread.sleep(durationMs.toLong() + 15L)
                } catch (_: Exception) {
                    try {
                        fallbackToneGenerator?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 60)
                    } catch (_: Exception) {
                    }
                } finally {
                    try {
                        track?.stop()
                        track?.release()
                    } catch (_: Exception) {
                    }
                }
            }.start()
        }

        private fun triggerHop(target: HopTarget) {
            activeHopTarget = target
            hopAnimator.cancel()
            hopAnimator.start()
            playGamerPixelJumpSound(target)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action == MotionEvent.ACTION_DOWN) {
                val x = event.x
                val y = event.y
                val target = when {
                    visuals.mascotaColor != null && petHitRect.contains(x, y) -> HopTarget.PET
                    characterHitRect.contains(x, y) -> HopTarget.CHARACTER
                    else -> HopTarget.SCENE
                }
                triggerHop(target)
                return true
            }
            return super.onTouchEvent(event)
        }

        fun updateLobbyState(isActive: Boolean, equippedVisuals: EquippedVisuals) {
            activeState = isActive
            visuals = equippedVisuals
            if (isActive && !breathAnimator.isStarted) {
                breathAnimator.start()
            } else if (isActive && breathAnimator.isPaused) {
                breathAnimator.resume()
            } else if (!isActive && breathAnimator.isRunning) {
                breathAnimator.pause()
            }
            invalidate()
        }

        fun pauseAnimation() {
            if (breathAnimator.isRunning) breathAnimator.pause()
            hopAnimator.cancel()
            hopLiftPx = 0f
        }

        fun resumeIfActive() {
            if (activeState && breathAnimator.isPaused) {
                breathAnimator.resume()
            } else if (activeState && !breathAnimator.isStarted) {
                breathAnimator.start()
            }
        }

        fun releaseAnimation() {
            breathAnimator.cancel()
            hopAnimator.cancel()
            try {
                fallbackToneGenerator?.release()
            } catch (_: Exception) {
            }
            fallbackToneGenerator = null
        }

        private fun drawContactShadow(
            canvas: Canvas,
            cx: Float,
            y: Float,
            rx: Float,
            ry: Float,
            alpha: Int = 135
        ) {
            ambientShadowPaint.shader = RadialGradient(
                cx, y, rx,
                intArrayOf(Color.argb(alpha, 4, 6, 10), Color.argb(0, 4, 6, 10)),
                floatArrayOf(0.15f, 1.0f),
                Shader.TileMode.CLAMP
            )
            canvas.drawOval(RectF(cx - rx, y - ry, cx + rx, y + ry), ambientShadowPaint)
            ambientShadowPaint.shader = null
        }

        // Los accesorios/objetos del lobby nunca saltan
        private fun drawLobbyObject(
            canvas: Canvas,
            lx: Float,
            baseY: Float,
            color: Int,
            shape: String
        ) {
            val top = baseY
            val dark = shadeColor(color, 0.52f)
            val mid = shadeColor(color, 0.88f)
            val light = shadeColor(color, 1.25f)

            drawContactShadow(canvas, lx, baseY + 3f, 22f, 6f, 120)

            when (shape) {
                "bonsai" -> {
                    val potRect = RectF(lx - 15f, top - 16f, lx + 15f, top + 2f)
                    surfacePaint.shader = LinearGradient(
                        potRect.left, potRect.top, potRect.right, potRect.bottom,
                        intArrayOf(
                            Color.parseColor("#A16207"),
                            Color.parseColor("#713F12"),
                            Color.parseColor("#422006")
                        ),
                        null, Shader.TileMode.CLAMP
                    )
                    canvas.drawRoundRect(potRect, 5f, 5f, surfacePaint)
                    surfacePaint.shader = null
                    canvas.drawRoundRect(potRect, 5f, 5f, contourPaint)

                    val trunk = Path().apply {
                        moveTo(lx - 3f, top - 16f)
                        quadTo(lx - 7f, top - 28f, lx, top - 36f)
                        lineTo(lx + 5f, top - 35f)
                        quadTo(lx + 1f, top - 26f, lx + 3f, top - 16f)
                        close()
                    }
                    surfacePaint.color = Color.parseColor("#5C3A21")
                    canvas.drawPath(trunk, surfacePaint)

                    val canopies = listOf(
                        Triple(lx - 10f, top - 32f, 11f),
                        Triple(lx + 11f, top - 30f, 10f),
                        Triple(lx, top - 41f, 13f)
                    )
                    canopies.forEach { (fx, fy, fr) ->
                        surfacePaint.shader = RadialGradient(
                            fx - fr * 0.35f, fy - fr * 0.35f, fr * 1.2f,
                            light, dark, Shader.TileMode.CLAMP
                        )
                        canvas.drawCircle(fx, fy, fr, surfacePaint)
                        surfacePaint.shader = null
                        canvas.drawCircle(fx, fy, fr, contourPaint)
                    }
                }
                "shelf" -> {
                    val topBoard = RectF(lx - 21f, top - 46f, lx + 21f, top - 38f)
                    val botBoard = RectF(lx - 21f, top - 22f, lx + 21f, top - 14f)
                    val woodGrad = LinearGradient(
                        lx - 21f, top - 46f, lx + 21f, top - 14f,
                        light, dark, Shader.TileMode.CLAMP
                    )
                    surfacePaint.shader = woodGrad
                    canvas.drawRoundRect(topBoard, 4f, 4f, surfacePaint)
                    canvas.drawRoundRect(botBoard, 4f, 4f, surfacePaint)
                    surfacePaint.shader = null
                    canvas.drawRoundRect(topBoard, 4f, 4f, contourPaint)
                    canvas.drawRoundRect(botBoard, 4f, 4f, contourPaint)

                    surfacePaint.color = Color.parseColor("#334155")
                    canvas.drawRect(lx - 17f, top - 46f, lx - 13f, top + 2f, surfacePaint)
                    canvas.drawRect(lx + 13f, top - 46f, lx + 17f, top + 2f, surfacePaint)
                }
                "rug" -> {
                    val rugRect = RectF(lx - 26f, top - 7f, lx + 26f, top + 7f)
                    surfacePaint.shader = LinearGradient(
                        rugRect.left, rugRect.top, rugRect.right, rugRect.bottom,
                        mid, dark, Shader.TileMode.CLAMP
                    )
                    canvas.drawRoundRect(rugRect, 7f, 7f, surfacePaint)
                    surfacePaint.shader = null
                    canvas.drawRoundRect(rugRect, 7f, 7f, contourPaint)

                    rimPaint.color = light
                    canvas.drawRoundRect(RectF(lx - 20f, top - 4f, lx + 20f, top + 4f), 5f, 5f, rimPaint)
                }
                "clock" -> {
                    val r = 17f
                    val cy = top - 34f
                    surfacePaint.shader = RadialGradient(
                        lx - 5f, cy - 5f, r * 1.25f,
                        light, dark, Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(lx, cy, r, surfacePaint)
                    surfacePaint.shader = null
                    canvas.drawCircle(lx, cy, r, contourPaint)

                    surfacePaint.color = Color.parseColor("#F8FAFC")
                    canvas.drawCircle(lx, cy, r - 3.5f, surfacePaint)

                    contourPaint.strokeWidth = 2.2f
                    canvas.drawLine(lx, cy, lx, cy - 9f, contourPaint)
                    canvas.drawLine(lx, cy, lx + 7f, cy, contourPaint)
                    contourPaint.strokeWidth = 2.0f

                    highlightPaint.color = Color.argb(95, 255, 255, 255)
                    canvas.drawArc(RectF(lx - 11f, cy - 11f, lx + 11f, cy + 11f), 205f, 65f, false, highlightPaint)
                }
                "lantern" -> {
                    surfacePaint.shader = RadialGradient(
                        lx, top - 30f, 34f,
                        Color.argb(85, Color.red(light), Color.green(light), Color.blue(light)),
                        Color.argb(0, Color.red(color), Color.green(color), Color.blue(color)),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(lx, top - 30f, 34f, surfacePaint)
                    surfacePaint.shader = null

                    surfacePaint.color = Color.parseColor("#475569")
                    canvas.drawRect(lx - 2f, top - 56f, lx + 2f, top - 45f, surfacePaint)

                    val bodyRect = RectF(lx - 13f, top - 45f, lx + 13f, top - 12f)
                    surfacePaint.shader = LinearGradient(
                        bodyRect.left, bodyRect.top, bodyRect.right, bodyRect.bottom,
                        light, mid, Shader.TileMode.CLAMP
                    )
                    canvas.drawRoundRect(bodyRect, 7f, 7f, surfacePaint)
                    surfacePaint.shader = null
                    canvas.drawRoundRect(bodyRect, 7f, 7f, contourPaint)
                }
                else -> {
                    surfacePaint.shader = RadialGradient(
                        lx, top - 46f, 36f,
                        Color.argb(95, Color.red(light), Color.green(light), Color.blue(light)),
                        Color.argb(0, Color.red(color), Color.green(color), Color.blue(color)),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(lx, top - 46f, 36f, surfacePaint)
                    surfacePaint.shader = null

                    surfacePaint.color = Color.parseColor("#64748B")
                    canvas.drawRoundRect(RectF(lx - 10f, top - 6f, lx + 10f, top + 2f), 4f, 4f, surfacePaint)
                    canvas.drawRect(lx - 2.5f, top - 38f, lx + 2.5f, top - 5f, surfacePaint)

                    val shadePath = Path().apply {
                        moveTo(lx - 9f, top - 56f)
                        lineTo(lx + 9f, top - 56f)
                        lineTo(lx + 17f, top - 36f)
                        lineTo(lx - 17f, top - 36f)
                        close()
                    }
                    surfacePaint.shader = LinearGradient(
                        lx - 17f, top - 56f, lx + 17f, top - 36f,
                        light, dark, Shader.TileMode.CLAMP
                    )
                    canvas.drawPath(shadePath, surfacePaint)
                    surfacePaint.shader = null
                    canvas.drawPath(shadePath, contourPaint)
                }
            }
        }

        private fun drawCharacterBodyAndClothing(
            canvas: Canvas,
            cx: Float,
            torsoTop: Float,
            torsoBottom: Float,
            color: Int,
            shape: String
        ) {
            val dark = shadeColor(color, 0.54f)
            val light = shadeColor(color, 1.24f)
            val clothGrad = LinearGradient(
                cx - 24f, torsoTop, cx + 24f, torsoBottom,
                light, dark, Shader.TileMode.CLAMP
            )

            val legTop = torsoBottom - 4f
            val legBottom = torsoBottom + 14f
            surfacePaint.color = Color.parseColor("#1E293B")
            canvas.drawRoundRect(RectF(cx - 15f, legTop, cx - 3f, legBottom), 5f, 5f, surfacePaint)
            canvas.drawRoundRect(RectF(cx + 3f, legTop, cx + 15f, legBottom), 5f, 5f, surfacePaint)
            canvas.drawRoundRect(RectF(cx - 15f, legTop, cx - 3f, legBottom), 5f, 5f, contourPaint)
            canvas.drawRoundRect(RectF(cx + 3f, legTop, cx + 15f, legBottom), 5f, 5f, contourPaint)

            surfacePaint.shader = clothGrad
            canvas.drawRoundRect(RectF(cx - 29f, torsoTop + 4f, cx - 19f, torsoBottom - 4f), 6f, 6f, surfacePaint)
            canvas.drawRoundRect(RectF(cx + 19f, torsoTop + 4f, cx + 29f, torsoBottom - 4f), 6f, 6f, surfacePaint)

            val torsoRect = RectF(cx - 22f, torsoTop, cx + 22f, torsoBottom)
            if (shape == "poncho") {
                val ponchoPath = Path().apply {
                    moveTo(cx, torsoTop - 5f)
                    lineTo(cx + 31f, torsoBottom + 5f)
                    lineTo(cx - 31f, torsoBottom + 5f)
                    close()
                }
                canvas.drawPath(ponchoPath, surfacePaint)
                surfacePaint.shader = null
                canvas.drawPath(ponchoPath, contourPaint)
                rimPaint.color = light
                canvas.drawLine(cx - 22f, torsoBottom + 2f, cx + 22f, torsoBottom + 2f, rimPaint)
                return
            }

            canvas.drawRoundRect(torsoRect, 14f, 14f, surfacePaint)
            surfacePaint.shader = null

            when (shape) {
                "jacket" -> {
                    rimPaint.color = light
                    canvas.drawLine(cx, torsoTop + 3f, cx, torsoBottom - 3f, rimPaint)
                    canvas.drawLine(cx - 13f, torsoTop + 9f, cx - 2f, torsoTop + 15f, contourPaint)
                    canvas.drawLine(cx + 13f, torsoTop + 9f, cx + 2f, torsoTop + 15f, contourPaint)
                }
                "cardigan" -> {
                    canvas.drawLine(cx, torsoTop + 3f, cx, torsoBottom - 2f, contourPaint)
                    highlightPaint.color = Color.parseColor("#E2E8F0")
                    canvas.drawCircle(cx + 5f, torsoTop + 11f, 2.3f, highlightPaint)
                    canvas.drawCircle(cx + 5f, torsoTop + 20f, 2.3f, highlightPaint)
                }
                "parka" -> {
                    surfacePaint.color = shadeColor(color, 1.12f)
                    canvas.drawRoundRect(RectF(cx - 16f, torsoTop - 5f, cx + 16f, torsoTop + 7f), 6f, 6f, surfacePaint)
                    canvas.drawRoundRect(RectF(cx - 16f, torsoTop - 5f, cx + 16f, torsoTop + 7f), 6f, 6f, contourPaint)
                }
                "trench" -> {
                    surfacePaint.color = dark
                    canvas.drawRect(cx - 21f, torsoBottom - 13f, cx + 21f, torsoBottom - 7f, surfacePaint)
                    highlightPaint.color = Color.parseColor("#E2E8F0")
                    canvas.drawRect(cx - 4f, torsoBottom - 14f, cx + 4f, torsoBottom - 6f, highlightPaint)
                }
                "vest" -> {
                    surfacePaint.color = Color.parseColor("#334155")
                    canvas.drawRoundRect(RectF(cx - 10f, torsoTop + 2f, cx + 10f, torsoBottom - 2f), 5f, 5f, surfacePaint)
                    rimPaint.color = light
                    canvas.drawRoundRect(RectF(cx - 20f, torsoTop + 2f, cx - 10f, torsoBottom - 2f), 6f, 6f, rimPaint)
                    canvas.drawRoundRect(RectF(cx + 10f, torsoTop + 2f, cx + 20f, torsoBottom - 2f), 6f, 6f, rimPaint)
                }
                else -> {
                    rimPaint.color = light
                    canvas.drawRoundRect(RectF(cx - 14f, torsoTop + 5f, cx + 14f, torsoTop + 13f), 6f, 6f, rimPaint)
                    canvas.drawRoundRect(RectF(cx - 14f, torsoBottom - 15f, cx + 14f, torsoBottom - 5f), 6f, 6f, contourPaint)
                }
            }

            canvas.drawRoundRect(torsoRect, 14f, 14f, contourPaint)
        }

        private fun renderEyes(canvas: Canvas, cx: Float, headCy: Float, isBlinking: Boolean) {
            if (isBlinking) {
                contourPaint.strokeWidth = 2.0f
                canvas.drawLine(cx - 9f, headCy + 1f, cx - 3f, headCy + 1f, contourPaint)
                canvas.drawLine(cx + 3f, headCy + 1f, cx + 9f, headCy + 1f, contourPaint)
            } else {
                surfacePaint.color = Color.parseColor("#0F172A")
                canvas.drawCircle(cx - 6f, headCy + 1f, 3.2f, surfacePaint)
                canvas.drawCircle(cx + 6f, headCy + 1f, 3.2f, surfacePaint)
                highlightPaint.color = Color.WHITE
                canvas.drawCircle(cx - 7.1f, headCy - 0.1f, 1.2f, highlightPaint)
                canvas.drawCircle(cx + 4.9f, headCy - 0.1f, 1.2f, highlightPaint)
            }
        }

        private fun drawHeadAndAccessory(
            canvas: Canvas,
            cx: Float,
            headCy: Float,
            headR: Float,
            color: Int?,
            shape: String
        ) {
            surfacePaint.shader = RadialGradient(
                cx - 6f, headCy - 7f, headR * 1.3f,
                Color.parseColor("#FFFFFF"),
                Color.parseColor("#CBD5E1"),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, headCy, headR, surfacePaint)
            surfacePaint.shader = null
            canvas.drawCircle(cx, headCy, headR, contourPaint)

            surfacePaint.shader = LinearGradient(
                cx - headR, headCy - headR, cx + headR, headCy - 4f,
                Color.parseColor("#334155"), Color.parseColor("#0F172A"),
                Shader.TileMode.CLAMP
            )
            canvas.drawArc(
                RectF(cx - headR, headCy - headR, cx + headR, headCy + headR * 0.4f),
                185f, 170f, true, surfacePaint
            )
            surfacePaint.shader = null
            canvas.drawArc(
                RectF(cx - headR, headCy - headR, cx + headR, headCy + headR * 0.4f),
                185f, 170f, true, contourPaint
            )

            val isBlinking = activeState && ((breathPhase * 20f) % 20f) > 19.3f

            if (color == null) {
                renderEyes(canvas, cx, headCy, isBlinking)
                return
            }

            val dark = shadeColor(color, 0.52f)
            val light = shadeColor(color, 1.32f)

            when (shape) {
                "mask" -> {
                    val maskRect = RectF(cx - 17f, headCy - 6f, cx + 17f, headCy + 6f)
                    surfacePaint.shader = LinearGradient(
                        maskRect.left, maskRect.top, maskRect.right, maskRect.bottom,
                        light, dark, Shader.TileMode.CLAMP
                    )
                    canvas.drawRoundRect(maskRect, 8f, 8f, surfacePaint)
                    surfacePaint.shader = null
                    canvas.drawRoundRect(maskRect, 8f, 8f, contourPaint)

                    surfacePaint.color = Color.parseColor("#0F172A")
                    canvas.drawCircle(cx - 6.5f, headCy, 3.0f, surfacePaint)
                    canvas.drawCircle(cx + 6.5f, headCy, 3.0f, surfacePaint)
                    highlightPaint.color = Color.argb(135, 255, 255, 255)
                    canvas.drawLine(cx - 13f, headCy - 3f, cx - 2f, headCy - 3f, highlightPaint)
                }
                "headset" -> {
                    renderEyes(canvas, cx, headCy, isBlinking)
                    rimPaint.color = light
                    rimPaint.strokeWidth = 3.2f
                    canvas.drawArc(
                        RectF(cx - headR - 3f, headCy - headR - 3f, cx + headR + 3f, headCy + headR - 1f),
                        190f, 160f, false, rimPaint
                    )
                    rimPaint.strokeWidth = 1.5f

                    val earGrad = LinearGradient(
                        cx - headR - 6f, headCy - 6f, cx - headR + 3f, headCy + 8f,
                        light, dark, Shader.TileMode.CLAMP
                    )
                    surfacePaint.shader = earGrad
                    canvas.drawRoundRect(RectF(cx - headR - 6f, headCy - 5f, cx - headR + 3f, headCy + 7f), 4f, 4f, surfacePaint)
                    canvas.drawRoundRect(RectF(cx + headR - 3f, headCy - 5f, cx + headR + 6f, headCy + 7f), 4f, 4f, surfacePaint)
                    surfacePaint.shader = null
                }
                "monocle" -> {
                    renderEyes(canvas, cx, headCy, isBlinking)
                    rimPaint.color = light
                    rimPaint.strokeWidth = 2.4f
                    canvas.drawCircle(cx + 6.5f, headCy + 1f, 6.8f, rimPaint)
                    rimPaint.strokeWidth = 1.5f
                    highlightPaint.color = Color.argb(120, 255, 255, 255)
                    canvas.drawCircle(cx + 4.5f, headCy - 1.5f, 2.0f, highlightPaint)
                }
                "band" -> {
                    renderEyes(canvas, cx, headCy, isBlinking)
                    val bandRect = RectF(cx - headR + 1f, headCy - 10f, cx + headR - 1f, headCy - 4f)
                    surfacePaint.shader = LinearGradient(
                        bandRect.left, bandRect.top, bandRect.right, bandRect.bottom,
                        light, dark, Shader.TileMode.CLAMP
                    )
                    canvas.drawRoundRect(bandRect, 3f, 3f, surfacePaint)
                    surfacePaint.shader = null
                    canvas.drawRoundRect(bandRect, 3f, 3f, contourPaint)
                }
                "collar" -> {
                    renderEyes(canvas, cx, headCy, isBlinking)
                    val collarRect = RectF(cx - 17f, headCy + headR - 4f, cx + 17f, headCy + headR + 4f)
                    surfacePaint.shader = LinearGradient(
                        collarRect.left, collarRect.top, collarRect.right, collarRect.bottom,
                        light, dark, Shader.TileMode.CLAMP
                    )
                    canvas.drawRoundRect(collarRect, 4f, 4f, surfacePaint)
                    surfacePaint.shader = null
                    canvas.drawRoundRect(collarRect, 4f, 4f, contourPaint)
                }
                else -> {
                    val visorRect = RectF(cx - 16f, headCy - 5f, cx + 16f, headCy + 5f)
                    surfacePaint.shader = LinearGradient(
                        visorRect.left, visorRect.top, visorRect.right, visorRect.bottom,
                        light, dark, Shader.TileMode.CLAMP
                    )
                    canvas.drawRoundRect(visorRect, 5f, 5f, surfacePaint)
                    surfacePaint.shader = null
                    canvas.drawRoundRect(visorRect, 5f, 5f, contourPaint)

                    highlightPaint.color = Color.argb(150, 255, 255, 255)
                    canvas.drawLine(cx - 12f, headCy - 2f, cx - 2f, headCy - 2f, highlightPaint)
                }
            }
        }

        private fun drawPet(
            canvas: Canvas,
            px: Float,
            py: Float,
            footY: Float,
            color: Int,
            shape: String
        ) {
            drawContactShadow(canvas, px, footY + 3f, 19f, 5f, 125)

            val dark = shadeColor(color, 0.52f)
            val light = shadeColor(color, 1.28f)
            val grad = RadialGradient(
                px - 5f, py - 8f, 20f,
                light, dark, Shader.TileMode.CLAMP
            )

            when (shape) {
                "fox" -> {
                    surfacePaint.shader = grad
                    canvas.drawOval(RectF(px + 6f, py - 6f, px + 24f, py + 8f), surfacePaint)
                    surfacePaint.shader = null
                    canvas.drawOval(RectF(px + 6f, py - 6f, px + 24f, py + 8f), contourPaint)

                    surfacePaint.color = light
                    val leftEar = Path().apply {
                        moveTo(px - 12f, py - 11f)
                        lineTo(px - 7f, py - 24f)
                        lineTo(px - 2f, py - 11f)
                        close()
                    }
                    val rightEar = Path().apply {
                        moveTo(px + 2f, py - 11f)
                        lineTo(px + 7f, py - 24f)
                        lineTo(px + 12f, py - 11f)
                        close()
                    }
                    canvas.drawPath(leftEar, surfacePaint)
                    canvas.drawPath(rightEar, surfacePaint)
                    canvas.drawPath(leftEar, contourPaint)
                    canvas.drawPath(rightEar, contourPaint)

                    surfacePaint.shader = grad
                    canvas.drawRoundRect(RectF(px - 14f, py - 13f, px + 14f, py + 8f), 8f, 8f, surfacePaint)
                    surfacePaint.shader = null
                    canvas.drawRoundRect(RectF(px - 14f, py - 13f, px + 14f, py + 8f), 8f, 8f, contourPaint)
                }
                "owl" -> {
                    surfacePaint.shader = grad
                    canvas.drawCircle(px, py - 2f, 14f, surfacePaint)
                    surfacePaint.shader = null
                    canvas.drawCircle(px, py - 2f, 14f, contourPaint)

                    highlightPaint.color = Color.parseColor("#F8FAFC")
                    canvas.drawCircle(px - 5.2f, py - 4f, 4.2f, highlightPaint)
                    canvas.drawCircle(px + 5.2f, py - 4f, 4.2f, highlightPaint)
                    surfacePaint.color = Color.parseColor("#0F172A")
                    canvas.drawCircle(px - 5.2f, py - 4f, 2.2f, surfacePaint)
                    canvas.drawCircle(px + 5.2f, py - 4f, 2.2f, surfacePaint)

                    highlightPaint.color = Color.parseColor("#F59E0B")
                    val beak = Path().apply {
                        moveTo(px - 2.5f, py + 0.5f)
                        lineTo(px + 2.5f, py + 0.5f)
                        lineTo(px, py + 4.5f)
                        close()
                    }
                    canvas.drawPath(beak, highlightPaint)
                    return
                }
                "gecko" -> {
                    rimPaint.color = light
                    rimPaint.strokeWidth = 3.2f
                    canvas.drawLine(px + 12f, py + 3f, px + 23f, py - 7f, rimPaint)
                    rimPaint.strokeWidth = 1.5f

                    surfacePaint.shader = grad
                    canvas.drawRoundRect(RectF(px - 16f, py - 9f, px + 15f, py + 8f), 7f, 7f, surfacePaint)
                    surfacePaint.shader = null
                    canvas.drawRoundRect(RectF(px - 16f, py - 9f, px + 15f, py + 8f), 7f, 7f, contourPaint)
                }
                "panda" -> {
                    surfacePaint.color = Color.parseColor("#0F172A")
                    canvas.drawCircle(px - 10f, py - 13f, 5.2f, surfacePaint)
                    canvas.drawCircle(px + 10f, py - 13f, 5.2f, surfacePaint)

                    surfacePaint.shader = grad
                    canvas.drawRoundRect(RectF(px - 14f, py - 13f, px + 14f, py + 8f), 9f, 9f, surfacePaint)
                    surfacePaint.shader = null
                    canvas.drawRoundRect(RectF(px - 14f, py - 13f, px + 14f, py + 8f), 9f, 9f, contourPaint)

                    surfacePaint.color = Color.parseColor("#0F172A")
                    canvas.drawOval(RectF(px - 9f, py - 8f, px - 2.5f, py - 2f), surfacePaint)
                    canvas.drawOval(RectF(px + 2.5f, py - 8f, px + 9f, py - 2f), surfacePaint)
                    return
                }
                "lynx" -> {
                    surfacePaint.shader = grad
                    canvas.drawRoundRect(RectF(px - 14f, py - 14f, px + 14f, py + 8f), 8f, 8f, surfacePaint)
                    surfacePaint.shader = null
                    canvas.drawRoundRect(RectF(px - 14f, py - 14f, px + 14f, py + 8f), 8f, 8f, contourPaint)
                    canvas.drawLine(px - 9f, py - 14f, px - 9f, py - 22f, contourPaint)
                    canvas.drawLine(px + 9f, py - 14f, px + 9f, py - 22f, contourPaint)
                }
                else -> {
                    rimPaint.color = light
                    canvas.drawLine(px, py - 14f, px, py - 22f, rimPaint)
                    highlightPaint.color = light
                    canvas.drawCircle(px, py - 23f, 3.0f, highlightPaint)

                    surfacePaint.shader = grad
                    canvas.drawRoundRect(RectF(px - 14f, py - 14f, px + 14f, py + 8f), 8f, 8f, surfacePaint)
                    surfacePaint.shader = null
                    canvas.drawRoundRect(RectF(px - 14f, py - 14f, px + 14f, py + 8f), 8f, 8f, contourPaint)
                }
            }

            surfacePaint.color = Color.parseColor("#0F172A")
            canvas.drawCircle(px - 5.5f, py - 5f, 2.2f, surfacePaint)
            canvas.drawCircle(px + 5.5f, py - 5f, 2.2f, surfacePaint)
            highlightPaint.color = Color.WHITE
            canvas.drawCircle(px - 6.2f, py - 5.8f, 0.9f, highlightPaint)
            canvas.drawCircle(px + 4.8f, py - 5.8f, 0.9f, highlightPaint)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 20f || h <= 20f) return

            val bobOffset = if (activeState) {
                (kotlin.math.sin(breathPhase * Math.PI * 2.0) * 3.5).toFloat()
            } else {
                0f
            }

            // Solo el personaje y la mascota saltan; el piso y los accesorios del lobby quedan fijos
            val charHop = if (activeHopTarget == HopTarget.CHARACTER || activeHopTarget == HopTarget.SCENE) hopLiftPx else 0f
            val petHop = if (activeHopTarget == HopTarget.PET || activeHopTarget == HopTarget.SCENE) hopLiftPx else 0f

            roomWallPaint.shader = LinearGradient(
                0f, 0f, w, h * 0.72f,
                intArrayOf(
                    Color.parseColor("#1A2130"),
                    Color.parseColor("#121722"),
                    Color.parseColor("#0D1018")
                ),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(RectF(2f, 2f, w - 2f, h - 2f), 22f, 22f, roomWallPaint)
            roomWallPaint.shader = null

            val floorTop = h * 0.68f
            val floorRect = RectF(6f, floorTop, w - 6f, h - 6f)
            floorPaint.shader = LinearGradient(
                0f, floorTop, 0f, h,
                intArrayOf(
                    Color.parseColor("#171D2A"),
                    Color.parseColor("#0E121B")
                ),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(floorRect, 20f, 20f, floorPaint)
            floorPaint.shader = null
            canvas.drawLine(20f, floorTop + 12f, w - 20f, floorTop + 12f, floorPlankPaint)

            val lx = w * 0.16f
            val baseY = floorTop + 6f
            visuals.lobbyColor?.let { lobbyCol ->
                drawLobbyObject(canvas, lx, baseY, lobbyCol, visuals.lobbyShape)
            }

            val cx = w * 0.5f
            val footY = floorTop + 7f
            drawContactShadow(canvas, cx, footY + 4f, 32f, 8f, 155)

            val torsoTop = footY - 54f + bobOffset - charHop
            val torsoBottom = footY - 16f + bobOffset - charHop
            val ropaCol = visuals.ropaColor ?: if (activeState) {
                Color.parseColor("#38BDF8")
            } else {
                Color.parseColor("#64748B")
            }
            drawCharacterBodyAndClothing(canvas, cx, torsoTop, torsoBottom, ropaCol, visuals.ropaShape)

            val headCy = torsoTop - 20f
            val headR = 18f
            characterHitRect.set(cx - 32f, headCy - headR - 14f, cx + 32f, footY + 14f)
            drawHeadAndAccessory(canvas, cx, headCy, headR, visuals.accesorioColor, visuals.accesorioShape)

            val px = w * 0.78f
            val py = footY - 12f + (bobOffset * 0.7f) - petHop
            petHitRect.set(px - 28f, py - 28f, px + 28f, footY + 14f)
            visuals.mascotaColor?.let { petCol ->
                drawPet(canvas, px, py, footY, petCol, visuals.mascotaShape)
            }
        }

        override fun onDetachedFromWindow() {
            releaseAnimation()
            super.onDetachedFromWindow()
        }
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
            "2. Ganas puntos por buen uso real." to
                "Suma +15 pts por corte realizado y +10 pts al cerrar una racha sin excederte. No hay puntos por dejar la app abierta.",
            "3. Personaliza tu personaje y mini lobby." to
                "Ponle nombre a tu personaje y canjea puntos por ropa, accesorios, mascota o elementos del lobby.",
            "4. Ajusta el comportamiento desde Ajustes." to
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

    private fun showLobbyStudioDialog(scrollOffsetY: Int = 0) {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(colorDialogBg)
            setPadding(36, 30, 36, 22)
        }

        val tvTitle = TextView(this).apply {
            text = "Recompensas"
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            setPadding(0, 0, 0, 8)
        }

        val tvPointsAvailable = TextView(this).apply {
            text = "Puntos disponibles: ${getUsablePoints()} pts"
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorAccentLime)
            setPadding(0, 0, 0, 4)
        }

        val tvPointsRule = TextView(this).apply {
            text = "Gana +15 por corte y +10 por cierre de racha."
            textSize = 12f
            setTextColor(colorTextSecondary)
            setPadding(0, 0, 0, 16)
        }

        val tvNameLabel = TextView(this).apply {
            text = "Nombra a tu personaje"
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            setPadding(0, 0, 0, 8)
        }

        val nameRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 16
            }
        }

        val etName = EditText(this).apply {
            setText(getCharacterName())
            setTextColor(colorTextPrimary)
            textSize = 14f
            filters = arrayOf(InputFilter.LengthFilter(16))
            background = makeCardDrawable(colorInset, colorBorderStrong, 16f, 1)
            setPadding(18, 12, 18, 12)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 10
            }
        }

        val btnUpdateName = Button(this).apply {
            text = "Actualizar"
            textSize = 12f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorBg)
            background = makeCardDrawable(colorAccentCyan, colorAccentCyan, 16f, 0)
            setPadding(18, 12, 18, 12)
        }

        nameRow.addView(etName)
        nameRow.addView(btnUpdateName)

        container.addView(tvTitle)
        container.addView(tvPointsAvailable)
        container.addView(tvPointsRule)
        container.addView(tvNameLabel)
        container.addView(nameRow)

        val scrollHintRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(2, 0, 2, 8)
        }

        val tvCatalogCaption = TextView(this).apply {
            text = "CATÁLOGO (${lobbyCatalog.size})"
            textSize = 10f
            letterSpacing = 0.1f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextSecondary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val tvScrollHint = TextView(this).apply {
            text = "↓ Desliza para ver más"
            textSize = 10f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorAccentCyan)
        }

        scrollHintRow.addView(tvCatalogCaption)
        scrollHintRow.addView(tvScrollHint)
        container.addView(scrollHintRow)

        var dialogRef: AlertDialog? = null

        val itemsScrollView = ScrollView(this).apply {
            // Altura ajustada para que el último ítem visible asome ligeramente hacia abajo
            val maxListHeightPx = (resources.displayMetrics.density * 292f).toInt()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                maxListHeightPx
            )
            isVerticalScrollBarEnabled = true
            isScrollbarFadingEnabled = false
            overScrollMode = View.OVER_SCROLL_ALWAYS
            setOnScrollChangeListener { _, _, scrollY, _, _ ->
                tvScrollHint.alpha = if (scrollY > 12) 0.25f else 1.0f
            }
        }

        val listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        fun refreshStudioHeader() {
            tvPointsAvailable.text = "Puntos disponibles: ${getUsablePoints()} pts"
            refreshUi()
        }

        btnUpdateName.setOnClickListener {
            val clean = etName.text.toString().trim().ifEmpty { "Nexo" }
            getPrefs().edit().putString("character_name", clean).apply()
            Toast.makeText(this, "Nombre actualizado a $clean", Toast.LENGTH_SHORT).show()
            refreshStudioHeader()
        }

        lobbyCatalog.forEach { item ->
            val unlocked = isItemUnlocked(item.id)
            val equipped = isItemEquipped(item.id)
            val itemAccent = Color.parseColor(item.accentHex)

            val rowCard = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = makeCardDrawable(colorInset, colorBorder, 16f, 1)
                setPadding(16, 10, 16, 10)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = 8
                }
            }

            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = 10
                }
            }

            val tvItemMeta = TextView(this).apply {
                val statusLabel = if (unlocked) "Desbloqueado" else "${item.cost} pts"
                text = "${item.category.uppercase(Locale.getDefault())} · $statusLabel"
                textSize = 10f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(if (unlocked) colorAccentLime else itemAccent)
            }

            val tvItemName = TextView(this).apply {
                text = item.name
                textSize = 13f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(colorTextPrimary)
            }

            infoCol.addView(tvItemMeta)
            infoCol.addView(tvItemName)

            val actionBtn = Button(this).apply {
                text = when {
                    !unlocked -> "Canjear"
                    equipped -> "Quitar"
                    else -> "Equipar"
                }
                textSize = 11f
                isAllCaps = false
                setTypeface(typeface, Typeface.BOLD)
                setPadding(16, 8, 16, 8)
                if (!unlocked) {
                    val canAfford = getUsablePoints() >= item.cost
                    setTextColor(if (canAfford) colorBg else colorTextMuted)
                    background = makeCardDrawable(
                        if (canAfford) colorAccentLime else colorSurfaceElevated,
                        if (canAfford) colorAccentLime else colorBorder,
                        14f,
                        1
                    )
                } else {
                    setTextColor(colorTextPrimary)
                    background = makeCardDrawable(colorSurfaceElevated, colorBorderStrong, 14f, 1)
                }
            }

            actionBtn.setOnClickListener {
                val currentScrollY = itemsScrollView.scrollY
                val prefs = getPrefs()
                if (!isItemUnlocked(item.id)) {
                    val pts = getUsablePoints()
                    if (pts < item.cost) {
                        Toast.makeText(
                            this,
                            "Te faltan ${item.cost - pts} pts por buen uso.",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }
                    prefs.edit()
                        .putInt("usable_points", pts - item.cost)
                        .putBoolean("item_unlocked_${item.id}", true)
                        .putBoolean("item_equipped_${item.id}", true)
                        .apply()
                    Toast.makeText(this, "Canjeaste ${item.name}", Toast.LENGTH_SHORT).show()
                } else {
                    val nextEquip = !isItemEquipped(item.id)
                    prefs.edit().putBoolean("item_equipped_${item.id}", nextEquip).apply()
                }
                refreshStudioHeader()
                dialogRef?.dismiss()
                showLobbyStudioDialog(currentScrollY)
            }

            rowCard.addView(infoCol)
            rowCard.addView(actionBtn)
            listContainer.addView(rowCard)
        }

        itemsScrollView.addView(listContainer)
        container.addView(itemsScrollView)

        val dialog = AlertDialog.Builder(this)
            .setView(container)
            .setPositiveButton("Cerrar", null)
            .create()

        dialogRef = dialog
        dialog.show()
        dialog.window?.setBackgroundDrawable(
            makeCardDrawable(colorDialogBg, colorBorderStrong, 28f, 2)
        )
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(colorAccentLime)

        if (scrollOffsetY > 0) {
            itemsScrollView.post {
                itemsScrollView.scrollTo(0, scrollOffsetY)
                tvScrollHint.alpha = 0.25f
            }
        }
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
        radarTapStreak = 0
        lastRadarTapMs = 0L
        ensureDefaultScrollLimit()
        syncSlidersFromPrefs()
        refreshUi()
        if (::radarSphereView.isInitialized && showingStatusScreen) {
            radarSphereView.resumeIfActive()
        }
        if (::miniLobbyView.isInitialized && showingStatusScreen) {
            miniLobbyView.resumeIfActive()
        }
    }

    override fun onPause() {
        radarTapStreak = 0
        lastRadarTapMs = 0L
        if (::radarSphereView.isInitialized) {
            radarSphereView.pauseAnimation()
        }
        if (::miniLobbyView.isInitialized) {
            miniLobbyView.pauseAnimation()
        }
        super.onPause()
    }

    override fun onDestroy() {
        if (::radarSphereView.isInitialized) {
            radarSphereView.releaseAnimation()
        }
        if (::miniLobbyView.isInitialized) {
            miniLobbyView.releaseAnimation()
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
                radarTapStreak = 0
                lastRadarTapMs = 0L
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
                radarTapStreak = 0
                lastRadarTapMs = 0L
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
            setOnClickListener { handleRadarSecretTap() }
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
                bottomMargin = 20
            }
        }

        val lobbyCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeGradientCardDrawable(
                topColor = colorSurfaceElevated,
                bottomColor = colorSurface,
                strokeColor = colorBorderStrong,
                cornerRadiusPx = 24f,
                strokeWidthPx = 2
            )
            setPadding(22, 18, 22, 20)
            layoutParams = gap(18)
        }

        val lobbyHeaderRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = gap(12)
        }

        tvLobbyCharacterName = TextView(this).apply {
            text = "Nexo"
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        tvLobbyPointsBadge = TextView(this).apply {
            text = "0 pts"
            textSize = 12f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorBg)
            background = makeLimeGradientPillDrawable()
            setPadding(18, 6, 18, 6)
        }

        lobbyHeaderRow.addView(tvLobbyCharacterName)
        lobbyHeaderRow.addView(tvLobbyPointsBadge)

        val lobbyHeightPx = (resources.displayMetrics.density * 116f).toInt()
        miniLobbyView = MiniLobbyView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                lobbyHeightPx
            ).apply {
                bottomMargin = 10
            }
        }

        tvLobbyEquippedSummary = TextView(this).apply {
            text = "Sin extras equipados · Canjea puntos ganados por buen uso"
            textSize = 12f
            setTextColor(colorTextSecondary)
            layoutParams = gap(12)
        }

        btnOpenLobbyStudio = Button(this).apply {
            text = "Recompensas"
            textSize = 13f
            isAllCaps = false
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colorTextPrimary)
            background = makeCardDrawable(colorInset, colorBorderStrong, 16f, 1)
            setPadding(18, 14, 18, 14)
            setOnClickListener { showLobbyStudioDialog(0) }
        }

        lobbyCard.addView(lobbyHeaderRow)
        lobbyCard.addView(miniLobbyView)
        lobbyCard.addView(tvLobbyEquippedSummary)
        lobbyCard.addView(btnOpenLobbyStudio)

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
        bottomRadarZone.addView(lobbyCard)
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

        val stateFloatingCard = createFloatingAccordionCard(
            titleUpper = "ESTADO Y PERMISOS",
            accentColor = colorAccentCyan,
            initiallyExpanded = false
        ) { body ->
            body.addView(tvPanelStateLabel)
            body.addView(tvPanelStateHint)
            body.addView(switchProtection)
            body.addView(btnPanelBattery)
            body.addView(btnPanelAccessibility)
        }.apply {
            layoutParams = gap(20)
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

        val paramsFloatingCard = createFloatingAccordionCard(
            titleUpper = "PARÁMETROS DE DETECCIÓN",
            accentColor = colorAccentAmber,
            initiallyExpanded = false
        ) { body ->
            body.addView(makeSliderHeaderRow(tvMaxScrollsLabel, tvMaxScrollsPill, 0))
            body.addView(seekMaxScrolls)
            body.addView(createDividerView(16, 16))
            body.addView(makeSliderHeaderRow(tvCooldownLabel, tvCooldownPill, 0))
            body.addView(seekCooldown)
            body.addView(createDividerView(16, 16))
            body.addView(makeSliderHeaderRow(tvResetWindowLabel, tvResetWindowPill, 0))
            body.addView(seekResetWindow)
        }.apply {
            layoutParams = gap(20)
        }

        val statsBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeCardDrawable(colorInset, colorBorder, 20f, 1)
            setPadding(20, 18, 20, 18)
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

        val statsFloatingCard = createFloatingAccordionCard(
            titleUpper = "ACTIVIDAD Y ESTADÍSTICAS",
            accentColor = colorAccentLime,
            initiallyExpanded = false
        ) { body ->
            body.addView(statsBox)
        }.apply {
            layoutParams = gap(12)
        }

        settingsPanelContainer.addView(headerRow)
        settingsPanelContainer.addView(stateFloatingCard)
        settingsPanelContainer.addView(paramsFloatingCard)
        settingsPanelContainer.addView(statsFloatingCard)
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

    private fun refreshLobbyUi(enabled: Boolean) {
        val equipped = getEquippedItems()
        val visuals = buildEquippedVisuals(equipped)
        tvLobbyCharacterName.text = getCharacterName()
        tvLobbyPointsBadge.text = "${getUsablePoints()} pts"
        miniLobbyView.updateLobbyState(enabled && showingStatusScreen, visuals)

        val equippedNames = equipped.map { it.name }
        tvLobbyEquippedSummary.text = if (equippedNames.isEmpty()) {
            "Sin extras equipados · Canjea puntos ganados por buen uso"
        } else {
            "Equipado: ${equippedNames.joinToString(" · ")}"
        }
    }

    private fun refreshUi() {
        syncPointsFromGoodUsage()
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
            miniLobbyView.updateLobbyState(false, buildEquippedVisuals(getEquippedItems()))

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
        refreshLobbyUi(enabled)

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
            tvRadarActiveBrace.text = "AntiScroll activo"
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
            tvRadarActiveBrace.text = "AntiScroll inactivo"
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