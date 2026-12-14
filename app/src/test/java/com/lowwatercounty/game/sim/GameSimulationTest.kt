package com.lowwatercounty.game.sim

import org.junit.Assert.*
import org.junit.Test

class GameSimulationTest {

    @Test
    fun g1_firstPlayableLoopAndCodecRoundTrip() {
        var state = GameState()
        assertEquals(1, state.day)
        assertEquals(420, state.minuteOfDay) // 7:00 AM
        assertEquals(LocationId.GARAGE, state.location)
        assertEquals(25, state.cash)

        // Hear radio report
        val radio = GameEngine.listenToRadio(state)
        assertTrue(radio.success)
        assertTrue("tutorial.radio_heard" in radio.state.flags)
        state = radio.state

        // Pack 1 ration from stash
        val packed = GameEngine.loadFromStash(state, ItemId.RATION, 1)
        assertTrue(packed.success)
        assertEquals(1, packed.state.pack[ItemId.RATION])
        state = packed.state

        // Walk 40 minutes to rail yard (4 stamina)
        val arrive = GameEngine.travelTo(state, LocationId.RAIL_YARD)
        assertTrue(arrive.success)
        assertEquals(LocationId.RAIL_YARD, arrive.state.location)
        assertEquals(460, arrive.state.minuteOfDay) // 7:40 AM
        assertEquals(56, arrive.state.stamina)
        assertEquals(15, arrive.xpGained) // first discovery
        state = arrive.state

        // June is present during Low Water
        assertEquals(LocationId.RAIL_YARD, GameRules.npcLocation(state, NpcId.JUNE))

        // Accept June's shared search
        val accept = GameEngine.handleDialogueOutcome(state, "june.share.accept")
        assertTrue(accept.success)
        state = accept.state

        // Search exposed blue boxcar -> guaranteed bearing + bonus scrap + pending share decision
        val search = GameEngine.searchBlueBoxcar(state)
        assertTrue(search.success)
        assertTrue(search.state.pendingShareDecision)
        assertEquals(1, search.state.boxcarRemainingItems[ItemId.PUMP_BEARING])
        state = search.state

        // Honor share with June
        val share = GameEngine.resolveJuneShare(state, honorPromise = true)
        assertTrue(share.success)
        assertFalse(share.state.pendingShareDecision)
        assertEquals(1, share.state.npcTrust[NpcId.JUNE])
        assertTrue("june.share.kept" in share.state.flags)
        state = share.state

        // Take Pump Bearing
        val take = GameEngine.takeLootItem(state, fromBoxcar = true, spotIndex = 0, item = ItemId.PUMP_BEARING, qty = 1)
        assertTrue(take.success)
        assertEquals(1, take.state.pack[ItemId.PUMP_BEARING])
        state = take.state

        // Return home and unload
        val home = GameEngine.travelTo(state, LocationId.GARAGE)
        assertTrue(home.success)
        state = home.state
        val unload = GameEngine.unloadAllToStash(state)
        assertTrue(unload.success)
        state = unload.state
        assertTrue(ItemId.PUMP_BEARING in state.questStash)

        // Simulate force-close & restore via codec
        val encoded = GameStateCodec.encode(state)
        val restored = GameStateCodec.decode(encoded)
        assertEquals(state, restored)
    }

