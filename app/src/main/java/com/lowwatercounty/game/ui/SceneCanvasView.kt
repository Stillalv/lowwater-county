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
import com.lowwatercounty.game.sim.NpcId
import com.lowwatercounty.game.sim.RegionId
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

    private val alphaPixelPaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
        isDither = false
    }

    private val nightTintPaint = Paint().apply {
        style = Paint.Style.FILL
    }

    private val srcRect = Rect()
    private val dstRect = RectF()
    private val handler = Handler(Looper.getMainLooper())

    private var state: GameState = GameState()
    private var reduceMotion: Boolean = false
    private var paused: Boolean = false
    private var animTick: Int = 0
    private var isTicking: Boolean = false
    private var maxHeightPx: Int = 0

    fun setMaxHeightPx(px: Int) {
        if (maxHeightPx != px) {
            maxHeightPx = px
            requestLayout()
        }
    }

    // 8 fps base cadence per INTEGRASI.md (rain 8fps, smoke ~4-5fps, glow 4fps, smooth fog UV scroll)
    private val frameTick = object : Runnable {
        override fun run() {
            if (!isTicking) return
            animTick = (animTick + 1) % 256
            invalidate()
            handler.postDelayed(this, 125L)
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
        if (state.weather == WeatherType.RAIN || state.weather == WeatherType.FOG) return true
        return when (state.location) {
            LocationId.GARAGE ->
                FacilityId.CAMP_STOVE in state.facilities || FacilityId.SOLAR_LAMP in state.facilities
            LocationId.RAIL_YARD ->
                GameRules.isLowWaterOpen(state)
            else -> false
        }
    }

    private fun updateAnimationLoop() {
        if (isAttachedToWindow && needsAnimation()) {
            if (!isTicking) {
                isTicking = true
                handler.postDelayed(frameTick, 125L)
            }
        } else {
            stopTick()
        }
    }

    private fun stopTick() {
        isTicking = false
        handler.removeCallbacks(frameTick)
    }

    private fun computeNightFactor(minuteOfDay: Int): Float = when {
        minuteOfDay in 420 until 1020 -> 0f // 7:00 AM - 4:59 PM full daylight
        minuteOfDay in 1020 until 1140 -> ((minuteOfDay - 1020) / 120f) * 0.72f // 5:00 PM - 6:59 PM dusk
        minuteOfDay >= 1140 || minuteOfDay < 330 -> 1.0f // 7:00 PM - 5:29 AM night
        else -> ((420 - minuteOfDay) / 90f).coerceIn(0f, 1f) // 5:30 AM - 6:59 AM dawn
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
        canvas.clipRect(0f, 0f, drawW, drawH)

        val scaleX = drawW / 320f
        val scaleY = drawH / 240f

        // 1. Base 320x240 scene
        val bgPath = when {
            state.location == LocationId.RAIL_YARD && !GameRules.isLowWaterOpen(state) ->
                "runtime/scenes/scene_rail_yard_high_water_320x240.png"
            state.location == LocationId.DAM && GameRules.isDamPowered(state) ->
                "runtime/scenes/scene_old_dam_powered_320x240.png"
            state.location == LocationId.BARNACLE_COVE && !GameRules.isLowTide(state) ->
                "runtime/scenes/scene_barnacle_cove_high_tide_320x240.png"
            state.location == LocationId.CAPE_BEACON && GameRules.isCapeBeaconLit(state) ->
                "runtime/scenes/scene_cape_beacon_lit_320x240.png"
            else -> state.location.sceneAsset
        }
        assets.getBitmap(bgPath)?.let { bg ->
            srcRect.set(0, 0, bg.width, bg.height)
            dstRect.set(0f, 0f, drawW, drawH)
            canvas.drawBitmap(bg, srcRect, dstRect, pixelPaint)
        }

        val placement = assets.placement
        var garageStovePos: android.graphics.Point? = null
        var garageLampPos: android.graphics.Point? = null

        // 2. Modular Z-ordered props per location (garage_layout.json & world_props_layout.json)
        when (state.location) {
            LocationId.GARAGE -> {
                val visibleIds = buildSet {
                    add("radio")
                    if ("cosmetic.garage_sign" in state.flags) add("garage_sign")
                    if (FacilityId.STASH_SHELVES in state.facilities) add("shelves")
                    if (FacilityId.CAMP_STOVE in state.facilities) add("stove")
                    if (FacilityId.WORKBENCH in state.facilities) add("workbench")
                    if (FacilityId.RAIN_BARREL in state.facilities) add("barrel")
                    if (FacilityId.SOLAR_LAMP in state.facilities) add("lamp")
                    if (FacilityId.FIELD_CART in state.facilities || state.equippedRide != null) add("cart")
                }
                val gardenTicksReq = if (GameRules.facilityLevel(state, FacilityId.GARDEN_BED) >= 3) 1 else 2
                val groupStates = mapOf(
                    "pump" to if (GameRules.isPumpRepaired(state)) "running" else "broken",
                    "garden" to when {
                        FacilityId.GARDEN_BED !in state.facilities -> null
                        state.garden.hasCrop && state.garden.growthTicks >= gardenTicksReq -> "ripe"
                        state.garden.hasCrop -> "seedlings"
                        else -> "empty"
                    }
                )
                for (layer in assets.garageLayers) {
                    val shouldDraw = if (layer.group != null) {
                        groupStates[layer.group] == layer.state
                    } else {
                        layer.id in visibleIds
                    }
                    if (shouldDraw) {
                        val pt = android.graphics.Point(layer.x, layer.y)
                        drawProp(canvas, layer.assetPath, pt, scaleX, scaleY)
                        if (layer.id == "stove") garageStovePos = pt
                        if (layer.id == "lamp") garageLampPos = pt
                    }
                }
                // Backyard Smelter Kiln prop when built (with chimney smoke!)
                if (FacilityId.SMELTER in state.facilities) {
                    assets.getBitmap("runtime/facilities/prop_smelter_64x48.png")?.let { bmp ->
                        val sx = 126f * scaleX
                        val sy = 148f * scaleY
                        val sw = 54f * scaleX
                        val sh = 40.5f * scaleY
                        srcRect.set(0, 0, bmp.width, bmp.height)
                        dstRect.set(sx, sy, sx + sw, sy + sh)
                        canvas.drawBitmap(bmp, srcRect, dstRect, pixelPaint)
                        val smokeFrame = if (reduceMotion) 0 else ((animTick / 2) + 2) % 4
                        drawSpriteFrame(
                            canvas = canvas,
                            asset = "runtime/effects/fx_stove_smoke_4f.png",
                            frameIndex = smokeFrame,
                            cellW = 16,
                            cellH = 16,
                            x = 144,
                            y = 136,
                            scaleX = scaleX,
                            scaleY = scaleY,
                            paint = pixelPaint
                        )
                    }
                }
                // Chimney smoke effect dynamically anchored to stove prop position
                if (garageStovePos != null) {
                    val smokeFrame = if (reduceMotion) 0 else (animTick / 2) % 4
                    drawSpriteFrame(
                        canvas = canvas,
                        asset = "runtime/effects/fx_stove_smoke_4f.png",
                        frameIndex = smokeFrame,
                        cellW = 16,
                        cellH = 16,
                        x = garageStovePos.x + 8,
                        y = garageStovePos.y - 14,
                        scaleX = scaleX,
                        scaleY = scaleY,
                        paint = pixelPaint
                    )
                }
            }

            LocationId.WOODS -> {
                val snareState = when {
                    state.snareReady -> "caught"
                    state.snareSetDay > 0 -> "armed"
                    else -> null
                }
                drawWorldProps(canvas, "scene_pine_woods_320x240", mapOf("snare" to snareState), scaleX, scaleY)
            }

            LocationId.MARKET -> {
                val marketState = if (!GameRules.isMarketStaffed(state)) "closed_drop_box_open" else null
                drawWorldProps(canvas, "scene_market_320x240", mapOf("market" to marketState), scaleX, scaleY)
            }

            LocationId.RAIL_YARD -> {
                if (GameRules.isLowWaterOpen(state)) {
                    val waterFrame = if (reduceMotion) 0 else (animTick / 2) % 4
                    drawSpriteFrame(
                        canvas = canvas,
                        asset = "runtime/effects/fx_water_4f.png",
                        frameIndex = waterFrame,
                        cellW = 16,
                        cellH = 12,
                        x = placement.railWaterEffectXy.x,
                        y = placement.railWaterEffectXy.y,
                        scaleX = scaleX,
                        scaleY = scaleY,
                        paint = pixelPaint
                    )
                }
                val traderHere = if (GameRules.npcLocation(state, NpcId.SILAS) == LocationId.RAIL_YARD) "present" else null
                val allSearched = state.yardSpots.values.isNotEmpty() && state.yardSpots.values.all { it.searchedDay == state.day }
                val crateState = if (allSearched) "open" else "closed"
                drawWorldProps(
                    canvas,
                    "scene_rail_yard_320x240",
                    mapOf("trader" to traderHere, "crate" to crateState),
                    scaleX,
                    scaleY
                )
            }

            LocationId.DAM -> {
                val traderHere = if (GameRules.npcLocation(state, NpcId.SILAS) == LocationId.DAM) "present" else null
                drawWorldProps(canvas, "scene_old_dam_320x240", mapOf("trader" to traderHere), scaleX, scaleY)
            }

            LocationId.SALTMARSH_FLATS -> {
                val crabState = when {
                    state.crabPotReady -> "caught"
                    state.crabPotSetDay > 0 -> "armed"
                    else -> null
                }
                drawWorldProps(canvas, "scene_saltmarsh_flats_320x240", mapOf("crab_pot" to crabState), scaleX, scaleY)
                if (FacilityId.SALT_DRYING_RACK in state.facilities) {
                    drawProp(canvas, "runtime/facilities/prop_salt_rack_64x48.png", android.graphics.Point(24, 168), scaleX, scaleY)
                }
            }

            LocationId.TIDEWATER_WHARF -> {
                val traderHere = if (GameRules.npcLocation(state, NpcId.SILAS) == LocationId.TIDEWATER_WHARF) "present" else null
                drawWorldProps(canvas, "scene_tidewater_wharf_320x240", mapOf("trader" to traderHere), scaleX, scaleY)
                if (FacilityId.HARBOR_SMOKEHOUSE in state.facilities) {
                    drawProp(canvas, "runtime/facilities/prop_harbor_smokehouse_64x48.png", android.graphics.Point(18, 134), scaleX, scaleY)
                }
                if (FacilityId.SKIFF_REPAIR_DOCK in state.facilities) {
                    drawProp(canvas, "runtime/facilities/prop_skiff_dock_64x48.png", android.graphics.Point(238, 152), scaleX, scaleY)
                }
            }

            LocationId.TOWN_HALL -> {
                if (FacilityId.CIVIC_BOARD in state.facilities) {
                    drawProp(canvas, "runtime/facilities/prop_town_board_64x48.png", android.graphics.Point(224, 150), scaleX, scaleY)
                }
            }

            else -> Unit
        }

        // 3. Dusk / Night lighting cycle + window/lamp glow overlays per INTEGRASI.md
        val nightFactor = computeNightFactor(state.minuteOfDay)
        if (nightFactor > 0.02f) {
            val tintAlpha = (nightFactor * 116f).toInt().coerceIn(0, 128)
            nightTintPaint.color = Color.argb(tintAlpha, 12, 23, 38)
            canvas.drawRect(0f, 0f, drawW, drawH, nightTintPaint)

            val lightOverlayPath = when (state.location) {
                LocationId.GARAGE -> "runtime/lighting/overlay_garage_lights_320x240.png"
                LocationId.MARKET -> "runtime/lighting/overlay_market_lights_320x240.png"
                LocationId.HARBOR_LOUNGE -> "runtime/lighting/overlay_lounge_lights_320x240.png"
                else -> null
            }
            if (lightOverlayPath != null) {
                assets.getBitmap(lightOverlayPath)?.let { lightBmp ->
                    alphaPixelPaint.alpha = (nightFactor * 240f).toInt().coerceIn(20, 245)
                    srcRect.set(0, 0, lightBmp.width, lightBmp.height)
                    dstRect.set(0f, 0f, drawW, drawH)
                    canvas.drawBitmap(lightBmp, srcRect, dstRect, alphaPixelPaint)
                }
            }
        } else if (state.location == LocationId.HARBOR_LOUNGE && state.minuteOfDay >= 18 * 60) {
            assets.getBitmap("runtime/lighting/overlay_lounge_lights_320x240.png")?.let { lightBmp ->
                alphaPixelPaint.alpha = 200
                srcRect.set(0, 0, lightBmp.width, lightBmp.height)
                dstRect.set(0f, 0f, drawW, drawH)
                canvas.drawBitmap(lightBmp, srcRect, dstRect, alphaPixelPaint)
            }
        }

        // Solar Lamp bulb glow dynamically centered on lamp prop (brighter at dusk/night!)
        if (garageLampPos != null) {
            val glowFrame = if (reduceMotion) 0 else (animTick / 2) % 4
            alphaPixelPaint.alpha = if (nightFactor > 0.2f) 245 else 155
            drawSpriteFrame(
                canvas = canvas,
                asset = "runtime/effects/fx_lamp_glow_4f.png",
                frameIndex = glowFrame,
                cellW = 16,
                cellH = 16,
                x = garageLampPos.x + 5,
                y = garageLampPos.y + 1,
                scaleX = scaleX,
                scaleY = scaleY,
                paint = alphaPixelPaint
            )
        }

        // 4. Pixel-art Weather overlays (Rain 64x64 tiled @ 8fps, Fog 128x64 UV-scrolling)
        if (state.weather == WeatherType.RAIN) {
            assets.getBitmap("runtime/effects/fx_rain_4f.png")?.let { rainSheet ->
                val frame = if (reduceMotion) 0 else animTick % 4
                val cell = 64
                srcRect.set(frame * cell, 0, (frame + 1) * cell, cell)
                var ty = 0
                while (ty < 240) {
                    var tx = 0
                    while (tx < 320) {
                        dstRect.set(tx * scaleX, ty * scaleY, (tx + cell) * scaleX, (ty + cell) * scaleY)
                        canvas.drawBitmap(rainSheet, srcRect, dstRect, pixelPaint)
                        tx += cell
                    }
                    ty += cell
                }
            }
        } else if (state.weather == WeatherType.FOG) {
            assets.getBitmap("runtime/effects/fx_fog_tile.png")?.let { fogBmp ->
                val tileW = fogBmp.width.coerceAtLeast(1)
                val tileH = fogBmp.height.coerceAtLeast(1)
                val scrollPx = if (reduceMotion) 0 else (animTick * 2) % tileW
                alphaPixelPaint.alpha = 185
                srcRect.set(0, 0, tileW, tileH)
                var ty = 0
                while (ty < 160) {
                    var tx = -scrollPx
                    while (tx < 320) {
                        dstRect.set(tx * scaleX, ty * scaleY, (tx + tileW) * scaleX, (ty + tileH) * scaleY)
                        canvas.drawBitmap(fogBmp, srcRect, dstRect, alphaPixelPaint)
                        tx += tileW
                    }
                    ty += tileH
                }
            }
        }

        canvas.restore()
    }

    private fun drawWorldProps(
        canvas: Canvas,
        sceneKey: String,
        groupStates: Map<String, String?>,
        scaleX: Float,
        scaleY: Float
    ) {
        val layers = assets.worldPropLayers[sceneKey] ?: return
        for (layer in layers) {
            if (groupStates[layer.group] == layer.state) {
                drawProp(canvas, layer.assetPath, android.graphics.Point(layer.x, layer.y), scaleX, scaleY)
            }
        }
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
        scaleY: Float,
        paint: Paint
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
        canvas.drawBitmap(sheet, srcRect, dstRect, paint)
    }

    private fun buildSceneDescription(s: GameState): String =
        if (s.location.region == RegionId.COAST) {
            "${L10n.locationName(s.location)} (${L10n.weatherName(s.weather)}, ${L10n.tideName(GameRules.currentTide(s))})."
        } else {
            "${L10n.locationName(s.location)} (${L10n.weatherName(s.weather)})."
        }
}
