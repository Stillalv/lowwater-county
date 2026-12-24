package com.lowwatercounty.game.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.lowwatercounty.game.data.UserPrefs
import com.lowwatercounty.game.media.PixelAssetStore
import com.lowwatercounty.game.media.RoulettePocketSpec
import com.lowwatercounty.game.sim.CasinoGameId
import com.lowwatercounty.game.sim.GameRules
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.ItemId
import com.lowwatercounty.game.sim.L10n
import com.lowwatercounty.game.sim.SfxCue
import com.lowwatercounty.game.sim.SkillId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Interactive Driftwood Lounge Mini-Casino modal supporting all 5 offline fictional-cash games:
 * 1. BLACKJACK   - Blackjack 21 (pixel playing cards, Hit/Stand, Natural 3:2)
 * 2. MINI_POKER  - 5-Card Draw / Jacks or Better (tap-to-HOLD cards + Draw)
 * 3. ROULETTE    - 24-Pocket Rotating Roulette (smooth ease-out spin to exact wave2Layout angles)
 * 4. HARBOR_DICE - Harbor Dice (2d6 tumbling pixel dice: Low / Lucky 7 / High)
 * 5. LUCKY_REELS - 3-Reel Slot Machine (staggered reels behind mg_slot_frame_144x96 cutouts)
 */
object CasinoOverlayBuilder {
    data class Callbacks(
        val onStartWager: (CasinoGameId, Int) -> GameState?,
        val onSettlePayout: (CasinoGameId, Int, Int, String) -> GameState,
        val onPlaySfx: (SfxCue) -> Unit,
        val onClose: () -> Unit
    )

    fun build(
        context: Context,
        ui: UiKit,
        assets: PixelAssetStore,
        initialState: GameState,
        game: CasinoGameId,
        cb: Callbacks
    ): View = CasinoModalHostView(context, ui, assets, initialState, game, cb)
}

private enum class CardSuit(
    val iconAsset: String,
    val isRed: Boolean
) {
    SPADE("runtime/minigames/ic_suit_spade_16.png", false),
    HEART("runtime/minigames/ic_suit_heart_16.png", true),
    DIAMOND("runtime/minigames/ic_suit_diamond_16.png", true),
    CLUB("runtime/minigames/ic_suit_club_16.png", false)
}

private data class PlayingCard(val rank: Int, val suit: CardSuit) {
    val rankLabel: String
        get() = when (rank) {
            1 -> "A"
            11 -> "J"
            12 -> "Q"
            13 -> "K"
            else -> rank.toString()
        }

    val blackjackPoints: Int
        get() = when {
            rank == 1 -> 11
            rank >= 10 -> 10
            else -> rank
        }
}

private enum class SlotSymbol(
    val assetPath: String,
    val nameEn: String,
    val nameId: String,
    val weight: Int
) {
    ANCHOR("runtime/minigames/mg_slot_anchor_24.png", "Anchor", "Jangkar", 4),
    CRAB("runtime/minigames/mg_slot_crab_24.png", "Crab", "Kepiting", 4),
    BELL("runtime/minigames/mg_slot_bell_24.png", "Bell", "Lonceng", 3),
    BAR("runtime/minigames/mg_slot_bar_24.png", "Bar", "Bar", 2),
    PEARL("runtime/minigames/mg_slot_pearl_24.png", "Pearl", "Mutiara", 2),
    SEVEN("runtime/minigames/mg_slot_seven_24.png", "Seven", "Tujuh", 1);

    companion object {
        val weightedStrip: List<SlotSymbol> = entries.flatMap { sym -> List(sym.weight) { sym } }
    }
}

