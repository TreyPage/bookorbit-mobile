package com.vangeaux.lagrange

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test

class NativeRequestsScrollInstrumentedTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun selectingFarDownResultsOpensDetailAndBackRestoresPosition() {
        val api = NativeServerApi { path, _, _ ->
            when {
                path.startsWith("/api/v1/metadata-fetch/stream?") -> (0 until 40).joinToString("\n\n") { index ->
                    """data: {"provider":"test","providerId":"$index","title":"Book $index"}"""
                }
                path == "/api/v1/book-requests/availability" ->
                    """[{"ownedBookId":null,"alreadySubscribed":false},{"ownedBookId":null,"alreadySubscribed":false}]"""
                else -> error("Unexpected path: $path")
            }
        }
        composeRule.setContent {
            BookOrbitTheme {
                NativeRequestsDialog(api, onClose = {})
            }
        }
        composeRule.onNodeWithTag("native-request-title").performTextInput("Book")
        composeRule.onNodeWithTag("native-request-search").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("native-request-results").performScrollToIndex(26)
        composeRule.onNodeWithTag("native-request-result-test-25").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("native-request-detail").assertIsDisplayed()
        composeRule.onNodeWithTag("native-request-submit").assertIsDisplayed()
        composeRule.onNodeWithTag("native-request-back-results").performClick()
        composeRule.onNodeWithTag("native-request-result-test-25").assertIsDisplayed()
        composeRule.onNodeWithTag("native-request-results").performScrollToIndex(40)
        composeRule.onNodeWithTag("native-request-result-test-39").assertIsDisplayed()
    }
}
