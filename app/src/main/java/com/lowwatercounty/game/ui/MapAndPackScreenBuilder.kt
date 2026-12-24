package com.lowwatercounty.game.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.lowwatercounty.game.sim.EquipSlot
import com.lowwatercounty.game.sim.GameClock
import com.lowwatercounty.game.sim.GameRules
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.ItemCategory
import com.lowwatercounty.game.sim.ItemId
import com.lowwatercounty.game.sim.ItemRarity
import com.lowwatercounty.game.sim.L10n
import com.lowwatercounty.game.sim.LocationId
import com.lowwatercounty.game.sim.PackSlot
import com.lowwatercounty.game.sim.RegionId
import com.lowwatercounty.game.sim.SkillId

enum class PackStorageTab { BACKPACK, STASH }

data class PackUiState(
    val storageTab: PackStorageTab = PackStorageTab.BACKPACK,
    val selectedSlotIndex: Int = 0,
    val selectedEquipSlot: EquipSlot? = null,
    val allowEmptySelection: Boolean = false,
    val sortByWeight: Boolean = false,
    val categoryFilter: ItemCategory? = null,
    val inspectTools: Boolean = false
)

object MapAndPackScreenBuilder {

    /**
     * Static Zero-Scroll Multi-Region County Map Screen:
     * - Compact Valley / Coast switcher tabs
     * - Persistent 6-location Regional Map Canvas (custom pins + player pin + routes + portal + event markers)
     * - Compact 2x3 Location Grid (all 6 locations of viewingRegion fit cleanly without scrolling!)
     * - Pinned Route Preview & Travel CTA (supports cross-region itineraries & locked Trestle state)
     */
    fun buildMapScreen(
        context: Context,
        ui: UiKit,
        mapCanvas: CountyMapCanvasView,
        state: GameState,
        selectedDest: LocationId,
        onSelectDestination: (LocationId) -> Unit,
        onConfirmTravel: (LocationId) -> Unit,
        viewingRegion: RegionId = state.location.region,
        onSelectRegion: (RegionId) -> Unit = {}
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val trestleOpen = GameRules.isTrestleOpen(state)

        // 1. Visual North-Up Regional Map Canvas with Valley / Coast segmented switcher
        root.addView(ui.panel(paddingH = 7, paddingV = 6, bottomMarginDp = 5).apply {
            val headRow = LinearLayout(context).apply {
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
                    text = "${L10n.regionName(viewingRegion)} (6)"
                    setTextColor(ui.amber)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
                    ui.applyFont(this, display = true)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = ui.dp(4)
                    }
                })
                val (statusLabel, statusColor) = if (viewingRegion == RegionId.VALLEY) {
                    val lbl = when {
                        GameRules.isDamPowered(state) -> L10n.t("Dam Powered", "Listrik Hidup")
                        GameRules.isBridgeOpen(state) -> L10n.t("Bridge Open", "Jembatan Buka")
                        else -> L10n.t("Bridge Closed", "Jembatan Tutup")
                    }
                    lbl to if (GameRules.isBridgeOpen(state) || GameRules.isDamPowered(state)) ui.recovery else ui.amber
                } else {
                    val tide = GameRules.currentTide(state)
                    val beacon = if (GameRules.isCapeBeaconLit(state)) L10n.t("Beacon Lit", "Mercusuar ✓") else L10n.t("Beacon Off", "Mercusuar Off")
                    "${L10n.tideName(tide)} · $beacon" to if (GameRules.isCapeBeaconLit(state)) ui.recovery else ui.amber
                }
                addView(ui.pillBadge(statusLabel, ui.deepSlot, statusColor, ui.borderDim))
            }
            addView(headRow)

            addView(
                ui.segmentedTabs(
                    labels = listOf(
                        "${L10n.regionName(RegionId.VALLEY)} (6)",
                        L10n.regionName(RegionId.COAST) + (if (trestleOpen) " (6)" else " 🔒")
                    ),
                    selectedIndex = if (viewingRegion == RegionId.COAST) 1 else 0
                ) { idx ->
                    onSelectRegion(if (idx == 0) RegionId.VALLEY else RegionId.COAST)
                }
            )

