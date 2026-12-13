package com.lowwatercounty.game.sim

import org.junit.Assert.*
import org.junit.Test

class InventoryAndObjectivesTest {

    @Test
    fun packSlotLimitsScaleWithStrengthAndCartWithoutStackingCarts() {
        val base = GameState()
        assertEquals(8, GameRules.packSlotLimit(base))

        val str2 = base.copy(skills = base.skills + (SkillId.STRENGTH to 2))
        assertEquals(10, GameRules.packSlotLimit(str2))

        val str3 = base.copy(skills = base.skills + (SkillId.STRENGTH to 3))
        assertEquals(12, GameRules.packSlotLimit(str3))

        val withLoanCart = str3.copy(cartLoanActiveDay = 1, minuteOfDay = 10 * 60)
        assertEquals(16, GameRules.packSlotLimit(withLoanCart))

        // Personal cart + loaned cart must NOT stack beyond +4 slots
        val withBothCarts = withLoanCart.copy(facilities = setOf(FacilityId.FIELD_CART))
        assertEquals(16, GameRules.packSlotLimit(withBothCarts))
    }

    @Test
    fun gridSlotsSplitStacksPadEmptyBoxesAndMarkQuestProtection() {
        val state = GameState(
            pack = mapOf(
                ItemId.LUMBER to 7,       // maxStack 5 -> 2 slots (5 + 2)
                ItemId.PUMP_BEARING to 1, // maxStack 1 -> 1 slot (quest protected)
                ItemId.SEED_PACKET to 3   // maxStack 10 -> 1 slot
            )
        )
        assertEquals(4, GameRules.packSlotsUsed(state))
        val slots = GameRules.buildPackGridSlots(state)
        assertEquals(8, slots.size)

        // Default order: Quest -> Supply -> Produce -> Material
        assertEquals(ItemId.PUMP_BEARING, slots[0].item)
        assertEquals(1, slots[0].quantity)
        assertTrue(slots[0].isQuestProtected)
        assertTrue(slots[0].isFullStack)

        assertEquals(ItemId.SEED_PACKET, slots[1].item)
        assertEquals(3, slots[1].quantity)
        assertFalse(slots[1].isFullStack)

        assertEquals(ItemId.LUMBER, slots[2].item)
        assertEquals(5, slots[2].quantity)
        assertTrue(slots[2].isFullStack)

        assertEquals(ItemId.LUMBER, slots[3].item)
        assertEquals(2, slots[3].quantity)
        assertFalse(slots[3].isFullStack)

        // Remaining 4 boxes are empty slots
        for (i in 4..7) {
            assertTrue(slots[i].isEmpty)
            assertNull(slots[i].item)
        }
    }

    @Test
    fun slotLimitBlocksNewStackEvenWhenWeightAllowsButPermitsToppingUpExistingStack() {
        // 7 Pump Bearings (7 slots, 14 lb) + 1 Seed Packet (1 slot, 0.5 lb) = 8/8 slots, 14.5 / 16 lb
        val state = GameState(
            pack = mapOf(
                ItemId.PUMP_BEARING to 7,
                ItemId.SEED_PACKET to 1
            )
        )
        assertEquals(8, GameRules.packSlotsUsed(state))
        assertEquals(8, GameRules.packSlotLimit(state))
        assertEquals(29, GameRules.packWeightHalfLb(state)) // 14.5 lb
        assertEquals(32, GameRules.packLimitHalfLb(state))  // 16 lb

        // Adding 1 Scrap (1 lb -> 15.5 lb <= 16 lb) needs a 9th slot -> MUST FAIL by slots!
        assertFalse(GameRules.canFitInPack(state, ItemId.SCRAP, 1))
        assertEquals(0, GameRules.maxQuantityFitInPack(state, ItemId.SCRAP, 5))
        val reason = GameRules.packFitFailureReason(state, ItemId.SCRAP, 1)
        assertNotNull(reason)
        assertTrue(reason!!.contains("slot", ignoreCase = true))

        // Adding 3 Seed Packets tops up the existing partial Seed stack (1+3=4 <= 10, still 8/8 slots, weight 16.0 lb <= 16 lb) -> MUST SUCCEED!
        assertTrue(GameRules.canFitInPack(state, ItemId.SEED_PACKET, 3))
        assertEquals(3, GameRules.maxQuantityFitInPack(state, ItemId.SEED_PACKET, 10))
        // Adding 4 Seed Packets exceeds weight (16.5 lb > 16 lb)
        assertFalse(GameRules.canFitInPack(state, ItemId.SEED_PACKET, 4))
    }

    @Test
    fun overCapacityPackDisplaysAllOccupiedSlotsWithoutDroppingItems() {
        // Simulate carrying 9 Pump Bearings (9 slots) after loaned cart expired (limit back to 8)
        val state = GameState(
            pack = mapOf(ItemId.PUMP_BEARING to 9)
        )
        assertTrue(GameRules.isPackOverCapacity(state))
        val slots = GameRules.buildPackGridSlots(state)
        assertEquals(9, slots.size)
        assertTrue(slots.all { it.item == ItemId.PUMP_BEARING && it.quantity == 1 })
        assertEquals(0, GameRules.maxQuantityFitInPack(state, ItemId.SEED_PACKET, 5))
    }

    @Test
    fun takeAllLootPrioritizesPumpBearingAndLeavesOverflowSafely() {
        // Pack has 14 lb used (7 Lumber = 28 halfLb) out of 16 lb (32 halfLb) -> only 2 lb (4 halfLb) free!
        val state = GameState(
            location = LocationId.RAIL_YARD,
            pack = mapOf(ItemId.LUMBER to 7),
            boxcarRemainingItems = linkedMapOf(
                ItemId.SCRAP to 2,        // 2 lb total
                ItemId.PUMP_BEARING to 1  // 2 lb — MUST be prioritized over Scrap!
            )
        )
        val res = GameEngine.takeAllLootFromSpot(state, fromBoxcar = true, spotIndex = 0)
        assertTrue(res.success)
        assertEquals(1, res.state.pack[ItemId.PUMP_BEARING])
        assertNull(res.state.pack[ItemId.SCRAP])
        assertEquals(mapOf(ItemId.SCRAP to 2), res.state.boxcarRemainingItems)
    }

    @Test
    fun unloadAndBuildFacilityWorksAtomicallyAndRollsBackOnFailure() {
        // Workbench needs 4 Lumber, 4 Scrap, $10. Put 2 Lumber & 2 Scrap in stash, 2 Lumber & 2 Scrap in pack.
        val readyState = GameState(
            location = LocationId.GARAGE,
            cash = 12,
            stash = mapOf(ItemId.LUMBER to 2, ItemId.SCRAP to 2),
            pack = mapOf(ItemId.LUMBER to 2, ItemId.SCRAP to 2)
        )
        assertTrue(GameRules.canBuildFacilityAfterUnload(readyState, FacilityId.WORKBENCH))
        val built = GameEngine.unloadAndBuildFacility(readyState, FacilityId.WORKBENCH)
        assertTrue(built.success)
        assertTrue(FacilityId.WORKBENCH in built.state.facilities)
        assertEquals(2, built.state.cash)
        assertTrue(built.state.pack.isEmpty())

        // If cash is insufficient, state must remain completely unchanged (no partial unload!)
        val lowCash = readyState.copy(cash = 5)
        assertFalse(GameRules.canBuildFacilityAfterUnload(lowCash, FacilityId.WORKBENCH))
        val failed = GameEngine.unloadAndBuildFacility(lowCash, FacilityId.WORKBENCH)
        assertFalse(failed.success)
        assertEquals(lowCash.pack, failed.state.pack)
        assertEquals(lowCash.stash, failed.state.stash)
    }

