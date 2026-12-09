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

    fun canFitInPack(state: GameState, item: ItemId, qty: Int): Boolean {
        if (qty <= 0) return true
        return packWeightHalfLb(state) + item.weightHalfLb * qty <= packLimitHalfLb(state)
    }

    fun stashOrdinaryCount(state: GameState): Int = state.stash.values.sum()

    fun stashLimit(state: GameState): Int =
        GameState.BASE_STASH_CAPACITY +
            if (FacilityId.STASH_SHELVES in state.facilities) GameState.SHELVES_BONUS_CAPACITY else 0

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
