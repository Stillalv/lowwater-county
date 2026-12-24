package com.lowwatercounty.game.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Point
import android.graphics.Rect
import android.util.LruCache
import com.lowwatercounty.game.sim.DialogueLoader
import com.lowwatercounty.game.sim.DialogueNodeData
import com.lowwatercounty.game.sim.LocationId
import com.lowwatercounty.game.sim.RegionId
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

data class MapPortalSpec(
    val targetRegion: RegionId,
    val fromLocation: LocationId,
    val toLocation: LocationId,
    val pos: Point,
    val edgeId: String
)

data class MapNodeLayout(
    val canvasW: Int,
    val canvasH: Int,
    val nodeCoords: Map<LocationId, Point>,
    val pinAnchor: Point,
    val region: RegionId = RegionId.VALLEY,
    val terrainAsset: String = RegionId.VALLEY.terrainAsset,
    val portal: MapPortalSpec? = null
)

data class RoulettePocketSpec(
    val degrees: Int,
    val color: String,
    val label: String?
)

data class Wave2LayoutConfig(
    val rouletteCenter: Point,
    val roulettePointerTopLeft: Point,
    val roulettePockets: List<RoulettePocketSpec>,
    val slotWindows: List<Rect>,
    val slotSymbolTopLeft: List<Point>,
    val wreckBoltCenters: List<Point>,
    val wreckWaveFrames: List<Rect>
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
    private val valleyMapLayout: MapNodeLayout by lazy { loadMapLayoutFor(RegionId.VALLEY) }
    val coastMapLayout: MapNodeLayout by lazy { loadMapLayoutFor(RegionId.COAST) }
    val mapLayout: MapNodeLayout get() = mapLayoutFor(RegionId.VALLEY)
    val wave2Layout: Wave2LayoutConfig by lazy { loadWave2Layout() }
    val dialogueNodes: List<DialogueNodeData> by lazy { loadDialogueNodes() }

    fun mapLayoutFor(region: RegionId): MapNodeLayout = when (region) {
        RegionId.VALLEY -> valleyMapLayout
        RegionId.COAST -> coastMapLayout
    }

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
        val map = mutableMapOf<String, MutableList<WorldPropLayerSpec>>()
        for (assetFile in listOf("data/world_props_layout.json", "data/world_props_layout_coast.json")) {
            val raw = try {
                readAssetText(assetFile)
            } catch (_: Exception) {
                continue
            }
            val obj = JSONObject(raw)
            val scenesObj = obj.getJSONObject("scenes")
            val keys = scenesObj.keys()
            while (keys.hasNext()) {
                val sceneKey = keys.next()
                val arr = scenesObj.getJSONArray(sceneKey)
                val list = map.getOrPut(sceneKey) { mutableListOf() }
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
            }
        }
        return map.mapValues { (_, list) -> list.sortedBy { it.z } }
    }

    private fun loadMapLayoutFor(region: RegionId): MapNodeLayout {
        val path = when (region) {
            RegionId.VALLEY -> "data/map_v2.json"
            RegionId.COAST -> "data/map_coast.json"
        }
        val obj = JSONObject(readAssetText(path))
        val canvas = obj.getJSONArray("canvas")
        val nodesObj = obj.getJSONObject("nodes")
        val map = mutableMapOf<LocationId, Point>()
        for (loc in LocationId.byRegion(region)) {
            val arr = nodesObj.getJSONArray(loc.id)
            map[loc] = Point(arr.getInt(0), arr.getInt(1))
        }
        val anchorArr = obj.optJSONArray("pin_anchor")
        val pinAnchor = if (anchorArr != null && anchorArr.length() >= 2) {
            Point(anchorArr.getInt(0), anchorArr.getInt(1))
        } else {
            Point(12, 22)
        }
        val terrainAsset = obj.optString("terrainAsset", "").ifBlank { region.terrainAsset }
        val portal = obj.optJSONObject("portal")?.let { p ->
            val posArr = p.getJSONArray("pos")
            MapPortalSpec(
                targetRegion = RegionId.fromId(p.getString("targetRegion")),
                fromLocation = LocationId.fromId(p.getString("fromLocation")),
                toLocation = LocationId.fromId(p.getString("toLocation")),
                pos = Point(posArr.getInt(0), posArr.getInt(1)),
                edgeId = p.getString("edgeId")
            )
        }
        return MapNodeLayout(
            canvasW = canvas.getInt(0),
            canvasH = canvas.getInt(1),
            nodeCoords = map,
            pinAnchor = pinAnchor,
            region = region,
            terrainAsset = terrainAsset,
            portal = portal
        )
    }

    private fun loadWave2Layout(): Wave2LayoutConfig {
        val obj = JSONObject(readAssetText("data/wave2_asset_layout.json"))

        val rouletteObj = obj.getJSONObject("roulette")
        val rCenterArr = rouletteObj.getJSONArray("center")
        val rouletteCenter = Point(rCenterArr.getInt(0), rCenterArr.getInt(1))
        val rPtrArr = rouletteObj.getJSONArray("pointer_top_left")
        val roulettePointerTopLeft = Point(rPtrArr.getInt(0), rPtrArr.getInt(1))
        val pocketsArr = rouletteObj.getJSONArray("clockwise_from_north")
        val roulettePockets = buildList {
            for (i in 0 until pocketsArr.length()) {
                val p = pocketsArr.getJSONObject(i)
                val label = if (p.has("label") && !p.isNull("label")) p.getString("label") else null
                add(
                    RoulettePocketSpec(
                        degrees = p.getInt("degrees"),
                        color = p.getString("color"),
                        label = label
                    )
                )
            }
        }

        val slotObj = obj.getJSONObject("slot")
        val slotWinArr = slotObj.getJSONArray("windows_xywh")
        val slotWindows = buildList {
            for (i in 0 until slotWinArr.length()) {
                val a = slotWinArr.getJSONArray(i)
                val x = a.getInt(0)
                val y = a.getInt(1)
                val w = a.getInt(2)
                val h = a.getInt(3)
                add(Rect(x, y, x + w, y + h))
            }
        }
        val slotSymArr = slotObj.getJSONArray("symbol_top_left")
        val slotSymbolTopLeft = buildList {
            for (i in 0 until slotSymArr.length()) {
                val a = slotSymArr.getJSONArray(i)
                add(Point(a.getInt(0), a.getInt(1)))
            }
        }

        val wreckObj = obj.getJSONObject("wreck")
        val boltArr = wreckObj.getJSONArray("bolt_centers")
        val wreckBoltCenters = buildList {
            for (i in 0 until boltArr.length()) {
                val a = boltArr.getJSONArray(i)
                add(Point(a.getInt(0), a.getInt(1)))
            }
        }
        val waveArr = wreckObj.getJSONArray("wave_frame_xywh")
        val wreckWaveFrames = buildList {
            for (i in 0 until waveArr.length()) {
                val a = waveArr.getJSONArray(i)
                val x = a.getInt(0)
                val y = a.getInt(1)
                val w = a.getInt(2)
                val h = a.getInt(3)
                add(Rect(x, y, x + w, y + h))
            }
        }

        return Wave2LayoutConfig(
            rouletteCenter = rouletteCenter,
            roulettePointerTopLeft = roulettePointerTopLeft,
            roulettePockets = roulettePockets,
            slotWindows = slotWindows,
            slotSymbolTopLeft = slotSymbolTopLeft,
            wreckBoltCenters = wreckBoltCenters,
            wreckWaveFrames = wreckWaveFrames
        )
    }

    private fun loadDialogueNodes(): List<DialogueNodeData> =
        DialogueLoader.parse(readAssetText("data/dialogue_en_us.json"))
}
