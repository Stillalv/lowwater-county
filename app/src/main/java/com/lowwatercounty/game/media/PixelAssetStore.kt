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

data class GarageLayerSpec(
    val id: String,
    val assetPath: String,
    val x: Int,
    val y: Int,
    val z: Int,
    val group: String?,
    val state: String?
)

data class WorldPropLayerSpec(
    val assetPath: String,
    val x: Int,
    val y: Int,
    val z: Int,
    val group: String,
    val state: String
)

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
    val garageLayers: List<GarageLayerSpec> by lazy { loadGarageLayers() }
    val worldPropLayers: Map<String, List<WorldPropLayerSpec>> by lazy { loadWorldPropLayers() }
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
        fun pt(name: String): Point {
            val arr = obj.getJSONArray(name)
            return Point(arr.getInt(0), arr.getInt(1))
        }
        return PlacementConfig(
            garageProps = props,
            // Positioned directly above modular radio.png (24x16 at 251,83) in Mercer_Garage_Handoff
            radioEffectXy = Point(255, 71),
            railWaterEffectXy = pt("rail_water_effect_xy"),
            mapBridgeCenter = pt("map_bridge_center"),
            mapBridgeDrawSize = pt("map_bridge_draw_size")
        )
    }

    private fun loadGarageLayers(): List<GarageLayerSpec> {
        val obj = JSONObject(readAssetText("data/garage_layout.json"))
        val arr = obj.getJSONArray("layers")
        val out = mutableListOf<GarageLayerSpec>()
        for (i in 0 until arr.length()) {
            val l = arr.getJSONObject(i)
            val rawFile = l.getString("file")
            val assetPath = if (rawFile.startsWith("sprites/")) {
                "runtime/garage_sprites/" + rawFile.removePrefix("sprites/")
            } else {
                "runtime/$rawFile"
            }
            val group = if (l.has("group") && !l.isNull("group")) l.getString("group") else null
            val state = if (l.has("state") && !l.isNull("state")) l.getString("state") else null
            out.add(
                GarageLayerSpec(
                    id = l.getString("id"),
                    assetPath = assetPath,
                    x = l.getInt("x"),
                    y = l.getInt("y"),
                    z = l.getInt("z"),
                    group = group,
                    state = state
                )
            )
        }
        return out.sortedBy { it.z }
    }

    private fun loadWorldPropLayers(): Map<String, List<WorldPropLayerSpec>> {
        val obj = JSONObject(readAssetText("data/world_props_layout.json"))
        val scenesObj = obj.getJSONObject("scenes")
        val map = mutableMapOf<String, List<WorldPropLayerSpec>>()
        val keys = scenesObj.keys()
        while (keys.hasNext()) {
            val sceneKey = keys.next()
            val arr = scenesObj.getJSONArray(sceneKey)
            val list = mutableListOf<WorldPropLayerSpec>()
            for (i in 0 until arr.length()) {
                val l = arr.getJSONObject(i)
                list.add(
                    WorldPropLayerSpec(
                        assetPath = "runtime/world_props/" + l.getString("file"),
                        x = l.getInt("x"),
                        y = l.getInt("y"),
                        z = l.getInt("z"),
                        group = l.getString("group"),
                        state = l.getString("state")
                    )
                )
            }
            map[sceneKey] = list.sortedBy { it.z }
        }
        return map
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
