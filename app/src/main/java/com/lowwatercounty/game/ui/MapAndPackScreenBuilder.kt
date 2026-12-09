package com.lowwatercounty.game.ui

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.lowwatercounty.game.media.PixelAssetStore
import com.lowwatercounty.game.sim.GameClock
import com.lowwatercounty.game.sim.GameRules
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.ItemId
import com.lowwatercounty.game.sim.LocationId

object MapAndPackScreenBuilder {

    fun buildMapScreen(
        context: Context,
        ui: UiKit,
        assets: PixelAssetStore,
        state: GameState,
        selectedDest: LocationId,
        onSelectDestination: (LocationId) -> Unit,
        onConfirmTravel: (LocationId) -> Unit
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // Visual north-up County Map Canvas
        root.addView(ui.panel().apply {
            addView(ui.iconTextRow("runtime/ui/ic_map_24.png", "County map (north up)", ui.amber, bold = true))
            val mapCanvas = CountyMapCanvasView(context, assets) { tapped ->
                onSelectDestination(tapped)
            }
            mapCanvas.bind(state, selectedDest)
            addView(mapCanvas)
            val bridgeStatus = if (GameRules.isBridgeOpen(state)) {
                "Footbridge OPEN · Market ↔ Rail Yard is 15 min."
            } else {
                "Footbridge CLOSED (dotted) · Repair via Bell's Market after pump & first harvest."
            }
            addView(ui.bodyText(bridgeStatus, if (GameRules.isBridgeOpen(state)) ui.recovery else ui.paper))
        })

        // Route Preview & Commit Panel
        val plan = GameRules.walkPlan(state, selectedDest)
        val etaMinute = state.minuteOfDay + plan.totalMinutes
        val etaDay = state.day + (etaMinute / GameClock.MINUTES_PER_DAY)
        val etaMod = etaMinute % GameClock.MINUTES_PER_DAY
        val activeEv = GameRules.activeEvent(state)

        root.addView(ui.panel().apply {
            addView(ui.sectionHeader("Selected destination"))
            addView(ui.titleText(selectedDest.displayName, ui.amber))

            if (selectedDest == state.location) {
                addView(ui.bodyText("You are currently here. Pick another location below to preview travel.", ui.recovery))
            } else {
                val itinerary = plan.nodes.joinToString(" → ") { it.displayName }
                addView(ui.bodyText("Route: $itinerary", ui.paper, bold = true))
                addView(
                    ui.iconTextRow(
                        "runtime/ui/ic_clock_24.png",
                        "Duration: ${plan.totalMinutes} min · Arrival: ${GameClock.formatDayTime(etaDay, etaMod)}",
                        ui.recovery
                    )
                )
                val staminaColor = if (state.stamina >= plan.totalStamina) ui.recovery else ui.alert
                val wellFedTag = if (GameRules.isWellFed(state)) " (Well Fed -1/leg)" else ""
                addView(
                    ui.iconTextRow(
                        "runtime/ui/ic_stamina_24.png",
                        "Stamina cost: ${plan.totalStamina} (have ${state.stamina})$wellFedTag",
                        staminaColor
                    )
                )

                if (plan.alternateNote != null) {
                    addView(ui.iconTextRow("runtime/ui/ic_lock_24.png", plan.alternateNote, ui.amber))
                }

                if (selectedDest == LocationId.MARKET) {
                    val arrivalState = state.copy(day = etaDay, minuteOfDay = etaMod)
                    val staffedText = if (GameRules.isMarketStaffed(arrivalState)) {
                        "Market counter will be staffed upon arrival."
                    } else {
                        "Market counter closed upon arrival (${GameRules.marketChalkboardText(arrivalState)})"
                    }
                    addView(ui.bodyText(staffedText, ui.paper))
                }

                if (activeEv != null && activeEv.location == selectedDest) {
                    if (etaDay > state.day || etaMod >= activeEv.closeMinute) {
                        addView(
                            ui.iconTextRow(
                                "runtime/ui/ic_warning_24.png",
                                "Warning: ${activeEv.title} closes at ${GameClock.formatTime12h(activeEv.closeMinute)} (before your arrival).",
                                ui.alert,
                                bold = true
                            )
                        )
                    } else {
                        addView(
                            ui.iconTextRow(
                                "runtime/ui/ic_warning_24.png",
                                "Active event: ${activeEv.title} open until ${GameClock.formatTime12h(activeEv.closeMinute)}.",
                                ui.amber
                            )
                        )
                    }
                }

                val canWalk = state.stamina >= plan.totalStamina && state.health > 0 && state.pendingConflict == null && !state.pendingShareDecision
                addView(
                    ui.primaryButton(
                        "Travel to ${selectedDest.displayName} · ${plan.totalMinutes} min",
                        enabled = canWalk
                    ) {
                        onConfirmTravel(selectedDest)
                    }
                )
            }
        })

        // Equivalent Accessible Selectable Location List (PRD Gate G4)
        root.addView(ui.panel().apply {
            addView(ui.sectionHeader("Location list (accessible selector)"))
            for (loc in LocationId.entries) {
                val p = GameRules.walkPlan(state, loc)
                val isHere = loc == state.location
                val isSelected = loc == selectedDest
                val eventBadge = if (activeEv != null && activeEv.location == loc) " · [${activeEv.title}]" else ""
                val marketNote = if (loc == LocationId.MARKET) {
                    if (GameRules.isMarketStaffed(state)) " · Staffed" else " · Drop box only"
                } else ""
                val suffix = when {
                    isHere -> " (Current location)"
                    else -> " · ${p.totalMinutes} min / ${p.totalStamina} stam"
                }
                val prefix = if (isSelected) "▶ " else ""
                val label = "$prefix${loc.displayName}$suffix$eventBadge$marketNote"
                val btn = if (isSelected) {
                    ui.primaryButton(label) { onSelectDestination(loc) }
                } else {
                    ui.secondaryButton(label) { onSelectDestination(loc) }
                }
                addView(btn)
            }
        })

        return root
    }