private class CasinoModalHostView(
    context: Context,
    private val ui: UiKit,
    private val assets: PixelAssetStore,
    initialState: GameState,
    private val game: CasinoGameId,
    private val cb: CasinoOverlayBuilder.Callbacks
) : LinearLayout(context) {

    private val handler = Handler(Looper.getMainLooper())
    private val reduceMotion: Boolean = runCatching { UserPrefs(context).reduceMotion }.getOrDefault(false)

    private var currentState: GameState = initialState
    private var selectedBet: Int = GameRules.allowedCasinoBets(initialState).firstOrNull() ?: 5
    private var activeBet: Int = selectedBet
    private var roundInProgress: Boolean = false
    private var pendingAutoSettle: (() -> Unit)? = null

    // Shared header live views
    private lateinit var cashPill: TextView
    private lateinit var tokenPill: TextView
    private lateinit var roundsPill: TextView
    private lateinit var spiritsPill: TextView
    private lateinit var charterPill: TextView
    private lateinit var pokerNightPill: TextView
    private lateinit var betRow: LinearLayout
    private lateinit var insightBar: LinearLayout
    private lateinit var insightText: TextView
    private lateinit var resultBanner: TextView

    init {
        orientation = VERTICAL
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        buildSharedChrome()
        when (game) {
            CasinoGameId.BLACKJACK -> buildBlackjackBody()
            CasinoGameId.MINI_POKER -> buildMiniPokerBody()
            CasinoGameId.ROULETTE -> buildRouletteBody()
            CasinoGameId.HARBOR_DICE -> buildHarborDiceBody()
            CasinoGameId.LUCKY_REELS -> buildLuckyReelsBody()
        }
        buildFooter()
        refreshSharedHeader()
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null)
        pendingAutoSettle = null
        super.onDetachedFromWindow()
    }

    private fun deterministicRng(state: GameState): Random {
        val seed = state.worldSeed xor (state.lastActionId * 6364136223846793005L) xor (state.day * 9973L)
        return Random(seed)
    }

    private fun applyPokerNightBonus(baseTokens: Int): Int =
        if (baseTokens >= 1 && GameRules.isPokerNightActive(currentState)) baseTokens + 1 else baseTokens

    private fun startWagerRound(): Boolean {
        if (roundInProgress) return false
        val allowed = GameRules.allowedCasinoBets(currentState)
        if (selectedBet !in allowed) {
            selectedBet = allowed.firstOrNull() ?: 5
        }
        val next = cb.onStartWager(game, selectedBet) ?: return false
        currentState = next
        activeBet = selectedBet
        roundInProgress = true
        refreshSharedHeader()
        return true
    }

    private fun settleRound(payoutCash: Int, luckyTokensWon: Int, summary: String, highlightColor: Int) {
        roundInProgress = false
        pendingAutoSettle = null
        currentState = cb.onSettlePayout(game, payoutCash, luckyTokensWon, summary)
        resultBanner.text = summary
        resultBanner.setTextColor(highlightColor)
        resultBanner.visibility = View.VISIBLE
        refreshSharedHeader()
    }

    private fun buildSharedChrome() {
        // 1. Title Row
        val titleRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = ui.dp(5)
            }
            addView(ui.pixelIcon(game.iconAsset, 22).apply {
                (layoutParams as LayoutParams).marginEnd = ui.dp(6)
            })
            addView(TextView(context).apply {
                text = L10n.t(game.titleEn, game.titleId)
                setTextColor(ui.amber)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                ui.applyFont(this, display = true)
                maxLines = 2
                layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = ui.dp(6)
                }
            })
            pokerNightPill = ui.pillBadge(
                L10n.t("★ POKER NIGHT", "★ MALAM POKER"),
                ui.amber,
                ui.riverInk,
                ui.amber
            )
            addView(pokerNightPill)
        }
        addView(titleRow)

        // 2. Live Wallet / Tokens / Rounds / Spirits Status Strip
        val statusScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = true
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = ui.dp(5)
            }
        }
        val statusStrip = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        cashPill = ui.pillBadge("$0", ui.deepSlot, ui.amber, ui.borderDim).apply {
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginEnd = ui.dp(4)
            }
        }
        tokenPill = ui.pillBadge("★0", ui.deepSlot, ui.recovery, ui.moss).apply {
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginEnd = ui.dp(4)
            }
        }
        roundsPill = ui.pillBadge("0/8", ui.deepSlot, ui.paper, ui.borderDim).apply {
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginEnd = ui.dp(4)
            }
        }
        spiritsPill = ui.pillBadge("", ui.deepSlot, ui.recovery, ui.moss).apply {
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginEnd = ui.dp(4)
            }
        }
        charterPill = ui.pillBadge(L10n.t("VIP", "VIP"), ui.deepSlot, ui.rarityRareBlue, ui.rarityRareBlue)
        statusStrip.addView(cashPill)
        statusStrip.addView(tokenPill)
        statusStrip.addView(roundsPill)
        statusStrip.addView(spiritsPill)
        statusStrip.addView(charterPill)
        statusScroll.addView(statusStrip)
        addView(statusScroll)

        // 3. Bet Selector Bar (scrollable horizontally on narrow 320dp + 200% font scale!)
        val betScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = true
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = ui.dp(5)
            }
        }
        betRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ui.pixelTabTrackDrawable()
            setPadding(ui.dp(4), ui.dp(3), ui.dp(4), ui.dp(3))
        }
        betScroll.addView(betRow)
        addView(betScroll)

        // 4. Insight Smart Hint Strip (visible when Insight >= 2)
        insightBar = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ui.roundedBox(Color.parseColor("#182735"), ui.rarityRareBlue, radiusDp = 6, strokeWidthDp = 1)
            setPadding(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(4))
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = ui.dp(5)
            }
            addView(ui.pixelIcon(SkillId.INSIGHT.iconAsset, 15).apply {
                (layoutParams as LayoutParams).marginEnd = ui.dp(5)
            })
            insightText = TextView(context).apply {
                setTextColor(ui.rarityRareBlue)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                ui.applyFont(this, bold = true)
                layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
            }
            addView(insightText)
        }
        addView(insightBar)

        // 5. Latest Round Result Banner
        resultBanner = TextView(context).apply {
            gravity = Gravity.CENTER
            setTextColor(ui.amber)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            ui.applyFont(this, bold = true)
            background = ui.roundedBox(ui.deepSlot, ui.borderDim, radiusDp = 6, strokeWidthDp = 1)
            setPadding(ui.dp(8), ui.dp(5), ui.dp(8), ui.dp(5))
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = ui.dp(5)
            }
            visibility = View.GONE
        }
        addView(resultBanner)
    }

    private fun buildFooter() {
        val closeBtn = casinoButton(
            label = L10n.t("Leave Table", "Tinggalkan Meja"),
            isPrimary = false,
            compact = true,
            contentDesc = "Close Casino"
        ) {
            handler.removeCallbacksAndMessages(null)
            pendingAutoSettle?.invoke()
            pendingAutoSettle = null
            cb.onClose()
        }
        addView(closeBtn)
    }

    private fun casinoButton(
        label: String,
        isPrimary: Boolean,
        compact: Boolean = false,
        enabled: Boolean = true,
        contentDesc: String,
        onClick: () -> Unit
    ): Button = Button(context).apply {
        text = label
        gravity = Gravity.CENTER
        background = ui.pixelButtonDrawable(isPrimary = isPrimary, enabled = enabled)
        setTextColor(
            when {
                !enabled -> ui.disabledText
                isPrimary -> ui.riverInk
                else -> ui.paper
            }
        )
        setTextSize(TypedValue.COMPLEX_UNIT_SP, if (compact) 12.5f else 13.5f)
        ui.applyFont(this, bold = true)
        isAllCaps = false
        stateListAnimator = null
        minHeight = ui.dp(if (compact) 40 else 44)
        minimumHeight = ui.dp(if (compact) 40 else 44)
        minWidth = ui.dp(44)
        setPadding(ui.dp(10), ui.dp(6), ui.dp(10), ui.dp(6))
        isEnabled = enabled
        contentDescription = contentDesc
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = ui.dp(5)
        }
        setOnClickListener { v ->
            ui.haptic(v)
            onClick()
        }
    }

    private fun styleButton(btn: Button, isPrimary: Boolean, enabled: Boolean) {
        btn.isEnabled = enabled
        btn.background = ui.pixelButtonDrawable(isPrimary = isPrimary, enabled = enabled)
        btn.setTextColor(
            when {
                !enabled -> ui.disabledText
                isPrimary -> ui.riverInk
                else -> ui.paper
            }
        )
    }

    private fun refreshSharedHeader() {
        val tokens = currentState.pack[ItemId.LUCKY_TOKEN] ?: 0
        val used = GameRules.casinoRoundsUsedToday(currentState)
        val limit = GameRules.casinoDailyLimit(currentState)
        val rem = GameRules.casinoRoundsRemaining(currentState)
        val spirits = GameRules.isGoodSpirits(currentState)
        val spiritsMin = GameRules.goodSpiritsRemainingMin(currentState)
        val charter = GameRules.hasHarborCharter(currentState)
        val pokerNight = GameRules.isPokerNightActive(currentState)

        cashPill.text = "$${currentState.cash}"
        tokenPill.text = "★ $tokens ${L10n.t("Tkn", "Koin")}"
        roundsPill.text = "${L10n.t("Rnd", "Rnd")} $used/$limit"
        roundsPill.setTextColor(if (rem <= 0) ui.alert else ui.paper)
        roundsPill.background = ui.pixelPillDrawable(
            if (rem <= 0) UiKit.PillStyle.ALERT else UiKit.PillStyle.DARK
        )

        if (spirits) {
            spiritsPill.text = L10n.t("Good Spirits ${spiritsMin}m", "Semangat ${spiritsMin}m")
            spiritsPill.setTextColor(ui.recovery)
            spiritsPill.background = ui.pixelPillDrawable(UiKit.PillStyle.GREEN)
        } else {
            spiritsPill.text = L10n.t("No Spirits", "Belum Aktif")
            spiritsPill.setTextColor(ui.disabledText)
            spiritsPill.background = ui.pixelPillDrawable(UiKit.PillStyle.DARK)
        }
        charterPill.visibility = if (charter) View.VISIBLE else View.GONE
        pokerNightPill.visibility = if (pokerNight) View.VISIBLE else View.GONE

        // Rebuild Bet Selector Pills cleanly
        val allowed = GameRules.allowedCasinoBets(currentState)
        if (selectedBet !in allowed) {
            selectedBet = allowed.firstOrNull() ?: 5
        }
        betRow.removeAllViews()
        betRow.addView(TextView(context).apply {
            text = L10n.t("Bet:", "Taruhan:")
            setTextColor(ui.recovery)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            ui.applyFont(this, bold = true)
            setPadding(ui.dp(4), 0, ui.dp(6), 0)
            maxLines = 1
        })
        allowed.forEachIndexed { idx, amt ->
            val selected = amt == selectedBet
            val canAfford = currentState.cash >= amt
            val pill = TextView(context).apply {
                text = "$$amt"
                gravity = Gravity.CENTER
                maxLines = 1
                minHeight = ui.dp(34)
                minWidth = ui.dp(44)
                setPadding(ui.dp(7), ui.dp(4), ui.dp(7), ui.dp(4))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                ui.applyFont(this, bold = true)
                contentDescription = "Casino Bet $$amt"
                background = when {
                    selected -> ui.pixelTabActiveDrawable()
                    else -> ui.rippleBox(ui.deepSlot, if (canAfford) ui.borderDim else ui.disabledBg, radiusDp = 4, strokeWidthDp = 1)
                }
                setTextColor(
                    when {
                        selected -> ui.riverInk
                        !canAfford -> ui.disabledText
                        else -> ui.paper
                    }
                )
                alpha = if (roundInProgress && !selected) 0.55f else 1f
                layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = ui.dp(3)
                }
                setOnClickListener { v ->
                    if (!roundInProgress) {
                        ui.haptic(v)
                        selectedBet = amt
                        refreshSharedHeader()
                    }
                }
            }
            betRow.addView(pill)
        }

        val insightRank = currentState.skills[SkillId.INSIGHT] ?: 1
        insightBar.visibility = if (insightRank >= 2) View.VISIBLE else View.GONE
    }

    private fun setInsightHint(text: String) {
        insightText.text = text
    }

    // =========================================================================
    // 1. BLACKJACK 21
    // =========================================================================

    private fun buildBlackjackBody() {
        var deck = mutableListOf<PlayingCard>()
        var deckCursor = 0
        val dealerCards = mutableListOf<PlayingCard>()
        val playerCards = mutableListOf<PlayingCard>()
        var dealerHidden = false

        val tableBox = ui.subCard(ui.deepSlot, ui.borderDim, paddingH = 8, paddingV = 7, bottomMarginDp = 4)
        val dealerLabel = ui.smallText(L10n.t("Dealer", "Bandar"), ui.recovery, bold = true)
        val dealerRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
            minimumHeight = ui.dp(62)
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = ui.dp(6)
            }
        }
        val playerLabel = ui.smallText(L10n.t("Your Hand", "Kartu Kamu"), ui.amber, bold = true)
        val playerRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
            minimumHeight = ui.dp(62)
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        }
        tableBox.addView(dealerLabel)
        tableBox.addView(dealerRow)
        tableBox.addView(playerLabel)
        tableBox.addView(playerRow)
        addView(tableBox)

        val actionBar = LinearLayout(context).apply {
            orientation = VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        }
        lateinit var dealBtn: Button
        lateinit var hitBtn: Button
        lateinit var standBtn: Button
        lateinit var playRow: LinearLayout

        fun scoreHand(cards: List<PlayingCard>): Pair<Int, Boolean> {
            var total = 0
            var aces = 0
            for (c in cards) {
                total += c.blackjackPoints
                if (c.rank == 1) aces++
            }
            while (total > 21 && aces > 0) {
                total -= 10
                aces--
            }
            return total to (aces > 0)
        }

        fun updateBlackjackHint() {
            if (!roundInProgress || playerCards.isEmpty()) {
                setInsightHint(
                    L10n.t(
                        "Insight: Stand on 17+, hit 11 or less; Natural 21 pays 3:2 (+1 Tkn on $25+).",
                        "Insight: Tahan di 17+, tambah ≤11; Natural 21 bayar 3:2 (+1 Koin di $25+)."
                    )
                )
                return
            }
            val (total, isSoft) = scoreHand(playerCards)
            val upCard = dealerCards.firstOrNull()
            val upVal = upCard?.blackjackPoints ?: 10
            val upLbl = upCard?.rankLabel ?: "?"
            val advice = when {
                total >= 19 || (!isSoft && total >= 17) ->
                    L10n.t("Insight: Stand on $total!", "Insight: Tahan di $total!")
                total <= 11 ->
                    L10n.t("Insight: Safe Hit ($total — cannot bust).", "Insight: Aman Tambah ($total — pasti aman).")
                !isSoft && total in 12..16 && upVal in 2..6 ->
                    L10n.t("Insight: Stand on $total — dealer shows $upLbl (bust risk).", "Insight: Tahan di $total — bandar buka $upLbl (rawan bust).")
                isSoft && total == 18 && upVal in 2..8 ->
                    L10n.t("Insight: Stand on soft 18 vs dealer $upLbl.", "Insight: Tahan soft 18 lawan $upLbl.")
                else ->
                    L10n.t("Insight: Hit on $total against dealer's $upLbl.", "Insight: Tambah di $total lawan kartu $upLbl bandar.")
            }
            setInsightHint(advice)
        }

        fun renderCards() {
            dealerRow.removeAllViews()
            playerRow.removeAllViews()

            val maxCards = maxOf(dealerCards.size, playerCards.size)
            val cardW = when {
                maxCards >= 6 -> 34
                maxCards == 5 -> 40
                else -> 46
            }
            val cardH = (cardW * 44) / 32

            if (dealerCards.isEmpty()) {
                dealerLabel.text = L10n.t("Dealer · Ready", "Bandar · Siap")
                repeat(2) {
                    dealerRow.addView(
                        PlayingCardView(context, ui, assets, null, faceDown = true, widthDp = cardW, heightDp = cardH)
                    )
                }
            } else {
                val dTxt = if (dealerHidden) {
                    "${dealerCards.first().blackjackPoints} + ?"
                } else {
                    scoreHand(dealerCards).first.toString()
                }
                dealerLabel.text = "${L10n.t("Dealer", "Bandar")} · $dTxt"
                dealerCards.forEachIndexed { idx, card ->
                    val hide = dealerHidden && idx == 1
                    dealerRow.addView(
                        PlayingCardView(context, ui, assets, if (hide) null else card, faceDown = hide, widthDp = cardW, heightDp = cardH)
                    )
                }
            }

            if (playerCards.isEmpty()) {
                playerLabel.text = L10n.t("Your Hand · Tap Deal", "Kartu Kamu · Ketuk Bagi Kartu")
                repeat(2) {
                    playerRow.addView(
                        PlayingCardView(context, ui, assets, null, faceDown = true, widthDp = cardW, heightDp = cardH)
                    )
                }
            } else {
                val (pTot, isSoft) = scoreHand(playerCards)
                val softTag = if (isSoft && pTot < 21) " (${L10n.t("soft", "lunak")})" else ""
                playerLabel.text = "${L10n.t("Your Hand", "Kartu Kamu")} · $pTot$softTag"
                playerCards.forEach { card ->
                    playerRow.addView(
                        PlayingCardView(context, ui, assets, card, faceDown = false, widthDp = cardW, heightDp = cardH)
                    )
                }
            }

            dealBtn.visibility = if (roundInProgress) View.GONE else View.VISIBLE
            playRow.visibility = if (roundInProgress) View.VISIBLE else View.GONE
            updateBlackjackHint()
        }

        fun finishBlackjackHand() {
            if (!roundInProgress) return
            dealerHidden = false
            val pTotal = scoreHand(playerCards).first
            if (pTotal <= 21) {
                while (scoreHand(dealerCards).first < 17 && deckCursor < deck.size) {
                    dealerCards.add(deck[deckCursor++])
                }
            }
            val dTotal = scoreHand(dealerCards).first
            val natural21 = playerCards.size == 2 && pTotal == 21
            val dealerNatural21 = dealerCards.size == 2 && dTotal == 21

            val (payout, baseTokens, summary, color) = when {
                pTotal > 21 -> Quad(
                    0,
                    0,
                    L10n.t("Bust ($pTotal)! House wins.", "Bust ($pTotal)! Bandar menang."),
                    ui.alert
                )
                natural21 && !dealerNatural21 -> {
                    val win = (activeBet * 5) / 2
                    val tkn = applyPokerNightBonus(if (activeBet >= 25) 1 else 0)
                    val tknNote = if (tkn > 0) " · +$tkn ★" else ""
                    Quad(
                        win,
                        tkn,
                        L10n.t("★ BLACKJACK 21! +$$win$tknNote", "★ BLACKJACK 21! +$$win$tknNote"),
                        ui.amber
                    )
                }
                dealerNatural21 && !natural21 -> Quad(
                    0,
                    0,
                    L10n.t("Dealer Blackjack (21)! Better luck next hand.", "Bandar Blackjack (21)! Coba lagi."),
                    ui.alert
                )
                dTotal > 21 || pTotal > dTotal -> {
                    val win = activeBet * 2
                    Quad(
                        win,
                        0,
                        L10n.t("You win ($pTotal vs $dTotal)! +$$win", "Kamu menang ($pTotal vs $dTotal)! +$$win"),
                        ui.recovery
                    )
                }
                pTotal == dTotal -> Quad(
                    activeBet,
                    0,
                    L10n.t("Push ($pTotal) — $$activeBet returned.", "Seri ($pTotal) — $$activeBet kembali."),
                    ui.paper
                )
                else -> Quad(
                    0,
                    0,
                    L10n.t("Dealer wins ($dTotal vs $pTotal).", "Bandar menang ($dTotal vs $pTotal)."),
                    ui.alert
                )
            }

            settleRound(payout, baseTokens, summary, color)
            renderCards()
        }

        dealBtn = casinoButton(
            label = L10n.t("DEAL CARDS", "BAGI KARTU"),
            isPrimary = true,
            contentDesc = "Casino Deal"
        ) {
            if (!startWagerRound()) return@casinoButton
            val rng = deterministicRng(currentState)
            deck = freshShuffledDeck(rng)
            deckCursor = 0
            dealerCards.clear()
            playerCards.clear()
            playerCards.add(deck[deckCursor++])
            dealerCards.add(deck[deckCursor++])
            playerCards.add(deck[deckCursor++])
            dealerCards.add(deck[deckCursor++])
            dealerHidden = true
            cb.onPlaySfx(SfxCue.CARD_DEAL)

            val pTot = scoreHand(playerCards).first
            val dTot = scoreHand(dealerCards).first
            if (pTot == 21 || dTot == 21) {
                finishBlackjackHand()
            } else {
                pendingAutoSettle = { finishBlackjackHand() }
                renderCards()
            }
        }

        hitBtn = casinoButton(
            label = L10n.t("HIT", "TAMBAH"),
            isPrimary = true,
            compact = true,
            contentDesc = "Casino Hit"
        ) {
            if (!roundInProgress || deckCursor >= deck.size) return@casinoButton
            playerCards.add(deck[deckCursor++])
            cb.onPlaySfx(SfxCue.CARD_DEAL)
            val total = scoreHand(playerCards).first
            if (total >= 21) {
                finishBlackjackHand()
            } else {
                renderCards()
            }
        }

        standBtn = casinoButton(
            label = L10n.t("STAND", "TAHAN"),
            isPrimary = false,
            compact = true,
            contentDesc = "Casino Stand"
        ) {
            if (!roundInProgress) return@casinoButton
            cb.onPlaySfx(SfxCue.CARD_DEAL)
            finishBlackjackHand()
        }

        playRow = ui.twoColumnRow(hitBtn, standBtn, bottomMarginDp = 0).apply {
            visibility = View.GONE
        }
        actionBar.addView(dealBtn)
        actionBar.addView(playRow)
        addView(actionBar)
        renderCards()
    }

    // =========================================================================
    // 2. MINI POKER (5-CARD DRAW / JACKS OR BETTER)
    // =========================================================================

    private fun buildMiniPokerBody() {
        var deck = mutableListOf<PlayingCard>()
        var deckCursor = 0
        val hand = mutableListOf<PlayingCard>()
        val held = BooleanArray(5)

        val tableBox = ui.subCard(ui.deepSlot, ui.borderDim, paddingH = 6, paddingV = 7, bottomMarginDp = 4)
        val statusLine = ui.smallText(
            L10n.t("Tap Deal, then tap cards to HOLD before Draw!", "Ketuk Bagi Kartu, lalu ketuk kartu utk TAHAN sebelum Tukar!"),
            ui.amber,
            bold = true
        ).apply { gravity = Gravity.CENTER }
        val cardStrip = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
            minimumHeight = ui.dp(74)
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = ui.dp(3)
                bottomMargin = ui.dp(4)
            }
        }
        val payLine = TextView(context).apply {
            text = L10n.t(
                "J+ 1× · 2P 2× · 3K 3× · Str 4× · Fl 6×(+1★) · FH 9×(+1★) · 4K/SF 20×(+2★)",
                "J+ 1× · 2P 2× · 3K 3× · Str 4× · Fl 6×(+1★) · FH 9×(+1★) · 4K/SF 20×(+2★)"
            )
            gravity = Gravity.CENTER
            setTextColor(ui.recovery)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            ui.applyFont(this, bold = false)
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        }
        tableBox.addView(statusLine)
        tableBox.addView(cardStrip)
        tableBox.addView(payLine)
        addView(tableBox)

        lateinit var dealBtn: Button
        lateinit var drawBtn: Button

        fun evaluatePoker(cards: List<PlayingCard>): PokerEval {
            if (cards.size != 5) return PokerEval(L10n.t("No Hand", "Kosong"), 0, 0)
            val isFlush = cards.all { it.suit == cards[0].suit }
            val ranks = cards.map { it.rank }.sorted()
            val distinct = ranks.distinct()
            val isStraight = distinct.size == 5 && (
                (distinct.last() - distinct.first() == 4) ||
                    distinct == listOf(1, 10, 11, 12, 13)
                )
            val freq = cards.groupingBy { it.rank }.eachCount()
            val counts = freq.values.sortedDescending()
            return when {
                isStraight && isFlush -> PokerEval(L10n.t("★ STRAIGHT FLUSH!", "★ STRAIGHT FLUSH!"), 20, 2)
                counts == listOf(4, 1) -> PokerEval(L10n.t("★ FOUR OF A KIND!", "★ FOUR OF A KIND!"), 20, 2)
                counts == listOf(3, 2) -> PokerEval(L10n.t("Full House!", "Full House!"), 9, 1)
                isFlush -> PokerEval(L10n.t("Flush!", "Flush!"), 6, 1)
                isStraight -> PokerEval(L10n.t("Straight!", "Straight!"), 4, if (activeBet >= 25) 1 else 0)
                counts == listOf(3, 1, 1) -> PokerEval(L10n.t("Three of a Kind!", "Three of a Kind!"), 3, 0)
                counts == listOf(2, 2, 1) -> PokerEval(L10n.t("Two Pair!", "Two Pair!"), 2, 0)
                counts == listOf(2, 1, 1, 1) -> {
                    val pairRank = freq.entries.first { it.value == 2 }.key
                    if (pairRank == 1 || pairRank >= 11) {
                        PokerEval(L10n.t("Jacks or Better (Push)", "Jacks or Better (Seri)"), 1, 0)
                    } else {
                        PokerEval(L10n.t("Low Pair", "Pair Rendah"), 0, 0)
                    }
                }
                else -> PokerEval(L10n.t("High Card", "Kartu Tinggi"), 0, 0)
            }
        }

        fun updatePokerHint() {
            if (!roundInProgress || hand.size != 5) {
                setInsightHint(
                    L10n.t(
                        "Insight: Hold Pairs, 4-to-Flush, or High Cards (J–A) for Jacks or Better.",
                        "Insight: Tahan Pair, 4-Flush, atau Kartu Tinggi (J–A) utk Jacks or Better."
                    )
                )
                return
            }
            val eval = evaluatePoker(hand)
            val suitCounts = hand.groupingBy { it.suit }.eachCount()
            val freq = hand.groupingBy { it.rank }.eachCount()
            val hasPair = freq.values.any { it == 2 }
            val hasHigh = hand.any { it.rank == 1 || it.rank >= 11 }
            val hint = when {
                eval.multiplier >= 4 -> L10n.t("Insight: Strong hand (${eval.name}) — HOLD all 5!", "Insight: Kartu kuat (${eval.name}) — TAHAN semua 5!")
                eval.multiplier == 3 -> L10n.t("Insight: Hold your Three of a Kind!", "Insight: Tahan Three of a Kind kamu!")
                eval.multiplier == 2 -> L10n.t("Insight: Hold both Pairs!", "Insight: Tahan kedua Pair!")
                eval.multiplier == 1 -> L10n.t("Insight: Hold your High Pair (J–A)!", "Insight: Tahan High Pair (J–A) kamu!")
                hasPair -> L10n.t("Insight: Hold Pair to chase Trips or Two Pair!", "Insight: Tahan Pair utk kejar 3K atau Two Pair!")
                suitCounts.values.any { it == 4 } -> L10n.t("Insight: Hold the 4 matching suits for a Flush!", "Insight: Tahan 4 lambang sama utk kejar Flush!")
                hasHigh -> L10n.t("Insight: Hold High Cards (J, Q, K, A)!", "Insight: Tahan Kartu Tinggi (J, Q, K, A)!")
                else -> L10n.t("Insight: Draw 5 fresh cards!", "Insight: Tukar semua 5 kartu!")
            }
            setInsightHint(hint)
        }

        fun renderPokerHand() {
            cardStrip.removeAllViews()
            if (hand.isEmpty()) {
                repeat(5) {
                    cardStrip.addView(
                        PlayingCardView(context, ui, assets, null, faceDown = true, widthDp = 42, heightDp = 58)
                    )
                }
            } else {
                hand.forEachIndexed { idx, card ->
                    val slotCol = LinearLayout(context).apply {
                        orientation = VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                        isClickable = roundInProgress
                        contentDescription = "Poker Card ${idx + 1}"
                        layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (idx > 0) marginStart = ui.dp(2)
                        }
                        addView(TextView(context).apply {
                            text = if (held[idx]) L10n.t("HOLD", "TAHAN") else " "
                            gravity = Gravity.CENTER
                            setTextColor(if (held[idx]) ui.amber else Color.TRANSPARENT)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                            ui.applyFont(this, bold = true)
                            maxLines = 1
                        })
                        addView(
                            PlayingCardView(
                                context = context,
                                ui = ui,
                                assets = assets,
                                card = card,
                                faceDown = false,
                                held = held[idx],
                                widthDp = 42,
                                heightDp = 58
                            )
                        )
                        setOnClickListener { v ->
                            if (roundInProgress) {
                                ui.haptic(v)
                                held[idx] = !held[idx]
                                cb.onPlaySfx(SfxCue.UI_CONFIRM)
                                renderPokerHand()
                            }
                        }
                    }
                    cardStrip.addView(slotCol)
                }
            }

            if (roundInProgress && hand.size == 5) {
                val cur = evaluatePoker(hand)
                val heldCount = held.count { it }
                statusLine.text = L10n.t(
                    "${cur.name} · Tap cards to HOLD ($heldCount held)",
                    "${cur.name} · Ketuk kartu utk TAHAN ($heldCount ditahan)"
                )
            }
            dealBtn.visibility = if (roundInProgress) View.GONE else View.VISIBLE
            drawBtn.visibility = if (roundInProgress) View.VISIBLE else View.GONE
            updatePokerHint()
        }

        fun resolveDraw() {
            if (!roundInProgress) return
            for (i in 0 until 5) {
                if (!held[i] && deckCursor < deck.size) {
                    hand[i] = deck[deckCursor++]
                }
            }
            cb.onPlaySfx(SfxCue.CARD_DEAL)
            val eval = evaluatePoker(hand)
            val payout = activeBet * eval.multiplier
            val tokens = applyPokerNightBonus(eval.baseTokens)
            val tknStr = if (tokens > 0) " · +$tokens ★" else ""
            val summary = when {
                payout > activeBet -> "${eval.name} +$$payout$tknStr"
                payout == activeBet -> "${eval.name} — $$payout ${L10n.t("returned", "kembali")}"
                else -> L10n.t("${eval.name} — No payout.", "${eval.name} — Belum menang.")
            }
            val color = when {
                eval.multiplier >= 6 -> ui.amber
                eval.multiplier >= 2 -> ui.recovery
                eval.multiplier == 1 -> ui.paper
                else -> ui.alert
            }
            statusLine.text = eval.name
            settleRound(payout, tokens, summary, color)
            renderPokerHand()
        }

        dealBtn = casinoButton(
            label = L10n.t("DEAL 5 CARDS", "BAGI 5 KARTU"),
            isPrimary = true,
            contentDesc = "Casino Deal"
        ) {
            if (!startWagerRound()) return@casinoButton
            val rng = deterministicRng(currentState)
            deck = freshShuffledDeck(rng)
            deckCursor = 0
            hand.clear()
            for (i in 0 until 5) {
                hand.add(deck[deckCursor++])
                held[i] = false
            }
            cb.onPlaySfx(SfxCue.CARD_DEAL)
            pendingAutoSettle = { resolveDraw() }
            renderPokerHand()
        }

        drawBtn = casinoButton(
            label = L10n.t("DRAW CARDS", "TUKAR KARTU"),
            isPrimary = true,
            contentDesc = "Casino Draw"
        ) {
            if (!roundInProgress) return@casinoButton
            resolveDraw()
        }.apply {
            visibility = View.GONE
        }

        addView(dealBtn)
        addView(drawBtn)
        renderPokerHand()
    }

    // =========================================================================
    // 3. 24-POCKET ROTATING ROULETTE
    // =========================================================================

    private fun buildRouletteBody() {
        var selectedColor = "red"
        val wheelView = RouletteWheelCanvasView(context, ui, assets)
        addView(
            ui.wrapInRoundedFrame(wheelView, ui.borderDim).apply {
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = ui.dp(6)
                }
            }
        )

        setInsightHint(
            L10n.t(
                "Insight: 24 pockets — Red/Black 11/24 (2×), Green 0 or Gold 00 1/24 (12× +2 Tkn).",
                "Insight: 24 lubang — Merah/Hitam 11/24 (2×), Hijau 0 / Emas 00 1/24 (12× +2 Koin)."
            )
        )

        val betChoices = listOf(
            Triple("red", L10n.t("Red (2×)", "Merah (2×)"), "Roulette Bet Red"),
            Triple("black", L10n.t("Black (2×)", "Hitam (2×)"), "Roulette Bet Black"),
            Triple("green", L10n.t("Green 0 (12× +2★)", "Hijau 0 (12× +2★)"), "Roulette Bet Green"),
            Triple("gold", L10n.t("Gold 00 (12× +2★)", "Emas 00 (12× +2★)"), "Roulette Bet Gold")
        )
        val choiceButtons = mutableListOf<Pair<String, TextView>>()
        lateinit var spinBtn: Button

        fun refreshChoices() {
            for ((key, btn) in choiceButtons) {
                val sel = key == selectedColor
                val fill = when (key) {
                    "red" -> Color.parseColor("#6E2828")
                    "black" -> Color.parseColor("#1D2832")
                    "green" -> Color.parseColor("#24523B")
                    else -> Color.parseColor("#6E5422")
                }
                btn.background = ui.roundedBox(
                    fillColor = fill,
                    strokeColor = if (sel) ui.amber else ui.borderDim,
                    radiusDp = 6,
                    strokeWidthDp = if (sel) 2 else 1
                )
                btn.setTextColor(if (sel) ui.amber else ui.paper)
                btn.alpha = if (roundInProgress && !sel) 0.55f else 1f
            }
            styleButton(spinBtn, isPrimary = true, enabled = !roundInProgress)
        }

        val btnViews = betChoices.map { (key, label, desc) ->
            TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                minHeight = ui.dp(36)
                setPadding(ui.dp(6), ui.dp(6), ui.dp(6), ui.dp(6))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                ui.applyFont(this, bold = true)
                contentDescription = desc
                setOnClickListener { v ->
                    if (!roundInProgress) {
                        ui.haptic(v)
                        selectedColor = key
                        refreshChoices()
                    }
                }
            }.also { choiceButtons.add(key to it) }
        }
        addView(ui.twoColumnRow(btnViews[0], btnViews[1], bottomMarginDp = 4))
        addView(ui.twoColumnRow(btnViews[2], btnViews[3], bottomMarginDp = 4))

        spinBtn = casinoButton(
            label = L10n.t("SPIN WHEEL!", "PUTAR ROLET!"),
            isPrimary = true,
            contentDesc = "Casino Spin"
        ) {
            if (!startWagerRound()) return@casinoButton
            val pockets = assets.wave2Layout.roulettePockets
            if (pockets.isEmpty()) {
                roundInProgress = false
                refreshSharedHeader()
                return@casinoButton
            }
            val rng = deterministicRng(currentState)
            val winPocket = pockets[rng.nextInt(pockets.size)]
            val betColor = selectedColor
            val wagerBet = activeBet
            cb.onPlaySfx(SfxCue.ROULETTE_SPIN)
            refreshChoices()

            var settled = false
            fun completeSpin() {
                if (settled) return
                settled = true
                wheelView.snapToPocket(winPocket)
                val won = winPocket.color.equals(betColor, ignoreCase = true)
                val isSpecial = betColor == "green" || betColor == "gold"
                val payout = if (won) wagerBet * (if (isSpecial) 12 else 2) else 0
                val tokens = if (won && isSpecial) applyPokerNightBonus(2) else 0
                val pocketName = when (winPocket.color) {
                    "green" -> L10n.t("Green 0", "Hijau 0")
                    "gold" -> L10n.t("Gold 00", "Emas 00")
                    "red" -> L10n.t("Red", "Merah")
                    else -> L10n.t("Black", "Hitam")
                }
                val tknStr = if (tokens > 0) " · +$tokens ★" else ""
                val summary = if (won) {
                    L10n.t("★ $pocketName! Won +$$payout$tknStr", "★ $pocketName! Menang +$$payout$tknStr")
                } else {
                    L10n.t("Landed on $pocketName — House wins.", "Berhenti di $pocketName — Bandar menang.")
                }
                settleRound(payout, tokens, summary, if (won) (if (isSpecial) ui.amber else ui.recovery) else ui.alert)
                refreshChoices()
            }

            pendingAutoSettle = { completeSpin() }
            val durationMs = if (reduceMotion) 200L else 880L
            val startMs = SystemClock.elapsedRealtime()
            var stepMs = 0L
            wheelView.beginSpin(winPocket, reduceMotion)
            val tick = object : Runnable {
                override fun run() {
                    if (settled) return
                    stepMs += 16L
                    val elapsed = maxOf((SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L), stepMs)
                    val t = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    wheelView.setSpinProgress(t)
                    if (t >= 1f) {
                        completeSpin()
                    } else {
                        handler.postDelayed(this, 16L)
                    }
                }
            }
            handler.postDelayed(tick, 16L)
        }
        addView(spinBtn)
        refreshChoices()
    }

    // =========================================================================
    // 4. HARBOR DICE
    // =========================================================================

    private fun buildHarborDiceBody() {
        var selectedBetType = "low"
        val diceView = HarborDiceCanvasView(context, ui, assets)
        addView(
            ui.wrapInRoundedFrame(diceView, ui.borderDim).apply {
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = ui.dp(6)
                }
            }
        )

        setInsightHint(
            L10n.t(
                "Insight: 2d6 — Low 2–6 (15/36, 2×), Lucky 7 (6/36, 5× +1 Tkn), High 8–12 (15/36, 2×).",
                "Insight: 2d6 — Rendah 2–6 (15/36, 2×), Tujuh 7 (6/36, 5× +1 Koin), Tinggi 8–12 (15/36, 2×)."
            )
        )

        val options = listOf(
            Triple("low", L10n.t("Low 2–6 (2×)", "2–6 (2×)"), "Dice Bet Low"),
            Triple("seven", L10n.t("Lucky 7 (5× +1★)", "7 (5× +1★)"), "Dice Bet Seven"),
            Triple("high", L10n.t("High 8–12 (2×)", "8–12 (2×)"), "Dice Bet High")
        )
        val optViews = mutableListOf<Pair<String, TextView>>()
        lateinit var rollBtn: Button

        fun refreshOptions() {
            for ((key, tv) in optViews) {
                val sel = key == selectedBetType
                tv.background = ui.roundedBox(
                    fillColor = if (key == "seven") Color.parseColor("#4B3C1B") else ui.cardDark,
                    strokeColor = if (sel) ui.amber else ui.borderDim,
                    radiusDp = 6,
                    strokeWidthDp = if (sel) 2 else 1
                )
                tv.setTextColor(if (sel) ui.amber else ui.paper)
                tv.alpha = if (roundInProgress && !sel) 0.55f else 1f
            }
            styleButton(rollBtn, isPrimary = true, enabled = !roundInProgress)
        }

        val views = options.map { (key, label, desc) ->
            TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                minHeight = ui.dp(40)
                setPadding(ui.dp(4), ui.dp(5), ui.dp(4), ui.dp(5))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                ui.applyFont(this, bold = true)
                contentDescription = desc
                setOnClickListener { v ->
                    if (!roundInProgress) {
                        ui.haptic(v)
                        selectedBetType = key
                        refreshOptions()
                    }
                }
            }.also { optViews.add(key to it) }
        }
        addView(ui.threeColumnRow(views, bottomMarginDp = 4))

        rollBtn = casinoButton(
            label = L10n.t("ROLL DICE!", "LEMPAR DADU!"),
            isPrimary = true,
            contentDesc = "Casino Roll"
        ) {
            if (!startWagerRound()) return@casinoButton
            val rng = deterministicRng(currentState)
            val finalD1 = rng.nextInt(1, 7)
            val finalD2 = rng.nextInt(1, 7)
            val chosen = selectedBetType
            val wagerBet = activeBet
            cb.onPlaySfx(SfxCue.DICE_ROLL)
            refreshOptions()

            var settled = false
            fun completeRoll() {
                if (settled) return
                settled = true
                diceView.setFinalDice(finalD1, finalD2)
                val sum = finalD1 + finalD2
                val (won, mult, baseTkn) = when (chosen) {
                    "low" -> Triple(sum in 2..6, 2, 0)
                    "seven" -> Triple(sum == 7, 5, 1)
                    else -> Triple(sum in 8..12, 2, 0)
                }
                val payout = if (won) wagerBet * mult else 0
                val tokens = if (won) applyPokerNightBonus(baseTkn) else 0
                val tknStr = if (tokens > 0) " · +$tokens ★" else ""
                val summary = if (won) {
                    L10n.t("★ Rolled $finalD1+$finalD2 = $sum! Won +$$payout$tknStr", "★ Dadu $finalD1+$finalD2 = $sum! Menang +$$payout$tknStr")
                } else {
                    L10n.t("Rolled $finalD1+$finalD2 = $sum — House wins.", "Dadu $finalD1+$finalD2 = $sum — Bandar menang.")
                }
                settleRound(payout, tokens, summary, if (won) (if (chosen == "seven") ui.amber else ui.recovery) else ui.alert)
                refreshOptions()
            }

            pendingAutoSettle = { completeRoll() }
            val durationMs = if (reduceMotion) 150L else 500L
            val startMs = SystemClock.elapsedRealtime()
            var stepMs = 0L
            val tick = object : Runnable {
                override fun run() {
                    if (settled) return
                    stepMs += 16L
                    val elapsed = maxOf((SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L), stepMs)
                    val t = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    if (t >= 1f) {
                        completeRoll()
                    } else {
                        val step = (elapsed / 65L).toInt()
                        val disp1 = ((finalD1 + step) % 6) + 1
                        val disp2 = ((finalD2 + step * 2 + 1) % 6) + 1
                        diceView.setTumbleFrame(disp1, disp2, t)
                        handler.postDelayed(this, 16L)
                    }
                }
            }
            handler.postDelayed(tick, 16L)
        }
        addView(rollBtn)
        refreshOptions()
    }

    // =========================================================================
    // 5. LUCKY REELS (3-REEL SLOT MACHINE)
    // =========================================================================

    private fun buildLuckyReelsBody() {
        val slotView = SlotMachineCanvasView(context, ui, assets)
        addView(
            ui.wrapInRoundedFrame(slotView, ui.borderDim).apply {
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = ui.dp(5)
                }
            }
        )

        setInsightHint(
            L10n.t(
                "Insight: Any 2 match = 1.5×; 3× Pearl/Seven pays 15×–25× + Lucky Tokens!",
                "Insight: 2 simbol sama = 1.5×; 3× Mutiara/Tujuh bayar 15×–25× + Koin!"
            )
        )

        addView(TextView(context).apply {
            text = L10n.t(
                "2× Any 1.5× · 3× Anchor/Crab 5× · Bell/Bar 10×(+1★) · Pearl 15×(+2★) · 777 25×(+3★)",
                "2× Sama 1.5× · 3× Jangkar/Kepiting 5× · Lonceng/Bar 10×(+1★) · Mutiara 15×(+2★) · 777 25×(+3★)"
            )
            gravity = Gravity.CENTER
            setTextColor(ui.recovery)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            ui.applyFont(this, bold = false)
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = ui.dp(4)
            }
        })

        lateinit var spinBtn: Button
        spinBtn = casinoButton(
            label = L10n.t("PULL LEVER · SPIN!", "TARIK TUAS · PUTAR!"),
            isPrimary = true,
            contentDesc = "Casino Spin"
        ) {
            if (!startWagerRound()) return@casinoButton
            val rng = deterministicRng(currentState)
            val strip = SlotSymbol.weightedStrip
            val r0 = strip[rng.nextInt(strip.size)]
            val r1 = strip[rng.nextInt(strip.size)]
            val r2 = strip[rng.nextInt(strip.size)]
            val finals = listOf(r0, r1, r2)
            val wagerBet = activeBet

            cb.onPlaySfx(SfxCue.SLOT_SPIN)
            styleButton(spinBtn, isPrimary = true, enabled = false)
            slotView.beginSpin(finals)

            var settled = false
            fun completeSlot() {
                if (settled) return
                settled = true
                slotView.snapStopped(finals)
                val (payout, baseTkn, label, color) = when {
                    r0 == r1 && r1 == r2 -> when (r0) {
                        SlotSymbol.SEVEN -> Quad(
                            wagerBet * 25,
                            3,
                            L10n.t("★★★ JACKPOT 7-7-7!", "★★★ JACKPOT 7-7-7!"),
                            ui.amber
                        )
                        SlotSymbol.PEARL -> Quad(
                            wagerBet * 15,
                            2,
                            L10n.t("★★ TRIPLE PEARLS!", "★★ TRIPLE MUTIARA!"),
                            ui.amber
                        )
                        SlotSymbol.BELL, SlotSymbol.BAR -> Quad(
                            wagerBet * 10,
                            1,
                            L10n.t(
                                "★ TRIPLE ${r0.nameEn.uppercase(java.util.Locale.US)}!",
                                "★ TRIPLE ${r0.nameId.uppercase(java.util.Locale.US)}!"
                            ),
                            ui.amber
                        )
                        else -> Quad(
                            wagerBet * 5,
                            0,
                            L10n.t("Triple ${r0.nameEn}!", "Triple ${r0.nameId}!"),
                            ui.recovery
                        )
                    }
                    r0 == r1 || r1 == r2 || r0 == r2 -> Quad(
                        (wagerBet * 3) / 2,
                        0,
                        L10n.t("Double Match (1.5×)!", "Cocok 2 Simbol (1.5×)!"),
                        ui.recovery
                    )
                    else -> Quad(
                        0,
                        0,
                        L10n.t("No Match — Spin again!", "Belum cocok — Putar lagi!"),
                        ui.alert
                    )
                }
                val tokens = applyPokerNightBonus(baseTkn)
                val tknStr = if (tokens > 0) " · +$tokens ★" else ""
                val summary = if (payout > 0) "$label +$$payout$tknStr" else label
                slotView.setWinHighlight(payout > 0)
                settleRound(payout, tokens, summary, color)
                styleButton(spinBtn, isPrimary = true, enabled = true)
            }

            pendingAutoSettle = { completeSlot() }
            val stopTimes = if (reduceMotion) longArrayOf(80L, 140L, 200L) else longArrayOf(380L, 590L, 800L)
            val startMs = SystemClock.elapsedRealtime()
            var stepMs = 0L
            val tick = object : Runnable {
                override fun run() {
                    if (settled) return
                    stepMs += 16L
                    val elapsed = maxOf((SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L), stepMs)
                    slotView.updateSpin(elapsed, stopTimes)
                    if (elapsed >= stopTimes[2]) {
                        completeSlot()
                    } else {
                        handler.postDelayed(this, 16L)
                    }
                }
            }
            handler.postDelayed(tick, 16L)
        }
        addView(spinBtn)
    }

    private fun freshShuffledDeck(rng: Random): MutableList<PlayingCard> {
        val deck = mutableListOf<PlayingCard>()
        for (suit in CardSuit.entries) {
            for (rank in 1..13) {
                deck.add(PlayingCard(rank, suit))
            }
        }
        for (i in deck.lastIndex downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = deck[i]
            deck[i] = deck[j]
            deck[j] = tmp
        }
        return deck
    }

    private data class PokerEval(val name: String, val multiplier: Int, val baseTokens: Int)
    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}

