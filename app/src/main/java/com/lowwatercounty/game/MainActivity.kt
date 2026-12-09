package com.lowwatercounty.game

import android.graphics.Typeface
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.lowwatercounty.game.data.SaveLoadResult
import com.lowwatercounty.game.data.SaveRepository
import com.lowwatercounty.game.data.UserPrefs
import com.lowwatercounty.game.media.PixelAssetStore
import com.lowwatercounty.game.media.SoundController
import com.lowwatercounty.game.sim.ActionOutcome
import com.lowwatercounty.game.sim.FacilityId
import com.lowwatercounty.game.sim.GameClock
import com.lowwatercounty.game.sim.GameEngine
import com.lowwatercounty.game.sim.GameRules
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.HintId
import com.lowwatercounty.game.sim.ItemId
import com.lowwatercounty.game.sim.LocationId
import com.lowwatercounty.game.sim.NpcId
import com.lowwatercounty.game.sim.SfxCue
import com.lowwatercounty.game.ui.CharacterScreenBuilder
import com.lowwatercounty.game.ui.LocationScreenBuilder
import com.lowwatercounty.game.ui.MapAndPackScreenBuilder
import com.lowwatercounty.game.ui.SceneCanvasView
import com.lowwatercounty.game.ui.SettingsScreenBuilder
import com.lowwatercounty.game.ui.UiKit
import com.lowwatercounty.game.updater.GitHubApkUpdater
import com.lowwatercounty.game.updater.UpdateUiState

class MainActivity : AppCompatActivity() {

    private enum class MainTab { BASE, MAP, PACK }
    private sealed class OverlayScreen {
        data object None : OverlayScreen()
        data class Dialogue(val npc: NpcId) : OverlayScreen()
        data object Character : OverlayScreen()
        data object Settings : OverlayScreen()
    }

    private lateinit var prefs: UserPrefs
    private lateinit var saveRepo: SaveRepository
    private lateinit var assetsStore: PixelAssetStore
    private lateinit var sound: SoundController
    private lateinit var ui: UiKit
    private lateinit var updater: GitHubApkUpdater

    private var gameState: GameState = GameState()
    private var migrationError: SaveLoadResult.MigrationFailed? = null
    private var currentTab: MainTab = MainTab.BASE
    private var currentOverlay: OverlayScreen = OverlayScreen.None
    private var selectedMapDest: LocationId = LocationId.RAIL_YARD

    private var feedbackText: String? = null
    private var subtitleText: String? = null
    private var activeHint: HintId? = null
    private var postUpdateNotesBanner: String? = null
    private var updateUiState: UpdateUiState = UpdateUiState.Idle(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)

    // Persistent root views
    private lateinit var rootLayout: LinearLayout
    private lateinit var topBarContainer: LinearLayout
    private lateinit var contentScroll: ScrollView
    private lateinit var contentColumn: LinearLayout
    private lateinit var bottomNavContainer: LinearLayout
    private var activeSceneView: SceneCanvasView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        val launchStartMs = SystemClock.elapsedRealtime()
        super.onCreate(savedInstanceState)

        prefs = UserPrefs(this)
        saveRepo = SaveRepository(this)
        assetsStore = PixelAssetStore(this)
        sound = SoundController(this, prefs)
        ui = UiKit(this, assetsStore)
        updater = GitHubApkUpdater(this, prefs) { newState ->
            updateUiState = newState
            renderScreen(preserveScroll = currentOverlay is OverlayScreen.Settings)
        }

        buildShellLayout()
        loadInitialSave()
        setupBackNavigation()

