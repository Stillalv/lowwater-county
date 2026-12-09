package com.lowwatercounty.game.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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

        // Header with Back button
        root.addView(ui.panel().apply {
            addView(ui.iconTextRow("runtime/ui/ic_settings_24.png", "Settings & Updates", ui.amber, bold = true))
            addView(
                ui.bodyText(
                    "Installed version: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · Save schema v${state.schemaVersion}",
                    ui.recovery
                )
            )
            addView(ui.secondaryButton("Back to game") { cb.onBack() })
        })

        // Game Updates Card (PRD Section 11)
        root.addView(ui.panel().apply {
            addView(ui.sectionHeader("Game updates"))

            val online = isOnline(context)
            val netIcon = if (online) "runtime/ui/ic_update_24.png" else "runtime/ui/ic_offline_24.png"
            val netLabel = if (online) {
                "Online · Channel: GitHub (${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO})"
            } else {
                "Offline · You can keep playing offline anytime."
            }
            addView(ui.iconTextRow(netIcon, netLabel, if (online) ui.recovery else ui.alert))

            when (updateState) {
                is UpdateUiState.Idle -> {
                    addView(
                        ui.bodyText(
                            "Current build: v${updateState.installedVersionName} (versionCode ${updateState.installedVersionCode}). Signed APK updates install over your existing save without uninstalling."
                        )
                    )
                    addView(ui.primaryButton("Check for updates") { cb.onCheckUpdates() })
                    addView(ui.secondaryButton("Later") { cb.onBack() })
                }

                is UpdateUiState.Checking -> {
                    addView(ui.bodyText("Checking for updates…", ui.amber, bold = true))
                    addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                        isIndeterminate = true
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ui.dp(16)
                        ).apply { bottomMargin = ui.dp(8) }
                    })
                    addView(ui.secondaryButton("Later") { cb.onCancelOrLater() })
                }

                is UpdateUiState.UpToDate -> {
                    addView(
                        ui.iconTextRow(
                            "runtime/ui/ic_check_24.png",
                            "You have the latest version (v${updateState.installedVersionName}, Build ${updateState.installedVersionCode}).",
                            ui.recovery,
                            bold = true
                        )
                    )
                    addView(ui.primaryButton("Check for updates") { cb.onCheckUpdates() })
                    addView(ui.secondaryButton("Later") { cb.onBack() })
                }

                is UpdateUiState.Available -> {
                    val m = updateState.manifest
                    addView(ui.iconTextRow("runtime/ui/ic_update_24.png", "Update available", ui.amber, bold = true))
                    addView(
                        ui.bodyText(
                            "Version ${m.versionName} (Build ${m.versionCode}) · ${m.sizeMbFormatted()} MB",
                            ui.paper,
                            bold = true
                        )
                    )
                    if (m.releaseNotes.isNotBlank()) {
                        addView(ui.bodyText("Release notes:\n${m.releaseNotes}", ui.recovery))
                    }
                    addView(ui.primaryButton("Update · ${m.sizeMbFormatted()} MB") { cb.onStartUpdate() })
                    addView(ui.secondaryButton("Later") { cb.onCancelOrLater() })
                }

                is UpdateUiState.Downloading -> {
                    val dlMb = String.format(java.util.Locale.US, "%.1f", updateState.bytesDownloaded / (1024.0 * 1024.0))
                    val totMb = updateState.manifest.sizeMbFormatted()
                    addView(
                        ui.bodyText(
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
                            ui.dp(18)
                        ).apply { bottomMargin = ui.dp(8) }
                    })
                    addView(ui.secondaryButton("Cancel") { cb.onCancelOrLater() })
                }

                is UpdateUiState.Verifying -> {
                    addView(ui.bodyText("Checking the download… Verifying signature, SHA-256, and signing certificate.", ui.amber, bold = true))
                    addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                        isIndeterminate = true
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ui.dp(16)
                        ).apply { bottomMargin = ui.dp(8) }
                    })
                    addView(ui.secondaryButton("Cancel") { cb.onCancelOrLater() })
                }

                is UpdateUiState.PermissionNeeded -> {
                    addView(
                        ui.iconTextRow(
                            "runtime/ui/ic_warning_24.png",
                            "Allow installation from this source in Android settings to continue.",
                            ui.amber,
                            bold = true
                        )
                    )
                    addView(
                        ui.bodyText(
                            "After enabling \"Allow from this source\", press Back to return to Lowwater County and the verified update will resume."
                        )
                    )
                    addView(ui.primaryButton("Open settings") { cb.onOpenInstallSettings() })
                    addView(ui.secondaryButton("Later") { cb.onCancelOrLater() })
                }

                is UpdateUiState.ReadyToInstall -> {
                    addView(
                        ui.iconTextRow(
                            "runtime/ui/ic_check_24.png",
                            "Ready to install v${updateState.manifest.versionName} (Build ${updateState.manifest.versionCode})",
                            ui.recovery,
                            bold = true
                        )
                    )
                    if (updateState.awaitingForegroundResume) {
                        addView(ui.bodyText("Tap Continue update to open Android's installation confirmation."))
                        addView(ui.primaryButton("Continue update") { cb.onContinueInstall() })
                    } else {
                        addView(ui.bodyText("Opening Android's package installer…"))
                        addView(ui.primaryButton("Continue update") { cb.onContinueInstall() })
                    }
                    addView(ui.secondaryButton("Later") { cb.onCancelOrLater() })
                }

                is UpdateUiState.Installing -> {
                    addView(ui.bodyText("Confirm installation in Android's prompt for v${updateState.manifest.versionName}.", ui.amber, bold = true))
                    addView(ui.secondaryButton("Later") { cb.onCancelOrLater() })
                }

                is UpdateUiState.Declined -> {
                    addView(
                        ui.iconTextRow(
                            "runtime/ui/ic_warning_24.png",
                            "Installation was declined. Continue playing or try again later.",
                            ui.alert
                        )
                    )
                    addView(ui.primaryButton("Retry") { cb.onCheckUpdates() })
                    addView(ui.secondaryButton("Later") { cb.onCancelOrLater() })
                }

                is UpdateUiState.Failed -> {
                    val icon = if (updateState.isOffline) "runtime/ui/ic_offline_24.png" else "runtime/ui/ic_warning_24.png"
                    addView(ui.iconTextRow(icon, updateState.message, ui.alert, bold = true))
                    if (updateState.canRetry) {
                        addView(ui.primaryButton("Retry") { cb.onCheckUpdates() })
                    }
                    addView(ui.secondaryButton("Later") { cb.onCancelOrLater() })
                }
            }
        })

        // Accessibility, Help & Audio Controls
        root.addView(ui.panel().apply {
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
        root.addView(ui.panel().apply {
            addView(ui.sectionHeader("Save & privacy"))
            addView(
                ui.bodyText(
                    "Offline single-profile SQLite save. No account, no ads, no location access, and no background telemetry. Network is only used when you tap Check for updates."
                )
            )
            addView(toggleRow(context, ui, "Local performance logs (opt-in)", "Record save timings locally for playtesting.", prefs.perfLoggingEnabled) {
                prefs.perfLoggingEnabled = it
                cb.onPrefsChanged()
            })
            if (prefs.perfLoggingEnabled) {
                addView(ui.secondaryButton("Export local performance log") { cb.onExportPerfLog() })
            }
        })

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
                marginEnd = ui.dp(12)
            }
            addView(ui.bodyText(title, ui.paper, bold = true))
            addView(TextView(context).apply {
                text = subtitle
                setTextColor(ui.recovery)
                textSize = 14f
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
