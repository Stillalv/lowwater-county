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
import com.lowwatercounty.game.media.PixelAssetStore
import com.lowwatercounty.game.sim.CasinoGameId
import com.lowwatercounty.game.sim.CookRecipeId
import com.lowwatercounty.game.sim.CraftToolRecipe
import com.lowwatercounty.game.sim.DialogueNodeData
import com.lowwatercounty.game.sim.EventId
import com.lowwatercounty.game.sim.FacilityId
import com.lowwatercounty.game.sim.GameClock
import com.lowwatercounty.game.sim.GameRules
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.ItemId
import com.lowwatercounty.game.sim.L10n
import com.lowwatercounty.game.sim.LocationId
import com.lowwatercounty.game.sim.NpcId
import com.lowwatercounty.game.sim.NpcQuestIndicator
import com.lowwatercounty.game.sim.RegionId
import com.lowwatercounty.game.sim.SkillId
import com.lowwatercounty.game.sim.SmeltRecipeId
import com.lowwatercounty.game.sim.SupplyRewardChoice
import com.lowwatercounty.game.sim.TideState
import com.lowwatercounty.game.sim.WorkbenchGearRecipe

object LocationScreenBuilder {

    data class AreaUiState(
        val garageSubTab: Int = 0, // 0 = Home & Garden, 1 = Cook & Craft, 2 = Build
        val garageCookCraftMode: Int = 0, // 0 = Cook, 1 = Smelter, 2 = Craft Gear
        val selectedCookRecipe: CookRecipeId = CookRecipeId.CAMP_STEW,
        val selectedSmeltRecipe: SmeltRecipeId = SmeltRecipeId.IRON_BAR,
        val selectedCraftRecipe: CraftToolRecipe = CraftToolRecipe.FISHING_ROD,
        val selectedCraftWorkbench: WorkbenchGearRecipe? = null,
        val selectedBuildFacility: FacilityId = FacilityId.GARDEN_BED,
        val marketSubTab: Int = 0, // 0 = Buy & Aid, 1 = Sell, 2 = Jobs & Bridge
        val selectedSellItem: ItemId? = null,
        val railSubTab: Int = 0, // 0 = Search, 1 = Fish
        val damSubTab: Int = 0, // 0 = Salvage & Fish, 1 = Hydro Power
        val wharfSubTab: Int = 0, // 0 = Outpost, 1 = Market, 2 = Smoke/Dock
        val wharfSelectedSellItem: ItemId? = null,
        val loungeSubTab: Int = 0, // 0 = Tables (5), 1 = Bar & Prizes
        val selectedCoastCook: CookRecipeId = CookRecipeId.SALTED_SALMON,
        val selectedCoastGear: WorkbenchGearRecipe = WorkbenchGearRecipe.CRAB_POT
    )

    data class Callbacks(
        val onUpdateAreaUi: (AreaUiState) -> Unit,
        val onListenRadio: () -> Unit,
        val onExploreFreely: () -> Unit,
        val onOpenDialogue: (NpcId) -> Unit,
        val onRest: () -> Unit,
        val onSleep: () -> Unit,
        val onEatItem: (ItemId) -> Unit,
        val onDrinkItem: (ItemId) -> Unit,
        val onDrinkRainBarrel: () -> Unit,
        val onUnloadAll: () -> Unit,
        val onBuildFacility: (FacilityId, Boolean) -> Unit,
        val onUnloadAndBuildFacility: (FacilityId, Boolean) -> Unit,
        val onUpgradeFacility: (FacilityId) -> Unit,
        val onCookRecipe: (CookRecipeId) -> Unit,
        val onSmeltRecipe: (SmeltRecipeId) -> Unit,
        val onCraftTool: (CraftToolRecipe) -> Unit,
        val onCraftWorkbenchGear: (WorkbenchGearRecipe) -> Unit,
        val onPlantCrop: () -> Unit,
        val onWaterPlot: () -> Unit,
        val onHarvestPlot: () -> Unit,
        val onMineQuarry: (ItemId) -> Unit,
        val onReturnCart: () -> Unit,
        val onSearchBoxcar: () -> Unit,
        val onSearchSpot: (Int) -> Unit,
        val onInsightBestSpot: () -> Unit,
        val onOpenLootModal: (Boolean, Int) -> Unit,
        val onTakeLoot: (Boolean, Int, ItemId, Int) -> Unit,
        val onTakeAllLoot: (Boolean, Int) -> Unit,
        val onLeaveLoot: (Boolean, Int) -> Unit,
        val onFishAtWater: () -> Unit,
        val onChopWoods: () -> Unit,
        val onForageWoods: () -> Unit,
        val onHuntWoods: () -> Unit,
        val onSetSnare: () -> Unit,
        val onCheckSnare: () -> Unit,
        val onSalvageDam: () -> Unit,
        val onContributeDam: () -> Unit,
        val onCompleteDam: () -> Unit,
        val onCompleteEndgameProject: (FacilityId) -> Unit,
        val onCompleteDailyJob: () -> Unit,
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
        val onRescue: () -> Unit,
        val onContributeTrestle: () -> Unit = {},
        val onCompleteTrestle: () -> Unit = {},
        val onContributeBeacon: () -> Unit = {},
        val onCompleteBeacon: () -> Unit = {},
        val onBuildCoastFacility: (FacilityId) -> Unit = {},
        val onSleepWharfOutpost: () -> Unit = {},
        val onSendBargeToGarage: () -> Unit = {},
        val onCookCoastRecipe: (CookRecipeId) -> Unit = {},
        val onCraftCoastGear: (WorkbenchGearRecipe) -> Unit = {},
        val onBuyWharfItem: (ItemId, Int) -> Unit = { _, _ -> },
        val onSellWharfItem: (ItemId, Int) -> Unit = { _, _ -> },
        val onHarvestSalt: () -> Unit = {},
        val onCollectSaltRack: () -> Unit = {},
        val onSetCrabPot: () -> Unit = {},
        val onCheckCrabPot: () -> Unit = {},
        val onDigClams: () -> Unit = {},
        val onSalvageWreck: () -> Unit = {},
        val onFishDeepSea: () -> Unit = {},
        val onCompleteCivicContract: () -> Unit = {},
        val onRedeemLuckyToken: (ItemId, Int) -> Unit = { _, _ -> },
        val onOpenCasinoGame: (CasinoGameId) -> Unit = {},
        val onReturnWharf: () -> Unit = {}
    )

