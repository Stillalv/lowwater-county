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
import com.lowwatercounty.game.sim.SkillId
import com.lowwatercounty.game.sim.SupplyRewardChoice

object LocationScreenBuilder {

    data class AreaUiState(
        val garageSubTab: Int = 0, // 0 = Home & Garden, 1 = Cook & Craft, 2 = Build
        val garageCookCraftMode: Int = 0, // 0 = Cook, 1 = Craft Gear
        val selectedCookRecipe: CookRecipeId = CookRecipeId.CAMP_STEW,
        val selectedCraftRecipe: CraftToolRecipe = CraftToolRecipe.FISHING_ROD,
        val selectedBuildFacility: FacilityId = FacilityId.GARDEN_BED,
        val marketSubTab: Int = 0, // 0 = Buy & Aid, 1 = Sell, 2 = Jobs & Bridge
        val selectedSellItem: ItemId? = null,
        val railSubTab: Int = 0, // 0 = Search, 1 = Fish
        val damSubTab: Int = 0 // 0 = Salvage & Fish, 1 = Hydro Power
    )

    data class Callbacks(
        val onUpdateAreaUi: (AreaUiState) -> Unit,
        val onListenRadio: () -> Unit,
        val onExploreFreely: () -> Unit,
        val onOpenDialogue: (NpcId) -> Unit,
        val onRest: () -> Unit,
        val onSleep: () -> Unit,
        val onEatItem: (ItemId) -> Unit,
        val onDrinkRainBarrel: () -> Unit,
        val onUnloadAll: () -> Unit,
        val onBuildFacility: (FacilityId, Boolean) -> Unit,
        val onUnloadAndBuildFacility: (FacilityId, Boolean) -> Unit,
        val onCookRecipe: (CookRecipeId) -> Unit,
        val onCraftTool: (CraftToolRecipe) -> Unit,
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
        val onSetSnare: () -> Unit,
        val onCheckSnare: () -> Unit,
        val onSalvageDam: () -> Unit,
        val onContributeDam: () -> Unit,
        val onCompleteDam: () -> Unit,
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
        val onRescue: () -> Unit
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

            // Pinned right quick button: Radio at Garage, Go Home elsewhere
            if (state.location == LocationId.GARAGE) {
                val radioNeeds = "tutorial.radio_heard" !in state.flags || GameRules.allActiveEvents(state).isNotEmpty()
                row.addView(buildQuickActionBtn(context, ui, "runtime/ui/ic_radio_24.png", "Radio", highlight = radioNeeds, enabled = true) {
                    cb.onListenRadio()
                })
            } else {
                val homePlan = GameRules.walkPlan(state, LocationId.GARAGE)
                val canHome = state.stamina >= homePlan.totalStamina && state.health > 0
                row.addView(buildQuickActionBtn(context, ui, "runtime/ui/ic_base_24.png", "${L10n.t("Home", "Pulang")} ${homePlan.totalMinutes}m", highlight = false, enabled = canHome) {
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

        // 3. Location-specific fixed-frame Action Dock
        when (state.location) {
            LocationId.GARAGE -> buildGarageDock(context, ui, state, areaUi, cb, root)
            LocationId.MARKET -> buildMarketDock(context, ui, state, areaUi, cb, root)
            LocationId.QUARRY -> buildQuarryDock(ui, state, cb, root)
            LocationId.RAIL_YARD -> buildRailYardDock(ui, state, areaUi, cb, root)
            LocationId.WOODS -> buildWoodsDock(ui, state, cb, root)
            LocationId.DAM -> buildDamDock(ui, state, areaUi, cb, root)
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
        val canBuildNow = listOf(
            FacilityId.GARDEN_BED, FacilityId.WORKBENCH, FacilityId.IRRIGATION_PUMP,
            FacilityId.STASH_SHELVES, FacilityId.FIELD_CART, FacilityId.CAMP_STOVE,
            FacilityId.RAIN_BARREL, FacilityId.SOLAR_LAMP
        ).any { it !in state.facilities && (isFacilityDirectlyBuildable(state, it) || GameRules.canBuildFacilityAfterUnload(state, it)) }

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
                    val restTile = ui.actionTile(
                        iconAsset = "runtime/ui/ic_rested_24.png",
                        title = L10n.t("Rest · 30m", "Istirahat · 30m"),
                        subtitle = L10n.t("+20⚡ · dry off", "+20⚡ · kering"),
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

                    // Row 2: Unload Loot / Rain Barrel + Garden 1-Tap Control!
                    val packLootUnits = state.pack.entries.filter { !it.key.isEquipTool }.sumOf { it.value }
                    val barrelReady = FacilityId.RAIN_BARREL in state.facilities && state.rainBarrelFilled && state.rainBarrelUsedDay != state.day
                    val leftTile = if (packLootUnits > 0) {
                        ui.actionTile(
                            iconAsset = "runtime/ui/ic_stash_24.png",
                            title = L10n.t("Unload ($packLootUnits)", "Simpan ($packLootUnits)"),
                            subtitle = L10n.t("Loot to Stash · Free", "Loot ke Gudang · Gratis"),
                            highlight = true,
                            onClick = cb.onUnloadAll
                        )
                    } else if (barrelReady) {
                        ui.actionTile(
                            iconAsset = "runtime/ui/ic_water_can_24.png",
                            title = L10n.t("Rain Barrel", "Minum Air"),
                            subtitle = L10n.t("+15 Hunger · +10⚡", "+15 Lapar · +10⚡"),
                            highlight = true,
                            onClick = cb.onDrinkRainBarrel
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
                            highlight = isFacilityDirectlyBuildable(state, FacilityId.GARDEN_BED),
                            onClick = { cb.onUpdateAreaUi(areaUi.copy(garageSubTab = 2, selectedBuildFacility = FacilityId.GARDEN_BED)) }
                        )
                    } else {
                        val g = state.garden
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
                            g.growthTicks >= 2 -> ui.actionTile(
                                iconAsset = "runtime/ui/ic_harvest_24.png",
                                title = L10n.t("Harvest ×3!", "Panen ×3!"),
                                subtitle = L10n.t("Ripe! 10m / 2⚡", "Matang! 10m / 2⚡"),
                                highlight = true,
                                enabled = state.stamina >= 2,
                                onClick = cb.onHarvestPlot
                            )
                            !g.wateredToday -> ui.actionTile(
                                iconAsset = "runtime/ui/ic_water_can_24.png",
                                title = L10n.t("Water Plot", "Siram Kebun"),
                                subtitle = "${g.growthTicks}/2 · 10m / 2⚡",
                                highlight = true,
                                enabled = state.stamina >= 2,
                                onClick = cb.onWaterPlot
                            )
                            else -> ui.actionTile(
                                iconAsset = "runtime/ui/ic_check_24.png",
                                title = L10n.t("Watered (${g.growthTicks}/2)", "Disiram (${g.growthTicks}/2)"),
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
                // Standard RPG Cook & Craft Station:
                // - All recipes remain tappable to inspect live ingredient checklists
                // - Blueprints unlock Gear permanently (1x learn -> craft repeatedly forever as long as materials exist!)
                val hasStove = FacilityId.CAMP_STOVE in state.facilities
                val hasBench = FacilityId.WORKBENCH in state.facilities
                root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
                    addView(
                        ui.segmentedTabs(
                            labels = listOf(
                                L10n.t("Cook & Meds", "Masak & Obat"),
                                L10n.t(
                                    "Craft Gear (${state.unlockedBlueprints.size}/${CraftToolRecipe.entries.size})",
                                    "Craft Alat (${state.unlockedBlueprints.size}/${CraftToolRecipe.entries.size})"
                                )
                            ),
                            selectedIndex = areaUi.garageCookCraftMode.coerceIn(0, 1)
                        ) { m -> cb.onUpdateAreaUi(areaUi.copy(garageCookCraftMode = m)) }
                    )

                    if (areaUi.garageCookCraftMode == 0) {
                        val selected = areaUi.selectedCookRecipe
                        // 1. Always-clickable 3-recipe selector row
                        val selectorTiles = CookRecipeId.entries.map { r ->
                            val isSel = r == selected
                            val stationOk = (!r.requiresStove || hasStove) && (r.requiresStove || hasStove || hasBench)
                            val matsOk = r.ingredients.all { (item, qty) -> GameRules.totalOwnedStock(state, item) >= qty }
                            val ready = stationOk && matsOk
                            LinearLayout(context).apply {
                                orientation = LinearLayout.VERTICAL
                                gravity = Gravity.CENTER
                                isClickable = true
                                isFocusable = true
                                minimumHeight = ui.dp(56)
                                contentDescription = "Select cook recipe ${r.outputItem.displayName}"
                                background = ui.pixelSubCardDrawable(selected = isSel, withRipple = true)
                                setPadding(ui.dp(6), ui.dp(5), ui.dp(6), ui.dp(5))
                                addView(ui.pixelIcon(r.outputItem.iconAsset, 24).apply {
                                    (layoutParams as LinearLayout.LayoutParams).bottomMargin = ui.dp(2)
                                })
                                addView(TextView(context).apply {
                                    text = "${r.outputQty}× ${L10n.itemShortTag(r.outputItem)}"
                                    gravity = Gravity.CENTER
                                    setTextColor(if (isSel) ui.amber else ui.paper)
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                                    ui.applyFont(this, bold = true)
                                    maxLines = 1
                                    ellipsize = TextUtils.TruncateAt.END
                                })
                                addView(TextView(context).apply {
                                    text = when {
                                        ready -> L10n.t("✓ Ready", "✓ Siap")
                                        !stationOk -> L10n.t("Stove", "Kompor")
                                        else -> L10n.t("Missing", "Kurang")
                                    }
                                    gravity = Gravity.CENTER
                                    setTextColor(when {
                                        ready -> ui.recovery
                                        !stationOk -> ui.amber
                                        else -> ui.disabledText
                                    })
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                                    ui.applyFont(this, bold = ready)
                                    maxLines = 1
                                })
                                setOnClickListener {
                                    ui.haptic(it)
                                    cb.onUpdateAreaUi(areaUi.copy(selectedCookRecipe = r))
                                }
                            }
                        }
                        addView(ui.threeColumnRow(selectorTiles, bottomMarginDp = 6))

                        // 2. Selected Cook Recipe Detail Card with Live Ingredient Checklist
                        val stationOk = (!selected.requiresStove || hasStove) && (selected.requiresStove || hasStove || hasBench)
                        val matsOk = selected.ingredients.all { (item, qty) -> GameRules.totalOwnedStock(state, item) >= qty }
                        val canCook = stationOk && matsOk
                        val ownedOut = GameRules.totalOwnedStock(state, selected.outputItem)

                        addView(ui.subCard(ui.deepSlot, if (canCook) ui.amber else ui.borderDim, paddingH = 9, paddingV = 7, bottomMarginDp = 0).apply {
                            // Header: icon + name + informational Owned badge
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
                                addView(ui.pillBadge(
                                    L10n.t("Owned: $ownedOut", "Dimiliki: $ownedOut"),
                                    ui.deepSlot,
                                    ui.paper
                                ))
                            })

                            // Live ingredient checklist strip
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
                                val ok = have >= req
                                ingRow.addView(buildIngredientChip(context, ui, ing.iconAsset, "${L10n.itemShortTag(ing)} $have/$req", ok))
                            }
                            ingScroll.addView(ingRow)
                            addView(ingScroll)

                            // Action button (always craftable repeatedly whenever ingredients & station are ready!)
                            if (!stationOk) {
                                val targetFac = if (selected.requiresStove) FacilityId.CAMP_STOVE else FacilityId.WORKBENCH
                                addView(ui.secondaryButton(
                                    L10n.t("Build ${L10n.facilityName(targetFac)} first →", "Bangun ${L10n.facilityName(targetFac)} dulu →"),
                                    compact = true
                                ) {
                                    cb.onUpdateAreaUi(areaUi.copy(garageSubTab = 2, selectedBuildFacility = targetFac))
                                })
                            } else {
                                val verb = if (selected == CookRecipeId.FIELD_BANDAGE) {
                                    L10n.t("Craft", "Buat")
                                } else {
                                    L10n.t("Cook", "Masak")
                                }
                                val btnLabel = if (matsOk) {
                                    "$verb ×${selected.outputQty} · ${selected.minutes}m"
                                } else {
                                    L10n.t("Need more ingredients", "Bahan belum lengkap")
                                }
                                addView(ui.primaryButton(btnLabel, enabled = matsOk, compact = true) {
                                    cb.onCookRecipe(selected)
                                }.apply {
                                    contentDescription = "Confirm Cook Recipe"
                                })
                            }
                        })
                    } else {
                        val selected = areaUi.selectedCraftRecipe
                        // 1. Always-clickable 5-gear RPG Workbench recipe strip (single compact 58dp row!)
                        val recipeRow = LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            isBaselineAligned = false
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply { bottomMargin = ui.dp(6) }
                        }
                        CraftToolRecipe.entries.forEachIndexed { idx, r ->
                            val isSel = r == selected
                            val learned = GameRules.hasBlueprintLearned(state, r.tool)
                            val holdsScroll = !learned && GameRules.ownsBlueprintItem(state, r.blueprintItem)
                            val matsReady = learned && hasBench && state.cash >= r.cashCost &&
                                r.materials.all { (item, qty) -> GameRules.totalOwnedStock(state, item) >= qty }
                            val iconPath = if (holdsScroll) r.blueprintItem.iconAsset else r.tool.iconAsset
                            val tile = LinearLayout(context).apply {
                                orientation = LinearLayout.VERTICAL
                                gravity = Gravity.CENTER
                                isClickable = true
                                isFocusable = true
                                minimumHeight = ui.dp(58)
                                contentDescription = "Select craft recipe ${r.tool.displayName}"
                                background = ui.pixelSubCardDrawable(selected = isSel, withRipple = true)
                                setPadding(ui.dp(3), ui.dp(5), ui.dp(3), ui.dp(5))
                                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                                    if (idx > 0) marginStart = ui.dp(3)
                                }
                                addView(ui.pixelIcon(iconPath, 24).apply {
                                    alpha = if (learned || holdsScroll) 1f else 0.45f
                                    (layoutParams as LinearLayout.LayoutParams).bottomMargin = ui.dp(2)
                                })
                                addView(TextView(context).apply {
                                    text = L10n.itemShortTag(r.tool)
                                    gravity = Gravity.CENTER
                                    setTextColor(if (isSel) ui.amber else if (learned) ui.paper else ui.disabledText)
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                                    ui.applyFont(this, bold = isSel || learned)
                                    maxLines = 1
                                    ellipsize = TextUtils.TruncateAt.END
                                })
                                addView(TextView(context).apply {
                                    text = when {
                                        matsReady -> "✓"
                                        holdsScroll -> "BP!"
                                        !learned -> "🔒"
                                        else -> "·"
                                    }
                                    gravity = Gravity.CENTER
                                    setTextColor(when {
                                        matsReady -> ui.recovery
                                        holdsScroll -> ui.amber
                                        else -> ui.disabledText
                                    })
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                                    ui.applyFont(this, bold = matsReady || holdsScroll)
                                    maxLines = 1
                                })
                                setOnClickListener {
                                    ui.haptic(it)
                                    cb.onUpdateAreaUi(areaUi.copy(selectedCraftRecipe = r))
                                }
                            }
                            recipeRow.addView(tile)
                        }
                        addView(recipeRow)

                        // 2. Selected Gear Craft Detail Card (1x Blueprint -> unlimited repeat crafting whenever materials exist!)
                        val learned = GameRules.hasBlueprintLearned(state, selected.tool)
                        val holdsScroll = !learned && GameRules.ownsBlueprintItem(state, selected.blueprintItem)
                        val matsOk = selected.materials.all { (item, qty) -> GameRules.totalOwnedStock(state, item) >= qty }
                        val cashOk = state.cash >= selected.cashCost
                        val canCraftNow = learned && hasBench && matsOk && cashOk
                        val ownedTotal = GameRules.totalOwnedStock(state, selected.tool)

                        addView(ui.subCard(ui.deepSlot, if (canCraftNow || holdsScroll) ui.amber else ui.borderDim, paddingH = 9, paddingV = 7, bottomMarginDp = 0).apply {
                            // Header: icon + full gear name + weight/sell + informational Owned badge (never locks!)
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
                                addView(ui.pillBadge(
                                    L10n.t("Owned: $ownedTotal", "Dimiliki: $ownedTotal"),
                                    ui.deepSlot,
                                    ui.paper
                                ))
                            })

                            // Blueprint 1-time unlock status banner (only shown while locked)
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

                            // Live Materials + Cash checklist (always visible so player can plan ahead!)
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

                            // Primary Craft button (enabled repeatedly whenever Workbench + Blueprint + Materials + Cash are ready!)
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
                                ) {
                                    cb.onCraftTool(selected)
                                }.apply { contentDescription = "Confirm Craft Gear" })
                                !learned -> addView(ui.secondaryButton(
                                    L10n.t("🔒 Locked · Tap for Blueprint hint", "🔒 Terkunci · Ketuk info Blueprint"),
                                    enabled = true,
                                    compact = true
                                ) {
                                    cb.onCraftTool(selected)
                                }.apply { contentDescription = "Confirm Craft Gear" })
                                !matsOk || !cashOk -> addView(ui.primaryButton(
                                    L10n.t("Missing materials or cash", "Bahan atau uang belum cukup"),
                                    enabled = false,
                                    compact = true
                                ) {}.apply { contentDescription = "Confirm Craft Gear" })
                                else -> addView(ui.primaryButton(
                                    L10n.t(
                                        "Craft ×1 · ${selected.minutes}m ($${selected.cashCost})",
                                        "Craft ×1 · ${selected.minutes}m ($${selected.cashCost})"
                                    ),
                                    enabled = true,
                                    compact = true
                                ) {
                                    cb.onCraftTool(selected)
                                }.apply { contentDescription = "Confirm Craft Gear" })
                            }
                        })
                    }
                })
            }

            else -> {
                // Build Sub-tab (all 8 Garage facilities with scrollable pill bar + single detail frame)
                val facilities = listOf(
                    FacilityId.GARDEN_BED, FacilityId.WORKBENCH, FacilityId.IRRIGATION_PUMP,
                    FacilityId.CAMP_STOVE, FacilityId.RAIN_BARREL, FacilityId.STASH_SHELVES,
                    FacilityId.FIELD_CART, FacilityId.SOLAR_LAMP
                )
                val selected = areaUi.selectedBuildFacility.takeIf { it in facilities } ?: FacilityId.GARDEN_BED
                root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
                    val pillScroll = HorizontalScrollView(context).apply {
                        isHorizontalScrollBarEnabled = false
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = ui.dp(6)
                        }
                    }
                    val pillRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
                    for ((idx, fac) in facilities.withIndex()) {
                        val isSel = fac == selected
                        val built = fac in state.facilities
                        val ready = !built && (isFacilityDirectlyBuildable(state, fac) || GameRules.canBuildFacilityAfterUnload(state, fac))
                        val label = (if (built) "✓ " else if (ready) "★ " else "") + L10n.facilityName(fac)
                        pillRow.addView(TextView(context).apply {
                            text = label
                            setTextColor(if (isSel) ui.riverInk else if (built) ui.recovery else ui.paper)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                            ui.applyFont(this, bold = true)
                            background = ui.pixelPillDrawable(
                                if (isSel) UiKit.PillStyle.AMBER else if (ready) UiKit.PillStyle.GREEN else UiKit.PillStyle.DARK,
                                withRipple = true
                            )
                            setPadding(ui.dp(10), ui.dp(6), ui.dp(10), ui.dp(6))
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                                if (idx > 0) marginStart = ui.dp(4)
                            }
                            setOnClickListener {
                                ui.haptic(it)
                                cb.onUpdateAreaUi(areaUi.copy(selectedBuildFacility = fac))
                            }
                        })
                    }
                    pillScroll.addView(pillRow)
                    addView(pillScroll)

                    val built = selected in state.facilities
                    val dur = GameRules.buildDurationMinutes(state, selected)
                    addView(ui.iconTextRow(selected.propAsset, "${L10n.facilityName(selected)} ($dur mnt)", if (built) ui.recovery else ui.amber, bold = true))
                    addView(ui.smallText(L10n.facilityEffect(selected), ui.paper))

                    if (built) {
                        addView(ui.iconTextRow("runtime/ui/ic_check_24.png", L10n.t("Built at Mercer Garage!", "Sudah terpasang di garasi!"), ui.recovery, bold = true))
                    } else {
                        val reqLine = selected.materials.entries.joinToString(" · ") { (it, req) ->
                            "${L10n.itemShortTag(it)} ${GameRules.totalOwnedStock(state, it)}/$req"
                        } + " · $${state.cash}/$${selected.cashCost}"
                        addView(ui.smallText(reqLine, ui.amber, bold = true))

                        val directOk = isFacilityDirectlyBuildable(state, selected)
                        val unloadOk = GameRules.canBuildFacilityAfterUnload(state, selected)
                        if (selected == FacilityId.FIELD_CART && (state.skills[SkillId.MECHANICS] ?: 1) < 2) {
                            val juneDirect = isFacilityDirectlyBuildable(state, selected, useJune = true)
                            val juneUnload = GameRules.canBuildFacilityAfterUnload(state, selected, useJuneService = true)
                            addView(
                                ui.primaryButton(
                                    L10n.t("Build with June (+$5) · ${dur}m", "Rakit dibantu June (+$5) · ${dur}m"),
                                    enabled = juneDirect || juneUnload,
                                    compact = true
                                ) {
                                    if (juneDirect) cb.onBuildFacility(selected, true) else cb.onUnloadAndBuildFacility(selected, true)
                                }
                            )
                        } else {
                            val btnText = when {
                                directOk -> L10n.t("Build · $dur min", "Bangun · $dur mnt")
                                unloadOk -> L10n.t("Unload & Build · $dur min", "Simpan & Bangun · $dur mnt")
                                else -> L10n.t("Missing materials / Workbench", "Bahan / Meja Kerja belum cukup")
                            }
                            addView(ui.primaryButton(btnText, enabled = directOk || unloadOk, compact = true) {
                                if (directOk) cb.onBuildFacility(selected, false) else cb.onUnloadAndBuildFacility(selected, false)
                            })
                        }
                    }
                })
            }
        }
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

    private fun cookEffectSummary(item: ItemId): String = when (item) {
        ItemId.CAMP_STEW -> L10n.t("+75% Hung · +35⚡ · +15HP · Sell $14", "+75% Lapar · +35⚡ · +15HP · Jual $14")
        ItemId.SMOKED_FISH -> L10n.t("+45% Hung · +22⚡ · Sell $8", "+45% Lapar · +22⚡ · Jual $8")
        ItemId.BANDAGE -> L10n.t("+30 HP · Cures Bruised · Sell $5", "+30 HP · Sembuh Bruised · Jual $5")
        else -> L10n.itemDescription(item)
    }

    private fun gearShortRole(tool: ItemId): String = when (tool) {
        ItemId.FISHING_ROD -> L10n.t("Fish at Rail & Dam", "Mancing Rail & Bendungan")
        ItemId.SNARE_TRAP -> L10n.t("Passive Woods trap", "Jerat pasif Hutan")
        ItemId.RAINCOAT -> L10n.t("Immune to Soaked", "Kebal Basah/Hujan")
        ItemId.IRON_AXE -> L10n.t("-2⚡ & +1 Planks", "-2⚡ & +1 Papan")
        ItemId.LANTERN -> L10n.t("+1 Dam salvage", "+1 Salvage Bendungan")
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
                    val buyRow1 = listOf(ItemId.SEED_PACKET, ItemId.RATION, ItemId.BERRIES).map { item ->
                        val p = item.buyPrice ?: 0
                        val ok = staffed && state.cash >= p && GameRules.canFitInPack(state, item, 1)
                        ui.compactGridTile(item.iconAsset, L10n.itemShortTag(item), "$$p", enabled = ok) { cb.onBuyMarket(item, 1) }
                    }
                    addView(ui.threeColumnRow(buyRow1, bottomMarginDp = 5))

                    val bandageOk = staffed && state.cash >= 6 && GameRules.canFitInPack(state, ItemId.BANDAGE, 1)
                    val bearingOk = staffed && state.cash >= 12 && GameRules.canFitInPack(state, ItemId.PUMP_BEARING, 1)
                    val barterOk = staffed && GameRules.canExchangeProduceForRation(state)
                    val freeAid = "mae.free_aid_available" in state.flags
                    val aidNeed = state.health < GameState.MAX_HEALTH || state.bruised
                    val aidOk = staffed && aidNeed && (freeAid || state.cash >= 4)

                    val buyRow2 = listOf(
                        ui.compactGridTile(ItemId.BANDAGE.iconAsset, L10n.itemShortTag(ItemId.BANDAGE), "$6 · +30HP", enabled = bandageOk) { cb.onBuyMarket(ItemId.BANDAGE, 1) },
                        ui.compactGridTile(ItemId.PUMP_BEARING.iconAsset, "Bearing", "$12", enabled = bearingOk) { cb.onBuyMarket(ItemId.PUMP_BEARING, 1) },
                        ui.compactGridTile("runtime/ui/ic_first_aid_24.png", L10n.t("First Aid", "P3K Mae"), if (freeAid) "FREE" else "$4", highlight = aidOk, enabled = aidOk) { cb.onFirstAid() }
                    )
                    addView(ui.threeColumnRow(buyRow2, bottomMarginDp = 4))
                    if ((state.pack[ItemId.PRODUCE] ?: 0) > 0) {
                        addView(ui.secondaryButton(L10n.t("Barter: 1 Valley Tomato → 1 Canned Ration", "Tukar: 1 Tomat Lembah → 1 Ransum Kaleng"), enabled = barterOk, compact = true) { cb.onExchangeProduce() })
                    }
                })
            }

            1 -> {
                root.addView(ui.panel(paddingH = 8, paddingV = 7, bottomMarginDp = 4).apply {
                    addView(ui.smallText(if (staffed) L10n.t("Sell from Pack (Counter Open) — tap item to sell 1 or all", "Jual dari Tas (Kasir Buka) — pilih item lalu jual 1 / semua") else L10n.t("Sell via Drop Box (24/7) — tap item to sell 1 or all", "Jual lewat Kotak Drop (24 Jam) — pilih item lalu jual 1 / semua"), ui.recovery))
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
                                val p = item.sellPrice ?: 0
                                val isSel = item == selectedSell
                                ui.compactGridTile(item.iconAsset, "${L10n.itemShortTag(item)} ×$qty", "$$p/ea", highlight = isSel) {
                                    cb.onUpdateAreaUi(areaUi.copy(selectedSellItem = item))
                                }
                            }
                            addView(ui.threeColumnRow(tiles, bottomMarginDp = 4))
                            i += 3
                        }

                        // Compact Sell 1 / Sell All action bar for selected item (prevents accidental stack dump!)
                        val selQty = state.pack[selectedSell] ?: 0
                        val selPrice = selectedSell.sellPrice ?: 0
                        if (selQty > 0 && selPrice > 0) {
                            addView(ui.subCard(ui.deepSlot, ui.amber, paddingH = 8, paddingV = 6, bottomMarginDp = 0).apply {
                                addView(
                                    ui.iconTextRow(
                                        selectedSell.iconAsset,
                                        "${L10n.itemName(selectedSell)} (×$selQty · $$selPrice/ea)",
                                        ui.amber,
                                        bold = true,
                                        iconSizeDp = 20,
                                        textSizeSp = 13f
                                    )
                                )
                                val sellOneBtn = ui.primaryButton(
                                    L10n.t("Sell 1 (+$$selPrice)", "Jual 1 (+$$selPrice)"),
                                    compact = true
                                ) { cb.onSellMarket(selectedSell, 1) }
                                if (selQty > 1) {
                                    val sellAllBtn = ui.secondaryButton(
                                        L10n.t("Sell All ×$selQty (+$${selPrice * selQty})", "Jual Semua ×$selQty (+$${selPrice * selQty})"),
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
                    val doneToday = state.dailyJobCompletedDay == state.day
                    val have = state.pack[job.item] ?: 0
                    val jobTitle = if (L10n.isId()) job.titleId else job.titleEn
                    addView(ui.subCard(ui.deepSlot, if (!doneToday && have >= job.qty) ui.recovery else ui.borderDim, paddingH = 8, paddingV = 6, bottomMarginDp = 5).apply {
                        addView(ui.iconTextRow(job.item.iconAsset, "${L10n.t("Daily Job", "Kontrak Harian")}: $jobTitle ($${job.cashReward})", ui.amber, bold = true))
                        if (doneToday) {
                            addView(ui.smallText(L10n.t("Completed today! New contract tomorrow.", "Selesai hari ini! Kontrak baru besok."), ui.recovery))
                        } else {
                            addView(
                                ui.primaryButton(
                                    L10n.t("Deliver ${job.qty}× ${L10n.itemShortTag(job.item)} ($have/${job.qty}) → +$${job.cashReward}", "Serahkan ${job.qty}× ${L10n.itemShortTag(job.item)} ($have/${job.qty}) → +$${job.cashReward}"),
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
                                ui.primaryButton("3 ${L10n.itemShortTag(ItemId.LUMBER)} ($lum/3) → $8", enabled = lum >= 3, compact = true) { cb.onDeliverMarketRun() },
                                bottomMarginDp = 5
                            )
                        )
                    }

                    // 3. County Footbridge / Supply Order
                    if (!GameRules.isBridgeOpen(state)) {
                        val unlocked = GameRules.isPumpRepaired(state) && state.harvestCount >= 1
                        addView(ui.smallText(
                            if (unlocked) "Footbridge: L ${state.footbridgeLumber}/12 · S ${state.footbridgeStone}/8 · Sc ${state.footbridgeScrap}/6 · $${state.footbridgeCash}/$35"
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
                            SupplyRewardChoice.CASH_PAYOUT -> "$10"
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
            val tiles = listOf(ItemId.LUMBER, ItemId.SCRAP, ItemId.STONE).map { mat ->
                val qty = if (mat == ItemId.LUMBER && hasHatchet) 3 else 2
                val fits = GameRules.canFitInPack(state, mat, 2)
                val ok = fits && state.stamina >= cost
                ui.compactGridTile(
                    iconAsset = mat.iconAsset,
                    title = "${L10n.itemShortTag(mat)} ×$qty",
                    subtitle = "+${GameClock.formatWeightHalfLb(mat.weightHalfLb * qty)}lb",
                    highlight = ok,
                    enabled = ok
                ) { cb.onMineQuarry(mat) }
            }
            addView(ui.threeColumnRow(tiles, bottomMarginDp = 4))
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
            val rainInfo = when {
                state.weather == com.lowwatercounty.game.sim.WeatherType.RAIN && !GameRules.hasRainProtection(state) && GameRules.hasToolInStash(state, ItemId.RAINCOAT) ->
                    L10n.t("Coat in Stash! Pack it", "Jas Hujan di Gudang!")
                state.weather == com.lowwatercounty.game.sim.WeatherType.RAIN && !GameRules.hasRainProtection(state) ->
                    L10n.t("Rain: carry Oilskin Coat!", "Hujan: bawa Jas Hujan!")
                !GameRules.hasTool(state, ItemId.IRON_AXE) && GameRules.hasToolInStash(state, ItemId.IRON_AXE) ->
                    L10n.t("Hatchet is in Stash!", "Kapak Tempa di Gudang!")
                else -> L10n.t("Berries, Yarrow & Mush.", "Beri, Yarrow & Jamur")
            }
            val infoTile = ui.actionTile(
                iconAsset = state.weather.iconAsset,
                title = L10n.weatherName(state.weather),
                subtitle = rainInfo,
                enabled = false
            ) {}
            addView(ui.twoColumnRow(snareTile, infoTile, bottomMarginDp = 0))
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
                    title = if (hasRod) L10n.t("Fish ($fishCount/4)", "Pancing ($fishCount/4)") else L10n.t("Need Rod", "Butuh Joran"),
                    subtitle = when {
                        hasRod -> L10n.t("20m · $fishCost⚡ · Catfish/Perch", "20m · $fishCost⚡ · Lele/Perch")
                        rodInStash -> L10n.t("In Stash! Pack first", "Di Gudang! Bawa dulu")
                        else -> L10n.t("Need Rod in Pack", "Butuh Joran di Tas")
                    },
                    highlight = hasRod && fishCount < 4,
                    enabled = !hasRod || (fishCount < 4 && state.stamina >= fishCost),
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
                    addView(ui.iconTextRow("runtime/ui/ic_check_24.png", L10n.t("Old Hydro Dam Powered!", "Listrik Bendungan Hidup!"), ui.recovery, bold = true))
                    addView(ui.smallText(L10n.t("All valley lights are on and Garage builds are 5 min faster permanently.", "Lampu lembah menyala dan bangun garasi permanen lebih cepat 5 menit."), ui.paper))
                } else {
                    addView(ui.iconTextRow(ItemId.TURBINE_FUSE.iconAsset, L10n.t("Restore Old Hydro Dam Power", "Nyalakan Listrik Bendungan"), ui.amber, bold = true))
                    addView(ui.smallText(
                        "Fuse ${state.damFuse}/1 · Copper ${state.damCopper}/6 · Battery ${state.damBattery}/4 · Scrap ${state.damScrap}/8 · $${state.damCash}/$40",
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
            addView(ui.iconTextRow("runtime/ui/ic_fish_24.png", L10n.t("River Pier ($count/4 today)$primeBadge", "Dermaga Sungai ($count/4 hari ini)$primeBadge"), ui.amber, bold = true))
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
                addView(ui.smallText(L10n.t("1 cast = 1 fish (Bluegill, Catfish, Rare Yellow Perch). Rain/Dusk boosts Catfish; Dam & PERFECT boost Perch!", "1 lempar = 1 ikan (Bluegill, Lele, Perch Langka). Hujan/Sore naikkan Lele; Bendungan & PERFECT naikkan Perch!"), ui.recovery))
                addView(
                    ui.primaryButton(
                        L10n.t("Cast Line · 20m / $cost⚡", "Lempar Kail · 20m / $cost⚡"),
                        enabled = count < 4 && state.stamina >= cost,
                        compact = true
                    ) { cb.onFishAtWater() }
                )
            }
        })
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
        val cashCost = if (fac == FacilityId.FIELD_CART) GameRules.fieldCartCashCost(state, useJune) else fac.cashCost
        if (state.cash < cashCost) return false
        return fac.materials.all { (item, req) -> GameRules.stashStockOf(state, item) >= req }
    }
}
