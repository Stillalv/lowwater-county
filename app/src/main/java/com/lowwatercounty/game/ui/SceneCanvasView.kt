package com.lowwatercounty.game.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.View
import com.lowwatercounty.game.media.PixelAssetStore
import com.lowwatercounty.game.sim.FacilityId
import com.lowwatercounty.game.sim.GameRules
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.LocationId

class SceneCanvasView(
    context: Context,
    private val assets: PixelAssetStore
) : View(context) {

    private val pixelPaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
        isDither = false
    }

    private val signBgPaint = Paint().apply {
        color = Color.parseColor("#193632")
        style = Paint.Style.FILL
    }
    private val signBorderPaint = Paint().apply {
        color = Color.parseColor("#FFC45C")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val signTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F4EBD4")
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    private val srcRect = Rect()
    private val dstRect = RectF()
    private val handler = Handler(Looper.getMainLooper())

    private var state: GameState = GameState()
    private var reduceMotion: Boolean = false
    private var paused: Boolean = false
    private var animFrame: Int = 0
    private var isTicking: Boolean = false
    private var maxHeightPx: Int = 0

    fun setMaxHeightPx(px: Int) {
        if (maxHeightPx != px) {
            maxHeightPx = px
            requestLayout()
        }
    }

    private val frameTick = object : Runnable {
        override fun run() {
            if (!isTicking) return
            animFrame = (animFrame + 1) % 4
            invalidate()
            handler.postDelayed(this, 167L) // 6 fps per PRD section 09
        }
    }

    fun bind(newState: GameState, reduceMotionEnabled: Boolean) {
        state = newState
        reduceMotion = reduceMotionEnabled
        contentDescription = buildSceneDescription(newState)
        updateAnimationLoop()
        invalidate()
    }

    fun setPaused(isPaused: Boolean) {
        paused = isPaused
        updateAnimationLoop()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val idealH = (w * 240f / 320f).toInt()
        val capH = if (maxHeightPx > 0) {
            maxHeightPx
        } else {
            (resources.displayMetrics.density * 144f).toInt()
        }
        val minH = (resources.displayMetrics.density * 108f).toInt().coerceAtMost(capH)
        val h = idealH.coerceAtMost(capH).coerceAtLeast(minH)
        setMeasuredDimension(w, h)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateAnimationLoop()
    }

    override fun onDetachedFromWindow() {
        stopTick()
        super.onDetachedFromWindow()
    }

    private fun needsAnimation(): Boolean {
        if (paused || reduceMotion) return false
        return when (state.location) {
            LocationId.GARAGE ->
                GameRules.activeEvent(state) != null || "tutorial.radio_heard" !in state.flags
            LocationId.RAIL_YARD ->
                GameRules.isLowWaterOpen(state)
            else -> false
        }
    }

    private fun updateAnimationLoop() {
        if (isAttachedToWindow && needsAnimation()) {
            if (!isTicking) {
                isTicking = true
                handler.postDelayed(frameTick, 167L)
            }
        } else {
            stopTick()
        }
    }

    private fun stopTick() {
        isTicking = false
        handler.removeCallbacks(frameTick)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val viewW = width.toFloat()
        val viewH = height.toFloat()
        if (viewW <= 0f || viewH <= 0f) return

        // Preserve exact 4:3 pixel-art aspect ratio inside the viewport without stretching
        val targetAspect = 320f / 240f
        val drawW: Float
        val drawH: Float
        if (viewW / viewH > targetAspect) {
            drawH = viewH
            drawW = viewH * targetAspect
        } else {
            drawW = viewW
            drawH = viewW / targetAspect
        }
        val offsetX = (viewW - drawW) / 2f
        val offsetY = (viewH - drawH) / 2f

        canvas.drawColor(Color.parseColor("#0D211F"))
        canvas.save()
        canvas.translate(offsetX, offsetY)

        val scaleX = drawW / 320f
        val scaleY = drawH / 240f

        val bgPath = when {
            state.location == LocationId.RAIL_YARD && !GameRules.isLowWaterOpen(state) ->
                "runtime/scenes/scene_rail_yard_high_water_320x240.png"
            else -> state.location.sceneAsset
        }

        assets.getBitmap(bgPath)?.let { bg ->
            srcRect.set(0, 0, bg.width, bg.height)
            dstRect.set(0f, 0f, drawW, drawH)
            canvas.drawBitmap(bg, srcRect, dstRect, pixelPaint)
        }

        val placement = assets.placement

        if (state.location == LocationId.GARAGE) {
            // Draw shelves and workbench first (back layer)
            if (FacilityId.STASH_SHELVES in state.facilities) {
                drawProp(canvas, "runtime/facilities/prop_stash_shelves_64x48.png", placement.garageProps["stash_shelves"], scaleX, scaleY)
            }
            if (FacilityId.WORKBENCH in state.facilities) {
                drawProp(canvas, "runtime/facilities/prop_workbench_64x48.png", placement.garageProps["workbench"], scaleX, scaleY)
            }
            // Pump: broken initially, running once repaired
            if (GameRules.isPumpRepaired(state)) {
                drawProp(canvas, "runtime/facilities/prop_pump_running_64x48.png", placement.garageProps["pump_running"], scaleX, scaleY)
            } else {
                drawProp(canvas, "runtime/facilities/prop_pump_broken_64x48.png", placement.garageProps["pump_broken"], scaleX, scaleY)
            }
            // Garden bed state
            if (FacilityId.GARDEN_BED in state.facilities) {
                val gardenAsset = when {
                    state.garden.hasCrop && state.garden.growthTicks >= 2 -> "runtime/facilities/prop_garden_ripe_64x48.png"
                    state.garden.hasCrop -> "runtime/facilities/prop_garden_seedlings_64x48.png"
                    else -> "runtime/facilities/prop_garden_empty_64x48.png"
                }
                drawProp(canvas, gardenAsset, placement.garageProps["garden_empty"], scaleX, scaleY)
            }
            // Field cart
            if (FacilityId.FIELD_CART in state.facilities) {
                drawProp(canvas, "runtime/facilities/prop_field_cart_64x48.png", placement.garageProps["field_cart"], scaleX, scaleY)
            }
            // Radio lamp fx when an event is active or radio not yet checked
            if (GameRules.activeEvent(state) != null || "tutorial.radio_heard" !in state.flags) {
                val frame = if (reduceMotion) 2 else animFrame
                drawSpriteFrame(
                    canvas = canvas,
                    asset = "runtime/effects/fx_radio_4f.png",
                    frameIndex = frame,
                    cellW = 16,
                    cellH = 12,
                    x = placement.radioEffectXy.x,
                    y = placement.radioEffectXy.y,
                    scaleX = scaleX,
                    scaleY = scaleY
                )
            }
            // Cosmetic garage sign reward
            if ("cosmetic.garage_sign" in state.flags) {
                val left = 112f * scaleX
                val top = 56f * scaleY
                val right = 216f * scaleX
                val bottom = 74f * scaleY
                dstRect.set(left, top, right, bottom)
                canvas.drawRect(dstRect, signBgPaint)
                canvas.drawRect(dstRect, signBorderPaint)
                signTextPaint.textSize = (9f * scaleY).coerceAtLeast(18f)
                val textY = (top + bottom) / 2f - (signTextPaint.descent() + signTextPaint.ascent()) / 2f
                canvas.drawText("MERCER GARAGE", (left + right) / 2f, textY, signTextPaint)
            }
        } else if (state.location == LocationId.RAIL_YARD && GameRules.isLowWaterOpen(state)) {
            val frame = if (reduceMotion) 0 else animFrame
            drawSpriteFrame(
                canvas = canvas,
                asset = "runtime/effects/fx_water_4f.png",
                frameIndex = frame,
                cellW = 16,
                cellH = 12,
                x = placement.railWaterEffectXy.x,
                y = placement.railWaterEffectXy.y,
                scaleX = scaleX,
                scaleY = scaleY
            )
        }
        canvas.restore()
    }

    private fun drawProp(
        canvas: Canvas,
        assetPath: String,
        pos: android.graphics.Point?,
        scaleX: Float,
        scaleY: Float
    ) {
        if (pos == null) return
        val bmp = assets.getBitmap(assetPath) ?: return
        srcRect.set(0, 0, bmp.width, bmp.height)
        dstRect.set(
            pos.x * scaleX,
            pos.y * scaleY,
            (pos.x + bmp.width) * scaleX,
            (pos.y + bmp.height) * scaleY
        )
        canvas.drawBitmap(bmp, srcRect, dstRect, pixelPaint)
    }

    private fun drawSpriteFrame(
        canvas: Canvas,
        asset: String,
        frameIndex: Int,
        cellW: Int,
        cellH: Int,
        x: Int,
        y: Int,
        scaleX: Float,
        scaleY: Float
    ) {
        val sheet = assets.getBitmap(asset) ?: return
        val fx = (frameIndex.coerceIn(0, 3)) * cellW
        srcRect.set(fx, 0, fx + cellW, cellH)
        dstRect.set(
            x * scaleX,
            y * scaleY,
            (x + cellW) * scaleX,
            (y + cellH) * scaleY
        )
        canvas.drawBitmap(sheet, srcRect, dstRect, pixelPaint)
    }

    private fun buildSceneDescription(s: GameState): String = when (s.location) {
        LocationId.GARAGE -> {
            val built = if (s.facilities.isEmpty()) "broken pump only" else s.facilities.joinToString(", ") { it.displayName }
            "Mercer Garage scene showing $built."
        }
        LocationId.MARKET -> "Bell's Market scene. ${GameRules.marketChalkboardText(s)}"
        LocationId.QUARRY -> "Slate Run Quarry work face and timber stacks."
        LocationId.RAIL_YARD -> if (GameRules.isLowWaterOpen(s)) {
            "Lowwater Rail Yard at low water. The blue boxcar door is dry and exposed."
        } else {
            "Lowwater Rail Yard at high water. The siding is flooded."
        }
    }
}
