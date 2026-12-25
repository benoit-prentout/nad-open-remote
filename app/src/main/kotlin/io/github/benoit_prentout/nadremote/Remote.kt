package io.github.benoit_prentout.nadremote

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp

enum class AmpStatus { On, Standby, Lost, None }

/** None until the amp has said whether it is on. */
fun ampStatus(s: Map<String, String>, connected: Boolean): AmpStatus = when {
    "Power" !in s -> AmpStatus.None
    !connected -> AmpStatus.Lost
    s["Power"] == "On" -> AmpStatus.On
    else -> AmpStatus.Standby
}

/** Sources inside the display, or one button each. */
enum class SourceLayout { Display, Buttons }

/** "NADC338" as printed on the amp: "C 338". Another brand of name is kept as is. */
fun modelLabel(model: String?): String = when {
    model == null -> "C 338"
    else -> Regex("NAD ?([A-Z]) ?([0-9].*)").matchEntire(model)?.let { "${it.groupValues[1]} ${it.groupValues[2]}" } ?: model
}

/** Protocol value, name for screen readers and settings, print on the panel. */
class Source(val key: String, val label: Int, val print: String)

val SOURCES = listOf(
    Source("Stream", R.string.src_stream, "STREAMING"), Source("Wireless", R.string.src_wireless, "BLUETOOTH"),
    Source("TV", R.string.src_tv, "TV"), Source("Phono", R.string.src_phono, "PHONO"),
    Source("Coax1", R.string.src_coax1, "COAX 1"), Source("Coax2", R.string.src_coax2, "COAX 2"),
    Source("Opt1", R.string.src_opt1, "OPT 1"), Source("Opt2", R.string.src_opt2, "OPT 2"),
)

private val KNOB_MIN = 180.dp
private val KNOB_MAX = 250.dp

/** The amp's front panel, stood upright. */
@Composable
fun RemoteScreen(amp: Amp, a: Actions, onMenu: () -> Unit) = Faceplate {
    val status = ampStatus(amp.s, amp.connected)
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
        val room = maxHeight
        val print = LocalDensity.current.fontScale.coerceIn(1f, 1.3f) // room taken by the prints
        if (maxWidth > room && maxWidth >= 560.dp) {
            val right = (min(maxWidth, 960.dp) - 76.dp) / 2.25f // width of the volume side
            val short = maxWidth < 760.dp
            Row(
                Modifier.widthIn(max = 960.dp).heightIn(max = 520.dp).fillMaxSize().padding(horizontal = 24.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1.25f).verticalScroll(rememberScrollState()).padding(4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Header(amp, a, status, onMenu, switches = true, shortTitle = short)
                    if (amp.sources == SourceLayout.Display) AmpDisplay(amp, a, status, withSources = true)
                    else { AmpDisplay(amp, a, status, withSources = false, compact = true); SourceButtons(amp, a, status) }
                }
                val knob = min(min(min(room, 520.dp) - 24.dp - 26.dp * print, KNOB_MAX), right - 50.dp) // clear of the corner buttons
                Volume(amp, a, status, knob, corners = amp.sources == SourceLayout.Display, Modifier.weight(1f))
            }
        } else {
            val inDisplay = amp.sources == SourceLayout.Display
            val others = if (inDisplay) 416.dp + 60.dp * print else 356.dp + 90.dp * print // everything but the knob, gaps included
            val knob = (room - others).coerceIn(KNOB_MIN, KNOB_MAX)
            Box(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.widthIn(max = 480.dp).fillMaxWidth().heightIn(min = min(room, 860.dp)).padding(start = 22.dp, end = 22.dp, top = 10.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Header(amp, a, status, onMenu, switches = false)
                    Gap()
                    AmpDisplay(amp, a, status, withSources = inDisplay)
                    Gap()
                    if (inDisplay) Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) { BassButton(amp, a, status); MuteButton(amp, a, status) }
                    else SourceButtons(amp, a, status)
                    Gap()
                    Volume(amp, a, status, knob, corners = true)
                }
            }
        }
    }
}

@Composable private fun Gap() = Spacer(Modifier.height(10.dp))

