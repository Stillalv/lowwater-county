package com.lowwatercounty.game.sim

/**
 * Immutable read-only metadata definitions populated at build time by [GeneratedContentCatalog]
 * from JSON files under `app/src/main/content/`. Never modified at runtime.
 */
data class ItemDefinition(
    val id: String,
    val enumName: String,
    val rngOrdinal: Int,
    val displayName: String,
    val category: ItemCategory,
    val rarity: ItemRarity,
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
    val blueprintForToolId: String? = null
) {
    val isEdible: Boolean get() = hungerRestore > 0 && waterRestore < 50
    val isDrinkable: Boolean get() = waterRestore >= 50
    val isMedical: Boolean get() = !isEdible && !isDrinkable && (healthRestore > 0 || curesBruised)
    val isBlueprint: Boolean get() = blueprintForToolId != null
}

data class IngredientAmount(
    val itemId: String,
    val qty: Int
)

data class CookRecipeDefinition(
    val id: String,
    val enumName: String,
    val rngOrdinal: Int,
    val outputItemId: String,
    val outputQty: Int,
    val ingredients: List<IngredientAmount>,
    val minutes: Int,
    val requiresStove: Boolean,
    val requiredStoveLevel: Int
)

data class SmeltRecipeDefinition(
    val id: String,
    val enumName: String,
    val rngOrdinal: Int,
    val outputItemId: String,
    val outputQty: Int,
    val ingredients: List<IngredientAmount>,
    val minutes: Int,
    val requiredSmelterLevel: Int
)

data class WorkbenchGearRecipeDefinition(
    val id: String,
    val enumName: String,
    val rngOrdinal: Int,
    val outputItemId: String,
    val ingredients: List<IngredientAmount>,
    val cashCost: Int,
    val minutes: Int,
    val requiredBenchLevel: Int
)

data class CraftToolRecipeDefinition(
    val id: String,
    val enumName: String,
    val rngOrdinal: Int,
    val toolItemId: String,
    val blueprintItemId: String,
    val ingredients: List<IngredientAmount>,
    val cashCost: Int,
    val minutes: Int
)

data class LootTableEntryDefinition(
    val id: String,
    val weight: Int,
    val items: List<IngredientAmount>,
    val cash: Int,
    val spotScore: Int,
    val clueKey: String,
    val clueEn: String,
    val clueId: String
)

data class LootTableDefinition(
    val id: String,
    val description: String,
    val entries: List<LootTableEntryDefinition>
) {
    /**
     * Pure deterministic entry selector for a roll in 0 until totalWeight (0..99 for 100-weight tables).
     */
    fun selectEntry(roll: Int): LootTableEntryDefinition {
        val total = entries.sumOf { it.weight }
        require(roll in 0 until total) { "Roll $roll out of range 0..${total - 1} for loot table '$id'" }
        var cursor = 0
        for (entry in entries) {
            cursor += entry.weight
            if (roll < cursor) return entry
        }
        return entries.last()
    }
}

/**
 * Public read-only facade over [GeneratedContentCatalog] for runtime simulation & tests.
 */
object ContentCatalog {
    const val RAIL_YARD_ORDINARY_SPOT_TABLE_ID = "rail_yard_ordinary_spot"

    val formatVersion: Int get() = GeneratedContentCatalog.FORMAT_VERSION
    val contentVersion: String get() = GeneratedContentCatalog.CONTENT_VERSION
    val itemAliases: Map<String, String> get() = GeneratedContentCatalog.itemAliases

    val items: List<ItemDefinition> get() = GeneratedContentCatalog.items
    val itemsById: Map<String, ItemDefinition> get() = GeneratedContentCatalog.itemsById
    val cookRecipes: List<CookRecipeDefinition> get() = GeneratedContentCatalog.cookRecipes
    val smeltRecipes: List<SmeltRecipeDefinition> get() = GeneratedContentCatalog.smeltRecipes
    val workbenchGearRecipes: List<WorkbenchGearRecipeDefinition> get() = GeneratedContentCatalog.workbenchGearRecipes
    val craftToolRecipes: List<CraftToolRecipeDefinition> get() = GeneratedContentCatalog.craftToolRecipes
    val lootTablesById: Map<String, LootTableDefinition> get() = GeneratedContentCatalog.lootTablesById

    val railYardOrdinarySpotTable: LootTableDefinition
        get() = lootTablesById.getValue(RAIL_YARD_ORDINARY_SPOT_TABLE_ID)

    fun resolveItemId(rawId: String): String = GeneratedContentCatalog.resolveItemId(rawId)
}