    @Test
    fun g2_fullChapterWithoutDebugGrantsAndBridgeShortcut() {
        var state = GameState()

        // Build Garden Bed from opening kit (2 lumber, 1 scrap, $5) -> leaves 1 scrap, $20
        state = GameEngine.buildFacility(state, FacilityId.GARDEN_BED).also { assertTrue(it.success) }.state
        assertEquals(1, state.stash[ItemId.SCRAP])
        assertEquals(20, state.cash)

        // Plant opening seed packet and water
        state = GameEngine.plantCrop(state).also { assertTrue(it.success) }.state
        state = GameEngine.waterPlot(state).also { assertTrue(it.success) }.state

        // Miss Day 1 Low Water intentionally by sleeping to Day 2
        state = GameEngine.sleepAtHome(state).state
        assertEquals(2, state.day)
        assertEquals(1, state.garden.growthTicks)
        assertFalse(state.garden.wateredToday)

        // Water Day 2 -> Day 3 ripe!
        state = GameEngine.waterPlot(state).also { assertTrue(it.success) }.state
        state = GameEngine.sleepAtHome(state).state
        assertEquals(3, state.day)
        assertEquals(2, state.garden.growthTicks)

        // Harvest 3 produce
        state = GameEngine.harvestPlot(state).also { assertTrue(it.success) }.state
        assertEquals(1, state.harvestCount)
        assertEquals(3, state.stash[ItemId.PRODUCE])

        // Gather lumber & scrap at quarry to build Workbench & buy spare Pump Bearing at Market ($12)
        // Travel Garage -> Quarry (15 + 25 = 40 min, 8 stamina)
        state = GameEngine.travelTo(state, LocationId.QUARRY).also { assertTrue(it.success) }.state
        state = GameEngine.mineAtQuarry(state, ItemId.LUMBER).also { assertTrue(it.success) }.state
        state = GameEngine.mineAtQuarry(state, ItemId.LUMBER).also { assertTrue(it.success) }.state
        state = GameEngine.mineAtQuarry(state, ItemId.SCRAP).also { assertTrue(it.success) }.state
        state = GameEngine.mineAtQuarry(state, ItemId.SCRAP).also { assertTrue(it.success) }.state
        state = GameEngine.travelTo(state, LocationId.GARAGE).also { assertTrue(it.success) }.state
        state = GameEngine.unloadAllToStash(state).also { assertTrue(it.success) }.state

        // Build Workbench (4 lumber, 4 scrap, $10) -> leaves 1 scrap, $10
        state = GameEngine.buildFacility(state, FacilityId.WORKBENCH).also { assertTrue(it.success) }.state
        assertTrue(FacilityId.WORKBENCH in state.facilities)
        assertEquals(1, state.stash[ItemId.SCRAP])
        assertEquals(10, state.cash)

        // Sell 3 Produce at Bell's Market for $12 -> cash $22, buy spare Pump Bearing ($12) -> cash $10
        state = GameEngine.sleepAtHome(state).state // Day 4, 7 AM
        state = GameEngine.restAtHome(state).state  // 7:30 AM
        state = GameEngine.restAtHome(state).state  // 8:00 AM (Market open!)
        state = GameEngine.loadFromStash(state, ItemId.PRODUCE, 3).also { assertTrue(it.success) }.state
        state = GameEngine.travelTo(state, LocationId.MARKET).also { assertTrue(it.success) }.state
        assertTrue(GameRules.isMarketStaffed(state))
        state = GameEngine.sellToMarket(state, ItemId.PRODUCE, 3).also { assertTrue(it.success) }.state
        assertEquals(22, state.cash)
        state = GameEngine.buyFromMarket(state, ItemId.PUMP_BEARING, 1).also { assertTrue(it.success) }.state
        assertEquals(10, state.cash)

        // Grab 2 scrap at quarry, return home, unload, build Irrigation Pump!
        state = GameEngine.travelTo(state, LocationId.QUARRY).also { assertTrue(it.success) }.state
        state = GameEngine.mineAtQuarry(state, ItemId.SCRAP).also { assertTrue(it.success) }.state
        state = GameEngine.travelTo(state, LocationId.GARAGE).also { assertTrue(it.success) }.state
        state = GameEngine.unloadAllToStash(state).also { assertTrue(it.success) }.state

        val pumpRes = GameEngine.buildFacility(state, FacilityId.IRRIGATION_PUMP)
        assertTrue(pumpRes.success)
        assertEquals("Pump restored. Your garden will be watered at dawn.", pumpRes.message)
        state = pumpRes.state

        // Verify Market -> Rail Yard before bridge is 55 min
        val beforeBridge = CountyGraph.findShortestRoute(LocationId.MARKET, LocationId.RAIL_YARD, bridgeOpen = false, wellFed = false)
        assertEquals(55, beforeBridge.totalMinutes)
        assertNotNull(beforeBridge.alternateNote)

        // Complete Footbridge contributions (simulate gathered stock in batches)
        state = state.copy(
            location = LocationId.MARKET,
            cash = 45,
            pack = mapOf(ItemId.LUMBER to 16, ItemId.STONE to 10, ItemId.SCRAP to 8)
        )
        state = GameEngine.contributeToFootbridge(state).also { assertTrue(it.success) }.state
        assertTrue(GameRules.isFootbridgeReadyToBuild(state))
        state = GameEngine.completeFootbridge(state).also { assertTrue(it.success) }.state

        // Reload and verify Market -> Rail Yard is permanently 15 minutes
        val reloaded = GameStateCodec.decode(GameStateCodec.encode(state))
        assertTrue(GameRules.isBridgeOpen(reloaded))
        val afterBridge = GameRules.walkPlan(reloaded.copy(location = LocationId.MARKET), LocationId.RAIL_YARD)
        assertEquals(15, afterBridge.totalMinutes)
        assertTrue(afterBridge.usesBridge)
    }