/** Power on the left, as on the amp; name; menu. [switches]: landscape also has Bass EQ and Mute here. */
@Composable
fun Header(amp: Amp, a: Actions, status: AmpStatus, onMenu: () -> Unit, switches: Boolean, shortTitle: Boolean = false) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Bottom) {
        val on = status == AmpStatus.On
        PanelButton(
            null, stringResource(R.string.cd_power), { a.send("Power", if (on) "Off" else "On") }, enabled = status == AmpStatus.On || status == AmpStatus.Standby,
            state = when (status) { AmpStatus.On -> stringResource(R.string.on); AmpStatus.Standby -> stringResource(R.string.standby); else -> stringResource(R.string.not_connected) },
            led = when (status) { AmpStatus.On -> LedState.Blue; AmpStatus.Standby -> LedState.Amber; AmpStatus.Lost -> LedState.BlueBlink; AmpStatus.None -> if (amp.looking) LedState.BlueBlink else LedState.Off },
        )
        Box(Modifier.weight(1f).heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) { PanelTitle(amp.s["Model"], shortTitle) }
        if (switches) { BassButton(amp, a, status); MuteButton(amp, a, status) }
        MenuButton(amp, onMenu)
    }

@Composable
fun PanelTitle(model: String?, short: Boolean = false) = Silk(
    buildAnnotatedString { if (!short) append(stringResource(R.string.panel_title) + " "); withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(modelLabel(model)) } },
    size = 15.sp,
)

/** Its light tells that a newer version is available. */
@Composable
fun MenuButton(amp: Amp, onMenu: () -> Unit) = PanelButton(
    stringResource(R.string.panel_menu), stringResource(R.string.settings), onMenu,
    state = amp.update?.let { stringResource(R.string.update_available_fmt, it.tag) }, led = if (amp.update != null) LedState.White else LedState.Off,
)

@Composable
private fun Toggle(amp: Amp, a: Actions, status: AmpStatus, key: String, print: Int, name: Int) = PanelButton(
    stringResource(print), stringResource(name), { a.send(key, if (amp.flag(key)) "Off" else "On") }, enabled = status == AmpStatus.On,
    state = stringResource(if (amp.flag(key)) R.string.on else R.string.off),
)
@Composable private fun BassButton(amp: Amp, a: Actions, status: AmpStatus) = Toggle(amp, a, status, "Bass", R.string.panel_bass, R.string.bass)
@Composable private fun MuteButton(amp: Amp, a: Actions, status: AmpStatus) = Toggle(amp, a, status, "Mute", R.string.panel_mute, R.string.mute)

