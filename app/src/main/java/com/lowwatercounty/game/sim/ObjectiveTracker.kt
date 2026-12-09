package com.lowwatercounty.game.sim

object ObjectiveTracker {

    val tutorialPages: List<TutorialPage> = listOf(
        TutorialPage(
            stepNumber = 1,
            totalSteps = 4,
            iconAsset = "runtime/ui/ic_base_24.png",
            title = "Your Goal: Reconnect Lowwater County",
            body = "You've taken over Mercer Garage in a flood-cut valley. Your main mission is to build a Garden Bed, harvest your first crop, repair the Irrigation Pump, and rebuild the County Footbridge at Bell's Market.",
            tip = "Tap the Goal bar at the top of the screen anytime to see your checklist and next step."
        ),
        TutorialPage(
            stepNumber = 2,
            totalSteps = 4,
            iconAsset = "runtime/ui/ic_clock_24.png",
            title = "Time, Stamina & Timed Events",
            body = "Walking, searching, and mining use Time and Stamina. Check the Workbench Radio for rotating County Events — Day 1 Low Water opens the Rail Yard boxcar only until 12:00 PM!",
            tip = "Rest (+20 Stam) or Sleep (full Stam, +20 HP, Rested buff) at Mercer Garage, or eat Rations on the road."
        ),
        TutorialPage(
            stepNumber = 3,
            totalSteps = 4,
            iconAsset = "runtime/ui/ic_pack_24.png",
            title = "Grid Backpack vs. Garage Stash",
            body = "Your Pack holds stackable item slots with both a Weight Limit (16 lb base) and a Slot Limit (8 boxes base). Tap any slot to inspect weight, stack size, value, and bulk actions.",
            tip = "Unload materials at Mercer Garage for free — Garage builds pull from your Stash. Raise Strength or build a Field Cart to expand weight and slots!"
        ),
        TutorialPage(
            stepNumber = 4,
            totalSteps = 4,
            iconAsset = "runtime/ui/ic_trust_24.png",
            title = "Residents, Skills & First Move",
            body = "Talk to June, Eli, and Mae to earn Trust (free first aid, cart loans, salvage clues). Earn XP to unlock Character Points (CP) — you start with 1 CP ready to spend in the Hero tab!",
            tip = "Right now: 1) Listen to the Radio, 2) Build your Garden Bed from starting stock, 3) Walk to Lowwater Rail Yard before noon for the Pump Bearing!"
        )
    )

    val quickReferenceGuides: List<Pair<String, String>> = listOf(
        "County Event Schedule (3-Day Cycle)" to
            "• Day 1, 4, 7… Low Water (7 AM–12 PM): Blue Boxcar open at Rail Yard (Pump Bearing!).\n" +
            "• Day 2, 5, 8… Quarry Call (9 AM–3 PM): Mae leaves Market for Quarry. Bring 1 Ration for free first aid.\n" +
            "• Day 3, 6, 9… Market Run (8 AM–4 PM): Deliver 3 Lumber at Bell's Market for $8 & Eli's Trust.",
        "Resident Schedules" to
            "• June Mercer: Rail Yard during Low Water & 12–6 PM; Mercer Garage morning/evening.\n" +
            "• Eli Reed: Slate Run Quarry 7 AM–5 PM (lends +6 lb cart until 6 PM); Market 5–7 PM; Garage evening.\n" +
            "• Mae Collins: Bell's Market 8 AM–6 PM (except Quarry Call 9 AM–3 PM). Drop box stays open 24/7.",
        "Pack Weight, Slots & Rescue" to
            "• Weight cap: 16 lb base (+4 lb per Strength rank, +6 lb Field/Loaned Cart, -2 lb if Bruised).\n" +
            "• Slot cap: 8 stackable boxes base (+2 per Strength rank, +4 with Cart).\n" +
            "• Rescue: If stranded or at 0 HP, returns you home next day (40 HP, 60 Stam). Wallet, Stash, Basic Tools & Quest Bearing stay safe.",
        "Status Effects" to
            "• Rested (Sleep): Next 2 searches/mining cost -2 stamina.\n" +
            "• Well Fed (Ration, 2h): Walking costs -1 stamina per road leg.\n" +
            "• Soaked (High water, 90m): Searches cost +2 stamina. Rest at Garage to dry off.\n" +
            "• Bruised (Failed Push Back): -2 lb carry cap until Sleep or Mae's First Aid."
    )