    @Test
    fun g3_maeQuarryCallScheduleAndNoDuplicateXpOrCropTick() {
        // Day 2, 10:00 AM -> Quarry Call active -> Mae is at Quarry, Market unstaffed
        val stateDay2 = GameState(day = 2, minuteOfDay = 10 * 60)
        assertTrue(GameRules.isQuarryCallActive(stateDay2))
        assertEquals(LocationId.QUARRY, GameRules.npcLocation(stateDay2, NpcId.MAE))
        assertFalse(GameRules.isMarketStaffed(stateDay2))

        // After 3:00 PM -> Mae returns to Market until 6:00 PM
        val afterTimeout = stateDay2.copy(minuteOfDay = 15 * 60 + 5)
        assertFalse(GameRules.isQuarryCallActive(afterTimeout))
        assertEquals(LocationId.MARKET, GameRules.npcLocation(afterTimeout, NpcId.MAE))
        assertTrue(GameRules.isMarketStaffed(afterTimeout))

        // Crop never gets 2 ticks on one day even when hand-watered + pump repaired
        var cropState = GameState(
            facilities = setOf(FacilityId.GARDEN_BED, FacilityId.IRRIGATION_PUMP),
            garden = GardenPlotState(hasCrop = true, growthTicks = 0, wateredToday = true, lastGrowthDay = 1, plantedDay = 1)
        )
        cropState = GameEngine.sleepAtHome(cropState).state
        assertEquals(2, cropState.day)
        assertEquals(1, cropState.garden.growthTicks) // Strictly 1 tick, NOT 2!
        assertTrue(cropState.garden.wateredToday)     // Pump watered at dawn for Day 2's interval

        // Next dawn -> 2 ticks (ripe)
        cropState = GameEngine.sleepAtHome(cropState).state
        assertEquals(3, cropState.day)
        assertEquals(2, cropState.garden.growthTicks)

        // 30 game days without reset or mandatory upkeep
        var longRun = GameState()
        repeat(30) {
            longRun = GameEngine.sleepAtHome(longRun).state
        }
        assertEquals(31, longRun.day)
        assertEquals(25, longRun.cash) // zero upkeep deducted during absence
    }

    @Test
    fun rescueRemovesHalfOrdinaryHeaviestFirstBreakingTiesByIdAndProtectsQuestBearing() {
        // Pack: 1 Stone (4 halfLb), 2 Lumber (3 halfLb), 1 Pump Bearing (protected!), 1 Ration (2 halfLb), 1 Scrap (2 halfLb)
        // Eligible ordinary units: Stone(1) + Lumber(2) + Ration(1) + Scrap(1) = 5 units -> lose floor(5/2) = 2 units
        // Heaviest first: 1 Stone (4 halfLb), then 1 Lumber (3 halfLb) -> total 2 lost!
        val state = GameState(
            location = LocationId.RAIL_YARD,
            health = 0,
            stamina = 0,
            cash = 42,
            pack = mapOf(
                ItemId.STONE to 1,
                ItemId.LUMBER to 2,
                ItemId.PUMP_BEARING to 1,
                ItemId.RATION to 1,
                ItemId.SCRAP to 1
            )
        )
        val preview = GameRules.previewRescueLoss(state)
        assertEquals(5, preview.totalEligibleUnits)
        assertEquals(2, preview.unitsLostCount)
        assertEquals(mapOf(ItemId.STONE to 1, ItemId.LUMBER to 1), preview.itemsLost)

        val rescued = GameEngine.executeRescue(state).state
        assertEquals(LocationId.GARAGE, rescued.location)
        assertEquals(40, rescued.health)
        assertEquals(60, rescued.stamina)
        assertEquals(42, rescued.cash)
        assertEquals(1, rescued.pack[ItemId.PUMP_BEARING]) // Quest item survived!
        assertEquals(1, rescued.pack[ItemId.LUMBER])
        assertNull(rescued.pack[ItemId.STONE])
    }

