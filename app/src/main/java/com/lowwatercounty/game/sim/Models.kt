package com.lowwatercounty.game.sim

enum class LocationId(
    val id: String,
    val displayName: String,
    val sceneAsset: String,
    val ambientAsset: String,
    val pinAsset: String,
    val rngOrdinal: Int
) {
    GARAGE(
        "garage",
        "Mercer Garage",
        "runtime/scenes/scene_garage_320x240.png",
        "runtime/audio/amb_garage.ogg",
        "runtime/map/pin_garage_24.png",
        0
    ),
    MARKET(
        "market",
        "Bell's Market",
        "runtime/scenes/scene_market_320x240.png",
        "runtime/audio/amb_market.ogg",
        "runtime/map/pin_market_24.png",
        1
    ),
    QUARRY(
        "quarry",
        "Slate Run Quarry",
        "runtime/scenes/scene_quarry_320x240.png",
        "runtime/audio/amb_quarry.ogg",
        "runtime/map/pin_quarry_24.png",
        2
    ),
    RAIL_YARD(
        "rail_yard",
        "Lowwater Rail Yard",
        "runtime/scenes/scene_rail_yard_320x240.png",
        "runtime/audio/amb_rail_yard.ogg",
        "runtime/map/pin_rail_yard_24.png",
        3
    ),
    WOODS(
        "woods",
        "Pine Ridge Woods",
        "runtime/scenes/scene_pine_woods_320x240.png",
        "runtime/audio/amb_woods.ogg",
        "runtime/map/pin_woods_24.png",
        4
    ),
    DAM(
        "dam",
        "Old Hydro Dam",
        "runtime/scenes/scene_old_dam_320x240.png",
        "runtime/audio/amb_dam.ogg",
        "runtime/map/pin_dam_24.png",
        5
    );

    companion object {
        private val byId: Map<String, LocationId> = entries.associateBy { it.id }
        fun fromId(id: String): LocationId =
            byId[id] ?: throw IllegalArgumentException("Unknown LocationId: '$id'")
    }
}

enum class WeatherType(val id: String, val iconAsset: String) {
    CLEAR("clear", "runtime/ui/ic_weather_clear_24.png"),
    RAIN("rain", "runtime/ui/ic_weather_rain_24.png"),
    FOG("fog", "runtime/ui/ic_weather_fog_24.png");

    companion object {
        fun fromId(id: String?): WeatherType = entries.firstOrNull { it.id == id } ?: CLEAR
    }
}

enum class NpcQuestIndicator(val iconAsset: String?) {
    NEW("runtime/ui/ic_quest_new_24.png"),
    TURN_IN("runtime/ui/ic_quest_turnin_24.png"),
    ACTIVE("runtime/ui/ic_quest_active_24.png"),
    NONE(null)
}

enum class ItemCategory(val label: String) {
    MATERIAL("Material"),
    QUEST("Quest"),
    SUPPLY("Supply"),
    PRODUCE("Produce"),
    GEAR("Gear")
}

enum class ItemRarity(val labelEn: String, val labelId: String) {
    COMMON("Common", "Umum"),
    UNCOMMON("Uncommon", "Tidak Umum"),
    RARE("Rare", "Langka"),
    EPIC("Epic", "Epik")
}

enum class EquipSlot(val id: String, val emptyIconAsset: String) {
    RIDE("ride", "runtime/ui/ic_slot_ride_24.png"),
    BACKPACK("backpack", "runtime/ui/ic_slot_backpack_24.png"),
    HAND("hand", "runtime/ui/ic_slot_hand_24.png"),
    BODY("body", "runtime/ui/ic_slot_body_24.png")
}

enum class HuntPrey(
    val id: String,
    val spriteAsset: String,
    val meatItem: ItemId,
    val leatherQty: Int,
    val isDangerous: Boolean
) {
    DEER("deer", "runtime/minigames/mg_hunt_deer_48.png", ItemId.RAW_VENISON, 1, false),
    BOAR("boar", "runtime/minigames/mg_hunt_boar_48.png", ItemId.RAW_BOAR_MEAT, 2, true)
}

