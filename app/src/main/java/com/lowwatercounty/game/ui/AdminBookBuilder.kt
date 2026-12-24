package com.lowwatercounty.game.ui

import android.content.Context
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.lowwatercounty.game.sim.CookRecipeId
import com.lowwatercounty.game.sim.CountyGraph
import com.lowwatercounty.game.sim.CraftToolRecipe
import com.lowwatercounty.game.sim.EventId
import com.lowwatercounty.game.sim.FacilityId
import com.lowwatercounty.game.sim.GameClock
import com.lowwatercounty.game.sim.GameRules
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.ItemCategory
import com.lowwatercounty.game.sim.ItemId
import com.lowwatercounty.game.sim.L10n
import com.lowwatercounty.game.sim.LocationId
import com.lowwatercounty.game.sim.NpcId
import com.lowwatercounty.game.sim.RegionId
import com.lowwatercounty.game.sim.SmeltRecipeId
import com.lowwatercounty.game.sim.TideState
import com.lowwatercounty.game.sim.WeatherType
import com.lowwatercounty.game.sim.WorkbenchGearRecipe

/**
 * Secret Admin Compendium ("Book List"):
 * Complete encyclopedia + instant debug/test controls for all Items (85), Maps (12 across Valley & Coast),
 * NPCs (7), Facilities (21), Events (9), Recipes (39), Weather, Tide Cycle, Civic Rank, Casino Cap & Live Clock.
 * Only reachable through hidden gesture triggers (never shown as a normal button).
 */
object AdminBookBuilder {

    data class Callbacks(
        val onSelectTab: (Int) -> Unit,
        val onSelectItemFilter: (ItemCategory?) -> Unit,
        val onToggleClockPause: () -> Unit,
        val onGrantItem: (ItemId, Int) -> Unit,
        val onToggleTool: (ItemId) -> Unit,
        val onAddCash: (Int) -> Unit,
        val onRestoreVitals: () -> Unit,
        val onAddCp: () -> Unit,
        val onClearPack: () -> Unit,
        val onTeleport: (LocationId) -> Unit,
        val onSetWeather: (WeatherType) -> Unit,
        val onSetTimeOfDay: (Int) -> Unit,
        val onAdvanceMinutes: (Int) -> Unit,
        val onAdjustTrust: (NpcId, Int) -> Unit,
        val onTalkToNpc: (NpcId) -> Unit,
        val onUnlockFacility: (FacilityId) -> Unit,
        val onUnlockAllBlueprints: () -> Unit,
        val onJumpToEvent: (EventId) -> Unit,
        val onClose: () -> Unit,
        val onUnlockCoastRegion: () -> Unit = {},
        val onUnlockCapeBeaconAndFerry: () -> Unit = {},
        val onAdjustCivicRank: (Int) -> Unit = {},
        val onSetTideOverride: (TideState?) -> Unit = {},
        val onGrantLuckyTokens: (Int) -> Unit = {},
        val onResetCasinoCap: () -> Unit = {}
    )

