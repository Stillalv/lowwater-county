package com.lowwatercounty.game.updater

import org.json.JSONObject
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

sealed class ManifestCheckResult {
    data class ValidUpdate(val manifest: UpdateManifest) : ManifestCheckResult()
    data class AlreadyCurrent(val manifest: UpdateManifest) : ManifestCheckResult()
    data class Rejected(val reason: String) : ManifestCheckResult()
}

object ManifestVerifier {

    private val hexRegex = Regex("^[0-9a-fA-F]{64}$")
    private val safeFileNameRegex = Regex("^[A-Za-z0-9._-]+\\.apk$")

    fun verifyEcdsaSignature(
        manifestBytes: ByteArray,
        signatureBytes: ByteArray,
        publicKeySpkiBase64: String
    ): Boolean {
        return try {
            val keyBytes = decodeBase64(publicKeySpkiBase64)
            val keySpec = X509EncodedKeySpec(keyBytes)
            val publicKey = KeyFactory.getInstance("EC").generatePublic(keySpec)
            val sig = Signature.getInstance("SHA256withECDSA")
            sig.initVerify(publicKey)
            sig.update(manifestBytes)
            sig.verify(signatureBytes)
        } catch (_: Exception) {
            false
        }
    }

    fun parseAndValidateManifest(
        manifestJson: String,
        expectedAppId: String,
        currentVersionCode: Int,
        deviceSdkInt: Int
    ): ManifestCheckResult {
        return try {
            val obj = JSONObject(manifestJson)
            val versionCode = obj.getInt("versionCode")
            val versionName = obj.getString("versionName").trim()
            val applicationId = obj.getString("applicationId").trim()
            val minSdk = obj.getInt("minSdk")
            val apkFileName = obj.getString("apkFileName").trim()
            val apkSizeBytes = obj.getLong("apkSizeBytes")
            val sha256 = obj.getString("sha256").trim().lowercase(java.util.Locale.US)
            val releaseNotes = obj.optString("releaseNotes", "").trim()

            if (applicationId != expectedAppId) {
                return ManifestCheckResult.Rejected("Package ID mismatch ($applicationId).")
            }
            if (versionName.isEmpty()) {
                return ManifestCheckResult.Rejected("Missing display versionName.")
            }
            if (minSdk > deviceSdkInt) {
                return ManifestCheckResult.Rejected("Requires Android API $minSdk (device is API $deviceSdkInt).")
            }
            if (!safeFileNameRegex.matches(apkFileName)) {
                return ManifestCheckResult.Rejected("Unsafe APK filename.")
            }
            if (apkSizeBytes <= 0L || apkSizeBytes > 120L * 1024L * 1024L) {
                return ManifestCheckResult.Rejected("Invalid APK byte size.")
            }
            if (!hexRegex.matches(sha256)) {
                return ManifestCheckResult.Rejected("Invalid SHA-256 digest in manifest.")
            }

            val manifest = UpdateManifest(
                versionCode = versionCode,
                versionName = versionName,
                applicationId = applicationId,
                minSdk = minSdk,
                apkFileName = apkFileName,
                apkSizeBytes = apkSizeBytes,
                sha256 = sha256,
                releaseNotes = releaseNotes
            )

            if (versionCode <= currentVersionCode) {
                ManifestCheckResult.AlreadyCurrent(manifest)
            } else {
                ManifestCheckResult.ValidUpdate(manifest)
            }
        } catch (e: Exception) {
            ManifestCheckResult.Rejected("Malformed manifest: ${e.message}")
        }
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * Pure-JVM Base64 decoder so ManifestVerifier runs cleanly in both Android API 24+ and JVM unit tests.
     */
    internal fun decodeBase64(input: String): ByteArray {
        val clean = input.replace("\n", "").replace("\r", "").replace(" ", "")
        val table = IntArray(256) { -1 }
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        for (i in chars.indices) table[chars[i].code] = i

        val out = java.io.ByteArrayOutputStream()
        var buffer = 0
        var bits = 0
        for (ch in clean) {
            if (ch == '=') break
            val v = if (ch.code < 256) table[ch.code] else -1
            if (v < 0) continue
            buffer = (buffer shl 6) or v
            bits += 6
            if (bits >= 8) {
                bits -= 8
                out.write((buffer ushr bits) and 0xFF)
            }
        }
        return out.toByteArray()
    }
}
