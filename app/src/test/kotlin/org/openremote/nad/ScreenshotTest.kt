package org.openremote.nad

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Pictures to look at: ./gradlew :app:recordRoborazziDebug, then app/build/outputs/roborazzi/. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w392dp-h844dp-xhdpi")
class ScreenshotTest {
    @get:Rule val ui = createComposeRule()

    private fun shoot(name: String, finish: FinishChoice = FinishChoice.Graphite, content: @Composable () -> Unit) {
        ui.setContent { FacadeTheme(finish, content) }
        ui.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private fun parts(finish: FinishChoice) = shoot("parts-$finish", finish) {
        Faceplate {
            Column(Modifier.padding(24.dp), Arrangement.spacedBy(24.dp), Alignment.CenterHorizontally) {
                DisplayWindow(Modifier.fillMaxWidth().height(120.dp)) {
                    Legend("BLUETOOTH", true, Modifier.padding(20.dp)); Legend("MUTE", false, Modifier.padding(20.dp, 46.dp))
                    VolumeDigits(displayCells(-27f, false), true, Modifier.align(Alignment.CenterEnd).padding(end = 20.dp).size(170.dp, 72.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    PanelButton("BLUE", "a", {}, led = LedState.Blue); PanelButton("AMBER", "b", {}, led = LedState.Amber)
                    PanelButton("WHITE", "c", {}, led = LedState.White); PanelButton("MUTE", "d", {}); PanelButton("OFF", "e", {}, enabled = false)
                }
                VolumeKnob(-27f, 12f, true, "v", {}, Modifier.size(250.dp))
            }
        }
    }
    @Test fun partsGraphite() = parts(FinishChoice.Graphite)
    @Test fun partsBlack() = parts(FinishChoice.Black)
    @Test fun partsLight() = parts(FinishChoice.Light)
}