enum class ItemId(val id: String) {
    LUMBER("lumber"),
    SCRAP("scrap"),
    STONE("stone"),
    PUMP_BEARING("pump_bearing"),
    SEED_PACKET("seed_packet"),
    RATION("ration"),
    PRODUCE("produce"),
    BERRIES("berries"),
    HERBS("herbs"),
    FISH("fish"),
    SMOKED_FISH("smoked_fish"),
    CAMP_STEW("camp_stew"),
    BANDAGE("bandage"),
    COPPER_WIRE("copper_wire"),
    BATTERY_CELL("battery_cell"),
    TURBINE_FUSE("turbine_fuse"),
    FISHING_ROD("fishing_rod"),
    IRON_AXE("iron_axe"),
    RAINCOAT("raincoat"),
    SNARE_TRAP("snare_trap"),
    LANTERN("lantern"),
    BP_FISHING_ROD("bp_fishing_rod"),
    BP_SNARE_TRAP("bp_snare_trap"),
    BP_RAINCOAT("bp_raincoat"),
    BP_IRON_AXE("bp_iron_axe"),
    BP_LANTERN("bp_lantern"),
    BLUEGILL("bluegill"),
    YELLOW_PERCH("yellow_perch"),
    CHANTERELLE("chanterelle"),
    SHEET_METAL("sheet_metal"),
    RIVER_SAND("river_sand"),
    IRON_ORE("iron_ore"),
    IRON_BAR("iron_bar"),
    CLEAR_GLASS("clear_glass"),
    EMPTY_GLASS_BOTTLE("empty_glass_bottle"),
    RAW_LEATHER("raw_leather"),
    FIRST_AID_KIT("first_aid_kit"),
    CLEAN_WATER_BOTTLE("clean_water_bottle"),
    WILD_BERRY_JUICE("wild_berry_juice"),
    BERRY_HERBAL_TONIC("berry_herbal_tonic"),
    RAW_VENISON("raw_venison"),
    RAW_BOAR_MEAT("raw_boar_meat"),
    ROASTED_VENISON("roasted_venison"),
    SMOKED_BOAR_JERKY("smoked_boar_jerky"),
    BOAR_HUNTER_STEW("boar_hunter_stew"),
    CHANTERELLE_VENISON_SKILLET("chanterelle_venison_skillet"),
    GRILLED_BLUEGILL("grilled_bluegill"),
    GOLDEN_PERCH_FILLET("golden_perch_fillet"),
    CANVAS_DAYPACK("canvas_daypack"),
    LEATHER_FIELD_PACK("leather_field_pack"),
    EXPEDITION_PACK("expedition_pack"),
    WOODEN_HAND_CART("wooden_hand_cart"),
    IRON_CARGO_CART("iron_cargo_cart"),
    HUNTING_BOW("hunting_bow"),
    LEATHER_HUNTER_VEST("leather_hunter_vest");

    val definition: ItemDefinition = GeneratedContentCatalog.itemsById.getValue(id)
    val rngOrdinal: Int = definition.rngOrdinal
    val displayName: String = definition.displayName
    val category: ItemCategory = definition.category
    val weightHalfLb: Int = definition.weightHalfLb
    val maxStack: Int = definition.maxStack
    val sellPrice: Int? = definition.sellPrice
    val buyPrice: Int? = definition.buyPrice
    val iconAsset: String = definition.iconAsset
    val description: String = definition.description
    val usageHint: String = definition.usageHint
    val sourceHint: String = definition.sourceHint
    val hungerRestore: Int = definition.hungerRestore
    val waterRestore: Int = definition.waterRestore
    val staminaRestore: Int = definition.staminaRestore
    val healthRestore: Int = definition.healthRestore
    val wellFedMinutes: Int = definition.wellFedMinutes
    val hydratedMinutes: Int = definition.hydratedMinutes
    val curesBruised: Boolean = definition.curesBruised
    val curesSoaked: Boolean = definition.curesSoaked
    val returnsEmptyBottle: Boolean = definition.returnsEmptyBottle
    val isEquipTool: Boolean = definition.isEquipTool
    val equipSlot: EquipSlot? = definition.equipSlot
    val backpackBaseSlots: Int = definition.backpackBaseSlots
    val backpackBaseWeightHalfLb: Int = definition.backpackBaseWeightHalfLb
    val rideSlotsBonus: Int = definition.rideSlotsBonus
    val rideWeightHalfLbBonus: Int = definition.rideWeightHalfLbBonus
    val blueprintForTool: ItemId? get() = blueprintTargetByOrdinal[ordinal]
    val rarity: ItemRarity = definition.rarity