        val coldStartMs = SystemClock.elapsedRealtime() - launchStartMs
        saveRepo.recordPerfSample("cold_start_ms=$coldStartMs")
        renderScreen(preserveScroll = false)
    }

    override fun onResume() {
        super.onResume()
        activeSceneView?.setPaused(false)
        updater.onActivityResumed(this)
        if (migrationError == null) {
            sound.onResume(gameState.location)
        }
    }

    override fun onPause() {
        super.onPause()
        activeSceneView?.setPaused(true)
        updater.onActivityPaused()
        sound.onPause()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) {
            assetsStore.trimMemory()
        }
    }

    override fun onDestroy() {
        updater.destroy()
        sound.release()
        saveRepo.close()
        super.onDestroy()
    }

    private fun buildShellLayout() {
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ui.riverInk)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        topBarContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ui.panelPine)
            setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(8))
        }

        contentColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(16))
        }

        contentScroll = ScrollView(this).apply {
            isFillViewport = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            addView(contentColumn)
        }

        bottomNavContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(ui.panelPine)
            minimumHeight = ui.dp(58)
        }

        rootLayout.addView(topBarContainer)
        rootLayout.addView(contentScroll)
        rootLayout.addView(bottomNavContainer)
        setContentView(rootLayout)

        // Respect status bar and navigation bar insets across API 24–35 (including Android 15 edge-to-edge)
        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    private fun loadInitialSave() {
        when (val res = saveRepo.loadState()) {
            is SaveLoadResult.Loaded -> {
                migrationError = null
                gameState = res.state
                selectedMapDest = if (gameState.location == LocationId.RAIL_YARD) LocationId.GARAGE else LocationId.RAIL_YARD
                checkPostUpdateReleaseNotes()
            }
            is SaveLoadResult.MigrationFailed -> {
                migrationError = res
            }
        }
    }

    private fun checkPostUpdateReleaseNotes() {
        val currentVc = BuildConfig.VERSION_CODE
        val lastSeen = gameState.lastSeenAppVersionCode
        if (lastSeen in 1 until currentVc && prefs.lastShownReleaseNotesVersionCode < currentVc) {
            val notes = if (prefs.pendingInstallVersionCode == currentVc && prefs.pendingInstallReleaseNotes.isNotBlank()) {
                prefs.pendingInstallReleaseNotes
            } else {
                "Updated to v${BuildConfig.VERSION_NAME} (Build $currentVc). Your saved county progress is intact."
            }
            postUpdateNotesBanner = "Update installed. Your county is ready.\n\n$notes"
            prefs.lastShownReleaseNotesVersionCode = currentVc
            gameState = GameEngine.markAppVersionSeen(gameState, currentVc)
            saveRepo.commitState(gameState, "mark_version_$currentVc")
        } else if (lastSeen == 0) {
            gameState = GameEngine.markAppVersionSeen(gameState, currentVc)
            saveRepo.commitState(gameState, "init_version_$currentVc")
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    currentOverlay !is OverlayScreen.None -> {
                        sound.playSfx(SfxCue.UI_BACK)
                        currentOverlay = OverlayScreen.None
                        renderScreen(preserveScroll = false)
                    }
                    currentTab != MainTab.BASE -> {
                        sound.playSfx(SfxCue.UI_BACK)
                        currentTab = MainTab.BASE
                        renderScreen(preserveScroll = false)
                    }
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }

    private fun applyOutcome(outcome: ActionOutcome, tag: String) {
        if (outcome.success) {
            val prevLoc = gameState.location
            gameState = outcome.state
            saveRepo.commitState(gameState, tag)
            if (prevLoc != gameState.location) {
                sound.updateAmbient(gameState.location)
                if (selectedMapDest == gameState.location) {
                    selectedMapDest = if (gameState.location == LocationId.GARAGE) LocationId.RAIL_YARD else LocationId.GARAGE
                }
            }
        }
        sound.playSfx(outcome.sfxCue)
        val xpSuffix = buildString {
            if (outcome.xpGained > 0) append(" (+${outcome.xpGained} XP)")
            if (outcome.leveledUp) append(" Level up! +1 Character Point.")
        }
        feedbackText = if (outcome.message.isNotBlank()) outcome.message + xpSuffix else null
        subtitleText = outcome.subtitleCue
        if (outcome.hint != null && outcome.hint !in gameState.dismissedHints) {
            activeHint = outcome.hint
        }
        renderScreen(preserveScroll = false)
    }

    private fun renderScreen(preserveScroll: Boolean) {
        val prevScrollY = if (preserveScroll) contentScroll.scrollY else 0
        activeSceneView?.setPaused(true)
        activeSceneView = null

        renderTopBar()
        renderContent()
        renderBottomNav()

        contentScroll.post {
            contentScroll.scrollTo(0, if (preserveScroll) prevScrollY else 0)
        }
    }

    private fun renderTopBar() {
        topBarContainer.removeAllViews()

        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(this@MainActivity).apply {
                text = gameState.location.displayName
                setTextColor(ui.paper)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                setTypeface(null, Typeface.BOLD)
            })
            addView(TextView(this@MainActivity).apply {
                text = GameClock.formatDayTime(gameState.day, gameState.minuteOfDay)
                setTextColor(ui.recovery)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            })
        }

        val updateBadge = updateUiState is UpdateUiState.Available || updateUiState is UpdateUiState.ReadyToInstall
        val settingsBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            minimumWidth = ui.dp(48)
            minimumHeight = ui.dp(48)
            setPadding(ui.dp(10), ui.dp(6), ui.dp(10), ui.dp(6))
            background = getDrawable(if (updateBadge) R.drawable.lc_primary else R.drawable.lc_secondary)
            contentDescription = if (updateBadge) "Settings. Update available." else "Settings and game updates"
            addView(ui.pixelIcon("runtime/ui/ic_settings_24.png", 22))
            addView(TextView(this@MainActivity).apply {
                text = if (updateBadge) " Update" else " v${BuildConfig.VERSION_NAME}"
                setTextColor(if (updateBadge) ui.riverInk else ui.paper)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTypeface(null, Typeface.BOLD)
            })
            setOnClickListener {
                sound.playSfx(SfxCue.UI_CONFIRM)
                currentOverlay = if (currentOverlay is OverlayScreen.Settings) OverlayScreen.None else OverlayScreen.Settings
                renderScreen(preserveScroll = false)
            }
        }

        row1.addView(titleCol)
        row1.addView(settingsBtn)
        topBarContainer.addView(row1)

        // Compact status & stat HUD bar (HP, Stamina, Cash, active buffs/debuffs with non-color labels)
        if (migrationError == null) {
            val hudRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, ui.dp(6), 0, 0)
            }
            hudRow.addView(statChip("runtime/ui/ic_health_24.png", "HP ${gameState.health}", if (gameState.health <= 30) ui.alert else ui.paper))
            hudRow.addView(statChip("runtime/ui/ic_stamina_24.png", "Stam ${gameState.stamina}/60", if (gameState.stamina <= 10) ui.alert else ui.amber))
            hudRow.addView(statChip("runtime/ui/ic_cash_24.png", "$${gameState.cash}", ui.recovery))
            topBarContainer.addView(hudRow)

            // Active status flags row (only shown when active)
            val badges = buildList {
                if (GameRules.isRested(gameState)) add("Rested(${gameState.restedCharges})")
                if (GameRules.isWellFed(gameState)) add("Well Fed(${GameRules.wellFedRemainingMin(gameState)}m)")
                if (GameRules.isSoaked(gameState)) add("Soaked(${GameRules.soakedRemainingMin(gameState)}m)")
                if (gameState.bruised) add("Bruised(-2lb)")
                if (GameRules.hasActiveLoanedCart(gameState)) add("Loan Cart(+6lb)")
            }
            if (badges.isNotEmpty()) {
                topBarContainer.addView(TextView(this).apply {
                    text = badges.joinToString(" · ")
                    setTextColor(ui.amber)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setPadding(0, ui.dp(4), 0, 0)
                })
            }
        }
    }

    private fun statChip(icon: String, label: String, color: Int): View = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = ui.dp(12) }
        addView(ui.pixelIcon(icon, 18).apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(4)
        })
        addView(TextView(this@MainActivity).apply {
            text = label
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(null, Typeface.BOLD)
        })
    }

    private fun renderContent() {
        contentColumn.removeAllViews()

        // 0. Save migration recovery screen (never silently resets!)
        val err = migrationError
        if (err != null) {
            contentColumn.addView(ui.panel().apply {
                addView(ui.iconTextRow("runtime/ui/ic_warning_24.png", "Save recovery required", ui.alert, bold = true))
                addView(ui.bodyText(err.reason))
                if (err.backupPath != null) {
                    addView(ui.bodyText("Backup preserved at:\n${err.backupPath}", ui.recovery))
                }
                addView(ui.primaryButton("Retry loading save") {
                    loadInitialSave()
                    renderScreen(preserveScroll = false)
                })
                addView(ui.secondaryButton("Open Settings / Check for updates") {
                    currentOverlay = OverlayScreen.Settings
                    renderScreen(preserveScroll = false)
                })
            })
            if (currentOverlay !is OverlayScreen.Settings) return
        }

        // 1. Post-update one-time release notes banner
        val notes = postUpdateNotesBanner
        if (notes != null) {
            contentColumn.addView(ui.panel().apply {
                addView(ui.iconTextRow("runtime/ui/ic_check_24.png", "Update complete", ui.recovery, bold = true))
                addView(ui.bodyText(notes))
                addView(ui.secondaryButton("Dismiss") {
                    postUpdateNotesBanner = null
                    renderScreen(preserveScroll = false)
                })
            })
        }

        // 2. Visible audio subtitle + last action feedback banner
        if (subtitleText != null || feedbackText != null) {
            contentColumn.addView(ui.panel().apply {
                subtitleText?.let { sub ->
                    addView(ui.iconTextRow("runtime/ui/ic_volume_24.png", sub, ui.amber, bold = true))
                }
                feedbackText?.let { msg ->
                    addView(ui.bodyText(msg, ui.paper))
                }
            })
        }

        // 3. Dismissible tutorial hint
        val hint = activeHint
        if (hint != null && hint !in gameState.dismissedHints) {
            contentColumn.addView(ui.panel().apply {
                addView(ui.bodyText(hint.text, ui.recovery))
                addView(ui.secondaryButton("Dismiss hint") {
                    activeHint = null
                    applyOutcome(GameEngine.dismissHint(gameState, hint), "dismiss_hint_${hint.id}")
                })
            })
        }

        // 4. Overlay screens (Settings / Character / Dialogue)
        when (val overlay = currentOverlay) {
            is OverlayScreen.Settings -> {
                contentColumn.addView(
                    SettingsScreenBuilder.build(
                        context = this,
                        ui = ui,
                        prefs = prefs,
                        state = gameState,
                        updateState = updateUiState,
                        cb = SettingsScreenBuilder.Callbacks(
                            onBack = {
                                sound.playSfx(SfxCue.UI_BACK)
                                currentOverlay = OverlayScreen.None
                                renderScreen(preserveScroll = false)
                            },
                            onCheckUpdates = {
                                sound.playSfx(SfxCue.UI_CONFIRM)
                                updater.checkForUpdates()
                            },
                            onStartUpdate = {
                                sound.playSfx(SfxCue.UI_CONFIRM)
                                updater.startDownloadAndInstall()
                            },
                            onCancelOrLater = {
                                sound.playSfx(SfxCue.UI_BACK)
                                updater.cancelDownloadOrDismiss()
                            },
                            onOpenInstallSettings = {
                                updater.openInstallPermissionSettings(this)
                            },
                            onContinueInstall = {
                                updater.continuePendingInstall(this)
                            },
                            onPrefsChanged = {
                                sound.updateAmbient(gameState.location)
                                renderScreen(preserveScroll = true)
                            },
                            onExportPerfLog = {
                                val f = saveRepo.exportPerfLog()
                                feedbackText = "Exported local performance log to ${f.absolutePath}"
                                renderScreen(preserveScroll = true)
                            }
                        )
                    )
                )
                return
            }

            is OverlayScreen.Character -> {
                contentColumn.addView(
                    CharacterScreenBuilder.build(
                        context = this,
                        ui = ui,
                        state = gameState,
                        onBack = {
                            sound.playSfx(SfxCue.UI_BACK)
                            currentOverlay = OverlayScreen.None
                            renderScreen(preserveScroll = false)
                        },
                        onSpendPoint = { skill ->
                            applyOutcome(GameEngine.spendCharacterPoint(gameState, skill), "spend_cp_${skill.id}")
                        }
                    )
                )
                return
            }

            is OverlayScreen.Dialogue -> {
                contentColumn.addView(
                    LocationScreenBuilder.buildDialogueOverlay(
                        context = this,
                        ui = ui,
                        assets = assetsStore,
                        state = gameState,
                        npc = overlay.npc,
                        onChoice = { node, outcomeKey ->
                            val outcome = GameEngine.handleDialogueOutcome(gameState, outcomeKey)
                            currentOverlay = OverlayScreen.None
                            applyOutcome(outcome, "dialogue_${node.id}_$outcomeKey")
                        },
                        onBack = {
                            sound.playSfx(SfxCue.UI_BACK)
                            currentOverlay = OverlayScreen.None
                            renderScreen(preserveScroll = false)
                        }
                    )
                )
                return
            }

            OverlayScreen.None -> Unit
        }

        // 5. Primary Tabs (Base / Map / Pack)
        when (currentTab) {
            MainTab.BASE -> {
                val scene = SceneCanvasView(this, assetsStore).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = ui.dp(10) }
                }
                scene.bind(gameState, prefs.reduceMotion)
                activeSceneView = scene
                contentColumn.addView(scene)

                contentColumn.addView(
                    LocationScreenBuilder.buildLocationActions(
                        context = this,
                        ui = ui,
                        state = gameState,
                        cb = createLocationCallbacks()
                    )
                )
            }

            MainTab.MAP -> {
                contentColumn.addView(
                    MapAndPackScreenBuilder.buildMapScreen(
                        context = this,
                        ui = ui,
                        assets = assetsStore,
                        state = gameState,
                        selectedDest = selectedMapDest,
                        onSelectDestination = { loc ->
                            sound.playSfx(SfxCue.UI_CONFIRM)
                            selectedMapDest = loc
                            renderScreen(preserveScroll = true)
                        },
                        onConfirmTravel = { dest ->
                            val out = GameEngine.travelTo(gameState, dest)
                            if (out.success) currentTab = MainTab.BASE
                            applyOutcome(out, "travel_${dest.id}")
                        }
                    )
                )
            }

            MainTab.PACK -> {
                contentColumn.addView(
                    MapAndPackScreenBuilder.buildPackScreen(
                        context = this,
                        ui = ui,
                        state = gameState,
                        cb = MapAndPackScreenBuilder.PackCallbacks(
                            onOpenCharacter = {
                                sound.playSfx(SfxCue.UI_CONFIRM)
                                currentOverlay = OverlayScreen.Character
                                renderScreen(preserveScroll = false)
                            },
                            onEatRation = {
                                applyOutcome(GameEngine.eatRation(gameState), "eat_ration")
                            },
                            onUnloadItem = { item, qty ->
                                applyOutcome(GameEngine.unloadToStash(gameState, item, qty), "unload_${item.id}")
                            },
                            onUnloadAll = {
                                applyOutcome(GameEngine.unloadAllToStash(gameState), "unload_all")
                            },
                            onLoadFromStash = { item, qty ->
                                applyOutcome(GameEngine.loadFromStash(gameState, item, qty), "load_${item.id}")
                            },
                            onDropFromPack = { item, qty ->
                                applyOutcome(GameEngine.dropFromPack(gameState, item, qty), "drop_${item.id}")
                            },
                            onReturnHome = {
                                val out = GameEngine.travelTo(gameState, LocationId.GARAGE)
                                if (out.success) currentTab = MainTab.BASE
                                applyOutcome(out, "travel_garage")
                            }
                        )
                    )
                )
            }
        }
    }

    private fun renderBottomNav() {
        bottomNavContainer.removeAllViews()

        val items = listOf(
            Triple(MainTab.BASE, "Base", "runtime/ui/ic_base_24.png"),
            Triple(MainTab.MAP, "Map", "runtime/ui/ic_map_24.png"),
            Triple(MainTab.PACK, if (gameState.cp > 0) "Pack (${gameState.cp} CP)" else "Pack", "runtime/ui/ic_pack_24.png")
        )

        for ((tab, label, icon) in items) {
            val selected = currentOverlay is OverlayScreen.None && currentTab == tab
            val tabView = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                minimumHeight = ui.dp(56)
                isSelected = selected
                contentDescription = if (selected) "$label tab, selected" else "$label tab"
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)

                // Non-color top selection indicator bar (PRD Gate G4)
                addView(View(this@MainActivity).apply {
                    setBackgroundColor(if (selected) ui.amber else ui.moss)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        if (selected) ui.dp(4) else ui.dp(1)
                    )
                })

                val inner = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(ui.dp(4), ui.dp(6), ui.dp(4), ui.dp(6))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        0,
                        1f
                    )
                    addView(ui.pixelIcon(icon, 22))
                    addView(TextView(this@MainActivity).apply {
                        text = if (selected) "● $label" else label
                        setTextColor(if (selected) ui.amber else ui.paper)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                        setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
                        gravity = Gravity.CENTER
                    })
                }
                addView(inner)

                setOnClickListener {
                    sound.playSfx(SfxCue.UI_CONFIRM)
                    currentOverlay = OverlayScreen.None
                    currentTab = tab
                    renderScreen(preserveScroll = false)
                }
            }
            bottomNavContainer.addView(tabView)
        }
    }

    private fun createLocationCallbacks() = LocationScreenBuilder.Callbacks(
        onListenRadio = { applyOutcome(GameEngine.listenToRadio(gameState), "listen_radio") },
        onExploreFreely = { applyOutcome(GameEngine.exploreFreely(gameState), "explore_freely") },
        onOpenDialogue = { npc ->
            sound.playSfx(SfxCue.UI_CONFIRM)
            currentOverlay = OverlayScreen.Dialogue(npc)
            renderScreen(preserveScroll = false)
        },
        onRest = { applyOutcome(GameEngine.restAtHome(gameState), "rest") },
        onSleep = { applyOutcome(GameEngine.sleepAtHome(gameState), "sleep") },
        onEatRation = { applyOutcome(GameEngine.eatRation(gameState), "eat_ration") },
        onUnloadAll = { applyOutcome(GameEngine.unloadAllToStash(gameState), "unload_all") },
        onBuildFacility = { fac: FacilityId, useJune: Boolean ->
            applyOutcome(GameEngine.buildFacility(gameState, fac, useJune), "build_${fac.id}")
        },
        onPlantCrop = { applyOutcome(GameEngine.plantCrop(gameState), "plant_crop") },
        onWaterPlot = { applyOutcome(GameEngine.waterPlot(gameState), "water_plot") },
        onHarvestPlot = { applyOutcome(GameEngine.harvestPlot(gameState), "harvest_plot") },
        onMineQuarry = { item: ItemId -> applyOutcome(GameEngine.mineAtQuarry(gameState, item), "mine_${item.id}") },
        onReturnCart = { applyOutcome(GameEngine.returnBorrowedCart(gameState), "return_cart") },
        onSearchBoxcar = { applyOutcome(GameEngine.searchBlueBoxcar(gameState), "search_boxcar") },
        onSearchSpot = { idx -> applyOutcome(GameEngine.searchYardSpot(gameState, idx), "search_spot_$idx") },
        onInsightBestSpot = { applyOutcome(GameEngine.useInsightRevealBestSpot(gameState), "insight_best_spot") },
        onTakeLoot = { fromBoxcar, idx, item, qty ->
            applyOutcome(GameEngine.takeLootItem(gameState, fromBoxcar, idx, item, qty), "take_${item.id}")
        },
        onLeaveLoot = { fromBoxcar, idx ->
            applyOutcome(GameEngine.leaveSpotLoot(gameState, fromBoxcar, idx), "leave_loot")
        },
        onJuneShareChoice = { honor ->
            applyOutcome(GameEngine.resolveJuneShare(gameState, honor), "june_share_$honor")
        },
        onConflictTalk = { applyOutcome(GameEngine.resolveContestedTalk(gameState), "conflict_talk") },
        onConflictTradeRation = { applyOutcome(GameEngine.resolveContestedTradeRation(gameState), "conflict_ration") },
        onConflictBrace = { applyOutcome(GameEngine.resolveContestedBrace(gameState), "conflict_brace") },
        onConflictPushBack = { applyOutcome(GameEngine.resolveContestedPushBack(gameState), "conflict_push") },
        onConflictWithdraw = { applyOutcome(GameEngine.resolveContestedWithdraw(gameState), "conflict_withdraw") },
        onSellMarket = { item, qty -> applyOutcome(GameEngine.sellToMarket(gameState, item, qty), "sell_${item.id}") },
        onBuyMarket = { item, qty -> applyOutcome(GameEngine.buyFromMarket(gameState, item, qty), "buy_${item.id}") },
        onExchangeProduce = { applyOutcome(GameEngine.exchangeProduceForRation(gameState), "exchange_produce") },
        onFirstAid = { applyOutcome(GameEngine.receiveFirstAid(gameState), "first_aid") },
        onAcceptMarketRun = { applyOutcome(GameEngine.acceptMarketRun(gameState), "accept_market_run") },
        onDeliverMarketRun = { applyOutcome(GameEngine.deliverMarketRun(gameState), "deliver_market_run") },
        onContributeFootbridge = { applyOutcome(GameEngine.contributeToFootbridge(gameState), "contribute_bridge") },
        onCompleteFootbridge = { applyOutcome(GameEngine.completeFootbridge(gameState), "complete_bridge") },
        onCompleteSupplyOrder = { choice ->
            applyOutcome(GameEngine.completeSupplyOrder(gameState, choice), "supply_order_${choice.name}")
        },
        onReturnHome = { applyOutcome(GameEngine.travelTo(gameState, LocationId.GARAGE), "travel_garage") },
        onRescue = { applyOutcome(GameEngine.executeRescue(gameState), "rescue") }
    )
}
