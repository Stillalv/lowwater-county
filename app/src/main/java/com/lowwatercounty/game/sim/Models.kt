package com.lowwatercounty.game.sim

enum class LocationId(
    val id: String,
    val displayName: String,
    val sceneAsset: String,
    val ambientAsset: String
) {
    GARAGE("garage", "Mercer Garage", "runtime/scenes/scene_garage_320x240.png", "runtime/audio/amb_garage.ogg"),
    MARKET("market", "Bell's Market", "runtime/scenes/scene_market_320x240.png", "runtime/audio/amb_market.ogg"),
    QUARRY("quarry", "Slate Run Quarry", "runtime/scenes/scene_quarry_320x240.png", "runtime/audio/amb_quarry.ogg"),
    RAIL_YARD("rail_yard", "Lowwater Rail Yard", "runtime/scenes/scene_rail_yard_320x240.png", "runtime/audio/amb_rail_yard.ogg");

    companion object {
        fun fromId(id: String): LocationId = entries.first { it.id == id }
    }
}

enum class ItemCategory(val label: String) {
    MATERIAL("Material"),
    QUEST("Quest"),
    SUPPLY("Supply"),
    PRODUCE("Produce")
}

enum class ItemId(
    val id: String,
    val displayName: String,
    val category: ItemCategory,
    val weightHalfLb: Int,
    val maxStack: Int,
    val sellPrice: Int?,
    val buyPrice: Int?,
    val iconAsset: String,
    val description: String,
    val usageHint: String,
    val sourceHint: String
) {
    LUMBER(
        id = "lumber",
        displayName = "Lumber",
        category = ItemCategory.MATERIAL,
        weightHalfLb = 4,
        maxStack = 5,
        sellPrice = 2,
        buyPrice = null,
        iconAsset = "runtime/items/item_lumber_32.png",
        description = "Cut planks for framing garage upgrades and repairing the county footbridge.",
        usageHint = "Build Garden Bed, Workbench, Shelves, Cart, Footbridge, or Market Run.",
        sourceHint = "Gather offcuts at Slate Run Quarry (2 per 30 min)."
    ),
    SCRAP(
        id = "scrap",
        displayName = "Scrap",
        category = ItemCategory.MATERIAL,
        weightHalfLb = 2,
        maxStack = 8,
        sellPrice = 2,
        buyPrice = null,
        iconAsset = "runtime/items/item_scrap_32.png",
        description = "Bolts, brackets, and sheet iron salvaged from old rail and quarry gear.",
        usageHint = "Build garage facilities, repair Irrigation Pump, or sell for $2.",
        sourceHint = "Sort bins at Slate Run Quarry or salvage crates at Rail Yard."
    ),
    STONE(
        id = "stone",
        displayName = "Stone",
        category = ItemCategory.MATERIAL,
        weightHalfLb = 6,
        maxStack = 4,
        sellPrice = 1,
        buyPrice = null,
        iconAsset = "runtime/items/item_stone_32.png",
        description = "Heavy quarried slate blocks used for foundations and bridge piers.",
        usageHint = "Build Stash Shelves (2) and County Footbridge (8).",
        sourceHint = "Mine the work face at Slate Run Quarry (3 lb each — borrow Eli's cart!)."
    ),
    PUMP_BEARING(
        id = "pump_bearing",
        displayName = "Pump Bearing",
        category = ItemCategory.QUEST,
        weightHalfLb = 4,
        maxStack = 1,
        sellPrice = null,
        buyPrice = 12,
        iconAsset = "runtime/items/item_pump_bearing_32.png",
        description = "Precision steel bearing needed to restore the Mercer Garage Irrigation Pump.",
        usageHint = "Repair Irrigation Pump at Mercer Garage (requires Workbench first).",
        sourceHint = "Search the Blue Boxcar at Rail Yard during Low Water, or buy at Market ($12)."
    ),
    SEED_PACKET(
        id = "seed_packet",
        displayName = "Seed Packet",
        category = ItemCategory.SUPPLY,
        weightHalfLb = 1,
        maxStack = 10,
        sellPrice = null,
        buyPrice = 2,
        iconAsset = "runtime/items/item_seed_packet_32.png",
        description = "Hardy valley vegetable seeds that grow into 3 Produce after 2 watered dawns.",
        usageHint = "Plant in your Mercer Garage Garden Bed (10 min, 2 stamina).",
        sourceHint = "Start with 1 in Garage Stash; buy more at Bell's Market ($2)."
    ),
    RATION(
        id = "ration",
        displayName = "Ration",
        category = ItemCategory.SUPPLY,
        weightHalfLb = 2,
        maxStack = 5,
        sellPrice = null,
        buyPrice = 3,
        iconAsset = "runtime/items/item_ration_32.png",
        description = "Sealed tin meal. Eating restores +15 stamina and grants Well Fed (-1 walk stam).",
        usageHint = "Eat anytime from Pack/Garage, trade at contested crates, or help Mae in Quarry Call.",
        sourceHint = "Buy at Bell's Market ($3), trade 1 Produce, or salvage at Rail Yard."
    ),
    PRODUCE(
        id = "produce",
        displayName = "Produce",
        category = ItemCategory.PRODUCE,
        weightHalfLb = 2,
        maxStack = 6,
        sellPrice = 4,
        buyPrice = null,
        iconAsset = "runtime/items/item_produce_32.png",
        description = "Fresh harvest from your Mercer Garage Garden Bed. High value at the market.",
        usageHint = "Sell at Bell's Market for $4 each or exchange 1 Produce for 1 Ration.",
        sourceHint = "Harvest 3 Produce per ripe crop in your Garden Bed."
    );

    companion object {
        fun fromId(id: String): ItemId = entries.first { it.id == id }
    }
}