    fun build(
        context: Context,
        ui: UiKit,
        state: GameState,
        selectedTab: Int,
        itemFilter: ItemCategory?,
        clockPaused: Boolean,
        cb: Callbacks
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // Header Banner
        root.addView(ui.subCard(ui.deepSlot, ui.amber, paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
            val headRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(4) }
                addView(ui.pixelIcon("runtime/ui/ic_objective_24.png", 20).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(6)
                })
                addView(TextView(context).apply {
                    text = L10n.t("Admin Book · Compendium", "Buku Admin · Ensiklopedia")
                    setTextColor(ui.amber)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f)
                    ui.applyFont(this, display = true)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = ui.dp(4)
                    }
                })
                addView(TextView(context).apply {
                    text = if (clockPaused) L10n.t("⏸ Paused", "⏸ Jeda") else L10n.t("▶ 30m/Day", "▶ 30m/Hari")
                    setTextColor(if (clockPaused) ui.alert else ui.riverInk)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    ui.applyFont(this, bold = true)
                    background = ui.rippleBox(
                        if (clockPaused) ui.cardDark else ui.recovery,
                        if (clockPaused) ui.alert else ui.recovery,
                        radiusDp = 6,
                        strokeWidthDp = 1
                    )
                    setPadding(ui.dp(7), ui.dp(4), ui.dp(7), ui.dp(4))
                    setOnClickListener {
                        ui.haptic(it)
                        cb.onToggleClockPause()
                    }
                })
            }
            addView(headRow)
            val tideTag = if (GameRules.isLowTide(state)) "Low" else "High"
            val tideForced = if (state.tideOverride != null) "*" else ""
            val tokens = state.pack[ItemId.LUCKY_TOKEN] ?: 0
            addView(
                ui.smallText(
                    "D${state.day} ${GameClock.formatTime12h(state.minuteOfDay)} · ${L10n.weatherName(state.weather)} · Tide $tideTag$tideForced · ${L10n.shortLocName(state.location)} · $${state.cash} · CR ${state.civicRank} · $tokens Tkn · HP ${state.health} · ${state.stamina}⚡ · ${state.hunger}% · Water ${state.water}%",
                    ui.recovery,
                    bold = true
                )
            )
        })

        // 4-Tab Compendium Switcher
        root.addView(
            ui.segmentedTabs(
                labels = listOf(
                    "Items (${ItemId.entries.size})",
                    "Maps (${LocationId.entries.size})",
                    "NPCs (${NpcId.entries.size})",
                    L10n.t("World", "Dunia")
                ),
                selectedIndex = selectedTab.coerceIn(0, 3)
            ) { idx -> cb.onSelectTab(idx) }
        )

        when (selectedTab.coerceIn(0, 3)) {
            0 -> buildItemsTab(context, ui, state, itemFilter, cb, root)
            1 -> buildMapsTab(ui, state, cb, root)
            2 -> buildNpcsTab(context, ui, state, cb, root)
            else -> buildWorldTab(ui, state, cb, root)
        }

        root.addView(ui.spacer(4))
        root.addView(ui.secondaryButton(L10n.t("Close Admin Book", "Tutup Buku Admin"), compact = true) { cb.onClose() })
        return root
    }

    // ==================== TAB 0: ALL 85 ITEMS ====================
    private fun buildItemsTab(
        context: Context,
        ui: UiKit,
        state: GameState,
        filter: ItemCategory?,
        cb: Callbacks,
        root: LinearLayout
    ) {
        // Quick Player Stat & Supply Strip
        root.addView(ui.subCard(ui.cardDark, ui.borderDim, paddingH = 8, paddingV = 7, bottomMarginDp = 6).apply {
            addView(ui.sectionHeader(L10n.t("Quick Admin Controls", "Kontrol Cepat Admin")))
            addView(
                ui.twoColumnRow(
                    ui.primaryButton("+$100", compact = true) { cb.onAddCash(100) },
                    ui.primaryButton(L10n.t("Full Vitals", "Pulihkan Semua"), compact = true) { cb.onRestoreVitals() },
                    bottomMarginDp = 4
                )
            )
            addView(
                ui.twoColumnRow(
                    ui.secondaryButton("+1 CP (Now ${state.cp})", compact = true) { cb.onAddCp() },
                    ui.secondaryButton(L10n.t("Clear Pack", "Kosongkan Tas"), compact = true) { cb.onClearPack() },
                    bottomMarginDp = 4
                )
            )
            addView(
                ui.twoColumnRow(
                    ui.primaryButton(L10n.t("+10 Lucky Tokens", "+10 Koin Hoki"), compact = true) { cb.onGrantLuckyTokens(10) },
                    ui.secondaryButton("Civic Rank +1 (CR ${state.civicRank})", enabled = state.civicRank < 5, compact = true) { cb.onAdjustCivicRank(1) },
                    bottomMarginDp = 4
                )
            )
            addView(
                ui.twoColumnRow(
                    ui.secondaryButton(L10n.t("Reset Casino Cap", "Reset Batas Kasino"), compact = true) { cb.onResetCasinoCap() },
                    ui.secondaryButton(
                        L10n.t("All 5 BPs (${state.unlockedBlueprints.size}/5)", "Semua 5 BP (${state.unlockedBlueprints.size}/5)"),
                        compact = true
                    ) { cb.onUnlockAllBlueprints() },
                    bottomMarginDp = 0
                )
            )
        })

        // Category Filter Pills
        val filterScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = ui.dp(6) }
        }
        val filterRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            val opts = listOf<Pair<String, ItemCategory?>>(
                L10n.t("All (${ItemId.entries.size})", "Semua (${ItemId.entries.size})") to null,
                "Material" to ItemCategory.MATERIAL,
                "Supply" to ItemCategory.SUPPLY,
                "Produce" to ItemCategory.PRODUCE,
                "Quest" to ItemCategory.QUEST,
                "Gear" to ItemCategory.GEAR
            )
            for ((lbl, cat) in opts) {
                val active = filter == cat
                addView(miniPill(context, ui, lbl, active) { cb.onSelectItemFilter(cat) })
            }
        }
        filterScroll.addView(filterRow)
        root.addView(filterScroll)

        // Complete Item Book List (all 85 items)
        val filtered = ItemId.entries.filter { filter == null || it.category == filter }
        for (item in filtered) {
            val packQty = state.pack[item] ?: 0
            val stashQty = state.stash[item] ?: 0
            val toolOwned = item.isEquipTool && GameRules.hasToolAnywhere(state, item)
            val toolInPack = item.isEquipTool && GameRules.hasTool(state, item)

            root.addView(ui.subCard(ui.deepSlot, if (toolOwned) ui.recovery else ui.borderDim, paddingH = 9, paddingV = 7, bottomMarginDp = 5).apply {
                val head = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = ui.dp(4) }
                    addView(ui.pixelIcon(item.iconAsset, 28).apply {
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(8)
                    })
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        addView(TextView(context).apply {
                            val localized = L10n.itemName(item)
                            val nameStr = if (localized == item.displayName) localized else "$localized / ${item.displayName}"
                            text = nameStr
                            setTextColor(ui.amber)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                            ui.applyFont(this, bold = true)
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        })
                        val priceStr = buildString {
                            item.buyPrice?.let { append("Buy $$it ") }
                            item.sellPrice?.let { append("Sell $$it ") }
                        }.trim().ifEmpty { "No price" }
                        val ownStr = if (item.isEquipTool) {
                            when {
                                toolInPack -> "IN PACK ✓ (Pack:$packQty · Stash:$stashQty)"
                                toolOwned -> "IN STASH (Pack:$packQty · Stash:$stashQty)"
                                ItemId.blueprintFor(item) != null && GameRules.hasBlueprintLearned(state, item) -> "BP LEARNED"
                                ItemId.blueprintFor(item) != null -> "BP LOCKED"
                                else -> "NOT OWNED"
                            }
                        } else if (item.isBlueprint) {
                            val learnedTag = if (GameRules.hasBlueprintLearned(state, item.blueprintForTool!!)) "LEARNED ✓" else "UNLEARNED"
                            "$learnedTag · Pack:$packQty · Stash:$stashQty"
                        } else {
                            "Pack:$packQty · Stash:$stashQty"
                        }
                        addView(TextView(context).apply {
                            text = "[${item.id}] · ${item.category.label} · ${GameClock.formatWeightHalfLb(item.weightHalfLb)}lb · max×${item.maxStack} · $priceStr · $ownStr"
                            setTextColor(ui.recovery)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        })
                    })
                }
                addView(head)

                val effects = buildList {
                    if (item.hungerRestore > 0) add("+${item.hungerRestore}% Hunger")
                    if (item.waterRestore > 0) add("+${item.waterRestore}% Water")
                    if (item.staminaRestore > 0) add("+${item.staminaRestore}⚡")
                    if (item.healthRestore > 0) add("+${item.healthRestore} HP")
                    if (item.wellFedMinutes > 0) add("WellFed ${item.wellFedMinutes}m")
                    if (item.hydratedMinutes > 0) add("Hydrated ${item.hydratedMinutes}m")
                    if (item.curesBruised) add("Cures Bruised")
                    if (item.curesSoaked) add("Cures Soaked")
                    item.equipSlot?.let { add("Slot: ${L10n.equipSlotLabel(it)}") }
                }
                if (effects.isNotEmpty()) {
                    addView(ui.smallText(effects.joinToString(" · "), ui.amber, bold = true))
                }
                addView(ui.smallText(L10n.itemSource(item), ui.paper))

                if (item.isEquipTool) {
                    addView(
                        ui.primaryButton(
                            if (toolOwned) L10n.t("Remove ${L10n.itemShortTag(item)}", "Hapus ${L10n.itemShortTag(item)}")
                            else L10n.t("+1 ${L10n.itemShortTag(item)} to Pack (Free)", "+1 ${L10n.itemShortTag(item)} ke Tas (Gratis)"),
                            compact = true
                        ) { cb.onToggleTool(item) }
                    )
                } else {
                    addView(
                        ui.twoColumnRow(
                            ui.primaryButton("+1 ${L10n.itemShortTag(item)}", compact = true) { cb.onGrantItem(item, 1) },
                            ui.secondaryButton("+5 ${L10n.itemShortTag(item)}", compact = true) { cb.onGrantItem(item, 5) },
                            bottomMarginDp = 0
                        )
                    )
                }
            })
        }
    }

    // ==================== TAB 1: ALL 12 MAPS + WEATHER / TIME / TIDE ====================
    private fun buildMapsTab(
        ui: UiKit,
        state: GameState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        // Weather & Time Controls
        root.addView(ui.subCard(ui.cardDark, ui.borderDim, paddingH = 8, paddingV = 7, bottomMarginDp = 6).apply {
            addView(ui.sectionHeader(L10n.t("Weather & Time Control", "Kontrol Cuaca & Waktu")))
            val weatherBtns = WeatherType.entries.map { w ->
                val cur = state.weather == w
                ui.actionTile(
                    iconAsset = w.iconAsset,
                    title = L10n.weatherName(w),
                    subtitle = if (cur) "Active" else "Set",
                    highlight = cur,
                    onClick = { cb.onSetWeather(w) }
                )
            }
            addView(ui.threeColumnRow(weatherBtns, bottomMarginDp = 5))

            addView(
                ui.threeColumnRow(
                    listOf(
                        ui.secondaryButton("07:00", compact = true) { cb.onSetTimeOfDay(7 * 60) },
                        ui.secondaryButton("12:00", compact = true) { cb.onSetTimeOfDay(12 * 60) },
                        ui.secondaryButton("18:00", compact = true) { cb.onSetTimeOfDay(18 * 60) }
                    ),
                    bottomMarginDp = 4
                )
            )
            addView(
                ui.threeColumnRow(
                    listOf(
                        ui.secondaryButton("21:00", compact = true) { cb.onSetTimeOfDay(21 * 60) },
                        ui.primaryButton("+1 Hour", compact = true) { cb.onAdvanceMinutes(60) },
                        ui.primaryButton("+1 Day", compact = true) { cb.onAdvanceMinutes(GameClock.MINUTES_PER_DAY) }
                    ),
                    bottomMarginDp = 6
                )
            )

            // Tide Control Strip (Auto | Force Low Tide | Force High Tide)
            addView(ui.sectionHeader(L10n.t("Tide Control (Tidewater Coast)", "Kontrol Pasang Surut (Pesisir)")))
            val curTide = GameRules.currentTide(state)
            addView(
                ui.threeColumnRow(
                    listOf(
                        ui.actionTile(
                            iconAsset = curTide.iconAsset,
                            title = L10n.t("Auto", "Otomatis"),
                            subtitle = if (state.tideOverride == null) L10n.tideName(curTide) else "Set Auto",
                            highlight = state.tideOverride == null,
                            onClick = { cb.onSetTideOverride(null) }
                        ),
                        ui.actionTile(
                            iconAsset = TideState.LOW.iconAsset,
                            title = L10n.t("Force Low", "Paksa Surut"),
                            subtitle = if (state.tideOverride == TideState.LOW) "Forced ✓" else "Low Tide",
                            highlight = state.tideOverride == TideState.LOW,
                            onClick = { cb.onSetTideOverride(TideState.LOW) }
                        ),
                        ui.actionTile(
                            iconAsset = TideState.HIGH.iconAsset,
                            title = L10n.t("Force High", "Paksa Pasang"),
                            subtitle = if (state.tideOverride == TideState.HIGH) "Forced ✓" else "High Tide",
                            highlight = state.tideOverride == TideState.HIGH,
                            onClick = { cb.onSetTideOverride(TideState.HIGH) }
                        )
                    ),
                    bottomMarginDp = 4
                )
            )
            addView(ui.smallText(GameRules.tideScheduleSummary(state), ui.recovery))
        })

        // All 12 Maps grouped by Region: Lowwater Valley (6) & Tidewater Coast (6)
        for (region in RegionId.entries) {
            val locs = LocationId.byRegion(region)
            root.addView(ui.sectionHeader("${L10n.regionName(region)} (${locs.size})"))
            for (loc in locs) {
                val isHere = state.location == loc
                val npcsHere = GameRules.residentsAt(state, loc)
                val locEvents = EventId.entries.filter { it.location == loc }
                val activeLocEvents = locEvents.filter { it.isActive(state.day, state.minuteOfDay) }
                val routes = CountyGraph.allEdges.filter { it.from == loc || it.to == loc }.joinToString(" · ") { e ->
                    val other = L10n.shortLocName(e.other(loc))
                    val tag = when {
                        e.requiresBridge -> " [Bridge]"
                        e.requiresTrestle -> " [Trestle]"
                        e.requiresFerry -> " [Ferry]"
                        else -> ""
                    }
                    "$other ${e.minutes}m$tag"
                }

                root.addView(ui.subCard(ui.deepSlot, if (isHere) ui.amber else ui.borderDim, paddingH = 9, paddingV = 7, bottomMarginDp = 5).apply {
                    addView(
                        ui.iconTextRow(
                            loc.pinAsset,
                            "${L10n.locationName(loc)} [${loc.id}]" + if (isHere) " ★" else "",
                            if (isHere) ui.amber else ui.paper,
                            bold = true
                        )
                    )
                    addView(ui.smallText("Routes: $routes", ui.recovery))
                    val npcList = if (npcsHere.isEmpty()) L10n.t("None now", "Kosong sekarang")
                    else npcsHere.joinToString(", ") { it.displayName }
                    addView(ui.smallText("NPCs now: $npcList", ui.paper))
                    if (locEvents.isNotEmpty()) {
                        val evDesc = locEvents.joinToString(" | ") { ev ->
                            val activeTag = if (ev in activeLocEvents) " [ACTIVE]" else ""
                            "${ev.title} (D${ev.startDay}+${ev.repeatDays}d ${GameClock.formatTime12h(ev.openMinute)}–${GameClock.formatTime12h(ev.closeMinute)})$activeTag"
                        }
                        addView(ui.smallText("Events: $evDesc", if (activeLocEvents.isNotEmpty()) ui.amber else ui.moss))
                    }
                    addView(
                        ui.primaryButton(
                            if (isHere) L10n.t("Current Location", "Lokasi Saat Ini") else L10n.t("Teleport to ${L10n.shortLocName(loc)}", "Teleport ke ${L10n.shortLocName(loc)}"),
                            enabled = !isHere,
                            compact = true
                        ) { cb.onTeleport(loc) }
                    )
                })
            }
        }
    }

    // ==================== TAB 2: ALL 7 NPCS ====================
    private fun buildNpcsTab(
        context: Context,
        ui: UiKit,
        state: GameState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        for (npc in NpcId.entries) {
            val loc = GameRules.npcLocation(state, npc)
            val trust = state.npcTrust[npc] ?: 0
            val expr = when {
                trust >= 1 -> "relieved"
                trust <= -1 -> "guarded"
                else -> "neutral"
            }
            val qInd = GameRules.npcQuestIndicator(state, npc)
            val scheduleSummary = when (npc) {
                NpcId.JUNE -> "07–12 Garage · 12–18 Rail Yard · 18+ Garage · Event: Low Water @ Rail Yard"
                NpcId.ELI -> "07–17 Quarry · 17–19 Market · 19+ Garage"
                NpcId.MAE -> "08–18 Market · 18+ Garage · Event: Quarry Call @ Quarry"
                NpcId.SILAS -> "07–12 Woods · 12–17 Old Dam · 17–19 Wharf (Trestle) / Market · Events: Trader/Dam/Storm/Harbor Fair"
                NpcId.ARTHUR -> "08–18 Town Hall · 18+ Driftwood Lounge · Event: Poker Night @ Lounge"
                NpcId.NORA -> "07–19 Tidewater Wharf · 19+ Driftwood Lounge · Event: Poker Night @ Lounge"
                NpcId.SAL -> "Always at Driftwood Lounge (5 Mini-Casino Tables, Bar & Lucky Token Prizes)"
            }

            root.addView(ui.subCard(ui.deepSlot, ui.borderDim, paddingH = 9, paddingV = 8, bottomMarginDp = 6).apply {
                val head = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = ui.dp(5) }
                    addView(ui.portraitImage(npc.portraitAsset(expr), 50, 58, npc.displayName))
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        addView(TextView(context).apply {
                            text = "${npc.displayName} [${npc.id}]"
                            setTextColor(ui.amber)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                            ui.applyFont(this, bold = true)
                        })
                        addView(ui.smallText("${L10n.npcRole(npc)} · Trust: ${if (trust > 0) "+$trust" else "$trust"} · ${L10n.questBadgeLabel(qInd)}", ui.recovery, bold = true))
                        addView(ui.smallText("${L10n.t("Now at", "Sekarang di")}: ${L10n.locationName(loc)}", ui.paper))
                    })
                }
                addView(head)
                addView(ui.smallText("Schedule: $scheduleSummary", ui.moss))

                addView(
                    ui.twoColumnRow(
                        ui.secondaryButton("Trust -1", enabled = trust > GameState.MIN_TRUST, compact = true) { cb.onAdjustTrust(npc, -1) },
                        ui.secondaryButton("Trust +1", enabled = trust < GameState.MAX_TRUST, compact = true) { cb.onAdjustTrust(npc, +1) },
                        bottomMarginDp = 4
                    )
                )
                addView(
                    ui.twoColumnRow(
                        ui.secondaryButton("Go to ${L10n.shortLocName(loc)}", compact = true) { cb.onTeleport(loc) },
                        ui.primaryButton(L10n.t("Talk Now", "Ngobrol Langsung"), compact = true) { cb.onTalkToNpc(npc) },
                        bottomMarginDp = 0
                    )
                )
            })
        }
    }

    // ==================== TAB 3: TIDEWATER QUICK ADMIN, FACILITIES (21), EVENTS (9), RECIPES (39) ====================
    private fun buildWorldTab(
        ui: UiKit,
        state: GameState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        // 0. Tidewater Coast Quick Admin Strip
        root.addView(ui.subCard(ui.cardDark, ui.amber, paddingH = 8, paddingV = 7, bottomMarginDp = 6).apply {
            addView(ui.sectionHeader(L10n.t("Tidewater Coast Quick Admin", "Admin Cepat Pesisir Tidewater")))
            addView(
                ui.twoColumnRow(
                    ui.primaryButton(
                        if (GameRules.isTrestleOpen(state)) L10n.t("Coast Unlocked ✓", "Pesisir Terbuka ✓") else L10n.t("Unlock Coast & Trestle", "Buka Pesisir & Rel"),
                        compact = true
                    ) { cb.onUnlockCoastRegion() },
                    ui.primaryButton(
                        if (GameRules.isCapeBeaconLit(state)) L10n.t("Beacon & Ferry ✓", "Mercusuar & Feri ✓") else L10n.t("Light Beacon & Ferry", "Nyalakan Mercusuar"),
                        compact = true
                    ) { cb.onUnlockCapeBeaconAndFerry() },
                    bottomMarginDp = 4
                )
            )
            addView(
                ui.twoColumnRow(
                    ui.secondaryButton("Civic Rank -1 (CR ${state.civicRank})", enabled = state.civicRank > 1, compact = true) { cb.onAdjustCivicRank(-1) },
                    ui.secondaryButton("Civic Rank +1 (CR ${state.civicRank})", enabled = state.civicRank < 5, compact = true) { cb.onAdjustCivicRank(1) },
                    bottomMarginDp = 4
                )
            )
            addView(
                ui.twoColumnRow(
                    ui.secondaryButton(L10n.t("Reset Casino Cap", "Reset Batas Kasino"), compact = true) { cb.onResetCasinoCap() },
                    ui.secondaryButton(L10n.t("+10 Lucky Tokens", "+10 Koin Hoki"), compact = true) { cb.onGrantLuckyTokens(10) },
                    bottomMarginDp = 0
                )
            )
        })

        // 1. All 21 Facilities (14 Valley + 7 Coast & Gateway)
        val valleyFacs = FacilityId.entries.filter { !it.isCoastFacility && it != FacilityId.SOUTH_RAIL_TRESTLE }
        val coastFacs = listOf(FacilityId.SOUTH_RAIL_TRESTLE) + FacilityId.entries.filter { it.isCoastFacility }

        fun addFacilityGroup(title: String, list: List<FacilityId>) {
            val builtCount = list.count { it in state.facilities }
            root.addView(ui.sectionHeader("$title ($builtCount/${list.size})"))
            for (fac in list) {
                val curLv = GameRules.facilityLevel(state, fac)
                val built = curLv > 0
                val costStr = fac.materials.entries.joinToString(", ") { "${it.value}× ${L10n.itemShortTag(it.key)}" } + " + $${fac.cashCost}"
                val lvStr = if (fac.maxLevel > 1) " Lv.$curLv/${fac.maxLevel}" else if (built) " ✓" else ""
                root.addView(ui.subCard(ui.deepSlot, if (built) ui.recovery else ui.borderDim, paddingH = 9, paddingV = 7, bottomMarginDp = 4).apply {
                    addView(ui.iconTextRow(fac.propAsset, "${L10n.facilityName(fac)} [${fac.id}]$lvStr", if (built) ui.recovery else ui.amber, bold = true))
                    addView(ui.smallText("$costStr · ${fac.baseMinutes}m", ui.recovery))
                    addView(ui.smallText(L10n.facilityEffect(fac), ui.paper))
                    if (curLv < fac.maxLevel) {
                        val btnLabel = if (curLv == 0) L10n.t("Build Free (Admin)", "Bangun Gratis (Admin)")
                        else L10n.t("Upgrade → Lv.${curLv + 1} (Admin)", "Upgrade → Lv.${curLv + 1} (Admin)")
                        addView(ui.primaryButton(btnLabel, compact = true) { cb.onUnlockFacility(fac) })
                    }
                })
            }
        }

        addFacilityGroup(L10n.t("Valley Facilities", "Fasilitas Lembah"), valleyFacs)
        root.addView(ui.spacer(3))
        addFacilityGroup(L10n.t("Tidewater Coast & Gateway Facilities", "Fasilitas Pesisir & Gerbang"), coastFacs)

        // 2. All 9 Events (6 Valley + 3 Coast)
        root.addView(ui.spacer(4))
        root.addView(ui.sectionHeader("${L10n.t("County & Coast Events", "Event Lembah & Pesisir")} (${EventId.entries.size})"))
        for (ev in EventId.entries) {
            val active = ev.isActive(state.day, state.minuteOfDay)
            val regionTag = if (ev.isCoastEvent) "[Coast] " else "[Valley] "
            root.addView(ui.subCard(ui.deepSlot, if (active) ui.amber else ui.borderDim, paddingH = 9, paddingV = 7, bottomMarginDp = 4).apply {
                addView(ui.iconTextRow(ev.markerAsset, "$regionTag${ev.title} [${ev.id}]" + if (active) " ★ ACTIVE" else "", if (active) ui.amber else ui.paper, bold = true))
                addView(
                    ui.smallText(
                        "${L10n.locationName(ev.location)} · Start Day ${ev.startDay}, every ${ev.repeatDays}d · ${GameClock.formatTime12h(ev.openMinute)}–${GameClock.formatTime12h(ev.closeMinute)}",
                        ui.recovery
                    )
                )
                addView(ui.smallText(ev.announcement, ui.paper))
                addView(ui.secondaryButton(L10n.t("Jump to ${ev.title}", "Lompat ke ${ev.title}"), compact = true) { cb.onJumpToEvent(ev) })
            })
        }

        // 3. All 39 Recipes (17 Cook + 4 Smelt + 5 BP Tools + 13 Workbench/Skiff Gear)
        root.addView(ui.spacer(4))
        val totalRecipes = CookRecipeId.entries.size + SmeltRecipeId.entries.size + CraftToolRecipe.entries.size + WorkbenchGearRecipe.entries.size
        root.addView(ui.sectionHeader("${L10n.t("Cook, Smelt & Craft Recipes", "Resep Masak, Tungku & Craft")} ($totalRecipes)"))
        root.addView(ui.subCard(ui.deepSlot, ui.borderDim, paddingH = 9, paddingV = 7, bottomMarginDp = 4).apply {
            for (r in CookRecipeId.entries) {
                val ing = r.ingredients.entries.joinToString(" + ") { "${it.value} ${L10n.itemShortTag(it.key)}" }
                val station = if (r.isCoastal) "[Smokehouse]" else "[Stove Lv.${r.requiredStoveLevel}]"
                addView(ui.iconTextRow(r.outputItem.iconAsset, "$station ${r.outputQty}× ${L10n.itemName(r.outputItem)} ← $ing (${r.minutes}m)", ui.paper, iconSizeDp = 18, textSizeSp = 12f))
            }
            for (s in SmeltRecipeId.entries) {
                val ing = s.ingredients.entries.joinToString(" + ") { "${it.value} ${L10n.itemShortTag(it.key)}" }
                addView(ui.iconTextRow(s.outputItem.iconAsset, "[Smelt Lv.${s.requiredSmelterLevel}] ${s.outputQty}× ${L10n.itemName(s.outputItem)} ← $ing (${s.minutes}m)", ui.amber, iconSizeDp = 18, textSizeSp = 12f))
            }
            for (t in CraftToolRecipe.entries) {
                val ing = t.materials.entries.joinToString(" + ") { "${it.value} ${L10n.itemShortTag(it.key)}" }
                addView(ui.iconTextRow(t.tool.iconAsset, "[BP] ${L10n.itemName(t.tool)} ← $ing + $${t.cashCost} (${t.minutes}m)", ui.recovery, iconSizeDp = 18, textSizeSp = 12f))
            }
            for (w in WorkbenchGearRecipe.entries) {
                val ing = w.materials.entries.joinToString(" + ") { "${it.value} ${L10n.itemShortTag(it.key)}" }
                val station = if (w.isCoastal) {
                    val cr = GameRules.coastGearRankRequirement(w)
                    if (cr > 1) "[Skiff Dock · CR $cr]" else "[Skiff Dock]"
                } else {
                    "[Bench Lv.${w.requiredBenchLevel}]"
                }
                addView(ui.iconTextRow(w.outputItem.iconAsset, "$station ${L10n.itemName(w.outputItem)} ← $ing + $${w.cashCost} (${w.minutes}m)", ui.recovery, iconSizeDp = 18, textSizeSp = 12f))
            }
        })
    }

    private fun miniPill(
        context: Context,
        ui: UiKit,
        label: String,
        active: Boolean,
        onClick: () -> Unit
    ): TextView = TextView(context).apply {
        text = label
        setTextColor(if (active) ui.riverInk else ui.paper)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        ui.applyFont(this, bold = true)
        background = ui.rippleBox(
            if (active) ui.amber else ui.cardDark,
            if (active) ui.amber else ui.borderDim,
            radiusDp = 6,
            strokeWidthDp = 1
        )
        setPadding(ui.dp(8), ui.dp(5), ui.dp(8), ui.dp(5))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = ui.dp(4) }
        setOnClickListener {
            ui.haptic(it)
            onClick()
        }
    }
}
