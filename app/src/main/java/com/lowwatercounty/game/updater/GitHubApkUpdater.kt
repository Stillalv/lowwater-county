package com.lowwatercounty.game.updater

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.Settings
import com.lowwatercounty.game.BuildConfig
import com.lowwatercounty.game.data.UserPrefs
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.HttpsURLConnection

class GitHubApkUpdater(
    private val context: Context,
    private val prefs: UserPrefs,
    private val onStateChanged: (UpdateUiState) -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private val cancelRequested = AtomicBoolean(false)

    private var currentState: UpdateUiState = UpdateUiState.Idle(
        installedVersionName = BuildConfig.VERSION_NAME,
        installedVersionCode = BuildConfig.VERSION_CODE
    )

    private var activeManifest: UpdateManifest? = null
    private var activeApkUrl: String? = null
    private var pendingConfirmIntent: Intent? = null
    private var isActivityForegrounded: Boolean = false
    private var hostActivity: Activity? = null

    init {
        InstallCallbackRegistry.setListener { event ->
            mainHandler.post { handleInstallStatusEvent(event) }
        }
    }

    fun getState(): UpdateUiState = currentState

    fun onActivityResumed(activity: Activity) {
        hostActivity = activity
        isActivityForegrounded = true

        val state = currentState
        if (state is UpdateUiState.PermissionNeeded) {
            if (canInstallPackages()) {
                commitStagedApk(state.manifest, File(state.stagedApkPath))
            }
        }
    }

    fun onActivityPaused() {
        isActivityForegrounded = false
    }

    fun destroy() {
        cancelRequested.set(true)
        InstallCallbackRegistry.setListener(null)
        hostActivity = null
        executor.shutdownNow()
    }

    fun checkForUpdates() {
        if (!isOnline()) {
            emit(
                UpdateUiState.Failed(
                    message = "You’re offline. You can keep playing.",
                    isOffline = true,
                    canRetry = true
                )
            )
            return
        }

        val now = System.currentTimeMillis()
        if (prefs.rateLimitRetryAfterMs > now) {
            emit(
                UpdateUiState.Failed(
                    message = "The release server is busy. Try again later.",
                    isRateLimited = true,
                    canRetry = true
                )
            )
            return
        }

        cancelRequested.set(false)
        emit(UpdateUiState.Checking)

        executor.execute {
            try {
                val releaseApiUrl =
                    "https://api.github.com/repos/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases/latest"
                val response = fetchHttpsBytes(releaseApiUrl, maxBytes = 256 * 1024, acceptJson = true)

                if (response.httpCode == 404) {
                    emit(
                        UpdateUiState.UpToDate(
                            installedVersionName = BuildConfig.VERSION_NAME,
                            installedVersionCode = BuildConfig.VERSION_CODE
                        )
                    )
                    return@execute
                }
                if (response.httpCode == 403 || response.httpCode == 429) {
                    val waitMs = response.retryAfterMs.coerceAtLeast(60_000L)
                    prefs.rateLimitRetryAfterMs = System.currentTimeMillis() + waitMs
                    emit(
                        UpdateUiState.Failed(
                            message = "The release server is busy. Try again later.",
                            isRateLimited = true,
                            canRetry = true
                        )
                    )
                    return@execute
                }
                if (response.httpCode !in 200..299) {
                    emit(
                        UpdateUiState.Failed(
                            message = "Could not reach the release server (HTTP ${response.httpCode}). Try again later.",
                            canRetry = true
                        )
                    )
                    return@execute
                }

                val releaseJson = JSONObject(String(response.body, Charsets.UTF_8))
                if (releaseJson.optBoolean("draft", true) || releaseJson.optBoolean("prerelease", true)) {
                    emit(
                        UpdateUiState.UpToDate(
                            installedVersionName = BuildConfig.VERSION_NAME,
                            installedVersionCode = BuildConfig.VERSION_CODE
                        )
                    )
                    return@execute
                }

                val tagName = releaseJson.optString("tag_name", "")
                val assets = releaseJson.optJSONArray("assets")
                var manifestUrl: String? = null
                var sigUrl: String? = null
                val apkUrls = mutableMapOf<String, String>()

                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        val name = a.optString("name", "")
                        val url = a.optString("browser_download_url", "")
                        when {
                            name == "update.json" -> manifestUrl = url
                            name == "update.json.sig" -> sigUrl = url
                            name.endsWith(".apk") -> apkUrls[name] = url
                        }
                    }
                }

                if (manifestUrl == null || sigUrl == null) {
                    emit(
                        UpdateUiState.Failed(
                            message = "This download could not be verified. Your current game is unchanged.",
                            canRetry = true
                        )
                    )
                    return@execute
                }

                val manifestResp = fetchHttpsBytes(manifestUrl, maxBytes = 64 * 1024, acceptJson = false)
                val sigResp = fetchHttpsBytes(sigUrl, maxBytes = 4 * 1024, acceptJson = false)
                if (manifestResp.httpCode !in 200..299 || sigResp.httpCode !in 200..299) {
                    emit(
                        UpdateUiState.Failed(
                            message = "This download could not be verified. Your current game is unchanged.",
                            canRetry = true
                        )
                    )
                    return@execute
                }

                // 1. Verify detached manifest signature with embedded release public key.
                val sigOk = ManifestVerifier.verifyEcdsaSignature(
                    manifestBytes = manifestResp.body,
                    signatureBytes = sigResp.body,
                    publicKeySpkiBase64 = BuildConfig.MANIFEST_PUBLIC_KEY_B64
                )
                if (!sigOk) {
                    emit(
                        UpdateUiState.Failed(
                            message = "This download could not be verified. Your current game is unchanged.",
                            canRetry = true
                        )
                    )
                    return@execute
                }

                // 2. Validate package ID, strict higher versionCode, minSdk, byte size, and SHA-256 format.
                val manifestText = String(manifestResp.body, Charsets.UTF_8)
                when (
                    val check = ManifestVerifier.parseAndValidateManifest(
                        manifestJson = manifestText,
                        expectedAppId = BuildConfig.APPLICATION_ID,
                        currentVersionCode = BuildConfig.VERSION_CODE,
                        deviceSdkInt = Build.VERSION.SDK_INT
                    )
                ) {
                    is ManifestCheckResult.AlreadyCurrent -> {
                        emit(
                            UpdateUiState.UpToDate(
                                installedVersionName = BuildConfig.VERSION_NAME,
                                installedVersionCode = BuildConfig.VERSION_CODE
                            )
                        )
                    }
                    is ManifestCheckResult.Rejected -> {
                        emit(
                            UpdateUiState.Failed(
                                message = "This download could not be verified. Your current game is unchanged.",
                                canRetry = true
                            )
                        )
                    }
                    is ManifestCheckResult.ValidUpdate -> {
                        val apkUrl = apkUrls[check.manifest.apkFileName]
                        if (apkUrl == null) {
                            emit(
                                UpdateUiState.Failed(
                                    message = "This download could not be verified. Your current game is unchanged.",
                                    canRetry = true
                                )
                            )
                            return@execute
                        }
                        activeManifest = check.manifest
                        activeApkUrl = apkUrl
                        emit(UpdateUiState.Available(check.manifest, apkUrl, tagName))
                    }
                }
            } catch (_: Exception) {
                val offline = !isOnline()
                emit(
                    UpdateUiState.Failed(
                        message = if (offline) {
                            "You’re offline. You can keep playing."
                        } else {
                            "Could not check for updates right now. Your current game is unchanged."
                        },
                        isOffline = offline,
                        canRetry = true
                    )
                )
            }
        }
    }

    fun startDownloadAndInstall() {
        val manifest = activeManifest ?: return
        val apkUrl = activeApkUrl ?: return
        if (!isOnline()) {
            emit(
                UpdateUiState.Failed(
                    message = "You’re offline. You can keep playing.",
                    isOffline = true,
                    canRetry = true
                )
            )
            return
        }

        // Check free storage (require 2x APK size + 4 MB safety margin)
        val stageDir = File(appContext.filesDir, "updates").apply { mkdirs() }
        val availableBytes = try {
            StatFs(stageDir.absolutePath).availableBytes
        } catch (_: Exception) {
            0L
        }
        val requiredBytes = manifest.apkSizeBytes * 2L + 4L * 1024L * 1024L
        if (availableBytes < requiredBytes) {
            emit(
                UpdateUiState.Failed(
                    message = "There isn’t enough storage for the update.",
                    canRetry = true
                )
            )
            return
        }

        cancelRequested.set(false)
        emit(UpdateUiState.Downloading(manifest, 0L, manifest.apkSizeBytes))

        executor.execute {
            val stagedFile = File(stageDir, "staged.apk")
            safeDelete(stagedFile)
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                val conn = openHttpsFollowingRedirects(apkUrl, acceptJson = false)
                try {
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        throw IllegalStateException("HTTP $code")
                    }
                    conn.inputStream.use { input ->
                        FileOutputStream(stagedFile).use { output ->
                            val buf = ByteArray(16 * 1024)
                            var lastUiMs = 0L
                            while (true) {
                                if (cancelRequested.get()) {
                                    throw InterruptedException("Canceled by user")
                                }
                                val read = input.read(buf)
                                if (read < 0) break
                                downloaded += read
                                if (downloaded > manifest.apkSizeBytes) {
                                    throw SecurityException("Download exceeded manifest byte count")
                                }
                                digest.update(buf, 0, read)
                                output.write(buf, 0, read)
                                val now = System.currentTimeMillis()
                                if (now - lastUiMs >= 150L || downloaded == manifest.apkSizeBytes) {
                                    lastUiMs = now
                                    emit(UpdateUiState.Downloading(manifest, downloaded, manifest.apkSizeBytes))
                                }
                            }
                        }
                    }
                } finally {
                    conn.disconnect()
                }

                if (cancelRequested.get()) {
                    safeDelete(stagedFile)
                    emit(UpdateUiState.Available(manifest, apkUrl, "v${manifest.versionName}"))
                    return@execute
                }

                emit(UpdateUiState.Verifying(manifest))

                // Verify exact byte count
                if (stagedFile.length() != manifest.apkSizeBytes) {
                    safeDelete(stagedFile)
                    emit(
                        UpdateUiState.Failed(
                            message = "This download could not be verified. Your current game is unchanged.",
                            canRetry = true
                        )
                    )
                    return@execute
                }

                // Verify SHA-256 digest
                val computedSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (!computedSha.equals(manifest.sha256, ignoreCase = true)) {
                    safeDelete(stagedFile)
                    emit(
                        UpdateUiState.Failed(
                            message = "This download could not be verified. Your current game is unchanged.",
                            canRetry = true
                        )
                    )
                    return@execute
                }

                // Verify APK package ID, versionCode, and attached signing certificate
                if (!verifyApkIdentityAndSigner(stagedFile, manifest)) {
                    safeDelete(stagedFile)
                    emit(
                        UpdateUiState.Failed(
                            message = "This download could not be verified. Your current game is unchanged.",
                            canRetry = true
                        )
                    )
                    return@execute
                }

                // Store release notes so next launch displays them once after install completes
                prefs.pendingInstallVersionCode = manifest.versionCode
                prefs.pendingInstallReleaseNotes = manifest.releaseNotes

                // Check install permission on Android 8+ (API 26+)
                if (!canInstallPackages()) {
                    emit(UpdateUiState.PermissionNeeded(manifest, stagedFile.absolutePath))
                    return@execute
                }

                commitStagedApk(manifest, stagedFile)
            } catch (_: InterruptedException) {
                safeDelete(stagedFile)
                emit(UpdateUiState.Available(manifest, apkUrl, "v${manifest.versionName}"))
            } catch (_: Exception) {
                safeDelete(stagedFile)
                val offline = !isOnline()
                emit(
                    UpdateUiState.Failed(
                        message = if (offline) {
                            "You’re offline. You can keep playing."
                        } else {
                            "This download could not be verified. Your current game is unchanged."
                        },
                        isOffline = offline,
                        canRetry = true
                    )
                )
            }
        }
    }

    fun cancelDownloadOrDismiss() {
        cancelRequested.set(true)
        pendingConfirmIntent = null
        safeDelete(File(File(appContext.filesDir, "updates"), "staged.apk"))
        emit(
            UpdateUiState.Idle(
                installedVersionName = BuildConfig.VERSION_NAME,
                installedVersionCode = BuildConfig.VERSION_CODE
            )
        )
    }

    fun openInstallPermissionSettings(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}")
            )
            activity.startActivity(intent)
        }
    }

    fun continuePendingInstall(activity: Activity) {
        val confirm = pendingConfirmIntent
        val manifest = activeManifest
        if (confirm != null && manifest != null) {
            pendingConfirmIntent = null
            emit(UpdateUiState.Installing(manifest))
            activity.startActivity(confirm)
            return
        }
        val state = currentState
        if (state is UpdateUiState.ReadyToInstall) {
            commitStagedApk(state.manifest, File(state.stagedApkPath))
        }
    }

    private fun commitStagedApk(manifest: UpdateManifest, stagedFile: File) {
        if (!stagedFile.exists()) {
            emit(
                UpdateUiState.Failed(
                    message = "Staged update file was removed. Check for updates again.",
                    canRetry = true
                )
            )
            return
        }
        emit(UpdateUiState.ReadyToInstall(manifest, stagedFile.absolutePath, awaitingForegroundResume = false))
        executor.execute {
            try {
                val installer = appContext.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                    setAppPackageName(BuildConfig.APPLICATION_ID)
                    setSize(stagedFile.length())
                }
                val sessionId = installer.createSession(params)
                installer.openSession(sessionId).use { session ->
                    FileInputStream(stagedFile).use { input ->
                        session.openWrite("lowwater_update.apk", 0, stagedFile.length()).use { out ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val r = input.read(buf)
                                if (r < 0) break
                                out.write(buf, 0, r)
                            }
                            session.fsync(out)
                        }
                    }

                    val callbackIntent = Intent(appContext, UpdateInstallReceiver::class.java)
                    val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                    } else {
                        PendingIntent.FLAG_UPDATE_CURRENT
                    }
                    val pi = PendingIntent.getBroadcast(appContext, sessionId, callbackIntent, flags)
                    session.commit(pi.intentSender)
                }
            } catch (e: Exception) {
                safeDelete(stagedFile)
                emit(
                    UpdateUiState.Failed(
                        message = "Could not open Android installer: ${e.message}. Your current game is unchanged.",
                        canRetry = true
                    )
                )
            }
        }
    }

    private fun handleInstallStatusEvent(event: InstallStatusEvent) {
        val manifest = activeManifest ?: return
        val stagedFile = File(File(appContext.filesDir, "updates"), "staged.apk")

        when (event.status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = event.confirmIntent
                if (confirm == null) {
                    safeDelete(stagedFile)
                    emit(UpdateUiState.Failed("Installer prompt unavailable. Try again later.", canRetry = true))
                    return
                }
                val act = hostActivity
                if (isActivityForegrounded && act != null && !act.isFinishing) {
                    emit(UpdateUiState.Installing(manifest))
                    act.startActivity(confirm)
                } else {
                    pendingConfirmIntent = confirm
                    emit(
                        UpdateUiState.ReadyToInstall(
                            manifest = manifest,
                            stagedApkPath = stagedFile.absolutePath,
                            awaitingForegroundResume = true
                        )
                    )
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                safeDelete(stagedFile)
                pendingConfirmIntent = null
                emit(
                    UpdateUiState.UpToDate(
                        installedVersionName = manifest.versionName,
                        installedVersionCode = manifest.versionCode
                    )
                )
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                safeDelete(stagedFile)
                pendingConfirmIntent = null
                emit(UpdateUiState.Declined(manifest))
            }
            else -> {
                safeDelete(stagedFile)
                pendingConfirmIntent = null
                val detail = event.message?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                emit(
                    UpdateUiState.Failed(
                        message = "Installation did not complete$detail. Your current game is unchanged.",
                        canRetry = true
                    )
                )
            }
        }
    }

    private fun verifyApkIdentityAndSigner(apkFile: File, manifest: UpdateManifest): Boolean {
        val pm = appContext.packageManager
        val archiveInfo: PackageInfo = getArchivePackageInfo(pm, apkFile.absolutePath) ?: return false
        if (archiveInfo.packageName != BuildConfig.APPLICATION_ID) return false

        val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            archiveInfo.versionCode
        }
        if (archiveVersionCode != manifest.versionCode) return false

        val archiveCerts = extractCertSha256Set(archiveInfo)
        if (archiveCerts.isEmpty()) return false

        val expectedCert = BuildConfig.RELEASE_CERT_SHA256.uppercase(java.util.Locale.US)
        if (expectedCert !in archiveCerts) return false

        // Also match currently installed app certificate so Android upgrade identity always aligns.
        val installedInfo = getInstalledPackageInfo(pm)
        val installedCerts = installedInfo?.let { extractCertSha256Set(it) } ?: emptySet()
        if (installedCerts.isNotEmpty() && installedCerts.intersect(archiveCerts).isEmpty()) {
            return false
        }
        return true
    }

    private fun getArchivePackageInfo(pm: PackageManager, path: String): PackageInfo? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    path,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNATURES)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun getInstalledPackageInfo(pm: PackageManager): PackageInfo? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    appContext.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(appContext.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(appContext.packageName, PackageManager.GET_SIGNATURES)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractCertSha256Set(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return emptySet()
            (if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
            else signingInfo.signingCertificateHistory) ?: signingInfo.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        } ?: return emptySet()

        return signatures.map { sig ->
            ManifestVerifier.sha256Hex(sig.toByteArray()).uppercase(java.util.Locale.US)
        }.toSet()
    }

    private fun canInstallPackages(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    private fun isOnline(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private data class HttpResponse(val httpCode: Int, val body: ByteArray, val retryAfterMs: Long)

    private fun fetchHttpsBytes(urlString: String, maxBytes: Int, acceptJson: Boolean): HttpResponse {
        val conn = openHttpsFollowingRedirects(urlString, acceptJson)
        try {
            val code = conn.responseCode
            val retryAfterMs = parseRetryAfterMs(conn)
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val out = ByteArrayOutputStream()
            if (stream != null) {
                stream.use { s ->
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val r = s.read(buf)
                        if (r < 0) break
                        total += r
                        if (total > maxBytes) throw SecurityException("Response too large")
                        out.write(buf, 0, r)
                    }
                }
            }
            return HttpResponse(code, out.toByteArray(), retryAfterMs)
        } finally {
            conn.disconnect()
        }
    }

    private fun openHttpsFollowingRedirects(startUrl: String, acceptJson: Boolean): HttpsURLConnection {
        var currentUrl = startUrl
        repeat(6) {
            val parsed = URL(currentUrl)
            if (!parsed.protocol.equals("https", ignoreCase = true)) {
                throw SecurityException("Refusing non-HTTPS URL")
            }
            val conn = (parsed.openConnection() as HttpsURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 25_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "LowwaterCounty-Android/${BuildConfig.VERSION_NAME}")
                if (acceptJson) {
                    setRequestProperty("Accept", "application/vnd.github+json")
                }
            }
            val code = conn.responseCode
            if (code in setOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Missing redirect Location")
                currentUrl = URL(parsed, loc).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    private fun parseRetryAfterMs(conn: HttpURLConnection): Long {
        val retryHeader = conn.getHeaderField("Retry-After")?.trim()?.toLongOrNull()
        if (retryHeader != null && retryHeader > 0) return retryHeader * 1000L
        val resetEpochSec = conn.getHeaderField("X-RateLimit-Reset")?.trim()?.toLongOrNull()
        if (resetEpochSec != null) {
            val diff = resetEpochSec * 1000L - System.currentTimeMillis()
            if (diff > 0) return diff.coerceAtMost(15 * 60 * 1000L)
        }
        return 60_000L
    }

    private fun safeDelete(file: File) {
        try {
            if (file.exists()) file.delete()
        } catch (_: Exception) {
        }
    }

    private fun emit(state: UpdateUiState) {
        currentState = state
        mainHandler.post { onStateChanged(state) }
    }
}
