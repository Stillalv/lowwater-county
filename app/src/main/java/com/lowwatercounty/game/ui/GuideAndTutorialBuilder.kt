package com.lowwatercounty.game.ui

import android.content.Context
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.lowwatercounty.game.sim.AppLang
import com.lowwatercounty.game.sim.CraftToolRecipe
import com.lowwatercounty.game.sim.GameClock
import com.lowwatercounty.game.sim.GameRules
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.L10n
import com.lowwatercounty.game.sim.LocationId
import com.lowwatercounty.game.sim.NpcId
import com.lowwatercounty.game.sim.ObjectiveStatus
import com.lowwatercounty.game.sim.ObjectiveTracker
import com.lowwatercounty.game.sim.PromiseStatus
import com.lowwatercounty.game.sim.SkillId

object GuideAndTutorialBuilder {

    fun buildTutorialModal(
        context: Context,
        ui: UiKit,
        stepIndex: Int,
        onStepChange: (Int) -> Unit,
        onLanguageToggle: (AppLang) -> Unit,
        onFinish: () -> Unit
    ): View {
        val pages = ObjectiveTracker.tutorialPages()
        val idx = stepIndex.coerceIn(0, pages.lastIndex)
        val page = pages[idx]
        val isFirst = idx == 0
        val isLast = idx == pages.lastIndex

        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL

            val topRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(6) }
                addView(ui.pillBadge("${L10n.t("Tutorial", "Panduan")} · ${page.stepNumber}/${page.totalSteps}", ui.deepSlot, ui.amber, ui.amber))
                addView(View(context).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                // Instant ID/EN toggle right inside Tutorial!
                addView(TextView(context).apply {
                    text = if (L10n.isId()) "ID | EN" else "EN | ID"
                    gravity = Gravity.CENTER
                    setTextColor(ui.amber)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    ui.applyFont(this, bold = true)
                    background = ui.rippleBox(ui.deepSlot, ui.borderDim, radiusDp = 6, strokeWidthDp = 1)
                    setPadding(ui.dp(8), ui.dp(5), ui.dp(8), ui.dp(5))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        marginEnd = ui.dp(6)
                    }
                    setOnClickListener {
                        ui.haptic(it)
                        val nextLang = if (L10n.isId()) AppLang.EN else AppLang.ID
                        onLanguageToggle(nextLang)
                    }
                })
                addView(TextView(context).apply {
                    text = L10n.t("Skip ×", "Lewati ×")
                    gravity = Gravity.CENTER
                    setTextColor(ui.recovery)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    ui.applyFont(this, bold = true)
                    minHeight = ui.dp(34)
                    minWidth = ui.dp(52)
                    setPadding(ui.dp(6), ui.dp(5), ui.dp(4), ui.dp(5))
                    setOnClickListener {
                        ui.haptic(it)
                        onFinish()
                    }
                })
            }
            addView(topRow)

            addView(ui.progressBar((idx + 1).toFloat() / pages.size.toFloat(), ui.amber, heightDp = 5))
            addView(ui.spacer(8))

            val heroRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(8) }
                addView(ui.pixelIcon(page.iconAsset, 34).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(10)
                })
                addView(ui.titleText(page.title, ui.paper, sizeSp = 16.5f))
            }
            addView(heroRow)

            addView(ui.bodyText(page.body, ui.paper, sizeSp = 14f))

            addView(ui.subCard(ui.deepSlot, ui.recovery, paddingH = 10, paddingV = 7, bottomMarginDp = 10).apply {
                addView(ui.iconTextRow("runtime/ui/ic_hint_bulb_24.png", L10n.t("TIP", "TIPS"), ui.amber, bold = true))
                addView(ui.smallText(page.tip, ui.recovery))
            })

            val leftBtn = if (!isFirst) {
                ui.secondaryButton(L10n.t("← Back", "← Kembali"), compact = true) { onStepChange(idx - 1) }
            } else {
                ui.secondaryButton(L10n.t("Skip", "Lewati"), compact = true) { onFinish() }
            }
            val rightBtn = if (!isLast) {
                ui.primaryButton(L10n.t("Next →", "Lanjut →"), compact = true) { onStepChange(idx + 1) }
            } else {
                ui.primaryButton(L10n.t("Start Playing!", "Mulai Main!"), compact = true) { onFinish() }
            }
            addView(ui.twoColumnRow(leftBtn, rightBtn, 0))
        }
    }

    fun buildQuickHintModal(
        context: Context,
        ui: UiKit,
        state: GameState,
        pinnedGoalId: String?,
        selectedRefIdx: Int,
        selectedDropLoc: LocationId?,
        onSelectRefIdx: (Int) -> Unit,
        onSelectDropLoc: (LocationId) -> Unit,
        onJumpToLocation: (LocationId) -> Unit,
        onOpenObjectivesTab: () -> Unit,
        onOpenSkillsTab: () -> Unit,
        onReplayTutorial: () -> Unit,
        onClose: () -> Unit
    ): View {
        val hint = ObjectiveTracker.contextualHint(state)
        val goal = ObjectiveTracker.currentObjective(state, pinnedGoalId)
        val (doneCnt, totalCnt) = ObjectiveTracker.completedCount(state)
        val refs = ObjectiveTracker.quickReferenceGuides()
        val safeRef = selectedRefIdx.coerceIn(0, refs.size) // 0 = Per-Map Drop Rates, 1..4 = Reference Guides
        val activeDropLoc = selectedDropLoc ?: state.location

        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL

            val topRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(6) }
                addView(ui.pixelIcon("runtime/ui/ic_hint_bulb_24.png", 20).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(6)
                })
                addView(TextView(context).apply {
                    text = L10n.t("Guide & Drop Rates", "Buku Panduan & Drop")
                    setTextColor(ui.amber)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f)
                    ui.applyFont(this, display = true)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                addView(ui.pillBadge("${L10n.t("Goals", "Misi")} $doneCnt/$totalCnt", ui.deepSlot, ui.recovery, ui.borderDim))
            }
            addView(topRow)

            addView(ui.subCard(ui.deepSlot, if (hint.isUrgent) ui.alert else ui.amber, paddingH = 10, paddingV = 7, bottomMarginDp = 6).apply {
                addView(ui.smallText(if (hint.isUrgent) L10n.t("⚠ URGENT", "⚠ PENTING") else L10n.t("NEXT STEP", "LANGKAH BERIKUT"), if (hint.isUrgent) ui.alert else ui.amber, bold = true))
                addView(ui.titleText(hint.title, ui.paper, sizeSp = 14.5f))
                addView(ui.smallText(hint.body, ui.paper))
                addView(ui.smallText("▶ ${hint.actionCue}", ui.recovery, bold = true))

                val target = hint.targetLocation
                if (target != null && target != state.location) {
                    addView(ui.primaryButton(L10n.t("Go to ${L10n.shortLocName(target)} on Map ›", "Lihat ${L10n.shortLocName(target)} di Peta ›"), compact = true) {
                        onJumpToLocation(target)
                    })
                } else if (target == null && state.cp > 0) {
                    addView(ui.primaryButton(L10n.t("Spend ${state.cp} CP in Skills ›", "Pakai ${state.cp} CP di Skill ›"), compact = true) {
                        onOpenSkillsTab()
                    })
                }
            })

            addView(ui.subCard(ui.cardDark, ui.borderDim, paddingH = 9, paddingV = 6, bottomMarginDp = 6).apply {
                addView(ui.iconTextRow("runtime/ui/ic_objective_24.png", goal.title, ui.amber, bold = true))
                addView(ui.smallText(goal.progressText, ui.recovery))
            })

            addView(
                ui.segmentedTabs(
                    labels = listOf(
                        L10n.t("Drops", "Drop"),
                        L10n.t("Events", "Event"),
                        L10n.t("NPCs", "Warga"),
                        L10n.t("Pack", "Tas"),
                        L10n.t("Food", "Masak")
                    ),
                    selectedIndex = safeRef
                ) { onSelectRefIdx(it) }
            )

            if (safeRef == 0) {
                // Interactive Per-Map Drop Rate Guide (6 Maps with sprites, rarity, sell price & exact odds!)
                addView(ui.subCard(ui.deepSlot, ui.borderDim, paddingH = 9, paddingV = 8, bottomMarginDp = 6).apply {
                    addView(ui.smallText(
                        L10n.t(
                            "Drop Rates by Map · 1 cast = 1 fish · ★ = PERFECT minigame",
                            "Peluang Drop per Map · 1 kail = 1 ikan · ★ = Minigame PERFECT"
                        ),
                        ui.amber,
                        bold = true
                    ))

                    val mapOrder = listOf(
                        LocationId.RAIL_YARD,
                        LocationId.WOODS,
                        LocationId.QUARRY,
                        LocationId.DAM,
                        LocationId.GARAGE,
                        LocationId.MARKET,
                        LocationId.TOWN_HALL,
                        LocationId.HARBOR_LOUNGE,
                        LocationId.TIDEWATER_WHARF,
                        LocationId.SALTMARSH_FLATS,
                        LocationId.BARNACLE_COVE,
                        LocationId.CAPE_BEACON
                    )
                    val mapScroll = HorizontalScrollView(context).apply {
                        isHorizontalScrollBarEnabled = false
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = ui.dp(7) }
                    }
                    val mapRow = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }
                    for (loc in mapOrder) {
                        val active = loc == activeDropLoc
                        mapRow.addView(TextView(context).apply {
                            text = L10n.shortLocName(loc)
                            gravity = Gravity.CENTER
                            setTextColor(if (active) ui.riverInk else ui.paper)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                            ui.applyFont(this, bold = true)
                            maxLines = 1
                            minHeight = ui.dp(30)
                            background = ui.pixelPillDrawable(
                                if (active) UiKit.PillStyle.AMBER else UiKit.PillStyle.DARK,
                                withRipple = true
                            )
                            setPadding(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(4))
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply { marginEnd = ui.dp(5) }
                            setOnClickListener {
                                ui.haptic(it)
                                onSelectDropLoc(loc)
                            }
                        })
                    }
                    mapScroll.addView(mapRow)
                    addView(mapScroll)

                    val entries = GameRules.dropTableForLocation(activeDropLoc)
                    for ((idx, entry) in entries.withIndex()) {
                        val item = entry.item
                        val rCol = ui.rarityColor(item.rarity)
                        val rowCard = LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            background = ui.roundedBox(ui.cardDark, if (item.rarity.ordinal >= 2) rCol else ui.borderDim, radiusDp = 6, strokeWidthDp = 1)
                            setPadding(ui.dp(7), ui.dp(6), ui.dp(8), ui.dp(6))
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply { if (idx < entries.lastIndex) bottomMargin = ui.dp(5) }

                            addView(ui.pixelIcon(item.iconAsset, 24).apply {
                                (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(8)
                            })
                            addView(LinearLayout(context).apply {
                                orientation = LinearLayout.VERTICAL
                                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

                                val line1 = LinearLayout(context).apply {
                                    orientation = LinearLayout.HORIZONTAL
                                    gravity = Gravity.CENTER_VERTICAL
                                    layoutParams = LinearLayout.LayoutParams(
                                        LinearLayout.LayoutParams.MATCH_PARENT,
                                        LinearLayout.LayoutParams.WRAP_CONTENT
                                    )
                                    addView(TextView(context).apply {
                                        text = L10n.itemName(item)
                                        setTextColor(ui.paper)
                                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                                        ui.applyFont(this, bold = true)
                                        maxLines = 1
                                        ellipsize = TextUtils.TruncateAt.END
                                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                                            marginEnd = ui.dp(4)
                                        }
                                    })
                                    addView(ui.pixelIcon(ui.rarityEmblemAsset(item.rarity), 12).apply {
                                        (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(3)
                                    })
                                    addView(TextView(context).apply {
                                        text = L10n.rarityLabel(item.rarity)
                                        setTextColor(rCol)
                                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                                        ui.applyFont(this, bold = true)
                                        maxLines = 1
                                        layoutParams = LinearLayout.LayoutParams(
                                            LinearLayout.LayoutParams.WRAP_CONTENT,
                                            LinearLayout.LayoutParams.WRAP_CONTENT
                                        ).apply { marginEnd = ui.dp(6) }
                                    })
                                    item.sellPrice?.let { price ->
                                        addView(TextView(context).apply {
                                            text = "$$price"
                                            setTextColor(ui.amber)
                                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                                            ui.applyFont(this, bold = true)
                                            maxLines = 1
                                        })
                                    }
                                }
                                addView(line1)

                                addView(TextView(context).apply {
                                    val act = L10n.t(entry.activityEn, entry.activityId)
                                    val rate = L10n.t(entry.rateEn, entry.rateId)
                                    text = "$act · $rate"
                                    setTextColor(ui.recovery)
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                                    ui.applyFont(this, bold = false)
                                    setPadding(0, ui.dp(2), 0, 0)
                                })
                            })
                        }
                        addView(rowCard)
                    }
                })
            } else {
                val (refTitle, refBody) = refs[safeRef - 1]
                addView(ui.subCard(ui.deepSlot, ui.borderDim, paddingH = 9, paddingV = 7, bottomMarginDp = 6).apply {
                    addView(ui.smallText(refTitle, ui.amber, bold = true))
                    addView(ui.smallText(refBody, ui.paper))
                })
            }

            addView(
                ui.twoColumnRow(
                    ui.secondaryButton(L10n.t("All Missions", "Semua Misi"), compact = true) { onOpenObjectivesTab() },
                    ui.secondaryButton(L10n.t("Replay Tutorial", "Ulang Panduan"), compact = true) { onReplayTutorial() },
                    bottomMarginDp = 5
                )
            )
            addView(ui.primaryButton(L10n.t("Got It", "Mengerti"), compact = true) { onClose() })
        }
    }

    /**
     * Missions & Hero Tab — 3 crisp static sub-tabs:
     * 0 = Missions & Chapter Goals, 1 = Skills & Crafted Gear, 2 = Residents & Journal
     */
    fun buildHeroTab(
        context: Context,
        ui: UiKit,
        state: GameState,
        subTab: Int,
        pinnedGoalId: String?,
        onTogglePinGoal: (String) -> Unit,
        onSelectSubTab: (Int) -> Unit,
        onSpendPoint: (SkillId) -> Unit,
        onJumpToLocation: (LocationId) -> Unit,
        onReplayTutorial: () -> Unit
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // Compact Player Profile Header with authentic portrait_player_96x112.png
        val (doneCnt, totalCnt) = ObjectiveTracker.completedCount(state)
        root.addView(ui.panel(paddingH = 9, paddingV = 7, bottomMarginDp = 5).apply {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(ui.portraitImage("runtime/portraits/portrait_player_96x112.png", 44, 52, "Player"))
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    addView(ui.bodyText(
                        L10n.t("Level ${state.level}/${GameState.MAX_LEVEL} · ${state.xp} XP · ${state.cp} CP", "Level ${state.level}/${GameState.MAX_LEVEL} · ${state.xp} XP · ${state.cp} CP"),
                        ui.amber,
                        bold = true,
                        sizeSp = 13.5f
                    ))
                    val civicSuffix = if (GameRules.isTrestleOpen(state)) {
                        L10n.t(" · Civic Lv.${state.civicRank}", " · Sipil Lv.${state.civicRank}")
                    } else {
                        ""
                    }
                    addView(ui.smallText(
                        L10n.t(
                            "Goals $doneCnt/$totalCnt · Gear ${GameRules.ownedToolCount(state)}/5 · Cash $${state.cash}$civicSuffix",
                            "Misi $doneCnt/$totalCnt · Alat ${GameRules.ownedToolCount(state)}/5 · Uang $${state.cash}$civicSuffix"
                        ),
                        ui.recovery
                    ))
                })
            }
            addView(row)
        })

        val skillsLabel = if (state.cp > 0) "${L10n.t("Skills", "Skill")} (${state.cp}!)" else L10n.t("Skills", "Skill")
        root.addView(
            ui.segmentedTabs(
                labels = listOf(
                    L10n.t("Missions", "Misi"),
                    skillsLabel,
                    L10n.t("Folks & Log", "Warga")
                ),
                selectedIndex = subTab.coerceIn(0, 2)
            ) { onSelectSubTab(it) }
        )

        when (subTab) {
            0 -> buildMissionsSubTab(context, ui, state, pinnedGoalId, onTogglePinGoal, onJumpToLocation, onReplayTutorial, root)
            1 -> buildSkillsAndGearSubTab(context, ui, state, onSpendPoint, root)
            else -> buildResidentsSubTab(context, ui, state, onJumpToLocation, root)
        }

        return root
    }

    private fun buildMissionsSubTab(
        context: Context,
        ui: UiKit,
        state: GameState,
        pinnedGoalId: String?,
        onTogglePinGoal: (String) -> Unit,
        onJumpToLocation: (LocationId) -> Unit,
        onReplayTutorial: () -> Unit,
        root: LinearLayout
    ) {
        // 1. Active NPC Promises & Missions right on top so players NEVER get confused about NPC missions!
        val activeNpcPromises = state.activePromises.filter { it.status == PromiseStatus.ACTIVE }
        val dailyJob = GameRules.dailyJobForDay(state.worldSeed, state.day)
        val jobDone = state.dailyJobCompletedDay == state.day

        root.addView(ui.panel(paddingH = 9, paddingV = 7, bottomMarginDp = 5).apply {
            addView(ui.iconTextRow("runtime/ui/ic_quest_new_24.png", L10n.t("NPC Missions & Daily Job", "Misi NPC & Kontrak Harian"), ui.amber, bold = true))

            // Daily Market Job summary
            val haveJobQty = state.pack[dailyJob.item] ?: 0
            val jobTitle = if (L10n.isId()) dailyJob.titleId else dailyJob.titleEn
            val jobStatus = if (jobDone) L10n.t("Done today!", "Selesai hari ini!") else "$haveJobQty/${dailyJob.qty} → $${dailyJob.cashReward} (Market)"
            addView(ui.subCard(ui.deepSlot, if (!jobDone && haveJobQty >= dailyJob.qty) ui.recovery else ui.borderDim, paddingH = 8, paddingV = 6, bottomMarginDp = 5).apply {
                addView(ui.iconTextRow(dailyJob.item.iconAsset, "${L10n.t("Daily Job", "Kontrak")}: $jobTitle", ui.paper, bold = true))
                addView(ui.smallText(jobStatus, if (jobDone) ui.recovery else ui.amber))
            })

            // Active NPC promises
            if (activeNpcPromises.isEmpty()) {
                addView(ui.smallText(L10n.t("No timed NPC promises active. Watch [!] badges on residents!", "Belum ada janji NPC aktif. Cek tanda [!] di wajah warga!"), ui.recovery))
            } else {
                for (p in activeNpcPromises) {
                    addView(ui.subCard(ui.deepSlot, ui.amber, paddingH = 8, paddingV = 6, bottomMarginDp = 4).apply {
                        addView(ui.smallText("${p.npcId.displayName}: ${p.title}", ui.amber, bold = true))
                        addView(ui.smallText("${p.terms} (${GameClock.formatDayTime(p.deadlineDay, p.deadlineMinute)})", ui.paper))
                    })
                }
            }
        })

        // 2. Open-World Valley Projects (player can pin ANY project to track on the top bar!)
        val all = ObjectiveTracker.milestones(state)
        val activeGoals = all.filter { it.status == ObjectiveStatus.ACTIVE }
        val doneGoals = all.filter { it.status == ObjectiveStatus.COMPLETED }

        root.addView(ui.panel(paddingH = 9, paddingV = 7, bottomMarginDp = 5).apply {
            addView(ui.iconTextRow("runtime/ui/ic_objective_24.png", L10n.t("Open-World Valley Projects (${activeGoals.size})", "Proyek Bebas Lembah (${activeGoals.size})"), ui.amber, bold = true))
            addView(ui.smallText(L10n.t("Tackle in any order — tap Pin to track your chosen project on the top bar.", "Kerjakan urutan bebas — ketuk Pin untuk memantau target pilihanmu di bar atas."), ui.moss))

            for (step in activeGoals) {
                val isPinned = pinnedGoalId == step.id
                addView(ui.subCard(ui.cardDark, if (isPinned) ui.amber else ui.borderDim, paddingH = 8, paddingV = 6, bottomMarginDp = 4).apply {
                    val top = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        addView(TextView(context).apply {
                            text = if (isPinned) "★ ${step.title}" else "• ${step.title}"
                            setTextColor(if (isPinned) ui.amber else ui.paper)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                            ui.applyFont(this, bold = true)
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                                marginEnd = ui.dp(4)
                            }
                        })
                        addView(LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            isClickable = true
                            isFocusable = true
                            background = ui.rippleBox(if (isPinned) ui.recovery else ui.deepSlot, if (isPinned) ui.recovery else ui.borderDim, radiusDp = 5, strokeWidthDp = 1)
                            setPadding(ui.dp(6), ui.dp(3), ui.dp(7), ui.dp(3))
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                                marginEnd = ui.dp(4)
                            }
                            addView(ui.pixelIcon("runtime/ui/ic_pin_24.png", 13).apply {
                                (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(3)
                            })
                            addView(TextView(context).apply {
                                text = if (isPinned) L10n.t("Pinned", "Dipantau") else "Pin"
                                setTextColor(if (isPinned) ui.riverInk else ui.recovery)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                                ui.applyFont(this, bold = true)
                            })
                            setOnClickListener {
                                ui.haptic(it)
                                onTogglePinGoal(step.id)
                            }
                        })
                        if (step.locationHint != null && step.locationHint != state.location) {
                            addView(TextView(context).apply {
                                text = "${L10n.shortLocName(step.locationHint)} ›"
                                setTextColor(ui.riverInk)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                                ui.applyFont(this, bold = true)
                                background = ui.rippleBox(ui.amber, ui.amber, radiusDp = 5, strokeWidthDp = 1)
                                setPadding(ui.dp(6), ui.dp(3), ui.dp(6), ui.dp(3))
                                setOnClickListener {
                                    ui.haptic(it)
                                    onJumpToLocation(step.locationHint)
                                }
                            })
                        }
                    }
                    addView(top)
                    addView(ui.smallText(step.progressText, ui.recovery))
                })
            }

            if (doneGoals.isNotEmpty()) {
                addView(ui.smallText(
                    "${L10n.t("Completed", "Selesai")} (${doneGoals.size}): " + doneGoals.joinToString(" · ") { it.title },
                    ui.moss
                ))
            }
            addView(ui.secondaryButton(L10n.t("Replay Tutorial", "Ulang Panduan"), compact = true) { onReplayTutorial() })
        })
    }

    private fun buildSkillsAndGearSubTab(
        context: Context,
        ui: UiKit,
        state: GameState,
        onSpendPoint: (SkillId) -> Unit,
        root: LinearLayout
    ) {
        // Skills
        root.addView(ui.panel(paddingH = 9, paddingV = 7, bottomMarginDp = 5).apply {
            addView(ui.sectionHeader(L10n.t("Skills (1 CP per rank, max ${GameState.MAX_SKILL_RANK})", "Skill (1 CP per rank, maks ${GameState.MAX_SKILL_RANK})")))
            for (skill in SkillId.entries) {
                val rank = state.skills[skill] ?: 1
                addView(ui.subCard(ui.cardDark, ui.borderDim, paddingH = 8, paddingV = 6, bottomMarginDp = 5).apply {
                    addView(ui.iconTextRow(skill.iconAsset, "${skill.displayName} — Rank $rank / ${GameState.MAX_SKILL_RANK}", ui.paper, bold = true))
                    if (rank < GameState.MAX_SKILL_RANK) {
                        val nextRank = rank + 1
                        val preview = skillNextPreview(skill, nextRank)
                        addView(ui.smallText(preview, ui.recovery))
                        val canSpend = state.cp > 0
                        val btn = if (canSpend) {
                            ui.primaryButton(L10n.t("Spend 1 CP → Rank $nextRank", "Pakai 1 CP → Rank $nextRank"), compact = true) {
                                ui.showAccessibleConfirmDialog(
                                    title = L10n.t("Spend Character Point", "Pakai Poin Skill"),
                                    message = L10n.t(
                                        "Spend 1 Character Point to raise ${skill.displayName} to rank $nextRank?\n\n$preview",
                                        "Gunakan 1 CP untuk menaikkan ${skill.displayName} ke rank $nextRank?\n\n$preview"
                                    ),
                                    confirmLabel = L10n.t("Confirm", "Ya, Naikkan"),
                                    cancelLabel = L10n.t("Cancel", "Batal")
                                ) { onSpendPoint(skill) }
                            }
                        } else {
                            val nextXp = GameRules.xpThresholdForNextLevel(state.level)
                            val xpNote = if (nextXp != null) "${state.xp}/$nextXp XP" else "MAX LV"
                            ui.secondaryButton(L10n.t("Needs 1 CP ($xpNote)", "Butuh 1 CP ($xpNote)"), enabled = false, compact = true) {}
                        }
                        addView(btn)
                    } else {
                        addView(ui.smallText(L10n.t("MAX rank reached!", "Rank maksimal tercapai!"), ui.amber, bold = true))
                    }
                })
            }
        })

        // Crafted Physical Gear summary
        root.addView(ui.panel(paddingH = 9, paddingV = 7, bottomMarginDp = 5).apply {
            addView(ui.sectionHeader(L10n.t("Crafted Gear (Carry in Pack to Use)", "Alat Fisik (Bawa di Tas agar Aktif)")))
            val ownedTools = CraftToolRecipe.entries.filter { GameRules.hasToolAnywhere(state, it.tool) }
            if (ownedTools.isEmpty()) {
                addView(ui.smallText(L10n.t("Craft Willow Fishing Rod, Forged Hatchet, Yellow Oilskin Coat, Wire Snare Trap & Brass Oil Lantern at Mercer Garage Workbench!", "Craft Joran Pancing, Kapak Tempa, Jas Hujan Kuning, Jerat Kawat & Lentera Minyak di Meja Kerja Garasi!"), ui.recovery))
            } else {
                for (r in ownedTools) {
                    val locTag = if (GameRules.hasTool(state, r.tool)) L10n.t("[In Pack ✓]", "[Di Tas ✓]") else L10n.t("[In Stash]", "[Di Gudang]")
                    addView(ui.iconTextRow(r.tool.iconAsset, "${L10n.itemName(r.tool)} $locTag — ${L10n.itemDescription(r.tool)}", if (GameRules.hasTool(state, r.tool)) ui.recovery else ui.amber))
                }
            }
        })
    }

    private fun buildResidentsSubTab(
        context: Context,
        ui: UiKit,
        state: GameState,
        onJumpToLocation: (LocationId) -> Unit,
        root: LinearLayout
    ) {
        root.addView(ui.panel(paddingH = 9, paddingV = 7, bottomMarginDp = 5).apply {
            addView(ui.sectionHeader(L10n.t("County Residents (${NpcId.entries.size})", "Warga Wilayah (${NpcId.entries.size})")))
            for (npc in NpcId.entries) {
                val trust = state.npcTrust[npc] ?: 0
                val loc = GameRules.npcLocation(state, npc)
                val qInd = GameRules.npcQuestIndicator(state, npc)
                val expr = when {
                    trust >= 1 -> "relieved"
                    trust <= -1 -> "guarded"
                    else -> "neutral"
                }
                val trustStr = if (trust > 0) "+$trust" else "$trust"

                addView(ui.subCard(ui.cardDark, if (qInd.iconAsset != null) ui.amber else ui.borderDim, paddingH = 8, paddingV = 6, bottomMarginDp = 5).apply {
                    val row = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        addView(ui.portraitImage(npc.portraitAsset(expr), 44, 52, npc.displayName))
                        addView(LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                            val titleLine = LinearLayout(context).apply {
                                orientation = LinearLayout.HORIZONTAL
                                gravity = Gravity.CENTER_VERTICAL
                                addView(TextView(context).apply {
                                    text = "${npc.displayName} (Trust $trustStr)"
                                    setTextColor(ui.paper)
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                                    ui.applyFont(this, bold = true)
                                    maxLines = 1
                                    ellipsize = TextUtils.TruncateAt.END
                                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                                })
                                qInd.iconAsset?.let { qIcon ->
                                    addView(ui.pixelIcon(qIcon, 18))
                                }
                            }
                            addView(titleLine)
                            addView(ui.smallText("${L10n.npcRole(npc)} · ${L10n.shortLocName(loc)}", ui.recovery))
                        })
                        if (loc != state.location) {
                            addView(TextView(context).apply {
                                text = "Map ›"
                                setTextColor(ui.amber)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                                ui.applyFont(this, bold = true)
                                setPadding(ui.dp(6), ui.dp(6), ui.dp(4), ui.dp(6))
                                setOnClickListener {
                                    ui.haptic(it)
                                    onJumpToLocation(loc)
                                }
                            })
                        }
                    }
                    addView(row)
                })
            }
        })

        // Recent Journal Log
        root.addView(ui.panel(paddingH = 9, paddingV = 7, bottomMarginDp = 5).apply {
            addView(ui.iconTextRow("runtime/ui/ic_journal_24.png", L10n.t("Recent Journal", "Catatan Terbaru"), ui.amber, bold = true))
            for (entry in state.journalEntries.take(6)) {
                addView(ui.smallText("• $entry", ui.paper))
            }
        })
    }

    private fun skillNextPreview(skill: SkillId, nextRank: Int): String = when (skill) {
        SkillId.STRENGTH -> L10n.t(
            "Next: +4 lb weight (+${4 * (nextRank - 1)} lb total) & +2 pack boxes.",
            "Berikutnya: +4 lb beban (+${4 * (nextRank - 1)} lb total) & +2 kotak tas."
        )
        SkillId.MECHANICS -> when (nextRank) {
            2 -> L10n.t("Next: Unlocks solo Field Cart build.", "Berikutnya: Buka rakit Gerobak Dorong sendiri.")
            3 -> L10n.t("Next: Garage builds 10 min faster.", "Berikutnya: Bangun garasi 10 menit lebih cepat.")
            4 -> L10n.t("Next: +10% Smelter bonus yield & -20% Workbench craft time.", "Berikutnya: +10% peluang bonus Smelter & -20% waktu craft.")
            else -> L10n.t("Next: -15% cash cost on all Garage builds, upgrades & county projects!", "Berikutnya: diskon -15% biaya tunai semua bangun, upgrade & proyek lembah!")
        }
        SkillId.INSIGHT -> when (nextRank) {
            2 -> L10n.t("Next: Extra crate clues & peaceful Talk in conflicts.", "Berikutnya: Petunjuk peti & selesai damai saat konflik.")
            3 -> L10n.t("Next: Reveals best daily crate once per day.", "Berikutnya: Tunjukkan peti terbaik 1× per hari.")
            4 -> L10n.t("Next: +10% rare Yellow Perch & Chanterelle odds.", "Berikutnya: +10% peluang Perch Kuning & Jamur Chanterelle.")
            else -> L10n.t("Next: +15% cash bonus on all Daily Market Jobs!", "Berikutnya: +15% bonus bayaran semua Kontrak Harian Market!")
        }
    }
}
