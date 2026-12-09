package com.lowwatercounty.game.sim

object GameRules {
    fun nowAbsMin(state: GameState): Int = GameClock.absoluteMinutes(state.day, state.minuteOfDay)

    fun isWellFed(state: GameState): Boolean = nowAbsMin(state) < state.wellFedUntilAbsMin

    fun wellFedRemainingMin(state: GameState): Int =
        (state.wellFedUntilAbsMin - nowAbsMin(state)).coerceAtLeast(0)

    fun isSoaked(state: GameState): Boolean = nowAbsMin(state) < state.soakedUntilAbsMin

    fun soakedRemainingMin(state: GameState): Int =
        (state.soakedUntilAbsMin - nowAbsMin(state)).coerceAtLeast(0)

    fun isRested(state: GameState): Boolean = state.restedCharges > 0

    fun isBridgeOpen(state: GameState): Boolean =
        FacilityId.COUNTY_FOOTBRIDGE in state.facilities || "footbridge_complete" in state.flags

    fun isPumpRepaired(state: GameState): Boolean =
        FacilityId.IRRIGATION_PUMP in state.facilities

    fun hasPersonalCart(state: GameState): Boolean =
        FacilityId.FIELD_CART in state.facilities

    fun hasActiveLoanedCart(state: GameState): Boolean =
        state.cartLoanActiveDay == state.day && state.minuteOfDay < 18 * 60 && !hasPersonalCart(state)

    fun hasQuestProtectedBearingInPack(state: GameState): Boolean =
        !isPumpRepaired(state) && (state.pack[ItemId.PUMP_BEARING] ?: 0) > 0

    fun packWeightHalfLb(state: GameState): Int =
        state.pack.entries.sumOf { (item, qty) -> item.weightHalfLb * qty }

    fun packLimitHalfLb(state: GameState): Int {
        val strRank = state.skills[SkillId.STRENGTH] ?: 1
        var halfLb = (16 + 4 * (strRank - 1)) * 2
        if (hasPersonalCart(state) || hasActiveLoanedCart(state)) {
            halfLb += 12 // +6 lb, mutually exclusive
        }
        if (state.bruised) {
            halfLb -= 4 // -2 lb
        }
        return halfLb.coerceAtLeast(4)
    }

    fun slotsRequiredForQuantity(item: ItemId, qty: Int): Int =
        if (qty <= 0) 0 else (qty + item.maxStack - 1) / item.maxStack

    fun packSlotsUsed(state: GameState): Int =
        state.pack.entries.sumOf { (item, qty) -> slotsRequiredForQuantity(item, qty) }

    fun packSlotLimit(state: GameState): Int {
        val strRank = state.skills[SkillId.STRENGTH] ?: 1
        var slots = 8 + 2 * (strRank - 1)
        if (hasPersonalCart(state) || hasActiveLoanedCart(state)) {
            slots += 4
        }
        return slots
    }

    fun packSlotsAfterAdding(state: GameState, item: ItemId, qty: Int): Int {
        if (qty <= 0) return packSlotsUsed(state)
        val currentQty = state.pack[item] ?: 0
        val currentItemSlots = slotsRequiredForQuantity(item, currentQty)
        val newItemSlots = slotsRequiredForQuantity(item, currentQty + qty)
        return packSlotsUsed(state) - currentItemSlots + newItemSlots
    }

    fun canFitInPack(state: GameState, item: ItemId, qty: Int): Boolean {
        if (qty <= 0) return true
        val weightOk = packWeightHalfLb(state) + item.weightHalfLb * qty <= packLimitHalfLb(state)
        val slotsOk = packSlotsAfterAdding(state, item, qty) <= packSlotLimit(state)
        return weightOk && slotsOk
    }

    fun maxQuantityFitInPack(state: GameState, item: ItemId, maxAvailable: Int): Int {
        if (maxAvailable <= 0) return 0
        val freeWeight = (packLimitHalfLb(state) - packWeightHalfLb(state)).coerceAtLeast(0)
        val maxByWeight = if (item.weightHalfLb > 0) freeWeight / item.weightHalfLb else maxAvailable
        val currentQty = state.pack[item] ?: 0
        val otherSlots = packSlotsUsed(state) - slotsRequiredForQuantity(item, currentQty)
        val allowedSlotsForItem = (packSlotLimit(state) - otherSlots).coerceAtLeast(0)
        val maxAddBySlots = (allowedSlotsForItem * item.maxStack - currentQty).coerceAtLeast(0)
        return minOf(maxAvailable, maxByWeight, maxAddBySlots)
    }

