package com.lowwatercounty.game.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import com.lowwatercounty.game.media.PixelAssetStore
import com.lowwatercounty.game.sim.CountyGraph
import com.lowwatercounty.game.sim.GameRules
import com.lowwatercounty.game.sim.GameState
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
        color = Color.parseColor("#E6102927")
        style = Paint.Style.FILL
    }
    private val labelBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#79855D")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val selectedBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFC45C")
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val labelTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F4EBD4")
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val hereDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFC45C")
        style = Paint.Style.FILL
    }
    private val hereRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#102927")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }

    private val srcRect = Rect()
    private val dstRect = RectF()

    private var state: GameState = GameState()
    private var selectedDestination: LocationId = LocationId.RAIL_YARD
    private var activePlan: RoutePlan? = null

    fun bind(newState: GameState, destination: LocationId) {
        state = newState
        selectedDestination = destination
        activePlan = if (destination != newState.location) {
            GameRules.walkPlan(newState, destination)
        } else {
            null
        }
        contentDescription = "County map north-up. Current location ${newState.location.displayName}. Selected ${destination.displayName}. Use location list below for accessible travel."
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val size = w.coerceAtMost((resources.displayMetrics.density * 340f).toInt())
        setMeasuredDimension(w, size.coerceAtLeast(220))
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            val mapSide = minOf(width, height).toFloat()
            val offsetX = (width - mapSide) / 2f
            val offsetY = (height - mapSide) / 2f
            val scale = mapSide / 320f
            val touchRadius = 36f * resources.displayMetrics.density

            var best: LocationId? = null
            var bestDist = Float.MAX_VALUE
            for ((loc, pt) in assets.mapLayout.nodeCoords) {
                val nx = offsetX + pt.x * scale
                val ny = offsetY + pt.y * scale
                val d = hypot(event.x - nx, event.y - ny)
                if (d < touchRadius && d < bestDist) {
                    best = loc
                    bestDist = d
                }
            }
            if (best != null) {
                performClick()
                onNodeTapped(best)
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        return super.performClick()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val mapSide = minOf(width, height).toFloat()
        if (mapSide <= 0f) return
        val offsetX = (width - mapSide) / 2f
        val offsetY = (height - mapSide) / 2f
        val scale = mapSide / 320f
        val mapRect = RectF(offsetX, offsetY, offsetX + mapSide, offsetY + mapSide)

        // 1. Base terrain
        assets.getBitmap("runtime/map/county_terrain_320.png")?.let { bmp ->
            srcRect.set(0, 0, bmp.width, bmp.height)
            canvas.drawBitmap(bmp, srcRect, mapRect, pixelPaint)
        }

        val bridgeOpen = GameRules.isBridgeOpen(state)
        val selectedEdgeIds = activePlan?.edges?.map { it.id }?.toSet() ?: emptySet()

        // 2. Route overlays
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

        // 4. Active event marker
        val ev = GameRules.activeEvent(state)
        if (ev != null) {
            val pt = assets.mapLayout.nodeCoords[ev.location]
            val marker = assets.getBitmap(ev.markerAsset)
            if (pt != null && marker != null) {
                val mx = offsetX + pt.x * scale
                val my = offsetY + (pt.y - 26f) * scale
                val sz = 28f * scale
                srcRect.set(0, 0, marker.width, marker.height)
                dstRect.set(mx - sz / 2f, my - sz / 2f, mx + sz / 2f, my + sz / 2f)
                canvas.drawBitmap(marker, srcRect, dstRect, pixelPaint)
            }
        }

        // 5. Location pins and live crisp labels
        val density = resources.displayMetrics.density
        labelTextPaint.textSize = 11.5f * density
        for ((loc, pt) in assets.mapLayout.nodeCoords) {
            val nx = offsetX + pt.x * scale
            val ny = offsetY + pt.y * scale
            val isCurrent = loc == state.location
            val isSelected = loc == selectedDestination

            val pinRadius = 6f * density
            if (isCurrent) {
                canvas.drawCircle(nx, ny, pinRadius + 2f * density, hereDotPaint)
                canvas.drawCircle(nx, ny, pinRadius + 2f * density, hereRingPaint)
            } else {
                canvas.drawCircle(nx, ny, pinRadius, labelBgPaint)
                canvas.drawCircle(nx, ny, pinRadius, if (isSelected) selectedBorderPaint else labelBorderPaint)
            }

            val shortName = when (loc) {
                LocationId.GARAGE -> if (isCurrent) "Garage (Here)" else "Garage"
                LocationId.MARKET -> if (isCurrent) "Market (Here)" else "Market"
                LocationId.QUARRY -> if (isCurrent) "Quarry (Here)" else "Quarry"
                LocationId.RAIL_YARD -> if (isCurrent) "Rail Yard (Here)" else "Rail Yard"
            }
            val tw = labelTextPaint.measureText(shortName)
            val padH = 6f * density
            val padV = 4f * density
            val boxTop = (ny + 10f * density).coerceAtMost(offsetY + mapSide - 24f * density)
            val boxBottom = boxTop + labelTextPaint.textSize + padV * 2f
            val left = (nx - tw / 2f - padH).coerceIn(offsetX + 4f, offsetX + mapSide - tw - padH * 2f - 4f)
            val right = left + tw + padH * 2f

            dstRect.set(left, boxTop, right, boxBottom)
            canvas.drawRoundRect(dstRect, 4f * density, 4f * density, labelBgPaint)
            canvas.drawRoundRect(
                dstRect,
                4f * density,
                4f * density,
                if (isSelected || isCurrent) selectedBorderPaint else labelBorderPaint
            )
            val textY = boxTop + padV - labelTextPaint.ascent() * 0.88f
            canvas.drawText(shortName, (left + right) / 2f, textY, labelTextPaint)
        }
    }
}
