package com.lowwatercounty.game.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.lowwatercounty.game.BuildConfig
import com.lowwatercounty.game.data.SaveSlotSummary
import com.lowwatercounty.game.media.PixelAssetStore
import com.lowwatercounty.game.sim.AppLang
import com.lowwatercounty.game.sim.GameClock
import com.lowwatercounty.game.sim.L10n
import com.lowwatercounty.game.sim.LocationId
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin

enum class SaveSlotModalMode { LOAD, NEW_GAME }

class TitleBackdropView(
    context: Context,
    private val assets: PixelAssetStore,
    private var reduceMotion: Boolean
) : View(context) {

    private val pixelPaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
        isDither = false
    }
    private val scrimPaint = Paint()
    private val motePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var animTick = 0
    private var isRunning = false
    private val dstRect = RectF()
    private val srcRect = Rect()

    // Deterministic gentle warm fireflies / dawn pollen motes drifting over the valley
    private val motes = Array(16) { i ->
        floatArrayOf(
            ((i * 67 + 19) % 100) / 100f,       // baseX
            0.28f + ((i * 43 + 11) % 45) / 100f, // baseY
            0.6f + (i % 4) * 0.35f,              // speed
            (i * 1.17f)                          // phase
        )
    }

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!isRunning || reduceMotion) return
            animTick = (animTick + 1) % 36000
            invalidate()
            postDelayed(this, 60L)
        }
    }

    fun setReduceMotion(reduce: Boolean) {
        reduceMotion = reduce
        if (reduceMotion) {
            removeCallbacks(tickRunnable)
            invalidate()
        } else if (isRunning) {
            removeCallbacks(tickRunnable)
            postDelayed(tickRunnable, 60L)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isRunning = true
        if (!reduceMotion) {
            removeCallbacks(tickRunnable)
            postDelayed(tickRunnable, 60L)
        }
    }

    override fun onDetachedFromWindow() {
        isRunning = false
        removeCallbacks(tickRunnable)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        canvas.drawColor(Color.parseColor("#17232F"))

        val sheet: Bitmap? = assets.getBitmap("runtime/title/title_bg_waterfall_8f.png")
        val bg: Bitmap? = sheet ?: assets.getBitmap("runtime/title/title_bg_360x640.png")
        if (bg != null) {
            val frameCount = if (sheet != null && sheet.width >= sheet.height * 4) 8 else 1
            val fw = bg.width / frameCount
            val fh = bg.height
            val frameIdx = if (frameCount > 1 && !reduceMotion) (animTick / 2) % frameCount else 0
            val frameOffsetX = frameIdx * fw

            // Center-crop scaled slightly upward so sky + animated dam waterfall + garage stay framed cleanly
            val srcRatio = fw.toFloat() / fh.toFloat()
            val dstRatio = w / h
            if (dstRatio > srcRatio) {
                val cropH = (fw / dstRatio).toInt().coerceAtMost(fh)
                val top = ((fh - cropH) * 0.42f).toInt().coerceIn(0, fh - cropH)
                srcRect.set(frameOffsetX, top, frameOffsetX + fw, top + cropH)
            } else {
                val cropW = (fh * dstRatio).toInt().coerceAtMost(fw)
                val left = ((fw - cropW) / 2).coerceIn(0, fw - cropW)
                srcRect.set(frameOffsetX + left, 0, frameOffsetX + left + cropW, fh)
            }
            dstRect.set(0f, 0f, w, h)
            canvas.drawBitmap(bg, srcRect, dstRect, pixelPaint)
        }

        // Soft natural gradient: whisper-light top tint for corner icons, smooth bottom shade over gravel road
        // so floating pixel buttons stay crisp without hiding the valley river, bridge, or Mercer Garage!
        scrimPaint.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(
                Color.parseColor("#44101A24"),
                Color.parseColor("#00101A24"),
                Color.parseColor("#00101A24"),
                Color.parseColor("#78111B24"),
                Color.parseColor("#CC111B24")
            ),
            floatArrayOf(0f, 0.14f, 0.56f, 0.80f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, scrimPaint)

        // Subtle warm fireflies drifting above the river & garage doorway
        if (!reduceMotion) {
            val t = animTick * 0.045f
            val density = resources.displayMetrics.density
            for (m in motes) {
                val x = ((m[0] + sin((t * 0.45f * m[2] + m[3]).toDouble()).toFloat() * 0.03f) * w)
                val y = ((m[1] + sin((t * 0.75f * m[2] + m[3] * 1.7f).toDouble()).toFloat() * 0.02f) * h)
                val pulse = 0.35f + 0.65f * ((sin((t * 1.6f + m[3]).toDouble()).toFloat() + 1f) * 0.5f)
                motePaint.color = Color.argb((pulse * 175).toInt().coerceIn(25, 200), 255, 206, 104)
                val r = (1.6f + (m[2] - 0.6f)) * density
                canvas.drawCircle(x, y, r, motePaint)
            }
        }
    }
}

