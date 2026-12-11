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
import com.lowwatercounty.game.sim.AppLang
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.L10n
import com.lowwatercounty.game.updater.UpdateUiState

object SettingsScreenBuilder {

    data class Callbacks(
        val onBack: () -> Unit,
        val onCheckUpdates: () -> Unit,
        val onStartUpdate: () -> Unit,
        val onCancelOrLater: () -> Unit,
        val onOpenInstallSettings: () -> Unit,
        val onContinueInstall: () -> Unit,
        val onLanguageChanged: (AppLang) -> Unit,
        val onPrefsChanged: () -> Unit,
        val onExportPerfLog: () -> Unit,
        val onExitToTitle: (() -> Unit)? = null,
        val onSecretVersionTap: () -> Unit = {}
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

        // Header
        root.addView(ui.subCard(ui.cardDark, ui.borderDim, paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
            addView(ui.iconTextRow("runtime/ui/ic_settings_24.png", L10n.t("Settings & Updates", "Pengaturan & Update"), ui.amber, bold = true))
            addView(
                ui.smallText(
                    "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · Save schema v${state.schemaVersion}",
                    ui.recovery
                ).apply {
                    setOnClickListener { cb.onSecretVersionTap() }
                }
            )
        })

        // Language Toggle (Bahasa Indonesia / English US)
        root.addView(ui.subCard(ui.cardDark, ui.amber, paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
            addView(ui.sectionHeader(L10n.t("Language / Bahasa", "Bahasa / Language")))
            val currentIdx = if (prefs.language == AppLang.ID) 0 else 1
            addView(
                ui.segmentedTabs(
                    labels = listOf("Bahasa Indonesia", "English (US)"),
                    selectedIndex = currentIdx
                ) { idx ->
                    val chosen = if (idx == 0) AppLang.ID else AppLang.EN
                    if (prefs.language != chosen) {
                        prefs.language = chosen
                        L10n.lang = chosen
                        cb.onLanguageChanged(chosen)
                    }
                }
            )
        })

        // Game Updates Card (PRD Section 11)
        root.addView(ui.subCard(ui.cardDark, ui.borderDim, paddingH = 10, paddingV = 8, bottomMarginDp = 6).apply {
            addView(ui.sectionHeader(L10n.t("Game updates (Auto-Update)", "Pembaruan Game (Auto-Update)")))

            val online = isOnline(context)
            val netIcon = if (online) "runtime/ui/ic_update_24.png" else "runtime/ui/ic_offline_24.png"
            val netLabel = if (online) {
                "Online · GitHub (${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO})"
            } else {
                L10n.t("Offline · You can keep playing offline anytime.", "Offline · Game tetap bisa dimainkan tanpa internet.")
            }
            addView(ui.iconTextRow(netIcon, netLabel, if (online) ui.recovery else ui.alert))

            when (updateState) {
                is UpdateUiState.Idle -> {
                    addView(
                        ui.smallText(
                            L10n.t(
                                "Installed: v${updateState.installedVersionName} (Build ${updateState.installedVersionCode}). Signed APK updates keep your save intact.",
                                "Terpasang: v${updateState.installedVersionName} (Build ${updateState.installedVersionCode}). Update APK otomatis aman tanpa hapus save."
                            ),
                            ui.paper
                        )
                    )
                    addView(ui.primaryButton(L10n.t("Check for updates", "Cek Update Versi"), compact = true) { cb.onCheckUpdates() })
                }

                is UpdateUiState.Checking -> {
                    addView(ui.bodyText(L10n.t("Checking for updates…", "Memeriksa pembaruan…"), ui.amber, bold = true))
                    addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                        isIndeterminate = true
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ui.dp(14)
                        ).apply { bottomMargin = ui.dp(6) }
                    })
                    addView(ui.secondaryButton(L10n.t("Cancel", "Batal"), compact = true) { cb.onCancelOrLater() })
                }

                is UpdateUiState.UpToDate -> {
                    addView(
                        ui.iconTextRow(
                            "runtime/ui/ic_check_24.png",
                            L10n.t(
                                "You have the latest version (v${updateState.installedVersionName}, Build ${updateState.installedVersionCode}).",
                                "Versimu sudah paling baru (v${updateState.installedVersionName}, Build ${updateState.installedVersionCode})."
                            ),
                            ui.recovery,
                            bold = true
                        )
                    )
                    addView(ui.primaryButton(L10n.t("Check again", "Cek Lagi"), compact = true) { cb.onCheckUpdates() })
                }

                is UpdateUiState.Available -> {
                    val m = updateState.manifest
                    addView(ui.iconTextRow("runtime/ui/ic_update_24.png", L10n.t("Update available!", "Update tersedia!"), ui.amber, bold = true))
                    addView(ui.bodyText("v${m.versionName} (Build ${m.versionCode}) · ${m.sizeMbFormatted()} MB", ui.paper, bold = true))
                    if (m.releaseNotes.isNotBlank()) {
                        addView(ui.smallText(m.releaseNotes, ui.recovery))
                    }
                    addView(
                        ui.twoColumnRow(
                            ui.primaryButton(L10n.t("Update · ${m.sizeMbFormatted()} MB", "Update · ${m.sizeMbFormatted()} MB"), compact = true) { cb.onStartUpdate() },
                            ui.secondaryButton(L10n.t("Later", "Nanti"), compact = true) { cb.onCancelOrLater() },
                            bottomMarginDp = 0
                        )
                    )
                }

                is UpdateUiState.Downloading -> {
                    val dlMb = String.format(java.util.Locale.US, "%.1f", updateState.bytesDownloaded / (1024.0 * 1024.0))
                    val totMb = updateState.manifest.sizeMbFormatted()
                    addView(ui.bodyText("${L10n.t("Downloading…", "Mengunduh…")} ${updateState.percent}% ($dlMb / $totMb MB)", ui.amber, bold = true))
                    addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                        max = 100
                        progress = updateState.percent
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            ui.dp(16)
                        ).apply { bottomMargin = ui.dp(6) }
                    })
                    addView(ui.secondaryButton(L10n.t("Cancel", "Batal"), compact = true) { cb.onCancelOrLater() })
                }

                is UpdateUiState.Verifying -> {
                    addView(ui.bodyText(L10n.t("Verifying signature & SHA-256…", "Memverifikasi tanda tangan & SHA-256…"), ui.amber, bold = true))
                    addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                        isIndeterminate = true
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ui.dp(14))
                    })
                }

                is UpdateUiState.PermissionNeeded -> {
                    addView(ui.iconTextRow("runtime/ui/ic_warning_24.png", L10n.t("Allow unknown app installs in Android Settings.", "Izinkan instalasi aplikasi di Pengaturan Android."), ui.amber, bold = true))
                    addView(
                        ui.twoColumnRow(
                            ui.primaryButton(L10n.t("Open settings", "Buka Pengaturan"), compact = true) { cb.onOpenInstallSettings() },
                            ui.secondaryButton(L10n.t("Later", "Nanti"), compact = true) { cb.onCancelOrLater() },
                            bottomMarginDp = 0
                        )
                    )
                }

                is UpdateUiState.ReadyToInstall -> {
                    addView(ui.iconTextRow("runtime/ui/ic_check_24.png", "Ready: v${updateState.manifest.versionName} (Build ${updateState.manifest.versionCode})", ui.recovery, bold = true))
                    addView(
                        ui.twoColumnRow(
                            ui.primaryButton(L10n.t("Continue update", "Lanjut Install"), compact = true) { cb.onContinueInstall() },
                            ui.secondaryButton(L10n.t("Later", "Nanti"), compact = true) { cb.onCancelOrLater() },
                            bottomMarginDp = 0
                        )
                    )
                }

                is UpdateUiState.Installing -> {
                    addView(ui.bodyText(L10n.t("Confirm install in Android's prompt.", "Konfirmasi pemasangan di pop-up Android."), ui.amber, bold = true))
                }

                is UpdateUiState.Declined -> {
                    addView(ui.iconTextRow("runtime/ui/ic_warning_24.png", L10n.t("Installation declined.", "Instalasi dibatalkan."), ui.alert))
                    addView(ui.primaryButton(L10n.t("Retry", "Coba Lagi"), compact = true) { cb.onCheckUpdates() })
                }

                is UpdateUiState.Failed -> {
                    val icon = if (updateState.isOffline) "runtime/ui/ic_offline_24.png" else "runtime/ui/ic_warning_24.png"
                    addView(ui.iconTextRow(icon, updateState.message, ui.alert, bold = true))
                    if (updateState.canRetry) {
                        addView(ui.primaryButton(L10n.t("Retry", "Coba Lagi"), compact = true) { cb.onCheckUpdates() })
                    }
                }
            }
        })

        // Display & Audio toggles
        root.addView(ui.subCard(ui.cardDark, ui.borderDim, paddingH = 10, paddingV = 6, bottomMarginDp = 6).apply {
            addView(ui.sectionHeader(L10n.t("Display & Sound", "Tampilan & Suara")))
            addView(toggleRow(context, ui, L10n.t("Reduce motion", "Kurangi animasi"), L10n.t("Static rain, radio & water frames.", "Matikan animasi hujan, radio & air."), prefs.reduceMotion) {
                prefs.reduceMotion = it
                cb.onPrefsChanged()
            })
            addView(toggleRow(context, ui, L10n.t("Quick Mode (Skip minigames)", "Mode Cepat (Lewati minigame)"), L10n.t("Finish gathering/cooking instantly with normal yield.", "Selesaikan aksi langsung tanpa minigame (hasil normal)."), prefs.quickMinigames) {
                prefs.quickMinigames = it
                cb.onPrefsChanged()
            })
            addView(toggleRow(context, ui, L10n.t("Soundtrack (Music)", "Musik latar (Soundtrack)"), L10n.t("Title screen & valley acoustic BGM.", "Soundtrack menu utama & eksplorasi lembah."), prefs.musicEnabled) {
                prefs.musicEnabled = it
                cb.onPrefsChanged()
            })
            addView(toggleRow(context, ui, L10n.t("Sound effects", "Efek suara (SFX)"), L10n.t("Button, radio, build & loot cues.", "Suara tombol, radio, bangun & loot."), prefs.sfxEnabled) {
                prefs.sfxEnabled = it
                cb.onPrefsChanged()
            })
            addView(toggleRow(context, ui, L10n.t("Ambient sound", "Suara alam"), L10n.t("Location ambience loops.", "Suara suasana tiap lokasi."), prefs.ambientEnabled) {
                prefs.ambientEnabled = it
                cb.onPrefsChanged()
            })
            addView(toggleRow(context, ui, L10n.t("Local perf logs (opt-in)", "Log performa lokal"), L10n.t("Offline diagnostics only.", "Diagnostik offline lokal."), prefs.perfLoggingEnabled) {
                prefs.perfLoggingEnabled = it
                cb.onPrefsChanged()
            })
            if (prefs.perfLoggingEnabled) {
                addView(ui.secondaryButton(L10n.t("Export local performance log", "Ekspor log performa"), compact = true) { cb.onExportPerfLog() })
            }
        })

        if (cb.onExitToTitle != null) {
            root.addView(
                ui.twoColumnRow(
                    ui.secondaryButton(L10n.t("Save & Title Menu", "Ke Menu Utama"), compact = true) {
                        cb.onExitToTitle.invoke()
                    },
                    ui.primaryButton(L10n.t("Close", "Tutup"), compact = true) { cb.onBack() },
                    bottomMarginDp = 0
                )
            )
        } else {
            root.addView(ui.secondaryButton(L10n.t("Close", "Tutup"), compact = true) { cb.onBack() })
        }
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
        minimumHeight = ui.dp(46)
        setPadding(0, ui.dp(3), 0, ui.dp(3))

        val textCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = ui.dp(10)
            }
            addView(ui.bodyText(title, ui.paper, bold = true, sizeSp = 13.5f))
            addView(TextView(context).apply {
                text = subtitle
                setTextColor(ui.recovery)
                textSize = 11.5f
            })
        }

        val sw = SwitchCompat(context).apply {
            isChecked = checked
            contentDescription = title
            minWidth = ui.dp(48)
            minHeight = ui.dp(44)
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