    data class PackCallbacks(
        val onOpenCharacter: () -> Unit,
        val onEatRation: () -> Unit,
        val onUnloadItem: (ItemId, Int) -> Unit,
        val onUnloadAll: () -> Unit,
        val onLoadFromStash: (ItemId, Int) -> Unit,
        val onDropFromPack: (ItemId, Int) -> Unit,
        val onReturnHome: () -> Unit
    )

    fun buildPackScreen(
        context: Context,
        ui: UiKit,
        state: GameState,
        cb: PackCallbacks
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // Character & Journal entry point (PRD Section 08: "Character opens from Pack.")
        root.addView(ui.panel().apply {
            val cpLabel = if (state.cp > 0) "Character & Journal (${state.cp} CP ready!)" else "Character & Journal (Lvl ${state.level})"
            addView(ui.primaryButton(cpLabel) { cb.onOpenCharacter() })
        })

        // Pack capacity & wallet summary
        val curW = GameRules.packWeightHalfLb(state)
        val capW = GameRules.packLimitHalfLb(state)
        val cartNote = when {
            GameRules.hasPersonalCart(state) -> "Includes Field Cart (+6 lb)."
            GameRules.hasActiveLoanedCart(state) -> "Includes Eli's loaned cart (+6 lb until 6:00 PM)."
            else -> "Base cap from Strength rank ${state.skills[com.lowwatercounty.game.sim.SkillId.STRENGTH] ?: 1}."
        }
        val bruiseNote = if (state.bruised) " Bruised (-2 lb)." else ""

        root.addView(ui.panel().apply {
            addView(ui.iconTextRow("runtime/ui/ic_weight_24.png", GameClock.formatWeightPack(curW, capW), if (curW >= capW) ui.alert else ui.amber, bold = true))
            addView(ui.bodyText("$cartNote$bruiseNote", ui.recovery))
            addView(ui.iconTextRow("runtime/ui/ic_cash_24.png", "Wallet: $${state.cash} (safe on rescue)", ui.recovery))
            addView(ui.iconTextRow("runtime/items/item_basic_tools_32.png", "Equipped: Basic Tools (0 lb · protected)", ui.paper))

            if (GameRules.totalRationsAccessible(state) > 0) {
                addView(ui.primaryButton("Eat 1 Ration · 5 min · +15 stamina & Well Fed") { cb.onEatRation() })
            }
            if (state.location != LocationId.GARAGE) {
                val homePlan = GameRules.walkPlan(state, LocationId.GARAGE)
                addView(
                    ui.secondaryButton(
                        "Return home to Mercer Garage · ${homePlan.totalMinutes} min / ${homePlan.totalStamina} stam",
                        enabled = state.stamina >= homePlan.totalStamina && state.health > 0
                    ) { cb.onReturnHome() }
                )
            }
        })

        // Carried Pack Items
        root.addView(ui.panel().apply {
            addView(ui.sectionHeader("Carried in pack"))
            if (state.pack.isEmpty()) {
                addView(ui.bodyText("Your pack is empty."))
            } else {
                if (state.location == LocationId.GARAGE) {
                    addView(ui.primaryButton("Unload all to garage stash (Free)") { cb.onUnloadAll() })
                }
                for ((item, qty) in state.pack) {
                    val totalW = GameClock.formatWeightHalfLb(item.weightHalfLb * qty)
                    val unitW = GameClock.formatWeightHalfLb(item.weightHalfLb)
                    val questBadge = if (item == ItemId.PUMP_BEARING && !GameRules.isPumpRepaired(state)) " [Quest Protected]" else ""

                    val itemCard = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(0, ui.dp(6), 0, ui.dp(6))
                        addView(
                            ui.iconTextRow(
                                item.iconAsset,
                                "${item.displayName} × $qty ($totalW lb · $unitW lb ea)$questBadge",
                                ui.paper,
                                bold = true
                            )
                        )
                        val btnRow = LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                        }
                        if (state.location == LocationId.GARAGE) {
                            btnRow.addView(ui.secondaryButton("Unload 1") { cb.onUnloadItem(item, 1) }.apply {
                                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                                    marginEnd = ui.dp(6)
                                }
                            })
                            if (qty > 1) {
                                btnRow.addView(ui.secondaryButton("Unload all") { cb.onUnloadItem(item, qty) }.apply {
                                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                                })
                            }
                        } else {
                            btnRow.addView(ui.secondaryButton("Leave 1") {
                                if (item == ItemId.PUMP_BEARING && !GameRules.isPumpRepaired(state)) {
                                    ui.showAccessibleConfirmDialog(
                                        title = "Leave quest item?",
                                        message = "Pump Bearing is needed to repair the Irrigation Pump. Are you sure you want to leave 1 behind?",
                                        confirmLabel = "Leave behind",
                                        cancelLabel = "Keep"
                                    ) {
                                        cb.onDropFromPack(item, 1)
                                    }
                                } else {
                                    cb.onDropFromPack(item, 1)
                                }
                            })
                        }
                        addView(btnRow)
                    }
                    addView(itemCard)
                }
            }
        })

        // Mercer Garage Stash
        val stashCount = GameRules.stashOrdinaryCount(state)
        val stashCap = GameRules.stashLimit(state)
        root.addView(ui.panel().apply {
            addView(ui.sectionHeader("Mercer Garage stash ($stashCount / $stashCap ordinary units)"))
            if (state.questStash.isNotEmpty()) {
                for (q in state.questStash) {
                    addView(ui.iconTextRow(q.iconAsset, "${q.displayName} × 1 (Separate quest storage · safe)", ui.amber, bold = true))
                    if (state.location == LocationId.GARAGE) {
                        addView(ui.secondaryButton("Pack ${q.displayName} (${GameClock.formatWeightHalfLb(q.weightHalfLb)} lb)") {
                            cb.onLoadFromStash(q, 1)
                        })
                    }
                }
            }
            if (state.stash.isEmpty()) {
                addView(ui.bodyText("No ordinary items in garage stash."))
            } else {
                for ((item, qty) in state.stash) {
                    val unitW = GameClock.formatWeightHalfLb(item.weightHalfLb)
                    addView(ui.iconTextRow(item.iconAsset, "${item.displayName} × $qty ($unitW lb ea)", ui.paper))
                    if (state.location == LocationId.GARAGE) {
                        addView(ui.secondaryButton("Pack 1 ${item.displayName} (+$unitW lb)") {
                            cb.onLoadFromStash(item, 1)
                        })
                    }
                }
            }
            if (state.location != LocationId.GARAGE) {
                addView(ui.bodyText("Return to Mercer Garage to load or unload stash items for free.", ui.recovery))
            }
        })

        return root
    }
}
