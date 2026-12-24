package com.lowwatercounty.game.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.lowwatercounty.game.media.PixelAssetStore
import com.lowwatercounty.game.sim.GameRules
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.HuntPrey
import com.lowwatercounty.game.sim.ItemId
import com.lowwatercounty.game.sim.L10n
import com.lowwatercounty.game.sim.MinigameAction
import com.lowwatercounty.game.sim.MinigameGrade
import com.lowwatercounty.game.sim.MinigameResult
import com.lowwatercounty.game.sim.SfxCue
import com.lowwatercounty.game.sim.SkillId
import com.lowwatercounty.game.sim.WeatherType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Interactive 60 fps pixel-art minigame modal supporting all 11 Lowwater County & Tidewater Coast actions:
 * 1. QuarryMine       - Sweet-Spot Hammer (3 strikes)
 * 2. Fishing          - Tension Bobber (Hold & Release)
 * 3. WoodsChop        - Rhythm Chop (2-3 strikes)
 * 4. WoodsForage      - Bush Spotter (3x3 tappable bush grid)
 * 5. WoodsHunt        - Steady-Aim Archery (Deer / Boar)
 * 6. RailLockpick     - Rusty Lockpick (3 brass tumbler pins)
 * 7. DamVoltage       - Voltage Breaker (curved analog voltmeter + 3 switches)
 * 8. GarageCook       - Simmer Heat (Hold & Release stove flame)
 * 9. CoastalClamDig   - Clam & Pearl Digging (3x3 tappable sand grid, 7s)
 * 10. ShipwreckSalvage - Shipwreck Salvage (3 brass bolts + rising 4-frame wave)
 * 11. DeepSeaFishing  - Ocean Tension Bobber (Hold & Release)
 */
object MinigameOverlayBuilder {

    @SuppressLint("ClickableViewAccessibility")
    fun build(
        context: Context,
        ui: UiKit,
        assets: PixelAssetStore,
        state: GameState,
        action: MinigameAction,
        onPlaySfx: (SfxCue) -> Unit,
        onComplete: (MinigameResult) -> Unit
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val (iconPath, title, subtitle) = headerMeta(action)
        val statusBadge = ui.pillBadge("...", ui.deepSlot, ui.amber, ui.amber)

        // Header Row
        val headRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = ui.dp(4) }
            addView(ui.pixelIcon(iconPath, 20).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(6)
            })
            addView(TextView(context).apply {
                text = title
                setTextColor(ui.amber)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                ui.applyFont(this, display = true)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = ui.dp(6)
                }
            })
            addView(statusBadge)
        }
        root.addView(headRow)
        root.addView(ui.smallText(subtitle, ui.recovery))

        // Interactive Pixel Canvas
        val canvasView = MinigameCanvasView(
            context = context,
            ui = ui,
            assets = assets,
            state = state,
            action = action,
            onStatusChanged = { label, color ->
                statusBadge.text = label
                statusBadge.setTextColor(color)
            },
            onPlaySfx = onPlaySfx,
            onComplete = onComplete
        )
        root.addView(
            ui.wrapInRoundedFrame(canvasView, ui.borderDim).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = ui.dp(4)
                    bottomMargin = ui.dp(8)
                }
            }
        )

        // Primary 1-Thumb Tactile Control (depends on minigame type)
        when (action) {
            is MinigameAction.QuarryMine,
            is MinigameAction.WoodsChop,
            is MinigameAction.WoodsHunt,
            is MinigameAction.RailLockpick,
            is MinigameAction.DamVoltage,
            is MinigameAction.ShipwreckSalvage -> {
                val btnLabel = when (action) {
                    is MinigameAction.QuarryMine -> L10n.t("STRIKE!", "PUKUL!")
                    is MinigameAction.WoodsChop -> L10n.t("CHOP!", "TEBANG!")
                    is MinigameAction.WoodsHunt -> L10n.t("SHOOT ARROW!", "LEPAS PANAH!")
                    is MinigameAction.RailLockpick -> L10n.t("PRY PIN!", "CONGKEL!")
                    is MinigameAction.DamVoltage -> L10n.t("PULL BREAKER!", "CABUT SAKELAR!")
                    is MinigameAction.ShipwreckSalvage -> L10n.t("TURN WRENCH!", "PUTAR KUNCI!")
                    else -> "ACT!"
                }
                val actBtn = ui.primaryButton(btnLabel, compact = false) {
                    canvasView.triggerActionTap()
                }.apply {
                    contentDescription = "Minigame Action"
                }
                root.addView(actBtn)
            }

            is MinigameAction.Fishing,
            is MinigameAction.DeepSeaFishing,
            is MinigameAction.GarageCook -> {
                val holdLabel = if (action is MinigameAction.Fishing || action is MinigameAction.DeepSeaFishing) {
                    L10n.t("HOLD TO REEL · RELEASE TO DROP", "TAHAN TARIK · LEPAS TURUN")
                } else {
                    L10n.t("HOLD TO FAN FLAME · RELEASE TO COOL", "TAHAN KIPAS API · LEPAS DINGINKAN")
                }
                val holdBtn = TextView(context).apply {
                    text = holdLabel
                    gravity = Gravity.CENTER
                    setTextColor(ui.riverInk)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    ui.applyFont(this, bold = true)
                    background = ui.pixelButtonDrawable(isPrimary = true, enabled = true)
                    minHeight = ui.dp(48)
                    contentDescription = "Minigame Hold"
                    setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = ui.dp(2) }
                    setOnTouchListener { v, ev ->
                        when (ev.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                ui.haptic(v)
                                canvasView.setHolding(true)
                                v.alpha = 0.85f
                                true
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                canvasView.setHolding(false)
                                v.alpha = 1f
                                true
                            }
                            else -> false
                        }
                    }
                }
                root.addView(holdBtn)
            }

            is MinigameAction.WoodsForage -> {
                root.addView(
                    ui.smallText(
                        L10n.t("Tap glowing bushes directly above! Avoid dark thorns.", "Ketuk langsung semak yang bercahaya di atas! Hindari semak berduri."),
                        ui.amber,
                        bold = true
                    ).apply { gravity = Gravity.CENTER }
                )
            }

            is MinigameAction.CoastalClamDig -> {
                root.addView(
                    ui.smallText(
                        L10n.t("Tap sand bubbles & pearl glints directly above! Avoid crabs.", "Ketuk gelembung pasir & kilau mutiara di atas! Hindari kepiting."),
                        ui.amber,
                        bold = true
                    ).apply { gravity = Gravity.CENTER }
                )
            }
        }

        // Quick Skip (Normal Yield) footer button
        val skipBtn = ui.secondaryButton(
            L10n.t("Skip (Normal Result)", "Lewati (Hasil Normal)"),
            compact = true
        ) {
            canvasView.skipWithNormal()
        }.apply {
            contentDescription = "Skip Minigame"
        }
        root.addView(skipBtn)

        return root
    }

    private fun headerMeta(action: MinigameAction): Triple<String, String, String> = when (action) {
        is MinigameAction.QuarryMine -> Triple(
            "runtime/ui/ic_mine_24.png",
            L10n.t("Quarry Strike · ${L10n.itemName(action.material)}", "Tambang Quarry · ${L10n.itemName(action.material)}"),
            L10n.t("Tap STRIKE inside the amber sweet spot (3 hits) for +1 bonus!", "Ketuk PUKUL pas di zona emas (3×) untuk bonus +1 bahan!")
        )
        is MinigameAction.Fishing -> {
            val sp = action.targetSpecies
            val raritySub = when (sp) {
                ItemId.YELLOW_PERCH -> L10n.t(
                    "★ RARE BITE! Fast darting fish — keep tension high or it snaps free!",
                    "★ TARIKAN LANGKA! Ikan lincah — jaga di zona hijau atau lepas!"
                )
                ItemId.FISH -> L10n.t(
                    "Uncommon Bite! Strong river pull — hold steady in the green zone!",
                    "Tarikan Kuat! Jaga pelampung tetap di zona hijau!"
                )
                else -> L10n.t(
                    "Calm Bite · Hold to reel bobber up, release to drop.",
                    "Tarikan Tenang · Tahan tarik ke atas, lepas untuk turun."
                )
            }
            val titleTag = when (sp) {
                ItemId.YELLOW_PERCH -> L10n.t("River Fishing · ★ RARE BITE", "Memancing · ★ TARIKAN LANGKA")
                ItemId.FISH -> L10n.t("River Fishing · Strong Bite", "Memancing · Tarikan Kuat")
                else -> L10n.t("River Fishing · Tension Bobber", "Memancing · Jaga Pelampung")
            }
            Triple("runtime/ui/ic_fish_24.png", titleTag, raritySub)
        }
        is MinigameAction.WoodsHunt -> {
            val isBoar = action.prey == HuntPrey.BOAR
            Triple(
                "runtime/ui/ic_hunt_24.png",
                if (isBoar) L10n.t("Pine Woods · ⚠ Wild Boar!", "Hutan Pinus · ⚠ Babi Hutan!")
                else L10n.t("Pine Woods · Valley Deer", "Hutan Pinus · Rusa Lembah"),
                if (isBoar) L10n.t(
                    "Shoot when crosshair locks on Boar! 2 arrows — missing triggers a Boar charge!",
                    "Bidik tepat ke Babi Hutan! 2 panah — jika meleset Babi akan menyeruduk!"
                ) else L10n.t(
                    "Shoot when crosshair locks on Deer! Bullseye grants 2× Venison + extra Leather!",
                    "Bidik tepat ke Rusa! Tepat sasaran beri 2× Daging Rusa + Kulit ekstra!"
                )
            )
        }
        is MinigameAction.WoodsChop -> Triple(
            "runtime/ui/ic_chop_24.png",
            L10n.t("Pine Woods · Rhythm Chop", "Tebang Pinus · Ritme Kapak"),
            L10n.t("Chop right on the center notch for +1 Planks & saved stamina!", "Tebang tepat di titik tengah untuk +1 Papan & hemat stamina!")
        )
        is MinigameAction.WoodsForage -> Triple(
            "runtime/ui/ic_forage_24.png",
            L10n.t("Forest Forage · Bush Spotter", "Forage Hutan · Cek Semak"),
            L10n.t("Tap glowing Berries, Yarrow, Chanterelles & Blueprints — dodge thorns!", "Ketuk kilau Beri, Yarrow, Jamur & Blueprint — hindari duri!")
        )
        is MinigameAction.RailLockpick -> Triple(
            "runtime/facilities/prop_crate_closed_32.png",
            L10n.t("Rail Yard · Rusty Lockpick", "Bongkar Peti · Congkel Kunci"),
            L10n.t("Stop all 3 brass pins on the gold line for stealth bonus +$2!", "Hentikan 3 pin kuningan di garis emas untuk bonus senyap +$2!")
        )
        is MinigameAction.DamVoltage -> Triple(
            ItemId.COPPER_WIRE.iconAsset,
            L10n.t("Old Dam · Voltage Breaker", "Bendungan Tua · Panel Voltase"),
            L10n.t("Pull 3 breakers in the GREEN zone — avoid RED short-circuit!", "Cabut 3 sakelar di zona HIJAU — hindari zona MERAH konslet!")
        )
        is MinigameAction.GarageCook -> Triple(
            action.recipe.outputItem.iconAsset,
            L10n.t("Camp Stove · Simmer Heat", "Kompor Kayu · Jaga Api"),
            L10n.t("Hold to fan the fire inside the golden Simmer Zone for +1 bonus!", "Tahan untuk jaga api di zona emas agar dapat +1 porsi bonus!")
        )
        is MinigameAction.CoastalClamDig -> Triple(
            "runtime/minigames/mg_clam_rake_32.png",
            L10n.t("Saltmarsh · Clam & Pearl Dig", "Rawa Garam · Gali Kerang & Mutiara"),
            L10n.t("Tap sand bubbles & pearl glints for 7s — dodge pinching crabs (-6 HP)!", "Ketuk gelembung pasir & kilau mutiara 7 dtk — hindari kepiting (-6 HP)!")
        )
        is MinigameAction.ShipwreckSalvage -> Triple(
            "runtime/minigames/mg_salvage_wrench_32.png",
            L10n.t("Barnacle Cove · Shipwreck Salvage", "Teluk Teritip · Salvage Bangkai Kapal"),
            L10n.t("Loosen 3 brass bolts in the sweet spot while waves stay LOW — dodge surges (-8 HP)!", "Kendurkan 3 baut di zona emas saat ombak RENDAH — hindari hempasan (-8 HP)!")
        )
        is MinigameAction.DeepSeaFishing -> {
            val sp = action.targetSpecies
            val titleTag = when (sp) {
                ItemId.PACIFIC_HALIBUT -> L10n.t("Deep-Sea Fishing · ★ HALIBUT BITE", "Mancing Laut · ★ TARIKAN HALIBUT")
                ItemId.PACIFIC_SALMON -> L10n.t("Deep-Sea Fishing · Strong Salmon", "Mancing Laut · Tarikan Salmon")
                else -> L10n.t("Deep-Sea Fishing · Ocean Swell", "Mancing Laut · Ombak Dalam")
            }
            val raritySub = when (sp) {
                ItemId.PACIFIC_HALIBUT -> L10n.t(
                    "★ HEAVY PULL! Fast Pacific Halibut — hold steady in the catch zone!",
                    "★ TARIKAN BERAT! Halibut Pasifik lincah — jaga tetap di zona tangkap!"
                )
                ItemId.PACIFIC_SALMON -> L10n.t(
                    "Lively Ocean Pull! Agile Pacific Salmon — reel smoothly in the zone!",
                    "Tarikan Kuat! Salmon Pasifik gesit — tarik stabil di zona hijau!"
                )
                else -> L10n.t(
                    "Ocean Swell · Hold to reel bobber up, release to drop.",
                    "Ombak Laut · Tahan tarik pelampung ke atas, lepas untuk turun."
                )
            }
            Triple("runtime/ui/ic_fish_24.png", titleTag, raritySub)
        }
    }
}

