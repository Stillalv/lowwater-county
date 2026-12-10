package com.lowwatercounty.game.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Point
import android.util.LruCache
import com.lowwatercounty.game.sim.DialogueLoader
import com.lowwatercounty.game.sim.DialogueNodeData
import com.lowwatercounty.game.sim.LocationId
import org.json.JSONObject

data class PlacementConfig(
    val garageProps: Map<String, Point>,
    val radioEffectXy: Point,
    val railWaterEffectXy: Point,
    val mapBridgeCenter: Point,
    val mapBridgeDrawSize: Point
)

data class MapNodeLayout(
    val canvasW: Int,
    val canvasH: Int,
    val nodeCoords: Map<LocationId, Point>,
    val pinAnchor: Point
)

class PixelAssetStore(context: Context) {
    private val assets = context.applicationContext.assets

    // Strictly bounded to 16 MB decoded per PRD section 10.
    private val bitmapCache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    val placement: PlacementConfig by lazy { loadPlacement() }
    val mapLayout: MapNodeLayout by lazy { loadMapLayout() }
    val dialogueNodes: List<DialogueNodeData> by lazy { loadDialogueNodes() }

    fun getBitmap(assetPath: String): Bitmap? {
        bitmapCache.get(assetPath)?.let { if (!it.isRecycled) return it }
        return try {
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }?.also { bmp ->
                bitmapCache.put(assetPath, bmp)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun trimMemory() {
        bitmapCache.evictAll()
    }

    private fun readAssetText(path: String): String =
        assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }

    private fun loadPlacement(): PlacementConfig {
        val obj = JSONObject(readAssetText("data/placement.json"))
        val garageObj = obj.getJSONObject("garage")
        val props = mutableMapOf<String, Point>()
        val keys = garageObj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val arr = garageObj.getJSONArray(k)
            props[k] = Point(arr.getInt(0), arr.getInt(1))
        }
        // Visually verified 1:1 native 320x240 Garage prop positions (zero floating, zero stacking, zero radio overlap)
        props["garage_sign"] = Point(2, 104)
        props["rain_barrel"] = Point(104, 102)
        props["stash_shelves"] = Point(188, 92)
        props["camp_stove"] = Point(144, 104)
        props["solar_lamp"] = Point(264, 108)
        props["workbench"] = Point(200, 122)
        props["pump_broken"] = Point(76, 158)
        props["pump_running"] = Point(76, 158)
        props["garden_empty"] = Point(10, 168)
        props["garden_seedlings"] = Point(10, 168)
        props["garden_ripe"] = Point(10, 168)
        props["field_cart"] = Point(248, 174)

        fun pt(name: String): Point {
            val arr = obj.getJSONArray(name)
            return Point(arr.getInt(0), arr.getInt(1))
        }
        return PlacementConfig(
            garageProps = props,
            radioEffectXy = pt("radio_effect_xy"),
            railWaterEffectXy = pt("rail_water_effect_xy"),
            mapBridgeCenter = pt("map_bridge_center"),
            mapBridgeDrawSize = pt("map_bridge_draw_size")
        )
    }

    private fun loadMapLayout(): MapNodeLayout {
        val obj = JSONObject(readAssetText("data/map_v2.json"))
        val canvas = obj.getJSONArray("canvas")
        val nodesObj = obj.getJSONObject("nodes")
        val map = mutableMapOf<LocationId, Point>()
        for (loc in LocationId.entries) {
            val arr = nodesObj.getJSONArray(loc.id)
            map[loc] = Point(arr.getInt(0), arr.getInt(1))
        }
        val anchorArr = obj.optJSONArray("pin_anchor")
        val pinAnchor = if (anchorArr != null && anchorArr.length() >= 2) {
            Point(anchorArr.getInt(0), anchorArr.getInt(1))
        } else {
            Point(12, 22)
        }
        return MapNodeLayout(canvas.getInt(0), canvas.getInt(1), map, pinAnchor)
    }

    private fun loadDialogueNodes(): List<DialogueNodeData> =
        DialogueLoader.parse(readAssetText("data/dialogue_en_us.json"))
}
