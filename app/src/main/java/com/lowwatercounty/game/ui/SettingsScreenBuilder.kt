package com.lowwatercounty.game.ui

import android.content.Context
import android.content.res.ColorStateList
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import com.lowwatercounty.game.BuildConfig
import com.lowwatercounty.game.data.UserPrefs
import com.lowwatercounty.game.media.UiSfx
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
        val onVolumeChanged: () -> Unit = {},
        val onSfxPreview: () -> Unit = {},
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
                    addView(ui.progressBar(updateState.percent / 100f, ui.amber, heightDp = 12))
                    addView(ui.spacer(6))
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

        // Audio & Volume (0-100%) — all switches & sliders update LIVE IN-PLACE with ZERO rebuild/blink!
        root.addView(ui.subCard(ui.cardDark, ui.borderDim, paddingH = 10, paddingV = 7, bottomMarginDp = 6).apply {
            addView(ui.sectionHeader(L10n.t("Audio & Volume (0–100%)", "Audio & Volume (0–100%)")))
            addView(
                volumeChannelRow(
                    context = context,
                    ui = ui,
                    title = L10n.t("Soundtrack (Music)", "Musik latar (Soundtrack)"),
                    subtitle = L10n.t("Title & valley acoustic BGM.", "Soundtrack menu & eksplorasi."),
                    enabled = prefs.musicEnabled,
                    volumePct = prefs.musicVolume,
                    sliderDesc = "Music volume slider",
                    onToggleEnabled = { on ->
                        prefs.musicEnabled = on
                        if (on && prefs.musicVolume == 0) prefs.musicVolume = UserPrefs.DEFAULT_MUSIC_VOL
                        cb.onPrefsChanged()
                        ui.playUiSfx(if (on) UiSfx.TOGGLE_ON else UiSfx.TOGGLE_OFF)
                    },
                    onVolumeSlide = { pct ->
                        prefs.musicVolume = pct
                        if (pct > 0 && !prefs.musicEnabled) prefs.musicEnabled = true
                        cb.onVolumeChanged()
                    },
                    onVolumeStop = { cb.onPrefsChanged() }
                )
            )
            addView(
                volumeChannelRow(
                    context = context,
                    ui = ui,
                    title = L10n.t("Sound effects (SFX)", "Efek suara (SFX)"),
                    subtitle = L10n.t("Buttons, pack slots, cook & loot.", "Tombol, slot tas, masak & loot."),
                    enabled = prefs.sfxEnabled,
                    volumePct = prefs.sfxVolume,
                    sliderDesc = "SFX volume slider",
                    onToggleEnabled = { on ->
                        prefs.sfxEnabled = on
                        if (on && prefs.sfxVolume == 0) prefs.sfxVolume = UserPrefs.DEFAULT_SFX_VOL
                        cb.onPrefsChanged()
                        if (on) ui.playUiSfx(UiSfx.TOGGLE_ON)
                    },
                    onVolumeSlide = { pct ->
                        prefs.sfxVolume = pct
                        if (pct > 0 && !prefs.sfxEnabled) prefs.sfxEnabled = true
                        cb.onVolumeChanged()
                    },
                    onVolumeStop = { cb.onSfxPreview() }
                )
            )
            addView(
                volumeChannelRow(
                    context = context,
                    ui = ui,
                    title = L10n.t("Ambient sound", "Suara alam (Ambient)"),
                    subtitle = L10n.t("Location wind, river & rain loops.", "Suasana angin, sungai & hujan."),
                    enabled = prefs.ambientEnabled,
                    volumePct = prefs.ambientVolume,
                    sliderDesc = "Ambient volume slider",
                    onToggleEnabled = { on ->
                        prefs.ambientEnabled = on
                        if (on && prefs.ambientVolume == 0) prefs.ambientVolume = UserPrefs.DEFAULT_AMBIENT_VOL
                        cb.onPrefsChanged()
                        ui.playUiSfx(if (on) UiSfx.TOGGLE_ON else UiSfx.TOGGLE_OFF)
                    },
                    onVolumeSlide = { pct ->
                        prefs.ambientVolume = pct
                        if (pct > 0 && !prefs.ambientEnabled) prefs.ambientEnabled = true
                        cb.onVolumeChanged()
                    },
                    onVolumeStop = { cb.onPrefsChanged() }
                )
            )
        })

        // Display & Gameplay toggles — update LIVE IN-PLACE with ZERO blink!
        root.addView(ui.subCard(ui.cardDark, ui.borderDim, paddingH = 10, paddingV = 6, bottomMarginDp = 6).apply {
            addView(ui.sectionHeader(L10n.t("Display & Gameplay", "Tampilan & Gameplay")))
            addView(toggleRow(context, ui, L10n.t("Reduce motion", "Kurangi animasi"), L10n.t("Static rain, radio & water frames.", "Matikan animasi hujan, radio & air."), prefs.reduceMotion) {
                prefs.reduceMotion = it
                ui.playUiSfx(if (it) UiSfx.TOGGLE_ON else UiSfx.TOGGLE_OFF)
                cb.onPrefsChanged()
            })
            addView(toggleRow(context, ui, L10n.t("Quick Mode (Skip minigames)", "Mode Cepat (Lewati minigame)"), L10n.t("Finish gathering/cooking instantly with normal yield.", "Selesaikan aksi langsung tanpa minigame (hasil normal)."), prefs.quickMinigames) {
                prefs.quickMinigames = it
                ui.playUiSfx(if (it) UiSfx.TOGGLE_ON else UiSfx.TOGGLE_OFF)
                cb.onPrefsChanged()
            })

            val exportBtn = ui.secondaryButton(L10n.t("Export local performance log", "Ekspor log performa"), compact = true) {
                cb.onExportPerfLog()
            }.apply {
                visibility = if (prefs.perfLoggingEnabled) View.VISIBLE else View.GONE
            }
            addView(toggleRow(context, ui, L10n.t("Local perf logs (opt-in)", "Log performa lokal"), L10n.t("Offline diagnostics only.", "Diagnostik offline lokal."), prefs.perfLoggingEnabled) {
                prefs.perfLoggingEnabled = it
                exportBtn.visibility = if (it) View.VISIBLE else View.GONE
                ui.playUiSfx(if (it) UiSfx.TOGGLE_ON else UiSfx.TOGGLE_OFF)
                cb.onPrefsChanged()
            })
            addView(exportBtn)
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

    private fun volumeChannelRow(
        context: Context,
        ui: UiKit,
        title: String,
        subtitle: String,
        enabled: Boolean,
        volumePct: Int,
        sliderDesc: String,
        onToggleEnabled: (Boolean) -> Unit,
        onVolumeSlide: (Int) -> Unit,
        onVolumeStop: () -> Unit
    ): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, ui.dp(3), 0, ui.dp(5))

        var syncing = false
        val pctLabel = TextView(context).apply {
            text = if (enabled) "$volumePct%" else L10n.t("OFF", "MATI")
            setTextColor(if (enabled && volumePct > 0) ui.amber else ui.disabledText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            ui.applyFont(this, bold = true)
            gravity = Gravity.END
            minWidth = ui.dp(38)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = ui.dp(6) }
        }

        lateinit var slider: SeekBar
        val sw = SwitchCompat(context).apply {
            isChecked = enabled
            contentDescription = title
            minWidth = ui.dp(48)
            minHeight = ui.dp(40)
            setOnCheckedChangeListener { _, isChecked ->
                if (syncing) return@setOnCheckedChangeListener
                ui.haptic(this)
                if (isChecked && slider.progress == 0) {
                    syncing = true
                    slider.progress = 80
                    syncing = false
                }
                val cur = slider.progress
                slider.alpha = if (isChecked) 1f else 0.45f
                pctLabel.text = if (isChecked) "$cur%" else L10n.t("OFF", "MATI")
                pctLabel.setTextColor(if (isChecked && cur > 0) ui.amber else ui.disabledText)
                onToggleEnabled(isChecked)
            }
        }

        slider = SeekBar(context).apply {
            max = 100
            progress = volumePct.coerceIn(0, 100)
            contentDescription = sliderDesc
            alpha = if (enabled) 1f else 0.45f
            progressTintList = ColorStateList.valueOf(ui.amber)
            thumbTintList = ColorStateList.valueOf(ui.amber)
            progressBackgroundTintList = ColorStateList.valueOf(ui.borderDim)
            setPadding(ui.dp(6), ui.dp(4), ui.dp(6), ui.dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (!fromUser || syncing) return
                    if (progress > 0 && !sw.isChecked) {
                        syncing = true
                        sw.isChecked = true
                        syncing = false
                    }
                    alpha = if (sw.isChecked) 1f else 0.45f
                    pctLabel.text = if (sw.isChecked) "$progress%" else L10n.t("OFF", "MATI")
                    pctLabel.setTextColor(if (sw.isChecked && progress > 0) ui.amber else ui.disabledText)
                    onVolumeSlide(progress)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}

                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    onVolumeStop()
                }
            })
        }

        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = ui.dp(6)
                }
                addView(ui.bodyText(title, ui.paper, bold = true, sizeSp = 13f).apply {
                    (layoutParams as LinearLayout.LayoutParams).bottomMargin = ui.dp(1)
                })
                addView(TextView(context).apply {
                    text = subtitle
                    setTextColor(ui.recovery)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    ui.applyFont(this, bold = false)
                })
            })
            addView(pctLabel)
            addView(sw)
        }
        addView(topRow)
        addView(slider)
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
            addView(ui.bodyText(title, ui.paper, bold = true, sizeSp = 13.5f).apply {
                (layoutParams as LinearLayout.LayoutParams).bottomMargin = ui.dp(1)
            })
            addView(TextView(context).apply {
                text = subtitle
                setTextColor(ui.recovery)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                ui.applyFont(this, bold = false)
            })
        }

        val sw = SwitchCompat(context).apply {
            isChecked = checked
            contentDescription = title
            minWidth = ui.dp(48)
            minHeight = ui.dp(44)
            setOnCheckedChangeListener { _, isChecked ->
                ui.haptic(this)
                onToggle(isChecked)
            }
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
