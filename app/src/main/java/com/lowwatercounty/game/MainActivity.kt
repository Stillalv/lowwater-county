package com.lowwatercounty.game

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.lowwatercounty.game.data.SaveLoadResult
import com.lowwatercounty.game.data.SaveRepository
import com.lowwatercounty.game.data.UserPrefs
import com.lowwatercounty.game.media.PixelAssetStore
import com.lowwatercounty.game.media.SoundController
import com.lowwatercounty.game.media.UiSfx
import com.lowwatercounty.game.sim.ActionOutcome
import com.lowwatercounty.game.sim.CasinoGameId
import com.lowwatercounty.game.sim.CookRecipeId
import com.lowwatercounty.game.sim.CraftToolRecipe
import com.lowwatercounty.game.sim.EquipSlot
import com.lowwatercounty.game.sim.FacilityId
import com.lowwatercounty.game.sim.GameClock
import com.lowwatercounty.game.sim.GameEngine
import com.lowwatercounty.game.sim.GameRules
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.HintId
import com.lowwatercounty.game.sim.ItemCategory
import com.lowwatercounty.game.sim.ItemId
import com.lowwatercounty.game.sim.L10n
import com.lowwatercounty.game.sim.LocationId
import com.lowwatercounty.game.sim.MinigameAction
import com.lowwatercounty.game.sim.MinigameResult
import com.lowwatercounty.game.sim.NpcId
import com.lowwatercounty.game.sim.ObjectiveTracker
import com.lowwatercounty.game.sim.RegionId
import com.lowwatercounty.game.sim.SfxCue
import com.lowwatercounty.game.sim.SmeltRecipeId
import com.lowwatercounty.game.sim.TideState
import com.lowwatercounty.game.sim.WorkbenchGearRecipe
import com.lowwatercounty.game.ui.AdminBookBuilder
import com.lowwatercounty.game.ui.CasinoOverlayBuilder
import com.lowwatercounty.game.ui.CountyMapCanvasView
import com.lowwatercounty.game.ui.GuideAndTutorialBuilder
import com.lowwatercounty.game.ui.LocationScreenBuilder
import com.lowwatercounty.game.ui.MapAndPackScreenBuilder
import com.lowwatercounty.game.ui.MinigameOverlayBuilder
import com.lowwatercounty.game.ui.PackUiState
import com.lowwatercounty.game.ui.SaveSlotModalMode
import com.lowwatercounty.game.ui.SceneCanvasView
import com.lowwatercounty.game.ui.SettingsScreenBuilder
import com.lowwatercounty.game.ui.TitleAndLoadingScreenBuilder
import com.lowwatercounty.game.ui.TitleBackdropView
import com.lowwatercounty.game.ui.UiKit
import com.lowwatercounty.game.updater.GitHubApkUpdater
import com.lowwatercounty.game.updater.UpdateUiState

class MainActivity : AppCompatActivity() {

    companion object {
        // 1 in-game day (1,440 game min) = 30 real minutes (1,800,000 ms) => 1,250 ms per game minute
        internal const val PASSIVE_MINUTE_INTERVAL_MS = 1250L
    }

    private enum class AppMode { TITLE, LOADING, PLAYING }

    private enum class MainTab { AREA, MAP, PACK, HERO }

    private sealed class OverlayScreen {
        data object None : OverlayScreen()
        data class SaveSlots(val mode: SaveSlotModalMode) : OverlayScreen()
        data class Tutorial(val step: Int = 0) : OverlayScreen()
        data class QuickHint(val refIdx: Int = 0, val dropLoc: LocationId? = null) : OverlayScreen()
        data class Dialogue(val npc: NpcId) : OverlayScreen()
        data class Loot(val fromBoxcar: Boolean, val spotIndex: Int) : OverlayScreen()
        data object Settings : OverlayScreen()
        data class AdminBook(val tab: Int = 0, val itemFilter: ItemCategory? = null) : OverlayScreen()
        data class Minigame(val action: MinigameAction) : OverlayScreen()
        data class Casino(val game: CasinoGameId) : OverlayScreen()
    }

    private lateinit var prefs: UserPrefs
    private lateinit var saveRepo: SaveRepository
    private lateinit var assetsStore: PixelAssetStore
    private lateinit var sound: SoundController
    private lateinit var ui: UiKit
    private lateinit var updater: GitHubApkUpdater

    private var appMode: AppMode = AppMode.TITLE
    private var activeSlotId: Int = 1
    private var loadingToken: Int = 0
    private var loadingTipCounter: Int = 0

    private var gameState: GameState = GameState()
    private var migrationError: SaveLoadResult.MigrationFailed? = null
    private var currentTab: MainTab = MainTab.AREA
    private var currentOverlay: OverlayScreen = OverlayScreen.None
    private var viewingMapRegion: RegionId = RegionId.VALLEY
    private var selectedMapDest: LocationId = LocationId.RAIL_YARD
    private var areaUiState: LocationScreenBuilder.AreaUiState = LocationScreenBuilder.AreaUiState()
    private var packUiState: PackUiState = PackUiState()
    private var heroSubTab: Int = 0

    // Floating non-scrolling toast notification state
    private var toastMessage: String? = null
    private var toastSubtitle: String? = null
    private var toastIsWarning: Boolean = false
    private var activeHint: HintId? = null
    private var postUpdateNotesBanner: String? = null
    private var updateUiState: UpdateUiState = UpdateUiState.Idle(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)

    private val mainHandler = Handler(Looper.getMainLooper())
    private val autoDismissToast = Runnable {
        toastMessage = null
        toastSubtitle = null
        renderFloatingToast()
    }

    // Live passive clock state (1 in-game day = 30 real minutes) + secret Admin Book tap detector
    private var isActivityResumed: Boolean = false
    private var clockPausedByAdmin: Boolean = false
    private var totalPassiveTicks: Int = 0
    private var passiveTicksSinceSave: Int = 0
    private var clockTextView: TextView? = null
    private var secretTapCount: Int = 0
    private var secretLastTapMs: Long = 0L

    private val passiveClockTick = object : Runnable {
        override fun run() {
            if (!shouldRunPassiveClock()) return
            onPassiveClockMinute()
            if (shouldRunPassiveClock()) {
                mainHandler.postDelayed(this, PASSIVE_MINUTE_INTERVAL_MS)
            }
        }
    }

    // Persistent layered shell views
    private lateinit var windowRoot: FrameLayout
    private lateinit var mainShell: LinearLayout
    private lateinit var titleAndLoadingHost: FrameLayout
    private lateinit var topBarContainer: LinearLayout
    private lateinit var bodyHost: FrameLayout
    private lateinit var contentScroll: ScrollView
    private lateinit var contentColumn: LinearLayout
    private lateinit var toastHost: FrameLayout
    private lateinit var bottomNavContainer: LinearLayout
    private lateinit var modalBackdrop: FrameLayout
    private lateinit var persistentSceneView: SceneCanvasView
    private lateinit var persistentMapView: CountyMapCanvasView
    private var activeModalScroll: ScrollView? = null
    private var lastRenderedModalKey: String? = null

    private var insetTopPx: Int = 0
    private var insetBottomPx: Int = 0
    private var insetLeftPx: Int = 0
    private var insetRightPx: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        val launchStartMs = SystemClock.elapsedRealtime()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        prefs = UserPrefs(this)
        L10n.lang = prefs.language
        saveRepo = SaveRepository(this)
        assetsStore = PixelAssetStore(this)
        sound = SoundController(this, prefs)
        ui = UiKit(this, assetsStore) { kind -> sound.playUiSfx(kind) }
        persistentSceneView = SceneCanvasView(this, assetsStore)
        persistentMapView = CountyMapCanvasView(
            context = this,
            assets = assetsStore,
            onNodeTapped = { loc ->
                sound.playUiSfx(UiSfx.SELECT)
                selectedMapDest = loc
                renderContentOnly(preserveScroll = true)
            },
            onPortalTapped = { targetRegion ->
                sound.playUiSfx(UiSfx.TAB)
                viewingMapRegion = targetRegion
                val regionLocs = LocationId.byRegion(targetRegion)
                if (selectedMapDest.region != targetRegion) {
                    selectedMapDest = regionLocs.firstOrNull { it != gameState.location } ?: regionLocs.first()
                }
                renderContentOnly(preserveScroll = true)
            }
        )
        updater = GitHubApkUpdater(this, prefs) { newState ->
            val prevAvail = updateUiState is UpdateUiState.Available || updateUiState is UpdateUiState.ReadyToInstall
            updateUiState = newState
            val nextAvail = newState is UpdateUiState.Available || newState is UpdateUiState.ReadyToInstall
            if (appMode == AppMode.TITLE && prevAvail != nextAvail) {
                renderTitleScreen()
            } else if (appMode == AppMode.PLAYING && prevAvail != nextAvail) {
                renderTopBar()
            }
            if (currentOverlay is OverlayScreen.Settings) {
                renderModalOverlay()
            }
        }

        activeSlotId = prefs.lastPlayedSlot
        appMode = AppMode.TITLE
        buildShellLayout()
        setupBackNavigation()