    val isEdible: Boolean = definition.isEdible
    val isDrinkable: Boolean = definition.isDrinkable
    val isMedical: Boolean = definition.isMedical
    val isBlueprint: Boolean = definition.isBlueprint

    companion object {
        private val byId: Map<String, ItemId> = entries.associateBy { it.id }
        private val blueprintTargetByOrdinal: Array<ItemId?> =
            Array(entries.size) { idx ->
                entries[idx].definition.blueprintForToolId?.let { targetId ->
                    byId[targetId] ?: throw IllegalStateException("Missing blueprint target ItemId '$targetId'")
                }
            }
        private val blueprintByTool: Map<ItemId, ItemId> = buildMap {
            for (item in ItemId.entries) {
                blueprintTargetByOrdinal[item.ordinal]?.let { target -> put(target, item) }
            }
        }

        fun fromId(id: String): ItemId {
            val resolved = ContentCatalog.resolveItemId(id)
            return byId[resolved] ?: throw IllegalArgumentException("Unknown ItemId: '$id'")
        }

        fun blueprintFor(tool: ItemId): ItemId? = blueprintByTool[tool]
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
    val status: ObjectiveStatus,
    val chapter: Int = 1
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
    val propAsset: String,
    val maxLevel: Int = 1,
    val isEndgameProject: Boolean = false
) {
    GARDEN_BED(
        id = "garden_bed",
        displayName = "Garden Bed",
        materials = mapOf(ItemId.LUMBER to 2, ItemId.SCRAP to 1),
        cashCost = 5,
        baseMinutes = 30,
        effectSummary = "Grows Valley Tomatoes (Lv.2 Glass Greenhouse yields ×4; Lv.3 ripens in 1 dawn!).",
        propAsset = "runtime/facilities/prop_garden_empty_64x48.png",
        maxLevel = 3
    ),
    WORKBENCH(
        id = "workbench",
        displayName = "Workbench",
        materials = mapOf(ItemId.LUMBER to 4, ItemId.SCRAP to 4),
        cashCost = 10,
        baseMinutes = 45,
        effectSummary = "Crafts tools, Hunting Bow, Backpacks, Carts & First Aid Kits (Lv.1–3).",
        propAsset = "runtime/facilities/prop_workbench_64x48.png",
        maxLevel = 3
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
        effectSummary = "Expands Mercer Garage Stash capacity (Lv.1: 80 → Lv.2: 130 → Lv.3: 200).",
        propAsset = "runtime/facilities/prop_stash_shelves_64x48.png",
        maxLevel = 3
    ),
    FIELD_CART(
        id = "field_cart",
        displayName = "Field Cart",
        materials = mapOf(ItemId.SCRAP to 4, ItemId.LUMBER to 2),
        cashCost = 15,
        baseMinutes = 45,
        effectSummary = "Adds 8 lb carry weight and 4 backpack slots permanently.",
        propAsset = "runtime/facilities/prop_field_cart_64x48.png"
    ),
    CAMP_STOVE(
        id = "camp_stove",
        displayName = "Camp Stove",
        materials = mapOf(ItemId.STONE to 2, ItemId.SCRAP to 3),
        cashCost = 10,
        baseMinutes = 30,
        effectSummary = "Unlocks cooking & drinks (Lv.1–3 unlocks gourmet stews, fillets & longer buffs).",
        propAsset = "runtime/facilities/prop_camp_stove_64x48.png",
        maxLevel = 3
    ),
    SMELTER(
        id = "smelter",
        displayName = "Smelter Kiln",
        materials = mapOf(ItemId.STONE to 3, ItemId.RIVER_SAND to 2, ItemId.LUMBER to 2),
        cashCost = 12,
        baseMinutes = 35,
        effectSummary = "Smelts Iron Ore → Iron Bar & River Sand → Clear Glass / Bottles (Lv.1–3 adds bonus yield & Scrap recycling).",
        propAsset = "runtime/facilities/prop_smelter_64x48.png",
        maxLevel = 3
    ),
    RAIN_BARREL(
        id = "rain_barrel",
        displayName = "Rain Barrel",
        materials = mapOf(ItemId.LUMBER to 3, ItemId.SCRAP to 2),
        cashCost = 8,
        baseMinutes = 25,
        effectSummary = "Collects rainwater on Rain days for free hydration (+50% Water, +10⚡) & Empty Bottle refills.",
        propAsset = "runtime/facilities/prop_rain_barrel_64x48.png"
    ),
    SOLAR_LAMP(
        id = "solar_lamp",
        displayName = "Solar Lamp",
        materials = mapOf(ItemId.COPPER_WIRE to 2, ItemId.BATTERY_CELL to 2),
        cashCost = 12,
        baseMinutes = 35,
        effectSummary = "Brightens Mercer Garage: sleeping gives 3 Rested charges and +30 HP.",
        propAsset = "runtime/facilities/prop_solar_lamp_64x48.png"
    ),
    COUNTY_FOOTBRIDGE(
        id = "county_footbridge",
        displayName = "County Footbridge",
        materials = mapOf(ItemId.LUMBER to 16, ItemId.STONE to 10, ItemId.SCRAP to 8),
        cashCost = 45,
        baseMinutes = 120,
        effectSummary = "Opens the 15-minute Market to Rail Yard shortcut permanently.",
        propAsset = "runtime/facilities/prop_footbridge_64x48.png"
    ),
    HYDRO_DAM(
        id = "hydro_dam",
        displayName = "Hydro Dam Power",
        materials = mapOf(
            ItemId.TURBINE_FUSE to 1,
            ItemId.COPPER_WIRE to 10,
            ItemId.BATTERY_CELL to 6,
            ItemId.IRON_BAR to 6,
            ItemId.SCRAP to 12
        ),
        cashCost = 85,
        baseMinutes = 120,
        effectSummary = "Restores valley electricity, cuts build & Smelter times (-25%), and unlocks 3 County Restoration Projects!",
        propAsset = "runtime/scenes/scene_old_dam_powered_320x240.png"
    ),
    VALLEY_CLINIC(
        id = "valley_clinic",
        displayName = "Valley Clinic Annex",
        materials = mapOf(
            ItemId.CLEAR_GLASS to 10,
            ItemId.IRON_BAR to 6,
            ItemId.BANDAGE to 6,
            ItemId.LUMBER to 8
        ),
        cashCost = 140,
        baseMinutes = 90,
        effectSummary = "Post-Dam Project: -20% Market medical prices & sleeping restores +45 HP (+1 extra Rested charge).",
        propAsset = "runtime/items/item_first_aid_kit_32.png",
        isEndgameProject = true
    ),
    RADIO_TOWER(
        id = "radio_tower",
        displayName = "Pine Ridge Radio Tower",
        materials = mapOf(
            ItemId.IRON_BAR to 8,
            ItemId.COPPER_WIRE to 8,
            ItemId.BATTERY_CELL to 6,
            ItemId.SHEET_METAL to 4
        ),
        cashCost = 180,
        baseMinutes = 90,
        effectSummary = "Post-Dam Project: Radio forecasts tomorrow's weather & boosts rare valley drops (+15% Perch/Chanterelle/Sheet Metal).",
        propAsset = "runtime/ui/ic_radio_24.png",
        isEndgameProject = true
    ),
    MERCER_PICKUP(
        id = "mercer_pickup",
        displayName = "Mercer Pickup Truck",
        materials = mapOf(
            ItemId.IRON_BAR to 14,
            ItemId.SHEET_METAL to 8,
            ItemId.RAW_LEATHER to 6,
            ItemId.BATTERY_CELL to 4,
            ItemId.PUMP_BEARING to 1
        ),
        cashCost = 260,
        baseMinutes = 120,
        effectSummary = "Post-Dam Finale: -40% travel time & -1⚡ travel stamina across all 6 valley locations permanently!",
        propAsset = "runtime/items/item_iron_cargo_cart_32.png",
        isEndgameProject = true
    );

    companion object {
        private val byId: Map<String, FacilityId> = entries.associateBy { it.id }
        fun fromId(id: String): FacilityId = byId[id] ?: throw IllegalArgumentException("Unknown FacilityId: '$id'")
    }
}

enum class CookRecipeId(val id: String) {
    CAMP_STEW("cook_camp_stew"),
    SMOKED_FISH("cook_smoked_fish"),
    GRILLED_BLUEGILL("cook_grilled_bluegill"),
    BOILED_WATER("cook_boiled_water"),
    WILD_BERRY_JUICE("cook_berry_juice"),
    ROASTED_VENISON("cook_roasted_venison"),
    SMOKED_BOAR_JERKY("cook_boar_jerky"),
    FIELD_BANDAGE("craft_bandage"),
    GOLDEN_PERCH_FILLET("cook_golden_perch"),
    BOAR_HUNTER_STEW("cook_boar_stew"),
    BERRY_HERBAL_TONIC("cook_berry_tonic"),
    CHANTERELLE_VENISON_SKILLET("cook_chanterelle_skillet");

