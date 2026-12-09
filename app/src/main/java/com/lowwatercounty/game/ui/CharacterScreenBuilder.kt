package com.lowwatercounty.game.ui

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import com.lowwatercounty.game.sim.GameClock
import com.lowwatercounty.game.sim.GameRules
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.NpcId
import com.lowwatercounty.game.sim.PromiseStatus
import com.lowwatercounty.game.sim.SkillId

object CharacterScreenBuilder {

    fun build(
        context: Context,
        ui: UiKit,
        state: GameState,
        onBack: () -> Unit,
        onSpendPoint: (SkillId) -> Unit
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // Header + Back
        root.addView(ui.panel().apply {
            addView(ui.iconTextRow("runtime/ui/ic_character_24.png", "Character & Journal", ui.amber, bold = true))
            addView(ui.secondaryButton("Back to Pack") { onBack() })
        })

        // Three Separate Ledgers (PRD Section 05)
        root.addView(ui.panel().apply {
            addView(ui.sectionHeader("Three ledgers"))
            addView(ui.iconTextRow("runtime/ui/ic_cash_24.png", "Cash: $${state.cash} (pays for goods and labor)", ui.recovery, bold = true))
            val nextLevelXp = if (state.level >= GameState.MAX_LEVEL) "Max Level 5 reached" else "${state.xp % GameState.XP_PER_LEVEL} / ${GameState.XP_PER_LEVEL} XP to Level ${state.level + 1}"
            addView(ui.iconTextRow("runtime/ui/ic_xp_24.png", "Experience: ${state.xp} XP · Level ${state.level}/${GameState.MAX_LEVEL} ($nextLevelXp)", ui.paper))
            addView(
                ui.iconTextRow(
                    "runtime/ui/ic_character_point_24.png",
                    "Character Points: ${state.cp} CP (buys skill ranks only; never a build cost)",
                    if (state.cp > 0) ui.amber else ui.paper,
                    bold = state.cp > 0
                )
            )
        })

        // Skills
        root.addView(ui.panel().apply {
            addView(ui.sectionHeader("Skills (1 CP per rank, max rank 3)"))
            for (skill in SkillId.entries) {
                val rank = state.skills[skill] ?: 1
                addView(ui.iconTextRow(skill.iconAsset, "${skill.displayName} — Rank $rank / 3", ui.paper, bold = true))
                addView(ui.bodyText(currentSkillEffect(skill, rank), ui.recovery))
                if (rank < GameState.MAX_SKILL_RANK) {
                    val nextRank = rank + 1
                    val nextPreview = nextSkillPreview(skill, nextRank)
                    addView(ui.bodyText("Next (Rank $nextRank): $nextPreview", ui.paper))
                    val canSpend = state.cp > 0
                    val btnLabel = if (canSpend) "Spend 1 CP · Raise ${skill.displayName} to rank $nextRank" else "Needs 1 CP (earn 100 XP)"
                    val btn = if (canSpend) {
                        ui.primaryButton(btnLabel) {
                            ui.showAccessibleConfirmDialog(
                                title = "Spend Character Point",
                                message = "Spend 1 Character Point to raise ${skill.displayName} to rank $nextRank?\n\nEffect: $nextPreview\n\nNo time passes.",
                                confirmLabel = "Confirm",
                                cancelLabel = "Cancel"
                            ) {
                                onSpendPoint(skill)
                            }
                        }
                    } else {
                        ui.secondaryButton(btnLabel, enabled = false) {}
                    }
                    addView(btn)
                } else {
                    addView(ui.bodyText("Maximum rank reached.", ui.amber))
                }
            }
        })

        // Active Status Effects
        root.addView(ui.panel().apply {
            addView(ui.sectionHeader("Active status effects"))
            var any = false
            if (GameRules.isRested(state)) {
                any = true
                addView(
                    ui.iconTextRow(
                        "runtime/ui/ic_rested_24.png",
                        "Rested (${state.restedCharges} uses left) — Next searches/mining cost 2 less stamina. Source: Sleep in cot.",
                        ui.recovery
                    )
                )
            }
            if (GameRules.isWellFed(state)) {
                any = true
                addView(
                    ui.iconTextRow(
                        "runtime/ui/ic_well_fed_24.png",
                        "Well Fed (${GameRules.wellFedRemainingMin(state)} min left) — Walking costs 1 less stamina. Source: Ration.",
                        ui.recovery
                    )
                )
            }
            if (GameRules.isSoaked(state)) {
                any = true
                addView(
                    ui.iconTextRow(
                        "runtime/ui/ic_soaked_24.png",
                        "Soaked (${GameRules.soakedRemainingMin(state)} min left or rest at garage) — Searching costs 2 more stamina. Source: High water.",
                        ui.alert
                    )
                )
            }
            if (state.bruised) {
                any = true
                addView(
                    ui.iconTextRow(
                        "runtime/ui/ic_bruised_24.png",
                        "Bruised (until sleep or first aid) — Carry capacity reduced by 2 lb. Source: Conflict exchange.",
                        ui.alert
                    )
                )
            }
            if (!any) {
                addView(ui.bodyText("No active buffs or injuries. Sleep in your cot for Rested, or eat a Ration for Well Fed."))
            }
        })

        // Residents & Trust
        root.addView(ui.panel().apply {
            addView(ui.sectionHeader("Residents & memory"))
            for (npc in NpcId.entries) {
                val trust = state.npcTrust[npc] ?: 0
                val loc = GameRules.npcLocation(state, npc)
                val expr = when {
                    trust >= 1 -> "relieved"
                    trust <= -1 -> "guarded"
                    else -> "neutral"
                }
                val trustStr = if (trust > 0) "+$trust" else "$trust"
                val memorySummary = npcMemorySummary(state, npc)

                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = ui.dp(10) }
                    addView(ui.portraitImage(npc.portraitAsset(expr), 56, 65, npc.displayName))
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        addView(ui.bodyText("${npc.displayName} (${npc.role})", ui.paper, bold = true))
                        addView(ui.bodyText("Trust: $trustStr · Now at: ${loc.displayName}", if (trust >= 1) ui.recovery else if (trust < 0) ui.alert else ui.amber))
                        addView(ui.bodyText(memorySummary, ui.paper))
                    })
                }
                addView(row)
            }
        })

        // Active & Past Promises
        root.addView(ui.panel().apply {
            addView(ui.sectionHeader("Promises"))
            if (state.activePromises.isEmpty()) {
                addView(ui.bodyText("No recorded promises yet."))
            } else {
                for (p in state.activePromises) {
                    val statusTag = when (p.status) {
                        PromiseStatus.ACTIVE -> "[ACTIVE]"
                        PromiseStatus.KEPT -> "[KEPT]"
                        PromiseStatus.BROKEN -> "[BROKEN]"
                    }
                    val color = when (p.status) {
                        PromiseStatus.ACTIVE -> ui.amber
                        PromiseStatus.KEPT -> ui.recovery
                        PromiseStatus.BROKEN -> ui.alert
                    }
                    addView(
                        ui.bodyText(
                            "$statusTag ${p.title} (${p.npcId.displayName})\n${p.terms}\nDeadline: ${GameClock.formatDayTime(p.deadlineDay, p.deadlineMinute)} · ${p.destination.displayName}",
                            color
                        )
                    )
                }
            }
        })

        // County Journal
        root.addView(ui.panel().apply {
            addView(ui.iconTextRow("runtime/ui/ic_journal_24.png", "County Journal", ui.amber, bold = true))
            if ("story.resident_unlocked" in state.flags) {
                addView(
                    ui.bodyText(
                        "Resident Story — The Night the Trestle Went:\nJune cut the couplings on the flooded boxcar while Eli hauled timber up Slate Run and Mae turned the old feed store into a clinic. Keeping the footbridge open means the valley stays one county again.",
                        ui.recovery
                    )
                )
            }
            for (entry in state.journalEntries.take(25)) {
                addView(ui.bodyText("• $entry", ui.paper))
            }
        })

        return root
    }

    private fun currentSkillEffect(skill: SkillId, rank: Int): String = when (skill) {
        SkillId.STRENGTH -> {
            val baseLb = 16 + 4 * (rank - 1)
            val baseSlots = 8 + 2 * (rank - 1)
            val odds = when (rank) { 1 -> 50; 2 -> 65; else -> 80 }
            "Current: Base pack limit $baseLb lb ($baseSlots slots); Push Back odds $odds%."
        }
        SkillId.MECHANICS -> when (rank) {
            1 -> "Current: Basic repairs. Field Cart needs Rank 2 or June's help."
            2 -> "Current: Solo Field Cart assembly unlocked."
            else -> "Current: Solo Field Cart unlocked; personal base builds 10 min faster (min 10 min)."
        }
        SkillId.INSIGHT -> when (rank) {
            1 -> "Current: Standard salvage awareness."
            2 -> "Current: Reveals 1 extra search clue and peaceful Talk at contested crates."
            else -> "Current: Reveals extra clues, peaceful Talk, and best ordinary spot once per location/day."
        }
    }

    private fun nextSkillPreview(skill: SkillId, nextRank: Int): String = when (skill) {
        SkillId.STRENGTH -> {
            val baseLb = 16 + 4 * (nextRank - 1)
            val baseSlots = 8 + 2 * (nextRank - 1)
            val odds = if (nextRank == 2) 65 else 80
            "Raises base pack limit to $baseLb lb ($baseSlots slots) and Push Back odds to $odds%."
        }
        SkillId.MECHANICS -> if (nextRank == 2) {
            "Unlocks solo Field Cart assembly at Mercer Garage."
        } else {
            "Reduces personal base build duration by 10 minutes (minimum 10 min)."
        }
        SkillId.INSIGHT -> if (nextRank == 2) {
            "Reveals an extra search clue per crate and resolves contested crates peacefully via Talk."
        } else {
            "Reveals the highest-value ordinary search spot once per location per game day."
        }
    }

    private fun npcMemorySummary(state: GameState, npc: NpcId): String = when (npc) {
        NpcId.JUNE -> when {
            "june.share.kept" in state.flags -> "Remembers your kept share. Offers dry boxcar clue and cart assembly (+$5)."
            "june.share.broken" in state.flags -> "Remembers the unshared haul. Guarded."
            else -> "No promise settled yet."
        }
        NpcId.ELI -> when {
            "eli.loan.overdue" in state.flags -> "Cart overdue. Bring 2 Lumber to restore borrowing."
            "eli.loan.kept" in state.flags -> "Remembers timely cart return. Lends cart once per day (+6 lb until 6 PM)."
            else -> "Lends his quarry cart if you promise to return it by 6:00 PM."
        }
        NpcId.MAE -> when {
            "mae.free_aid_available" in state.flags -> "Remembers your ration delivery. One free first-aid treatment waiting at market."
            "mae.delivery.kept" in state.flags -> "Remembers your help during Quarry Call."
            "mae.delivery.broken" in state.flags -> "Remembers the missed Quarry Call delivery."
            else -> "Runs Bell's Market counter 8:00 AM–6:00 PM."
        }
    }
}
