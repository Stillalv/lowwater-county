package com.lowwatercounty.game.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.lowwatercounty.game.sim.GameClock
import com.lowwatercounty.game.sim.GameRules
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.ItemCategory
import com.lowwatercounty.game.sim.ItemId
import com.lowwatercounty.game.sim.LocationId
import com.lowwatercounty.game.sim.PackSlot
import com.lowwatercounty.game.sim.SkillId

object MapAndPackScreenBuilder {

    enum class PackStorageTab { BACKPACK, STASH }

    data class PackUiState(
        val storageTab: PackStorageTab = PackStorageTab.BACKPACK,
        val selectedSlotIndex: Int = 0,
        val allowEmptySelection: Boolean = false,
        val inspectTools: Boolean = false,
        val sortByWeight: Boolean = false,
        val categoryFilter: ItemCategory? = null
    )

    fun buildMapScreen(
        context: Context,
        ui: UiKit,
        mapCanvas: CountyMapCanvasView,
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

        val activeEv = GameRules.activeEvent(state)

        // 1. Compact North-Up County Map Canvas
        root.addView(ui.panel(paddingH = 8, paddingV = 8, bottomMarginDp = 6).apply {
            val header = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(4) }
                addView(ui.pixelIcon("runtime/ui/ic_map_24.png", 18).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(6)
                })
                addView(TextView(context).apply {
                    text = "County Map (Tap pin or chip)"
                    setTextColor(ui.amber)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setTypeface(null, Typeface.BOLD)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                val bridgeBadge = if (GameRules.isBridgeOpen(state)) {
                    ui.pillBadge("Bridge Open", ui.cardDark, ui.recovery, ui.recovery)
                } else {
                    ui.pillBadge("Bridge Closed", ui.deepSlot, ui.amber, ui.borderDim)
                }
                addView(bridgeBadge)
            }
            addView(header)

            (mapCanvas.parent as? ViewGroup)?.removeView(mapCanvas)
            mapCanvas.bind(state, selectedDest)
            addView(ui.wrapInRoundedFrame(mapCanvas, ui.borderDim))
        })

        // 2. 2x2 Quick Location Selector Chips (accessible equivalent + instant 1-tap switch)
        val locs = listOf(
            LocationId.GARAGE to LocationId.MARKET,
            LocationId.QUARRY to LocationId.RAIL_YARD
        )
        for ((leftLoc, rightLoc) in locs) {
            root.addView(
                ui.twoColumnRow(
                    buildMapLocationChip(context, ui, state, leftLoc, selectedDest, activeEv, onSelectDestination),
                    buildMapLocationChip(context, ui, state, rightLoc, selectedDest, activeEv, onSelectDestination),
                    bottomMarginDp = 5
                )
            )
        }

        // 3. Pinned Route Preview & Travel Button (visible on the same screen!)
        val plan = GameRules.walkPlan(state, selectedDest)
        val etaMinute = state.minuteOfDay + plan.totalMinutes
        val etaDay = state.day + (etaMinute / GameClock.MINUTES_PER_DAY)
        val etaMod = etaMinute % GameClock.MINUTES_PER_DAY