// =============================================================================
// CUSTOM PIXEL-ART CANVAS VIEWS FOR CARDS, ROULETTE, DICE & SLOT REELS
// =============================================================================

private class PlayingCardView(
    context: Context,
    private val ui: UiKit,
    private val assets: PixelAssetStore,
    private val card: PlayingCard?,
    private val faceDown: Boolean,
    private val held: Boolean = false,
    private val widthDp: Int = 44,
    private val heightDp: Int = 60
) : View(context) {

    private val pixelPaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
        isDither = false
    }
    private val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = ui.fontDisplay
        isFakeBoldText = true
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val srcRect = Rect()
    private val dstRect = RectF()

    init {
        layoutParams = LinearLayout.LayoutParams(ui.dp(widthDp), ui.dp(heightDp)).apply {
            marginStart = ui.dp(2)
            marginEnd = ui.dp(2)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(ui.dp(widthDp), ui.dp(heightDp))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val bgAsset = if (faceDown || card == null) {
            "runtime/minigames/mg_card_back_32x44.png"
        } else {
            "runtime/minigames/mg_card_front_blank_32x44.png"
        }
        val bgBmp = assets.getBitmap(bgAsset)
        if (bgBmp != null) {
            srcRect.set(0, 0, bgBmp.width, bgBmp.height)
            dstRect.set(0f, 0f, w, h)
            canvas.drawBitmap(bgBmp, srcRect, dstRect, pixelPaint)
        } else {
            rankPaint.color = if (faceDown) Color.parseColor("#2E4860") else Color.parseColor("#F4EFE6")
            canvas.drawRoundRect(0f, 0f, w, h, ui.dp(4).toFloat(), ui.dp(4).toFloat(), rankPaint)
        }

        if (!faceDown && card != null) {
            val ink = if (card.suit.isRed) Color.parseColor("#B9312B") else Color.parseColor("#1A2633")
            rankPaint.color = ink
            rankPaint.textSize = (w * 0.34f).coerceAtLeast(ui.dp(11).toFloat())
            rankPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(card.rankLabel, w * 0.14f, h * 0.30f, rankPaint)

            val suitBmp = assets.getBitmap(card.suit.iconAsset)
            val suitSz = w * 0.44f
            if (suitBmp != null) {
                srcRect.set(0, 0, suitBmp.width, suitBmp.height)
                dstRect.set((w - suitSz) / 2f, h * 0.44f, (w + suitSz) / 2f, h * 0.44f + suitSz)
                canvas.drawBitmap(suitBmp, srcRect, dstRect, pixelPaint)
            }
        }

        if (held) {
            borderPaint.color = ui.amber
            borderPaint.strokeWidth = ui.dp(2).toFloat()
            val inset = ui.dp(1).toFloat()
            canvas.drawRoundRect(inset, inset, w - inset, h - inset, ui.dp(4).toFloat(), ui.dp(4).toFloat(), borderPaint)
        }
    }
}

