package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipType
import com.example.domain.model.PendingSensitiveClip
import com.example.domain.model.QuickFilter
import com.example.domain.tools.QrCodeGenerator
import com.example.ui.screens.home.HomeScreen
import com.example.ui.state.ClipVaultEvent
import com.example.ui.state.ClipVaultUiState
import com.example.ui.theme.ClipVaultTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ClipVaultUiAndQrTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `home screen renders empty state and dispatches quick filter and sensitive events`() {
        val dispatched = mutableListOf<ClipVaultEvent>()

        composeTestRule.setContent {
            ClipVaultTheme {
                HomeScreen(
                    uiState = ClipVaultUiState(
                        isLoading = false,
                        clips = emptyList(),
                        pendingSensitiveClip = PendingSensitiveClip(
                            content = "4111 1111 1111 1111",
                            detectedType = ClipType.TEXT,
                            reason = "Payment card number",
                        ),
                    ),
                    onEvent = { dispatched.add(it) },
                    onOpenTools = {},
                    onOpenClipDetail = {},
                    onOpenClipEditor = {},
                    onRequestMoveClips = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("ClipVault").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pending_sensitive_banner").assertIsDisplayed()

        composeTestRule.onNodeWithTag("sensitive_discard_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(dispatched.any { it is ClipVaultEvent.DismissPendingSensitive })

        composeTestRule.onNodeWithTag("quick_filter_links").performClick()
        composeTestRule.waitForIdle()
        assertTrue(dispatched.any { it == ClipVaultEvent.SelectQuickFilter(QuickFilter.LINKS) })
    }

    @Test
    fun `home screen displays clip cards and triggers copy and pin intents`() {
        val dispatched = mutableListOf<ClipVaultEvent>()
        val sampleClip = ClipItem(
            id = 42L,
            title = "Android Compose Docs",
            content = "https://developer.android.com/compose",
            type = ClipType.LINK,
        )

        composeTestRule.setContent {
            ClipVaultTheme {
                HomeScreen(
                    uiState = ClipVaultUiState(
                        isLoading = false,
                        clips = listOf(sampleClip),
                    ),
                    onEvent = { dispatched.add(it) },
                    onOpenTools = {},
                    onOpenClipDetail = {},
                    onOpenClipEditor = {},
                    onRequestMoveClips = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("clip_card_42").assertIsDisplayed()
        composeTestRule.onNodeWithTag("clip_copy_42").performClick()
        composeTestRule.onNodeWithTag("clip_pin_42").performClick()
        composeTestRule.waitForIdle()

        assertEquals(ClipVaultEvent.CopyClip(sampleClip), dispatched[0])
        assertEquals(ClipVaultEvent.TogglePin(sampleClip), dispatched[1])
    }

    @Test
    fun `qr code generator produces valid bitmap and rejects invalid inputs`() {
        val generator = QrCodeGenerator()
        val result = generator.generate("https://m3.material.io", sizePx = 256)
        assertTrue(result.isSuccess)
        val bitmap = result.getOrThrow()
        assertEquals(256, bitmap.width)
        assertEquals(256, bitmap.height)

        assertTrue(generator.generate("   ").isFailure)
        assertTrue(generator.generate("x".repeat(QrCodeGenerator.MAX_QR_CHARACTERS + 1)).isFailure)
    }
}