data class PackSlot(
    val slotIndex: Int,
    val item: ItemId?,
    val quantity: Int,
    val maxStack: Int,
    val isQuestProtected: Boolean = false
) {
    val isEmpty: Boolean get() = item == null || quantity <= 0
    val weightHalfLb: Int get() = if (item != null && quantity > 0) item.weightHalfLb * quantity else 0
    val isFullStack: Boolean get() = item != null && maxStack > 0 && quantity >= maxStack
}

enum class ObjectiveStatus { COMPLETED, ACTIVE, LOCKED }

data class ObjectiveStep(
    val id: String,
    val title: String,
    val summary: String,
    val progressText: String,
    val locationHint: LocationId?,
    val status: ObjectiveStatus
)

data class SmartHint(
    val title: String,
    val body: String,
    val actionCue: String,
    val targetLocation: LocationId?,
    val isUrgent: Boolean = false
)

data class TutorialPage(
    val stepNumber: Int,
    val totalSteps: Int,
    val iconAsset: String,
    val title: String,
    val body: String,
    val tip: String
)

enum class FacilityId(
    val id: String,
    val displayName: String,
    val materials: Map<ItemId, Int>,
    val cashCost: Int,
    val baseMinutes: Int,
    val effectSummary: String,
    val propAsset: String
) {
    GARDEN_BED(
        id = "garden_bed",
        displayName = "Garden Bed",
        materials = mapOf(ItemId.LUMBER to 2, ItemId.SCRAP to 1),
        cashCost = 5,
        baseMinutes = 30,
        effectSummary = "Adds one plot. Plant before the pump is repaired.",
        propAsset = "runtime/facilities/prop_garden_empty_64x48.png"
    ),
    WORKBENCH(
        id = "workbench",
        displayName = "Workbench",
        materials = mapOf(ItemId.LUMBER to 4, ItemId.SCRAP to 4),
        cashCost = 10,
        baseMinutes = 45,
        effectSummary = "Opens pump repair and field-cart assembly.",
        propAsset = "runtime/facilities/prop_workbench_64x48.png"
    ),
    IRRIGATION_PUMP(
        id = "irrigation_pump",
        displayName = "Irrigation Pump",
        materials = mapOf(ItemId.PUMP_BEARING to 1, ItemId.SCRAP to 2),
        cashCost = 8,
        baseMinutes = 45,
        effectSummary = "Waters planted beds at dawn automatically.",
        propAsset = "runtime/facilities/prop_pump_running_64x48.png"
    ),
    STASH_SHELVES(
        id = "stash_shelves",
        displayName = "Stash Shelves",
        materials = mapOf(ItemId.LUMBER to 4, ItemId.STONE to 2),
        cashCost = 12,
        baseMinutes = 30,
        effectSummary = "Adds 40 ordinary stash units at Mercer Garage.",
        propAsset = "runtime/facilities/prop_stash_shelves_64x48.png"
    ),
    FIELD_CART(
        id = "field_cart",
        displayName = "Field Cart",
        materials = mapOf(ItemId.SCRAP to 4, ItemId.LUMBER to 2),
        cashCost = 15,
        baseMinutes = 45,
        effectSummary = "Adds 6 lb carry capacity permanently.",
        propAsset = "runtime/facilities/prop_field_cart_64x48.png"
    ),
    COUNTY_FOOTBRIDGE(
        id = "county_footbridge",
        displayName = "County Footbridge",
        materials = mapOf(ItemId.LUMBER to 12, ItemId.STONE to 8, ItemId.SCRAP to 6),
        cashCost = 35,
        baseMinutes = 120,
        effectSummary = "Opens the 15-minute Market to Rail Yard shortcut permanently.",
        propAsset = "runtime/facilities/prop_footbridge_64x48.png"
    );

    companion object {
        fun fromId(id: String): FacilityId = entries.first { it.id == id }
    }
}