private class RouletteWheelCanvasView(
    context: Context,
    private val ui: UiKit,
    private val assets: PixelAssetStore
) : View(context) {

    private val pixelPaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
        isDither = false
    }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val srcRect = Rect()
    private val dstRect = RectF()

    private var currentAngleDeg = 0f
    private var startAngleDeg = 0f
    private var endAngleDeg = 0f
    private var ballProgress = 1f
    private var spinning = false
    private var lastPocketLabel: String = ""

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec).coerceAtLeast(ui.dp(220))
        setMeasuredDimension(w, ui.dp(176))
    }

    fun beginSpin(target: RoulettePocketSpec, reduceMotion: Boolean) {
        startAngleDeg = currentAngleDeg
        // Pocket angles in wave2_asset_layout.json are clockwise_from_north;
        // rotating the wheel clockwise by (360 - target.degrees) puts target directly under North pointer (0 deg).
        val targetMod = ((360f - target.degrees.toFloat()) % 360f + 360f) % 360f
        val curMod = ((startAngleDeg % 360f) + 360f) % 360f
        val delta = ((targetMod - curMod) + 360f) % 360f
        val extraTurns = if (reduceMotion) 360f else 1080f
        endAngleDeg = startAngleDeg + extraTurns + delta
        ballProgress = 0f
        spinning = true
        invalidate()
    }

    fun setSpinProgress(t: Float) {
        val clamped = t.coerceIn(0f, 1f)
        val easeOut = 1f - (1f - clamped) * (1f - clamped) * (1f - clamped)
        currentAngleDeg = startAngleDeg + (endAngleDeg - startAngleDeg) * easeOut
        ballProgress = clamped
        invalidate()
    }

    fun snapToPocket(target: RoulettePocketSpec) {
        currentAngleDeg = ((360f - target.degrees.toFloat()) % 360f + 360f) % 360f
        ballProgress = 1f
        spinning = false
        lastPocketLabel = target.label ?: target.color.uppercase(java.util.Locale.US)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        bgPaint.color = Color.parseColor("#132822")
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        val layout = assets.wave2Layout
        val wheelSz = minOf(w - ui.dp(24), h - ui.dp(22))
        val scale = wheelSz / 128f
        val ox = (w - wheelSz) / 2f
        val oy = ui.dp(14).toFloat()
        val cx = ox + layout.rouletteCenter.x * scale
        val cy = oy + layout.rouletteCenter.y * scale

        // 1. Rotating 24-pocket wheel
        val wheelBmp = assets.getBitmap("runtime/minigames/mg_roulette_wheel_128.png")
        if (wheelBmp != null) {
            canvas.save()
            canvas.rotate(currentAngleDeg, cx, cy)
            srcRect.set(0, 0, wheelBmp.width, wheelBmp.height)
            dstRect.set(ox, oy, ox + wheelSz, oy + wheelSz)
            canvas.drawBitmap(wheelBmp, srcRect, dstRect, pixelPaint)
            canvas.restore()
        }

        // 2. Orbiting roulette ball dropping into North winning pocket
        val ballBmp = assets.getBitmap("runtime/minigames/mg_roulette_ball_12.png")
        if (ballBmp != null) {
            val ballSz = 12f * scale
            val ballEase = 1f - (1f - ballProgress) * (1f - ballProgress)
            val ballOrbitDeg = if (spinning) -720f * (1f - ballEase) else 0f
            val ballRad = Math.toRadians((ballOrbitDeg - 90f).toDouble())
            val orbitRadius = (53f - 9f * ballEase) * scale
            val bx = cx + (cos(ballRad) * orbitRadius).toFloat()
            val by = cy + (sin(ballRad) * orbitRadius).toFloat()
            srcRect.set(0, 0, ballBmp.width, ballBmp.height)
            dstRect.set(bx - ballSz / 2f, by - ballSz / 2f, bx + ballSz / 2f, by + ballSz / 2f)
            canvas.drawBitmap(ballBmp, srcRect, dstRect, pixelPaint)
        }

        // 3. Fixed top North pointer at exact wave2Layout.roulettePointerTopLeft
        val ptrBmp = assets.getBitmap("runtime/minigames/mg_roulette_pointer_16.png")
        if (ptrBmp != null) {
            val ptrSz = 16f * scale
            val px = ox + layout.roulettePointerTopLeft.x * scale
            val py = oy + layout.roulettePointerTopLeft.y * scale
            srcRect.set(0, 0, ptrBmp.width, ptrBmp.height)
            dstRect.set(px, py, px + ptrSz, py + ptrSz)
            canvas.drawBitmap(ptrBmp, srcRect, dstRect, pixelPaint)
        }
    }
}