    val definition: CookRecipeDefinition get() = defsByOrdinal[ordinal]
    val rngOrdinal: Int get() = definition.rngOrdinal
    val outputItem: ItemId get() = outputItemByOrdinal[ordinal]
    val outputQty: Int get() = definition.outputQty
    val ingredients: Map<ItemId, Int> get() = ingredientsByOrdinal[ordinal]
    val minutes: Int get() = definition.minutes
    val requiresStove: Boolean get() = definition.requiresStove
    val requiredStoveLevel: Int get() = definition.requiredStoveLevel

    companion object {
        private val defsByOrdinal: Array<CookRecipeDefinition> =
            Array(entries.size) { idx -> GeneratedContentCatalog.cookRecipesByEnumName.getValue(entries[idx].name) }
        private val outputItemByOrdinal: Array<ItemId> =
            Array(entries.size) { idx -> ItemId.fromId(defsByOrdinal[idx].outputItemId) }
        private val ingredientsByOrdinal: Array<Map<ItemId, Int>> =
            Array(entries.size) { idx ->
                val map = LinkedHashMap<ItemId, Int>()
                for (ing in defsByOrdinal[idx].ingredients) {
                    map[ItemId.fromId(ing.itemId)] = ing.qty
                }
                map
            }
    }
}

enum class SmeltRecipeId(val id: String) {
    IRON_BAR("smelt_iron_bar"),
    CLEAR_GLASS("smelt_clear_glass"),
    GLASS_BOTTLES("smelt_glass_bottles"),
    RECYCLE_SCRAP_IRON("smelt_recycle_scrap");

