package com.lowwatercounty.game.ui

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.lowwatercounty.game.media.PixelAssetStore
import com.lowwatercounty.game.sim.DialogueNodeData
import com.lowwatercounty.game.sim.EventId
import com.lowwatercounty.game.sim.FacilityId
import com.lowwatercounty.game.sim.GameClock
import com.lowwatercounty.game.sim.GameRules
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.ItemId
import com.lowwatercounty.game.sim.LocationId
import com.lowwatercounty.game.sim.NpcId
import com.lowwatercounty.game.sim.SkillId
import com.lowwatercounty.game.sim.SupplyRewardChoice

object LocationScreenBuilder {

    data class Callbacks(
        val onListenRadio: () -> Unit,
        val onExploreFreely: () -> Unit,
        val onOpenDialogue: (NpcId) -> Unit,
        val onRest: () -> Unit,
        val onSleep: () -> Unit,
        val onEatRation: () -> Unit,
        val onUnloadAll: () -> Unit,
        val onBuildFacility: (FacilityId, Boolean) -> Unit,
        val onPlantCrop: () -> Unit,
        val onWaterPlot: () -> Unit,
        val onHarvestPlot: () -> Unit,
        val onMineQuarry: (ItemId) -> Unit,
        val onReturnCart: () -> Unit,
        val onSearchBoxcar: () -> Unit,
        val onSearchSpot: (Int) -> Unit,
        val onInsightBestSpot: () -> Unit,
        val onTakeLoot: (Boolean, Int, ItemId, Int) -> Unit,
        val onLeaveLoot: (Boolean, Int) -> Unit,
        val onJuneShareChoice: (Boolean) -> Unit,
        val onConflictTalk: () -> Unit,
        val onConflictTradeRation: () -> Unit,
        val onConflictBrace: () -> Unit,
        val onConflictPushBack: () -> Unit,
        val onConflictWithdraw: () -> Unit,
        val onSellMarket: (ItemId, Int) -> Unit,
        val onBuyMarket: (ItemId, Int) -> Unit,
        val onExchangeProduce: () -> Unit,
        val onFirstAid: () -> Unit,
        val onAcceptMarketRun: () -> Unit,
        val onDeliverMarketRun: () -> Unit,
        val onContributeFootbridge: () -> Unit,
        val onCompleteFootbridge: () -> Unit,
        val onCompleteSupplyOrder: (SupplyRewardChoice) -> Unit,
        val onReturnHome: () -> Unit,
        val onRescue: () -> Unit
    )

    fun buildLocationActions(
        context: Context,
        ui: UiKit,
        state: GameState,
        cb: Callbacks
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // 1. Rescue prompt if 0 HP or stranded without stamina to walk home
        if (GameRules.needsRescue(state)) {
            root.addView(buildRescuePanel(ui, state, cb))
        }

        // 2. Pending June share decision takes priority
        if (state.pendingShareDecision) {
            root.addView(buildJuneSharePanel(context, ui, state, cb))
            return root
        }

        // 3. Pending Contested Crate conflict takes priority
        if (state.pendingConflict != null) {
            root.addView(buildConflictPanel(ui, state, cb))
            return root
        }

        // 4. Active County Event Banner if relevant to this location
        val activeEv = GameRules.activeEvent(state)
        if (activeEv != null && activeEv.location == state.location) {
            root.addView(ui.panel().apply {
                addView(ui.iconTextRow(activeEv.markerAsset, "${activeEv.title} · Until ${GameClock.formatTime12h(activeEv.closeMinute)}", ui.amber, bold = true))
                addView(ui.bodyText(activeEv.announcement, ui.paper))
            })
        }

        // 5. Location-specific panels
        when (state.location) {
            LocationId.GARAGE -> buildGaragePanels(context, ui, state, cb, root)
            LocationId.MARKET -> buildMarketPanels(context, ui, state, cb, root)
            LocationId.QUARRY -> buildQuarryPanels(context, ui, state, cb, root)
            LocationId.RAIL_YARD -> buildRailYardPanels(context, ui, state, cb, root)
        }

        return root
    }