    fun packFitFailureReason(state: GameState, item: ItemId, qty: Int): String? {
        if (qty <= 0) return null
        val addWeight = item.weightHalfLb * qty
        val weightExceeds = packWeightHalfLb(state) + addWeight > packLimitHalfLb(state)
        val slotsAfter = packSlotsAfterAdding(state, item, qty)
        val slotLimit = packSlotLimit(state)
        val slotsExceed = slotsAfter > slotLimit
        return when {
            weightExceeds && slotsExceed ->
                "Exceeds weight limit (${GameClock.formatWeightHalfLb(packLimitHalfLb(state))} lb) and pack slots ($slotsAfter/$slotLimit)."
            weightExceeds ->
                "Exceeds ${GameClock.formatWeightHalfLb(packLimitHalfLb(state))} lb weight limit (needs ${GameClock.formatWeightHalfLb(addWeight)} lb free)."
            slotsExceed ->
                "No free backpack slots ($slotsAfter/$slotLimit needed; ${item.displayName} stacks up to ${item.maxStack}/slot)."
            else -> null
        }
    }

    fun isPackOverCapacity(state: GameState): Boolean =
        packWeightHalfLb(state) > packLimitHalfLb(state) || packSlotsUsed(state) > packSlotLimit(state)

    fun exchangeProduceFailureReason(state: GameState): String? {
        val produce = state.pack[ItemId.PRODUCE] ?: 0
        if (produce <= 0) {
            return "Bring at least 1 Produce in your pack to exchange for 1 Ration."
        }
        val oldSlots = packSlotsUsed(state)
        val afterPack = state.pack.toMutableMap()
        if (produce <= 1) afterPack.remove(ItemId.PRODUCE) else afterPack[ItemId.PRODUCE] = produce - 1
        afterPack[ItemId.RATION] = (afterPack[ItemId.RATION] ?: 0) + 1
        val newSlots = afterPack.entries.sumOf { (item, qty) -> slotsRequiredForQuantity(item, qty) }
        val slotLimit = packSlotLimit(state)
        if (newSlots > slotLimit && newSlots > oldSlots) {
            return "Needs 1 free backpack slot for Ration while keeping remaining Produce ($newSlots/$slotLimit slots). Free a slot first."
        }
        return null
    }

    fun canExchangeProduceForRation(state: GameState): Boolean =
        exchangeProduceFailureReason(state) == null

    fun buildPackGridSlots(
        state: GameState,
        sortByWeightDesc: Boolean = false,
        categoryFilter: ItemCategory? = null
    ): List<PackSlot> {
        val ordered = state.pack.entries
            .filter { (_, qty) -> qty > 0 }
            .filter { (item, _) -> categoryFilter == null || item.category == categoryFilter }
            .sortedWith(
                if (sortByWeightDesc) {
                    compareByDescending<Map.Entry<ItemId, Int>> { it.key.weightHalfLb * it.value }
                        .thenByDescending { it.key.weightHalfLb }
                        .thenBy { it.key.displayName }
                } else {
                    compareBy<Map.Entry<ItemId, Int>> { categorySortRank(it.key.category) }
                        .thenBy { it.key.displayName }
                }
            )

        val slots = mutableListOf<PackSlot>()
        var protectedMarked = false
        for ((item, totalQty) in ordered) {
            var remaining = totalQty
            while (remaining > 0) {
                val stackQty = minOf(remaining, item.maxStack)
                val questProt = item == ItemId.PUMP_BEARING && !isPumpRepaired(state) && !protectedMarked
                if (questProt) protectedMarked = true
                slots.add(
                    PackSlot(
                        slotIndex = slots.size,
                        item = item,
                        quantity = stackQty,
                        maxStack = item.maxStack,
                        isQuestProtected = questProt
                    )
                )
                remaining -= stackQty
            }
        }

        val targetTotal = if (categoryFilter == null) {
            maxOf(packSlotLimit(state), slots.size)
        } else {
            val minGrid = ((slots.size + 3) / 4).coerceAtLeast(1) * 4
            maxOf(minGrid, 4)
        }
        while (slots.size < targetTotal) {
            slots.add(PackSlot(slotIndex = slots.size, item = null, quantity = 0, maxStack = 0))
        }
        return slots
    }