    @Test
    fun objectivesTutorialAndSmartHintsProgressThroughChapterAndHandleUrgentStates() {
        assertEquals(4, ObjectiveTracker.tutorialPages.size)

        // Fresh Day 1 start -> Radio is top objective & non-urgent start hint
        val fresh = GameState()
        assertEquals("radio", ObjectiveTracker.currentObjective(fresh).id)
        assertTrue(ObjectiveTracker.contextualHint(fresh).title.contains("Radio", ignoreCase = true))

        // After hearing radio during Day 1 Low Water -> urgent hint guides to Pump Bearing at Rail Yard!
        val afterRadio = GameEngine.listenToRadio(fresh).state
        assertEquals("pump_bearing", ObjectiveTracker.currentObjective(afterRadio).id)
        val lwHint = ObjectiveTracker.contextualHint(afterRadio)
        assertTrue(lwHint.isUrgent)
        assertEquals(LocationId.RAIL_YARD, lwHint.targetLocation)

        // Stranded at 0 HP -> Rescue urgent hint takes top priority
        val injured = afterRadio.copy(location = LocationId.RAIL_YARD, health = 0)
        val rescueHint = ObjectiveTracker.contextualHint(injured)
        assertTrue(rescueHint.isUrgent)
        assertTrue(rescueHint.title.contains("Rescue", ignoreCase = true))

        // Contested crate with Insight 2 -> peaceful talk tip
        val conflict = afterRadio.copy(
            location = LocationId.RAIL_YARD,
            skills = afterRadio.skills + (SkillId.INSIGHT to 2),
            pendingConflict = ContestedCrateState(spotIndex = 0)
        )
        val conflictHint = ObjectiveTracker.contextualHint(conflict)
        assertTrue(conflictHint.isUrgent)
        assertTrue(conflictHint.body.contains("peacefully", ignoreCase = true))

        // Mark tutorial guide seen & verify v2.0.0 schema codec round-trip compatibility
        val seen = GameEngine.markTutorialGuideSeen(fresh)
        assertEquals(GameState.CURRENT_SCHEMA_VERSION, seen.schemaVersion)
        assertTrue("tutorial.guide_seen" in seen.flags)
        val decoded = GameStateCodec.decode(GameStateCodec.encode(seen))
        assertEquals(seen, decoded)
    }

    @Test
    fun exchangeProduceForRationEnforcesBackpackSlotLimitCorrectly() {
        // 7 Pump Bearings (7 slots, 14 lb) + 2 Produce (1 slot, 2 lb) = 8/8 slots, 16/16 lb
        val fullWith2Produce = GameState(
            location = LocationId.MARKET,
            minuteOfDay = 10 * 60, // Mae staffs Market
            pack = mapOf(ItemId.PUMP_BEARING to 7, ItemId.PRODUCE to 2)
        )
        assertEquals(8, GameRules.packSlotsUsed(fullWith2Produce))
        assertFalse(GameRules.canExchangeProduceForRation(fullWith2Produce))
        val blocked = GameEngine.exchangeProduceForRation(fullWith2Produce)
        assertFalse(blocked.success)
        assertTrue(blocked.message.contains("slot", ignoreCase = true))
        assertEquals(fullWith2Produce.pack, blocked.state.pack)

        // With only 1 Produce (replaces slot 1-for-1 -> still 8/8 slots, same 1 lb weight) -> MUST SUCCEED!
        val fullWith1Produce = fullWith2Produce.copy(
            pack = mapOf(ItemId.PUMP_BEARING to 7, ItemId.PRODUCE to 1)
        )
        assertTrue(GameRules.canExchangeProduceForRation(fullWith1Produce))
        val swapped = GameEngine.exchangeProduceForRation(fullWith1Produce)
        assertTrue(swapped.success)
        assertNull(swapped.state.pack[ItemId.PRODUCE])
        assertEquals(1, swapped.state.pack[ItemId.RATION])
        assertEquals(8, GameRules.packSlotsUsed(swapped.state))

        // With 2 Produce + existing partial Ration stack (6 bearings + 2 produce + 1 ration = 8/8 slots) -> MUST SUCCEED!
        val fullWithExistingRation = fullWith2Produce.copy(
            pack = mapOf(ItemId.PUMP_BEARING to 6, ItemId.PRODUCE to 2, ItemId.RATION to 1)
        )
        assertEquals(8, GameRules.packSlotsUsed(fullWithExistingRation))
        assertTrue(GameRules.canExchangeProduceForRation(fullWithExistingRation))
        val stacked = GameEngine.exchangeProduceForRation(fullWithExistingRation)
        assertTrue(stacked.success)
        assertEquals(1, stacked.state.pack[ItemId.PRODUCE])
        assertEquals(2, stacked.state.pack[ItemId.RATION])
        assertEquals(8, GameRules.packSlotsUsed(stacked.state))
    }

    @Test
    fun objectivesDistinguishBearingInPackVsStashAndTrackRailYardLowWaterWindow() {
        // At Rail Yard at 11:30 AM (30 min left, search takes 15 min) -> pump_bearing must STILL be current objective!
        val atRailLate = GameState(
            day = 1,
            minuteOfDay = 11 * 60 + 30,
            location = LocationId.RAIL_YARD,
            flags = setOf("tutorial.radio_heard")
        )
        assertEquals("pump_bearing", ObjectiveTracker.currentObjective(atRailLate).id)

        // Bearing in Pack vs Bearing in Stash progress copy
        val inPack = GameState(pack = mapOf(ItemId.PUMP_BEARING to 1))
        val packStep = ObjectiveTracker.milestones(inPack).first { it.id == "pump_bearing" }
        assertTrue(packStep.progressText.contains("Pack", ignoreCase = true))

        val inStash = GameState(questStash = setOf(ItemId.PUMP_BEARING))
        val stashStep = ObjectiveTracker.milestones(inStash).first { it.id == "pump_bearing" }
        assertTrue(stashStep.progressText.contains("Stored", ignoreCase = true))
    }

    @Test
    fun staleUnfinishedJuneSharePromiseClearsOnNextDayWithoutTrustPenalty() {
        var state = GameState(day = 1, minuteOfDay = 8 * 60, location = LocationId.RAIL_YARD)
        state = GameEngine.handleDialogueOutcome(state, "june.share.accept").state
        assertTrue(state.activePromises.any { it.id == "june_share_promise" && it.status == PromiseStatus.ACTIVE })

        // Return home and sleep to Day 2 without having searched the boxcar
        state = GameEngine.travelTo(state, LocationId.GARAGE).state
        state = GameEngine.sleepAtHome(state).state
        assertEquals(2, state.day)
        assertFalse(state.activePromises.any { it.id == "june_share_promise" && it.status == PromiseStatus.ACTIVE })
        assertEquals(0, state.npcTrust[NpcId.JUNE]) // No unfair trust penalty
    }

    @Test
    fun v1JsonSaveMigratesCleanlyToV2WithSafeDefaults() {
        // Minimal authentic v1.1.1 JSON without any v2 keys (no hunger, weather, craftedTools, dam*, silas)
        val legacyV1Json = """
            {
              "schemaVersion": 1,
              "lastActionId": 42,
              "day": 5,
              "minuteOfDay": 600,
              "location": "market",
              "visitedLocations": ["garage", "market", "rail_yard"],
              "health": 88,
              "stamina": 45,
              "cash": 37,
              "xp": 140,
              "level": 2,
              "cp": 1,
              "skills": {"strength": 2, "mechanics": 1, "insight": 1},
              "pack": {"lumber": 3, "produce": 2},
              "stash": {"scrap": 4, "seed_packet": 1},
              "questStash": ["pump_bearing"],
              "facilities": ["garden_bed", "workbench"],
              "garden": {"hasCrop": true, "growthTicks": 1, "wateredToday": false, "lastGrowthDay": 5, "plantedDay": 4},
              "harvestCount": 1,
              "npcTrust": {"june": 1, "eli": 0, "mae": 1},
              "flags": ["tutorial.guide_seen", "tutorial.radio_heard"]
            }
        """.trimIndent()

        val migrated = GameStateCodec.decode(legacyV1Json)
        assertEquals(5, migrated.day)
        assertEquals(LocationId.MARKET, migrated.location)
        assertEquals(37, migrated.cash)
        assertEquals(GameState.MAX_HUNGER, migrated.hunger)
        assertEquals(WeatherType.CLEAR, migrated.weather)
        assertTrue(migrated.craftedTools.isEmpty())
        assertEquals(0, migrated.npcTrust[NpcId.SILAS])
        assertEquals(1, migrated.npcTrust[NpcId.JUNE])
        assertEquals(0, migrated.silasQuestStage)
        assertTrue(ItemId.PUMP_BEARING in migrated.questStash)
    }

