package com.example

import com.example.domain.model.ClipType
import com.example.domain.tools.AutoRoutingEngine
import com.example.domain.tools.AutoRoutingRule
import com.example.domain.tools.DevCodecAndCryptoEngine
import com.example.domain.tools.MarkdownBlock
import com.example.domain.tools.RoutingMatchKind
import com.example.domain.tools.SnippetTemplateEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerToolsEnginesTest {

    private val codecEngine = DevCodecAndCryptoEngine()
    private val templateEngine = SnippetTemplateEngine()
    private val routingEngine = AutoRoutingEngine()

    @Test
    fun base64StandardAndUrlSafeRoundTripAndInvalidInput() {
        val sample = "ClipVault: 100% offline & local? yes+no/maybe== 🚀"
        val stdEncoded = codecEngine.encodeBase64(sample, urlSafe = false)
        assertEquals(sample, codecEngine.decodeBase64(stdEncoded).getOrThrow())

        val urlEncoded = codecEngine.encodeBase64(sample, urlSafe = true)
        assertFalse(urlEncoded.contains('+'))
        assertFalse(urlEncoded.contains('/'))
        assertFalse(urlEncoded.endsWith('='))
        assertEquals(sample, codecEngine.decodeBase64(urlEncoded).getOrThrow())

        assertTrue(codecEngine.decodeBase64("not@valid!base64").isFailure)
        assertTrue(codecEngine.decodeBase64("abcde").isFailure)
    }

    @Test
    fun urlAndHexCodecsRoundTripAndRejectMalformedHex() {
        val raw = "https://clipvault.local/search?q=hello world&tag=a+b"
        val encodedUrl = codecEngine.encodeUrl(raw)
        assertTrue(encodedUrl.contains("%20"))
        assertEquals(raw, codecEngine.decodeUrl(encodedUrl).getOrThrow())

        val hexText = "Vault#42"
        val hexSpaced = codecEngine.encodeHex(hexText, spaced = true)
        assertEquals("56 61 75 6c 74 23 34 32", hexSpaced)
        assertEquals(hexText, codecEngine.decodeHex(hexSpaced).getOrThrow())
        assertEquals(hexText, codecEngine.decodeHex("0x5661756c74233432").getOrThrow())

        assertTrue(codecEngine.decodeHex("abc").isFailure)
        assertTrue(codecEngine.decodeHex("zz").isFailure)
    }

    @Test
    fun cryptoHashesMatchKnownStandardTestVectors() {
        val hashes = codecEngine.computeHashes("hello")
        assertEquals(5, hashes.utf8Bytes)
        assertEquals("5d41402abc4b2a76b9719d911017c592", hashes.md5)
        assertEquals("aaf4c61ddcc5e8a2dabede0f3b482cd9aea9434d", hashes.sha1)
        assertEquals("2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824", hashes.sha256)
        assertEquals(128, hashes.sha512.length)
    }

    @Test
    fun regexEvaluationExtractsGroupsReplacementAndHandlesSyntaxErrors() {
        val eval = codecEngine.evaluateRegex(
            pattern = "([a-z]+)=(\\d+)",
            sampleText = "Items: foo=12, BAR=99, baz=7",
            ignoreCase = true,
            replacement = "$1:[$2]",
        )
        assertTrue(eval.isValid)
        assertEquals(3, eval.matches.size)
        assertEquals(listOf("foo", "12"), eval.matches[0].groups)
        assertEquals(listOf("BAR", "99"), eval.matches[1].groups)
        assertEquals("Items: foo:[12], BAR:[99], baz:[7]", eval.replacedText)

        val broken = codecEngine.evaluateRegex(pattern = "[unclosed", sampleText = "test")
        assertFalse(broken.isValid)
        assertNotNull(broken.errorMessage)
    }

    @Test
    fun markdownParserRecognizesHeadingsListsQuotesDividersAndCodeFences() {
        val md = """
            # Release Notes
            ## Highlights
            First line
            second line

            - Offline vault
            * Zero network permissions

            > Privacy first always

            ---

            ```kotlin
            val vault = "local"
            ```
        """.trimIndent()

        val blocks = codecEngine.parseMarkdown(md)
        assertEquals(
            listOf(
                MarkdownBlock.Heading(1, "Release Notes"),
                MarkdownBlock.Heading(2, "Highlights"),
                MarkdownBlock.Paragraph("First line second line"),
                MarkdownBlock.BulletItem("Offline vault"),
                MarkdownBlock.BulletItem("Zero network permissions"),
                MarkdownBlock.BlockQuote("Privacy first always"),
                MarkdownBlock.Divider,
                MarkdownBlock.CodeFence("kotlin", "val vault = \"local\""),
            ),
            blocks,
        )
    }

    @Test
    fun snippetTemplateExtractsDeduplicatedPlaceholdersAndExpandsBuiltIns() {
        val body = "Ticket {{id:101}} on {{iso_date}} for {{Owner:Alex}} ({{owner}}) ref={{uuid}} [{{missing}}]"
        val placeholders = templateEngine.extractPlaceholders(body)

        assertEquals(5, placeholders.size)
        assertEquals("id", placeholders[0].name)
        assertEquals("101", placeholders[0].defaultValue)
        assertFalse(placeholders[0].isBuiltIn)

        assertEquals("iso_date", placeholders[1].name)
        assertTrue(placeholders[1].isBuiltIn)

        assertEquals("Owner", placeholders[2].name)
        assertEquals("Alex", placeholders[2].defaultValue)

        assertEquals("uuid", placeholders[3].name)
        assertTrue(placeholders[3].isBuiltIn)

        val fixedMillis = 1_735_689_600_000L // 2025-01-01T00:00:00Z
        val rendered = templateEngine.render(
            body = body,
            values = mapOf("owner" to "Maya"),
            nowMillis = fixedMillis,
        )
        assertTrue(rendered.startsWith("Ticket 101 on 2025-01-01 for Maya (Maya) ref="))
        assertTrue(rendered.endsWith("[{{missing}}]"))
        assertFalse(rendered.contains("{{uuid}}"))
    }

    @Test
    fun autoRoutingEvaluatesAllMatchKindsPriorityOrderAndDisabledFlag() {
        val disabledRule = AutoRoutingRule(
            id = "r0",
            name = "Disabled Match",
            matchKindKey = RoutingMatchKind.KEYWORD_CONTAINS.key,
            pattern = "github",
            targetCollectionId = 99L,
            enabled = false,
        )
        val domainRule = AutoRoutingRule(
            id = "r1",
            name = "GitHub PRs",
            matchKindKey = RoutingMatchKind.DOMAIN_CONTAINS.key,
            pattern = "github.com, gitlab.com",
            targetCollectionId = 10L,
            autoPin = true,
        )
        val typeRule = AutoRoutingRule(
            id = "r2",
            name = "All Links",
            matchKindKey = RoutingMatchKind.CONTENT_TYPE.key,
            pattern = "LINK",
            targetCollectionId = 20L,
            autoFavorite = true,
        )
        val regexRule = AutoRoutingRule(
            id = "r3",
            name = "Invoice IDs",
            matchKindKey = RoutingMatchKind.REGEX_PATTERN.key,
            pattern = "INV-\\d{4}",
            targetCollectionId = 30L,
        )

        val rules = listOf(disabledRule, domainRule, typeRule, regexRule)

        val ghOutcome = routingEngine.evaluate(
            content = "Review https://api.github.com/repos/org/clipvault/pulls/42",
            detectedType = ClipType.LINK,
            rules = rules,
        )
        assertNotNull(ghOutcome)
        assertEquals("r1", ghOutcome!!.matchedRule.id)
        assertEquals(10L, ghOutcome.targetCollectionId)
        assertTrue(ghOutcome.autoPin)

        val otherLink = routingEngine.evaluate(
            content = "https://developer.android.com/compose",
            detectedType = ClipType.LINK,
            rules = rules,
        )
        assertNotNull(otherLink)
        assertEquals("r2", otherLink!!.matchedRule.id)
        assertTrue(otherLink.autoFavorite)

        val invoiceOutcome = routingEngine.evaluate(
            content = "Payment reference INV-2048 confirmed.",
            detectedType = ClipType.TEXT,
            rules = rules,
        )
        assertNotNull(invoiceOutcome)
        assertEquals("r3", invoiceOutcome!!.matchedRule.id)
        assertEquals(30L, invoiceOutcome.targetCollectionId)

        val noMatch = routingEngine.evaluate(
            content = "Just a plain note about groceries",
            detectedType = ClipType.TEXT,
            rules = rules,
        )
        assertNull(noMatch)
    }
}
