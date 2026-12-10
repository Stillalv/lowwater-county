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
import com.lowwatercounty.game.sim.L10n
import com.lowwatercounty.game.sim.LocationId
import com.lowwatercounty.game.sim.WeatherType

class SceneCanvasView(
    context: Context,
    private val assets: PixelAssetStore
) : View(context) {

    private val pixelPaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
        isDither = false
    }

    private val rainPaint = Paint().apply {
        color = Color.parseColor("#77B8D8EA")
        strokeWidth = 2f
    }

    private val fogPaint = Paint().apply {
        color = Color.parseColor("#2EE6F0F5")
        style = Paint.Style.FILL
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
        val availW = MeasureSpec.getSize(widthMeasureSpec)
        val capH = if (maxHeightPx > 0) {
            maxHeightPx
        } else {
            (resources.displayMetrics.density * 196f).toInt()
        }
        val idealH = (availW * 240f / 320f).toInt()
        val minH = (resources.displayMetrics.density * 110f).toInt().coerceAtMost(capH)
        val h = idealH.coerceAtMost(capH).coerceAtLeast(minH)
        // Hug exact 4:3 width cleanly so there are ZERO awkward dark pillarbox bars on left & right!
        val exactW = (h * 320f / 240f).toInt().coerceAtMost(availW)
        setMeasuredDimension(exactW, h)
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
        if (state.weather == WeatherType.RAIN) return true
        return when (state.location) {
            LocationId.GARAGE ->
                GameRules.allActiveEvents(state).isNotEmpty() || "tutorial.radio_heard" !in state.flags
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

        canvas.drawColor(Color.parseColor("#17232F"))
        canvas.save()
        canvas.translate(offsetX, offsetY)

        val scaleX = drawW / 320f
        val scaleY = drawH / 240f

        val bgPath = when {
            state.location == LocationId.RAIL_YARD && !GameRules.isLowWaterOpen(state) ->
                "runtime/scenes/scene_rail_yard_high_water_320x240.png"
            state.location == LocationId.DAM && GameRules.isDamPowered(state) ->
                "runtime/scenes/scene_old_dam_powered_320x240.png"
            else -> state.location.sceneAsset
        }

        assets.getBitmap(bgPath)?.let { bg ->
            srcRect.set(0, 0, bg.width, bg.height)
            dstRect.set(0f, 0f, drawW, drawH)
            canvas.drawBitmap(bg, srcRect, dstRect, pixelPaint)
        }

        val placement = assets.placement

        when (state.location) {
            LocationId.GARAGE -> {
                // Back-to-front grounded depth order matching the Natural garage architecture
                if ("cosmetic.garage_sign" in state.flags) {
                    drawProp(canvas, "runtime/facilities/prop_garage_sign_64x48.png", placement.garageProps["garage_sign"], scaleX, scaleY)
                }
                if (FacilityId.RAIN_BARREL in state.facilities) {
                    drawProp(canvas, "runtime/facilities/prop_rain_barrel_64x48.png", placement.garageProps["rain_barrel"], scaleX, scaleY)
                }
                if (FacilityId.STASH_SHELVES in state.facilities) {
                    drawProp(canvas, "runtime/facilities/prop_stash_shelves_64x48.png", placement.garageProps["stash_shelves"], scaleX, scaleY)
                }
                if (FacilityId.CAMP_STOVE in state.facilities) {
                    drawProp(canvas, "runtime/facilities/prop_camp_stove_64x48.png", placement.garageProps["camp_stove"], scaleX, scaleY)
                }
                if (FacilityId.SOLAR_LAMP in state.facilities) {
                    drawProp(canvas, "runtime/facilities/prop_solar_lamp_64x48.png", placement.garageProps["solar_lamp"], scaleX, scaleY)
                }
                if (FacilityId.WORKBENCH in state.facilities) {
                    drawProp(canvas, "runtime/facilities/prop_workbench_64x48.png", placement.garageProps["workbench"], scaleX, scaleY)
                }
                if (GameRules.isPumpRepaired(state)) {
                    drawProp(canvas, "runtime/facilities/prop_pump_running_64x48.png", placement.garageProps["pump_running"], scaleX, scaleY)
                } else {
                    drawProp(canvas, "runtime/facilities/prop_pump_broken_64x48.png", placement.garageProps["pump_broken"], scaleX, scaleY)
                }
                if (FacilityId.GARDEN_BED in state.facilities) {
                    val gardenAsset = when {
                        state.garden.hasCrop && state.garden.growthTicks >= 2 -> "runtime/facilities/prop_garden_ripe_64x48.png"
                        state.garden.hasCrop -> "runtime/facilities/prop_garden_seedlings_64x48.png"
                        else -> "runtime/facilities/prop_garden_empty_64x48.png"
                    }
                    drawProp(canvas, gardenAsset, placement.garageProps["garden_empty"], scaleX, scaleY)
                }
                if (FacilityId.FIELD_CART in state.facilities) {
                    drawProp(canvas, "runtime/facilities/prop_field_cart_64x48.png", placement.garageProps["field_cart"], scaleX, scaleY)
                }
                if (GameRules.allActiveEvents(state).isNotEmpty() || "tutorial.radio_heard" !in state.flags) {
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
            }

            LocationId.RAIL_YARD -> {
                if (GameRules.isLowWaterOpen(state)) {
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
                // Grounded riverbank salvage crates at 1:1 native pixel resolution
                val c0Open = state.yardSpots[0]?.searchedDay == state.day
                val c1Open = state.yardSpots[1]?.searchedDay == state.day
                drawProp(
                    canvas,
                    if (c0Open) "runtime/facilities/prop_crate_open_32.png" else "runtime/facilities/prop_crate_closed_32.png",
                    android.graphics.Point(38, 194),
                    scaleX,
                    scaleY
                )
                drawProp(
                    canvas,
                    if (c1Open) "runtime/facilities/prop_crate_open_32.png" else "runtime/facilities/prop_crate_closed_32.png",
                    android.graphics.Point(74, 200),
                    scaleX,
                    scaleY
                )
            }

            else -> Unit
        }

        // Subtle atmospheric weather cue
        if (state.weather == WeatherType.RAIN) {
            val shift = if (reduceMotion) 0 else animFrame * 14
            var rx = 12
            while (rx < 320) {
                val ry = ((rx * 37 + shift) % 210)
                canvas.drawLine(
                    rx * scaleX,
                    ry * scaleY,
                    (rx - 4) * scaleX,
                    (ry + 12) * scaleY,
                    rainPaint
                )
                rx += 26
            }
        } else if (state.weather == WeatherType.FOG) {
            canvas.drawRect(0f, 0f, drawW, drawH * 0.42f, fogPaint)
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

    private fun buildSceneDescription(s: GameState): String =
        "${L10n.locationName(s.location)} (${L10n.weatherName(s.weather)})."
}