    @Test
    fun hungerQuickEatBandageCookingCraftingWoodsFishingSilasAndHydroDamFinale() {
        L10n.lang = AppLang.EN
        var state = GameState(
            location = LocationId.GARAGE,
            cash = 120,
            health = 60,
            stamina = 40,
            hunger = 25,
            bruised = true,
            skills = mapOf(SkillId.STRENGTH to 2, SkillId.MECHANICS to 1, SkillId.INSIGHT to 1),
            facilities = setOf(FacilityId.GARDEN_BED, FacilityId.WORKBENCH),
            stash = mapOf(
                ItemId.LUMBER to 10,
                ItemId.SCRAP to 20,
                ItemId.STONE to 6,
                ItemId.PRODUCE to 3,
                ItemId.HERBS to 6,
                ItemId.COPPER_WIRE to 4,
                ItemId.BATTERY_CELL to 4
            ),
            pack = mapOf(ItemId.BERRIES to 2, ItemId.BANDAGE to 1)
        )

        // 1. Hunger urgent + Quick Eat best food + Field Bandage heal
        assertTrue(GameRules.isHungry(state))
        assertEquals(ItemId.BERRIES, GameRules.bestEdibleItem(state))
        state = GameEngine.eatItem(state, ItemId.BERRIES).also { assertTrue(it.success) }.state
        assertEquals(43, state.hunger)
        assertTrue(GameRules.hasBandageAccessible(state))
        state = GameEngine.useBandage(state).also { assertTrue(it.success) }.state
        assertEquals(90, state.health)
        assertFalse(state.bruised)

        // 2. Build Camp Stove, Rain Barrel, Solar Lamp
        state = GameEngine.buildFacility(state, FacilityId.CAMP_STOVE).also { assertTrue(it.success) }.state
        state = GameEngine.buildFacility(state, FacilityId.RAIN_BARREL).also { assertTrue(it.success) }.state
        state = GameEngine.buildFacility(state, FacilityId.SOLAR_LAMP).also { assertTrue(it.success) }.state

        // 3. Equipment Blueprints required before crafting all 5 physical Backpack Gear tools
        val blockedBeforeBp = GameEngine.craftTool(state, CraftToolRecipe.FISHING_ROD)
        assertFalse("Crafting gear without learning blueprint must fail", blockedBeforeBp.success)
        for (recipe in CraftToolRecipe.entries) {
            state = state.copy(pack = state.pack + (recipe.blueprintItem to 1))
            val learned = GameEngine.learnBlueprint(state, recipe.blueprintItem)
            assertTrue("Expected manual learnBlueprint to succeed for ${recipe.blueprintItem}", learned.success)
            state = learned.state
            state = GameEngine.craftTool(state, recipe).also { assertTrue("Failed to craft ${recipe.tool}: ${it.message}", it.success) }.state
        }
        assertEquals(5, GameRules.ownedToolCount(state))
        assertTrue("Newly crafted tools live physically in pack/stash, not legacy craftedTools", state.craftedTools.isEmpty())
        assertEquals(1, state.pack[ItemId.FISHING_ROD])
        assertEquals(1, state.pack[ItemId.SNARE_TRAP])
        assertEquals(5, state.unlockedBlueprints.size)
        assertTrue(GameRules.hasRainProtection(state))

        // 4. Pine Ridge Woods: Chop (+4 Pine Planks with Forged Hatchet), Forage, Set Snare -> Sleep -> Check Snare!
        state = GameEngine.travelTo(state, LocationId.WOODS).also { assertTrue(it.success) }.state
        val preLum = state.pack[ItemId.LUMBER] ?: 0
        state = GameEngine.chopWoodsTimber(state).also { assertTrue(it.success) }.state
        assertEquals(preLum + 4, state.pack[ItemId.LUMBER])
        state = GameEngine.forageWoods(state).also { assertTrue(it.success) }.state
        state = GameEngine.setWoodsSnare(state).also { assertTrue(it.success) }.state
        assertTrue(state.snareSetDay > 0)
        assertNull("Wire Snare Trap must physically leave Pack while deployed in Woods", state.pack[ItemId.SNARE_TRAP])

        // Sleep at Garage with Solar Lamp -> unloadAllToStash stores loot while keeping physical tools in Pack!
        state = GameEngine.travelTo(state, LocationId.GARAGE).also { assertTrue(it.success) }.state
        state = GameEngine.unloadAllToStash(state).also { assertTrue(it.success) }.state
        assertEquals(1, state.pack[ItemId.FISHING_ROD])
        assertEquals("Forged Hatchet auto-equips to Hand slot when chopping and stays active after unload", ItemId.IRON_AXE, state.equippedHand)
        assertTrue(GameRules.hasTool(state, ItemId.IRON_AXE))
        state = GameEngine.sleepAtHome(state).also { assertTrue(it.success) }.state
        assertEquals(3, state.restedCharges)
        assertTrue(state.snareReady)

        state = GameEngine.travelTo(state, LocationId.WOODS).also { assertTrue(it.success) }.state
        state = GameEngine.checkWoodsSnare(state).also { assertTrue(it.success) }.state
        assertFalse(state.snareReady)
        assertEquals("Wire Snare Trap must return physically to Pack when checked", 1, state.pack[ItemId.SNARE_TRAP])

        // 5. Fish at Old Hydro Dam (1 cast = exactly 1 fish!), Salvage Turbine Fuse, and Cook!
        state = GameEngine.travelTo(state, LocationId.DAM).also { assertTrue(it.success) }.state
        state = GameEngine.fishAtWater(state).also { assertTrue(it.success) }.state
        val damFishCaught = (state.pack[ItemId.FISH] ?: 0) + (state.pack[ItemId.BLUEGILL] ?: 0) + (state.pack[ItemId.YELLOW_PERCH] ?: 0)
        assertEquals("Single-hook fishing must yield exactly 1 fish per cast", 1, damFishCaught)
        state = GameEngine.salvageOldDam(state).also { assertTrue(it.success) }.state
        assertTrue((state.pack[ItemId.TURBINE_FUSE] ?: 0) >= 1)

        // Return to Garage & cook Smoked Fish, Camp Stew, Field Bandage
        state = GameEngine.travelTo(state, LocationId.GARAGE).also { assertTrue(it.success) }.state
        state = state.copy(stash = state.stash + (ItemId.FISH to 3) + (ItemId.PRODUCE to 2) + (ItemId.BERRIES to 2) + (ItemId.HERBS to 2) + (ItemId.SCRAP to 5) + (ItemId.LUMBER to 3))
        state = GameEngine.cookRecipe(state, CookRecipeId.SMOKED_FISH).also { assertTrue(it.success) }.state
        state = GameEngine.cookRecipe(state, CookRecipeId.CAMP_STEW).also { assertTrue(it.success) }.state
        state = GameEngine.cookRecipe(state, CookRecipeId.FIELD_BANDAGE).also { assertTrue(it.success) }.state

        // 6. Silas Boone 2-stage questline -> Trust +2
        state = state.copy(pack = mapOf(ItemId.FISH to 2, ItemId.HERBS to 2))
        state = GameEngine.handleDialogueOutcome(state, "silas.quest1.accept").also { assertTrue(it.success) }.state
        assertEquals(1, state.silasQuestStage)
        state = GameEngine.handleDialogueOutcome(state, "silas.quest1.deliver").also { assertTrue(it.success) }.state
        assertEquals(2, state.silasQuestStage)
        assertEquals(1, state.npcTrust[NpcId.SILAS])
        state = GameEngine.handleDialogueOutcome(state, "silas.quest2.deliver").also { assertTrue(it.success) }.state
        assertEquals(3, state.silasQuestStage)
        assertEquals(2, state.npcTrust[NpcId.SILAS])

        // 7. Complete Daily Market Job
        val dailyJob = GameRules.dailyJobForDay(state.worldSeed, state.day)
        val beforeJobCash = state.cash
        state = state.copy(location = LocationId.MARKET, pack = mapOf(dailyJob.item to dailyJob.qty))
        state = GameEngine.completeDailyJob(state).also { assertTrue(it.success) }.state
        assertEquals(beforeJobCash + dailyJob.cashReward, state.cash)
        assertEquals(state.day, state.dailyJobCompletedDay)

        // 8. Chapter 2 Finale: Restore Hydro Power at Old Hydro Dam
        state = state.copy(
            location = LocationId.DAM,
            cash = 50,
            pack = mapOf(
                ItemId.TURBINE_FUSE to 1,
                ItemId.COPPER_WIRE to 6,
                ItemId.BATTERY_CELL to 4,
                ItemId.SCRAP to 8
            )
        )
        state = GameEngine.contributeToHydroDam(state).also { assertTrue(it.success) }.state
        assertTrue(GameRules.isDamReadyToRestore(state))
        state = GameEngine.completeHydroDam(state).also { assertTrue(it.success) }.state
        assertTrue(GameRules.isDamPowered(state))
        assertTrue("chapter2_complete" in state.flags)

        // Codec full v2 round-trip
        val rt = GameStateCodec.decode(GameStateCodec.encode(state))
        assertEquals(state, rt)
    }

