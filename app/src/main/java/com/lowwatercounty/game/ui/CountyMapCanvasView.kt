package com.lowwatercounty.game.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.core.content.res.ResourcesCompat
import com.lowwatercounty.game.R
import com.lowwatercounty.game.media.PixelAssetStore
import com.lowwatercounty.game.sim.CountyGraph
import com.lowwatercounty.game.sim.GameRules
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.L10n
import com.lowwatercounty.game.sim.LocationId
import com.lowwatercounty.game.sim.RoutePlan
import kotlin.math.hypot

class CountyMapCanvasView(
    context: Context,
    private val assets: PixelAssetStore,
    private val onNodeTapped: (LocationId) -> Unit
) : View(context) {

    private val pixelPaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
        isDither = false
    }

    private val labelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E617232F")
        style = Paint.Style.FILL
    }
    private val labelBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#789884")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val selectedBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFCA58")
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val labelTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F1F5F6")
        textAlign = Paint.Align.CENTER
        typeface = runCatching { ResourcesCompat.getFont(context, R.font.lc_font_jersey15) }.getOrNull()
            ?: android.graphics.Typeface.DEFAULT_BOLD
        isFakeBoldText = true
    }
    private val pressedHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#66FFCA58")
        style = Paint.Style.FILL
    }

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val srcRect = Rect()
    private val dstRect = RectF()

    private var state: GameState = GameState()
    private var selectedDestination: LocationId = LocationId.RAIL_YARD
    private var activePlan: RoutePlan? = null
    private var downX: Float = 0f
    private var downY: Float = 0f
    private var dragged: Boolean = false
    private var pressedNode: LocationId? = null

    fun bind(newState: GameState, destination: LocationId) {
        state = newState
        selectedDestination = destination
        activePlan = if (destination != newState.location) {
            GameRules.walkPlan(newState, destination)
        } else {
            null
        }
        contentDescription = L10n.t(
            "County map north-up. Current location ${L10n.locationName(newState.location)}. Selected ${L10n.locationName(destination)}.",
            "Peta lembah utara-atas. Posisi saat ini ${L10n.locationName(newState.location)}. Tujuan dipilih ${L10n.locationName(destination)}."
        )
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val density = resources.displayMetrics.density
        val maxByScreen = (resources.displayMetrics.heightPixels * 0.34f).toInt()
        val maxCap = (232f * density).toInt()
        val minCap = (172f * density).toInt()
        val size = minOf(w, maxByScreen, maxCap).coerceAtLeast(minCap)
        setMeasuredDimension(w, size)
    }

    private fun hitTestNode(x: Float, y: Float): LocationId? {
        val mapSide = minOf(width, height).toFloat()
        if (mapSide <= 0f) return null
        val offsetX = (width - mapSide) / 2f
        val offsetY = (height - mapSide) / 2f
        val scale = mapSide / 320f
        val touchRadius = 40f * resources.displayMetrics.density

        var best: LocationId? = null
        var bestDist = Float.MAX_VALUE
        for ((loc, pt) in assets.mapLayout.nodeCoords) {
            val nx = offsetX + pt.x * scale
            val ny = offsetY + pt.y * scale
            val d = hypot(x - nx, y - ny)
            if (d < touchRadius && d < bestDist) {
                best = loc
                bestDist = d
            }
        }
        return best
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                dragged = false
                pressedNode = hitTestNode(event.x, event.y)
                if (pressedNode != null) {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    invalidate()
                    return true
                }
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                if (hypot(event.x - downX, event.y - downY) > touchSlop) {
                    dragged = true
                    if (pressedNode != null) {
                        pressedNode = null
                        parent?.requestDisallowInterceptTouchEvent(false)
                        invalidate()
                    }
                }
                return pressedNode != null
            }
            MotionEvent.ACTION_UP -> {
                val target = if (!dragged) pressedNode ?: hitTestNode(event.x, event.y) else null
                pressedNode = null
                parent?.requestDisallowInterceptTouchEvent(false)
                invalidate()
                if (target != null) {
                    performClick()
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    onNodeTapped(target)
                    return true
                }
                return false
            }
            MotionEvent.ACTION_CANCEL -> {
                pressedNode = null
                dragged = false
                parent?.requestDisallowInterceptTouchEvent(false)
                invalidate()
                return false
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean = super.performClick()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val mapSide = minOf(width, height).toFloat()
        if (mapSide <= 0f) return
        val offsetX = (width - mapSide) / 2f
        val offsetY = (height - mapSide) / 2f
        val scale = mapSide / 320f
        val mapRect = RectF(offsetX, offsetY, offsetX + mapSide, offsetY + mapSide)

        // 1. Base v2 Valley terrain (320x320)
        assets.getBitmap("runtime/map/county_terrain_v2_320.png")?.let { bmp ->
            srcRect.set(0, 0, bmp.width, bmp.height)
            canvas.drawBitmap(bmp, srcRect, mapRect, pixelPaint)
        }

        val bridgeOpen = GameRules.isBridgeOpen(state)
        val selectedEdgeIds = activePlan?.edges?.map { it.id }?.toSet() ?: emptySet()

        // 2. All 9 route overlays (5 Chapter 1 + 4 Chapter 2) at exact (0, 0)
        for (edge in CountyGraph.allEdges) {
            val assetPath = when {
                edge.requiresBridge && !bridgeOpen -> "runtime/map/route_footbridge_closed.png"
                edge.id in selectedEdgeIds -> "runtime/map/route_${edge.id}_selected.png"
                else -> "runtime/map/route_${edge.id}_open.png"
            }
            assets.getBitmap(assetPath)?.let { bmp ->
                srcRect.set(0, 0, bmp.width, bmp.height)
                canvas.drawBitmap(bmp, srcRect, mapRect, pixelPaint)
            }
        }

        // 3. Footbridge icon / lock cue at bridge center
        val placement = assets.placement
        val bx = offsetX + placement.mapBridgeCenter.x * scale
        val by = offsetY + placement.mapBridgeCenter.y * scale
        if (bridgeOpen) {
            assets.getBitmap("runtime/facilities/prop_footbridge_64x48.png")?.let { bmp ->
                val bw = placement.mapBridgeDrawSize.x * scale * 1.15f
                val bh = placement.mapBridgeDrawSize.y * scale * 1.15f
                srcRect.set(0, 0, bmp.width, bmp.height)
                dstRect.set(bx - bw / 2f, by - bh / 2f, bx + bw / 2f, by + bh / 2f)
                canvas.drawBitmap(bmp, srcRect, dstRect, pixelPaint)
            }
        } else {
            assets.getBitmap("runtime/ui/ic_lock_24.png")?.let { bmp ->
                val sz = 16f * scale
                srcRect.set(0, 0, bmp.width, bmp.height)
                dstRect.set(bx - sz / 2f, by - sz / 2f, bx + sz / 2f, by + sz / 2f)
                canvas.drawBitmap(bmp, srcRect, dstRect, pixelPaint)
            }
        }

        // 4. All active event markers (Chapter 1 + Chapter 2 Valley events)
        val drawnEventLocs = mutableSetOf<LocationId>()
        for (ev in GameRules.allActiveEvents(state)) {
            if (!drawnEventLocs.add(ev.location)) continue
            val pt = assets.mapLayout.nodeCoords[ev.location] ?: continue
            val marker = assets.getBitmap(ev.markerAsset) ?: continue
            val mx = offsetX + (pt.x + 14f) * scale
            val my = offsetY + (pt.y - 24f) * scale
            val sz = 24f * scale
            srcRect.set(0, 0, marker.width, marker.height)
            dstRect.set(mx - sz / 2f, my - sz / 2f, mx + sz / 2f, my + sz / 2f)
            canvas.drawBitmap(marker, srcRect, dstRect, pixelPaint)
        }

        // 5. Location pins anchored at pixel (12, 22) per BACA_SAYA.txt + player pin + crisp labels
        val density = resources.displayMetrics.density
        val anchor = assets.mapLayout.pinAnchor
        val pinDrawSize = 24f * scale * 1.15f
        val pinScale = pinDrawSize / 24f
        labelTextPaint.textSize = 11f * density

        for ((loc, pt) in assets.mapLayout.nodeCoords) {
            val nx = offsetX + pt.x * scale
            val ny = offsetY + pt.y * scale
            val isCurrent = loc == state.location
            val isSelected = loc == selectedDestination
            val isPressed = loc == pressedNode

            if (isPressed || isSelected) {
                canvas.drawCircle(nx, ny, if (isPressed) 15f * density else 11f * density, pressedHaloPaint)
            }

            // Draw custom location pin anchored at (12, 22)
            assets.getBitmap(loc.pinAsset)?.let { pinBmp ->
                val left = nx - anchor.x * pinScale
                val top = ny - anchor.y * pinScale
                srcRect.set(0, 0, pinBmp.width, pinBmp.height)
                dstRect.set(left, top, left + pinDrawSize, top + pinDrawSize)
                canvas.drawBitmap(pinBmp, srcRect, dstRect, pixelPaint)
            }

            // Draw player pin right above current location!
            if (isCurrent) {
                assets.getBitmap("runtime/map/pin_player_24.png")?.let { pBmp ->
                    val pSize = 22f * scale * 1.15f
                    val pLeft = nx - (pSize / 2f)
                    val pTop = ny - pinDrawSize - pSize * 0.45f
                    srcRect.set(0, 0, pBmp.width, pBmp.height)
                    dstRect.set(pLeft, pTop.coerceAtLeast(offsetY + 2f), pLeft + pSize, (pTop.coerceAtLeast(offsetY + 2f)) + pSize)
                    canvas.drawBitmap(pBmp, srcRect, dstRect, pixelPaint)
                }
            }

            // Compact readable label pill below the pin
            val shortName = L10n.shortLocName(loc)
            val tw = labelTextPaint.measureText(shortName)
            val padH = 5f * density
            val padV = 2.5f * density
            val boxTop = (ny + 3f * density).coerceAtMost(offsetY + mapSide - 20f * density)
            val boxBottom = boxTop + labelTextPaint.textSize + padV * 2f
            val left = (nx - tw / 2f - padH).coerceIn(offsetX + 3f, offsetX + mapSide - tw - padH * 2f - 3f)
            val right = left + tw + padH * 2f

            dstRect.set(left, boxTop, right, boxBottom)
            canvas.drawRoundRect(dstRect, 3f * density, 3f * density, labelBgPaint)
            canvas.drawRoundRect(
                dstRect,
                3f * density,
                3f * density,
                if (isSelected || isCurrent) selectedBorderPaint else labelBorderPaint
            )
            val textY = boxTop + padV - labelTextPaint.ascent() * 0.88f
            canvas.drawText(shortName, (left + right) / 2f, textY, labelTextPaint)
        }
    }
}