    fun buildStashGridSlots(
        state: GameState,
        sortByWeightDesc: Boolean = false,
        categoryFilter: ItemCategory? = null
    ): List<PackSlot> {
        val slots = mutableListOf<PackSlot>()
        // Quest stash items appear first with protected marker
        for (q in state.questStash.sortedBy { it.displayName }) {
            if (categoryFilter == null || q.category == categoryFilter) {
                slots.add(
                    PackSlot(
                        slotIndex = slots.size,
                        item = q,
                        quantity = 1,
                        maxStack = q.maxStack,
                        isQuestProtected = true
                    )
                )
            }
        }
        val ordered = state.stash.entries
            .filter { (_, qty) -> qty > 0 }
            .filter { (item, _) -> categoryFilter == null || item.category == categoryFilter }
            .sortedWith(
                if (sortByWeightDesc) {
                    compareByDescending<Map.Entry<ItemId, Int>> { it.key.weightHalfLb * it.value }
                        .thenBy { it.key.displayName }
                } else {
                    compareBy<Map.Entry<ItemId, Int>> { categorySortRank(it.key.category) }
                        .thenBy { it.key.displayName }
                }
            )
        for ((item, totalQty) in ordered) {
            var remaining = totalQty
            while (remaining > 0) {
                val stackQty = minOf(remaining, item.maxStack)
                slots.add(
                    PackSlot(
                        slotIndex = slots.size,
                        item = item,
                        quantity = stackQty,
                        maxStack = item.maxStack,
                        isQuestProtected = false
                    )
                )
                remaining -= stackQty
            }
        }
        val targetTotal = maxOf(8, ((slots.size + 3) / 4) * 4)
        while (slots.size < targetTotal) {
            slots.add(PackSlot(slotIndex = slots.size, item = null, quantity = 0, maxStack = 0))
        }
        return slots
    }

    private fun categorySortRank(cat: ItemCategory): Int = when (cat) {
        ItemCategory.QUEST -> 0
        ItemCategory.SUPPLY -> 1
        ItemCategory.PRODUCE -> 2
        ItemCategory.MATERIAL -> 3
    }

    fun stashOrdinaryCount(state: GameState): Int = state.stash.values.sum()

    fun stashWeightHalfLb(state: GameState): Int =
        state.stash.entries.sumOf { (item, qty) -> item.weightHalfLb * qty } +
            state.questStash.sumOf { it.weightHalfLb }

    fun stashLimit(state: GameState): Int =
        GameState.BASE_STASH_CAPACITY +
            if (FacilityId.STASH_SHELVES in state.facilities) GameState.SHELVES_BONUS_CAPACITY else 0

    fun totalOwnedStock(state: GameState, item: ItemId): Int =
        stashStockOf(state, item) + (state.pack[item] ?: 0)

    fun canBuildFacilityAfterUnload(state: GameState, facility: FacilityId, useJuneService: Boolean = false): Boolean {
        if (state.location != LocationId.GARAGE || facility in state.facilities) return false
        if (facility == FacilityId.COUNTY_FOOTBRIDGE) return false
        if ((facility == FacilityId.IRRIGATION_PUMP || facility == FacilityId.FIELD_CART) &&
            FacilityId.WORKBENCH !in state.facilities
        ) return false
        if (facility == FacilityId.FIELD_CART) {
            val mech = state.skills[SkillId.MECHANICS] ?: 1
            if (!useJuneService && mech < 2) return false
            if (useJuneService && !canUseJuneCartService(state)) return false
        }
        val cashCost = if (facility == FacilityId.FIELD_CART) fieldCartCashCost(state, useJuneService) else facility.cashCost
        if (state.cash < cashCost) return false

        var needsUnload = false
        var ordinaryUnitsToUnload = 0
        for ((item, req) in facility.materials) {
            val inStash = stashStockOf(state, item)
            if (inStash < req) {
                val deficit = req - inStash
                val inPack = state.pack[item] ?: 0
                if (inPack < deficit) return false
                needsUnload = true
                val goesToQuestStash = item == ItemId.PUMP_BEARING && !isPumpRepaired(state) && ItemId.PUMP_BEARING !in state.questStash
                ordinaryUnitsToUnload += if (goesToQuestStash) (deficit - 1).coerceAtLeast(0) else deficit
            }
        }
        if (!needsUnload) return false
        val freeStash = stashLimit(state) - stashOrdinaryCount(state)
        return freeStash >= ordinaryUnitsToUnload
    }

