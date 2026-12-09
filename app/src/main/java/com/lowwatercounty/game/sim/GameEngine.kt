package com.lowwatercounty.game.sim

object GameEngine {

    fun listenToRadio(state: GameState): ActionOutcome {
        val ev = GameRules.activeEvent(state)
        val radioMsg = when (ev) {
            EventId.LOW_WATER -> "Radio report: ${ev.announcement} Head to Lowwater Rail Yard before noon."
            EventId.QUARRY_CALL -> "Radio report: ${ev.announcement}"
            EventId.MARKET_RUN -> "Radio report: ${ev.announcement}"
            null -> {
                val nextEvent = nextScheduledEventSummary(state)
                "Radio static clears: All county roads are passable. $nextEvent"
            }
        }
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            flags = state.flags + "tutorial.radio_heard",
            journalEntries = prependJournal(state, radioMsg)
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = radioMsg,
            sfxCue = SfxCue.RADIO_ALERT,
            subtitleCue = "The radio crackles."
        )
    }

    fun exploreFreely(state: GameState): ActionOutcome {
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            flags = state.flags + "tutorial.radio_heard" + "tutorial.done"
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "You leave the radio humming and step out to explore Lowwater County.",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun markTutorialGuideSeen(state: GameState): GameState =
        state.copy(flags = state.flags + "tutorial.guide_seen")

    fun dismissHint(state: GameState, hint: HintId): ActionOutcome {
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            dismissedHints = state.dismissedHints + hint
        )
        return ActionOutcome(state = next, success = true, message = "Hint dismissed.")
    }

    fun travelTo(state: GameState, destination: LocationId): ActionOutcome {
        if (state.health <= 0) {
            return fail(state, "You are at 0 HP. Use Rescue to recover at Mercer Garage. No time passed.")
        }
        if (state.pendingConflict != null) {
            return fail(state, "Resolve or withdraw from the contested crate before traveling. No time passed.")
        }
        if (state.pendingShareDecision) {
            return fail(state, "Decide whether to share the find with June before leaving. No time passed.")
        }
        if (state.location == destination) {
            return fail(state, "You are already at ${destination.displayName}. No time passed.")
        }

        val plan = GameRules.walkPlan(state, destination)
        if (state.stamina < plan.totalStamina) {
            val recovery = if (state.location == LocationId.GARAGE) {
                "Rest, sleep, or eat a ration first."
            } else if (GameRules.totalRationsAccessible(state) > 0) {
                "Eat a ration to recover stamina, or choose Rescue."
            } else {
                "Not enough stamina to travel. Choose Rescue to return to Mercer Garage tomorrow."
            }
            return fail(
                state,
                "Needs ${plan.totalStamina} stamina (you have ${state.stamina}). $recovery No time passed."
            )
        }

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            location = destination,
            stamina = (state.stamina - plan.totalStamina).coerceAtLeast(0),
            visitedLocations = state.visitedLocations + destination
        )
        next = advanceTime(next, plan.totalMinutes)

        var xpGained = 0
        var leveledUp = false
        if (destination != LocationId.GARAGE && destination !in state.visitedLocations) {
            val res = awardXpOnce(next, "discover_${destination.id}", 15)
            next = res.first
            xpGained += res.second
            leveledUp = leveledUp || res.third
        }

        val residents = GameRules.residentsAt(next, destination)
        val residentText = if (residents.isEmpty()) {
            "Nobody is here right now."
        } else {
            "Present: ${residents.joinToString(", ") { it.displayName }}."
        }
        val arrivalMsg = "Arrived at ${destination.displayName} (${plan.totalMinutes} min, ${plan.totalStamina} stamina). $residentText"
        next = next.copy(journalEntries = prependJournal(next, arrivalMsg))

        val hint = if (HintId.FIRST_ROUTE !in next.dismissedHints) HintId.FIRST_ROUTE else null
        return ActionOutcome(
            state = next,
            success = true,
            message = arrivalMsg,
            sfxCue = SfxCue.TRAVEL_STEP,
            xpGained = xpGained,
            leveledUp = leveledUp,
            hint = hint
        )
    }

    fun restAtHome(state: GameState): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, "You can only rest in the cot at Mercer Garage. Travel home first. No time passed.")
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            stamina = (state.stamina + 20).coerceAtMost(GameState.MAX_STAMINA),
            soakedUntilAbsMin = 0
        )
        next = advanceTime(next, 30)
        val dryNote = if (GameRules.isSoaked(state)) " You dried off." else ""
        return ActionOutcome(
            state = next,
            success = true,
            message = "Rested 30 min. Restored stamina to ${next.stamina}/${GameState.MAX_STAMINA}.$dryNote",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun sleepAtHome(state: GameState): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, "You can only sleep at Mercer Garage. Travel home first. No time passed.")
        }
        val minutesToNextDawn = if (state.minuteOfDay < GameClock.DAWN_MINUTE) {
            // Very early morning (e.g. 12:30 AM) -> sleep until 7:00 AM same day? Wait: PRD says "until next 7:00 AM"
            GameClock.DAWN_MINUTE - state.minuteOfDay
        } else {
            (GameClock.MINUTES_PER_DAY - state.minuteOfDay) + GameClock.DAWN_MINUTE
        }

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            health = (state.health + 20).coerceAtMost(GameState.MAX_HEALTH),
            stamina = GameState.MAX_STAMINA,
            restedCharges = 2,
            soakedUntilAbsMin = 0,
            bruised = false
        )
        next = advanceTime(next, minutesToNextDawn)
        val msg = "Slept until ${GameClock.formatDayTime(next.day, next.minuteOfDay)}. Full stamina, ${next.health} HP, Rested (2 uses)."
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun eatRation(state: GameState): ActionOutcome {
        val packQty = state.pack[ItemId.RATION] ?: 0
        val stashQty = if (state.location == LocationId.GARAGE) (state.stash[ItemId.RATION] ?: 0) else 0
        if (packQty <= 0 && stashQty <= 0) {
            return fail(
                state,
                "No Ration available. Buy one at Bell's Market for $3 or trade 1 Produce. No time passed."
            )
        }
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        if (packQty > 0) {
            removeFromMap(newPack, ItemId.RATION, 1)
        } else {
            removeFromMap(newStash, ItemId.RATION, 1)
        }

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash,
            stamina = (state.stamina + 15).coerceAtMost(GameState.MAX_STAMINA)
        )
        next = advanceTime(next, 5)
        val wellFedUntil = GameRules.nowAbsMin(next) + 120
        next = next.copy(wellFedUntilAbsMin = wellFedUntil)
        return ActionOutcome(
            state = next,
            success = true,
            message = "Ate 1 Ration (5 min). Stamina ${next.stamina}/${GameState.MAX_STAMINA}. Well Fed for 120 min.",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun unloadToStash(state: GameState, item: ItemId, qty: Int): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, "You must be at Mercer Garage to unload into your stash. No time passed.")
        }
        val carried = state.pack[item] ?: 0
        if (qty <= 0 || carried < qty) {
            return fail(state, "You do not have $qty ${item.displayName} in your pack. No time passed.")
        }

        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        val newQuestStash = state.questStash.toMutableSet()

        var remainingToStore = qty
        if (item == ItemId.PUMP_BEARING && !GameRules.isPumpRepaired(state) && ItemId.PUMP_BEARING !in newQuestStash) {
            removeFromMap(newPack, item, 1)
            newQuestStash.add(ItemId.PUMP_BEARING)
            remainingToStore -= 1
        }

        if (remainingToStore > 0) {
            val freeSlots = GameRules.stashLimit(state) - GameRules.stashOrdinaryCount(state)
            if (freeSlots < remainingToStore) {
                return fail(
                    state,
                    "Stash is full (${GameRules.stashOrdinaryCount(state)}/${GameRules.stashLimit(state)} units). Build Stash Shelves or sell surplus at Bell's Market. No time passed."
                )
            }
            removeFromMap(newPack, item, remainingToStore)
            addToMap(newStash, item, remainingToStore)
        }

        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash,
            questStash = newQuestStash
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "Unloaded $qty ${item.displayName} to stash.",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun unloadAllToStash(state: GameState): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, "You must be at Mercer Garage to unload. No time passed.")
        }
        if (state.pack.isEmpty()) {
            return fail(state, "Your pack is already empty. No time passed.")
        }
        var current = state
        var movedCount = 0
        for ((item, qty) in state.pack.toList()) {
            var remaining = qty
            if (item == ItemId.PUMP_BEARING && !GameRules.isPumpRepaired(current) && ItemId.PUMP_BEARING !in current.questStash) {
                val res = unloadToStash(current, item, 1)
                if (res.success) {
                    current = res.state
                    movedCount += 1
                    remaining -= 1
                }
            }
            if (remaining > 0) {
                val freeSlots = GameRules.stashLimit(current) - GameRules.stashOrdinaryCount(current)
                val toMove = minOf(remaining, freeSlots)
                if (toMove > 0) {
                    val res = unloadToStash(current, item, toMove)
                    if (res.success) {
                        current = res.state
                        movedCount += toMove
                    }
                }
            }
        }
        if (movedCount == 0) {
            return fail(
                state,
                "Stash is full (${GameRules.stashOrdinaryCount(state)}/${GameRules.stashLimit(state)}). Build Stash Shelves or sell items at Bell's Market. No time passed."
            )
        }
        val leftover = current.pack.values.sum()
        val msg = if (leftover > 0) {
            "Unloaded $movedCount items. Stash is full ($leftover units remain in pack)."
        } else {
            "Unloaded $movedCount items to Mercer Garage stash."
        }
        return ActionOutcome(state = current, success = true, message = msg, sfxCue = SfxCue.UI_CONFIRM)
    }

    fun loadFromStash(state: GameState, item: ItemId, qty: Int): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, "You must be at Mercer Garage to load from your stash. No time passed.")
        }
        val ordinaryInStash = state.stash[item] ?: 0
        val inQuestStash = item in state.questStash
        val totalAvailable = ordinaryInStash + if (inQuestStash) 1 else 0
        if (qty <= 0 || totalAvailable < qty) {
            return fail(state, "Not enough ${item.displayName} in stash. No time passed.")
        }
        if (!GameRules.canFitInPack(state, item, qty)) {
            val reason = GameRules.packFitFailureReason(state, item, qty)
                ?: "Pack limit reached."
            val hint = if (HintId.FIRST_OVERLOADED_PACK !in state.dismissedHints) HintId.FIRST_OVERLOADED_PACK else null
            return ActionOutcome(
                state = state,
                success = false,
                message = "$reason Unload items or raise Strength. No time passed.",
                sfxCue = SfxCue.WARNING,
                hint = hint
            )
        }
        val newPack = state.pack.toMutableMap()
        val newStash = state.stash.toMutableMap()
        val newQuestStash = state.questStash.toMutableSet()

        var take = qty
        if (ordinaryInStash > 0) {
            val fromOrd = minOf(ordinaryInStash, take)
            removeFromMap(newStash, item, fromOrd)
            take -= fromOrd
        }
        if (take > 0 && inQuestStash) {
            newQuestStash.remove(item)
            take -= 1
        }
        addToMap(newPack, item, qty)

        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            stash = newStash,
            questStash = newQuestStash
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "Packed $qty ${item.displayName}.",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun dropFromPack(state: GameState, item: ItemId, qty: Int): ActionOutcome {
        val carried = state.pack[item] ?: 0
        if (qty <= 0 || carried < qty) {
            return fail(state, "No ${item.displayName} in pack to leave behind. No time passed.")
        }
        val newPack = state.pack.toMutableMap()
        removeFromMap(newPack, item, qty)
        val next = state.copy(lastActionId = state.lastActionId + 1, pack = newPack)
        return ActionOutcome(
            state = next,
            success = true,
            message = "Left $qty ${item.displayName} behind.",
            sfxCue = SfxCue.UI_BACK
        )
    }

    fun unloadAndBuildFacility(state: GameState, facility: FacilityId, useJuneService: Boolean = false): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, "Build garage facilities while at Mercer Garage. No time passed.")
        }
        var current = state
        for ((item, needed) in facility.materials) {
            val inStash = GameRules.stashStockOf(current, item)
            if (inStash < needed) {
                val deficit = needed - inStash
                val inPack = current.pack[item] ?: 0
                val toMove = minOf(deficit, inPack)
                if (toMove > 0) {
                    val unloadRes = unloadToStash(current, item, toMove)
                    if (!unloadRes.success) {
                        return fail(state, unloadRes.message)
                    }
                    current = unloadRes.state
                }
            }
        }
        val buildRes = buildFacility(current, facility, useJuneService)
        return if (buildRes.success) buildRes else fail(state, buildRes.message)
    }

    fun buildFacility(state: GameState, facility: FacilityId, useJuneService: Boolean = false): ActionOutcome {
        if (facility == FacilityId.COUNTY_FOOTBRIDGE) {
            return completeFootbridge(state)
        }
        if (state.location != LocationId.GARAGE) {
            return fail(state, "Build garage facilities while at Mercer Garage. No time passed.")
        }
        if (facility in state.facilities) {
            return fail(state, "${facility.displayName} is already built. No time passed.")
        }

        // Prerequisites
        if ((facility == FacilityId.IRRIGATION_PUMP || facility == FacilityId.FIELD_CART) &&
            FacilityId.WORKBENCH !in state.facilities
        ) {
            return fail(state, "Requires Workbench. Build Workbench at Mercer Garage first. No time passed.")
        }
        if (facility == FacilityId.FIELD_CART) {
            val mechRank = state.skills[SkillId.MECHANICS] ?: 1
            if (!useJuneService && mechRank < 2) {
                return fail(
                    state,
                    "Requires Mechanics rank 2, or earn June's trust (+1) to pay $5 extra for her assembly help. No time passed."
                )
            }
            if (useJuneService && !GameRules.canUseJuneCartService(state)) {
                return fail(
                    state,
                    "June's assembly service requires Trust +1 with June Mercer. Share a find during Low Water. No time passed."
                )
            }
        }

        // Check cash
        val cashCost = if (facility == FacilityId.FIELD_CART) {
            GameRules.fieldCartCashCost(state, useJuneService)
        } else {
            facility.cashCost
        }
        if (state.cash < cashCost) {
            return fail(
                state,
                "Needs $$cashCost (you have $${state.cash}). Sell surplus lumber, scrap, stone, or crops at Bell's Market. No time passed."
            )
        }

        // Check materials in stash (including questStash for Pump Bearing)
        for ((item, needed) in facility.materials) {
            val inStash = GameRules.stashStockOf(state, item)
            if (inStash < needed) {
                val inPack = state.pack[item] ?: 0
                val packHint = if (inPack > 0) " You have $inPack in your pack — unload to stash first." else ""
                val sourceHint = when (item) {
                    ItemId.PUMP_BEARING -> " Find one in the Lowwater Rail Yard boxcar during Low Water, or buy a spare at Bell's Market ($12)."
                    ItemId.LUMBER, ItemId.SCRAP, ItemId.STONE -> " Gather at Slate Run Quarry."
                    else -> ""
                }
                return fail(
                    state,
                    "Needs $needed ${item.displayName} in stash (have $inStash).$packHint$sourceHint No time passed."
                )
            }
        }

        // Deduct full materials and cash in one transaction
        val newStash = state.stash.toMutableMap()
        val newQuestStash = state.questStash.toMutableSet()
        for ((item, needed) in facility.materials) {
            var rem = needed
            if (item == ItemId.PUMP_BEARING && ItemId.PUMP_BEARING in newQuestStash) {
                newQuestStash.remove(ItemId.PUMP_BEARING)
                rem -= 1
            }
            if (rem > 0) {
                removeFromMap(newStash, item, rem)
            }
        }

        val duration = GameRules.buildDurationMinutes(state, facility)
        var newFlags = state.flags + "tutorial.done"
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            cash = state.cash - cashCost,
            stash = newStash,
            questStash = newQuestStash,
            facilities = state.facilities + facility,
            flags = newFlags,
            // Personal cart replaces any active loaned cart cleanly
            cartLoanActiveDay = if (facility == FacilityId.FIELD_CART) null else state.cartLoanActiveDay
        )
        next = advanceTime(next, duration)

        val (afterXp, xpGained, leveledUp) = awardXpOnce(next, "build_${facility.id}", 25)
        next = afterXp

        val completionMessage = if (facility == FacilityId.IRRIGATION_PUMP) {
            "Pump restored. Your garden will be watered at dawn."
        } else {
            "Built ${facility.displayName} ($duration min, $$cashCost). ${facility.effectSummary}"
        }
        next = next.copy(journalEntries = prependJournal(next, completionMessage))

        val hint = if (HintId.FIRST_BUILD !in next.dismissedHints) HintId.FIRST_BUILD else null
        return ActionOutcome(
            state = next,
            success = true,
            message = completionMessage,
            sfxCue = SfxCue.BUILD_COMPLETE,
            subtitleCue = "Construction complete.",
            xpGained = xpGained,
            leveledUp = leveledUp,
            hint = hint
        )
    }

    fun plantCrop(state: GameState): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, "Tend the garden at Mercer Garage. No time passed.")
        }
        if (FacilityId.GARDEN_BED !in state.facilities) {
            return fail(state, "Build the Garden Bed first (2 Lumber, 1 Scrap, $5). No time passed.")
        }
        if (state.garden.hasCrop) {
            return fail(state, "A crop is already planted in the Garden Bed. No time passed.")
        }
        if (state.stamina < 2) {
            return fail(state, "Needs 2 stamina. Rest or eat a ration first. No time passed.")
        }
        val stashSeeds = state.stash[ItemId.SEED_PACKET] ?: 0
        val packSeeds = state.pack[ItemId.SEED_PACKET] ?: 0
        if (stashSeeds <= 0 && packSeeds <= 0) {
            return fail(state, "Needs 1 Seed Packet. Buy seeds at Bell's Market for $2. No time passed.")
        }

        val newStash = state.stash.toMutableMap()
        val newPack = state.pack.toMutableMap()
        if (stashSeeds > 0) removeFromMap(newStash, ItemId.SEED_PACKET, 1)
        else removeFromMap(newPack, ItemId.SEED_PACKET, 1)

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            stamina = (state.stamina - 2).coerceAtLeast(0),
            stash = newStash,
            pack = newPack,
            garden = GardenPlotState(
                hasCrop = true,
                growthTicks = 0,
                wateredToday = false,
                lastGrowthDay = state.day,
                plantedDay = state.day
            )
        )
        next = advanceTime(next, 10)
        return ActionOutcome(
            state = next,
            success = true,
            message = "Planted 1 Seed Packet (10 min, 2 stamina). Water it to start growing.",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun waterPlot(state: GameState): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, "Tend the garden at Mercer Garage. No time passed.")
        }
        if (FacilityId.GARDEN_BED !in state.facilities || !state.garden.hasCrop) {
            return fail(state, "Plant a Seed Packet in the Garden Bed first. No time passed.")
        }
        if (state.garden.growthTicks >= 2) {
            return fail(state, "The crop is already ripe and ready to harvest. No time passed.")
        }
        if (state.garden.wateredToday) {
            return fail(state, "The plot is already watered today. It will grow at dawn. No time passed.")
        }
        if (state.stamina < 2) {
            return fail(state, "Needs 2 stamina. Rest or eat a ration first. No time passed.")
        }

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            stamina = (state.stamina - 2).coerceAtLeast(0),
            garden = state.garden.copy(wateredToday = true)
        )
        next = advanceTime(next, 10)
        val remaining = 2 - next.garden.growthTicks
        return ActionOutcome(
            state = next,
            success = true,
            message = "Watered the Garden Bed (10 min, 2 stamina). Expected harvest: Day ${next.day + remaining}.",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun harvestPlot(state: GameState): ActionOutcome {
        if (state.location != LocationId.GARAGE) {
            return fail(state, "Harvest at Mercer Garage. No time passed.")
        }
        if (FacilityId.GARDEN_BED !in state.facilities || !state.garden.hasCrop || state.garden.growthTicks < 2) {
            return fail(state, "Crop is not ripe yet. Wait for 2 watered dawn cycles. No time passed.")
        }
        if (state.stamina < 2) {
            return fail(state, "Needs 2 stamina. Rest or eat a ration first. No time passed.")
        }

        val freeStash = GameRules.stashLimit(state) - GameRules.stashOrdinaryCount(state)
        val newStash = state.stash.toMutableMap()
        val newPack = state.pack.toMutableMap()
        var toStash = minOf(3, freeStash)
        var toPack = 3 - toStash
        if (toPack > 0 && !GameRules.canFitInPack(state, ItemId.PRODUCE, toPack)) {
            return fail(
                state,
                "Needs space in stash or pack for 3 Produce (3 lb). Sell or unload items first. No time passed."
            )
        }
        if (toStash > 0) addToMap(newStash, ItemId.PRODUCE, toStash)
        if (toPack > 0) addToMap(newPack, ItemId.PRODUCE, toPack)

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            stamina = (state.stamina - 2).coerceAtLeast(0),
            stash = newStash,
            pack = newPack,
            garden = GardenPlotState(),
            harvestCount = state.harvestCount + 1
        )
        next = advanceTime(next, 10)
        val unlockNote = if (next.harvestCount == 1 && GameRules.isPumpRepaired(next) && !GameRules.isBridgeOpen(next)) {
            " County Footbridge contributions are now open at Bell's Market!"
        } else ""
        val msg = "Harvested 3 Produce (10 min, 2 stamina).$unlockNote"
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.LOOT_PICKUP,
            subtitleCue = "Item collected."
        )
    }

    fun mineAtQuarry(state: GameState, material: ItemId): ActionOutcome {
        if (state.location != LocationId.QUARRY) {
            return fail(state, "Mining and gathering offcuts happen at Slate Run Quarry. No time passed.")
        }
        if (material !in setOf(ItemId.LUMBER, ItemId.SCRAP, ItemId.STONE)) {
            return fail(state, "Choose Lumber, Scrap, or Stone at the quarry. No time passed.")
        }
        val staminaCost = GameRules.mineStaminaCost(state)
        if (state.stamina < staminaCost) {
            return fail(
                state,
                "Needs $staminaCost stamina (have ${state.stamina}). Eat a ration or return to Mercer Garage to rest. No time passed."
            )
        }
        if (!GameRules.canFitInPack(state, material, 2)) {
            val reason = GameRules.packFitFailureReason(state, material, 2)
                ?: "Pack limit reached."
            val hint = if (HintId.FIRST_OVERLOADED_PACK !in state.dismissedHints) HintId.FIRST_OVERLOADED_PACK else null
            return ActionOutcome(
                state = state,
                success = false,
                message = "Cannot carry 2 ${material.displayName}: $reason Unload at Mercer Garage or borrow Eli's cart. No time passed.",
                sfxCue = SfxCue.WARNING,
                hint = hint
            )
        }

        val newPack = state.pack.toMutableMap()
        addToMap(newPack, material, 2)
        val newRested = if (state.restedCharges > 0) state.restedCharges - 1 else 0
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            stamina = (state.stamina - staminaCost).coerceAtLeast(0),
            restedCharges = newRested,
            pack = newPack
        )
        next = advanceTime(next, 30)
        return ActionOutcome(
            state = next,
            success = true,
            message = "Gathered 2 ${material.displayName} (30 min, $staminaCost stamina).",
            sfxCue = SfxCue.LOOT_PICKUP,
            subtitleCue = "Item collected."
        )
    }

    fun useInsightRevealBestSpot(state: GameState): ActionOutcome {
        if (state.location != LocationId.RAIL_YARD) {
            return fail(state, "Use Insight at Lowwater Rail Yard to spot the best crate. No time passed.")
        }
        if ((state.skills[SkillId.INSIGHT] ?: 1) < 3) {
            return fail(state, "Requires Insight rank 3. Spend Character Points in Character sheet. No time passed.")
        }
        if (state.bestSpotRevealedDay == state.day) {
            return fail(state, "Already revealed the best search spot here today. No time passed.")
        }
        val s0 = GameRules.spotValueScore(state.worldSeed, state.day, 0)
        val s1 = GameRules.spotValueScore(state.worldSeed, state.day, 1)
        val bestIdx = if (s0 >= s1) 0 else 1
        val clue = GameRules.spotClueLabel(state.worldSeed, state.day, bestIdx)
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            bestSpotRevealedDay = state.day,
            bestSpotIndex = bestIdx
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "Insight Rank 3: Crate #${bestIdx + 1} has the best haul today. $clue",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun searchYardSpot(state: GameState, spotIndex: Int): ActionOutcome {
        if (state.location != LocationId.RAIL_YARD) {
            return fail(state, "Search crates at Lowwater Rail Yard. No time passed.")
        }
        if (spotIndex !in 0..1) {
            return fail(state, "Invalid search spot. No time passed.")
        }
        if (state.pendingConflict != null) {
            return fail(state, "Resolve the current contested crate encounter first. No time passed.")
        }
        val existing = state.yardSpots[spotIndex] ?: SearchSpotState(spotIndex)
        if (existing.searchedDay == state.day) {
            return fail(state, "This spot has been searched today. Ordinary spots refresh tomorrow. No time passed.")
        }
        val cost = GameRules.searchStaminaCost(state)
        if (state.stamina < cost) {
            return fail(
                state,
                "Needs $cost stamina (have ${state.stamina}). Eat a ration or head home to rest. No time passed."
            )
        }

        // After tutorial, first ordinary yard search each day has 20% chance for Contested Crate before loot roll
        val tutorialOver = "tutorial.done" in state.flags || state.day > 1 || "pump_bearing_obtained" in state.flags
        if (tutorialOver && state.contestedCheckedDay != state.day) {
            val hazardRoll = GameRules.deterministicRollPercent(state.worldSeed, state.day * 313L + 19L)
            if (hazardRoll < 20) {
                val next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    contestedCheckedDay = state.day,
                    pendingConflict = ContestedCrateState(spotIndex = spotIndex)
                )
                return ActionOutcome(
                    state = next,
                    success = true,
                    message = "Someone has claimed this crate. How will you approach?",
                    sfxCue = SfxCue.WARNING
                )
            }
        }

        return completeYardSpotRoll(
            state.copy(contestedCheckedDay = state.day),
            spotIndex,
            consumeSearchCost = true
        )
    }

    fun resolveContestedTalk(state: GameState): ActionOutcome {
        val conflict = state.pendingConflict
            ?: return fail(state, "No contested crate encounter active. No time passed.")
        val insight = state.skills[SkillId.INSIGHT] ?: 1
        if (insight >= 2) {
            val cleared = state.copy(
                lastActionId = state.lastActionId + 1,
                pendingConflict = null
            )
            val afterTime = advanceTime(cleared, 5)
            val res = completeYardSpotRoll(afterTime, conflict.spotIndex, consumeSearchCost = true)
            return res.copy(
                message = "Insight $insight calmed the scavenger peacefully (5 min). ${res.message}"
            )
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pendingConflict = conflict.copy(talkTried = true, rationOfferAvailable = true)
        )
        next = advanceTime(next, 5)
        return ActionOutcome(
            state = next,
            success = true,
            message = "They hesitate: \"Give me 1 Ration and the crate is yours.\" (5 min passed.)",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun resolveContestedTradeRation(state: GameState): ActionOutcome {
        val conflict = state.pendingConflict
            ?: return fail(state, "No contested crate encounter active. No time passed.")
        if (!conflict.rationOfferAvailable) {
            return fail(state, "Talk to the scavenger first to negotiate a ration trade. No time passed.")
        }
        val rations = state.pack[ItemId.RATION] ?: 0
        if (rations <= 0) {
            return fail(state, "No Ration in your pack to trade. Withdraw or Stand Ground. No time passed.")
        }
        val newPack = state.pack.toMutableMap()
        removeFromMap(newPack, ItemId.RATION, 1)
        val afterTrade = advanceTime(
            state.copy(lastActionId = state.lastActionId + 1, pack = newPack, pendingConflict = null),
            5
        )
        val res = completeYardSpotRoll(afterTrade, conflict.spotIndex, consumeSearchCost = true)
        return res.copy(message = "Traded 1 Ration for the crate (5 min). ${res.message}")
    }

    fun resolveContestedWithdraw(state: GameState): ActionOutcome {
        if (state.pendingConflict == null) {
            return fail(state, "No contested crate encounter active. No time passed.")
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pendingConflict = null
        )
        next = advanceTime(next, 5)
        return ActionOutcome(
            state = next,
            success = true,
            message = "You backed off and left the crate alone (5 min).",
            sfxCue = SfxCue.UI_BACK
        )
    }

    fun resolveContestedBrace(state: GameState): ActionOutcome {
        val conflict = state.pendingConflict
            ?: return fail(state, "No contested crate encounter active. No time passed.")
        if (conflict.braced) {
            return fail(state, "Already braced. Brace does not stack — Push Back or Withdraw. No time passed.")
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pendingConflict = conflict.copy(braced = true, exchanges = conflict.exchanges + 1)
        )
        next = advanceTime(next, 5)
        return ActionOutcome(
            state = next,
            success = true,
            message = "You brace your footing (5 min). Next hit reduced from 10 HP to 5 HP.",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun resolveContestedPushBack(state: GameState): ActionOutcome {
        val conflict = state.pendingConflict
            ?: return fail(state, "No contested crate encounter active. No time passed.")
        val chance = GameRules.pushBackSuccessPercent(state)
        val roll = GameRules.deterministicRollPercent(
            state.worldSeed,
            state.day * 701L + conflict.spotIndex * 29L + conflict.exchanges * 17L + state.lastActionId * 3L
        )
        if (roll < chance) {
            val afterWin = advanceTime(
                state.copy(lastActionId = state.lastActionId + 1, pendingConflict = null),
                5
            )
            val res = completeYardSpotRoll(afterWin, conflict.spotIndex, consumeSearchCost = true)
            return res.copy(message = "Push Back succeeded ($chance% odds, 5 min)! ${res.message}")
        } else {
            val dmg = if (conflict.braced) 5 else 10
            val newHp = (state.health - dmg).coerceAtLeast(0)
            var next = state.copy(
                lastActionId = state.lastActionId + 1,
                health = newHp,
                bruised = true,
                pendingConflict = if (newHp == 0) null else conflict.copy(
                    braced = false,
                    exchanges = conflict.exchanges + 1
                )
            )
            next = advanceTime(next, 5)
            val rescueNote = if (newHp == 0) " Health reached 0 HP — choose Rescue." else " You are Bruised (-2 lb carry cap)."
            return ActionOutcome(
                state = next,
                success = true,
                message = "Push Back failed ($chance% odds, 5 min). Took $dmg HP damage (HP $newHp/100).$rescueNote",
                sfxCue = SfxCue.WARNING
            )
        }
    }

    fun searchBlueBoxcar(state: GameState): ActionOutcome {
        if (state.location != LocationId.RAIL_YARD) {
            return fail(state, "The exposed blue boxcar is at Lowwater Rail Yard. No time passed.")
        }
        if (!GameRules.isLowWaterOpen(state)) {
            return fail(
                state,
                "High water covers the railcar siding. Return during Low Water (Day 1 and every 3 days, 7:00 AM–12:00 PM). No time passed."
            )
        }
        if (state.boxcarSearchedDay == state.day && state.boxcarRemainingItems.isEmpty()) {
            return fail(state, "You already cleared the blue boxcar during today's low water. No time passed.")
        }
        val cost = GameRules.searchStaminaCost(state)
        if (state.stamina < cost) {
            return fail(state, "Needs $cost stamina (have ${state.stamina}). Eat a ration or return home. No time passed.")
        }

        val finishMinute = state.minuteOfDay + 15
        val newRested = if (state.restedCharges > 0) state.restedCharges - 1 else 0

        // Crossing noon deadline while searching -> Soaked and no boxcar loot!
        if (finishMinute > EventId.LOW_WATER.closeMinute) {
            var next = state.copy(
                lastActionId = state.lastActionId + 1,
                stamina = (state.stamina - cost).coerceAtLeast(0),
                restedCharges = newRested,
                boxcarSearchedDay = state.day
            )
            next = advanceTime(next, 15)
            val soakedUntil = GameRules.nowAbsMin(next) + 90
            next = next.copy(
                soakedUntilAbsMin = soakedUntil,
                journalEntries = prependJournal(
                    next,
                    "Water surged into the blue boxcar past noon. Got Soaked (90 min) with no boxcar loot."
                )
            )
            return ActionOutcome(
                state = next,
                success = true,
                message = "Water rose past noon before you could finish! You escaped safely, Soaked for 90 min, with no boxcar loot.",
                sfxCue = SfxCue.WATER_RISE,
                subtitleCue = "Water is rising."
            )
        }

        val found = linkedMapOf<ItemId, Int>()
        val alreadyOwnsBearing = (state.pack[ItemId.PUMP_BEARING] ?: 0) > 0 ||
            (state.stash[ItemId.PUMP_BEARING] ?: 0) > 0 ||
            ItemId.PUMP_BEARING in state.questStash
        val needsBearing = !alreadyOwnsBearing && !GameRules.isPumpRepaired(state)
        if (needsBearing) {
            found[ItemId.PUMP_BEARING] = 1
        }
        // Bonus salvage in boxcar
        val sharedWithJune = "june.share.accept" in state.flags && "june.share.kept" !in state.flags && "june.share.broken" !in state.flags
        val juneClueBonus = "june.share.kept" in state.flags
        if (sharedWithJune) {
            found[ItemId.SCRAP] = 2 // 1 for player + 1 promised share decision
        } else if (juneClueBonus) {
            found[ItemId.SCRAP] = (found[ItemId.SCRAP] ?: 0) + 2
            found[ItemId.LUMBER] = 1
        } else if (!needsBearing) {
            found[ItemId.SCRAP] = 2
        }

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            stamina = (state.stamina - cost).coerceAtLeast(0),
            restedCharges = newRested,
            boxcarSearchedDay = state.day,
            boxcarRemainingItems = found,
            completedEventKeys = state.completedEventKeys + "${EventId.LOW_WATER.id}_${state.day}",
            flags = state.flags + "tutorial.done",
            pendingShareDecision = sharedWithJune,
            pendingShareItem = if (sharedWithJune) ItemId.SCRAP else null
        )
        next = advanceTime(next, 15)

        val (afterXp, xpGained, leveledUp) = awardXpOnce(next, "event_low_water_day_${state.day}", 25)
        next = afterXp

        val itemDesc = found.entries.joinToString(", ") { "${it.value} ${it.key.displayName}" }
        val shareNote = if (sharedWithJune) " June waits by the door for her promised share." else ""
        val msg = "Searched the dry blue boxcar (15 min, $cost stamina). Found: $itemDesc.$shareNote"
        next = next.copy(journalEntries = prependJournal(next, msg))

        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.LOOT_PICKUP,
            subtitleCue = "Item collected.",
            xpGained = xpGained,
            leveledUp = leveledUp
        )
    }

    fun resolveJuneShare(state: GameState, honorPromise: Boolean): ActionOutcome {
        if (!state.pendingShareDecision) {
            return fail(state, "No pending share decision with June. No time passed.")
        }
        val shareItem = state.pendingShareItem ?: ItemId.SCRAP
        val remaining = state.boxcarRemainingItems.toMutableMap()
        val pack = state.pack.toMutableMap()

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pendingShareDecision = false,
            pendingShareItem = null
        )

        if (honorPromise) {
            if ((remaining[shareItem] ?: 0) > 0) {
                removeFromMap(remaining, shareItem, 1)
            } else if ((pack[shareItem] ?: 0) > 0) {
                removeFromMap(pack, shareItem, 1)
            }
            next = next.copy(
                boxcarRemainingItems = remaining,
                pack = pack,
                flags = (next.flags - "june.share.accept" - "june.share.broken") + "june.share.kept"
            )
            next = resolvePromiseTrustOnce(next, "june_share_promise", NpcId.JUNE, kept = true)
            val msg = "You handed June 1 ${shareItem.displayName} as promised. June's Trust increased (+1). She'll help with dry clues and cart assembly."
            next = next.copy(journalEntries = prependJournal(next, msg))
            return ActionOutcome(state = next, success = true, message = msg, sfxCue = SfxCue.UI_CONFIRM)
        } else {
            next = next.copy(
                flags = (next.flags - "june.share.accept" - "june.share.kept") + "june.share.broken"
            )
            next = resolvePromiseTrustOnce(next, "june_share_promise", NpcId.JUNE, kept = false)
            val msg = "You kept the whole haul. June remembers the broken word (Trust -1)."
            next = next.copy(journalEntries = prependJournal(next, msg))
            return ActionOutcome(state = next, success = true, message = msg, sfxCue = SfxCue.WARNING)
        }
    }

    fun takeLootItem(state: GameState, fromBoxcar: Boolean, spotIndex: Int, item: ItemId, qty: Int): ActionOutcome {
        if (state.location != LocationId.RAIL_YARD) {
            return fail(state, "Return to Lowwater Rail Yard to pick up items there. No time passed.")
        }
        val sourceMap = if (fromBoxcar) {
            state.boxcarRemainingItems
        } else {
            state.yardSpots[spotIndex]?.remainingItems ?: emptyMap()
        }
        val available = sourceMap[item] ?: 0
        if (qty <= 0 || available < qty) {
            return fail(state, "Item is no longer at this spot. No time passed.")
        }
        if (!GameRules.canFitInPack(state, item, qty)) {
            val reason = GameRules.packFitFailureReason(state, item, qty)
                ?: "Pack is full."
            val hint = if (HintId.FIRST_OVERLOADED_PACK !in state.dismissedHints) HintId.FIRST_OVERLOADED_PACK else null
            return ActionOutcome(
                state = state,
                success = false,
                message = "Cannot take $qty ${item.displayName}: $reason Leave an ordinary item or unload at home — unclaimed loot stays until tomorrow. No time passed.",
                sfxCue = SfxCue.WARNING,
                hint = hint
            )
        }

        val newPack = state.pack.toMutableMap()
        addToMap(newPack, item, qty)
        val updatedSource = sourceMap.toMutableMap()
        removeFromMap(updatedSource, item, qty)

        val nextFlags = if (item == ItemId.PUMP_BEARING) state.flags + "pump_bearing_obtained" else state.flags
        val next = if (fromBoxcar) {
            state.copy(
                lastActionId = state.lastActionId + 1,
                pack = newPack,
                boxcarRemainingItems = updatedSource,
                flags = nextFlags
            )
        } else {
            val spots = state.yardSpots.toMutableMap()
            val prev = spots[spotIndex] ?: SearchSpotState(spotIndex)
            spots[spotIndex] = prev.copy(remainingItems = updatedSource)
            state.copy(
                lastActionId = state.lastActionId + 1,
                pack = newPack,
                yardSpots = spots,
                flags = nextFlags
            )
        }
        return ActionOutcome(
            state = next,
            success = true,
            message = "Took $qty ${item.displayName}.",
            sfxCue = SfxCue.LOOT_PICKUP,
            subtitleCue = "Item collected."
        )
    }

    fun takeAllLootFromSpot(state: GameState, fromBoxcar: Boolean, spotIndex: Int): ActionOutcome {
        if (state.location != LocationId.RAIL_YARD) {
            return fail(state, "Return to Lowwater Rail Yard to pick up items there. No time passed.")
        }
        val initialSource = if (fromBoxcar) {
            state.boxcarRemainingItems
        } else {
            state.yardSpots[spotIndex]?.remainingItems ?: emptyMap()
        }
        if (initialSource.isEmpty()) {
            return fail(state, "No items left at this spot. No time passed.")
        }
        // Prioritize Pump Bearing (quest item), then lighter/higher-value items
        val prioritized = initialSource.entries.sortedWith(
            compareBy<Map.Entry<ItemId, Int>> { if (it.key == ItemId.PUMP_BEARING) 0 else 1 }
                .thenBy { it.key.weightHalfLb }
                .thenBy { it.key.id }
        )
        var current = state
        val taken = linkedMapOf<ItemId, Int>()
        for ((item, qty) in prioritized) {
            val fitQty = GameRules.maxQuantityFitInPack(current, item, qty)
            if (fitQty > 0) {
                val res = takeLootItem(current, fromBoxcar, spotIndex, item, fitQty)
                if (res.success) {
                    current = res.state
                    taken[item] = (taken[item] ?: 0) + fitQty
                }
            }
        }
        if (taken.isEmpty()) {
            val hint = if (HintId.FIRST_OVERLOADED_PACK !in state.dismissedHints) HintId.FIRST_OVERLOADED_PACK else null
            return ActionOutcome(
                state = state,
                success = false,
                message = "Pack is full (${GameClock.formatWeightPack(GameRules.packWeightHalfLb(state), GameRules.packLimitHalfLb(state))}, ${GameRules.packSlotsUsed(state)}/${GameRules.packSlotLimit(state)} slots). Unload at Mercer Garage — unclaimed items stay until tomorrow.",
                sfxCue = SfxCue.WARNING,
                hint = hint
            )
        }
        val remainingMap = if (fromBoxcar) {
            current.boxcarRemainingItems
        } else {
            current.yardSpots[spotIndex]?.remainingItems ?: emptyMap()
        }
        val takenDesc = taken.entries.joinToString(", ") { "${it.value} ${it.key.displayName}" }
        val leftNote = if (remainingMap.isNotEmpty()) {
            val leftDesc = remainingMap.entries.joinToString(", ") { "${it.value} ${it.key.displayName}" }
            " Left behind (stays until tomorrow): $leftDesc."
        } else ""
        return ActionOutcome(
            state = current,
            success = true,
            message = "Took $takenDesc.$leftNote",
            sfxCue = SfxCue.LOOT_PICKUP,
            subtitleCue = "Item collected."
        )
    }

    fun leaveSpotLoot(state: GameState, fromBoxcar: Boolean, spotIndex: Int): ActionOutcome {
        val next = if (fromBoxcar) {
            state.copy(lastActionId = state.lastActionId + 1, boxcarRemainingItems = emptyMap())
        } else {
            val spots = state.yardSpots.toMutableMap()
            val prev = spots[spotIndex] ?: SearchSpotState(spotIndex)
            spots[spotIndex] = prev.copy(remainingItems = emptyMap())
            state.copy(lastActionId = state.lastActionId + 1, yardSpots = spots)
        }
        return ActionOutcome(
            state = next,
            success = true,
            message = "Left remaining items behind.",
            sfxCue = SfxCue.UI_BACK
        )
    }

    fun sellToMarket(state: GameState, item: ItemId, qty: Int): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, "Sell goods at Bell's Market. No time passed.")
        }
        val price = item.sellPrice
            ?: return fail(state, "${item.displayName} cannot be sold at Bell's Market. No time passed.")
        val carried = state.pack[item] ?: 0
        if (qty <= 0 || carried < qty) {
            return fail(state, "You only have $carried ${item.displayName} in your pack. Bring goods from Mercer Garage. No time passed.")
        }
        val newPack = state.pack.toMutableMap()
        removeFromMap(newPack, item, qty)
        val total = price * qty
        val channel = if (GameRules.isMarketStaffed(state)) "sold at counter" else "dropped in buyback box"
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            cash = state.cash + total
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "Sold $qty ${item.displayName} for $$total ($channel).",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun buyFromMarket(state: GameState, item: ItemId, qty: Int): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, "Buy supplies at Bell's Market. No time passed.")
        }
        if (!GameRules.isMarketStaffed(state)) {
            return fail(state, "${GameRules.marketChalkboardText(state)} Purchases wait for a staffed shift. No time passed.")
        }
        val price = item.buyPrice
            ?: return fail(state, "${item.displayName} is not sold here. No time passed.")
        val total = price * qty
        if (state.cash < total) {
            return fail(state, "Needs $$total (you have $${state.cash}). Sell lumber, scrap, stone, or crops first. No time passed.")
        }
        if (!GameRules.canFitInPack(state, item, qty)) {
            val reason = GameRules.packFitFailureReason(state, item, qty)
                ?: "Pack limit reached."
            val hint = if (HintId.FIRST_OVERLOADED_PACK !in state.dismissedHints) HintId.FIRST_OVERLOADED_PACK else null
            return ActionOutcome(
                state = state,
                success = false,
                message = "Cannot carry $qty ${item.displayName}: $reason No time passed.",
                sfxCue = SfxCue.WARNING,
                hint = hint
            )
        }
        val newPack = state.pack.toMutableMap()
        addToMap(newPack, item, qty)
        val newFlags = if (item == ItemId.PUMP_BEARING) state.flags + "pump_bearing_obtained" else state.flags
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            cash = state.cash - total,
            flags = newFlags
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "Bought $qty ${item.displayName} for $$total.",
            sfxCue = SfxCue.LOOT_PICKUP,
            subtitleCue = "Item collected."
        )
    }

    fun exchangeProduceForRation(state: GameState): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, "Exchange crops for rations at Bell's Market. No time passed.")
        }
        if (!GameRules.isMarketStaffed(state)) {
            return fail(state, "${GameRules.marketChalkboardText(state)} No time passed.")
        }
        val exchangeErr = GameRules.exchangeProduceFailureReason(state)
        if (exchangeErr != null) {
            return fail(state, "$exchangeErr No time passed.")
        }
        val newPack = state.pack.toMutableMap()
        removeFromMap(newPack, ItemId.PRODUCE, 1)
        addToMap(newPack, ItemId.RATION, 1)
        val next = state.copy(lastActionId = state.lastActionId + 1, pack = newPack)
        return ActionOutcome(
            state = next,
            success = true,
            message = "Exchanged 1 Produce for 1 Ration.",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun receiveFirstAid(state: GameState): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, "Visit Mae's first-aid counter at Bell's Market. No time passed.")
        }
        if (!GameRules.isMarketStaffed(state)) {
            return fail(state, "${GameRules.marketChalkboardText(state)} First aid waits for a staffed shift. No time passed.")
        }
        if (state.health >= GameState.MAX_HEALTH && !state.bruised) {
            return fail(state, "You are already at full health and uninjured. No time passed.")
        }
        val freeAvailable = "mae.free_aid_available" in state.flags
        val cost = if (freeAvailable) 0 else 4
        if (state.cash < cost) {
            return fail(state, "First aid costs $4 (you have $${state.cash}). Sell goods in the drop box or sleep at home (+20 HP). No time passed.")
        }
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            health = (state.health + 30).coerceAtMost(GameState.MAX_HEALTH),
            bruised = false,
            cash = state.cash - cost,
            flags = if (freeAvailable) state.flags - "mae.free_aid_available" else state.flags
        )
        val priceNote = if (freeAvailable) "free (kept promise with Mae)" else "$$cost"
        return ActionOutcome(
            state = next,
            success = true,
            message = "Mae patched you up ($priceNote). Health is ${next.health}/100 and Bruised cleared.",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun contributeToFootbridge(state: GameState): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, "Contribute to the County Footbridge at Bell's Market board. No time passed.")
        }
        if (!GameRules.isPumpRepaired(state) || state.harvestCount < 1) {
            return fail(
                state,
                "County Footbridge unlocks after repairing the Irrigation Pump and harvesting your first crop. No time passed."
            )
        }
        if (GameRules.isBridgeOpen(state)) {
            return fail(state, "The County Footbridge is already open. No time passed.")
        }

        val remL = (12 - state.footbridgeLumber).coerceAtLeast(0)
        val remSt = (8 - state.footbridgeStone).coerceAtLeast(0)
        val remSc = (6 - state.footbridgeScrap).coerceAtLeast(0)
        val remCash = (35 - state.footbridgeCash).coerceAtLeast(0)

        val addL = minOf(remL, state.pack[ItemId.LUMBER] ?: 0)
        val addSt = minOf(remSt, state.pack[ItemId.STONE] ?: 0)
        val addSc = minOf(remSc, state.pack[ItemId.SCRAP] ?: 0)
        val addCash = minOf(remCash, state.cash)

        if (addL == 0 && addSt == 0 && addSc == 0 && addCash == 0) {
            return fail(
                state,
                "Nothing needed in pack or wallet to contribute (remaining: $remL Lumber, $remSt Stone, $remSc Scrap, $$remCash). No time passed."
            )
        }

        val newPack = state.pack.toMutableMap()
        if (addL > 0) removeFromMap(newPack, ItemId.LUMBER, addL)
        if (addSt > 0) removeFromMap(newPack, ItemId.STONE, addSt)
        if (addSc > 0) removeFromMap(newPack, ItemId.SCRAP, addSc)

        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            cash = state.cash - addCash,
            footbridgeLumber = state.footbridgeLumber + addL,
            footbridgeStone = state.footbridgeStone + addSt,
            footbridgeScrap = state.footbridgeScrap + addSc,
            footbridgeCash = state.footbridgeCash + addCash
        )

        val parts = buildList {
            if (addL > 0) add("$addL Lumber")
            if (addSt > 0) add("$addSt Stone")
            if (addSc > 0) add("$addSc Scrap")
            if (addCash > 0) add("$$addCash")
        }
        val readyNote = if (GameRules.isFootbridgeReadyToBuild(next)) {
            " All materials gathered — tap Complete Footbridge (120 min)!"
        } else ""
        return ActionOutcome(
            state = next,
            success = true,
            message = "Contributed ${parts.joinToString(", ")} to the County Footbridge.$readyNote",
            sfxCue = SfxCue.UI_CONFIRM
        )
    }

    fun completeFootbridge(state: GameState): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, "Complete the County Footbridge at Bell's Market board. No time passed.")
        }
        if (!GameRules.isFootbridgeReadyToBuild(state)) {
            val rem = GameRules.footbridgeRemaining(state)
            return fail(
                state,
                "Still needs ${rem["lumber"]} Lumber, ${rem["stone"]} Stone, ${rem["scrap"]} Scrap, and $${rem["cash"]} (plus repaired pump and first harvest). No time passed."
            )
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            facilities = state.facilities + FacilityId.COUNTY_FOOTBRIDGE,
            flags = state.flags + "footbridge_complete" + "chapter1_complete"
        )
        next = advanceTime(next, FacilityId.COUNTY_FOOTBRIDGE.baseMinutes)
        val (afterXp, xpGained, leveledUp) = awardXpOnce(next, "build_county_footbridge", 25)
        next = afterXp
        val msg = "County Footbridge reopened (120 min)! Market ↔ Rail Yard is now a permanent 15-minute shortcut. First chapter complete — keep tending Lowwater County!"
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.BUILD_COMPLETE,
            subtitleCue = "Construction complete.",
            xpGained = xpGained,
            leveledUp = leveledUp
        )
    }

    fun completeSupplyOrder(state: GameState, choice: SupplyRewardChoice): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, "Turn in supply orders at Bell's Market board. No time passed.")
        }
        if (!GameRules.isBridgeOpen(state)) {
            return fail(state, "Supply orders open after the County Footbridge is rebuilt. No time passed.")
        }
        val reqItem = GameRules.supplyOrderMaterial(state.day)
        val carried = state.pack[reqItem] ?: 0
        if (carried < 6) {
            return fail(
                state,
                "Current supply order needs 6 ${reqItem.displayName} in your pack (have $carried). No time passed."
            )
        }
        val uniqueRemaining = !state.supplyOrder.claimedGarageSign || !state.supplyOrder.claimedResidentStory
        if (choice == SupplyRewardChoice.CASH_PAYOUT && uniqueRemaining) {
            return fail(state, "Claim the unique Garage Sign and Resident Story rewards before choosing the $10 payout. No time passed.")
        }
        if (choice == SupplyRewardChoice.GARAGE_SIGN && state.supplyOrder.claimedGarageSign) {
            return fail(state, "You already claimed the Garage Sign. Choose Resident Story or $10 payout. No time passed.")
        }
        if (choice == SupplyRewardChoice.RESIDENT_STORY && state.supplyOrder.claimedResidentStory) {
            return fail(state, "You already claimed the Resident Story. Choose Garage Sign or $10 payout. No time passed.")
        }

        val newPack = state.pack.toMutableMap()
        removeFromMap(newPack, reqItem, 6)

        var newCash = state.cash
        var newFlags = state.flags
        var newOrder = state.supplyOrder.copy(completedCount = state.supplyOrder.completedCount + 1)
        val rewardText = when (choice) {
            SupplyRewardChoice.GARAGE_SIGN -> {
                newFlags = newFlags + "cosmetic.garage_sign"
                newOrder = newOrder.copy(claimedGarageSign = true)
                "Mounted a hand-painted \"MERCER GARAGE\" sign above your bay."
            }
            SupplyRewardChoice.RESIDENT_STORY -> {
                newFlags = newFlags + "story.resident_unlocked"
                newOrder = newOrder.copy(claimedResidentStory = true)
                "Story unlocked — June, Eli, and Mae recount the night the reservoir trestle washed out six years ago."
            }
            SupplyRewardChoice.CASH_PAYOUT -> {
                newCash += 10
                "Received $10 supply order payout."
            }
        }

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            cash = newCash,
            flags = newFlags,
            supplyOrder = newOrder
        )
        val (afterXp, xpGained, leveledUp) = awardXpOnce(next, "order_day_${state.day}", 15)
        next = afterXp
        next = next.copy(journalEntries = prependJournal(next, "Supply order filled (6 ${reqItem.displayName}): $rewardText"))
        return ActionOutcome(
            state = next,
            success = true,
            message = "Supply order complete! $rewardText",
            sfxCue = SfxCue.BUILD_COMPLETE,
            xpGained = xpGained,
            leveledUp = leveledUp
        )
    }

    fun acceptMarketRun(state: GameState): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, "Accept Market Run at Bell's Market board. No time passed.")
        }
        if (!GameRules.isMarketRunActive(state) || GameRules.isEventCompletedToday(state, EventId.MARKET_RUN)) {
            return fail(state, "No active Market Run order right now. No time passed.")
        }
        if (state.marketRunAcceptedDay == state.day) {
            return fail(state, "You already accepted today's Market Run. Deliver 3 Lumber before 4:00 PM. No time passed.")
        }
        val promise = ActivePromise(
            id = "eli_market_run_day_${state.day}",
            npcId = NpcId.ELI,
            title = "Market Run",
            terms = "Deliver 3 Lumber to Bell's Market by 4:00 PM for $8.",
            deadlineDay = state.day,
            deadlineMinute = EventId.MARKET_RUN.closeMinute,
            destination = LocationId.MARKET
        )
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            marketRunAcceptedDay = state.day,
            activePromises = upsertPromise(state.activePromises, promise),
            journalEntries = prependJournal(state, "Accepted Market Run: deliver 3 Lumber to Bell's Market by 4:00 PM for $8.")
        )
        val hint = if (HintId.FIRST_PROMISE !in next.dismissedHints) HintId.FIRST_PROMISE else null
        return ActionOutcome(
            state = next,
            success = true,
            message = "Accepted Market Run. Deliver 3 Lumber here before 4:00 PM for $8.",
            sfxCue = SfxCue.UI_CONFIRM,
            hint = hint
        )
    }

    fun deliverMarketRun(state: GameState): ActionOutcome {
        if (state.location != LocationId.MARKET) {
            return fail(state, "Deliver Market Run lumber at Bell's Market. No time passed.")
        }
        if (!GameRules.isMarketRunActive(state) || GameRules.isEventCompletedToday(state, EventId.MARKET_RUN)) {
            return fail(state, "Market Run is not open right now. No time passed.")
        }
        val carried = state.pack[ItemId.LUMBER] ?: 0
        if (carried < 3) {
            return fail(state, "Needs 3 Lumber in your pack (have $carried). Gather Lumber at Slate Run Quarry. No time passed.")
        }
        val newPack = state.pack.toMutableMap()
        removeFromMap(newPack, ItemId.LUMBER, 3)

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            pack = newPack,
            cash = state.cash + 8,
            marketRunAcceptedDay = null,
            completedEventKeys = state.completedEventKeys + "${EventId.MARKET_RUN.id}_${state.day}"
        )
        // Improve Eli's trust on first successful Market Run promise
        next = resolvePromiseTrustOnce(next, "eli_market_run_first", NpcId.ELI, kept = true)
        next = markPromiseStatus(next, "eli_market_run_day_${state.day}", PromiseStatus.KEPT)

        val (afterEventXp, xp1, lvl1) = awardXpOnce(next, "event_market_run_day_${state.day}", 25)
        val (afterOrderXp, xp2, lvl2) = awardXpOnce(afterEventXp, "order_day_${state.day}", 15)
        next = afterOrderXp

        val msg = "Delivered 3 Lumber for Market Run! Paid $8."
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.LOOT_PICKUP,
            xpGained = xp1 + xp2,
            leveledUp = lvl1 || lvl2
        )
    }

    fun returnBorrowedCart(state: GameState): ActionOutcome {
        if (state.location != LocationId.QUARRY) {
            return fail(state, "Return Eli's cart at Slate Run Quarry. No time passed.")
        }
        if (state.cartLoanActiveDay != state.day) {
            return fail(state, "You do not have an active borrowed cart to return. No time passed.")
        }
        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            cartLoanActiveDay = null,
            flags = (state.flags - "eli.loan.overdue") + "eli.loan.kept"
        )
        next = resolvePromiseTrustOnce(next, "eli_cart_first", NpcId.ELI, kept = true)
        next = markPromiseStatus(next, "eli_cart_day_${state.day}", PromiseStatus.KEPT)
        val msg = "Returned Eli's cart on time! You can borrow it once per day (+6 lb until 6:00 PM)."
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(state = next, success = true, message = msg, sfxCue = SfxCue.UI_CONFIRM)
    }

    fun handleDialogueOutcome(state: GameState, outcomeKey: String): ActionOutcome {
        return when (outcomeKey) {
            "dialogue.close" -> ActionOutcome(state = state, success = true, message = "", sfxCue = SfxCue.UI_BACK)

            "june.share.accept" -> {
                val promise = ActivePromise(
                    id = "june_share_promise",
                    npcId = NpcId.JUNE,
                    title = "Split the boxcar haul",
                    terms = "Search the dry blue boxcar before noon and give June 1 salvage unit if found.",
                    deadlineDay = state.day,
                    deadlineMinute = EventId.LOW_WATER.closeMinute,
                    destination = LocationId.RAIL_YARD
                )
                val next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    flags = state.flags + "june.share.accept",
                    activePromises = upsertPromise(state.activePromises, promise),
                    journalEntries = prependJournal(state, "Agreed to split the Low Water boxcar haul with June.")
                )
                val hint = if (HintId.FIRST_PROMISE !in next.dismissedHints) HintId.FIRST_PROMISE else null
                ActionOutcome(
                    state = next,
                    success = true,
                    message = "Agreed to split the haul with June. Search the blue boxcar before noon.",
                    sfxCue = SfxCue.UI_CONFIRM,
                    hint = hint
                )
            }

            "june.share.decline" -> {
                val next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    flags = (state.flags - "june.share.accept") + "june.share.declined_day_${state.day}"
                )
                ActionOutcome(
                    state = next,
                    success = true,
                    message = "You chose to search the blue boxcar alone. No promise made.",
                    sfxCue = SfxCue.UI_CONFIRM
                )
            }

            "yard.reveal_clue" -> {
                val next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    journalEntries = prependJournal(
                        state,
                        "June's clue: Enter the blue boxcar from the north door during Low Water for extra dry salvage."
                    )
                )
                ActionOutcome(
                    state = next,
                    success = true,
                    message = "June showed you the dry entry on the blue door. Future Low Water searches yield extra salvage.",
                    sfxCue = SfxCue.UI_CONFIRM
                )
            }

            "journal.pump_hint" -> {
                val msg = "Repair hint: Build Workbench (4 Lumber, 4 Scrap, $10), then repair Irrigation Pump (1 Pump Bearing, 2 Scrap, $8)."
                val next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    journalEntries = prependJournal(state, msg)
                )
                ActionOutcome(state = next, success = true, message = msg, sfxCue = SfxCue.UI_CONFIRM)
            }

            "eli.loan.accept", "eli.loan.check" -> {
                if (GameRules.hasPersonalCart(state)) {
                    return fail(state, "You already built your own Field Cart (+6 lb). Personal and loaned carts do not stack. No time passed.")
                }
                if ("eli.loan.overdue" in state.flags) {
                    return fail(state, "Cart borrowing is suspended until you repay Eli with 2 Lumber. No time passed.")
                }
                if (state.cartLoanActiveDay == state.day) {
                    return fail(state, "You already have Eli's cart today. Return it to the quarry by 6:00 PM. No time passed.")
                }
                if (state.cartLoanUsedDay == state.day) {
                    return fail(state, "Eli lends his cart once per day. Come back tomorrow. No time passed.")
                }
                if (state.minuteOfDay >= 18 * 60) {
                    return fail(state, "Too late to borrow the cart today (due by 6:00 PM). Ask tomorrow. No time passed.")
                }
                val promise = ActivePromise(
                    id = "eli_cart_day_${state.day}",
                    npcId = NpcId.ELI,
                    title = "Return Eli's cart",
                    terms = "Return the borrowed cart to Slate Run Quarry by 6:00 PM today.",
                    deadlineDay = state.day,
                    deadlineMinute = 18 * 60,
                    destination = LocationId.QUARRY
                )
                val next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    cartLoanActiveDay = state.day,
                    cartLoanUsedDay = state.day,
                    activePromises = upsertPromise(state.activePromises, promise),
                    journalEntries = prependJournal(state, "Borrowed Eli's cart (+6 lb). Return to Slate Run Quarry by 6:00 PM.")
                )
                val hint = if (HintId.FIRST_PROMISE !in next.dismissedHints) HintId.FIRST_PROMISE else null
                ActionOutcome(
                    state = next,
                    success = true,
                    message = "Borrowed Eli's cart (+6 lb carry cap until 6:00 PM). Return it at the quarry on time!",
                    sfxCue = SfxCue.UI_CONFIRM,
                    hint = hint
                )
            }

            "eli.loan.repair" -> {
                val carried = state.pack[ItemId.LUMBER] ?: 0
                if (carried < 2) {
                    return fail(state, "Bring 2 Lumber in your pack to make Eli square (have $carried). No time passed.")
                }
                val newPack = state.pack.toMutableMap()
                removeFromMap(newPack, ItemId.LUMBER, 2)
                val next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    pack = newPack,
                    flags = state.flags - "eli.loan.overdue"
                )
                ActionOutcome(
                    state = next.copy(journalEntries = prependJournal(next, "Repaid Eli with 2 Lumber. Cart borrowing restored.")),
                    success = true,
                    message = "Gave Eli 2 Lumber. Borrowing his cart is open again.",
                    sfxCue = SfxCue.UI_CONFIRM
                )
            }

            "quarry.inspect" -> ActionOutcome(
                state = state,
                success = true,
                message = "Work face holds guaranteed Stone (3 lb), Scrap (1 lb), and Lumber offcuts (2 lb) — 2 units per 30-min gather.",
                sfxCue = SfxCue.UI_CONFIRM
            )

            "mae.delivery.complete" -> {
                val rations = state.pack[ItemId.RATION] ?: 0
                if (rations <= 0) {
                    return fail(state, "You have no Ration in your pack. Buy one at Bell's Market or grab one from Mercer Garage. No time passed.")
                }
                val newPack = state.pack.toMutableMap()
                removeFromMap(newPack, ItemId.RATION, 1)
                var next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    pack = newPack,
                    quarryCallPromisedDay = null,
                    completedEventKeys = state.completedEventKeys + "${EventId.QUARRY_CALL.id}_${state.day}",
                    flags = (state.flags - "mae.delivery.broken") + "mae.delivery.kept" + "mae.free_aid_available"
                )
                next = resolvePromiseTrustOnce(next, "mae_delivery_first", NpcId.MAE, kept = true)
                next = markPromiseStatus(next, "mae_quarry_day_${state.day}", PromiseStatus.KEPT)
                val (afterXp, xpGained, leveledUp) = awardXpOnce(next, "event_quarry_call_day_${state.day}", 25)
                next = afterXp
                val msg = "Delivered 1 Ration to Mae at the quarry! Mae unlocked one free first-aid treatment at Bell's Market."
                next = next.copy(journalEntries = prependJournal(next, msg))
                ActionOutcome(
                    state = next,
                    success = true,
                    message = msg,
                    sfxCue = SfxCue.LOOT_PICKUP,
                    xpGained = xpGained,
                    leveledUp = leveledUp
                )
            }

            "mae.delivery.promise" -> {
                val promise = ActivePromise(
                    id = "mae_quarry_day_${state.day}",
                    npcId = NpcId.MAE,
                    title = "Deliver 1 Ration to Quarry",
                    terms = "Bring 1 Ration to Mae at Slate Run Quarry before 3:00 PM.",
                    deadlineDay = state.day,
                    deadlineMinute = EventId.QUARRY_CALL.closeMinute,
                    destination = LocationId.QUARRY
                )
                val next = state.copy(
                    lastActionId = state.lastActionId + 1,
                    quarryCallPromisedDay = state.day,
                    activePromises = upsertPromise(state.activePromises, promise),
                    journalEntries = prependJournal(state, "Promised Mae 1 Ration at Slate Run Quarry before 3:00 PM.")
                )
                val hint = if (HintId.FIRST_PROMISE !in next.dismissedHints) HintId.FIRST_PROMISE else null
                ActionOutcome(
                    state = next,
                    success = true,
                    message = "Promised to bring Mae 1 Ration at the quarry before 3:00 PM.",
                    sfxCue = SfxCue.UI_CONFIRM,
                    hint = hint
                )
            }

            "mae.aid.check" -> receiveFirstAid(state)

            "market.trade" -> ActionOutcome(
                state = state,
                success = true,
                message = "Trade counter is open below.",
                sfxCue = SfxCue.UI_CONFIRM
            )

            else -> ActionOutcome(state = state, success = true, message = "", sfxCue = SfxCue.UI_CONFIRM)
        }
    }

    fun spendCharacterPoint(state: GameState, skill: SkillId): ActionOutcome {
        if (state.cp <= 0) {
            return fail(state, "No Character Points available. Earn 1 CP every 100 XP (up to Level 5). No time passed.")
        }
        val currentRank = state.skills[skill] ?: 1
        if (currentRank >= GameState.MAX_SKILL_RANK) {
            return fail(state, "${skill.displayName} is already at maximum rank ${GameState.MAX_SKILL_RANK}. No time passed.")
        }
        val newRank = currentRank + 1
        val newSkills = state.skills.toMutableMap().apply { put(skill, newRank) }
        val next = state.copy(
            lastActionId = state.lastActionId + 1,
            cp = state.cp - 1,
            skills = newSkills,
            journalEntries = prependJournal(state, "Raised ${skill.displayName} to rank $newRank.")
        )
        return ActionOutcome(
            state = next,
            success = true,
            message = "Raised ${skill.displayName} to rank $newRank.",
            sfxCue = SfxCue.BUILD_COMPLETE
        )
    }

    fun executeRescue(state: GameState): ActionOutcome {
        val preview = GameRules.previewRescueLoss(state)
        val newPack = state.pack.toMutableMap()
        for ((item, lostQty) in preview.itemsLost) {
            removeFromMap(newPack, item, lostQty)
        }

        val minutesToNextDawn = if (state.minuteOfDay < GameClock.DAWN_MINUTE) {
            GameClock.DAWN_MINUTE - state.minuteOfDay
        } else {
            (GameClock.MINUTES_PER_DAY - state.minuteOfDay) + GameClock.DAWN_MINUTE
        }

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            location = LocationId.GARAGE,
            health = 40,
            stamina = GameState.MAX_STAMINA,
            pack = newPack,
            soakedUntilAbsMin = 0,
            bruised = false,
            pendingConflict = null,
            pendingShareDecision = false,
            pendingShareItem = null
        )
        next = advanceTime(next, minutesToNextDawn)

        val lostText = if (preview.itemsLost.isEmpty()) {
            "Nothing lost."
        } else {
            "Lost: ${preview.itemsLost.entries.joinToString(", ") { "${it.value} ${it.key.displayName}" }}."
        }
        val msg = "Rescued back to Mercer Garage at ${GameClock.formatDayTime(next.day, next.minuteOfDay)} (40 HP, full stamina). $lostText Wallet and stash are safe."
        next = next.copy(journalEntries = prependJournal(next, msg))
        return ActionOutcome(
            state = next,
            success = true,
            message = msg,
            sfxCue = SfxCue.WARNING
        )
    }

    fun markAppVersionSeen(state: GameState, versionCode: Int): GameState =
        state.copy(lastSeenAppVersionCode = versionCode)

    // --- Internal Helpers ---

    private fun completeYardSpotRoll(
        state: GameState,
        spotIndex: Int,
        consumeSearchCost: Boolean
    ): ActionOutcome {
        val cost = if (consumeSearchCost) GameRules.searchStaminaCost(state) else 0
        val newRested = if (consumeSearchCost && state.restedCharges > 0) state.restedCharges - 1 else state.restedCharges
        val (rolledItems, rolledCash) = GameRules.rollOrdinarySpotLoot(state.worldSeed, state.day, spotIndex)

        val spots = state.yardSpots.toMutableMap()
        spots[spotIndex] = SearchSpotState(
            spotIndex = spotIndex,
            searchedDay = state.day,
            remainingItems = rolledItems,
            cashFound = rolledCash,
            clueRevealed = true
        )

        var next = state.copy(
            lastActionId = state.lastActionId + 1,
            stamina = (state.stamina - cost).coerceAtLeast(0),
            restedCharges = newRested,
            cash = state.cash + rolledCash,
            yardSpots = spots
        )
        next = advanceTime(next, 15)

        val foundDesc = when {
            rolledCash > 0 -> "$$rolledCash Loose Change (added straight to your wallet)"
            rolledItems.isNotEmpty() -> rolledItems.entries.joinToString(", ") { "${it.value} ${it.key.displayName}" }
            else -> "nothing useful"
        }
        return ActionOutcome(
            state = next,
            success = true,
            message = "Searched Crate #${spotIndex + 1} (15 min, $cost stamina). Found $foundDesc.",
            sfxCue = SfxCue.LOOT_PICKUP,
            subtitleCue = "Item collected."
        )
    }

    internal fun advanceTime(state: GameState, deltaMinutes: Int): GameState {
        if (deltaMinutes <= 0) return state
        val startDay = state.day
        val startMin = state.minuteOfDay
        val totalMin = startMin + deltaMinutes
        val daysAdded = totalMin / GameClock.MINUTES_PER_DAY
        val newDay = startDay + daysAdded
        val newMin = totalMin % GameClock.MINUTES_PER_DAY

        var cur = state.copy(day = newDay, minuteOfDay = newMin)

        // Check deadlines on every day from startDay through newDay
        for (d in startDay..newDay) {
            val endMinOnD = if (d < newDay) GameClock.MINUTES_PER_DAY else newMin

            // Cart loan 6:00 PM deadline
            if (cur.cartLoanActiveDay == d && endMinOnD >= 18 * 60) {
                cur = cur.copy(
                    cartLoanActiveDay = null,
                    flags = (cur.flags - "eli.loan.kept") + "eli.loan.overdue"
                )
                cur = resolvePromiseTrustOnce(cur, "eli_cart_overdue_$d", NpcId.ELI, kept = false)
                cur = markPromiseStatus(cur, "eli_cart_day_$d", PromiseStatus.BROKEN)
                cur = cur.copy(
                    journalEntries = prependJournal(
                        cur,
                        "Missed 6:00 PM deadline for Eli's cart. Borrowing suspended until repaid with 2 Lumber."
                    )
                )
            }

            // Quarry Call 3:00 PM promise timeout
            if (cur.quarryCallPromisedDay == d &&
                "${EventId.QUARRY_CALL.id}_$d" !in cur.completedEventKeys &&
                endMinOnD >= EventId.QUARRY_CALL.closeMinute
            ) {
                cur = cur.copy(
                    quarryCallPromisedDay = null,
                    flags = (cur.flags - "mae.delivery.kept") + "mae.delivery.broken"
                )
                cur = resolvePromiseTrustOnce(cur, "mae_quarry_broken_$d", NpcId.MAE, kept = false)
                cur = markPromiseStatus(cur, "mae_quarry_day_$d", PromiseStatus.BROKEN)
                cur = cur.copy(
                    journalEntries = prependJournal(
                        cur,
                        "Missed Mae's 3:00 PM Quarry Call ration delivery. Mae returned to Bell's Market."
                    )
                )
            }

            // Market Run 4:00 PM promise timeout
            if (cur.marketRunAcceptedDay == d &&
                "${EventId.MARKET_RUN.id}_$d" !in cur.completedEventKeys &&
                endMinOnD >= EventId.MARKET_RUN.closeMinute
            ) {
                cur = cur.copy(marketRunAcceptedDay = null)
                cur = resolvePromiseTrustOnce(cur, "eli_market_run_broken_$d", NpcId.ELI, kept = false)
                cur = markPromiseStatus(cur, "eli_market_run_day_$d", PromiseStatus.BROKEN)
                cur = cur.copy(
                    journalEntries = prependJournal(
                        cur,
                        "Missed the 4:00 PM Market Run delivery deadline. Eli's trust dropped."
                    )
                )
            }

            // Dawn rollover when stepping into day d > startDay
            if (d > startDay) {
                cur = applyNewDayRollover(cur, d)
            }
        }
        return cur
    }

    private fun applyNewDayRollover(state: GameState, newDay: Int): GameState {
        val pumpReady = GameRules.isPumpRepaired(state)
        var garden = state.garden

        if (garden.hasCrop && newDay > garden.lastGrowthDay) {
            if (garden.growthTicks < 2) {
                if (garden.wateredToday) {
                    // Earned 1 growth tick from previous day's watering; NEVER apply 2 ticks on one day.
                    // If pump is repaired, pump waters at dawn for the next interval.
                    val newTicks = (garden.growthTicks + 1).coerceAtMost(2)
                    garden = garden.copy(
                        growthTicks = newTicks,
                        lastGrowthDay = newDay,
                        wateredToday = pumpReady && newTicks < 2
                    )
                } else if (pumpReady) {
                    // Was dry yesterday; pump waters at dawn for today's growth interval.
                    garden = garden.copy(
                        lastGrowthDay = newDay,
                        wateredToday = true
                    )
                } else {
                    // Dry plot waits without dying.
                    garden = garden.copy(
                        lastGrowthDay = newDay,
                        wateredToday = false
                    )
                }
            } else {
                garden = garden.copy(lastGrowthDay = newDay, wateredToday = false)
            }
        }

        // Refresh ordinary yard spots and clear yesterday's unclaimed loot
        val freshSpots = mapOf(
            0 to SearchSpotState(0),
            1 to SearchSpotState(1)
        )

        val cleanedPromises = state.activePromises.filterNot { p ->
            p.id == "june_share_promise" && p.status == PromiseStatus.ACTIVE && p.deadlineDay < newDay
        }

        var next = state.copy(
            garden = garden,
            yardSpots = freshSpots,
            boxcarRemainingItems = emptyMap(),
            bestSpotIndex = null,
            activePromises = cleanedPromises,
            // Clear stale unaccepted day-specific Low Water share flag
            flags = state.flags - "june.share.accept"
        )

        // Log scheduled local event for the new day
        val todaysEvent = EventId.entries.firstOrNull { it.isScheduledDay(newDay) }
        if (todaysEvent != null) {
            next = next.copy(
                journalEntries = prependJournal(
                    next,
                    "Day $newDay notice — ${todaysEvent.title}: ${todaysEvent.announcement}"
                )
            )
        }
        return next
    }

    private fun awardXpOnce(state: GameState, awardId: String, amount: Int): Triple<GameState, Int, Boolean> {
        if (awardId in state.awardedXpIds || amount <= 0) {
            return Triple(state, 0, false)
        }
        val newXp = state.xp + amount
        val targetLevel = (1 + newXp / GameState.XP_PER_LEVEL).coerceAtMost(GameState.MAX_LEVEL)
        val gainedLevels = (targetLevel - state.level).coerceAtLeast(0)
        val next = state.copy(
            xp = newXp,
            level = targetLevel,
            cp = state.cp + gainedLevels,
            awardedXpIds = state.awardedXpIds + awardId
        )
        return Triple(next, amount, gainedLevels > 0)
    }

    private fun resolvePromiseTrustOnce(state: GameState, promiseId: String, npc: NpcId, kept: Boolean): GameState {
        var cur = markPromiseStatus(state, promiseId, if (kept) PromiseStatus.KEPT else PromiseStatus.BROKEN)
        if (promiseId in cur.resolvedPromiseIds) return cur
        val oldTrust = cur.npcTrust[npc] ?: 0
        val delta = if (kept) 1 else -1
        val newTrust = (oldTrust + delta).coerceIn(GameState.MIN_TRUST, GameState.MAX_TRUST)
        val trustMap = cur.npcTrust.toMutableMap().apply { put(npc, newTrust) }
        return cur.copy(
            npcTrust = trustMap,
            resolvedPromiseIds = cur.resolvedPromiseIds + promiseId
        )
    }

    private fun upsertPromise(list: List<ActivePromise>, promise: ActivePromise): List<ActivePromise> {
        val filtered = list.filterNot { it.id == promise.id }
        return listOf(promise) + filtered
    }

    private fun markPromiseStatus(state: GameState, promiseId: String, status: PromiseStatus): GameState {
        val updated = state.activePromises.map { p ->
            if (p.id == promiseId && p.status == PromiseStatus.ACTIVE) p.copy(status = status) else p
        }
        return state.copy(activePromises = updated)
    }

    private fun prependJournal(state: GameState, text: String): List<String> {
        val entry = "${GameClock.formatDayTime(state.day, state.minuteOfDay)} — $text"
        return (listOf(entry) + state.journalEntries).take(60)
    }

    private fun nextScheduledEventSummary(state: GameState): String {
        val todayEv = EventId.entries.firstOrNull { it.isScheduledDay(state.day) }
        return if (todayEv != null && state.minuteOfDay < todayEv.openMinute) {
            "${todayEv.title} starts at ${GameClock.formatTime12h(todayEv.openMinute)}."
        } else {
            val tomorrowEv = EventId.entries.firstOrNull { it.isScheduledDay(state.day + 1) }
            if (tomorrowEv != null) "Tomorrow: ${tomorrowEv.title} at ${tomorrowEv.location.displayName}."
            else "Check Bell's Market board for local orders."
        }
    }

    private fun addToMap(map: MutableMap<ItemId, Int>, item: ItemId, qty: Int) {
        if (qty <= 0) return
        map[item] = (map[item] ?: 0) + qty
    }

    private fun removeFromMap(map: MutableMap<ItemId, Int>, item: ItemId, qty: Int) {
        val current = map[item] ?: 0
        val left = current - qty
        if (left <= 0) map.remove(item) else map[item] = left
    }

    private fun fail(state: GameState, reason: String): ActionOutcome =
        ActionOutcome(state = state, success = false, message = reason, sfxCue = SfxCue.WARNING)
}
