package io.github.benoit_prentout.nadremote

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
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

    private fun amp(vararg state: Pair<String, String>, layout: SourceLayout = SourceLayout.Display, connected: Boolean = true, limit: Float = 12f) =
        ampWith("Volume" to "-27.0", "Source" to "Wireless", "Mute" to "Off", "Bass" to "On", "Model" to "NADC338", "Power" to "On", *state, connected = connected, limit = limit).apply { sources = layout }

    private fun remote(name: String, amp: Amp, finish: FinishChoice = FinishChoice.Graphite) = shoot(name, finish) { RemoteScreen(amp, Calls().actions) {} }

    @Test fun aGraphite() = remote("a-graphite", amp())
    @Test fun aBlack() = remote("a-black", amp(), FinishChoice.Black)
    @Test fun aLight() = remote("a-light", amp(), FinishChoice.Light)
    @Test fun bGraphite() = remote("b-graphite", amp(layout = SourceLayout.Buttons))
    @Test fun bBlack() = remote("b-black", amp(layout = SourceLayout.Buttons), FinishChoice.Black)
    @Test fun bLight() = remote("b-light", amp(layout = SourceLayout.Buttons), FinishChoice.Light)
    @Test fun standby() = remote("state-standby", amp("Power" to "Off"))
    @Test fun muted() = remote("state-muted", amp("Mute" to "On"))
    @Test fun limit() = remote("state-limit", amp("Volume" to "-10.0", limit = -20f))
    @Test @Config(qualifiers = "fr-w392dp-h844dp-xhdpi") fun lost() = remote("state-lost-fr", amp(connected = false))
    @Test fun unknownSource() = remote("state-unknown-source", amp("Source" to "HDMI", "Volume" to "?"))
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi") fun aSmall() = remote("size-a-360x740", amp())
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi") fun bSmall() = remote("size-b-360x740", amp(layout = SourceLayout.Buttons))
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi", fontScale = 1.5f) fun aBigFont() = remote("size-a-bigfont", amp())
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi", fontScale = 1.5f) fun bBigFont() = remote("size-b-bigfont", amp(layout = SourceLayout.Buttons))
    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi") fun aLandscape() = remote("size-a-landscape", amp())
    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi") fun bLandscape() = remote("size-b-landscape", amp(layout = SourceLayout.Buttons))
    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi") fun aTablet() = remote("size-a-tablet", amp())
    private fun connect(name: String, finish: FinishChoice = FinishChoice.Graphite, amp: Amp.() -> Unit) = shoot(name, finish) { ConnectScreen(Amp().apply(amp), Calls().actions) {} }
    @Test fun connectSearching() = connect("connect-searching") { scanning = true; message = R.string.searching }
    @Test @Config(qualifiers = "fr-w392dp-h844dp-xhdpi") fun connectNone() = connect("connect-none-fr", FinishChoice.Light) { message = R.string.none_found }
    @Test fun connectFound() = connect("connect-found", FinishChoice.Black) { found = linkedMapOf("192.168.1.30" to "NADC338", "192.168.1.31" to "NADT778") }
    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi") fun connectLandscape() = connect("connect-landscape") { host = "192.168.1.30" }
    private fun menu(name: String, finish: FinishChoice) = shoot(name, finish) {
        val amp = amp("Version" to "V1.2", "AutoSense" to "On", "AutoStandby" to "Off", "Brightness" to "2", "ControlStandby" to "On", "AnalogGain" to "0")
        amp.host = "192.168.1.30"; amp.version = "0.2.0"; amp.finish = finish
        MenuScreen(amp, Calls().actions) {}
    }
    @Test @Config(qualifiers = "w392dp-h2800dp-xhdpi") fun menuGraphite() = menu("menu-graphite", FinishChoice.Graphite)
    @Test @Config(qualifiers = "fr-w392dp-h2800dp-xhdpi") fun menuLightFr() = menu("menu-light-fr", FinishChoice.Light)
    @Test @Config(qualifiers = "fr-w360dp-h2800dp-xhdpi", fontScale = 1.5f) fun menuBigFont() = menu("menu-bigfont-fr", FinishChoice.Black)

    /** Launcher icon in a round and a square mask, themed icon, notification icon. */
    @Test fun icons() = shoot("icons") {
        Row(Modifier.background(Color(0xFF8899AA)).padding(16.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            for (shape in listOf(CircleShape, RoundedCornerShape(22.dp))) Box(Modifier.size(72.dp).clip(shape).background(colorResource(R.color.ic_launcher_background)), Alignment.Center) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(108.dp))
            }
            Box(Modifier.size(72.dp).clip(CircleShape).background(Color(0xFFD6E3FF)), Alignment.Center) { Image(painterResource(R.drawable.ic_launcher_monochrome), null, Modifier.requiredSize(108.dp)) }
            Image(painterResource(R.drawable.ic_stat_power), null, Modifier.size(24.dp))
        }
    }
    @Test @Config(qualifiers = "w640dp-h336dp-land-xhdpi") fun aSmallLandscape() = remote("size-a-small-landscape", amp())
    @Test @Config(qualifiers = "w592dp-h336dp-land-xhdpi") fun bSmallLandscape() = remote("size-b-small-landscape", amp(layout = SourceLayout.Buttons))
}
