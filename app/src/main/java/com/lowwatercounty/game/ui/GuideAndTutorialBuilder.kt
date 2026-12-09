package com.lowwatercounty.game.ui

import android.content.Context
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.lowwatercounty.game.sim.GameClock
import com.lowwatercounty.game.sim.GameRules
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.LocationId
import com.lowwatercounty.game.sim.NpcId
import com.lowwatercounty.game.sim.ObjectiveStatus
import com.lowwatercounty.game.sim.ObjectiveTracker
import com.lowwatercounty.game.sim.PromiseStatus
import com.lowwatercounty.game.sim.SkillId

object GuideAndTutorialBuilder {

    /**
     * Interactive 4-step Quick-Start Tutorial Modal (shown on fresh launch, replayable anytime).
     */
    fun buildTutorialModal(
        context: Context,
        ui: UiKit,
        stepIndex: Int,
        onStepChange: (Int) -> Unit,
        onFinish: () -> Unit
    ): View {
        val pages = ObjectiveTracker.tutorialPages
        val idx = stepIndex.coerceIn(0, pages.lastIndex)
        val page = pages[idx]
        val isFirst = idx == 0
        val isLast = idx == pages.lastIndex

        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL

            // Top step indicator + Skip
            val topRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(8) }
                addView(ui.pillBadge("Tutorial · Step ${page.stepNumber} of ${page.totalSteps}", ui.deepSlot, ui.amber, ui.amber))
                addView(View(context).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                addView(TextView(context).apply {
                    text = "Skip ×"
                    gravity = Gravity.CENTER
                    setTextColor(ui.recovery)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setTypeface(null, Typeface.BOLD)
                    minHeight = ui.dp(36)
                    minWidth = ui.dp(56)
                    setPadding(ui.dp(10), ui.dp(6), ui.dp(6), ui.dp(6))
                    setOnClickListener {
                        ui.haptic(it)
                        onFinish()
                    }
                })
            }
            addView(topRow)

            // Step progress bar
            addView(ui.progressBar((idx + 1).toFloat() / pages.size.toFloat(), ui.amber, heightDp = 5))
            addView(ui.spacer(10))

