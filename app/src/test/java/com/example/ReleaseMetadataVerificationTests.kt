package com.example

import com.example.upgrade.SigningFingerprintVerifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReleaseMetadataVerificationTests {

    private val sha1 = "27AF7406C44CA522A7C1FB7CC2DDB7CDB0932F50"
    private val sha256 = "CCBE2BFA334C48F0EC64C0110C963EA73A73D479DA102432DCF4A56093E2B463"

    private fun releaseJson(
        buildResult: String = "VERIFIED_SUCCESS",
        verified: Boolean = true,
        permanentIdentity: Boolean = true
    ) = """
        {
          "applicationId": "com.aistudio.aetherai.qxrmvk",
          "buildType": "release",
          "versionName": "4.0.3",
          "versionCode": 5,
          "commitSha": "0123456789abcdef0123456789abcdef01234567",
          "sha1": "$sha1",
          "sha256": "$sha256",
          "isPermanentReleaseIdentity": $permanentIdentity,
          "buildResult": "$buildResult",
          "verified": $verified,
          "workflowName": "Build & Verify AETHER AI APK",
          "runId": 12345,
          "generatedAt": "2026-12-08T00:00:00Z"
        }
    """.trimIndent()

    @Test
    fun `accepts complete verified release metadata only`() {
        val result = SigningFingerprintVerifier.parseReleaseInfoJson(releaseJson())
        assertNotNull(result)
        assertEquals("com.aistudio.aetherai.qxrmvk", result?.applicationId)
        assertEquals(5L, result?.versionCode)
        assertEquals("VERIFIED_SUCCESS", result?.buildResult)
    }

    @Test
    fun `rejects debug artifacts even when signed by permanent identity`() {
        assertNull(
            SigningFingerprintVerifier.parseReleaseInfoJson(
                releaseJson(buildResult = "DEBUG_VERIFIED_SUCCESS")
            )
        )
    }

    @Test
    fun `rejects unverified or non permanent signing metadata`() {
        assertNull(SigningFingerprintVerifier.parseReleaseInfoJson(releaseJson(verified = false)))
        assertNull(SigningFingerprintVerifier.parseReleaseInfoJson(releaseJson(permanentIdentity = false)))
    }

    @Test
    fun `rejects missing required release metadata`() {
        val incomplete = """
            {"sha1":"$sha1","sha256":"$sha256","verified":true}
        """.trimIndent()
        assertNull(SigningFingerprintVerifier.parseReleaseInfoJson(incomplete))
    }
}