private class HarborDiceCanvasView(
    context: Context,
    private val ui: UiKit,
    private val assets: PixelAssetStore
) : View(context) {

    private val pixelPaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
        isDither = false
    }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = ui.fontDisplay
        isFakeBoldText = true
    }
    private val srcRect = Rect()
    private val dstRect = RectF()

    private var die1 = 3
    private var die2 = 4
    private var tumbleProgress = 1f
    private var hasRolled = false

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec).coerceAtLeast(ui.dp(220))
        setMeasuredDimension(w, ui.dp(122))
    }

    fun setTumbleFrame(d1: Int, d2: Int, progress: Float) {
        die1 = d1.coerceIn(1, 6)
        die2 = d2.coerceIn(1, 6)
        tumbleProgress = progress.coerceIn(0f, 1f)
        hasRolled = false
        invalidate()
    }

    fun setFinalDice(d1: Int, d2: Int) {
        die1 = d1.coerceIn(1, 6)
        die2 = d2.coerceIn(1, 6)
        tumbleProgress = 1f
        hasRolled = true
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        bgPaint.color = Color.parseColor("#172F2A")
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        val dieSz = ui.dp(54).toFloat()
        val bounce = if (tumbleProgress < 1f) sin(tumbleProgress * PI.toFloat() * 4f) * ui.dp(7) else 0f
        val tilt = if (tumbleProgress < 1f) sin(tumbleProgress * PI.toFloat() * 6f) * 14f else 0f
        val cy = h * 0.44f

        drawDie(canvas, die1, w * 0.36f, cy - bounce, dieSz, tilt)
        drawDie(canvas, die2, w * 0.64f, cy + bounce * 0.7f, dieSz, -tilt)

        // Decorative pixel chip stack
        val chipBmp = assets.getBitmap("runtime/minigames/mg_chip_stack_24.png")
        if (chipBmp != null) {
            val cSz = ui.dp(28).toFloat()
            srcRect.set(0, 0, chipBmp.width, chipBmp.height)
            dstRect.set(ui.dp(12).toFloat(), h - cSz - ui.dp(10), ui.dp(12) + cSz, h - ui.dp(10))
            canvas.drawBitmap(chipBmp, srcRect, dstRect, pixelPaint)
        }

        textPaint.textSize = ui.dp(13).toFloat()
        textPaint.color = if (hasRolled && die1 + die2 == 7) ui.amber else ui.recovery
        val caption = if (tumbleProgress < 1f) {
            L10n.t("Rolling...", "Mengocok...")
        } else {
            L10n.t("Total: ${die1 + die2}", "Total: ${die1 + die2}")
        }
        canvas.drawText(caption, w / 2f, h - ui.dp(10).toFloat(), textPaint)
    }

    private fun drawDie(canvas: Canvas, value: Int, cx: Float, cy: Float, sz: Float, tiltDeg: Float) {
        val bmp = assets.getBitmap("runtime/minigames/mg_dice_${value}_24.png") ?: return
        canvas.save()
        canvas.rotate(tiltDeg, cx, cy)
        srcRect.set(0, 0, bmp.width, bmp.height)
        dstRect.set(cx - sz / 2f, cy - sz / 2f, cx + sz / 2f, cy + sz / 2f)
        canvas.drawBitmap(bmp, srcRect, dstRect, pixelPaint)
        canvas.restore()
    }
}

