package com.example

import com.example.domain.clipboard.ContentClassifier
import com.example.domain.clipboard.SensitiveContentDetector
import com.example.domain.model.ClipType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentClassifierAndSensitiveTest {

    private val classifier = ContentClassifier()
    private val sensitiveDetector = SensitiveContentDetector()

    @Test
    fun `classifies urls emails phones code and plain text accurately`() {
        assertEquals(ClipType.LINK, classifier.classify("https://developer.android.com/compose"))
        assertEquals(ClipType.LINK, classifier.classify("www.material.io/blog"))
        assertEquals(ClipType.EMAIL, classifier.classify("architect@clipvault.dev"))
        assertEquals(ClipType.PHONE, classifier.classify("+1 (415) 555-0199"))
        assertEquals(ClipType.CODE, classifier.classify("{\"vault\":\"ClipVault\",\"offline\":true}"))
        assertEquals(
            ClipType.CODE,
            classifier.classify("fun greet(name: String) {\n    println(name)\n}"),
        )

        // Low-confidence strings must remain TEXT without misclassification
        assertEquals(ClipType.TEXT, classifier.classify("Meeting scheduled for 2026-11-27 at noon."))
        assertEquals(ClipType.TEXT, classifier.classify("2026-11-27"))
        assertEquals(ClipType.TEXT, classifier.classify("192.168.1.1"))
        assertEquals(ClipType.TEXT, classifier.classify("Check file.txt later"))
    }

    @Test
    fun `classifies image and file mime metadata`() {
        assertEquals(ClipType.IMAGE, classifier.classify("photo", mimeType = "image/png"))
        assertEquals(ClipType.IMAGE, classifier.classify("photo", hasImageUri = true))
        assertEquals(ClipType.FILE, classifier.classify("content://doc/1", hasFileUri = true))
    }

    @Test
    fun `detects sensitive private keys tokens payment cards otps and passwords`() {
        assertTrue(
            sensitiveDetector.assess("-----BEGIN RSA PRIVATE KEY-----\nMIIE...").isSensitive,
        )
        assertTrue(
            sensitiveDetector.assess("sk_" + "live_51N9x8aK2mP7qR4tV6wY0zB3c").isSensitive,
        )
        assertTrue(
            sensitiveDetector.assess("ghp_" + "aBcDeFgHiJkLmNoPqRsTuVwXyZ123456").isSensitive,
        )
        // Standard Luhn-valid test Visa number (4111...)
        val cardResult = sensitiveDetector.assess("4111 1111 1111 1111")
        assertTrue(cardResult.isSensitive)
        assertEquals("Payment card number", cardResult.reason)
        assertEquals("•••• •••• •••• 1111", sensitiveDetector.maskPreview("4111 1111 1111 1111", cardResult.reason))

        // Invalid Luhn number should NOT trigger false positive
        assertFalse(sensitiveDetector.assess("4111 1111 1111 1112").isSensitive)

        assertTrue(sensitiveDetector.assess("Your verification code is 482910").isSensitive)
        assertTrue(sensitiveDetector.assess("482 910").isSensitive)
        assertTrue(sensitiveDetector.assess("password=MyVaultPass!99").isSensitive)
        assertTrue(sensitiveDetector.assess("Tr0ub4dor&3!xK").isSensitive)

        // System-marked sensitive flag from Android 13+ must always be honored
        val sysResult = sensitiveDetector.assess("ordinary text", isSystemMarkedSensitive = true)
        assertTrue(sysResult.isSensitive)
        assertEquals("Marked sensitive by Android", sysResult.reason)

        // Regular prose or URLs must NOT be flagged sensitive
        assertFalse(sensitiveDetector.assess("https://developer.android.com/develop/ui/compose").isSensitive)
        assertFalse(sensitiveDetector.assess("Buy groceries: apples, bread, olive oil").isSensitive)
    }
}