    fun hasPumpBearingOwned(state: GameState): Boolean =
        GameRules.isPumpRepaired(state) ||
            (state.pack[ItemId.PUMP_BEARING] ?: 0) > 0 ||
            (state.stash[ItemId.PUMP_BEARING] ?: 0) > 0 ||
            ItemId.PUMP_BEARING in state.questStash

    fun milestones(state: GameState): List<ObjectiveStep> {
        val radioDone = "tutorial.radio_heard" in state.flags
        val gardenBuilt = FacilityId.GARDEN_BED in state.facilities
        val harvested = state.harvestCount >= 1
        val hasBearing = hasPumpBearingOwned(state)
        val benchBuilt = FacilityId.WORKBENCH in state.facilities
        val pumpDone = GameRules.isPumpRepaired(state)
        val bridgeOpen = GameRules.isBridgeOpen(state)
        val cartBuilt = FacilityId.FIELD_CART in state.facilities
        val allUniqueOrders = state.supplyOrder.claimedGarageSign && state.supplyOrder.claimedResidentStory

        val steps = mutableListOf<ObjectiveStep>()

        // 1. Radio
        steps.add(
            ObjectiveStep(
                id = "radio",
                title = "Listen to the Workbench Radio",
                summary = "Tune in at Mercer Garage to hear county alerts and today's timed event.",
                progressText = if (radioDone) "Done" else "At Mercer Garage",
                locationHint = LocationId.GARAGE,
                status = if (radioDone) ObjectiveStatus.COMPLETED else ObjectiveStatus.ACTIVE
            )
        )

        // 2. Garden Bed
        val lumOwned = GameRules.totalOwnedStock(state, ItemId.LUMBER)
        val scrOwned = GameRules.totalOwnedStock(state, ItemId.SCRAP)
        steps.add(
            ObjectiveStep(
                id = "garden_bed",
                title = "Build the Garden Bed",
                summary = "Start growing crops for cash and rations. You begin with enough stock in your Garage Stash!",
                progressText = if (gardenBuilt) "Built" else "Lumber ${minOf(lumOwned, 2)}/2 · Scrap ${minOf(scrOwned, 1)}/1 · $${minOf(state.cash, 5)}/$5",
                locationHint = LocationId.GARAGE,
                status = when {
                    gardenBuilt -> ObjectiveStatus.COMPLETED
                    else -> ObjectiveStatus.ACTIVE
                }
            )
        )

        // 3. First Crop Harvest
        val cropProgress = when {
            harvested -> "Harvested (${state.harvestCount}×)"
            !gardenBuilt -> "Requires Garden Bed first"
            !state.garden.hasCrop -> "Plant 1 Seed Packet (have ${GameRules.totalSeedsAtGarage(state)})"
            state.garden.growthTicks >= 2 -> "Ripe! Harvest 3 Produce now"
            state.garden.wateredToday -> "Watered (${state.garden.growthTicks}/2) — sleep to next dawn"
            else -> "Water plot (${state.garden.growthTicks}/2 growth)"
        }
        steps.add(
            ObjectiveStep(
                id = "first_harvest",
                title = "Harvest Your First Crop",
                summary = "Plant a Seed Packet, water it across 2 dawns, and harvest 3 Produce ($4 each at Market).",
                progressText = cropProgress,
                locationHint = LocationId.GARAGE,
                status = when {
                    harvested -> ObjectiveStatus.COMPLETED
                    gardenBuilt -> ObjectiveStatus.ACTIVE
                    else -> ObjectiveStatus.LOCKED
                }
            )
        )

        // 4. Obtain Pump Bearing
        val bearingInStash = ItemId.PUMP_BEARING in state.questStash || (state.stash[ItemId.PUMP_BEARING] ?: 0) > 0
        val bearingProgress = when {
            pumpDone -> "Installed in Pump"
            bearingInStash -> "Stored in Garage Stash"
            hasBearing -> "In Pack — unload at Mercer Garage"
            GameRules.isLowWaterOpen(state) -> "Low Water OPEN! Boxcar closes at 12:00 PM"
            else -> "Next Low Water at Rail Yard, or buy at Market ($12)"
        }
        steps.add(
            ObjectiveStep(
                id = "pump_bearing",
                title = "Obtain a Pump Bearing",
                summary = "Find a free bearing in the Rail Yard Blue Boxcar during Low Water (7 AM–12 PM), or buy a spare at Bell's Market for $12.",
                progressText = bearingProgress,
                locationHint = if (GameRules.isLowWaterOpen(state)) LocationId.RAIL_YARD else LocationId.MARKET,
                status = if (hasBearing) ObjectiveStatus.COMPLETED else ObjectiveStatus.ACTIVE
            )
        )

        // 5. Build Workbench
        steps.add(
            ObjectiveStep(
                id = "workbench",
                title = "Build the Workbench",
                summary = "Unlocks Irrigation Pump repair and Field Cart assembly. Gather Lumber & Scrap at Slate Run Quarry.",
                progressText = if (benchBuilt) "Built" else "Lumber ${minOf(lumOwned, 4)}/4 · Scrap ${minOf(scrOwned, 4)}/4 · $${minOf(state.cash, 10)}/$10",
                locationHint = if (lumOwned >= 4 && scrOwned >= 4 && state.cash >= 10) LocationId.GARAGE else LocationId.QUARRY,
                status = if (benchBuilt) ObjectiveStatus.COMPLETED else ObjectiveStatus.ACTIVE
            )
        )

        // 6. Repair Irrigation Pump
        val pumpProgress = when {
            pumpDone -> "Restored (auto-waters at dawn)"
            !benchBuilt -> "Requires Workbench first"
            else -> "Bearing ${if (hasBearing) 1 else 0}/1 · Scrap ${minOf(scrOwned, 2)}/2 · $${minOf(state.cash, 8)}/$8"
        }
        steps.add(
            ObjectiveStep(
                id = "irrigation_pump",
                title = "Repair the Irrigation Pump",
                summary = "Automatically waters planted crops every dawn and helps unlock the County Footbridge.",
                progressText = pumpProgress,
                locationHint = LocationId.GARAGE,
                status = when {
                    pumpDone -> ObjectiveStatus.COMPLETED
                    benchBuilt -> ObjectiveStatus.ACTIVE
                    else -> ObjectiveStatus.LOCKED
                }
            )
        )

        // 7. County Footbridge
        val bridgeUnlocked = pumpDone && harvested
        val bridgeProgress = when {
            bridgeOpen -> "Open! Market ↔ Rail Yard is 15 min"
            !bridgeUnlocked -> "Unlocks after Pump Repair & 1st Crop Harvest"
            GameRules.isFootbridgeReadyToBuild(state) -> "All materials ready! Complete at Bell's Market"
            else -> "Lumber ${state.footbridgeLumber}/12 · Stone ${state.footbridgeStone}/8 · Scrap ${state.footbridgeScrap}/6 · $${state.footbridgeCash}/$35"
        }
        steps.add(
            ObjectiveStep(
                id = "county_footbridge",
                title = "Rebuild the County Footbridge",
                summary = "Contribute materials in batches at Bell's Market to reopen the permanent 15-min Market ↔ Rail Yard shortcut.",
                progressText = bridgeProgress,
                locationHint = LocationId.MARKET,
                status = when {
                    bridgeOpen -> ObjectiveStatus.COMPLETED
                    bridgeUnlocked -> ObjectiveStatus.ACTIVE
                    else -> ObjectiveStatus.LOCKED
                }
            )
        )

        // 8. Field Cart (recommended upgrade)
        steps.add(
            ObjectiveStep(
                id = "field_cart",
                title = "Upgrade: Build the Field Cart",
                summary = "Permanently adds +6 lb carry weight and +4 backpack grid slots. Needs Workbench + Mechanics 2 (or June Trust +1).",
                progressText = if (cartBuilt) "Built (+6 lb, +4 slots)" else "Scrap ${minOf(scrOwned, 4)}/4 · Lumber ${minOf(lumOwned, 2)}/2 · $${minOf(state.cash, 15)}/$15",
                locationHint = LocationId.GARAGE,
                status = when {
                    cartBuilt -> ObjectiveStatus.COMPLETED
                    benchBuilt -> ObjectiveStatus.ACTIVE
                    else -> ObjectiveStatus.LOCKED
                }
            )
        )

        // 9. Post-bridge Supply Orders
        val reqMat = GameRules.supplyOrderMaterial(state.day)
        steps.add(
            ObjectiveStep(
                id = "supply_orders",
                title = "County Supply Orders",
                summary = "Turn in 6 rotating materials at Bell's Market for the Garage Sign, Resident Story, and $10 payouts.",
                progressText = when {
                    !bridgeOpen -> "Unlocks after County Footbridge"
                    allUniqueOrders -> "All unique rewards claimed (${state.supplyOrder.completedCount} orders)"
                    else -> "Now requesting: 6 ${reqMat.displayName} (in pack: ${state.pack[reqMat] ?: 0})"
                },
                locationHint = LocationId.MARKET,
                status = when {
                    allUniqueOrders -> ObjectiveStatus.COMPLETED
                    bridgeOpen -> ObjectiveStatus.ACTIVE
                    else -> ObjectiveStatus.LOCKED
                }
            )
        )

        return steps
    }