enum class SkillId(val id: String, val displayName: String, val iconAsset: String) {
    STRENGTH("strength", "Strength", "runtime/ui/ic_strength_24.png"),
    MECHANICS("mechanics", "Mechanics", "runtime/ui/ic_mechanics_24.png"),
    INSIGHT("insight", "Insight", "runtime/ui/ic_insight_24.png");

    companion object {
        fun fromId(id: String): SkillId = entries.first { it.id == id }
    }
}

enum class NpcId(val id: String, val displayName: String, val role: String) {
    JUNE("june", "June Mercer", "Retired rail mechanic"),
    ELI("eli", "Eli Reed", "Quarry foreman"),
    MAE("mae", "Mae Collins", "Market clerk and medic");

    fun portraitAsset(expression: String): String =
        "runtime/portraits/portrait_${id}_${expression}_96x112.png"

    companion object {
        fun fromId(id: String): NpcId = entries.first { it.id == id }
    }
}

enum class EventId(
    val id: String,
    val title: String,
    val announcement: String,
    val location: LocationId,
    val startDay: Int,
    val repeatDays: Int,
    val openMinute: Int,
    val closeMinute: Int,
    val markerAsset: String
) {
    LOW_WATER(
        id = "low_water",
        title = "Low Water",
        announcement = "Reservoir is down. The boxcar is open until noon.",
        location = LocationId.RAIL_YARD,
        startDay = 1,
        repeatDays = 3,
        openMinute = 7 * 60,
        closeMinute = 12 * 60,
        markerAsset = "runtime/events/marker_low_water_32.png"
    ),
    QUARRY_CALL(
        id = "quarry_call",
        title = "Quarry Call",
        announcement = "Injury at Slate Run. Mae has left the counter.",
        location = LocationId.QUARRY,
        startDay = 2,
        repeatDays = 3,
        openMinute = 9 * 60,
        closeMinute = 15 * 60,
        markerAsset = "runtime/events/marker_quarry_call_32.png"
    ),
    MARKET_RUN(
        id = "market_run",
        title = "Market Run",
        announcement = "Three lengths of lumber needed before the afternoon delivery.",
        location = LocationId.MARKET,
        startDay = 3,
        repeatDays = 3,
        openMinute = 8 * 60,
        closeMinute = 16 * 60,
        markerAsset = "runtime/events/marker_market_run_32.png"
    );

    fun isScheduledDay(day: Int): Boolean =
        day >= startDay && ((day - startDay) % repeatDays == 0)

    fun isActive(day: Int, minuteOfDay: Int): Boolean =
        isScheduledDay(day) && minuteOfDay >= openMinute && minuteOfDay < closeMinute

    companion object {
        fun fromId(id: String): EventId = entries.first { it.id == id }
    }
}