class LoadingLanternView(
    context: Context,
    private val assets: PixelAssetStore,
    private val reduceMotion: Boolean
) : View(context) {

    private val pixelPaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
        isDither = false
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var frameIdx = 0
    private var running = false
    private val srcRect = Rect()
    private val dstRect = RectF()

    private val frameTick = object : Runnable {
        override fun run() {
            if (!running || reduceMotion) return
            frameIdx = (frameIdx + 1) % 4
            invalidate()
            postDelayed(this, 220L)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        running = true
        if (!reduceMotion) {
            removeCallbacks(frameTick)
            postDelayed(frameTick, 220L)
        }
    }

    override fun onDetachedFromWindow() {
        running = false
        removeCallbacks(frameTick)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val pulse = when (frameIdx) {
            1 -> 0.50f
            3 -> 0.36f
            else -> 0.43f
        }
        val radius = minOf(w, h) * 0.52f
        glowPaint.shader = RadialGradient(
            w * 0.5f, h * 0.54f, radius.coerceAtLeast(1f),
            intArrayOf(
                Color.argb((pulse * 220).toInt(), 255, 202, 88),
                Color.argb((pulse * 80).toInt(), 255, 168, 64),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(w * 0.5f, h * 0.54f, radius, glowPaint)

        val sheet = assets.getBitmap("runtime/title/loading_emblem_4f.png") ?: return
        val fw = sheet.width / 4
        val fh = sheet.height
        if (fw <= 0 || fh <= 0) return
        val idx = if (reduceMotion) 1 else frameIdx
        srcRect.set(idx * fw, 0, (idx + 1) * fw, fh)
        val pad = minOf(w, h) * 0.14f
        dstRect.set(pad, pad, w - pad, h - pad)
        canvas.drawBitmap(sheet, srcRect, dstRect, pixelPaint)
    }
}

object TitleAndLoadingScreenBuilder {

    data class TitleCallbacks(
        val onContinue: (Int) -> Unit,
        val onOpenLoadSlots: () -> Unit,
        val onOpenNewGameSlots: () -> Unit,
        val onQuickStartNewGame: (Int) -> Unit,
        val onOpenSettings: () -> Unit,
        val onCheckUpdates: () -> Unit,
        val onToggleMusic: () -> Unit,
        val onToggleLanguage: (AppLang) -> Unit
    )

    data class LoadingHandle(
        val root: View,
        val updateProgress: (Int, String) -> Unit
    )

    fun buildTitleScreen(
        context: Context,
        ui: UiKit,
        assets: PixelAssetStore,
        slots: List<SaveSlotSummary>,
        continueSlot: SaveSlotSummary?,
        musicEnabled: Boolean,
        reduceMotion: Boolean,
        updateAvailable: Boolean,
        insetLeft: Int,
        insetTop: Int,
        insetRight: Int,
        insetBottom: Int,
        cb: TitleCallbacks
    ): View {
        val frame = FrameLayout(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        // Layer 0: Full-bleed crisp pixel-art Lowwater Valley dawn backdrop
        val backdrop = TitleBackdropView(context, assets, reduceMotion).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        frame.addView(backdrop)

        // Layer 1: Static zero-scroll Title UI respecting notch & gesture bar insets
        val overlay = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(
                insetLeft + ui.dp(14),
                insetTop + ui.dp(10),
                insetRight + ui.dp(14),
                insetBottom + ui.dp(12)
            )
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        // 1. Uniform 40x40dp Pixel-Art Square Corner Buttons (100% symmetrical, zero wide/squished mismatch!)
        val btnPx = ui.dp(40)
        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = ui.dp(6) }

            val musicBtn = FrameLayout(context).apply {
                isClickable = true
                isFocusable = true
                contentDescription = "Toggle Music"
                background = ui.pixelIconButtonDrawable(highlight = false)
                alpha = if (musicEnabled) 0.95f else 0.72f
                layoutParams = LinearLayout.LayoutParams(btnPx, btnPx)
                addView(ui.pixelIcon("runtime/ui/ic_music_24.png", 19).apply {
                    alpha = if (musicEnabled) 1f else 0.35f
                    layoutParams = FrameLayout.LayoutParams(ui.dp(19), ui.dp(19), Gravity.CENTER)
                })
                if (!musicEnabled) {
                    addView(TextView(context).apply {
                        text = "×"
                        setTextColor(ui.alert)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        ui.applyFont(this, bold = true)
                        setPadding(0, 0, ui.dp(5), ui.dp(2))
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            Gravity.BOTTOM or Gravity.END
                        )
                    })
                }
                setOnClickListener {
                    ui.haptic(it)
                    cb.onToggleMusic()
                }
            }
            addView(musicBtn)

            addView(View(context).apply {
                layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
            })

            val langBtn = FrameLayout(context).apply {
                isClickable = true
                isFocusable = true
                contentDescription = "Toggle Language"
                background = ui.pixelIconButtonDrawable(highlight = false)
                alpha = 0.95f
                layoutParams = LinearLayout.LayoutParams(btnPx, btnPx).apply { marginEnd = ui.dp(6) }
                addView(TextView(context).apply {
                    text = if (L10n.isId()) "ID" else "EN"
                    gravity = Gravity.CENTER
                    setTextColor(ui.paper)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    ui.applyFont(this, bold = true)
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        Gravity.CENTER
                    )
                })
                setOnClickListener {
                    ui.haptic(it)
                    val next = if (L10n.isId()) AppLang.EN else AppLang.ID
                    cb.onToggleLanguage(next)
                }
            }
            addView(langBtn)

            val updateIconBtn = FrameLayout(context).apply {
                isClickable = true
                isFocusable = true
                contentDescription = "Title Check Update"
                background = ui.pixelIconButtonDrawable(highlight = updateAvailable)
                alpha = 0.95f
                layoutParams = LinearLayout.LayoutParams(btnPx, btnPx).apply { marginEnd = ui.dp(6) }
                addView(ui.pixelIcon("runtime/ui/ic_update_24.png", 19).apply {
                    layoutParams = FrameLayout.LayoutParams(ui.dp(19), ui.dp(19), Gravity.CENTER)
                })
                if (updateAvailable) {
                    addView(TextView(context).apply {
                        text = "★"
                        setTextColor(ui.riverInk)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                        ui.applyFont(this, bold = true)
                        setPadding(0, ui.dp(2), ui.dp(4), 0)
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            Gravity.TOP or Gravity.END
                        )
                    })
                }
                setOnClickListener {
                    ui.haptic(it)
                    cb.onCheckUpdates()
                }
            }
            addView(updateIconBtn)

            val settingsIconBtn = FrameLayout(context).apply {
                isClickable = true
                isFocusable = true
                contentDescription = "Title Settings"
                background = ui.pixelIconButtonDrawable(highlight = false)
                alpha = 0.95f
                layoutParams = LinearLayout.LayoutParams(btnPx, btnPx)
                addView(ui.pixelIcon("runtime/ui/ic_settings_24.png", 19).apply {
                    layoutParams = FrameLayout.LayoutParams(ui.dp(19), ui.dp(19), Gravity.CENTER)
                })
                setOnClickListener {
                    ui.haptic(it)
                    cb.onOpenSettings()
                }
            }
            addView(settingsIconBtn)
        }
        overlay.addView(topRow)

        // 2. Hero Logo Plaque floating cleanly in open dawn sky (ZERO distracting subtitle bar!)
        val logoBmp = assets.getBitmap("runtime/title/title_logo_320x120.png")
        val logoView = ImageView(context).apply {
            contentDescription = "Lowwater County Logo"
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            if (logoBmp != null) {
                setImageDrawable(BitmapDrawable(context.resources, logoBmp).apply {
                    setFilterBitmap(false)
                    setAntiAlias(false)
                })
            }
            val targetW = ui.dp(minOf(316, (ui.screenWidthDp() - 32).toInt().coerceAtLeast(244)))
            val targetH = (targetW * 120f / 320f).toInt()
            layoutParams = LinearLayout.LayoutParams(targetW, targetH).apply {
                topMargin = ui.dp(8)
            }
        }
        overlay.addView(logoView)

        // 3. Open Scenic Window Spacer (lets the Dam, Footbridge & Mercer Garage shine unobstructed!)
        overlay.addView(View(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        })

        // 4. Floating Frameless Pixel-Art Menu Buttons directly over the shaded gravel road (NO heavy dialog cage!)
        val occupiedCount = slots.count { it.exists }
        val menuDock = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(ui.dp(10), 0, ui.dp(10), ui.dp(2))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        if (continueSlot != null) {
            val summaryLine = if (continueSlot.migrationError != null) {
                L10n.t("Slot #${continueSlot.slotId} · Needs recovery", "Slot #${continueSlot.slotId} · Perlu pemulihan")
            } else {
                L10n.t(
                    "Slot #${continueSlot.slotId} · Day ${continueSlot.day} · ${L10n.shortLocName(continueSlot.location)} · $${continueSlot.cash}",
                    "Slot #${continueSlot.slotId} · Hari ${continueSlot.day} · ${L10n.shortLocName(continueSlot.location)} · $${continueSlot.cash}"
                )
            }
            menuDock.addView(
                buildCenteredTitleButton(
                    context = context,
                    ui = ui,
                    iconAsset = "runtime/ui/ic_play_24.png",
                    title = L10n.t("Continue", "Lanjutkan"),
                    subtitle = summaryLine,
                    isPrimary = true,
                    contentDesc = "Continue Game"
                ) { cb.onContinue(continueSlot.slotId) }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = ui.dp(8) }
                }
            )

            val loadBtn = buildCenteredTitleButton(
                context = context,
                ui = ui,
                iconAsset = "runtime/ui/ic_save_slot_24.png",
                title = L10n.t("Load Game", "Muat Game"),
                subtitle = "$occupiedCount/3 ${L10n.t("Slots", "Slot")}",
                isPrimary = false,
                contentDesc = "Load Game"
            ) { cb.onOpenLoadSlots() }

            val newBtn = buildCenteredTitleButton(
                context = context,
                ui = ui,
                iconAsset = "runtime/ui/ic_plant_24.png",
                title = L10n.t("New Game", "Mulai Baru"),
                subtitle = L10n.t("Choose slot", "Pilih slot"),
                isPrimary = false,
                contentDesc = "New Game"
            ) { cb.onOpenNewGameSlots() }

            menuDock.addView(ui.twoColumnRow(loadBtn, newBtn, bottomMarginDp = 10))
        } else {
            menuDock.addView(
                buildCenteredTitleButton(
                    context = context,
                    ui = ui,
                    iconAsset = "runtime/ui/ic_play_24.png",
                    title = L10n.t("Start New Game", "Mulai Permainan Baru"),
                    subtitle = L10n.t("Day 1 · Mercer Garage", "Hari 1 · Mercer Garage"),
                    isPrimary = true,
                    contentDesc = "New Game"
                ) { cb.onQuickStartNewGame(1) }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = ui.dp(10) }
                }
            )
        }

        // Subtle single version stamp blended naturally over the bottom road (no box!)
        menuDock.addView(TextView(context).apply {
            text = if (updateAvailable) {
                L10n.t("v${BuildConfig.VERSION_NAME} · ★ Update Available — Tap ↑", "v${BuildConfig.VERSION_NAME} · ★ Update Tersedia — Ketuk ↑")
            } else {
                "v${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}"
            }
            gravity = Gravity.CENTER
            setTextColor(if (updateAvailable) ui.amber else Color.parseColor("#B8D4DCE2"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setShadowLayer(4f, 0f, 1.5f, Color.parseColor("#CC0A1118"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            if (updateAvailable) {
                setOnClickListener {
                    ui.haptic(it)
                    cb.onCheckUpdates()
                }
            }
        })

        overlay.addView(menuDock)
        frame.addView(overlay)
        return frame
    }

    private fun buildCenteredTitleButton(
        context: Context,
        ui: UiKit,
        iconAsset: String,
        title: String,
        subtitle: String,
        isPrimary: Boolean,
        contentDesc: String,
        onClick: () -> Unit
    ): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        isClickable = true
        isFocusable = true
        contentDescription = contentDesc
        minimumHeight = ui.dp(if (isPrimary) 56 else 52)
        background = ui.pixelButtonDrawable(isPrimary = isPrimary, enabled = true)
        alpha = if (isPrimary) 0.98f else 0.94f
        setPadding(ui.dp(12), ui.dp(9), ui.dp(12), ui.dp(9))

        val titleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(ui.pixelIcon(iconAsset, if (isPrimary) 19 else 17).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(6)
            })
            addView(TextView(context).apply {
                text = title
                setTextColor(if (isPrimary) ui.riverInk else ui.paper)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isPrimary) 16.5f else 13.5f)
                ui.applyFont(this, bold = true, display = isPrimary)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
        }
        addView(titleRow)

        if (subtitle.isNotBlank()) {
            addView(TextView(context).apply {
                text = subtitle
                gravity = Gravity.CENTER
                setTextColor(if (isPrimary) Color.parseColor("#243544") else ui.recovery)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, ui.dp(2), 0, 0)
            })
        }

        setOnClickListener {
            ui.haptic(it)
            onClick()
        }
    }

    fun buildSaveSlotsModal(
        context: Context,
        ui: UiKit,
        mode: SaveSlotModalMode,
        slots: List<SaveSlotSummary>,
        lastPlayedSlot: Int,
        onLoadSlot: (Int) -> Unit,
        onStartNewInSlot: (Int) -> Unit,
        onDeleteSlot: (Int) -> Unit,
        onBack: () -> Unit
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val headerTitle = if (mode == SaveSlotModalMode.LOAD) {
            L10n.t("Load Game (3 Save Slots)", "Muat Game (3 Slot Save)")
        } else {
            L10n.t("New Game — Choose Slot", "Permainan Baru — Pilih Slot")
        }
        val headerSub = if (mode == SaveSlotModalMode.LOAD) {
            L10n.t("Select a saved valley to continue, or free up a slot.", "Pilih save yang ingin dilanjutkan, atau hapus slot lama.")
        } else {
            L10n.t("Pick an empty slot for a fresh Day 1 run, or overwrite an existing slot.", "Pilih slot kosong untuk mulai Hari 1 baru, atau timpa slot yang ada.")
        }

        root.addView(ui.iconTextRow("runtime/ui/ic_save_slot_24.png", headerTitle, ui.amber, bold = true))
        root.addView(ui.smallText(headerSub, ui.recovery))
        root.addView(ui.spacer(4))

        val dateFmt = SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault())

        for (slot in slots) {
            val isRecent = slot.exists && slot.slotId == lastPlayedSlot
            val stroke = when {
                mode == SaveSlotModalMode.NEW_GAME && !slot.exists -> ui.amber
                isRecent -> ui.amber
                slot.exists -> ui.moss
                else -> ui.borderDim
            }

            root.addView(ui.subCard(if (slot.exists) ui.cardDark else ui.deepSlot, stroke, paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
                if (!slot.exists) {
                    addView(ui.iconTextRow("runtime/ui/ic_save_slot_24.png", "${L10n.t("Slot", "Slot")} #${slot.slotId} — ${L10n.t("Empty", "Kosong")}", ui.paper, bold = true))
                    if (mode == SaveSlotModalMode.NEW_GAME) {
                        addView(
                            ui.primaryButton(L10n.t("Start New in Slot #${slot.slotId}", "Mulai Baru di Slot #${slot.slotId}"), compact = true) {
                                onStartNewInSlot(slot.slotId)
                            }
                        )
                    } else {
                        addView(ui.smallText(L10n.t("No saved valley yet.", "Belum ada data permainan."), ui.disabledText))
                    }
                } else {
                    val recentTag = if (isRecent) L10n.t(" ★ Last Played", " ★ Terakhir") else ""
                    addView(
                        ui.iconTextRow(
                            slot.location.pinAsset,
                            "${L10n.t("Slot", "Slot")} #${slot.slotId} · ${L10n.t("Day", "Hari")} ${slot.day} (${GameClock.formatTime12h(slot.minuteOfDay)})$recentTag",
                            ui.amber,
                            bold = true
                        )
                    )
                    if (slot.migrationError != null) {
                        addView(ui.smallText("⚠ ${slot.migrationError}", ui.alert))
                    } else {
                        val updatedStr = if (slot.updatedAtMs > 0L) " · ${dateFmt.format(Date(slot.updatedAtMs))}" else ""
                        addView(
                            ui.smallText(
                                "${L10n.locationName(slot.location)} · $${slot.cash} · Lv.${slot.level} · ${L10n.t("Goals", "Misi")} ${slot.goalsDone}/${slot.goalsTotal}$updatedStr",
                                ui.paper
                            )
                        )
                    }

                    if (mode == SaveSlotModalMode.LOAD) {
                        val loadBtn = ui.primaryButton(L10n.t("Load Slot #${slot.slotId}", "Muat Slot #${slot.slotId}"), compact = true) {
                            onLoadSlot(slot.slotId)
                        }
                        val delBtn = ui.secondaryButton(L10n.t("Delete", "Hapus"), compact = true) {
                            ui.showAccessibleConfirmDialog(
                                title = L10n.t("Delete Slot #${slot.slotId}?", "Hapus Slot #${slot.slotId}?"),
                                message = L10n.t(
                                    "Permanently delete Day ${slot.day} (${L10n.locationName(slot.location)}, $${slot.cash}) in Slot #${slot.slotId}? This cannot be undone.",
                                    "Hapus permanen save Hari ${slot.day} (${L10n.locationName(slot.location)}, $${slot.cash}) di Slot #${slot.slotId}? Aksi ini tidak bisa dibatalkan."
                                ),
                                confirmLabel = L10n.t("Delete", "Ya, Hapus"),
                                cancelLabel = L10n.t("Cancel", "Batal")
                            ) { onDeleteSlot(slot.slotId) }
                        }
                        addView(ui.twoColumnRow(loadBtn, delBtn, bottomMarginDp = 0))
                    } else {
                        addView(
                            ui.secondaryButton(L10n.t("Overwrite Slot #${slot.slotId}", "Timpa Slot #${slot.slotId}"), compact = true) {
                                ui.showAccessibleConfirmDialog(
                                    title = L10n.t("Overwrite Slot #${slot.slotId}?", "Timpa Slot #${slot.slotId}?"),
                                    message = L10n.t(
                                        "Replace Day ${slot.day} (${L10n.locationName(slot.location)}, $${slot.cash}) with a brand-new Day 1 valley?",
                                        "Ganti save Hari ${slot.day} (${L10n.locationName(slot.location)}, $${slot.cash}) dengan permainan baru dari Hari 1?"
                                    ),
                                    confirmLabel = L10n.t("Start Fresh", "Ya, Timpa & Mulai Baru"),
                                    cancelLabel = L10n.t("Cancel", "Batal")
                                ) { onStartNewInSlot(slot.slotId) }
                            }
                        )
                    }
                }
            })
        }

        root.addView(ui.secondaryButton(L10n.t("Back", "Kembali"), compact = true) { onBack() })
        return root
    }

    fun buildLoadingScreen(
        context: Context,
        ui: UiKit,
        assets: PixelAssetStore,
        destination: LocationId,
        day: Int,
        minuteOfDay: Int,
        slotId: Int,
        isNewGame: Boolean,
        reduceMotion: Boolean,
        tipIndex: Int
    ): LoadingHandle {
        val frame = FrameLayout(context).apply {
            setBackgroundColor(Color.parseColor("#111A23"))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        // Dedicated twilight misty road pixel-art Loading Screen backdrop (falls back gracefully to title bg)
        val loadingBg = assets.getBitmap("runtime/title/loading_bg_360x640.png")
        val bgBmp = loadingBg ?: assets.getBitmap("runtime/title/title_bg_360x640.png")
        if (bgBmp != null) {
            frame.addView(ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                alpha = if (loadingBg != null) 0.88f else 0.22f
                setImageDrawable(BitmapDrawable(context.resources, bgBmp).apply {
                    setFilterBitmap(false)
                    setAntiAlias(false)
                })
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            })
            if (loadingBg != null) {
                // Soft vignette veil so ornate center loading card pops crisply over twilight scenery
                frame.addView(View(context).apply {
                    setBackgroundColor(Color.parseColor("#660E1720"))
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                })
            }
        }

        val centerWrap = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(ui.dp(20), ui.dp(24), ui.dp(20), ui.dp(24))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = ui.pixelLoadingCardDrawable()
            setPadding(ui.dp(22), ui.dp(22), ui.dp(22), ui.dp(20))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // Animated 4-frame brass oil lantern
        card.addView(LoadingLanternView(context, assets, reduceMotion).apply {
            contentDescription = "Loading Lantern Animation"
            layoutParams = LinearLayout.LayoutParams(ui.dp(80), ui.dp(80)).apply {
                bottomMargin = ui.dp(10)
            }
        })

        val titleStr = if (isNewGame) {
            L10n.t("Preparing Mercer Garage…", "Menyiapkan Mercer Garage…")
        } else {
            L10n.t("Entering ${L10n.locationName(destination)}…", "Memasuki ${L10n.locationName(destination)}…")
        }
        card.addView(TextView(context).apply {
            text = titleStr
            gravity = Gravity.CENTER
            setTextColor(ui.amber)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            ui.applyFont(this, display = true)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = ui.dp(3) }
        })

        card.addView(TextView(context).apply {
            text = L10n.t(
                "Slot #$slotId · Day $day · ${GameClock.formatTime12h(minuteOfDay)}",
                "Slot #$slotId · Hari $day · ${GameClock.formatTime12h(minuteOfDay)}"
            )
            gravity = Gravity.CENTER
            setTextColor(ui.recovery)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            ui.applyFont(this, bold = true)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = ui.dp(12) }
        })

        // Dedicated antique-brass & lantern-gold pixel-art loading progress bar
        val barHost = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = ui.dp(7) }
        }
        barHost.addView(ui.loadingProgressBar(0.15f))
        card.addView(barHost)

        val statusView = TextView(context).apply {
            text = L10n.t("Loading valley map & supplies…", "Memuat peta & persediaan lembah…")
            gravity = Gravity.CENTER
            setTextColor(ui.paper)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            ui.applyFont(this, bold = false)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = ui.dp(14) }
        }
        card.addView(statusView)

        // Survival Tip box
        val tips = survivalTips()
        val tip = tips[tipIndex.mod(tips.size)]
        card.addView(ui.subCard(ui.deepSlot, ui.borderDim, paddingH = 10, paddingV = 8, bottomMarginDp = 0).apply {
            addView(ui.iconTextRow("runtime/ui/ic_hint_bulb_24.png", L10n.t("VALLEY TIP", "TIPS LEMBAH"), ui.amber, bold = true, iconSizeDp = 16, textSizeSp = 11.5f))
            addView(TextView(context).apply {
                text = tip
                setTextColor(ui.paper)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                ui.applyFont(this, bold = false)
                setLineSpacing(ui.dp(2).toFloat(), 1.05f)
            })
        })

        centerWrap.addView(card)
        frame.addView(centerWrap)

        return LoadingHandle(
            root = frame,
            updateProgress = { pct, label ->
                barHost.removeAllViews()
                barHost.addView(ui.loadingProgressBar(pct.coerceIn(0, 100) / 100f))
                statusView.text = label
            }
        )
    }

    private fun survivalTips(): List<String> = listOf(
        L10n.t(
            "River Catfish bite best during Rain, Dusk/Night (5:00 PM+), and at Old Hydro Dam (+1 bonus catch!).",
            "Lele Sungai paling aktif saat Hujan, Senja/Malam (≥17:00), dan di Bendungan Tua (+1 tangkapan ekstra!)."
        ),
        L10n.t(
            "Carry crafted tools in your Backpack to activate their bonuses — and store them in Garage Stash when hauling heavy Slate.",
            "Bawa alat fisik di Tas agar bonusnya aktif — dan simpan di Gudang Garasi saat ingin angkut Batu Slate berat."
        ),
        L10n.t(
            "Crafted Gear, unlearned Blueprints, Quest items, Wallet cash, and Garage Stash are 100% protected on Rescue.",
            "Alat craft, Blueprint belum dipelajari, item Quest, Uang, dan Gudang Garasi 100% aman saat Rescue."
        ),
        L10n.t(
            "Low Water exposes the Blue Boxcar at Rail Yard on Day 1 and every 3 days (7 AM–12 PM). Don't stay past noon without a Yellow Oilskin Coat!",
            "Low Water membuka Gerbong Biru di Rail Yard pada Hari 1 & tiap 3 hari (07:00–12:00). Jangan lewat jam 12 tanpa Jas Hujan Kuning!"
        ),
        L10n.t(
            "Pin any Open-World Valley Project in the Goals tab to track your chosen target right on the top bar.",
            "Ketuk Pin di proyek mana pun pada tab Misi untuk memantau target pilihanmu sendiri di bar atas."
        ),
        L10n.t(
            "Watch for ★ on your Pack tab — it means you are holding a physical Blueprint ready to learn!",
            "Perhatikan tanda ★ di tab Tas — itu artinya kamu membawa Blueprint fisik yang siap dipelajari!"
        )
    )
}