    @Test
    fun passiveRealTimeClockFullDayAndAdminCompendiumHelpersWorkCleanly() {
        // 1,440 game minutes * 1,250 ms = 1,800,000 ms = 30.0 real minutes per in-game day
        assertEquals(30L * 60L * 1000L, GameClock.MINUTES_PER_DAY * 1250L)

        var state = GameState(day = 1, minuteOfDay = 7 * 60, health = 100, hunger = 100)
        for (tick in 1..GameClock.MINUTES_PER_DAY) {
            state = GameEngine.advancePassiveMinute(state, tick)
        }
        assertEquals(2, state.day)
        assertEquals(7 * 60, state.minuteOfDay)
        assertEquals(100, state.health) // Passive time never kills player
        assertEquals(52, state.hunger)  // 1440 / 30 = 48 gentle hunger drain over 24 in-game hours

        // Admin helpers: grant items, toggle gear, cash, vitals, teleport, weather, time, trust, facility, event
        state = GameEngine.adminGrantItem(state, ItemId.COPPER_WIRE, 3).also { assertTrue(it.success) }.state
        assertEquals(3, state.pack[ItemId.COPPER_WIRE])
        state = GameEngine.adminToggleTool(state, ItemId.LANTERN).also { assertTrue(it.success) }.state
        assertTrue(GameRules.hasTool(state, ItemId.LANTERN))
        assertEquals(1, state.pack[ItemId.LANTERN])
        state = GameEngine.adminAddCash(state, 100).also { assertTrue(it.success) }.state
        assertEquals(125, state.cash)
        state = GameEngine.adminRestoreVitals(state.copy(health = 20, stamina = 5, hunger = 10, bruised = true)).state
        assertEquals(100, state.health)
        assertEquals(60, state.stamina)
        assertEquals(100, state.hunger)
        assertFalse(state.bruised)
        state = GameEngine.adminTeleport(state, LocationId.DAM).state
        assertEquals(LocationId.DAM, state.location)
        state = GameEngine.adminSetWeather(state, WeatherType.RAIN).state
        assertEquals(WeatherType.RAIN, state.weather)
        state = GameEngine.adminSetTimeOfDay(state, 20 * 60).state
        assertEquals(20 * 60, state.minuteOfDay)
        state = GameEngine.adminAdjustNpcTrust(state, NpcId.SILAS, 1).state
        assertEquals(1, state.npcTrust[NpcId.SILAS])
        state = GameEngine.adminUnlockFacility(state, FacilityId.COUNTY_FOOTBRIDGE).state
        assertTrue(GameRules.isBridgeOpen(state))
        state = GameEngine.adminJumpToEvent(state, EventId.LOW_WATER).state
        assertEquals(LocationId.RAIL_YARD, state.location)
        assertTrue(GameRules.isLowWaterOpen(state))
    }

    @Test
    fun equipmentBlueprintsRequireManualLearnDropWithPityProtectOnRescueAndPersistInSave() {
        L10n.lang = AppLang.EN

        // 1. Accepting Silas intro mission gives physical BP_FISHING_ROD (0 lb) without auto-learning it
        var state = GameState(location = LocationId.WOODS, cash = 30)
        state = GameEngine.handleDialogueOutcome(state, "silas.quest1.accept").also { assertTrue(it.success) }.state
        assertEquals(1, state.pack[ItemId.BP_FISHING_ROD])
        assertFalse("Blueprint must NOT auto-learn; player must tap Learn manually", GameRules.hasBlueprintLearned(state, ItemId.FISHING_ROD))

        // 2. Unlearned blueprint is protected on Rescue!
        val rescuePreview = GameRules.previewRescueLoss(state.copy(pack = mapOf(ItemId.BP_FISHING_ROD to 1, ItemId.STONE to 2)))
        assertNull("Unlearned blueprint must be protected on rescue", rescuePreview.itemsLost[ItemId.BP_FISHING_ROD])
        assertTrue(rescuePreview.protectedItems.any { it.contains("Fishing Rod") })

        // 3. Manual Learn consumes physical item, unlocks tool, and notifies if re-learning a duplicate
        val learned = GameEngine.learnBlueprint(state, ItemId.BP_FISHING_ROD)
        assertTrue(learned.success)
        assertTrue(learned.message.contains("Blueprint learned", ignoreCase = true))
        state = learned.state
        assertNull(state.pack[ItemId.BP_FISHING_ROD])
        assertTrue(GameRules.hasBlueprintLearned(state, ItemId.FISHING_ROD))

        val dupState = state.copy(pack = mapOf(ItemId.BP_FISHING_ROD to 1))
        val dupLearn = GameEngine.learnBlueprint(dupState, ItemId.BP_FISHING_ROD)
        assertFalse("Already learned duplicate blueprint must warn and keep item for selling", dupLearn.success)
        assertTrue(dupLearn.message.contains("already learned", ignoreCase = true))
        assertEquals(1, dupLearn.state.pack[ItemId.BP_FISHING_ROD])

        // 4. Low-chance looting drop with pity guarantees BP_IRON_AXE eventually from Quarry mining
        var quarryState = GameState(location = LocationId.QUARRY, stamina = 60, day = 1)
        var dropped = false
        for (attempt in 1..20) {
            quarryState = quarryState.copy(stamina = 60, pack = emptyMap())
            val mined = GameEngine.mineAtQuarry(quarryState, ItemId.SCRAP)
            assertTrue(mined.success)
            quarryState = mined.state
            if ((quarryState.pack[ItemId.BP_IRON_AXE] ?: 0) > 0 || (quarryState.stash[ItemId.BP_IRON_AXE] ?: 0) > 0) {
                dropped = true
                break
            }
        }
        assertTrue("Expected Quarry mining pity system to eventually drop Blueprint: Iron Hatchet", dropped)

        // 5. Codec round-trip + legacy craftedTools backwards compatibility
        val rt = GameStateCodec.decode(GameStateCodec.encode(state))
        assertEquals(state, rt)
        val legacyWithTool = GameStateCodec.encode(GameState(craftedTools = setOf(ItemId.LANTERN), unlockedBlueprints = emptySet()))
            .replace("\"unlockedBlueprints\":[],", "")
        val decodedLegacy = GameStateCodec.decode(legacyWithTool)
        assertTrue("Legacy save with crafted Lantern must auto-unlock its blueprint", GameRules.hasBlueprintLearned(decodedLegacy, ItemId.LANTERN))
    }

    @Test
    fun minigameResultsGrantPerfectBonusesAvoidAmbushAndValidatePrerequisites() {
        L10n.lang = AppLang.EN

        // 1. Pre-flight validation blocks minigame immediately when out of stamina
        val tired = GameState(location = LocationId.QUARRY, stamina = 1)
        assertNotNull(GameEngine.validateMinigameStart(tired, MinigameAction.QuarryMine(ItemId.SCRAP)))

        // 2. Quarry Mine PERFECT -> +1 bonus yield (3 instead of 2)
        val quarry = GameState(location = LocationId.QUARRY, stamina = 60)
        assertNull(GameEngine.validateMinigameStart(quarry, MinigameAction.QuarryMine(ItemId.SCRAP)))
        val perfectMine = GameEngine.executeMinigameAction(
            quarry,
            MinigameAction.QuarryMine(ItemId.SCRAP),
            MinigameResult(grade = MinigameGrade.PERFECT, bonusYield = 1, bonusBpChancePct = 12)
        )
        assertTrue(perfectMine.success)
        assertEquals(3, perfectMine.state.pack[ItemId.SCRAP])

        // 3. Woods Chop PERFECT -> +1 Lumber & 1 stamina refunded
        val woods = GameState(location = LocationId.WOODS, stamina = 60)
        val normalChop = GameEngine.chopWoodsTimber(woods)
        val perfectChop = GameEngine.chopWoodsTimber(
            woods,
            MinigameResult(grade = MinigameGrade.PERFECT, bonusYield = 1, staminaRefund = 1)
        )
        assertEquals((normalChop.state.pack[ItemId.LUMBER] ?: 0) + 1, perfectChop.state.pack[ItemId.LUMBER])
        assertEquals(normalChop.state.stamina + 1, perfectChop.state.stamina)

        // 4. Dam Voltage HAZARD -> applies -5 HP penalty while keeping salvage
        val dam = GameState(location = LocationId.DAM, health = 80, stamina = 60)
        val zapped = GameEngine.salvageOldDam(dam, MinigameResult(grade = MinigameGrade.HAZARD, hpPenalty = 5))
        assertTrue(zapped.success)
        assertEquals(75, zapped.state.health)

        // 5. Garage Cook PERFECT -> +1 extra output item
        val kitchen = GameState(
            location = LocationId.GARAGE,
            facilities = setOf(FacilityId.CAMP_STOVE),
            stash = mapOf(ItemId.PRODUCE to 2, ItemId.FISH to 2, ItemId.BERRIES to 2)
        )
        val cooked = GameEngine.cookRecipe(
            kitchen,
            CookRecipeId.CAMP_STEW,
            MinigameResult(grade = MinigameGrade.PERFECT, bonusYield = 1)
        )
        assertTrue(cooked.success)
        assertEquals(2, cooked.state.pack[ItemId.CAMP_STEW])
    }

