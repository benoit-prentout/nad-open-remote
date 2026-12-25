package io.github.benoit_prentout.nadremote

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.platform.ViewRootForTest
import android.view.accessibility.AccessibilityNodeInfo
import android.os.Bundle
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.cos
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
class PanelTest {
    @get:Rule val ui = createComposeRule()
    private fun show(content: @Composable () -> Unit) = ui.setContent { FacadeTheme(FinishChoice.Graphite, content) }

    @Test fun buttonIsBigEnoughAndSaysItsState() {
        var clicks = 0
        show { PanelButton("MUTE", "Mute", { clicks++ }, state = "Off") }
        ui.onNodeWithContentDescription("Mute").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Off")).performClick()
        assertEquals(1, clicks)
    }

    @Test fun disabledButtonDoesNothing() {
        var clicks = 0
        show { PanelButton("MUTE", "Mute", { clicks++ }, enabled = false) }
        ui.onNodeWithContentDescription("Mute").assertIsNotEnabled().performClick()
        assertEquals(0, clicks)
    }

    private fun knob(value: Float?, enabled: Boolean, moves: MutableList<Float>) =
        show { VolumeKnob(value, 12f, enabled, "Volume", { moves += it }, Modifier.size(220.dp)) }

    @Test fun knobIsAdjustableByScreenReaders() {
        val moves = mutableListOf<Float>()
        knob(-27f, true, moves)
        val node = ui.onNodeWithContentDescription("Volume")
        assertEquals(-27f, node.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current)
        node.performSemanticsAction(SemanticsActions.SetProgress) { it(-30f) }
        assertEquals(listOf(-30f), moves)
    }

    private fun quarterTurn() = ui.onNodeWithContentDescription("Volume").performTouchInput {
        fun at(deg: Int) = Math.toRadians(deg.toDouble()).let { Offset(centerX + 80f * cos(it).toFloat(), centerY + 80f * sin(it).toFloat()) }
        down(at(-90)); for (d in -85..0 step 5) moveTo(at(d)); up()
    }

    @Test fun turningRightGoesUp() {
        val moves = mutableListOf<Float>()
        knob(-50f, true, moves); quarterTurn()
        assertTrue("$moves", moves.isNotEmpty() && moves.last() > -50f && moves == moves.sorted())
    }

    @Test fun disabledOrUnknownKnobDoesNothing() {
        val moves = mutableListOf<Float>()
        knob(-50f, false, moves); quarterTurn()
        ui.onNodeWithContentDescription("Volume").assertIsNotEnabled()
        assertTrue(SemanticsActions.SetProgress !in ui.onNodeWithContentDescription("Volume").fetchSemanticsNode().config)
        assertEquals(emptyList<Float>(), moves)
    }

    @Test fun unknownVolumeDoesNotMove() {
        val moves = mutableListOf<Float>()
        knob(null, true, moves); quarterTurn()
        assertEquals(emptyList<Float>(), moves)
    }

    /** The real action behind a TalkBack swipe, not SetProgress called directly. */
    @Test fun oneScreenReaderSwipeIsOneDb() {
        val moves = mutableListOf<Float>()
        knob(-40f, true, moves)
        val node = ui.onNodeWithContentDescription("Volume").fetchSemanticsNode(); val view = (node.root as ViewRootForTest).view
        for (action in listOf(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD))
            ui.runOnUiThread { view.accessibilityNodeProvider.performAction(node.id, action, Bundle()) }
        assertEquals(listOf(-39f, -41f), moves)
    }

    @Test fun fingerRestingWhileTheAmpIsTurnedDownDoesNotJumpBackUp() {
        val moves = mutableListOf<Float>(); var value by mutableStateOf(-20f)
        show { VolumeKnob(value, 12f, true, "Volume", { moves += it; value = it }, Modifier.size(220.dp)) }
        val knob = ui.onNodeWithContentDescription("Volume")
        fun TouchInjectionScope.at(deg: Int) = Math.toRadians(deg.toDouble()).let { Offset(centerX + 80f * cos(it).toFloat(), centerY + 80f * sin(it).toFloat()) }
        knob.performTouchInput { down(at(-90)); for (d in -85..-40 step 5) moveTo(at(d)) }
        ui.runOnIdle { value = -50f; moves.clear() } // someone at the amp
        knob.performTouchInput { advanceEventTime(1500); for (d in -35..0 step 5) moveTo(at(d)); up() }
        assertTrue("$moves", moves.isNotEmpty() && moves.all { it in -50f..-40f })
    }
}
