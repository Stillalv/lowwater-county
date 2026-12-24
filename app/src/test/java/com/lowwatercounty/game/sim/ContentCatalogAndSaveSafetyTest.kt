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
    fun catalogSchemaIntegrityRngOrdinalsAndZeroEconomyArbitrage() {
        val baseline = loadBaselineFixture()
        val expectedItems = baseline.getJSONArray("items")
        assertEquals("3.2.0", ContentCatalog.contentVersion)
        assertEquals(85, ItemId.entries.size)
        assertEquals(ItemId.entries.size, ContentCatalog.items.size)
        assertTrue(ItemId.entries.size >= expectedItems.length())

        // 1. Structural ID, enum order, rngOrdinal & sprite stability vs historical 55-item baseline (0..54)
        for (i in 0 until expectedItems.length()) {
            val exp = expectedItems.getJSONObject(i)
            val item = ItemId.entries[i]
            val id = exp.getString("id")
            assertEquals("Enum order mismatch at index $i", exp.getString("enumName"), item.name)
            assertEquals("ID mismatch for ${item.name}", id, item.id)
            assertEquals("fromId lookup failed for $id", item, ItemId.fromId(id))
            assertEquals("rngOrdinal mismatch for $id", exp.getInt("rngOrdinal"), item.rngOrdinal)
            assertEquals("iconAsset mismatch for $id", exp.getString("iconAsset"), item.iconAsset)
            assertEquals("isEquipTool mismatch for $id", exp.getBoolean("isEquipTool"), item.isEquipTool)
            assertEquals(
                "blueprintForTool mismatch for $id",
                if (exp.isNull("blueprintForTool")) null else exp.getString("blueprintForTool"),
                item.blueprintForTool?.id
            )
        }

        // 1b. Every single one of all 85 items (Valley 0..54 + Coast 55..84): lookup, rngOrdinal & zero arbitrage
        for ((idx, item) in ItemId.entries.withIndex()) {
            assertEquals("fromId lookup failed for ${item.id}", item, ItemId.fromId(item.id))
            assertEquals("rngOrdinal mismatch for ${item.id}", idx, item.rngOrdinal)
            if (item.buyPrice != null && item.sellPrice != null) {
                assertTrue(
                    "Shop arbitrage detected on ${item.id}: buy=$${item.buyPrice} <= sell=$${item.sellPrice}",
                    item.buyPrice!! > item.sellPrice!!
                )
            }
        }

        // Verify Berries is forage-only (not buyable at Market)
        assertNull("Wild Redberries must not be buyable at Bell's Market", ItemId.BERRIES.buyPrice)

        // Verify Valley Clinic -20% medical discount STILL preserves buy > sell (zero Clinic arbitrage!)
        val clinicState = GameState(facilities = setOf(FacilityId.HYDRO_DAM, FacilityId.VALLEY_CLINIC))
        for (med in listOf(ItemId.BANDAGE, ItemId.FIRST_AID_KIT)) {
            val discBuy = GameRules.effectiveMarketBuyPrice(clinicState, med)
            assertTrue(
                "Clinic discount arbitrage on ${med.id}: discBuy=$$discBuy <= sell=$${med.sellPrice}",
                discBuy > (med.sellPrice ?: 0)
            )
        }

        // Verify shared sprite reuse is preserved (5 blueprints share item_blueprint_32.png)
        val bpSprites = ItemId.entries.filter { it.isBlueprint }.map { it.iconAsset }.toSet()
        assertEquals(setOf("runtime/items/item_blueprint_32.png"), bpSprites)

        // 2. Verify all 28 baseline recipes remain exact + 11 Map 2 coastal recipes (39 total) have sound economy
        val expectedRecipes = baseline.getJSONArray("recipes")
        assertEquals(
            expectedRecipes.length() + 11,
            CookRecipeId.entries.size + SmeltRecipeId.entries.size +
                WorkbenchGearRecipe.entries.size + CraftToolRecipe.entries.size
        )
        assertEquals(17, CookRecipeId.entries.size)
        assertEquals(13, WorkbenchGearRecipe.entries.size)

        var cookIdx = 0
        var smeltIdx = 0
        var wbIdx = 0
        var ctIdx = 0
        for (i in 0 until expectedRecipes.length()) {
            val exp = expectedRecipes.getJSONObject(i)
            when (exp.getString("type")) {
                "COOK" -> {
                    val r = CookRecipeId.entries[cookIdx++]
                    assertEquals(exp.getString("id"), r.id)
                    assertEquals(exp.getString("enumName"), r.name)
                    assertEquals(exp.getInt("rngOrdinal"), r.rngOrdinal)
                    assertEquals(exp.getString("outputItem"), r.outputItem.id)
                }
                "SMELT" -> {
                    val r = SmeltRecipeId.entries[smeltIdx++]
                    assertEquals(exp.getString("id"), r.id)
                    assertEquals(exp.getString("enumName"), r.name)
                    assertEquals(exp.getInt("rngOrdinal"), r.rngOrdinal)
                    assertEquals(exp.getString("outputItem"), r.outputItem.id)
                }
                "WORKBENCH_GEAR" -> {
                    val r = WorkbenchGearRecipe.entries[wbIdx++]
                    assertEquals(exp.getString("id"), r.id)
                    assertEquals(exp.getString("enumName"), r.name)
                    assertEquals(exp.getInt("rngOrdinal"), r.rngOrdinal)
                    assertEquals(exp.getString("outputItem"), r.outputItem.id)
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
                }
            }
        }

        // Verify First Aid Kit, Bandage, Clear Glass, and Glass Bottles recipes are economically sound (no brutal value loss)
        val bandageRecipe = CookRecipeId.FIELD_BANDAGE
        assertEquals(2, bandageRecipe.outputQty)
        val bandageIn = bandageRecipe.ingredients.entries.sumOf { (k, q) -> (k.sellPrice ?: 0) * q }
        val bandageOut = (bandageRecipe.outputItem.sellPrice ?: 0) * bandageRecipe.outputQty
        assertTrue("Field Bandage recipe should at least break even ($bandageOut >= $bandageIn)", bandageOut >= bandageIn)

        val kitRecipe = WorkbenchGearRecipe.FIRST_AID_KIT
        assertEquals(0, kitRecipe.cashCost)
        val kitIn = kitRecipe.materials.entries.sumOf { (k, q) -> (k.sellPrice ?: 0) * q }
        val kitOut = kitRecipe.outputItem.sellPrice ?: 0
        assertTrue("First Aid Kit craft must beat ingredient sell value ($kitOut >= $kitIn)", kitOut >= kitIn)

        val glassRecipe = SmeltRecipeId.CLEAR_GLASS
        assertEquals(2, glassRecipe.outputQty)
        val bottleRecipe = SmeltRecipeId.GLASS_BOTTLES
        assertEquals(3, bottleRecipe.outputQty)

        // 3. Verify all 14 Daily Jobs: never buyable at Market for cheaper than the job reward!
        for (day in 1..28) {
            val job = GameRules.dailyJobForDay(42L, day)
            val buy = job.item.buyPrice
            if (buy != null) {
                assertTrue(
                    "Daily Job buy-flip arbitrage on ${job.item.id}: buy=${buy * job.qty} < reward=${job.cashReward}",
                    buy * job.qty >= job.cashReward
                )
            }
            val baseSell = (job.item.sellPrice ?: 0) * job.qty
            assertTrue(
                "Daily Job reward ($${job.cashReward}) should beat direct Market sell ($$baseSell) for ${job.item.id}",
                job.cashReward > baseSell
            )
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
        L10n.lang = AppLang.EN
        val table = ContentCatalog.railYardOrdinarySpotTable
        assertEquals(8, table.entries.size)
        assertEquals(100, table.entries.sumOf { it.weight })

        for (roll in 0..99) {
            val entry = GameRules.selectOrdinarySpotEntry(roll)
            when {
                roll < 26 -> {
                    assertEquals("scrap_pair", entry.id)
                    assertEquals(listOf(IngredientAmount("scrap", 2)), entry.items)
                    assertEquals(0, entry.cash)
                    assertEquals(4, entry.spotScore)
                }
                roll < 42 -> {
                    assertEquals("timber_and_scrap", entry.id)
                    assertEquals(listOf(IngredientAmount("lumber", 1), IngredientAmount("scrap", 1)), entry.items)
                    assertEquals(0, entry.cash)
                    assertEquals(4, entry.spotScore)
                }
                roll < 57 -> {
                    assertEquals("canned_ration", entry.id)
                    assertEquals(listOf(IngredientAmount("ration", 1)), entry.items)
                    assertEquals(0, entry.cash)
                    assertEquals(4, entry.spotScore)
                }
                roll < 69 -> {
                    assertEquals("glass_bottles", entry.id)
                    assertEquals(listOf(IngredientAmount("empty_glass_bottle", 2)), entry.items)
                    assertEquals(0, entry.cash)
                    assertEquals(4, entry.spotScore)
                }
                roll < 81 -> {
                    assertEquals("loose_change", entry.id)
                    assertTrue(entry.items.isEmpty())
                    assertEquals(5, entry.cash)
                    assertEquals(5, entry.spotScore)
                }
                roll < 89 -> {
                    assertEquals("copper_coil", entry.id)
                    assertEquals(listOf(IngredientAmount("copper_wire", 1)), entry.items)
                    assertEquals(0, entry.cash)
                    assertEquals(5, entry.spotScore)
                }
                roll < 95 -> {
                    assertEquals("emergency_gauze", entry.id)
                    assertEquals(listOf(IngredientAmount("bandage", 1)), entry.items)
                    assertEquals(0, entry.cash)
                    assertEquals(6, entry.spotScore)
                }
                else -> {
                    assertEquals("sheet_metal_plate", entry.id)
                    assertEquals(listOf(IngredientAmount("sheet_metal", 1)), entry.items)
                    assertEquals(0, entry.cash)
                    assertEquals(10, entry.spotScore)
                }
            }
        }

        // Cross-check deterministic RNG roll matches clue and spot score across seeds & days
        val seeds = listOf(1L, 42L, 20261210L, 987654321L)
        val seenIds = mutableSetOf<String>()
        for (seed in seeds) {
            for (day in 1..25) {
                for (spot in 0..1) {
                    val entry = GameRules.rollOrdinarySpotEntry(seed, day, spot)
                    seenIds += entry.id
                    val (items, cash) = GameRules.rollOrdinarySpotLoot(seed, day, spot)
                    val score = GameRules.spotValueScore(seed, day, spot)
                    val clue = GameRules.spotClueLabel(seed, day, spot)
                    assertEquals(entry.items.associate { ItemId.fromId(it.itemId) to it.qty }, items)
                    assertEquals(entry.cash, cash)
                    assertEquals(entry.spotScore, score)
                    assertEquals(entry.clueEn, clue)
                }
            }
        }
        assertEquals("All 8 Rail Yard freight crate outcomes should appear across deterministic rolls", 8, seenIds.size)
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
            equippedBackpack = ItemId.CANVAS_DAYPACK, // 20 lb limit (40 halfLb)
            pack = mapOf(ItemId.STONE to 12) // 24 lb (48 halfLb) > 20 lb!
        )
        assertTrue(GameRules.isPackOverCapacity(overloaded))
        assertEquals(12, overloaded.pack[ItemId.STONE])

        // Adding more items while overloaded is blocked
        assertFalse(GameRules.canFitInPack(overloaded, ItemId.SCRAP, 1))

        // Unloading items to stash works cleanly to reduce load
        val unload = GameEngine.unloadToStash(overloaded, ItemId.STONE, 4)
        assertTrue(unload.success)
        assertEquals(8, unload.state.pack[ItemId.STONE])
        assertEquals(4, unload.state.stash[ItemId.STONE])
        assertFalse(GameRules.isPackOverCapacity(unload.state))
    }
}