    fun activeEvent(state: GameState): EventId? =
        EventId.entries.firstOrNull { it.isActive(state.day, state.minuteOfDay) }

    fun isLowWaterOpen(state: GameState): Boolean =
        EventId.LOW_WATER.isActive(state.day, state.minuteOfDay)

    fun isQuarryCallActive(state: GameState): Boolean =
        EventId.QUARRY_CALL.isActive(state.day, state.minuteOfDay)

    fun isMarketRunActive(state: GameState): Boolean =
        EventId.MARKET_RUN.isActive(state.day, state.minuteOfDay)

    fun isEventCompletedToday(state: GameState, event: EventId): Boolean =
        "${event.id}_${state.day}" in state.completedEventKeys

    fun npcLocation(state: GameState, npc: NpcId): LocationId {
        // Priority 1: Active event role
        when (npc) {
            NpcId.JUNE -> if (isLowWaterOpen(state)) return LocationId.RAIL_YARD
            NpcId.MAE -> if (isQuarryCallActive(state)) return LocationId.QUARRY
            NpcId.ELI -> Unit
        }
        // Priority 2: Daily schedule
        val min = state.minuteOfDay
        return when (npc) {
            NpcId.JUNE -> when {
                min in (7 * 60) until (12 * 60) -> LocationId.GARAGE
                min in (12 * 60) until (18 * 60) -> LocationId.RAIL_YARD
                else -> LocationId.GARAGE
            }
            NpcId.ELI -> when {
                min in (7 * 60) until (17 * 60) -> LocationId.QUARRY
                min in (17 * 60) until (19 * 60) -> LocationId.MARKET
                else -> LocationId.GARAGE
            }
            NpcId.MAE -> when {
                min in (8 * 60) until (18 * 60) -> LocationId.MARKET
                else -> LocationId.GARAGE
            }
        }
    }

    fun residentsAt(state: GameState, location: LocationId): List<NpcId> =
        NpcId.entries.filter { npcLocation(state, it) == location }

    fun isMarketStaffed(state: GameState): Boolean =
        npcLocation(state, NpcId.MAE) == LocationId.MARKET &&
            state.minuteOfDay in (8 * 60) until (18 * 60)

    fun marketChalkboardText(state: GameState): String = when {
        isQuarryCallActive(state) ->
            "Mae is at the quarry. Returns at 3:00 PM. The drop box is open."
        state.minuteOfDay < 8 * 60 ->
            "Counter closed until 8:00 AM. The drop box is open."
        state.minuteOfDay >= 18 * 60 ->
            "Counter closed for the night. Opens 8:00 AM. The drop box is open."
        else ->
            "Counter is staffed by Mae until 6:00 PM."
    }

    fun searchStaminaCost(state: GameState): Int {
        var cost = 6
        if (isRested(state)) cost -= 2
        if (isSoaked(state)) cost += 2
        return cost.coerceAtLeast(0)
    }

    fun mineStaminaCost(state: GameState): Int {
        var cost = 8
        if (isRested(state)) cost -= 2
        return cost.coerceAtLeast(0)
    }

    fun walkPlan(state: GameState, destination: LocationId): RoutePlan =
        CountyGraph.findShortestRoute(
            from = state.location,
            to = destination,
            bridgeOpen = isBridgeOpen(state),
            wellFed = isWellFed(state)
        )

    fun buildDurationMinutes(state: GameState, facility: FacilityId): Int {
        if (facility == FacilityId.COUNTY_FOOTBRIDGE) return facility.baseMinutes
        val mech = state.skills[SkillId.MECHANICS] ?: 1
        return if (mech >= 3) (facility.baseMinutes - 10).coerceAtLeast(10) else facility.baseMinutes
    }

    fun fieldCartCashCost(state: GameState, useJuneService: Boolean): Int =
        if (useJuneService) FacilityId.FIELD_CART.cashCost + 5 else FacilityId.FIELD_CART.cashCost