    @Test
    fun tieBreakByItemIdOnRescue() {
        // Produce (id "produce", 2 halfLb), Ration (id "ration", 2 halfLb), Scrap (id "scrap", 2 halfLb) -> 3 units -> lose 1
        // Alphabetically: "produce" < "ration" < "scrap" -> loses 1 Produce
        val state = GameState(
            location = LocationId.QUARRY,
            pack = mapOf(ItemId.SCRAP to 1, ItemId.RATION to 1, ItemId.PRODUCE to 1)
        )
        val preview = GameRules.previewRescueLoss(state)
        assertEquals(mapOf(ItemId.PRODUCE to 1), preview.itemsLost)
    }

    @Test
    fun cartLoanOverdueRemovesBonusWithoutDeletingPossessionsAndRepairsWith2Lumber() {
        var state = GameState(location = LocationId.QUARRY, minuteOfDay = 14 * 60)
        // Borrow cart
        state = GameEngine.handleDialogueOutcome(state, "eli.loan.accept").also { assertTrue(it.success) }.state
        assertEquals(56, GameRules.packLimitHalfLb(state)) // 20 + 8 = 28 lb = 56 halfLb

        // Pack 21 lb of lumber (14 * 1.5 lb = 42 halfLb, exceeds 20 lb base limit!)
        state = state.copy(pack = mapOf(ItemId.LUMBER to 14))
        // Advance past 6:00 PM -> overdue
        state = GameEngine.advanceTime(state, 5 * 60)
        assertTrue("eli.loan.overdue" in state.flags)
        assertEquals(-1, state.npcTrust[NpcId.ELI])
        assertEquals(40, GameRules.packLimitHalfLb(state)) // Back to 20 lb
        assertEquals(14, state.pack[ItemId.LUMBER])        // Never deletes possessions!

        // Repay with 2 Lumber
        state = GameEngine.handleDialogueOutcome(state, "eli.loan.repair").also { assertTrue(it.success) }.state
        assertFalse("eli.loan.overdue" in state.flags)
        assertEquals(12, state.pack[ItemId.LUMBER])
    }

    @Test
    fun overstayingLowWaterPastNoonYieldsSoakedAndNoLoot() {
        val state = GameState(day = 1, minuteOfDay = 11 * 60 + 50, location = LocationId.RAIL_YARD)
        val res = GameEngine.searchBlueBoxcar(state)
        assertTrue(res.success)
        assertTrue(GameRules.isSoaked(res.state))
        assertEquals(90, GameRules.soakedRemainingMin(res.state))
        assertTrue(res.state.boxcarRemainingItems.isEmpty())
    }

    @Test
    fun contestedCrateBraceAndInsightPeacefulResolution() {
        // Test Insight 2 peaceful resolution
        val insightState = GameState(
            day = 2,
            location = LocationId.RAIL_YARD,
            skills = mapOf(SkillId.STRENGTH to 1, SkillId.MECHANICS to 1, SkillId.INSIGHT to 2),
            pendingConflict = ContestedCrateState(spotIndex = 0)
        )
        val peaceful = GameEngine.resolveContestedTalk(insightState)
        assertTrue(peaceful.success)
        assertNull(peaceful.state.pendingConflict)
        assertEquals(2, peaceful.state.yardSpots[0]?.searchedDay)

        // Test Brace cannot stack
        val bracedState = GameState(
            day = 2,
            location = LocationId.RAIL_YARD,
            pendingConflict = ContestedCrateState(spotIndex = 0, braced = true)
        )
        val secondBrace = GameEngine.resolveContestedBrace(bracedState)
        assertFalse(secondBrace.success)
    }

    @Test
    fun mechanicsRank3ReducesPersonalBuildTimeBy10Minutes() {
        val base = GameState()
        assertEquals(30, GameRules.buildDurationMinutes(base, FacilityId.GARDEN_BED))
        assertEquals(45, GameRules.buildDurationMinutes(base, FacilityId.WORKBENCH))

        val mech3 = base.copy(skills = base.skills + (SkillId.MECHANICS to 3))
        assertEquals(20, GameRules.buildDurationMinutes(mech3, FacilityId.GARDEN_BED))
        assertEquals(35, GameRules.buildDurationMinutes(mech3, FacilityId.WORKBENCH))
        assertEquals(120, GameRules.buildDurationMinutes(mech3, FacilityId.COUNTY_FOOTBRIDGE)) // community project unchanged
    }
}