    fun currentObjective(state: GameState): ObjectiveStep {
        val list = milestones(state)
        // Prefer urgent Low Water bearing step while Low Water is open and reachable in time
        val radioDone = "tutorial.radio_heard" in state.flags
        if (radioDone && GameRules.isLowWaterOpen(state) && !hasPumpBearingOwned(state)) {
            val plan = GameRules.walkPlan(state, LocationId.RAIL_YARD)
            val finishMin = state.minuteOfDay + plan.totalMinutes + 15
            if (finishMin <= EventId.LOW_WATER.closeMinute) {
                list.firstOrNull { it.id == "pump_bearing" && it.status == ObjectiveStatus.ACTIVE }?.let { return it }
            }
        }
        return list.firstOrNull { it.status == ObjectiveStatus.ACTIVE } ?: list.last()
    }

    fun completedCount(state: GameState): Pair<Int, Int> {
        val list = milestones(state)
        return list.count { it.status == ObjectiveStatus.COMPLETED } to list.size
    }

    fun contextualHint(state: GameState): SmartHint {
        // 1. Emergency Rescue
        if (GameRules.needsRescue(state)) {
            return SmartHint(
                title = "Stranded — Use Rescue",
                body = if (state.health <= 0) {
                    "Your health hit 0 HP. Use Rescue to wake safely at Mercer Garage tomorrow morning. Wallet, Stash, Basic Tools, and your Quest Bearing stay safe."
                } else {
                    "You don't have enough stamina to walk home. Eat a Ration if you have one, otherwise tap Rescue to recover safely at Mercer Garage."
                },
                actionCue = "Tap Rescue in Area tab (or eat a Ration in Pack).",
                targetLocation = LocationId.GARAGE,
                isUrgent = true
            )
        }

        // 2. Pending mandatory encounters
        if (state.pendingShareDecision) {
            return SmartHint(
                title = "June's Boxcar Split",
                body = "Honoring your promise gives June 1 Scrap and raises her Trust to +1, unlocking dry salvage clues and her Field Cart assembly service (+$5).",
                actionCue = "Decide whether to share with June now.",
                targetLocation = LocationId.RAIL_YARD,
                isUrgent = true
            )
        }
        if (state.pendingConflict != null) {
            val insight = state.skills[SkillId.INSIGHT] ?: 1
            val tip = if (insight >= 2) {
                "Your Insight Rank $insight lets you resolve this peacefully via Talk with zero damage!"
            } else {
                "Talk lets you trade 1 Ration, Brace halves the next hit to 5 HP, or Withdraw lets you leave safely."
            }
            return SmartHint(
                title = "Contested Salvage Crate",
                body = tip,
                actionCue = "Choose an action in the Contested Crate dialog.",
                targetLocation = LocationId.RAIL_YARD,
                isUrgent = true
            )
        }

        // 3. Over-capacity pack (e.g. Bruised or Cart expired)
        if (GameRules.isPackOverCapacity(state)) {
            return SmartHint(
                title = "Pack Over Limit",
                body = "Your carried load exceeds your current weight or slot limit (e.g., Bruised or borrowed cart expired). Nothing was lost, but you can't pick up new items until you make room.",
                actionCue = if (state.location == LocationId.GARAGE) "Unload items to Garage Stash." else "Return to Mercer Garage and unload.",
                targetLocation = LocationId.GARAGE,
                isUrgent = true
            )
        }

        // 4. Urgent promise deadlines today
        val urgentPromise = state.activePromises.firstOrNull {
            it.status == PromiseStatus.ACTIVE && it.deadlineDay == state.day
        }
        if (urgentPromise != null) {
            val minsLeft = (urgentPromise.deadlineMinute - state.minuteOfDay).coerceAtLeast(0)
            if (minsLeft <= 180) {
                return SmartHint(
                    title = "Promise Deadline Soon (${minsLeft}m left)",
                    body = "${urgentPromise.title} for ${urgentPromise.npcId.displayName}: ${urgentPromise.terms}",
                    actionCue = "Head to ${urgentPromise.destination.displayName} before ${GameClock.formatTime12h(urgentPromise.deadlineMinute)}.",
                    targetLocation = urgentPromise.destination,
                    isUrgent = true
                )
            }
        }

        // 5. Radio tutorial step
        if ("tutorial.radio_heard" !in state.flags) {
            return SmartHint(
                title = "Start Here: Tune the Radio",
                body = "Your workbench radio is blinking with Day 1's county report. You also already have enough starting materials in your Garage Stash to build the Garden Bed right away!",
                actionCue = "Tap 'Listen to Radio' in the Area tab.",
                targetLocation = LocationId.GARAGE,
                isUrgent = false
            )
        }

        // 6. Urgent Low Water window if player still needs Pump Bearing
        if (GameRules.isLowWaterOpen(state) && !hasPumpBearingOwned(state)) {
            val plan = GameRules.walkPlan(state, LocationId.RAIL_YARD)
            val finishMin = state.minuteOfDay + plan.totalMinutes + 15
            if (finishMin <= EventId.LOW_WATER.closeMinute) {
                val action = if (state.location == LocationId.RAIL_YARD) {
                    "Talk to June (optional trust boost), then tap 'Search Blue Boxcar' before 12:00 PM!"
                } else {
                    "Open Map → travel to Lowwater Rail Yard (${plan.totalMinutes} min) and search the Blue Boxcar before noon!"
                }
                return SmartHint(
                    title = "Low Water Open — Grab the Pump Bearing!",
                    body = "The reservoir is down until 12:00 PM! Searching the exposed Blue Boxcar at Lowwater Rail Yard gives you a free Pump Bearing (saves $12).",
                    actionCue = action,
                    targetLocation = LocationId.RAIL_YARD,
                    isUrgent = true
                )
            }
        }

        // 7. Low stamina advisory
        if (state.stamina <= 10) {
            val rations = GameRules.totalRationsAccessible(state)
            return SmartHint(
                title = "Low Stamina (${state.stamina}/${GameState.MAX_STAMINA})",
                body = when {
                    state.location == LocationId.GARAGE ->
                        "Rest in your cot (+20 Stam, 30 min) or Sleep until 7:00 AM for full stamina, +20 HP, and the Rested buff."
                    rations > 0 ->
                        "Open your Pack and eat a Ration (+15 Stam & Well Fed) so you can keep working or walk home safely."
                    else ->
                        "Walk back to Mercer Garage soon before running out of stamina to travel."
                },
                actionCue = if (state.location == LocationId.GARAGE) "Tap Rest or Sleep at Mercer Garage." else "Eat a Ration or return home.",
                targetLocation = LocationId.GARAGE,
                isUrgent = true
            )
        }

        // 8. Unclaimed loot left at Rail Yard right now
        if (state.location == LocationId.RAIL_YARD) {
            val hasBoxcarLoot = state.boxcarRemainingItems.isNotEmpty()
            val hasCrateLoot = state.yardSpots.values.any { it.remainingItems.isNotEmpty() }
            if (hasBoxcarLoot || hasCrateLoot) {
                return SmartHint(
                    title = "Pick Up Your Found Loot",
                    body = "You have unclaimed items waiting in an open spot here. Unclaimed loot stays until tomorrow morning.",
                    actionCue = "Tap Open Loot and press Take All.",
                    targetLocation = LocationId.RAIL_YARD
                )
            }
        }

        // 9. Ripe or dry garden crop when at Garage
        if (FacilityId.GARDEN_BED in state.facilities) {
            if (state.garden.hasCrop && state.garden.growthTicks >= 2) {
                return SmartHint(
                    title = "Crop Ready to Harvest!",
                    body = "Your Garden Bed crop is ripe! Harvest 3 Produce (worth $12 at Bell's Market or tradeable for Rations).",
                    actionCue = if (state.location == LocationId.GARAGE) "Open Garden tab → tap Harvest." else "Return to Mercer Garage to harvest.",
                    targetLocation = LocationId.GARAGE
                )
            }
            if (state.garden.hasCrop && !state.garden.wateredToday && state.location == LocationId.GARAGE) {
                return SmartHint(
                    title = "Water Your Garden Plot",
                    body = "Your planted crop needs water today to advance a growth stage at dawn (2 watered dawns to harvest).",
                    actionCue = "Open Garden tab → tap Water Plot (10 min, 2 Stam).",
                    targetLocation = LocationId.GARAGE
                )
            }
        }

        // 10. Unspent Character Points
        if (state.cp > 0) {
            return SmartHint(
                title = "Spend Your Character Point (${state.cp} CP)!",
                body = "Strength (+4 lb & +2 pack slots), Mechanics (solo Field Cart at Rank 2), or Insight (extra clues & peaceful crates at Rank 2). Spending CP costs 0 minutes!",
                actionCue = "Open the Hero tab → Skills to upgrade.",
                targetLocation = null
            )
        }

        // 11. Active main milestone guidance
        val goal = currentObjective(state)
        val extraTip = when (goal.id) {
            "garden_bed" -> "Open Area → Build tab at Mercer Garage and build the Garden Bed (2 Lumber, 1 Scrap, $5 — already in your stash!)."
            "first_harvest" -> if (!state.garden.hasCrop) {
                "Open Area → Garden tab at Mercer Garage to plant your Seed Packet, then water it."
            } else {
                "Water your crop daily and Sleep in your cot to advance dawn cycles until growth reaches 2/2."
            }
            "pump_bearing" -> "Wait for Low Water (every 3 days: Day 1, 4, 7… 7 AM–12 PM) at Rail Yard, or earn $12 selling Produce/Scrap and buy a spare bearing at Bell's Market."
            "workbench" -> {
                val lumNeed = (4 - GameRules.totalOwnedStock(state, ItemId.LUMBER)).coerceAtLeast(0)
                val scrNeed = (4 - GameRules.totalOwnedStock(state, ItemId.SCRAP)).coerceAtLeast(0)
                if (lumNeed == 0 && scrNeed == 0 && state.cash >= 10) {
                    "You have everything for the Workbench! Head to Mercer Garage → Build tab."
                } else {
                    "Visit Slate Run Quarry to gather guaranteed Lumber & Scrap (talk to Eli to borrow his +6 lb cart!), then unload at Mercer Garage."
                }
            }
            "irrigation_pump" -> "At Mercer Garage → Build tab, select Irrigation Pump (needs Pump Bearing, 2 Scrap, and $8)."
            "county_footbridge" -> "Gather Lumber, Stone, and Scrap at Slate Run Quarry and bring batches to Bell's Market → Bridge & Orders tab!"
            else -> "Check Bell's Market for rotating Supply Orders, build upgrades at Mercer Garage, and max out your skills."
        }
        return SmartHint(
            title = "Next Goal: ${goal.title}",
            body = "${goal.summary}\nProgress: ${goal.progressText}",
            actionCue = extraTip,
            targetLocation = goal.locationHint
        )
    }
}