enum class HintId(val id: String, val text: String) {
    FIRST_ROUTE("first_route", "Tip: Walking costs time and stamina. Preview arrival times before leaving."),
    FIRST_OVERLOADED_PACK("first_overloaded_pack", "Tip: Your pack has a weight limit. Unload ordinary stock into your garage stash for free."),
    FIRST_PROMISE("first_promise", "Tip: Residents remember kept and broken promises. Check deadlines in Character / Journal."),
    FIRST_BUILD("first_build", "Tip: Base builds use materials from your garage stash and dollars from your wallet in one transaction.");

    companion object {
        fun fromId(id: String): HintId = entries.first { it.id == id }
    }
}

enum class SfxCue(val asset: String) {
    UI_CONFIRM("runtime/audio/sfx_ui_confirm.ogg"),
    UI_BACK("runtime/audio/sfx_ui_back.ogg"),
    RADIO_ALERT("runtime/audio/sfx_radio_alert.ogg"),
    LOOT_PICKUP("runtime/audio/sfx_loot_pickup.ogg"),
    BUILD_COMPLETE("runtime/audio/sfx_build_complete.ogg"),
    WARNING("runtime/audio/sfx_warning.ogg"),
    TRAVEL_STEP("runtime/audio/sfx_travel_step.ogg"),
    WATER_RISE("runtime/audio/sfx_water_rise.ogg")
}

enum class PromiseStatus { ACTIVE, KEPT, BROKEN }

data class ActivePromise(
    val id: String,
    val npcId: NpcId,
    val title: String,
    val terms: String,
    val deadlineDay: Int,
    val deadlineMinute: Int,
    val destination: LocationId,
    val status: PromiseStatus = PromiseStatus.ACTIVE
)

data class GardenPlotState(
    val hasCrop: Boolean = false,
    val growthTicks: Int = 0,
    val wateredToday: Boolean = false,
    val lastGrowthDay: Int = 0,
    val plantedDay: Int = 0
)

data class SearchSpotState(
    val spotIndex: Int,
    val searchedDay: Int = 0,
    val remainingItems: Map<ItemId, Int> = emptyMap(),
    val cashFound: Int = 0,
    val clueRevealed: Boolean = false
)

data class ContestedCrateState(
    val spotIndex: Int,
    val braced: Boolean = false,
    val talkTried: Boolean = false,
    val rationOfferAvailable: Boolean = false,
    val exchanges: Int = 0
)

data class SupplyOrderState(
    val claimedGarageSign: Boolean = false,
    val claimedResidentStory: Boolean = false,
    val completedCount: Int = 0
)

enum class SupplyRewardChoice { GARAGE_SIGN, RESIDENT_STORY, CASH_PAYOUT }

data class DialogueChoiceData(
    val text: String,
    val outcome: String
)

data class DialogueNodeData(
    val id: String,
    val speaker: NpcId,
    val expression: String,
    val condition: String,
    val line: String,
    val choices: List<DialogueChoiceData>
)

data class RouteEdge(
    val id: String,
    val from: LocationId,
    val to: LocationId,
    val minutes: Int,
    val requiresBridge: Boolean = false
) {
    fun connects(a: LocationId, b: LocationId): Boolean =
        (from == a && to == b) || (from == b && to == a)

    fun other(node: LocationId): LocationId = if (from == node) to else from
}

data class RoutePlan(
    val nodes: List<LocationId>,
    val edges: List<RouteEdge>,
    val totalMinutes: Int,
    val totalStamina: Int,
    val usesBridge: Boolean,
    val alternateNote: String? = null
)

data class RescueLossPreview(
    val totalEligibleUnits: Int,
    val unitsLostCount: Int,
    val itemsLost: Map<ItemId, Int>,
    val protectedItems: List<String>
)

