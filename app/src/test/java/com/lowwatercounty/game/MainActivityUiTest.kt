package com.lowwatercounty.game

import android.text.Spanned
import android.text.style.ImageSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.lowwatercounty.game.data.UserPrefs
import com.lowwatercounty.game.sim.AppLang
import com.lowwatercounty.game.sim.ContestedCrateState
import com.lowwatercounty.game.sim.FacilityId
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.ItemId
import com.lowwatercounty.game.sim.L10n
import com.lowwatercounty.game.sim.LocationId
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class MainActivityUiTest {

    private fun launchWithLang(lang: AppLang = AppLang.EN): MainActivity {
        val ctx = RuntimeEnvironment.getApplication()
        UserPrefs(ctx).language = lang
        L10n.lang = lang
        return Robolectric.buildActivity(MainActivity::class.java).setup().get()
    }

    private fun collectViews(root: View): List<View> {
        val out = mutableListOf<View>()
        fun walk(v: View) {
            out.add(v)
            if (v is ViewGroup) {
                for (i in 0 until v.childCount) {
                    walk(v.getChildAt(i))
                }
            }
        }
        walk(root)
        return out
    }

    private fun findTextView(root: View, predicate: (String) -> Boolean): TextView? =
        collectViews(root).filterIsInstance<TextView>().firstOrNull { predicate(it.text?.toString().orEmpty()) }

    private fun findByContentDesc(root: View, predicate: (String) -> Boolean): View? =
        collectViews(root).firstOrNull { predicate(it.contentDescription?.toString().orEmpty()) }

    private fun layoutAtDp(activity: MainActivity, widthDp: Int, heightDp: Int) {
        val root = activity.testWindowRoot()
        val d = activity.resources.displayMetrics.density
        val wPx = (widthDp * d).toInt()
        val hPx = (heightDp * d).toInt()
        root.measure(
            View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(hPx, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, wPx, hPx)
    }

    @Test
    fun toastHostIsAboveModalBackdropAndDisplaysModalConflictFeedback() {
        val activity = launchWithLang(AppLang.EN)
        val root = activity.testWindowRoot()
        val modal = activity.testModalBackdrop()
        val toast = activity.testToastHost()

        assertTrue(
            "toastHost must be layered above modalBackdrop so modal actions show visible feedback",
            root.indexOfChild(toast) > root.indexOfChild(modal)
        )

        // Enter mandatory Contested Crate encounter at Rail Yard
        activity.testApplyGameState(
            GameState(
                day = 2,
                location = LocationId.RAIL_YARD,
                flags = setOf("tutorial.guide_seen"),
                pendingConflict = ContestedCrateState(spotIndex = 0)
            )
        )
        assertEquals(View.VISIBLE, modal.visibility)

        val talkBtn = findTextView(modal) { it.contains("Talk (Negotiate", ignoreCase = true) }
        assertNotNull("Expected Talk button inside contested crate modal", talkBtn)
        // Click parent actionTile (which has the OnClickListener)
        (talkBtn!!.parent?.parent as? View)?.performClick() ?: talkBtn.performClick()

        assertEquals(View.VISIBLE, toast.visibility)
        val toastText = collectViews(toast).filterIsInstance<TextView>().joinToString(" ") { it.text?.toString().orEmpty() }
        assertTrue("Expected negotiation toast above modal, got: $toastText", toastText.contains("Ration", ignoreCase = true))

        // Back press during mandatory encounter must keep modal open and display warning toast on top
        activity.onBackPressedDispatcher.onBackPressed()
        assertEquals(View.VISIBLE, modal.visibility)
        assertEquals(View.VISIBLE, toast.visibility)
    }

    @Test
    fun tutorialWalkthroughCompletesSupportsLanguageToggleAndPersistsSeenFlag() {
        val activity = launchWithLang(AppLang.ID)
        assertEquals("TITLE", activity.testAppModeName())

        // Enter New Game from Title Screen -> Loading Screen -> Gameplay with Tutorial modal
        val newGameBtn = findByContentDesc(activity.testTitleHost()) { it == "New Game" }
        assertNotNull("Expected New Game button on fresh Title Screen", newGameBtn)
        newGameBtn!!.performClick()
        assertEquals("LOADING", activity.testAppModeName())
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(1400L, TimeUnit.MILLISECONDS)
        assertEquals("PLAYING", activity.testAppModeName())

        val modal = activity.testModalBackdrop()
        assertEquals(View.VISIBLE, modal.visibility)
        assertNotNull(findTextView(modal) { it.contains("Panduan") && it.contains("1/4") })

        // Toggle Bahasa Indonesia -> English (US) right inside Tutorial!
        val langBtn = findTextView(modal) { it == "ID | EN" }
        assertNotNull("Expected ID | EN toggle inside Tutorial", langBtn)
        langBtn!!.performClick()
        assertEquals(AppLang.EN, L10n.lang)
        assertNotNull(findTextView(modal) { it.contains("Tutorial") && it.contains("1/4") })

        repeat(3) {
            val nextBtn = findTextView(modal) { it.contains("Next") }
            assertNotNull("Expected Next button on tutorial step ${it + 1}", nextBtn)
            nextBtn!!.performClick()
        }
        assertNotNull(findTextView(modal) { it.contains("4/4") })

        val finishBtn = findTextView(modal) { it.contains("Start Playing") }
        assertNotNull(finishBtn)
        finishBtn!!.performClick()

        assertEquals(View.GONE, modal.visibility)
        assertTrue("tutorial.guide_seen" in activity.testGameState().flags)
    }

    @Test
    fun staticHudDisplaysOneTapQuickEatAndQuickHealButtonsWhenHungryAndInjured() {
        val activity = launchWithLang(AppLang.ID)
        findTextView(activity.testModalBackdrop()) { it.contains("Lewati") }?.performClick()

        activity.testApplyGameState(
            GameState(
                location = LocationId.WOODS,
                health = 50,
                hunger = 25,
                bruised = true,
                flags = setOf("tutorial.guide_seen"),
                pack = mapOf(ItemId.RATION to 1, ItemId.BANDAGE to 1)
            )
        )
        layoutAtDp(activity, 360, 780)

        val topBar = activity.testTopBar()
        val eatBtn = findByContentDesc(topBar) { it.startsWith("Quick Eat") }
        assertNotNull("Expected 1-tap Quick Eat button on static HUD when hungry", eatBtn)
        eatBtn!!.performClick()
        assertEquals(60, activity.testGameState().hunger)

        val healBtn = findByContentDesc(topBar) { it.startsWith("Quick Heal") }
        assertNotNull("Expected 1-tap Quick Heal button on static HUD when injured", healBtn)
        healBtn!!.performClick()
        assertEquals(80, activity.testGameState().health)
        assertFalse(activity.testGameState().bruised)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h640dp-xxhdpi")
    fun allThreeResidentsAtGarageEveningAreVisibleAndClickableOnNarrowPhone() {
        val activity = launchWithLang(AppLang.EN)
        findTextView(activity.testModalBackdrop()) { it.contains("Skip") }?.performClick()

        // 8:00 PM at Mercer Garage -> June, Eli, AND Mae are all present simultaneously!
        activity.testApplyGameState(
            GameState(
                day = 1,
                minuteOfDay = 20 * 60,
                location = LocationId.GARAGE,
                flags = setOf("tutorial.guide_seen", "tutorial.radio_heard")
            )
        )
        layoutAtDp(activity, 320, 640)

        val root = activity.testWindowRoot()
        for (name in listOf("June Mercer", "Eli Reed", "Mae Collins")) {
            val chip = findByContentDesc(root) { it == "Talk to $name" }
            assertNotNull("Missing resident chip for $name", chip)
            assertTrue("$name chip must have positive width", chip!!.width > 0)
            assertTrue("$name chip must have positive height", chip.height > 0)
        }

        // Tap Mae -> opens Dialogue Modal immediately without scrolling
        val maeChip = findByContentDesc(root) { it == "Talk to Mae Collins" }!!
        maeChip.performClick()
        val modal = activity.testModalBackdrop()
        assertEquals(View.VISIBLE, modal.visibility)
        assertNotNull(findTextView(modal) { it.contains("Mae Collins") })
    }

    @Test
    fun backpackGridShowsStackCapSourceHintGearTabAndSnapsSelectionAfterUnload() {
        val activity = launchWithLang(AppLang.EN)
        findTextView(activity.testModalBackdrop()) { it.contains("Skip") }?.performClick()

        activity.testApplyGameState(
            GameState(
                location = LocationId.GARAGE,
                flags = setOf("tutorial.guide_seen"),
                pack = mapOf(ItemId.LUMBER to 6, ItemId.SCRAP to 2, ItemId.FISHING_ROD to 1),
                stash = mapOf(ItemId.SEED_PACKET to 2),
                unlockedBlueprints = setOf(ItemId.FISHING_ROD)
            )
        )

        // Open Pack tab
        val packTab = findByContentDesc(activity.testBottomNav()) { it.startsWith("Pack") }
        assertNotNull(packTab)
        packTab!!.performClick()
        layoutAtDp(activity, 360, 780)

        val root = activity.testWindowRoot()
        val scrapSlot = findByContentDesc(root) { it.startsWith("Rusty Scrap, stack of 2 of 10") }
        assertNotNull("Expected Rusty Scrap stack slot in 4-column grid", scrapSlot)
        assertTrue("Grid slot cell must have positive dimensions", scrapSlot!!.width > 0 && scrapSlot.height > 0)

        // Tap Rusty Scrap slot -> inspect details including sourceHint ("Where:") and max stack ("×10/slot")
        scrapSlot.performClick()
        assertNotNull(findTextView(root) { it.contains("×10/slot") })
        assertNotNull(findTextView(root) { it.startsWith("Where:") })

        // Unload entire Rusty Scrap stack -> selection must auto-snap to remaining item (NOT Empty Slot!)
        val unloadStackBtn = findTextView(root) { it.contains("Unload Stack (×2)") }
        assertNotNull(unloadStackBtn)
        unloadStackBtn!!.performClick()

        assertNull("Rusty Scrap should be moved out of pack", activity.testGameState().pack[ItemId.SCRAP])
        assertNull(
            "Inspector should snap to remaining item instead of showing Empty Slot",
            findTextView(root) { it.contains("Empty Slot") }
        )
        assertNotNull(findTextView(root) { it.startsWith("Pine Planks (") })

        // Filter Pack by "Gear" pill -> verify physical Willow Fishing Rod shows Active in Pack!
        val gearFilterBtn = findTextView(root) { it == "Gear" }
        assertNotNull("Expected Gear category filter pill inside unified Pack tab", gearFilterBtn)
        gearFilterBtn!!.performClick()
        assertNotNull(findTextView(root) { it.startsWith("Willow Fishing Rod (") })
        assertNotNull(findTextView(root) { it.contains("Active in Pack") })

        // Switch to Stash tab -> verify Stash grid & Pack button render cleanly
        val stashTabBtn = findTextView(root) { it.startsWith("Stash (") }
        assertNotNull(stashTabBtn)
        stashTabBtn!!.performClick()
        assertNotNull(findTextView(root) { it.startsWith("Pack 1") })
    }

    @Test
    fun filteredBackpackSlotsStayCompactSquareAndOpenWorldGoalsAllowPinningWithoutChapterLabels() {
        val activity = launchWithLang(AppLang.ID)
        findTextView(activity.testModalBackdrop()) { it.contains("Lewati") }?.performClick()

        activity.testApplyGameState(
            GameState(
                location = LocationId.GARAGE,
                flags = setOf("tutorial.guide_seen", "tutorial.radio_heard"),
                pack = mapOf(ItemId.LUMBER to 4, ItemId.STONE to 2)
            )
        )

        // Open Pack tab -> Filter by "Bahan" (1 single row of 4 boxes)
        val packTab = findByContentDesc(activity.testBottomNav()) { it.startsWith("Tas") }
        assertNotNull(packTab)
        packTab!!.performClick()
        val bahanBtn = findTextView(activity.testWindowRoot()) { it == "Bahan" }
        assertNotNull(bahanBtn)
        bahanBtn!!.performClick()
        layoutAtDp(activity, 360, 780)

        // Regression test for Screenshot 1 bug: slot height MUST stay compact (~78dp), NEVER vertically stretched!
        val lumberSlot = findByContentDesc(activity.testWindowRoot()) { it.startsWith("Papan Pinus,") }
        assertNotNull("Expected Papan Pinus slot in filtered Bahan grid", lumberSlot)
        val maxAllowedPx = (92f * activity.resources.displayMetrics.density).toInt()
        assertTrue(
            "Filtered backpack slot must stay compact square (<=92dp), was ${lumberSlot!!.height}px",
            lumberSlot.height in 1..maxAllowedPx
        )

        // Open Goals / Misi tab -> verify ZERO "Ch. 1" / "Ch. 2" / "Chapter" labels and test Pin button
        val goalsTab = findByContentDesc(activity.testBottomNav()) { it.startsWith("Misi") }
        assertNotNull(goalsTab)
        goalsTab!!.performClick()
        layoutAtDp(activity, 360, 780)

        val allTexts = collectViews(activity.testWindowRoot()).filterIsInstance<TextView>().map { it.text?.toString().orEmpty() }
        assertTrue(
            "Open-world UI must not contain Chapter labels, found: ${allTexts.filter { it.contains("Ch.", true) || it.contains("Chapter", true) }}",
            allTexts.none { it.contains("Ch. 1", true) || it.contains("Ch. 2", true) || it.contains("Chapter", true) }
        )
        val pinBtn = findTextView(activity.testWindowRoot()) { it == "Pin" }
        assertNotNull("Expected Pin button on open-world valley project", pinBtn)
        (pinBtn!!.parent as? View)?.performClick() ?: pinBtn.performClick()
        assertNotNull("Pinned label should appear after tapping Pin", findTextView(activity.testWindowRoot()) { it == "Dipantau" })
    }

    @Test
    fun modularGarageLayoutManifestLoadsAllThirteenSpritesInZOrderWithExactHandoffCoords() {
        val ctx = RuntimeEnvironment.getApplication()
        val store = com.lowwatercounty.game.media.PixelAssetStore(ctx)
        val layers = store.garageLayers
        assertEquals(13, layers.size)
        // Verify strict ascending Z order and exact handoff coordinates
        assertEquals(layers.sortedBy { it.z }, layers)
        val byId = layers.associateBy { it.id }
        assertEquals(172, byId["garage_sign"]?.x)
        assertEquals(47, byId["garage_sign"]?.y)
        assertEquals(251, byId["radio"]?.x)
        assertEquals(83, byId["radio"]?.y)
        assertEquals(8, byId["garden_ripe"]?.x)
        assertEquals(161, byId["garden_ripe"]?.y)
        assertEquals(9, byId["garden_empty"]?.x)
        assertEquals(172, byId["garden_empty"]?.y)
        // Verify every single modular sprite decodes cleanly (individual small sprites, NOT 320x240 full frames)
        for (layer in layers) {
            val bmp = store.getBitmap(layer.assetPath)
            assertNotNull("Missing garage sprite bitmap: ${layer.assetPath}", bmp)
            assertTrue("Expected modular sprite (<320px wide) for ${layer.id}, got ${bmp!!.width}", bmp.width < 320)
        }
    }

    @Test
    fun additionsCategoriesAThroughFAllLoadAndRenderCleanly() {
        val ctx = RuntimeEnvironment.getApplication()
        val store = com.lowwatercounty.game.media.PixelAssetStore(ctx)

        // Category A: 9-slice UI buttons, HUD frame & pin icon
        for (path in listOf(
            "runtime/ui/ui_btn_primary_48.png",
            "runtime/ui/ui_btn_secondary_48.png",
            "runtime/ui/ui_btn_disabled_48.png",
            "runtime/ui/ui_hud_frame_48.png",
            "runtime/ui/ic_pin_24.png"
        )) {
            assertNotNull("Missing Category A UI asset: $path", store.getBitmap(path))
        }

        // Category B: Scavenger portraits
        assertNotNull(store.getBitmap("runtime/portraits/portrait_scavenger_neutral_96x112.png"))
        assertNotNull(store.getBitmap("runtime/portraits/portrait_scavenger_guarded_96x112.png"))

        // Category C: World modular props layout & sprites (4 Valley + 2 Coast scenes = 6)
        val worldProps = store.worldPropLayers
        assertEquals(6, worldProps.size)
        for ((sceneKey, layers) in worldProps) {
            assertEquals(layers.sortedBy { it.z }, layers)
            for (l in layers) {
                assertNotNull("Missing Category C prop for $sceneKey: ${l.assetPath}", store.getBitmap(l.assetPath))
            }
        }

        // Category D: Effects sprite sheets
        for (path in listOf(
            "runtime/effects/fx_rain_4f.png",
            "runtime/effects/fx_fog_tile.png",
            "runtime/effects/fx_stove_smoke_4f.png",
            "runtime/effects/fx_lamp_glow_4f.png"
        )) {
            assertNotNull("Missing Category D effect: $path", store.getBitmap(path))
        }

        // Category E: Night lighting overlays
        assertNotNull(store.getBitmap("runtime/lighting/overlay_garage_lights_320x240.png"))
        assertNotNull(store.getBitmap("runtime/lighting/overlay_market_lights_320x240.png"))

        // Category F: All Location ambient assets & all SfxCue OGG assets exist in APK assets
        for (loc in LocationId.entries) {
            ctx.assets.open(loc.ambientAsset).use { assertTrue(it.available() > 0) }
        }
        for (cue in com.lowwatercounty.game.sim.SfxCue.entries) {
            ctx.assets.open(cue.asset).use { assertTrue(it.available() > 0) }
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h640dp-xxhdpi")
    fun cutoutInsetsAndAllSixLocationsRenderSafelyAt320dpAnd200PercentFontScale() {
        val activity = launchWithLang(AppLang.EN)
        activity.resources.configuration.fontScale = 2.0f
        findTextView(activity.testModalBackdrop()) { it.contains("Skip") }?.performClick()

        // Dispatch realistic notch + gesture nav bar WindowInsets
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.of(0, 96, 0, 48))
            .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(12, 96, 12, 0))
            .build()
        ViewCompat.dispatchApplyWindowInsets(activity.testWindowRoot(), insets)

        assertTrue("Top HUD must clear status bar + cutout", activity.testTopBar().paddingTop >= 96)
        assertTrue("Bottom nav must clear gesture bar", activity.testBottomNav().paddingBottom >= 48)
        val toastLp = activity.testToastHost().layoutParams as FrameLayout.LayoutParams
        assertEquals("Toast host must anchor to BOTTOM above bottom nav (never cover Top HUD)", Gravity.BOTTOM, toastLp.gravity)
        assertTrue(
            "Toast host must clear gesture bar + bottom nav",
            activity.testToastHost().paddingBottom >= 48 + (52 * activity.resources.displayMetrics.density).toInt()
        )

        // Render and measure all 6 locations at 320dp + 200% font scale
        for (loc in LocationId.entries) {
            activity.testApplyGameState(
                GameState(
                    day = 1,
                    minuteOfDay = 10 * 60,
                    location = loc,
                    flags = setOf("tutorial.guide_seen", "tutorial.radio_heard"),
                    facilities = setOf(FacilityId.GARDEN_BED, FacilityId.WORKBENCH, FacilityId.CAMP_STOVE),
                    craftedTools = setOf(ItemId.FISHING_ROD, ItemId.SNARE_TRAP),
                    pack = mapOf(ItemId.LUMBER to 3, ItemId.PRODUCE to 2)
                )
            )
            layoutAtDp(activity, 320, 640)
            assertTrue(activity.testWindowRoot().width > 0)
        }

        // Switch through Map, Pack, and Goals tabs
        for (prefix in listOf("Map", "Pack", "Goals")) {
            val tab = findByContentDesc(activity.testBottomNav()) { it.startsWith(prefix) }
            assertNotNull("Expected bottom tab starting with $prefix", tab)
            tab!!.performClick()
            layoutAtDp(activity, 320, 640)
        }
    }

    @Test
    fun marketSellPartialRowButtonsAreNeverCrushedAndMapUsesPixelStaminaIcon() {
        val activity = launchWithLang(AppLang.ID)
        findTextView(activity.testModalBackdrop()) { it.contains("Lewati") }?.performClick()

        // Regression test for BOTH bugs: 1-item & 2-item Market Sell rows MUST NEVER collapse to 1px AND NEVER stretch vertically into giant cards!
        activity.testApplyGameState(
            GameState(
                day = 1,
                minuteOfDay = 5 * 60 + 35,
                location = LocationId.MARKET,
                flags = setOf("tutorial.guide_seen", "tutorial.radio_heard"),
                pack = mapOf(ItemId.LUMBER to 2)
            )
        )
        val jualTab = findTextView(activity.testWindowRoot()) { it == "Jual" }
        assertNotNull("Expected Jual tab at Bell's Market", jualTab)
        jualTab!!.performClick()
        layoutAtDp(activity, 360, 780)

        val sellLabel = findTextView(activity.testWindowRoot()) { it.contains("Papan ×2") }
        assertNotNull("Expected Papan ×2 sell tile in Market Sell tab", sellLabel)
        val sellTile = sellLabel!!.parent as View
        val minTilePx = (64f * activity.resources.displayMetrics.density).toInt()
        val maxTilePx = (120f * activity.resources.displayMetrics.density).toInt()
        assertTrue(
            "1-item Market Sell tile height must stay compact (64dp..120dp), was ${sellTile.height}px",
            sellTile.height in minTilePx..maxTilePx
        )

        // Also test 2 sellable items in a 3-column row + Sell 1 vs Sell All controls!
        activity.testApplyGameState(
            activity.testGameState().copy(cash = 10, pack = mapOf(ItemId.LUMBER to 2, ItemId.FISH to 3))
        )
        layoutAtDp(activity, 360, 780)
        val fishLabel = findTextView(activity.testWindowRoot()) { it.contains("Lele ×3") }
        assertNotNull("Expected Lele ×3 sell tile in Market Sell tab", fishLabel)
        val fishTile = fishLabel!!.parent as View
        assertTrue(
            "2-item Market Sell tile height must stay compact (64dp..120dp — never stretched!), was ${fishTile.height}px",
            fishTile.height in minTilePx..maxTilePx
        )

        // Tap Lele ×3 tile -> select it -> tap Jual 1 at Drop Box 85% price (+$5) -> keeps remaining 2 Lele Sungai!
        fishTile.performClick()
        val expectedPrice = com.lowwatercounty.game.sim.GameRules.effectiveMarketSellTotal(activity.testGameState(), ItemId.FISH, 1)
        assertEquals("After-hours Drop Box (5:35 AM) should pay 85% ($5 for $6 Catfish)", 5, expectedPrice)
        val sellOneBtn = findTextView(activity.testWindowRoot()) { it == "Jual 1 (+$$expectedPrice)" }
        assertNotNull("Expected 'Jual 1 (+$$expectedPrice)' button for selected Catfish stack", sellOneBtn)
        sellOneBtn!!.performClick()
        assertEquals(2, activity.testGameState().pack[ItemId.FISH])
        assertEquals(10 + expectedPrice, activity.testGameState().cash)

        // Regression test for Screenshot 1: Map preview uses pixel stamina icon (ImageSpan) instead of "Stam" text
        val mapTab = findByContentDesc(activity.testBottomNav()) { it.startsWith("Peta") }!!
        mapTab.performClick()
        layoutAtDp(activity, 360, 780)
        val allMapTexts = collectViews(activity.testWindowRoot()).filterIsInstance<TextView>()
        assertTrue(
            "Map screen should not display raw 'Stam' word",
            allMapTexts.none { it.text?.toString().orEmpty().contains(" Stam", ignoreCase = true) }
        )
        val spanCount = allMapTexts.sumOf { tv ->
            val sp = tv.text as? Spanned
            sp?.getSpans(0, sp.length, ImageSpan::class.java)?.size ?: 0
        }
        assertTrue("Expected crisp pixel stamina ImageSpans on Map screen, got $spanCount", spanCount >= 2)
    }

    @Test
    fun secretAdminBookUnlocksAfterSevenClockTapsAndLivePassiveClockAdvances() {
        val activity = launchWithLang(AppLang.EN)
        findTextView(activity.testModalBackdrop()) { it.contains("Skip") }?.performClick()

        activity.testApplyGameState(
            GameState(
                day = 1,
                minuteOfDay = 8 * 60,
                location = LocationId.GARAGE,
                flags = setOf("tutorial.guide_seen", "tutorial.radio_heard")
            )
        )

        // No visible Admin label on normal player screen
        assertNull(findTextView(activity.testWindowRoot()) { it.contains("Admin Book", ignoreCase = true) })

        // Tap clock pill 7 times -> unlocks secret Admin Compendium modal
        val clockPill = findByContentDesc(activity.testTopBar()) { it == "Day and Time" }
        assertNotNull("Expected Day and Time pill in top HUD", clockPill)
        repeat(7) { clockPill!!.performClick() }

        val modal = activity.testModalBackdrop()
        assertEquals(View.VISIBLE, modal.visibility)
        assertNotNull(findTextView(modal) { it.contains("Admin Book") })
        assertNotNull(findTextView(modal) { it == "Items (${ItemId.entries.size})" })
        assertNotNull(findTextView(modal) { it == "Maps (${LocationId.entries.size})" })
        assertNotNull(findTextView(modal) { it == "NPCs (${com.lowwatercounty.game.sim.NpcId.entries.size})" })

        // Spawn +$100 via Admin Book
        val beforeCash = activity.testGameState().cash
        findTextView(modal) { it == "+$100" }!!.performClick()
        assertEquals(beforeCash + 100, activity.testGameState().cash)

        // Close Admin Book -> verify live passive clock advances 1 game minute per 1,250 ms (30 min = 1 game day)
        findTextView(modal) { it.contains("Close Admin Book") }!!.performClick()
        assertEquals(View.GONE, modal.visibility)

        val beforeMin = activity.testGameState().minuteOfDay
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(
            MainActivity.PASSIVE_MINUTE_INTERVAL_MS * 3 + 50L,
            TimeUnit.MILLISECONDS
        )
        assertEquals(
            "Passive real-time clock must advance 3 game minutes after 3,750 ms",
            beforeMin + 3,
            activity.testGameState().minuteOfDay
        )
    }

    @Test
    fun blueprintPhysicalItemLearnsManuallyWithNotificationAndUnlocksWorkbenchCraft() {
        val ctx = RuntimeEnvironment.getApplication()
        val store = com.lowwatercounty.game.media.PixelAssetStore(ctx)
        assertNotNull("Expected custom 32x32 blueprint PNG in assets", store.getBitmap("runtime/items/item_blueprint_32.png"))

        val activity = launchWithLang(AppLang.ID)
        findTextView(activity.testModalBackdrop()) { it.contains("Lewati") }?.performClick()

        // Holding physical BP_IRON_AXE in Pack (not yet learned) at Mercer Garage with Workbench
        activity.testApplyGameState(
            GameState(
                location = LocationId.GARAGE,
                cash = 25,
                facilities = setOf(FacilityId.WORKBENCH),
                flags = setOf("tutorial.guide_seen", "tutorial.radio_heard"),
                pack = mapOf(ItemId.BP_IRON_AXE to 1),
                stash = mapOf(ItemId.LUMBER to 4, ItemId.SCRAP to 6, ItemId.STONE to 4)
            )
        )

        // Open Pack -> verify "Pelajari Blueprint" button exists -> tap it -> notification & unlocked!
        val packTab = findByContentDesc(activity.testBottomNav()) { it.startsWith("Tas") }!!
        packTab.performClick()
        layoutAtDp(activity, 360, 780)

        val learnBtn = findTextView(activity.testWindowRoot()) { it == "Pelajari Blueprint" }
        assertNotNull("Expected manual 'Pelajari Blueprint' button in Pack Inspector", learnBtn)
        learnBtn!!.performClick()

        assertTrue(ItemId.IRON_AXE in activity.testGameState().unlockedBlueprints)
        assertNull(activity.testGameState().pack[ItemId.BP_IRON_AXE])
        val toastText = collectViews(activity.testToastHost()).filterIsInstance<TextView>().joinToString(" ") { it.text?.toString().orEmpty() }
        assertTrue("Expected blueprint learned toast notification, got: $toastText", toastText.contains("Blueprint dipelajari", ignoreCase = true))

        // Duplicate blueprint in Pack after learning -> shows "Sudah Dipelajari ✓" and tapping notifies player!
        activity.testApplyGameState(activity.testGameState().copy(pack = mapOf(ItemId.BP_IRON_AXE to 1)))
        layoutAtDp(activity, 360, 780)
        val alreadyBtn = findTextView(activity.testWindowRoot()) { it.contains("Sudah Dipelajari") }
        assertNotNull("Expected 'Sudah Dipelajari ✓' button on duplicate blueprint", alreadyBtn)
        alreadyBtn!!.performClick()
        val dupToast = collectViews(activity.testToastHost()).filterIsInstance<TextView>().joinToString(" ") { it.text?.toString().orEmpty() }
        assertTrue("Expected already-learned notification toast, got: $dupToast", dupToast.contains("sudah dipelajari", ignoreCase = true))
    }

    @Test
    fun allMinigameSpritesLoadAndQuarryMinigameLaunchesAndCompletesCleanly() {
        val ctx = RuntimeEnvironment.getApplication()
        val store = com.lowwatercounty.game.media.PixelAssetStore(ctx)
        val mgFiles = ctx.assets.list("runtime/minigames").orEmpty()
        assertTrue("Expected 26 minigame PNG sprites, got ${mgFiles.size}", mgFiles.size >= 26)
        for (f in mgFiles) {
            assertNotNull("Failed to decode minigame sprite: $f", store.getBitmap("runtime/minigames/$f"))
        }

        // Launch Quarry mining -> opens interactive Sweet-Spot Hammer minigame modal!
        val activity = launchWithLang(AppLang.ID)
        findTextView(activity.testModalBackdrop()) { it.contains("Lewati") }?.performClick()

        activity.testApplyGameState(
            GameState(
                location = LocationId.QUARRY,
                stamina = 60,
                flags = setOf("tutorial.guide_seen", "tutorial.radio_heard")
            )
        )
        layoutAtDp(activity, 360, 780)

        val scrapTile = findTextView(activity.testWindowRoot()) { it.contains("Rongsok ×2") }!!.parent.parent as View
        scrapTile.performClick()

        val modal = activity.testModalBackdrop()
        assertEquals(View.VISIBLE, modal.visibility)
        assertNotNull("Expected Minigame Action button inside minigame modal", findByContentDesc(modal) { it == "Minigame Action" })
        val skipBtn = findByContentDesc(modal) { it == "Skip Minigame" }
        assertNotNull("Expected Skip Minigame button inside minigame modal", skipBtn)
        layoutAtDp(activity, 320, 640)

        // Skip finishes with normal yield and closes modal cleanly
        skipBtn!!.performClick()
        assertEquals(View.GONE, modal.visibility)
        assertEquals(2, activity.testGameState().pack[ItemId.SCRAP])
    }

    @Test
    fun missingGearActionShowsNotificationToastAndUnlearnedBlueprintBadgesPackNav() {
        val activity = launchWithLang(AppLang.ID)
        findTextView(activity.testModalBackdrop()) { it.contains("Lewati") }?.performClick()

        // 1. Holding unlearned Blueprint in Pack -> bottom nav Tas tab shows ★ badge!
        activity.testApplyGameState(
            GameState(
                location = LocationId.DAM,
                stamina = 50,
                flags = setOf("tutorial.guide_seen", "tutorial.radio_heard"),
                pack = mapOf(ItemId.BP_FISHING_ROD to 1),
                stash = mapOf(ItemId.FISHING_ROD to 1),
                unlockedBlueprints = setOf(ItemId.FISHING_ROD)
            )
        )
        layoutAtDp(activity, 360, 780)

        // Unlearned BP_LANTERN triggers ★ badge on Pack nav tab
        activity.testApplyGameState(
            activity.testGameState().copy(pack = mapOf(ItemId.BP_LANTERN to 1))
        )
        assertNotNull(
            "Expected ★ badge on Tas bottom nav when carrying an unlearned Blueprint",
            findTextView(activity.testBottomNav()) { it.contains("Tas") && it.contains("★") }
        )

        // 2. Tap Fishing tile at Old Dam when Rod is sitting in Garage Stash -> toast notifies player & minigame stays closed!
        val needRodLabel = findTextView(activity.testWindowRoot()) { it == "Butuh Joran" }
        assertNotNull("Expected clickable 'Butuh Joran' tile at Old Hydro Dam", needRodLabel)
        (needRodLabel!!.parent?.parent as? View)?.performClick() ?: needRodLabel.performClick()

        assertEquals(View.GONE, activity.testModalBackdrop().visibility)
        assertEquals(View.VISIBLE, activity.testToastHost().visibility)
        val damToast = collectViews(activity.testToastHost()).filterIsInstance<TextView>().joinToString(" ") { it.text?.toString().orEmpty() }
        assertTrue("Expected Garage Stash notification toast, got: $damToast", damToast.contains("Gudang Garasi", ignoreCase = true))

        // 3. Tap Wire Snare tile in Woods without owning Snare -> toast gives exact Blueprint unlock info!
        activity.testApplyGameState(
            GameState(
                location = LocationId.WOODS,
                stamina = 50,
                flags = setOf("tutorial.guide_seen", "tutorial.radio_heard")
            )
        )
        layoutAtDp(activity, 360, 780)
        val snareLabel = findTextView(activity.testWindowRoot()) { it == "Jerat Kawat" }
        assertNotNull("Expected clickable 'Jerat Kawat' tile in Pine Ridge Woods", snareLabel)
        (snareLabel!!.parent?.parent as? View)?.performClick() ?: snareLabel.performClick()
        val woodsToast = collectViews(activity.testToastHost()).filterIsInstance<TextView>().joinToString(" ") { it.text?.toString().orEmpty() }
        assertTrue("Expected missing Wire Snare Blueprint toast, got: $woodsToast", woodsToast.contains("Jerat Kawat", ignoreCase = true) && woodsToast.contains("Blueprint", ignoreCase = true))
    }

    @Test
    fun titleScreenLoadingScreenThreeSaveSlotsAndSoundtrackAssetsAllWorkEndToEnd() {
        val ctx = RuntimeEnvironment.getApplication()
        val store = com.lowwatercounty.game.media.PixelAssetStore(ctx)

        // 1. Verify all Title Screen, Loading Screen & Menu Icon bitmaps decode cleanly
        for (path in listOf(
            "runtime/title/title_bg_360x640.png",
            "runtime/title/title_bg_waterfall_8f.png",
            "runtime/title/title_logo_320x120.png",
            "runtime/title/loading_emblem_4f.png",
            "runtime/ui/ic_play_24.png",
            "runtime/ui/ic_save_slot_24.png",
            "runtime/ui/ic_music_24.png"
        )) {
            assertNotNull("Missing Title/Loading PNG asset: $path", store.getBitmap(path))
        }
        val wfSheet = store.getBitmap("runtime/title/title_bg_waterfall_8f.png")!!
        assertEquals("Expected 8-frame 360px horizontal waterfall sheet (2880x640)", 2880, wfSheet.width)
        assertEquals(640, wfSheet.height)

        // 2. Verify all 3 BGM soundtrack OGGs + sfx_game_start.ogg exist and are non-empty
        for (track in com.lowwatercounty.game.sim.BgmTrack.entries) {
            ctx.assets.open(track.asset).use { assertTrue("Empty BGM asset ${track.asset}", it.available() > 10_000) }
        }
        ctx.assets.open(com.lowwatercounty.game.sim.SfxCue.GAME_START.asset).use { assertTrue(it.available() > 1000) }

        // 3. Verify BGM dynamic track selection (Day vs Night / Rain)
        assertEquals(
            com.lowwatercounty.game.sim.BgmTrack.VALLEY_DAY,
            com.lowwatercounty.game.media.SoundController.bgmTrackForState(
                GameState(minuteOfDay = 10 * 60, weather = com.lowwatercounty.game.sim.WeatherType.CLEAR)
            )
        )
        assertEquals(
            com.lowwatercounty.game.sim.BgmTrack.VALLEY_NIGHT,
            com.lowwatercounty.game.media.SoundController.bgmTrackForState(
                GameState(minuteOfDay = 19 * 60, weather = com.lowwatercounty.game.sim.WeatherType.CLEAR)
            )
        )
        assertEquals(
            com.lowwatercounty.game.sim.BgmTrack.VALLEY_NIGHT,
            com.lowwatercounty.game.media.SoundController.bgmTrackForState(
                GameState(minuteOfDay = 11 * 60, weather = com.lowwatercounty.game.sim.WeatherType.RAIN)
            )
        )

        // 4. Cold launch starts on Title Screen with Logo, Music toggle, Language toggle & New Game
        val activity = launchWithLang(AppLang.ID)
        layoutAtDp(activity, 360, 780)
        assertEquals("TITLE", activity.testAppModeName())
        assertEquals(View.VISIBLE, activity.testTitleHost().visibility)
        assertNotNull(findByContentDesc(activity.testTitleHost()) { it == "Lowwater County Logo" })

        // All 4 top corner utility buttons must be identical uniform squares (width == height, matching each other!)
        val topBtns = listOf("Toggle Music", "Toggle Language", "Title Check Update", "Title Settings").map { desc ->
            val v = findByContentDesc(activity.testTitleHost()) { it == desc }
            assertNotNull("Missing Title top button: $desc", v)
            v!!
        }
        val expectedBtnPx = topBtns.first().width
        assertTrue("Expected positive square width", expectedBtnPx > 0)
        for (btn in topBtns) {
            assertEquals("Top button ${btn.contentDescription} must be exact square (w==h)", expectedBtnPx, btn.height)
            assertEquals("All 4 top buttons must share identical width", expectedBtnPx, btn.width)
        }

        // Toggle Music OFF then back ON right on Title Screen
        val musicBtn = topBtns.first()
        musicBtn.performClick()
        assertFalse(UserPrefs(ctx).musicEnabled)
        findByContentDesc(activity.testTitleHost()) { it == "Toggle Music" }!!.performClick()
        assertTrue(UserPrefs(ctx).musicEnabled)

        // Start New Game in Slot #1 -> passes through Loading Screen (animated lantern) -> enters Gameplay
        findByContentDesc(activity.testTitleHost()) { it == "New Game" }!!.performClick()
        assertEquals("LOADING", activity.testAppModeName())
        assertNotNull(findByContentDesc(activity.testTitleHost()) { it == "Loading Lantern Animation" })
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(1400L, TimeUnit.MILLISECONDS)
        assertEquals("PLAYING", activity.testAppModeName())
        assertEquals(1, activity.testActiveSlotId())

        // Dismiss Tutorial, modify Slot #1 state (Day 5, $175), save & return to Title Menu via Settings
        findTextView(activity.testModalBackdrop()) { it.contains("Lewati") }?.performClick()
        val slot1State = activity.testGameState().copy(day = 5, cash = 175, flags = setOf("tutorial.guide_seen", "tutorial.radio_heard"))
        activity.testApplyGameState(slot1State)
        val settingsBtn = findByContentDesc(activity.testTopBar()) { it.contains("Settings", ignoreCase = true) || it.contains("Pengaturan", ignoreCase = true) }
        assertNotNull("Expected Settings button in top bar", settingsBtn)
        settingsBtn!!.performClick()
        val exitTitleBtn = findTextView(activity.testModalBackdrop()) { it == "Ke Menu Utama" }
        assertNotNull("Expected 'Ke Menu Utama' button inside in-game Settings", exitTitleBtn)
        exitTitleBtn!!.performClick()

        // Back on Title Screen: no distracting subtitle bar under logo, and Continue shows Slot #1 progress (Hari 5, $175)
        assertEquals("TITLE", activity.testAppModeName())
        assertNull(findTextView(activity.testTitleHost()) { it.contains("RPG Survival", ignoreCase = true) })
        assertNotNull(findTextView(activity.testTitleHost()) { it == "Lanjutkan" })
        assertNotNull(findTextView(activity.testTitleHost()) { it.contains("Slot #1") && it.contains("Hari 5") && it.contains("$175") })

        // Create a second independent save in Slot #2 via New Game 3-Slot Picker!
        findByContentDesc(activity.testTitleHost()) { it == "New Game" }!!.performClick()
        val slot2StartBtn = findTextView(activity.testModalBackdrop()) { it == "Mulai Baru di Slot #2" }
        assertNotNull("Expected 'Mulai Baru di Slot #2' in New Game 3-slot modal", slot2StartBtn)
        slot2StartBtn!!.performClick()
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(1400L, TimeUnit.MILLISECONDS)
        assertEquals("PLAYING", activity.testAppModeName())
        assertEquals(2, activity.testActiveSlotId())
        assertEquals(1, activity.testGameState().day)
        assertEquals(25, activity.testGameState().cash)

        // Exit to Title -> open Load Game -> switch back to Slot #1 and verify Day 5 / $175 is completely intact!
        findTextView(activity.testModalBackdrop()) { it.contains("Lewati") }?.performClick()
        findByContentDesc(activity.testTopBar()) { it.contains("Settings", ignoreCase = true) || it.contains("Pengaturan", ignoreCase = true) }!!.performClick()
        findTextView(activity.testModalBackdrop()) { it == "Ke Menu Utama" }!!.performClick()
        assertEquals("TITLE", activity.testAppModeName())

        findByContentDesc(activity.testTitleHost()) { it == "Load Game" }!!.performClick()
        val loadSlot1Btn = findTextView(activity.testModalBackdrop()) { it == "Muat Slot #1" }
        assertNotNull("Expected 'Muat Slot #1' inside Load Game modal", loadSlot1Btn)
        loadSlot1Btn!!.performClick()
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(1400L, TimeUnit.MILLISECONDS)
        assertEquals("PLAYING", activity.testAppModeName())
        assertEquals(1, activity.testActiveSlotId())
        assertEquals(5, activity.testGameState().day)
        assertEquals(175, activity.testGameState().cash)
    }

    @Test
    fun allItemSpritesDecodeAndMatchDisplayNameConvention() {
        val ctx = RuntimeEnvironment.getApplication()
        val store = com.lowwatercounty.game.media.PixelAssetStore(ctx)
        for (item in ItemId.entries) {
            val expectedAsset = if (item.isBlueprint) {
                "runtime/items/item_blueprint_32.png"
            } else {
                val slug = item.displayName
                    .lowercase(java.util.Locale.US)
                    .replace(Regex("[^a-z0-9]+"), "_")
                    .trim('_')
                "runtime/items/item_${slug}_32.png"
            }
            assertEquals(
                "Item sprite filename for ${item.name} must stay synced with displayName '${item.displayName}'",
                expectedAsset,
                item.iconAsset
            )
            val bmp = store.getBitmap(item.iconAsset)
            assertNotNull("Missing or undecodable sprite ${item.iconAsset} for ${item.name}", bmp)
            assertEquals("Expected 32px wide item sprite for ${item.name}", 32, bmp!!.width)
            assertEquals("Expected 32px tall item sprite for ${item.name}", 32, bmp.height)
        }
    }

    @Test
    fun woodsActionRowsShareExactHeightBottomNavIconsAreCenteredAndGuideShowsPerMapDropRates() {
        val activity = launchWithLang(AppLang.EN)
        findTextView(activity.testModalBackdrop()) { it.contains("Skip") }?.performClick()

        // Exact scenario from user screenshot: Pine Ridge Woods in Rain, 98% hunger, 17/60 stamina, holding Chanterelle!
        activity.testApplyGameState(
            GameState(
                day = 48,
                location = LocationId.WOODS,
                weather = com.lowwatercounty.game.sim.WeatherType.RAIN,
                stamina = 17,
                hunger = 98,
                cash = 855,
                flags = setOf("tutorial.guide_seen", "tutorial.radio_heard"),
                pack = mapOf(ItemId.SNARE_TRAP to 1, ItemId.CHANTERELLE to 2)
            )
        )
        layoutAtDp(activity, 360, 780)

        // 1. Rare Chanterelle must NOT appear on Quick-Eat HUD at 98% hunger!
        assertNull(
            "Rare Chanterelle must not show on Quick-Eat at 98% hunger",
            findTextView(activity.testTopBar()) { it.contains("Eat Chanterelle", ignoreCase = true) }
        )

        // 2. Top bar clock pill, guide button, and settings button share exact identical height!
        val clockPill = findByContentDesc(activity.testTopBar()) { it == "Day and Time" }!!
        val hintBtn = findByContentDesc(activity.testTopBar()) { it == "Hints, Objectives and Tutorial" }!!
        val settingsBtn = findByContentDesc(activity.testTopBar()) { it.startsWith("Settings") }!!
        assertEquals("Clock pill and Guide button must share exact height", hintBtn.height, clockPill.height)
        assertEquals("Guide and Settings buttons must share exact height", hintBtn.height, settingsBtn.height)

        // 3. Row 1 (Chop / Forage) and Row 2 (Set Snare / Hunt) action tiles share exact identical height!
        val chopTitle = findTextView(activity.testWindowRoot()) { it.startsWith("Chop ") }!!
        val forageTitle = findTextView(activity.testWindowRoot()) { it.startsWith("Forage ") }!!
        val snareTitle = findTextView(activity.testWindowRoot()) { it.startsWith("Set Snare") }!!
        val huntTitle = findTextView(activity.testWindowRoot()) { it.startsWith("Hunt") }!!
        val chopTile = chopTitle.parent.parent as View
        val forageTile = forageTitle.parent.parent as View
        val snareTile = snareTitle.parent.parent as View
        val huntTile = huntTitle.parent.parent as View
        assertEquals("Row 1 left & right action tiles must have identical height", chopTile.height, forageTile.height)
        assertEquals("Row 2 left & right action tiles must have identical height", snareTile.height, huntTile.height)
        assertEquals(
            "Top action row and bottom action row must share EXACT identical height (no 2-line wrap mismatch!)",
            chopTile.height,
            snareTile.height
        )

        // 4. Every Bottom Nav tab icon must be horizontally centered inside its tab (no crooked left-aligned icons!)
        val nav = activity.testBottomNav()
        assertEquals(4, nav.childCount)
        for (i in 0 until nav.childCount) {
            val tab = nav.getChildAt(i) as ViewGroup
            val icon = collectViews(tab).filterIsInstance<android.widget.ImageView>().first()
            val tabLoc = IntArray(2)
            val iconLoc = IntArray(2)
            tab.getLocationInWindow(tabLoc)
            icon.getLocationInWindow(iconLoc)
            val tabCenterX = tabLoc[0] + tab.width / 2
            val iconCenterX = iconLoc[0] + icon.width / 2
            assertTrue(
                "Bottom nav tab #$i icon must be centered (tabCenter=$tabCenterX, iconCenter=$iconCenterX)",
                kotlin.math.abs(tabCenterX - iconCenterX) <= 2
            )
        }

        // 5. Open Buku Panduan / Guide -> verify interactive Per-Map Drop Rate tab shows Woods Chanterelle & switches to Old Dam!
        hintBtn.performClick()
        layoutAtDp(activity, 360, 780)
        val modal = activity.testModalBackdrop()
        assertNotNull("Expected Chanterelle in Pine Ridge Woods Drop Rate Guide", findTextView(modal) { it == "Chanterelle" })
        val damPill = findTextView(modal) { it == "Old Dam" }
        assertNotNull("Expected Old Dam map selector pill in Drop Rate Guide", damPill)
        damPill!!.performClick()
        layoutAtDp(activity, 360, 780)
        assertNotNull("Expected Yellow Perch in Old Dam Drop Rate Guide", findTextView(modal) { it == "Yellow Perch" })
        assertNotNull("Expected $11 sell price in Old Dam Drop Rate Guide", findTextView(modal) { it == "$11" })

        // 6. Verify Unified Pixel-RPG Typography resource (Jersey 15 + lc_body_family) exists cleanly!
        val res = activity.resources
        assertTrue(res.getResourceEntryName(R.font.lc_font_jersey15) == "lc_font_jersey15")
        assertTrue(res.getResourceEntryName(R.font.lc_body_family) == "lc_body_family")
    }

    @Test
    fun v2100UiAssetsDecodeAndRpgCookCraftAllowsRepeatGearCrafting() {
        val ctx = RuntimeEnvironment.getApplication()
        val store = com.lowwatercounty.game.media.PixelAssetStore(ctx)

        // 1. Verify all 26 Lowwater_UI_26 pixel-art UI & Loading Screen assets decode with exact pixel dimensions
        val expectedAssets = mapOf(
            "runtime/ui/ui_pill_dark_32x24.png" to (32 to 24),
            "runtime/ui/ui_pill_amber_32x24.png" to (32 to 24),
            "runtime/ui/ui_pill_green_32x24.png" to (32 to 24),
            "runtime/ui/ui_pill_blue_32x24.png" to (32 to 24),
            "runtime/ui/ui_pill_alert_32x24.png" to (32 to 24),
            "runtime/ui/ui_subcard_dark_48.png" to (48 to 48),
            "runtime/ui/ui_subcard_selected_48.png" to (48 to 48),
            "runtime/ui/ui_tab_track_48x32.png" to (48 to 32),
            "runtime/ui/ui_tab_active_48x32.png" to (48 to 32),
            "runtime/ui/ui_icon_btn_36.png" to (36 to 36),
            "runtime/ui/ui_icon_btn_amber_36.png" to (36 to 36),
            "runtime/ui/ui_bar_track_48x16.png" to (48 to 16),
            "runtime/ui/ui_bar_fill_green_32x12.png" to (32 to 12),
            "runtime/ui/ui_bar_fill_amber_32x12.png" to (32 to 12),
            "runtime/ui/ui_bar_fill_red_32x12.png" to (32 to 12),
            "runtime/ui/ui_toast_frame_48.png" to (48 to 48),
            "runtime/ui/ui_toast_warn_48.png" to (48 to 48),
            "runtime/ui/ui_nav_bar_bg_48x56.png" to (48 to 56),
            "runtime/ui/ic_rarity_common_16.png" to (16 to 16),
            "runtime/ui/ic_rarity_uncommon_16.png" to (16 to 16),
            "runtime/ui/ic_rarity_rare_16.png" to (16 to 16),
            "runtime/ui/ic_rarity_epic_16.png" to (16 to 16),
            "runtime/title/loading_card_frame_96x96.png" to (96 to 96),
            "runtime/title/loading_bar_track_160x20.png" to (160 to 20),
            "runtime/title/loading_bar_fill_160x14.png" to (160 to 14),
            "runtime/title/loading_bg_360x640.png" to (360 to 640)
        )
        assertEquals(26, expectedAssets.size)
        for ((path, dims) in expectedAssets) {
            val bmp = store.getBitmap(path)
            assertNotNull("Missing or undecodable UI asset: $path", bmp)
            assertEquals("Wrong width for $path", dims.first, bmp!!.width)
            assertEquals("Wrong height for $path", dims.second, bmp.height)
        }

        // 2. Launch at Mercer Garage with Camp Stove + Workbench, ALREADY owning 1 Fishing Rod + learned Blueprint + mats for 2 more!
        val activity = launchWithLang(AppLang.EN)
        findTextView(activity.testModalBackdrop()) { it.contains("Skip") }?.performClick()

        activity.testApplyGameState(
            GameState(
                location = LocationId.GARAGE,
                cash = 40,
                facilities = setOf(FacilityId.WORKBENCH, FacilityId.CAMP_STOVE),
                unlockedBlueprints = setOf(ItemId.FISHING_ROD),
                flags = setOf("tutorial.guide_seen", "tutorial.radio_heard"),
                pack = mapOf(ItemId.FISHING_ROD to 1),
                stash = mapOf(
                    ItemId.LUMBER to 8,
                    ItemId.SCRAP to 8,
                    ItemId.FISH to 2
                )
            )
        )
        layoutAtDp(activity, 360, 780)

        // Open Cook/Craft tab
        val cookCraftTab = findTextView(activity.testWindowRoot()) { it == "Cook/Craft" }
        assertNotNull("Expected Cook/Craft tab at Mercer Garage", cookCraftTab)
        cookCraftTab!!.performClick()
        layoutAtDp(activity, 360, 780)

        // 3. Cook station: Camp Stew is missing Tomato/Berries but STILL selectable & displays live ingredient counts!
        assertNotNull(findTextView(activity.testWindowRoot()) { it.contains("Tomato 0/1") })
        val cookBtnMissing = findByContentDesc(activity.testWindowRoot()) { it == "Confirm Cook Recipe" }
        assertNotNull(cookBtnMissing)
        assertFalse("Cook button should be disabled when ingredients are missing", cookBtnMissing!!.isEnabled)

        // Select Smoked Catfish (have Fish 2/1 & Planks 8/1) -> Cook button becomes enabled!
        val smokedSelector = findByContentDesc(activity.testWindowRoot()) { it == "Select cook recipe Smoked Catfish" }
        assertNotNull("Expected selectable Smoked Catfish recipe card", smokedSelector)
        smokedSelector!!.performClick()
        layoutAtDp(activity, 360, 780)
        val cookBtnReady = findByContentDesc(activity.testWindowRoot()) { it == "Confirm Cook Recipe" }
        assertNotNull(cookBtnReady)
        assertTrue("Cook button should be enabled when ingredients are sufficient", cookBtnReady!!.isEnabled)

        // 4. Switch to Craft Gear -> already owning 1 Fishing Rod MUST NOT lock crafting a 2nd & 3rd!
        val gearModeTab = findTextView(activity.testWindowRoot()) { it.startsWith("Craft Gear") }
        assertNotNull("Expected Craft Gear sub-tab", gearModeTab)
        gearModeTab!!.performClick()
        layoutAtDp(activity, 360, 780)

        assertNotNull("Owned badge should show Owned: 1", findTextView(activity.testWindowRoot()) { it == "Owned: 1" })
        val craftBtn1 = findByContentDesc(activity.testWindowRoot()) { it == "Confirm Craft Gear" }
        assertNotNull(craftBtn1)
        assertTrue("Learned Gear with materials MUST stay craftable even when already owned!", craftBtn1!!.isEnabled)

        // Craft a 2nd Fishing Rod!
        craftBtn1.performClick()
        layoutAtDp(activity, 360, 780)
        assertEquals(2, com.lowwatercounty.game.sim.GameRules.totalOwnedStock(activity.testGameState(), ItemId.FISHING_ROD))
        assertNotNull("Owned badge should update to Owned: 2", findTextView(activity.testWindowRoot()) { it == "Owned: 2" })

        // Craft a 3rd Fishing Rod right away (wait >150ms debounce via SystemClock advance)!
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(250L, TimeUnit.MILLISECONDS)
        val craftBtn2 = findByContentDesc(activity.testWindowRoot()) { it == "Confirm Craft Gear" }
        assertNotNull(craftBtn2)
        assertTrue("Craft button MUST remain enabled for a 3rd craft!", craftBtn2!!.isEnabled)
        craftBtn2.performClick()
        layoutAtDp(activity, 320, 640)
        assertEquals(3, com.lowwatercounty.game.sim.GameRules.totalOwnedStock(activity.testGameState(), ItemId.FISHING_ROD))
        assertNotNull("Owned badge should update to Owned: 3", findTextView(activity.testWindowRoot()) { it == "Owned: 3" })

        // Selecting a locked recipe (Forged Hatchet) still displays its live materials & Blueprint source hint!
        val hatchetSelector = findByContentDesc(activity.testWindowRoot()) { it == "Select craft recipe Forged Hatchet" }
        assertNotNull(hatchetSelector)
        hatchetSelector!!.performClick()
        layoutAtDp(activity, 360, 780)
        assertNotNull("Locked Gear should still display its materials checklist", findTextView(activity.testWindowRoot()) { it.contains("Slate 0/2") })
    }

    @Test
    fun settingsVolumeSlidersZeroTo100AndZeroBlinkInPlaceTogglesAndFastPackSlotSelection() {
        val ctx = RuntimeEnvironment.getApplication()
        val prefs = UserPrefs(ctx)
        prefs.musicEnabled = true
        prefs.sfxEnabled = true
        prefs.ambientEnabled = true
        prefs.musicVolume = 80
        prefs.sfxVolume = 85
        prefs.ambientVolume = 75
        prefs.reduceMotion = false
        prefs.perfLoggingEnabled = false

        // 1. Verify SoundController 0-100% volume scaling math
        val sc = com.lowwatercounty.game.media.SoundController(ctx, prefs)
        assertTrue(sc.effectiveMusicVolume(com.lowwatercounty.game.sim.BgmTrack.TITLE) > 0f)
        assertTrue(sc.effectiveSfxVolume() > 0f)
        assertTrue(sc.effectiveAmbientVolume() > 0f)
        prefs.musicVolume = 0
        prefs.sfxVolume = 0
        prefs.ambientVolume = 0
        sc.refreshCachedPrefs()
        assertEquals(0f, sc.effectiveMusicVolume(com.lowwatercounty.game.sim.BgmTrack.TITLE), 0.0001f)
        assertEquals(0f, sc.effectiveSfxVolume(), 0.0001f)
        assertEquals(0f, sc.effectiveAmbientVolume(), 0.0001f)
        prefs.musicVolume = 100
        prefs.sfxVolume = 100
        prefs.ambientVolume = 100
        sc.refreshCachedPrefs()
        assertTrue(sc.effectiveMusicVolume(com.lowwatercounty.game.sim.BgmTrack.VALLEY_DAY) > 0.4f)
        assertTrue(sc.effectiveSfxVolume() > 0.8f)
        sc.release()

        // Reset clean defaults before launching activity
        prefs.musicVolume = 80
        prefs.sfxVolume = 85
        prefs.ambientVolume = 75

        val activity = launchWithLang(AppLang.EN)
        findTextView(activity.testModalBackdrop()) { it.contains("Skip") }?.performClick()
        activity.testApplyGameState(
            GameState(
                location = LocationId.GARAGE,
                flags = setOf("tutorial.guide_seen", "tutorial.radio_heard"),
                pack = mapOf(ItemId.LUMBER to 3, ItemId.SCRAP to 2, ItemId.BERRIES to 2)
            )
        )
        layoutAtDp(activity, 360, 780)

        // 2. Open Settings -> verify 3 volume sliders (0-100%) exist & toggling switches NEVER blinks/rebuilds modal!
        val settingsBtn = findByContentDesc(activity.testTopBar()) { it.startsWith("Settings") }!!
        settingsBtn.performClick()
        layoutAtDp(activity, 360, 780)

        val modal = activity.testModalBackdrop()
        assertEquals(View.VISIBLE, modal.visibility)
        val initialModalCard = modal.getChildAt(0)
        assertNotNull(initialModalCard)

        val musicSlider = findByContentDesc(modal) { it == "Music volume slider" } as? android.widget.SeekBar
        val sfxSlider = findByContentDesc(modal) { it == "SFX volume slider" } as? android.widget.SeekBar
        val ambientSlider = findByContentDesc(modal) { it == "Ambient volume slider" } as? android.widget.SeekBar
        assertNotNull("Expected 0-100 Music volume SeekBar", musicSlider)
        assertNotNull("Expected 0-100 SFX volume SeekBar", sfxSlider)
        assertNotNull("Expected 0-100 Ambient volume SeekBar", ambientSlider)
        assertEquals(100, musicSlider!!.max)
        assertEquals(100, sfxSlider!!.max)
        assertEquals(100, ambientSlider!!.max)

        // Toggle Reduce motion & Local perf logs -> MUST keep exact same modal card & switch instances (ZERO blink!)
        val reduceSwitch = findByContentDesc(modal) { it == "Reduce motion" } as androidx.appcompat.widget.SwitchCompat
        val perfSwitch = findByContentDesc(modal) { it == "Local perf logs (opt-in)" } as androidx.appcompat.widget.SwitchCompat
        val exportBtnBefore = findTextView(modal) { it == "Export local performance log" }!!
        assertEquals(View.GONE, exportBtnBefore.visibility)

        reduceSwitch.performClick()
        perfSwitch.performClick()

        assertTrue("Reduce motion pref must persist", prefs.reduceMotion)
        assertTrue("Perf log pref must persist", prefs.perfLoggingEnabled)
        assertSame("Settings modal ScrollView MUST NOT be destroyed/recreated on toggle (zero blink!)", initialModalCard, modal.getChildAt(0))
        assertSame("SwitchCompat instance MUST stay live in-place so animation never blinks", reduceSwitch, findByContentDesc(modal) { it == "Reduce motion" })
        assertEquals("Export perf log button must appear in-place without modal rebuild", View.VISIBLE, exportBtnBefore.visibility)

        // Close Settings cleanly
        findTextView(modal) { it == "Close" }!!.performClick()
        assertEquals(View.GONE, modal.visibility)

        // 3. Open Pack tab -> tapping another item slot refreshes content in-place WITHOUT tearing down TopBar!
        val packTab = findByContentDesc(activity.testBottomNav()) { it.startsWith("Pack") }!!
        packTab.performClick()
        layoutAtDp(activity, 360, 780)

        val topBarChildBefore = activity.testTopBar().getChildAt(0)
        val scrapSlot = findTextView(activity.testWindowRoot()) { it == "Scrap" }!!.parent.parent as View
        scrapSlot.performClick()
        layoutAtDp(activity, 360, 780)

        assertSame("Tapping a Pack slot must use fast renderContentOnly without rebuilding TopBar!", topBarChildBefore, activity.testTopBar().getChildAt(0))
        assertNotNull("Inspector should update to Rusty Scrap after slot tap", findTextView(activity.testWindowRoot()) { it.contains("Rusty Scrap") })
    }

    @Test
    fun v3SurvivalExpansionWaterHudEquipmentSlotsStaticBuildGridSmelterAndHuntingUi() {
        val ctx = RuntimeEnvironment.getApplication()
        val store = com.lowwatercounty.game.media.PixelAssetStore(ctx)
        // 1. Verify all new v3.0.0 UI icons, Smelter prop, and Hunting minigame sprites decode cleanly
        val newSprites = listOf(
            "runtime/ui/ic_water_24.png",
            "runtime/ui/ic_smelter_24.png",
            "runtime/ui/ic_hunt_24.png",
            "runtime/ui/ic_slot_ride_24.png",
            "runtime/ui/ic_slot_backpack_24.png",
            "runtime/ui/ic_slot_hand_24.png",
            "runtime/ui/ic_slot_body_24.png",
            "runtime/facilities/prop_smelter_64x48.png",
            "runtime/minigames/mg_hunt_deer_48.png",
            "runtime/minigames/mg_hunt_boar_48.png",
            "runtime/minigames/mg_hunt_crosshair_32.png"
        )
        for (path in newSprites) {
            assertNotNull("Expected v3.0.0 pixel sprite to decode: $path", store.getBitmap(path))
        }

        // 2. Water HUD cell + 1-tap Quick Drink restores Water% and returns Empty Glass Bottle!
        val activity = launchWithLang(AppLang.EN)
        findTextView(activity.testModalBackdrop()) { it.contains("Skip") }?.performClick()
        activity.testApplyGameState(
            GameState(
                location = LocationId.GARAGE,
                water = 20,
                cash = 100,
                facilities = setOf(FacilityId.SMELTER, FacilityId.WORKBENCH, FacilityId.CAMP_STOVE),
                facilityLevels = mapOf(FacilityId.SMELTER to 1, FacilityId.WORKBENCH to 1, FacilityId.CAMP_STOVE to 1),
                flags = setOf("tutorial.guide_seen", "tutorial.radio_heard"),
                pack = mapOf(
                    ItemId.CLEAN_WATER_BOTTLE to 1,
                    ItemId.WOODEN_HAND_CART to 1,
                    ItemId.HUNTING_BOW to 1
                ),
                stash = mapOf(
                    ItemId.IRON_ORE to 4,
                    ItemId.IRON_BAR to 4,
                    ItemId.STONE to 5,
                    ItemId.RIVER_SAND to 3,
                    ItemId.LUMBER to 6
                )
            )
        )
        layoutAtDp(activity, 320, 640) // Narrow phone Gate G4 safety check!

        assertNotNull("Expected Water HUD cell in Top Bar", findByContentDesc(activity.testTopBar()) { it == "Water 20 percent" })
        val quickDrink = findByContentDesc(activity.testTopBar()) { it.startsWith("Quick Drink") }
        assertNotNull("Expected 1-tap Quick Drink pill when thirsty", quickDrink)
        quickDrink!!.performClick()
        assertEquals(70, activity.testGameState().water)
        assertEquals(1, activity.testGameState().pack[ItemId.EMPTY_GLASS_BOTTLE])

        // 3. Static 2×4 Build Grid (NO HorizontalScrollView for buildings!) + Smelter Upgrade Lv.1 -> Lv.2
        val buildTab = findTextView(activity.testWindowRoot()) { it.startsWith("Build") }!!
        buildTab.performClick()
        layoutAtDp(activity, 360, 780)

        val smelterTile = findByContentDesc(activity.testWindowRoot()) { it.startsWith("Select building Smelter Kiln") }
        assertNotNull("Expected Smelter Kiln visible directly in static 2×4 Build Grid", smelterTile)
        smelterTile!!.performClick()
        layoutAtDp(activity, 360, 780)
        val upgradeBtn = findByContentDesc(activity.testWindowRoot()) { it == "Confirm Build Or Upgrade" }
        assertNotNull(upgradeBtn)
        assertTrue("Smelter Lv.2 upgrade should be enabled with materials", upgradeBtn!!.isEnabled)
        upgradeBtn.performClick()
        assertEquals(2, com.lowwatercounty.game.sim.GameRules.facilityLevel(activity.testGameState(), FacilityId.SMELTER))

        // 4. Smelter sub-tab inside Cook/Craft smelts Iron Ore -> Iron Bar
        val cookCraftTab = findTextView(activity.testWindowRoot()) { it == "Cook/Craft" }!!
        cookCraftTab.performClick()
        layoutAtDp(activity, 360, 780)
        val smelterMode = findTextView(activity.testWindowRoot()) { it.startsWith("Smelter") }!!
        smelterMode.performClick()
        layoutAtDp(activity, 360, 780)
        val smeltBtn = findByContentDesc(activity.testWindowRoot()) { it == "Confirm Smelt Recipe" }!!
        assertTrue(smeltBtn.isEnabled)
        val beforeBars = com.lowwatercounty.game.sim.GameRules.totalOwnedStock(activity.testGameState(), ItemId.IRON_BAR)
        smeltBtn.performClick()
        assertTrue(com.lowwatercounty.game.sim.GameRules.totalOwnedStock(activity.testGameState(), ItemId.IRON_BAR) > beforeBars)

        // 5. Pack Tab 4 Equipment Slots: equip Wooden Hand Cart -> activates Ride slot!
        val packTab = findByContentDesc(activity.testBottomNav()) { it.startsWith("Pack") }!!
        packTab.performClick()
        layoutAtDp(activity, 360, 780)
        assertNotNull("Expected Ride equipment slot", findByContentDesc(activity.testWindowRoot()) { it.startsWith("Equipment slot ride:") })
        assertNotNull("Expected Backpack equipment slot", findByContentDesc(activity.testWindowRoot()) { it.startsWith("Equipment slot backpack:") })
        val cartSlot = findTextView(activity.testWindowRoot()) { it == "Hand Cart" }!!.parent.parent as View
        cartSlot.performClick()
        layoutAtDp(activity, 360, 780)
        val equipBtn = findByContentDesc(activity.testWindowRoot()) { it == "Equip Wooden Hand Cart" }!!
        equipBtn.performClick()
        assertEquals(ItemId.WOODEN_HAND_CART, activity.testGameState().equippedRide)

        // 6. Pine Ridge Woods Hunting Minigame launches & completes cleanly via Skip
        activity.testApplyGameState(
            activity.testGameState().copy(location = LocationId.WOODS, stamina = 60)
        )
        val areaTab = findByContentDesc(activity.testBottomNav()) { it.startsWith("Area") }!!
        areaTab.performClick()
        layoutAtDp(activity, 360, 780)
        val huntTile = findTextView(activity.testWindowRoot()) { it.startsWith("Hunt (") }!!.parent.parent as View
        huntTile.performClick()
        layoutAtDp(activity, 360, 780)
        assertEquals(View.VISIBLE, activity.testModalBackdrop().visibility)
        val skipMg = findByContentDesc(activity.testModalBackdrop()) { it == "Skip Minigame" }!!
        skipMg.performClick()
        assertEquals(1, activity.testGameState().huntsToday)
    }
}