private class MinigameCanvasView(
    context: Context,
    private val ui: UiKit,
    private val assets: PixelAssetStore,
    private val state: GameState,
    private val action: MinigameAction,
    private val onStatusChanged: (String, Int) -> Unit,
    private val onPlaySfx: (SfxCue) -> Unit,
    private val onComplete: (MinigameResult) -> Unit
) : View(context) {

    private val pixelPaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
        isDither = false
    }
    private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = ui.fontDisplay
        isFakeBoldText = true
    }
    private val srcRect = Rect()
    private val dstRect = RectF()
    private val rng = Random(SystemClock.elapsedRealtime())
    private val handler = Handler(Looper.getMainLooper())

    private var running = false
    private var finished = false
    private var lastFrameMs = 0L
    private var elapsedSec = 0f
    private var finishResult: MinigameResult? = null
    private var finishBannerText: String = ""
    private var shakeTimer = 0f

    // Shared 4-frame VFX burst state
    private var vfxAsset: String? = null
    private var vfxTimer = 0f
    private var vfxXRatio = 0.5f
    private var vfxYRatio = 0.4f

    // --- 1 & 3. Quarry Hammer & Woods Chop ---
    private val totalStrikes: Int = when (action) {
        is MinigameAction.WoodsChop -> if (GameRules.hasTool(state, ItemId.IRON_AXE)) 2 else 3
        else -> 3
    }
    private var strikesDone = 0
    private var perfectHits = 0
    private var goodHits = 0
    private var cursorPos = 0.1f
    private var cursorDir = 1f
    private var swingTimer = 0f
    private val sweetHalfWidth: Float = run {
        val str = state.skills[SkillId.STRENGTH] ?: 1
        val axeBonus = if (GameRules.hasTool(state, ItemId.IRON_AXE)) 0.04f else 0f
        (0.11f + (str - 1) * 0.025f + axeBonus).coerceAtMost(0.22f)
    }
    private var sweetCenter = 0.5f

    // --- 2 & 11. Fishing & Deep-Sea Fishing Tension Bobber (scaled by species rarity!) ---
    private var isHolding = false
    private var bobberY = 0.55f // 0 = top, 1 = bottom
    private var bobberVel = 0f
    private var fishY = 0.50f
    private var fishTargetY = 0.35f
    private var fishMoveTimer = 0.7f
    private var catchProgress = 0.34f
    private var fishOverlapSec = 0f
    private var fishElapsedSec = 0f
    private val fishSpecies: ItemId = when (action) {
        is MinigameAction.Fishing -> action.targetSpecies ?: ItemId.BLUEGILL
        is MinigameAction.DeepSeaFishing -> action.targetSpecies ?: ItemId.PACIFIC_SALMON
        else -> ItemId.BLUEGILL
    }
    private val fishZoneHeight: Float = run {
        val insight = state.skills[SkillId.INSIGHT] ?: 1
        val compassBonus = if (action is MinigameAction.DeepSeaFishing && GameRules.hasTool(state, ItemId.BRASS_COMPASS)) 0.02f else 0f
        when (fishSpecies) {
            ItemId.YELLOW_PERCH -> (0.21f + (insight - 1) * 0.03f).coerceAtMost(0.30f)
            ItemId.FISH -> (0.26f + (insight - 1) * 0.035f).coerceAtMost(0.35f)
            ItemId.PACIFIC_HALIBUT -> (0.21f + (insight - 1) * 0.03f + compassBonus).coerceAtMost(0.31f)
            ItemId.PACIFIC_SALMON -> (0.25f + (insight - 1) * 0.035f + compassBonus).coerceAtMost(0.36f)
            else -> (0.32f + (insight - 1) * 0.04f + compassBonus).coerceAtMost(0.42f)
        }
    }

    // --- 8. Woods Hunting Steady-Aim Archery ---
    private var preyX = 0.32f
    private var preyDir = 1f
    private var preyMovePause = 0f
    private var aimX = 0.72f
    private var aimDir = -1f
    private var arrowsLeft = 2
    private var shotFlashTimer = 0f

    // --- 4. Woods Forage Bush Spotter (3x3) ---
    private enum class BushKind { IDLE, BERRY, HERB, BLUEPRINT, THORNS }
    private val bushKinds = Array(9) { BushKind.IDLE }
    private val bushTimers = FloatArray(9)
    private var forageTimeLeft = 5.5f
    private var forageSpawnCooldown = 0.15f
    private var forageScore = 0
    private var forageHitBp = false
    private var forageThornsHit = 0
    private var bushGridRect = RectF()

    // --- 5. Rail Yard Lockpick (3 pins) ---
    private var activePin = 0
    private val pinY = floatArrayOf(0.8f, 0.8f, 0.8f) // 0.50 = shear line!
    private val pinDir = floatArrayOf(-1f, 1f, -1f)
    private val pinLocked = BooleanArray(3)
    private val pinSuccess = BooleanArray(3)

    // --- 6. Dam Voltage Breaker ---
    private var needlePos = 0.2f // 0.0 = far left (green), 0.48 = green/amber, 0.78 = red!
    private var needleDir = 1f
    private val switchesPulled = BooleanArray(3)
    private var damGreenHits = 0
    private var damRedZaps = 0

    // --- 7. Garage Cook Simmer Heat ---
    private var heatLevel = 0.42f // 0..1; ideal simmer zone = 0.42..0.72
    private var cookTimeLeft = 4.5f
    private var cookInZoneSec = 0f
    private var bubbleSfxTimer = 0.5f

    // --- 9. Coastal Clam & Pearl Digging (3x3 sand grid, 7s) ---
    private enum class SandKind { EMPTY, BUBBLE, PEARL, CRAB }
    private val sandKinds = Array(9) { SandKind.EMPTY }
    private val sandTimers = FloatArray(9)
    private var clamTimeLeft = 7.0f
    private var clamSpawnCooldown = 0.18f
    private var clamHits = 0
    private var clamPearlHit = false
    private var clamCrabHits = 0
    private var sandGridRect = RectF()
    private val hasClamRake: Boolean = GameRules.hasTool(state, ItemId.CLAM_RAKE)
    private var rakeX = 0f
    private var rakeY = 0f
    private var rakeAnimTimer = 0f

    // --- 10. Shipwreck Salvage (3 brass bolts + 4-frame rising wave) ---
    private val hasSalvageWrench: Boolean = GameRules.hasTool(state, ItemId.SALVAGE_WRENCH)
    private var wreckBoltIdx = 0
    private val wreckBoltDone = BooleanArray(3)
    private val wreckBoltClean = BooleanArray(3)
    private val wreckBoltAngle = FloatArray(3)
    private var wreckWaveCycle = 0f
    private var wreckWaveFrame = 0
    private var wreckWaveHits = 0
    private var wreckSplashFlash = 0f
    private val wreckSweetHalf: Float = run {
        val mech = state.skills[SkillId.MECHANICS] ?: 1
        val wrenchBonus = if (hasSalvageWrench) 0.045f else 0f
        (0.12f + (mech - 1) * 0.02f + wrenchBonus).coerceAtMost(0.24f)
    }

    private val frameLoop = object : Runnable {
        override fun run() {
            if (!running) return
            val now = SystemClock.elapsedRealtime()
            val dt = ((now - lastFrameMs).coerceIn(1L, 50L)) / 1000f
            lastFrameMs = now
            stepSimulation(dt)
            invalidate()
            if (running) {
                handler.postDelayed(this, 16L)
            }
        }
    }

    init {
        isClickable = true
        setBackgroundColor(Color.parseColor("#16232E"))
        updateHeaderStatus()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec).coerceAtLeast(ui.dp(240))
        val targetH = when (action) {
            is MinigameAction.Fishing,
            is MinigameAction.DeepSeaFishing,
            is MinigameAction.WoodsForage,
            is MinigameAction.CoastalClamDig -> ui.dp(224)
            is MinigameAction.ShipwreckSalvage -> ui.dp(208)
            else -> ui.dp(196)
        }
        setMeasuredDimension(w, targetH)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!finished) {
            running = true
            lastFrameMs = SystemClock.elapsedRealtime()
            handler.post(frameLoop)
        }
    }

    override fun onDetachedFromWindow() {
        running = false
        handler.removeCallbacksAndMessages(null)
        super.onDetachedFromWindow()
    }

    fun setHolding(holding: Boolean) {
        if (finished) return
        isHolding = holding
    }

    fun skipWithNormal() {
        if (finished) return
        finishMinigame(MinigameResult(grade = MinigameGrade.NORMAL), L10n.t("NORMAL", "NORMAL"), immediate = true)
    }

    fun triggerActionTap() {
        if (finished) return
        when (action) {
            is MinigameAction.QuarryMine -> handleQuarryStrike()
            is MinigameAction.WoodsChop -> handleWoodsChopStrike()
            is MinigameAction.WoodsHunt -> handleHuntShoot()
            is MinigameAction.RailLockpick -> handleLockpickTap()
            is MinigameAction.DamVoltage -> handleDamBreakerTap()
            is MinigameAction.ShipwreckSalvage -> handleShipwreckTurn()
            else -> Unit
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (finished) return true
        when (action) {
            is MinigameAction.Fishing,
            is MinigameAction.DeepSeaFishing,
            is MinigameAction.GarageCook -> {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        ui.haptic(this)
                        isHolding = true
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        isHolding = false
                        return true
                    }
                }
            }
            is MinigameAction.WoodsForage -> {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    handleBushTap(event.x, event.y)
                    return true
                }
            }
            is MinigameAction.CoastalClamDig -> {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    handleSandTap(event.x, event.y)
                    return true
                }
            }
            else -> {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    ui.haptic(this)
                    triggerActionTap()
                    return true
                }
            }
        }
        return super.onTouchEvent(event)
    }

    private fun triggerVfx(asset: String, xRatio: Float = 0.5f, yRatio: Float = 0.42f) {
        vfxAsset = asset
        vfxTimer = 0.36f
        vfxXRatio = xRatio
        vfxYRatio = yRatio
    }

    private fun stepSimulation(dt: Float) {
        elapsedSec += dt
        if (shakeTimer > 0f) shakeTimer = (shakeTimer - dt).coerceAtLeast(0f)
        if (swingTimer > 0f) swingTimer = (swingTimer - dt).coerceAtLeast(0f)
        if (vfxTimer > 0f) vfxTimer = (vfxTimer - dt).coerceAtLeast(0f)
        if (finished) return

        when (action) {
            is MinigameAction.QuarryMine -> {
                val speed = 1.15f + strikesDone * 0.22f
                cursorPos += cursorDir * speed * dt
                if (cursorPos >= 0.96f) { cursorPos = 0.96f; cursorDir = -1f }
                if (cursorPos <= 0.04f) { cursorPos = 0.04f; cursorDir = 1f }
            }

            is MinigameAction.WoodsChop -> {
                val speed = 1.25f + strikesDone * 0.25f
                cursorPos += cursorDir * speed * dt
                if (cursorPos >= 0.96f) { cursorPos = 0.96f; cursorDir = -1f }
                if (cursorPos <= 0.04f) { cursorPos = 0.04f; cursorDir = 1f }
            }

            is MinigameAction.Fishing -> {
                fishElapsedSec += dt
                val insight = state.skills[SkillId.INSIGHT] ?: 1
                val calmFactor = if (state.weather == WeatherType.RAIN) 0.88f else 1f
                val cfg = when (fishSpecies) {
                    ItemId.YELLOW_PERCH -> floatArrayOf(0.90f, 0.38f, 0.78f, 0.24f, 0.17f, 8.5f, 0.55f)
                    ItemId.FISH -> floatArrayOf(0.66f, 0.58f, 1.05f, 0.25f, 0.14f, 8.0f, 0.42f)
                    else -> floatArrayOf(0.46f, 0.82f, 1.35f, 0.28f, 0.11f, 7.5f, 0f)
                }
                val baseSpeed = cfg[0]
                val minWait = cfg[1]
                val maxWait = cfg[2]
                val gainRate = cfg[3]
                val drainRate = cfg[4]
                val maxTime = cfg[5]
                val escapeThreshold = cfg[6]
                // Fish movement
                fishMoveTimer -= dt
                if (fishMoveTimer <= 0f) {
                    fishTargetY = 0.12f + rng.nextFloat() * 0.76f
                    val span = (maxWait - minWait).coerceAtLeast(0.1f)
                    fishMoveTimer = (minWait + rng.nextFloat() * span) * (1f + (insight - 1) * 0.12f)
                }
                val fishSpeed = (baseSpeed * calmFactor) / (1f + (insight - 1) * 0.10f)
                val diff = fishTargetY - fishY
                fishY += diff.coerceIn(-fishSpeed * dt, fishSpeed * dt)

                // Bobber physics
                val accel = if (isHolding) -2.45f else 2.15f
                bobberVel = (bobberVel + accel * dt).coerceIn(-0.98f, 0.98f)
                bobberY += bobberVel * dt
                val halfZ = fishZoneHeight / 2f
                if (bobberY < halfZ) { bobberY = halfZ; bobberVel = 0f }
                if (bobberY > 1f - halfZ) { bobberY = 1f - halfZ; bobberVel = 0f }

                val overlapping = abs(fishY - bobberY) <= halfZ + 0.03f
                if (overlapping) {
                    fishOverlapSec += dt
                    catchProgress = (catchProgress + gainRate * dt).coerceAtMost(1f)
                } else {
                    catchProgress = (catchProgress - drainRate * dt).coerceAtLeast(0.04f)
                }
                updateHeaderStatus()

                if (catchProgress >= 1f) {
                    onPlaySfx(SfxCue.MG_FISH_SPLASH)
                    triggerVfx("runtime/minigames/mg_fish_splash_4f.png", 0.44f, 0.25f)
                    val ratio = fishOverlapSec / fishElapsedSec.coerceAtLeast(0.5f)
                    if (ratio >= 0.60f) {
                        finishMinigame(
                            MinigameResult(grade = MinigameGrade.PERFECT, bonusYield = 0),
                            "★ PERFECT CATCH!"
                        )
                    } else {
                        finishMinigame(
                            MinigameResult(grade = MinigameGrade.GOOD),
                            L10n.t("NICE CATCH!", "TANGKAPAN BAGUS!")
                        )
                    }
                } else if (fishElapsedSec >= maxTime) {
                    if (escapeThreshold > 0f && catchProgress < escapeThreshold) {
                        onPlaySfx(SfxCue.MG_MISS)
                        finishMinigame(
                            MinigameResult(grade = MinigameGrade.HAZARD),
                            L10n.t("FISH ESCAPED!", "IKAN LEPAS!")
                        )
                    } else {
                        onPlaySfx(SfxCue.MG_FISH_SPLASH)
                        finishMinigame(
                            MinigameResult(grade = MinigameGrade.NORMAL),
                            L10n.t("REEL IN!", "TERTANGKAP!")
                        )
                    }
                }
            }

            is MinigameAction.WoodsHunt -> {
                if (shotFlashTimer > 0f) shotFlashTimer = (shotFlashTimer - dt).coerceAtLeast(0f)
                val insight = state.skills[SkillId.INSIGHT] ?: 1
                val isBoar = action.prey == HuntPrey.BOAR
                // Prey pacing with brief natural pauses
                if (preyMovePause > 0f) {
                    preyMovePause -= dt
                } else {
                    val preySpeed = if (isBoar) 0.50f else 0.40f
                    preyX += preyDir * preySpeed * dt
                    if (preyX >= 0.84f) {
                        preyX = 0.84f
                        preyDir = -1f
                        preyMovePause = if (isBoar) 0.14f else 0.24f
                    } else if (preyX <= 0.16f) {
                        preyX = 0.16f
                        preyDir = 1f
                        preyMovePause = if (isBoar) 0.14f else 0.24f
                    }
                }
                // Crosshair glide (slowed slightly by Insight rank)
                val aimSpeed = (if (isBoar) 0.86f else 0.76f) * (1f - (insight - 1) * 0.12f)
                aimX += aimDir * aimSpeed * dt
                if (aimX >= 0.86f) { aimX = 0.86f; aimDir = -1f }
                if (aimX <= 0.14f) { aimX = 0.14f; aimDir = 1f }
            }

            is MinigameAction.WoodsForage -> {
                forageTimeLeft = (forageTimeLeft - dt).coerceAtLeast(0f)
                for (i in 0 until 9) {
                    if (bushKinds[i] != BushKind.IDLE) {
                        bushTimers[i] -= dt
                        if (bushTimers[i] <= 0f) {
                            bushKinds[i] = BushKind.IDLE
                        }
                    }
                }
                forageSpawnCooldown -= dt
                if (forageSpawnCooldown <= 0f) {
                    val idleIndices = (0 until 9).filter { bushKinds[it] == BushKind.IDLE }
                    if (idleIndices.isNotEmpty()) {
                        val pick = idleIndices[rng.nextInt(idleIndices.size)]
                        val bpNeeded = GameRules.needsBlueprintDrop(state, ItemId.BP_SNARE_TRAP) ||
                            GameRules.needsBlueprintDrop(state, ItemId.BP_FISHING_ROD)
                        val r = rng.nextInt(100)
                        bushKinds[pick] = when {
                            bpNeeded && !forageHitBp && r < 14 -> BushKind.BLUEPRINT
                            r < 24 -> BushKind.THORNS
                            r < 62 -> BushKind.BERRY
                            else -> BushKind.HERB
                        }
                        bushTimers[pick] = if (bushKinds[pick] == BushKind.BLUEPRINT) 1.35f else 1.55f
                    }
                    forageSpawnCooldown = 0.48f
                }
                updateHeaderStatus()
                if (forageTimeLeft <= 0f) {
                    val net = (forageScore - forageThornsHit).coerceAtLeast(0)
                    val bpBoost = if (forageHitBp) 18 else if (net >= 5) 8 else 0
                    val res = when {
                        net >= 5 -> MinigameResult(grade = MinigameGrade.PERFECT, bonusYield = 2, bonusBpChancePct = bpBoost)
                        net >= 3 -> MinigameResult(grade = MinigameGrade.GOOD, bonusYield = 1, bonusBpChancePct = bpBoost)
                        else -> MinigameResult(grade = MinigameGrade.NORMAL, bonusBpChancePct = bpBoost)
                    }
                    finishMinigame(res, if (res.grade == MinigameGrade.PERFECT) "★ PERFECT FORAGE!" else "FORAGE: $forageScore")
                }
            }

            is MinigameAction.RailLockpick -> {
                if (activePin < 3) {
                    val mech = state.skills[SkillId.MECHANICS] ?: 1
                    val insight = state.skills[SkillId.INSIGHT] ?: 1
                    val slowBonus = 1f - ((mech - 1) * 0.1f + (insight - 1) * 0.08f).coerceAtMost(0.35f)
                    val speed = (1.10f + activePin * 0.24f) * slowBonus
                    pinY[activePin] += pinDir[activePin] * speed * dt
                    if (pinY[activePin] >= 0.88f) { pinY[activePin] = 0.88f; pinDir[activePin] = -1f }
                    if (pinY[activePin] <= 0.16f) { pinY[activePin] = 0.16f; pinDir[activePin] = 1f }
                }
            }

            is MinigameAction.DamVoltage -> {
                val mech = state.skills[SkillId.MECHANICS] ?: 1
                val lanternSlow = if (GameRules.hasTool(state, ItemId.LANTERN)) 0.82f else 1f
                val doneCount = switchesPulled.count { it }
                val speed = (1.15f + doneCount * 0.22f) * lanternSlow * (1f - (mech - 1) * 0.1f)
                needlePos += needleDir * speed * dt
                if (needlePos >= 0.98f) { needlePos = 0.98f; needleDir = -1f }
                if (needlePos <= 0.02f) { needlePos = 0.02f; needleDir = 1f }
            }

            is MinigameAction.GarageCook -> {
                cookTimeLeft = (cookTimeLeft - dt).coerceAtLeast(0f)
                val heatDelta = if (isHolding) 0.56f else -0.44f
                heatLevel = (heatLevel + heatDelta * dt).coerceIn(0.05f, 0.98f)
                val inZone = heatLevel in 0.42f..0.72f
                if (inZone) {
                    cookInZoneSec += dt
                    bubbleSfxTimer -= dt
                    if (bubbleSfxTimer <= 0f) {
                        onPlaySfx(SfxCue.MG_STEW_BUBBLE)
                        bubbleSfxTimer = 0.85f
                    }
                }
                updateHeaderStatus()
                if (cookTimeLeft <= 0f) {
                    val ratio = cookInZoneSec / 4.5f
                    val res = when {
                        ratio >= 0.62f -> MinigameResult(grade = MinigameGrade.PERFECT, bonusYield = 1)
                        ratio >= 0.35f -> MinigameResult(grade = MinigameGrade.GOOD)
                        else -> MinigameResult(grade = MinigameGrade.NORMAL)
                    }
                    finishMinigame(res, if (res.grade == MinigameGrade.PERFECT) "★ PERFECT COOK!" else L10n.t("COOKED!", "MATANG!"))
                }
            }

            is MinigameAction.CoastalClamDig -> {
                if (rakeAnimTimer > 0f) rakeAnimTimer = (rakeAnimTimer - dt).coerceAtLeast(0f)
                clamTimeLeft = (clamTimeLeft - dt).coerceAtLeast(0f)
                for (i in 0 until 9) {
                    if (sandKinds[i] != SandKind.EMPTY) {
                        sandTimers[i] -= dt
                        if (sandTimers[i] <= 0f) {
                            sandKinds[i] = SandKind.EMPTY
                        }
                    }
                }
                clamSpawnCooldown -= dt
                if (clamSpawnCooldown <= 0f) {
                    val emptyIndices = (0 until 9).filter { sandKinds[it] == SandKind.EMPTY }
                    if (emptyIndices.isNotEmpty()) {
                        val pick = emptyIndices[rng.nextInt(emptyIndices.size)]
                        val pearlChance = if (hasClamRake) 22 else 15
                        val r = rng.nextInt(100)
                        sandKinds[pick] = when {
                            !clamPearlHit && r < pearlChance -> SandKind.PEARL
                            r < pearlChance + 22 -> SandKind.CRAB
                            else -> SandKind.BUBBLE
                        }
                        val baseLife = when (sandKinds[pick]) {
                            SandKind.PEARL -> 1.25f
                            SandKind.CRAB -> 1.35f
                            else -> 1.48f
                        }
                        sandTimers[pick] = if (hasClamRake) baseLife * 1.28f else baseLife
                    }
                    clamSpawnCooldown = 0.46f
                }
                updateHeaderStatus()
                if (clamTimeLeft <= 0f) {
                    val hpPen = 6 * clamCrabHits
                    val isPerfect = (clamHits >= 4 && clamCrabHits == 0) || clamPearlHit
                    val res = when {
                        isPerfect -> MinigameResult(
                            grade = MinigameGrade.PERFECT,
                            bonusYield = if (hasClamRake) 2 else 1,
                            bonusBpChancePct = 15,
                            hpPenalty = hpPen
                        )
                        clamCrabHits > 0 -> MinigameResult(
                            grade = MinigameGrade.HAZARD,
                            bonusYield = if (hasClamRake && clamHits >= 3) 1 else 0,
                            hpPenalty = hpPen
                        )
                        clamHits >= 2 -> MinigameResult(
                            grade = MinigameGrade.GOOD,
                            bonusYield = if (hasClamRake) 1 else 0,
                            bonusBpChancePct = if (hasClamRake) 8 else 5
                        )
                        else -> MinigameResult(grade = MinigameGrade.NORMAL)
                    }
                    val banner = when {
                        clamPearlHit -> "★ PEARL GLINT!"
                        res.grade == MinigameGrade.PERFECT -> "★ PERFECT DIG!"
                        res.grade == MinigameGrade.HAZARD -> L10n.t("CRAB PINCH! -${hpPen} HP", "CAPIT KEPITING! -${hpPen} HP")
                        else -> L10n.t("CLAMS: $clamHits", "KERANG: $clamHits")
                    }
                    finishMinigame(res, banner)
                }
            }

            is MinigameAction.ShipwreckSalvage -> {
                if (wreckSplashFlash > 0f) wreckSplashFlash = (wreckSplashFlash - dt).coerceAtLeast(0f)
                val mech = state.skills[SkillId.MECHANICS] ?: 1
                val wrenchSlow = if (hasSalvageWrench) 0.82f else 1f
                val speed = (1.08f + wreckBoltIdx * 0.18f) * wrenchSlow * (1f - (mech - 1) * 0.06f)
                cursorPos += cursorDir * speed * dt
                if (cursorPos >= 0.96f) { cursorPos = 0.96f; cursorDir = -1f }
                if (cursorPos <= 0.04f) { cursorPos = 0.04f; cursorDir = 1f }

                // Periodic 4-frame rising & receding wave surge (period 4.2s)
                wreckWaveCycle += dt
                val phase = (wreckWaveCycle % 4.2f) / 4.2f
                wreckWaveFrame = when {
                    phase < 0.46f -> 0
                    phase < 0.60f -> 1
                    phase < 0.74f -> 2
                    phase < 0.86f -> 3
                    else -> 1
                }
                for (i in 0 until 3) {
                    if (wreckBoltClean[i] && wreckBoltAngle[i] < 90f) {
                        wreckBoltAngle[i] = (wreckBoltAngle[i] + 240f * dt).coerceAtMost(90f)
                    }
                }
                updateHeaderStatus()
            }

            is MinigameAction.DeepSeaFishing -> {
                fishElapsedSec += dt
                val insight = state.skills[SkillId.INSIGHT] ?: 1
                val calmFactor = if (state.weather == WeatherType.RAIN) 0.92f else 1f
                val cfg = when (fishSpecies) {
                    ItemId.PACIFIC_HALIBUT -> floatArrayOf(0.96f, 0.34f, 0.72f, 0.24f, 0.17f, 8.8f, 0.52f)
                    ItemId.PACIFIC_SALMON -> floatArrayOf(0.76f, 0.48f, 0.92f, 0.25f, 0.15f, 8.2f, 0.42f)
                    else -> floatArrayOf(0.50f, 0.78f, 1.28f, 0.28f, 0.11f, 7.5f, 0f)
                }
                val baseSpeed = cfg[0]
                val minWait = cfg[1]
                val maxWait = cfg[2]
                val gainRate = cfg[3]
                val drainRate = cfg[4]
                val maxTime = cfg[5]
                val escapeThreshold = cfg[6]

                fishMoveTimer -= dt
                if (fishMoveTimer <= 0f) {
                    fishTargetY = 0.12f + rng.nextFloat() * 0.76f
                    val span = (maxWait - minWait).coerceAtLeast(0.1f)
                    fishMoveTimer = (minWait + rng.nextFloat() * span) * (1f + (insight - 1) * 0.12f)
                }
                val fishSpeed = (baseSpeed * calmFactor) / (1f + (insight - 1) * 0.10f)
                val diff = fishTargetY - fishY
                fishY += diff.coerceIn(-fishSpeed * dt, fishSpeed * dt)

                val accel = if (isHolding) -2.45f else 2.15f
                bobberVel = (bobberVel + accel * dt).coerceIn(-0.98f, 0.98f)
                bobberY += bobberVel * dt
                val halfZ = fishZoneHeight / 2f
                if (bobberY < halfZ) { bobberY = halfZ; bobberVel = 0f }
                if (bobberY > 1f - halfZ) { bobberY = 1f - halfZ; bobberVel = 0f }

                val overlapping = abs(fishY - bobberY) <= halfZ + 0.03f
                if (overlapping) {
                    fishOverlapSec += dt
                    catchProgress = (catchProgress + gainRate * dt).coerceAtMost(1f)
                } else {
                    catchProgress = (catchProgress - drainRate * dt).coerceAtLeast(0.04f)
                }
                updateHeaderStatus()

                if (catchProgress >= 1f) {
                    onPlaySfx(SfxCue.MG_FISH_SPLASH)
                    triggerVfx("runtime/minigames/mg_fish_splash_4f.png", 0.44f, 0.25f)
                    val ratio = fishOverlapSec / fishElapsedSec.coerceAtLeast(0.5f)
                    if (ratio >= 0.58f) {
                        finishMinigame(
                            MinigameResult(grade = MinigameGrade.PERFECT, bonusYield = 0),
                            "★ DEEP-SEA CATCH!"
                        )
                    } else {
                        finishMinigame(
                            MinigameResult(grade = MinigameGrade.GOOD),
                            L10n.t("NICE CATCH!", "TANGKAPAN BAGUS!")
                        )
                    }
                } else if (fishElapsedSec >= maxTime) {
                    if (escapeThreshold > 0f && catchProgress < escapeThreshold) {
                        onPlaySfx(SfxCue.MG_MISS)
                        finishMinigame(
                            MinigameResult(grade = MinigameGrade.HAZARD),
                            L10n.t("LINE SNAPPED!", "SENAR PUTUS!")
                        )
                    } else {
                        onPlaySfx(SfxCue.MG_FISH_SPLASH)
                        finishMinigame(
                            MinigameResult(grade = MinigameGrade.NORMAL),
                            L10n.t("REELED IN!", "TERTANGKAP!")
                        )
                    }
                }
            }
        }
    }

    private fun handleQuarryStrike() {
        swingTimer = 0.22f
        val dist = abs(cursorPos - sweetCenter)
        strikesDone++
        if (dist <= sweetHalfWidth) {
            perfectHits++
            shakeTimer = 0.16f
            onPlaySfx(SfxCue.MINE_HIT)
            triggerVfx("runtime/minigames/mg_hit_spark_4f.png", 0.5f, 0.38f)
        } else if (dist <= sweetHalfWidth * 1.85f) {
            goodHits++
            shakeTimer = 0.10f
            onPlaySfx(SfxCue.MINE_HIT)
            triggerVfx("runtime/minigames/mg_hit_spark_4f.png", 0.5f, 0.42f)
        } else {
            onPlaySfx(SfxCue.MG_MISS)
            triggerVfx("runtime/minigames/mg_miss_puff_4f.png", 0.5f, 0.44f)
        }
        // Shift sweet spot slightly for next strike
        sweetCenter = 0.28f + rng.nextFloat() * 0.44f
        updateHeaderStatus()

        if (strikesDone >= totalStrikes) {
            val res = when {
                perfectHits >= totalStrikes -> MinigameResult(grade = MinigameGrade.PERFECT, bonusYield = 1, bonusBpChancePct = 12)
                perfectHits + goodHits >= 2 -> MinigameResult(grade = MinigameGrade.GOOD, bonusBpChancePct = 6)
                else -> MinigameResult(grade = MinigameGrade.NORMAL)
            }
            finishMinigame(res, if (res.grade == MinigameGrade.PERFECT) "★ PERFECT STRIKE!" else "${perfectHits}/${totalStrikes} HIT")
        }
    }

    private fun handleWoodsChopStrike() {
        swingTimer = 0.22f
        val dist = abs(cursorPos - 0.5f)
        strikesDone++
        if (dist <= sweetHalfWidth) {
            perfectHits++
            shakeTimer = 0.16f
            onPlaySfx(SfxCue.CHOP)
            triggerVfx("runtime/minigames/mg_woods_chips_4f.png", 0.52f, 0.44f)
        } else if (dist <= sweetHalfWidth * 1.8f) {
            goodHits++
            shakeTimer = 0.10f
            onPlaySfx(SfxCue.CHOP)
            triggerVfx("runtime/minigames/mg_woods_chips_4f.png", 0.52f, 0.46f)
        } else {
            onPlaySfx(SfxCue.MG_MISS)
            triggerVfx("runtime/minigames/mg_miss_puff_4f.png", 0.5f, 0.46f)
        }
        updateHeaderStatus()

        if (strikesDone >= totalStrikes) {
            val res = when {
                perfectHits >= totalStrikes -> MinigameResult(grade = MinigameGrade.PERFECT, bonusYield = 1, staminaRefund = 1, bonusBpChancePct = 10)
                perfectHits + goodHits >= totalStrikes -> MinigameResult(grade = MinigameGrade.GOOD, bonusBpChancePct = 5)
                else -> MinigameResult(grade = MinigameGrade.NORMAL)
            }
            finishMinigame(res, if (res.grade == MinigameGrade.PERFECT) "★ PERFECT CHOP!" else "${perfectHits}/${totalStrikes} HIT")
        }
    }

    private fun handleBushTap(x: Float, y: Float) {
        if (!bushGridRect.contains(x, y)) return
        val col = (((x - bushGridRect.left) / bushGridRect.width()) * 3f).toInt().coerceIn(0, 2)
        val row = (((y - bushGridRect.top) / bushGridRect.height()) * 3f).toInt().coerceIn(0, 2)
        val idx = row * 3 + col
        val kind = bushKinds[idx]
        val cxRatio = (bushGridRect.left + (col + 0.5f) * bushGridRect.width() / 3f) / width.coerceAtLeast(1)
        val cyRatio = (bushGridRect.top + (row + 0.5f) * bushGridRect.height() / 3f) / height.coerceAtLeast(1)

        when (kind) {
            BushKind.BERRY, BushKind.HERB -> {
                ui.haptic(this)
                forageScore++
                bushKinds[idx] = BushKind.IDLE
                onPlaySfx(SfxCue.MG_BUSH_RUSTLE)
                triggerVfx("runtime/minigames/mg_hit_spark_4f.png", cxRatio, cyRatio)
            }
            BushKind.BLUEPRINT -> {
                ui.haptic(this)
                forageScore += 2
                forageHitBp = true
                bushKinds[idx] = BushKind.IDLE
                onPlaySfx(SfxCue.PERFECT)
                triggerVfx("runtime/minigames/mg_hit_spark_4f.png", cxRatio, cyRatio)
            }
            BushKind.THORNS -> {
                forageThornsHit++
                shakeTimer = 0.18f
                bushKinds[idx] = BushKind.IDLE
                onPlaySfx(SfxCue.MG_MISS)
                triggerVfx("runtime/minigames/mg_miss_puff_4f.png", cxRatio, cyRatio)
            }
            BushKind.IDLE -> Unit
        }
        updateHeaderStatus()
    }

    private fun handleLockpickTap() {
        if (activePin >= 3) return
        val dist = abs(pinY[activePin] - 0.52f)
        pinLocked[activePin] = true
        val pinXRatio = when (activePin) {
            0 -> 0.34f
            1 -> 0.50f
            else -> 0.66f
        }
        if (dist <= 0.16f) {
            pinSuccess[activePin] = true
            pinY[activePin] = 0.52f
            onPlaySfx(SfxCue.LOCKPICK)
            triggerVfx("runtime/minigames/mg_hit_spark_4f.png", pinXRatio, 0.46f)
        } else {
            pinSuccess[activePin] = false
            shakeTimer = 0.15f
            onPlaySfx(SfxCue.MG_MISS)
            triggerVfx("runtime/minigames/mg_miss_puff_4f.png", pinXRatio, 0.46f)
        }
        activePin++
        updateHeaderStatus()

        if (activePin >= 3) {
            val hits = pinSuccess.count { it }
            val res = when (hits) {
                3 -> MinigameResult(grade = MinigameGrade.PERFECT, bonusCash = 2, bonusBpChancePct = 10, avoidConflict = true)
                2 -> MinigameResult(grade = MinigameGrade.GOOD, bonusCash = 1, bonusBpChancePct = 5)
                else -> MinigameResult(grade = MinigameGrade.NORMAL)
            }
            finishMinigame(res, if (hits == 3) "★ STEALTH UNLOCK!" else "PINS $hits/3")
        }
    }

    private fun handleDamBreakerTap() {
        val idx = switchesPulled.indexOfFirst { !it }
        if (idx < 0) return
        switchesPulled[idx] = true
        when {
            needlePos <= 0.49f -> {
                damGreenHits++
                onPlaySfx(SfxCue.MG_SWITCH_SNAP)
                triggerVfx("runtime/minigames/mg_hit_spark_4f.png", 0.30f + idx * 0.20f, 0.72f)
            }
            needlePos <= 0.78f -> {
                onPlaySfx(SfxCue.MG_SWITCH_SNAP)
                triggerVfx("runtime/minigames/mg_miss_puff_4f.png", 0.30f + idx * 0.20f, 0.72f)
            }
            else -> {
                damRedZaps++
                shakeTimer = 0.26f
                onPlaySfx(SfxCue.SPARK_ZAP)
                triggerVfx("runtime/minigames/mg_dam_zap_4f.png", 0.5f, 0.38f)
            }
        }
        updateHeaderStatus()

        if (switchesPulled.all { it }) {
            val res = when {
                damRedZaps > 0 -> MinigameResult(grade = MinigameGrade.HAZARD, hpPenalty = 5 * damRedZaps.coerceAtMost(2))
                damGreenHits == 3 -> MinigameResult(grade = MinigameGrade.PERFECT, bonusYield = 1, bonusBpChancePct = 15)
                damGreenHits == 2 -> MinigameResult(grade = MinigameGrade.GOOD, bonusBpChancePct = 8)
                else -> MinigameResult(grade = MinigameGrade.NORMAL)
            }
            val banner = when (res.grade) {
                MinigameGrade.PERFECT -> "★ CLEAN EXTRACT!"
                MinigameGrade.HAZARD -> "⚡ SHORT CIRCUIT!"
                else -> "SAFE $damGreenHits/3"
            }
            finishMinigame(res, banner)
        }
    }

    private fun handleHuntShoot() {
        val hunt = action as? MinigameAction.WoodsHunt ?: return
        if (arrowsLeft <= 0) return
        arrowsLeft--
        shotFlashTimer = 0.22f
        val dist = abs(aimX - preyX)
        val insight = state.skills[SkillId.INSIGHT] ?: 1
        val bullseyeRad = 0.075f + (insight - 1) * 0.015f
        val hitRad = 0.17f + (insight - 1) * 0.02f
        updateHeaderStatus()
        when {
            dist <= bullseyeRad -> {
                shakeTimer = 0.16f
                onPlaySfx(SfxCue.PERFECT)
                triggerVfx("runtime/minigames/mg_hit_spark_4f.png", preyX, 0.50f)
                finishMinigame(
                    MinigameResult(grade = MinigameGrade.PERFECT, staminaRefund = 1),
                    "★ BULLSEYE!"
                )
            }
            dist <= hitRad -> {
                shakeTimer = 0.12f
                onPlaySfx(SfxCue.CHOP)
                triggerVfx("runtime/minigames/mg_hit_spark_4f.png", preyX, 0.50f)
                finishMinigame(
                    MinigameResult(grade = MinigameGrade.GOOD),
                    L10n.t("CLEAN HIT!", "KENA SASARAN!")
                )
            }
            arrowsLeft > 0 -> {
                shakeTimer = 0.16f
                preyDir = -preyDir
                onPlaySfx(SfxCue.MG_MISS)
                triggerVfx("runtime/minigames/mg_miss_puff_4f.png", aimX, 0.50f)
            }
            else -> {
                shakeTimer = 0.28f
                onPlaySfx(if (hunt.prey.isDangerous) SfxCue.WARNING else SfxCue.MG_MISS)
                triggerVfx("runtime/minigames/mg_miss_puff_4f.png", aimX, 0.50f)
                finishMinigame(
                    MinigameResult(grade = MinigameGrade.HAZARD),
                    if (hunt.prey.isDangerous) L10n.t("BOAR CHARGE!", "BABI MENYERUDUK!")
                    else L10n.t("DEER ESCAPED!", "RUSA KABUR!")
                )
            }
        }
    }

    private fun updateHeaderStatus() {
        when (action) {
            is MinigameAction.QuarryMine, is MinigameAction.WoodsChop ->
                onStatusChanged("$strikesDone/$totalStrikes · ★$perfectHits", if (perfectHits == strikesDone && strikesDone > 0) ui.recovery else ui.amber)
            is MinigameAction.Fishing -> {
                val rarityLabel = when (fishSpecies) {
                    ItemId.YELLOW_PERCH -> "★ RARE"
                    ItemId.FISH -> "UNCMN"
                    else -> "CALM"
                }
                val color = when {
                    catchProgress >= 0.75f -> ui.recovery
                    fishSpecies == ItemId.YELLOW_PERCH -> Color.parseColor("#6EB5FF")
                    else -> ui.amber
                }
                onStatusChanged("$rarityLabel · ${(catchProgress * 100).toInt()}%", color)
            }
            is MinigameAction.WoodsHunt -> {
                val label = L10n.t("Arrows: $arrowsLeft/2", "Panah: $arrowsLeft/2")
                onStatusChanged(label, if (action.prey.isDangerous) ui.alert else ui.amber)
            }
            is MinigameAction.WoodsForage ->
                onStatusChanged("${String.format(java.util.Locale.US, "%.1f", forageTimeLeft)}s · ★$forageScore", ui.amber)
            is MinigameAction.RailLockpick ->
                onStatusChanged("Pin ${minOf(activePin + 1, 3)}/3 · ✓${pinSuccess.count { it }}", ui.amber)
            is MinigameAction.DamVoltage ->
                onStatusChanged("${switchesPulled.count { it }}/3 · ✓$damGreenHits", if (damRedZaps > 0) ui.alert else ui.recovery)
            is MinigameAction.GarageCook ->
                onStatusChanged("${String.format(java.util.Locale.US, "%.1f", cookTimeLeft)}s", if (heatLevel in 0.42f..0.72f) ui.recovery else ui.amber)
            is MinigameAction.CoastalClamDig -> {
                val pearlTag = if (clamPearlHit) " · ★PEARL" else ""
                val color = when {
                    clamCrabHits > 0 && !clamPearlHit -> ui.alert
                    clamPearlHit || clamHits >= 4 -> ui.recovery
                    else -> ui.amber
                }
                onStatusChanged("${String.format(java.util.Locale.US, "%.1f", clamTimeLeft)}s · ★$clamHits$pearlTag", color)
            }
            is MinigameAction.ShipwreckSalvage -> {
                val waveTag = if (wreckWaveFrame >= 2) L10n.t("⚠ WAVE!", "⚠ OMBAK!") else L10n.t("LOW", "AMAN")
                val color = if (wreckWaveFrame >= 2) ui.alert else if (wreckBoltClean.count { it } == wreckBoltIdx && wreckBoltIdx > 0) ui.recovery else ui.amber
                onStatusChanged("Bolt ${minOf(wreckBoltIdx + 1, 3)}/3 · $waveTag", color)
            }
            is MinigameAction.DeepSeaFishing -> {
                val tag = when (fishSpecies) {
                    ItemId.PACIFIC_HALIBUT -> "★ HALIBUT"
                    ItemId.PACIFIC_SALMON -> "SALMON"
                    else -> "OCEAN"
                }
                val color = when {
                    catchProgress >= 0.75f -> ui.recovery
                    fishSpecies == ItemId.PACIFIC_HALIBUT -> ui.amber
                    else -> Color.parseColor("#6EB5FF")
                }
                onStatusChanged("$tag · ${(catchProgress * 100).toInt()}%", color)
            }
        }
    }

    private fun handleSandTap(x: Float, y: Float) {
        if (!sandGridRect.contains(x, y)) return
        val col = (((x - sandGridRect.left) / sandGridRect.width()) * 3f).toInt().coerceIn(0, 2)
        val row = (((y - sandGridRect.top) / sandGridRect.height()) * 3f).toInt().coerceIn(0, 2)
        val idx = row * 3 + col
        val kind = sandKinds[idx]
        val cellW = sandGridRect.width() / 3f
        val cellH = sandGridRect.height() / 3f
        val cx = sandGridRect.left + (col + 0.5f) * cellW
        val cy = sandGridRect.top + (row + 0.5f) * cellH
        rakeX = cx
        rakeY = cy
        rakeAnimTimer = 0.28f
        val cxRatio = cx / width.coerceAtLeast(1)
        val cyRatio = cy / height.coerceAtLeast(1)

        when (kind) {
            SandKind.BUBBLE -> {
                ui.haptic(this)
                clamHits++
                sandKinds[idx] = SandKind.EMPTY
                onPlaySfx(SfxCue.LOOT_PICKUP)
                triggerVfx("runtime/minigames/mg_hit_spark_4f.png", cxRatio, cyRatio)
            }
            SandKind.PEARL -> {
                ui.haptic(this)
                clamHits += 2
                clamPearlHit = true
                sandKinds[idx] = SandKind.EMPTY
                onPlaySfx(SfxCue.PERFECT)
                triggerVfx("runtime/minigames/mg_hit_spark_4f.png", cxRatio, cyRatio)
            }
            SandKind.CRAB -> {
                clamCrabHits++
                shakeTimer = 0.24f
                sandKinds[idx] = SandKind.EMPTY
                onPlaySfx(SfxCue.WARNING)
                triggerVfx("runtime/minigames/mg_miss_puff_4f.png", cxRatio, cyRatio)
            }
            SandKind.EMPTY -> Unit
        }
        updateHeaderStatus()
    }

    private fun handleShipwreckTurn() {
        if (wreckBoltIdx >= 3) return
        swingTimer = 0.24f
        val boltXRatio = when (wreckBoltIdx) {
            0 -> 0.30f
            1 -> 0.50f
            else -> 0.70f
        }
        if (wreckWaveFrame >= 2) {
            wreckWaveHits++
            wreckSplashFlash = 0.35f
            shakeTimer = 0.28f
            wreckBoltDone[wreckBoltIdx] = true
            wreckBoltClean[wreckBoltIdx] = false
            onPlaySfx(SfxCue.WATER_RISE)
            triggerVfx("runtime/minigames/mg_fish_splash_4f.png", boltXRatio, 0.36f)
        } else {
            val dist = abs(cursorPos - sweetCenter)
            wreckBoltDone[wreckBoltIdx] = true
            if (dist <= wreckSweetHalf) {
                wreckBoltClean[wreckBoltIdx] = true
                shakeTimer = 0.12f
                onPlaySfx(SfxCue.LOCKPICK)
                triggerVfx("runtime/minigames/mg_hit_spark_4f.png", boltXRatio, 0.36f)
            } else {
                wreckBoltClean[wreckBoltIdx] = false
                onPlaySfx(SfxCue.MG_MISS)
                triggerVfx("runtime/minigames/mg_miss_puff_4f.png", boltXRatio, 0.36f)
            }
            sweetCenter = 0.30f + rng.nextFloat() * 0.40f
        }
        wreckBoltIdx++
        updateHeaderStatus()

        if (wreckBoltIdx >= 3) {
            val clean = wreckBoltClean.count { it }
            val hpPen = 8 * wreckWaveHits
            val res = when (clean) {
                3 -> MinigameResult(grade = MinigameGrade.PERFECT, bonusYield = 1, hpPenalty = hpPen)
                2 -> MinigameResult(grade = MinigameGrade.GOOD, hpPenalty = hpPen)
                else -> MinigameResult(grade = MinigameGrade.NORMAL, hpPenalty = hpPen)
            }
            val banner = when {
                clean == 3 -> "★ CLEAN SALVAGE!"
                hpPen > 0 -> L10n.t("BOLTS $clean/3 · -${hpPen} HP", "BAUT $clean/3 · -${hpPen} HP")
                else -> L10n.t("BOLTS $clean/3", "BAUT $clean/3")
            }
            finishMinigame(res, banner)
        }
    }

    private fun finishMinigame(result: MinigameResult, banner: String, immediate: Boolean = false) {
        if (finished) return
        finished = true
        finishResult = result
        finishBannerText = banner
        if (result.grade == MinigameGrade.PERFECT) {
            onPlaySfx(SfxCue.PERFECT)
        }
        invalidate()
        if (immediate) {
            running = false
            handler.removeCallbacksAndMessages(null)
            onComplete(result)
        } else {
            handler.postDelayed({
                running = false
                handler.removeCallbacksAndMessages(null)
                onComplete(result)
            }, 680L)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        canvas.save()
        if (shakeTimer > 0f) {
            val mag = ui.dp(4) * (shakeTimer / 0.2f).coerceAtMost(1f)
            canvas.translate((rng.nextFloat() - 0.5f) * mag * 2f, (rng.nextFloat() - 0.5f) * mag * 2f)
        }

        when (action) {
            is MinigameAction.QuarryMine -> drawQuarry(canvas, w, h)
            is MinigameAction.Fishing -> drawFishing(canvas, w, h)
            is MinigameAction.WoodsChop -> drawWoodsChop(canvas, w, h)
            is MinigameAction.WoodsForage -> drawWoodsForage(canvas, w, h)
            is MinigameAction.WoodsHunt -> drawWoodsHunt(canvas, w, h)
            is MinigameAction.RailLockpick -> drawRailLockpick(canvas, w, h)
            is MinigameAction.DamVoltage -> drawDamVoltage(canvas, w, h)
            is MinigameAction.GarageCook -> drawGarageCook(canvas, w, h)
            is MinigameAction.CoastalClamDig -> drawCoastalClamDig(canvas, w, h)
            is MinigameAction.ShipwreckSalvage -> drawShipwreckSalvage(canvas, w, h)
            is MinigameAction.DeepSeaFishing -> drawDeepSeaFishing(canvas, w, h)
        }

        // Animated 4-frame VFX burst overlay
        val asset = vfxAsset
        if (asset != null && vfxTimer > 0f) {
            val frame = (((0.36f - vfxTimer) / 0.36f) * 4f).toInt().coerceIn(0, 3)
            val sz = ui.dp(60).toFloat()
            val cx = w * vfxXRatio
            val cy = h * vfxYRatio
            drawSpriteFrame(canvas, asset, frame, 4, cx - sz / 2f, cy - sz / 2f, sz, sz)
        }

        canvas.restore()

        // Finish Result Banner + Pixel Perfect Badge
        if (finished && finishResult != null) {
            shapePaint.color = Color.parseColor("#B8111C26")
            canvas.drawRect(0f, 0f, w, h, shapePaint)
            if (finishResult?.grade == MinigameGrade.PERFECT) {
                val bw = ui.dp(120).toFloat()
                val bh = ui.dp(60).toFloat()
                drawFullSprite(canvas, "runtime/minigames/mg_badge_perfect_48.png", (w - bw) / 2f, h * 0.24f, bw, bh)
            }
            textPaint.color = when (finishResult?.grade) {
                MinigameGrade.PERFECT -> ui.amber
                MinigameGrade.HAZARD -> ui.alert
                else -> ui.recovery
            }
            textPaint.textSize = ui.dp(18).toFloat()
            canvas.drawText(finishBannerText, w / 2f, h * 0.72f, textPaint)
        }
    }

    private fun drawQuarry(canvas: Canvas, w: Float, h: Float) {
        val rockFrame = strikesDone.coerceIn(0, 2)
        val rockSize = ui.dp(104).toFloat()
        val rockLeft = (w - rockSize) / 2f
        val rockTop = h * 0.06f
        drawSpriteFrame(canvas, "runtime/minigames/mg_quarry_rock_64.png", rockFrame, 3, rockLeft, rockTop, rockSize, rockSize)

        val pickSize = ui.dp(52).toFloat()
        val pickFrame = if (swingTimer > 0f) 1 else 0
        drawSpriteFrame(canvas, "runtime/minigames/mg_quarry_pickaxe_32.png", pickFrame, 2, rockLeft + rockSize * 0.62f, rockTop + ui.dp(4), pickSize, pickSize)

        drawTimingBar(canvas, w, h * 0.70f, sweetCenter, sweetHalfWidth, cursorPos, ui.amber)
    }

    private fun drawWoodsChop(canvas: Canvas, w: Float, h: Float) {
        val trunkFrame = strikesDone.coerceIn(0, 2)
        val trunkH = ui.dp(118).toFloat()
        val trunkW = trunkH * (64f / 96f)
        val trunkLeft = (w - trunkW) / 2f
        val trunkTop = h * 0.03f
        drawSpriteFrame(canvas, "runtime/minigames/mg_woods_trunk_64x96.png", trunkFrame, 3, trunkLeft, trunkTop, trunkW, trunkH)

        val axeSize = ui.dp(50).toFloat()
        val axeFrame = if (swingTimer > 0f) 1 else 0
        drawSpriteFrame(canvas, "runtime/minigames/mg_woods_axe_32.png", axeFrame, 2, trunkLeft - axeSize * 0.55f, trunkTop + trunkH * 0.38f, axeSize, axeSize)

        drawTimingBar(canvas, w, h * 0.72f, 0.5f, sweetHalfWidth, cursorPos, ui.recovery)
    }

    private fun drawTimingBar(canvas: Canvas, w: Float, barTop: Float, center: Float, halfW: Float, cursor: Float, zoneColor: Int) {
        val padX = ui.dp(18).toFloat()
        val barW = w - padX * 2f
        val barH = ui.dp(22).toFloat()

        // Track
        shapePaint.color = Color.parseColor("#243544")
        canvas.drawRoundRect(padX, barTop, padX + barW, barTop + barH, ui.dp(6).toFloat(), ui.dp(6).toFloat(), shapePaint)

        // Outer Good zone
        val goodL = padX + ((center - halfW * 1.8f).coerceIn(0f, 1f)) * barW
        val goodR = padX + ((center + halfW * 1.8f).coerceIn(0f, 1f)) * barW
        shapePaint.color = Color.parseColor("#3E5E63")
        canvas.drawRect(goodL, barTop + ui.dp(2), goodR, barTop + barH - ui.dp(2), shapePaint)

        // Inner Sweet Spot
        val swL = padX + ((center - halfW).coerceIn(0f, 1f)) * barW
        val swR = padX + ((center + halfW).coerceIn(0f, 1f)) * barW
        shapePaint.color = zoneColor
        canvas.drawRect(swL, barTop + ui.dp(2), swR, barTop + barH - ui.dp(2), shapePaint)

        // Crisp cursor arrow sprite above bar
        val cx = padX + cursor * barW
        val arrowSz = ui.dp(22).toFloat()
        drawFullSprite(canvas, "runtime/minigames/mg_cursor_arrow_16.png", cx - arrowSz / 2f, barTop - arrowSz + ui.dp(3), arrowSz, arrowSz)
        shapePaint.color = ui.paper
        canvas.drawRect(cx - ui.dp(2), barTop - ui.dp(2), cx + ui.dp(2), barTop + barH + ui.dp(2), shapePaint)
    }

    private fun drawFishing(canvas: Canvas, w: Float, h: Float) {
        val colH = h - ui.dp(20)
        val colW = colH * (64f / 160f)
        val colLeft = w * 0.28f - colW / 2f
        val colTop = ui.dp(10).toFloat()

        // Water column sprite
        drawFullSprite(canvas, "runtime/minigames/mg_fish_water_bg_64x160.png", colLeft, colTop, colW, colH)

        // Green catch zone
        val halfZ = fishZoneHeight / 2f
        val zTop = colTop + (bobberY - halfZ).coerceIn(0f, 1f) * colH
        val zBot = colTop + (bobberY + halfZ).coerceIn(0f, 1f) * colH
        val overlapping = abs(fishY - bobberY) <= halfZ + 0.03f
        shapePaint.color = if (overlapping) Color.parseColor("#9994DEAC") else Color.parseColor("#55FFCA58")
        canvas.drawRoundRect(colLeft + ui.dp(3), zTop, colLeft + colW - ui.dp(3), zBot, ui.dp(4).toFloat(), ui.dp(4).toFloat(), shapePaint)
        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeWidth = ui.dp(2).toFloat()
        shapePaint.color = if (overlapping) ui.recovery else ui.amber
        canvas.drawRoundRect(colLeft + ui.dp(3), zTop, colLeft + colW - ui.dp(3), zBot, ui.dp(4).toFloat(), ui.dp(4).toFloat(), shapePaint)
        shapePaint.style = Paint.Style.FILL

        // Bobber icon inside zone edge
        val bobSz = ui.dp(24).toFloat()
        drawFullSprite(canvas, "runtime/minigames/mg_fish_bobber_24.png", colLeft + colW + ui.dp(6), (zTop + zBot) / 2f - bobSz / 2f, bobSz, bobSz)

        // Animated 2-frame Fish with rarity aura glow!
        val fishFrame = ((elapsedSec * (if (fishSpecies == ItemId.YELLOW_PERCH) 9f else 6f)).toInt()) % 2
        val fishSz = ui.dp(34).toFloat()
        val fy = colTop + fishY * colH - fishSz / 2f
        val fishCx = colLeft + colW / 2f
        val fishCy = fy + fishSz / 2f
        val auraColor = when (fishSpecies) {
            ItemId.YELLOW_PERCH -> Color.parseColor("#666EB5FF")
            ItemId.FISH -> Color.parseColor("#5594DEAC")
            else -> Color.TRANSPARENT
        }
        if (auraColor != Color.TRANSPARENT) {
            shapePaint.color = auraColor
            canvas.drawCircle(fishCx, fishCy, fishSz * 0.52f, shapePaint)
        }
        drawSpriteFrame(canvas, "runtime/minigames/mg_fish_sprite_24.png", fishFrame, 2, colLeft + (colW - fishSz) / 2f, fy, fishSz, fishSz)

        // Right-side Catch Progress Bar
        val progLeft = w * 0.68f
        val progW = ui.dp(22).toFloat()
        shapePaint.color = Color.parseColor("#243544")
        canvas.drawRoundRect(progLeft, colTop, progLeft + progW, colTop + colH, ui.dp(6).toFloat(), ui.dp(6).toFloat(), shapePaint)
        val fillH = colH * catchProgress.coerceIn(0f, 1f)
        shapePaint.color = if (catchProgress >= 0.7f) ui.recovery else ui.amber
        canvas.drawRoundRect(progLeft + ui.dp(2), colTop + colH - fillH, progLeft + progW - ui.dp(2), colTop + colH - ui.dp(2), ui.dp(4).toFloat(), ui.dp(4).toFloat(), shapePaint)

        textPaint.color = ui.paper
        textPaint.textSize = ui.dp(11).toFloat()
        canvas.drawText(L10n.t("CATCH", "TARIK"), progLeft + progW / 2f, colTop + colH - ui.dp(6), textPaint)
    }

    private fun drawWoodsHunt(canvas: Canvas, w: Float, h: Float) {
        val hunt = action as? MinigameAction.WoodsHunt ?: return
        // Pine clearing sky + ground layers
        shapePaint.color = Color.parseColor("#182B24")
        canvas.drawRect(0f, 0f, w, h * 0.64f, shapePaint)
        shapePaint.color = Color.parseColor("#243A29")
        canvas.drawRect(0f, h * 0.64f, w, h, shapePaint)
        shapePaint.color = Color.parseColor("#354F36")
        canvas.drawRect(0f, h * 0.62f, w, h * 0.67f, shapePaint)

        // Prey sprite (48x48 pixel art, facing direction of travel!)
        val preySz = ui.dp(78).toFloat()
        val px = w * preyX
        val bobY = sin(elapsedSec * (if (hunt.prey.isDangerous) 9f else 6f)) * ui.dp(3)
        val py = h * 0.48f + bobY
        if (hunt.prey.isDangerous) {
            shapePaint.color = Color.parseColor("#44E06B58")
            canvas.drawCircle(px, py + ui.dp(6), preySz * 0.50f, shapePaint)
        }
        canvas.save()
        if (preyDir < 0f) {
            canvas.scale(-1f, 1f, px, py)
        }
        drawFullSprite(canvas, hunt.prey.spriteAsset, px - preySz / 2f, py - preySz / 2f, preySz, preySz)
        canvas.restore()

        // Horizontal alignment track at bottom so player can read lock-on distance clearly
        val padX = ui.dp(18).toFloat()
        val trackW = w - padX * 2f
        val trackY = h * 0.82f
        val trackH = ui.dp(12).toFloat()
        shapePaint.color = Color.parseColor("#16232E")
        canvas.drawRoundRect(padX, trackY, padX + trackW, trackY + trackH, ui.dp(5).toFloat(), ui.dp(5).toFloat(), shapePaint)
        val targetZoneL = padX + ((preyX - 0.16f).coerceIn(0f, 1f)) * trackW
        val targetZoneR = padX + ((preyX + 0.16f).coerceIn(0f, 1f)) * trackW
        shapePaint.color = if (hunt.prey.isDangerous) Color.parseColor("#88E06B58") else Color.parseColor("#8894DEAC")
        canvas.drawRect(targetZoneL, trackY + ui.dp(1), targetZoneR, trackY + trackH - ui.dp(1), shapePaint)
        val bullL = padX + ((preyX - 0.07f).coerceIn(0f, 1f)) * trackW
        val bullR = padX + ((preyX + 0.07f).coerceIn(0f, 1f)) * trackW
        shapePaint.color = ui.amber
        canvas.drawRect(bullL, trackY + ui.dp(1), bullR, trackY + trackH - ui.dp(1), shapePaint)

        // Aim marker on track + crisp mg_hunt_crosshair_32 over clearing!
        val ax = padX + aimX * trackW
        shapePaint.color = ui.paper
        canvas.drawRect(ax - ui.dp(2), trackY - ui.dp(3), ax + ui.dp(2), trackY + trackH + ui.dp(3), shapePaint)

        val crossSz = ui.dp(52).toFloat()
        val crossX = w * aimX
        val crossY = h * 0.48f + sin(elapsedSec * 4.5f) * ui.dp(4)
        drawFullSprite(canvas, "runtime/minigames/mg_hunt_crosshair_32.png", crossX - crossSz / 2f, crossY - crossSz / 2f, crossSz, crossSz)

        // Top warning tag for Wild Boar
        textPaint.textSize = ui.dp(12).toFloat()
        textPaint.color = if (hunt.prey.isDangerous) ui.alert else ui.recovery
        val preyCaption = if (hunt.prey.isDangerous) {
            L10n.t("⚠ WILD BOAR · Charges on miss!", "⚠ BABI HUTAN · Menyeruduk jika meleset!")
        } else {
            L10n.t("VALLEY DEER · Lock crosshair on target!", "RUSA LEMBAH · Bidik tepat di tengah!")
        }
        canvas.drawText(preyCaption, w / 2f, ui.dp(18).toFloat(), textPaint)
    }

    private fun drawWoodsForage(canvas: Canvas, w: Float, h: Float) {
        // Timer bar across top
        val pad = ui.dp(14).toFloat()
        val barW = w - pad * 2f
        shapePaint.color = Color.parseColor("#243544")
        canvas.drawRoundRect(pad, ui.dp(8).toFloat(), pad + barW, ui.dp(16).toFloat(), ui.dp(4).toFloat(), ui.dp(4).toFloat(), shapePaint)
        shapePaint.color = if (forageTimeLeft < 1.5f) ui.alert else ui.recovery
        canvas.drawRoundRect(pad, ui.dp(8).toFloat(), pad + barW * (forageTimeLeft / 5.5f), ui.dp(16).toFloat(), ui.dp(4).toFloat(), ui.dp(4).toFloat(), shapePaint)

        // Centered 3x3 pixel bush grid
        val gridSize = minOf(w - ui.dp(24), h - ui.dp(28))
        val left = (w - gridSize) / 2f
        val top = ui.dp(22).toFloat()
        bushGridRect.set(left, top, left + gridSize, top + gridSize)
        val cell = gridSize / 3f

        for (i in 0 until 9) {
            val r = i / 3
            val c = i % 3
            val cx = left + c * cell
            val cy = top + r * cell
            val padCell = ui.dp(4).toFloat()
            val assetPath = when (bushKinds[i]) {
                BushKind.IDLE -> "runtime/minigames/mg_bush_idle_48.png"
                BushKind.BERRY -> "runtime/minigames/mg_bush_glow_berry_48.png"
                BushKind.HERB -> "runtime/minigames/mg_bush_glow_herb_48.png"
                BushKind.BLUEPRINT -> "runtime/minigames/mg_bush_glow_bp_48.png"
                BushKind.THORNS -> "runtime/minigames/mg_bush_thorns_48.png"
            }
            drawFullSprite(canvas, assetPath, cx + padCell, cy + padCell, cell - padCell * 2f, cell - padCell * 2f)
        }
    }

    private fun drawRailLockpick(canvas: Canvas, w: Float, h: Float) {
        val bodyH = ui.dp(128).toFloat()
        val bodyW = bodyH * (96f / 64f)
        val bodyLeft = (w - bodyW) / 2f
        val bodyTop = ui.dp(12).toFloat()

        drawFullSprite(canvas, "runtime/minigames/mg_lock_body_96x64.png", bodyLeft, bodyTop, bodyW, bodyH)

        // 3 brass tumbler pins aligned directly to mg_lock_body_96x64's 3 channels!
        val slotCenters = floatArrayOf(0.275f, 0.50f, 0.725f)
        val pinW = bodyW * 0.16f
        val pinH = pinW * (24f / 16f)
        for (i in 0 until 3) {
            val px = bodyLeft + bodyW * slotCenters[i] - pinW / 2f
            val py = bodyTop + bodyH * (0.16f + pinY[i] * 0.56f) - pinH / 2f
            val frame = if (pinLocked[i] && pinSuccess[i]) 1 else 0
            drawSpriteFrame(canvas, "runtime/minigames/mg_lock_pin_16x24.png", frame, 2, px, py, pinW, pinH)
        }

        // Crowbar indicator under active pin
        if (activePin < 3) {
            val crowSz = ui.dp(34).toFloat()
            val cx = bodyLeft + bodyW * slotCenters[activePin] - crowSz / 2f
            drawFullSprite(canvas, "runtime/minigames/mg_crowbar_32.png", cx, bodyTop + bodyH + ui.dp(6), crowSz, crowSz)
        }
    }

    private fun drawDamVoltage(canvas: Canvas, w: Float, h: Float) {
        val panelW = minOf(w - ui.dp(24), ui.dp(240).toFloat())
        val panelH = panelW * (80f / 160f)
        val panelLeft = (w - panelW) / 2f
        val panelTop = ui.dp(8).toFloat()

        // Steel analog voltmeter gauge
        drawFullSprite(canvas, "runtime/minigames/mg_dam_panel_160x80.png", panelLeft, panelTop, panelW, panelH)

        // Analog needle sweeping across the exact green -> amber -> red arc inside mg_dam_panel_160x80!
        val pivotX = panelLeft + panelW * 0.50f
        val pivotY = panelTop + panelH * 0.76f
        val radius = panelH * 0.48f
        val angleDeg = -148.0 + needlePos * 116.0 // -148° (left green) to -32° (right red)
        val rad = Math.toRadians(angleDeg)
        val tipX = pivotX + (cos(rad) * radius).toFloat()
        val tipY = pivotY + (sin(rad) * radius).toFloat()

        shapePaint.color = when {
            needlePos <= 0.49f -> ui.recovery
            needlePos <= 0.78f -> ui.amber
            else -> ui.alert
        }
        shapePaint.strokeWidth = ui.dp(3).toFloat()
        canvas.drawLine(pivotX, pivotY, tipX, tipY, shapePaint)
        shapePaint.color = ui.paper
        canvas.drawCircle(pivotX, pivotY, ui.dp(4).toFloat(), shapePaint)

        // 3 Breaker Switches underneath the gauge
        val swH = ui.dp(48).toFloat()
        val swW = swH * (24f / 32f)
        val swTop = panelTop + panelH + ui.dp(10)
        for (i in 0 until 3) {
            val sx = w * (0.30f + i * 0.20f) - swW / 2f
            val frame = if (switchesPulled[i]) 1 else 0
            drawSpriteFrame(canvas, "runtime/minigames/mg_dam_switch_24x32.png", frame, 2, sx, swTop, swW, swH)
        }
    }

    private fun drawGarageCook(canvas: Canvas, w: Float, h: Float) {
        val potFrame = ((elapsedSec * 5f).toInt()) % 2
        val potSz = ui.dp(92).toFloat()
        val potLeft = (w - potSz) / 2f
        val potTop = ui.dp(6).toFloat()
        drawSpriteFrame(canvas, "runtime/minigames/mg_cook_pot_64.png", potFrame, 2, potLeft, potTop, potSz, potSz)

        val flameFrame = when {
            heatLevel < 0.42f -> 0
            heatLevel <= 0.72f -> 1
            else -> 2
        }
        val flSz = ui.dp(42).toFloat()
        drawSpriteFrame(canvas, "runtime/minigames/mg_cook_flame_32.png", flameFrame, 3, (w - flSz) / 2f, potTop + potSz - ui.dp(14), flSz, flSz)

        // Simmer heat gauge bar (ideal golden zone = 0.42..0.72)
        drawTimingBar(canvas, w, h * 0.76f, 0.57f, 0.15f, heatLevel, ui.amber)
    }

    private fun drawCoastalClamDig(canvas: Canvas, w: Float, h: Float) {
        // Coastal shoreline tint backdrop
        shapePaint.color = Color.parseColor("#1D3340")
        canvas.drawRect(0f, 0f, w, h, shapePaint)

        // Top 7-second timer bar
        val pad = ui.dp(14).toFloat()
        val barW = w - pad * 2f
        shapePaint.color = Color.parseColor("#243544")
        canvas.drawRoundRect(pad, ui.dp(8).toFloat(), pad + barW, ui.dp(16).toFloat(), ui.dp(4).toFloat(), ui.dp(4).toFloat(), shapePaint)
        shapePaint.color = if (clamTimeLeft < 1.8f) ui.alert else ui.amber
        canvas.drawRoundRect(pad, ui.dp(8).toFloat(), pad + barW * (clamTimeLeft / 7.0f).coerceIn(0f, 1f), ui.dp(16).toFloat(), ui.dp(4).toFloat(), ui.dp(4).toFloat(), shapePaint)

        // Centered 3x3 pixel sand tile grid
        val gridSize = minOf(w - ui.dp(24), h - ui.dp(28))
        val left = (w - gridSize) / 2f
        val top = ui.dp(22).toFloat()
        sandGridRect.set(left, top, left + gridSize, top + gridSize)
        val cell = gridSize / 3f
        val padCell = ui.dp(3).toFloat()

        for (i in 0 until 9) {
            val r = i / 3
            val c = i % 3
            val tileL = left + c * cell + padCell
            val tileT = top + r * cell + padCell
            val tileSz = cell - padCell * 2f

            // Always render base sand tile first (overlays have transparent edges!)
            drawFullSprite(canvas, "runtime/minigames/mg_sand_tile_48.png", tileL, tileT, tileSz, tileSz)

            when (sandKinds[i]) {
                SandKind.EMPTY -> Unit
                SandKind.BUBBLE -> {
                    val bob = sin(elapsedSec * 7f + i) * ui.dp(1)
                    drawFullSprite(canvas, "runtime/minigames/mg_sand_bubble_48.png", tileL, tileT + bob, tileSz, tileSz)
                }
                SandKind.PEARL -> {
                    shapePaint.color = Color.parseColor("#55FFCA58")
                    canvas.drawCircle(tileL + tileSz / 2f, tileT + tileSz / 2f, tileSz * 0.44f, shapePaint)
                    drawFullSprite(canvas, "runtime/minigames/mg_sand_pearl_glint_48.png", tileL, tileT, tileSz, tileSz)
                }
                SandKind.CRAB -> {
                    shapePaint.color = Color.parseColor("#44E06B58")
                    canvas.drawCircle(tileL + tileSz / 2f, tileT + tileSz / 2f, tileSz * 0.44f, shapePaint)
                    drawFullSprite(canvas, "runtime/minigames/mg_sand_crab_pinch_48.png", tileL, tileT, tileSz, tileSz)
                }
            }
        }

        // Rake feedback cursor on tap (or corner badge when carrying Clam Rake)
        if (rakeAnimTimer > 0f) {
            val rSz = ui.dp(36).toFloat()
            val swingDeg = -28f * (rakeAnimTimer / 0.28f)
            canvas.save()
            canvas.translate(rakeX, rakeY)
            canvas.rotate(swingDeg)
            // Align clam_rake_tip (26,5 in 32x32) near tapped cell
            drawFullSprite(canvas, "runtime/minigames/mg_clam_rake_32.png", -rSz * (26f / 32f), -rSz * (5f / 32f), rSz, rSz)
            canvas.restore()
        } else if (hasClamRake) {
            val badgeSz = ui.dp(24).toFloat()
            drawFullSprite(canvas, "runtime/minigames/mg_clam_rake_32.png", w - badgeSz - ui.dp(8), h - badgeSz - ui.dp(6), badgeSz, badgeSz)
        }
    }

    private fun drawShipwreckSalvage(canvas: Canvas, w: Float, h: Float) {
        val layout = assets.wave2Layout
        val panelW = minOf(w - ui.dp(24), ui.dp(226).toFloat())
        val panelH = panelW * (72f / 128f)
        val scale = panelW / 128f
        val panelLeft = (w - panelW) / 2f
        val panelTop = ui.dp(22).toFloat()

        // Top wave danger banner
        textPaint.textSize = ui.dp(12).toFloat()
        textPaint.color = when {
            wreckWaveFrame >= 2 -> ui.alert
            wreckWaveFrame == 1 -> ui.amber
            else -> ui.recovery
        }
        val waveMsg = when {
            wreckWaveFrame >= 2 -> L10n.t("⚠ WAVE CRASHING — WAIT!", "⚠ OMBAK BESAR — TUNGGU!")
            wreckWaveFrame == 1 -> L10n.t("▲ Wave rising...", "▲ Ombak naik...")
            else -> L10n.t("● Tide low — Turn bolt!", "● Ombak tenang — Putar baut!")
        }
        canvas.drawText(waveMsg, w / 2f, ui.dp(15).toFloat(), textPaint)

        // Hull plate background (128x72)
        drawFullSprite(canvas, "runtime/minigames/mg_wreck_panel_128x72.png", panelLeft, panelTop, panelW, panelH)

        // 3 Brass bolts positioned via assets.wave2Layout.wreckBoltCenters
        val boltSz = 24f * scale
        for (i in 0 until minOf(3, layout.wreckBoltCenters.size)) {
            val c = layout.wreckBoltCenters[i]
            val bx = panelLeft + c.x * scale
            val by = panelTop + c.y * scale
            if (i == wreckBoltIdx && !finished) {
                shapePaint.style = Paint.Style.STROKE
                shapePaint.strokeWidth = ui.dp(2).toFloat()
                shapePaint.color = if (wreckWaveFrame >= 2) ui.alert else ui.amber
                canvas.drawCircle(bx, by, boltSz * 0.62f, shapePaint)
                shapePaint.style = Paint.Style.FILL
            }
            canvas.save()
            canvas.translate(bx, by)
            canvas.rotate(wreckBoltAngle[i])
            if (wreckBoltDone[i]) {
                pixelPaint.alpha = if (wreckBoltClean[i]) 120 else 170
            }
            drawFullSprite(canvas, "runtime/minigames/mg_wreck_bolt_24.png", -boltSz / 2f, -boltSz / 2f, boltSz, boltSz)
            pixelPaint.alpha = 255
            canvas.restore()

            if (wreckBoltDone[i]) {
                shapePaint.color = if (wreckBoltClean[i]) ui.recovery else ui.alert
                canvas.drawCircle(bx, by - boltSz * 0.56f, ui.dp(4).toFloat(), shapePaint)
            }
        }

        // Wrench indicator docked on active bolt
        if (wreckBoltIdx in 0 until layout.wreckBoltCenters.size) {
            val ac = layout.wreckBoltCenters[wreckBoltIdx]
            val ax = panelLeft + ac.x * scale
            val ay = panelTop + ac.y * scale
            val wSz = 32f * scale
            val turnDeg = if (swingTimer > 0f) -36f else 0f
            canvas.save()
            canvas.translate(ax, ay)
            canvas.rotate(turnDeg)
            // Align wrench jaw (6,6 in 32x32) onto bolt center
            drawFullSprite(canvas, "runtime/minigames/mg_salvage_wrench_32.png", -wSz * (6f / 32f), -wSz * (6f / 32f), wSz, wSz)
            canvas.restore()
        }

        // 4-frame rising wave hazard overlay sliced via assets.wave2Layout.wreckWaveFrames
        val waveBmp = assets.getBitmap("runtime/minigames/mg_wave_splash_4f.png")
        val waveRect = if (layout.wreckWaveFrames.isNotEmpty()) {
            layout.wreckWaveFrames[wreckWaveFrame.coerceIn(0, layout.wreckWaveFrames.lastIndex)]
        } else {
            null
        }
        if (waveBmp != null && waveRect != null) {
            srcRect.set(waveRect)
            dstRect.set(panelLeft, panelTop, panelLeft + panelW, panelTop + panelH)
            canvas.drawBitmap(waveBmp, srcRect, dstRect, pixelPaint)
        }

        if (wreckSplashFlash > 0f) {
            shapePaint.color = Color.argb(((wreckSplashFlash / 0.35f) * 110f).toInt().coerceIn(0, 110), 224, 107, 88)
            canvas.drawRect(panelLeft, panelTop, panelLeft + panelW, panelTop + panelH, shapePaint)
        }

        // Sweet-spot timing bar below hull panel
        val barTop = (panelTop + panelH + ui.dp(22)).coerceAtMost(h - ui.dp(28))
        drawTimingBar(
            canvas = canvas,
            w = w,
            barTop = barTop,
            center = sweetCenter,
            halfW = wreckSweetHalf,
            cursor = cursorPos,
            zoneColor = if (wreckWaveFrame >= 2) ui.alert else ui.recovery
        )
    }

    private fun drawDeepSeaFishing(canvas: Canvas, w: Float, h: Float) {
        val colH = h - ui.dp(20)
        val colW = colH * (64f / 160f)
        val colLeft = w * 0.28f - colW / 2f
        val colTop = ui.dp(10).toFloat()

        // Authentic ocean water column sprite
        drawFullSprite(canvas, "runtime/minigames/mg_ocean_water_bg_64x160.png", colLeft, colTop, colW, colH)

        // Catch tension zone
        val halfZ = fishZoneHeight / 2f
        val zTop = colTop + (bobberY - halfZ).coerceIn(0f, 1f) * colH
        val zBot = colTop + (bobberY + halfZ).coerceIn(0f, 1f) * colH
        val overlapping = abs(fishY - bobberY) <= halfZ + 0.03f
        shapePaint.color = if (overlapping) Color.parseColor("#9994DEAC") else Color.parseColor("#556EB5FF")
        canvas.drawRoundRect(colLeft + ui.dp(3), zTop, colLeft + colW - ui.dp(3), zBot, ui.dp(4).toFloat(), ui.dp(4).toFloat(), shapePaint)
        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeWidth = ui.dp(2).toFloat()
        shapePaint.color = if (overlapping) ui.recovery else ui.amber
        canvas.drawRoundRect(colLeft + ui.dp(3), zTop, colLeft + colW - ui.dp(3), zBot, ui.dp(4).toFloat(), ui.dp(4).toFloat(), shapePaint)
        shapePaint.style = Paint.Style.FILL

        // Ocean bobber sprite beside catch zone
        val bobSz = ui.dp(24).toFloat()
        drawFullSprite(canvas, "runtime/minigames/mg_ocean_bobber_24.png", colLeft + colW + ui.dp(6), (zTop + zBot) / 2f - bobSz / 2f, bobSz, bobSz)

        // Ocean fish sprite (24x24 single frame with lively ocean swim tilt & rarity aura)
        val fishSz = ui.dp(34).toFloat()
        val fy = colTop + fishY * colH - fishSz / 2f
        val fishCx = colLeft + colW / 2f
        val fishCy = fy + fishSz / 2f
        val auraColor = when (fishSpecies) {
            ItemId.PACIFIC_HALIBUT -> Color.parseColor("#66FFCA58")
            ItemId.PACIFIC_SALMON -> Color.parseColor("#666EB5FF")
            else -> Color.parseColor("#4494DEAC")
        }
        shapePaint.color = auraColor
        canvas.drawCircle(fishCx, fishCy, fishSz * 0.52f, shapePaint)
        val tiltSpeed = if (fishSpecies == ItemId.PACIFIC_HALIBUT) 11f else 8f
        canvas.save()
        canvas.rotate(sin(elapsedSec * tiltSpeed) * 9f, fishCx, fishCy)
        drawFullSprite(canvas, "runtime/minigames/mg_ocean_fish_24.png", colLeft + (colW - fishSz) / 2f, fy, fishSz, fishSz)
        canvas.restore()

        // Right-side Catch Progress Bar
        val progLeft = w * 0.68f
        val progW = ui.dp(22).toFloat()
        shapePaint.color = Color.parseColor("#243544")
        canvas.drawRoundRect(progLeft, colTop, progLeft + progW, colTop + colH, ui.dp(6).toFloat(), ui.dp(6).toFloat(), shapePaint)
        val fillH = colH * catchProgress.coerceIn(0f, 1f)
        shapePaint.color = if (catchProgress >= 0.7f) ui.recovery else ui.amber
        canvas.drawRoundRect(progLeft + ui.dp(2), colTop + colH - fillH, progLeft + progW - ui.dp(2), colTop + colH - ui.dp(2), ui.dp(4).toFloat(), ui.dp(4).toFloat(), shapePaint)

        textPaint.color = ui.paper
        textPaint.textSize = ui.dp(11).toFloat()
        canvas.drawText(L10n.itemShortTag(fishSpecies), progLeft + progW / 2f, colTop + colH - ui.dp(6), textPaint)
    }

    private fun drawFullSprite(canvas: Canvas, assetPath: String, left: Float, top: Float, w: Float, h: Float) {
        val bmp: Bitmap = assets.getBitmap(assetPath) ?: return
        srcRect.set(0, 0, bmp.width, bmp.height)
        dstRect.set(left, top, left + w, top + h)
        canvas.drawBitmap(bmp, srcRect, dstRect, pixelPaint)
    }

    private fun drawSpriteFrame(
        canvas: Canvas,
        assetPath: String,
        frameIndex: Int,
        totalFrames: Int,
        left: Float,
        top: Float,
        w: Float,
        h: Float
    ) {
        val bmp: Bitmap = assets.getBitmap(assetPath) ?: return
        val fw = bmp.width / totalFrames
        val f = frameIndex.coerceIn(0, totalFrames - 1)
        srcRect.set(f * fw, 0, (f + 1) * fw, bmp.height)
        dstRect.set(left, top, left + w, top + h)
        canvas.drawBitmap(bmp, srcRect, dstRect, pixelPaint)
    }
}
