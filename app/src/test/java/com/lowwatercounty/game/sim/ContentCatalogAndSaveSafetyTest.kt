package com.lowwatercounty.game.sim

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.lowwatercounty.game.data.SaveLoadResult
import com.lowwatercounty.game.data.SaveRepository
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ContentCatalogAndSaveSafetyTest {

    private fun loadBaselineFixture(): JSONObject {
        val stream = javaClass.classLoader!!.getResourceAsStream("content_baseline_b516743.json")
            ?: error("Missing content_baseline_b516743.json test resource")
        return JSONObject(stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
    }

    @Test
    fun metadataParityAgainstPreMigrationBaselineFixture() {
        val baseline = loadBaselineFixture()
        val expectedItems = baseline.getJSONArray("items")
        assertEquals(expectedItems.length(), ItemId.entries.size)
        assertEquals(expectedItems.length(), ContentCatalog.items.size)

        for (i in 0 until expectedItems.length()) {
            val exp = expectedItems.getJSONObject(i)
            val item = ItemId.entries[i]
            val id = exp.getString("id")
            assertEquals("Enum order mismatch at index $i", exp.getString("enumName"), item.name)
            assertEquals("ID mismatch for ${item.name}", id, item.id)
            assertEquals("fromId lookup failed for $id", item, ItemId.fromId(id))
            assertEquals("rngOrdinal mismatch for $id", exp.getInt("rngOrdinal"), item.rngOrdinal)
            assertEquals("displayName mismatch for $id", exp.getString("displayName"), item.displayName)
            assertEquals("category mismatch for $id", exp.getString("category"), item.category.name)
            assertEquals("rarity mismatch for $id", exp.getString("rarity"), item.rarity.name)
            assertEquals("weightHalfLb mismatch for $id", exp.getInt("weightHalfLb"), item.weightHalfLb)
            assertEquals("maxStack mismatch for $id", exp.getInt("maxStack"), item.maxStack)
            assertEquals(
                "sellPrice mismatch for $id",
                if (exp.isNull("sellPrice")) null else exp.getInt("sellPrice"),
                item.sellPrice
            )
            assertEquals(
                "buyPrice mismatch for $id",
                if (exp.isNull("buyPrice")) null else exp.getInt("buyPrice"),
                item.buyPrice
            )
            assertEquals("iconAsset mismatch for $id", exp.getString("iconAsset"), item.iconAsset)
            assertEquals("description mismatch for $id", exp.getString("description"), item.description)
            assertEquals("usageHint mismatch for $id", exp.getString("usageHint"), item.usageHint)
            assertEquals("sourceHint mismatch for $id", exp.getString("sourceHint"), item.sourceHint)
            assertEquals("hungerRestore mismatch for $id", exp.getInt("hungerRestore"), item.hungerRestore)
            assertEquals("waterRestore mismatch for $id", exp.getInt("waterRestore"), item.waterRestore)
            assertEquals("staminaRestore mismatch for $id", exp.getInt("staminaRestore"), item.staminaRestore)
            assertEquals("healthRestore mismatch for $id", exp.getInt("healthRestore"), item.healthRestore)
            assertEquals("wellFedMinutes mismatch for $id", exp.getInt("wellFedMinutes"), item.wellFedMinutes)
            assertEquals("hydratedMinutes mismatch for $id", exp.getInt("hydratedMinutes"), item.hydratedMinutes)
            assertEquals("curesBruised mismatch for $id", exp.getBoolean("curesBruised"), item.curesBruised)
            assertEquals("curesSoaked mismatch for $id", exp.getBoolean("curesSoaked"), item.curesSoaked)
            assertEquals("returnsEmptyBottle mismatch for $id", exp.getBoolean("returnsEmptyBottle"), item.returnsEmptyBottle)
            assertEquals("isEquipTool mismatch for $id", exp.getBoolean("isEquipTool"), item.isEquipTool)
            assertEquals(
                "equipSlot mismatch for $id",
                if (exp.isNull("equipSlot")) null else exp.getString("equipSlot"),
                item.equipSlot?.name
            )
            assertEquals("backpackBaseSlots mismatch for $id", exp.getInt("backpackBaseSlots"), item.backpackBaseSlots)
            assertEquals(
                "backpackBaseWeightHalfLb mismatch for $id",
                exp.getInt("backpackBaseWeightHalfLb"),
                item.backpackBaseWeightHalfLb
            )
            assertEquals("rideSlotsBonus mismatch for $id", exp.getInt("rideSlotsBonus"), item.rideSlotsBonus)
            assertEquals("rideWeightHalfLbBonus mismatch for $id", exp.getInt("rideWeightHalfLbBonus"), item.rideWeightHalfLbBonus)
            assertEquals(
                "blueprintForTool mismatch for $id",
                if (exp.isNull("blueprintForTool")) null else exp.getString("blueprintForTool"),
                item.blueprintForTool?.id
            )
        }

        // Verify shared sprite reuse is preserved (5 blueprints share item_blueprint_32.png)
        val bpSprites = ItemId.entries.filter { it.isBlueprint }.map { it.iconAsset }.toSet()
        assertEquals(setOf("runtime/items/item_blueprint_32.png"), bpSprites)

        // Verify all 28 recipes across 4 groups including exact ingredient order
        val expectedRecipes = baseline.getJSONArray("recipes")
        assertEquals(
            expectedRecipes.length(),
            CookRecipeId.entries.size + SmeltRecipeId.entries.size +
                WorkbenchGearRecipe.entries.size + CraftToolRecipe.entries.size
        )

        var cookIdx = 0
        var smeltIdx = 0
        var wbIdx = 0
        var ctIdx = 0
        for (i in 0 until expectedRecipes.length()) {
            val exp = expectedRecipes.getJSONObject(i)
            val expIngList = buildList {
                val arr = exp.getJSONArray("ingredients")
                for (j in 0 until arr.length()) {
                    val o = arr.getJSONObject(j)
                    add(o.getString("itemId") to o.getInt("qty"))
                }
            }
            when (exp.getString("type")) {
                "COOK" -> {
                    val r = CookRecipeId.entries[cookIdx++]
                    assertEquals(exp.getString("id"), r.id)
                    assertEquals(exp.getString("enumName"), r.name)
                    assertEquals(exp.getInt("rngOrdinal"), r.rngOrdinal)
                    assertEquals(exp.getString("outputItem"), r.outputItem.id)
                    assertEquals(exp.getInt("outputQty"), r.outputQty)
                    assertEquals(exp.getInt("minutes"), r.minutes)
                    assertEquals(exp.getBoolean("requiresStove"), r.requiresStove)
                    assertEquals(exp.getInt("requiredFacilityLevel"), r.requiredStoveLevel)
                    assertEquals(expIngList, r.ingredients.entries.map { it.key.id to it.value })
                }
                "SMELT" -> {
                    val r = SmeltRecipeId.entries[smeltIdx++]
                    assertEquals(exp.getString("id"), r.id)
                    assertEquals(exp.getString("enumName"), r.name)
                    assertEquals(exp.getInt("rngOrdinal"), r.rngOrdinal)
                    assertEquals(exp.getString("outputItem"), r.outputItem.id)
                    assertEquals(exp.getInt("outputQty"), r.outputQty)
                    assertEquals(exp.getInt("minutes"), r.minutes)
                    assertEquals(exp.getInt("requiredFacilityLevel"), r.requiredSmelterLevel)
                    assertEquals(expIngList, r.ingredients.entries.map { it.key.id to it.value })
                }
                "WORKBENCH_GEAR" -> {
                    val r = WorkbenchGearRecipe.entries[wbIdx++]
                    assertEquals(exp.getString("id"), r.id)
                    assertEquals(exp.getString("enumName"), r.name)
                    assertEquals(exp.getInt("rngOrdinal"), r.rngOrdinal)
                    assertEquals(exp.getString("outputItem"), r.outputItem.id)
                    assertEquals(exp.getInt("cashCost"), r.cashCost)
                    assertEquals(exp.getInt("minutes"), r.minutes)
                    assertEquals(exp.getInt("requiredFacilityLevel"), r.requiredBenchLevel)
                    assertEquals(expIngList, r.materials.entries.map { it.key.id to it.value })
                }
                "CRAFT_TOOL" -> {
                    val r = CraftToolRecipe.entries[ctIdx++]
                    assertEquals(exp.getString("id"), r.id)
                    assertEquals(exp.getString("enumName"), r.name)
                    assertEquals(exp.getInt("rngOrdinal"), r.rngOrdinal)
                    assertEquals(exp.getString("outputItem"), r.tool.id)
                    assertEquals(exp.getString("blueprintItem"), r.blueprintItem.id)
                    assertEquals(r.tool, r.blueprintItem.blueprintForTool)
                    assertEquals(r.blueprintItem, ItemId.blueprintFor(r.tool))
                    assertEquals(exp.getInt("cashCost"), r.cashCost)
                    assertEquals(exp.getInt("minutes"), r.minutes)
                    assertEquals(expIngList, r.materials.entries.map { it.key.id to it.value })
                }
            }
        }
    }

    @Test
    fun derivedEdibleDrinkableBoundary49And50() {
        val base = ItemId.RATION.definition
        val at49 = base.copy(hungerRestore = 10, waterRestore = 49, healthRestore = 0, curesBruised = false)
        assertTrue("waterRestore=49 with hungerRestore>0 must be edible", at49.isEdible)
        assertFalse("waterRestore=49 must NOT be drinkable", at49.isDrinkable)
        assertFalse(at49.isMedical)

        val at50 = base.copy(hungerRestore = 10, waterRestore = 50, healthRestore = 0, curesBruised = false)
        assertFalse("waterRestore=50 must NOT be edible", at50.isEdible)
        assertTrue("waterRestore=50 must be drinkable", at50.isDrinkable)
        assertFalse(at50.isMedical)

        val med = base.copy(hungerRestore = 0, waterRestore = 49, healthRestore = 25, curesBruised = true)
        assertFalse(med.isEdible)
        assertFalse(med.isDrinkable)
        assertTrue(med.isMedical)
    }

    @Test
    fun railYardLootTableAll100RollsAndDeterminism() {
        val table = ContentCatalog.railYardOrdinarySpotTable
        assertEquals(100, table.entries.sumOf { it.weight })

        for (roll in 0..99) {
            val entry = GameRules.selectOrdinarySpotEntry(roll)
            when {
                roll < 50 -> {
                    assertEquals("scrap_pair", entry.id)
                    assertEquals(listOf(IngredientAmount("scrap", 2)), entry.items)
                    assertEquals(0, entry.cash)
                    assertEquals(4, entry.spotScore)
                    assertEquals("Clue: Bent metal brackets and bolts (Scrap).", entry.clueEn)
                }
                roll < 80 -> {
                    assertEquals("canned_ration", entry.id)
                    assertEquals(listOf(IngredientAmount("ration", 1)), entry.items)
                    assertEquals(0, entry.cash)
                    assertEquals(3, entry.spotScore)
                    assertEquals("Clue: Sealed tin cans stacked dry (Ration).", entry.clueEn)
                }
                else -> {
                    assertEquals("loose_change", entry.id)
                    assertTrue(entry.items.isEmpty())
                    assertEquals(3, entry.cash)
                    assertEquals(3, entry.spotScore)
                    assertEquals("Clue: Heavy coin jar rattling inside (Loose Change).", entry.clueEn)
                }
            }
        }

        // Cross-check deterministic RNG roll matches clue and spot score across seeds & days
        val seeds = listOf(1L, 42L, 20261210L, 987654321L)
        for (seed in seeds) {
            for (day in 1..12) {
                for (spot in 0..1) {
                    val (items, cash) = GameRules.rollOrdinarySpotLoot(seed, day, spot)
                    val score = GameRules.spotValueScore(seed, day, spot)
                    val clue = GameRules.spotClueLabel(seed, day, spot)
                    when {
                        ItemId.SCRAP in items -> {
                            assertEquals(2, items[ItemId.SCRAP])
                            assertEquals(0, cash)
                            assertEquals(4, score)
                            assertTrue(clue.contains("(Scrap)"))
                        }
                        ItemId.RATION in items -> {
                            assertEquals(1, items[ItemId.RATION])
                            assertEquals(0, cash)
                            assertEquals(3, score)
                            assertTrue(clue.contains("(Ration)"))
                        }
                        else -> {
                            assertTrue(items.isEmpty())
                            assertEquals(3, cash)
                            assertEquals(3, score)
                            assertTrue(clue.contains("(Loose Change)"))
                        }
                    }
                }
            }
        }
    }

    @Test
    fun cookCampStewParitySuccessMissingFacilityAndPerfectBonus() {
        // 1. Missing Camp Stove fails
        val noStove = GameState(
            location = LocationId.GARAGE,
            pack = mapOf(ItemId.PRODUCE to 1, ItemId.FISH to 1, ItemId.BERRIES to 1)
        )
        assertFalse(GameEngine.cookRecipe(noStove, CookRecipeId.CAMP_STEW).success)

        // 2. Missing ingredient fails
        val missingFish = noStove.copy(
            facilities = setOf(FacilityId.CAMP_STOVE),
            facilityLevels = mapOf(FacilityId.CAMP_STOVE to 1),
            pack = mapOf(ItemId.PRODUCE to 1, ItemId.BERRIES to 1)
        )
        assertFalse(GameEngine.cookRecipe(missingFish, CookRecipeId.CAMP_STEW).success)

        // 3. Normal success: 1 produce + 1 fish + 1 berries -> 1 camp_stew in 15 min
        val ready = noStove.copy(
            facilities = setOf(FacilityId.CAMP_STOVE),
            facilityLevels = mapOf(FacilityId.CAMP_STOVE to 1),
            minuteOfDay = 8 * 60
        )
        val ok = GameEngine.cookRecipe(ready, CookRecipeId.CAMP_STEW)
        assertTrue(ok.success)
        assertEquals(1, ok.state.pack[ItemId.CAMP_STEW])
        assertNull(ok.state.pack[ItemId.PRODUCE])
        assertNull(ok.state.pack[ItemId.FISH])
        assertNull(ok.state.pack[ItemId.BERRIES])
        assertEquals(8 * 60 + 15, ok.state.minuteOfDay)

        // 4. PERFECT minigame bonus -> +1 extra camp_stew
        val perfect = GameEngine.cookRecipe(ready, CookRecipeId.CAMP_STEW, MinigameResult(grade = MinigameGrade.PERFECT, bonusYield = 1))
        assertTrue(perfect.success)
        assertEquals(2, perfect.state.pack[ItemId.CAMP_STEW])
    }

    @Test
    fun threeSlotSaveRoundTripSchemaMigrationAndFutureSchemaRejection() {
        val ctx = RuntimeEnvironment.getApplication()
        ctx.deleteDatabase("lowwater_county.db")
        val repo = SaveRepository(ctx)
        try {
            val slot1 = GameState(
                day = 9,
                minuteOfDay = 11 * 60 + 30,
                location = LocationId.WOODS,
                cash = 142,
                xp = 230,
                level = 3,
                cp = 1,
                pack = mapOf(ItemId.RAW_VENISON to 2, ItemId.HERBS to 3, ItemId.CLEAN_WATER_BOTTLE to 1),
                stash = mapOf(ItemId.IRON_BAR to 4, ItemId.CLEAR_GLASS to 3),
                questStash = setOf(ItemId.PUMP_BEARING),
                unlockedBlueprints = setOf(ItemId.FISHING_ROD, ItemId.IRON_AXE),
                blueprintPity = mapOf(ItemId.BP_LANTERN to 3, ItemId.BP_RAINCOAT to 2),
                facilities = setOf(FacilityId.GARDEN_BED, FacilityId.WORKBENCH, FacilityId.CAMP_STOVE),
                facilityLevels = mapOf(FacilityId.GARDEN_BED to 2, FacilityId.WORKBENCH to 2, FacilityId.CAMP_STOVE to 2),
                equippedBackpack = ItemId.LEATHER_FIELD_PACK,
                equippedRide = ItemId.WOODEN_HAND_CART,
                equippedHand = ItemId.HUNTING_BOW,
                equippedBody = ItemId.RAINCOAT,
                silasQuestStage = 2,
                wellFedUntilAbsMin = GameClock.absoluteMinutes(9, 14 * 60),
                hydratedUntilAbsMin = GameClock.absoluteMinutes(9, 13 * 60),
                restedCharges = 2,
                yardSpots = mapOf(
                    0 to SearchSpotState(0, searchedDay = 9, remainingItems = mapOf(ItemId.SCRAP to 2), clueRevealed = true),
                    1 to SearchSpotState(1)
                ),
                boxcarSearchedDay = 7,
                boxcarRemainingItems = mapOf(ItemId.SHEET_METAL to 1)
            )
            val slot2 = GameState(day = 3, cash = 44, location = LocationId.QUARRY, pack = mapOf(ItemId.STONE to 2))
            val slot3 = GameState(day = 15, cash = 310, location = LocationId.DAM, equippedBody = ItemId.LEATHER_HUNTER_VEST)

            repo.commitState(slot1, "test_s1", 1)
            repo.commitState(slot2, "test_s2", 2)
            repo.commitState(slot3, "test_s3", 3)

            val loaded1 = repo.loadState(1) as SaveLoadResult.Loaded
            val loaded2 = repo.loadState(2) as SaveLoadResult.Loaded
            val loaded3 = repo.loadState(3) as SaveLoadResult.Loaded
            assertEquals(slot1, loaded1.state)
            assertEquals(slot2, loaded2.state)
            assertEquals(slot3, loaded3.state)

            // Supported older schema v1 migrates forward safely
            val dbFile = ctx.getDatabasePath("lowwater_county.db")
            SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                val cv1 = ContentValues().apply { put("schema_version", 1) }
                db.update("profile_state", cv1, "profile_id = ?", arrayOf("2"))
                val cvFuture = ContentValues().apply { put("schema_version", 99) }
                db.update("profile_state", cvFuture, "profile_id = ?", arrayOf("3"))
            }

            val migrated2 = repo.loadState(2)
            assertTrue("Schema v1 should migrate cleanly", migrated2 is SaveLoadResult.Loaded)
            assertEquals(GameState.CURRENT_SCHEMA_VERSION, (migrated2 as SaveLoadResult.Loaded).state.schemaVersion)

            val rejected3 = repo.loadState(3)
            assertTrue("Schema v99 must be rejected safely", rejected3 is SaveLoadResult.MigrationFailed)
            assertTrue((rejected3 as SaveLoadResult.MigrationFailed).reason.contains("v99"))
        } finally {
            repo.close()
        }
    }

    @Test
    fun corruptedUnknownItemIdInPackAndEquipmentNeverOverwrittenAndOtherSlotsWork() {
        val ctx = RuntimeEnvironment.getApplication()
        ctx.deleteDatabase("lowwater_county.db")
        val repo = SaveRepository(ctx)
        try {
            val healthy = GameState(day = 5, cash = 88, location = LocationId.MARKET, pack = mapOf(ItemId.FISH to 2))
            repo.commitState(healthy, "healthy_s1", 1)
            repo.commitState(GameState(day = 6, cash = 77), "seed_s2", 2)
            repo.commitState(GameState(day = 7, cash = 99), "seed_s3", 3)

            // Inject unknown item IDs directly into SQLite: Slot 2 in pack, Slot 3 in equippedRide!
            val badPackJson = JSONObject(GameStateCodec.encode(GameState(day = 6, cash = 77))).apply {
                put("pack", JSONObject().put("unknown_alien_relic", 3))
            }.toString()
            val badEquipJson = JSONObject(GameStateCodec.encode(GameState(day = 7, cash = 99))).apply {
                put("equippedRide", "unknown_future_truck")
            }.toString()

            val dbFile = ctx.getDatabasePath("lowwater_county.db")
            SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.update("profile_state", ContentValues().apply { put("state_json", badPackJson) }, "profile_id = ?", arrayOf("2"))
                db.update("profile_state", ContentValues().apply { put("state_json", badEquipJson) }, "profile_id = ?", arrayOf("3"))
            }

            // 1. Listing slots marks Slot 2 & 3 as errored without crashing or touching Slot 1
            val slots = repo.listSaveSlots()
            assertNull("Slot 1 must remain healthy", slots[0].migrationError)
            assertEquals(88, slots[0].cash)
            assertNotNull("Slot 2 unknown pack item must report error", slots[1].migrationError)
            assertNotNull("Slot 3 unknown equipment item must report error", slots[2].migrationError)

            // 2. Attempting to load Slot 2 & 3 returns MigrationFailed, while Slot 1 loads cleanly
            assertTrue(repo.loadState(1) is SaveLoadResult.Loaded)
            assertTrue(repo.loadState(2) is SaveLoadResult.MigrationFailed)
            assertTrue(repo.loadState(3) is SaveLoadResult.MigrationFailed)

            // 3. Simulate restart with fresh SaveRepository: raw SQLite JSON for Slot 2 & 3 is byte-for-byte untouched!
            repo.close()
            val repoAfterRestart = SaveRepository(ctx)
            try {
                assertTrue(repoAfterRestart.loadState(1) is SaveLoadResult.Loaded)
                assertTrue(repoAfterRestart.loadState(2) is SaveLoadResult.MigrationFailed)
                assertTrue(repoAfterRestart.loadState(3) is SaveLoadResult.MigrationFailed)

                SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                    db.query("profile_state", arrayOf("state_json"), "profile_id = ?", arrayOf("2"), null, null, null).use { c ->
                        assertTrue(c.moveToFirst())
                        assertEquals("Corrupted Slot 2 raw save must NOT be modified", badPackJson, c.getString(0))
                    }
                    db.query("profile_state", arrayOf("state_json"), "profile_id = ?", arrayOf("3"), null, null, null).use { c ->
                        assertTrue(c.moveToFirst())
                        assertEquals("Corrupted Slot 3 raw save must NOT be modified", badEquipJson, c.getString(0))
                    }
                }
            } finally {
                repoAfterRestart.close()
            }
        } finally {
            repo.close()
        }
    }

    @Test
    fun overCapacitySavePreservesItemsAllowsUnloadAndBlocksFurtherAddition() {
        // Simulates a save loaded after a future weight/slot change where current pack exceeds limit
        val overloaded = GameState(
            location = LocationId.GARAGE,
            equippedBackpack = ItemId.CANVAS_DAYPACK, // 16 lb limit
            pack = mapOf(ItemId.STONE to 8) // 24 lb > 16 lb!
        )
        assertTrue(GameRules.isPackOverCapacity(overloaded))
        assertEquals(8, overloaded.pack[ItemId.STONE])

        // Adding more items while overloaded is blocked
        assertFalse(GameRules.canFitInPack(overloaded, ItemId.SCRAP, 1))

        // Unloading items to stash works cleanly to reduce load
        val unload = GameEngine.unloadToStash(overloaded, ItemId.STONE, 4)
        assertTrue(unload.success)
        assertEquals(4, unload.state.pack[ItemId.STONE])
        assertEquals(4, unload.state.stash[ItemId.STONE])
        assertFalse(GameRules.isPackOverCapacity(unload.state))
    }
}
