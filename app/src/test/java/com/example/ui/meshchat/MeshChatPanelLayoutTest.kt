package com.example.ui.meshchat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class MeshChatPanelLayoutTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `mesh chat input bar and header remain clearly displayed in compact ime height`() {
        composeTestRule.setContent {
            Box(
                modifier = Modifier
                    .width(411.dp)
                    .height(320.dp)
            ) {
                MeshChatPanel(
                    officerNip = "197302182006041005",
                    officerName = "AHMAD HIDAYAT SYAH",
                    officerRole = "Petugas Lapangan TRC",
                    applySystemInsets = false,
                    isCompactImeMode = true
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("mesh_chat_panel").assertIsDisplayed()
        composeTestRule.onNodeWithText("MESH CHAT").assertIsDisplayed()
        composeTestRule.onNodeWithTag("input_mesh_chat_message").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_mesh_chat_send").assertIsDisplayed()

        // Verifikasi input bar tidak terbenam di bawah batas kotak 320.dp saat mengetik
        val panelBounds = composeTestRule.onNodeWithTag("mesh_chat_panel")
            .fetchSemanticsNode().boundsInRoot
        val inputNode = composeTestRule.onNodeWithTag("input_mesh_chat_message")
        inputNode.performTextInput("Lapor TRC siaga posko 1")
        composeTestRule.waitForIdle()

        val inputBounds = inputNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Input box must stay inside visible panel bounds (input.bottom=${inputBounds.bottom}, panel.bottom=${panelBounds.bottom})",
            inputBounds.top >= panelBounds.top && inputBounds.bottom <= panelBounds.bottom + 1f
        )
        composeTestRule.onNodeWithText("Lapor TRC siaga posko 1").assertIsDisplayed()
    }
}