    fun canUseJuneCartService(state: GameState): Boolean =
        (state.npcTrust[NpcId.JUNE] ?: 0) >= 1

    fun pushBackSuccessPercent(state: GameState): Int = when (state.skills[SkillId.STRENGTH] ?: 1) {
        1 -> 50
        2 -> 65
        else -> 80
    }

    fun stashStockOf(state: GameState, item: ItemId): Int {
        val ordinary = state.stash[item] ?: 0
        val quest = if (item in state.questStash) 1 else 0
        return ordinary + quest
    }

    fun totalRationsAccessible(state: GameState): Int {
        val packQty = state.pack[ItemId.RATION] ?: 0
        val stashQty = if (state.location == LocationId.GARAGE) (state.stash[ItemId.RATION] ?: 0) else 0
        return packQty + stashQty
    }

    fun totalSeedsAtGarage(state: GameState): Int =
        (state.stash[ItemId.SEED_PACKET] ?: 0) + (state.pack[ItemId.SEED_PACKET] ?: 0)

    fun canAffordWalkHome(state: GameState): Boolean {
        if (state.location == LocationId.GARAGE) return true
        val homePlan = walkPlan(state, LocationId.GARAGE)
        return state.stamina >= homePlan.totalStamina
    }

    fun needsRescue(state: GameState): Boolean {
        if (state.health <= 0) return true
        if (state.location == LocationId.GARAGE) return false
        return !canAffordWalkHome(state)
    }

    fun previewRescueLoss(state: GameState): RescueLossPreview {
        val eligible = mutableMapOf<ItemId, Int>()
        val protectedLabels = mutableListOf("Wallet ($${state.cash})", "Basic Tools")
        var protectedBearingUsed = false

        for ((item, qty) in state.pack) {
            if (qty <= 0) continue
            if (item == ItemId.PUMP_BEARING && !isPumpRepaired(state) && !protectedBearingUsed) {
                protectedBearingUsed = true
                protectedLabels.add("Pump Bearing (quest item)")
                if (qty > 1) {
                    eligible[item] = qty - 1
                }
            } else {
                eligible[item] = qty
            }
        }

        val totalUnits = eligible.values.sum()
        var toLose = totalUnits / 2 // rounded down
        val lost = linkedMapOf<ItemId, Int>()

        val sorted = eligible.entries.sortedWith(
            compareByDescending<Map.Entry<ItemId, Int>> { it.key.weightHalfLb }
                .thenBy { it.key.id }
        )

        for ((item, qty) in sorted) {
            if (toLose <= 0) break
            val take = minOf(qty, toLose)
            if (take > 0) {
                lost[item] = take
                toLose -= take
            }
        }

        return RescueLossPreview(
            totalEligibleUnits = totalUnits,
            unitsLostCount = lost.values.sum(),
            itemsLost = lost,
            protectedItems = protectedLabels
        )
    }

    fun supplyOrderMaterial(day: Int): ItemId = when (((day - 1).coerceAtLeast(0) / 3) % 3) {
        0 -> ItemId.LUMBER
        1 -> ItemId.SCRAP
        else -> ItemId.STONE
    }

    fun gardenStatusSummary(state: GameState): String {
        if (FacilityId.GARDEN_BED !in state.facilities) return "Build a Garden Bed to start growing crops."
        val g = state.garden
        return when {
            !g.hasCrop -> "Empty plot. Next action: Plant 1 Seed Packet (10 min, 2 stamina)."
            g.growthTicks >= 2 -> "Ripe crop! Next action: Harvest 3 Produce (10 min, 2 stamina)."
            g.wateredToday -> {
                val remaining = 2 - g.growthTicks
                "Watered today (${g.growthTicks}/2 growth). Expected harvest: Day ${state.day + remaining}."
            }
            isPumpRepaired(state) -> {
                val remaining = 2 - g.growthTicks
                "Dry today (${g.growthTicks}/2). Water now for Day ${state.day + remaining}, or pump waters at dawn (Day ${state.day + remaining + 1})."
            }
            else -> {
                val remaining = 2 - g.growthTicks
                "Dry plot (${g.growthTicks}/2). Next action: Water plot (10 min, 2 stamina). Expected harvest: Day ${state.day + remaining}."
            }
        }
    }

