package com.lowwatercounty.game.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.SystemClock
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.TextUtils
import android.text.style.ImageSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.lowwatercounty.game.R
import com.lowwatercounty.game.media.PixelAssetStore
import com.lowwatercounty.game.sim.ItemRarity

class UiKit(
    private val context: Context,
    private val assets: PixelAssetStore
) {
    val riverInk = ContextCompat.getColor(context, R.color.lc_river_ink)
    val panelPine = ContextCompat.getColor(context, R.color.lc_panel_pine)
    val paper = ContextCompat.getColor(context, R.color.lc_paper)
    val amber = ContextCompat.getColor(context, R.color.lc_signal_amber)
    val rust = ContextCompat.getColor(context, R.color.lc_rust)
    val moss = ContextCompat.getColor(context, R.color.lc_moss)
    val alert = ContextCompat.getColor(context, R.color.lc_alert)
    val recovery = ContextCompat.getColor(context, R.color.lc_recovery)

    val deepSlot = Color.parseColor("#1B2936")
    val cardDark = Color.parseColor("#223240")
    val borderDim = Color.parseColor("#465B6B")
    val disabledBg = Color.parseColor("#1C2A35")
    val disabledText = Color.parseColor("#798E9D")
    val rarityRareBlue = Color.parseColor("#6EB5FF")
    val rippleAmber = Color.parseColor("#44FFCA58")
    val rippleLight = Color.parseColor("#33F1F5F6")

    // Hybrid Pixel-RPG typography:
    // - Rubik (Regular + Bold) for crisp, cozy, effortless readability on body, buttons, HUD & tables
    // - Pixelify Sans (Bold) for iconic 16-bit pixel-art display headers & big RPG titles (14.5sp+)
    val fontRegular: Typeface = runCatching {
        ResourcesCompat.getFont(context, R.font.lc_body_regular)
    }.getOrNull() ?: Typeface.DEFAULT

    val fontBold: Typeface = runCatching {
        ResourcesCompat.getFont(context, R.font.lc_body_bold)
    }.getOrNull() ?: Typeface.DEFAULT_BOLD

    val fontDisplay: Typeface = runCatching {
        ResourcesCompat.getFont(context, R.font.lc_pixel_bold)
    }.getOrNull() ?: fontBold

    fun applyFont(tv: TextView, bold: Boolean = false, display: Boolean = false) {
        tv.typeface = when {
            display -> fontDisplay
            bold -> fontBold
            else -> fontRegular
        }
    }

    fun rarityColor(rarity: ItemRarity): Int = when (rarity) {
        ItemRarity.COMMON -> paper
        ItemRarity.UNCOMMON -> recovery
        ItemRarity.RARE -> rarityRareBlue
        ItemRarity.EPIC -> amber
    }

    fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), context.resources.displayMetrics).toInt()

    fun screenWidthDp(): Float =
        context.resources.displayMetrics.widthPixels / context.resources.displayMetrics.density

    fun screenHeightDp(): Float =
        context.resources.displayMetrics.heightPixels / context.resources.displayMetrics.density

    fun fontScale(): Float = context.resources.configuration.fontScale

    fun haptic(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    fun roundedBox(
        fillColor: Int,
        strokeColor: Int? = null,
        radiusDp: Int = 8,
        strokeWidthDp: Int = 1
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(radiusDp).toFloat()
        setColor(fillColor)
        if (strokeColor != null && strokeWidthDp > 0) {
            setStroke(dp(strokeWidthDp).coerceAtLeast(1), strokeColor)
        }
    }

    fun rippleBox(
        fillColor: Int,
        strokeColor: Int? = null,
        radiusDp: Int = 8,
        strokeWidthDp: Int = 1,
        rippleColor: Int = rippleLight
    ): Drawable {
        val content = roundedBox(fillColor, strokeColor, radiusDp, strokeWidthDp)
        val mask = roundedBox(Color.WHITE, null, radiusDp, 0)
        return RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask)
    }

    /**
     * Crisp nearest-neighbor 9-slice pixel-art drawable per BACA_SAYA.txt:
     * 8px inset for ui_frame_panel_48 / ui_frame_dialog_48 / ui_slot_{empty,filled,selected}_48,
     * 14px inset for ui_slot_quest_48 so the quest ribbon stays razor-sharp.
     */
    class NineSlicePixelDrawable(
        private val bitmap: Bitmap,
        private val insetSrcPx: Int,
        private val dstBorderPx: Int
    ) : Drawable() {
        private val paint = Paint().apply {
            isFilterBitmap = false
            isAntiAlias = false
            isDither = false
        }
        private val src = Rect()
        private val dst = Rect()

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val sw = bitmap.width
            val sh = bitmap.height
            val ins = insetSrcPx.coerceIn(1, minOf(sw, sh) / 2 - 1)
            val border = dstBorderPx.coerceAtMost(minOf(b.width(), b.height()) / 2)

            val sx = intArrayOf(0, ins, sw - ins, sw)
            val sy = intArrayOf(0, ins, sh - ins, sh)
            val dx = intArrayOf(b.left, b.left + border, b.right - border, b.right)
            val dy = intArrayOf(b.top, b.top + border, b.bottom - border, b.bottom)

            for (row in 0..2) {
                for (col in 0..2) {
                    if (dx[col + 1] <= dx[col] || dy[row + 1] <= dy[row]) continue
                    src.set(sx[col], sy[row], sx[col + 1], sy[row + 1])
                    dst.set(dx[col], dy[row], dx[col + 1], dy[row + 1])
                    canvas.drawBitmap(bitmap, src, dst, paint)
                }
            }
        }

        override fun setAlpha(alpha: Int) { paint.alpha = alpha }
        override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    fun pixelFrameDrawable(assetPath: String, insetSrcPx: Int = 8, borderDp: Int = 8, fallbackFill: Int = panelPine, fallbackStroke: Int = borderDim): Drawable {
        val bmp = assets.getBitmap(assetPath)
        return if (bmp != null) {
            NineSlicePixelDrawable(bmp, insetSrcPx, dp(borderDp))
        } else {
            roundedBox(fallbackFill, fallbackStroke, radiusDp = 6, strokeWidthDp = 1)
        }
    }

    fun pixelDialogFrameDrawable(): Drawable =
        pixelFrameDrawable("runtime/ui/ui_frame_dialog_48.png", insetSrcPx = 8, borderDp = 8, fallbackFill = panelPine, fallbackStroke = amber)

    fun pixelHudFrameDrawable(): Drawable =
        pixelFrameDrawable("runtime/ui/ui_hud_frame_48.png", insetSrcPx = 8, borderDp = 6, fallbackFill = panelPine, fallbackStroke = borderDim)

    fun pixelButtonDrawable(isPrimary: Boolean, enabled: Boolean): Drawable {
        val content = when {
            !enabled -> pixelFrameDrawable("runtime/ui/ui_btn_disabled_48.png", insetSrcPx = 8, borderDp = 7, fallbackFill = disabledBg, fallbackStroke = borderDim)
            isPrimary -> pixelFrameDrawable("runtime/ui/ui_btn_primary_48.png", insetSrcPx = 8, borderDp = 7, fallbackFill = amber, fallbackStroke = amber)
            else -> pixelFrameDrawable("runtime/ui/ui_btn_secondary_48.png", insetSrcPx = 8, borderDp = 7, fallbackFill = cardDark, fallbackStroke = moss)
        }
        if (!enabled) return content
        val mask = roundedBox(Color.WHITE, null, radiusDp = 4, strokeWidthDp = 0)
        val rippleCol = if (isPrimary) Color.parseColor("#3317232F") else rippleAmber
        return RippleDrawable(ColorStateList.valueOf(rippleCol), content, mask)
    }

    fun pixelSlotDrawable(isEmpty: Boolean, isSelected: Boolean, isQuest: Boolean): Drawable {
        val content = when {
            isSelected -> pixelFrameDrawable("runtime/ui/ui_slot_selected_48.png", insetSrcPx = 8, borderDp = 7, fallbackFill = Color.parseColor("#2E4354"), fallbackStroke = amber)
            isQuest -> pixelFrameDrawable("runtime/ui/ui_slot_quest_48.png", insetSrcPx = 14, borderDp = 12, fallbackFill = cardDark, fallbackStroke = amber)
            isEmpty -> pixelFrameDrawable("runtime/ui/ui_slot_empty_48.png", insetSrcPx = 8, borderDp = 7, fallbackFill = deepSlot, fallbackStroke = borderDim)
            else -> pixelFrameDrawable("runtime/ui/ui_slot_filled_48.png", insetSrcPx = 8, borderDp = 7, fallbackFill = cardDark, fallbackStroke = moss)
        }
        val mask = roundedBox(Color.WHITE, null, radiusDp = 4, strokeWidthDp = 0)
        return RippleDrawable(ColorStateList.valueOf(rippleAmber), content, mask)
    }

    fun panel(paddingH: Int = 10, paddingV: Int = 9, bottomMarginDp: Int = 6): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = pixelFrameDrawable("runtime/ui/ui_frame_panel_48.png", insetSrcPx = 8, borderDp = 8)
            setPadding(dp(paddingH), dp(paddingV), dp(paddingH), dp(paddingV))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(bottomMarginDp)
            }
        }

    fun subCard(
        fillColor: Int = cardDark,
        strokeColor: Int = borderDim,
        paddingH: Int = 10,
        paddingV: Int = 8,
        bottomMarginDp: Int = 6
    ): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = roundedBox(fillColor, strokeColor, radiusDp = 6, strokeWidthDp = 1)
        setPadding(dp(paddingH), dp(paddingV), dp(paddingH), dp(paddingV))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(bottomMarginDp)
        }
    }

    fun titleText(text: String, color: Int = paper, sizeSp: Float = 18f): TextView = TextView(context).apply {
        this.text = text
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        applyFont(this, display = true)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(3) }
    }

    fun sectionHeader(text: String, color: Int = amber): TextView = TextView(context).apply {
        this.text = text.uppercase(java.util.Locale.US)
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        applyFont(this, display = true)
        letterSpacing = 0.05f
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(2)
            bottomMargin = dp(5)
        }
    }

    /**
     * API 24-safe vertically centered ImageSpan so inline pixel icons align cleanly with text across all Android versions.
     */
    private class CenteredImageSpan(drawable: Drawable) : ImageSpan(drawable, ALIGN_BOTTOM) {
        override fun draw(
            canvas: Canvas,
            text: CharSequence,
            start: Int,
            end: Int,
            x: Float,
            top: Int,
            y: Int,
            bottom: Int,
            paint: Paint
        ) {
            val d = drawable
            val fm = paint.fontMetricsInt
            val transY = y + (fm.descent + fm.ascent) / 2 - d.bounds.height() / 2
            canvas.save()
            canvas.translate(x, transY.toFloat())
            d.draw(canvas)
            canvas.restore()
        }
    }

    /**
     * Replaces any '⚡' or "[STAM]" token with crisp nearest-neighbor pixel art ic_stamina_24.png.
     * Pass tintColor = riverInk on amber highlight surfaces so the pixel bolt remains razor-sharp on yellow!
     */
    fun withStaminaIcons(raw: String, iconSizeDp: Int = 13, tintColor: Int? = null): CharSequence {
        if (!raw.contains("⚡") && !raw.contains("[STAM]")) return raw
        val bmp = assets.getBitmap("runtime/ui/ic_stamina_24.png") ?: return raw.replace("[STAM]", "⚡")
        val normalized = raw.replace("[STAM]", "⚡")
        val ssb = SpannableStringBuilder(normalized)
        val px = dp(iconSizeDp).coerceAtLeast(1)
        var idx = normalized.indexOf('⚡')
        while (idx >= 0) {
            val drawable = BitmapDrawable(context.resources, bmp).apply {
                setFilterBitmap(false)
                setAntiAlias(false)
                if (tintColor != null) {
                    colorFilter = PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_IN)
                }
                setBounds(0, 0, px, px)
            }
            ssb.setSpan(CenteredImageSpan(drawable), idx, idx + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            idx = normalized.indexOf('⚡', idx + 1)
        }
        return ssb
    }

    fun bodyText(text: String, color: Int = paper, bold: Boolean = false, sizeSp: Float = 14f): TextView =
        TextView(context).apply {
            this.text = withStaminaIcons(text, iconSizeDp = (sizeSp - 1f).toInt().coerceIn(11, 16))
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            applyFont(this, bold = bold)
            setLineSpacing(dp(2).toFloat(), 1.05f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(4) }
        }

    fun smallText(text: String, color: Int = recovery, bold: Boolean = false): TextView =
        bodyText(text, color, bold, sizeSp = 12f)

    fun pillBadge(text: String, bgColor: Int, textColor: Int, strokeColor: Int? = null): TextView =
        TextView(context).apply {
            this.text = text
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            applyFont(this, bold = true)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            background = roundedBox(bgColor, strokeColor, radiusDp = 10, strokeWidthDp = 1)
            setPadding(dp(8), dp(3), dp(8), dp(3))
        }

    fun progressBar(ratio: Float, fillColor: Int, trackColor: Int = deepSlot, heightDp: Int = 6): View {
        val clamped = ratio.coerceIn(0f, 1f)
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundedBox(trackColor, borderDim, radiusDp = heightDp, strokeWidthDp = 1)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(heightDp)
            )
            if (clamped > 0f) {
                addView(View(context).apply {
                    background = roundedBox(fillColor, null, radiusDp = heightDp, strokeWidthDp = 0)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, clamped)
                })
            }
            if (clamped < 1f) {
                addView(View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f - clamped)
                })
            }
        }
    }

    private fun guardedClick(debounceMs: Long = 150L, onClick: () -> Unit): View.OnClickListener {
        var lastClickMs = 0L
        return View.OnClickListener { v ->
            val now = SystemClock.elapsedRealtime()
            if (lastClickMs != 0L && now - lastClickMs < debounceMs) return@OnClickListener
            lastClickMs = now
            haptic(v)
            onClick()
        }
    }

    fun primaryButton(label: String, enabled: Boolean = true, compact: Boolean = false, onClick: () -> Unit): Button {
        val iconTint = if (enabled) riverInk else disabledText
        return Button(context).apply {
            text = withStaminaIcons(label, iconSizeDp = if (compact) 13 else 14, tintColor = iconTint)
            gravity = Gravity.CENTER
            background = pixelButtonDrawable(isPrimary = true, enabled = enabled)
            setTextColor(if (enabled) riverInk else disabledText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (compact) 13f else 14f)
            applyFont(this, bold = true)
            isAllCaps = false
            stateListAnimator = null
            minHeight = dp(if (compact) 42 else 46)
            minimumHeight = dp(if (compact) 42 else 46)
            minWidth = dp(44)
            setPadding(dp(12), dp(if (compact) 6 else 8), dp(12), dp(if (compact) 6 else 8))
            isEnabled = enabled
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(5) }
            setOnClickListener(guardedClick(onClick = onClick))
        }
    }

    fun secondaryButton(label: String, enabled: Boolean = true, compact: Boolean = false, onClick: () -> Unit): Button {
        val iconTint = if (enabled) null else disabledText
        return Button(context).apply {
            text = withStaminaIcons(label, iconSizeDp = if (compact) 13 else 14, tintColor = iconTint)
            gravity = Gravity.CENTER
            background = pixelButtonDrawable(isPrimary = false, enabled = enabled)
            setTextColor(if (enabled) paper else disabledText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (compact) 12.5f else 13.5f)
            applyFont(this, bold = true)
            isAllCaps = false
            stateListAnimator = null
            minHeight = dp(if (compact) 42 else 46)
            minimumHeight = dp(if (compact) 42 else 46)
            minWidth = dp(44)
            setPadding(dp(10), dp(if (compact) 6 else 8), dp(10), dp(if (compact) 6 else 8))
            isEnabled = enabled
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(5) }
            setOnClickListener(guardedClick(onClick = onClick))
        }
    }

    /**
     * Uniform tactile tile button for 2-column action grids:
     * locked single-line title + single-line subtitle and uniform 58dp height so Row 1 and Row 2
     * ALWAYS share identical pixel dimensions and vertical text alignment.
     */
    fun actionTile(
        iconAsset: String? = null,
        title: String,
        subtitle: String,
        highlight: Boolean = false,
        enabled: Boolean = true,
        onClick: () -> Unit
    ): LinearLayout {
        val titleColor = when {
            !enabled -> disabledText
            highlight -> riverInk
            else -> paper
        }
        val subColor = when {
            !enabled -> disabledText
            highlight -> Color.parseColor("#1E2E3B")
            else -> recovery
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = enabled
            isFocusable = enabled
            isEnabled = enabled
            minimumHeight = dp(58)
            background = pixelButtonDrawable(isPrimary = highlight, enabled = enabled)
            setPadding(dp(10), dp(7), dp(10), dp(7))

            val staminaTint = when {
                !enabled -> disabledText
                highlight -> riverInk
                else -> null
            }
            val header = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                if (iconAsset != null) {
                    addView(pixelIcon(iconAsset, 18).apply {
                        alpha = if (enabled) 1f else 0.45f
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6)
                    })
                }
                addView(TextView(context).apply {
                    text = withStaminaIcons(title, iconSizeDp = 12, tintColor = staminaTint)
                    setTextColor(titleColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    applyFont(this, bold = true)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
            }
            addView(header)

            if (subtitle.isNotBlank()) {
                addView(TextView(context).apply {
                    text = withStaminaIcons(subtitle, iconSizeDp = 11, tintColor = staminaTint)
                    setTextColor(subColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    applyFont(this, bold = false)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(3), 0, 0)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                })
            }

            if (enabled) {
                setOnClickListener(guardedClick(onClick = onClick))
            }
        }
    }

    /**
     * Vertical centered tile for 3-column Quarry Gather and Market Buy grids:
     * uniform 76dp height, centered icon + single-line title + single-line subtitle.
     */
    fun compactGridTile(
        iconAsset: String,
        title: String,
        subtitle: String,
        highlight: Boolean = false,
        enabled: Boolean = true,
        onClick: () -> Unit
    ): LinearLayout {
        val titleColor = when {
            !enabled -> disabledText
            highlight -> riverInk
            else -> paper
        }
        val subColor = when {
            !enabled -> disabledText
            highlight -> Color.parseColor("#1E2E3B")
            else -> recovery
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            isClickable = enabled
            isFocusable = enabled
            isEnabled = enabled
            minimumHeight = dp(76)
            background = pixelButtonDrawable(isPrimary = highlight, enabled = enabled)
            setPadding(dp(6), dp(7), dp(6), dp(7))

            addView(pixelIcon(iconAsset, 26).apply {
                alpha = if (enabled) 1f else 0.45f
                (layoutParams as LinearLayout.LayoutParams).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    bottomMargin = dp(4)
                }
            })
            val staminaTint = when {
                !enabled -> disabledText
                highlight -> riverInk
                else -> null
            }
            addView(TextView(context).apply {
                text = withStaminaIcons(title, iconSizeDp = 12, tintColor = staminaTint)
                gravity = Gravity.CENTER
                setTextColor(titleColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                applyFont(this, bold = true)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            })
            if (subtitle.isNotBlank()) {
                addView(TextView(context).apply {
                    text = withStaminaIcons(subtitle, iconSizeDp = 10, tintColor = staminaTint)
                    gravity = Gravity.CENTER
                    setTextColor(subColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    applyFont(this, bold = false)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(2), 0, 0)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                })
            }

            if (enabled) {
                setOnClickListener(guardedClick(onClick = onClick))
            }
        }
    }

    /**
     * Compact horizontal pill tab switcher (equal width, uniform height, never overflows narrow screens).
     */
    fun segmentedTabs(
        labels: List<String>,
        selectedIndex: Int,
        onSelect: (Int) -> Unit
    ): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = roundedBox(deepSlot, borderDim, radiusDp = 8, strokeWidthDp = 1)
        setPadding(dp(3), dp(3), dp(3), dp(3))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(6) }

        val tabSp = if (labels.size >= 5) 11f else 12f
        labels.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            val tabBtn = TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(if (selected) riverInk else paper)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, tabSp)
                applyFont(this, bold = true)
                minHeight = dp(36)
                setPadding(dp(4), dp(6), dp(4), dp(6))
                background = if (selected) {
                    roundedBox(amber, null, radiusDp = 6, strokeWidthDp = 0)
                } else {
                    rippleBox(Color.TRANSPARENT, null, radiusDp = 6, strokeWidthDp = 0, rippleColor = rippleAmber)
                }
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                    if (idx > 0) marginStart = dp(3)
                }
                setOnClickListener {
                    if (!selected) {
                        haptic(it)
                        onSelect(idx)
                    }
                }
            }
            addView(tabBtn)
        }
    }

    fun twoColumnRow(left: View, right: View?, bottomMarginDp: Int = 6): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        isBaselineAligned = false
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(bottomMarginDp) }

        // IMPORTANT: Every child MUST share MATCH_PARENT height (never mix MATCH_PARENT with a 1px spacer!),
        // otherwise Android LinearLayout(WRAP_CONTENT) sets allFillParent=false and crushes real buttons to 1px!
        left.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
            marginEnd = dp(3)
        }
        addView(left)

        if (right != null) {
            right.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                marginStart = dp(3)
            }
            addView(right)
        } else {
            // Space returns 0 under AT_MOST/UNSPECIFIED (unlike View.getDefaultSize which stretches to viewport height!)
            // while keeping MATCH_PARENT so allFillParent stays true and sibling buttons never collapse to 1px.
            addView(Space(context).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                    marginStart = dp(3)
                }
            })
        }
    }

    fun threeColumnRow(views: List<View>, bottomMarginDp: Int = 6): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        isBaselineAligned = false
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(bottomMarginDp) }

        if (views.isEmpty()) return@apply
        for (i in 0 until 3) {
            val isReal = i < views.size
            // Use Space for trailing empty columns so partial rows NEVER stretch vertically under AT_MOST
            // and NEVER collapse to 1px (allFillParent remains true).
            val child = views.getOrNull(i) ?: Space(context)
            child.layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.MATCH_PARENT,
                1f
            ).apply {
                if (i > 0) marginStart = dp(3)
                if (i < 2) marginEnd = dp(3)
            }
            if (!isReal) {
                child.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            addView(child)
        }
    }

    fun pixelIcon(assetPath: String, sizeDp: Int = 24, contentDesc: String? = null): ImageView {
        val bmp = assets.getBitmap(assetPath)
        return ImageView(context).apply {
            if (bmp != null) {
                val drawable = BitmapDrawable(context.resources, bmp).apply {
                    setFilterBitmap(false)
                    setAntiAlias(false)
                }
                setImageDrawable(drawable)
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
            if (contentDesc == null) {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            } else {
                contentDescription = contentDesc
            }
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply {
                gravity = Gravity.CENTER
            }
        }
    }

    fun portraitImage(assetPath: String, widthDp: Int = 64, heightDp: Int = 74, speakerName: String): ImageView {
        val bmp: Bitmap? = assets.getBitmap(assetPath)
        return ImageView(context).apply {
            if (bmp != null) {
                val drawable = BitmapDrawable(context.resources, bmp).apply {
                    setFilterBitmap(false)
                    setAntiAlias(false)
                }
                setImageDrawable(drawable)
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "$speakerName portrait"
            background = roundedBox(deepSlot, borderDim, radiusDp = 6, strokeWidthDp = 1)
            setPadding(dp(2), dp(2), dp(2), dp(2))
            layoutParams = LinearLayout.LayoutParams(dp(widthDp), dp(heightDp)).apply {
                marginEnd = dp(10)
                gravity = Gravity.TOP
            }
        }
    }

    fun iconTextRow(
        iconAsset: String,
        text: String,
        color: Int = paper,
        bold: Boolean = false,
        iconSizeDp: Int = 20,
        textSizeSp: Float = 14.5f
    ): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(4) }
        addView(pixelIcon(iconAsset, iconSizeDp).apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(7)
        })
        addView(TextView(context).apply {
            this.text = withStaminaIcons(text, iconSizeDp = (textSizeSp - 1f).toInt().coerceIn(11, 16))
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            applyFont(this, bold = bold)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
    }

    /**
     * Accessible small-screen-safe confirmation dialog: wraps, scrolls, and keeps both buttons reachable
     * at 320 dp width and 200% system font scale (PRD Gate G4).
     */
    fun showAccessibleConfirmDialog(
        title: String,
        message: String,
        confirmLabel: String,
        cancelLabel: String = "Cancel",
        onConfirm: () -> Unit
    ) {
        val scroll = ScrollView(context).apply {
            setBackgroundColor(riverInk)
            isFillViewport = true
        }
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        var dialog: AlertDialog? = null
        box.addView(titleText(title, amber, sizeSp = 18f))
        box.addView(bodyText(message, paper))
        box.addView(primaryButton(confirmLabel) {
            dialog?.dismiss()
            onConfirm()
        })
        box.addView(secondaryButton(cancelLabel) {
            dialog?.dismiss()
        })
        scroll.addView(box)

        dialog = AlertDialog.Builder(context)
            .setView(scroll)
            .setCancelable(true)
            .create()
        dialog.show()
    }

    fun spacer(heightDp: Int): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(heightDp))
    }

    fun wrapInRoundedFrame(child: View, strokeColor: Int = borderDim): FrameLayout = FrameLayout(context).apply {
        background = roundedBox(deepSlot, strokeColor, radiusDp = 8, strokeWidthDp = 1)
        setPadding(dp(2), dp(2), dp(2), dp(2))
        addView(child)
    }
}