data class ActionOutcome(
    val state: GameState,
    val success: Boolean,
    val message: String,
    val sfxCue: SfxCue? = null,
    val subtitleCue: String? = null,
    val xpGained: Int = 0,
    val leveledUp: Boolean = false,
    val hint: HintId? = null
)

data class GameState(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val lastActionId: Long = 0L,
    val day: Int = 1,
    val minuteOfDay: Int = 7 * 60, // Day 1, 7:00 AM
    val location: LocationId = LocationId.GARAGE,
    val visitedLocations: Set<LocationId> = setOf(LocationId.GARAGE),
    val health: Int = MAX_HEALTH,
    val stamina: Int = MAX_STAMINA,
    val cash: Int = 25,
    val xp: Int = 0,
    val level: Int = 1,
    val cp: Int = 1,
    val skills: Map<SkillId, Int> = mapOf(
        SkillId.STRENGTH to 1,
        SkillId.MECHANICS to 1,
        SkillId.INSIGHT to 1
    ),
    val pack: Map<ItemId, Int> = emptyMap(),
    val stash: Map<ItemId, Int> = mapOf(
        ItemId.LUMBER to 2,
        ItemId.SCRAP to 2,
        ItemId.RATION to 1,
        ItemId.SEED_PACKET to 1
    ),
    val questStash: Set<ItemId> = emptySet(),
    val facilities: Set<FacilityId> = emptySet(),
    val garden: GardenPlotState = GardenPlotState(),
    val harvestCount: Int = 0,
    val footbridgeLumber: Int = 0,
    val footbridgeStone: Int = 0,
    val footbridgeScrap: Int = 0,
    val footbridgeCash: Int = 0,
    val restedCharges: Int = 0,
    val wellFedUntilAbsMin: Int = 0,
    val soakedUntilAbsMin: Int = 0,
    val bruised: Boolean = false,
    val npcTrust: Map<NpcId, Int> = mapOf(
        NpcId.JUNE to 0,
        NpcId.ELI to 0,
        NpcId.MAE to 0
    ),
    val flags: Set<String> = emptySet(),
    val cartLoanActiveDay: Int? = null,
    val cartLoanUsedDay: Int? = null,
    val activePromises: List<ActivePromise> = emptyList(),
    val resolvedPromiseIds: Set<String> = emptySet(),
    val awardedXpIds: Set<String> = emptySet(),
    val dismissedHints: Set<HintId> = emptySet(),
    val worldSeed: Long = 20261210L,
    val yardSpots: Map<Int, SearchSpotState> = mapOf(
        0 to SearchSpotState(0),
        1 to SearchSpotState(1)
    ),
    val boxcarSearchedDay: Int = 0,
    val boxcarRemainingItems: Map<ItemId, Int> = emptyMap(),
    val contestedCheckedDay: Int = 0,
    val bestSpotRevealedDay: Int = 0,
    val bestSpotIndex: Int? = null,
    val pendingConflict: ContestedCrateState? = null,
    val pendingShareDecision: Boolean = false,
    val pendingShareItem: ItemId? = null,
    val journalEntries: List<String> = listOf(
        "Day 1, 7:00 AM — Claimed Mercer Garage with basic tools, a cot, and opening supplies. The workbench radio is blinking."
    ),
    val supplyOrder: SupplyOrderState = SupplyOrderState(),
    val completedEventKeys: Set<String> = emptySet(),
    val marketRunAcceptedDay: Int? = null,
    val quarryCallPromisedDay: Int? = null,
    val lastSeenAppVersionCode: Int = 0
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        const val MAX_HEALTH = 100
        const val MAX_STAMINA = 60
        const val BASE_STASH_CAPACITY = 40
        const val SHELVES_BONUS_CAPACITY = 40
        const val MAX_LEVEL = 5
        const val XP_PER_LEVEL = 100
        const val MAX_SKILL_RANK = 3
        const val MIN_TRUST = -2
        const val MAX_TRUST = 2
    }
}