        root.addView(ui.panel(paddingH = 10, paddingV = 8, bottomMarginDp = 4).apply {
            if (selectedDest == state.location) {
                addView(ui.iconTextRow("runtime/ui/ic_check_24.png", "You are at ${selectedDest.displayName}. Tap another area to travel.", ui.recovery, bold = true, iconSizeDp = 18, textSizeSp = 13.5f))
            } else {
                val routeStr = plan.nodes.joinToString(" → ") { shortLocName(it) }
                val wellFedTag = if (GameRules.isWellFed(state)) " (Well Fed)" else ""
                val stamOk = state.stamina >= plan.totalStamina
                val headerRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(TextView(context).apply {
                        text = routeStr
                        setTextColor(ui.paper)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    addView(
                        ui.pillBadge(
                            "ETA ${GameClock.formatTime12h(etaMod)}",
                            ui.deepSlot,
                            ui.recovery,
                            ui.borderDim
                        )
                    )
                }
                addView(headerRow)

                val infoLine = "${plan.totalMinutes} min · ${plan.totalStamina} stam$wellFedTag (have ${state.stamina})"
                addView(ui.smallText(infoLine, if (stamOk) ui.recovery else ui.alert, bold = !stamOk))

                if (plan.alternateNote != null) {
                    addView(ui.smallText("Detour: Footbridge closed (repair at Bell's Market).", ui.amber))
                }

                if (selectedDest == LocationId.MARKET) {
                    val arrivalState = state.copy(day = etaDay, minuteOfDay = etaMod)
                    val staffedText = if (GameRules.isMarketStaffed(arrivalState)) {
                        "Counter staffed on arrival."
                    } else {
                        "Drop box only on arrival (${GameRules.marketChalkboardText(arrivalState)})"
                    }
                    addView(ui.smallText(staffedText, if (GameRules.isMarketStaffed(arrivalState)) ui.recovery else ui.amber))
                }

                if (activeEv != null && activeEv.location == selectedDest) {
                    val missEvent = etaDay > state.day || etaMod >= activeEv.closeMinute
                    val evText = if (missEvent) {
                        "⚠ ${activeEv.title} closes at ${GameClock.formatTime12h(activeEv.closeMinute)} before arrival!"
                    } else {
                        "★ ${activeEv.title} active until ${GameClock.formatTime12h(activeEv.closeMinute)}"
                    }
                    addView(ui.smallText(evText, if (missEvent) ui.alert else ui.amber, bold = true))
                }

                val canWalk = stamOk && state.health > 0 && state.pendingConflict == null && !state.pendingShareDecision
                val btnLabel = if (canWalk) {
                    "Travel to ${selectedDest.displayName} · ${plan.totalMinutes} min"
                } else if (!stamOk) {
                    "Need ${plan.totalStamina} stamina (have ${state.stamina})"
                } else {
                    "Resolve current encounter first"
                }
                addView(ui.primaryButton(btnLabel, enabled = canWalk, compact = true) {
                    onConfirmTravel(selectedDest)
                })
            }
        })

        return root
    }

