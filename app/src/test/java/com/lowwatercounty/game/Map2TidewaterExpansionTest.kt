package com.lowwatercounty.game

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.lowwatercounty.game.data.UserPrefs
import com.lowwatercounty.game.media.PixelAssetStore
import com.lowwatercounty.game.media.SoundController
import com.lowwatercounty.game.sim.AppLang
import com.lowwatercounty.game.sim.BgmTrack
import com.lowwatercounty.game.sim.CasinoGameId
import com.lowwatercounty.game.sim.CookRecipeId
import com.lowwatercounty.game.sim.CountyGraph
import com.lowwatercounty.game.sim.EquipSlot
import com.lowwatercounty.game.sim.EventId
import com.lowwatercounty.game.sim.FacilityId
import com.lowwatercounty.game.sim.GameEngine
import com.lowwatercounty.game.sim.GameRules
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.GameStateCodec
import com.lowwatercounty.game.sim.ItemId
import com.lowwatercounty.game.sim.L10n
import com.lowwatercounty.game.sim.LocationId
import com.lowwatercounty.game.sim.MinigameAction
import com.lowwatercounty.game.sim.MinigameGrade
import com.lowwatercounty.game.sim.MinigameResult
import com.lowwatercounty.game.sim.NpcId
import com.lowwatercounty.game.sim.RegionId
import com.lowwatercounty.game.sim.TideState
import com.lowwatercounty.game.sim.WeatherType
import com.lowwatercounty.game.sim.WorkbenchGearRecipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class Map2TidewaterExpansionTest {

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
                for (i in 0 until v.childCount) walk(v.getChildAt(i))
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
    fun crossRegionDijkstraTrestleUnlockMotorSkiffAndHarborFerry() {
        L10n.lang = AppLang.EN

        // 1. Before South Rail Trestle opens, Coast destinations are unreachable
        val lockedState = GameState(location = LocationId.RAIL_YARD)
        val blockedPlan = GameRules.walkPlan(lockedState, LocationId.TOWN_HALL)
        assertTrue("Coast must be unreachable before South Rail Trestle is open", blockedPlan.unreachable)
        assertFalse(GameEngine.travelTo(lockedState, LocationId.TOWN_HALL).success)

        // 2. Rebuild South Rail Trestle at Rail Yard (unlocked after County Footbridge)
        var state = GameState(
            location = LocationId.RAIL_YARD,
            cash = 100,
            facilities = setOf(FacilityId.COUNTY_FOOTBRIDGE),
            pack = mapOf(ItemId.LUMBER to 10, ItemId.IRON_BAR to 6, ItemId.SCRAP to 6)
        )
        assertTrue(GameRules.isTrestleUnlocked(state))
        state = GameEngine.contributeSouthRailTrestle(state).also { assertTrue(it.success) }.state
        assertTrue(GameRules.isTrestleReadyToComplete(state))
        state = GameEngine.completeSouthRailTrestle(state).also { assertTrue(it.success) }.state
        assertTrue(GameRules.isTrestleOpen(state))

        // 3. Cross-region pathfinding Garage -> Cape Beacon works seamlessly
        val crossPlan = GameRules.walkPlan(state.copy(location = LocationId.GARAGE), LocationId.CAPE_BEACON)
        assertFalse(crossPlan.unreachable)
        assertTrue(crossPlan.crossesRegion)
        assertTrue(LocationId.RAIL_YARD in crossPlan.nodes)
        assertTrue(LocationId.TOWN_HALL in crossPlan.nodes)

        // 4. Motor Skiff cuts Coast travel time by 35%; Harbor Ferry creates 10m Wharf <-> Cape Beacon shortcut!
        val wharfWalk = GameRules.walkPlan(state.copy(location = LocationId.TIDEWATER_WHARF), LocationId.CAPE_BEACON)
        val wharfSkiff = GameRules.walkPlan(
            state.copy(location = LocationId.TIDEWATER_WHARF, equippedRide = ItemId.MOTOR_SKIFF),
            LocationId.CAPE_BEACON
        )
        assertTrue("Motor Skiff must speed up Coast travel (${wharfSkiff.totalMinutes} < ${wharfWalk.totalMinutes})", wharfSkiff.totalMinutes < wharfWalk.totalMinutes)

        val ferryPlan = CountyGraph.findShortestRoute(
            from = LocationId.TIDEWATER_WHARF,
            to = LocationId.CAPE_BEACON,
            bridgeOpen = true,
            wellFed = false,
            trestleOpen = true,
            ferryOpen = true
        )
        assertEquals(10, ferryPlan.totalMinutes)
        assertTrue(ferryPlan.usesFerry)
    }

    @Test
    fun tideCycleSalvageLensCapeBeaconOutpostCivicRankAndZeroArbitrage() {
        L10n.lang = AppLang.EN

        // 1. Tide Cycle shifts +1h per day and respects Admin override
        val d1Low = GameState(day = 1, minuteOfDay = 8 * 60)
        val d1High = GameState(day = 1, minuteOfDay = 14 * 60)
        assertEquals(TideState.LOW, GameRules.currentTide(d1Low))
        assertEquals(TideState.HIGH, GameRules.currentTide(d1High))
        assertEquals(TideState.LOW, GameRules.currentTide(d1High.copy(tideOverride = TideState.LOW)))

        // 2. Barnacle Cove Salvage blocked at High Tide, yields Lighthouse Lens at Low Tide, Storm Parka halves wave damage!
        val highCove = GameState(day = 2, minuteOfDay = 14 * 60, location = LocationId.BARNACLE_COVE, stamina = 60)
        assertFalse(GameRules.isLowTide(highCove))
        assertFalse("Salvage must fail at High Tide", GameEngine.salvageBarnacleCove(highCove).success)

        val lowCove = highCove.copy(tideOverride = TideState.LOW, health = 100, equippedBody = ItemId.STORM_PARKA)
        assertTrue(GameRules.hasRainProtection(lowCove))
        assertTrue(GameRules.hasHunterVest(lowCove))
        val salvaged = GameEngine.salvageBarnacleCove(lowCove, MinigameResult(grade = MinigameGrade.GOOD, hpPenalty = 8))
        assertTrue("Expected Low Tide salvage to succeed: ${salvaged.message}", salvaged.success)
        assertEquals("Guaranteed Lighthouse Lens on first salvage", 1, salvaged.state.pack[ItemId.LIGHTHOUSE_LENS])
        assertEquals("Storm Parka must halve 8 HP wave damage to 4 HP", 96, salvaged.state.health)

        // 3. Rescue protects Lighthouse Lens, Harbor Charter & Lucky Tokens
        val rescuePreview = GameRules.previewRescueLoss(
            GameState(
                location = LocationId.BARNACLE_COVE,
                health = 0,
                pack = mapOf(
                    ItemId.LIGHTHOUSE_LENS to 1,
                    ItemId.HARBOR_CHARTER to 1,
                    ItemId.LUCKY_TOKEN to 5,
                    ItemId.DRIFTWOOD_BEAM to 2
                )
            )
        )
        assertNull(rescuePreview.itemsLost[ItemId.LIGHTHOUSE_LENS])
        assertNull(rescuePreview.itemsLost[ItemId.HARBOR_CHARTER])
        assertNull(rescuePreview.itemsLost[ItemId.LUCKY_TOKEN])
        assertEquals(1, rescuePreview.itemsLost[ItemId.DRIFTWOOD_BEAM])

        // 4. Civic Contracts zero arbitrage & Civic Rank 2 grants Harbor Charter!
        for (day in 1..20) {
            val c = GameRules.civicContractForDay(42L, day)
            val buy = c.item.buyPrice
            if (buy != null) {
                assertTrue("Civic contract buy-flip arbitrage on ${c.item.id}", buy * c.qty >= c.cashReward)
            }
            val sell = (c.item.sellPrice ?: 0) * c.qty
            assertTrue("Civic contract cash must beat direct sell (${c.cashReward} > $sell)", c.cashReward > sell)
        }
        val day1Contract = GameRules.civicContractForDay(42L, 1)
        val townState = GameState(
            worldSeed = 42L,
            day = 1,
            location = LocationId.TOWN_HALL,
            civicXp = 80,
            pack = mapOf(day1Contract.item to day1Contract.qty)
        )
        val contractDone = GameEngine.completeCivicContract(townState)
        assertTrue(contractDone.success)
        assertTrue("Reaching >= 100 Civic XP must promote to Rank 2", contractDone.state.civicRank >= 2)
        assertTrue("Rank 2 must grant Harbor Charter", GameRules.hasHarborCharter(contractDone.state))
        assertEquals(4, GameRules.bargeCourierFee(contractDone.state))
        assertEquals(listOf(5, 10, 25, 50, 100), GameRules.allowedCasinoBets(contractDone.state))

        // 5. Outpost Cabin sleep, River Barge Courier, Salt Rack, Crab Pot, Smokehouse & Skiff Dock
        val wharf = GameState(
            location = LocationId.TIDEWATER_WHARF,
            cash = 300,
            civicRank = 4,
            stamina = 10,
            health = 70,
            facilities = setOf(FacilityId.STASH_SHELVES),
            facilityLevels = mapOf(FacilityId.STASH_SHELVES to 3),
            pack = mapOf(ItemId.PACIFIC_SALMON to 2, ItemId.SEA_SALT to 2, ItemId.CLAM_RAKE to 1),
            stash = mapOf(
                ItemId.DRIFTWOOD_BEAM to 20,
                ItemId.STONE to 10,
                ItemId.MARINE_BRASS to 20,
                ItemId.IRON_BAR to 10,
                ItemId.TAR_PITCH to 10,
                ItemId.SAILCLOTH to 10,
                ItemId.RAW_LEATHER to 10,
                ItemId.SHEET_METAL to 10,
                ItemId.BATTERY_CELL to 10,
                ItemId.SCRAP to 10
            )
        )
        val slept = GameEngine.sleepAtWharfOutpost(wharf)
        assertTrue(slept.success)
        assertEquals(GameState.MAX_STAMINA, slept.state.stamina)

        val barged = GameEngine.sendBargeToGarage(slept.state)
        assertTrue(barged.success)
        assertEquals("Gear stays in Pack on Barge send", 1, barged.state.pack[ItemId.CLAM_RAKE])
        assertNull("Salmon sent to Garage Stash", barged.state.pack[ItemId.PACIFIC_SALMON])
        assertEquals(2, barged.state.stash[ItemId.PACIFIC_SALMON])

        var builtWharf = GameEngine.buildCoastFacility(barged.state, FacilityId.HARBOR_SMOKEHOUSE).also { assertTrue(it.success) }.state
        builtWharf = GameEngine.buildCoastFacility(builtWharf, FacilityId.SKIFF_REPAIR_DOCK).also { assertTrue(it.success) }.state
        val cooked = GameEngine.cookCoastRecipe(builtWharf, CookRecipeId.SALTED_SALMON)
        assertTrue("Smokehouse cook failed: ${cooked.message}", cooked.success)
        assertTrue(GameRules.totalOwnedStock(cooked.state, ItemId.SALTED_SALMON) >= 1)

        val craftedSkiff = GameEngine.craftCoastGear(cooked.state, WorkbenchGearRecipe.MOTOR_SKIFF)
        assertTrue("Motor Skiff craft at Rank 4 failed: ${craftedSkiff.message}", craftedSkiff.success)
        assertTrue(GameRules.totalOwnedStock(craftedSkiff.state, ItemId.MOTOR_SKIFF) >= 1)

        // 6. Cape Beacon restoration lights Beacon, opens Ferry & boosts seafood price +15%!
        val preBeaconSell = GameRules.effectiveWharfSellTotal(builtWharf, ItemId.PACIFIC_HALIBUT, 1)
        var beaconState = GameState(
            location = LocationId.CAPE_BEACON,
            cash = 200,
            pack = mapOf(
                ItemId.LIGHTHOUSE_LENS to 1,
                ItemId.MARINE_BRASS to 8,
                ItemId.CLEAR_GLASS to 8,
                ItemId.BATTERY_CELL to 6,
                ItemId.SAILCLOTH to 6
            )
        )
        beaconState = GameEngine.contributeCapeBeacon(beaconState).also { assertTrue(it.success) }.state
        beaconState = GameEngine.completeCapeBeacon(beaconState).also { assertTrue(it.success) }.state
        assertTrue(GameRules.isCapeBeaconLit(beaconState))
        assertTrue(GameRules.isHarborFerryOpen(beaconState))
        val postBeaconSell = GameRules.effectiveWharfSellTotal(beaconState, ItemId.PACIFIC_HALIBUT, 1)
        assertTrue("Cape Beacon must raise seafood sell price ($postBeaconSell > $preBeaconSell)", postBeaconSell > preBeaconSell)
    }

    @Test
    fun driftwoodLoungeCasinoAntiExploitCapsPrizeCounterGoodSpiritsAndCodecRoundTrip() {
        L10n.lang = AppLang.EN
        assertEquals(
            BgmTrack.HARBOR_LOUNGE,
            SoundController.bgmTrackForState(GameState(location = LocationId.HARBOR_LOUNGE))
        )

        var lounge = GameState(
            day = 1,
            minuteOfDay = 19 * 60,
            location = LocationId.HARBOR_LOUNGE,
            cash = 200
        )
        // High-Roller $50 blocked before Harbor Charter
        assertFalse(GameEngine.startCasinoWager(lounge, CasinoGameId.BLACKJACK, 50).success)

        // Play 8 rounds -> hits daily limit on 9th round
        repeat(8) {
            val wager = GameEngine.startCasinoWager(lounge, CasinoGameId.HARBOR_DICE, 10)
            assertTrue("Round ${it + 1} wager should succeed: ${wager.message}", wager.success)
            assertTrue("Good Spirits buff should activate on Lounge play", GameRules.isGoodSpirits(wager.state))
            lounge = GameEngine.settleCasinoPayout(wager.state, CasinoGameId.HARBOR_DICE, payoutCash = 20, luckyTokensWon = 1, summary = "Win").state
        }
        assertEquals(8, lounge.casinoRoundsToday)
        assertEquals(0, GameRules.casinoRoundsRemaining(lounge))
        assertFalse("9th round must be blocked outside Poker Night", GameEngine.startCasinoWager(lounge, CasinoGameId.ROULETTE, 5).success)
        assertEquals(8, lounge.pack[ItemId.LUCKY_TOKEN])

        // Redeem 8 Lucky Tokens for Brass Compass!
        val redeemed = GameEngine.redeemLuckyTokenPrize(lounge, ItemId.BRASS_COMPASS, 8)
        assertTrue(redeemed.success)
        assertTrue(GameRules.hasBrassCompass(redeemed.state))
        assertNull(redeemed.state.pack[ItemId.LUCKY_TOKEN])

        // Full codec round-trip of all Map 2 fields
        val richState = redeemed.state.copy(
            trestleLumber = 4,
            trestleIronBar = 2,
            trestleScrap = 3,
            trestleCash = 30,
            beaconLens = 1,
            beaconBrass = 5,
            beaconGlass = 4,
            beaconBattery = 3,
            beaconSailcloth = 2,
            beaconCash = 90,
            civicXp = 260,
            civicRank = 3,
            civicContractDoneDay = 1,
            civicContractsCompletedCount = 4,
            crabPotSetDay = 1,
            crabPotReady = true,
            saltRackCollectedDay = 1,
            clamDigDay = 1,
            clamDigsToday = 2,
            saltHarvestDay = 1,
            saltHarvestsToday = 1,
            wreckSalvageWindowKey = "d1_w1",
            wreckSalvagesInWindow = 2,
            tideOverride = TideState.LOW
        )
        val decoded = GameStateCodec.decode(GameStateCodec.encode(richState))
        assertEquals(richState, decoded)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h640dp-xxhdpi")
    fun coastAssetsAllSixCoastScreensCasinoModalsAndAdminBookMap2RenderSafely() {
        val ctx = RuntimeEnvironment.getApplication()
        val store = PixelAssetStore(ctx)
        assertEquals(6, store.coastMapLayout.nodeCoords.size)
        assertEquals(24, store.wave2Layout.roulettePockets.size)
        assertEquals(3, store.wave2Layout.slotWindows.size)
        assertEquals(3, store.wave2Layout.wreckBoltCenters.size)
        assertEquals(4, store.wave2Layout.wreckWaveFrames.size)

        val activity = launchWithLang(AppLang.EN)
        activity.resources.configuration.fontScale = 2.0f
        findTextView(activity.testModalBackdrop()) { it.contains("Skip") }?.performClick()

        // Render all 6 Coast locations at w320dp-h640dp + 200% fontScale with zero "Chapter" strings
        for (loc in LocationId.byRegion(RegionId.COAST)) {
            activity.testApplyGameState(
                GameState(
                    day = 2,
                    minuteOfDay = 19 * 60,
                    location = loc,
                    cash = 250,
                    civicRank = 2,
                    facilities = setOf(
                        FacilityId.COUNTY_FOOTBRIDGE,
                        FacilityId.SOUTH_RAIL_TRESTLE,
                        FacilityId.HARBOR_SMOKEHOUSE,
                        FacilityId.SKIFF_REPAIR_DOCK,
                        FacilityId.SALT_DRYING_RACK,
                        FacilityId.CIVIC_BOARD
                    ),
                    flags = setOf("tutorial.guide_seen", "tutorial.radio_heard", "south_rail_trestle_open"),
                    pack = mapOf(
                        ItemId.FISHING_ROD to 1,
                        ItemId.CLAM_RAKE to 1,
                        ItemId.SALVAGE_WRENCH to 1,
                        ItemId.LUCKY_TOKEN to 10,
                        ItemId.PACIFIC_SALMON to 2,
                        ItemId.SEA_SALT to 2
                    ),
                    tideOverride = TideState.LOW
                )
            )
            layoutAtDp(activity, 320, 640)
            val texts = collectViews(activity.testWindowRoot()).filterIsInstance<TextView>().map { it.text?.toString().orEmpty() }
            assertTrue(
                "Zero Chapter labels allowed on $loc",
                texts.none { it.contains("Ch. 1", true) || it.contains("Ch. 2", true) || it.contains("Chapter", true) }
            )
        }

        // Open Driftwood Lounge & launch Blackjack casino modal cleanly
        activity.testApplyGameState(
            GameState(
                day = 2,
                minuteOfDay = 19 * 60,
                location = LocationId.HARBOR_LOUNGE,
                cash = 200,
                civicRank = 2,
                facilities = setOf(FacilityId.SOUTH_RAIL_TRESTLE),
                flags = setOf("tutorial.guide_seen", "tutorial.radio_heard", "south_rail_trestle_open")
            )
        )
        layoutAtDp(activity, 320, 640)
        val bjLabel = findTextView(activity.testWindowRoot()) { it.contains("Blackjack", ignoreCase = true) }
        assertNotNull("Expected Blackjack launcher at Driftwood Lounge", bjLabel)
        (bjLabel!!.parent?.parent as? View)?.performClick() ?: bjLabel.performClick()
        layoutAtDp(activity, 320, 640)
        val modal = activity.testModalBackdrop()
        assertEquals(View.VISIBLE, modal.visibility)
        assertNotNull("Expected Casino Deal button inside Blackjack modal", findByContentDesc(modal) { it == "Casino Deal" })
        findByContentDesc(modal) { it == "Close Casino" }!!.performClick()
        assertEquals(View.GONE, modal.visibility)

        // Open Secret Admin Book -> verify Items (85), Maps (12), NPCs (7) and Map 2 Admin Controls!
        val clockPill = findByContentDesc(activity.testTopBar()) { it == "Day and Time" }!!
        repeat(7) { clockPill.performClick() }
        layoutAtDp(activity, 320, 640)
        assertEquals(View.VISIBLE, modal.visibility)
        assertNotNull(findTextView(modal) { it == "Items (85)" })
        assertNotNull(findTextView(modal) { it == "Maps (12)" })
        assertNotNull(findTextView(modal) { it == "NPCs (7)" })

        // Test +10 Lucky Tokens in Items tab
        val tokenBtn = findTextView(modal) { it.contains("Lucky Token", ignoreCase = true) && it.contains("+10") }
        assertNotNull("Expected +10 Lucky Tokens button in Admin Book Items tab", tokenBtn)
        tokenBtn!!.performClick()
        assertEquals(10, activity.testGameState().pack[ItemId.LUCKY_TOKEN])

        // Switch to Maps (12) tab -> test Force High Tide
        findTextView(modal) { it == "Maps (12)" }!!.performClick()
        layoutAtDp(activity, 320, 640)
        val highTideBtn = findTextView(modal) { it.contains("Force High", ignoreCase = true) || it.contains("High Tide", ignoreCase = true) }
        assertNotNull("Expected Tide control button in Admin Book Maps tab", highTideBtn)

        // Switch to World tab -> test Unlock Cape Beacon & Ferry!
        findTextView(modal) { it == "World" }!!.performClick()
        layoutAtDp(activity, 320, 640)
        val beaconAdminBtn = findTextView(modal) { it.contains("Beacon", ignoreCase = true) && it.contains("Ferry", ignoreCase = true) }
        assertNotNull("Expected Cape Beacon & Ferry admin unlock button in World tab", beaconAdminBtn)
        beaconAdminBtn!!.performClick()
        assertTrue(GameRules.isCapeBeaconLit(activity.testGameState()))
        assertTrue(GameRules.isHarborFerryOpen(activity.testGameState()))
    }
}