            // Icon + Title
            val heroRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(8) }
                addView(ui.pixelIcon(page.iconAsset, 36).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(10)
                })
                addView(ui.titleText(page.title, ui.paper, sizeSp = 17f))
            }
            addView(heroRow)

            addView(ui.bodyText(page.body, ui.paper, sizeSp = 14.5f))

            // Tip Box
            addView(ui.subCard(ui.deepSlot, ui.recovery, paddingH = 10, paddingV = 8, bottomMarginDp = 10).apply {
                addView(ui.smallText("💡 TIP", ui.amber, bold = true))
                addView(ui.smallText(page.tip, ui.recovery))
            })

            // Navigation row
            val leftBtn = if (!isFirst) {
                ui.secondaryButton("← Back", compact = true) { onStepChange(idx - 1) }
            } else {
                ui.secondaryButton("Skip Tutorial", compact = true) { onFinish() }
            }
            val rightBtn = if (!isLast) {
                ui.primaryButton("Next →", compact = true) { onStepChange(idx + 1) }
            } else {
                ui.primaryButton("Start Playing!", compact = true) { onFinish() }
            }
            addView(ui.twoColumnRow(leftBtn, rightBtn, 0))
        }
    }

    /**
     * Quick Smart Hint & Reference Sheet (opened via top '?' button or Goal Strip — zero scrolling!).
     */
    fun buildQuickHintModal(
        context: Context,
        ui: UiKit,
        state: GameState,
        selectedRefIdx: Int,
        onSelectRefIdx: (Int) -> Unit,
        onJumpToLocation: (LocationId) -> Unit,
        onOpenObjectivesTab: () -> Unit,
        onOpenSkillsTab: () -> Unit,
        onReplayTutorial: () -> Unit,
        onClose: () -> Unit
    ): View {
        val hint = ObjectiveTracker.contextualHint(state)
        val goal = ObjectiveTracker.currentObjective(state)
        val (doneCnt, totalCnt) = ObjectiveTracker.completedCount(state)
        val refs = ObjectiveTracker.quickReferenceGuides
        val safeRef = selectedRefIdx.coerceIn(0, refs.lastIndex)

        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL

            val topRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(6) }
                addView(ui.pixelIcon("runtime/ui/ic_insight_24.png", 20).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(6)
                })
                addView(TextView(context).apply {
                    text = "Guide & Smart Hint"
                    setTextColor(ui.amber)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                    setTypeface(null, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                addView(ui.pillBadge("Goals $doneCnt/$totalCnt", ui.deepSlot, ui.recovery, ui.borderDim))
            }
            addView(topRow)

            // Smart Hint Card
            addView(ui.subCard(ui.deepSlot, if (hint.isUrgent) ui.alert else ui.amber, paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
                addView(ui.smallText(if (hint.isUrgent) "⚠ URGENT HINT" else "💡 RECOMMENDED NEXT MOVE", if (hint.isUrgent) ui.alert else ui.amber, bold = true))
                addView(ui.titleText(hint.title, ui.paper, sizeSp = 15f))
                addView(ui.smallText(hint.body, ui.paper))
                addView(ui.smallText("▶ ${hint.actionCue}", ui.recovery, bold = true))

                val target = hint.targetLocation
                if (target != null && target != state.location) {
                    addView(ui.primaryButton("Show ${target.displayName} on Map ›", compact = true) {
                        onJumpToLocation(target)
                    })
                } else if (target == null && state.cp > 0) {
                    addView(ui.primaryButton("Spend ${state.cp} CP in Skills ›", compact = true) {
                        onOpenSkillsTab()
                    })
                }
            })

            // Current Main Objective Pill
            addView(ui.subCard(ui.cardDark, ui.borderDim, paddingH = 10, paddingV = 7, bottomMarginDp = 6).apply {
                addView(ui.smallText("🎯 ACTIVE OBJECTIVE: ${goal.title}", ui.amber, bold = true))
                addView(ui.smallText(goal.progressText, ui.recovery))
            })

            // Compact Quick Reference Selector (Events | NPCs | Pack | Buffs)
            addView(
                ui.segmentedTabs(
                    labels = listOf("Events", "NPCs", "Pack", "Buffs"),
                    selectedIndex = safeRef
                ) { onSelectRefIdx(it) }
            )
            val (refTitle, refBody) = refs[safeRef]
            addView(ui.subCard(ui.deepSlot, ui.borderDim, paddingH = 9, paddingV = 7, bottomMarginDp = 8).apply {
                addView(ui.smallText(refTitle, ui.amber, bold = true))
                addView(ui.smallText(refBody, ui.paper))
            })

            // Footer Actions
            val row1 = ui.twoColumnRow(
                ui.secondaryButton("All Objectives", compact = true) { onOpenObjectivesTab() },
                ui.secondaryButton("Replay Tutorial", compact = true) { onReplayTutorial() },
                bottomMarginDp = 5
            )
            addView(row1)
            addView(ui.primaryButton("Got It", compact = true) { onClose() })
        }
    }

    /**
     * Hero / Guide Main Tab — 3 crisp zero-scroll-friendly sub-tabs:
     * 0 = Objectives & Hints, 1 = Skills & Status, 2 = Residents & Journal
     */
    fun buildHeroTab(
        context: Context,
        ui: UiKit,
        state: GameState,
        subTab: Int,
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

        val skillsLabel = if (state.cp > 0) "Skills (${state.cp} CP!)" else "Skills (Lv${state.level})"
        root.addView(
            ui.segmentedTabs(
                labels = listOf("Objectives", skillsLabel, "Folks & Log"),
                selectedIndex = subTab.coerceIn(0, 2)
            ) { onSelectSubTab(it) }
        )

        when (subTab) {
            0 -> buildObjectivesSubTab(context, ui, state, onJumpToLocation, onReplayTutorial, root)
            1 -> buildSkillsSubTab(context, ui, state, onSpendPoint, root)
            else -> buildResidentsAndJournalSubTab(context, ui, state, root)
        }

        return root
    }

    private fun buildObjectivesSubTab(
        context: Context,
        ui: UiKit,
        state: GameState,
        onJumpToLocation: (LocationId) -> Unit,
        onReplayTutorial: () -> Unit,
        root: LinearLayout
    ) {
        val hint = ObjectiveTracker.contextualHint(state)
        val (done, total) = ObjectiveTracker.completedCount(state)

        // Smart Hint Banner
        root.addView(ui.panel(paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
            val headRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(4) }
                addView(ui.pixelIcon("runtime/ui/ic_insight_24.png", 18).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(6)
                })
                addView(TextView(context).apply {
                    text = hint.title
                    setTextColor(if (hint.isUrgent) ui.alert else ui.amber)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    setTypeface(null, Typeface.BOLD)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                addView(TextView(context).apply {
                    text = "Tutorial ›"
                    setTextColor(ui.recovery)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    setTypeface(null, Typeface.BOLD)
                    background = ui.rippleBox(ui.deepSlot, ui.borderDim, radiusDp = 6, strokeWidthDp = 1)
                    setPadding(ui.dp(7), ui.dp(3), ui.dp(7), ui.dp(3))
                    setOnClickListener {
                        ui.haptic(it)
                        onReplayTutorial()
                    }
                })
            }
            addView(headRow)
            addView(ui.smallText(hint.actionCue, ui.paper))
            val target = hint.targetLocation
            if (target != null && target != state.location) {
                addView(ui.secondaryButton("Preview Route to ${target.displayName} ›", compact = true) {
                    onJumpToLocation(target)
                })
            }
        })

        // Chapter Checklist
        root.addView(ui.panel(paddingH = 10, paddingV = 8, bottomMarginDp = 4).apply {
            val headRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(5) }
                addView(TextView(context).apply {
                    text = "COUNTY OBJECTIVES"
                    setTextColor(ui.amber)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    setTypeface(null, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                addView(ui.pillBadge("$done / $total Done", ui.deepSlot, ui.recovery, ui.borderDim))
            }
            addView(headRow)
            addView(ui.progressBar(done.toFloat() / total.coerceAtLeast(1).toFloat(), ui.recovery, heightDp = 6))
            addView(ui.spacer(6))

            for (step in ObjectiveTracker.milestones(state)) {
                val (badge, borderColor, titleColor) = when (step.status) {
                    ObjectiveStatus.COMPLETED -> Triple("✓", ui.borderDim, ui.recovery)
                    ObjectiveStatus.ACTIVE -> Triple("▶", ui.amber, ui.amber)
                    ObjectiveStatus.LOCKED -> Triple("🔒", ui.borderDim, ui.moss)
                }
                val card = ui.subCard(
                    fillColor = if (step.status == ObjectiveStatus.ACTIVE) ui.cardDark else ui.deepSlot,
                    strokeColor = borderColor,
                    paddingH = 9,
                    paddingV = 6,
                    bottomMarginDp = 5
                )
                val titleRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(TextView(context).apply {
                        text = "$badge ${step.title}"
                        setTextColor(titleColor)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    step.locationHint?.let { loc ->
                        if (step.status == ObjectiveStatus.ACTIVE) {
                            addView(TextView(context).apply {
                                text = when (loc) {
                                    LocationId.GARAGE -> "Garage"
                                    LocationId.MARKET -> "Market"
                                    LocationId.QUARRY -> "Quarry"
                                    LocationId.RAIL_YARD -> "Rail Yard"
                                }
                                setTextColor(ui.riverInk)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                                setTypeface(null, Typeface.BOLD)
                                background = ui.roundedBox(ui.amber, null, radiusDp = 8, strokeWidthDp = 0)
                                setPadding(ui.dp(6), ui.dp(2), ui.dp(6), ui.dp(2))
                                if (loc != state.location) {
                                    setOnClickListener {
                                        ui.haptic(it)
                                        onJumpToLocation(loc)
                                    }
                                }
                            })
                        }
                    }
                }
                card.addView(titleRow)
                card.addView(ui.smallText(step.progressText, if (step.status == ObjectiveStatus.LOCKED) ui.moss else ui.paper))
                addView(card)
            }
        })
    }

    private fun buildSkillsSubTab(
        context: Context,
        ui: UiKit,
        state: GameState,
        onSpendPoint: (SkillId) -> Unit,
        root: LinearLayout
    ) {
        // Compact 3-Ledger Strip
        val xpInLevel = state.xp % GameState.XP_PER_LEVEL
        val xpRatio = if (state.level >= GameState.MAX_LEVEL) 1f else xpInLevel.toFloat() / GameState.XP_PER_LEVEL.toFloat()
        root.addView(ui.panel(paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = ui.dp(5) }

                val items = listOf(
                    Triple("Cash", "$${state.cash}", ui.recovery),
                    Triple("Level ${state.level}/${GameState.MAX_LEVEL}", if (state.level >= GameState.MAX_LEVEL) "MAX XP" else "$xpInLevel/100 XP", ui.paper),
                    Triple("Points", "${state.cp} CP", if (state.cp > 0) ui.amber else ui.moss)
                )
                items.forEach { (k, v, col) ->
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        addView(TextView(context).apply {
                            text = k
                            setTextColor(ui.moss)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        })
                        addView(TextView(context).apply {
                            text = v
                            setTextColor(col)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                            setTypeface(null, Typeface.BOLD)
                        })
                    })
                }
            }
            addView(row)
            addView(ui.progressBar(xpRatio, ui.amber, heightDp = 5))
        })

        // Compact Skill Cards
        root.addView(ui.panel(paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
            addView(ui.sectionHeader("Skills (1 CP per rank · Instant, 0 min)"))
            for (skill in SkillId.entries) {
                val rank = state.skills[skill] ?: 1
                val pips = buildString {
                    for (r in 1..3) append(if (r <= rank) "● " else "○ ")
                }.trim()

                val card = ui.subCard(ui.cardDark, if (state.cp > 0 && rank < 3) ui.amber else ui.borderDim, paddingH = 9, paddingV = 7, bottomMarginDp = 6)
                val head = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(ui.pixelIcon(skill.iconAsset, 22).apply {
                        (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(7)
                    })
                    addView(TextView(context).apply {
                        text = "${skill.displayName} ($pips)"
                        setTextColor(ui.paper)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginEnd = ui.dp(6)
                        }
                    })
                    if (rank < GameState.MAX_SKILL_RANK) {
                        val nextRank = rank + 1
                        val nextPrev = nextSkillPreview(skill, nextRank)
                        addView(
                            ui.primaryButton(
                                if (state.cp > 0) "+1 Rank" else "Need CP",
                                enabled = state.cp > 0,
                                compact = true
                            ) {
                                ui.showAccessibleConfirmDialog(
                                    title = "Upgrade ${skill.displayName}?",
                                    message = "Spend 1 Character Point to raise ${skill.displayName} to Rank $nextRank?\n\nEffect: $nextPrev\n\nNo time passes.",
                                    confirmLabel = "Upgrade",
                                    cancelLabel = "Cancel"
                                ) { onSpendPoint(skill) }
                            }.apply {
                                layoutParams = LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.WRAP_CONTENT,
                                    LinearLayout.LayoutParams.WRAP_CONTENT
                                )
                            }
                        )
                    } else {
                        addView(ui.pillBadge("MAX", ui.deepSlot, ui.amber, ui.amber))
                    }
                }
                card.addView(head)
                card.addView(ui.smallText(currentSkillEffect(skill, rank), ui.recovery))
                if (rank < GameState.MAX_SKILL_RANK) {
                    card.addView(ui.smallText("Next (Rank ${rank + 1}): ${nextSkillPreview(skill, rank + 1)}", ui.paper))
                }
                addView(card)
            }
        })

        // Active Status Effects
        root.addView(ui.panel(paddingH = 10, paddingV = 8, bottomMarginDp = 4).apply {
            addView(ui.sectionHeader("Active Status Effects"))
            var any = false
            if (GameRules.isRested(state)) {
                any = true
                addView(ui.iconTextRow("runtime/ui/ic_rested_24.png", "Rested (${state.restedCharges} uses) — Search/mine -2 stamina.", ui.recovery, iconSizeDp = 18, textSizeSp = 12.5f))
            }
            if (GameRules.isWellFed(state)) {
                any = true
                addView(ui.iconTextRow("runtime/ui/ic_well_fed_24.png", "Well Fed (${GameRules.wellFedRemainingMin(state)}m) — Walk -1 stamina/leg.", ui.recovery, iconSizeDp = 18, textSizeSp = 12.5f))
            }
            if (GameRules.isSoaked(state)) {
                any = true
                addView(ui.iconTextRow("runtime/ui/ic_soaked_24.png", "Soaked (${GameRules.soakedRemainingMin(state)}m) — Search +2 stamina. Rest home to dry.", ui.alert, iconSizeDp = 18, textSizeSp = 12.5f))
            }
            if (state.bruised) {
                any = true
                addView(ui.iconTextRow("runtime/ui/ic_bruised_24.png", "Bruised — Carry weight -2 lb until Sleep or First Aid.", ui.alert, iconSizeDp = 18, textSizeSp = 12.5f))
            }
            if (!any) {
                addView(ui.smallText("No active buffs or injuries. Sleep for Rested, or eat a Ration for Well Fed.", ui.paper))
            }
        })
    }

    private fun buildResidentsAndJournalSubTab(
        context: Context,
        ui: UiKit,
        state: GameState,
        root: LinearLayout
    ) {
        // Residents & Live Locations
        root.addView(ui.panel(paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
            addView(ui.sectionHeader("Residents & Live Locations"))
            for (npc in NpcId.entries) {
                val trust = state.npcTrust[npc] ?: 0
                val loc = GameRules.npcLocation(state, npc)
                val expr = when {
                    trust >= 1 -> "relieved"
                    trust <= -1 -> "guarded"
                    else -> "neutral"
                }
                val trustStr = if (trust > 0) "+$trust" else "$trust"
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = ui.roundedBox(ui.cardDark, ui.borderDim, radiusDp = 6, strokeWidthDp = 1)
                    setPadding(ui.dp(7), ui.dp(6), ui.dp(7), ui.dp(6))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = ui.dp(5) }
                    addView(ui.portraitImage(npc.portraitAsset(expr), 46, 54, npc.displayName))
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        addView(TextView(context).apply {
                            text = "${npc.displayName} · Trust $trustStr"
                            setTextColor(if (trust >= 1) ui.recovery else if (trust < 0) ui.alert else ui.amber)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                            setTypeface(null, Typeface.BOLD)
                        })
                        addView(ui.smallText("Now at: ${loc.displayName} (${npc.role})", ui.paper))
                        addView(ui.smallText(npcMemorySummary(state, npc), ui.recovery))
                    })
                }
                addView(row)
            }
        })

        // Promises
        if (state.activePromises.isNotEmpty()) {
            root.addView(ui.panel(paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
                addView(ui.sectionHeader("Promises"))
                for (p in state.activePromises.take(6)) {
                    val (tag, col) = when (p.status) {
                        PromiseStatus.ACTIVE -> "[ACTIVE]" to ui.amber
                        PromiseStatus.KEPT -> "[KEPT]" to ui.recovery
                        PromiseStatus.BROKEN -> "[BROKEN]" to ui.alert
                    }
                    addView(ui.smallText("$tag ${p.title} (${p.npcId.displayName}) · Due ${GameClock.formatDayTime(p.deadlineDay, p.deadlineMinute)} at ${p.destination.displayName}", col, bold = p.status == PromiseStatus.ACTIVE))
                }
            })
        }

        // County Journal
        root.addView(ui.panel(paddingH = 10, paddingV = 8, bottomMarginDp = 4).apply {
            addView(ui.iconTextRow("runtime/ui/ic_journal_24.png", "County Journal", ui.amber, bold = true, iconSizeDp = 18, textSizeSp = 13.5f))
            if ("story.resident_unlocked" in state.flags) {
                addView(ui.smallText("★ Resident Story — The Night the Trestle Went: June cut the couplings on the flooded boxcar while Eli hauled timber up Slate Run and Mae turned the old feed store into a clinic.", ui.recovery, bold = true))
            }
            for (entry in state.journalEntries.take(15)) {
                addView(ui.smallText("• $entry", ui.paper))
            }
        })
    }

    private fun currentSkillEffect(skill: SkillId, rank: Int): String = when (skill) {
        SkillId.STRENGTH -> {
            val baseLb = 16 + 4 * (rank - 1)
            val baseSlots = 8 + 2 * (rank - 1)
            val odds = when (rank) { 1 -> 50; 2 -> 65; else -> 80 }
            "Now: $baseLb lb cap, $baseSlots pack slots, Push Back $odds%."
        }
        SkillId.MECHANICS -> when (rank) {
            1 -> "Now: Standard repairs. Field Cart needs Rank 2 or June Trust +1."
            2 -> "Now: Solo Field Cart assembly unlocked."
            else -> "Now: Solo Field Cart + garage builds 10 min faster."
        }
        SkillId.INSIGHT -> when (rank) {
            1 -> "Now: Standard salvage awareness."
            2 -> "Now: Extra crate clues + peaceful Talk at contested crates."
            else -> "Now: Clues, peaceful Talk, and reveal best crate daily."
        }
    }

    private fun nextSkillPreview(skill: SkillId, nextRank: Int): String = when (skill) {
        SkillId.STRENGTH -> {
            val baseLb = 16 + 4 * (nextRank - 1)
            val baseSlots = 8 + 2 * (nextRank - 1)
            val odds = if (nextRank == 2) 65 else 80
            "Raises base cap to $baseLb lb & $baseSlots slots; Push Back $odds%."
        }
        SkillId.MECHANICS -> if (nextRank == 2) {
            "Unlocks solo Field Cart assembly (+6 lb & +4 slots)."
        } else {
            "Garage builds take 10 minutes less (min 10m)."
        }
        SkillId.INSIGHT -> if (nextRank == 2) {
            "Shows crate clues & resolves contested crates peacefully."
        } else {
            "Reveals highest-value ordinary crate once per day."
        }
    }

    private fun npcMemorySummary(state: GameState, npc: NpcId): String = when (npc) {
        NpcId.JUNE -> when {
            "june.share.kept" in state.flags -> "Remembers your kept share. Offers dry boxcar clue & cart assembly."
            "june.share.broken" in state.flags -> "Remembers the unshared haul. Guarded."
            else -> "Offer to split the Low Water boxcar haul to earn Trust +1."
        }
        NpcId.ELI -> when {
            "eli.loan.overdue" in state.flags -> "Cart overdue. Bring 2 Lumber to restore borrowing."
            "eli.loan.kept" in state.flags -> "Lends his +6 lb / +4 slot cart once per day until 6 PM."
            else -> "Lends his quarry cart if returned to Quarry by 6:00 PM."
        }
        NpcId.MAE -> when {
            "mae.free_aid_available" in state.flags -> "One free first-aid treatment waiting at Bell's Market."
            "mae.delivery.kept" in state.flags -> "Remembers your ration delivery during Quarry Call."
            "mae.delivery.broken" in state.flags -> "Remembers missed Quarry Call delivery."
            else -> "Staffs Bell's Market 8 AM–6 PM (drop box always open)."
        }
    }
}