    val definition: SmeltRecipeDefinition get() = defsByOrdinal[ordinal]
    val rngOrdinal: Int get() = definition.rngOrdinal
    val outputItem: ItemId get() = outputItemByOrdinal[ordinal]
    val outputQty: Int get() = definition.outputQty
    val ingredients: Map<ItemId, Int> get() = ingredientsByOrdinal[ordinal]
    val minutes: Int get() = definition.minutes
    val requiredSmelterLevel: Int get() = definition.requiredSmelterLevel

    companion object {
        private val defsByOrdinal: Array<SmeltRecipeDefinition> =
            Array(entries.size) { idx -> GeneratedContentCatalog.smeltRecipesByEnumName.getValue(entries[idx].name) }
        private val outputItemByOrdinal: Array<ItemId> =
            Array(entries.size) { idx -> ItemId.fromId(defsByOrdinal[idx].outputItemId) }
        private val ingredientsByOrdinal: Array<Map<ItemId, Int>> =
            Array(entries.size) { idx ->
                val map = LinkedHashMap<ItemId, Int>()
                for (ing in defsByOrdinal[idx].ingredients) {
                    map[ItemId.fromId(ing.itemId)] = ing.qty
                }
                map
            }
    }
}

enum class WorkbenchGearRecipe(val id: String) {
    HUNTING_BOW("wb_hunting_bow"),
    LEATHER_FIELD_PACK("wb_leather_pack"),
    WOODEN_HAND_CART("wb_wooden_cart"),
    FIRST_AID_KIT("wb_first_aid_kit"),
    EXPEDITION_PACK("wb_expedition_pack"),
    IRON_CARGO_CART("wb_iron_cart"),
    LEATHER_HUNTER_VEST("wb_hunter_vest");