    @Test
    fun physicalBackpackGearStashNotificationsRescueProtectionCatfishPrimeTimeAndLegacyMigration() {
        L10n.lang = AppLang.EN

        // 1. Real weights & sell prices on all 5 physical gear tools
        assertEquals(3, ItemId.FISHING_ROD.weightHalfLb) // 1.5 lb
        assertEquals(5, ItemId.IRON_AXE.weightHalfLb)    // 2.5 lb
        assertEquals(2, ItemId.RAINCOAT.weightHalfLb)    // 1.0 lb
        assertEquals(2, ItemId.SNARE_TRAP.weightHalfLb)  // 1.0 lb
        assertEquals(3, ItemId.LANTERN.weightHalfLb)     // 1.5 lb
        assertTrue(CraftToolRecipe.entries.all { (it.tool.sellPrice ?: 0) > 0 })

        // 2. Rod stored in Garage Stash -> missingGearReason explicitly reminds player it's in Stash!
        val rodInStashAtDam = GameState(
            location = LocationId.DAM,
            stash = mapOf(ItemId.FISHING_ROD to 1),
            unlockedBlueprints = setOf(ItemId.FISHING_ROD)
        )
        assertFalse(GameRules.hasTool(rodInStashAtDam, ItemId.FISHING_ROD))
        assertTrue(GameRules.hasToolInStash(rodInStashAtDam, ItemId.FISHING_ROD))
        val blockedFish = GameEngine.fishAtWater(rodInStashAtDam)
        assertFalse(blockedFish.success)
        assertTrue("Expected Garage Stash reminder, got: ${blockedFish.message}", blockedFish.message.contains("Garage Stash", ignoreCase = true))

        // 3. Unowned Wire Snare Trap -> missingGearReason gives exact Blueprint hint!
        val noSnareInWoods = GameState(location = LocationId.WOODS, stamina = 40)
        val blockedSnare = GameEngine.setWoodsSnare(noSnareInWoods)
        assertFalse(blockedSnare.success)
        assertTrue("Expected Blueprint hint, got: ${blockedSnare.message}", blockedSnare.message.contains("Blueprint", ignoreCase = true))

        // 4. Physical Gear in Pack is 100% protected on Rescue!
        val rescueState = GameState(
            location = LocationId.QUARRY,
            health = 0,
            pack = mapOf(ItemId.IRON_AXE to 1, ItemId.FISHING_ROD to 1, ItemId.STONE to 2)
        )
        val preview = GameRules.previewRescueLoss(rescueState)
        assertNull(preview.itemsLost[ItemId.IRON_AXE])
        assertNull(preview.itemsLost[ItemId.FISHING_ROD])
        assertEquals(1, preview.itemsLost[ItemId.STONE])
        val rescued = GameEngine.executeRescue(rescueState).state
        assertEquals(1, rescued.pack[ItemId.IRON_AXE])
        assertEquals(1, rescued.pack[ItemId.FISHING_ROD])

        // 5. Catfish Prime Time shifts odds toward River Catfish while keeping realistic 1-fish-per-cast!
        val noonClearRail = GameState(location = LocationId.RAIL_YARD, minuteOfDay = 12 * 60, weather = WeatherType.CLEAR)
        assertFalse(GameRules.isCatfishPrimeTime(noonClearRail))
        val duskClearRail = noonClearRail.copy(minuteOfDay = 18 * 60)
        assertTrue(GameRules.isCatfishPrimeTime(duskClearRail))
        val rainNoonRail = noonClearRail.copy(weather = WeatherType.RAIN)
        assertTrue(GameRules.isCatfishPrimeTime(rainNoonRail))
        val (dayBlue, dayCat, dayPerch) = GameRules.fishingSpeciesOdds(noonClearRail, isPerfect = false)
        val (primeBlue, primeCat, primePerch) = GameRules.fishingSpeciesOdds(duskClearRail, isPerfect = false)
        assertEquals(100, dayBlue + dayCat + dayPerch)
        assertEquals(100, primeBlue + primeCat + primePerch)
        assertTrue("Catfish Prime must boost River Catfish odds ($primeCat% > $dayCat%)", primeCat > dayCat)
        val fishRes = GameEngine.fishAtWater(duskClearRail.copy(pack = mapOf(ItemId.FISHING_ROD to 1)))
        assertTrue(fishRes.success)
        val singleCastFish = (fishRes.state.pack[ItemId.FISH] ?: 0) +
            (fishRes.state.pack[ItemId.BLUEGILL] ?: 0) +
            (fishRes.state.pack[ItemId.YELLOW_PERCH] ?: 0)
        assertEquals("Each cast must catch exactly 1 fish (single-hook realism)", 1, singleCastFish)

        // 6. Legacy save migration moves craftedTools cleanly into physical Pack/Stash without loss!
        val legacySave = GameState(
            pack = mapOf(ItemId.LUMBER to 6), // 12 lb used out of 16 lb (4 lb free!)
            craftedTools = setOf(ItemId.FISHING_ROD, ItemId.IRON_AXE, ItemId.LANTERN) // 1.5 + 2.5 + 1.5 = 5.5 lb -> 2 fit in Pack, 1 overflows safely to Stash!
        )
        val migrated = com.lowwatercounty.game.data.SaveRepository.migrateLegacyGearToPhysicalItems(legacySave)
        assertTrue(migrated.craftedTools.isEmpty())
        assertEquals(3, GameRules.ownedToolCount(migrated))
        assertTrue(GameRules.hasToolAnywhere(migrated, ItemId.FISHING_ROD))
        assertTrue(GameRules.hasToolAnywhere(migrated, ItemId.IRON_AXE))
        assertTrue(GameRules.hasToolAnywhere(migrated, ItemId.LANTERN))
        assertTrue(ItemId.FISHING_ROD in migrated.unlockedBlueprints)
        assertTrue(ItemId.IRON_AXE in migrated.unlockedBlueprints)
        assertTrue(ItemId.LANTERN in migrated.unlockedBlueprints)
    }

