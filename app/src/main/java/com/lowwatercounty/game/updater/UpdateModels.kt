package com.lowwatercounty.game.updater

data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val applicationId: String,
    val minSdk: Int,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val sha256: String,
    val releaseNotes: String
) {
    fun sizeMbFormatted(): String =
        String.format(java.util.Locale.US, "%.1f", apkSizeBytes.toDouble() / (1024.0 * 1024.0))
}

sealed class UpdateUiState {
    data class Idle(
        val installedVersionName: String,
        val installedVersionCode: Int
    ) : UpdateUiState()

    data object Checking : UpdateUiState()

    data class UpToDate(
        val installedVersionName: String,
        val installedVersionCode: Int
    ) : UpdateUiState()

    data class Available(
        val manifest: UpdateManifest,
        val apkDownloadUrl: String,
        val tagName: String
    ) : UpdateUiState()

    data class Downloading(
        val manifest: UpdateManifest,
        val bytesDownloaded: Long,
        val totalBytes: Long
    ) : UpdateUiState() {
        val percent: Int
            get() = if (totalBytes <= 0L) 0 else ((bytesDownloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
    }

    data class Verifying(val manifest: UpdateManifest) : UpdateUiState()

    data class PermissionNeeded(
        val manifest: UpdateManifest,
        val stagedApkPath: String
    ) : UpdateUiState()

    data class ReadyToInstall(
        val manifest: UpdateManifest,
        val stagedApkPath: String,
        val awaitingForegroundResume: Boolean
    ) : UpdateUiState()

    data class Installing(val manifest: UpdateManifest) : UpdateUiState()

    data class Declined(val manifest: UpdateManifest) : UpdateUiState()

    data class Failed(
        val message: String,
        val isOffline: Boolean = false,
        val isRateLimited: Boolean = false,
        val canRetry: Boolean = true
    ) : UpdateUiState()
}
