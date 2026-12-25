package io.github.benoit_prentout.nadremote

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private val NAMES = listOf("Streaming", "Bluetooth", "TV", "Phono", "Coax 1", "Coax 2", "Optical 1", "Optical 2")
private val COMMON = listOf("Power", "Settings", "Bass EQ", "Mute", "Volume")
private val STEPS = listOf("Volume down", "Volume up")

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w392dp-h844dp-xhdpi")
class RemoteTest {
    @get:Rule val ui = createComposeRule()
    private val calls = Calls()
    private var menu = 0

    private fun node(cd: String): SemanticsNodeInteraction = ui.onNodeWithContentDescription(cd)
    private fun show(vararg state: Pair<String, String>, layout: SourceLayout = SourceLayout.Display, connected: Boolean = true, limit: Float = 12f) {
        val amp = ampWith("Volume" to "-27.0", "Source" to "Wireless", "Mute" to "Off", "Bass" to "On", "Model" to "NADC338", "Power" to "On", *state, connected = connected, limit = limit)
        amp.sources = layout
        ui.setContent { FacadeTheme(FinishChoice.Graphite) { RemoteScreen(amp, calls.actions) { menu++ } } }
    }
    private fun display() = ui.onNode(hasContentDescription("Source:", substring = true) or hasContentDescription("Standby") or hasContentDescription("reconnecting", substring = true))
        .fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()

    @Test fun status() {
        assertEquals(AmpStatus.None, ampStatus(mapOf("Model" to "NADC338"), true))
        assertEquals(AmpStatus.On, ampStatus(mapOf("Power" to "On"), true))
        assertEquals(AmpStatus.Standby, ampStatus(mapOf("Power" to "Off"), true))
        assertEquals(AmpStatus.Lost, ampStatus(mapOf("Power" to "On"), false))
    }

    @Test fun model() { assertEquals("C 338", modelLabel("NADC338")); assertEquals("C 338", modelLabel(null)); assertEquals("T 778", modelLabel("T 778")) }

    @Test fun displayLayoutSelectsASource() {
        show()
        node("Bluetooth").assertIsSelected(); node("Phono").assertIsNotSelected().performClick()
        assertEquals(listOf("Source=Phono"), calls.log)
    }

    @Test fun stepButtonsAndToggles() {
        show()
        node("Volume down").performClick(); node("Volume up").performClick(); node("Mute").performClick(); node("Bass EQ").performClick(); node("Power").performClick()
        assertEquals(listOf("step -1.0", "step 1.0", "Mute=On", "Bass=Off", "Power=Off"), calls.log)
    }

    @Test fun buttonLayoutHasOneButtonPerSourceAndNoSteps() {
        show(layout = SourceLayout.Buttons)
        NAMES.forEach { if (it == "Bluetooth") node(it).assertIsSelected() else node(it).assertIsNotSelected() }
        STEPS.forEach { node(it).assertDoesNotExist() }
        node("Coax 2").performClick()
        assertEquals(listOf("Source=Coax2"), calls.log)
    }

    @Test fun standbyOnlyAllowsPowerAndMenu() {
        show("Power" to "Off")
        (NAMES + STEPS + "Bass EQ" + "Mute" + "Volume").forEach { node(it).assertIsNotEnabled() }
        assertEquals("Standby", display())
        node("Power").performClick(); node("Settings").performClick()
        assertEquals(listOf("Power=On"), calls.log); assertEquals(1, menu)
    }

    @Test fun lostConnectionOnlyAllowsMenu() {
        show(connected = false)
        (NAMES + STEPS + "Power" + "Bass EQ" + "Mute" + "Volume").forEach { node(it).assertIsNotEnabled() }
        assertTrue(display(), "reconnecting" in display())
        node("Settings").assertIsEnabled()
    }

    @Test fun aboveTheLimitShowsTheRealVolume() {
        show("Volume" to "-10.0", limit = -20f)
        node("-10.0 dB").assertIsDisplayed()
        assertTrue(display(), "Volume limit reached" in display())
    }

    @Test fun muted() {
        show("Mute" to "On")
        node("Muted").assertIsDisplayed()
        assertTrue(display(), "Muted" in display())
        node("Mute").performClick()
        assertEquals(listOf("Mute=Off"), calls.log)
    }

    @Test fun unknownSourceAndMissingValues() {
        show("Source" to "HDMI", "Volume" to "?")
        assertTrue(display(), "HDMI" in display())
        NAMES.forEach { node(it).assertIsNotSelected() }
        node("---").assertIsDisplayed()
    }

    private fun fitsWithoutScrolling(layout: SourceLayout) {
        show(layout = layout)
        val scroll = ui.onNode(hasScrollAction()).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertEquals(0f, scroll.maxValue())
        (NAMES + COMMON + if (layout == SourceLayout.Display) STEPS else emptyList()).forEach { node(it).assertIsDisplayed() }
    }
    @Test @Config(qualifiers = "en-w360dp-h740dp-xhdpi") fun displayLayoutFits() = fitsWithoutScrolling(SourceLayout.Display)
    @Test @Config(qualifiers = "en-w360dp-h740dp-xhdpi") fun buttonLayoutFits() = fitsWithoutScrolling(SourceLayout.Buttons)

    private fun reachableWhenTiny(layout: SourceLayout) {
        show(layout = layout)
        (NAMES + COMMON + if (layout == SourceLayout.Display) STEPS else emptyList()).forEach { node(it).performScrollTo().assertIsDisplayed() }
    }
    @Test @Config(qualifiers = "en-w320dp-h560dp-xhdpi", fontScale = 1.5f) fun displayLayoutReachableWhenTiny() = reachableWhenTiny(SourceLayout.Display)
    @Test @Config(qualifiers = "en-w320dp-h560dp-xhdpi", fontScale = 1.5f) fun buttonLayoutReachableWhenTiny() = reachableWhenTiny(SourceLayout.Buttons)

    @Test @Config(qualifiers = "en-w800dp-h360dp-land-xhdpi") fun landscapePutsVolumeOnTheRight() {
        show()
        val knob = node("Volume").assertIsDisplayed().getBoundsInRoot()
        NAMES.forEach { assertTrue(it, node(it).assertIsDisplayed().getBoundsInRoot().right <= knob.left) }
    }

    private fun smallLandscape() {
        show()
        val knob = node("Volume").getBoundsInRoot(); val r = (knob.right - knob.left).value / 2 - 6
        NAMES.forEach { assertTrue(it, node(it).getBoundsInRoot().right <= knob.left) }
        STEPS.forEach {
            val b = node(it).assertIsDisplayed().getBoundsInRoot()
            val gap = kotlin.math.hypot(((b.left + b.right) / 2 - (knob.left + knob.right) / 2).value, ((b.top + b.bottom) / 2 - (knob.top + knob.bottom) / 2).value) - r - 24
            assertTrue("$it: $gap dp from the knob", gap >= 0f)
        }
        ui.onNodeWithText("C 338").assertIsDisplayed()
    }
    @Test @Config(qualifiers = "en-w640dp-h336dp-land-xhdpi") fun smallLandscapeWithGestures() = smallLandscape()
    @Test @Config(qualifiers = "en-w592dp-h336dp-land-xhdpi") fun smallLandscapeWithButtons() = smallLandscape()
}
