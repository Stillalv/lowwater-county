package com.lowwatercounty.game.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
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

    data class AreaUiState(
        val garageSubTab: Int = 0, // 0=Home, 1=Build, 2=Garden
        val selectedFacility: FacilityId = FacilityId.GARDEN_BED,
        val marketSubTab: Int = 0  // 0=Sell, 1=Buy & Aid, 2=Bridge & Orders
    )

    data class Callbacks(
        val onUpdateAreaUi: (AreaUiState) -> Unit,
        val onListenRadio: () -> Unit,
        val onExploreFreely: () -> Unit,
        val onOpenDialogue: (NpcId) -> Unit,
        val onRest: () -> Unit,
        val onSleep: () -> Unit,
        val onEatRation: () -> Unit,
        val onUnloadAll: () -> Unit,
        val onBuildFacility: (FacilityId, Boolean) -> Unit,
        val onUnloadAndBuildFacility: (FacilityId, Boolean) -> Unit,
        val onPlantCrop: () -> Unit,
        val onWaterPlot: () -> Unit,
        val onHarvestPlot: () -> Unit,
        val onMineQuarry: (ItemId) -> Unit,
        val onReturnCart: () -> Unit,
        val onSearchBoxcar: () -> Unit,
        val onSearchSpot: (Int) -> Unit,
        val onOpenLootModal: (Boolean, Int) -> Unit,
        val onInsightBestSpot: () -> Unit,
        val onTakeLoot: (Boolean, Int, ItemId, Int) -> Unit,
        val onTakeAllLoot: (Boolean, Int) -> Unit,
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

    /**
     * Compact horizontal resident & quick-action bar directly under the pixel scene:
     * displays ALL residents currently here (1–3 NPCs with zero clipping at any font scale)
     * alongside a pinned 1-tap Radio (Garage) or Go Home (away) button.
     */
    fun buildSceneQuickRail(
        context: Context,
        ui: UiKit,
        state: GameState,
        cb: Callbacks
    ): View {
        val residents = GameRules.residentsAt(state, state.location)
        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ui.roundedBox(ui.panelPine, ui.borderDim, radiusDp = 8, strokeWidthDp = 1)
            setPadding(ui.dp(6), ui.dp(5), ui.dp(6), ui.dp(5))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = ui.dp(6) }
        }

        val npcScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = true
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = ui.dp(6)
            }
        }
        val npcRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }

        if (residents.isEmpty()) {
            npcRow.addView(TextView(context).apply {
                text = "Nobody around right now"
                setTextColor(ui.moss)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setPadding(ui.dp(4), ui.dp(6), ui.dp(4), ui.dp(6))
            })
        } else {
            residents.forEachIndexed { idx, npc ->
                val trust = state.npcTrust[npc] ?: 0
                val expr = when {
                    trust >= 1 -> "relieved"
                    trust <= -1 -> "guarded"
                    else -> "neutral"
                }
                val firstName = npc.displayName.substringBefore(' ')
                val npcChip = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = ui.dp(40)
                    background = ui.rippleBox(ui.cardDark, ui.moss, radiusDp = 7, strokeWidthDp = 1, rippleColor = ui.rippleAmber)
                    setPadding(ui.dp(6), ui.dp(5), ui.dp(8), ui.dp(5))
                    contentDescription = "Talk to ${npc.displayName}"
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        if (idx > 0) marginStart = ui.dp(5)
                    }
                    addView(ui.pixelIcon(npc.portraitAsset(expr), 22).apply {
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(5)
                    })
                    addView(TextView(context).apply {
                        text = "$firstName ›"
                        setTextColor(ui.paper)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 1
                    })
                    setOnClickListener {
                        ui.haptic(it)
                        cb.onOpenDialogue(npc)
                    }
                }
                npcRow.addView(npcChip)
            }
        }
        npcScroll.addView(npcRow)
        bar.addView(npcScroll)

        // Pinned Quick Action Chip (Radio at Garage, Go Home elsewhere)
        val quickBtn: View = if (state.location == LocationId.GARAGE) {
            val activeEv = GameRules.activeEvent(state)
            val unheard = "tutorial.radio_heard" !in state.flags
            val highlight = unheard || activeEv != null
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                minimumHeight = ui.dp(40)
                background = ui.rippleBox(
                    if (highlight) ui.amber else ui.cardDark,
                    if (highlight) ui.amber else ui.moss,
                    radiusDp = 7,
                    strokeWidthDp = 1,
                    rippleColor = if (highlight) Color.parseColor("#33102927") else ui.rippleAmber
                )
                setPadding(ui.dp(8), ui.dp(5), ui.dp(9), ui.dp(5))
                contentDescription = "Listen to workbench radio"
                addView(ui.pixelIcon("runtime/ui/ic_radio_24.png", 18).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(4)
                })
                addView(TextView(context).apply {
                    text = if (unheard) "Radio!" else "Radio"
                    setTextColor(if (highlight) ui.riverInk else ui.paper)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setTypeface(null, Typeface.BOLD)
                    maxLines = 1
                })
                setOnClickListener {
                    ui.haptic(it)
                    cb.onListenRadio()
                }
            }
        } else {
            val homePlan = GameRules.walkPlan(state, LocationId.GARAGE)
            val canHome = state.stamina >= homePlan.totalStamina && state.health > 0 &&
                state.pendingConflict == null && !state.pendingShareDecision
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                minimumHeight = ui.dp(40)
                isEnabled = canHome
                isClickable = canHome
                background = if (canHome) {
                    ui.rippleBox(ui.cardDark, ui.moss, radiusDp = 7, strokeWidthDp = 1, rippleColor = ui.rippleAmber)
                } else {
                    ui.roundedBox(ui.disabledBg, ui.borderDim, radiusDp = 7, strokeWidthDp = 1)
                }
                setPadding(ui.dp(8), ui.dp(5), ui.dp(9), ui.dp(5))
                contentDescription = "Walk home to Mercer Garage (${homePlan.totalMinutes} minutes)"
                addView(ui.pixelIcon("runtime/ui/ic_base_24.png", 18).apply {
                    alpha = if (canHome) 1f else 0.45f
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(4)
                })
                addView(TextView(context).apply {
                    text = "Home ${homePlan.totalMinutes}m"
                    setTextColor(if (canHome) ui.paper else ui.disabledText)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTypeface(null, Typeface.BOLD)
                    maxLines = 1
                })
                if (canHome) {
                    setOnClickListener {
                        ui.haptic(it)
                        cb.onReturnHome()
                    }
                }
            }
        }
        bar.addView(quickBtn)

        return bar
    }

    fun buildLocationActions(
        context: Context,
        ui: UiKit,
        state: GameState,
        areaUi: AreaUiState,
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

        // 2. Active County Event Pill if relevant to this location
        val activeEv = GameRules.activeEvent(state)
        if (activeEv != null && activeEv.location == state.location) {
            root.addView(ui.subCard(ui.cardDark, ui.amber, paddingH = 10, paddingV = 6, bottomMarginDp = 6).apply {
                addView(
                    ui.iconTextRow(
                        activeEv.markerAsset,
                        "${activeEv.title} · Until ${GameClock.formatTime12h(activeEv.closeMinute)} — ${activeEv.announcement}",
                        ui.amber,
                        bold = true,
                        iconSizeDp = 18,
                        textSizeSp = 12.5f
                    )
                )
            })
        }

        // 3. Location-specific zero-scroll panels
        when (state.location) {
            LocationId.GARAGE -> buildGaragePanels(context, ui, state, areaUi, cb, root)
            LocationId.MARKET -> buildMarketPanels(context, ui, state, areaUi, cb, root)
            LocationId.QUARRY -> buildQuarryPanels(context, ui, state, cb, root)
            LocationId.RAIL_YARD -> buildRailYardPanels(context, ui, state, cb, root)
        }

        return root
    }

    private fun buildGaragePanels(
        context: Context,
        ui: UiKit,
        state: GameState,
        areaUi: AreaUiState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        // Opening Radio Prompt (compact side-by-side)
        if ("tutorial.radio_heard" !in state.flags) {
            root.addView(ui.subCard(ui.panelPine, ui.amber, paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
                addView(ui.iconTextRow("runtime/ui/ic_radio_24.png", "Workbench radio is blinking — dawn report incoming!", ui.amber, bold = true, iconSizeDp = 18, textSizeSp = 13f))
                val listenBtn = ui.primaryButton("Listen to Radio", compact = true) { cb.onListenRadio() }
                val skipBtn = ui.secondaryButton("Explore Freely", compact = true) { cb.onExploreFreely() }
                addView(ui.twoColumnRow(listenBtn, skipBtn, bottomMarginDp = 0))
            })
        }

        val garageFacilities = listOf(
            FacilityId.GARDEN_BED,
            FacilityId.WORKBENCH,
            FacilityId.IRRIGATION_PUMP,
            FacilityId.STASH_SHELVES,
            FacilityId.FIELD_CART
        )
        val builtCount = garageFacilities.count { it in state.facilities }
        val gardenBadge = when {
            FacilityId.GARDEN_BED !in state.facilities -> "Garden"
            state.garden.hasCrop && state.garden.growthTicks >= 2 -> "Garden ★"
            state.garden.hasCrop && !state.garden.wateredToday -> "Garden 💧"
            else -> "Garden"
        }

        root.addView(
            ui.segmentedTabs(
                labels = listOf("Home", "Build ($builtCount/5)", gardenBadge),
                selectedIndex = areaUi.garageSubTab.coerceIn(0, 2)
            ) { idx ->
                cb.onUpdateAreaUi(areaUi.copy(garageSubTab = idx))
            }
        )

        when (areaUi.garageSubTab) {
            0 -> buildGarageHomeTab(ui, state, areaUi, cb, root)
            1 -> buildGarageBuildTab(context, ui, state, areaUi, garageFacilities, cb, root)
            else -> buildGarageGardenTab(ui, state, areaUi, cb, root)
        }
    }

    private fun buildGarageHomeTab(
        ui: UiKit,
        state: GameState,
        areaUi: AreaUiState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        val packUnits = state.pack.values.sum()
        val rations = GameRules.totalRationsAccessible(state)

        // Row 1: Rest | Sleep
        val restTile = ui.actionTile(
            iconAsset = "runtime/ui/ic_stamina_24.png",
            title = "Rest in Cot",
            subtitle = if (GameRules.isSoaked(state)) "30m · +20⚡ · Dries off" else "30m · +20 stamina",
            highlight = GameRules.isSoaked(state)
        ) { cb.onRest() }

        val sleepTile = ui.actionTile(
            iconAsset = "runtime/ui/ic_rested_24.png",
            title = "Sleep to 7 AM",
            subtitle = "Full⚡ · +20HP · Rested",
            highlight = state.stamina <= 14 || state.minuteOfDay >= 19 * 60
        ) { cb.onSleep() }

        root.addView(ui.twoColumnRow(restTile, sleepTile, bottomMarginDp = 6))

        // Row 2: Unload Pack | Eat Ration
        val unloadTile = ui.actionTile(
            iconAsset = "runtime/ui/ic_pack_24.png",
            title = "Unload Pack",
            subtitle = if (packUnits > 0) "$packUnits units → Stash (Free)" else "Pack is empty",
            highlight = packUnits > 0,
            enabled = packUnits > 0
        ) { cb.onUnloadAll() }

        val eatTile = ui.actionTile(
            iconAsset = "runtime/items/item_ration_32.png",
            title = "Eat Ration",
            subtitle = if (rations > 0) "5m · +15⚡ · Well Fed ($rations)" else "None owned",
            highlight = false,
            enabled = rations > 0
        ) { cb.onEatRation() }

        root.addView(ui.twoColumnRow(unloadTile, eatTile, bottomMarginDp = 6))

        // Smart 1-tap contextual banner right under home buttons!
        val gardenReadyToBuild = FacilityId.GARDEN_BED !in state.facilities &&
            (isFacilityReadyFromStash(state, FacilityId.GARDEN_BED) ||
                GameRules.canBuildFacilityAfterUnload(state, FacilityId.GARDEN_BED))

        when {
            gardenReadyToBuild -> {
                root.addView(ui.actionTile(
                    iconAsset = "runtime/ui/ic_build_24.png",
                    title = "Ready to Build: Garden Bed!",
                    subtitle = "You already have 2 Lumber, 1 Scrap & $5 in Stash — Tap to open Build ›",
                    highlight = true
                ) {
                    cb.onUpdateAreaUi(areaUi.copy(garageSubTab = 1, selectedFacility = FacilityId.GARDEN_BED))
                })
            }
            FacilityId.GARDEN_BED in state.facilities && state.garden.hasCrop && state.garden.growthTicks >= 2 -> {
                root.addView(ui.actionTile(
                    iconAsset = "runtime/items/item_produce_32.png",
                    title = "Garden Crop is Ripe!",
                    subtitle = "Harvest 3 Produce (10m · 2⚡) — worth $12 at Market ›",
                    highlight = true
                ) { cb.onHarvestPlot() })
            }
            FacilityId.GARDEN_BED in state.facilities && state.garden.hasCrop && !state.garden.wateredToday -> {
                root.addView(ui.actionTile(
                    iconAsset = "runtime/facilities/prop_garden_seedlings_64x48.png",
                    title = "Garden Needs Water Today",
                    subtitle = "Tap to water plot (10m · 2⚡) so it grows at dawn ›",
                    highlight = false
                ) { cb.onWaterPlot() })
            }
            FacilityId.GARDEN_BED in state.facilities && !state.garden.hasCrop && GameRules.totalSeedsAtGarage(state) > 0 -> {
                root.addView(ui.actionTile(
                    iconAsset = "runtime/items/item_seed_packet_32.png",
                    title = "Garden Bed is Empty",
                    subtitle = "Tap to plant 1 Seed Packet (10m · 2⚡) ›",
                    highlight = false
                ) { cb.onPlantCrop() })
            }
        }
    }

    private fun buildGarageBuildTab(
        context: Context,
        ui: UiKit,
        state: GameState,
        areaUi: AreaUiState,
        facilities: List<FacilityId>,
        cb: Callbacks,
        root: LinearLayout
    ) {
        // Scroll-safe 5-pill facility picker — fills width evenly on standard screens, scrolls cleanly at 320dp/200% font!
        val pickerScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = ui.dp(6) }
        }
        val pickerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }
        facilities.forEachIndexed { idx, fac ->
            val selected = areaUi.selectedFacility == fac
            val built = fac in state.facilities
            val canBuildNow = !built && (
                isFacilityReadyFromStash(state, fac) ||
                    (fac == FacilityId.FIELD_CART && isFacilityReadyFromStash(state, fac, useJune = true))
                )
            val canUnloadBuild = !built && !canBuildNow && (
                GameRules.canBuildFacilityAfterUnload(state, fac) ||
                    (fac == FacilityId.FIELD_CART && GameRules.canBuildFacilityAfterUnload(state, fac, useJuneService = true))
                )
            val shortLabel = when (fac) {
                FacilityId.GARDEN_BED -> "Garden"
                FacilityId.WORKBENCH -> "Bench"
                FacilityId.IRRIGATION_PUMP -> "Pump"
                FacilityId.STASH_SHELVES -> "Shelf"
                FacilityId.FIELD_CART -> "Cart"
                FacilityId.COUNTY_FOOTBRIDGE -> "Bridge"
            }
            val mark = when {
                built -> "✓"
                canBuildNow || canUnloadBuild -> "★"
                else -> ""
            }
            val pill = TextView(context).apply {
                text = if (mark.isNotEmpty()) "$shortLabel$mark" else shortLabel
                gravity = Gravity.CENTER
                maxLines = 1
                setTextColor(
                    when {
                        selected -> ui.riverInk
                        built -> ui.recovery
                        canBuildNow || canUnloadBuild -> ui.amber
                        else -> ui.paper
                    }
                )
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setTypeface(null, Typeface.BOLD)
                minHeight = ui.dp(38)
                minWidth = ui.dp(60)
                setPadding(ui.dp(7), ui.dp(6), ui.dp(7), ui.dp(6))
                background = ui.rippleBox(
                    if (selected) ui.amber else ui.cardDark,
                    when {
                        selected -> ui.amber
                        built -> ui.recovery
                        canBuildNow || canUnloadBuild -> ui.amber
                        else -> ui.borderDim
                    },
                    radiusDp = 7,
                    strokeWidthDp = if (selected) 2 else 1
                )
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                ).apply {
                    if (idx > 0) marginStart = ui.dp(4)
                }
                setOnClickListener {
                    ui.haptic(it)
                    cb.onUpdateAreaUi(areaUi.copy(selectedFacility = fac))
                }
            }
            pickerRow.addView(pill)
        }
        pickerScroll.addView(pickerRow)
        root.addView(pickerScroll)

        // Single Selected Facility Blueprint Card
        val fac = areaUi.selectedFacility.takeIf { it in facilities } ?: FacilityId.GARDEN_BED
        val built = fac in state.facilities
        val duration = GameRules.buildDurationMinutes(state, fac)

        root.addView(ui.panel(paddingH = 10, paddingV = 9, bottomMarginDp = 4).apply {
            val headRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(4) }
                addView(ui.pixelIcon(fac.propAsset, 36).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(8)
                })
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    addView(ui.titleText(fac.displayName, if (built) ui.recovery else ui.amber, sizeSp = 15.5f))
                    addView(ui.smallText(fac.effectSummary, ui.paper))
                })
                addView(
                    ui.pillBadge(
                        if (built) "Installed ✓" else "$duration min",
                        ui.deepSlot,
                        if (built) ui.recovery else ui.amber,
                        if (built) ui.recovery else ui.borderDim
                    )
                )
            }
            addView(headRow)

            if (built) {
                addView(ui.iconTextRow("runtime/ui/ic_check_24.png", "Installed at Mercer Garage.", ui.recovery, bold = true, iconSizeDp = 18, textSizeSp = 13f))
                return@apply
            }

            // Materials & Cash chips
            val matSummary = fac.materials.entries.joinToString("  ·  ") { (item, req) ->
                val inStash = GameRules.stashStockOf(state, item)
                val inPack = state.pack[item] ?: 0
                val packTag = if (inStash < req && inPack > 0) " (+$inPack pack)" else ""
                "${item.displayName} $inStash/$req$packTag"
            } + "  ·  Cash $${state.cash}/$${fac.cashCost}"
            addView(ui.smallText(matSummary, ui.amber, bold = true))

            val missing = mutableListOf<String>()
            if ((fac == FacilityId.IRRIGATION_PUMP || fac == FacilityId.FIELD_CART) && FacilityId.WORKBENCH !in state.facilities) {
                missing.add("Build Workbench first")
            }
            for ((item, req) in fac.materials) {
                val owned = GameRules.stashStockOf(state, item)
                if (owned < req) {
                    val inPack = state.pack[item] ?: 0
                    if (owned + inPack >= req) {
                        missing.add("${req - owned} ${item.displayName} in Pack (use Unload & Build)")
                    } else {
                        missing.add("Need ${req - owned - inPack} more ${item.displayName}")
                    }
                }
            }
            if (state.cash < fac.cashCost) {
                missing.add("Need $${fac.cashCost - state.cash} more cash")
            }

            if (fac == FacilityId.FIELD_CART) {
                val mechRank = state.skills[SkillId.MECHANICS] ?: 1
                val juneReady = GameRules.canUseJuneCartService(state)
                val soloReady = isFacilityReadyFromStash(state, fac, useJune = false)
                val soloUnloadBuild = !soloReady && GameRules.canBuildFacilityAfterUnload(state, fac, useJuneService = false)
                val juneReadyStash = isFacilityReadyFromStash(state, fac, useJune = true)
                val juneUnloadBuild = !juneReadyStash && GameRules.canBuildFacilityAfterUnload(state, fac, useJuneService = true)

                if (mechRank < 2) {
                    addView(ui.smallText("Requires Mechanics Rank 2 (have $mechRank), OR pay June +$5 ($20 total) at Trust +1.", ui.recovery))
                    if (juneReady && state.cash in fac.cashCost until 20) {
                        missing.add("Need $${20 - state.cash} more for June's $20 assembly")
                    }
                }
                if (missing.isNotEmpty() && !soloUnloadBuild && !juneUnloadBuild) {
                    addView(ui.smallText("Missing: ${missing.joinToString("; ")}.", ui.alert))
                }

                val soloBtn = when {
                    soloReady -> ui.primaryButton("Build Solo · $duration min", compact = true) { cb.onBuildFacility(fac, false) }
                    soloUnloadBuild -> ui.primaryButton("Unload & Build Solo", compact = true) { cb.onUnloadAndBuildFacility(fac, false) }
                    else -> ui.primaryButton("Build Solo (Mech 2)", enabled = false, compact = true) {}
                }
                if (mechRank < 2) {
                    val juneBtn = when {
                        juneReadyStash -> ui.secondaryButton("With June ($20)", compact = true) { cb.onBuildFacility(fac, true) }
                        juneUnloadBuild -> ui.secondaryButton("Unload + June ($20)", compact = true) { cb.onUnloadAndBuildFacility(fac, true) }
                        else -> ui.secondaryButton(if (juneReady) "With June ($20)" else "June Trust +1", enabled = false, compact = true) {}
                    }
                    addView(ui.twoColumnRow(soloBtn, juneBtn, 0))
                } else {
                    addView(soloBtn)
                }
            } else {
                val readyStash = isFacilityReadyFromStash(state, fac)
                val readyAfterUnload = !readyStash && GameRules.canBuildFacilityAfterUnload(state, fac)
                if (missing.isNotEmpty() && !readyAfterUnload) {
                    addView(ui.smallText("Missing: ${missing.joinToString("; ")}.", ui.alert))
                }
                when {
                    readyStash -> addView(ui.primaryButton("Build ${fac.displayName} · $duration min", compact = true) {
                        cb.onBuildFacility(fac, false)
                    })
                    readyAfterUnload -> addView(ui.primaryButton("Unload Pack & Build · $duration min", compact = true) {
                        cb.onUnloadAndBuildFacility(fac, false)
                    })
                    else -> addView(ui.primaryButton("Build ${fac.displayName} · $duration min", enabled = false, compact = true) {})
                }
            }
        })
    }

    private fun isFacilityReadyFromStash(state: GameState, fac: FacilityId, useJune: Boolean = false): Boolean {
        if (fac in state.facilities) return false
        if ((fac == FacilityId.IRRIGATION_PUMP || fac == FacilityId.FIELD_CART) && FacilityId.WORKBENCH !in state.facilities) {
            return false
        }
        if (fac == FacilityId.FIELD_CART) {
            val mech = state.skills[SkillId.MECHANICS] ?: 1
            if (!useJune && mech < 2) return false
            if (useJune && !GameRules.canUseJuneCartService(state)) return false
        }
        val cashCost = if (fac == FacilityId.FIELD_CART) GameRules.fieldCartCashCost(state, useJune) else fac.cashCost
        if (state.cash < cashCost) return false
        return fac.materials.all { (item, req) -> GameRules.stashStockOf(state, item) >= req }
    }

    private fun buildGarageGardenTab(
        ui: UiKit,
        state: GameState,
        areaUi: AreaUiState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        if (FacilityId.GARDEN_BED !in state.facilities) {
            root.addView(ui.panel(paddingH = 10, paddingV = 9, bottomMarginDp = 4).apply {
                addView(ui.iconTextRow("runtime/facilities/prop_garden_empty_64x48.png", "Garden Bed not built yet", ui.amber, bold = true))
                addView(ui.smallText("Build the Garden Bed (2 Lumber, 1 Scrap, $5 — already in your starting stash!) to plant seeds and harvest 3 Produce every 2 watered dawns.", ui.paper))
                addView(ui.primaryButton("Open Build → Garden Bed", compact = true) {
                    cb.onUpdateAreaUi(areaUi.copy(garageSubTab = 1, selectedFacility = FacilityId.GARDEN_BED))
                })
            })
            return
        }

        val g = state.garden
        root.addView(ui.panel(paddingH = 10, paddingV = 9, bottomMarginDp = 4).apply {
            val stageRatio = if (!g.hasCrop) 0f else (g.growthTicks / 2f).coerceIn(0f, 1f)
            val statusColor = if (g.hasCrop && g.growthTicks >= 2) ui.amber else ui.recovery
            addView(ui.titleText("Garden Bed · Harvests: ${state.harvestCount}", statusColor, sizeSp = 15f))
            addView(ui.progressBar(stageRatio, statusColor, heightDp = 7))
            addView(ui.spacer(5))
            addView(ui.smallText(GameRules.gardenStatusSummary(state), ui.paper))

            val pumpBadge = if (GameRules.isPumpRepaired(state)) {
                "✓ Irrigation Pump active — auto-waters planted beds at dawn."
            } else {
                "Manual watering until Irrigation Pump is repaired."
            }
            addView(ui.smallText(pumpBadge, if (GameRules.isPumpRepaired(state)) ui.recovery else ui.moss))

            when {
                !g.hasCrop -> {
                    val seeds = GameRules.totalSeedsAtGarage(state)
                    addView(
                        ui.primaryButton(
                            "Plant 1 Seed Packet · 10m / 2⚡ (have $seeds)",
                            enabled = seeds > 0 && state.stamina >= 2,
                            compact = true
                        ) { cb.onPlantCrop() }
                    )
                }
                g.growthTicks >= 2 -> {
                    addView(
                        ui.primaryButton(
                            "Harvest 3 Produce · 10m / 2⚡",
                            enabled = state.stamina >= 2,
                            compact = true
                        ) { cb.onHarvestPlot() }
                    )
                }
                !g.wateredToday -> {
                    addView(
                        ui.primaryButton(
                            "Water Plot · 10m / 2⚡",
                            enabled = state.stamina >= 2,
                            compact = true
                        ) { cb.onWaterPlot() }
                    )
                }
                else -> {
                    addView(ui.secondaryButton("Watered today — Sleep to grow at dawn", enabled = false, compact = true) {})
                }
            }
        })
    }

    private fun buildMarketPanels(
        context: Context,
        ui: UiKit,
        state: GameState,
        areaUi: AreaUiState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        val staffed = GameRules.isMarketStaffed(state)
        root.addView(ui.subCard(ui.cardDark, if (staffed) ui.recovery else ui.amber, paddingH = 9, paddingV = 5, bottomMarginDp = 6).apply {
            addView(
                ui.iconTextRow(
                    if (staffed) "runtime/ui/ic_check_24.png" else "runtime/ui/ic_warning_24.png",
                    GameRules.marketChalkboardText(state),
                    if (staffed) ui.recovery else ui.amber,
                    bold = true,
                    iconSizeDp = 16,
                    textSizeSp = 12f
                )
            )
        })

        val bridgeBadge = when {
            GameRules.isMarketRunActive(state) && !GameRules.isEventCompletedToday(state, EventId.MARKET_RUN) -> "Bridge ★"
            GameRules.isFootbridgeReadyToBuild(state) -> "Bridge ★"
            else -> "Bridge"
        }

        root.addView(
            ui.segmentedTabs(
                labels = listOf("Sell Goods", "Buy & Aid", bridgeBadge),
                selectedIndex = areaUi.marketSubTab.coerceIn(0, 2)
            ) { idx ->
                cb.onUpdateAreaUi(areaUi.copy(marketSubTab = idx))
            }
        )

        when (areaUi.marketSubTab) {
            0 -> buildMarketSellTab(context, ui, state, staffed, cb, root)
            1 -> buildMarketBuyAidTab(context, ui, state, staffed, cb, root)
            else -> buildMarketBridgeOrdersTab(ui, state, cb, root)
        }
    }

    private fun buildMarketSellTab(
        context: Context,
        ui: UiKit,
        state: GameState,
        staffed: Boolean,
        cb: Callbacks,
        root: LinearLayout
    ) {
        root.addView(ui.panel(paddingH = 10, paddingV = 8, bottomMarginDp = 4).apply {
            addView(ui.sectionHeader(if (staffed) "Counter Open — Sell From Pack" else "24/7 Drop Box — Sell From Pack"))
            val sellables = listOf(ItemId.PRODUCE, ItemId.LUMBER, ItemId.SCRAP, ItemId.STONE)
            val owned = sellables.filter { (state.pack[it] ?: 0) > 0 }
            if (owned.isEmpty()) {
                addView(ui.smallText("No sellable goods in your Pack right now. Bring items from Mercer Garage or Slate Run Quarry:", ui.paper))
                addView(ui.smallText("Prices: Produce $4 · Lumber $2 · Scrap $2 · Stone $1", ui.amber, bold = true))
            } else {
                for (item in owned) {
                    val qty = state.pack[item] ?: 0
                    val price = item.sellPrice ?: 0
                    val card = ui.subCard(ui.cardDark, ui.borderDim, paddingH = 8, paddingV = 6, bottomMarginDp = 5)
                    val topRow = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        addView(ui.pixelIcon(item.iconAsset, 24).apply {
                            (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(7)
                        })
                        addView(TextView(context).apply {
                            text = "${item.displayName} ×$qty"
                            setTextColor(ui.paper)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                            setTypeface(null, Typeface.BOLD)
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        addView(ui.pillBadge("$$price ea", ui.deepSlot, ui.recovery, ui.borderDim))
                    }
                    card.addView(topRow)
                    val sell1 = ui.secondaryButton("Sell 1 (+$$price)", compact = true) {
                        cb.onSellMarket(item, 1)
                    }
                    val sellAll = if (qty > 1) {
                        ui.primaryButton("Sell All ×$qty (+$${price * qty})", compact = true) {
                            cb.onSellMarket(item, qty)
                        }
                    } else null
                    card.addView(if (sellAll != null) ui.twoColumnRow(sell1, sellAll, 0) else sell1)
                    addView(card)
                }
            }
        })
    }

    private fun buildMarketBuyAidTab(
        context: Context,
        ui: UiKit,
        state: GameState,
        staffed: Boolean,
        cb: Callbacks,
        root: LinearLayout
    ) {
        // 3-Column Buy Grid (uses vertical compactGridTile so narrow 320–360dp columns never truncate!)
        val buyables = listOf(ItemId.SEED_PACKET, ItemId.RATION, ItemId.PUMP_BEARING)
        val useVerticalStack = ui.fontScale() >= 1.5f
        if (useVerticalStack) {
            for (item in buyables) {
                val price = item.buyPrice ?: 0
                val w = GameClock.formatWeightHalfLb(item.weightHalfLb)
                val fits = GameRules.canFitInPack(state, item, 1)
                val canAfford = staffed && state.cash >= price && fits
                val sub = when {
                    !staffed -> "$$price · Closed"
                    state.cash < price -> "$$price · Low $"
                    !fits -> "$$price · Pack full"
                    else -> "$$price · +$w lb"
                }
                root.addView(ui.actionTile(
                    iconAsset = item.iconAsset,
                    title = item.displayName,
                    subtitle = sub,
                    highlight = item == ItemId.PUMP_BEARING && !GameRules.isPumpRepaired(state) && canAfford,
                    enabled = canAfford
                ) { cb.onBuyMarket(item, 1) }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = ui.dp(5) }
                })
            }
        } else {
            val buyRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(6) }
            }
            buyables.forEachIndexed { idx, item ->
                val price = item.buyPrice ?: 0
                val w = GameClock.formatWeightHalfLb(item.weightHalfLb)
                val fits = GameRules.canFitInPack(state, item, 1)
                val canAfford = staffed && state.cash >= price && fits
                val sub = when {
                    !staffed -> "$$price · Closed"
                    state.cash < price -> "$$price · Low $"
                    !fits -> "$$price · Full"
                    else -> "$$price · ${w}lb"
                }
                val tile = ui.compactGridTile(
                    iconAsset = item.iconAsset,
                    title = when (item) {
                        ItemId.SEED_PACKET -> "Seeds"
                        ItemId.RATION -> "Ration"
                        ItemId.PUMP_BEARING -> "Bearing"
                        else -> item.displayName
                    },
                    subtitle = sub,
                    highlight = item == ItemId.PUMP_BEARING && !GameRules.isPumpRepaired(state) && canAfford,
                    enabled = canAfford
                ) { cb.onBuyMarket(item, 1) }
                tile.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                    if (idx > 0) marginStart = ui.dp(5)
                }
                buyRow.addView(tile)
            }
            root.addView(buyRow)
        }

        // Barter + First Aid side-by-side
        val produce = state.pack[ItemId.PRODUCE] ?: 0
        val canBarter = staffed && GameRules.canExchangeProduceForRation(state)
        val barterSub = when {
            !staffed -> "Wait for Mae"
            produce <= 0 -> "Need Produce in pack"
            !canBarter -> "Free 1 pack slot"
            else -> "Have $produce in pack"
        }
        val barterTile = ui.actionTile(
            iconAsset = "runtime/items/item_produce_32.png",
            title = "1 Produce → Ration",
            subtitle = barterSub,
            enabled = canBarter
        ) { cb.onExchangeProduce() }

        val freeAid = "mae.free_aid_available" in state.flags
        val aidNeeded = state.health < GameState.MAX_HEALTH || state.bruised
        val aidEnabled = staffed && aidNeeded && (freeAid || state.cash >= 4)
        val aidTile = ui.actionTile(
            iconAsset = "runtime/ui/ic_health_24.png",
            title = if (freeAid) "First Aid · FREE" else "First Aid · $4",
            subtitle = if (aidNeeded) "+30 HP, cures Bruised" else "Already healthy",
            highlight = aidEnabled,
            enabled = aidEnabled
        ) { cb.onFirstAid() }

        root.addView(ui.twoColumnRow(barterTile, aidTile, bottomMarginDp = 4))
    }

    private fun buildMarketBridgeOrdersTab(
        ui: UiKit,
        state: GameState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        // Active Market Run Event
        if (GameRules.isMarketRunActive(state) && !GameRules.isEventCompletedToday(state, EventId.MARKET_RUN)) {
            val lumber = state.pack[ItemId.LUMBER] ?: 0
            val accepted = state.marketRunAcceptedDay == state.day
            root.addView(ui.subCard(ui.panelPine, ui.amber, paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
                addView(ui.iconTextRow("runtime/events/marker_market_run_32.png", "Market Run (Until 4:00 PM) · 3 Lumber → $8", ui.amber, bold = true, iconSizeDp = 18, textSizeSp = 13f))
                val acceptBtn = if (!accepted) {
                    ui.secondaryButton("Accept Promise", compact = true) { cb.onAcceptMarketRun() }
                } else {
                    ui.secondaryButton("Promise Active", enabled = false, compact = true) {}
                }
                val deliverBtn = ui.primaryButton("Deliver 3 ($lumber)", enabled = lumber >= 3, compact = true) {
                    cb.onDeliverMarketRun()
                }
                addView(ui.twoColumnRow(acceptBtn, deliverBtn, 0))
            })
        }

        // County Footbridge Project
        root.addView(ui.panel(paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
            addView(ui.sectionHeader("County Footbridge"))
            when {
                GameRules.isBridgeOpen(state) -> {
                    addView(ui.iconTextRow("runtime/ui/ic_check_24.png", "Rebuilt! Market ↔ Rail Yard is 15 minutes permanently.", ui.recovery, bold = true, iconSizeDp = 18, textSizeSp = 13f))
                }
                !GameRules.isPumpRepaired(state) || state.harvestCount < 1 -> {
                    val pumpText = if (GameRules.isPumpRepaired(state)) "✓ Pump Repaired" else "○ Repair Irrigation Pump"
                    val cropText = if (state.harvestCount >= 1) "✓ 1st Crop Harvested" else "○ Harvest 1st Crop"
                    addView(ui.iconTextRow("runtime/ui/ic_lock_24.png", "Unlocks after: $pumpText · $cropText", ui.paper, iconSizeDp = 18, textSizeSp = 13f))
                }
                else -> {
                    val totalReq = 12 + 8 + 6 + 35
                    val totalHave = state.footbridgeLumber + state.footbridgeStone + state.footbridgeScrap + state.footbridgeCash
                    addView(ui.progressBar(totalHave.toFloat() / totalReq.toFloat(), ui.amber, heightDp = 7))
                    addView(ui.spacer(4))
                    addView(ui.smallText("Lumber ${state.footbridgeLumber}/12 · Stone ${state.footbridgeStone}/8 · Scrap ${state.footbridgeScrap}/6 · $${state.footbridgeCash}/$35", ui.amber, bold = true))
                    if (GameRules.isFootbridgeReadyToBuild(state)) {
                        addView(ui.primaryButton("Complete Footbridge · 120 min", compact = true) { cb.onCompleteFootbridge() })
                    } else {
                        addView(ui.primaryButton("Contribute Pack Stock & Cash", compact = true) { cb.onContributeFootbridge() })
                    }
                }
            }
        })

        // Post-Bridge Supply Orders
        if (GameRules.isBridgeOpen(state)) {
            val reqItem = GameRules.supplyOrderMaterial(state.day)
            val have = state.pack[reqItem] ?: 0
            root.addView(ui.panel(paddingH = 10, paddingV = 8, bottomMarginDp = 4).apply {
                addView(ui.sectionHeader("County Supply Order (6 ${reqItem.displayName} · Have $have)"))
                if (!state.supplyOrder.claimedGarageSign) {
                    addView(ui.primaryButton("Turn in 6 → Garage Sign", enabled = have >= 6, compact = true) {
                        cb.onCompleteSupplyOrder(SupplyRewardChoice.GARAGE_SIGN)
                    })
                }
                if (!state.supplyOrder.claimedResidentStory) {
                    addView(ui.primaryButton("Turn in 6 → Resident Story", enabled = have >= 6, compact = true) {
                        cb.onCompleteSupplyOrder(SupplyRewardChoice.RESIDENT_STORY)
                    })
                }
                if (state.supplyOrder.claimedGarageSign && state.supplyOrder.claimedResidentStory) {
                    addView(ui.primaryButton("Turn in 6 → $10 Payout", enabled = have >= 6, compact = true) {
                        cb.onCompleteSupplyOrder(SupplyRewardChoice.CASH_PAYOUT)
                    })
                }
            })
        }
    }

    private fun buildQuarryPanels(
        context: Context,
        ui: UiKit,
        state: GameState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        if (state.cartLoanActiveDay == state.day) {
            root.addView(ui.subCard(ui.panelPine, ui.amber, paddingH = 10, paddingV = 7, bottomMarginDp = 6).apply {
                addView(ui.iconTextRow("runtime/ui/ic_clock_24.png", "Return Eli's borrowed cart by 6:00 PM today.", ui.amber, bold = true, iconSizeDp = 18, textSizeSp = 12.5f))
                addView(ui.primaryButton("Return Cart to Eli (Free · Keep Promise)", compact = true) { cb.onReturnCart() })
            })
        }

        val cost = GameRules.mineStaminaCost(state)
        val curW = GameRules.packWeightHalfLb(state)
        val capW = GameRules.packLimitHalfLb(state)
        val usedSl = GameRules.packSlotsUsed(state)
        val capSl = GameRules.packSlotLimit(state)
        val ratio = if (capW > 0) curW.toFloat() / capW.toFloat() else 1f
        val barColor = if (ratio >= 0.85f) ui.alert else if (ratio >= 0.65f) ui.amber else ui.recovery

        root.addView(ui.panel(paddingH = 10, paddingV = 8, bottomMarginDp = 4).apply {
            val head = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(4) }
                addView(ui.pixelIcon("runtime/ui/ic_mine_24.png", 18).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(6)
                })
                addView(TextView(context).apply {
                    text = "Gather Offcuts · 30m / $cost⚡"
                    setTextColor(ui.amber)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    setTypeface(null, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                addView(ui.pillBadge("${GameClock.formatWeightHalfLb(curW)}/${GameClock.formatWeightHalfLb(capW)}lb · $usedSl/$capSl", ui.deepSlot, barColor, ui.borderDim))
            }
            addView(head)
            addView(ui.progressBar(ratio, barColor, heightDp = 6))
            addView(ui.spacer(6))

            // 3-Column Guaranteed Gather Grid (centered vertical tiles so titles never clip on 320–360dp phones!)
            val options = listOf(
                Triple(ItemId.LUMBER, "Lumber ×2", "+4 lb"),
                Triple(ItemId.SCRAP, "Scrap ×2", "+2 lb"),
                Triple(ItemId.STONE, "Stone ×2", "+6 lb")
            )
            if (ui.fontScale() >= 1.5f) {
                for ((item, title, wt) in options) {
                    val fits = GameRules.canFitInPack(state, item, 2)
                    val stamOk = state.stamina >= cost
                    val canDo = fits && stamOk
                    val sub = when {
                        !stamOk -> "Need $cost⚡"
                        !fits -> "Pack full"
                        else -> "$wt · 30m · $cost⚡"
                    }
                    addView(ui.actionTile(
                        iconAsset = item.iconAsset,
                        title = title,
                        subtitle = sub,
                        highlight = false,
                        enabled = canDo
                    ) { cb.onMineQuarry(item) }.apply {
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = ui.dp(5) }
                    })
                }
            } else {
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                }
                options.forEachIndexed { idx, (item, title, wt) ->
                    val fits = GameRules.canFitInPack(state, item, 2)
                    val stamOk = state.stamina >= cost
                    val canDo = fits && stamOk
                    val sub = when {
                        !stamOk -> "Need $cost⚡"
                        !fits -> "Pack full"
                        else -> "$wt · $cost⚡"
                    }
                    val tile = ui.compactGridTile(
                        iconAsset = item.iconAsset,
                        title = title,
                        subtitle = sub,
                        highlight = false,
                        enabled = canDo
                    ) { cb.onMineQuarry(item) }
                    tile.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                        if (idx > 0) marginStart = ui.dp(5)
                    }
                    row.addView(tile)
                }
                addView(row)
            }
        })
    }

    private fun buildRailYardPanels(
        context: Context,
        ui: UiKit,
        state: GameState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        val searchCost = GameRules.searchStaminaCost(state)
        val lowWater = GameRules.isLowWaterOpen(state)

        // 1. Blue Boxcar Card (compact!)
        root.addView(ui.panel(paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
            val headRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(4) }
                addView(TextView(context).apply {
                    text = "EXPOSED BLUE BOXCAR"
                    setTextColor(ui.amber)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    setTypeface(null, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                val statusPill = if (lowWater) {
                    val minsLeft = (EventId.LOW_WATER.closeMinute - state.minuteOfDay).coerceAtLeast(0)
                    val finishPastNoon = state.minuteOfDay + 15 > EventId.LOW_WATER.closeMinute
                    ui.pillBadge(
                        if (finishPastNoon) "Rising! ${minsLeft}m left" else "Open · ${minsLeft}m left",
                        ui.deepSlot,
                        if (finishPastNoon) ui.alert else ui.amber,
                        if (finishPastNoon) ui.alert else ui.amber
                    )
                } else {
                    ui.pillBadge("High Water", ui.deepSlot, ui.moss, ui.borderDim)
                }
                addView(statusPill)
            }
            addView(headRow)

            when {
                state.boxcarRemainingItems.isNotEmpty() -> {
                    val itemCount = state.boxcarRemainingItems.values.sum()
                    addView(ui.primaryButton("Open Boxcar Loot ($itemCount items waiting)", compact = true) {
                        cb.onOpenLootModal(true, 0)
                    })
                }
                lowWater && state.boxcarSearchedDay != state.day -> {
                    val finishPastNoon = state.minuteOfDay + 15 > EventId.LOW_WATER.closeMinute
                    if (finishPastNoon) {
                        addView(ui.smallText("⚠ Starting now finishes past 12:00 PM → Soaked & no loot!", ui.alert, bold = true))
                    }
                    addView(
                        ui.primaryButton(
                            "Search Blue Boxcar · 15m / $searchCost⚡",
                            enabled = state.stamina >= searchCost,
                            compact = true
                        ) { cb.onSearchBoxcar() }
                    )
                }
                lowWater -> {
                    addView(ui.smallText("Boxcar cleared for today's low water.", ui.recovery))
                }
                else -> {
                    addView(ui.smallText("Flooded now. Opens on Day 1, 4, 7… (7:00 AM–12:00 PM). Ordinary crates below stay open!", ui.paper))
                }
            }
        })

        // 2. Side-by-Side Ordinary Salvage Crates
        val insight = state.skills[SkillId.INSIGHT] ?: 1
        if (insight >= 3 && state.bestSpotRevealedDay != state.day) {
            root.addView(ui.secondaryButton("★ Insight Rank 3: Reveal Best Crate Today (Free)", compact = true) {
                cb.onInsightBestSpot()
            })
            root.addView(ui.spacer(5))
        }

        val leftCrate = buildCrateTile(ui, state, 0, searchCost, insight, cb)
        val rightCrate = buildCrateTile(ui, state, 1, searchCost, insight, cb)
        root.addView(ui.twoColumnRow(leftCrate, rightCrate, bottomMarginDp = 4))
    }

    private fun buildCrateTile(
        ui: UiKit,
        state: GameState,
        spotIdx: Int,
        searchCost: Int,
        insight: Int,
        cb: Callbacks
    ): View {
        val spot = state.yardSpots[spotIdx]
        val searchedToday = spot?.searchedDay == state.day
        val isBest = state.bestSpotRevealedDay == state.day && state.bestSpotIndex == spotIdx
        val hasLoot = spot != null && spot.remainingItems.isNotEmpty()

        val title = "Crate #${spotIdx + 1}" + if (isBest) " ★" else ""
        val sub = when {
            hasLoot -> "${spot!!.remainingItems.values.sum()} items — Tap to take!"
            searchedToday -> "Cleared (refreshes tomorrow)"
            insight >= 2 -> GameRules.spotClueLabel(state.worldSeed, state.day, spotIdx).removePrefix("Clue: ")
            else -> "15m · $searchCost⚡"
        }

        return ui.actionTile(
            iconAsset = if (hasLoot) "runtime/ui/ic_pack_24.png" else "runtime/ui/ic_search_24.png",
            title = title,
            subtitle = sub,
            highlight = hasLoot || isBest,
            enabled = hasLoot || (!searchedToday && state.stamina >= searchCost)
        ) {
            if (hasLoot) cb.onOpenLootModal(false, spotIdx)
            else cb.onSearchSpot(spotIdx)
        }
    }

    // ==================== MODAL OVERLAYS (Zero-Scroll Dialog Cards!) ====================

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

        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(ui.sectionHeader("Encounter · ${state.location.displayName}"))

            val headerRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(8) }

                addView(ui.portraitImage(npc.portraitAsset(node.expression), 70, 82, npc.displayName))
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    addView(ui.titleText(npc.displayName, ui.amber, sizeSp = 17f))
                    addView(ui.smallText(npc.role, ui.recovery))
                    addView(ui.iconTextRow("runtime/ui/ic_trust_24.png", "Trust: $trustLabel (${node.expression})", ui.paper, iconSizeDp = 16, textSizeSp = 13f))
                })
            }
            addView(headerRow)

            // Speech bubble box
            addView(ui.subCard(ui.deepSlot, ui.moss, paddingH = 10, paddingV = 9, bottomMarginDp = 8).apply {
                addView(ui.bodyText("“${node.line}”", ui.paper, bold = true, sizeSp = 15f))
            })

            for ((idx, choice) in node.choices.withIndex()) {
                val promiseTerms = promisePreviewForOutcome(choice.outcome)
                if (promiseTerms != null) {
                    addView(ui.smallText("Promise terms: $promiseTerms", ui.amber, bold = true))
                }
                val btn = if (idx == 0) {
                    ui.primaryButton(choice.text, compact = true) { onChoice(node, choice.outcome) }
                } else {
                    ui.secondaryButton(choice.text, compact = true) { onChoice(node, choice.outcome) }
                }
                addView(btn)
            }

            addView(ui.secondaryButton("Close", compact = true) { onBack() })
        }
    }

    fun buildJuneShareModal(context: Context, ui: UiKit, state: GameState, cb: Callbacks): View =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(ui.sectionHeader("Promised Boxcar Split"))
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(8) }
                addView(ui.portraitImage(NpcId.JUNE.portraitAsset("neutral"), 66, 78, NpcId.JUNE.displayName))
                addView(ui.bodyText("June Mercer waits by the boxcar door: “We found extra salvage in the dry corner. Are you keeping your word on the split?”", ui.paper, bold = true, sizeSp = 14f))
            }
            addView(row)
            val itemName = state.pendingShareItem?.displayName ?: "Scrap"
            addView(ui.primaryButton("Give June 1 $itemName (Keep promise · Trust +1)", compact = true) { cb.onJuneShareChoice(true) })
            addView(ui.secondaryButton("Keep everything (Break promise · Trust -1)", compact = true) { cb.onJuneShareChoice(false) })
        }

    fun buildConflictModal(context: Context, ui: UiKit, state: GameState, cb: Callbacks): View {
        val conflict = state.pendingConflict!!
        val insight = state.skills[SkillId.INSIGHT] ?: 1
        val pushOdds = GameRules.pushBackSuccessPercent(state)
        val failDmg = if (conflict.braced) 5 else 10
        val rations = state.pack[ItemId.RATION] ?: 0

        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(ui.iconTextRow("runtime/ui/ic_warning_24.png", "Contested Crate (Turn-Based)", ui.amber, bold = true, iconSizeDp = 20, textSizeSp = 16f))
            addView(ui.smallText("HP: ${state.health}/100 · Each action takes 5 min. Withdraw stays open every turn.", ui.recovery, bold = true))
            addView(ui.bodyText("Someone has claimed this crate. How do you approach?", ui.paper, sizeSp = 14f))

            if (conflict.braced) {
                addView(ui.smallText("✓ Braced: Next hit reduced from 10 HP to 5 HP.", ui.recovery, bold = true))
            }

            if (insight >= 2) {
                addView(ui.primaryButton("Talk (Insight $insight · Peaceful win · 5m)", compact = true) { cb.onConflictTalk() })
            } else if (conflict.rationOfferAvailable) {
                addView(
                    ui.primaryButton(
                        "Trade 1 Ration for crate · 5m (have $rations)",
                        enabled = rations > 0,
                        compact = true
                    ) { cb.onConflictTradeRation() }
                )
            } else {
                addView(ui.secondaryButton("Talk (Negotiate · 5m)", compact = true) { cb.onConflictTalk() })
            }

            addView(
                ui.primaryButton(
                    "Push Back · 5m ($pushOdds% · fail: -$failDmg HP & Bruised)",
                    compact = true
                ) { cb.onConflictPushBack() }
            )

            val braceBtn = ui.secondaryButton(
                if (conflict.braced) "Braced ✓" else "Brace · 5m (Halve hit)",
                enabled = !conflict.braced,
                compact = true
            ) { cb.onConflictBrace() }
            val withdrawBtn = ui.secondaryButton("Withdraw · 5m", compact = true) { cb.onConflictWithdraw() }
            addView(ui.twoColumnRow(braceBtn, withdrawBtn, 0))
        }
    }

    fun buildLootModal(
        context: Context,
        ui: UiKit,
        state: GameState,
        fromBoxcar: Boolean,
        spotIndex: Int,
        cb: Callbacks,
        onClose: () -> Unit
    ): View {
        val items = if (fromBoxcar) {
            state.boxcarRemainingItems
        } else {
            state.yardSpots[spotIndex]?.remainingItems ?: emptyMap()
        }
        val title = if (fromBoxcar) "Blue Boxcar Loot" else "Yard Crate #${spotIndex + 1} Loot"
        val curW = GameRules.packWeightHalfLb(state)
        val capW = GameRules.packLimitHalfLb(state)
        val usedSl = GameRules.packSlotsUsed(state)
        val capSl = GameRules.packSlotLimit(state)

        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(ui.iconTextRow("runtime/ui/ic_pack_24.png", title, ui.amber, bold = true, iconSizeDp = 20, textSizeSp = 16f))
            addView(ui.smallText("Pack: ${GameClock.formatWeightHalfLb(curW)}/${GameClock.formatWeightHalfLb(capW)} lb · Slots: $usedSl/$capSl (unclaimed stays until tomorrow)", ui.recovery))
            addView(ui.progressBar(if (capW > 0) curW.toFloat() / capW.toFloat() else 1f, if (curW >= capW) ui.alert else ui.amber, heightDp = 6))
            addView(ui.spacer(6))

            if (items.isEmpty()) {
                addView(ui.bodyText("All items collected!", ui.recovery, bold = true))
                addView(ui.primaryButton("Close", compact = true) { onClose() })
                return@apply
            }

            // 1-tap Take All button!
            val anyFits = items.any { (item, qty) -> GameRules.maxQuantityFitInPack(state, item, qty) > 0 }
            addView(ui.primaryButton(if (anyFits) "Take All That Fits" else "Pack Full — Cannot Take More", enabled = anyFits, compact = true) {
                cb.onTakeAllLoot(fromBoxcar, spotIndex)
            })
            addView(ui.spacer(5))

            for ((item, qty) in items) {
                val maxFit = GameRules.maxQuantityFitInPack(state, item, qty)
                val addW = GameClock.formatWeightHalfLb(item.weightHalfLb * qty)
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = ui.roundedBox(ui.deepSlot, if (item == ItemId.PUMP_BEARING) ui.amber else ui.borderDim, radiusDp = 6, strokeWidthDp = 1)
                    setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(6))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = ui.dp(5) }

                    addView(ui.pixelIcon(item.iconAsset, 26).apply {
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(7)
                    })
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        addView(TextView(context).apply {
                            text = "${item.displayName} ×$qty"
                            setTextColor(if (item == ItemId.PUMP_BEARING) ui.amber else ui.paper)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                            setTypeface(null, Typeface.BOLD)
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        })
                        addView(TextView(context).apply {
                            val blockReason = if (maxFit == 0) {
                                GameRules.packFitFailureReason(state, item, 1)
                            } else null
                            text = if (blockReason != null) {
                                "+$addW lb · $blockReason"
                            } else {
                                "+$addW lb (${GameClock.formatWeightHalfLb(item.weightHalfLb)}lb ea)"
                            }
                            setTextColor(if (blockReason != null) ui.alert else ui.recovery)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                        })
                    })
                    addView(
                        ui.secondaryButton(
                            if (maxFit >= qty) "Take $qty" else if (maxFit > 0) "Take $maxFit" else "Full",
                            enabled = maxFit > 0,
                            compact = true
                        ) {
                            cb.onTakeLoot(fromBoxcar, spotIndex, item, maxFit)
                        }.apply {
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            )
                        }
                    )
                }
                addView(row)
            }

            val leaveBtn = ui.secondaryButton("Discard Rest", compact = true) {
                val hasQuest = ItemId.PUMP_BEARING in items && !GameRules.isPumpRepaired(state)
                if (hasQuest) {
                    ui.showAccessibleConfirmDialog(
                        title = "Leave Pump Bearing?",
                        message = "You have not taken the Pump Bearing yet. Discard it anyway?",
                        confirmLabel = "Discard",
                        cancelLabel = "Keep"
                    ) {
                        cb.onLeaveLoot(fromBoxcar, spotIndex)
                        onClose()
                    }
                } else {
                    cb.onLeaveLoot(fromBoxcar, spotIndex)
                    onClose()
                }
            }
            val keepForLaterBtn = ui.secondaryButton("Keep Here & Close", compact = true) { onClose() }
            addView(ui.twoColumnRow(leaveBtn, keepForLaterBtn, 0))
        }
    }

    private fun buildRescuePanel(ui: UiKit, state: GameState, cb: Callbacks): View = ui.subCard(ui.panelPine, ui.alert, paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
        addView(ui.iconTextRow("runtime/ui/ic_warning_24.png", "Rescue Available", ui.alert, bold = true, iconSizeDp = 18, textSizeSp = 14f))
        val why = if (state.health <= 0) "Health reached 0 HP." else "Not enough stamina to walk back to Mercer Garage."
        addView(ui.smallText("$why Rescue returns you home tomorrow at 7 AM (40 HP, full stamina). Wallet, Stash, Basic Tools & Quest Bearing survive.", ui.paper))
        addView(ui.primaryButton("Preview Rescue & Return Home", compact = true) {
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

    private fun promisePreviewForOutcome(outcome: String): String? = when (outcome) {
        "june.share.accept" -> "Split the Low Water boxcar haul before noon. Keeping your word raises June's Trust (+1)."
        "eli.loan.accept", "eli.loan.check" -> "Return Eli's cart to Slate Run Quarry by 6:00 PM today (+6 lb & +4 slots). Late return suspends borrowing until repaid with 2 Lumber."
        "mae.delivery.promise" -> "Bring 1 Ration to Mae at Slate Run Quarry before 3:00 PM today. Breaking this promise lowers Mae's Trust."
        else -> null
    }
}