    private fun buildMapLocationChip(
        context: Context,
        ui: UiKit,
        state: GameState,
        loc: LocationId,
        selectedDest: LocationId,
        activeEv: com.lowwatercounty.game.sim.EventId?,
        onSelect: (LocationId) -> Unit
    ): View {
        val isHere = loc == state.location
        val isSelected = loc == selectedDest
        val hasEvent = activeEv != null && activeEv.location == loc
        val plan = GameRules.walkPlan(state, loc)

        val sub = when {
            isHere -> "Current location"
            hasEvent -> "${plan.totalMinutes}m · ★ ${activeEv!!.title}"
            loc == LocationId.MARKET -> "${plan.totalMinutes}m · ${if (GameRules.isMarketStaffed(state)) "Open" else "Drop box"}"
            else -> "${plan.totalMinutes}m · ${plan.totalStamina} stam"
        }

        val fill = when {
            isSelected -> ui.amber
            isHere -> ui.panelPine
            else -> ui.cardDark
        }
        val stroke = when {
            isSelected -> ui.amber
            hasEvent -> ui.amber
            isHere -> ui.recovery
            else -> ui.borderDim
        }
        val titleColor = if (isSelected) ui.riverInk else ui.paper
        val subColor = when {
            isSelected -> Color.parseColor("#213D39")
            hasEvent -> ui.amber
            isHere -> ui.recovery
            else -> ui.recovery
        }

        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            minimumHeight = ui.dp(46)
            background = ui.rippleBox(fill, stroke, radiusDp = 7, strokeWidthDp = if (isSelected) 2 else 1)
            setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(6))
            addView(TextView(context).apply {
                text = (if (isHere) "● " else "") + loc.displayName
                setTextColor(titleColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            addView(TextView(context).apply {
                text = sub
                setTextColor(subColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            setOnClickListener {
                ui.haptic(it)
                onSelect(loc)
            }
        }
    }

    private fun shortLocName(loc: LocationId): String = when (loc) {
        LocationId.GARAGE -> "Garage"
        LocationId.MARKET -> "Market"
        LocationId.QUARRY -> "Quarry"
        LocationId.RAIL_YARD -> "Rail Yard"
    }

    data class PackCallbacks(
        val onUpdateUiState: (PackUiState) -> Unit,
        val onOpenCharacter: () -> Unit,
        val onEatRation: () -> Unit,
        val onUnloadItem: (ItemId, Int) -> Unit,
        val onUnloadAll: () -> Unit,
        val onLoadFromStash: (ItemId, Int) -> Unit,
        val onDropFromPack: (ItemId, Int) -> Unit,
        val onSellFromPack: (ItemId, Int) -> Unit,
        val onReturnHome: () -> Unit
    )

    fun buildPackScreen(
        context: Context,
        ui: UiKit,
        state: GameState,
        packUi: PackUiState,
        cb: PackCallbacks
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val curW = GameRules.packWeightHalfLb(state)
        val capW = GameRules.packLimitHalfLb(state)
        val usedSlots = GameRules.packSlotsUsed(state)
        val capSlots = GameRules.packSlotLimit(state)
        val stashCount = GameRules.stashOrdinaryCount(state)
        val stashCap = GameRules.stashLimit(state)
        val stashWeight = GameRules.stashWeightHalfLb(state)

        // 1. Capacity, Weight Limit Progress Bar & Equipped Gear Header
        val weightRatio = if (capW > 0) curW.toFloat() / capW.toFloat() else 1f
        val weightColor = when {
            curW > capW -> ui.alert
            weightRatio >= 0.9f -> ui.alert
            weightRatio >= 0.7f -> ui.amber
            else -> ui.recovery
        }
        val strRank = state.skills[SkillId.STRENGTH] ?: 1
        val capBreakdown = buildString {
            append("Str $strRank (${16 + 4 * (strRank - 1)}lb)")
            if (GameRules.hasPersonalCart(state)) append(" +Cart(6lb/4sl)")
            else if (GameRules.hasActiveLoanedCart(state)) append(" +LoanCart(6lb/4sl)")
            if (state.bruised) append(" -Bruised(2lb)")
        }

        root.addView(ui.panel(paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
            val weightHeader = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(4) }
                addView(ui.pixelIcon("runtime/ui/ic_weight_24.png", 18).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(6)
                })
                addView(TextView(context).apply {
                    val pct = ((weightRatio * 100f).toInt()).coerceAtLeast(0)
                    text = "Weight ${GameClock.formatWeightHalfLb(curW)} / ${GameClock.formatWeightHalfLb(capW)} lb ($pct%)"
                    setTextColor(weightColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    setTypeface(null, Typeface.BOLD)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                addView(
                    ui.pillBadge(
                        "Slots $usedSlots/$capSlots",
                        ui.deepSlot,
                        if (usedSlots >= capSlots) ui.alert else ui.amber,
                        if (usedSlots >= capSlots) ui.alert else ui.borderDim
                    )
                )
            }
            addView(weightHeader)
            addView(ui.progressBar(weightRatio, weightColor, heightDp = 7))

            val metaRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, ui.dp(5), 0, 0)
                addView(TextView(context).apply {
                    text = capBreakdown
                    setTextColor(ui.recovery)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                // Tappable Basic Tools equipped badge
                val toolsBadge = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = ui.rippleBox(
                        if (packUi.inspectTools) ui.amber else ui.deepSlot,
                        if (packUi.inspectTools) ui.amber else ui.borderDim,
                        radiusDp = 10,
                        strokeWidthDp = 1
                    )
                    setPadding(ui.dp(7), ui.dp(3), ui.dp(7), ui.dp(3))
                    addView(ui.pixelIcon("runtime/items/item_basic_tools_32.png", 14).apply {
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(4)
                    })
                    addView(TextView(context).apply {
                        text = "Tools · 0lb"
                        setTextColor(if (packUi.inspectTools) ui.riverInk else ui.paper)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                        setTypeface(null, Typeface.BOLD)
                    })
                    setOnClickListener {
                        ui.haptic(it)
                        cb.onUpdateUiState(packUi.copy(inspectTools = !packUi.inspectTools))
                    }
                }
                addView(toolsBadge)
            }
            addView(metaRow)
        })

        // 1b. Over-capacity alert if Bruised or Cart expired while carrying heavy/many stacks
        if (GameRules.isPackOverCapacity(state)) {
            root.addView(ui.subCard(ui.cardDark, ui.alert, paddingH = 9, paddingV = 6, bottomMarginDp = 6).apply {
                addView(
                    ui.iconTextRow(
                        "runtime/ui/ic_warning_24.png",
                        "Over carry limit (${GameClock.formatWeightHalfLb(curW)}/${GameClock.formatWeightHalfLb(capW)} lb · $usedSlots/$capSlots slots). Nothing was lost — unload at Mercer Garage or drop items to pick up more.",
                        ui.alert,
                        bold = true,
                        iconSizeDp = 16,
                        textSizeSp = 11.5f
                    )
                )
            })
        }

        // 2. Backpack vs Garage Stash Segmented Toggle
        val storageIdx = if (packUi.storageTab == PackStorageTab.BACKPACK) 0 else 1
        root.addView(
            ui.segmentedTabs(
                labels = listOf(
                    "Backpack ($usedSlots/$capSlots)",
                    "Garage Stash ($stashCount/$stashCap)"
                ),
                selectedIndex = storageIdx
            ) { idx ->
                val newTab = if (idx == 0) PackStorageTab.BACKPACK else PackStorageTab.STASH
                cb.onUpdateUiState(
                    packUi.copy(
                        storageTab = newTab,
                        selectedSlotIndex = 0,
                        allowEmptySelection = false,
                        inspectTools = false
                    )
                )
            }
        )

        // 3. Compact Filter / Sort Toolbar (horizontally scrollable safely on narrow 320dp / large-font screens)
        val filterScroll = android.widget.HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = ui.dp(6) }
        }
        val toolBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )

            val filters: List<Pair<String, ItemCategory?>> = listOf(
                "All" to null,
                "Mat" to ItemCategory.MATERIAL,
                "Sup" to ItemCategory.SUPPLY,
                "Prod" to ItemCategory.PRODUCE,
                "Quest" to ItemCategory.QUEST
            )
            for ((label, cat) in filters) {
                val active = packUi.categoryFilter == cat
                addView(TextView(context).apply {
                    text = label
                    gravity = Gravity.CENTER
                    maxLines = 1
                    setTextColor(if (active) ui.riverInk else ui.paper)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    setTypeface(null, Typeface.BOLD)
                    background = ui.rippleBox(
                        if (active) ui.amber else ui.cardDark,
                        if (active) ui.amber else ui.borderDim,
                        radiusDp = 6,
                        strokeWidthDp = 1
                    )
                    setPadding(ui.dp(7), ui.dp(5), ui.dp(7), ui.dp(5))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = ui.dp(4) }
                    setOnClickListener {
                        ui.haptic(it)
                        cb.onUpdateUiState(
                            packUi.copy(
                                categoryFilter = cat,
                                selectedSlotIndex = 0,
                                allowEmptySelection = false,
                                inspectTools = false
                            )
                        )
                    }
                })
            }