    val definition: WorkbenchGearRecipeDefinition get() = defsByOrdinal[ordinal]
    val rngOrdinal: Int get() = definition.rngOrdinal
    val outputItem: ItemId get() = outputItemByOrdinal[ordinal]
    val materials: Map<ItemId, Int> get() = materialsByOrdinal[ordinal]
    val cashCost: Int get() = definition.cashCost
    val minutes: Int get() = definition.minutes
    val requiredBenchLevel: Int get() = definition.requiredBenchLevel

    companion object {
        private val defsByOrdinal: Array<WorkbenchGearRecipeDefinition> =
            Array(entries.size) { idx -> GeneratedContentCatalog.workbenchGearRecipesByEnumName.getValue(entries[idx].name) }
        private val outputItemByOrdinal: Array<ItemId> =
            Array(entries.size) { idx -> ItemId.fromId(defsByOrdinal[idx].outputItemId) }
        private val materialsByOrdinal: Array<Map<ItemId, Int>> =
            Array(entries.size) { idx ->
                val map = LinkedHashMap<ItemId, Int>()
                for (ing in defsByOrdinal[idx].ingredients) {
                    map[ItemId.fromId(ing.itemId)] = ing.qty
                }
                map
            }
    }
}

data class FacilityUpgradeSpec(
    val targetLevel: Int,
    val materials: Map<ItemId, Int>,
    val cashCost: Int,
    val minutes: Int,
    val summaryEn: String,
    val summaryId: String
)

enum class CraftToolRecipe(val id: String) {
    FISHING_ROD("craft_fishing_rod"),
    SNARE_TRAP("craft_snare_trap"),
    RAINCOAT("craft_raincoat"),
    IRON_AXE("craft_iron_axe"),
    LANTERN("craft_lantern");

    val definition: CraftToolRecipeDefinition get() = defsByOrdinal[ordinal]
    val rngOrdinal: Int get() = definition.rngOrdinal
    val tool: ItemId get() = toolByOrdinal[ordinal]
    val blueprintItem: ItemId get() = blueprintByOrdinal[ordinal]
    val materials: Map<ItemId, Int> get() = materialsByOrdinal[ordinal]
    val cashCost: Int get() = definition.cashCost
    val minutes: Int get() = definition.minutes

