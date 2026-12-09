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

        // Mark tutorial guide seen & verify v1.0.0 schema codec round-trip compatibility
        val seen = GameEngine.markTutorialGuideSeen(fresh)
        assertEquals(1, seen.schemaVersion)
        assertTrue("tutorial.guide_seen" in seen.flags)
        val decoded = GameStateCodec.decode(GameStateCodec.encode(seen))
        assertEquals(seen, decoded)
    }
}