    @Test
    fun valleyEcologyExpansionDropsMultiSpeciesFishChanterelleSheetMetalAndRiverSand() {
        // 1. Single-hook multi-species fishing: ALWAYS exactly 1 fish per cast across Rail Yard & Dam!
        var sawBluegill = false
        var sawPerch = false
        var sawCatfish = false
        var sawSandDredge = false
        for (day in 1..24) {
            val clearRail = GameState(
                worldSeed = 42L,
                day = day,
                location = LocationId.RAIL_YARD,
                minuteOfDay = 10 * 60,
                weather = WeatherType.CLEAR,
                pack = mapOf(ItemId.FISHING_ROD to 1)
            )
            val res = GameEngine.fishAtWater(clearRail)
            assertTrue(res.success)
            val fishCount = (res.state.pack[ItemId.BLUEGILL] ?: 0) +
                (res.state.pack[ItemId.YELLOW_PERCH] ?: 0) +
                (res.state.pack[ItemId.FISH] ?: 0)
            assertEquals("Single cast must catch exactly 1 fish", 1, fishCount)
            if ((res.state.pack[ItemId.BLUEGILL] ?: 0) > 0) sawBluegill = true
            if ((res.state.pack[ItemId.YELLOW_PERCH] ?: 0) > 0) sawPerch = true
            if ((res.state.pack[ItemId.FISH] ?: 0) > 0) sawCatfish = true
            if ((res.state.pack[ItemId.RIVER_SAND] ?: 0) > 0) sawSandDredge = true
        }
        assertTrue("Expected Bluegill catch across clear daytime fishing", sawBluegill)
        assertTrue("Expected Yellow Perch catch across fishing", sawPerch)
        assertTrue("Expected River Catfish catch across fishing", sawCatfish)
        assertTrue("Expected River Sand dredge bonus while fishing", sawSandDredge)

        // 2. Old Hydro Dam PERFECT fishing still catches exactly 1 fish, boosting Rare Yellow Perch odds to 45%!
        var sawDamPerch = false
        for (day in 1..12) {
            val dam = GameState(
                worldSeed = 77L,
                day = day,
                location = LocationId.DAM,
                weather = WeatherType.FOG,
                pack = mapOf(ItemId.FISHING_ROD to 1)
            )
            val res = GameEngine.fishAtWater(dam, MinigameResult(grade = MinigameGrade.PERFECT, bonusYield = 1))
            assertTrue(res.success)
            val fishCount = (res.state.pack[ItemId.BLUEGILL] ?: 0) +
                (res.state.pack[ItemId.YELLOW_PERCH] ?: 0) +
                (res.state.pack[ItemId.FISH] ?: 0)
            assertEquals("PERFECT cast at Dam must still catch exactly 1 fish (higher rarity odds, not multi-fish)", 1, fishCount)
            if ((res.state.pack[ItemId.YELLOW_PERCH] ?: 0) > 0) sawDamPerch = true
        }
        assertTrue("Expected Rare Yellow Perch catch at Old Hydro Dam", sawDamPerch)

        // 3. Chanterelle drops ONLY from damp Pine Ridge Woods Forage (max 1 per forage, NEVER in Snare Trap!)
        var sawChanterelle = false
        for (day in 1..12) {
            val woods = GameState(
                worldSeed = 99L,
                day = day,
                location = LocationId.WOODS,
                weather = WeatherType.RAIN
            )
            val res = GameEngine.forageWoods(woods, MinigameResult(grade = MinigameGrade.PERFECT, bonusYield = 1))
            assertTrue(res.success)
            val cQty = res.state.pack[ItemId.CHANTERELLE] ?: 0
            assertTrue("Chanterelle must drop at most 1 per forage, got $cQty", cQty <= 1)
            if (cQty > 0) sawChanterelle = true
        }
        assertTrue("Expected rare Chanterelle drop during rainy PERFECT forage", sawChanterelle)

        val snareReadyRain = GameState(
            location = LocationId.WOODS,
            weather = WeatherType.RAIN,
            snareSetDay = 1,
            snareReady = true
        )
        val snareCheck = GameEngine.checkWoodsSnare(snareReadyRain)
        assertTrue(snareCheck.success)
        assertNull("Wire Snare Trap must never drop mushrooms", snareCheck.state.pack[ItemId.CHANTERELLE])

        // Rare Chanterelle is protected from auto-eat HUD when hunger > 40%, yet manually eatable anytime!
        val fullHungerChant = GameState(location = LocationId.WOODS, hunger = 98, stamina = 17, pack = mapOf(ItemId.CHANTERELLE to 1), stash = emptyMap())
        assertNull("Rare $10 Chanterelle must NOT be auto-suggested on Quick-Eat at 98% hunger", GameRules.bestEdibleItem(fullHungerChant))
        val starvingChant = fullHungerChant.copy(hunger = 35)
        assertEquals(ItemId.CHANTERELLE, GameRules.bestEdibleItem(starvingChant))

        val hungryState = GameState(
            health = 70,
            stamina = 20,
            hunger = 40,
            pack = mapOf(ItemId.CHANTERELLE to 1)
        )
        val ate = GameEngine.eatItem(hungryState, ItemId.CHANTERELLE)
        assertTrue(ate.success)
        assertEquals(76, ate.state.health)
        assertEquals(34, ate.state.stamina)
        assertEquals(58, ate.state.hunger)
        assertTrue(GameRules.isWellFed(ate.state))

        // 4. Quarry Slate/Scrap mining yields River Sand & rare Sheet Metal side-drops
        var sawQuarrySand = false
        var sawQuarrySheet = false
        for (day in 1..20) {
            val qStone = GameState(worldSeed = 55L, day = day, location = LocationId.QUARRY)
            val rStone = GameEngine.mineAtQuarry(qStone, ItemId.STONE, MinigameResult(grade = MinigameGrade.PERFECT))
            assertTrue(rStone.success)
            if ((rStone.state.pack[ItemId.RIVER_SAND] ?: 0) > 0) sawQuarrySand = true
            if ((rStone.state.pack[ItemId.SHEET_METAL] ?: 0) > 0) sawQuarrySheet = true
            val qScrap = GameState(worldSeed = 55L, day = day, location = LocationId.QUARRY)
            val rScrap = GameEngine.mineAtQuarry(qScrap, ItemId.SCRAP, MinigameResult(grade = MinigameGrade.PERFECT))
            assertTrue(rScrap.success)
            if ((rScrap.state.pack[ItemId.SHEET_METAL] ?: 0) > 0) sawQuarrySheet = true
        }
        assertTrue("Expected River Sand side-drop from Quarry Slate", sawQuarrySand)
        assertTrue("Expected rare Sheet Metal side-drop from Quarry", sawQuarrySheet)

        // 5. Sheet Metal counts as 2x Scrap at Hydro Dam & Footbridge; River Sand counts as masonry Stone at Footbridge
        val bridgeState = GameState(
            location = LocationId.MARKET,
            facilities = setOf(FacilityId.IRRIGATION_PUMP),
            harvestCount = 1,
            cash = 0,
            pack = mapOf(ItemId.RIVER_SAND to 3, ItemId.SHEET_METAL to 2)
        )
        val bridgeRes = GameEngine.contributeToFootbridge(bridgeState)
        assertTrue(bridgeRes.success)
        assertEquals(3, bridgeRes.state.footbridgeStone)
        assertEquals(4, bridgeRes.state.footbridgeScrap)
        assertNull(bridgeRes.state.pack[ItemId.RIVER_SAND])
        assertNull(bridgeRes.state.pack[ItemId.SHEET_METAL])

        val damState = GameState(
            location = LocationId.DAM,
            cash = 0,
            pack = mapOf(ItemId.SHEET_METAL to 3)
        )
        val damRes = GameEngine.contributeToHydroDam(damState)
        assertTrue(damRes.success)
        assertEquals(6, damRes.state.damScrap)
        assertNull(damRes.state.pack[ItemId.SHEET_METAL])

        // 6. Rarity, sell-price tier ladder, and per-map Drop Rate Guide completeness!
        assertEquals(ItemRarity.COMMON, ItemId.BLUEGILL.rarity)
        assertEquals(ItemRarity.RARE, ItemId.YELLOW_PERCH.rarity)
        assertEquals(ItemRarity.RARE, ItemId.CHANTERELLE.rarity)
        assertEquals(ItemRarity.RARE, ItemId.SHEET_METAL.rarity)
        assertEquals(ItemRarity.COMMON, ItemId.RIVER_SAND.rarity)
        assertTrue(
            "Proportional sell ladder: Bluegill ($3) < Catfish ($6) < Yellow Perch ($11)",
            (ItemId.BLUEGILL.sellPrice ?: 0) < (ItemId.FISH.sellPrice ?: 0) &&
                (ItemId.FISH.sellPrice ?: 0) < (ItemId.YELLOW_PERCH.sellPrice ?: 0)
        )
        assertEquals(10, ItemId.CHANTERELLE.sellPrice)
        assertEquals(10, ItemId.SHEET_METAL.sellPrice)
        for (loc in LocationId.entries) {
            assertTrue("Expected non-empty Drop Rate Guide for $loc", GameRules.dropTableForLocation(loc).isNotEmpty())
        }
    }

