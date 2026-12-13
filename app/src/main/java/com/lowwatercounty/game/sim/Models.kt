package com.lowwatercounty.game.sim

enum class LocationId(
    val id: String,
    val displayName: String,
    val sceneAsset: String,
    val ambientAsset: String,
    val pinAsset: String
) {
    GARAGE(
        "garage",
        "Mercer Garage",
        "runtime/scenes/scene_garage_320x240.png",
        "runtime/audio/amb_garage.ogg",
        "runtime/map/pin_garage_24.png"
    ),
    MARKET(
        "market",
        "Bell's Market",
        "runtime/scenes/scene_market_320x240.png",
        "runtime/audio/amb_market.ogg",
        "runtime/map/pin_market_24.png"
    ),
    QUARRY(
        "quarry",
        "Slate Run Quarry",
        "runtime/scenes/scene_quarry_320x240.png",
        "runtime/audio/amb_quarry.ogg",
        "runtime/map/pin_quarry_24.png"
    ),
    RAIL_YARD(
        "rail_yard",
        "Lowwater Rail Yard",
        "runtime/scenes/scene_rail_yard_320x240.png",
        "runtime/audio/amb_rail_yard.ogg",
        "runtime/map/pin_rail_yard_24.png"
    ),
    WOODS(
        "woods",
        "Pine Ridge Woods",
        "runtime/scenes/scene_pine_woods_320x240.png",
        "runtime/audio/amb_woods.ogg",
        "runtime/map/pin_woods_24.png"
    ),
    DAM(
        "dam",
        "Old Hydro Dam",
        "runtime/scenes/scene_old_dam_320x240.png",
        "runtime/audio/amb_dam.ogg",
        "runtime/map/pin_dam_24.png"
    );

    companion object {
        fun fromId(id: String): LocationId = entries.first { it.id == id }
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
    val sourceHint: String,
    val hungerRestore: Int = 0,
    val waterRestore: Int = 0,
    val staminaRestore: Int = 0,
    val healthRestore: Int = 0,
    val wellFedMinutes: Int = 0,
    val hydratedMinutes: Int = 0,
    val curesBruised: Boolean = false,
    val curesSoaked: Boolean = false,
    val returnsEmptyBottle: Boolean = false,
    val isEquipTool: Boolean = false,
    val equipSlot: EquipSlot? = null,
    val backpackBaseSlots: Int = 0,
    val backpackBaseWeightHalfLb: Int = 0,
    val rideSlotsBonus: Int = 0,
    val rideWeightHalfLbBonus: Int = 0,
    val blueprintForTool: ItemId? = null,
    val rarity: ItemRarity = ItemRarity.COMMON
) {
    LUMBER(
        id = "lumber",
        displayName = "Pine Planks",
        category = ItemCategory.MATERIAL,
        weightHalfLb = 4,
        maxStack = 5,
        sellPrice = 2,
        buyPrice = null,
        iconAsset = "runtime/items/item_pine_planks_32.png",
        description = "Tied pine planks for framing garage upgrades, smoking catfish, and rebuilding the county footbridge.",
        usageHint = "Build facilities, smoke catfish, or fill Market Run & bridge batches.",
        sourceHint = "Gather planks at Slate Run Quarry or chop pine trees in Pine Ridge Woods."
    ),
    SCRAP(
        id = "scrap",
        displayName = "Rusty Scrap",
        category = ItemCategory.MATERIAL,
        weightHalfLb = 2,
        maxStack = 8,
        sellPrice = 2,
        buyPrice = null,
        iconAsset = "runtime/items/item_rusty_scrap_32.png",
        description = "Rusted iron plates and bolts salvaged from old railcars, quarry bins, and dam machinery.",
        usageHint = "Build facilities, craft tools, repair Pump & Hydro Dam, or sell for $2.",
        sourceHint = "Quarry bins, Rail Yard crates, or Old Hydro Dam salvage."
    ),
    STONE(
        id = "stone",
        displayName = "Quarry Slate",
        category = ItemCategory.MATERIAL,
        weightHalfLb = 6,
        maxStack = 4,
        sellPrice = 2,
        buyPrice = null,
        iconAsset = "runtime/items/item_quarry_slate_32.png",
        description = "Heavy grey slate slabs used for shelf foundations, stove masonry, hatchet forging, and bridge piers.",
        usageHint = "Build Stash Shelves (2), Camp Stove (2), Forged Hatchet (2), and Footbridge (8).",
        sourceHint = "Mine the slate work face at Slate Run Quarry (3 lb each)."
    ),
    PUMP_BEARING(
        id = "pump_bearing",
        displayName = "Steel Bearing",
        category = ItemCategory.QUEST,
        weightHalfLb = 4,
        maxStack = 1,
        sellPrice = null,
        buyPrice = 12,
        iconAsset = "runtime/items/item_steel_bearing_32.png",
        description = "Precision steel ball bearing needed to restore the Mercer Garage Irrigation Pump.",
        usageHint = "Repair Irrigation Pump at Mercer Garage (requires Workbench first).",
        sourceHint = "Blue Boxcar at Rail Yard during Low Water, or buy at Bell's Market ($12).",
        rarity = ItemRarity.RARE
    ),
    SEED_PACKET(
        id = "seed_packet",
        displayName = "Tomato Seeds",
        category = ItemCategory.SUPPLY,
        weightHalfLb = 1,
        maxStack = 10,
        sellPrice = null,
        buyPrice = 2,
        iconAsset = "runtime/items/item_tomato_seeds_32.png",
        description = "Hardy valley tomato seeds that grow into 3 Valley Tomatoes after 2 watered dawns.",
        usageHint = "Plant in your Mercer Garage Garden Bed (10 min, 2 stamina).",
        sourceHint = "Buy at Bell's Market ($2) or occasionally forage in Pine Ridge Woods."
    ),
    RATION(
        id = "ration",
        displayName = "Canned Ration",
        category = ItemCategory.SUPPLY,
        weightHalfLb = 2,
        maxStack = 5,
        sellPrice = null,
        buyPrice = 3,
        iconAsset = "runtime/items/item_canned_ration_32.png",
        description = "Sealed red-label tin meal. Eating restores +35 Hunger, +15 Stamina, and grants Well Fed.",
        usageHint = "Quick-Eat when hungry, trade at contested crates, or help Mae during Quarry Call.",
        sourceHint = "Buy at Bell's Market ($3), trade 1 Valley Tomato, or salvage at Rail Yard.",
        hungerRestore = 35,
        staminaRestore = 15,
        wellFedMinutes = 120
    ),
    PRODUCE(
        id = "produce",
        displayName = "Valley Tomato",
        category = ItemCategory.PRODUCE,
        weightHalfLb = 2,
        maxStack = 6,
        sellPrice = 4,
        buyPrice = null,
        iconAsset = "runtime/items/item_valley_tomato_32.png",
        description = "Plump red tomatoes harvested from your Garden Bed. Eat fresh, cook Catfish Tomato Stew, or sell for $4.",
        usageHint = "Cook Catfish Tomato Stew, sell for $4, trade for Canned Ration, or eat (+20 Hunger).",
        sourceHint = "Harvest 3 Valley Tomatoes per ripe crop in your Garden Bed.",
        hungerRestore = 20,
        staminaRestore = 8
    ),
    BERRIES(
        id = "berries",
        displayName = "Wild Redberries",
        category = ItemCategory.PRODUCE,
        weightHalfLb = 1,
        maxStack = 10,
        sellPrice = 2,
        buyPrice = 2,
        iconAsset = "runtime/items/item_wild_redberries_32.png",
        description = "Sweet red mountain berry clusters foraged in Pine Ridge Woods. Light snack or stew garnish.",
        usageHint = "Eat quickly (+18 Hunger, +8 Stamina), cook Catfish Tomato Stew, or sell for $2.",
        sourceHint = "Forage in Pine Ridge Woods or buy at Bell's Market ($2).",
        hungerRestore = 18,
        staminaRestore = 8
    ),
    HERBS(
        id = "herbs",
        displayName = "Wild Yarrow",
        category = ItemCategory.SUPPLY,
        weightHalfLb = 1,
        maxStack = 10,
        sellPrice = 4,
        buyPrice = null,
        iconAsset = "runtime/items/item_wild_yarrow_32.png",
        description = "Tied white-blossom yarrow herbs used to craft Herbal Gauze and waterproof oilskin.",
        usageHint = "Craft Herbal Gauze (2 Yarrow + 1 Scrap), craft Oilskin Coat, or trade with Silas.",
        sourceHint = "Forage in Pine Ridge Woods (higher yield during Fog or Rain).",
        rarity = ItemRarity.UNCOMMON
    ),
    FISH(
        id = "fish",
        displayName = "River Catfish",
        category = ItemCategory.PRODUCE,
        weightHalfLb = 3,
        maxStack = 5,
        sellPrice = 6,
        buyPrice = null,
        iconAsset = "runtime/items/item_river_catfish_32.png",
        description = "Whiskered reservoir catfish — bites best during Rain, Dusk/Night, and at Old Hydro Dam.",
        usageHint = "Cook Smoked Catfish / Catfish Tomato Stew, fill Silas & Market jobs, or sell for $6.",
        sourceHint = "Carry Willow Fishing Rod in Pack and fish at Rail Yard or Old Hydro Dam.",
        rarity = ItemRarity.UNCOMMON
    ),
    SMOKED_FISH(
        id = "smoked_fish",
        displayName = "Smoked Catfish",
        category = ItemCategory.SUPPLY,
        weightHalfLb = 2,
        maxStack = 6,
        sellPrice = 8,
        buyPrice = null,
        iconAsset = "runtime/items/item_smoked_catfish_32.png",
        description = "Hickory-smoked whole river catfish. Restores +45 Hunger, +22 Stamina & Well Fed (2h).",
        usageHint = "Compact expedition meal for Woods and Old Dam trips, or sell for $8.",
        sourceHint = "Cook at Mercer Garage Camp Stove (1 River Catfish + 1 Pine Planks → 2 Smoked Catfish).",
        hungerRestore = 45,
        staminaRestore = 22,
        wellFedMinutes = 120,
        rarity = ItemRarity.UNCOMMON
    ),
    CAMP_STEW(
        id = "camp_stew",
        displayName = "Catfish Tomato Stew",
        category = ItemCategory.SUPPLY,
        weightHalfLb = 3,
        maxStack = 4,
        sellPrice = 14,
        buyPrice = null,
        iconAsset = "runtime/items/item_catfish_tomato_stew_32.png",
        description = "Steaming iron bowl of Valley Tomato, River Catfish, and Wild Redberries. Full survival meal.",
        usageHint = "Eat for +75 Hunger, +35 Stamina, +15 HP & 3h Well Fed, or sell for $14.",
        sourceHint = "Cook at Mercer Garage Camp Stove (1 Valley Tomato + 1 River Catfish + 1 Redberries).",
        hungerRestore = 75,
        staminaRestore = 35,
        healthRestore = 15,
        wellFedMinutes = 180,
        rarity = ItemRarity.RARE
    ),
    BANDAGE(
        id = "bandage",
        displayName = "Herbal Gauze",
        category = ItemCategory.SUPPLY,
        weightHalfLb = 1,
        maxStack = 6,
        sellPrice = 5,
        buyPrice = 6,
        iconAsset = "runtime/items/item_herbal_gauze_32.png",
        description = "Clean yarrow-infused gauze roll. Restores +30 HP and clears Bruised anywhere in 1 tap.",
        usageHint = "Use on the road from HUD or Pack to heal +30 HP and clear Bruised.",
        sourceHint = "Craft at Camp Stove/Workbench (2 Wild Yarrow + 1 Rusty Scrap) or buy at Bell's Market ($6).",
        healthRestore = 30,
        curesBruised = true,
        rarity = ItemRarity.UNCOMMON
    ),
    COPPER_WIRE(
        id = "copper_wire",
        displayName = "Copper Coil",
        category = ItemCategory.MATERIAL,
        weightHalfLb = 2,
        maxStack = 8,
        sellPrice = 5,
        buyPrice = null,
        iconAsset = "runtime/items/item_copper_coil_32.png",
        description = "Coiled insulated copper cable recovered from the Old Hydro Dam powerhouse.",
        usageHint = "Restore Old Hydro Dam (6), build Solar Lamp (2), craft Brass Oil Lantern (1).",
        sourceHint = "Salvage Old Hydro Dam turbine room or trade with Silas Boone.",
        rarity = ItemRarity.UNCOMMON
    ),
    BATTERY_CELL(
        id = "battery_cell",
        displayName = "Dry-Cell Battery",
        category = ItemCategory.MATERIAL,
        weightHalfLb = 3,
        maxStack = 6,
        sellPrice = 7,
        buyPrice = null,
        iconAsset = "runtime/items/item_dry_cell_battery_32.png",
        description = "Heavy 6V industrial dry-cell battery capable of holding a steady valley charge.",
        usageHint = "Restore Old Hydro Dam (4), build Solar Lamp (2), craft Brass Oil Lantern (1).",
        sourceHint = "Salvage Old Hydro Dam turbine room or buy from Silas Boone.",
        rarity = ItemRarity.RARE
    ),
    TURBINE_FUSE(
        id = "turbine_fuse",
        displayName = "Ceramic Fuse",
        category = ItemCategory.QUEST,
        weightHalfLb = 4,
        maxStack = 1,
        sellPrice = null,
        buyPrice = null,
        iconAsset = "runtime/items/item_ceramic_fuse_32.png",
        description = "High-amp bolted ceramic breaker fuse required to bring Old Hydro Dam turbines back online.",
        usageHint = "Contribute to Restore Hydro Power at Old Hydro Dam.",
        sourceHint = "Salvage Old Hydro Dam turbine room (guaranteed first time / Dam Surge) or buy from Silas ($18).",
        rarity = ItemRarity.EPIC
    ),
    // --- Physical Backpack Tools (Real weight & slot in Pack/Stash · Never break · Safe on Rescue!) ---
    FISHING_ROD(
        id = "fishing_rod",
        displayName = "Willow Fishing Rod",
        category = ItemCategory.GEAR,
        weightHalfLb = 3,
        maxStack = 1,
        sellPrice = 6,
        buyPrice = null,
        iconAsset = "runtime/items/item_willow_fishing_rod_32.png",
        description = "Hand-rigged willow rod & salvage reel (1.5 lb). Carry in your Pack to fish for Bluegill, Yellow Perch, and River Catfish.",
        usageHint = "Keep in Pack to fish at Lowwater Rail Yard & Old Hydro Dam. Unload to Stash when not needed.",
        sourceHint = "Learn Blueprint, then craft at Mercer Garage Workbench (2 Pine Planks, 2 Rusty Scrap, $5).",
        isEquipTool = true,
        equipSlot = EquipSlot.HAND,
        rarity = ItemRarity.RARE
    ),
    IRON_AXE(
        id = "iron_axe",
        displayName = "Forged Hatchet",
        category = ItemCategory.GEAR,
        weightHalfLb = 5,
        maxStack = 1,
        sellPrice = 10,
        buyPrice = null,
        iconAsset = "runtime/items/item_forged_hatchet_32.png",
        description = "Balanced forged hatchet (2.5 lb). Carry in Pack to save -2 stamina & gain +1 Pine Planks when chopping/mining.",
        usageHint = "Keep in Pack for Pine Ridge Woods & Quarry work. Unload to Stash to save carry weight.",
        sourceHint = "Learn Blueprint, then craft at Mercer Garage Workbench (2 Planks, 4 Scrap, 2 Slate, $10).",
        isEquipTool = true,
        equipSlot = EquipSlot.HAND,
        rarity = ItemRarity.RARE
    ),
    RAINCOAT(
        id = "raincoat",
        displayName = "Yellow Oilskin Coat",
        category = ItemCategory.GEAR,
        weightHalfLb = 2,
        maxStack = 1,
        sellPrice = 8,
        buyPrice = null,
        iconAsset = "runtime/items/item_yellow_oilskin_coat_32.png",
        description = "Waxed yellow hooded rain coat (1.0 lb). Wear in Body slot for full immunity to Soaked during Rain & High Water.",
        usageHint = "Equip in Body slot on Rain days to avoid Soaked stamina penalties.",
        sourceHint = "Learn Blueprint, then craft at Mercer Garage Workbench (3 Scrap, 2 Wild Yarrow, $10).",
        isEquipTool = true,
        equipSlot = EquipSlot.BODY,
        rarity = ItemRarity.RARE
    ),
    SNARE_TRAP(
        id = "snare_trap",
        displayName = "Wire Snare Trap",
        category = ItemCategory.GEAR,
        weightHalfLb = 2,
        maxStack = 1,
        sellPrice = 5,
        buyPrice = null,
        iconAsset = "runtime/items/item_wire_snare_trap_32.png",
        description = "Reusable stake-and-wire snare (1.0 lb). Deploy from Pack in Pine Ridge Woods; returns to Pack when collected next dawn!",
        usageHint = "Carry in Pack and tap 'Set Snare' in Pine Ridge Woods. Collect trap + catch next morning.",
        sourceHint = "Learn Blueprint, then craft at Mercer Garage Workbench (2 Scrap, 1 Pine Planks, $4).",
        isEquipTool = true,
        rarity = ItemRarity.RARE
    ),
    LANTERN(
        id = "lantern",
        displayName = "Brass Oil Lantern",
        category = ItemCategory.GEAR,
        weightHalfLb = 3,
        maxStack = 1,
        sellPrice = 9,
        buyPrice = null,
        iconAsset = "runtime/items/item_brass_oil_lantern_32.png",
        description = "Warm brass lantern (1.5 lb). Equip in Hand or carry in Pack for +1 bonus salvage & steadier voltage gauge inside Old Hydro Dam.",
        usageHint = "Equip in Hand or keep in Pack when salvaging Old Hydro Dam turbine rooms.",
        sourceHint = "Learn Blueprint, then craft at Mercer Garage Workbench (2 Scrap, 1 Copper Coil, 1 Battery, $8).",
        isEquipTool = true,
        equipSlot = EquipSlot.HAND,
        rarity = ItemRarity.RARE
    ),
    // --- Physical Equipment Blueprints (0 lb · Learn manually from Pack to unlock Workbench crafting) ---
    BP_FISHING_ROD(
        id = "bp_fishing_rod",
        displayName = "Blueprint: Willow Fishing Rod",
        category = ItemCategory.QUEST,
        weightHalfLb = 0,
        maxStack = 1,
        sellPrice = 15,
        buyPrice = null,
        iconAsset = "runtime/items/item_blueprint_32.png",
        description = "Rolled rigging schematics for a Willow Fishing Rod. Open Pack and tap 'Learn Blueprint' to unlock Workbench crafting.",
        usageHint = "Tap 'Learn Blueprint' in Pack to unlock Willow Fishing Rod crafting. Duplicates sell for $15.",
        sourceHint = "Accept Silas's intro quest, finish 2 Daily Market Jobs, or rare drop in Rail Yard crates / Woods forage.",
        blueprintForTool = FISHING_ROD,
        rarity = ItemRarity.EPIC
    ),
    BP_SNARE_TRAP(
        id = "bp_snare_trap",
        displayName = "Blueprint: Wire Snare Trap",
        category = ItemCategory.QUEST,
        weightHalfLb = 0,
        maxStack = 1,
        sellPrice = 15,
        buyPrice = null,
        iconAsset = "runtime/items/item_blueprint_32.png",
        description = "Trapper's sketch for a reusable Wire Snare Trap. Tap 'Learn Blueprint' in Pack to unlock Workbench crafting.",
        usageHint = "Tap 'Learn Blueprint' in Pack to unlock Wire Snare Trap crafting. Duplicates sell for $15.",
        sourceHint = "Finish Silas's Catfish mission (Stage 1) or rare drop when Foraging Pine Ridge Woods (boosted in Storm).",
        blueprintForTool = SNARE_TRAP,
        rarity = ItemRarity.EPIC
    ),
    BP_RAINCOAT(
        id = "bp_raincoat",
        displayName = "Blueprint: Yellow Oilskin Coat",
        category = ItemCategory.QUEST,
        weightHalfLb = 0,
        maxStack = 1,
        sellPrice = 15,
        buyPrice = null,
        iconAsset = "runtime/items/item_blueprint_32.png",
        description = "Waxed canvas tailoring pattern for a Yellow Oilskin Coat. Tap 'Learn Blueprint' in Pack to unlock Workbench crafting.",
        usageHint = "Tap 'Learn Blueprint' in Pack to unlock Yellow Oilskin Coat crafting. Duplicates sell for $15.",
        sourceHint = "Help Mae in Quarry Call, buy from Silas ($18), or rare drop at Rail Yard (boosted during Rain).",
        blueprintForTool = RAINCOAT,
        rarity = ItemRarity.EPIC
    ),
    BP_IRON_AXE(
        id = "bp_iron_axe",
        displayName = "Blueprint: Forged Hatchet",
        category = ItemCategory.QUEST,
        weightHalfLb = 0,
        maxStack = 1,
        sellPrice = 15,
        buyPrice = null,
        iconAsset = "runtime/items/item_blueprint_32.png",
        description = "Forging guide for a balanced Forged Hatchet. Tap 'Learn Blueprint' in Pack to unlock Workbench crafting.",
        usageHint = "Tap 'Learn Blueprint' in Pack to unlock Forged Hatchet crafting. Duplicates sell for $15.",
        sourceHint = "Return Eli's borrowed cart, deliver Market Run, or rare drop when Mining Quarry / Chopping Woods.",
        blueprintForTool = IRON_AXE,
        rarity = ItemRarity.EPIC
    ),
    BP_LANTERN(
        id = "bp_lantern",
        displayName = "Blueprint: Brass Oil Lantern",
        category = ItemCategory.QUEST,
        weightHalfLb = 0,
        maxStack = 1,
        sellPrice = 15,
        buyPrice = null,
        iconAsset = "runtime/items/item_blueprint_32.png",
        description = "Wiring blueprint for a Brass Oil Lantern. Tap 'Learn Blueprint' in Pack to unlock Workbench crafting.",
        usageHint = "Tap 'Learn Blueprint' in Pack to unlock Brass Oil Lantern crafting. Duplicates sell for $15.",
        sourceHint = "Honor June's share promise, finish Silas's Yarrow mission (Stage 2), or rare drop at Old Hydro Dam.",
        blueprintForTool = LANTERN,
        rarity = ItemRarity.EPIC
    ),
    // --- Valley Ecology Expansion Drops ---
    BLUEGILL(
        id = "bluegill",
        displayName = "Bluegill",
        category = ItemCategory.PRODUCE,
        weightHalfLb = 2,
        maxStack = 6,
        sellPrice = 3,
        buyPrice = null,
        iconAsset = "runtime/items/item_bluegill_32.png",
        description = "Sun-striped shallow-water panfish with an indigo gill flap. Common catch at Rail Yard piers.",
        usageHint = "Sell at Bell's Market ($3) or fill Panfish Daily Market Jobs.",
        sourceHint = "Fish at Lowwater Rail Yard (55% clear daytime) or Old Hydro Dam (30% clear/fog).",
        rarity = ItemRarity.COMMON
    ),
    YELLOW_PERCH(
        id = "yellow_perch",
        displayName = "Yellow Perch",
        category = ItemCategory.PRODUCE,
        weightHalfLb = 3,
        maxStack = 5,
        sellPrice = 11,
        buyPrice = null,
        iconAsset = "runtime/items/item_yellow_perch_32.png",
        description = "Prized rare golden-barred perch with bright orange fins — thrives at Old Hydro Dam & on PERFECT reels.",
        usageHint = "Sell high at Bell's Market ($11) or complete lucrative Yellow Perch Market Jobs ($30).",
        sourceHint = "Fish at Old Hydro Dam (30% normal / 45% PERFECT) or Rail Yard (15% normal / 35% PERFECT).",
        rarity = ItemRarity.RARE
    ),
    CHANTERELLE(
        id = "chanterelle",
        displayName = "Chanterelle",
        category = ItemCategory.PRODUCE,
        weightHalfLb = 1,
        maxStack = 8,
        sellPrice = 10,
        buyPrice = null,
        iconAsset = "runtime/items/item_chanterelle_32.png",
        description = "Rare golden trumpet mushroom growing on damp mossy pine roots. Restores +18 Hunger, +14 Stamina, +6 HP & Well Fed (1h).",
        usageHint = "Sell at Bell's Market ($10), deliver for Market Jobs ($28), or eat manually from Pack.",
        sourceHint = "Forage Pine Ridge Woods ONLY: 10% Clear (15% PERFECT), surges to 35% in Rain/Fog (55% PERFECT).",
        hungerRestore = 18,
        staminaRestore = 14,
        healthRestore = 6,
        wellFedMinutes = 60,
        rarity = ItemRarity.RARE
    ),
    SHEET_METAL(
        id = "sheet_metal",
        displayName = "Sheet Metal",
        category = ItemCategory.MATERIAL,
        weightHalfLb = 4,
        maxStack = 5,
        sellPrice = 10,
        buyPrice = null,
        iconAsset = "runtime/items/item_sheet_metal_32.png",
        description = "Clean stacked steel plating salvaged from heavy machinery. Rare industrial grade metal.",
        usageHint = "Sell for $10, fill Market Jobs ($28), or contribute to Footbridge / Hydro Dam (counts as 2× Scrap!).",
        sourceHint = "Rare bonus drop at Quarry (8–22%), Rail Yard crates/boxcar (12–50%), and Old Dam (18–40%).",
        rarity = ItemRarity.RARE
    ),
    RIVER_SAND(
        id = "river_sand",
        displayName = "River Sand",
        category = ItemCategory.MATERIAL,
        weightHalfLb = 3,
        maxStack = 8,
        sellPrice = 3,
        buyPrice = null,
        iconAsset = "runtime/items/item_river_sand_32.png",
        description = "Fine washed masonry sand sifted from Slate Run Quarry seams and Lowwater riverbeds.",
        usageHint = "Smelt into Clear Glass at Garage Smelter, sell ($3), or mix into Footbridge masonry.",
        sourceHint = "Side-drop mining Quarry Slate (35% / 50% PERFECT), fishing dredge (12–28%), or Low Water crates (20%).",
        rarity = ItemRarity.COMMON
    ),
    // --- v3.0 Survival Expansion: Smelting, Hydration, First Aid Kit, Hunting, Dishes & Player Equipment ---
    IRON_ORE(
        id = "iron_ore",
        displayName = "Iron Ore",
        category = ItemCategory.MATERIAL,
        weightHalfLb = 5,
        maxStack = 6,
        sellPrice = 4,
        buyPrice = null,
        iconAsset = "runtime/items/item_iron_ore_32.png",
        description = "Heavy slate-veined iron ore mined from deep seams at Slate Run Quarry.",
        usageHint = "Smelt 2 Iron Ore + 1 Pine Planks into 1 Iron Bar at the Garage Smelter, or sell for $4.",
        sourceHint = "Mine the Iron Ore vein directly at Slate Run Quarry.",
        rarity = ItemRarity.UNCOMMON
    ),
    IRON_BAR(
        id = "iron_bar",
        displayName = "Iron Bar",
        category = ItemCategory.MATERIAL,
        weightHalfLb = 4,
        maxStack = 8,
        sellPrice = 11,
        buyPrice = null,
        iconAsset = "runtime/items/item_iron_bar_32.png",
        description = "Solid smelted forged iron ingot for upgrading Garage stations, reinforcing Packs, and building Iron Carts.",
        usageHint = "Upgrade Stove/Workbench/Smelter/Shelves to Lv.2–3, craft Packs/Carts/Vest, or sell for $11.",
        sourceHint = "Smelt 2 Iron Ore + 1 Pine Planks (or recycle 3 Scrap at Smelter Lv.3).",
        rarity = ItemRarity.RARE
    ),
    CLEAR_GLASS(
        id = "clear_glass",
        displayName = "Clear Glass",
        category = ItemCategory.MATERIAL,
        weightHalfLb = 2,
        maxStack = 8,
        sellPrice = 7,
        buyPrice = null,
        iconAsset = "runtime/items/item_clear_glass_32.png",
        description = "Hand-blown aqua-clear glass pane smelted from washed River Sand.",
        usageHint = "Blow Empty Glass Bottles, upgrade Greenhouse Garden Lv.2–3 & Lv.3 Stations, craft First Aid Kit, or sell ($7).",
        sourceHint = "Smelt 2 River Sand + 1 Pine Planks at Mercer Garage Smelter.",
        rarity = ItemRarity.UNCOMMON
    ),
    EMPTY_GLASS_BOTTLE(
        id = "empty_glass_bottle",
        displayName = "Empty Glass Bottle",
        category = ItemCategory.MATERIAL,
        weightHalfLb = 1,
        maxStack = 8,
        sellPrice = 2,
        buyPrice = 3,
        iconAsset = "runtime/items/item_empty_glass_bottle_32.png",
        description = "Reusable corked vintage glass canteen bottle. Returns to your Pack after drinking!",
        usageHint = "Refill for free at Rain Barrel, boil Clean Water at Camp Stove, or craft Berry drinks.",
        sourceHint = "Smelt 1 Clear Glass → 2 Empty Bottles at Smelter, or buy at Bell's Market ($3).",
        rarity = ItemRarity.COMMON
    ),
    RAW_LEATHER(
        id = "raw_leather",
        displayName = "Raw Leather",
        category = ItemCategory.MATERIAL,
        weightHalfLb = 2,
        maxStack = 8,
        sellPrice = 6,
        buyPrice = null,
        iconAsset = "runtime/items/item_raw_leather_32.png",
        description = "Supple cured animal hide recovered from hunting Valley Deer (×1) and Wild Boar (×2) in Pine Ridge Woods.",
        usageHint = "Craft Hunting Bow, Leather Field Pack, Expedition Pack, and Leather Hunter Vest, or sell ($6).",
        sourceHint = "Hunt Valley Deer (×1) or Wild Boar (×2) in Pine Ridge Woods.",
        rarity = ItemRarity.UNCOMMON
    ),
    FIRST_AID_KIT(
        id = "first_aid_kit",
        displayName = "First Aid Kit",
        category = ItemCategory.SUPPLY,
        weightHalfLb = 3,
        maxStack = 3,
        sellPrice = 10,
        buyPrice = 14,
        iconAsset = "runtime/items/item_first_aid_kit_32.png",
        description = "Portable field medical kit. Restores +70 HP, +15 Stamina, and clears both Bruised and Soaked anywhere!",
        usageHint = "Use from Pack or Quick-Heal HUD during tough Woods Boar hunts or Old Hydro Dam trips.",
        sourceHint = "Buy at Bell's Market ($14) or craft at Workbench Lv.2 (2 Herbal Gauze, 1 Clean Water, 1 Clear Glass).",
        staminaRestore = 15,
        healthRestore = 70,
        curesBruised = true,
        curesSoaked = true,
        rarity = ItemRarity.RARE
    ),
    CLEAN_WATER_BOTTLE(
        id = "clean_water_bottle",
        displayName = "Clean Water Bottle",
        category = ItemCategory.SUPPLY,
        weightHalfLb = 2,
        maxStack = 6,
        sellPrice = 2,
        buyPrice = 3,
        iconAsset = "runtime/items/item_clean_water_bottle_32.png",
        description = "Sparkling boiled valley drinking water. Restores +50% Water & +8 Stamina; returns an Empty Glass Bottle!",
        usageHint = "Drink anytime to stay Hydrated, or brew Wild Berry Juice & Boar Hunter Stew.",
        sourceHint = "Refill Empty Bottle free at Rain Barrel, boil at Camp Stove, or buy at Bell's Market ($3).",
        waterRestore = 50,
        staminaRestore = 8,
        returnsEmptyBottle = true,
        rarity = ItemRarity.COMMON
    ),
    WILD_BERRY_JUICE(
        id = "wild_berry_juice",
        displayName = "Wild Berry Juice",
        category = ItemCategory.SUPPLY,
        weightHalfLb = 2,
        maxStack = 6,
        sellPrice = 8,
        buyPrice = null,
        iconAsset = "runtime/items/item_wild_berry_juice_32.png",
        description = "Sweet pressed valley redberry juice. Restores +65% Water, +15% Hunger, +18⚡ & Hydrated (2h). Returns Empty Bottle.",
        usageHint = "Drink on the road for stamina & hydration, or sell at Market for $8.",
        sourceHint = "Brew at Camp Stove Lv.1 (2 Wild Redberries + 1 Clean Water Bottle).",
        hungerRestore = 15,
        waterRestore = 65,
        staminaRestore = 18,
        hydratedMinutes = 120,
        returnsEmptyBottle = true,
        rarity = ItemRarity.UNCOMMON
    ),
    BERRY_HERBAL_TONIC(
        id = "berry_herbal_tonic",
        displayName = "Berry Herbal Tonic",
        category = ItemCategory.SUPPLY,
        weightHalfLb = 2,
        maxStack = 5,
        sellPrice = 13,
        buyPrice = null,
        iconAsset = "runtime/items/item_berry_herbal_tonic_32.png",
        description = "Warm spiced redberry-yarrow elixir. Restores +80% Water, +28⚡, +20 HP, clears Soaked & Hydrated (3h). Returns Empty Bottle.",
        usageHint = "Premier expedition drink for Rainy Woods & Old Dam runs, or sell for $13.",
        sourceHint = "Brew at Camp Stove Lv.2 (2 Wild Redberries + 1 Wild Yarrow + 1 Clean Water Bottle).",
        waterRestore = 80,
        staminaRestore = 28,
        healthRestore = 20,
        hydratedMinutes = 180,
        curesSoaked = true,
        returnsEmptyBottle = true,
        rarity = ItemRarity.RARE
    ),
    RAW_VENISON(
        id = "raw_venison",
        displayName = "Raw Venison",
        category = ItemCategory.PRODUCE,
        weightHalfLb = 3,
        maxStack = 5,
        sellPrice = 6,
        buyPrice = null,
        iconAsset = "runtime/items/item_raw_venison_32.png",
        description = "Lean tender deer venison hunted in Pine Ridge Woods.",
        usageHint = "Cook Roasted Venison (Lv.1) or Chanterelle Venison Skillet (Lv.3), or sell for $6.",
        sourceHint = "Hunt Valley Deer in Pine Ridge Woods with a Hunting Bow.",
        rarity = ItemRarity.UNCOMMON
    ),
    RAW_BOAR_MEAT(
        id = "raw_boar_meat",
        displayName = "Raw Boar Meat",
        category = ItemCategory.PRODUCE,
        weightHalfLb = 4,
        maxStack = 5,
        sellPrice = 8,
        buyPrice = null,
        iconAsset = "runtime/items/item_raw_boar_meat_32.png",
        description = "Rich hearty wild boar chop prized by valley hunters.",
        usageHint = "Smoke into Boar Jerky (Lv.1), simmer Boar Hunter Stew (Lv.2), or sell for $8.",
        sourceHint = "Hunt Wild Boar in Pine Ridge Woods with a Hunting Bow (watch for charges!).",
        rarity = ItemRarity.RARE
    ),
    ROASTED_VENISON(
        id = "roasted_venison",
        displayName = "Roasted Venison",
        category = ItemCategory.SUPPLY,
        weightHalfLb = 2,
        maxStack = 6,
        sellPrice = 10,
        buyPrice = null,
        iconAsset = "runtime/items/item_roasted_venison_32.png",
        description = "Seared herb-crusted venison steak. Restores +55% Hunger, +25⚡ & Well Fed (2h).",
        usageHint = "High-energy field meal or sell at Bell's Market for $10.",
        sourceHint = "Cook at Camp Stove Lv.1 (1 Raw Venison + 1 Pine Planks).",
        hungerRestore = 55,
        staminaRestore = 25,
        wellFedMinutes = 120,
        rarity = ItemRarity.UNCOMMON
    ),
    SMOKED_BOAR_JERKY(
        id = "smoked_boar_jerky",
        displayName = "Smoked Boar Jerky",
        category = ItemCategory.SUPPLY,
        weightHalfLb = 2,
        maxStack = 8,
        sellPrice = 9,
        buyPrice = null,
        iconAsset = "runtime/items/item_smoked_boar_jerky_32.png",
        description = "Savory hickory-cured boar jerky strips. Compact stackable travel food (+45% Hunger, +20⚡).",
        usageHint = "Light stackable expedition ration (×8/slot) or sell for $9.",
        sourceHint = "Smoke at Camp Stove Lv.1 (1 Raw Boar Meat + 1 Pine Planks → ×2 Jerky).",
        hungerRestore = 45,
        staminaRestore = 20,
        rarity = ItemRarity.UNCOMMON
    ),
    BOAR_HUNTER_STEW(
        id = "boar_hunter_stew",
        displayName = "Boar Hunter Stew",
        category = ItemCategory.SUPPLY,
        weightHalfLb = 3,
        maxStack = 4,
        sellPrice = 18,
        buyPrice = null,
        iconAsset = "runtime/items/item_boar_hunter_stew_32.png",
        description = "Hearty iron bowl of wild boar & valley tomato stew. Restores +85% Hunger, +25% Water, +40⚡, +25 HP & Well Fed (3h).",
        usageHint = "Full-recovery meal that also hydrates, or sell for $18.",
        sourceHint = "Cook at Camp Stove Lv.2 (1 Raw Boar Meat + 1 Valley Tomato + 1 Clean Water Bottle).",
        hungerRestore = 85,
        waterRestore = 25,
        staminaRestore = 40,
        healthRestore = 25,
        wellFedMinutes = 180,
        rarity = ItemRarity.RARE
    ),
    CHANTERELLE_VENISON_SKILLET(
        id = "chanterelle_venison_skillet",
        displayName = "Chanterelle Venison Skillet",
        category = ItemCategory.SUPPLY,
        weightHalfLb = 3,
        maxStack = 4,
        sellPrice = 22,
        buyPrice = null,
        iconAsset = "runtime/items/item_chanterelle_venison_skillet_32.png",
        description = "Gourmet cast-iron venison & golden chanterelle skillet. Restores +80% Hunger, +45⚡, +30 HP & Well Fed (4h).",
        usageHint = "Top-tier culinary feast for long expeditions or lucrative Market sale ($22).",
        sourceHint = "Cook at Camp Stove Lv.3 (1 Raw Venison + 1 Chanterelle + 1 Wild Yarrow).",
        hungerRestore = 80,
        staminaRestore = 45,
        healthRestore = 30,
        wellFedMinutes = 240,
        rarity = ItemRarity.EPIC
    ),
    GRILLED_BLUEGILL(
        id = "grilled_bluegill",
        displayName = "Grilled Bluegill",
        category = ItemCategory.SUPPLY,
        weightHalfLb = 2,
        maxStack = 6,
        sellPrice = 7,
        buyPrice = null,
        iconAsset = "runtime/items/item_grilled_bluegill_32.png",
        description = "Crispy campfire-skewered bluegill panfish. Restores +38% Hunger & +18⚡.",
        usageHint = "Affordable everyday cooked fish meal or sell for $7.",
        sourceHint = "Cook at Camp Stove Lv.1 (2 Bluegill + 1 Pine Planks → ×2 Grilled Bluegill).",
        hungerRestore = 38,
        staminaRestore = 18,
        rarity = ItemRarity.COMMON
    ),
    GOLDEN_PERCH_FILLET(
        id = "golden_perch_fillet",
        displayName = "Golden Perch Fillet",
        category = ItemCategory.SUPPLY,
        weightHalfLb = 2,
        maxStack = 5,
        sellPrice = 19,
        buyPrice = null,
        iconAsset = "runtime/items/item_golden_perch_fillet_32.png",
        description = "Pan-seared golden yellow perch fillet with valley tomato & yarrow. Restores +70% Hunger, +38⚡, +20 HP & Well Fed (3h).",
        usageHint = "Turns prized Yellow Perch into a high-value gourmet dish ($19) or elite recovery meal.",
        sourceHint = "Cook at Camp Stove Lv.2 (1 Yellow Perch + 1 Wild Yarrow + 1 Valley Tomato).",
        hungerRestore = 70,
        staminaRestore = 38,
        healthRestore = 20,
        wellFedMinutes = 180,
        rarity = ItemRarity.RARE
    ),
    // --- Player Equipment Slots: Backpack, Ride, Hand, Body ---
    CANVAS_DAYPACK(
        id = "canvas_daypack",
        displayName = "Canvas Daypack",
        category = ItemCategory.GEAR,
        weightHalfLb = 2,
        maxStack = 1,
        sellPrice = null,
        buyPrice = null,
        iconAsset = "runtime/items/item_canvas_daypack_32.png",
        description = "Starter olive-canvas daypack equipped in your Backpack slot (8 base slots, 16 lb base weight).",
        usageHint = "Equip in Backpack slot. Upgrade to Leather Field Pack or Expedition Pack at Workbench Lv.2–3.",
        sourceHint = "Starter backpack equipped from Day 1.",
        isEquipTool = true,
        equipSlot = EquipSlot.BACKPACK,
        backpackBaseSlots = 8,
        backpackBaseWeightHalfLb = 32,
        rarity = ItemRarity.COMMON
    ),
    LEATHER_FIELD_PACK(
        id = "leather_field_pack",
        displayName = "Leather Field Pack",
        category = ItemCategory.GEAR,
        weightHalfLb = 3,
        maxStack = 1,
        sellPrice = 16,
        buyPrice = null,
        iconAsset = "runtime/items/item_leather_field_pack_32.png",
        description = "Stitched leather & iron-buckled backpack. Must be equipped in Backpack slot for 12 base slots & 22 lb capacity!",
        usageHint = "Equip in Backpack slot (Pack tab) for +4 slots & +6 lb over Canvas Daypack.",
        sourceHint = "Craft at Workbench Lv.2 (3 Raw Leather, 2 Iron Bar, 1 Pine Planks, $12).",
        isEquipTool = true,
        equipSlot = EquipSlot.BACKPACK,
        backpackBaseSlots = 12,
        backpackBaseWeightHalfLb = 44,
        rarity = ItemRarity.RARE
    ),
    EXPEDITION_PACK(
        id = "expedition_pack",
        displayName = "Expedition Pack",
        category = ItemCategory.GEAR,
        weightHalfLb = 4,
        maxStack = 1,
        sellPrice = 28,
        buyPrice = null,
        iconAsset = "runtime/items/item_expedition_pack_32.png",
        description = "Heavy steel-frame leather expedition pack. Equip in Backpack slot for a massive 16 base slots & 30 lb capacity!",
        usageHint = "Equip in Backpack slot (Pack tab) for maximum carry space.",
        sourceHint = "Craft at Workbench Lv.3 (4 Raw Leather, 3 Iron Bar, 2 Copper Coil, $22).",
        isEquipTool = true,
        equipSlot = EquipSlot.BACKPACK,
        backpackBaseSlots = 16,
        backpackBaseWeightHalfLb = 60,
        rarity = ItemRarity.EPIC
    ),
    WOODEN_HAND_CART(
        id = "wooden_hand_cart",
        displayName = "Wooden Hand Cart",
        category = ItemCategory.GEAR,
        weightHalfLb = 6,
        maxStack = 1,
        sellPrice = 14,
        buyPrice = null,
        iconAsset = "runtime/items/item_wooden_hand_cart_32.png",
        description = "Two-wheeled timber push cart. Must be equipped in the Ride slot (+8 lb weight & +4 Pack slots) — inactive if left in Pack!",
        usageHint = "Equip in Ride slot (Pack tab) to haul heavy Quarry stone & Iron Ore effortlessly.",
        sourceHint = "Craft at Workbench Lv.2 (4 Pine Planks, 2 Iron Bar, 2 Rusty Scrap, $14).",
        isEquipTool = true,
        equipSlot = EquipSlot.RIDE,
        rideSlotsBonus = 4,
        rideWeightHalfLbBonus = 16,
        rarity = ItemRarity.RARE
    ),
    IRON_CARGO_CART(
        id = "iron_cargo_cart",
        displayName = "Iron Cargo Cart",
        category = ItemCategory.GEAR,
        weightHalfLb = 8,
        maxStack = 1,
        sellPrice = 26,
        buyPrice = null,
        iconAsset = "runtime/items/item_iron_cargo_cart_32.png",
        description = "Forged iron-and-oak heavy cargo cart. Equip in Ride slot for +14 lb carry capacity & +6 extra Pack slots!",
        usageHint = "Equip in Ride slot (Pack tab) for peak valley hauling capacity.",
        sourceHint = "Craft at Workbench Lv.3 (4 Iron Bar, 3 Pine Planks, 1 Steel Bearing, $24).",
        isEquipTool = true,
        equipSlot = EquipSlot.RIDE,
        rideSlotsBonus = 6,
        rideWeightHalfLbBonus = 28,
        rarity = ItemRarity.EPIC
    ),
    HUNTING_BOW(
        id = "hunting_bow",
        displayName = "Hunting Bow",
        category = ItemCategory.GEAR,
        weightHalfLb = 3,
        maxStack = 1,
        sellPrice = 9,
        buyPrice = null,
        iconAsset = "runtime/items/item_hunting_bow_32.png",
        description = "Yew-wood recurve bow & arrows (1.5 lb). Equip in Hand (or carry in Pack) to hunt Valley Deer & Wild Boar in Pine Ridge Woods!",
        usageHint = "Required to Hunt in Pine Ridge Woods for Raw Venison, Boar Meat & Raw Leather.",
        sourceHint = "Craft at Workbench Lv.1 (2 Pine Planks, 2 Rusty Scrap, 1 Wild Yarrow, $6).",
        isEquipTool = true,
        equipSlot = EquipSlot.HAND,
        rarity = ItemRarity.RARE
    ),
    LEATHER_HUNTER_VEST(
        id = "leather_hunter_vest",
        displayName = "Leather Hunter Vest",
        category = ItemCategory.GEAR,
        weightHalfLb = 3,
        maxStack = 1,
        sellPrice = 14,
        buyPrice = null,
        iconAsset = "runtime/items/item_leather_hunter_vest_32.png",
        description = "Padded cured-leather hunter vest (1.5 lb). Wear in Body slot to cut Wild Boar & combat damage in half (-50%)!",
        usageHint = "Equip in Body slot before hunting Wild Boar or entering Rail Yard disputes.",
        sourceHint = "Craft at Workbench Lv.3 (4 Raw Leather, 2 Iron Bar, 2 Wild Yarrow, $16).",
        isEquipTool = true,
        equipSlot = EquipSlot.BODY,
        rarity = ItemRarity.RARE
    );

    val isEdible: Boolean get() = hungerRestore > 0 && waterRestore < 50
    val isDrinkable: Boolean get() = waterRestore >= 50
    val isMedical: Boolean get() = !isEdible && !isDrinkable && (healthRestore > 0 || curesBruised)
    val isBlueprint: Boolean get() = blueprintForTool != null

    companion object {
        fun fromId(id: String): ItemId = entries.first { it.id == id }
        fun blueprintFor(tool: ItemId): ItemId? = entries.firstOrNull { it.blueprintForTool == tool }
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
    val maxLevel: Int = 1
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
        effectSummary = "Expands Mercer Garage Stash capacity (Lv.1: 80 → Lv.2: 120 → Lv.3: 180).",
        propAsset = "runtime/facilities/prop_stash_shelves_64x48.png",
        maxLevel = 3
    ),
    FIELD_CART(
        id = "field_cart",
        displayName = "Field Cart",
        materials = mapOf(ItemId.SCRAP to 4, ItemId.LUMBER to 2),
        cashCost = 15,
        baseMinutes = 45,
        effectSummary = "Adds 6 lb carry weight and 4 backpack slots permanently.",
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
        materials = mapOf(ItemId.LUMBER to 12, ItemId.STONE to 8, ItemId.SCRAP to 6),
        cashCost = 35,
        baseMinutes = 120,
        effectSummary = "Opens the 15-minute Market to Rail Yard shortcut permanently.",
        propAsset = "runtime/facilities/prop_footbridge_64x48.png"
    ),
    HYDRO_DAM(
        id = "hydro_dam",
        displayName = "Hydro Dam Power",
        materials = mapOf(
            ItemId.TURBINE_FUSE to 1,
            ItemId.COPPER_WIRE to 6,
            ItemId.BATTERY_CELL to 4,
            ItemId.SCRAP to 8
        ),
        cashCost = 40,
        baseMinutes = 120,
        effectSummary = "Restores valley electricity, lights Old Hydro Dam, and cuts Garage build times.",
        propAsset = "runtime/scenes/scene_old_dam_powered_320x240.png"
    );

    companion object {
        fun fromId(id: String): FacilityId = entries.first { it.id == id }
    }
}

enum class CookRecipeId(
    val id: String,
    val outputItem: ItemId,
    val outputQty: Int,
    val ingredients: Map<ItemId, Int>,
    val minutes: Int,
    val requiresStove: Boolean = true,
    val requiredStoveLevel: Int = 1
) {
    CAMP_STEW(
        id = "cook_camp_stew",
        outputItem = ItemId.CAMP_STEW,
        outputQty = 1,
        ingredients = mapOf(ItemId.PRODUCE to 1, ItemId.FISH to 1, ItemId.BERRIES to 1),
        minutes = 15,
        requiresStove = true,
        requiredStoveLevel = 1
    ),
    SMOKED_FISH(
        id = "cook_smoked_fish",
        outputItem = ItemId.SMOKED_FISH,
        outputQty = 2,
        ingredients = mapOf(ItemId.FISH to 1, ItemId.LUMBER to 1),
        minutes = 15,
        requiresStove = true,
        requiredStoveLevel = 1
    ),
    GRILLED_BLUEGILL(
        id = "cook_grilled_bluegill",
        outputItem = ItemId.GRILLED_BLUEGILL,
        outputQty = 2,
        ingredients = mapOf(ItemId.BLUEGILL to 2, ItemId.LUMBER to 1),
        minutes = 12,
        requiresStove = true,
        requiredStoveLevel = 1
    ),
    BOILED_WATER(
        id = "cook_boiled_water",
        outputItem = ItemId.CLEAN_WATER_BOTTLE,
        outputQty = 1,
        ingredients = mapOf(ItemId.EMPTY_GLASS_BOTTLE to 1),
        minutes = 10,
        requiresStove = true,
        requiredStoveLevel = 1
    ),
    WILD_BERRY_JUICE(
        id = "cook_berry_juice",
        outputItem = ItemId.WILD_BERRY_JUICE,
        outputQty = 1,
        ingredients = mapOf(ItemId.BERRIES to 2, ItemId.CLEAN_WATER_BOTTLE to 1),
        minutes = 10,
        requiresStove = true,
        requiredStoveLevel = 1
    ),
    ROASTED_VENISON(
        id = "cook_roasted_venison",
        outputItem = ItemId.ROASTED_VENISON,
        outputQty = 1,
        ingredients = mapOf(ItemId.RAW_VENISON to 1, ItemId.LUMBER to 1),
        minutes = 15,
        requiresStove = true,
        requiredStoveLevel = 1
    ),
    SMOKED_BOAR_JERKY(
        id = "cook_boar_jerky",
        outputItem = ItemId.SMOKED_BOAR_JERKY,
        outputQty = 2,
        ingredients = mapOf(ItemId.RAW_BOAR_MEAT to 1, ItemId.LUMBER to 1),
        minutes = 15,
        requiresStove = true,
        requiredStoveLevel = 1
    ),
    FIELD_BANDAGE(
        id = "craft_bandage",
        outputItem = ItemId.BANDAGE,
        outputQty = 1,
        ingredients = mapOf(ItemId.HERBS to 2, ItemId.SCRAP to 1),
        minutes = 10,
        requiresStove = false,
        requiredStoveLevel = 1
    ),
    GOLDEN_PERCH_FILLET(
        id = "cook_golden_perch",
        outputItem = ItemId.GOLDEN_PERCH_FILLET,
        outputQty = 1,
        ingredients = mapOf(ItemId.YELLOW_PERCH to 1, ItemId.HERBS to 1, ItemId.PRODUCE to 1),
        minutes = 18,
        requiresStove = true,
        requiredStoveLevel = 2
    ),
    BOAR_HUNTER_STEW(
        id = "cook_boar_stew",
        outputItem = ItemId.BOAR_HUNTER_STEW,
        outputQty = 1,
        ingredients = mapOf(ItemId.RAW_BOAR_MEAT to 1, ItemId.PRODUCE to 1, ItemId.CLEAN_WATER_BOTTLE to 1),
        minutes = 20,
        requiresStove = true,
        requiredStoveLevel = 2
    ),
    BERRY_HERBAL_TONIC(
        id = "cook_berry_tonic",
        outputItem = ItemId.BERRY_HERBAL_TONIC,
        outputQty = 1,
        ingredients = mapOf(ItemId.BERRIES to 2, ItemId.HERBS to 1, ItemId.CLEAN_WATER_BOTTLE to 1),
        minutes = 15,
        requiresStove = true,
        requiredStoveLevel = 2
    ),
    CHANTERELLE_VENISON_SKILLET(
        id = "cook_chanterelle_skillet",
        outputItem = ItemId.CHANTERELLE_VENISON_SKILLET,
        outputQty = 1,
        ingredients = mapOf(ItemId.RAW_VENISON to 1, ItemId.CHANTERELLE to 1, ItemId.HERBS to 1),
        minutes = 20,
        requiresStove = true,
        requiredStoveLevel = 3
    );
}

enum class SmeltRecipeId(
    val id: String,
    val outputItem: ItemId,
    val outputQty: Int,
    val ingredients: Map<ItemId, Int>,
    val minutes: Int,
    val requiredSmelterLevel: Int = 1
) {
    IRON_BAR(
        id = "smelt_iron_bar",
        outputItem = ItemId.IRON_BAR,
        outputQty = 1,
        ingredients = mapOf(ItemId.IRON_ORE to 2, ItemId.LUMBER to 1),
        minutes = 20,
        requiredSmelterLevel = 1
    ),
    CLEAR_GLASS(
        id = "smelt_clear_glass",
        outputItem = ItemId.CLEAR_GLASS,
        outputQty = 1,
        ingredients = mapOf(ItemId.RIVER_SAND to 2, ItemId.LUMBER to 1),
        minutes = 15,
        requiredSmelterLevel = 1
    ),
    GLASS_BOTTLES(
        id = "smelt_glass_bottles",
        outputItem = ItemId.EMPTY_GLASS_BOTTLE,
        outputQty = 2,
        ingredients = mapOf(ItemId.CLEAR_GLASS to 1),
        minutes = 10,
        requiredSmelterLevel = 1
    ),
    RECYCLE_SCRAP_IRON(
        id = "smelt_recycle_scrap",
        outputItem = ItemId.IRON_BAR,
        outputQty = 1,
        ingredients = mapOf(ItemId.SCRAP to 3, ItemId.LUMBER to 1),
        minutes = 20,
        requiredSmelterLevel = 3
    );
}

enum class WorkbenchGearRecipe(
    val id: String,
    val outputItem: ItemId,
    val materials: Map<ItemId, Int>,
    val cashCost: Int,
    val minutes: Int,
    val requiredBenchLevel: Int = 1
) {
    HUNTING_BOW(
        id = "wb_hunting_bow",
        outputItem = ItemId.HUNTING_BOW,
        materials = mapOf(ItemId.LUMBER to 2, ItemId.SCRAP to 2, ItemId.HERBS to 1),
        cashCost = 6,
        minutes = 20,
        requiredBenchLevel = 1
    ),
    LEATHER_FIELD_PACK(
        id = "wb_leather_pack",
        outputItem = ItemId.LEATHER_FIELD_PACK,
        materials = mapOf(ItemId.RAW_LEATHER to 3, ItemId.IRON_BAR to 2, ItemId.LUMBER to 1),
        cashCost = 12,
        minutes = 25,
        requiredBenchLevel = 2
    ),
    WOODEN_HAND_CART(
        id = "wb_wooden_cart",
        outputItem = ItemId.WOODEN_HAND_CART,
        materials = mapOf(ItemId.LUMBER to 4, ItemId.IRON_BAR to 2, ItemId.SCRAP to 2),
        cashCost = 14,
        minutes = 30,
        requiredBenchLevel = 2
    ),
    FIRST_AID_KIT(
        id = "wb_first_aid_kit",
        outputItem = ItemId.FIRST_AID_KIT,
        materials = mapOf(ItemId.BANDAGE to 2, ItemId.CLEAN_WATER_BOTTLE to 1, ItemId.CLEAR_GLASS to 1),
        cashCost = 4,
        minutes = 15,
        requiredBenchLevel = 2
    ),
    EXPEDITION_PACK(
        id = "wb_expedition_pack",
        outputItem = ItemId.EXPEDITION_PACK,
        materials = mapOf(ItemId.RAW_LEATHER to 4, ItemId.IRON_BAR to 3, ItemId.COPPER_WIRE to 2),
        cashCost = 22,
        minutes = 35,
        requiredBenchLevel = 3
    ),
    IRON_CARGO_CART(
        id = "wb_iron_cart",
        outputItem = ItemId.IRON_CARGO_CART,
        materials = mapOf(ItemId.IRON_BAR to 4, ItemId.LUMBER to 3, ItemId.PUMP_BEARING to 1),
        cashCost = 24,
        minutes = 40,
        requiredBenchLevel = 3
    ),
    LEATHER_HUNTER_VEST(
        id = "wb_hunter_vest",
        outputItem = ItemId.LEATHER_HUNTER_VEST,
        materials = mapOf(ItemId.RAW_LEATHER to 4, ItemId.IRON_BAR to 2, ItemId.HERBS to 2),
        cashCost = 16,
        minutes = 30,
        requiredBenchLevel = 3
    );
}

data class FacilityUpgradeSpec(
    val targetLevel: Int,
    val materials: Map<ItemId, Int>,
    val cashCost: Int,
    val minutes: Int,
    val summaryEn: String,
    val summaryId: String
)

enum class CraftToolRecipe(
    val tool: ItemId,
    val blueprintItem: ItemId,
    val materials: Map<ItemId, Int>,
    val cashCost: Int,
    val minutes: Int
) {
    FISHING_ROD(ItemId.FISHING_ROD, ItemId.BP_FISHING_ROD, mapOf(ItemId.LUMBER to 2, ItemId.SCRAP to 2), 5, 20),
    SNARE_TRAP(ItemId.SNARE_TRAP, ItemId.BP_SNARE_TRAP, mapOf(ItemId.SCRAP to 2, ItemId.LUMBER to 1), 4, 15),
    RAINCOAT(ItemId.RAINCOAT, ItemId.BP_RAINCOAT, mapOf(ItemId.SCRAP to 3, ItemId.HERBS to 2), 10, 25),
    IRON_AXE(ItemId.IRON_AXE, ItemId.BP_IRON_AXE, mapOf(ItemId.LUMBER to 2, ItemId.SCRAP to 4, ItemId.STONE to 2), 10, 30),
    LANTERN(ItemId.LANTERN, ItemId.BP_LANTERN, mapOf(ItemId.SCRAP to 2, ItemId.COPPER_WIRE to 1, ItemId.BATTERY_CELL to 1), 8, 25);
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
        const val MAX_LEVEL = 6
        const val XP_PER_LEVEL = 100
        const val MAX_SKILL_RANK = 3
        const val MIN_TRUST = -2
        const val MAX_TRUST = 2
    }
}