    fun footbridgeRemaining(state: GameState): Map<String, Int> = mapOf(
        "lumber" to (12 - state.footbridgeLumber).coerceAtLeast(0),
        "stone" to (8 - state.footbridgeStone).coerceAtLeast(0),
        "scrap" to (6 - state.footbridgeScrap).coerceAtLeast(0),
        "cash" to (35 - state.footbridgeCash).coerceAtLeast(0)
    )

    fun isFootbridgeReadyToBuild(state: GameState): Boolean =
        isPumpRepaired(state) &&
            state.harvestCount >= 1 &&
            !isBridgeOpen(state) &&
            state.footbridgeLumber >= 12 &&
            state.footbridgeStone >= 8 &&
            state.footbridgeScrap >= 6 &&
            state.footbridgeCash >= 35

    fun deterministicRollPercent(worldSeed: Long, salt: Long): Int {
        var z = worldSeed xor (salt * -7046029254386353131L)
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        z = z xor (z ushr 31)
        return ((z ushr 1) % 100L).toInt()
    }

    /**
     * Predicts the deterministic ordinary yard spot loot for Insight Rank 2/3 clues
     * and actual search rolls so clues always match actual rolls.
     */
    fun rollOrdinarySpotLoot(worldSeed: Long, day: Int, spotIndex: Int): Pair<Map<ItemId, Int>, Int> {
        val roll = deterministicRollPercent(worldSeed, day * 97L + spotIndex * 13L + 7L)
        return when {
            roll < 50 -> mapOf(ItemId.SCRAP to 2) to 0       // 50% for 2 scrap ($4 value)
            roll < 80 -> mapOf(ItemId.RATION to 1) to 0      // 30% for 1 ration ($3 value, 15 stamina)
            else -> emptyMap<ItemId, Int>() to 3             // 20% for $3 loose change
        }
    }

    fun spotClueLabel(worldSeed: Long, day: Int, spotIndex: Int): String {
        val (items, cash) = rollOrdinarySpotLoot(worldSeed, day, spotIndex)
        return when {
            cash > 0 -> "Clue: Heavy coin jar rattling inside (Loose Change)."
            ItemId.RATION in items -> "Clue: Sealed tin cans stacked dry (Ration)."
            else -> "Clue: Bent metal brackets and bolts (Scrap)."
        }
    }

    fun spotValueScore(worldSeed: Long, day: Int, spotIndex: Int): Int {
        val (items, cash) = rollOrdinarySpotLoot(worldSeed, day, spotIndex)
        return when {
            ItemId.SCRAP in items -> 4 // 2 scrap = $4 value
            ItemId.RATION in items -> 3 // 1 ration = $3 value
            cash > 0 -> 3
            else -> 0
        }
    }

    fun selectDialogueNode(
        state: GameState,
        npc: NpcId,
        allNodes: List<DialogueNodeData>
    ): DialogueNodeData {
        val byNpc = allNodes.filter { it.speaker == npc }
        fun byId(id: String) = byNpc.firstOrNull { it.id == id }

        return when (npc) {
            NpcId.JUNE -> when {
                "june.share.broken" in state.flags -> byId("june_broken")
                "june.share.kept" in state.flags -> byId("june_kept")
                isLowWaterOpen(state) && "june.share.accept" !in state.flags && "june.share.declined_day_${state.day}" !in state.flags ->
                    byId("june_offer")
                else -> byId("june_default")
            }
            NpcId.ELI -> when {
                "eli.loan.overdue" in state.flags -> byId("eli_broken")
                "eli.loan.kept" in state.flags -> byId("eli_kept")
                npcLocation(state, NpcId.ELI) == LocationId.QUARRY &&
                    state.minuteOfDay < 17 * 60 &&
                    !hasPersonalCart(state) &&
                    state.cartLoanUsedDay != state.day ->
                    byId("eli_offer")
                else -> byId("eli_default")
            }
            NpcId.MAE -> when {
                isQuarryCallActive(state) && !isEventCompletedToday(state, EventId.QUARRY_CALL) ->
                    byId("mae_offer")
                "mae.delivery.broken" in state.flags -> byId("mae_broken")
                "mae.delivery.kept" in state.flags -> byId("mae_kept")
                else -> byId("mae_default")
            }
        } ?: byNpc.first { it.condition == "always" }
    }
}
