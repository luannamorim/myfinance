package io.github.luannamorim.myfinance.ui.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.luannamorim.myfinance.testutil.PHONE_TALL
import io.github.luannamorim.myfinance.testutil.snapBothThemes
import io.github.luannamorim.myfinance.ui.theme.FinanceTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = PHONE_TALL)
class SettingsFlowTest {

    @get:Rule val compose = createComposeRule()

    @Test
    fun export_asksBeforeWritingUnencryptedData() {
        var exported = false
        compose.setContent { FinanceTheme { SettingsContent(SettingsUiState(loading = false), SettingsActions(onExport = { exported = true })) } }
        compose.onNodeWithText("Export CSV").performScrollTo().performClick()
        compose.onNodeWithText("Export unencrypted data?").assertIsDisplayed()
        compose.onNodeWithText("Export").performClick()
        assertEquals(true, exported)
    }

    @Test
    fun screenshots_privacyAndAbout() {
        compose.snapBothThemes("privacy") { PrivacyScreen(onBack = {}) }
    }

    @Test
    fun about_isACardInSettings() {
        compose.setContent { FinanceTheme { SettingsContent(SettingsUiState(loading = false, versionName = "1.0.0"), SettingsActions()) } }
        compose.onNodeWithText("Version 1.0.0").assertExists()
        compose.onNodeWithText("Developed by luannamorim").assertExists()
        compose.onNodeWithText("Source code", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Version, licenses and data sources").assertDoesNotExist()
    }
}