    @Test
    fun learnedBlueprintAllowsUnlimitedRepeatGearCraftingAndReportsActualDuplicatePrice() {
        L10n.lang = AppLang.EN
        var state = GameState(
            location = LocationId.GARAGE,
            cash = 30,
            facilities = setOf(FacilityId.WORKBENCH),
            pack = mapOf(ItemId.BP_FISHING_ROD to 2),
            stash = mapOf(ItemId.LUMBER to 6, ItemId.SCRAP to 6)
        )

        // 1. Learn Blueprint once -> consumes 1 scroll, unlocks permanent Workbench recipe
        val learnRes = GameEngine.learnBlueprint(state, ItemId.BP_FISHING_ROD)
        assertTrue(learnRes.success)
        state = learnRes.state
        assertTrue(GameRules.hasBlueprintLearned(state, ItemId.FISHING_ROD))

        // 2. Learning duplicate scroll reports accurate $15 sell price
        val dupRes = GameEngine.learnBlueprint(state, ItemId.BP_FISHING_ROD)
        assertFalse(dupRes.success)
        assertTrue("Expected $15 duplicate blueprint price in message, got: ${dupRes.message}", dupRes.message.contains("$15"))

        // 3. Craft 3 Fishing Rods consecutively using the single permanent Blueprint unlock!
        repeat(3) { idx ->
            val craftRes = GameEngine.craftTool(state, CraftToolRecipe.FISHING_ROD)
            assertTrue("Craft #${idx + 1} should succeed without ownership cap: ${craftRes.message}", craftRes.success)
            state = craftRes.state
            assertEquals(idx + 1, GameRules.totalOwnedStock(state, ItemId.FISHING_ROD))
        }
        assertEquals(15, state.cash)
    }

