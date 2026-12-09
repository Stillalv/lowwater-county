package com.lowwatercounty.game.ui

import android.content.Context
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import com.lowwatercounty.game.BuildConfig
import com.lowwatercounty.game.data.UserPrefs
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.updater.UpdateUiState

object SettingsScreenBuilder {

    data class Callbacks(
        val onBack: () -> Unit,
        val onCheckUpdates: () -> Unit,
        val onStartUpdate: () -> Unit,
        val onCancelOrLater: () -> Unit,
        val onOpenInstallSettings: () -> Unit,
        val onContinueInstall: () -> Unit,
        val onPrefsChanged: () -> Unit,
        val onExportPerfLog: () -> Unit,
        val onReplayTutorial: () -> Unit
    )

    fun build(
        context: Context,
        ui: UiKit,
        prefs: UserPrefs,
        state: GameState,
        updateState: UpdateUiState,
        cb: Callbacks
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // Clean Modal Header with Close button (no nested double-panel borders)
        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = ui.dp(8) }
            addView(ui.pixelIcon("runtime/ui/ic_settings_24.png", 20).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(7)
            })
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = ui.dp(6)
                }
                addView(TextView(context).apply {
                    text = "Settings & Updates"
                    setTextColor(ui.amber)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                    setTypeface(null, Typeface.BOLD)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                addView(TextView(context).apply {
                    text = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · Save v${state.schemaVersion}"
                    setTextColor(ui.recovery)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
            })
            addView(TextView(context).apply {
                text = "✕"
                gravity = Gravity.CENTER
                setTextColor(ui.paper)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setTypeface(null, Typeface.BOLD)
                contentDescription = "Close Settings"
                background = ui.rippleBox(ui.deepSlot, ui.borderDim, radiusDp = 7, strokeWidthDp = 1)
                layoutParams = LinearLayout.LayoutParams(ui.dp(38), ui.dp(38))
                setOnClickListener {
                    ui.haptic(it)
                    cb.onBack()
                }
            })
        }
        root.addView(headerRow)

        // Game Updates Card (PRD Section 11)
        root.addView(ui.subCard(ui.deepSlot, ui.borderDim, paddingH = 10, paddingV = 8, bottomMarginDp = 8).apply {
            addView(ui.sectionHeader("Game updates"))

            val online = isOnline(context)
            val netIcon = if (online) "runtime/ui/ic_update_24.png" else "runtime/ui/ic_offline_24.png"
            val netLabel = if (online) {
                "Online · GitHub (${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO})"
            } else {
                "Offline · You can keep playing offline anytime."
            }
            addView(ui.iconTextRow(netIcon, netLabel, if (online) ui.recovery else ui.alert, iconSizeDp = 18, textSizeSp = 12.5f))

            when (updateState) {
                is UpdateUiState.Idle -> {
                    addView(
                        ui.smallText(
                            "Signed APK updates install directly over your existing save without uninstalling.",
                            ui.paper
                        )
                    )
                    addView(ui.primaryButton("Check for updates", compact = true) { cb.onCheckUpdates() })
                }

                is UpdateUiState.Checking -> {
                    addView(ui.smallText("Checking for updates…", ui.amber, bold = true))
                    addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                        isIndeterminate = true
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ui.dp(14)
                        ).apply { bottomMargin = ui.dp(6) }
                    })
                    addView(ui.secondaryButton("Cancel", compact = true) { cb.onCancelOrLater() })
                }

                is UpdateUiState.UpToDate -> {
                    addView(
                        ui.iconTextRow(
                            "runtime/ui/ic_check_24.png",
                            "Up to date (v${updateState.installedVersionName}, Build ${updateState.installedVersionCode}).",
                            ui.recovery,
                            bold = true,
                            iconSizeDp = 18,
                            textSizeSp = 13f
                        )
                    )
                    addView(ui.primaryButton("Check again", compact = true) { cb.onCheckUpdates() })
                }

                is UpdateUiState.Available -> {
                    val m = updateState.manifest
                    addView(ui.iconTextRow("runtime/ui/ic_update_24.png", "Update available: v${m.versionName} (Build ${m.versionCode}) · ${m.sizeMbFormatted()} MB", ui.amber, bold = true, iconSizeDp = 18, textSizeSp = 13f))
                    if (m.releaseNotes.isNotBlank()) {
                        addView(ui.smallText("Release notes:\n${m.releaseNotes}", ui.recovery))
                    }
                    addView(ui.twoColumnRow(
                        ui.primaryButton("Update · ${m.sizeMbFormatted()} MB", compact = true) { cb.onStartUpdate() },
                        ui.secondaryButton("Later", compact = true) { cb.onCancelOrLater() },
                        bottomMarginDp = 0
                    ))
                }

                is UpdateUiState.Downloading -> {
                    val dlMb = String.format(java.util.Locale.US, "%.1f", updateState.bytesDownloaded / (1024.0 * 1024.0))
                    val totMb = updateState.manifest.sizeMbFormatted()
                    addView(
                        ui.smallText(
                            "Downloading update… ${updateState.percent}% ($dlMb / $totMb MB)",
                            ui.amber,
                            bold = true
                        )
                    )
                    addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                        max = 100
                        progress = updateState.percent
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ui.dp(16)
                        ).apply { bottomMargin = ui.dp(6) }
                    })
                    addView(ui.secondaryButton("Cancel", compact = true) { cb.onCancelOrLater() })
                }

                is UpdateUiState.Verifying -> {
                    addView(ui.smallText("Verifying ECDSA signature, SHA-256, and signing certificate…", ui.amber, bold = true))
                    addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                        isIndeterminate = true
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ui.dp(14)
                        ).apply { bottomMargin = ui.dp(6) }
                    })
                    addView(ui.secondaryButton("Cancel", compact = true) { cb.onCancelOrLater() })
                }

                is UpdateUiState.PermissionNeeded -> {
                    addView(
                        ui.iconTextRow(
                            "runtime/ui/ic_warning_24.png",
                            "Allow installation from this source in Android settings to continue.",
                            ui.amber,
                            bold = true,
                            iconSizeDp = 18,
                            textSizeSp = 13f
                        )
                    )
                    addView(ui.smallText("After enabling \"Allow from this source\", press Back to resume the verified update.", ui.paper))
                    addView(ui.twoColumnRow(
                        ui.primaryButton("Open settings", compact = true) { cb.onOpenInstallSettings() },
                        ui.secondaryButton("Later", compact = true) { cb.onCancelOrLater() },
                        bottomMarginDp = 0
                    ))
                }

                is UpdateUiState.ReadyToInstall -> {
                    addView(
                        ui.iconTextRow(
                            "runtime/ui/ic_check_24.png",
                            "Ready to install v${updateState.manifest.versionName} (Build ${updateState.manifest.versionCode})",
                            ui.recovery,
                            bold = true,
                            iconSizeDp = 18,
                            textSizeSp = 13f
                        )
                    )
                    addView(ui.twoColumnRow(
                        ui.primaryButton("Continue update", compact = true) { cb.onContinueInstall() },
                        ui.secondaryButton("Later", compact = true) { cb.onCancelOrLater() },
                        bottomMarginDp = 0
                    ))
                }

                is UpdateUiState.Installing -> {
                    addView(ui.smallText("Confirm installation in Android's prompt for v${updateState.manifest.versionName}.", ui.amber, bold = true))
                    addView(ui.secondaryButton("Later", compact = true) { cb.onCancelOrLater() })
                }

                is UpdateUiState.Declined -> {
                    addView(
                        ui.iconTextRow(
                            "runtime/ui/ic_warning_24.png",
                            "Installation was declined. Continue playing or try again later.",
                            ui.alert,
                            iconSizeDp = 18,
                            textSizeSp = 12.5f
                        )
                    )
                    addView(ui.twoColumnRow(
                        ui.primaryButton("Retry", compact = true) { cb.onCheckUpdates() },
                        ui.secondaryButton("Later", compact = true) { cb.onCancelOrLater() },
                        bottomMarginDp = 0
                    ))
                }

                is UpdateUiState.Failed -> {
                    val icon = if (updateState.isOffline) "runtime/ui/ic_offline_24.png" else "runtime/ui/ic_warning_24.png"
                    addView(ui.iconTextRow(icon, updateState.message, ui.alert, bold = true, iconSizeDp = 18, textSizeSp = 12.5f))
                    if (updateState.canRetry) {
                        addView(ui.twoColumnRow(
                            ui.primaryButton("Retry", compact = true) { cb.onCheckUpdates() },
                            ui.secondaryButton("Later", compact = true) { cb.onCancelOrLater() },
                            bottomMarginDp = 0
                        ))
                    } else {
                        addView(ui.secondaryButton("Later", compact = true) { cb.onCancelOrLater() })
                    }
                }
            }
        })

        // Accessibility, Help & Audio Controls
        root.addView(ui.subCard(ui.deepSlot, ui.borderDim, paddingH = 10, paddingV = 8, bottomMarginDp = 8).apply {
            addView(ui.sectionHeader("Help, display and sound"))
            addView(ui.secondaryButton("Replay Quick-Start Tutorial", compact = true) {
                cb.onReplayTutorial()
            })
            addView(toggleRow(context, ui, "Reduce motion", "Freeze radio lamp and water ripples on still frames.", prefs.reduceMotion) {
                prefs.reduceMotion = it
                cb.onPrefsChanged()
            })
            addView(toggleRow(context, ui, "Sound effects", "Play button, radio, build, and loot cues.", prefs.sfxEnabled) {
                prefs.sfxEnabled = it
                cb.onPrefsChanged()
            })
            addView(toggleRow(context, ui, "Ambient sound", "Loop quiet location soundscapes while in foreground.", prefs.ambientEnabled) {
                prefs.ambientEnabled = it
                cb.onPrefsChanged()
            })
        })

        // Opt-in Local Diagnostics & Privacy
        root.addView(ui.subCard(ui.deepSlot, ui.borderDim, paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
            addView(ui.sectionHeader("Save & privacy"))
            addView(
                ui.smallText(
                    "Offline SQLite save. No account, no ads, no tracking. Network is only used when you tap Check for updates.",
                    ui.paper
                )
            )
            addView(toggleRow(context, ui, "Local performance logs (opt-in)", "Record save timings locally for playtesting.", prefs.perfLoggingEnabled) {
                prefs.perfLoggingEnabled = it
                cb.onPrefsChanged()
            })
            if (prefs.perfLoggingEnabled) {
                addView(ui.secondaryButton("Export local performance log", compact = true) { cb.onExportPerfLog() })
            }
        })

        root.addView(ui.primaryButton("Done", compact = true) { cb.onBack() })

        return root
    }

    private fun toggleRow(
        context: Context,
        ui: UiKit,
        title: String,
        subtitle: String,
        checked: Boolean,
        onToggle: (Boolean) -> Unit
    ): View = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = ui.dp(56)
        setPadding(0, ui.dp(6), 0, ui.dp(6))

        val textCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = ui.dp(10)
            }
            addView(ui.smallText(title, ui.paper, bold = true))
            addView(TextView(context).apply {
                text = subtitle
                setTextColor(ui.recovery)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            })
        }

        val sw = SwitchCompat(context).apply {
            isChecked = checked
            contentDescription = title
            minWidth = ui.dp(48)
            minHeight = ui.dp(48)
            setOnCheckedChangeListener { _, isChecked -> onToggle(isChecked) }
        }
        addView(textCol)
        addView(sw)
    }

    private fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
