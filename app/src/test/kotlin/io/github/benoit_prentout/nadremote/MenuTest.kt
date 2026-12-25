package io.github.benoit_prentout.nadremote

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w392dp-h844dp-xhdpi")
class MenuTest {
    @get:Rule val ui = createComposeRule()
    private val calls = Calls()
    private var closed = 0
    private val on = arrayOf("Power" to "On", "Model" to "NADC338", "Version" to "V1.2", "AutoSense" to "On", "AutoStandby" to "Off", "Brightness" to "2")

    private fun menu(amp: Amp = ampWith(*on)) = ui.setContent { FacadeTheme(FinishChoice.Graphite) { MenuScreen(amp, calls.actions) { closed++ } } }
    private fun text(t: String) = ui.onNodeWithText(t).performScrollTo()

    @Test fun fourSections() {
        menu()
        val headings = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        listOf("Amp", "App", "Advanced", "About").forEach { ui.onNode(hasText(it) and headings).performScrollTo().assertIsDisplayed() }
    }

    @Test fun choosesTheSourceLayout() {
        menu()
        text("In the display").assertIsSelected(); text("One button per source").performClick()
        assertEquals(listOf("sources Buttons"), calls.log)
    }

    @Test fun choosesAFinish() {
        menu()
        text("Pure black").performClick()
        assertEquals(listOf("finish Black"), calls.log)
    }

    @Test fun ampSettings() {
        menu()
        text("Auto-sense").performClick(); text("Mid").assertIsSelected(); text("Low").performClick()
        assertEquals(listOf("AutoSense=Off", "Brightness=1"), calls.log)
    }

    private fun ampSettingsAreOff(amp: Amp) {
        menu(amp)
        listOf("Auto-sense", "Auto standby", "Low").forEach { text(it).assertIsNotEnabled() }
        text("Choose another amp").assertIsEnabled()
    }
    @Test fun ampSettingsOffInStandby() = ampSettingsAreOff(ampWith(*on, "Power" to "Off"))
    @Test fun ampSettingsOffWithoutConnection() = ampSettingsAreOff(ampWith(*on, connected = false))

    @Test fun anotherAmpClosesTheMenu() {
        menu()
        text("Choose another amp").performClick()
        assertEquals(listOf("forget"), calls.log); assertEquals(1, closed)
    }

    @Test fun updateIsAtTheTopAndLightsTheMenuButton() {
        val amp = ampWith(*on).apply { update = Release("v9.9.9", "https://example.org") }
        ui.setContent { FacadeTheme(FinishChoice.Graphite) { App(amp, calls.actions) } }
        ui.onNodeWithContentDescription("Settings").assert(hasStateDescription("Version v9.9.9 is available.")).performClick()
        ui.onNodeWithText("Version v9.9.9 is available.").assertIsDisplayed() // without scrolling
        ui.onNodeWithText("Download").assertHasClickAction().performClick()
        assertEquals(listOf("open https://example.org"), calls.log)
    }

    @Test fun invitesToStarTheProject() {
        menu()
        text("This app is free and has no ads. If you like it, a star on GitHub helps other people find it.").assertIsDisplayed()
        text("★ Project on GitHub").performClick()
        assertEquals(listOf("open https://github.com/benoit-prentout/remote-for-nad-amps"), calls.log)
    }

    @Test fun systemBackClosesTheMenu() {
        var back: OnBackPressedDispatcherOwner? = null
        ui.setContent { back = LocalOnBackPressedDispatcherOwner.current; FacadeTheme(FinishChoice.Graphite) { App(ampWith(*on), calls.actions) } }
        ui.onNodeWithContentDescription("Settings").performClick()
        ui.onNodeWithText("Auto-sense").assertIsDisplayed()
        ui.runOnUiThread { back!!.onBackPressedDispatcher.onBackPressed() }
        ui.onNodeWithText("Auto-sense").assertDoesNotExist()
        ui.onNodeWithContentDescription("Power").assertIsDisplayed()
    }

    @Test fun backButtonClosesTheMenu() { menu(); ui.onNodeWithContentDescription("Back").performClick(); assertEquals(1, closed) }
}