        val coldStartMs = SystemClock.elapsedRealtime() - launchStartMs
        saveRepo.recordPerfSample("cold_start_ms=$coldStartMs")
        renderScreen(preserveScroll = false)
    }

    private fun isModalVisible(): Boolean =
        (appMode == AppMode.PLAYING && migrationError == null && (gameState.pendingShareDecision || gameState.pendingConflict != null)) ||
            currentOverlay !is OverlayScreen.None

    override fun onResume() {
        super.onResume()
        isActivityResumed = true
        persistentSceneView.setPaused(appMode != AppMode.PLAYING || currentTab != MainTab.AREA || isModalVisible())
        updater.onActivityResumed(this)
        when (appMode) {
            AppMode.TITLE -> sound.onResumeTitle()
            AppMode.LOADING -> sound.onPause()
            AppMode.PLAYING -> if (migrationError == null) sound.onResumeGameplay(gameState)
        }
        syncPassiveClockLoop()
    }

    override fun onPause() {
        super.onPause()
        isActivityResumed = false
        mainHandler.removeCallbacks(passiveClockTick)
        if (appMode == AppMode.PLAYING && migrationError == null && passiveTicksSinceSave > 0) {
            saveRepo.commitState(gameState, "passive_clock_pause", activeSlotId)
            passiveTicksSinceSave = 0
        }
        persistentSceneView.setPaused(true)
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
        loadingToken++
        mainHandler.removeCallbacksAndMessages(null)
        updater.destroy()
        sound.release()
        saveRepo.close()
        super.onDestroy()
    }

    private fun shouldRunPassiveClock(): Boolean =
        isActivityResumed &&
            appMode == AppMode.PLAYING &&
            migrationError == null &&
            !isModalVisible() &&
            !clockPausedByAdmin &&
            gameState.health > 0

    private fun syncPassiveClockLoop() {
        mainHandler.removeCallbacks(passiveClockTick)
        if (shouldRunPassiveClock()) {
            mainHandler.postDelayed(passiveClockTick, PASSIVE_MINUTE_INTERVAL_MS)
        }
    }

    private fun formatClockText(): String =
        "D${gameState.day} · ${GameClock.formatTime12h(gameState.minuteOfDay)}" +
            if (clockPausedByAdmin) " ⏸" else ""

    private fun onPassiveClockMinute() {
        val prev = gameState
        val prevEvents = GameRules.allActiveEvents(prev)
        val prevResidents = GameRules.residentsAt(prev, prev.location)
        val prevStaffed = GameRules.isMarketStaffed(prev)
        val prevSoaked = GameRules.isSoaked(prev)
        val prevWellFed = GameRules.isWellFed(prev)
        val prevHydrated = GameRules.isHydrated(prev)
        val prevTide = GameRules.currentTide(prev)
        val prevGoodSpirits = GameRules.isGoodSpirits(prev)

        totalPassiveTicks++
        val next = GameEngine.advancePassiveMinute(prev, totalPassiveTicks)
        if (next === prev) return
        gameState = next
        passiveTicksSinceSave++
        if (passiveTicksSinceSave >= 5) {
            saveRepo.commitState(gameState, "passive_clock", activeSlotId)
            passiveTicksSinceSave = 0
        }
        if (SoundController.bgmTrackForState(next) != SoundController.bgmTrackForState(prev)) {
            sound.syncAudio(isInTitleOrLoading = false, state = next)
        }

        val structuralChange =
            next.day != prev.day ||
                next.weather != prev.weather ||
                next.hunger != prev.hunger ||
                next.water != prev.water ||
                next.activePromises != prev.activePromises ||
                next.cartLoanActiveDay != prev.cartLoanActiveDay ||
                next.quarryCallPromisedDay != prev.quarryCallPromisedDay ||
                next.marketRunAcceptedDay != prev.marketRunAcceptedDay ||
                GameRules.allActiveEvents(next) != prevEvents ||
                GameRules.residentsAt(next, next.location) != prevResidents ||
                GameRules.isMarketStaffed(next) != prevStaffed ||
                GameRules.isSoaked(next) != prevSoaked ||
                GameRules.isWellFed(next) != prevWellFed ||
                GameRules.isHydrated(next) != prevHydrated ||
                GameRules.currentTide(next) != prevTide ||
                GameRules.isGoodSpirits(next) != prevGoodSpirits ||
                (currentTab == MainTab.MAP && next.minuteOfDay % 5 == 0)

        if (structuralChange) {
            renderScreen(preserveScroll = true)
        } else {
            // Smooth zero-flicker update: update clock label & live dusk/night scene in place!
            clockTextView?.text = formatClockText()
            if (currentTab == MainTab.AREA) {
                persistentSceneView.bind(gameState, prefs.reduceMotion)
            }
        }
    }

    private fun handleSecretAdminTap() {
        if (migrationError != null) return
        val now = SystemClock.elapsedRealtime()
        if (now - secretLastTapMs > 3500L) {
            secretTapCount = 0
        }
        secretLastTapMs = now
        secretTapCount++
        when {
            secretTapCount >= 7 -> {
                secretTapCount = 0
                sound.playSfx(SfxCue.BUILD_COMPLETE)
                currentOverlay = OverlayScreen.AdminBook(tab = 0, itemFilter = null)
                updateModalOnly()
            }
            secretTapCount >= 5 -> {
                val left = 7 - secretTapCount
                showToast(
                    L10n.t("Admin Book: $left more taps…", "Buku Admin: $left tap lagi…"),
                    null,
                    isWarning = false
                )
            }
        }
    }

    private fun buildShellLayout() {
        windowRoot = FrameLayout(this).apply {
            setBackgroundColor(ui.riverInk)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        mainShell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        topBarContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ui.pixelHudFrameDrawable()
        }

        contentColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(9), ui.dp(5), ui.dp(9), ui.dp(8))
        }

        contentScroll = ScrollView(this).apply {
            isFillViewport = false
            isVerticalScrollBarEnabled = false
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            addView(contentColumn)
        }

        toastHost = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
            elevation = ui.dp(16).toFloat()
            visibility = View.GONE
        }

        bodyHost = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            addView(contentScroll)
        }

        bottomNavContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = ui.pixelNavBarDrawable()
        }

        mainShell.addView(topBarContainer)
        mainShell.addView(bodyHost)
        mainShell.addView(bottomNavContainer)

        titleAndLoadingHost = FrameLayout(this).apply {
            setBackgroundColor(ui.riverInk)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            visibility = View.GONE
        }

        // Full-screen dimmed modal backdrop for Save Slots, Dialogue, Tutorial, Smart Hints, Loot, Conflicts & Settings
        modalBackdrop = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#CC0E1720"))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        windowRoot.addView(mainShell)
        windowRoot.addView(titleAndLoadingHost)
        windowRoot.addView(modalBackdrop)
        // Toast sits ABOVE modalBackdrop so Loot, Conflict, Dialogue & Settings feedback is NEVER hidden behind a dialog!
        windowRoot.addView(toastHost)
        setContentView(windowRoot)

        // Deterministic single-source-of-truth insets for status bar, nav bar, and display cutouts (API 24-35)
        ViewCompat.setOnApplyWindowInsetsListener(windowRoot) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            insetTopPx = bars.top
            insetBottomPx = bars.bottom
            insetLeftPx = bars.left
            insetRightPx = bars.right
            applySafeInsets()
            WindowInsetsCompat.CONSUMED
        }
        applySafeInsets()
        ViewCompat.requestApplyInsets(windowRoot)
    }

    private fun applySafeInsets() {
        mainShell.setPadding(insetLeftPx, 0, insetRightPx, 0)
        topBarContainer.setPadding(
            ui.dp(9),
            insetTopPx + ui.dp(5),
            ui.dp(9),
            ui.dp(5)
        )
        bottomNavContainer.setPadding(
            0,
            0,
            0,
            insetBottomPx
        )
        modalBackdrop.setPadding(
            insetLeftPx + ui.dp(12),
            insetTopPx + ui.dp(12),
            insetRightPx + ui.dp(12),
            insetBottomPx + ui.dp(12)
        )
        toastHost.setPadding(
            insetLeftPx + ui.dp(10),
            0,
            insetRightPx + ui.dp(10),
            insetBottomPx + ui.dp(60)
        )
        if (appMode == AppMode.TITLE) {
            renderTitleScreen()
        }
    }

    private fun loadSlotState(slotId: Int, createFresh: Boolean) {
        activeSlotId = slotId.coerceIn(1, SaveRepository.MAX_SLOTS)
        prefs.lastPlayedSlot = activeSlotId
        if (createFresh) {
            migrationError = null
            gameState = saveRepo.createNewGame(activeSlotId, skipTutorial = false)
            viewingMapRegion = RegionId.VALLEY
            selectedMapDest = LocationId.RAIL_YARD
            currentTab = MainTab.AREA
            areaUiState = LocationScreenBuilder.AreaUiState()
            packUiState = PackUiState()
            activeHint = null
            checkPostUpdateReleaseNotes()
            return
        }
        when (val res = saveRepo.loadState(activeSlotId)) {
            is SaveLoadResult.Loaded -> {
                migrationError = null
                gameState = res.state
                viewingMapRegion = gameState.location.region
                val regLocs = LocationId.byRegion(viewingMapRegion)
                selectedMapDest = if (viewingMapRegion == RegionId.VALLEY) {
                    if (gameState.location == LocationId.RAIL_YARD) LocationId.GARAGE else LocationId.RAIL_YARD
                } else {
                    regLocs.firstOrNull { it != gameState.location } ?: LocationId.TOWN_HALL
                }
                currentTab = MainTab.AREA
                areaUiState = LocationScreenBuilder.AreaUiState()
                packUiState = PackUiState()
                activeHint = null
                checkPostUpdateReleaseNotes()
            }
            is SaveLoadResult.MigrationFailed -> {
                migrationError = res
            }
        }
    }

    private fun beginEnterSlot(slotId: Int, createFresh: Boolean) {
        val token = ++loadingToken
        currentOverlay = OverlayScreen.None
        mainHandler.removeCallbacks(passiveClockTick)
        sound.playSfx(SfxCue.GAME_START)

        loadSlotState(slotId, createFresh)
        appMode = AppMode.LOADING
        sound.syncAudio(isInTitleOrLoading = true, state = gameState, isLoading = true)

        mainShell.visibility = View.GONE
        titleAndLoadingHost.visibility = View.VISIBLE
        titleAndLoadingHost.removeAllViews()
        renderModalOverlay()
        renderFloatingToast()

        val handle = TitleAndLoadingScreenBuilder.buildLoadingScreen(
            context = this,
            ui = ui,
            assets = assetsStore,
            destination = gameState.location,
            day = gameState.day,
            minuteOfDay = gameState.minuteOfDay,
            slotId = activeSlotId,
            isNewGame = createFresh,
            reduceMotion = prefs.reduceMotion,
            tipIndex = loadingTipCounter++
        )
        titleAndLoadingHost.addView(handle.root)

        val step1Ms = if (prefs.reduceMotion) 80L else 180L
        val step2Ms = if (prefs.reduceMotion) 200L else 520L
        val step3Ms = if (prefs.reduceMotion) 320L else 900L
        val doneMs = if (prefs.reduceMotion) 420L else 1200L

        mainHandler.postDelayed({
            if (token != loadingToken || isFinishing || isDestroyed) return@postDelayed
            assetsStore.getBitmap(gameState.location.sceneAsset)
            assetsStore.getBitmap("runtime/map/county_terrain_v2_320.png")
            handle.updateProgress(
                42,
                L10n.t("Warming valley scenery & weather…", "Memuat pemandangan & cuaca lembah…")
            )
        }, step1Ms)

        mainHandler.postDelayed({
            if (token != loadingToken || isFinishing || isDestroyed) return@postDelayed
            for (layer in assetsStore.garageLayers) {
                assetsStore.getBitmap(layer.assetPath)
            }
            handle.updateProgress(
                78,
                L10n.t("Packing tools & valley map…", "Menyiapkan tas, alat & peta…")
            )
        }, step2Ms)

        mainHandler.postDelayed({
            if (token != loadingToken || isFinishing || isDestroyed) return@postDelayed
            handle.updateProgress(
                100,
                L10n.t("Welcome back to Lowwater County!", "Selamat datang di Lowwater County!")
            )
        }, step3Ms)

        mainHandler.postDelayed({
            if (token != loadingToken || isFinishing || isDestroyed) return@postDelayed
            finishLoadingIntoGameplay()
        }, doneMs)
    }

    private fun finishLoadingIntoGameplay() {
        appMode = AppMode.PLAYING
        if (migrationError == null && "tutorial.guide_seen" !in gameState.flags) {
            currentOverlay = OverlayScreen.Tutorial(step = 0)
        } else {
            currentOverlay = OverlayScreen.None
        }
        sound.syncAudio(isInTitleOrLoading = false, state = gameState, isLoading = false)
        renderScreen(preserveScroll = false)
    }

    private fun exitToTitleMenu() {
        loadingToken++
        if (appMode == AppMode.PLAYING && migrationError == null) {
            saveRepo.commitState(gameState, "exit_to_title", activeSlotId)
            passiveTicksSinceSave = 0
        }
        currentOverlay = OverlayScreen.None
        appMode = AppMode.TITLE
        persistentSceneView.setPaused(true)
        syncPassiveClockLoop()
        sound.syncAudio(isInTitleOrLoading = true, state = gameState, isLoading = false)
        renderScreen(preserveScroll = false)
    }

    private fun renderTitleScreen() {
        titleAndLoadingHost.removeAllViews()
        val slots = saveRepo.listSaveSlots()
        val continueSlot = saveRepo.findMostRecentSlot(prefs.lastPlayedSlot)
        val updateAvail = updateUiState is UpdateUiState.Available || updateUiState is UpdateUiState.ReadyToInstall
        titleAndLoadingHost.addView(
            TitleAndLoadingScreenBuilder.buildTitleScreen(
                context = this,
                ui = ui,
                assets = assetsStore,
                slots = slots,
                continueSlot = continueSlot,
                musicEnabled = prefs.musicEnabled,
                reduceMotion = prefs.reduceMotion,
                updateAvailable = updateAvail,
                insetLeft = insetLeftPx,
                insetTop = insetTopPx,
                insetRight = insetRightPx,
                insetBottom = insetBottomPx,
                cb = TitleAndLoadingScreenBuilder.TitleCallbacks(
                    onContinue = { slotId -> beginEnterSlot(slotId, createFresh = false) },
                    onOpenLoadSlots = {
                        sound.playSfx(SfxCue.UI_CONFIRM)
                        currentOverlay = OverlayScreen.SaveSlots(SaveSlotModalMode.LOAD)
                        updateModalOnly()
                    },
                    onOpenNewGameSlots = {
                        sound.playSfx(SfxCue.UI_CONFIRM)
                        currentOverlay = OverlayScreen.SaveSlots(SaveSlotModalMode.NEW_GAME)
                        updateModalOnly()
                    },
                    onQuickStartNewGame = { slotId -> beginEnterSlot(slotId, createFresh = true) },
                    onOpenSettings = {
                        sound.playSfx(SfxCue.UI_CONFIRM)
                        currentOverlay = OverlayScreen.Settings
                        updateModalOnly()
                    },
                    onCheckUpdates = {
                        sound.playSfx(SfxCue.UI_CONFIRM)
                        currentOverlay = OverlayScreen.Settings
                        updateModalOnly()
                        updater.checkForUpdates()
                    },
                    onToggleMusic = {
                        prefs.musicEnabled = !prefs.musicEnabled
                        if (prefs.musicEnabled && prefs.musicVolume == 0) {
                            prefs.musicVolume = UserPrefs.DEFAULT_MUSIC_VOL
                        }
                        sound.playUiSfx(if (prefs.musicEnabled) UiSfx.TOGGLE_ON else UiSfx.TOGGLE_OFF)
                        sound.syncAudio(isInTitleOrLoading = true, state = gameState, isLoading = false)
                        showToast(
                            if (prefs.musicEnabled) L10n.t("Soundtrack: ON", "Musik latar: ON") else L10n.t("Soundtrack: OFF", "Musik latar: OFF"),
                            null,
                            isWarning = false
                        )
                        renderTitleScreen()
                    },
                    onToggleLanguage = { nextLang ->
                        prefs.language = nextLang
                        L10n.lang = nextLang
                        sound.playSfx(SfxCue.UI_CONFIRM)
                        renderTitleScreen()
                    }
                )
            )
        )
    }

    private fun checkPostUpdateReleaseNotes() {
        val currentVc = BuildConfig.VERSION_CODE
        val lastSeen = gameState.lastSeenAppVersionCode
        if (lastSeen in 1 until currentVc && prefs.lastShownReleaseNotesVersionCode < currentVc) {
            val notes = if (prefs.pendingInstallVersionCode == currentVc && prefs.pendingInstallReleaseNotes.isNotBlank()) {
                prefs.pendingInstallReleaseNotes
            } else {
                L10n.t(
                    "Updated to v${BuildConfig.VERSION_NAME} (Build $currentVc). Your saved county progress is intact.",
                    "Berhasil update ke v${BuildConfig.VERSION_NAME} (Build $currentVc). Save lama kamu tetap aman!"
                )
            }
            postUpdateNotesBanner = L10n.t(
                "Update installed. Your county is ready.\n\n$notes",
                "Update terpasang! Lembah siap dilanjutkan.\n\n$notes"
            )
            prefs.lastShownReleaseNotesVersionCode = currentVc
            gameState = GameEngine.markAppVersionSeen(gameState, currentVc)
            saveRepo.commitState(gameState, "mark_version_$currentVc", activeSlotId)
        } else if (lastSeen == 0) {
            gameState = GameEngine.markAppVersionSeen(gameState, currentVc)
            saveRepo.commitState(gameState, "init_version_$currentVc", activeSlotId)
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    appMode == AppMode.LOADING -> return
                    appMode == AppMode.TITLE && currentOverlay !is OverlayScreen.None -> {
                        sound.playSfx(SfxCue.UI_BACK)
                        currentOverlay = OverlayScreen.None
                        updateModalOnly()
                    }
                    appMode == AppMode.TITLE -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                    gameState.pendingShareDecision || gameState.pendingConflict != null -> {
                        showToast(
                            L10n.t("Choose an option to finish this encounter.", "Pilih salah satu aksi untuk menyelesaikan encounter."),
                            null,
                            isWarning = true
                        )
                    }
                    currentOverlay is OverlayScreen.Tutorial -> {
                        finishTutorial()
                    }
                    currentOverlay !is OverlayScreen.None -> {
                        sound.playSfx(SfxCue.UI_BACK)
                        currentOverlay = OverlayScreen.None
                        updateModalOnly()
                    }
                    currentTab != MainTab.AREA -> {
                        sound.playSfx(SfxCue.UI_BACK)
                        currentTab = MainTab.AREA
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

    private fun finishTutorial() {
        if (migrationError != null) return
        sound.playSfx(SfxCue.UI_CONFIRM)
        if ("tutorial.guide_seen" !in gameState.flags) {
            gameState = GameEngine.markTutorialGuideSeen(gameState)
            saveRepo.commitState(gameState, "tutorial_guide_seen", activeSlotId)
        }
        currentOverlay = OverlayScreen.None
        updateModalOnly()
    }

    private fun updateModalOnly() {
        renderModalOverlay()
        if (appMode == AppMode.PLAYING) {
            renderBottomNav()
        }
        persistentSceneView.setPaused(appMode != AppMode.PLAYING || currentTab != MainTab.AREA || isModalVisible())
        syncPassiveClockLoop()
    }

    private fun launchOrRunMinigame(action: MinigameAction) {
        val blocked = GameEngine.validateMinigameStart(gameState, action)
        if (blocked != null) {
            applyOutcome(blocked, "mg_blocked")
            return
        }
        if (prefs.quickMinigames) {
            val openLoot = (action as? MinigameAction.RailLockpick)?.let { it.fromBoxcar to it.spotIndex }
            applyOutcome(
                GameEngine.executeMinigameAction(gameState, action, MinigameResult()),
                "quick_${action::class.simpleName}",
                openLootIfAvailable = openLoot
            )
            return
        }
        sound.playSfx(SfxCue.UI_CONFIRM)
        currentOverlay = OverlayScreen.Minigame(action)
        updateModalOnly()
    }

    private fun showToast(message: String?, subtitle: String?, isWarning: Boolean) {
        mainHandler.removeCallbacks(autoDismissToast)
        toastMessage = message?.takeIf { it.isNotBlank() }
        toastSubtitle = subtitle?.takeIf { it.isNotBlank() }
        toastIsWarning = isWarning
        renderFloatingToast()
        if (toastMessage != null || toastSubtitle != null) {
            mainHandler.postDelayed(autoDismissToast, if (isWarning) 5500L else 4200L)
        }
    }

    private fun applyOutcome(
        outcome: ActionOutcome,
        tag: String,
        openLootIfAvailable: Pair<Boolean, Int>? = null
    ) {
        if (migrationError != null) return
        var locChanged = false
        if (outcome.success) {
            val prevLoc = gameState.location
            val prevBgm = SoundController.bgmTrackForState(gameState)
            gameState = outcome.state
            saveRepo.commitState(gameState, tag, activeSlotId)
            val bgmChanged = SoundController.bgmTrackForState(gameState) != prevBgm
            if (prevLoc != gameState.location) {
                locChanged = true
                viewingMapRegion = gameState.location.region
                sound.syncAudio(isInTitleOrLoading = false, state = gameState)
                if (selectedMapDest == gameState.location) {
                    val regLocs = LocationId.byRegion(viewingMapRegion)
                    selectedMapDest = if (viewingMapRegion == RegionId.VALLEY) {
                        if (gameState.location == LocationId.GARAGE) LocationId.RAIL_YARD else LocationId.GARAGE
                    } else {
                        regLocs.firstOrNull { it != gameState.location } ?: LocationId.TOWN_HALL
                    }
                }
            } else if (bgmChanged) {
                sound.syncAudio(isInTitleOrLoading = false, state = gameState)
            }
        }
        if (outcome.sfxCue != null) {
            sound.playSfx(outcome.sfxCue)
        } else {
            sound.playUiSfx(if (outcome.success) UiSfx.CONFIRM else UiSfx.BACK)
        }
        val xpSuffix = buildString {
            if (outcome.xpGained > 0) append(" (+${outcome.xpGained} XP)")
            if (outcome.leveledUp) append(" ★ Level up! +1 CP!")
        }
        val fullMsg = if (outcome.message.isNotBlank()) outcome.message + xpSuffix else null
        showToast(fullMsg, outcome.subtitleCue, isWarning = !outcome.success || outcome.sfxCue == SfxCue.WARNING || outcome.sfxCue == SfxCue.WATER_RISE)

        if (outcome.hint != null && outcome.hint !in gameState.dismissedHints) {
            activeHint = outcome.hint
        }

        // Auto-open Loot Modal when searching uncovers items (and no mandatory encounter takes priority)
        if (openLootIfAvailable != null && outcome.success && !gameState.pendingShareDecision && gameState.pendingConflict == null) {
            val (fromBoxcar, spotIdx) = openLootIfAvailable
            val hasItems = if (fromBoxcar) {
                gameState.boxcarRemainingItems.isNotEmpty()
            } else {
                gameState.yardSpots[spotIdx]?.remainingItems?.isNotEmpty() == true
            }
            if (hasItems) {
                currentOverlay = OverlayScreen.Loot(fromBoxcar, spotIdx)
            }
        }

        // Auto-close Loot Modal once emptied
        val ov = currentOverlay
        if (ov is OverlayScreen.Loot) {
            val remaining = if (ov.fromBoxcar) gameState.boxcarRemainingItems else (gameState.yardSpots[ov.spotIndex]?.remainingItems ?: emptyMap())
            if (remaining.isEmpty()) {
                currentOverlay = OverlayScreen.None
            }
        }

        renderScreen(preserveScroll = !locChanged)
    }

    private fun renderScreen(preserveScroll: Boolean) {
        if (appMode == AppMode.TITLE) {
            mainShell.visibility = View.GONE
            titleAndLoadingHost.visibility = View.VISIBLE
            renderTitleScreen()
            renderFloatingToast()
            renderModalOverlay()
            persistentSceneView.setPaused(true)
            syncPassiveClockLoop()
            return
        }
        if (appMode == AppMode.LOADING) {
            mainShell.visibility = View.GONE
            titleAndLoadingHost.visibility = View.VISIBLE
            renderFloatingToast()
            renderModalOverlay()
            persistentSceneView.setPaused(true)
            syncPassiveClockLoop()
            return
        }

        mainShell.visibility = View.VISIBLE
        titleAndLoadingHost.visibility = View.GONE
        titleAndLoadingHost.removeAllViews()

        val prevScrollY = if (preserveScroll) contentScroll.scrollY else 0

        renderTopBar()
        renderContent()
        renderBottomNav()
        renderFloatingToast()
        renderModalOverlay()

        persistentSceneView.setPaused(currentTab != MainTab.AREA || isModalVisible())
        syncPassiveClockLoop()

        if (!preserveScroll) {
            contentScroll.post { contentScroll.scrollTo(0, 0) }
        } else {
            contentScroll.post { contentScroll.scrollTo(0, prevScrollY) }
        }
    }

    /**
     * Fast targeted refresh for in-tab selections (Pack slots, filters, Cook/Craft recipes, sub-tabs, Map pins).
     * Skips tearing down TopBar, BottomNav, Toast, and Modal — cutting per-tap allocations by >60%!
     */
    private fun renderContentOnly(preserveScroll: Boolean) {
        if (appMode != AppMode.PLAYING) return
        val prevScrollY = if (preserveScroll) contentScroll.scrollY else 0
        renderContent()
        if (!preserveScroll) {
            contentScroll.scrollTo(0, 0)
        } else if (prevScrollY > 0) {
            contentScroll.post { contentScroll.scrollTo(0, prevScrollY) }
        }
    }

    private fun renderTopBar() {
        topBarContainer.removeAllViews()

        // Row 1: Location Title + Weather + Day/Time Pill + Quick Hint + Settings/Update
        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val locTitle = TextView(this).apply {
            text = L10n.locationName(gameState.location)
            setTextColor(ui.paper)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            ui.applyFont(this, display = true)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = ui.dp(4)
            }
        }
        row1.addView(locTitle)

        // Compact $Cash Pill in Row 1 (exact 36dp height; tapping opens Pack/Equipment tab!)
        if (migrationError == null) {
            val cashPill = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                contentDescription = "Cash ${gameState.cash} dollars"
                background = ui.pixelPillDrawable(UiKit.PillStyle.DARK, withRipple = true)
                setPadding(ui.dp(6), 0, ui.dp(7), 0)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    ui.dp(36)
                ).apply { marginEnd = ui.dp(4) }
                addView(ui.pixelIcon("runtime/ui/ic_cash_24.png", 14).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(3)
                })
                addView(TextView(this@MainActivity).apply {
                    text = "$${gameState.cash}"
                    setTextColor(ui.recovery)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    ui.applyFont(this, bold = true)
                    maxLines = 1
                })
                setOnClickListener {
                    ui.haptic(it)
                    sound.playSfx(SfxCue.UI_CONFIRM)
                    currentOverlay = OverlayScreen.None
                    currentTab = MainTab.PACK
                    renderScreen(preserveScroll = false)
                }
            }
            row1.addView(cashPill)
        }

        // Compact Weather + Day/Time Pill — exact 36dp height matching Guide & Settings buttons!
        val clockLabel = TextView(this@MainActivity).apply {
            text = formatClockText()
            setTextColor(ui.recovery)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            ui.applyFont(this, bold = true)
            maxLines = 1
        }
        clockTextView = clockLabel
        val clockPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            contentDescription = "Day and Time"
            background = ui.pixelPillDrawable(UiKit.PillStyle.DARK, withRipple = true)
            setPadding(ui.dp(6), 0, ui.dp(7), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                ui.dp(36)
            ).apply { marginEnd = ui.dp(4) }
            addView(ui.pixelIcon(gameState.weather.iconAsset, 14).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(3)
            })
            addView(clockLabel)
            setOnClickListener { handleSecretAdminTap() }
        }
        row1.addView(clockPill)

        // Quick Guide & Drop Rates button (exact 36x36dp square pixel button!)
        val hintBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = ui.pixelIconButtonDrawable(highlight = true)
            contentDescription = "Hints, Objectives and Tutorial"
            layoutParams = LinearLayout.LayoutParams(ui.dp(36), ui.dp(36)).apply {
                marginEnd = ui.dp(5)
            }
            addView(ui.pixelIcon("runtime/ui/ic_hint_bulb_24.png", 18))
            setOnClickListener {
                ui.haptic(it)
                sound.playSfx(SfxCue.UI_CONFIRM)
                currentOverlay = if (currentOverlay is OverlayScreen.QuickHint) OverlayScreen.None else OverlayScreen.QuickHint(refIdx = 0, dropLoc = gameState.location)
                updateModalOnly()
            }
        }
        row1.addView(hintBtn)

        // Settings / Auto-Update Button (exact 36x36dp square, or 44x36dp amber pill with update badge)
        val updateBadge = updateUiState is UpdateUiState.Available || updateUiState is UpdateUiState.ReadyToInstall
        val settingsBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = if (updateBadge) {
                ui.pixelPillDrawable(UiKit.PillStyle.AMBER, withRipple = true)
            } else {
                ui.pixelIconButtonDrawable(highlight = false)
            }
            contentDescription = if (updateBadge) "Settings. Update available." else "Settings and game updates"
            layoutParams = LinearLayout.LayoutParams(ui.dp(if (updateBadge) 44 else 36), ui.dp(36))
            addView(ui.pixelIcon("runtime/ui/ic_settings_24.png", 18))
            if (updateBadge) {
                addView(TextView(this@MainActivity).apply {
                    text = "!"
                    setTextColor(ui.riverInk)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    ui.applyFont(this, bold = true)
                    setPadding(ui.dp(2), 0, 0, 0)
                })
            }
            setOnClickListener {
                ui.haptic(it)
                sound.playSfx(SfxCue.UI_CONFIRM)
                currentOverlay = if (currentOverlay is OverlayScreen.Settings) OverlayScreen.None else OverlayScreen.Settings
                updateModalOnly()
            }
        }
        row1.addView(settingsBtn)
        topBarContainer.addView(row1)

        if (migrationError != null) return

        // Row 2: 4 Equal-Weight Responsive Vital Cells (HP | Stam | Hunger % | Water %)
        val hungerColor = when {
            gameState.hunger <= 30 -> ui.alert
            gameState.hunger <= 55 -> ui.amber
            else -> ui.recovery
        }
        val waterColor = when {
            gameState.water <= 25 -> ui.alert
            gameState.water <= 50 -> ui.amber
            else -> ui.rarityRareBlue
        }
        val bestFood = GameRules.bestEdibleItem(gameState)
        val bestDrink = GameRules.bestDrinkableItem(gameState)
        val bestMed = GameRules.bestMedicalItem(gameState)

        val hudRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, ui.dp(5), 0, 0)
        }

        hudRow.addView(
            hudStatCell(
                icon = "runtime/ui/ic_health_24.png",
                label = "${gameState.health}",
                color = if (gameState.health <= 30) ui.alert else ui.paper,
                ratio = gameState.health / GameState.MAX_HEALTH.toFloat(),
                barColor = if (gameState.health <= 30) ui.alert else ui.recovery,
                marginEndDp = 5,
                contentDesc = "Health ${gameState.health} of ${GameState.MAX_HEALTH}"
            )
        )
        hudRow.addView(
            hudStatCell(
                icon = "runtime/ui/ic_stamina_24.png",
                label = "${gameState.stamina}/${GameState.MAX_STAMINA}",
                color = if (gameState.stamina <= 10) ui.alert else ui.amber,
                ratio = gameState.stamina / GameState.MAX_STAMINA.toFloat(),
                barColor = if (gameState.stamina <= 10) ui.alert else ui.amber,
                marginEndDp = 5,
                contentDesc = "Stamina ${gameState.stamina} of ${GameState.MAX_STAMINA}"
            )
        )
        hudRow.addView(
            hudStatCell(
                icon = "runtime/ui/ic_hunger_24.png",
                label = "${gameState.hunger}%",
                color = hungerColor,
                ratio = gameState.hunger / GameState.MAX_HUNGER.toFloat(),
                barColor = hungerColor,
                marginEndDp = 5,
                contentDesc = "Hunger ${gameState.hunger} percent",
                onClick = if (bestFood != null && gameState.hunger < GameState.MAX_HUNGER) {
                    { applyOutcome(GameEngine.eatItem(gameState, bestFood), "hud_eat_${bestFood.id}") }
                } else null
            )
        )
        hudRow.addView(
            hudStatCell(
                icon = "runtime/ui/ic_water_24.png",
                label = "${gameState.water}%",
                color = waterColor,
                ratio = gameState.water / GameState.MAX_WATER.toFloat(),
                barColor = waterColor,
                marginEndDp = 0,
                contentDesc = "Water ${gameState.water} percent",
                onClick = if (bestDrink != null && gameState.water < GameState.MAX_WATER) {
                    { applyOutcome(GameEngine.drinkItem(gameState, bestDrink), "hud_drink_${bestDrink.id}") }
                } else null
            )
        )
        topBarContainer.addView(hudRow)

        // Row 3: Static 1-Tap Quick Survival Bar (Eat / Drink / Heal appear automatically when needed!)
        val showQuickEat = bestFood != null && (gameState.hunger <= 70 || (gameState.stamina <= 24 && bestFood.staminaRestore >= 10))
        val showQuickDrink = bestDrink != null && gameState.water <= 65
        val showQuickHeal = bestMed != null && (gameState.health <= 75 || gameState.bruised || (bestMed.curesSoaked && GameRules.isSoaked(gameState)))
        val statusBadges = buildList {
            if (GameRules.isRested(gameState)) add("Rested(${gameState.restedCharges})")
            if (GameRules.isWellFed(gameState)) add("Well Fed ${GameRules.wellFedRemainingMin(gameState)}m")
            if (GameRules.isHydrated(gameState)) add("Hydrated ${GameRules.hydratedRemainingMin(gameState)}m")
            if (GameRules.isGoodSpirits(gameState)) add("Good Spirits ${GameRules.goodSpiritsRemainingMin(gameState)}m")
            if (gameState.location.region == RegionId.COAST) add(L10n.tideName(GameRules.currentTide(gameState)))
            if (GameRules.isDehydrated(gameState)) add(L10n.t("Dehydrated!", "Dehidrasi!"))
            if (GameRules.isSoaked(gameState)) add("Soaked ${GameRules.soakedRemainingMin(gameState)}m")
            if (gameState.bruised) add("Bruised -2lb")
            if (GameRules.hasActiveLoanedCart(gameState)) add("Loan Cart +6lb")
        }

        if (showQuickEat || showQuickDrink || showQuickHeal || statusBadges.isNotEmpty()) {
            val quickScroll = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = ui.dp(4) }
            }
            val quickRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            if (showQuickEat && bestFood != null) {
                val urgentHunger = gameState.hunger <= 35
                val staminaOnly = gameState.hunger > 85 && bestFood.staminaRestore > 0
                val gainStr = if (staminaOnly) "+${bestFood.staminaRestore}⚡" else "+${bestFood.hungerRestore}%"
                val eatBtn = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = ui.dp(30)
                    background = ui.pixelPillDrawable(
                        if (urgentHunger) UiKit.PillStyle.ALERT else UiKit.PillStyle.AMBER,
                        withRipple = true
                    )
                    contentDescription = "Quick Eat ${bestFood.displayName}"
                    setPadding(ui.dp(8), ui.dp(4), ui.dp(9), ui.dp(4))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = ui.dp(6) }
                    addView(ui.pixelIcon("runtime/ui/ic_hunger_24.png", 15).apply {
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(4)
                    })
                    addView(TextView(this@MainActivity).apply {
                        text = ui.withStaminaIcons(
                            L10n.t(
                                "Eat ${L10n.itemShortTag(bestFood)} ($gainStr)",
                                "Makan ${L10n.itemShortTag(bestFood)} ($gainStr)"
                            ),
                            iconSizeDp = 11,
                            tintColor = if (urgentHunger) ui.paper else ui.riverInk
                        )
                        setTextColor(if (urgentHunger) ui.paper else ui.riverInk)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                        ui.applyFont(this, bold = true)
                        maxLines = 1
                    })
                    setOnClickListener {
                        ui.haptic(it)
                        applyOutcome(GameEngine.eatItem(gameState, bestFood), "quick_eat_${bestFood.id}")
                    }
                }
                quickRow.addView(eatBtn)
            }

            if (showQuickDrink && bestDrink != null) {
                val urgentWater = gameState.water <= 25
                val drinkBtn = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = ui.dp(30)
                    background = ui.pixelPillDrawable(
                        if (urgentWater) UiKit.PillStyle.ALERT else UiKit.PillStyle.BLUE,
                        withRipple = true
                    )
                    contentDescription = "Quick Drink ${bestDrink.displayName}"
                    setPadding(ui.dp(8), ui.dp(4), ui.dp(9), ui.dp(4))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = ui.dp(6) }
                    addView(ui.pixelIcon("runtime/ui/ic_water_24.png", 15).apply {
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(4)
                    })
                    addView(TextView(this@MainActivity).apply {
                        text = L10n.t(
                            "Drink ${L10n.itemShortTag(bestDrink)} (+${bestDrink.waterRestore}%)",
                            "Minum ${L10n.itemShortTag(bestDrink)} (+${bestDrink.waterRestore}%)"
                        )
                        setTextColor(ui.paper)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                        ui.applyFont(this, bold = true)
                        maxLines = 1
                    })
                    setOnClickListener {
                        ui.haptic(it)
                        applyOutcome(GameEngine.drinkItem(gameState, bestDrink), "quick_drink_${bestDrink.id}")
                    }
                }
                quickRow.addView(drinkBtn)
            }

            if (showQuickHeal && bestMed != null) {
                val healBtn = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = ui.dp(30)
                    background = ui.pixelPillDrawable(UiKit.PillStyle.GREEN, withRipple = true)
                    contentDescription = "Quick Heal with ${bestMed.displayName}"
                    setPadding(ui.dp(8), ui.dp(4), ui.dp(9), ui.dp(4))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = ui.dp(6) }
                    addView(ui.pixelIcon(bestMed.iconAsset, 15).apply {
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(4)
                    })
                    addView(TextView(this@MainActivity).apply {
                        text = if (bestMed == ItemId.FIRST_AID_KIT) L10n.t("First Aid +70HP", "P3K +70HP")
                        else L10n.t("Heal +30HP", "Perban +30HP")
                        setTextColor(ui.paper)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                        ui.applyFont(this, bold = true)
                        maxLines = 1
                    })
                    setOnClickListener {
                        ui.haptic(it)
                        applyOutcome(GameEngine.useMedicalItem(gameState, bestMed), "quick_med_${bestMed.id}")
                    }
                }
                quickRow.addView(healBtn)
            }

            if (statusBadges.isNotEmpty()) {
                quickRow.addView(TextView(this).apply {
                    text = statusBadges.joinToString(" · ")
                    setTextColor(ui.amber)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    ui.applyFont(this, bold = true)
                    maxLines = 1
                })
            }

            quickScroll.addView(quickRow)
            topBarContainer.addView(quickScroll)
        }

        // Row 4: Pinned Objective & Smart Hint Bar (player can pin any open-world project!)
        val goal = ObjectiveTracker.currentObjective(gameState, prefs.pinnedGoalId)
        val urgentHint = ObjectiveTracker.contextualHint(gameState)
        val stripText = if (urgentHint.isUrgent) {
            urgentHint.title
        } else {
            "${goal.title} · ${goal.progressText}"
        }
        val goalStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ui.pixelToastDrawable(isWarning = urgentHint.isUrgent, withRipple = true)
            setPadding(ui.dp(8), ui.dp(5), ui.dp(8), ui.dp(5))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = ui.dp(4) }

            addView(
                ui.pixelIcon(
                    if (urgentHint.isUrgent) "runtime/ui/ic_warning_24.png" else "runtime/ui/ic_objective_24.png",
                    15
                ).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(5)
                }
            )
            addView(TextView(this@MainActivity).apply {
                text = stripText
                setTextColor(if (urgentHint.isUrgent) ui.alert else ui.paper)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                ui.applyFont(this, bold = true)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = ui.dp(6)
                }
            })
            addView(TextView(this@MainActivity).apply {
                text = L10n.t("Guide ›", "Panduan ›")
                setTextColor(ui.amber)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                ui.applyFont(this, bold = true)
                maxLines = 1
            })
            setOnClickListener {
                ui.haptic(it)
                sound.playSfx(SfxCue.UI_CONFIRM)
                currentOverlay = OverlayScreen.QuickHint(refIdx = 0, dropLoc = gameState.location)
                updateModalOnly()
            }
        }
        topBarContainer.addView(goalStrip)
    }

    private fun hudStatCell(
        icon: String,
        label: String,
        color: Int,
        ratio: Float?,
        barColor: Int,
        marginEndDp: Int,
        contentDesc: String? = null,
        onClick: (() -> Unit)? = null
    ): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = ui.dp(40)
        background = ui.pixelSubCardDrawable(selected = false, withRipple = onClick != null)
        if (contentDesc != null) contentDescription = contentDesc
        setPadding(ui.dp(6), ui.dp(5), ui.dp(6), ui.dp(5))
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
            if (marginEndDp > 0) marginEnd = ui.dp(marginEndDp)
        }

        val top = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(ui.pixelIcon(icon, 14).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(4)
            })
            addView(TextView(this@MainActivity).apply {
                text = label
                setTextColor(color)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                ui.applyFont(this, bold = true)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
        }
        addView(top)

        if (ratio != null) {
            addView(ui.spacer(3))
            addView(ui.progressBar(ratio, barColor, heightDp = 7))
        }

        if (onClick != null) {
            setOnClickListener {
                ui.haptic(it)
                onClick()
            }
        }
    }

    private fun renderFloatingToast() {
        toastHost.removeAllViews()
        val msg = toastMessage
        val sub = toastSubtitle
        if (msg == null && sub == null) {
            toastHost.visibility = View.GONE
            return
        }
        toastHost.visibility = View.VISIBLE

        val iconPath = if (toastIsWarning) "runtime/ui/ic_warning_24.png" else "runtime/ui/ic_check_24.png"

        val toastCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ui.pixelToastDrawable(isWarning = toastIsWarning)
            elevation = ui.dp(8).toFloat()
            setPadding(ui.dp(11), ui.dp(9), ui.dp(9), ui.dp(9))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )

            addView(ui.pixelIcon(iconPath, 20).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(8)
            })
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                if (sub != null) {
                    addView(TextView(this@MainActivity).apply {
                        text = "♪ $sub"
                        setTextColor(ui.amber)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                        ui.applyFont(this, bold = true)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                }
                if (msg != null) {
                    addView(TextView(this@MainActivity).apply {
                        text = ui.withStaminaIcons(msg, iconSizeDp = 12)
                        setTextColor(ui.paper)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                        ui.applyFont(this, bold = false)
                        maxLines = 3
                        ellipsize = TextUtils.TruncateAt.END
                    })
                }
            })
            addView(TextView(this@MainActivity).apply {
                text = "✕"
                setTextColor(ui.recovery)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                ui.applyFont(this, bold = true)
                setPadding(ui.dp(8), ui.dp(4), ui.dp(4), ui.dp(4))
            })
            setOnClickListener {
                sound.playUiSfx(UiSfx.BACK)
                mainHandler.removeCallbacks(autoDismissToast)
                toastMessage = null
                toastSubtitle = null
                renderFloatingToast()
            }
        }
        toastHost.addView(toastCard)
    }

    private fun renderContent() {
        // Safely detach persistent canvas views before clearing contentColumn so they are reused smoothly
        (persistentSceneView.parent as? ViewGroup)?.removeView(persistentSceneView)
        (persistentMapView.parent as? ViewGroup)?.removeView(persistentMapView)
        contentColumn.removeAllViews()

        // 0. Save migration recovery screen (never silently resets!)
        val err = migrationError
        if (err != null) {
            contentColumn.addView(ui.panel().apply {
                addView(ui.iconTextRow("runtime/ui/ic_warning_24.png", L10n.t("Save recovery required", "Pemulihan save diperlukan"), ui.alert, bold = true))
                addView(ui.bodyText(err.reason))
                if (err.backupPath != null) {
                    addView(ui.bodyText("${L10n.t("Backup preserved at", "Backup tersimpan di")}:\n${err.backupPath}", ui.recovery))
                }
                addView(ui.primaryButton(L10n.t("Retry loading save", "Coba muat ulang save")) {
                    loadSlotState(activeSlotId, createFresh = false)
                    renderScreen(preserveScroll = false)
                })
                addView(ui.secondaryButton(L10n.t("Back to Title Menu", "Kembali ke Menu Utama")) {
                    exitToTitleMenu()
                })
                addView(ui.secondaryButton(L10n.t("Open Settings / Check for updates", "Buka Pengaturan / Cek Update")) {
                    currentOverlay = OverlayScreen.Settings
                    renderScreen(preserveScroll = false)
                })
            })
            return
        }

        // 1. Post-update one-time release notes banner
        val notes = postUpdateNotesBanner
        if (notes != null) {
            contentColumn.addView(ui.subCard(ui.panelPine, ui.recovery, paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
                addView(ui.iconTextRow("runtime/ui/ic_check_24.png", L10n.t("Update Complete!", "Update Selesai!"), ui.recovery, bold = true, iconSizeDp = 18, textSizeSp = 14f))
                addView(ui.smallText(notes, ui.paper))
                addView(ui.secondaryButton(L10n.t("Dismiss", "Tutup"), compact = true) {
                    sound.playUiSfx(UiSfx.BACK)
                    postUpdateNotesBanner = null
                    renderContentOnly(preserveScroll = true)
                })
            })
        }

        // 2. Dismissible contextual micro-tip (compact 1-row pill!)
        val hint = activeHint
        if (hint != null && hint !in gameState.dismissedHints) {
            contentColumn.addView(ui.subCard(ui.deepSlot, ui.recovery, paddingH = 9, paddingV = 6, bottomMarginDp = 5).apply {
                val row = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(ui.pixelIcon("runtime/ui/ic_hint_bulb_24.png", 16).apply {
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(6)
                    })
                    addView(TextView(this@MainActivity).apply {
                        text = hint.text
                        setTextColor(ui.recovery)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        ui.applyFont(this, bold = false)
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginEnd = ui.dp(6)
                        }
                    })
                    addView(TextView(this@MainActivity).apply {
                        text = "OK"
                        gravity = Gravity.CENTER
                        setTextColor(ui.paper)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        ui.applyFont(this, bold = true)
                        minWidth = ui.dp(42)
                        minHeight = ui.dp(34)
                        background = ui.pixelPillDrawable(UiKit.PillStyle.GREEN, withRipple = true)
                        setPadding(ui.dp(10), ui.dp(5), ui.dp(10), ui.dp(5))
                        setOnClickListener {
                            activeHint = null
                            applyOutcome(GameEngine.dismissHint(gameState, hint), "dismiss_hint_${hint.id}")
                        }
                    })
                }
                addView(row)
            })
        }

        // 3. Primary Tabs (Area / Map / Pack / Goals)
        when (currentTab) {
            MainTab.AREA -> renderAreaTab()
            MainTab.MAP -> {
                contentColumn.addView(
                    MapAndPackScreenBuilder.buildMapScreen(
                        context = this,
                        ui = ui,
                        mapCanvas = persistentMapView,
                        state = gameState,
                        selectedDest = selectedMapDest,
                        viewingRegion = viewingMapRegion,
                        onSelectRegion = { nextRegion ->
                            sound.playUiSfx(UiSfx.TAB)
                            viewingMapRegion = nextRegion
                            val regLocs = LocationId.byRegion(nextRegion)
                            if (selectedMapDest.region != nextRegion) {
                                selectedMapDest = regLocs.firstOrNull { it != gameState.location } ?: regLocs.first()
                            }
                            renderContentOnly(preserveScroll = true)
                        },
                        onSelectDestination = { loc ->
                            sound.playUiSfx(UiSfx.SELECT)
                            selectedMapDest = loc
                            renderContentOnly(preserveScroll = true)
                        },
                        onConfirmTravel = { dest ->
                            val out = GameEngine.travelTo(gameState, dest)
                            if (out.success) currentTab = MainTab.AREA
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
                        packUi = packUiState,
                        cb = MapAndPackScreenBuilder.PackCallbacks(
                            onUpdateUiState = { nextPackUi ->
                                val isTabSwitch = nextPackUi.storageTab != packUiState.storageTab
                                packUiState = nextPackUi
                                sound.playUiSfx(if (isTabSwitch) UiSfx.TAB else UiSfx.SELECT)
                                renderContentOnly(preserveScroll = true)
                            },
                            onOpenCharacter = {
                                sound.playSfx(SfxCue.UI_CONFIRM)
                                currentTab = MainTab.HERO
                                heroSubTab = 1
                                renderScreen(preserveScroll = false)
                            },
                            onEatItem = { item ->
                                packUiState = packUiState.copy(allowEmptySelection = false)
                                applyOutcome(GameEngine.eatItem(gameState, item), "eat_${item.id}")
                            },
                            onDrinkItem = { item ->
                                packUiState = packUiState.copy(allowEmptySelection = false)
                                applyOutcome(GameEngine.drinkItem(gameState, item), "drink_${item.id}")
                            },
                            onUseMedicalItem = { item ->
                                packUiState = packUiState.copy(allowEmptySelection = false)
                                applyOutcome(GameEngine.useMedicalItem(gameState, item), "med_${item.id}")
                            },
                            onEquipItem = { item, fromStash ->
                                packUiState = packUiState.copy(selectedEquipSlot = item.equipSlot, allowEmptySelection = false)
                                applyOutcome(GameEngine.equipItem(gameState, item, fromStash), "equip_${item.id}")
                            },
                            onUnequipSlot = { slot: EquipSlot ->
                                packUiState = packUiState.copy(selectedEquipSlot = null, allowEmptySelection = false)
                                applyOutcome(GameEngine.unequipSlot(gameState, slot), "unequip_${slot.id}")
                            },
                            onLearnBlueprint = { bpItem ->
                                packUiState = packUiState.copy(allowEmptySelection = false)
                                applyOutcome(GameEngine.learnBlueprint(gameState, bpItem), "learn_${bpItem.id}")
                            },
                            onUnloadItem = { item, qty ->
                                packUiState = packUiState.copy(allowEmptySelection = false)
                                applyOutcome(GameEngine.unloadToStash(gameState, item, qty), "unload_${item.id}")
                            },
                            onUnloadAll = {
                                packUiState = packUiState.copy(allowEmptySelection = false, selectedSlotIndex = 0)
                                applyOutcome(GameEngine.unloadAllToStash(gameState), "unload_all")
                            },
                            onLoadFromStash = { item, qty ->
                                packUiState = packUiState.copy(allowEmptySelection = false)
                                applyOutcome(GameEngine.loadFromStash(gameState, item, qty), "load_${item.id}")
                            },
                            onDropFromPack = { item, qty ->
                                packUiState = packUiState.copy(allowEmptySelection = false)
                                applyOutcome(GameEngine.dropFromPack(gameState, item, qty), "drop_${item.id}")
                            },
                            onSellFromPack = { item, qty ->
                                packUiState = packUiState.copy(allowEmptySelection = false)
                                applyOutcome(GameEngine.sellToMarket(gameState, item, qty), "sell_${item.id}")
                            },
                            onReturnHome = {
                                val out = GameEngine.travelTo(gameState, LocationId.GARAGE)
                                if (out.success) currentTab = MainTab.AREA
                                applyOutcome(out, "travel_garage")
                            }
                        )
                    )
                )
            }
            MainTab.HERO -> {
                contentColumn.addView(
                    GuideAndTutorialBuilder.buildHeroTab(
                        context = this,
                        ui = ui,
                        state = gameState,
                        subTab = heroSubTab,
                        pinnedGoalId = prefs.pinnedGoalId,
                        onTogglePinGoal = { goalId ->
                            sound.playSfx(SfxCue.UI_CONFIRM)
                            prefs.pinnedGoalId = if (prefs.pinnedGoalId == goalId) null else goalId
                            renderScreen(preserveScroll = true)
                        },
                        onSelectSubTab = { idx ->
                            heroSubTab = idx
                            sound.playUiSfx(UiSfx.TAB)
                            renderContentOnly(preserveScroll = false)
                        },
                        onSpendPoint = { skill ->
                            applyOutcome(GameEngine.spendCharacterPoint(gameState, skill), "spend_cp_${skill.id}")
                        },
                        onJumpToLocation = { loc ->
                            sound.playSfx(SfxCue.UI_CONFIRM)
                            viewingMapRegion = loc.region
                            selectedMapDest = loc
                            currentTab = MainTab.MAP
                            renderScreen(preserveScroll = false)
                        },
                        onReplayTutorial = {
                            sound.playSfx(SfxCue.UI_CONFIRM)
                            currentOverlay = OverlayScreen.Tutorial(step = 0)
                            updateModalOnly()
                        }
                    )
                )
            }
        }
    }

    private fun renderAreaTab() {
        val cb = createLocationCallbacks()
        val hDp = ui.screenHeightDp()
        val sceneMaxH = ui.dp(when {
            hDp < 640f -> 154
            hDp < 720f -> 206
            else -> 244
        })
        persistentSceneView.setMaxHeightPx(sceneMaxH)
        persistentSceneView.bind(gameState, prefs.reduceMotion)

        // Centered tight 4:3 frame matching card rhythm cleanly — crisp full-width postcard on tall phones!
        val sceneFrame = ui.wrapInRoundedFrame(persistentSceneView, ui.borderDim).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = ui.dp(6)
            }
        }
        contentColumn.addView(sceneFrame)
        contentColumn.addView(LocationScreenBuilder.buildSceneQuickRail(this, ui, gameState, cb = cb))

        contentColumn.addView(
            LocationScreenBuilder.buildLocationActions(
                context = this,
                ui = ui,
                state = gameState,
                areaUi = areaUiState,
                cb = cb
            )
        )
    }

    private fun renderModalOverlay() {
        // Mandatory encounters (June Share / Contested Crate) ALWAYS take priority in a modal card!
        val cb = createLocationCallbacks()
        val modalKey: String? = when {
            appMode == AppMode.PLAYING && migrationError == null && gameState.pendingShareDecision -> "mandatory_share"
            appMode == AppMode.PLAYING && migrationError == null && gameState.pendingConflict != null -> "mandatory_conflict"
            currentOverlay is OverlayScreen.None -> null
            currentOverlay is OverlayScreen.AdminBook -> "AdminBook_${(currentOverlay as OverlayScreen.AdminBook).tab}"
            currentOverlay is OverlayScreen.SaveSlots -> "SaveSlots_${(currentOverlay as OverlayScreen.SaveSlots).mode}"
            currentOverlay is OverlayScreen.Casino -> "Casino_${(currentOverlay as OverlayScreen.Casino).game.id}"
            else -> currentOverlay::class.simpleName
        }
        val reuseScroll = modalKey != null && modalKey == lastRenderedModalKey && activeModalScroll != null && modalBackdrop.childCount > 0
        val prevModalScrollY = if (reuseScroll) {
            activeModalScroll?.scrollY ?: 0
        } else {
            0
        }
        lastRenderedModalKey = modalKey

        if (!reuseScroll) {
            modalBackdrop.removeAllViews()
            activeModalScroll = null
        }

        val mandatoryView: View? = when {
            appMode == AppMode.PLAYING && migrationError == null && gameState.pendingShareDecision ->
                LocationScreenBuilder.buildJuneShareModal(this, ui, gameState, cb)
            appMode == AppMode.PLAYING && migrationError == null && gameState.pendingConflict != null ->
                LocationScreenBuilder.buildConflictModal(this, ui, gameState, cb)
            else -> null
        }

        val modalBody: View?
        val dismissible: Boolean
        if (mandatoryView != null) {
            modalBody = mandatoryView
            dismissible = false
        } else {
            dismissible = currentOverlay !is OverlayScreen.Minigame && currentOverlay !is OverlayScreen.Casino
            modalBody = when (val ov = currentOverlay) {
                OverlayScreen.None -> null
                is OverlayScreen.SaveSlots -> TitleAndLoadingScreenBuilder.buildSaveSlotsModal(
                    context = this,
                    ui = ui,
                    mode = ov.mode,
                    slots = saveRepo.listSaveSlots(),
                    lastPlayedSlot = prefs.lastPlayedSlot,
                    onLoadSlot = { slotId -> beginEnterSlot(slotId, createFresh = false) },
                    onStartNewInSlot = { slotId -> beginEnterSlot(slotId, createFresh = true) },
                    onDeleteSlot = { slotId ->
                        saveRepo.deleteSlot(slotId)
                        sound.playSfx(SfxCue.UI_BACK)
                        showToast(
                            L10n.t("Deleted Save Slot #$slotId.", "Save Slot #$slotId dihapus."),
                            null,
                            isWarning = false
                        )
                        if (appMode == AppMode.TITLE) {
                            renderTitleScreen()
                        }
                        renderModalOverlay()
                    },
                    onBack = {
                        sound.playSfx(SfxCue.UI_BACK)
                        currentOverlay = OverlayScreen.None
                        updateModalOnly()
                    }
                )
                is OverlayScreen.Tutorial -> GuideAndTutorialBuilder.buildTutorialModal(
                    context = this,
                    ui = ui,
                    stepIndex = ov.step,
                    onStepChange = { nextStep ->
                        sound.playSfx(SfxCue.UI_CONFIRM)
                        currentOverlay = OverlayScreen.Tutorial(nextStep)
                        renderModalOverlay()
                    },
                    onLanguageToggle = { nextLang ->
                        prefs.language = nextLang
                        L10n.lang = nextLang
                        sound.playSfx(SfxCue.UI_CONFIRM)
                        renderScreen(preserveScroll = true)
                    },
                    onFinish = { finishTutorial() }
                )
                is OverlayScreen.QuickHint -> GuideAndTutorialBuilder.buildQuickHintModal(
                    context = this,
                    ui = ui,
                    state = gameState,
                    pinnedGoalId = prefs.pinnedGoalId,
                    selectedRefIdx = ov.refIdx,
                    selectedDropLoc = ov.dropLoc,
                    onSelectRefIdx = { idx ->
                        sound.playUiSfx(UiSfx.TAB)
                        currentOverlay = ov.copy(refIdx = idx)
                        renderModalOverlay()
                    },
                    onSelectDropLoc = { loc ->
                        sound.playUiSfx(UiSfx.SELECT)
                        currentOverlay = ov.copy(dropLoc = loc)
                        renderModalOverlay()
                    },
                    onJumpToLocation = { loc ->
                        sound.playSfx(SfxCue.UI_CONFIRM)
                        viewingMapRegion = loc.region
                        selectedMapDest = loc
                        currentOverlay = OverlayScreen.None
                        currentTab = MainTab.MAP
                        renderScreen(preserveScroll = false)
                    },
                    onOpenObjectivesTab = {
                        sound.playSfx(SfxCue.UI_CONFIRM)
                        currentOverlay = OverlayScreen.None
                        currentTab = MainTab.HERO
                        heroSubTab = 0
                        renderScreen(preserveScroll = false)
                    },
                    onOpenSkillsTab = {
                        sound.playSfx(SfxCue.UI_CONFIRM)
                        currentOverlay = OverlayScreen.None
                        currentTab = MainTab.HERO
                        heroSubTab = 1
                        renderScreen(preserveScroll = false)
                    },
                    onReplayTutorial = {
                        sound.playSfx(SfxCue.UI_CONFIRM)
                        currentOverlay = OverlayScreen.Tutorial(0)
                        renderModalOverlay()
                    },
                    onClose = {
                        sound.playSfx(SfxCue.UI_BACK)
                        currentOverlay = OverlayScreen.None
                        updateModalOnly()
                    }
                )
                is OverlayScreen.Dialogue -> LocationScreenBuilder.buildDialogueOverlay(
                    context = this,
                    ui = ui,
                    assets = assetsStore,
                    state = gameState,
                    npc = ov.npc,
                    onChoice = { node, outcomeKey ->
                        if (outcomeKey == "dialogue.close") {
                            sound.playSfx(SfxCue.UI_BACK)
                            currentOverlay = OverlayScreen.None
                            updateModalOnly()
                        } else {
                            if (outcomeKey == "market.trade") {
                                val hasSellable = ItemId.entries.any { it.sellPrice != null && (gameState.pack[it] ?: 0) > 0 }
                                areaUiState = areaUiState.copy(marketSubTab = if (hasSellable) 1 else 0)
                            }
                            val outcome = GameEngine.handleDialogueOutcome(gameState, outcomeKey)
                            currentOverlay = OverlayScreen.None
                            applyOutcome(outcome, "dialogue_${node.id}_$outcomeKey")
                        }
                    },
                    onBack = {
                        sound.playSfx(SfxCue.UI_BACK)
                        currentOverlay = OverlayScreen.None
                        updateModalOnly()
                    }
                )
                is OverlayScreen.Loot -> LocationScreenBuilder.buildLootModal(
                    context = this,
                    ui = ui,
                    state = gameState,
                    fromBoxcar = ov.fromBoxcar,
                    spotIndex = ov.spotIndex,
                    cb = cb,
                    onClose = {
                        sound.playSfx(SfxCue.UI_BACK)
                        currentOverlay = OverlayScreen.None
                        updateModalOnly()
                    }
                )
                is OverlayScreen.Settings -> SettingsScreenBuilder.build(
                    context = this,
                    ui = ui,
                    prefs = prefs,
                    state = gameState,
                    updateState = updateUiState,
                    cb = SettingsScreenBuilder.Callbacks(
                        onBack = {
                            sound.playSfx(SfxCue.UI_BACK)
                            currentOverlay = OverlayScreen.None
                            updateModalOnly()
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
                            sound.playUiSfx(UiSfx.CONFIRM)
                            updater.openInstallPermissionSettings(this)
                        },
                        onContinueInstall = {
                            sound.playUiSfx(UiSfx.CONFIRM)
                            updater.continuePendingInstall(this)
                        },
                        onLanguageChanged = {
                            sound.playUiSfx(UiSfx.CONFIRM)
                            renderScreen(preserveScroll = true)
                        },
                        onPrefsChanged = {
                            // Live in-place apply: ZERO modal or screen rebuild = ZERO blink!
                            sound.syncAudio(isInTitleOrLoading = appMode != AppMode.PLAYING, state = gameState, isLoading = appMode == AppMode.LOADING)
                            persistentSceneView.bind(gameState, prefs.reduceMotion)
                            if (appMode == AppMode.TITLE && titleAndLoadingHost.childCount > 0) {
                                propagateReduceMotionToTitle(titleAndLoadingHost, prefs.reduceMotion)
                            }
                        },
                        onVolumeChanged = {
                            sound.applyVolumes()
                            if ((prefs.musicEnabled && prefs.musicVolume > 0) || (prefs.ambientEnabled && prefs.ambientVolume > 0)) {
                                sound.syncAudio(isInTitleOrLoading = appMode != AppMode.PLAYING, state = gameState, isLoading = appMode == AppMode.LOADING)
                            }
                        },
                        onSfxPreview = {
                            sound.playSfxPreview()
                        },
                        onExportPerfLog = {
                            sound.playUiSfx(UiSfx.CONFIRM)
                            val f = saveRepo.exportPerfLog()
                            showToast(
                                L10n.t("Exported perf log to ${f.name}", "Log performa diekspor ke ${f.name}"),
                                null,
                                isWarning = false
                            )
                        },
                        onExitToTitle = if (appMode == AppMode.PLAYING) {
                            {
                                sound.playSfx(SfxCue.UI_BACK)
                                exitToTitleMenu()
                            }
                        } else null,
                        onSecretVersionTap = { if (appMode == AppMode.PLAYING) handleSecretAdminTap() }
                    )
                )
                is OverlayScreen.AdminBook -> AdminBookBuilder.build(
                    context = this,
                    ui = ui,
                    state = gameState,
                    selectedTab = ov.tab,
                    itemFilter = ov.itemFilter,
                    clockPaused = clockPausedByAdmin,
                    cb = AdminBookBuilder.Callbacks(
                        onSelectTab = { nextTab ->
                            sound.playSfx(SfxCue.UI_CONFIRM)
                            currentOverlay = ov.copy(tab = nextTab)
                            renderModalOverlay()
                        },
                        onSelectItemFilter = { nextFilter ->
                            sound.playSfx(SfxCue.UI_CONFIRM)
                            currentOverlay = ov.copy(itemFilter = nextFilter)
                            renderModalOverlay()
                        },
                        onToggleClockPause = {
                            clockPausedByAdmin = !clockPausedByAdmin
                            sound.playSfx(SfxCue.UI_CONFIRM)
                            renderTopBar()
                            renderModalOverlay()
                            syncPassiveClockLoop()
                        },
                        onGrantItem = { item, qty ->
                            applyOutcome(GameEngine.adminGrantItem(gameState, item, qty), "admin_item_${item.id}")
                        },
                        onToggleTool = { tool ->
                            applyOutcome(GameEngine.adminToggleTool(gameState, tool), "admin_tool_${tool.id}")
                        },
                        onAddCash = { amount ->
                            applyOutcome(GameEngine.adminAddCash(gameState, amount), "admin_cash")
                        },
                        onRestoreVitals = {
                            applyOutcome(GameEngine.adminRestoreVitals(gameState), "admin_vitals")
                        },
                        onAddCp = {
                            applyOutcome(GameEngine.adminAddCp(gameState, 1), "admin_cp")
                        },
                        onClearPack = {
                            applyOutcome(GameEngine.adminClearPack(gameState), "admin_clear_pack")
                        },
                        onTeleport = { dest ->
                            currentOverlay = OverlayScreen.None
                            currentTab = MainTab.AREA
                            applyOutcome(GameEngine.adminTeleport(gameState, dest), "admin_tp_${dest.id}")
                        },
                        onSetWeather = { w ->
                            applyOutcome(GameEngine.adminSetWeather(gameState, w), "admin_weather_${w.id}")
                        },
                        onSetTimeOfDay = { minOfDay ->
                            applyOutcome(GameEngine.adminSetTimeOfDay(gameState, minOfDay), "admin_time_$minOfDay")
                        },
                        onAdvanceMinutes = { mins ->
                            applyOutcome(GameEngine.adminAdvanceMinutes(gameState, mins), "admin_adv_$mins")
                        },
                        onAdjustTrust = { npc, delta ->
                            applyOutcome(GameEngine.adminAdjustNpcTrust(gameState, npc, delta), "admin_trust_${npc.id}")
                        },
                        onTalkToNpc = { npc ->
                            sound.playSfx(SfxCue.UI_CONFIRM)
                            currentOverlay = OverlayScreen.Dialogue(npc)
                            updateModalOnly()
                        },
                        onUnlockFacility = { fac ->
                            applyOutcome(GameEngine.adminUnlockFacility(gameState, fac), "admin_fac_${fac.id}")
                        },
                        onUnlockAllBlueprints = {
                            applyOutcome(GameEngine.adminUnlockAllBlueprints(gameState), "admin_unlock_bps")
                        },
                        onJumpToEvent = { ev ->
                            currentOverlay = OverlayScreen.None
                            currentTab = MainTab.AREA
                            applyOutcome(GameEngine.adminJumpToEvent(gameState, ev), "admin_ev_${ev.id}")
                        },
                        onClose = {
                            sound.playSfx(SfxCue.UI_BACK)
                            currentOverlay = OverlayScreen.None
                            updateModalOnly()
                        },
                        onUnlockCoastRegion = {
                            applyOutcome(GameEngine.adminUnlockCoastRegion(gameState), "admin_unlock_coast")
                        },
                        onUnlockCapeBeaconAndFerry = {
                            applyOutcome(GameEngine.adminUnlockCapeBeaconAndFerry(gameState), "admin_unlock_beacon")
                        },
                        onAdjustCivicRank = { delta ->
                            applyOutcome(GameEngine.adminAdjustCivicRank(gameState, delta), "admin_civic_$delta")
                        },
                        onSetTideOverride = { tide ->
                            applyOutcome(GameEngine.adminSetTideOverride(gameState, tide), "admin_tide_${tide?.id ?: "auto"}")
                        },
                        onGrantLuckyTokens = { qty ->
                            applyOutcome(GameEngine.adminGrantLuckyTokens(gameState, qty), "admin_tokens_$qty")
                        },
                        onResetCasinoCap = {
                            applyOutcome(GameEngine.adminResetCasinoCap(gameState), "admin_reset_casino")
                        }
                    )
                )
                is OverlayScreen.Minigame -> MinigameOverlayBuilder.build(
                    context = this,
                    ui = ui,
                    assets = assetsStore,
                    state = gameState,
                    action = ov.action,
                    onPlaySfx = { cue -> sound.playSfx(cue) },
                    onComplete = { result ->
                        currentOverlay = OverlayScreen.None
                        val openLoot = (ov.action as? MinigameAction.RailLockpick)?.let { it.fromBoxcar to it.spotIndex }
                        applyOutcome(
                            GameEngine.executeMinigameAction(gameState, ov.action, result),
                            "mg_${ov.action::class.simpleName}",
                            openLootIfAvailable = openLoot
                        )
                    }
                )
                is OverlayScreen.Casino -> CasinoOverlayBuilder.build(
                    context = this,
                    ui = ui,
                    assets = assetsStore,
                    initialState = gameState,
                    game = ov.game,
                    cb = CasinoOverlayBuilder.Callbacks(
                        onStartWager = { game, bet ->
                            val out = GameEngine.startCasinoWager(gameState, game, bet)
                            if (out.success) {
                                gameState = out.state
                                saveRepo.commitState(gameState, "casino_wager_${game.id}_$bet", activeSlotId)
                                renderTopBar()
                                gameState
                            } else {
                                sound.playSfx(out.sfxCue ?: SfxCue.WARNING)
                                showToast(out.message, null, isWarning = true)
                                null
                            }
                        },
                        onSettlePayout = { game, payoutCash, tokensWon, summary ->
                            val out = GameEngine.settleCasinoPayout(gameState, game, payoutCash, tokensWon, summary)
                            gameState = out.state
                            saveRepo.commitState(gameState, "casino_settle_${game.id}", activeSlotId)
                            out.sfxCue?.let { sound.playSfx(it) }
                            renderTopBar()
                            renderBottomNav()
                            showToast(out.message, null, isWarning = false)
                            gameState
                        },
                        onPlaySfx = { cue -> sound.playSfx(cue) },
                        onClose = {
                            sound.playSfx(SfxCue.UI_BACK)
                            currentOverlay = OverlayScreen.None
                            renderScreen(preserveScroll = true)
                        }
                    )
                )
            }
        }

        if (modalBody == null) {
            modalBackdrop.removeAllViews()
            activeModalScroll = null
            modalBackdrop.visibility = View.GONE
            return
        }

        modalBackdrop.visibility = View.VISIBLE
        modalBackdrop.setOnClickListener {
            if (dismissible) {
                if (currentOverlay is OverlayScreen.Tutorial) {
                    finishTutorial()
                } else {
                    sound.playUiSfx(UiSfx.BACK)
                    currentOverlay = OverlayScreen.None
                    updateModalOnly()
                }
            }
        }

        val existingCard = if (reuseScroll) activeModalScroll else null
        if (existingCard != null) {
            // In-place swap inside existing ScrollView: preserves frame & scroll position with ZERO blink!
            existingCard.removeAllViews()
            existingCard.addView(modalBody)
            if (prevModalScrollY > 0) {
                existingCard.scrollTo(0, prevModalScrollY)
            }
        } else {
            // Authentic 9-slice pixel-art dialog frame (wraps neatly without scrolling on normal phones, scrolls safely on huge font scales!)
            val modalCard = ScrollView(this).apply {
                isFillViewport = false
                background = if (mandatoryView == null) {
                    ui.pixelDialogFrameDrawable()
                } else {
                    ui.roundedBox(ui.panelPine, ui.alert, radiusDp = 10, strokeWidthDp = 2)
                }
                elevation = ui.dp(12).toFloat()
                setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
                isClickable = true
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER
                )
                addView(modalBody)
            }
            activeModalScroll = modalCard
            modalBackdrop.addView(modalCard)
            if (prevModalScrollY > 0) {
                modalCard.post { modalCard.scrollTo(0, prevModalScrollY) }
            }
        }
    }

    private fun propagateReduceMotionToTitle(root: View, reduce: Boolean) {
        if (root is TitleBackdropView) {
            root.setReduceMotion(reduce)
        } else if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                propagateReduceMotionToTitle(root.getChildAt(i), reduce)
            }
        }
    }

    private fun renderBottomNav() {
        bottomNavContainer.removeAllViews()

        val usedSlots = GameRules.packSlotsUsed(gameState)
        val capSlots = GameRules.packSlotLimit(gameState)
        val packBase = L10n.t("Pack", "Tas")
        val hasUnlearnedBp = GameRules.hasUnlearnedBlueprintInPack(gameState)
        val packBaseCount = if (usedSlots > 0) "$packBase $usedSlots/$capSlots" else packBase
        val packLabel = if (hasUnlearnedBp) "$packBaseCount ★" else packBaseCount
        val heroBase = L10n.t("Goals", "Misi")
        val heroLabel = if (gameState.cp > 0) "$heroBase ★" else heroBase

        val items = listOf(
            Triple(MainTab.AREA, "Area", "runtime/ui/ic_base_24.png"),
            Triple(MainTab.MAP, L10n.t("Map", "Peta"), "runtime/ui/ic_map_24.png"),
            Triple(MainTab.PACK, packLabel, "runtime/ui/ic_pack_24.png"),
            Triple(MainTab.HERO, heroLabel, "runtime/ui/ic_objective_24.png")
        )

        for ((tab, label, icon) in items) {
            val selected = currentOverlay is OverlayScreen.None && currentTab == tab
            val highlightBadge = (tab == MainTab.HERO && gameState.cp > 0) || (tab == MainTab.PACK && hasUnlearnedBp)
            val tabView = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                isSelected = selected
                background = ui.rippleBox(Color.TRANSPARENT, null, radiusDp = 0, strokeWidthDp = 0, rippleColor = ui.rippleAmber)
                contentDescription = if (selected) "$label tab, selected" else "$label tab"
                layoutParams = LinearLayout.LayoutParams(0, ui.dp(54), 1f)

                // Non-color top selection indicator bar (PRD Gate G4)
                addView(View(this@MainActivity).apply {
                    setBackgroundColor(if (selected) ui.amber else ui.borderDim)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        if (selected) ui.dp(3) else ui.dp(1)
                    )
                })

                val inner = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        0,
                        1f
                    )
                    addView(ui.pixelIcon(icon, 20).apply {
                        (layoutParams as LinearLayout.LayoutParams).apply {
                            gravity = Gravity.CENTER_HORIZONTAL
                            bottomMargin = ui.dp(2)
                        }
                    })
                    addView(TextView(this@MainActivity).apply {
                        text = if (selected) "● $label" else label
                        setTextColor(
                            when {
                                selected -> ui.amber
                                highlightBadge -> ui.recovery
                                else -> ui.paper
                            }
                        )
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                        ui.applyFont(this, bold = selected || highlightBadge)
                        gravity = Gravity.CENTER
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        )
                    })
                }
                addView(inner)

                setOnClickListener {
                    ui.haptic(it)
                    sound.playUiSfx(UiSfx.TAB)
                    currentOverlay = OverlayScreen.None
                    currentTab = tab
                    renderScreen(preserveScroll = false)
                }
            }
            bottomNavContainer.addView(tabView)
        }
    }

    private fun createLocationCallbacks() = LocationScreenBuilder.Callbacks(
        onUpdateAreaUi = { nextUi ->
            val isTabSwitch = nextUi.garageSubTab != areaUiState.garageSubTab ||
                nextUi.garageCookCraftMode != areaUiState.garageCookCraftMode ||
                nextUi.marketSubTab != areaUiState.marketSubTab ||
                nextUi.railSubTab != areaUiState.railSubTab ||
                nextUi.damSubTab != areaUiState.damSubTab ||
                nextUi.wharfSubTab != areaUiState.wharfSubTab ||
                nextUi.loungeSubTab != areaUiState.loungeSubTab
            areaUiState = nextUi
            sound.playUiSfx(if (isTabSwitch) UiSfx.TAB else UiSfx.SELECT)
            renderContentOnly(preserveScroll = true)
        },
        onListenRadio = { applyOutcome(GameEngine.listenToRadio(gameState), "listen_radio") },
        onExploreFreely = { applyOutcome(GameEngine.exploreFreely(gameState), "explore_freely") },
        onOpenDialogue = { npc ->
            sound.playSfx(SfxCue.UI_CONFIRM)
            currentOverlay = OverlayScreen.Dialogue(npc)
            updateModalOnly()
        },
        onRest = { applyOutcome(GameEngine.restAtHome(gameState), "rest") },
        onSleep = { applyOutcome(GameEngine.sleepAtHome(gameState), "sleep") },
        onEatItem = { item -> applyOutcome(GameEngine.eatItem(gameState, item), "eat_${item.id}") },
        onDrinkItem = { item -> applyOutcome(GameEngine.drinkItem(gameState, item), "drink_${item.id}") },
        onDrinkRainBarrel = { applyOutcome(GameEngine.drinkRainBarrel(gameState), "drink_rain_barrel") },
        onUnloadAll = { applyOutcome(GameEngine.unloadAllToStash(gameState), "unload_all") },
        onBuildFacility = { fac: FacilityId, useJune: Boolean ->
            applyOutcome(GameEngine.buildFacility(gameState, fac, useJune), "build_${fac.id}")
        },
        onUnloadAndBuildFacility = { fac: FacilityId, useJune: Boolean ->
            applyOutcome(GameEngine.unloadAndBuildFacility(gameState, fac, useJune), "unload_build_${fac.id}")
        },
        onUpgradeFacility = { fac: FacilityId ->
            applyOutcome(GameEngine.upgradeFacility(gameState, fac), "upgrade_${fac.id}")
        },
        onCookRecipe = { recipe: CookRecipeId ->
            launchOrRunMinigame(MinigameAction.GarageCook(recipe))
        },
        onSmeltRecipe = { recipe: SmeltRecipeId ->
            applyOutcome(GameEngine.smeltRecipe(gameState, recipe), "smelt_${recipe.id}")
        },
        onCraftTool = { recipe: CraftToolRecipe ->
            applyOutcome(GameEngine.craftTool(gameState, recipe), "craft_${recipe.tool.id}")
        },
        onCraftWorkbenchGear = { recipe: WorkbenchGearRecipe ->
            applyOutcome(GameEngine.craftWorkbenchGear(gameState, recipe), "wb_${recipe.id}")
        },
        onPlantCrop = { applyOutcome(GameEngine.plantCrop(gameState), "plant_crop") },
        onWaterPlot = { applyOutcome(GameEngine.waterPlot(gameState), "water_plot") },
        onHarvestPlot = { applyOutcome(GameEngine.harvestPlot(gameState), "harvest_plot") },
        onMineQuarry = { item: ItemId -> launchOrRunMinigame(MinigameAction.QuarryMine(item)) },
        onReturnCart = { applyOutcome(GameEngine.returnBorrowedCart(gameState), "return_cart") },
        onSearchBoxcar = { launchOrRunMinigame(MinigameAction.RailLockpick(fromBoxcar = true, spotIndex = 0)) },
        onSearchSpot = { idx -> launchOrRunMinigame(MinigameAction.RailLockpick(fromBoxcar = false, spotIndex = idx)) },
        onOpenLootModal = { fromBoxcar, idx ->
            sound.playSfx(SfxCue.UI_CONFIRM)
            currentOverlay = OverlayScreen.Loot(fromBoxcar, idx)
            updateModalOnly()
        },
        onInsightBestSpot = { applyOutcome(GameEngine.useInsightRevealBestSpot(gameState), "insight_best_spot") },
        onTakeLoot = { fromBoxcar, idx, item, qty ->
            applyOutcome(GameEngine.takeLootItem(gameState, fromBoxcar, idx, item, qty), "take_${item.id}")
        },
        onTakeAllLoot = { fromBoxcar, idx ->
            applyOutcome(GameEngine.takeAllLootFromSpot(gameState, fromBoxcar, idx), "take_all_${fromBoxcar}_$idx")
        },
        onLeaveLoot = { fromBoxcar, idx ->
            applyOutcome(GameEngine.leaveSpotLoot(gameState, fromBoxcar, idx), "leave_loot")
        },
        onFishAtWater = { launchOrRunMinigame(MinigameAction.Fishing(GameRules.rollFishingSpecies(gameState))) },
        onChopWoods = { launchOrRunMinigame(MinigameAction.WoodsChop) },
        onForageWoods = { launchOrRunMinigame(MinigameAction.WoodsForage) },
        onHuntWoods = { launchOrRunMinigame(MinigameAction.WoodsHunt(GameRules.rollHuntPrey(gameState))) },
        onSetSnare = { applyOutcome(GameEngine.setWoodsSnare(gameState), "set_snare") },
        onCheckSnare = { applyOutcome(GameEngine.checkWoodsSnare(gameState), "check_snare") },
        onSalvageDam = { launchOrRunMinigame(MinigameAction.DamVoltage) },
        onContributeDam = { applyOutcome(GameEngine.contributeToHydroDam(gameState), "contribute_dam") },
        onCompleteDam = { applyOutcome(GameEngine.completeHydroDam(gameState), "complete_dam") },
        onCompleteEndgameProject = { proj: FacilityId ->
            applyOutcome(GameEngine.completeEndgameProject(gameState, proj), "endgame_${proj.id}")
        },
        onCompleteDailyJob = { applyOutcome(GameEngine.completeDailyJob(gameState), "complete_daily_job") },
        onJuneShareChoice = { honor ->
            applyOutcome(
                GameEngine.resolveJuneShare(gameState, honor),
                "june_share_$honor",
                openLootIfAvailable = true to 0
            )
        },
        onConflictTalk = {
            val spot = gameState.pendingConflict?.spotIndex ?: 0
            applyOutcome(GameEngine.resolveContestedTalk(gameState), "conflict_talk", openLootIfAvailable = false to spot)
        },
        onConflictTradeRation = {
            val spot = gameState.pendingConflict?.spotIndex ?: 0
            applyOutcome(GameEngine.resolveContestedTradeRation(gameState), "conflict_ration", openLootIfAvailable = false to spot)
        },
        onConflictBrace = { applyOutcome(GameEngine.resolveContestedBrace(gameState), "conflict_brace") },
        onConflictPushBack = {
            val spot = gameState.pendingConflict?.spotIndex ?: 0
            applyOutcome(GameEngine.resolveContestedPushBack(gameState), "conflict_push", openLootIfAvailable = false to spot)
        },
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
        onRescue = { applyOutcome(GameEngine.executeRescue(gameState), "rescue") },
        onContributeTrestle = { applyOutcome(GameEngine.contributeSouthRailTrestle(gameState), "contribute_trestle") },
        onCompleteTrestle = { applyOutcome(GameEngine.completeSouthRailTrestle(gameState), "complete_trestle") },
        onContributeBeacon = { applyOutcome(GameEngine.contributeCapeBeacon(gameState), "contribute_beacon") },
        onCompleteBeacon = { applyOutcome(GameEngine.completeCapeBeacon(gameState), "complete_beacon") },
        onBuildCoastFacility = { fac -> applyOutcome(GameEngine.buildCoastFacility(gameState, fac), "build_coast_${fac.id}") },
        onSleepWharfOutpost = { applyOutcome(GameEngine.sleepAtWharfOutpost(gameState), "sleep_wharf") },
        onSendBargeToGarage = { applyOutcome(GameEngine.sendBargeToGarage(gameState), "send_barge") },
        onCookCoastRecipe = { recipe -> launchOrRunMinigame(MinigameAction.GarageCook(recipe)) },
        onCraftCoastGear = { recipe -> applyOutcome(GameEngine.craftCoastGear(gameState, recipe), "craft_coast_${recipe.id}") },
        onBuyWharfItem = { item, qty -> applyOutcome(GameEngine.buyWharfItem(gameState, item, qty), "buy_wharf_${item.id}") },
        onSellWharfItem = { item, qty -> applyOutcome(GameEngine.sellWharfItem(gameState, item, qty), "sell_wharf_${item.id}") },
        onHarvestSalt = { applyOutcome(GameEngine.harvestSaltmarshSalt(gameState), "harvest_salt") },
        onCollectSaltRack = { applyOutcome(GameEngine.collectSaltRack(gameState), "collect_salt_rack") },
        onSetCrabPot = { applyOutcome(GameEngine.setCrabPot(gameState), "set_crab_pot") },
        onCheckCrabPot = { applyOutcome(GameEngine.checkCrabPot(gameState), "check_crab_pot") },
        onDigClams = { launchOrRunMinigame(MinigameAction.CoastalClamDig) },
        onSalvageWreck = { launchOrRunMinigame(MinigameAction.ShipwreckSalvage) },
        onFishDeepSea = { launchOrRunMinigame(MinigameAction.DeepSeaFishing(GameRules.rollDeepSeaSpecies(gameState))) },
        onCompleteCivicContract = { applyOutcome(GameEngine.completeCivicContract(gameState), "civic_contract") },
        onRedeemLuckyToken = { prize, cost -> applyOutcome(GameEngine.redeemLuckyTokenPrize(gameState, prize, cost), "redeem_token_${prize.id}") },
        onOpenCasinoGame = { game ->
            sound.playSfx(SfxCue.UI_CONFIRM)
            currentOverlay = OverlayScreen.Casino(game)
            updateModalOnly()
        },
        onReturnWharf = { applyOutcome(GameEngine.travelTo(gameState, LocationId.TIDEWATER_WHARF), "travel_wharf") }
    )

    // Package-internal test inspection helpers (never surfaced in UI)
    internal fun testWindowRoot(): FrameLayout = windowRoot
    internal fun testTitleHost(): FrameLayout = titleAndLoadingHost
    internal fun testToastHost(): FrameLayout = toastHost
    internal fun testModalBackdrop(): FrameLayout = modalBackdrop
    internal fun testTopBar(): LinearLayout = topBarContainer
    internal fun testBottomNav(): LinearLayout = bottomNavContainer
    internal fun testGameState(): GameState = gameState
    internal fun testAppModeName(): String = appMode.name
    internal fun testActiveSlotId(): Int = activeSlotId
    internal fun testApplyGameState(state: GameState) {
        loadingToken++
        appMode = AppMode.PLAYING
        gameState = state
        viewingMapRegion = state.location.region
        renderScreen(preserveScroll = false)
    }
}