    companion object {
        private val defsByOrdinal: Array<CraftToolRecipeDefinition> =
            Array(entries.size) { idx -> GeneratedContentCatalog.craftToolRecipesByEnumName.getValue(entries[idx].name) }
        private val toolByOrdinal: Array<ItemId> =
            Array(entries.size) { idx -> ItemId.fromId(defsByOrdinal[idx].toolItemId) }
        private val blueprintByOrdinal: Array<ItemId> =
            Array(entries.size) { idx -> ItemId.fromId(defsByOrdinal[idx].blueprintItemId) }
        private val materialsByOrdinal: Array<Map<ItemId, Int>> =
            Array(entries.size) { idx ->
                val map = LinkedHashMap<ItemId, Int>()
                for (ing in defsByOrdinal[idx].ingredients) {
                    map[ItemId.fromId(ing.itemId)] = ing.qty
                }
                map
            }
    }
}

data class DailyJobData(
    val day: Int,
    val item: ItemId,
    val qty: Int,
    val cashReward: Int,
    val titleEn: String,
    val titleId: String
)

data class MapDropEntry(
    val item: ItemId,
    val activityEn: String,
    val activityId: String,
    val rateEn: String,
    val rateId: String
)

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
    MAE("mae", "Mae Collins", "Market clerk and medic"),
    SILAS("silas", "Silas Boone", "Wandering river trader");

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
    val markerAsset: String,
    val isValleyEvent: Boolean = false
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
    ),
    // Chapter 2 Valley Events
    TRADER_VISIT(
        id = "trader_visit",
        title = "River Trader",
        announcement = "Silas Boone moored his skiff with copper wire, batteries, and rare gear.",
        location = LocationId.MARKET,
        startDay = 2,
        repeatDays = 3,
        openMinute = 13 * 60,
        closeMinute = 18 * 60,
        markerAsset = "runtime/events/marker_trader_visit_32.png",
        isValleyEvent = true
    ),
    STORM_SURGE(
        id = "storm_surge",
        title = "Storm Driftwood",
        announcement = "Heavy rain washed extra timber and herbs along Pine Ridge Woods.",
        location = LocationId.WOODS,
        startDay = 3,
        repeatDays = 3,
        openMinute = 7 * 60,
        closeMinute = 17 * 60,
        markerAsset = "runtime/events/marker_storm_surge_32.png",
        isValleyEvent = true
    ),
    DAM_SURGE(
        id = "dam_surge",
        title = "Dam Inspection",
        announcement = "Spillway sluice lowered at Old Hydro Dam — turbine bay accessible for Heavy Fuse!",
        location = LocationId.DAM,
        startDay = 1,
        repeatDays = 3,
        openMinute = 12 * 60,
        closeMinute = 17 * 60,
        markerAsset = "runtime/events/marker_dam_surge_32.png",
        isValleyEvent = true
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
    FIRST_PROMISE("first_promise", "Tip: Residents remember kept and broken promises. Check deadlines in Missions."),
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
    WATER_RISE("runtime/audio/sfx_water_rise.ogg"),
    CHOP("runtime/audio/sfx_chop.ogg"),
    FISH("runtime/audio/sfx_fish.ogg"),
    COOK("runtime/audio/sfx_cook.ogg"),
    EAT("runtime/audio/sfx_eat.ogg"),
    MINE_HIT("runtime/audio/sfx_mine_hit.ogg"),
    LOCKPICK("runtime/audio/sfx_lockpick.ogg"),
    SPARK_ZAP("runtime/audio/sfx_spark_zap.ogg"),
    PERFECT("runtime/audio/sfx_perfect.ogg"),
    MG_MISS("runtime/audio/sfx_mg_miss.ogg"),
    MG_BUSH_RUSTLE("runtime/audio/sfx_mg_bush_rustle.ogg"),
    MG_FISH_SPLASH("runtime/audio/sfx_mg_fish_splash.ogg"),
    MG_SWITCH_SNAP("runtime/audio/sfx_mg_switch_snap.ogg"),
    MG_STEW_BUBBLE("runtime/audio/sfx_mg_stew_bubble.ogg"),
    GAME_START("runtime/audio/sfx_game_start.ogg")
}

enum class BgmTrack(val asset: String) {
    TITLE("runtime/audio/bgm_title_theme.ogg"),
    VALLEY_DAY("runtime/audio/bgm_valley_day.ogg"),
    VALLEY_NIGHT("runtime/audio/bgm_valley_night.ogg")
}

enum class MinigameGrade { PERFECT, GOOD, NORMAL, HAZARD }

data class MinigameResult(
    val grade: MinigameGrade = MinigameGrade.NORMAL,
    val bonusYield: Int = 0,
    val bonusBpChancePct: Int = 0,
    val bonusCash: Int = 0,
    val staminaRefund: Int = 0,
    val hpPenalty: Int = 0,
    val avoidConflict: Boolean = false
)