            (mapCanvas.parent as? android.view.ViewGroup)?.removeView(mapCanvas)
            mapCanvas.bind(state, selectedDest, viewingRegion)
            addView(mapCanvas)
        })

        // 2. Compact 2x3 Location Chip Grid (all 6 locations of viewingRegion visible at once!)
        val activeEventsByLoc = GameRules.allActiveEvents(state).associateBy { it.location }
        val regionLocs = LocationId.byRegion(viewingRegion)
        val row1 = regionLocs.take(3)
        val row2 = regionLocs.drop(3).take(3)
        root.addView(
            ui.threeColumnRow(
                row1.map { loc -> buildMapLocationChip(context, ui, state, loc, selectedDest, activeEventsByLoc[loc], onSelectDestination) },
                bottomMarginDp = 4
            )
        )
        root.addView(
            ui.threeColumnRow(
                row2.map { loc -> buildMapLocationChip(context, ui, state, loc, selectedDest, activeEventsByLoc[loc], onSelectDestination) },
                bottomMarginDp = 5
            )
        )

        // 3. Pinned Route Preview & Travel CTA Frame
        val plan = GameRules.walkPlan(state, selectedDest)
        val etaMinute = state.minuteOfDay + plan.totalMinutes
        val etaDay = state.day + (etaMinute / GameClock.MINUTES_PER_DAY)
        val etaMod = etaMinute % GameClock.MINUTES_PER_DAY
        val destEv = activeEventsByLoc[selectedDest]

        root.addView(ui.panel(paddingH = 10, paddingV = 7, bottomMarginDp = 4).apply {
            if (selectedDest == state.location) {
                addView(ui.iconTextRow(selectedDest.pinAsset, "${L10n.locationName(selectedDest)} (${L10n.t("You are here", "Posisi kamu")})", ui.recovery, bold = true))
                addView(ui.smallText(L10n.t("Tap any location pin or box above to preview travel.", "Ketuk pin peta atau kotak lokasi di atas untuk jalan."), ui.paper))
            } else if (plan.unreachable) {
                addView(ui.iconTextRow(selectedDest.pinAsset, "${L10n.locationName(selectedDest)} · 🔒 ${L10n.t("Route Locked", "Rute Terkunci")}", ui.amber, bold = true))
                addView(
                    ui.smallText(
                        plan.alternateNote ?: L10n.t(
                            "South Rail Trestle is closed. Rebuild it at Lowwater Rail Yard first.",
                            "Jembatan Rel Selatan masih tutup. Bangun dulu di Lowwater Rail Yard."
                        ),
                        ui.alert,
                        bold = true
                    )
                )
                addView(
                    ui.smallText(
                        L10n.t(
                            "Hint: Visit Lowwater Rail Yard after opening County Footbridge or Old Hydro Dam to rebuild the South Rail Trestle.",
                            "Tips: Kunjungi Lowwater Rail Yard setelah membuka Jembatan Lembah atau Bendungan Tua untuk membangun Jembatan Rel Selatan."
                        ),
                        ui.recovery
                    )
                )
                addView(
                    ui.primaryButton(
                        L10n.t("South Rail Trestle Locked", "Jembatan Rel Selatan Terkunci"),
                        enabled = false,
                        compact = true
                    ) {}
                )
            } else {
                val itinerary = plan.nodes.joinToString(" → ") { L10n.shortLocName(it) }
                val routeBadges = buildString {
                    if (plan.crossesRegion) append(" · ${L10n.t("Cross-Region", "Lintas Wilayah")}")
                    if (plan.usesFerry) append(" · ${L10n.t("Ferry", "Feri")}")
                }
                addView(ui.iconTextRow(selectedDest.pinAsset, "${L10n.locationName(selectedDest)} · $itinerary", ui.amber, bold = true))
                val stamOk = state.stamina >= plan.totalStamina
                val statsLine = "${plan.totalMinutes}m (${GameClock.formatTime12h(etaMod)}) · ${plan.totalStamina}⚡ (${L10n.t("have", "punya")} ${state.stamina}⚡)$routeBadges"
                addView(ui.smallText(statsLine, if (stamOk) ui.recovery else ui.alert, bold = true))

                if (plan.alternateNote != null) {
                    addView(ui.smallText(plan.alternateNote, ui.amber))
                }
                if (destEv != null) {
                    val missed = etaDay > state.day || etaMod >= destEv.closeMinute
                    addView(
                        ui.smallText(
                            if (missed) "⚠ ${destEv.title} ${L10n.t("closes at", "tutup jam")} ${GameClock.formatTime12h(destEv.closeMinute)}"
                            else "★ ${destEv.title} (${L10n.t("until", "s/d")} ${GameClock.formatTime12h(destEv.closeMinute)})",
                            if (missed) ui.alert else ui.amber
                        )
                    )
                }

                val canWalk = stamOk && state.health > 0 && state.pendingConflict == null && !state.pendingShareDecision
                val btnLabel = if (canWalk) {
                    L10n.t("Travel to ${L10n.shortLocName(selectedDest)} · ${plan.totalMinutes} min", "Jalan ke ${L10n.shortLocName(selectedDest)} · ${plan.totalMinutes} mnt")
                } else if (!stamOk) {
                    L10n.t("Need ${plan.totalStamina}⚡ (have ${state.stamina}⚡)", "Butuh ${plan.totalStamina}⚡ (punya ${state.stamina}⚡)")
                } else {
                    L10n.t("Finish active encounter first", "Selesaikan encounter aktif dulu")
                }
                addView(ui.primaryButton(btnLabel, enabled = canWalk, compact = true) { onConfirmTravel(selectedDest) })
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
        ev: com.lowwatercounty.game.sim.EventId?,
        onSelect: (LocationId) -> Unit
    ): View {
        val isHere = loc == state.location
        val isSelected = loc == selectedDest
        val plan = GameRules.walkPlan(state, loc)

        val sub = when {
            isHere -> L10n.t("Here", "Di sini")
            plan.unreachable -> "🔒"
            ev != null -> "${plan.totalMinutes}m ★"
            else -> "${plan.totalMinutes}m·${plan.totalStamina}⚡"
        }
        val fill = when {
            isSelected -> ui.amber
            isHere -> ui.panelPine
            else -> ui.cardDark
        }
        val stroke = when {
            isSelected -> ui.amber
            ev != null -> ui.amber
            isHere -> ui.recovery
            else -> ui.borderDim
        }
        val titleColor = if (isSelected) ui.riverInk else ui.paper
        val subColor = if (isSelected) Color.parseColor("#1E2E3B") else if (ev != null) ui.amber else ui.recovery

        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            minimumHeight = ui.dp(50)
            background = ui.rippleBox(fill, stroke, radiusDp = 6, strokeWidthDp = if (isSelected) 2 else 1)
            setPadding(ui.dp(4), ui.dp(6), ui.dp(4), ui.dp(6))
            val top = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                addView(ui.pixelIcon(loc.pinAsset, 15).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(3)
                })
                addView(TextView(context).apply {
                    text = L10n.shortLocName(loc)
                    setTextColor(titleColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    ui.applyFont(this, bold = true)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
            }
            addView(top)
            addView(TextView(context).apply {
                text = ui.withStaminaIcons(sub, iconSizeDp = 11, tintColor = if (isSelected) ui.riverInk else null)
                gravity = Gravity.CENTER
                setTextColor(subColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                ui.applyFont(this, bold = false)
                maxLines = 1
            })
            setOnClickListener {
                ui.haptic(it)
                onSelect(loc)
            }
        }
    }

    data class PackCallbacks(
        val onUpdateUiState: (PackUiState) -> Unit,
        val onOpenCharacter: () -> Unit,
        val onEatItem: (ItemId) -> Unit,
        val onDrinkItem: (ItemId) -> Unit,
        val onUseMedicalItem: (ItemId) -> Unit,
        val onEquipItem: (ItemId, Boolean) -> Unit,
        val onUnequipSlot: (EquipSlot) -> Unit,
        val onLearnBlueprint: (ItemId) -> Unit,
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
        val weightRatio = if (capW > 0) curW.toFloat() / capW.toFloat() else 1f
        val weightColor = when {
            curW > capW || weightRatio >= 0.9f -> ui.alert
            weightRatio >= 0.7f -> ui.amber
            else -> ui.recovery
        }

        // 1. Compact Weight & Slot Limit Frame
        root.addView(ui.panel(paddingH = 9, paddingV = 7, bottomMarginDp = 5).apply {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = ui.dp(4)
                }
                addView(ui.pixelIcon("runtime/ui/ic_weight_24.png", 16).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(5)
                })
                addView(TextView(context).apply {
                    text = "${L10n.t("Weight", "Berat")} ${GameClock.formatWeightHalfLb(curW)}/${GameClock.formatWeightHalfLb(capW)} lb"
                    setTextColor(weightColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    ui.applyFont(this, bold = true)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                addView(ui.pillBadge("${L10n.t("Slots", "Kotak")} $usedSlots/$capSlots", ui.deepSlot, if (usedSlots >= capSlots) ui.alert else ui.amber, ui.borderDim))
            }
            addView(row)
            addView(ui.progressBar(weightRatio, weightColor, heightDp = 6))
        })

        // 1b. 4-Slot Player Equipment Strip (Ride | Backpack | Hand | Body)
        root.addView(ui.panel(paddingH = 8, paddingV = 6, bottomMarginDp = 5).apply {
            val eqRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                isBaselineAligned = false
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            EquipSlot.entries.forEachIndexed { idx, slot ->
                val equipped = GameRules.equippedIn(state, slot)
                val isSel = packUi.selectedEquipSlot == slot
                val cell = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    isClickable = true
                    isFocusable = true
                    minimumHeight = ui.dp(62)
                    contentDescription = "Equipment slot ${slot.id}: ${equipped?.displayName ?: "Empty"}"
                    background = ui.pixelSlotDrawable(isEmpty = equipped == null, isSelected = isSel, isQuest = false)
                    setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                        if (idx > 0) marginStart = ui.dp(4)
                    }
                    addView(TextView(context).apply {
                        text = L10n.equipSlotLabel(slot)
                        gravity = Gravity.CENTER
                        setTextColor(if (isSel) ui.amber else ui.recovery)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                        ui.applyFont(this, bold = true)
                        maxLines = 1
                    })
                    addView(ui.pixelIcon(equipped?.iconAsset ?: slot.emptyIconAsset, 24).apply {
                        alpha = if (equipped != null) 1f else 0.45f
                        (layoutParams as LinearLayout.LayoutParams).apply {
                            topMargin = ui.dp(2)
                            bottomMargin = ui.dp(1)
                        }
                    })
                    addView(TextView(context).apply {
                        text = equipped?.let { L10n.itemShortTag(it) } ?: L10n.t("Empty", "Kosong")
                        gravity = Gravity.CENTER
                        setTextColor(if (equipped != null) ui.paper else ui.disabledText)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                        ui.applyFont(this, bold = equipped != null)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    setOnClickListener {
                        ui.haptic(it)
                        cb.onUpdateUiState(packUi.copy(selectedEquipSlot = slot))
                    }
                }
                eqRow.addView(cell)
            }
            addView(eqRow)
        })

        // 2. 2-Way Switcher: Backpack | Garage Stash (Gear lives physically inside Pack/Stash!)
        val tabIdx = when (packUi.storageTab) {
            PackStorageTab.BACKPACK -> 0
            PackStorageTab.STASH -> 1
        }
        root.addView(
            ui.segmentedTabs(
                labels = listOf(
                    "${L10n.t("Pack", "Tas")} ($usedSlots/$capSlots)",
                    "${L10n.t("Stash", "Gudang")} ($stashCount/$stashCap)"
                ),
                selectedIndex = tabIdx
            ) { idx ->
                val nextTab = if (idx == 0) PackStorageTab.BACKPACK else PackStorageTab.STASH
                cb.onUpdateUiState(packUi.copy(storageTab = nextTab, categoryFilter = null, selectedSlotIndex = 0, selectedEquipSlot = null, allowEmptySelection = false))
            }
        )

        // 3. Compact Category Filter + Sort Bar (includes Gear / Alat!)
        val filterScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = ui.dp(5)
            }
        }
        val toolBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val filters = listOf<Pair<String, ItemCategory?>>(
                L10n.t("All", "Semua") to null,
                L10n.t("Material", "Bahan") to ItemCategory.MATERIAL,
                L10n.t("Supply", "Bekal") to ItemCategory.SUPPLY,
                L10n.t("Food", "Hasil") to ItemCategory.PRODUCE,
                L10n.t("Gear", "Alat") to ItemCategory.GEAR,
                "Quest" to ItemCategory.QUEST
            )
            for ((label, cat) in filters) {
                val active = packUi.categoryFilter == cat
                addView(TextView(context).apply {
                    text = label
                    setTextColor(if (active) ui.riverInk else ui.paper)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    ui.applyFont(this, bold = true)
                    background = ui.pixelPillDrawable(
                        if (active) UiKit.PillStyle.AMBER else UiKit.PillStyle.DARK,
                        withRipple = true
                    )
                    setPadding(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(4))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        marginEnd = ui.dp(4)
                    }
                    setOnClickListener {
                        ui.haptic(it)
                        cb.onUpdateUiState(packUi.copy(categoryFilter = cat, selectedSlotIndex = 0, allowEmptySelection = false))
                    }
                })
            }
            addView(TextView(context).apply {
                text = if (packUi.sortByWeight) L10n.t("Sort: Wt", "Urut: Berat") else L10n.t("Sort: Type", "Urut: Tipe")
                setTextColor(ui.recovery)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                ui.applyFont(this, bold = true)
                background = ui.pixelPillDrawable(UiKit.PillStyle.DARK, withRipple = true)
                setPadding(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(4))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginStart = ui.dp(4)
                }
                setOnClickListener {
                    ui.haptic(it)
                    cb.onUpdateUiState(packUi.copy(sortByWeight = !packUi.sortByWeight, selectedSlotIndex = 0, allowEmptySelection = false))
                }
            })
        }
        filterScroll.addView(toolBar)
        root.addView(filterScroll)

        // 4. 4-Column Authentic 9-Slice Pixel-Art RPG Slot Grid ("kotak-kotak")
        val slots = if (packUi.storageTab == PackStorageTab.BACKPACK) {
            GameRules.buildPackGridSlots(state, packUi.sortByWeight, packUi.categoryFilter)
        } else {
            GameRules.buildStashGridSlots(state, packUi.sortByWeight, packUi.categoryFilter)
        }
        val clampedIdx = packUi.selectedSlotIndex.coerceIn(0, (slots.size - 1).coerceAtLeast(0))
        val lastOccupied = slots.indexOfLast { !it.isEmpty }
        val safeIdx = if (!packUi.allowEmptySelection && slots.getOrNull(clampedIdx)?.isEmpty == true && lastOccupied >= 0) {
            lastOccupied
        } else {
            clampedIdx
        }

        // Fixed square-tile height prevents ScrollView(fillViewport=true) from stretching single-row filtered grids!
        val slotH = ui.dp(78)
        root.addView(ui.panel(paddingH = 9, paddingV = 9, bottomMarginDp = 6).apply {
            val cols = 4
            var idx = 0
            while (idx < slots.size) {
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, slotH).apply {
                        bottomMargin = if (idx + cols < slots.size) ui.dp(4) else 0
                    }
                }
                for (c in 0 until cols) {
                    val slotIdx = idx + c
                    if (slotIdx < slots.size) {
                        val slot = slots[slotIdx]
                        val selected = packUi.selectedEquipSlot == null && slotIdx == safeIdx
                        val cell = buildPixelSlotCell(context, ui, slot, selected) {
                            cb.onUpdateUiState(packUi.copy(selectedSlotIndex = slotIdx, selectedEquipSlot = null, allowEmptySelection = slot.isEmpty))
                        }
                        cell.layoutParams = LinearLayout.LayoutParams(0, slotH, 1f).apply {
                            if (c > 0) marginStart = ui.dp(4)
                        }
                        row.addView(cell)
                    } else {
                        row.addView(View(context).apply {
                            layoutParams = LinearLayout.LayoutParams(0, slotH, 1f).apply {
                                if (c > 0) marginStart = ui.dp(4)
                            }
                        })
                    }
                }
                addView(row)
                idx += cols
            }
        })

        // 5. Pinned Item Inspector Card (Rich stats + instant actions)
        root.addView(buildInspectorCard(context, ui, state, packUi, slots.getOrNull(safeIdx), cb))

        // 6. Quick Bottom Row (Unload Loot at Garage / Go Home)
        val packLootUnits = state.pack.entries.filter { !it.key.isEquipTool }.sumOf { it.value }
        if (state.location == LocationId.GARAGE && packLootUnits > 0) {
            root.addView(ui.primaryButton(L10n.t("Unload Loot to Stash (Keeps Gear)", "Simpan Loot ke Gudang (Alat tetap di Tas)"), compact = true) { cb.onUnloadAll() })
        } else if (state.location != LocationId.GARAGE) {
            val homePlan = GameRules.walkPlan(state, LocationId.GARAGE)
            root.addView(
                ui.secondaryButton(
                    if (homePlan.unreachable) L10n.t("Mercer Garage (Trestle Locked)", "Mercer Garage (Jembatan Rel Tutup)")
                    else L10n.t("Return to Mercer Garage · ${homePlan.totalMinutes}m", "Pulang ke Mercer Garage · ${homePlan.totalMinutes}m"),
                    enabled = !homePlan.unreachable && state.stamina >= homePlan.totalStamina && state.health > 0,
                    compact = true
                ) { cb.onReturnHome() }
            )
        }

        return root
    }

    private fun buildPixelSlotCell(
        context: Context,
        ui: UiKit,
        slot: PackSlot,
        isSelected: Boolean,
        onTap: () -> Unit
    ): LinearLayout {
        val item = slot.item
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (item == null) Gravity.CENTER else Gravity.CENTER_HORIZONTAL
            isClickable = true
            isFocusable = true
            background = ui.pixelSlotDrawable(isEmpty = item == null, isSelected = isSelected, isQuest = slot.isQuestProtected)
            setPadding(ui.dp(6), ui.dp(5), ui.dp(6), ui.dp(5))
            contentDescription = if (item == null) {
                L10n.t("Empty slot", "Kotak kosong")
            } else {
                L10n.t(
                    "${item.displayName}, stack of ${slot.quantity} of ${slot.maxStack}",
                    "${L10n.itemName(item)}, tumpukan ${slot.quantity} dari ${slot.maxStack}"
                )
            }

            if (item == null) {
                addView(TextView(context).apply {
                    text = "·"
                    gravity = Gravity.CENTER
                    setTextColor(ui.borderDim)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                })
            } else {
                val topRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                    addView(TextView(context).apply {
                        text = "${GameClock.formatWeightHalfLb(slot.weightHalfLb)}lb"
                        setTextColor(ui.recovery)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                        ui.applyFont(this, bold = false)
                        maxLines = 1
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    if (slot.isQuestProtected) {
                        addView(ui.pixelIcon(ui.rarityEmblemAsset(ItemRarity.EPIC), 12))
                    } else if (item.rarity != ItemRarity.COMMON) {
                        addView(ui.pixelIcon(ui.rarityEmblemAsset(item.rarity), 12))
                    }
                }
                addView(topRow)

                addView(ui.pixelIcon(item.iconAsset, 26).apply {
                    (layoutParams as LinearLayout.LayoutParams).apply {
                        gravity = Gravity.CENTER_HORIZONTAL
                        topMargin = ui.dp(1)
                        bottomMargin = ui.dp(1)
                    }
                })

                val bottomRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                    addView(TextView(context).apply {
                        text = L10n.itemShortTag(item)
                        setTextColor(ui.paper)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                        ui.applyFont(this, bold = false)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    addView(TextView(context).apply {
                        text = "×${slot.quantity}"
                        setTextColor(if (slot.isFullStack) ui.amber else ui.paper)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                        ui.applyFont(this, bold = true)
                        maxLines = 1
                    })
                }
                addView(bottomRow)
            }

            setOnClickListener {
                ui.haptic(it)
                onTap()
            }
        }
    }

    private fun buildInspectorCard(
        context: Context,
        ui: UiKit,
        state: GameState,
        packUi: PackUiState,
        slot: PackSlot?,
        cb: PackCallbacks
    ): View = ui.panel(paddingH = 14, paddingV = 12, bottomMarginDp = 6).apply {
        val inspectedEqSlot = packUi.selectedEquipSlot
        if (inspectedEqSlot != null) {
            val eqItem = GameRules.equippedIn(state, inspectedEqSlot)
            val slotLbl = L10n.equipSlotLabel(inspectedEqSlot)
            if (eqItem == null) {
                val hint = when (inspectedEqSlot) {
                    EquipSlot.RIDE -> L10n.t(
                        "Empty Ride Slot — Craft a Wooden Hand Cart, Iron Cargo Cart, or Motor Skiff (Skiff Dock · Civic Lv.4, -35% coast travel & +20 lb / +6 slots) and equip it here!",
                        "Slot Angkut Kosong — Craft Gerobak Kayu, Gerobak Besi, atau Perahu Motor (Galangan · Sipil Lv.4, -35% waktu pesisir & +20 lb / +6 kotak) lalu pasang di sini!"
                    )
                    EquipSlot.HAND -> L10n.t(
                        "Empty Hand Slot — Equip Fishing Rod, Forged Hatchet, Hunting Bow, Oil Lantern, Clam Rake, or Salvage Wrench from Pack (also auto-equips during actions).",
                        "Slot Tangan Kosong — Pasang Joran, Kapak, Busur, Lentera, Garukan Kerang, atau Kunci Laut dari Tas (otomatis terpasang saat beraksi)."
                    )
                    EquipSlot.BODY -> L10n.t(
                        "Empty Body Slot — Equip Yellow Oilskin Coat (Rain immunity), Leather Hunter Vest (-50% Boar & combat damage), or Storm Parka (both Rain immunity & -50% hazard/combat damage!).",
                        "Slot Badan Kosong — Pasang Jas Hujan Kuning (kebal hujan), Rompi Kulit (-50% damage Babi & konflik), atau Parka Badai (kebal hujan sekaligus -50% damage bahaya/konflik!)."
                    )
                    EquipSlot.BACKPACK -> ""
                }
                addView(ui.subCard(ui.deepSlot, ui.borderDim, paddingH = 10, paddingV = 10, bottomMarginDp = 0).apply {
                    addView(ui.iconTextRow(inspectedEqSlot.emptyIconAsset, "$slotLbl · ${L10n.t("Empty", "Kosong")}", ui.amber, bold = true))
                    addView(ui.bodyText(hint, ui.paper, sizeSp = 12.5f))
                })
                return@apply
            }
            addView(ui.iconTextRow(eqItem.iconAsset, "${L10n.itemName(eqItem)} · [$slotLbl ✓]", ui.amber, bold = true, iconSizeDp = 28, textSizeSp = 15f))
            addView(ui.subCard(ui.deepSlot, ui.borderDim, paddingH = 10, paddingV = 8, bottomMarginDp = 8).apply {
                addView(ui.bodyText(L10n.itemDescription(eqItem), ui.paper, sizeSp = 12.5f))
                addView(ui.smallText("${L10n.t("Source", "Sumber")}: ${L10n.itemSource(eqItem)}", ui.recovery))
            })
            if (inspectedEqSlot == EquipSlot.BACKPACK) {
                addView(ui.smallText(
                    L10n.t(
                        "Backpack slot stays equipped. Upgrade to Leather Field Pack, Expedition Pack, or Seafarer Pack (20 slots / 44 lb at Skiff Dock · Civic Lv.3) and tap Equip!",
                        "Slot Ransel selalu terpasang. Upgrade ke Ransel Kulit, Ransel Ekspedisi, atau Ransel Pelaut (20 kotak / 44 lb di Galangan · Sipil Lv.3) lalu ketuk Pasang!"
                    ),
                    ui.recovery
                ))
            } else {
                addView(ui.secondaryButton(
                    L10n.t("Unequip ${L10n.itemShortTag(eqItem)} → Pack", "Lepas ${L10n.itemShortTag(eqItem)} → Tas"),
                    compact = true
                ) { cb.onUnequipSlot(inspectedEqSlot) }.apply { contentDescription = "Unequip Slot ${inspectedEqSlot.id}" })
            }
            return@apply
        }

        val item = slot?.item
        if (item == null) {
            addView(
                ui.subCard(ui.deepSlot, ui.borderDim, paddingH = 10, paddingV = 10, bottomMarginDp = 0).apply {
                    addView(
                        ui.bodyText(
                            L10n.t("Empty Slot — Tap any item box to inspect or use.", "Kotak Kosong — Ketuk kotak item untuk melihat info & aksi."),
                            ui.recovery,
                            sizeSp = 13f
                        )
                    )
                }
            )
            return@apply
        }
        val qty = slot.quantity
        val unitW = GameClock.formatWeightHalfLb(item.weightHalfLb)
        val stackW = GameClock.formatWeightHalfLb(slot.weightHalfLb)

        // Header: Framed Pixel Icon Badge + Item Name + Crisp Stat Pills
        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = ui.dp(8)
            }

            // 48x48dp framed item showcase box
            val iconFrame = LinearLayout(context).apply {
                gravity = Gravity.CENTER
                background = ui.pixelSlotDrawable(isEmpty = false, isSelected = false, isQuest = slot.isQuestProtected)
                setPadding(ui.dp(6), ui.dp(6), ui.dp(6), ui.dp(6))
                layoutParams = LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)).apply {
                    marginEnd = ui.dp(10)
                }
                addView(ui.pixelIcon(item.iconAsset, 32))
            }
            addView(iconFrame)

            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                addView(TextView(context).apply {
                    text = "${L10n.itemName(item)} (×$qty)"
                    setTextColor(ui.amber)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                    ui.applyFont(this, display = true)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = ui.dp(4) }
                })

                // Horizontal scrollable stat chips (rarity, stack cap, weight, price, heal/food stats)
                val pillScroll = HorizontalScrollView(context).apply {
                    isHorizontalScrollBarEnabled = false
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                }
                val pillRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL

                    fun addChip(
                        label: String,
                        textColor: Int,
                        pillStyle: UiKit.PillStyle = UiKit.PillStyle.DARK,
                        iconAsset: String? = null
                    ) {
                        addView(LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            background = ui.pixelPillDrawable(pillStyle)
                            setPadding(ui.dp(7), ui.dp(3), ui.dp(7), ui.dp(3))
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply { marginEnd = ui.dp(4) }
                            if (iconAsset != null) {
                                addView(ui.pixelIcon(iconAsset, 12).apply {
                                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(3)
                                })
                            }
                            addView(TextView(context).apply {
                                text = ui.withStaminaIcons(label, iconSizeDp = 11)
                                setTextColor(textColor)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                                ui.applyFont(this, bold = true)
                                maxLines = 1
                            })
                        })
                    }

                    val rarityPill = ui.rarityPillStyle(item.rarity)
                    val rarityTextCol = if (item.rarity == ItemRarity.EPIC) ui.riverInk else ui.rarityColor(item.rarity)
                    addChip(
                        L10n.rarityLabel(item.rarity),
                        rarityTextCol,
                        rarityPill,
                        ui.rarityEmblemAsset(item.rarity)
                    )
                    addChip("×$qty / ×${item.maxStack}/slot", ui.paper)
                    addChip(if (qty > 1) "$stackW lb ($unitW/ea)" else "$stackW lb", ui.recovery)
                    if (item.isBlueprint) {
                        val learned = GameRules.hasBlueprintLearned(state, item.blueprintForTool!!)
                        addChip(
                            if (learned) L10n.t("✓ Learned", "✓ Dipelajari") else L10n.t("🔒 Unlearned", "🔒 Belum Dipelajari"),
                            if (learned) ui.paper else ui.riverInk,
                            if (learned) UiKit.PillStyle.GREEN else UiKit.PillStyle.AMBER
                        )
                    }
                    if (item.isEquipTool) {
                        val eqSlot = item.equipSlot
                        val requiresSlot = eqSlot == EquipSlot.RIDE || eqSlot == EquipSlot.BACKPACK
                        if (requiresSlot) {
                            addChip(
                                L10n.t("Equip in ${L10n.equipSlotLabel(eqSlot!!)}", "Pasang di ${L10n.equipSlotLabel(eqSlot!!)}"),
                                ui.riverInk,
                                UiKit.PillStyle.AMBER
                            )
                        } else {
                            val inPackTab = packUi.storageTab == PackStorageTab.BACKPACK
                            addChip(
                                if (inPackTab) L10n.t("✓ Active in Pack", "✓ Aktif di Tas") else L10n.t("Pack to Use", "Bawa utk Pakai"),
                                if (inPackTab) ui.paper else ui.riverInk,
                                if (inPackTab) UiKit.PillStyle.GREEN else UiKit.PillStyle.AMBER
                            )
                        }
                        addChip(L10n.t("Safe on Rescue", "Aman Rescue"), ui.paper, UiKit.PillStyle.GREEN)
                    }
                    item.sellPrice?.let { price -> addChip("$$price/ea", ui.amber) }
                    if (item.waterRestore > 0) addChip("+${item.waterRestore}% ${L10n.t("Water", "Air")}", ui.paper, UiKit.PillStyle.BLUE)
                    if (item.hungerRestore > 0) addChip("+${item.hungerRestore}% ${L10n.t("Food", "Lapar")}", ui.paper, UiKit.PillStyle.GREEN)
                    if (item.staminaRestore > 0) addChip("+${item.staminaRestore}⚡", ui.riverInk, UiKit.PillStyle.AMBER)
                    if (item.healthRestore > 0) addChip("+${item.healthRestore} HP", ui.paper, UiKit.PillStyle.GREEN)
                    if (item.hydratedMinutes > 0) addChip("Hydrated ${item.hydratedMinutes}m", ui.paper, UiKit.PillStyle.BLUE)
                }
                pillScroll.addView(pillRow)
                addView(pillScroll)
            })
        }
        addView(head)

        // Inset Description & Source Details Card (crisp contrast + neat divider!)
        addView(ui.subCard(ui.deepSlot, ui.borderDim, paddingH = 10, paddingV = 8, bottomMarginDp = 8).apply {
            addView(TextView(context).apply {
                text = ui.withStaminaIcons(L10n.itemDescription(item), iconSizeDp = 12)
                setTextColor(ui.paper)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setLineSpacing(ui.dp(2).toFloat(), 1.05f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(6) }
            })
            addView(View(context).apply {
                setBackgroundColor(ui.borderDim)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    1
                ).apply { bottomMargin = ui.dp(6) }
            })
            addView(TextView(context).apply {
                text = "${L10n.t("Where", "Sumber")}: ${L10n.itemSource(item)}"
                setTextColor(ui.recovery)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setLineSpacing(ui.dp(1).toFloat(), 1.05f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            })
        })

        // Action Buttons for selected item
        val actions = mutableListOf<View>()
        val fromStash = packUi.storageTab == PackStorageTab.STASH
        if (item.equipSlot != null && (!fromStash || state.location == LocationId.GARAGE)) {
            val slotLbl = L10n.equipSlotLabel(item.equipSlot)
            actions.add(ui.primaryButton(L10n.t("Equip → $slotLbl", "Pasang → $slotLbl"), compact = true) {
                cb.onEquipItem(item, fromStash)
            }.apply { contentDescription = "Equip ${item.displayName}" })
        }
        if (item.isDrinkable && (!fromStash || state.location == LocationId.GARAGE)) {
            actions.add(ui.primaryButton(L10n.t("Drink (+${item.waterRestore}% Water)", "Minum (+${item.waterRestore}% Air)"), compact = true) {
                cb.onDrinkItem(item)
            }.apply { contentDescription = "Drink ${item.displayName}" })
        }
        if (item.isEdible && (!fromStash || state.location == LocationId.GARAGE)) {
            actions.add(ui.primaryButton(L10n.t("Eat (+${item.hungerRestore}% Hunger)", "Makan (+${item.hungerRestore}% Lapar)"), compact = true) {
                cb.onEatItem(item)
            })
        }
        if (item.isMedical && (!fromStash || state.location == LocationId.GARAGE)) {
            val medLabel = if (item == ItemId.FIRST_AID_KIT) {
                L10n.t("Use Kit (+70 HP, +15⚡)", "Pakai P3K (+70 HP, +15⚡)")
            } else {
                L10n.t("Use Gauze (+30 HP)", "Pakai Perban (+30 HP)")
            }
            actions.add(ui.primaryButton(medLabel, compact = true) {
                cb.onUseMedicalItem(item)
            })
        }
        if (item.isBlueprint && (packUi.storageTab == PackStorageTab.BACKPACK || state.location == LocationId.GARAGE)) {
            val learned = GameRules.hasBlueprintLearned(state, item.blueprintForTool!!)
            if (!learned) {
                actions.add(ui.primaryButton(L10n.t("Learn Blueprint", "Pelajari Blueprint"), compact = true) {
                    cb.onLearnBlueprint(item)
                })
            } else {
                actions.add(ui.secondaryButton(L10n.t("Already Learned ✓", "Sudah Dipelajari ✓"), compact = true) {
                    cb.onLearnBlueprint(item)
                })
            }
        }

        if (packUi.storageTab == PackStorageTab.BACKPACK) {
            if (state.location == LocationId.GARAGE) {
                actions.add(ui.secondaryButton(L10n.t("Unload 1", "Simpan 1"), compact = true) { cb.onUnloadItem(item, 1) })
                if (qty > 1) {
                    actions.add(ui.secondaryButton(L10n.t("Unload Stack (×$qty)", "Simpan Semua (×$qty)"), compact = true) { cb.onUnloadItem(item, qty) })
                }
            } else if (state.location == LocationId.MARKET && item.sellPrice != null && !GameRules.isUnlearnedBlueprint(state, item)) {
                val p1 = GameRules.effectiveMarketSellTotal(state, item, 1)
                val pAll = GameRules.effectiveMarketSellTotal(state, item, qty)
                actions.add(ui.primaryButton(L10n.t("Sell 1 (+$$p1)", "Jual 1 (+$$p1)"), compact = true) { cb.onSellFromPack(item, 1) })
                if (qty > 1) {
                    actions.add(ui.secondaryButton(L10n.t("Sell Stack (+$$pAll)", "Jual ×$qty (+$$pAll)"), compact = true) { cb.onSellFromPack(item, qty) })
                }
            } else {
                actions.add(ui.secondaryButton(L10n.t("Drop 1", "Buang 1"), compact = true) {
                    if (slot.isQuestProtected || item.isEquipTool) {
                        val dropTitle = when {
                            item.isBlueprint -> L10n.t("Drop unlearned blueprint?", "Buang blueprint belum dipelajari?")
                            item.isEquipTool -> L10n.t("Drop physical gear?", "Buang alat fisik?")
                            else -> L10n.t("Drop quest item?", "Buang item quest?")
                        }
                        val dropMsg = when {
                            item.isBlueprint ->
                                L10n.t("${item.displayName} has not been learned yet! Tap 'Learn Blueprint' first, or drop anyway?", "${L10n.itemName(item)} belum dipelajari! Ketuk 'Pelajari Blueprint' dulu, atau tetap buang?")
                            item.isEquipTool ->
                                L10n.t("${item.displayName} is crafted gear (protected on Rescue; you can store it in Garage Stash instead). Drop anyway?", "${L10n.itemName(item)} adalah alat fisik (aman saat Rescue & bisa disimpan di Gudang Garasi). Tetap buang?")
                            else ->
                                L10n.t("${item.displayName} is needed for a main objective. Drop anyway?", "${L10n.itemName(item)} dibutuhkan untuk misi utama. Tetap buang?")
                        }
                        ui.showAccessibleConfirmDialog(
                            title = dropTitle,
                            message = dropMsg,
                            confirmLabel = L10n.t("Drop", "Buang"),
                            cancelLabel = L10n.t("Keep", "Simpan")
                        ) { cb.onDropFromPack(item, 1) }
                    } else {
                        cb.onDropFromPack(item, 1)
                    }
                })
            }
        } else {
            // Stash tab -> Pack into Backpack at Garage
            if (state.location == LocationId.GARAGE) {
                val maxFit = GameRules.maxQuantityFitInPack(state, item, qty)
                actions.add(
                    ui.primaryButton(
                        if (maxFit >= 1) L10n.t("Pack 1", "Bawa 1") else L10n.t("Pack Full", "Tas Penuh"),
                        enabled = maxFit >= 1,
                        compact = true
                    ) { cb.onLoadFromStash(item, 1) }
                )
                if (maxFit > 1) {
                    actions.add(ui.secondaryButton(L10n.t("Pack Max (×$maxFit)", "Bawa Maks (×$maxFit)"), compact = true) { cb.onLoadFromStash(item, maxFit) })
                }
            } else {
                addView(ui.smallText(L10n.t("Return to Mercer Garage to load from Stash.", "Kembali ke Mercer Garage untuk mengambil dari Gudang."), ui.amber))
            }
        }

        var i = 0
        while (i < actions.size) {
            if (i + 1 < actions.size) {
                addView(ui.twoColumnRow(actions[i], actions[i + 1], bottomMarginDp = if (i + 2 < actions.size) 5 else 0))
                i += 2
            } else {
                val btn = actions[i]
                (btn.layoutParams as? LinearLayout.LayoutParams)?.apply {
                    topMargin = ui.dp(2)
                    bottomMargin = 0
                }
                addView(btn)
                i += 1
            }
        }
    }
}