private class SlotMachineCanvasView(
    context: Context,
    private val ui: UiKit,
    private val assets: PixelAssetStore
) : View(context) {

    private val pixelPaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
        isDither = false
    }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val srcRect = Rect()
    private val dstRect = RectF()

    private val allSymbols = SlotSymbol.entries
    private val finalReels = arrayOf(SlotSymbol.ANCHOR, SlotSymbol.PEARL, SlotSymbol.SEVEN)
    private val reelStopped = booleanArrayOf(true, true, true)
    private val reelScrollPhase = floatArrayOf(0f, 0f, 0f)
    private var winHighlight = false

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec).coerceAtLeast(ui.dp(220))
        setMeasuredDimension(w, ui.dp(156))
    }

    fun beginSpin(finals: List<SlotSymbol>) {
        winHighlight = false
        for (i in 0 until 3) {
            finalReels[i] = finals.getOrElse(i) { SlotSymbol.ANCHOR }
            reelStopped[i] = false
            reelScrollPhase[i] = i * 1.7f
        }
        invalidate()
    }

    fun updateSpin(elapsedMs: Long, stopTimes: LongArray) {
        for (i in 0 until 3) {
            if (elapsedMs >= stopTimes[i]) {
                reelStopped[i] = true
            } else {
                reelScrollPhase[i] = (elapsedMs / 55f) + i * 2.1f
            }
        }
        invalidate()
    }

    fun snapStopped(finals: List<SlotSymbol>) {
        for (i in 0 until 3) {
            finalReels[i] = finals.getOrElse(i) { SlotSymbol.ANCHOR }
            reelStopped[i] = true
        }
        invalidate()
    }

    fun setWinHighlight(won: Boolean) {
        winHighlight = won
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        bgPaint.color = Color.parseColor("#16232E")
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        val layout = assets.wave2Layout
        val frameW = minOf(w - ui.dp(16), (h - ui.dp(10)) * (144f / 96f))
        val frameH = frameW * (96f / 144f)
        val scale = frameW / 144f
        val ox = (w - frameW) / 2f
        val oy = (h - frameH) / 2f

        // 1. Draw the 3 reel strips clipped behind transparent cutout windows
        val symSz = 24f * scale
        for (i in 0 until minOf(3, layout.slotWindows.size, layout.slotSymbolTopLeft.size)) {
            val win = layout.slotWindows[i]
            val pt = layout.slotSymbolTopLeft[i]
            val wl = ox + win.left * scale
            val wt = oy + win.top * scale
            val wr = ox + win.right * scale
            val wb = oy + win.bottom * scale
            val sx = ox + pt.x * scale
            val sy = oy + pt.y * scale

            canvas.save()
            canvas.clipRect(wl, wt, wr, wb)

            // Warm vintage ivory reel backdrop
            bgPaint.color = if (winHighlight) Color.parseColor("#FFF4D4") else Color.parseColor("#EFEAD8")
            canvas.drawRect(wl, wt, wr, wb, bgPaint)

            if (reelStopped[i]) {
                drawSlotSymbol(canvas, finalReels[i], sx, sy, symSz)
            } else {
                val phase = reelScrollPhase[i]
                val baseIdx = phase.toInt()
                val frac = phase - baseIdx
                val stride = symSz * 1.15f
                val curr = allSymbols[baseIdx.mod(allSymbols.size)]
                val next = allSymbols[(baseIdx + 1).mod(allSymbols.size)]
                drawSlotSymbol(canvas, curr, sx, sy + frac * stride, symSz)
                drawSlotSymbol(canvas, next, sx, sy + (frac - 1f) * stride, symSz)
            }

            // Subtle top & bottom cylinder shading inside window
            bgPaint.color = Color.parseColor("#3317232F")
            val shadeH = (wb - wt) * 0.14f
            canvas.drawRect(wl, wt, wr, wt + shadeH, bgPaint)
            canvas.drawRect(wl, wb - shadeH, wr, wb, bgPaint)

            canvas.restore()
        }

        // 2. Draw authentic 144x96 wooden/brass slot frame OVER the cutout windows
        val frameBmp = assets.getBitmap("runtime/minigames/mg_slot_frame_144x96.png")
        if (frameBmp != null) {
            srcRect.set(0, 0, frameBmp.width, frameBmp.height)
            dstRect.set(ox, oy, ox + frameW, oy + frameH)
            canvas.drawBitmap(frameBmp, srcRect, dstRect, pixelPaint)
        }
    }

    private fun drawSlotSymbol(canvas: Canvas, sym: SlotSymbol, left: Float, top: Float, sz: Float) {
        val bmp: Bitmap = assets.getBitmap(sym.assetPath) ?: return
        srcRect.set(0, 0, bmp.width, bmp.height)
        dstRect.set(left, top, left + sz, top + sz)
        canvas.drawBitmap(bmp, srcRect, dstRect, pixelPaint)
    }
}