sealed class MinigameAction {
    data class QuarryMine(val material: ItemId) : MinigameAction()
    data class Fishing(val targetSpecies: ItemId? = null) : MinigameAction()
    data object WoodsChop : MinigameAction()
    data object WoodsForage : MinigameAction()
    data class WoodsHunt(val prey: HuntPrey) : MinigameAction()
    data class RailLockpick(val fromBoxcar: Boolean, val spotIndex: Int) : MinigameAction()
    data object DamVoltage : MinigameAction()
    data class GarageCook(val recipe: CookRecipeId) : MinigameAction()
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
    val hunger: Int = MAX_HUNGER,
    val water: Int = MAX_WATER,
    val hungerRemainderMin: Int = 0,
    val waterRemainderMin: Int = 0,
    val weather: WeatherType = WeatherType.CLEAR,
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
    val craftedTools: Set<ItemId> = emptySet(),
    val unlockedBlueprints: Set<ItemId> = emptySet(),
    val blueprintPity: Map<ItemId, Int> = emptyMap(),
    val facilities: Set<FacilityId> = emptySet(),
    val facilityLevels: Map<FacilityId, Int> = emptyMap(),
    val equippedBackpack: ItemId = ItemId.CANVAS_DAYPACK,
    val equippedRide: ItemId? = null,
    val equippedHand: ItemId? = null,
    val equippedBody: ItemId? = null,
    val garden: GardenPlotState = GardenPlotState(),
    val harvestCount: Int = 0,
    val footbridgeLumber: Int = 0,
    val footbridgeStone: Int = 0,
    val footbridgeScrap: Int = 0,
    val footbridgeCash: Int = 0,
    // Chapter 2: Old Hydro Dam community restoration batches
    val damFuse: Int = 0,
    val damCopper: Int = 0,
    val damBattery: Int = 0,
    val damIronBar: Int = 0,
    val damScrap: Int = 0,
    val damCash: Int = 0,
    // Chapter 2: Woods snare, Rain Barrel, daily caps & Silas questline
    val snareSetDay: Int = 0,
    val snareReady: Boolean = false,
    val rainBarrelFilled: Boolean = false,
    val rainBarrelUsedDay: Int = 0,
    val woodsForagedDay: Int = 0,
    val woodsForageCount: Int = 0,
    val damSalvagedDay: Int = 0,
    val damSalvageCount: Int = 0,
    val fishedDay: Int = 0,
    val fishCountToday: Int = 0,
    val huntedDay: Int = 0,
    val huntsToday: Int = 0,
    val dailyJobCompletedDay: Int = 0,
    val dailyJobsCompletedCount: Int = 0,
    val silasQuestStage: Int = 0,
    val restedCharges: Int = 0,
    val wellFedUntilAbsMin: Int = 0,
    val hydratedUntilAbsMin: Int = 0,
    val soakedUntilAbsMin: Int = 0,
    val bruised: Boolean = false,
    val npcTrust: Map<NpcId, Int> = mapOf(
        NpcId.JUNE to 0,
        NpcId.ELI to 0,
        NpcId.MAE to 0,
        NpcId.SILAS to 0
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
        const val CURRENT_SCHEMA_VERSION = 2
        const val MAX_HEALTH = 100
        const val MAX_STAMINA = 60
        const val MAX_HUNGER = 100
        const val MAX_WATER = 100
        const val BASE_STASH_CAPACITY = 40
        const val SHELVES_BONUS_CAPACITY = 40
        const val MAX_LEVEL = 12
        const val XP_PER_LEVEL = 100
        const val MAX_SKILL_RANK = 5
        val LEVEL_XP_THRESHOLDS = intArrayOf(0, 100, 240, 420, 640, 900, 1200, 1550, 1950, 2400, 2900, 3450)
        const val MIN_TRUST = -2
        const val MAX_TRUST = 2
    }
}
