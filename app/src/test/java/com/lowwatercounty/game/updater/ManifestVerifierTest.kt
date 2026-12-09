package com.lowwatercounty.game.updater

import org.junit.Assert.*
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

class ManifestVerifierTest {

    private val validSha = "a".repeat(64)

    @Test
    fun acceptsValidHigherVersionManifestAndVerifiesEcdsaSignature() {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"))
        val pair = kpg.generateKeyPair()
        val pubB64 = Base64.getEncoder().encodeToString(pair.public.encoded)

        val json = """
            {
              "versionCode": 2,
              "versionName": "1.0.1",
              "applicationId": "com.lowwatercounty.game",
              "minSdk": 24,
              "apkFileName": "lowwater-universal.apk",
              "apkSizeBytes": 3145728,
              "sha256": "$validSha",
              "releaseNotes": "Bug fixes and map polish."
            }
        """.trimIndent()

        val sig = Signature.getInstance("SHA256withECDSA")
        sig.initSign(pair.private)
        sig.update(json.toByteArray(Charsets.UTF_8))
        val signatureBytes = sig.sign()

        assertTrue(ManifestVerifier.verifyEcdsaSignature(json.toByteArray(Charsets.UTF_8), signatureBytes, pubB64))
        // Tampered manifest fails signature check
        val tampered = json.replace("1.0.1", "1.0.9")
        assertFalse(ManifestVerifier.verifyEcdsaSignature(tampered.toByteArray(Charsets.UTF_8), signatureBytes, pubB64))

        val res = ManifestVerifier.parseAndValidateManifest(
            manifestJson = json,
            expectedAppId = "com.lowwatercounty.game",
            currentVersionCode = 1,
            deviceSdkInt = 24
        )
        assertTrue(res is ManifestCheckResult.ValidUpdate)
        val valid = res as ManifestCheckResult.ValidUpdate
        assertEquals(2, valid.manifest.versionCode)
        assertEquals("1.0.1", valid.manifest.versionName)
    }

    @Test
    fun rejectsEqualOrLowerVersionWrongPackageAndHighMinSdk() {
        val base = """
            {
              "versionCode": 1,
              "versionName": "1.0.0",
              "applicationId": "com.lowwatercounty.game",
              "minSdk": 24,
              "apkFileName": "lowwater-universal.apk",
              "apkSizeBytes": 2048000,
              "sha256": "$validSha",
              "releaseNotes": "Initial."
            }
        """.trimIndent()

        val equal = ManifestVerifier.parseAndValidateManifest(base, "com.lowwatercounty.game", 1, 24)
        assertTrue(equal is ManifestCheckResult.AlreadyCurrent)

        val lower = ManifestVerifier.parseAndValidateManifest(base, "com.lowwatercounty.game", 3, 24)
        assertTrue(lower is ManifestCheckResult.AlreadyCurrent)

        val wrongPkg = ManifestVerifier.parseAndValidateManifest(base.replace("com.lowwatercounty.game", "com.evil.clone"), "com.lowwatercounty.game", 0, 24)
        assertTrue(wrongPkg is ManifestCheckResult.Rejected)

        val highMinSdk = ManifestVerifier.parseAndValidateManifest(base.replace("\"minSdk\": 24", "\"minSdk\": 29"), "com.lowwatercounty.game", 0, 24)
        assertTrue(highMinSdk is ManifestCheckResult.Rejected)
    }
}