            addView(View(context).apply {
                layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
            })

            // Sort toggle
            addView(TextView(context).apply {
                text = if (packUi.sortByWeight) "Sort: Wt" else "Sort: Type"
                gravity = Gravity.CENTER
                maxLines = 1
                setTextColor(ui.recovery)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTypeface(null, Typeface.BOLD)
                background = ui.rippleBox(ui.deepSlot, ui.borderDim, radiusDp = 6, strokeWidthDp = 1)
                setPadding(ui.dp(7), ui.dp(5), ui.dp(7), ui.dp(5))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = ui.dp(4) }
                setOnClickListener {
                    ui.haptic(it)
                    cb.onUpdateUiState(
                        packUi.copy(
                            sortByWeight = !packUi.sortByWeight,
                            selectedSlotIndex = 0,
                            allowEmptySelection = false
                        )
                    )
                }
            })
        }
        filterScroll.addView(toolBar)
        root.addView(filterScroll)

        // 4. 4-Column Stackable Grid Boxes ("kotak-kotak")
        val slots = if (packUi.storageTab == PackStorageTab.BACKPACK) {
            GameRules.buildPackGridSlots(state, packUi.sortByWeight, packUi.categoryFilter)
        } else {
            GameRules.buildStashGridSlots(state, packUi.sortByWeight, packUi.categoryFilter)
        }
        val clampedIdx = packUi.selectedSlotIndex.coerceIn(0, (slots.size - 1).coerceAtLeast(0))
        val lastOccupiedIdx = slots.indexOfLast { !it.isEmpty }
        val safeSelectedIdx = if (!packUi.allowEmptySelection && slots.getOrNull(clampedIdx)?.isEmpty == true && lastOccupiedIdx >= 0) {
            lastOccupiedIdx
        } else {
            clampedIdx
        }

        root.addView(ui.panel(paddingH = 7, paddingV = 7, bottomMarginDp = 6).apply {
            if (packUi.storageTab == PackStorageTab.STASH) {
                val stashLine = "Stash: $stashCount / $stashCap units (${GameClock.formatWeightHalfLb(stashWeight)} lb) · Quest safe: ${state.questStash.size}"
                addView(ui.smallText(stashLine, ui.recovery))
            }

            val cols = 4
            var idx = 0
            while (idx < slots.size) {
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = if (idx + cols < slots.size) ui.dp(5) else 0 }
                }
                for (c in 0 until cols) {
                    val slotIdx = idx + c
                    if (slotIdx < slots.size) {
                        val slot = slots[slotIdx]
                        val isSelected = !packUi.inspectTools && slotIdx == safeSelectedIdx
                        val cell = buildGridSlotCell(context, ui, slot, isSelected) {
                            cb.onUpdateUiState(
                                packUi.copy(
                                    selectedSlotIndex = slotIdx,
                                    allowEmptySelection = slot.isEmpty,
                                    inspectTools = false
                                )
                            )
                        }
                        cell.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                            if (c > 0) marginStart = ui.dp(5)
                        }
                        row.addView(cell)
                    } else {
                        row.addView(View(context).apply {
                            layoutParams = LinearLayout.LayoutParams(0, ui.dp(66), 1f).apply {
                                if (c > 0) marginStart = ui.dp(5)
                            }
                        })
                    }
                }
                addView(row)
                idx += cols
            }
        })

        // 5. Pinned Item Inspector Card (Rich item info + bulk/single actions!)
        val selectedSlot = slots.getOrNull(safeSelectedIdx)
        root.addView(buildInspectorCard(context, ui, state, packUi, selectedSlot, cb))

        // 6. Compact Bottom Quick-Actions Row (Unload All at Garage OR Eat Ration / Go Home)
        val quickLeft: View? = when {
            state.location == LocationId.GARAGE && state.pack.isNotEmpty() ->
                ui.primaryButton("Unload All to Stash", compact = true) { cb.onUnloadAll() }
            GameRules.totalRationsAccessible(state) > 0 ->
                ui.primaryButton("Eat 1 Ration (+15⚡)", compact = true) { cb.onEatRation() }
            else -> null
        }
        val quickRight: View? = when {
            state.location != LocationId.GARAGE -> {
                val homePlan = GameRules.walkPlan(state, LocationId.GARAGE)
                ui.secondaryButton(
                    "Go Home · ${homePlan.totalMinutes}m",
                    enabled = state.stamina >= homePlan.totalStamina && state.health > 0,
                    compact = true
                ) { cb.onReturnHome() }
            }
            state.cp > 0 ->
                ui.secondaryButton("Spend ${state.cp} CP ›", compact = true) { cb.onOpenCharacter() }
            else -> null
        }
        if (quickLeft != null || quickRight != null) {
            if (quickLeft != null && quickRight != null) {
                root.addView(ui.twoColumnRow(quickLeft, quickRight, bottomMarginDp = 4))
            } else {
                root.addView(quickLeft ?: quickRight!!)
            }
        }

        return root
    }

    private fun buildGridSlotCell(
        context: Context,
        ui: UiKit,
        slot: PackSlot,
        isSelected: Boolean,
        onTap: () -> Unit
    ): LinearLayout {
        val item = slot.item
        val fillColor = when {
            item == null -> ui.deepSlot
            isSelected -> Color.parseColor("#244E47")
            else -> ui.cardDark
        }
        val borderColor = when {
            isSelected -> ui.amber
            slot.isQuestProtected -> ui.amber
            item == null -> ui.borderDim
            item.category == ItemCategory.SUPPLY || item.category == ItemCategory.PRODUCE -> ui.recovery
            else -> ui.moss
        }
        val strokeW = if (isSelected) 2 else 1

        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            minimumHeight = ui.dp(66)
            background = ui.rippleBox(fillColor, borderColor, radiusDp = 7, strokeWidthDp = strokeW, rippleColor = ui.rippleAmber)
            setPadding(ui.dp(4), ui.dp(3), ui.dp(4), ui.dp(3))
            contentDescription = if (item != null) {
                "${item.displayName}, stack of ${slot.quantity} of ${slot.maxStack}, ${GameClock.formatWeightHalfLb(slot.weightHalfLb)} pounds"
            } else {
                "Empty backpack slot ${slot.slotIndex + 1}"
            }

            if (item != null) {
                // Row 1: Quest star (optional) + Stack weight — never collides with icon below
                val topRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    if (slot.isQuestProtected) {
                        addView(TextView(context).apply {
                            text = "★"
                            setTextColor(ui.amber)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                            setTypeface(null, Typeface.BOLD)
                            maxLines = 1
                        })
                    }
                    addView(TextView(context).apply {
                        text = "${GameClock.formatWeightHalfLb(slot.weightHalfLb)}lb"
                        gravity = Gravity.END
                        setTextColor(ui.recovery)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    })
                }
                addView(topRow)

                // Row 2: Crisp pixel item icon (dedicated center zone — zero overlap at any font scale!)
                val icon = ui.pixelIcon(item.iconAsset, 28).apply {
                    layoutParams = LinearLayout.LayoutParams(ui.dp(28), ui.dp(28)).apply {
                        gravity = Gravity.CENTER_HORIZONTAL
                        topMargin = ui.dp(2)
                        bottomMargin = ui.dp(2)
                    }
                }
                addView(icon)

                // Row 3: Short tag + Stack counter badge
                val bottomRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    addView(TextView(context).apply {
                        text = shortItemTag(item)
                        setTextColor(ui.paper)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginEnd = ui.dp(2)
                        }
                    })
                    val stackColor = if (slot.isFullStack) ui.amber else ui.paper
                    addView(TextView(context).apply {
                        text = "×${slot.quantity}"
                        setTextColor(stackColor)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 1
                        background = ui.roundedBox(Color.parseColor("#CC102927"), null, radiusDp = 4, strokeWidthDp = 0)
                        setPadding(ui.dp(3), 0, ui.dp(3), 0)
                    })
                }
                addView(bottomRow)
            } else {
                // Empty slot centered cue
                gravity = Gravity.CENTER
                addView(TextView(context).apply {
                    text = "·"
                    setTextColor(ui.borderDim)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                })
            }

            setOnClickListener {
                ui.haptic(it)
                onTap()
            }
        }
    }

    private fun shortItemTag(item: ItemId): String = when (item) {
        ItemId.LUMBER -> "Lumb"
        ItemId.SCRAP -> "Scrap"
        ItemId.STONE -> "Stone"
        ItemId.PUMP_BEARING -> "Bear."
        ItemId.SEED_PACKET -> "Seed"
        ItemId.RATION -> "Rat."
        ItemId.PRODUCE -> "Prod"
    }

    private fun buildInspectorCard(
        context: Context,
        ui: UiKit,
        state: GameState,
        packUi: PackUiState,
        selectedSlot: PackSlot?,
        cb: PackCallbacks
    ): View = ui.panel(paddingH = 10, paddingV = 9, bottomMarginDp = 6).apply {
        if (packUi.inspectTools) {
            val top = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(ui.pixelIcon("runtime/items/item_basic_tools_32.png", 32).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(8)
                })
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    addView(ui.titleText("Basic Tools", ui.amber, sizeSp = 15.5f))
                    addView(ui.smallText("Equipped Gear · 0 lb · Always Safe on Rescue", ui.recovery, bold = true))
                })
            }
            addView(top)
            addView(ui.smallText("Wrench, prybar, and work gloves kept on your belt. Required for building, salvaging, and quarry work — never takes backpack slots or weight.", ui.paper))
            return@apply
        }

        val item = selectedSlot?.item
        if (item == null || selectedSlot.isEmpty) {
            addView(ui.titleText(
                if (packUi.storageTab == PackStorageTab.BACKPACK) "Empty Backpack Slot" else "Empty Stash Shelf",
                ui.amber,
                sizeSp = 14.5f
            ))
            val freeW = (GameRules.packLimitHalfLb(state) - GameRules.packWeightHalfLb(state)).coerceAtLeast(0)
            val freeSlots = (GameRules.packSlotLimit(state) - GameRules.packSlotsUsed(state)).coerceAtLeast(0)
            addView(ui.smallText(
                "Pack free space: ${GameClock.formatWeightHalfLb(freeW)} lb · $freeSlots open slots. Items auto-stack per slot (Lumber ×5, Scrap ×8, Stone ×4, Seeds ×10, Rations ×5).",
                ui.paper
            ))
            addView(ui.smallText("Tip: Raise Strength (+4 lb & +2 slots/rank) or build a Field Cart (+6 lb & +4 slots).", ui.recovery))
            return@apply
        }

        val unitW = GameClock.formatWeightHalfLb(item.weightHalfLb)
        val stackW = GameClock.formatWeightHalfLb(selectedSlot.weightHalfLb)
        val totalInPack = state.pack[item] ?: 0
        val totalInStash = GameRules.stashStockOf(state, item)
        val valueStr = when {
            item.sellPrice != null && item.buyPrice != null -> "Sell $${item.sellPrice} / Buy $${item.buyPrice}"
            item.sellPrice != null -> "Sell $${item.sellPrice} ea"
            item.buyPrice != null -> "Buy $${item.buyPrice} ea"
            else -> "Not traded"
        }

        // Header Row: Icon + Name + Category + Protected Pill
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = ui.dp(5) }

            addView(ui.pixelIcon(item.iconAsset, 34).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(8)
            })
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                addView(TextView(context).apply {
                    text = item.displayName
                    setTextColor(ui.amber)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                    setTypeface(null, Typeface.BOLD)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                addView(TextView(context).apply {
                    text = "${item.category.label} · $valueStr"
                    setTextColor(ui.recovery)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
            })
            val protPill = when {
                selectedSlot.isQuestProtected ->
                    ui.pillBadge("★ Quest ${selectedSlot.quantity}/${selectedSlot.maxStack}", ui.deepSlot, ui.amber, ui.amber)
                packUi.storageTab == PackStorageTab.STASH ->
                    ui.pillBadge("Stash ${selectedSlot.quantity}/${selectedSlot.maxStack}", ui.deepSlot, ui.recovery, ui.borderDim)
                else ->
                    ui.pillBadge("Stack ${selectedSlot.quantity}/${selectedSlot.maxStack}", ui.deepSlot, ui.paper, ui.borderDim)
            }
            addView(protPill)
        }
        addView(header)

        // 4-Cell Stat Strip (Unit Wt | Stack Wt | Max Stack | Owned)
        val statStrip = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            background = ui.roundedBox(ui.deepSlot, ui.borderDim, radiusDp = 6, strokeWidthDp = 1)
            setPadding(ui.dp(6), ui.dp(5), ui.dp(6), ui.dp(5))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = ui.dp(5) }

            val stats = listOf(
                "Unit Wt" to "$unitW lb",
                "Stack Wt" to "$stackW lb",
                "Stack Cap" to "×${item.maxStack}/slot",
                "Pack/Stash" to "$totalInPack / $totalInStash"
            )
            stats.forEach { (k, v) ->
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    addView(TextView(context).apply {
                        text = k
                        setTextColor(ui.moss)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    addView(TextView(context).apply {
                        text = v
                        setTextColor(ui.paper)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                })
            }
        }
        addView(statStrip)

        // Description + Use & Source Hints
        addView(ui.smallText(item.description, ui.paper))
        addView(ui.smallText("Use: ${item.usageHint}", ui.recovery))
        addView(ui.smallText("Where: ${item.sourceHint}", ui.moss))

        // Context Action Buttons (Bulk + Single — NO tapping 1-by-1!)
        if (item == ItemId.RATION && (packUi.storageTab == PackStorageTab.BACKPACK || state.location == LocationId.GARAGE)) {
            addView(ui.primaryButton("Eat 1 Ration · 5 min (+15 stam & Well Fed)", compact = true) {
                cb.onEatRation()
            })
        }

        if (packUi.storageTab == PackStorageTab.BACKPACK) {
            when (state.location) {
                LocationId.GARAGE -> {
                    val left = ui.secondaryButton("Unload 1", compact = true) {
                        cb.onUnloadItem(item, 1)
                    }
                    val right = if (selectedSlot.quantity > 1) {
                        ui.primaryButton("Unload Stack (×${selectedSlot.quantity})", compact = true) {
                            cb.onUnloadItem(item, selectedSlot.quantity)
                        }
                    } else null
                    addView(if (right != null) ui.twoColumnRow(left, right, 0) else left)
                }
                LocationId.MARKET -> {
                    val price = item.sellPrice
                    if (price != null) {
                        val sell1 = ui.secondaryButton("Sell 1 (+$$price)", compact = true) {
                            cb.onSellFromPack(item, 1)
                        }
                        val sellStack = if (selectedSlot.quantity > 1) {
                            ui.primaryButton("Sell ×${selectedSlot.quantity} (+$${price * selectedSlot.quantity})", compact = true) {
                                cb.onSellFromPack(item, selectedSlot.quantity)
                            }
                        } else null
                        addView(if (sellStack != null) ui.twoColumnRow(sell1, sellStack, 0) else sell1)
                    } else {
                        addLeaveButtons(ui, state, item, selectedSlot, cb, this)
                    }
                }
                else -> {
                    addLeaveButtons(ui, state, item, selectedSlot, cb, this)
                }
            }
        } else {
            // STASH TAB
            if (state.location == LocationId.GARAGE) {
                val maxFit = GameRules.maxQuantityFitInPack(state, item, totalInStash)
                val packOne = ui.secondaryButton(
                    if (maxFit >= 1) "Pack 1 (+$unitW lb)" else "Pack Full",
                    enabled = maxFit >= 1,
                    compact = true
                ) { cb.onLoadFromStash(item, 1) }

                val rightBtn = if (totalInStash > 1 && maxFit > 1) {
                    ui.primaryButton(
                        "Pack Max (×$maxFit)",
                        enabled = true,
                        compact = true
                    ) { cb.onLoadFromStash(item, maxFit) }
                } else null
                addView(if (rightBtn != null) ui.twoColumnRow(packOne, rightBtn, 0) else packOne)
            } else {
                addView(ui.smallText("Return to Mercer Garage to pack or unload stash items for free.", ui.amber, bold = true))
            }
        }
    }

    private fun addLeaveButtons(
        ui: UiKit,
        state: GameState,
        item: ItemId,
        slot: PackSlot,
        cb: PackCallbacks,
        container: LinearLayout
    ) {
        val leave1 = ui.secondaryButton("Drop 1", compact = true) {
            confirmDropIfNeeded(ui, state, item, 1, cb)
        }
        val leaveStack = if (slot.quantity > 1) {
            ui.secondaryButton("Drop Stack (×${slot.quantity})", compact = true) {
                confirmDropIfNeeded(ui, state, item, slot.quantity, cb)
            }
        } else null
        container.addView(if (leaveStack != null) ui.twoColumnRow(leave1, leaveStack, 0) else leave1)
    }

    private fun confirmDropIfNeeded(
        ui: UiKit,
        state: GameState,
        item: ItemId,
        qty: Int,
        cb: PackCallbacks
    ) {
        val isQuest = item == ItemId.PUMP_BEARING && !GameRules.isPumpRepaired(state)
        if (isQuest || qty > 1) {
            val msg = if (isQuest) {
                "Pump Bearing is needed to repair the Irrigation Pump. Leave $qty behind anyway?"
            } else {
                "Drop $qty × ${item.displayName} here? Left-behind items cannot be recovered."
            }
            ui.showAccessibleConfirmDialog(
                title = "Drop ${item.displayName}?",
                message = msg,
                confirmLabel = "Drop $qty",
                cancelLabel = "Keep"
            ) {
                cb.onDropFromPack(item, qty)
            }
        } else {
            cb.onDropFromPack(item, 1)
        }
    }
}
