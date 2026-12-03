package com.antihb.ui.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.antihb.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun UI01_homeAndAddChoices() {
        compose.waitUntil(15000) { compose.onAllNodes(androidx.compose.ui.test.hasText("Add data")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Add data").assertIsDisplayed().performClick()
        compose.onNodeWithText("Add food").assertIsDisplayed()
        compose.onNodeWithText("Add drinks").assertIsDisplayed()
        compose.onNodeWithText("Add heartburn").assertIsDisplayed()
        compose.onNodeWithText("Back").performClick()
        compose.onNodeWithText("Dashboard").assertIsDisplayed()
        compose.onNodeWithText("Backup and restore").assertIsDisplayed()
    }
}