/** State on the left, volume on the right, and the eight sources underneath when [withSources]. */
@Composable
private fun AmpDisplay(amp: Amp, a: Actions, status: AmpStatus, withSources: Boolean, compact: Boolean = false) {
    val on = status == AmpStatus.On; val lost = status == AmpStatus.Lost
    val muted = amp.flag("Mute"); val bass = amp.flag("Bass")
    val source = SOURCES.firstOrNull { it.key == amp.s["Source"] }
    val sourceName = source?.let { stringResource(it.label) } ?: amp.s["Source"] ?: "–"
    // Read out when it changes. The volume is left out: it has its own node, so that turning the knob does not talk without end.
    val spoken = when (status) {
        AmpStatus.On -> listOfNotNull(
            stringResource(R.string.cd_source_fmt, sourceName), if (muted) stringResource(R.string.muted) else null,
            if (bass) stringResource(R.string.bass) else null, if (amp.atLimit) stringResource(R.string.cd_limit) else null,
        ).joinToString()
        AmpStatus.Standby -> stringResource(R.string.standby)
        else -> stringResource(R.string.reconnecting)
    }
    DisplayWindow(Modifier.fillMaxWidth().semantics { contentDescription = spoken; liveRegion = LiveRegionMode.Polite }) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 16.dp, top = if (compact) 8.dp else 14.dp, bottom = if (compact) 4.dp else 10.dp)) {
                Column(Modifier.weight(1f).heightIn(min = 82.dp).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (lost) Legend(stringResource(R.string.panel_reconnecting), true)
                    Column(Modifier.alpha(if (lost) 0.4f else 1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (status != AmpStatus.Standby) {
                            // the source list below already tells a known source
                            if (!withSources || source == null) amp.s["Source"]?.let { Legend(source?.print ?: it, true) }
                            if (!lost) for ((print, lit) in listOf(R.string.panel_bass to bass, R.string.panel_mute to muted, R.string.panel_limit to amp.atLimit))
                                if (lit || (withSources && source != null)) Legend(stringResource(print), lit)
                        }
                    }
                }
                Column(Modifier.alpha(if (lost) 0.4f else 1f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val db = amp.shownVolume
                    val said = if (muted) stringResource(R.string.muted) else db?.let { "${formatDb(it)} dB" } ?: "---"
                    VolumeDigits(displayCells(db, muted), status != AmpStatus.Standby, Modifier.size(168.dp, 66.dp).semantics { if (on) contentDescription = said })
                    if (status != AmpStatus.Standby) Legend(stringResource(R.string.panel_db), !muted && db != null, Modifier.padding(end = 6.dp).clearAndSetSemantics {})
                }
            }
            if (withSources) SOURCES.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp).alpha(if (on) 1f else 0.4f)) {
                    row.forEach { s -> SourceName(s, (on || lost) && s.key == amp.s["Source"], on, Modifier.weight(1f)) { a.send("Source", s.key) } }
                }
            }
            if (withSources) Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SourceName(s: Source, lit: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val name = stringResource(s.label)
    Box(
        modifier.height(48.dp)
            .clickable(src, indication = null, enabled = enabled, role = Role.RadioButton) { haptic.performHapticFeedback(HapticFeedbackType.ContextClick); onClick() }
            .semantics { contentDescription = name; selected = lit }
            .padding(horizontal = 3.dp, vertical = 6.dp)
            .background(if (pressed) Vfd.lit.copy(alpha = 0.14f) else Vfd.lit.copy(alpha = 0f), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) { Legend(s.print, lit || pressed, Modifier.clearAndSetSemantics {}) }
}

@Composable
private fun SourceButtons(amp: Amp, a: Actions, status: AmpStatus) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    SOURCES.chunked(4).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            row.forEach { s ->
                val active = s.key == amp.s["Source"]
                PanelButton(s.print, stringResource(s.label), { a.send("Source", s.key) }, Modifier.weight(1f), enabled = status == AmpStatus.On, selected = active,
                    led = if (active && status == AmpStatus.On) LedState.White else LedState.Off)
            }
        }
    }
}

/** The knob, with two buttons in its lower corners: - and +, or Bass EQ and Mute when the sources have their own buttons. */
@Composable
private fun Volume(amp: Amp, a: Actions, status: AmpStatus, knob: Dp, corners: Boolean, modifier: Modifier = Modifier) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    val on = status == AmpStatus.On
    Silk(AnnotatedString(stringResource(R.string.panel_volume)), Modifier.clearAndSetSemantics {})
    Spacer(Modifier.height(6.dp))
    Box(Modifier.widthIn(max = 380.dp).fillMaxWidth()) {
        VolumeKnob(amp.shownVolume, amp.maxVolume, on, stringResource(R.string.cd_volume), a.moveVolume, Modifier.align(Alignment.TopCenter).size(knob))
        if (corners) {
            val left = Modifier.align(Alignment.BottomStart); val right = Modifier.align(Alignment.BottomEnd)
            if (amp.sources == SourceLayout.Display) {
                PanelButton("−", stringResource(R.string.cd_volume_down), { a.stepVolume(-1f) }, left, enabled = on, labelSize = 18.sp)
                PanelButton("+", stringResource(R.string.cd_volume_up), { a.stepVolume(1f) }, right, enabled = on, labelSize = 18.sp)
            } else {
                Box(left.width(52.dp), Alignment.Center) { BassButton(amp, a, status) }
                Box(right.width(52.dp), Alignment.Center) { MuteButton(amp, a, status) }
            }
        }
    }
}