    /**
     * Static Resident & Quick Action Strip directly below the 4:3 scene.
     * Displays crisp Quest Markers (! / ? / ★?) right on each NPC chip!
     */
    fun buildSceneQuickRail(
        context: Context,
        ui: UiKit,
        state: GameState,
        cb: Callbacks
    ): View {
        val residents = GameRules.residentsAt(state, state.location)

        return ui.panel(paddingH = 7, paddingV = 6, bottomMarginDp = 5).apply {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }

            val chipScroll = HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
                isFillViewport = true
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = ui.dp(6)
                }
            }
            val chipStrip = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            if (residents.isEmpty()) {
                chipStrip.addView(TextView(context).apply {
                    text = L10n.t("Nobody here right now", "Tidak ada warga di sini")
                    setTextColor(ui.recovery)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    ui.applyFont(this, bold = false)
                    setPadding(ui.dp(4), ui.dp(8), ui.dp(4), ui.dp(8))
                })
            } else {
                for ((idx, npc) in residents.withIndex()) {
                    val trust = state.npcTrust[npc] ?: 0
                    val expr = when {
                        trust >= 1 -> "relieved"
                        trust <= -1 -> "guarded"
                        else -> "neutral"
                    }
                    val qInd = GameRules.npcQuestIndicator(state, npc)
                    val firstName = npc.displayName.substringBefore(" ")
                    val hasAlert = qInd == NpcQuestIndicator.NEW || qInd == NpcQuestIndicator.TURN_IN

                    val chip = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        isClickable = true
                        isFocusable = true
                        contentDescription = "Talk to ${npc.displayName}"
                        minimumHeight = ui.dp(42)
                        background = ui.pixelSubCardDrawable(selected = hasAlert, withRipple = true)
                        setPadding(ui.dp(6), ui.dp(4), ui.dp(8), ui.dp(4))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply {
                            if (idx > 0) marginStart = ui.dp(5)
                        }
                        addView(ui.portraitImage(npc.portraitAsset(expr), 28, 33, npc.displayName).apply {
                            (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(5)
                        })
                        addView(LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            addView(TextView(context).apply {
                                text = firstName
                                setTextColor(ui.paper)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                                ui.applyFont(this, bold = true)
                                maxLines = 1
                            })
                            addView(TextView(context).apply {
                                text = L10n.questBadgeLabel(qInd)
                                setTextColor(
                                    when (qInd) {
                                        NpcQuestIndicator.TURN_IN -> ui.recovery
                                        NpcQuestIndicator.NEW -> ui.amber
                                        NpcQuestIndicator.ACTIVE -> ui.amber
                                        NpcQuestIndicator.NONE -> ui.moss
                                    }
                                )
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                                ui.applyFont(this, bold = hasAlert)
                                maxLines = 1
                            })
                        })
                        qInd.iconAsset?.let { iconPath ->
                            addView(ui.pixelIcon(iconPath, 18).apply {
                                (layoutParams as LinearLayout.LayoutParams).marginStart = ui.dp(4)
                            })
                        }
                        setOnClickListener {
                            ui.haptic(it)
                            cb.onOpenDialogue(npc)
                        }
                    }
                    chipStrip.addView(chip)
                }
            }
            chipScroll.addView(chipStrip)
            row.addView(chipScroll)

            // Pinned right quick button: Radio at Garage, Wharf Outpost on Coast (except Wharf), Home elsewhere
            if (state.location == LocationId.GARAGE) {
                val radioNeeds = "tutorial.radio_heard" !in state.flags || GameRules.allActiveEvents(state).isNotEmpty()
                row.addView(buildQuickActionBtn(context, ui, "runtime/ui/ic_radio_24.png", "Radio", highlight = radioNeeds, enabled = true) {
                    cb.onListenRadio()
                })
            } else if (state.location.region == RegionId.COAST && state.location != LocationId.TIDEWATER_WHARF) {
                val wharfPlan = GameRules.walkPlan(state, LocationId.TIDEWATER_WHARF)
                val canWharf = !wharfPlan.unreachable && state.stamina >= wharfPlan.totalStamina && state.health > 0
                row.addView(buildQuickActionBtn(context, ui, "runtime/ui/ic_anchor_24.png", "${L10n.t("Wharf", "Dermaga")} ${wharfPlan.totalMinutes}m", highlight = false, enabled = canWharf) {
                    cb.onReturnWharf()
                })
            } else {
                val homePlan = GameRules.walkPlan(state, LocationId.GARAGE)
                val canHome = !homePlan.unreachable && state.stamina >= homePlan.totalStamina && state.health > 0
                val label = if (homePlan.unreachable) L10n.t("Home 🔒", "Pulang 🔒") else "${L10n.t("Home", "Pulang")} ${homePlan.totalMinutes}m"
                row.addView(buildQuickActionBtn(context, ui, "runtime/ui/ic_base_24.png", label, highlight = false, enabled = canHome) {
                    cb.onReturnHome()
                })
            }

            addView(row)
        }
    }

    private fun buildQuickActionBtn(
        context: Context,
        ui: UiKit,
        iconAsset: String,
        label: String,
        highlight: Boolean,
        enabled: Boolean,
        onClick: () -> Unit
    ): View = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        minimumHeight = ui.dp(42)
        isClickable = enabled
        isFocusable = enabled
        isEnabled = enabled
        background = ui.pixelButtonDrawable(isPrimary = highlight, enabled = enabled)
        setPadding(ui.dp(10), ui.dp(6), ui.dp(10), ui.dp(6))
        addView(ui.pixelIcon(iconAsset, 18).apply {
            alpha = if (enabled) 1f else 0.45f
            (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(5)
        })
        addView(TextView(context).apply {
            text = label
            setTextColor(when {
                !enabled -> ui.disabledText
                highlight -> ui.riverInk
                else -> ui.paper
            })
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            ui.applyFont(this, bold = true)
            maxLines = 1
        })
        if (enabled) {
            setOnClickListener {
                ui.haptic(it)
                onClick()
            }
        }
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

        // 1. Emergency Rescue banner if stranded or 0 HP
        if (GameRules.needsRescue(state)) {
            root.addView(buildRescueBanner(ui, state, cb))
        }

        // 2. Active event banner if matching current location
        val localEv = GameRules.allActiveEvents(state).firstOrNull { it.location == state.location }
        if (localEv != null) {
            root.addView(ui.subCard(ui.deepSlot, ui.amber, paddingH = 9, paddingV = 6, bottomMarginDp = 5).apply {
                addView(ui.iconTextRow(localEv.markerAsset, "${localEv.title} · ${L10n.t("until", "s/d")} ${GameClock.formatTime12h(localEv.closeMinute)}", ui.amber, bold = true))
                addView(ui.smallText(localEv.announcement, ui.paper))
            })
        }

        // 3. Location-specific fixed-frame Action Dock (all 12 locations)
        when (state.location) {
            LocationId.GARAGE -> buildGarageDock(context, ui, state, areaUi, cb, root)
            LocationId.MARKET -> buildMarketDock(context, ui, state, areaUi, cb, root)
            LocationId.QUARRY -> buildQuarryDock(ui, state, cb, root)
            LocationId.RAIL_YARD -> buildRailYardDock(ui, state, areaUi, cb, root)
            LocationId.WOODS -> buildWoodsDock(ui, state, cb, root)
            LocationId.DAM -> buildDamDock(ui, state, areaUi, cb, root)
            LocationId.TOWN_HALL -> buildTownHallDock(context, ui, state, cb, root)
            LocationId.HARBOR_LOUNGE -> buildHarborLoungeDock(context, ui, state, areaUi, cb, root)
            LocationId.TIDEWATER_WHARF -> buildTidewaterWharfDock(context, ui, state, areaUi, cb, root)
            LocationId.SALTMARSH_FLATS -> buildSaltmarshDock(context, ui, state, cb, root)
            LocationId.BARNACLE_COVE -> buildBarnacleCoveDock(ui, state, cb, root)
            LocationId.CAPE_BEACON -> buildCapeBeaconDock(ui, state, cb, root)
        }

        return root
    }

    private fun buildRescueBanner(ui: UiKit, state: GameState, cb: Callbacks): View = ui.panel(paddingH = 10, paddingV = 8, bottomMarginDp = 5).apply {
        addView(ui.iconTextRow("runtime/ui/ic_rescue_24.png", L10n.t("Rescue Needed", "Butuh Rescue Darurat"), ui.alert, bold = true))
        addView(ui.smallText(L10n.t("Wallet, Stash, Gear & Quest items are safe.", "Uang, Gudang, Alat & Item Quest tetap aman."), ui.paper))
        addView(ui.primaryButton(L10n.t("Rescue (Preview Losses)", "Rescue (Lihat Risiko)"), compact = true) {
            val preview = GameRules.previewRescueLoss(state)
            val lostText = if (preview.itemsLost.isEmpty()) L10n.t("Lost: None.", "Hilang: Tidak ada.")
            else "${L10n.t("Lost", "Hilang")} (${preview.unitsLostCount}/${preview.totalEligibleUnits}):\n" +
                preview.itemsLost.entries.joinToString("\n") { "• ${it.value}× ${L10n.itemName(it.key)}" }
            val safeText = "${L10n.t("Protected", "Aman")}:\n" + preview.protectedItems.joinToString("\n") { "• $it" }
            ui.showAccessibleConfirmDialog(
                title = L10n.t("Confirm Rescue", "Konfirmasi Rescue"),
                message = "${L10n.t("Wake at Mercer Garage tomorrow 7:00 AM (40 HP, 60⚡).", "Bangun di Mercer Garage besok jam 7:00 pagi (40 HP, 60⚡).")}\n\n$lostText\n\n$safeText",
                confirmLabel = L10n.t("Confirm Rescue", "Ya, Rescue"),
                cancelLabel = L10n.t("Cancel", "Batal")
            ) { cb.onRescue() }
        })
    }

    // ==================== 1. MERCER GARAGE ====================
    private fun buildGarageDock(
        context: Context,
        ui: UiKit,
        state: GameState,
        areaUi: AreaUiState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        val gardenBuilt = FacilityId.GARDEN_BED in state.facilities
        val garageFacilities = listOf(
            FacilityId.GARDEN_BED, FacilityId.WORKBENCH, FacilityId.CAMP_STOVE, FacilityId.SMELTER,
            FacilityId.STASH_SHELVES, FacilityId.IRRIGATION_PUMP, FacilityId.RAIN_BARREL, FacilityId.SOLAR_LAMP
        )
        val canBuildNow = garageFacilities.any { GameRules.canBuildOrUpgradeFacility(state, it) }

        root.addView(
            ui.segmentedTabs(
                labels = listOf(
                    L10n.t("Home", "Rumah"),
                    L10n.t("Cook/Craft", "Masak/Alat"),
                    L10n.t("Build", "Bangun") + if (canBuildNow) " ★" else ""
                ),
                selectedIndex = areaUi.garageSubTab.coerceIn(0, 2)
            ) { idx -> cb.onUpdateAreaUi(areaUi.copy(garageSubTab = idx)) }
        )

        when (areaUi.garageSubTab) {
            0 -> {
                root.addView(ui.panel(paddingH = 8, paddingV = 8, bottomMarginDp = 4).apply {
                    // Row 1: Rest & Sleep
                    val restGain = if (GameRules.isHydrated(state)) 25 else 20
                    val restTile = ui.actionTile(
                        iconAsset = "runtime/ui/ic_rested_24.png",
                        title = L10n.t("Rest · 30m", "Istirahat · 30m"),
                        subtitle = if (GameRules.isHydrated(state)) L10n.t("+$restGain⚡ · hydrated!", "+$restGain⚡ · segar!") else L10n.t("+$restGain⚡ · dry off", "+$restGain⚡ · kering"),
                        onClick = cb.onRest
                    )
                    val sleepTile = ui.actionTile(
                        iconAsset = "runtime/ui/ic_sleep_24.png",
                        title = L10n.t("Sleep · 7 AM", "Tidur · 07:00"),
                        subtitle = if (FacilityId.SOLAR_LAMP in state.facilities) {
                            L10n.t("Full⚡ · +30HP · Rest×3", "Penuh⚡ · +30HP · Rest×3")
                        } else {
                            L10n.t("Full⚡ · +20HP · Rest×2", "Penuh⚡ · +20HP · Rest×2")
                        },
                        highlight = state.stamina <= 14 || state.health <= 60,
                        onClick = cb.onSleep
                    )
                    addView(ui.twoColumnRow(restTile, sleepTile, bottomMarginDp = 5))

                    // Row 2: Unload Loot / Rain Barrel / Quick Drink / Eat + Garden 1-Tap Control!
                    val packLootUnits = state.pack.entries.filter { !it.key.isEquipTool }.sumOf { it.value }
                    val barrelReady = FacilityId.RAIN_BARREL in state.facilities && state.rainBarrelFilled && state.rainBarrelUsedDay != state.day
                    val drink = GameRules.bestDrinkableItem(state)
                    val leftTile = if (packLootUnits > 0) {
                        ui.actionTile(
                            iconAsset = "runtime/ui/ic_stash_24.png",
                            title = L10n.t("Unload ($packLootUnits)", "Simpan ($packLootUnits)"),
                            subtitle = L10n.t("Loot to Stash · Free", "Loot ke Gudang · Gratis"),
                            highlight = true,
                            onClick = cb.onUnloadAll
                        )
                    } else if (barrelReady) {
                        val emptyB = GameRules.totalOwnedStock(state, ItemId.EMPTY_GLASS_BOTTLE)
                        ui.actionTile(
                            iconAsset = "runtime/ui/ic_water_24.png",
                            title = L10n.t("Rain Barrel", "Tong Air Hujan"),
                            subtitle = if (emptyB > 0) L10n.t("+50% Water · Refill ×${minOf(2, emptyB)}", "+50% Air · Isi ×${minOf(2, emptyB)} Botol")
                            else L10n.t("+50% Water · +10⚡", "+50% Air · +10⚡"),
                            highlight = true,
                            onClick = cb.onDrinkRainBarrel
                        )
                    } else if (state.water <= 65 && drink != null) {
                        ui.actionTile(
                            iconAsset = "runtime/ui/ic_water_24.png",
                            title = "${L10n.t("Drink", "Minum")} ${L10n.itemShortTag(drink)}",
                            subtitle = "+${drink.waterRestore}% ${L10n.t("Water", "Air")}" + if (drink.staminaRestore > 0) " · +${drink.staminaRestore}⚡" else "",
                            highlight = state.water <= 35,
                            onClick = { cb.onDrinkItem(drink) }
                        )
                    } else {
                        val food = GameRules.bestEdibleItem(state)
                        ui.actionTile(
                            iconAsset = "runtime/ui/ic_hunger_24.png",
                            title = food?.let { "${L10n.t("Eat", "Makan")} ${L10n.itemShortTag(it)}" } ?: L10n.t("No Food", "Tak Ada Makanan"),
                            subtitle = food?.let { "+${it.hungerRestore}% ${L10n.t("Hunger", "Lapar")} · +${it.staminaRestore}⚡" } ?: L10n.t("Buy or forage", "Beli / cari beri"),
                            enabled = food != null,
                            onClick = { if (food != null) cb.onEatItem(food) }
                        )
                    }

                    val rightTile = if (!gardenBuilt) {
                        ui.actionTile(
                            iconAsset = "runtime/ui/ic_plant_24.png",
                            title = L10n.t("Garden Bed", "Kebun Sayur"),
                            subtitle = L10n.t("Open Build tab first", "Bangun di tab Bangun"),
                            highlight = GameRules.canBuildOrUpgradeFacility(state, FacilityId.GARDEN_BED),
                            onClick = { cb.onUpdateAreaUi(areaUi.copy(garageSubTab = 2, selectedBuildFacility = FacilityId.GARDEN_BED)) }
                        )
                    } else {
                        val g = state.garden
                        val reqTicks = GameRules.gardenTicksRequired(state)
                        val yieldQty = GameRules.gardenHarvestQty(state)
                        when {
                            !g.hasCrop -> {
                                val seeds = GameRules.totalSeedsAtGarage(state)
                                ui.actionTile(
                                    iconAsset = "runtime/ui/ic_plant_24.png",
                                    title = L10n.t("Plant Seed", "Tanam Bibit"),
                                    subtitle = L10n.t("Have $seeds · 10m / 2⚡", "Punya $seeds · 10m / 2⚡"),
                                    highlight = seeds > 0,
                                    enabled = seeds > 0 && state.stamina >= 2,
                                    onClick = cb.onPlantCrop
                                )
                            }
                            g.growthTicks >= reqTicks -> ui.actionTile(
                                iconAsset = "runtime/ui/ic_harvest_24.png",
                                title = L10n.t("Harvest ×$yieldQty!", "Panen ×$yieldQty!"),
                                subtitle = L10n.t("Ripe! 10m / 2⚡", "Matang! 10m / 2⚡"),
                                highlight = true,
                                enabled = state.stamina >= 2,
                                onClick = cb.onHarvestPlot
                            )
                            !g.wateredToday -> ui.actionTile(
                                iconAsset = "runtime/ui/ic_water_can_24.png",
                                title = L10n.t("Water Plot", "Siram Kebun"),
                                subtitle = "${g.growthTicks}/$reqTicks · 10m / 2⚡",
                                highlight = true,
                                enabled = state.stamina >= 2,
                                onClick = cb.onWaterPlot
                            )
                            else -> ui.actionTile(
                                iconAsset = "runtime/ui/ic_check_24.png",
                                title = L10n.t("Watered (${g.growthTicks}/$reqTicks)", "Disiram (${g.growthTicks}/$reqTicks)"),
                                subtitle = L10n.t("Grows at dawn", "Tumbuh saat fajar"),
                                enabled = false,
                                onClick = {}
                            )
                        }
                    }
                    addView(ui.twoColumnRow(leftTile, rightTile, bottomMarginDp = 0))
                })
            }

            1 -> {
                // 3-Mode Garage Station: Cook (12 recipes, Lv.1–3) | Smelter (4 recipes, Lv.1–3) | Craft Gear (5 Blueprint + 7 Workbench Lv.1–3)
                val stoveLv = GameRules.facilityLevel(state, FacilityId.CAMP_STOVE)
                val smelterLv = GameRules.facilityLevel(state, FacilityId.SMELTER)
                val benchLv = GameRules.facilityLevel(state, FacilityId.WORKBENCH)
                root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
                    addView(
                        ui.segmentedTabs(
                            labels = listOf(
                                L10n.t("Cook", "Masak") + if (stoveLv > 0) " Lv.$stoveLv" else "",
                                L10n.t("Smelter", "Tungku") + if (smelterLv > 0) " Lv.$smelterLv" else "",
                                L10n.t("Craft Gear", "Craft Alat") + if (benchLv > 0) " Lv.$benchLv" else ""
                            ),
                            selectedIndex = areaUi.garageCookCraftMode.coerceIn(0, 2)
                        ) { m -> cb.onUpdateAreaUi(areaUi.copy(garageCookCraftMode = m)) }
                    )

                    when (areaUi.garageCookCraftMode.coerceIn(0, 2)) {
                        0 -> buildCookStation(context, ui, state, areaUi, stoveLv, benchLv, cb, this)
                        1 -> buildSmelterStation(context, ui, state, areaUi, smelterLv, cb, this)
                        else -> buildCraftStation(context, ui, state, areaUi, benchLv, cb, this)
                    }
                })
            }

            else -> {
                // Static 2×4 Build & Upgrade Grid (ZERO Horizontal Slide! All 8 Garage Buildings visible at once!)
                val selected = areaUi.selectedBuildFacility.takeIf { it in garageFacilities } ?: FacilityId.GARDEN_BED
                root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
                    for (rowIdx in 0 until 2) {
                        val row = LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            isBaselineAligned = false
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply { bottomMargin = if (rowIdx == 0) ui.dp(4) else ui.dp(6) }
                        }
                        for (colIdx in 0 until 4) {
                            val fac = garageFacilities[rowIdx * 4 + colIdx]
                            val lv = GameRules.facilityLevel(state, fac)
                            val isSel = fac == selected
                            val isMax = lv >= fac.maxLevel
                            val ready = GameRules.canBuildOrUpgradeFacility(state, fac)
                            val statusTxt = when {
                                isMax -> "MAX ✓"
                                ready && lv == 0 -> "★ Lv.1"
                                ready -> "★ Lv.${lv + 1}"
                                lv == 0 -> "Lv.0"
                                else -> "Lv.$lv/${fac.maxLevel}"
                            }
                            val statusCol = when {
                                isMax -> ui.recovery
                                ready -> ui.amber
                                lv > 0 -> ui.recovery
                                else -> ui.disabledText
                            }
                            val tile = LinearLayout(context).apply {
                                orientation = LinearLayout.VERTICAL
                                gravity = Gravity.CENTER
                                isClickable = true
                                isFocusable = true
                                minimumHeight = ui.dp(58)
                                contentDescription = "Select building ${fac.displayName} Lv.$lv"
                                background = ui.pixelSubCardDrawable(selected = isSel, withRipple = true)
                                setPadding(ui.dp(3), ui.dp(5), ui.dp(3), ui.dp(5))
                                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                                    if (colIdx > 0) marginStart = ui.dp(4)
                                }
                                addView(ui.pixelIcon(fac.propAsset, 24).apply {
                                    alpha = if (lv > 0 || ready) 1f else 0.55f
                                    (layoutParams as LinearLayout.LayoutParams).bottomMargin = ui.dp(2)
                                })
                                addView(TextView(context).apply {
                                    text = shortFacilityTag(fac)
                                    gravity = Gravity.CENTER
                                    setTextColor(if (isSel) ui.amber else ui.paper)
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                                    ui.applyFont(this, bold = isSel || lv > 0)
                                    maxLines = 1
                                    ellipsize = TextUtils.TruncateAt.END
                                })
                                addView(TextView(context).apply {
                                    text = statusTxt
                                    gravity = Gravity.CENTER
                                    setTextColor(statusCol)
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                                    ui.applyFont(this, bold = ready || isMax)
                                    maxLines = 1
                                })
                                setOnClickListener {
                                    ui.haptic(it)
                                    cb.onUpdateAreaUi(areaUi.copy(selectedBuildFacility = fac))
                                }
                            }
                            row.addView(tile)
                        }
                        addView(row)
                    }

                    // Selected Building Detail & Upgrade Card
                    val curLv = GameRules.facilityLevel(state, selected)
                    val spec = GameRules.nextUpgradeSpec(state, selected)
                    val isMax = spec == null
                    val readyNow = GameRules.canBuildOrUpgradeFacility(state, selected)
                    val lvBadgeText = if (curLv == 0) L10n.t("Not Built", "Belum Ada") else if (isMax) "MAX Lv.$curLv" else "Lv.$curLv / ${selected.maxLevel}"

                    addView(ui.subCard(ui.deepSlot, if (readyNow) ui.amber else if (isMax) ui.recovery else ui.borderDim, paddingH = 9, paddingV = 7, bottomMarginDp = 0).apply {
                        // Header row: Prop icon + Name + Level Badge
                        addView(LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply { bottomMargin = ui.dp(4) }
                            addView(ui.pixelIcon(selected.propAsset, 28).apply {
                                (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(7)
                            })
                            addView(LinearLayout(context).apply {
                                orientation = LinearLayout.VERTICAL
                                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                                    marginEnd = ui.dp(6)
                                }
                                addView(TextView(context).apply {
                                    text = L10n.facilityName(selected)
                                    setTextColor(if (isMax) ui.recovery else ui.amber)
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                                    ui.applyFont(this, bold = true)
                                    maxLines = 1
                                    ellipsize = TextUtils.TruncateAt.END
                                })
                                val durText = if (spec != null) {
                                    val mins = if (curLv == 0) GameRules.buildDurationMinutes(state, selected) else GameRules.upgradeDurationMinutes(state, spec.minutes)
                                    L10n.t("Next: Lv.${spec.targetLevel} · ${mins}m", "Berikutnya: Lv.${spec.targetLevel} · ${mins}m")
                                } else {
                                    L10n.t("Fully upgraded at Mercer Garage", "Sudah maksimal di Mercer Garage")
                                }
                                addView(TextView(context).apply {
                                    text = durText
                                    setTextColor(ui.recovery)
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                                    ui.applyFont(this, bold = false)
                                    maxLines = 1
                                })
                            })
                            addView(ui.pillBadge(lvBadgeText, ui.deepSlot, if (isMax) ui.recovery else ui.amber))
                        })

                        val desc = if (spec != null) {
                            if (L10n.isId()) spec.summaryId else spec.summaryEn
                        } else {
                            L10n.facilityEffect(selected)
                        }
                        addView(ui.smallText(desc, ui.paper))

                        if (isMax) {
                            addView(ui.iconTextRow("runtime/ui/ic_check_24.png", L10n.t("MAX Level Reached!", "Sudah Level Maksimal!"), ui.recovery, bold = true))
                        } else {
                            // Live Materials + Cash chip strip
                            val matScroll = HorizontalScrollView(context).apply {
                                isHorizontalScrollBarEnabled = false
                                layoutParams = LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT,
                                    LinearLayout.LayoutParams.WRAP_CONTENT
                                ).apply { bottomMargin = ui.dp(5) }
                            }
                            val matRow = LinearLayout(context).apply {
                                orientation = LinearLayout.HORIZONTAL
                                gravity = Gravity.CENTER_VERTICAL
                            }
                            for ((mat, req) in spec!!.materials) {
                                val have = GameRules.totalOwnedStock(state, mat)
                                matRow.addView(buildIngredientChip(context, ui, mat.iconAsset, "${L10n.itemShortTag(mat)} $have/$req", have >= req))
                            }
                            val effCash = GameRules.effectiveBuildCashCost(state, spec.cashCost)
                            val cashOk = state.cash >= effCash
                            matRow.addView(buildIngredientChip(context, ui, "runtime/ui/ic_cash_24.png", "$${state.cash}/$$effCash", cashOk))
                            matScroll.addView(matRow)
                            addView(matScroll)

                            if (curLv == 0) {
                                val dur = GameRules.buildDurationMinutes(state, selected)
                                val directOk = isFacilityDirectlyBuildable(state, selected)
                                val unloadOk = GameRules.canBuildFacilityAfterUnload(state, selected)
                                val needsBench = (selected == FacilityId.IRRIGATION_PUMP || selected == FacilityId.SOLAR_LAMP) &&
                                    FacilityId.WORKBENCH !in state.facilities
                                val btnText = when {
                                    needsBench -> L10n.t("Requires Workbench first", "Butuh Meja Kerja dulu")
                                    directOk -> L10n.t("Build Lv.1 · ${dur}m ($$effCash)", "Bangun Lv.1 · ${dur}m ($$effCash)")
                                    unloadOk -> L10n.t("Unload & Build Lv.1 · ${dur}m", "Simpan & Bangun · ${dur}m")
                                    else -> L10n.t("Missing materials or cash", "Bahan atau uang belum cukup")
                                }
                                addView(ui.primaryButton(btnText, enabled = directOk || unloadOk, compact = true) {
                                    if (directOk) cb.onBuildFacility(selected, false) else cb.onUnloadAndBuildFacility(selected, false)
                                }.apply { contentDescription = "Confirm Build Or Upgrade" })
                            } else {
                                val dur = GameRules.upgradeDurationMinutes(state, spec.minutes)
                                val btnText = if (readyNow) {
                                    L10n.t("Upgrade → Lv.${spec.targetLevel} · ${dur}m ($$effCash)", "Upgrade → Lv.${spec.targetLevel} · ${dur}m ($$effCash)")
                                } else {
                                    L10n.t("Need materials for Lv.${spec.targetLevel}", "Bahan Upgrade Lv.${spec.targetLevel} kurang")
                                }
                                addView(ui.primaryButton(btnText, enabled = readyNow, compact = true) {
                                    cb.onUpgradeFacility(selected)
                                }.apply { contentDescription = "Confirm Build Or Upgrade" })
                            }
                        }
                    })
                })
            }
        }
    }

    private fun buildCookStation(
        context: Context,
        ui: UiKit,
        state: GameState,
        areaUi: AreaUiState,
        stoveLv: Int,
        benchLv: Int,
        cb: Callbacks,
        container: LinearLayout
    ) {
        val recipes = CookRecipeId.entries.filter { !it.isCoastal }
        val selected = areaUi.selectedCookRecipe.takeIf { !it.isCoastal } ?: CookRecipeId.CAMP_STEW
        // Static 4×3 Recipe Grid (all 12 Valley food, fish, meat, berry drinks & gauze visible with zero horizontal slide!)
        var idx = 0
        while (idx < recipes.size) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                isBaselineAligned = false
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = if (idx + 4 < recipes.size) ui.dp(4) else ui.dp(6) }
            }
            for (c in 0 until 4) {
                val r = recipes.getOrNull(idx + c)
                if (r != null) {
                    val isSel = r == selected
                    val lvOk = if (r.requiresStove) stoveLv >= r.requiredStoveLevel else (stoveLv > 0 || benchLv > 0)
                    val matsOk = r.ingredients.all { (item, qty) -> GameRules.totalOwnedStock(state, item) >= qty }
                    val ready = lvOk && matsOk
                    val tile = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        isClickable = true
                        isFocusable = true
                        minimumHeight = ui.dp(52)
                        contentDescription = "Select cook recipe ${r.outputItem.displayName}"
                        background = ui.pixelSubCardDrawable(selected = isSel, withRipple = true)
                        setPadding(ui.dp(3), ui.dp(4), ui.dp(3), ui.dp(4))
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                            if (c > 0) marginStart = ui.dp(3)
                        }
                        addView(ui.pixelIcon(r.outputItem.iconAsset, 22).apply {
                            alpha = if (lvOk) 1f else 0.5f
                            (layoutParams as LinearLayout.LayoutParams).bottomMargin = ui.dp(1)
                        })
                        addView(TextView(context).apply {
                            text = L10n.itemShortTag(r.outputItem)
                            gravity = Gravity.CENTER
                            setTextColor(if (isSel) ui.amber else if (lvOk) ui.paper else ui.disabledText)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                            ui.applyFont(this, bold = isSel || ready)
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        })
                        addView(TextView(context).apply {
                            text = when {
                                ready -> "✓"
                                !lvOk -> "Lv.${r.requiredStoveLevel}"
                                else -> "·"
                            }
                            gravity = Gravity.CENTER
                            setTextColor(when {
                                ready -> ui.recovery
                                !lvOk -> ui.amber
                                else -> ui.disabledText
                            })
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                            ui.applyFont(this, bold = ready || !lvOk)
                            maxLines = 1
                        })
                        setOnClickListener {
                            ui.haptic(it)
                            cb.onUpdateAreaUi(areaUi.copy(selectedCookRecipe = r))
                        }
                    }
                    row.addView(tile)
                } else {
                    row.addView(View(context).apply {
                        layoutParams = LinearLayout.LayoutParams(0, 1, 1f).apply { if (c > 0) marginStart = ui.dp(3) }
                    })
                }
            }
            container.addView(row)
            idx += 4
        }

        // Selected Cook Recipe Detail Card
        val stationOk = if (selected.requiresStove) stoveLv >= selected.requiredStoveLevel else (stoveLv > 0 || benchLv > 0)
        val matsOk = selected.ingredients.all { (item, qty) -> GameRules.totalOwnedStock(state, item) >= qty }
        val canCook = stationOk && matsOk
        val ownedOut = GameRules.totalOwnedStock(state, selected.outputItem)

        container.addView(ui.subCard(ui.deepSlot, if (canCook) ui.amber else ui.borderDim, paddingH = 9, paddingV = 7, bottomMarginDp = 0).apply {
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(5) }
                addView(ui.pixelIcon(selected.outputItem.iconAsset, 28).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(7)
                })
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = ui.dp(6)
                    }
                    addView(TextView(context).apply {
                        text = "${selected.outputQty}× ${L10n.itemName(selected.outputItem)}"
                        setTextColor(ui.amber)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                        ui.applyFont(this, bold = true)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    addView(TextView(context).apply {
                        text = ui.withStaminaIcons(cookEffectSummary(selected.outputItem), iconSizeDp = 11)
                        setTextColor(ui.recovery)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        ui.applyFont(this, bold = false)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                })
                addView(ui.pillBadge(L10n.t("Owned: $ownedOut", "Dimiliki: $ownedOut"), ui.deepSlot, ui.paper))
            })

            val ingScroll = HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(4) }
            }
            val ingRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            for ((ing, req) in selected.ingredients) {
                val have = GameRules.totalOwnedStock(state, ing)
                ingRow.addView(buildIngredientChip(context, ui, ing.iconAsset, "${L10n.itemShortTag(ing)} $have/$req", have >= req))
            }
            ingScroll.addView(ingRow)
            addView(ingScroll)

            if (!stationOk) {
                val targetFac = if (selected.requiresStove) FacilityId.CAMP_STOVE else FacilityId.WORKBENCH
                val reqMsg = if (stoveLv == 0) {
                    L10n.t("Build ${L10n.facilityName(targetFac)} first →", "Bangun ${L10n.facilityName(targetFac)} dulu →")
                } else {
                    L10n.t("Upgrade Stove to Lv.${selected.requiredStoveLevel} →", "Upgrade Kompor ke Lv.${selected.requiredStoveLevel} →")
                }
                addView(ui.secondaryButton(reqMsg, compact = true) {
                    cb.onUpdateAreaUi(areaUi.copy(garageSubTab = 2, selectedBuildFacility = targetFac))
                })
            } else {
                val verb = when {
                    selected == CookRecipeId.FIELD_BANDAGE -> L10n.t("Craft", "Buat")
                    selected.outputItem.isDrinkable -> L10n.t("Brew", "Seduh")
                    else -> L10n.t("Cook", "Masak")
                }
                val btnLabel = if (matsOk) "$verb ×${selected.outputQty} · ${selected.minutes}m"
                else L10n.t("Need more ingredients", "Bahan belum lengkap")
                addView(ui.primaryButton(btnLabel, enabled = matsOk, compact = true) {
                    cb.onCookRecipe(selected)
                }.apply { contentDescription = "Confirm Cook Recipe" })
            }
        })
    }

    private fun buildSmelterStation(
        context: Context,
        ui: UiKit,
        state: GameState,
        areaUi: AreaUiState,
        smelterLv: Int,
        cb: Callbacks,
        container: LinearLayout
    ) {
        val selected = areaUi.selectedSmeltRecipe
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            isBaselineAligned = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = ui.dp(6) }
        }
        SmeltRecipeId.entries.forEachIndexed { idx, r ->
            val isSel = r == selected
            val lvOk = smelterLv >= r.requiredSmelterLevel
            val matsOk = r.ingredients.all { (item, qty) -> GameRules.totalOwnedStock(state, item) >= qty }
            val ready = lvOk && matsOk
            val tile = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                minimumHeight = ui.dp(56)
                contentDescription = "Select smelt recipe ${r.outputItem.displayName}"
                background = ui.pixelSubCardDrawable(selected = isSel, withRipple = true)
                setPadding(ui.dp(3), ui.dp(5), ui.dp(3), ui.dp(5))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                    if (idx > 0) marginStart = ui.dp(4)
                }
                addView(ui.pixelIcon(r.outputItem.iconAsset, 24).apply {
                    alpha = if (lvOk) 1f else 0.5f
                    (layoutParams as LinearLayout.LayoutParams).bottomMargin = ui.dp(2)
                })
                addView(TextView(context).apply {
                    text = if (r == SmeltRecipeId.RECYCLE_SCRAP_IRON) L10n.t("Scrap→Iron", "Rongsok→Besi") else "${r.outputQty}× ${L10n.itemShortTag(r.outputItem)}"
                    gravity = Gravity.CENTER
                    setTextColor(if (isSel) ui.amber else if (lvOk) ui.paper else ui.disabledText)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                    ui.applyFont(this, bold = isSel || ready)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                addView(TextView(context).apply {
                    text = when {
                        ready -> "✓"
                        !lvOk -> "Lv.${r.requiredSmelterLevel}"
                        else -> "·"
                    }
                    gravity = Gravity.CENTER
                    setTextColor(if (ready) ui.recovery else if (!lvOk) ui.amber else ui.disabledText)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                    ui.applyFont(this, bold = ready || !lvOk)
                    maxLines = 1
                })
                setOnClickListener {
                    ui.haptic(it)
                    cb.onUpdateAreaUi(areaUi.copy(selectedSmeltRecipe = r))
                }
            }
            row.addView(tile)
        }
        container.addView(row)

        val lvOk = smelterLv >= selected.requiredSmelterLevel
        val matsOk = selected.ingredients.all { (item, qty) -> GameRules.totalOwnedStock(state, item) >= qty }
        val ownedOut = GameRules.totalOwnedStock(state, selected.outputItem)
        val effMins = if (smelterLv >= 2) ((selected.minutes * 7) / 10).coerceAtLeast(6) else selected.minutes

        container.addView(ui.subCard(ui.deepSlot, if (lvOk && matsOk) ui.amber else ui.borderDim, paddingH = 9, paddingV = 7, bottomMarginDp = 0).apply {
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = ui.dp(5)
                }
                addView(ui.pixelIcon(selected.outputItem.iconAsset, 28).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(7)
                })
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = ui.dp(6) }
                    addView(TextView(context).apply {
                        text = "${selected.outputQty}× ${L10n.itemName(selected.outputItem)}"
                        setTextColor(ui.amber)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                        ui.applyFont(this, bold = true)
                        maxLines = 1
                    })
                    val bonusTxt = when (smelterLv) {
                        2 -> L10n.t("Lv.2 Bonus: -30% time & 25% +1 yield", "Bonus Lv.2: -30% waktu & 25% +1 hasil")
                        3 -> L10n.t("Lv.3 Bonus: -30% time & 40% +1 yield!", "Bonus Lv.3: -30% waktu & 40% +1 hasil!")
                        else -> L10n.itemDescription(selected.outputItem)
                    }
                    addView(TextView(context).apply {
                        text = bonusTxt
                        setTextColor(ui.recovery)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                })
                addView(ui.pillBadge(L10n.t("Owned: $ownedOut", "Dimiliki: $ownedOut"), ui.deepSlot, ui.paper))
            })

            val ingScroll = HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = ui.dp(4)
                }
            }
            val ingRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            for ((ing, req) in selected.ingredients) {
                val have = GameRules.totalOwnedStock(state, ing)
                ingRow.addView(buildIngredientChip(context, ui, ing.iconAsset, "${L10n.itemShortTag(ing)} $have/$req", have >= req))
            }
            ingScroll.addView(ingRow)
            addView(ingScroll)

            if (!lvOk) {
                val msg = if (smelterLv == 0) L10n.t("Build Smelter Kiln first →", "Bangun Tungku Smelter dulu →")
                else L10n.t("Upgrade Smelter to Lv.${selected.requiredSmelterLevel} →", "Upgrade Tungku ke Lv.${selected.requiredSmelterLevel} →")
                addView(ui.secondaryButton(msg, compact = true) {
                    cb.onUpdateAreaUi(areaUi.copy(garageSubTab = 2, selectedBuildFacility = FacilityId.SMELTER))
                })
            } else {
                addView(ui.primaryButton(
                    if (matsOk) L10n.t("Smelt ×${selected.outputQty} · ${effMins}m", "Lebur ×${selected.outputQty} · ${effMins}m")
                    else L10n.t("Need more ore / sand / planks", "Bahan belum cukup"),
                    enabled = matsOk,
                    compact = true
                ) { cb.onSmeltRecipe(selected) }.apply { contentDescription = "Confirm Smelt Recipe" })
            }
        })
    }

    private fun buildCraftStation(
        context: Context,
        ui: UiKit,
        state: GameState,
        areaUi: AreaUiState,
        benchLv: Int,
        cb: Callbacks,
        container: LinearLayout
    ) {
        val hasBench = benchLv > 0
        // Unified 12-item 4×3 Static Grid: 5 Blueprint Tools + 7 Workbench Lv.1–3 Gear & Kits!
        data class CraftEntry(
            val bp: CraftToolRecipe? = null,
            val wb: WorkbenchGearRecipe? = null
        ) {
            val item: ItemId get() = bp?.tool ?: wb!!.outputItem
        }
        val entries = CraftToolRecipe.entries.map { CraftEntry(bp = it) } +
            WorkbenchGearRecipe.entries.filter { !it.isCoastal }.map { CraftEntry(wb = it) }

        val selWb = areaUi.selectedCraftWorkbench?.takeIf { !it.isCoastal }
        val selBp = areaUi.selectedCraftRecipe

        var idx = 0
        while (idx < entries.size) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                isBaselineAligned = false
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = if (idx + 4 < entries.size) ui.dp(4) else ui.dp(6) }
            }
            for (c in 0 until 4) {
                val e = entries.getOrNull(idx + c)
                if (e != null) {
                    val isSel = if (e.wb != null) selWb == e.wb else (selWb == null && selBp == e.bp)
                    val unlocked: Boolean
                    val holdsScroll: Boolean
                    val ready: Boolean
                    val iconPath: String
                    val badgeTxt: String
                    val badgeCol: Int
                    if (e.bp != null) {
                        val r = e.bp
                        unlocked = GameRules.hasBlueprintLearned(state, r.tool)
                        holdsScroll = !unlocked && GameRules.ownsBlueprintItem(state, r.blueprintItem)
                        ready = unlocked && hasBench && state.cash >= r.cashCost &&
                            r.materials.all { (item, qty) -> GameRules.totalOwnedStock(state, item) >= qty }
                        iconPath = if (holdsScroll) r.blueprintItem.iconAsset else r.tool.iconAsset
                        badgeTxt = when {
                            ready -> "✓"
                            holdsScroll -> "BP!"
                            !unlocked -> "🔒"
                            else -> "·"
                        }
                        badgeCol = when {
                            ready -> ui.recovery
                            holdsScroll -> ui.amber
                            else -> ui.disabledText
                        }
                    } else {
                        val w = e.wb!!
                        unlocked = benchLv >= w.requiredBenchLevel
                        holdsScroll = false
                        ready = unlocked && state.cash >= w.cashCost &&
                            w.materials.all { (item, qty) -> GameRules.totalOwnedStock(state, item) >= qty }
                        iconPath = w.outputItem.iconAsset
                        badgeTxt = when {
                            ready -> "✓"
                            !unlocked -> "Lv.${w.requiredBenchLevel}"
                            else -> "·"
                        }
                        badgeCol = when {
                            ready -> ui.recovery
                            !unlocked -> ui.amber
                            else -> ui.disabledText
                        }
                    }
                    val tile = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        isClickable = true
                        isFocusable = true
                        minimumHeight = ui.dp(52)
                        contentDescription = "Select craft recipe ${e.item.displayName}"
                        background = ui.pixelSubCardDrawable(selected = isSel, withRipple = true)
                        setPadding(ui.dp(3), ui.dp(4), ui.dp(3), ui.dp(4))
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                            if (c > 0) marginStart = ui.dp(3)
                        }
                        addView(ui.pixelIcon(iconPath, 22).apply {
                            alpha = if (unlocked || holdsScroll) 1f else 0.45f
                            (layoutParams as LinearLayout.LayoutParams).bottomMargin = ui.dp(1)
                        })
                        addView(TextView(context).apply {
                            text = L10n.itemShortTag(e.item)
                            gravity = Gravity.CENTER
                            setTextColor(if (isSel) ui.amber else if (unlocked) ui.paper else ui.disabledText)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                            ui.applyFont(this, bold = isSel || unlocked)
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        })
                        addView(TextView(context).apply {
                            text = badgeTxt
                            gravity = Gravity.CENTER
                            setTextColor(badgeCol)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                            ui.applyFont(this, bold = ready || holdsScroll || !unlocked)
                            maxLines = 1
                        })
                        setOnClickListener {
                            ui.haptic(it)
                            if (e.wb != null) {
                                cb.onUpdateAreaUi(areaUi.copy(selectedCraftWorkbench = e.wb))
                            } else {
                                cb.onUpdateAreaUi(areaUi.copy(selectedCraftRecipe = e.bp!!, selectedCraftWorkbench = null))
                            }
                        }
                    }
                    row.addView(tile)
                }
            }
            container.addView(row)
            idx += 4
        }

        // Detail Card: either Blueprint Tool OR Workbench Lv.1–3 Gear
        if (selWb != null) {
            val lvOk = benchLv >= selWb.requiredBenchLevel
            val matsOk = selWb.materials.all { (item, qty) -> GameRules.totalOwnedStock(state, item) >= qty }
            val cashOk = state.cash >= selWb.cashCost
            val canCraftNow = lvOk && matsOk && cashOk
            val ownedTotal = GameRules.totalOwnedStock(state, selWb.outputItem)
            val effMins = if (benchLv >= 3) ((selWb.minutes * 7) / 10).coerceAtLeast(10) else selWb.minutes

            container.addView(ui.subCard(ui.deepSlot, if (canCraftNow) ui.amber else ui.borderDim, paddingH = 9, paddingV = 7, bottomMarginDp = 0).apply {
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = ui.dp(4)
                    }
                    addView(ui.pixelIcon(selWb.outputItem.iconAsset, 28).apply {
                        alpha = if (lvOk) 1f else 0.65f
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(7)
                    })
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = ui.dp(6) }
                        addView(TextView(context).apply {
                            text = L10n.itemName(selWb.outputItem)
                            setTextColor(ui.amber)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                            ui.applyFont(this, bold = true)
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        })
                        val slotNote = selWb.outputItem.equipSlot?.let { "[${L10n.equipSlotLabel(it)}] · " } ?: ""
                        addView(TextView(context).apply {
                            text = "$slotNote${gearShortRole(selWb.outputItem)}"
                            setTextColor(ui.recovery)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        })
                    })
                    addView(ui.pillBadge(L10n.t("Owned: $ownedTotal", "Dimiliki: $ownedTotal"), ui.deepSlot, ui.paper))
                })

                val matScroll = HorizontalScrollView(context).apply {
                    isHorizontalScrollBarEnabled = false
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = ui.dp(4)
                    }
                }
                val matRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                for ((mat, req) in selWb.materials) {
                    val have = GameRules.totalOwnedStock(state, mat)
                    matRow.addView(buildIngredientChip(context, ui, mat.iconAsset, "${L10n.itemShortTag(mat)} $have/$req", have >= req))
                }
                matRow.addView(buildIngredientChip(context, ui, "runtime/ui/ic_cash_24.png", "$${state.cash}/$${selWb.cashCost}", cashOk))
                matScroll.addView(matRow)
                addView(matScroll)

                when {
                    !lvOk -> addView(ui.secondaryButton(
                        if (!hasBench) L10n.t("Build Workbench first →", "Bangun Meja Kerja dulu →")
                        else L10n.t("Upgrade Workbench to Lv.${selWb.requiredBenchLevel} →", "Upgrade Meja Kerja ke Lv.${selWb.requiredBenchLevel} →"),
                        compact = true
                    ) {
                        cb.onUpdateAreaUi(areaUi.copy(garageSubTab = 2, selectedBuildFacility = FacilityId.WORKBENCH))
                    })
                    !matsOk || !cashOk -> addView(ui.primaryButton(
                        L10n.t("Missing materials or cash", "Bahan atau uang belum cukup"),
                        enabled = false,
                        compact = true
                    ) {}.apply { contentDescription = "Confirm Craft Gear" })
                    else -> addView(ui.primaryButton(
                        "Craft ×1 · ${effMins}m ($${selWb.cashCost})",
                        enabled = true,
                        compact = true
                    ) { cb.onCraftWorkbenchGear(selWb) }.apply { contentDescription = "Confirm Craft Gear" })
                }
            })
        } else {
            val selected = selBp
            val learned = GameRules.hasBlueprintLearned(state, selected.tool)
            val holdsScroll = !learned && GameRules.ownsBlueprintItem(state, selected.blueprintItem)
            val matsOk = selected.materials.all { (item, qty) -> GameRules.totalOwnedStock(state, item) >= qty }
            val cashOk = state.cash >= selected.cashCost
            val canCraftNow = learned && hasBench && matsOk && cashOk
            val ownedTotal = GameRules.totalOwnedStock(state, selected.tool)

            container.addView(ui.subCard(ui.deepSlot, if (canCraftNow || holdsScroll) ui.amber else ui.borderDim, paddingH = 9, paddingV = 7, bottomMarginDp = 0).apply {
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = ui.dp(4) }
                    addView(ui.pixelIcon(selected.tool.iconAsset, 28).apply {
                        alpha = if (learned) 1f else 0.65f
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(7)
                    })
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginEnd = ui.dp(6)
                        }
                        addView(TextView(context).apply {
                            text = L10n.itemName(selected.tool)
                            setTextColor(ui.amber)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                            ui.applyFont(this, bold = true)
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        })
                        addView(TextView(context).apply {
                            val wt = GameClock.formatWeightHalfLb(selected.tool.weightHalfLb)
                            val sell = selected.tool.sellPrice?.let { " · ${L10n.t("Sell", "Jual")} $$it" }.orEmpty()
                            text = "$wt lb$sell · ${gearShortRole(selected.tool)}"
                            setTextColor(ui.recovery)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                            ui.applyFont(this, bold = false)
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        })
                    })
                    addView(ui.pillBadge(L10n.t("Owned: $ownedTotal", "Dimiliki: $ownedTotal"), ui.deepSlot, ui.paper))
                })

                if (!learned) {
                    val bpMsg = if (holdsScroll) {
                        L10n.t(
                            "Blueprint in Pack! Open Pack → tap 'Learn Blueprint' once to unlock unlimited crafting.",
                            "Blueprint sudah di Tas! Buka Tas → ketuk 'Pelajari Blueprint' sekali, lalu bebas craft seterusnya."
                        )
                    } else {
                        L10n.t(
                            "🔒 Needs 1× Blueprint: ${selected.blueprintItem.sourceHint}",
                            "🔒 Butuh 1× Blueprint: ${L10n.itemSource(selected.blueprintItem)}"
                        )
                    }
                    addView(ui.smallText(bpMsg, if (holdsScroll) ui.amber else ui.recovery, bold = holdsScroll))
                }

                val matScroll = HorizontalScrollView(context).apply {
                    isHorizontalScrollBarEnabled = false
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = ui.dp(4) }
                }
                val matRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                for ((mat, req) in selected.materials) {
                    val have = GameRules.totalOwnedStock(state, mat)
                    matRow.addView(buildIngredientChip(context, ui, mat.iconAsset, "${L10n.itemShortTag(mat)} $have/$req", have >= req))
                }
                matRow.addView(buildIngredientChip(context, ui, "runtime/ui/ic_cash_24.png", "$${state.cash}/$${selected.cashCost}", cashOk))
                matScroll.addView(matRow)
                addView(matScroll)

                when {
                    !hasBench -> addView(ui.secondaryButton(
                        L10n.t("Build Workbench first →", "Bangun Meja Kerja dulu →"),
                        compact = true
                    ) {
                        cb.onUpdateAreaUi(areaUi.copy(garageSubTab = 2, selectedBuildFacility = FacilityId.WORKBENCH))
                    })
                    !learned && holdsScroll -> addView(ui.primaryButton(
                        L10n.t("Learn Blueprint in Pack first", "Pelajari Blueprint di Tas dulu"),
                        enabled = true,
                        compact = true
                    ) { cb.onCraftTool(selected) }.apply { contentDescription = "Confirm Craft Gear" })
                    !learned -> addView(ui.secondaryButton(
                        L10n.t("🔒 Locked · Tap for Blueprint hint", "🔒 Terkunci · Ketuk info Blueprint"),
                        enabled = true,
                        compact = true
                    ) { cb.onCraftTool(selected) }.apply { contentDescription = "Confirm Craft Gear" })
                    !matsOk || !cashOk -> addView(ui.primaryButton(
                        L10n.t("Missing materials or cash", "Bahan atau uang belum cukup"),
                        enabled = false,
                        compact = true
                    ) {}.apply { contentDescription = "Confirm Craft Gear" })
                    else -> addView(ui.primaryButton(
                        "Craft ×1 · ${selected.minutes}m ($${selected.cashCost})",
                        enabled = true,
                        compact = true
                    ) { cb.onCraftTool(selected) }.apply { contentDescription = "Confirm Craft Gear" })
                }
            })
        }
    }

    private fun shortFacilityTag(fac: FacilityId): String = when (fac) {
        FacilityId.GARDEN_BED -> L10n.t("Garden", "Kebun")
        FacilityId.WORKBENCH -> L10n.t("Bench", "Meja")
        FacilityId.CAMP_STOVE -> L10n.t("Stove", "Kompor")
        FacilityId.SMELTER -> L10n.t("Smelter", "Tungku")
        FacilityId.STASH_SHELVES -> L10n.t("Shelves", "Rak")
        FacilityId.IRRIGATION_PUMP -> L10n.t("Pump", "Pompa")
        FacilityId.RAIN_BARREL -> L10n.t("Barrel", "Tong")
        FacilityId.SOLAR_LAMP -> L10n.t("Solar", "Lampu")
        else -> L10n.facilityName(fac)
    }

    private fun buildIngredientChip(
        context: Context,
        ui: UiKit,
        iconAsset: String,
        label: String,
        satisfied: Boolean
    ): View = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = ui.pixelPillDrawable(if (satisfied) UiKit.PillStyle.GREEN else UiKit.PillStyle.ALERT)
        setPadding(ui.dp(7), ui.dp(3), ui.dp(7), ui.dp(3))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = ui.dp(4) }
        addView(ui.pixelIcon(iconAsset, 14).apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(4)
        })
        addView(TextView(context).apply {
            text = if (satisfied) "$label ✓" else label
            setTextColor(ui.paper)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            ui.applyFont(this, bold = true)
            maxLines = 1
        })
    }

    private fun cookEffectSummary(item: ItemId): String {
        val parts = buildList {
            if (item.hungerRestore > 0) add("+${item.hungerRestore}% ${L10n.t("Hung", "Lapar")}")
            if (item.waterRestore > 0) add("+${item.waterRestore}% ${L10n.t("Water", "Air")}")
            if (item.staminaRestore > 0) add("+${item.staminaRestore}⚡")
            if (item.healthRestore > 0) add("+${item.healthRestore}HP")
            if (item.curesSoaked) add(L10n.t("Cures Soaked", "Sembuh Basah"))
            if (item.curesBruised && !item.curesSoaked) add(L10n.t("Cures Bruised", "Sembuh Bruised"))
            if (item.returnsEmptyBottle) add(L10n.t("Keeps Bottle", "Botol Kembali"))
            item.sellPrice?.let { add("$$it") }
        }
        return if (parts.isNotEmpty()) parts.joinToString(" · ") else L10n.itemDescription(item)
    }

    private fun gearShortRole(tool: ItemId): String = when (tool) {
        ItemId.FISHING_ROD -> L10n.t("Fish at Rail & Dam", "Mancing Rail & Bendungan")
        ItemId.SNARE_TRAP -> L10n.t("Passive Woods wildlife trap", "Jerat satwa pasif Hutan")
        ItemId.RAINCOAT -> L10n.t("Immune to Soaked", "Kebal Basah/Hujan")
        ItemId.IRON_AXE -> L10n.t("-2⚡ & +1 Planks", "-2⚡ & +1 Papan")
        ItemId.LANTERN -> L10n.t("+1 Dam salvage", "+1 Salvage Bendungan")
        ItemId.HUNTING_BOW -> L10n.t("Hunt Deer & Boar in Woods", "Berburu Rusa & Babi di Hutan")
        ItemId.LEATHER_FIELD_PACK, ItemId.EXPEDITION_PACK -> L10n.t(
            "${tool.backpackBaseSlots} slots · ${GameClock.formatWeightHalfLb(tool.backpackBaseWeightHalfLb)} lb capacity",
            "${tool.backpackBaseSlots} kotak · beban ${GameClock.formatWeightHalfLb(tool.backpackBaseWeightHalfLb)} lb"
        )
        ItemId.WOODEN_HAND_CART, ItemId.IRON_CARGO_CART -> L10n.t(
            "+${GameClock.formatWeightHalfLb(tool.rideWeightHalfLbBonus)} lb & +${tool.rideSlotsBonus} slots (Ride)",
            "+${GameClock.formatWeightHalfLb(tool.rideWeightHalfLbBonus)} lb & +${tool.rideSlotsBonus} kotak (Ride)"
        )
        ItemId.LEATHER_HUNTER_VEST -> L10n.t("-50% Boar & combat dmg", "-50% damage Babi & konflik")
        ItemId.FIRST_AID_KIT -> L10n.t(
            "+${tool.healthRestore} HP · +${tool.staminaRestore}⚡ · Cures all",
            "+${tool.healthRestore} HP · +${tool.staminaRestore}⚡ · Sembuh total"
        )
        ItemId.CRAB_POT -> L10n.t("Passive Saltmarsh crab trap", "Bubu kepiting pasif Rawa Garam")
        ItemId.CLAM_RAKE -> L10n.t("+1 Clams & Pearl luck (Hand)", "+1 Kerang & hoki Mutiara (Tangan)")
        ItemId.SALVAGE_WRENCH -> L10n.t("-2⚡ & +Brass at Wreck (Hand)", "-2⚡ & +Kuningan di Kapal (Tangan)")
        ItemId.STORM_PARKA -> L10n.t("Rainproof & -50% hazard dmg (Body)", "Kebal hujan & -50% luka bahaya (Badan)")
        ItemId.SEAFARER_PACK -> L10n.t(
            "${tool.backpackBaseSlots} slots · ${GameClock.formatWeightHalfLb(tool.backpackBaseWeightHalfLb)} lb (Pack)",
            "${tool.backpackBaseSlots} kotak · ${GameClock.formatWeightHalfLb(tool.backpackBaseWeightHalfLb)} lb (Ransel)"
        )
        ItemId.MOTOR_SKIFF -> L10n.t(
            "-35% coast travel · +20 lb & +6 slots (Ride)",
            "-35% jalan pesisir · +20 lb & +6 kotak (Angkut)"
        )
        ItemId.BRASS_COMPASS -> L10n.t("Tide forecast + rare coast luck", "Ramalan pasang + hoki pesisir")
        else -> ""
    }

    // ==================== 2. BELL'S MARKET ====================
    private fun buildMarketDock(
        context: Context,
        ui: UiKit,
        state: GameState,
        areaUi: AreaUiState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        val staffed = GameRules.isMarketStaffed(state)
        val jobReady = state.dailyJobCompletedDay != state.day &&
            (state.pack[GameRules.dailyJobForDay(state.worldSeed, state.day).item] ?: 0) >= GameRules.dailyJobForDay(state.worldSeed, state.day).qty
        root.addView(
            ui.segmentedTabs(
                labels = listOf(
                    L10n.t("Buy & Aid", "Beli & Medis"),
                    L10n.t("Sell", "Jual"),
                    L10n.t("Jobs/Bridge", "Kontrak") + if (jobReady) " ★" else ""
                ),
                selectedIndex = areaUi.marketSubTab.coerceIn(0, 2)
            ) { idx -> cb.onUpdateAreaUi(areaUi.copy(marketSubTab = idx)) }
        )

        when (areaUi.marketSubTab) {
            0 -> {
                root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
                    if (!staffed) {
                        addView(ui.smallText(GameRules.marketChalkboardText(state), ui.alert, bold = true))
                    }
                    val buyRow1 = listOf(ItemId.SEED_PACKET, ItemId.RATION, ItemId.CLEAN_WATER_BOTTLE).map { item ->
                        val p = GameRules.effectiveMarketBuyPrice(state, item)
                        val ok = staffed && state.cash >= p && GameRules.canFitInPack(state, item, 1)
                        val sub = if (item == ItemId.CLEAN_WATER_BOTTLE) "$$p · +${item.waterRestore}%" else "$$p"
                        ui.compactGridTile(item.iconAsset, L10n.itemShortTag(item), sub, enabled = ok) { cb.onBuyMarket(item, 1) }
                    }
                    addView(ui.threeColumnRow(buyRow1, bottomMarginDp = 5))

                    val bandagePrice = GameRules.effectiveMarketBuyPrice(state, ItemId.BANDAGE)
                    val bearingPrice = GameRules.effectiveMarketBuyPrice(state, ItemId.PUMP_BEARING)
                    val bandageOk = staffed && state.cash >= bandagePrice && GameRules.canFitInPack(state, ItemId.BANDAGE, 1)
                    val bearingOk = staffed && state.cash >= bearingPrice && GameRules.canFitInPack(state, ItemId.PUMP_BEARING, 1)
                    val freeAid = "mae.free_aid_available" in state.flags
                    val aidPrice = if (freeAid) 0 else GameRules.effectiveMarketBuyPrice(state, ItemId.FIRST_AID_KIT)
                    val aidOk = staffed && state.cash >= aidPrice && GameRules.canFitInPack(state, ItemId.FIRST_AID_KIT, 1)

                    val buyRow2 = listOf(
                        ui.compactGridTile(ItemId.BANDAGE.iconAsset, L10n.itemShortTag(ItemId.BANDAGE), "$$bandagePrice · +${ItemId.BANDAGE.healthRestore}HP", enabled = bandageOk) { cb.onBuyMarket(ItemId.BANDAGE, 1) },
                        ui.compactGridTile(ItemId.PUMP_BEARING.iconAsset, "Bearing", "$$bearingPrice", enabled = bearingOk) { cb.onBuyMarket(ItemId.PUMP_BEARING, 1) },
                        ui.compactGridTile(
                            ItemId.FIRST_AID_KIT.iconAsset,
                            L10n.itemShortTag(ItemId.FIRST_AID_KIT),
                            if (freeAid) "FREE · +${ItemId.FIRST_AID_KIT.healthRestore}HP" else "$$aidPrice · +${ItemId.FIRST_AID_KIT.healthRestore}HP",
                            highlight = freeAid && aidOk,
                            enabled = aidOk
                        ) { cb.onFirstAid() }
                    )
                    addView(ui.threeColumnRow(buyRow2, bottomMarginDp = 5))

                    val bottlePrice = GameRules.effectiveMarketBuyPrice(state, ItemId.EMPTY_GLASS_BOTTLE)
                    val bottleOk = staffed && state.cash >= bottlePrice && GameRules.canFitInPack(state, ItemId.EMPTY_GLASS_BOTTLE, 1)
                    val barterOk = staffed && GameRules.canExchangeProduceForRation(state)
                    val bottleTile = ui.compactGridTile(ItemId.EMPTY_GLASS_BOTTLE.iconAsset, L10n.itemShortTag(ItemId.EMPTY_GLASS_BOTTLE), "$$bottlePrice", enabled = bottleOk) { cb.onBuyMarket(ItemId.EMPTY_GLASS_BOTTLE, 1) }
                    val barterTile = ui.compactGridTile(
                        ItemId.RATION.iconAsset,
                        L10n.t("Barter ($4↔$4)", "Tukar ($4↔$4)"),
                        L10n.t("1 Tom→Rat", "1 Tom→Rans"),
                        highlight = barterOk,
                        enabled = barterOk
                    ) { cb.onExchangeProduce() }
                    addView(ui.twoColumnRow(bottleTile, barterTile, bottomMarginDp = 0))
                })
            }

            1 -> {
                root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
                    addView(ui.smallText(if (staffed) L10n.t("Sell from Pack (Counter 100%) — tap item to sell 1 or all", "Jual dari Tas (Kasir 100%) — pilih item lalu jual 1 / semua") else L10n.t("Drop Box 24/7 (85% rate — visit 8 AM–6 PM for 100%!)", "Kotak Drop 24 Jam (85% — datang 08:00–18:00 untuk 100%!)"), if (staffed) ui.recovery else ui.amber))
                    // Exclude unlearned blueprints from quick Market Sell so players never accidentally sell one before learning!
                    val sellables = ItemId.entries.filter {
                        it.sellPrice != null && (state.pack[it] ?: 0) > 0 && !GameRules.isUnlearnedBlueprint(state, it)
                    }
                    if (sellables.isEmpty()) {
                        addView(ui.bodyText(L10n.t("Carry Pine Planks, Rusty Scrap, Quarry Slate, Valley Tomatoes, River Catfish, Wild Yarrow, Gear, or Dam parts in your Pack to sell.", "Bawa Papan Pinus, Besi Rongsok, Batu Slate, Tomat, Lele Sungai, Yarrow, Alat, atau komponen di Tas untuk dijual."), ui.paper, sizeSp = 13f))
                    } else {
                        val selectedSell = areaUi.selectedSellItem?.takeIf { it in sellables } ?: sellables.first()
                        var i = 0
                        while (i < sellables.size) {
                            val chunk = sellables.subList(i, minOf(i + 3, sellables.size))
                            val tiles = chunk.map { item ->
                                val qty = state.pack[item] ?: 0
                                val p1 = GameRules.effectiveMarketSellTotal(state, item, 1)
                                val isSel = item == selectedSell
                                ui.compactGridTile(item.iconAsset, "${L10n.itemShortTag(item)} ×$qty", "$$p1/ea", highlight = isSel) {
                                    cb.onUpdateAreaUi(areaUi.copy(selectedSellItem = item))
                                }
                            }
                            addView(ui.threeColumnRow(tiles, bottomMarginDp = 4))
                            i += 3
                        }

                        // Compact Sell 1 / Sell All action bar for selected item (prevents accidental stack dump!)
                        val selQty = state.pack[selectedSell] ?: 0
                        val sell1Total = GameRules.effectiveMarketSellTotal(state, selectedSell, 1)
                        val sellAllTotal = GameRules.effectiveMarketSellTotal(state, selectedSell, selQty)
                        if (selQty > 0 && sell1Total > 0) {
                            addView(ui.subCard(ui.deepSlot, ui.amber, paddingH = 8, paddingV = 6, bottomMarginDp = 0).apply {
                                val rateTag = if (staffed) "100%" else "85%"
                                addView(
                                    ui.iconTextRow(
                                        selectedSell.iconAsset,
                                        "${L10n.itemName(selectedSell)} (×$selQty · $$sell1Total/ea · $rateTag)",
                                        ui.amber,
                                        bold = true,
                                        iconSizeDp = 20,
                                        textSizeSp = 13f
                                    )
                                )
                                val sellOneBtn = ui.primaryButton(
                                    L10n.t("Sell 1 (+$$sell1Total)", "Jual 1 (+$$sell1Total)"),
                                    compact = true
                                ) { cb.onSellMarket(selectedSell, 1) }
                                if (selQty > 1) {
                                    val sellAllBtn = ui.secondaryButton(
                                        L10n.t("Sell All ×$selQty (+$$sellAllTotal)", "Jual Semua ×$selQty (+$$sellAllTotal)"),
                                        compact = true
                                    ) { cb.onSellMarket(selectedSell, selQty) }
                                    addView(ui.twoColumnRow(sellOneBtn, sellAllBtn, bottomMarginDp = 0))
                                } else {
                                    addView(sellOneBtn)
                                }
                            })
                        }
                    }
                })
            }

            else -> {
                root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
                    // 1. Daily Contract Job (always fresh!)
                    val job = GameRules.dailyJobForDay(state.worldSeed, state.day)
                    val jobPay = GameRules.effectiveDailyJobReward(state, job)
                    val doneToday = state.dailyJobCompletedDay == state.day
                    val have = state.pack[job.item] ?: 0
                    val jobTitle = if (L10n.isId()) job.titleId else job.titleEn
                    addView(ui.subCard(ui.deepSlot, if (!doneToday && have >= job.qty) ui.recovery else ui.borderDim, paddingH = 8, paddingV = 6, bottomMarginDp = 5).apply {
                        addView(ui.iconTextRow(job.item.iconAsset, "${L10n.t("Daily Job", "Kontrak Harian")}: $jobTitle ($$jobPay)", ui.amber, bold = true))
                        if (doneToday) {
                            addView(ui.smallText(L10n.t("Completed today! New contract tomorrow.", "Selesai hari ini! Kontrak baru besok."), ui.recovery))
                        } else {
                            addView(
                                ui.primaryButton(
                                    L10n.t("Deliver ${job.qty}× ${L10n.itemShortTag(job.item)} ($have/${job.qty}) → +$$jobPay", "Serahkan ${job.qty}× ${L10n.itemShortTag(job.item)} ($have/${job.qty}) → +$$jobPay"),
                                    enabled = have >= job.qty,
                                    compact = true
                                ) { cb.onCompleteDailyJob() }
                            )
                        }
                    })

                    // 2. Market Run event (if active)
                    if (GameRules.isMarketRunActive(state) && !GameRules.isEventCompletedToday(state, EventId.MARKET_RUN)) {
                        val lum = state.pack[ItemId.LUMBER] ?: 0
                        addView(
                            ui.twoColumnRow(
                                ui.secondaryButton(L10n.t("Accept Run", "Terima Run"), enabled = state.marketRunAcceptedDay != state.day, compact = true) { cb.onAcceptMarketRun() },
                                ui.primaryButton("3 ${L10n.itemShortTag(ItemId.LUMBER)} ($lum/3) → $12", enabled = lum >= 3, compact = true) { cb.onDeliverMarketRun() },
                                bottomMarginDp = 5
                            )
                        )
                    }

                    // 3. County Footbridge / Supply Order
                    if (!GameRules.isBridgeOpen(state)) {
                        val unlocked = GameRules.isPumpRepaired(state) && state.harvestCount >= 1
                        addView(ui.smallText(
                            if (unlocked) "Footbridge: L ${state.footbridgeLumber}/16 · S ${state.footbridgeStone}/10 · Sc ${state.footbridgeScrap}/8 · $${state.footbridgeCash}/$45"
                            else L10n.t("Footbridge unlocks after Pump Repair & 1st Crop Harvest.", "Jembatan terbuka setelah Pompa & Panen Pertama."),
                            ui.paper
                        ))
                        if (unlocked) {
                            if (GameRules.isFootbridgeReadyToBuild(state)) {
                                addView(ui.primaryButton(L10n.t("Complete Footbridge · 120m", "Selesaikan Jembatan · 120m"), compact = true) { cb.onCompleteFootbridge() })
                            } else {
                                addView(ui.primaryButton(L10n.t("Contribute Pack & Cash", "Setor Bahan & Uang"), compact = true) { cb.onContributeFootbridge() })
                            }
                        }
                    } else {
                        val req = GameRules.supplyOrderMaterial(state.day)
                        val qty = state.pack[req] ?: 0
                        val choice = when {
                            !state.supplyOrder.claimedGarageSign -> SupplyRewardChoice.GARAGE_SIGN
                            !state.supplyOrder.claimedResidentStory -> SupplyRewardChoice.RESIDENT_STORY
                            else -> SupplyRewardChoice.CASH_PAYOUT
                        }
                        val rewardLbl = when (choice) {
                            SupplyRewardChoice.GARAGE_SIGN -> L10n.t("Garage Sign", "Papan Garasi")
                            SupplyRewardChoice.RESIDENT_STORY -> L10n.t("Valley Story", "Kisah Lembah")
                            SupplyRewardChoice.CASH_PAYOUT -> "$18"
                        }
                        addView(
                            ui.primaryButton(
                                "${L10n.t("Supply Order", "Order")}: 6 ${L10n.itemShortTag(req)} ($qty/6) → $rewardLbl",
                                enabled = qty >= 6,
                                compact = true
                            ) { cb.onCompleteSupplyOrder(choice) }
                        )
                    }
                })
            }
        }
    }

    // ==================== 3. SLATE RUN QUARRY ====================
    private fun buildQuarryDock(ui: UiKit, state: GameState, cb: Callbacks, root: LinearLayout) {
        val cost = GameRules.mineStaminaCost(state)
        val curW = GameRules.packWeightHalfLb(state)
        val capW = GameRules.packLimitHalfLb(state)

        root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
            if (state.cartLoanActiveDay == state.day) {
                addView(ui.primaryButton(L10n.t("Return Eli's Borrowed Cart (Free)", "Kembalikan Gerobak Eli (Gratis)"), compact = true) { cb.onReturnCart() })
                addView(ui.spacer(4))
            }
            addView(ui.iconTextRow("runtime/ui/ic_mine_24.png", L10n.t("Mine / Gather · 30m / $cost⚡", "Tambang · 30m / $cost⚡"), ui.amber, bold = true))
            val hasHatchet = GameRules.hasTool(state, ItemId.IRON_AXE)
            fun mineTile(mat: ItemId): View {
                val qty = if (mat == ItemId.LUMBER && hasHatchet) 3 else 2
                val fits = GameRules.canFitInPack(state, mat, 2)
                val ok = fits && state.stamina >= cost
                val extra = if (mat == ItemId.IRON_ORE) " · Smelt" else ""
                return ui.actionTile(
                    iconAsset = mat.iconAsset,
                    title = "${L10n.itemShortTag(mat)} ×$qty",
                    subtitle = "+${GameClock.formatWeightHalfLb(mat.weightHalfLb * qty)}lb$extra",
                    highlight = ok,
                    enabled = ok
                ) { cb.onMineQuarry(mat) }
            }
            addView(ui.twoColumnRow(mineTile(ItemId.LUMBER), mineTile(ItemId.SCRAP), bottomMarginDp = 5))
            addView(ui.twoColumnRow(mineTile(ItemId.STONE), mineTile(ItemId.IRON_ORE), bottomMarginDp = 4))
            if (!hasHatchet && GameRules.hasToolInStash(state, ItemId.IRON_AXE)) {
                addView(ui.smallText(L10n.t("Tip: Forged Hatchet is in Garage Stash — pack it for -2⚡ & +1 Pine Planks!", "Info: Kapak Tempa ada di Gudang — bawa di Tas untuk hemat -2⚡ & +1 Papan!"), ui.amber))
            }
            addView(ui.smallText("${L10n.t("Pack", "Tas")}: ${GameClock.formatWeightHalfLb(curW)}/${GameClock.formatWeightHalfLb(capW)} lb · ${L10n.t("Slots", "Kotak")} ${GameRules.packSlotsUsed(state)}/${GameRules.packSlotLimit(state)}", ui.recovery))
        })
    }

    // ==================== 4. LOWWATER RAIL YARD ====================
    private fun buildRailYardDock(
        ui: UiKit,
        state: GameState,
        areaUi: AreaUiState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        root.addView(
            ui.segmentedTabs(
                labels = listOf(
                    L10n.t("Salvage Crates", "Cari Loot"),
                    L10n.t("Dock Fishing", "Memancing")
                ),
                selectedIndex = areaUi.railSubTab.coerceIn(0, 1)
            ) { idx -> cb.onUpdateAreaUi(areaUi.copy(railSubTab = idx)) }
        )

        if (areaUi.railSubTab == 0) {
            val cost = GameRules.searchStaminaCost(state)
            val lowWater = GameRules.isLowWaterOpen(state)
            val insight = state.skills[SkillId.INSIGHT] ?: 1

            root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
                // Blue Boxcar action
                val boxLoot = state.boxcarRemainingItems.isNotEmpty()
                val boxTile = when {
                    boxLoot -> ui.actionTile(ItemId.PUMP_BEARING.iconAsset, L10n.t("Open Boxcar Loot", "Ambil Loot Gerbong"), L10n.t("Items waiting!", "Ada barang!"), highlight = true) {
                        cb.onOpenLootModal(true, 0)
                    }
                    lowWater && state.boxcarSearchedDay != state.day -> ui.actionTile(
                        "runtime/events/marker_low_water_32.png",
                        L10n.t("Blue Boxcar · 15m", "Gerbong Biru · 15m"),
                        "$cost⚡ · ${L10n.t("Dry until 12 PM", "Kering s/d 12:00")}",
                        highlight = true,
                        enabled = state.stamina >= cost
                    ) { cb.onSearchBoxcar() }
                    else -> ui.actionTile(
                        "runtime/ui/ic_lock_24.png",
                        L10n.t("Blue Boxcar", "Gerbong Biru"),
                        if (lowWater) L10n.t("Cleared today", "Sudah dicari") else L10n.t("Flooded (Low Water 7–12)", "Tergenang air"),
                        enabled = false
                    ) {}
                }
                addView(boxTile)
                addView(ui.spacer(5))

                // 2 Ordinary Crates side by side
                val c0 = buildCrateTile(ui, state, 0, cost, cb)
                val c1 = buildCrateTile(ui, state, 1, cost, cb)
                addView(ui.twoColumnRow(c0, c1, bottomMarginDp = if (insight >= 3 && state.bestSpotRevealedDay != state.day) 4 else 0))

                if (insight >= 3 && state.bestSpotRevealedDay != state.day) {
                    addView(ui.secondaryButton(L10n.t("Insight 3: Reveal Best Crate (Free)", "Insight 3: Cek Peti Terbaik (Gratis)"), compact = true) { cb.onInsightBestSpot() })
                }

                // South Rail Trestle Gateway -> Tidewater Coast
                if (GameRules.isTrestleOpen(state)) {
                    addView(ui.spacer(5))
                    addView(ui.subCard(ui.deepSlot, ui.recovery, paddingH = 8, paddingV = 6, bottomMarginDp = 0).apply {
                        addView(
                            ui.iconTextRow(
                                "runtime/map/pin_portal_24.png",
                                L10n.t("South Rail Trestle Open → Tidewater Coast ✓", "Jembatan Rel Selatan Terbuka → Pesisir Tidewater ✓"),
                                ui.recovery,
                                bold = true,
                                iconSizeDp = 18,
                                textSizeSp = 12.5f
                            )
                        )
                    })
                } else if (GameRules.isTrestleUnlocked(state)) {
                    addView(ui.spacer(5))
                    val ready = GameRules.isTrestleReadyToComplete(state)
                    addView(ui.subCard(ui.deepSlot, if (ready) ui.amber else ui.borderDim, paddingH = 8, paddingV = 6, bottomMarginDp = 0).apply {
                        addView(
                            ui.iconTextRow(
                                "runtime/map/pin_portal_24.png",
                                L10n.t("South Rail Trestle → Tidewater Coast", "Jembatan Rel Selatan → Pesisir Tidewater"),
                                ui.amber,
                                bold = true,
                                iconSizeDp = 18,
                                textSizeSp = 13f
                            )
                        )
                        addView(
                            ui.smallText(
                                "${L10n.itemShortTag(ItemId.LUMBER)} ${state.trestleLumber}/10 · ${L10n.itemShortTag(ItemId.IRON_BAR)} ${state.trestleIronBar}/6 · ${L10n.itemShortTag(ItemId.SCRAP)} ${state.trestleScrap}/6 · $${state.trestleCash}/$60",
                                ui.paper,
                                bold = true
                            )
                        )
                        if (ready) {
                            addView(ui.primaryButton(L10n.t("Complete Trestle — Open Coast · 90m", "Selesaikan Jembatan — Buka Pesisir · 90m"), compact = true) { cb.onCompleteTrestle() })
                        } else {
                            addView(ui.primaryButton(L10n.t("Contribute Materials & Cash", "Setor Bahan & Uang"), compact = true) { cb.onContributeTrestle() })
                        }
                    })
                }
            })
        } else {
            buildFishingPanel(ui, state, cb, root)
        }
    }

    private fun buildCrateTile(ui: UiKit, state: GameState, idx: Int, cost: Int, cb: Callbacks): View {
        val spot = state.yardSpots[idx]
        val searched = spot?.searchedDay == state.day
        val hasLoot = spot?.remainingItems?.isNotEmpty() == true
        val isBest = state.bestSpotRevealedDay == state.day && state.bestSpotIndex == idx
        val star = if (isBest) " ★" else ""
        return when {
            hasLoot -> ui.actionTile("runtime/facilities/prop_crate_open_32.png", "${L10n.t("Crate", "Peti")} #${idx + 1} Loot", L10n.t("Tap to take", "Ketuk ambil"), highlight = true) {
                cb.onOpenLootModal(false, idx)
            }
            !searched -> ui.actionTile(
                "runtime/facilities/prop_crate_closed_32.png",
                "${L10n.t("Crate", "Peti")} #${idx + 1}$star",
                "15m · $cost⚡",
                highlight = isBest,
                enabled = state.stamina >= cost
            ) { cb.onSearchSpot(idx) }
            else -> ui.actionTile("runtime/facilities/prop_crate_open_32.png", "${L10n.t("Crate", "Peti")} #${idx + 1}", L10n.t("Empty today", "Kosong"), enabled = false) {}
        }
    }

    // ==================== 5. PINE RIDGE WOODS (NEW!) ====================
    private fun buildWoodsDock(ui: UiKit, state: GameState, cb: Callbacks, root: LinearLayout) {
        val chopCost = GameRules.chopStaminaCost(state)
        val forageCost = GameRules.forageStaminaCost(state)
        val foragedToday = if (state.woodsForagedDay == state.day) state.woodsForageCount else 0
        val hasSnare = GameRules.hasTool(state, ItemId.SNARE_TRAP)
        val yieldLumber = 3 + (if (GameRules.hasTool(state, ItemId.IRON_AXE)) 1 else 0) + (if (GameRules.isStormSurgeActive(state)) 1 else 0)

        root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
            val chopTile = ui.actionTile(
                iconAsset = "runtime/ui/ic_chop_24.png",
                title = L10n.t("Chop +$yieldLumber Planks", "Tebang +$yieldLumber Papan"),
                subtitle = "30m · $chopCost⚡",
                highlight = true,
                enabled = state.stamina >= chopCost && GameRules.canFitInPack(state, ItemId.LUMBER, 1),
                onClick = cb.onChopWoods
            )
            val forageTile = ui.actionTile(
                iconAsset = "runtime/ui/ic_forage_24.png",
                title = L10n.t("Forage ($foragedToday/3)", "Cari Bahan ($foragedToday/3)"),
                subtitle = L10n.t("15m · $forageCost⚡ · Herbs/Mush.", "15m · $forageCost⚡ · Beri/Jamur"),
                highlight = foragedToday < 3,
                enabled = foragedToday < 3 && state.stamina >= forageCost,
                onClick = cb.onForageWoods
            )
            addView(ui.twoColumnRow(chopTile, forageTile, bottomMarginDp = 6))

            // IMPORTANT: Check snareReady and snareSetDay BEFORE !hasSnare because Wire Snare Trap
            // leaves Pack while deployed in the Woods and returns when collected!
            val snareInStash = GameRules.hasToolInStash(state, ItemId.SNARE_TRAP)
            val snareTile = when {
                state.snareReady -> ui.actionTile(
                    iconAsset = ItemId.SNARE_TRAP.iconAsset,
                    title = L10n.t("Check Snare! ★", "Cek Jerat! ★"),
                    subtitle = L10n.t("Catch + trap ready! 10m", "Hasil & jerat siap! 10m"),
                    highlight = true,
                    onClick = cb.onCheckSnare
                )
                state.snareSetDay > 0 -> ui.actionTile(
                    iconAsset = ItemId.SNARE_TRAP.iconAsset,
                    title = L10n.t("Snare Armed", "Jerat Terpasang"),
                    subtitle = L10n.t("Check tomorrow dawn", "Cek besok pagi"),
                    enabled = false
                ) {}
                !hasSnare -> ui.actionTile(
                    iconAsset = ItemId.SNARE_TRAP.iconAsset,
                    title = L10n.t("Wire Snare", "Jerat Kawat"),
                    subtitle = if (snareInStash) L10n.t("In Stash! Pack first", "Di Gudang! Bawa dulu") else L10n.t("Need Snare in Pack", "Butuh Jerat di Tas"),
                    enabled = true,
                    onClick = cb.onSetSnare
                )
                else -> ui.actionTile(
                    iconAsset = ItemId.SNARE_TRAP.iconAsset,
                    title = L10n.t("Set Snare · 10m", "Pasang Jerat · 10m"),
                    subtitle = L10n.t("3⚡ · Deploys trap", "3⚡ · Pasang jerat"),
                    enabled = state.stamina >= 3,
                    onClick = cb.onSetSnare
                )
            }
            val huntsToday = if (state.huntedDay == state.day) state.huntsToday else 0
            val huntCost = GameRules.huntStaminaCost(state)
            val hasBow = GameRules.hasTool(state, ItemId.HUNTING_BOW)
            val bowInStash = GameRules.hasToolInStash(state, ItemId.HUNTING_BOW)
            val huntTile = when {
                !hasBow -> ui.actionTile(
                    iconAsset = "runtime/ui/ic_hunt_24.png",
                    title = L10n.t("Hunt (Need Bow)", "Berburu (Busur)"),
                    subtitle = if (bowInStash) L10n.t("Bow in Stash! Pack", "Busur di Gudang!") else L10n.t("Craft at Bench Lv.1", "Craft Meja Lv.1"),
                    enabled = true,
                    onClick = cb.onHuntWoods
                )
                else -> ui.actionTile(
                    iconAsset = "runtime/ui/ic_hunt_24.png",
                    title = L10n.t("Hunt ($huntsToday/4)", "Berburu ($huntsToday/4)"),
                    subtitle = L10n.t("25m · $huntCost⚡ · Deer/Boar", "25m · $huntCost⚡ · Rusa/Babi"),
                    highlight = huntsToday < 4,
                    enabled = huntsToday < 4 && state.stamina >= huntCost,
                    onClick = cb.onHuntWoods
                )
            }
            addView(ui.twoColumnRow(snareTile, huntTile, bottomMarginDp = 0))
            if (state.weather == com.lowwatercounty.game.sim.WeatherType.RAIN && !GameRules.hasRainProtection(state)) {
                addView(ui.spacer(4))
                addView(ui.smallText(
                    if (GameRules.hasToolInStash(state, ItemId.RAINCOAT)) L10n.t("Rain: Oilskin Coat is in Garage Stash!", "Hujan: Jas Hujan ada di Gudang Garasi!")
                    else L10n.t("Rain: Wear Yellow Oilskin Coat to avoid Soaked!", "Hujan: Pakai Jas Hujan Kuning agar tidak Basah!"),
                    ui.amber
                ))
            }
        })
    }

    // ==================== 6. OLD HYDRO DAM (NEW!) ====================
    private fun buildDamDock(
        ui: UiKit,
        state: GameState,
        areaUi: AreaUiState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        val damReady = GameRules.isDamReadyToRestore(state)
        root.addView(
            ui.segmentedTabs(
                labels = listOf(
                    L10n.t("Salvage & Fish", "Salvage & Pancing"),
                    L10n.t("Hydro Power", "Listrik Dam") + if (damReady) " ★" else ""
                ),
                selectedIndex = areaUi.damSubTab.coerceIn(0, 1)
            ) { idx -> cb.onUpdateAreaUi(areaUi.copy(damSubTab = idx)) }
        )

        if (areaUi.damSubTab == 0) {
            val salvCount = if (state.damSalvagedDay == state.day) state.damSalvageCount else 0
            val salvCost = GameRules.salvageDamStaminaCost(state)
            val hasRod = GameRules.hasTool(state, ItemId.FISHING_ROD)
            val rodInStash = GameRules.hasToolInStash(state, ItemId.FISHING_ROD)
            val fishCount = if (state.fishedDay == state.day) state.fishCountToday else 0
            val fishCost = GameRules.fishStaminaCost(state)

            root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
                val salvTile = ui.actionTile(
                    iconAsset = ItemId.COPPER_WIRE.iconAsset,
                    title = L10n.t("Salvage ($salvCount/3)", "Salvage ($salvCount/3)"),
                    subtitle = "20m · $salvCost⚡ · Fuse/Cu/Bat",
                    highlight = salvCount < 3,
                    enabled = salvCount < 3 && state.stamina >= salvCost,
                    onClick = cb.onSalvageDam
                )
                val fishTile = ui.actionTile(
                    iconAsset = "runtime/ui/ic_fish_24.png",
                    title = if (hasRod) L10n.t("Fish ($fishCount/6)", "Pancing ($fishCount/6)") else L10n.t("Need Rod", "Butuh Joran"),
                    subtitle = when {
                        hasRod && GameRules.isFishingTired(state) -> L10n.t("20m · $fishCost⚡ · Tired", "20m · $fishCost⚡ · Lelah")
                        hasRod -> L10n.t("20m · $fishCost⚡ · Catfish/Perch", "20m · $fishCost⚡ · Lele/Perch")
                        rodInStash -> L10n.t("In Stash! Pack first", "Di Gudang! Bawa dulu")
                        else -> L10n.t("Need Rod in Pack", "Butuh Joran di Tas")
                    },
                    highlight = hasRod && fishCount < 6,
                    enabled = !hasRod || (fishCount < 6 && state.stamina >= fishCost),
                    onClick = cb.onFishAtWater
                )
                addView(ui.twoColumnRow(salvTile, fishTile, bottomMarginDp = if (!GameRules.hasTool(state, ItemId.LANTERN) && GameRules.hasToolInStash(state, ItemId.LANTERN)) 4 else 0))
                if (!GameRules.hasTool(state, ItemId.LANTERN) && GameRules.hasToolInStash(state, ItemId.LANTERN)) {
                    addView(ui.smallText(L10n.t("Tip: Brass Oil Lantern is in Garage Stash — pack it for +1 Dam Salvage!", "Info: Lentera Minyak ada di Gudang — bawa di Tas untuk +1 Salvage Bendungan!"), ui.amber))
                }
            })
        } else {
            root.addView(ui.panel(paddingH = 9, paddingV = 7, bottomMarginDp = 4).apply {
                if (GameRules.isDamPowered(state)) {
                    addView(ui.iconTextRow("runtime/ui/ic_check_24.png", L10n.t("Valley Powered · Endgame Projects", "Listrik Hidup · Proyek Akhir"), ui.recovery, bold = true))
                    val endgameList = listOf(FacilityId.VALLEY_CLINIC, FacilityId.RADIO_TOWER, FacilityId.MERCER_PICKUP)
                    for (proj in endgameList) {
                        val done = proj in state.facilities
                        val cashReq = GameRules.effectiveBuildCashCost(state, proj.cashCost)
                        val canDo = GameRules.canCompleteEndgameProject(state, proj)
                        addView(ui.subCard(ui.deepSlot, if (done) ui.recovery else if (canDo) ui.amber else ui.borderDim, paddingH = 8, paddingV = 6, bottomMarginDp = 4).apply {
                            addView(ui.iconTextRow(proj.propAsset, "${L10n.facilityName(proj)}${if (done) " ✓" else ""}", if (done) ui.recovery else ui.amber, bold = true))
                            addView(ui.smallText(L10n.facilityEffect(proj), ui.paper))
                            if (!done) {
                                val matSummary = proj.materials.entries.joinToString(" · ") { (it, req) ->
                                    "${L10n.itemShortTag(it)} ${GameRules.totalOwnedStock(state, it)}/$req"
                                } + " · $${state.cash}/$$cashReq"
                                addView(ui.smallText(matSummary, if (canDo) ui.recovery else ui.disabledText))
                                addView(ui.primaryButton(
                                    L10n.t("Restore Project (Stash+Pack · $$cashReq)", "Bangun Proyek (Gudang+Tas · $$cashReq)"),
                                    enabled = canDo,
                                    compact = true
                                ) { cb.onCompleteEndgameProject(proj) })
                            }
                        })
                    }
                } else {
                    addView(ui.iconTextRow(ItemId.TURBINE_FUSE.iconAsset, L10n.t("Restore Old Hydro Dam Power", "Nyalakan Listrik Bendungan"), ui.amber, bold = true))
                    addView(ui.smallText(
                        "Fuse ${state.damFuse}/1 · Copper ${state.damCopper}/10 · Battery ${state.damBattery}/6 · Iron Bar ${state.damIronBar}/6 · Scrap ${state.damScrap}/12 · $${state.damCash}/$85",
                        ui.paper,
                        bold = true
                    ))
                    if (damReady) {
                        addView(ui.primaryButton(L10n.t("Flip Breaker — Restore Hydro Power · 120m", "Nyalakan Turbin Listrik · 120m"), compact = true) { cb.onCompleteDam() })
                    } else {
                        addView(ui.primaryButton(L10n.t("Contribute Parts & Cash from Pack", "Setor Komponen & Uang dari Tas"), compact = true) { cb.onContributeDam() })
                    }
                }
            })
        }
    }

    private fun buildFishingPanel(ui: UiKit, state: GameState, cb: Callbacks, root: LinearLayout) {
        val hasRod = GameRules.hasTool(state, ItemId.FISHING_ROD)
        val rodInStash = GameRules.hasToolInStash(state, ItemId.FISHING_ROD)
        val prime = GameRules.isCatfishPrimeTime(state)
        val count = if (state.fishedDay == state.day) state.fishCountToday else 0
        val cost = GameRules.fishStaminaCost(state)
        root.addView(ui.panel(paddingH = 9, paddingV = 8, bottomMarginDp = 4).apply {
            val primeBadge = if (prime) L10n.t(" · ★ Catfish Prime!", " · ★ Jam Aktif Lele!") else ""
            val tiredBadge = if (GameRules.isFishingTired(state) && count < 6) L10n.t(" · Tired (+2⚡)", " · Lelah (+2⚡)") else ""
            addView(ui.iconTextRow("runtime/ui/ic_fish_24.png", L10n.t("River Pier ($count/6 today)$primeBadge$tiredBadge", "Dermaga Sungai ($count/6 hari ini)$primeBadge$tiredBadge"), ui.amber, bold = true))
            if (!hasRod) {
                addView(
                    ui.smallText(
                        if (rodInStash) L10n.t("Your Willow Fishing Rod is in Garage Stash! Pack it into your Backpack to cast.", "Joran Pancingmu ada di Gudang Garasi! Bawa ke dalam Tas dulu untuk memancing.")
                        else L10n.t("Requires Willow Fishing Rod in your Pack (tap below for full unlock instructions).", "Butuh Joran Pancing di dalam Tas (ketuk tombol di bawah untuk info cara dapat)."),
                        ui.amber
                    )
                )
                addView(
                    ui.secondaryButton(
                        if (rodInStash) L10n.t("Rod in Garage Stash (Info)", "Joran di Gudang (Info)") else L10n.t("Need Willow Fishing Rod (Info)", "Butuh Joran Pancing (Info)"),
                        compact = true
                    ) { cb.onFishAtWater() }
                )
            } else {
                addView(ui.smallText(L10n.t("1 cast = 1 fish (Bluegill, Catfish, Rare Yellow Perch). Casts 5–6 tire the waters (+2⚡). Rain/Dusk boosts Catfish!", "1 lempar = 1 ikan (Bluegill, Lele, Perch Langka). Lemparan 5–6 lebih lelah (+2⚡). Hujan/Sore naikkan Lele!"), ui.recovery))
                addView(
                    ui.primaryButton(
                        L10n.t("Cast Line · 20m / $cost⚡", "Lempar Kail · 20m / $cost⚡"),
                        enabled = count < 6 && state.stamina >= cost,
                        compact = true
                    ) { cb.onFishAtWater() }
                )
            }
        })
    }

    // ==================== 7. TIDEWATER TOWN HALL ====================
    private fun buildTownHallDock(
        context: Context,
        ui: UiKit,
        state: GameState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        val hasCharter = GameRules.hasHarborCharter(state)
        val nextXp = GameRules.nextCivicRankXp(state.civicRank)
        val prevXp = GameRules.CIVIC_RANK_THRESHOLDS.getOrElse((state.civicRank - 1).coerceIn(0, GameRules.CIVIC_RANK_THRESHOLDS.lastIndex)) { 0 }
        val rankRatio = if (nextXp == null) 1f else ((state.civicXp - prevXp).toFloat() / (nextXp - prevXp).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

        // 1. Civic Rank Progress + Harbor Charter Status
        root.addView(ui.panel(paddingH = 9, paddingV = 7, bottomMarginDp = 5).apply {
            val headRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(4) }
                addView(ui.pixelIcon("runtime/ui/ic_town_hall_24.png", 20).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(6)
                })
                addView(TextView(context).apply {
                    text = L10n.t("Civic Rank Lv.${state.civicRank}/5", "Peringkat Sipil Lv.${state.civicRank}/5")
                    setTextColor(ui.amber)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    ui.applyFont(this, bold = true)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = ui.dp(4)
                    }
                })
                addView(
                    ui.pillBadge(
                        if (hasCharter) L10n.t("Charter ✓", "Piagam ✓") else L10n.t("Charter Lv.2", "Piagam Lv.2"),
                        ui.deepSlot,
                        if (hasCharter) ui.recovery else ui.amber,
                        if (hasCharter) ui.recovery else ui.borderDim
                    )
                )
            }
            addView(headRow)
            addView(ui.progressBar(rankRatio, if (nextXp == null) ui.recovery else ui.amber, heightDp = 7))
            addView(ui.spacer(3))
            val xpLine = if (nextXp == null) {
                L10n.t("MAX Civic Rank (${state.civicXp} XP) · Free Barge & +10% contracts!", "Peringkat Sipil MAKS (${state.civicXp} XP) · Tongkang Gratis & +10% kontrak!")
            } else {
                val perk = when (state.civicRank + 1) {
                    2 -> L10n.t("Lv.2: Harbor Charter, High-Roller tables & $4 Barge", "Lv.2: Piagam, Taruhan Besar & Tongkang $4")
                    3 -> L10n.t("Lv.3: Harbor Ferry & Seafarer Pack", "Lv.3: Feri Pelabuhan & Ransel Pelaut")
                    4 -> L10n.t("Lv.4: Motor Skiff (-35% coast travel)", "Lv.4: Perahu Motor (-35% waktu pesisir)")
                    else -> L10n.t("Lv.5: Free Barge Courier & +10% contracts", "Lv.5: Tongkang Gratis & kontrak +10%")
                }
                "${state.civicXp}/$nextXp XP · $perk"
            }
            addView(ui.smallText(xpLine, ui.recovery))
        })

        // 2. Daily Cross-Region Civic Contract + Civic Board Facility
        val contract = GameRules.civicContractForDay(state.worldSeed, state.day)
        val pay = GameRules.effectiveCivicContractCash(state, contract)
        val doneToday = state.civicContractDoneDay == state.day
        val have = state.pack[contract.item] ?: 0
        val contractTitle = if (L10n.isId()) contract.titleId else contract.titleEn

        root.addView(ui.panel(paddingH = 9, paddingV = 7, bottomMarginDp = 5).apply {
            addView(ui.subCard(ui.deepSlot, if (!doneToday && have >= contract.qty) ui.recovery else ui.borderDim, paddingH = 8, paddingV = 6, bottomMarginDp = 5).apply {
                addView(ui.iconTextRow(contract.item.iconAsset, "${L10n.t("Civic Contract", "Kontrak Sipil")}: $contractTitle", ui.amber, bold = true))
                addView(ui.smallText("${L10n.t("Reward", "Hadiah")}: +$$pay · +${contract.civicXpReward} Civic XP", ui.recovery, bold = true))
                if (doneToday) {
                    addView(ui.smallText(L10n.t("Completed today! Next contract tomorrow.", "Selesai hari ini! Kontrak baru besok."), ui.recovery))
                } else {
                    addView(
                        ui.primaryButton(
                            L10n.t("Deliver ${contract.qty}× ${L10n.itemShortTag(contract.item)} ($have/${contract.qty}) → +$$pay", "Serahkan ${contract.qty}× ${L10n.itemShortTag(contract.item)} ($have/${contract.qty}) → +$$pay"),
                            enabled = have >= contract.qty,
                            compact = true
                        ) { cb.onCompleteCivicContract() }
                    )
                }
            })

            // Build Civic Project Board
            if (FacilityId.CIVIC_BOARD !in state.facilities) {
                addView(buildCoastFacilityCard(context, ui, state, FacilityId.CIVIC_BOARD, cb, bottomMarginDp = 5))
            } else {
                addView(ui.iconTextRow("runtime/ui/ic_check_24.png", L10n.t("Civic Project Board built ✓", "Papan Proyek Sipil aktif ✓"), ui.recovery, bold = true, iconSizeDp = 16, textSizeSp = 12f))
            }

            // Tide Schedule Card
            val tide = GameRules.currentTide(state)
            addView(ui.subCard(ui.deepSlot, ui.borderDim, paddingH = 8, paddingV = 6, bottomMarginDp = 0).apply {
                addView(ui.iconTextRow(tide.iconAsset, "${L10n.tideName(tide)} · ${L10n.t("Harbor Tide Table", "Jadwal Pasang Surut")}", ui.amber, bold = true, iconSizeDp = 18, textSizeSp = 12.5f))
                addView(ui.smallText(GameRules.tideScheduleSummary(state), ui.paper))
            })
        })
    }

    // ==================== 8. DRIFTWOOD LOUNGE (MINI-CASINO & BAR) ====================
    private fun buildHarborLoungeDock(
        context: Context,
        ui: UiKit,
        state: GameState,
        areaUi: AreaUiState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        val rem = GameRules.casinoRoundsRemaining(state)
        val limit = GameRules.casinoDailyLimit(state)
        val tokens = GameRules.totalOwnedStock(state, ItemId.LUCKY_TOKEN)
        val spirits = GameRules.goodSpiritsRemainingMin(state)
        val charter = GameRules.hasHarborCharter(state)
        val pokerNight = GameRules.isPokerNightActive(state)

        root.addView(
            ui.segmentedTabs(
                labels = listOf(
                    L10n.t("Tables (5)", "Meja (5)"),
                    L10n.t("Bar & Prizes", "Bar & Hadiah") + if (tokens > 0) " ($tokens)" else ""
                ),
                selectedIndex = areaUi.loungeSubTab.coerceIn(0, 1)
            ) { idx -> cb.onUpdateAreaUi(areaUi.copy(loungeSubTab = idx)) }
        )

        if (areaUi.loungeSubTab == 0) {
            root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
                // Status Banner
                addView(ui.subCard(ui.deepSlot, if (pokerNight) ui.amber else ui.borderDim, paddingH = 8, paddingV = 6, bottomMarginDp = 5).apply {
                    val pokerTag = if (pokerNight) L10n.t(" · ★ Poker Night!", " · ★ Malam Poker!") else ""
                    addView(
                        ui.iconTextRow(
                            "runtime/ui/ic_chip_24.png",
                            "${L10n.t("Rounds", "Ronde")} $rem/$limit · ${L10n.t("Tokens", "Koin")} $tokens$pokerTag",
                            ui.amber,
                            bold = true,
                            iconSizeDp = 18,
                            textSizeSp = 12.5f
                        )
                    )
                    val spiritStr = if (spirits > 0) {
                        L10n.t("Good Spirits ${spirits}m (-1⚡, +10% XP)", "Semangat ${spirits}m (-1⚡, +10% XP)")
                    } else {
                        L10n.t("Play 1 round for Good Spirits (3h)", "Main 1 ronde utk buff Semangat (3j)")
                    }
                    val stakesStr = if (charter) L10n.t("High-Roller $5–$100", "Taruhan $5–$100") else L10n.t("Stakes $5–$25", "Taruhan $5–$25")
                    addView(ui.smallText("$spiritStr · $stakesStr", if (spirits > 0) ui.recovery else ui.paper))
                })

                fun gameTile(game: CasinoGameId, subEn: String, subId: String): View =
                    ui.actionTile(
                        iconAsset = game.iconAsset,
                        title = L10n.t(game.titleEn, game.titleId),
                        subtitle = L10n.t(subEn, subId),
                        highlight = rem > 0,
                        enabled = true
                    ) { cb.onOpenCasinoGame(game) }.apply {
                        contentDescription = "Open Casino ${game.id}"
                    }

                addView(
                    ui.twoColumnRow(
                        gameTile(CasinoGameId.BLACKJACK, "21 · 3:2 Natural", "21 · Bayar 3:2"),
                        gameTile(CasinoGameId.MINI_POKER, "5-Card · Up to 20×", "5 Kartu · Hingga 20×"),
                        bottomMarginDp = 5
                    )
                )
                addView(
                    ui.twoColumnRow(
                        gameTile(CasinoGameId.ROULETTE, "24-Pocket · 12× 0/00", "24 Lubang · 12× 0/00"),
                        gameTile(CasinoGameId.HARBOR_DICE, "2d6 · 5× Lucky 7", "2 Dadu · 5× Angka 7"),
                        bottomMarginDp = 5
                    )
                )
                addView(
                    ui.twoColumnRow(
                        gameTile(CasinoGameId.LUCKY_REELS, "3-Reel · 25× Jackpot", "3 Gulungan · 25× Jackpot"),
                        null,
                        bottomMarginDp = 0
                    )
                )
            })
        } else {
            root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
                // Lounge Bar Drinks
                addView(ui.sectionHeader(L10n.t("Lounge Bar", "Bar Driftwood")))
                val coffeePrice = ItemId.HARBOR_COFFEE.buyPrice ?: 11
                val alePrice = ItemId.SPICED_GINGER_ALE.buyPrice ?: 16
                val coffeeOk = state.cash >= coffeePrice && GameRules.canFitInPack(state, ItemId.HARBOR_COFFEE, 1)
                val aleOk = state.cash >= alePrice && GameRules.canFitInPack(state, ItemId.SPICED_GINGER_ALE, 1)
                addView(
                    ui.twoColumnRow(
                        ui.actionTile(
                            iconAsset = ItemId.HARBOR_COFFEE.iconAsset,
                            title = "${L10n.itemShortTag(ItemId.HARBOR_COFFEE)} ($$coffeePrice)",
                            subtitle = "+55% ${L10n.t("Water", "Air")} · +24⚡",
                            highlight = coffeeOk,
                            enabled = coffeeOk
                        ) { cb.onBuyWharfItem(ItemId.HARBOR_COFFEE, 1) },
                        ui.actionTile(
                            iconAsset = ItemId.SPICED_GINGER_ALE.iconAsset,
                            title = "${L10n.itemShortTag(ItemId.SPICED_GINGER_ALE)} ($$alePrice)",
                            subtitle = L10n.t("+60% Water · Good Spirits", "+60% Air · Semangat 3j"),
                            highlight = aleOk,
                            enabled = aleOk
                        ) { cb.onBuyWharfItem(ItemId.SPICED_GINGER_ALE, 1) },
                        bottomMarginDp = 6
                    )
                )

                // Lucky Token Prize Counter
                addView(ui.sectionHeader("${L10n.t("Lucky Token Prize Counter", "Tukar Koin Keberuntungan")} ($tokens ${L10n.t("owned", "dimiliki")})"))
                data class PrizeEntry(val item: ItemId, val cost: Int, val noteEn: String, val noteId: String)
                val prizes = buildList {
                    add(PrizeEntry(ItemId.BRASS_COMPASS, 8, "Tide forecast + rare coast luck", "Ramalan pasang + hoki pesisir"))
                    if (!charter) {
                        add(PrizeEntry(ItemId.HARBOR_CHARTER, 12, "High-Roller $50/$100 & $4 Barge", "Taruhan $50/$100 & Tongkang $4"))
                    }
                    add(PrizeEntry(ItemId.SEA_PEARL, 4, "Rare coastal treasure ($34+)", "Harta langka pesisir ($34+)"))
                    add(PrizeEntry(ItemId.FIRST_AID_KIT, 2, "+75 HP · +10⚡ · Cures all", "+75 HP · +10⚡ · Sembuh total"))
                    add(PrizeEntry(ItemId.SPICED_GINGER_ALE, 1, "+60% Water · Good Spirits 3h", "+60% Air · Semangat 3j"))
                }
                for ((idx, prize) in prizes.withIndex()) {
                    val canRedeem = tokens >= prize.cost
                    addView(ui.subCard(ui.deepSlot, if (canRedeem) ui.amber else ui.borderDim, paddingH = 8, paddingV = 5, bottomMarginDp = if (idx < prizes.lastIndex) 4 else 0).apply {
                        val row = LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            )
                            addView(ui.pixelIcon(prize.item.iconAsset, 24).apply {
                                (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(7)
                            })
                            addView(LinearLayout(context).apply {
                                orientation = LinearLayout.VERTICAL
                                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                                    marginEnd = ui.dp(6)
                                }
                                addView(TextView(context).apply {
                                    text = L10n.itemName(prize.item)
                                    setTextColor(ui.paper)
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                                    ui.applyFont(this, bold = true)
                                    maxLines = 1
                                    ellipsize = TextUtils.TruncateAt.END
                                })
                                addView(TextView(context).apply {
                                    text = ui.withStaminaIcons(L10n.t(prize.noteEn, prize.noteId), iconSizeDp = 10)
                                    setTextColor(ui.recovery)
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                                    maxLines = 1
                                    ellipsize = TextUtils.TruncateAt.END
                                })
                            })
                            addView(TextView(context).apply {
                                text = "${prize.cost} Tkn"
                                gravity = Gravity.CENTER
                                setTextColor(if (canRedeem) ui.riverInk else ui.disabledText)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                                ui.applyFont(this, bold = true)
                                background = ui.pixelButtonDrawable(isPrimary = canRedeem, enabled = canRedeem)
                                minHeight = ui.dp(36)
                                setPadding(ui.dp(10), ui.dp(5), ui.dp(10), ui.dp(5))
                                isClickable = canRedeem
                                isFocusable = canRedeem
                                isEnabled = canRedeem
                                if (canRedeem) {
                                    setOnClickListener {
                                        ui.haptic(it)
                                        cb.onRedeemLuckyToken(prize.item, prize.cost)
                                    }
                                }
                            })
                        }
                        addView(row)
                    })
                }
            })
        }
    }

    // ==================== 9. TIDEWATER WHARF (OUTPOST, MARKET, SMOKE/DOCK) ====================
    private fun buildTidewaterWharfDock(
        context: Context,
        ui: UiKit,
        state: GameState,
        areaUi: AreaUiState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        root.addView(
            ui.segmentedTabs(
                labels = listOf(
                    L10n.t("Outpost", "Pos"),
                    L10n.t("Market", "Pasar"),
                    L10n.t("Smoke/Dock", "Asap/Dok")
                ),
                selectedIndex = areaUi.wharfSubTab.coerceIn(0, 2)
            ) { idx -> cb.onUpdateAreaUi(areaUi.copy(wharfSubTab = idx)) }
        )

        when (areaUi.wharfSubTab.coerceIn(0, 2)) {
            0 -> {
                root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
                    val fee = GameRules.bargeCourierFee(state)
                    val packLootUnits = state.pack.entries.filter { !it.key.isEquipTool }.sumOf { it.value }
                    val canBarge = packLootUnits > 0 && state.cash >= fee

                    val sleepTile = ui.actionTile(
                        iconAsset = "runtime/ui/ic_sleep_24.png",
                        title = L10n.t("Cabin Sleep · 7 AM", "Tidur Pos · 07:00"),
                        subtitle = L10n.t("Full⚡ · +20HP · Rest×2", "Penuh⚡ · +20HP · Rest×2"),
                        highlight = state.stamina <= 14 || state.health <= 60,
                        onClick = cb.onSleepWharfOutpost
                    )
                    val feeStr = if (fee == 0) L10n.t("Free", "Gratis") else "$$fee"
                    val bargeTile = ui.actionTile(
                        iconAsset = "runtime/ui/ic_stash_24.png",
                        title = L10n.t("Barge ($packLootUnits) · $feeStr", "Tongkang ($packLootUnits) · $feeStr"),
                        subtitle = L10n.t("Ship Pack → Garage", "Kirim Tas → Garasi"),
                        highlight = canBarge,
                        enabled = canBarge,
                        onClick = cb.onSendBargeToGarage
                    )
                    addView(ui.twoColumnRow(sleepTile, bargeTile, bottomMarginDp = 5))

                    addView(buildDeepSeaFishTile(ui, state, cb, isCapePrime = false, highTideBonusNote = !GameRules.isLowTide(state)))
                    addView(ui.spacer(6))

                    addView(ui.sectionHeader(L10n.t("Wharf Outpost Builds", "Fasilitas Dermaga")))
                    val wharfFacs = listOf(FacilityId.HARBOR_SMOKEHOUSE, FacilityId.SKIFF_REPAIR_DOCK, FacilityId.HARBOR_FERRY)
                    for ((idx, fac) in wharfFacs.withIndex()) {
                        val isDone = fac in state.facilities || (fac == FacilityId.HARBOR_FERRY && GameRules.isHarborFerryOpen(state))
                        val margin = if (idx < wharfFacs.lastIndex) 5 else 0
                        if (isDone) {
                            addView(ui.subCard(ui.deepSlot, ui.recovery, paddingH = 8, paddingV = 5, bottomMarginDp = margin).apply {
                                addView(ui.iconTextRow("runtime/ui/ic_check_24.png", "${L10n.facilityName(fac)} ✓", ui.recovery, bold = true, iconSizeDp = 16, textSizeSp = 12.5f))
                            })
                        } else {
                            addView(buildCoastFacilityCard(context, ui, state, fac, cb, bottomMarginDp = margin))
                        }
                    }
                })
            }

            1 -> {
                root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
                    addView(ui.sectionHeader(L10n.t("Buy Wharf Supplies", "Beli Stok Dermaga")))
                    val buyTiles = listOf(ItemId.SEA_SALT, ItemId.TAR_PITCH, ItemId.SAILCLOTH).map { item ->
                        val p = item.buyPrice ?: 0
                        val ok = state.cash >= p && GameRules.canFitInPack(state, item, 1)
                        ui.compactGridTile(item.iconAsset, L10n.itemShortTag(item), "$$p", enabled = ok) {
                            cb.onBuyWharfItem(item, 1)
                        }
                    }
                    addView(ui.threeColumnRow(buyTiles, bottomMarginDp = 6))

                    addView(ui.sectionHeader(L10n.t("Sell from Pack", "Jual dari Tas")))
                    val fairOn = GameRules.isHarborFairActive(state)
                    val beaconOn = GameRules.isCapeBeaconLit(state)
                    val bonusBanner = when {
                        fairOn && beaconOn -> L10n.t("★ Harbor Fair (+20%) + Cape Beacon (+15%) active on seafood!", "★ Pasar Pelabuhan (+20%) + Mercusuar (+15%) aktif utk hasil laut!")
                        fairOn -> L10n.t("★ Harbor Fair active: +20% bonus on all seafood!", "★ Pasar Pelabuhan aktif: bonus +20% semua hasil laut!")
                        beaconOn -> L10n.t("★ Cape Beacon Lit: +15% bonus on all seafood!", "★ Mercusuar Menyala: bonus +15% semua hasil laut!")
                        else -> L10n.t("Light Cape Beacon (+15%) or visit during Harbor Fair (+20%) for seafood bonus!", "Nyalakan Mercusuar (+15%) atau Pasar Pelabuhan (+20%) utk bonus hasil laut!")
                    }
                    addView(ui.smallText(bonusBanner, if (fairOn || beaconOn) ui.amber else ui.recovery, bold = fairOn || beaconOn))

                    val sellables = ItemId.entries.filter {
                        it.sellPrice != null && (state.pack[it] ?: 0) > 0 && !GameRules.isUnlearnedBlueprint(state, it)
                    }
                    if (sellables.isEmpty()) {
                        addView(ui.bodyText(L10n.t("Carry seafood, pearls, salt, kelp, or salvage in your Pack to sell at Tidewater Wharf.", "Bawa hasil laut, mutiara, garam, atau salvage di Tas untuk dijual di Dermaga."), ui.paper, sizeSp = 12.5f))
                    } else {
                        val selectedSell = areaUi.wharfSelectedSellItem?.takeIf { it in sellables } ?: sellables.first()
                        var i = 0
                        while (i < sellables.size) {
                            val chunk = sellables.subList(i, minOf(i + 3, sellables.size))
                            val tiles = chunk.map { item ->
                                val qty = state.pack[item] ?: 0
                                val p1 = GameRules.effectiveWharfSellTotal(state, item, 1)
                                val isSel = item == selectedSell
                                ui.compactGridTile(item.iconAsset, "${L10n.itemShortTag(item)} ×$qty", "$$p1/ea", highlight = isSel) {
                                    cb.onUpdateAreaUi(areaUi.copy(wharfSelectedSellItem = item))
                                }
                            }
                            addView(ui.threeColumnRow(tiles, bottomMarginDp = 4))
                            i += 3
                        }

                        val selQty = state.pack[selectedSell] ?: 0
                        val sell1Total = GameRules.effectiveWharfSellTotal(state, selectedSell, 1)
                        val sellAllTotal = GameRules.effectiveWharfSellTotal(state, selectedSell, selQty)
                        if (selQty > 0 && sell1Total > 0) {
                            addView(ui.subCard(ui.deepSlot, ui.amber, paddingH = 8, paddingV = 6, bottomMarginDp = 0).apply {
                                addView(ui.iconTextRow(selectedSell.iconAsset, "${L10n.itemName(selectedSell)} (×$selQty · $$sell1Total/ea)", ui.amber, bold = true, iconSizeDp = 20, textSizeSp = 13f))
                                val sellOneBtn = ui.primaryButton(L10n.t("Sell 1 (+$$sell1Total)", "Jual 1 (+$$sell1Total)"), compact = true) {
                                    cb.onSellWharfItem(selectedSell, 1)
                                }
                                if (selQty > 1) {
                                    val sellAllBtn = ui.secondaryButton(L10n.t("Sell All ×$selQty (+$$sellAllTotal)", "Jual Semua ×$selQty (+$$sellAllTotal)"), compact = true) {
                                        cb.onSellWharfItem(selectedSell, selQty)
                                    }
                                    addView(ui.twoColumnRow(sellOneBtn, sellAllBtn, bottomMarginDp = 0))
                                } else {
                                    addView(sellOneBtn)
                                }
                            })
                        }
                    }
                })
            }

            else -> {
                // Tab 2: Harbor Smokehouse (5 coastal cook recipes) + Skiff Repair Dock (6 coastal gear recipes)
                val hasSmoke = FacilityId.HARBOR_SMOKEHOUSE in state.facilities
                val hasDock = FacilityId.SKIFF_REPAIR_DOCK in state.facilities

                // Smokehouse Panel
                root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 5).apply {
                    addView(ui.sectionHeader(L10n.t("Harbor Smokehouse (5 Coastal Dishes)", "Rumah Asap Pelabuhan (5 Resep Laut)")))
                    val coastCook = CookRecipeId.entries.filter { it.isCoastal }
                    val selCook = areaUi.selectedCoastCook.takeIf { it.isCoastal } ?: coastCook.first()
                    var ci = 0
                    while (ci < coastCook.size) {
                        val chunk = coastCook.subList(ci, minOf(ci + 3, coastCook.size))
                        val tiles = chunk.map { r ->
                            val isSel = r == selCook
                            val matsOk = r.ingredients.all { (it, q) -> GameRules.totalOwnedStock(state, it) >= q }
                            val ready = hasSmoke && matsOk
                            LinearLayout(context).apply {
                                orientation = LinearLayout.VERTICAL
                                gravity = Gravity.CENTER
                                isClickable = true
                                isFocusable = true
                                minimumHeight = ui.dp(54)
                                background = ui.pixelSubCardDrawable(selected = isSel, withRipple = true)
                                setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4))
                                addView(ui.pixelIcon(r.outputItem.iconAsset, 22).apply {
                                    alpha = if (hasSmoke) 1f else 0.55f
                                    (layoutParams as LinearLayout.LayoutParams).bottomMargin = ui.dp(2)
                                })
                                addView(TextView(context).apply {
                                    text = L10n.itemShortTag(r.outputItem)
                                    gravity = Gravity.CENTER
                                    setTextColor(if (isSel) ui.amber else ui.paper)
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                                    ui.applyFont(this, bold = isSel || ready)
                                    maxLines = 1
                                    ellipsize = TextUtils.TruncateAt.END
                                })
                                addView(TextView(context).apply {
                                    text = if (ready) "✓" else if (!hasSmoke) "🔒" else "·"
                                    gravity = Gravity.CENTER
                                    setTextColor(if (ready) ui.recovery else ui.disabledText)
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                                    ui.applyFont(this, bold = ready)
                                    maxLines = 1
                                })
                                setOnClickListener {
                                    ui.haptic(it)
                                    cb.onUpdateAreaUi(areaUi.copy(selectedCoastCook = r))
                                }
                            }
                        }
                        addView(ui.threeColumnRow(tiles, bottomMarginDp = 4))
                        ci += 3
                    }

                    val cookMatsOk = selCook.ingredients.all { (it, q) -> GameRules.totalOwnedStock(state, it) >= q }
                    val ownedCook = GameRules.totalOwnedStock(state, selCook.outputItem)
                    addView(ui.subCard(ui.deepSlot, if (hasSmoke && cookMatsOk) ui.amber else ui.borderDim, paddingH = 8, paddingV = 6, bottomMarginDp = 0).apply {
                        addView(ui.iconTextRow(selCook.outputItem.iconAsset, "${L10n.itemName(selCook.outputItem)} (${L10n.t("Owned", "Punya")}: $ownedCook)", ui.amber, bold = true, iconSizeDp = 22, textSizeSp = 13f))
                        addView(ui.smallText(cookEffectSummary(selCook.outputItem), ui.recovery))
                        val ingScroll = HorizontalScrollView(context).apply {
                            isHorizontalScrollBarEnabled = false
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                                bottomMargin = ui.dp(4)
                            }
                        }
                        val ingRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                        for ((ing, req) in selCook.ingredients) {
                            val h = GameRules.totalOwnedStock(state, ing)
                            ingRow.addView(buildIngredientChip(context, ui, ing.iconAsset, "${L10n.itemShortTag(ing)} $h/$req", h >= req))
                        }
                        ingScroll.addView(ingRow)
                        addView(ingScroll)

                        if (!hasSmoke) {
                            addView(ui.secondaryButton(L10n.t("Build Harbor Smokehouse in Outpost tab →", "Bangun Rumah Asap di tab Pos →"), compact = true) {
                                cb.onUpdateAreaUi(areaUi.copy(wharfSubTab = 0))
                            })
                        } else {
                            addView(ui.primaryButton(
                                if (cookMatsOk) L10n.t("Smoke / Cook ×${selCook.outputQty} · ${selCook.minutes}m", "Masak / Asap ×${selCook.outputQty} · ${selCook.minutes}m")
                                else L10n.t("Need more coastal ingredients", "Bahan pesisir belum lengkap"),
                                enabled = cookMatsOk,
                                compact = true
                            ) { cb.onCookCoastRecipe(selCook) })
                        }
                    })
                })

                // Skiff Repair Dock Panel
                root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
                    addView(ui.sectionHeader(L10n.t("Skiff Repair Dock (6 Coastal Gear)", "Galangan Perahu (6 Alat Pesisir)")))
                    val coastGear = WorkbenchGearRecipe.entries.filter { it.isCoastal }
                    val selGear = areaUi.selectedCoastGear.takeIf { it.isCoastal } ?: coastGear.first()
                    var gi = 0
                    while (gi < coastGear.size) {
                        val chunk = coastGear.subList(gi, minOf(gi + 3, coastGear.size))
                        val tiles = chunk.map { r ->
                            val isSel = r == selGear
                            val reqRank = GameRules.coastGearRankRequirement(r)
                            val rankOk = state.civicRank >= reqRank
                            val ready = GameRules.canCraftCoastGear(state, r)
                            LinearLayout(context).apply {
                                orientation = LinearLayout.VERTICAL
                                gravity = Gravity.CENTER
                                isClickable = true
                                isFocusable = true
                                minimumHeight = ui.dp(54)
                                background = ui.pixelSubCardDrawable(selected = isSel, withRipple = true)
                                setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4))
                                addView(ui.pixelIcon(r.outputItem.iconAsset, 22).apply {
                                    alpha = if (hasDock && rankOk) 1f else 0.55f
                                    (layoutParams as LinearLayout.LayoutParams).bottomMargin = ui.dp(2)
                                })
                                addView(TextView(context).apply {
                                    text = L10n.itemShortTag(r.outputItem)
                                    gravity = Gravity.CENTER
                                    setTextColor(if (isSel) ui.amber else if (rankOk) ui.paper else ui.disabledText)
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                                    ui.applyFont(this, bold = isSel || ready)
                                    maxLines = 1
                                    ellipsize = TextUtils.TruncateAt.END
                                })
                                addView(TextView(context).apply {
                                    text = when {
                                        ready -> "✓"
                                        !rankOk -> "CR $reqRank"
                                        !hasDock -> "🔒"
                                        else -> "·"
                                    }
                                    gravity = Gravity.CENTER
                                    setTextColor(when {
                                        ready -> ui.recovery
                                        !rankOk -> ui.amber
                                        else -> ui.disabledText
                                    })
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                                    ui.applyFont(this, bold = ready || !rankOk)
                                    maxLines = 1
                                })
                                setOnClickListener {
                                    ui.haptic(it)
                                    cb.onUpdateAreaUi(areaUi.copy(selectedCoastGear = r))
                                }
                            }
                        }
                        addView(ui.threeColumnRow(tiles, bottomMarginDp = 4))
                        gi += 3
                    }

                    val reqRank = GameRules.coastGearRankRequirement(selGear)
                    val rankOk = state.civicRank >= reqRank
                    val canCraft = GameRules.canCraftCoastGear(state, selGear)
                    val ownedGear = GameRules.totalOwnedStock(state, selGear.outputItem)
                    addView(ui.subCard(ui.deepSlot, if (canCraft) ui.amber else ui.borderDim, paddingH = 8, paddingV = 6, bottomMarginDp = 0).apply {
                        addView(ui.iconTextRow(selGear.outputItem.iconAsset, "${L10n.itemName(selGear.outputItem)} (${L10n.t("Owned", "Punya")}: $ownedGear)", ui.amber, bold = true, iconSizeDp = 22, textSizeSp = 13f))
                        val rankTag = if (reqRank > 1) L10n.t("Requires Civic Rank $reqRank · ", "Butuh Peringkat Sipil $reqRank · ") else ""
                        addView(ui.smallText("$rankTag${gearShortRole(selGear.outputItem)}", if (rankOk) ui.recovery else ui.amber))

                        val matScroll = HorizontalScrollView(context).apply {
                            isHorizontalScrollBarEnabled = false
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                                bottomMargin = ui.dp(4)
                            }
                        }
                        val matRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                        for ((mat, req) in selGear.materials) {
                            val h = GameRules.totalOwnedStock(state, mat)
                            matRow.addView(buildIngredientChip(context, ui, mat.iconAsset, "${L10n.itemShortTag(mat)} $h/$req", h >= req))
                        }
                        matRow.addView(buildIngredientChip(context, ui, "runtime/ui/ic_cash_24.png", "$${state.cash}/$${selGear.cashCost}", state.cash >= selGear.cashCost))
                        matScroll.addView(matRow)
                        addView(matScroll)

                        when {
                            !hasDock -> addView(ui.secondaryButton(L10n.t("Build Skiff Repair Dock in Outpost tab →", "Bangun Galangan Perahu di tab Pos →"), compact = true) {
                                cb.onUpdateAreaUi(areaUi.copy(wharfSubTab = 0))
                            })
                            !rankOk -> addView(ui.primaryButton(L10n.t("Requires Civic Rank $reqRank (Now Lv.${state.civicRank})", "Butuh Peringkat Sipil $reqRank (Kini Lv.${state.civicRank})"), enabled = false, compact = true) {})
                            else -> addView(ui.primaryButton(
                                if (canCraft) "Craft ×1 · ${selGear.minutes}m ($${selGear.cashCost})"
                                else L10n.t("Missing materials or cash", "Bahan atau uang belum cukup"),
                                enabled = canCraft,
                                compact = true
                            ) { cb.onCraftCoastGear(selGear) })
                        }
                    })
                })
            }
        }
    }

    // ==================== 10. SALTMARSH FLATS ====================
    private fun buildSaltmarshDock(
        context: Context,
        ui: UiKit,
        state: GameState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        val tide = GameRules.currentTide(state)
        val lowTide = tide == TideState.LOW
        val digs = if (state.clamDigDay == state.day) state.clamDigsToday else 0
        val digCost = GameRules.clamDigStaminaCost(state)
        val salts = if (state.saltHarvestDay == state.day) state.saltHarvestsToday else 0
        val saltCost = GameRules.saltHarvestStaminaCost(state)
        val hasCrabPot = GameRules.hasTool(state, ItemId.CRAB_POT)
        val potInStash = GameRules.hasToolInStash(state, ItemId.CRAB_POT)
        val rackBuilt = FacilityId.SALT_DRYING_RACK in state.facilities
        val rackReady = GameRules.isSaltRackReady(state)

        root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
            val headRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(5) }
                addView(ui.pixelIcon(tide.iconAsset, 18).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(6)
                })
                addView(TextView(context).apply {
                    text = if (lowTide) L10n.t("Low Tide · Boosted Sea Pearl odds!", "Air Surut · Peluang Mutiara naik!")
                    else L10n.t("High Tide · Salt pans & tide flats", "Air Pasang · Tambak garam & rawa")
                    setTextColor(if (lowTide) ui.amber else ui.recovery)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    ui.applyFont(this, bold = true)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = ui.dp(4)
                    }
                })
                addView(ui.pillBadge(L10n.tideName(tide), ui.deepSlot, if (lowTide) ui.amber else ui.recovery))
            }
            addView(headRow)

            val clamTile = ui.actionTile(
                iconAsset = ItemId.RAZOR_CLAM.iconAsset,
                title = L10n.t("Dig Clams ($digs/5)", "Gali Kerang ($digs/5)"),
                subtitle = "20m · $digCost⚡ · ${L10n.t("Clam/Pearl", "Kerang/Mutiara")}",
                highlight = digs < 5,
                enabled = digs < 5 && state.stamina >= digCost,
                onClick = cb.onDigClams
            )
            val saltTile = ui.actionTile(
                iconAsset = ItemId.SEA_SALT.iconAsset,
                title = L10n.t("Salt Pan ($salts/4)", "Panen Garam ($salts/4)"),
                subtitle = "15m · $saltCost⚡ · ${L10n.t("2–3 Sea Salt", "2–3 Garam")}",
                highlight = salts < 4,
                enabled = salts < 4 && state.stamina >= saltCost,
                onClick = cb.onHarvestSalt
            )
            addView(ui.twoColumnRow(clamTile, saltTile, bottomMarginDp = 5))

            // Check crabPotReady & crabPotSetDay BEFORE !hasCrabPot (pot deploys out of Pack!)
            val crabTile = when {
                state.crabPotReady -> ui.actionTile(
                    iconAsset = ItemId.CRAB_POT.iconAsset,
                    title = L10n.t("Check Crab Pot! ★", "Cek Bubu! ★"),
                    subtitle = L10n.t("Crab + pot ready · 10m", "Kepiting + bubu siap · 10m"),
                    highlight = true,
                    onClick = cb.onCheckCrabPot
                )
                state.crabPotSetDay > 0 -> ui.actionTile(
                    iconAsset = ItemId.CRAB_POT.iconAsset,
                    title = L10n.t("Crab Pot Armed", "Bubu Terpasang"),
                    subtitle = L10n.t("Check tomorrow dawn", "Cek besok pagi"),
                    enabled = false
                ) {}
                !hasCrabPot -> ui.actionTile(
                    iconAsset = ItemId.CRAB_POT.iconAsset,
                    title = L10n.t("Crab Pot", "Bubu Kepiting"),
                    subtitle = if (potInStash) L10n.t("In Stash! Pack first", "Di Gudang! Bawa dulu") else L10n.t("Craft at Skiff Dock", "Craft di Galangan"),
                    enabled = true,
                    onClick = cb.onSetCrabPot
                )
                else -> ui.actionTile(
                    iconAsset = ItemId.CRAB_POT.iconAsset,
                    title = L10n.t("Set Crab Pot · 10m", "Pasang Bubu · 10m"),
                    subtitle = L10n.t("3⚡ · Deploys trap", "3⚡ · Pasang bubu"),
                    enabled = state.stamina >= 3,
                    onClick = cb.onSetCrabPot
                )
            }

            val rackTile = when {
                !rackBuilt -> {
                    val canBuild = GameRules.canBuildCoastFacility(state, FacilityId.SALT_DRYING_RACK)
                    ui.actionTile(
                        iconAsset = FacilityId.SALT_DRYING_RACK.propAsset,
                        title = L10n.t("Build Salt Rack", "Bangun Rak Garam"),
                        subtitle = if (canBuild) L10n.t("Ready! 30m · $20", "Siap! 30m · $20") else L10n.t("4 Drift · 2 Sail · 2 Slate", "4 Kayu · 2 Layar · 2 Slate"),
                        highlight = canBuild,
                        enabled = canBuild,
                        onClick = { cb.onBuildCoastFacility(FacilityId.SALT_DRYING_RACK) }
                    )
                }
                rackReady -> ui.actionTile(
                    iconAsset = ItemId.SEA_SALT.iconAsset,
                    title = L10n.t("Collect Salt! ★", "Ambil Garam! ★"),
                    subtitle = L10n.t("2–3 Sea Salt · 5m", "2–3 Garam Laut · 5m"),
                    highlight = true,
                    onClick = cb.onCollectSaltRack
                )
                else -> ui.actionTile(
                    iconAsset = FacilityId.SALT_DRYING_RACK.propAsset,
                    title = L10n.t("Salt Drying Rack", "Rak Pengering Garam"),
                    subtitle = if (state.saltRackCollectedDay == state.day) L10n.t("Collected today", "Sudah diambil") else L10n.t("Clear dawn only", "Khusus fajar Cerah"),
                    enabled = false
                ) {}
            }
            addView(ui.twoColumnRow(crabTile, rackTile, bottomMarginDp = if (!rackBuilt) 5 else 0))

            if (!rackBuilt) {
                addView(buildCoastFacilityCard(context, ui, state, FacilityId.SALT_DRYING_RACK, cb, bottomMarginDp = 0))
            }
        })
    }

    // ==================== 11. BARNACLE COVE ====================
    private fun buildBarnacleCoveDock(
        ui: UiKit,
        state: GameState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        val tide = GameRules.currentTide(state)
        val lowTide = tide == TideState.LOW
        val winKey = GameRules.tideWindowKey(state)
        val used = if (state.wreckSalvageWindowKey == winKey) state.wreckSalvagesInWindow else 0
        val salvCost = GameRules.wreckSalvageStaminaCost(state)

        root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
            // Big Tide Status Banner
            addView(ui.subCard(ui.deepSlot, if (lowTide) ui.amber else ui.borderDim, paddingH = 9, paddingV = 6, bottomMarginDp = 5).apply {
                addView(
                    ui.iconTextRow(
                        tide.iconAsset,
                        if (lowTide) L10n.t("LOW TIDE — Shipwreck Hull Exposed!", "AIR SURUT — Bangkai Kapal Terbuka!")
                        else L10n.t("HIGH TIDE — Wreck Flooded (Prime Fishing!)", "AIR PASANG — Bangkai Tergenang (Mancing!)"),
                        if (lowTide) ui.amber else ui.recovery,
                        bold = true,
                        iconSizeDp = 20,
                        textSizeSp = 13f
                    )
                )
                addView(ui.smallText(GameRules.tideScheduleSummary(state), ui.paper))
            })

            val wreckTile = ui.actionTile(
                iconAsset = ItemId.MARINE_BRASS.iconAsset,
                title = L10n.t("Wreck ($used/3)", "Salvage ($used/3)"),
                subtitle = if (!lowTide) L10n.t("Needs Low Tide", "Butuh Air Surut") else "25m · $salvCost⚡ · Brass/Lens",
                highlight = lowTide && used < 3,
                enabled = lowTide && used < 3 && state.stamina >= salvCost,
                onClick = cb.onSalvageWreck
            )
            val fishTile = buildDeepSeaFishTile(ui, state, cb, isCapePrime = false, highTideBonusNote = !lowTide)
            addView(ui.twoColumnRow(wreckTile, fishTile, bottomMarginDp = 4))

            val wrenchInStash = !GameRules.hasTool(state, ItemId.SALVAGE_WRENCH) && GameRules.hasToolInStash(state, ItemId.SALVAGE_WRENCH)
            if (wrenchInStash) {
                addView(ui.smallText(L10n.t("Tip: Salvage Wrench is in Garage Stash — pack it for -2⚡ & bonus Brass!", "Info: Kunci Laut ada di Gudang — bawa di Tas utk hemat -2⚡ & bonus Kuningan!"), ui.amber))
            } else if (!GameRules.isCapeBeaconLit(state) && state.beaconLens == 0 && GameRules.totalOwnedStock(state, ItemId.LIGHTHOUSE_LENS) == 0) {
                addView(ui.smallText(L10n.t("Salvage the shipwreck during Low Tide to recover the intact Lighthouse Lens!", "Salvage bangkai kapal saat Air Surut untuk menemukan Lensa Mercusuar!"), ui.recovery))
            }
        })
    }

    // ==================== 12. CAPE BEACON ====================
    private fun buildCapeBeaconDock(
        ui: UiKit,
        state: GameState,
        cb: Callbacks,
        root: LinearLayout
    ) {
        val lit = GameRules.isCapeBeaconLit(state)
        val ready = GameRules.isCapeBeaconReadyToRestore(state)

        root.addView(ui.panel(paddingH = 9, paddingV = 7, bottomMarginDp = 5).apply {
            if (lit) {
                addView(ui.subCard(ui.deepSlot, ui.recovery, paddingH = 8, paddingV = 6, bottomMarginDp = 5).apply {
                    addView(ui.iconTextRow("runtime/scenes/scene_cape_beacon_lit_320x240.png", L10n.t("Cape Beacon Lit! ★", "Mercusuar Cape Beacon Menyala! ★"), ui.recovery, bold = true))
                    addView(ui.smallText(L10n.t("+15% coastal seafood prices & Harbor Ferry (10m Wharf ↔ Cape Beacon) active permanently!", "Bonus +15% harga hasil laut & Feri Pelabuhan (10m Dermaga ↔ Mercusuar) aktif permanen!"), ui.paper))
                })
            } else {
                addView(ui.subCard(ui.deepSlot, if (ready) ui.amber else ui.borderDim, paddingH = 8, paddingV = 6, bottomMarginDp = 5).apply {
                    addView(ui.iconTextRow(ItemId.LIGHTHOUSE_LENS.iconAsset, L10n.t("Restore Cape Beacon Lighthouse", "Restorasi Mercusuar Cape Beacon"), ui.amber, bold = true))
                    addView(
                        ui.smallText(
                            "${L10n.itemShortTag(ItemId.LIGHTHOUSE_LENS)} ${state.beaconLens}/1 · ${L10n.itemShortTag(ItemId.MARINE_BRASS)} ${state.beaconBrass}/8 · ${L10n.itemShortTag(ItemId.CLEAR_GLASS)} ${state.beaconGlass}/8 · ${L10n.itemShortTag(ItemId.BATTERY_CELL)} ${state.beaconBattery}/6 · ${L10n.itemShortTag(ItemId.SAILCLOTH)} ${state.beaconSailcloth}/6 · $${state.beaconCash}/$180",
                            ui.paper,
                            bold = true
                        )
                    )
                    if (ready) {
                        addView(ui.primaryButton(L10n.t("Light Cape Beacon · 120m", "Nyalakan Mercusuar · 120m"), compact = true) { cb.onCompleteBeacon() })
                    } else {
                        addView(ui.primaryButton(L10n.t("Contribute Parts & Cash", "Setor Komponen & Uang"), compact = true) { cb.onContributeBeacon() })
                    }
                })
            }

            addView(buildDeepSeaFishTile(ui, state, cb, isCapePrime = true, highTideBonusNote = !GameRules.isLowTide(state)))
            addView(ui.spacer(3))
            addView(
                ui.smallText(
                    L10n.t(
                        "Prime deep-sea ledges: highest Pacific Halibut ($18) odds — boosted during High Tide, PERFECT reel, or with Brass Compass!",
                        "Tebing laut dalam terbaik: peluang Halibut Pasifik ($18) tertinggi — naik saat Air Pasang, PERFECT, atau bawa Kompas Kuningan!"
                    ),
                    ui.recovery
                )
            )
        })
    }

    private fun buildDeepSeaFishTile(
        ui: UiKit,
        state: GameState,
        cb: Callbacks,
        isCapePrime: Boolean,
        highTideBonusNote: Boolean
    ): View {
        val hasRod = GameRules.hasTool(state, ItemId.FISHING_ROD)
        val rodInStash = GameRules.hasToolInStash(state, ItemId.FISHING_ROD)
        val fishCount = if (state.fishedDay == state.day) state.fishCountToday else 0
        val fishCost = GameRules.deepSeaFishStaminaCost(state)
        val title = when {
            !hasRod -> L10n.t("Need Rod", "Butuh Joran")
            isCapePrime -> L10n.t("Deep-Sea Fish ($fishCount/6) ★", "Mancing Laut ($fishCount/6) ★")
            else -> L10n.t("Deep-Sea Fish ($fishCount/6)", "Mancing Laut ($fishCount/6)")
        }
        val subtitle = when {
            !hasRod && rodInStash -> L10n.t("Rod in Stash! Pack first", "Joran di Gudang! Bawa dulu")
            !hasRod -> L10n.t("Need Rod in Pack", "Butuh Joran di Tas")
            highTideBonusNote -> L10n.t("20m · $fishCost⚡ · High Tide ★", "20m · $fishCost⚡ · Pasang ★")
            else -> L10n.t("20m · $fishCost⚡ · Salmon/Halibut", "20m · $fishCost⚡ · Salmon/Halibut")
        }
        return ui.actionTile(
            iconAsset = "runtime/ui/ic_fish_24.png",
            title = title,
            subtitle = subtitle,
            highlight = hasRod && fishCount < 6,
            enabled = !hasRod || (fishCount < 6 && state.stamina >= fishCost),
            onClick = cb.onFishDeepSea
        )
    }

    private fun buildCoastFacilityCard(
        context: Context,
        ui: UiKit,
        state: GameState,
        fac: FacilityId,
        cb: Callbacks,
        bottomMarginDp: Int
    ): View {
        val canBuild = GameRules.canBuildCoastFacility(state, fac)
        val needsRank3 = fac == FacilityId.HARBOR_FERRY && state.civicRank < 3
        val cashCost = GameRules.effectiveBuildCashCost(state, fac.cashCost)
        return ui.subCard(ui.deepSlot, if (canBuild) ui.amber else ui.borderDim, paddingH = 8, paddingV = 6, bottomMarginDp = bottomMarginDp).apply {
            addView(ui.iconTextRow(fac.propAsset, "${L10n.facilityName(fac)} · ${fac.baseMinutes}m", if (canBuild) ui.amber else ui.paper, bold = true, iconSizeDp = 22, textSizeSp = 13f))
            addView(ui.smallText(L10n.facilityEffect(fac), ui.recovery))
            val matScroll = HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = ui.dp(4)
                }
            }
            val matRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            for ((mat, req) in fac.materials) {
                val h = GameRules.totalOwnedStock(state, mat)
                matRow.addView(buildIngredientChip(context, ui, mat.iconAsset, "${L10n.itemShortTag(mat)} $h/$req", h >= req))
            }
            matRow.addView(buildIngredientChip(context, ui, "runtime/ui/ic_cash_24.png", "$${state.cash}/$$cashCost", state.cash >= cashCost))
            matScroll.addView(matRow)
            addView(matScroll)

            val btnLbl = when {
                needsRank3 -> L10n.t("Requires Civic Rank 3 (Now Lv.${state.civicRank})", "Butuh Peringkat Sipil 3 (Kini Lv.${state.civicRank})")
                canBuild -> L10n.t("Build ${L10n.facilityName(fac)} · ${fac.baseMinutes}m ($$cashCost)", "Bangun ${L10n.facilityName(fac)} · ${fac.baseMinutes}m ($$cashCost)")
                else -> L10n.t("Missing materials or cash", "Bahan atau uang belum cukup")
            }
            addView(ui.primaryButton(btnLbl, enabled = canBuild, compact = true) { cb.onBuildCoastFacility(fac) })
        }
    }

    // ==================== MODALS (DIALOGUE, CONFLICT, SHARE, LOOT) ====================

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
        val qInd = GameRules.npcQuestIndicator(state, npc)

        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val headerRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = ui.dp(8)
                }
                addView(ui.portraitImage(npc.portraitAsset(node.expression), 72, 84, npc.displayName))
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    addView(ui.titleText(npc.displayName, ui.amber, sizeSp = 17f))
                    addView(ui.smallText(L10n.npcRole(npc), ui.recovery))
                    addView(ui.iconTextRow("runtime/ui/ic_trust_24.png", "Trust: $trustLabel · ${L10n.questBadgeLabel(qInd)}", ui.paper))
                })
            }
            addView(headerRow)
            addView(ui.bodyText("“${node.line}”", ui.paper, bold = true, sizeSp = 14.5f))

            for ((idx, choice) in node.choices.withIndex()) {
                val btn = if (idx == 0) {
                    ui.primaryButton(choice.text, compact = true) { onChoice(node, choice.outcome) }
                } else {
                    ui.secondaryButton(choice.text, compact = true) { onChoice(node, choice.outcome) }
                }
                addView(btn)
            }
            addView(ui.secondaryButton(L10n.t("Close", "Tutup"), compact = true) { onBack() })
        }
    }

    fun buildJuneShareModal(context: Context, ui: UiKit, state: GameState, cb: Callbacks): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(ui.portraitImage(NpcId.JUNE.portraitAsset("neutral"), 66, 77, NpcId.JUNE.displayName))
            addView(ui.bodyText(
                L10n.t(
                    "June Mercer waits by the door: “We found extra salvage. Keeping your word on the split?”",
                    "June menunggu di pintu: “Kita dapat barang ekstra. Kamu tepati janji bagi hasil?”"
                ),
                ui.paper,
                bold = true,
                sizeSp = 14f
            ))
        }
        addView(row)
        val itemName = L10n.itemName(state.pendingShareItem ?: ItemId.SCRAP)
        addView(ui.primaryButton(L10n.t("Give June 1 $itemName (Trust +1)", "Berikan June 1 $itemName (Trust +1)"), compact = true) { cb.onJuneShareChoice(true) })
        addView(ui.secondaryButton(L10n.t("Keep all (Break promise · Trust -1)", "Ambil semua (Ingkar · Trust -1)"), compact = true) { cb.onJuneShareChoice(false) })
    }

    fun buildConflictModal(context: Context, ui: UiKit, state: GameState, cb: Callbacks): View {
        val conflict = state.pendingConflict!!
        val insight = state.skills[SkillId.INSIGHT] ?: 1
        val pushOdds = GameRules.pushBackSuccessPercent(state)
        val failDmg = if (conflict.braced) 5 else 10
        val rations = state.pack[ItemId.RATION] ?: 0

        val scavExpr = if (conflict.talkTried || conflict.exchanges > 0 || conflict.braced) "guarded" else "neutral"
        val scavPortrait = "runtime/portraits/portrait_scavenger_${scavExpr}_96x112.png"

        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val headerRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(8) }
                addView(ui.portraitImage(scavPortrait, 64, 74, L10n.t("Scavenger", "Pemulung")))
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    addView(ui.iconTextRow("runtime/ui/ic_fight_24.png", L10n.t("Contested Crate (5m / turn)", "Peti Diperebutkan (5m)"), ui.amber, bold = true))
                    addView(ui.smallText(L10n.t("Someone claimed this crate. Choose carefully — Withdraw stays open.", "Ada pemulung mengklaim peti ini. Mundur selalu tersedia."), ui.paper))
                })
            }
            addView(headerRow)
            if (conflict.braced) {
                addView(ui.smallText(L10n.t("Braced: next hit halved to 5 HP.", "Bertahan: serangan berikut dikurangi jadi 5 HP."), ui.recovery, bold = true))
            }

            val talkBtn = if (insight >= 2) {
                ui.actionTile("runtime/ui/ic_insight_24.png", L10n.t("Talk (Peaceful!)", "Bicara (Damai!)"), "Insight $insight · 0 HP", highlight = true, onClick = cb.onConflictTalk)
            } else if (conflict.rationOfferAvailable) {
                ui.actionTile(ItemId.RATION.iconAsset, L10n.t("Trade 1 Ration", "Tukar 1 Ransum"), "${L10n.t("Have", "Punya")} $rations · 5m", highlight = rations > 0, enabled = rations > 0, onClick = cb.onConflictTradeRation)
            } else {
                ui.actionTile("runtime/ui/ic_trust_24.png", L10n.t("Talk (Negotiate)", "Bicara (Nego)"), "5m", onClick = cb.onConflictTalk)
            }
            val pushBtn = ui.actionTile("runtime/ui/ic_fight_24.png", L10n.t("Push Back ($pushOdds%)", "Lawan ($pushOdds%)"), "-${failDmg}HP ${L10n.t("on fail", "jika gagal")}", highlight = true, onClick = cb.onConflictPushBack)
            addView(ui.twoColumnRow(talkBtn, pushBtn, bottomMarginDp = 5))

            val braceBtn = ui.actionTile("runtime/ui/ic_brace_24.png", L10n.t("Brace", "Bertahan"), L10n.t("Cut hit to 5HP", "Luka jadi 5HP"), enabled = !conflict.braced, onClick = cb.onConflictBrace)
            val withdrawBtn = ui.actionTile("runtime/ui/ic_withdraw_24.png", L10n.t("Withdraw", "Mundur"), L10n.t("Safe exit · 5m", "Aman · 5m"), onClick = cb.onConflictWithdraw)
            addView(ui.twoColumnRow(braceBtn, withdrawBtn, bottomMarginDp = 0))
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
        val items = if (fromBoxcar) state.boxcarRemainingItems else (state.yardSpots[spotIndex]?.remainingItems ?: emptyMap())
        val title = if (fromBoxcar) L10n.t("Blue Boxcar Loot", "Loot Gerbong Biru") else "${L10n.t("Yard Crate", "Peti")} #${spotIndex + 1}"
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(ui.iconTextRow("runtime/facilities/prop_crate_open_32.png", title, ui.amber, bold = true))
            addView(ui.smallText(
                "${L10n.t("Pack", "Tas")}: ${GameClock.formatWeightHalfLb(GameRules.packWeightHalfLb(state))}/${GameClock.formatWeightHalfLb(GameRules.packLimitHalfLb(state))} lb · ${L10n.t("Slots", "Kotak")} ${GameRules.packSlotsUsed(state)}/${GameRules.packSlotLimit(state)}",
                ui.recovery
            ))

            if (items.isEmpty()) {
                addView(ui.bodyText(L10n.t("All items collected!", "Semua barang sudah diambil!"), ui.recovery))
                addView(ui.primaryButton(L10n.t("Close", "Tutup"), compact = true) { onClose() })
                return@apply
            }

            addView(ui.primaryButton(L10n.t("Take All That Fits", "Ambil Semua yang Muat"), compact = true) {
                cb.onTakeAllLoot(fromBoxcar, spotIndex)
            })
            for ((item, qty) in items) {
                val maxFit = GameRules.maxQuantityFitInPack(state, item, qty)
                addView(ui.subCard(ui.deepSlot, ui.borderDim, paddingH = 8, paddingV = 6, bottomMarginDp = 4).apply {
                    addView(ui.iconTextRow(item.iconAsset, "${L10n.itemName(item)} ×$qty (${GameClock.formatWeightHalfLb(item.weightHalfLb * qty)} lb)", ui.paper, bold = true))
                    if (maxFit > 0) {
                        addView(ui.secondaryButton("${L10n.t("Take", "Ambil")} $maxFit ${L10n.itemShortTag(item)}", compact = true) {
                            cb.onTakeLoot(fromBoxcar, spotIndex, item, maxFit)
                        })
                    } else {
                        val reason = GameRules.packFitFailureReason(state, item, 1) ?: L10n.t("Pack full", "Tas penuh")
                        addView(ui.smallText(reason, ui.alert))
                    }
                })
            }
            addView(
                ui.twoColumnRow(
                    ui.secondaryButton(L10n.t("Leave Rest", "Tinggalkan"), compact = true) {
                        val hasQuest = ItemId.PUMP_BEARING in items && !GameRules.isPumpRepaired(state)
                        if (hasQuest) {
                            ui.showAccessibleConfirmDialog(
                                title = L10n.t("Leave Pump Bearing?", "Tinggalkan Bearing Pompa?"),
                                message = L10n.t("Pump Bearing is needed for the Irrigation Pump. Leave it anyway?", "Bearing Pompa dibutuhkan untuk Pompa Irigasi. Yakin tinggalkan?"),
                                confirmLabel = L10n.t("Leave", "Tinggalkan"),
                                cancelLabel = L10n.t("Cancel", "Batal")
                            ) {
                                cb.onLeaveLoot(fromBoxcar, spotIndex)
                                onClose()
                            }
                        } else {
                            cb.onLeaveLoot(fromBoxcar, spotIndex)
                            onClose()
                        }
                    },
                    ui.secondaryButton(L10n.t("Close", "Tutup"), compact = true) { onClose() },
                    bottomMarginDp = 0
                )
            )
        }
    }

    private fun isFacilityDirectlyBuildable(state: GameState, fac: FacilityId, useJune: Boolean = false): Boolean {
        if (state.location != LocationId.GARAGE || fac in state.facilities) return false
        if ((fac == FacilityId.IRRIGATION_PUMP || fac == FacilityId.FIELD_CART || fac == FacilityId.SOLAR_LAMP) &&
            FacilityId.WORKBENCH !in state.facilities
        ) return false
        if (fac == FacilityId.FIELD_CART) {
            val mech = state.skills[SkillId.MECHANICS] ?: 1
            if (!useJune && mech < 2) return false
            if (useJune && !GameRules.canUseJuneCartService(state)) return false
        }
        val rawCashCost = if (fac == FacilityId.FIELD_CART) GameRules.fieldCartCashCost(state, useJune) else fac.cashCost
        val cashCost = GameRules.effectiveBuildCashCost(state, rawCashCost)
        if (state.cash < cashCost) return false
        return fac.materials.all { (item, req) -> GameRules.stashStockOf(state, item) >= req }
    }
}