    fun buildDialogueOverlay(
        context: Context,
        ui: UiKit,
        assets: PixelAssetStore,
        state: GameState,
        npc: NpcId,
        onChoice: (DialogueNodeData, String) -> Unit,
        onBack: () -> Unit
    ): View {
        val node = GameRules.selectDialogueNode(state, npc, assets.dialogueNodes)
        val trust = state.npcTrust[npc] ?: 0
        val trustLabel = if (trust > 0) "+$trust" else "$trust"

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        root.addView(ui.panel().apply {
            addView(ui.sectionHeader("Encounter · ${state.location.displayName}"))

            val headerRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(10) }

                addView(ui.portraitImage(npc.portraitAsset(node.expression), 84, 98, npc.displayName))
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    addView(ui.titleText(npc.displayName, ui.amber))
                    addView(ui.bodyText(npc.role, ui.recovery))
                    addView(ui.iconTextRow("runtime/ui/ic_trust_24.png", "Trust: $trustLabel (${node.expression})", ui.paper))
                })
            }
            addView(headerRow)

            addView(ui.bodyText("“${node.line}”", ui.paper, bold = true))

            for ((idx, choice) in node.choices.withIndex()) {
                val promiseTerms = promisePreviewForOutcome(choice.outcome)
                if (promiseTerms != null) {
                    addView(ui.bodyText("Promise terms: $promiseTerms", ui.amber))
                }
                val btn = if (idx == 0) {
                    ui.primaryButton(choice.text) { onChoice(node, choice.outcome) }
                } else {
                    ui.secondaryButton(choice.text) { onChoice(node, choice.outcome) }
                }
                addView(btn)
            }

            addView(ui.secondaryButton("Back") { onBack() })
        })

        return root
    }

    private fun buildRescuePanel(ui: UiKit, state: GameState, cb: Callbacks): View = ui.panel().apply {
        addView(ui.iconTextRow("runtime/ui/ic_warning_24.png", "Rescue available", ui.alert, bold = true))
        val why = if (state.health <= 0) {
            "Your health reached 0 HP."
        } else {
            "You do not have enough stamina to walk back to Mercer Garage."
        }
        addView(ui.bodyText("$why Rescue returns you to the garage tomorrow at 7:00 AM with 40 HP and full stamina. Stash, wallet, Basic Tools, and unique quest items survive."))
        addView(ui.primaryButton("Rescue (Preview losses)") {
            val preview = GameRules.previewRescueLoss(state)
            val lostLines = if (preview.itemsLost.isEmpty()) {
                "Items lost: None (0 ordinary pack units)."
            } else {
                "Items lost (${preview.unitsLostCount} of ${preview.totalEligibleUnits} ordinary units, heaviest first):\n" +
                    preview.itemsLost.entries.joinToString("\n") { "• ${it.value} × ${it.key.displayName}" }
            }
            val safeLines = "Protected:\n" + preview.protectedItems.joinToString("\n") { "• $it" }
            ui.showAccessibleConfirmDialog(
                title = "Confirm Rescue",
                message = "Wake at Mercer Garage tomorrow at 7:00 AM with 40 HP and 60 stamina.\n\n$lostLines\n\n$safeLines",
                confirmLabel = "Confirm Rescue",
                cancelLabel = "Cancel"
            ) {
                cb.onRescue()
            }
        })
    }

    private fun buildJuneSharePanel(context: Context, ui: UiKit, state: GameState, cb: Callbacks): View = ui.panel().apply {
        addView(ui.sectionHeader("Promised share"))
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(ui.portraitImage(NpcId.JUNE.portraitAsset("neutral"), 72, 84, NpcId.JUNE.displayName))
            addView(ui.bodyText("June Mercer waits by the boxcar door: “We found extra salvage in the dry corner. Are you keeping your word on the split?”", ui.paper, bold = true))
        }
        addView(row)
        val itemName = state.pendingShareItem?.displayName ?: "Scrap"
        addView(ui.primaryButton("Give June 1 $itemName (Keep promise · Trust +1)") { cb.onJuneShareChoice(true) })
        addView(ui.secondaryButton("Keep everything (Break promise · Trust -1)") { cb.onJuneShareChoice(false) })
    }

    private fun buildConflictPanel(ui: UiKit, state: GameState, cb: Callbacks): View {
        val conflict = state.pendingConflict!!
        val insight = state.skills[SkillId.INSIGHT] ?: 1
        val pushOdds = GameRules.pushBackSuccessPercent(state)
        val failDmg = if (conflict.braced) 5 else 10
        val rations = state.pack[ItemId.RATION] ?: 0

        return ui.panel().apply {
            addView(ui.iconTextRow("runtime/ui/ic_warning_24.png", "Contested crate (Turn-based)", ui.amber, bold = true))
            addView(ui.bodyText("Someone has claimed this crate. Each exchange costs 5 minutes. Withdraw stays open every turn."))
            if (conflict.braced) {
                addView(ui.bodyText("Status: Braced — next incoming hit reduced from 10 HP to 5 HP (does not stack).", ui.recovery, bold = true))
            }

            if (insight >= 2) {
                addView(ui.primaryButton("Talk (Insight $insight · Peaceful resolution · 5 min)") { cb.onConflictTalk() })
            } else if (conflict.rationOfferAvailable) {
                addView(
                    ui.primaryButton(
                        "Trade 1 Ration for crate · 5 min (have $rations)",
                        enabled = rations > 0
                    ) { cb.onConflictTradeRation() }
                )
            } else {
                addView(ui.secondaryButton("Talk (Negotiate · 5 min)") { cb.onConflictTalk() })
            }

            addView(
                ui.primaryButton(
                    "Push back · 5 min ($pushOdds% success · fail: -$failDmg HP & Bruised)"
                ) { cb.onConflictPushBack() }
            )
            addView(
                ui.secondaryButton(
                    if (conflict.braced) "Brace (Already braced)" else "Brace · 5 min (Cut next hit to 5 HP)",
                    enabled = !conflict.braced
                ) { cb.onConflictBrace() }
            )
            addView(ui.secondaryButton("Withdraw · 5 min (Leave crate safely)") { cb.onConflictWithdraw() })
        }
    }

    private fun buildResidentsSection(context: Context, ui: UiKit, state: GameState, cb: Callbacks, root: LinearLayout) {
        val residents = GameRules.residentsAt(state, state.location)
        if (residents.isEmpty()) return
        root.addView(ui.panel().apply {
            addView(ui.sectionHeader("Residents here"))
            for (npc in residents) {
                val trust = state.npcTrust[npc] ?: 0
                val expr = when {
                    trust >= 1 -> "relieved"
                    trust <= -1 -> "guarded"
                    else -> "neutral"
                }
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = ui.dp(8) }
                    addView(ui.portraitImage(npc.portraitAsset(expr), 54, 63, npc.displayName))
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        addView(ui.bodyText(npc.displayName, ui.paper, bold = true))
                        addView(ui.bodyText(npc.role, ui.recovery))
                        addView(ui.secondaryButton("Talk to ${npc.displayName}") { cb.onOpenDialogue(npc) })
                    })
                }
                addView(row)
            }
        })
    }

    private fun buildGaragePanels(
        context: Context,
        ui: UiKit,
        state: GameState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        // Opening Radio Tutorial Gate (PRD Section 07)
        if ("tutorial.radio_heard" !in state.flags) {
            root.addView(ui.panel().apply {
                addView(ui.iconTextRow("runtime/ui/ic_radio_24.png", "Workbench radio is blinking", ui.amber, bold = true))
                addView(ui.bodyText("A dawn county broadcast is coming in from the reservoir valley."))
                addView(ui.primaryButton("Listen to radio") { cb.onListenRadio() })
                addView(ui.secondaryButton("Explore freely") { cb.onExploreFreely() })
            })
        } else {
            val ev = GameRules.activeEvent(state)
            root.addView(ui.panel().apply {
                addView(
                    ui.iconTextRow(
                        "runtime/ui/ic_radio_24.png",
                        if (ev != null) "Radio active: ${ev.title} (${ev.location.displayName})" else "County radio",
                        ui.amber,
                        bold = true
                    )
                )
                if (ev != null) addView(ui.bodyText(ev.announcement, ui.paper))
                addView(ui.secondaryButton("Listen to radio") { cb.onListenRadio() })
            })
        }

        // Residents at Garage
        buildResidentsSection(context, ui, state, cb, root)

        // Home Actions (Cot, Ration, Unload)
        root.addView(ui.panel().apply {
            addView(ui.sectionHeader("Home actions"))
            val packUnits = state.pack.values.sum()
            if (packUnits > 0) {
                addView(ui.primaryButton("Unload pack to stash ($packUnits units · Free)") { cb.onUnloadAll() })
            }
            addView(ui.secondaryButton("Rest in cot · 30 min (+20 stamina, dries Soaked)") { cb.onRest() })
            addView(ui.secondaryButton("Sleep until 7:00 AM (Full stamina, +20 HP, Rested)") { cb.onSleep() })
            val rations = GameRules.totalRationsAccessible(state)
            if (rations > 0) {
                addView(ui.secondaryButton("Eat 1 Ration · 5 min (+15 stamina, Well Fed · have $rations)") { cb.onEatRation() })
            }
        })

        // Garden Bed Panel (when built)
        if (FacilityId.GARDEN_BED in state.facilities) {
            root.addView(ui.panel().apply {
                addView(ui.sectionHeader("Garden Bed"))
                addView(ui.bodyText(GameRules.gardenStatusSummary(state), ui.recovery))
                val g = state.garden
                when {
                    !g.hasCrop -> {
                        val seeds = GameRules.totalSeedsAtGarage(state)
                        addView(
                            ui.primaryButton(
                                "Plant 1 Seed Packet · 10 min / 2 stam (have $seeds)",
                                enabled = seeds > 0 && state.stamina >= 2
                            ) { cb.onPlantCrop() }
                        )
                    }
                    g.growthTicks >= 2 -> {
                        addView(
                            ui.primaryButton(
                                "Harvest 3 Produce · 10 min / 2 stam",
                                enabled = state.stamina >= 2
                            ) { cb.onHarvestPlot() }
                        )
                    }
                    !g.wateredToday -> {
                        addView(
                            ui.primaryButton(
                                "Water plot · 10 min / 2 stam",
                                enabled = state.stamina >= 2
                            ) { cb.onWaterPlot() }
                        )
                    }
                    else -> {
                        addView(ui.secondaryButton("Watered today — grows at dawn", enabled = false) {})
                    }
                }
            })
        }

        // Build at the Garage (PRD Page 2 Sample Panel Style)
        val garageFacilities = listOf(
            FacilityId.GARDEN_BED,
            FacilityId.WORKBENCH,
            FacilityId.IRRIGATION_PUMP,
            FacilityId.STASH_SHELVES,
            FacilityId.FIELD_CART
        )
        root.addView(ui.panel().apply {
            addView(ui.iconTextRow("runtime/ui/ic_build_24.png", "Build at the garage", ui.amber, bold = true))
            addView(ui.bodyText("Builds draw full materials from Mercer Garage stash and cash in one transaction.", ui.recovery))

            for (fac in garageFacilities) {
                val built = fac in state.facilities
                val duration = GameRules.buildDurationMinutes(state, fac)

                val card = ui.panel()
                card.addView(ui.titleText(fac.displayName + if (built) " (Built)" else "", if (built) ui.recovery else ui.paper))
                card.addView(ui.bodyText(fac.effectSummary, ui.paper))

                if (built) {
                    card.addView(ui.iconTextRow("runtime/ui/ic_check_24.png", "Installed at Mercer Garage.", ui.recovery))
                } else {
                    val matLine = fac.materials.entries.joinToString("   ") { (item, req) ->
                        val owned = GameRules.stashStockOf(state, item)
                        "${item.displayName} $owned / $req"
                    } + "   Cash $${state.cash} / $${fac.cashCost}"
                    card.addView(ui.bodyText(matLine, ui.amber, bold = true))

                    val missingReasons = mutableListOf<String>()
                    if ((fac == FacilityId.IRRIGATION_PUMP || fac == FacilityId.FIELD_CART) && FacilityId.WORKBENCH !in state.facilities) {
                        missingReasons.add("Requires Workbench first")
                    }
                    for ((item, req) in fac.materials) {
                        val owned = GameRules.stashStockOf(state, item)
                        if (owned < req) {
                            val inPack = state.pack[item] ?: 0
                            val packHint = if (inPack > 0) " ($inPack in pack — unload first)" else ""
                            missingReasons.add("Need ${req - owned} more ${item.displayName}$packHint")
                        }
                    }
                    if (state.cash < fac.cashCost) {
                        missingReasons.add("Need $${fac.cashCost - state.cash} more cash")
                    }

                    if (fac == FacilityId.FIELD_CART) {
                        val mechRank = state.skills[SkillId.MECHANICS] ?: 1
                        val juneReady = GameRules.canUseJuneCartService(state)
                        val soloOk = mechRank >= 2 && missingReasons.isEmpty()
                        val juneCashOk = state.cash >= fac.cashCost + 5
                        val juneOk = juneReady && juneCashOk && missingReasons.none { !it.startsWith("Need $") }

                        if (mechRank < 2) {
                            card.addView(ui.bodyText("Skill path: Mechanics rank 2 (current $mechRank), OR pay June $5 extra ($20 total) at Trust +1.", ui.recovery))
                        }
                        if (missingReasons.isNotEmpty()) {
                            card.addView(ui.bodyText("Missing: ${missingReasons.joinToString("; ")}.", ui.alert))
                        }
                        card.addView(
                            ui.primaryButton("Build (Solo) · $duration min", enabled = soloOk) {
                                cb.onBuildFacility(fac, false)
                            }
                        )
                        if (mechRank < 2) {
                            card.addView(
                                ui.secondaryButton(
                                    if (juneReady) "Build with June (+$5 = $${fac.cashCost + 5}) · $duration min"
                                    else "Build with June (Requires June Trust +1)",
                                    enabled = juneOk
                                ) {
                                    cb.onBuildFacility(fac, true)
                                }
                            )
                        }
                    } else {
                        if (missingReasons.isNotEmpty()) {
                            card.addView(ui.bodyText("Missing: ${missingReasons.joinToString("; ")}.", ui.alert))
                        }
                        card.addView(
                            ui.primaryButton("Build · $duration min", enabled = missingReasons.isEmpty()) {
                                cb.onBuildFacility(fac, false)
                            }
                        )
                    }
                }
                addView(card)
            }
        })
    }

    private fun buildMarketPanels(
        context: Context,
        ui: UiKit,
        state: GameState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        val staffed = GameRules.isMarketStaffed(state)

        // Chalkboard status
        root.addView(ui.panel().apply {
            addView(ui.sectionHeader("Counter chalkboard"))
            addView(
                ui.iconTextRow(
                    if (staffed) "runtime/ui/ic_check_24.png" else "runtime/ui/ic_warning_24.png",
                    GameRules.marketChalkboardText(state),
                    if (staffed) ui.recovery else ui.amber,
                    bold = true
                )
            )
        })

        // Residents at Market
        buildResidentsSection(context, ui, state, cb, root)

        // Market Run Event Order (Day 3, 6, 9... 8 AM–4 PM)
        if (GameRules.isMarketRunActive(state) && !GameRules.isEventCompletedToday(state, EventId.MARKET_RUN)) {
            val lumber = state.pack[ItemId.LUMBER] ?: 0
            val accepted = state.marketRunAcceptedDay == state.day
            root.addView(ui.panel().apply {
                addView(ui.iconTextRow("runtime/events/marker_market_run_32.png", "Market Run Order (Until 4:00 PM)", ui.amber, bold = true))
                addView(ui.bodyText("Deliver 3 Lumber for $8. Improves Eli's trust on first kept promise. Refusal is neutral; breaking an accepted promise lowers trust."))
                if (!accepted) {
                    addView(ui.secondaryButton("Accept Market Run promise (Due 4:00 PM)") { cb.onAcceptMarketRun() })
                } else {
                    addView(ui.bodyText("Promise active — deliver 3 Lumber before 4:00 PM.", ui.amber))
                }
                addView(
                    ui.primaryButton(
                        "Deliver 3 Lumber for $8 (in pack: $lumber)",
                        enabled = lumber >= 3
                    ) { cb.onDeliverMarketRun() }
                )
            })
        }

        // County Footbridge Community Board
        root.addView(ui.panel().apply {
            addView(ui.sectionHeader("County Footbridge project"))
            when {
                GameRules.isBridgeOpen(state) -> {
                    addView(ui.iconTextRow("runtime/ui/ic_check_24.png", "County Footbridge is open! Market ↔ Rail Yard is 15 minutes permanently.", ui.recovery, bold = true))
                }
                !GameRules.isPumpRepaired(state) || state.harvestCount < 1 -> {
                    val pumpText = if (GameRules.isPumpRepaired(state)) "Done" else "Pending"
                    val cropText = if (state.harvestCount >= 1) "Done" else "Pending"
                    addView(ui.iconTextRow("runtime/ui/ic_lock_24.png", "Unlocks after Irrigation Pump ($pumpText) and first crop harvest ($cropText).", ui.paper))
                }
                else -> {
                    addView(
                        ui.bodyText(
                            "Lumber ${state.footbridgeLumber}/12 · Stone ${state.footbridgeStone}/8 · Scrap ${state.footbridgeScrap}/6 · Cash $${state.footbridgeCash}/$35",
                            ui.amber,
                            bold = true
                        )
                    )
                    if (GameRules.isFootbridgeReadyToBuild(state)) {
                        addView(ui.primaryButton("Complete Footbridge · 120 min") { cb.onCompleteFootbridge() })
                    } else {
                        addView(ui.bodyText("Contribute in batches from your pack and wallet."))
                        addView(ui.primaryButton("Contribute available pack stock & cash") { cb.onContributeFootbridge() })
                    }
                }
            }
        })

        // Post-Bridge Surplus Supply Orders
        if (GameRules.isBridgeOpen(state)) {
            val reqItem = GameRules.supplyOrderMaterial(state.day)
            val have = state.pack[reqItem] ?: 0
            root.addView(ui.panel().apply {
                addView(ui.sectionHeader("County supply order (rotates every 3 days)"))
                addView(ui.bodyText("Requested now: 6 ${reqItem.displayName} (you carry $have)."))
                if (!state.supplyOrder.claimedGarageSign) {
                    addView(ui.primaryButton("Turn in 6 ${reqItem.displayName} → Cosmetic Garage Sign", enabled = have >= 6) {
                        cb.onCompleteSupplyOrder(SupplyRewardChoice.GARAGE_SIGN)
                    })
                }
                if (!state.supplyOrder.claimedResidentStory) {
                    addView(ui.primaryButton("Turn in 6 ${reqItem.displayName} → Resident Story", enabled = have >= 6) {
                        cb.onCompleteSupplyOrder(SupplyRewardChoice.RESIDENT_STORY)
                    })
                }
                if (state.supplyOrder.claimedGarageSign && state.supplyOrder.claimedResidentStory) {
                    addView(ui.primaryButton("Turn in 6 ${reqItem.displayName} → $10 Payout", enabled = have >= 6) {
                        cb.onCompleteSupplyOrder(SupplyRewardChoice.CASH_PAYOUT)
                    })
                }
            })
        }

        // Buyback / Drop Box (ALWAYS usable even when Mae is away)
        root.addView(ui.panel().apply {
            addView(ui.sectionHeader(if (staffed) "Sell goods (Counter open)" else "Sell goods (Drop box open)"))
            val sellables = listOf(ItemId.LUMBER, ItemId.SCRAP, ItemId.STONE, ItemId.PRODUCE)
            var any = false
            for (item in sellables) {
                val qty = state.pack[item] ?: 0
                if (qty > 0) {
                    any = true
                    val price = item.sellPrice ?: 0
                    addView(ui.secondaryButton("Sell 1 ${item.displayName} (+$$price · have $qty)") {
                        cb.onSellMarket(item, 1)
                    })
                    if (qty > 1) {
                        addView(ui.secondaryButton("Sell all $qty ${item.displayName} (+$${price * qty})") {
                            cb.onSellMarket(item, qty)
                        })
                    }
                }
            }
            if (!any) {
                addView(ui.bodyText("Carry Lumber ($2), Scrap ($2), Stone ($1), or Produce ($4) in your pack to sell here."))
            }
        })

        // Staffed Store Purchases, Barter & Clinic
        root.addView(ui.panel().apply {
            addView(ui.sectionHeader("Buy supplies & first-aid counter"))
            if (!staffed) {
                addView(ui.bodyText("Purchases, crop exchange, and first aid wait until Mae returns (8:00 AM–6:00 PM).", ui.alert))
            }
            val buyables = listOf(ItemId.SEED_PACKET, ItemId.RATION, ItemId.PUMP_BEARING)
            for (item in buyables) {
                val price = item.buyPrice ?: 0
                val w = GameClock.formatWeightHalfLb(item.weightHalfLb)
                val canAfford = staffed && state.cash >= price && GameRules.canFitInPack(state, item, 1)
                addView(
                    ui.secondaryButton(
                        "Buy 1 ${item.displayName} · $$price (+$w lb)",
                        enabled = canAfford
                    ) { cb.onBuyMarket(item, 1) }
                )
            }
            val produce = state.pack[ItemId.PRODUCE] ?: 0
            addView(
                ui.secondaryButton(
                    "Exchange 1 Produce → 1 Ration (have $produce)",
                    enabled = staffed && produce > 0
                ) { cb.onExchangeProduce() }
            )
            val freeAid = "mae.free_aid_available" in state.flags
            val aidLabel = if (freeAid) "First aid · FREE (+30 HP, clears Bruised)" else "First aid · $4 (+30 HP, clears Bruised)"
            val aidNeeded = state.health < GameState.MAX_HEALTH || state.bruised
            addView(
                ui.primaryButton(
                    aidLabel,
                    enabled = staffed && aidNeeded && (freeAid || state.cash >= 4)
                ) { cb.onFirstAid() }
            )
        })

        addReturnHomeButton(ui, state, cb, root)
    }

    private fun buildQuarryPanels(
        context: Context,
        ui: UiKit,
        state: GameState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        buildResidentsSection(context, ui, state, cb, root)

        // Borrowed cart return prompt
        if (state.cartLoanActiveDay == state.day) {
            root.addView(ui.panel().apply {
                addView(ui.iconTextRow("runtime/ui/ic_clock_24.png", "Return Eli's borrowed cart by 6:00 PM today.", ui.amber, bold = true))
                addView(ui.primaryButton("Return cart to Eli (Free · Keep promise)") { cb.onReturnCart() })
            })
        }

        // Guaranteed quarry outputs (30 min / 8 stamina, -2 if Rested)
        val cost = GameRules.mineStaminaCost(state)
        val curW = GameRules.packWeightHalfLb(state)
        val capW = GameRules.packLimitHalfLb(state)
        root.addView(ui.panel().apply {
            addView(ui.iconTextRow("runtime/ui/ic_mine_24.png", "Mine / gather offcuts · 30 min / $cost stamina", ui.amber, bold = true))
            addView(ui.bodyText("Guaranteed yield keeps base building possible. Current: ${GameClock.formatWeightPack(curW, capW)}.", ui.recovery))

            val options = listOf(
                Triple(ItemId.LUMBER, "Gather 2 Lumber offcuts", "+4 lb"),
                Triple(ItemId.SCRAP, "Sort 2 Scrap from bins", "+2 lb"),
                Triple(ItemId.STONE, "Mine 2 Stone from work face", "+6 lb")
            )
            for ((item, label, wt) in options) {
                val afterW = curW + item.weightHalfLb * 2
                val fits = afterW <= capW
                val canDo = fits && state.stamina >= cost
                val preview = "After: ${GameClock.formatWeightHalfLb(afterW)} / ${GameClock.formatWeightHalfLb(capW)} lb"
                addView(
                    ui.primaryButton(
                        "$label ($wt · $preview)",
                        enabled = canDo
                    ) { cb.onMineQuarry(item) }
                )
            }
        })

        addReturnHomeButton(ui, state, cb, root)
    }

    private fun buildRailYardPanels(
        context: Context,
        ui: UiKit,
        state: GameState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        buildResidentsSection(context, ui, state, cb, root)

        val searchCost = GameRules.searchStaminaCost(state)
        val lowWater = GameRules.isLowWaterOpen(state)

        // 1. Blue Boxcar (Low Water)
        root.addView(ui.panel().apply {
            addView(ui.sectionHeader("Exposed blue boxcar"))
            if (lowWater) {
                val minsLeft = EventId.LOW_WATER.closeMinute - state.minuteOfDay
                val finishPastNoon = state.minuteOfDay + 15 > EventId.LOW_WATER.closeMinute
                addView(
                    ui.iconTextRow(
                        "runtime/ui/ic_warning_24.png",
                        "Water is rising. The boxcar closes at noon ($minsLeft min remaining).",
                        if (finishPastNoon) ui.alert else ui.amber,
                        bold = true
                    )
                )
                if (finishPastNoon) {
                    addView(ui.bodyText("Warning: Starting a 15-min search now finishes past 12:00 PM (yields Soaked and no boxcar loot).", ui.alert))
                }
                if (state.boxcarSearchedDay != state.day) {
                    addView(
                        ui.primaryButton(
                            "Search blue boxcar · 15 min / $searchCost stamina",
                            enabled = state.stamina >= searchCost
                        ) { cb.onSearchBoxcar() }
                    )
                } else if (state.boxcarRemainingItems.isEmpty()) {
                    addView(ui.bodyText("Boxcar cleared for today's low water.", ui.recovery))
                }
            } else {
                addView(ui.bodyText("High water covers the railcar siding. Return during Low Water (Day 1 and every 3 days, 7:00 AM–12:00 PM). The road home stays open.", ui.paper))
            }

            if (state.boxcarRemainingItems.isNotEmpty()) {
                buildLootList(ui, state, fromBoxcar = true, spotIndex = 0, items = state.boxcarRemainingItems, cb = cb, container = this)
            }
        })

        // 2. Two Ordinary Yard Crates
        val insight = state.skills[SkillId.INSIGHT] ?: 1
        root.addView(ui.panel().apply {
            addView(ui.iconTextRow("runtime/ui/ic_search_24.png", "Ordinary salvage spots · 15 min / $searchCost stamina", ui.amber, bold = true))
            if (insight >= 3 && state.bestSpotRevealedDay != state.day) {
                addView(ui.secondaryButton("Insight Rank 3: Reveal best spot today (Free)") { cb.onInsightBestSpot() })
            }

            for (spotIdx in 0..1) {
                val spot = state.yardSpots[spotIdx]
                val searchedToday = spot?.searchedDay == state.day
                val isBest = state.bestSpotRevealedDay == state.day && state.bestSpotIndex == spotIdx

                val card = ui.panel()
                val title = "Yard Crate #${spotIdx + 1}" + if (isBest) " ★ Best spot today" else ""
                card.addView(ui.bodyText(title, if (isBest) ui.amber else ui.paper, bold = true))

                if (insight >= 2 && !searchedToday) {
                    card.addView(ui.bodyText(GameRules.spotClueLabel(state.worldSeed, state.day, spotIdx), ui.recovery))
                }

                when {
                    !searchedToday -> {
                        card.addView(
                            ui.primaryButton(
                                "Search Crate #${spotIdx + 1} · 15 min / $searchCost stamina",
                                enabled = state.stamina >= searchCost
                            ) { cb.onSearchSpot(spotIdx) }
                        )
                    }
                    spot != null && spot.remainingItems.isNotEmpty() -> {
                        buildLootList(ui, state, fromBoxcar = false, spotIndex = spotIdx, items = spot.remainingItems, cb = cb, container = card)
                    }
                    else -> {
                        card.addView(ui.bodyText("This spot has been searched today. Refreshes tomorrow.", ui.recovery))
                    }
                }
                addView(card)
            }
        })

        addReturnHomeButton(ui, state, cb, root)
    }

    private fun buildLootList(
        ui: UiKit,
        state: GameState,
        fromBoxcar: Boolean,
        spotIndex: Int,
        items: Map<ItemId, Int>,
        cb: Callbacks,
        container: LinearLayout
    ) {
        val curW = GameRules.packWeightHalfLb(state)
        val capW = GameRules.packLimitHalfLb(state)
        container.addView(ui.bodyText("Found items (unclaimed items stay here until tomorrow):", ui.amber, bold = true))
        for ((item, qty) in items) {
            val addW = item.weightHalfLb * qty
            val afterW = curW + addW
            val fitsAll = afterW <= capW
            val fitsOne = curW + item.weightHalfLb <= capW
            container.addView(
                ui.iconTextRow(
                    item.iconAsset,
                    "${item.displayName} × $qty (+${GameClock.formatWeightHalfLb(addW)} lb · Pack after: ${GameClock.formatWeightHalfLb(afterW)}/${GameClock.formatWeightHalfLb(capW)} lb)",
                    ui.paper
                )
            )
            if (fitsAll) {
                container.addView(ui.primaryButton("Take $qty ${item.displayName}") {
                    cb.onTakeLoot(fromBoxcar, spotIndex, item, qty)
                })
            } else if (fitsOne && qty > 1) {
                container.addView(ui.primaryButton("Take 1 ${item.displayName}") {
                    cb.onTakeLoot(fromBoxcar, spotIndex, item, 1)
                })
            } else {
                container.addView(ui.secondaryButton("Pack full — cannot take ${item.displayName}", enabled = false) {})
            }
        }
        container.addView(ui.secondaryButton("Leave remaining items") {
            val hasQuest = ItemId.PUMP_BEARING in items && !GameRules.isPumpRepaired(state)
            if (hasQuest) {
                ui.showAccessibleConfirmDialog(
                    title = "Leave Pump Bearing?",
                    message = "You have not taken the Pump Bearing yet. Leave it behind anyway?",
                    confirmLabel = "Leave behind",
                    cancelLabel = "Cancel"
                ) {
                    cb.onLeaveLoot(fromBoxcar, spotIndex)
                }
            } else {
                cb.onLeaveLoot(fromBoxcar, spotIndex)
            }
        })
    }

    private fun addReturnHomeButton(ui: UiKit, state: GameState, cb: Callbacks, root: LinearLayout) {
        if (state.location == LocationId.GARAGE) return
        val homePlan = GameRules.walkPlan(state, LocationId.GARAGE)
        root.addView(ui.panel().apply {
            addView(
                ui.secondaryButton(
                    "Return home to Mercer Garage · ${homePlan.totalMinutes} min / ${homePlan.totalStamina} stamina",
                    enabled = state.stamina >= homePlan.totalStamina && state.health > 0
                ) { cb.onReturnHome() }
            )
        })
    }

    private fun promisePreviewForOutcome(outcome: String): String? = when (outcome) {
        "june.share.accept" -> "Split the Low Water boxcar haul before noon. Keeping your word raises June's Trust (+1)."
        "eli.loan.accept", "eli.loan.check" -> "Return Eli's cart to Slate Run Quarry by 6:00 PM today (+6 lb cap). Late return suspends borrowing until repaid with 2 Lumber."
        "mae.delivery.promise" -> "Bring 1 Ration to Mae at Slate Run Quarry before 3:00 PM today. Breaking this promise lowers Mae's Trust."
        else -> null
    }
}