    @Test
    fun v3WaterSmelterUpgradesEquipmentSlotsHuntingFishCookingAndFirstAidKit() {
        L10n.lang = AppLang.EN

        // 1. Water stat, Bottle return, Berry drinks, Rain Barrel refill & Hydrated rest bonus
        var state = GameState(
            location = LocationId.GARAGE,
            water = 20,
            stamina = 20,
            health = 70,
            soakedUntilAbsMin = GameRules.nowAbsMin(GameState()) + 90,
            facilities = setOf(FacilityId.RAIN_BARREL, FacilityId.CAMP_STOVE),
            facilityLevels = mapOf(FacilityId.RAIN_BARREL to 1, FacilityId.CAMP_STOVE to 2),
            rainBarrelFilled = true,
            pack = mapOf(
                ItemId.EMPTY_GLASS_BOTTLE to 2,
                ItemId.WILD_BERRY_JUICE to 1,
                ItemId.BERRY_HERBAL_TONIC to 1
            )
        )
        assertTrue(GameRules.isThirsty(state))
        val barrelRes = GameEngine.drinkRainBarrel(state)
        assertTrue(barrelRes.success)
        state = barrelRes.state
        assertEquals(70, state.water)
        assertTrue(GameRules.isHydrated(state))
        assertEquals(2, state.pack[ItemId.CLEAN_WATER_BOTTLE])
        assertNull(state.pack[ItemId.EMPTY_GLASS_BOTTLE])

        // Hydrated rest grants +25 stamina instead of +20!
        val beforeRestStam = state.stamina
        val restRes = GameEngine.restAtHome(state)
        assertTrue(restRes.success)
        assertEquals((beforeRestStam + 25).coerceAtMost(GameState.MAX_STAMINA), restRes.state.stamina)

        // Drinking Berry Herbal Tonic restores water + health, cures Soaked, and returns Empty Glass Bottle!
        val tonicRes = GameEngine.drinkItem(state.copy(water = 20, health = 60), ItemId.BERRY_HERBAL_TONIC)
        assertTrue(tonicRes.success)
        assertEquals(100, tonicRes.state.water)
        assertEquals(80, tonicRes.state.health)
        assertFalse(GameRules.isSoaked(tonicRes.state))
        assertEquals(1, tonicRes.state.pack[ItemId.EMPTY_GLASS_BOTTLE])

        // 2. Quarry Iron Ore + Smelter Kiln Lv.1 -> Lv.2 -> Lv.3 (Iron Bar, Clear Glass, Bottles, Scrap Recycle)
        var mineState = GameState(location = LocationId.QUARRY, stamina = 60, water = 100)
        val oreRes = GameEngine.mineAtQuarry(mineState, ItemId.IRON_ORE, MinigameResult(grade = MinigameGrade.PERFECT, bonusYield = 1))
        assertTrue(oreRes.success)
        assertEquals(3, oreRes.state.pack[ItemId.IRON_ORE])

        var garage = GameState(
            location = LocationId.GARAGE,
            cash = 500,
            facilities = setOf(FacilityId.SMELTER, FacilityId.WORKBENCH, FacilityId.CAMP_STOVE, FacilityId.GARDEN_BED, FacilityId.STASH_SHELVES),
            facilityLevels = mapOf(
                FacilityId.SMELTER to 1,
                FacilityId.WORKBENCH to 1,
                FacilityId.CAMP_STOVE to 1,
                FacilityId.GARDEN_BED to 1,
                FacilityId.STASH_SHELVES to 1
            ),
            stash = mapOf(
                ItemId.IRON_ORE to 4,
                ItemId.RIVER_SAND to 4,
                ItemId.LUMBER to 50,
                ItemId.STONE to 20,
                ItemId.SCRAP to 20,
                ItemId.COPPER_WIRE to 20,
                ItemId.RAW_LEATHER to 20,
                ItemId.HERBS to 10,
                ItemId.PUMP_BEARING to 1,
                ItemId.BLUEGILL to 2,
                ItemId.YELLOW_PERCH to 1,
                ItemId.PRODUCE to 4,
                ItemId.BERRIES to 6,
                ItemId.CLEAN_WATER_BOTTLE to 3,
                ItemId.RAW_VENISON to 2,
                ItemId.RAW_BOAR_MEAT to 2,
                ItemId.CHANTERELLE to 1,
                ItemId.BANDAGE to 2
            )
        )
        // Smelt Iron Bar & Clear Glass -> 2 Empty Bottles
        garage = GameEngine.smeltRecipe(garage, SmeltRecipeId.IRON_BAR).also { assertTrue(it.success) }.state
        garage = GameEngine.smeltRecipe(garage, SmeltRecipeId.CLEAR_GLASS).also { assertTrue(it.success) }.state
        assertTrue(GameRules.totalOwnedStock(garage, ItemId.IRON_BAR) >= 1)
        assertTrue(GameRules.totalOwnedStock(garage, ItemId.CLEAR_GLASS) >= 1)
        garage = GameEngine.smeltRecipe(garage, SmeltRecipeId.GLASS_BOTTLES).also { assertTrue(it.success) }.state
        assertTrue(GameRules.totalOwnedStock(garage, ItemId.EMPTY_GLASS_BOTTLE) >= 2)
        // Scrap recycling requires Smelter Lv.3
        assertFalse(GameEngine.smeltRecipe(garage, SmeltRecipeId.RECYCLE_SCRAP_IRON).success)

        // Upgrade Stash Shelves Lv.1 (80) -> Lv.2 (120) -> Lv.3 (180), Smelter -> Lv.3, Garden -> Lv.3, Stove -> Lv.3, Bench -> Lv.3
        garage = garage.copy(stash = garage.stash + (ItemId.IRON_BAR to 40) + (ItemId.CLEAR_GLASS to 20))
        assertEquals(80, GameRules.stashLimit(garage))
        garage = GameEngine.upgradeFacility(garage, FacilityId.STASH_SHELVES).also { assertTrue(it.success) }.state
        assertEquals(120, GameRules.stashLimit(garage))
        garage = GameEngine.upgradeFacility(garage, FacilityId.STASH_SHELVES).also { assertTrue(it.success) }.state
        assertEquals(180, GameRules.stashLimit(garage))
        assertFalse(GameEngine.upgradeFacility(garage, FacilityId.STASH_SHELVES).success) // Already MAX

        garage = GameEngine.upgradeFacility(garage, FacilityId.SMELTER).also { assertTrue(it.success) }.state
        garage = GameEngine.upgradeFacility(garage, FacilityId.SMELTER).also { assertTrue(it.success) }.state
        assertEquals(3, GameRules.facilityLevel(garage, FacilityId.SMELTER))
        assertTrue(GameEngine.smeltRecipe(garage, SmeltRecipeId.RECYCLE_SCRAP_IRON).success)

        garage = GameEngine.upgradeFacility(garage, FacilityId.GARDEN_BED).also { assertTrue(it.success) }.state
        assertEquals(4, GameRules.gardenHarvestQty(garage))
        assertEquals(2, GameRules.gardenTicksRequired(garage))
        garage = GameEngine.upgradeFacility(garage, FacilityId.GARDEN_BED).also { assertTrue(it.success) }.state
        assertEquals(1, GameRules.gardenTicksRequired(garage))

        // 3. Equipment Slots: Ride Cart & Backpack MUST be equipped to grant capacity; strict over-capacity guard!
        garage = GameEngine.upgradeFacility(garage, FacilityId.WORKBENCH).also { assertTrue(it.success) }.state
        garage = GameEngine.upgradeFacility(garage, FacilityId.WORKBENCH).also { assertTrue(it.success) }.state
        val baseCapW = GameRules.packLimitHalfLb(garage)
        val baseCapS = GameRules.packSlotLimit(garage)

        garage = GameEngine.craftWorkbenchGear(garage, WorkbenchGearRecipe.WOODEN_HAND_CART).also { assertTrue(it.success) }.state
        // Sitting in Pack/Stash gives ZERO capacity bonus!
        assertEquals(baseCapW, GameRules.packLimitHalfLb(garage))
        assertEquals(baseCapS, GameRules.packSlotLimit(garage))

        // Equipping Wooden Hand Cart in Ride slot grants +8 lb (16 half-lb) & +4 slots!
        val cartFromStash = (garage.pack[ItemId.WOODEN_HAND_CART] ?: 0) == 0
        garage = GameEngine.equipItem(garage, ItemId.WOODEN_HAND_CART, fromStash = cartFromStash).also { assertTrue(it.success) }.state
        assertEquals(ItemId.WOODEN_HAND_CART, garage.equippedRide)
        assertEquals(baseCapW + 16, GameRules.packLimitHalfLb(garage))
        assertEquals(baseCapS + 4, GameRules.packSlotLimit(garage))

        // Over-capacity guard blocks unequipping Ride cart when Pack weight exceeds limit without cart!
        val heavyState = garage.copy(pack = mapOf(ItemId.STONE to 7)) // 7 * 6 = 42 half-lb > 32 half-lb base!
        assertFalse("Must refuse unequipping Ride cart when Pack exceeds base capacity", GameEngine.unequipSlot(heavyState, EquipSlot.RIDE).success)

        // Upgrade Backpack to Expedition Pack -> 16 base slots & 30 lb (60 half-lb) base!
        garage = GameEngine.craftWorkbenchGear(garage, WorkbenchGearRecipe.EXPEDITION_PACK).also { assertTrue(it.success) }.state
        val bpFromStash = (garage.pack[ItemId.EXPEDITION_PACK] ?: 0) == 0
        garage = GameEngine.equipItem(garage, ItemId.EXPEDITION_PACK, fromStash = bpFromStash).also { assertTrue(it.success) }.state
        assertEquals(ItemId.EXPEDITION_PACK, garage.equippedBackpack)
        assertEquals(60 + 16, GameRules.packLimitHalfLb(garage))
        assertEquals(16 + 4, GameRules.packSlotLimit(garage))

        // 4. All 6 new Fish & Meat dishes cook cleanly across Stove Lv.1 -> Lv.3
        garage = GameEngine.cookRecipe(garage, CookRecipeId.GRILLED_BLUEGILL).also { assertTrue(it.success) }.state
        garage = GameEngine.cookRecipe(garage, CookRecipeId.ROASTED_VENISON).also { assertTrue(it.success) }.state
        garage = GameEngine.cookRecipe(garage, CookRecipeId.SMOKED_BOAR_JERKY).also { assertTrue(it.success) }.state
        assertFalse(GameEngine.cookRecipe(garage, CookRecipeId.GOLDEN_PERCH_FILLET).success) // Needs Stove Lv.2
        garage = GameEngine.upgradeFacility(garage, FacilityId.CAMP_STOVE).also { assertTrue(it.success) }.state
        garage = GameEngine.cookRecipe(garage, CookRecipeId.GOLDEN_PERCH_FILLET).also { assertTrue(it.success) }.state
        garage = GameEngine.cookRecipe(garage, CookRecipeId.BOAR_HUNTER_STEW).also { assertTrue(it.success) }.state
        assertFalse(GameEngine.cookRecipe(garage, CookRecipeId.CHANTERELLE_VENISON_SKILLET).success) // Needs Stove Lv.3
        garage = GameEngine.upgradeFacility(garage, FacilityId.CAMP_STOVE).also { assertTrue(it.success) }.state
        garage = GameEngine.cookRecipe(garage, CookRecipeId.CHANTERELLE_VENISON_SKILLET).also { assertTrue(it.success) }.state

        // 5. Pine Ridge Woods Hunting (Deer + Boar + Hunter Vest damage halving) & Fishing Rarity Escape
        val woodsNoBow = GameState(location = LocationId.WOODS)
        assertFalse(GameEngine.huntWoods(woodsNoBow, HuntPrey.DEER).success)

        val woodsBow = GameState(
            location = LocationId.WOODS,
            health = 100,
            stamina = 60,
            pack = mapOf(ItemId.HUNTING_BOW to 1)
        )
        val deerBullseye = GameEngine.huntWoods(woodsBow, HuntPrey.DEER, MinigameResult(grade = MinigameGrade.PERFECT))
        assertTrue(deerBullseye.success)
        assertEquals(ItemId.HUNTING_BOW, deerBullseye.state.equippedHand) // Smart auto-equip!
        assertEquals(2, deerBullseye.state.pack[ItemId.RAW_VENISON])
        assertEquals(2, deerBullseye.state.pack[ItemId.RAW_LEATHER])

        // Wild Boar miss charges for -12 HP unarmored, and -6 HP with Leather Hunter Vest!
        val boarChargeUnarmored = GameEngine.huntWoods(woodsBow, HuntPrey.BOAR, MinigameResult(grade = MinigameGrade.HAZARD))
        assertTrue(boarChargeUnarmored.success)
        assertEquals(88, boarChargeUnarmored.state.health)
        assertTrue(boarChargeUnarmored.state.bruised)

        val boarChargeArmored = GameEngine.huntWoods(
            woodsBow.copy(equippedBody = ItemId.LEATHER_HUNTER_VEST),
            HuntPrey.BOAR,
            MinigameResult(grade = MinigameGrade.HAZARD)
        )
        assertTrue(boarChargeArmored.success)
        assertEquals(94, boarChargeArmored.state.health) // -6 HP!

        // Fishing rarity escape: Rare Yellow Perch escapes on HAZARD, Common Bluegill still caught
        val damFish = GameState(location = LocationId.DAM, equippedHand = ItemId.FISHING_ROD, stamina = 60)
        val perchEscape = GameEngine.fishAtWater(damFish, MinigameResult(grade = MinigameGrade.HAZARD), preRolledSpecies = ItemId.YELLOW_PERCH)
        assertTrue(perchEscape.success)
        assertNull("Rare Yellow Perch should escape when fishing tension fails", perchEscape.state.pack[ItemId.YELLOW_PERCH])

        val bluegillSafe = GameEngine.fishAtWater(damFish, MinigameResult(grade = MinigameGrade.HAZARD), preRolledSpecies = ItemId.BLUEGILL)
        assertTrue(bluegillSafe.success)
        assertEquals(1, bluegillSafe.state.pack[ItemId.BLUEGILL])

        // 6. Physical First Aid Kit at Bell's Market (paid & FREE from Mae) + portable heal!
        val market = GameState(
            location = LocationId.MARKET,
            minuteOfDay = 10 * 60,
            health = 25,
            stamina = 30,
            bruised = true,
            soakedUntilAbsMin = GameRules.nowAbsMin(GameState(minuteOfDay = 10 * 60)) + 60,
            cash = 20,
            flags = setOf("mae.free_aid_available")
        )
        val kitFree = GameEngine.receiveFirstAid(market)
        assertTrue(kitFree.success)
        assertEquals(20, kitFree.state.cash) // Free from Mae!
        assertEquals(1, kitFree.state.pack[ItemId.FIRST_AID_KIT])
        assertEquals(25, kitFree.state.health) // Portable item, not auto-consumed!

        val healed = GameEngine.useMedicalItem(kitFree.state, ItemId.FIRST_AID_KIT)
        assertTrue(healed.success)
        assertEquals(95, healed.state.health)
        assertEquals(45, healed.state.stamina)
        assertFalse(healed.state.bruised)
        assertFalse(GameRules.isSoaked(healed.state))

        // 7. Codec round-trip preserves every new v3.0.0 field cleanly!
        val encoded = GameStateCodec.encode(garage)
        val decoded = GameStateCodec.decode(encoded)
        assertEquals(garage.water, decoded.water)
        assertEquals(garage.facilityLevels, decoded.facilityLevels)
        assertEquals(garage.equippedBackpack, decoded.equippedBackpack)
        assertEquals(garage.equippedRide, decoded.equippedRide)
        assertEquals(garage.equippedHand, decoded.equippedHand)
        assertEquals(garage.equippedBody, decoded.equippedBody)
    }
}
