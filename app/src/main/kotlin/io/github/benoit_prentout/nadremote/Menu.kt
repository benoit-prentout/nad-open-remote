package io.github.benoit_prentout.nadremote

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Everything that is not a front-panel control. */
@Composable
fun MenuScreen(amp: Amp, a: Actions, onClose: () -> Unit) = Faceplate {
    BackHandler(onBack = onClose)
    Box(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 10.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Bottom) {
                PanelButton(stringResource(R.string.panel_back), stringResource(R.string.cd_back), onClose)
                Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) { Text(stringResource(R.string.settings), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.titleLarge) }
            }
            amp.update?.let { UpdateNotice(it, a) }
            AmpSection(amp, a, onClose)
            AppSection(amp, a)
            AdvancedSection(a)
            AboutSection(amp, a)
        }
    }
}

@Composable
private fun UpdateNotice(r: Release, a: Actions) = Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.update_available_fmt, r.tag), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ a.open(r.url) }) { Text(stringResource(R.string.download)) }
            TextButton(a.dismissUpdate) { Text(stringResource(R.string.later)) }
        }
    }
}

@Composable
private fun AmpSection(amp: Amp, a: Actions, onClose: () -> Unit) = Section(R.string.amp_section) {
    val on = ampStatus(amp.s, amp.connected) == AmpStatus.On
    Setting(R.string.autosense, R.string.autosense_sub, amp.flag("AutoSense"), on) { a.send("AutoSense", if (it) "On" else "Off") }
    Setting(R.string.autostandby, R.string.autostandby_sub, amp.flag("AutoStandby"), on) { a.send("AutoStandby", if (it) "On" else "Off") }
    val levels = listOf(R.string.br_off, R.string.br_low, R.string.br_mid, R.string.br_high)
    Choice(R.string.brightness, levels.mapIndexed { i, l -> i to stringResource(l) }, amp.s["Brightness"]?.toIntOrNull(), on) { a.send("Brightness", "$it") }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((label, value) in listOf(
            R.string.model to amp.s["Model"], R.string.firmware to amp.s["Version"], R.string.address to amp.host.ifEmpty { null },
            R.string.controlstandby to amp.s["ControlStandby"], R.string.analog_gain to amp.s["AnalogGain"],
        )) Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value ?: "–", style = MaterialTheme.typography.bodyMedium)
        }
    }
    Wide(R.string.change_amp) { onClose(); a.forget() }
}

@Composable
private fun AppSection(amp: Amp, a: Actions) = Section(R.string.app_section) {
    Choice(R.string.finish, listOf(
        FinishChoice.Graphite to stringResource(R.string.finish_graphite), FinishChoice.Black to stringResource(R.string.finish_black),
        FinishChoice.Light to stringResource(R.string.finish_light), FinishChoice.Auto to stringResource(R.string.finish_auto),
    ), amp.finish, onChoose = a.setFinish)
    Choice(R.string.sources, listOf(SourceLayout.Display to stringResource(R.string.sources_display), SourceLayout.Buttons to stringResource(R.string.sources_buttons)), amp.sources, onChoose = a.setSources)
    Choice(R.string.language, listOf("system" to stringResource(R.string.lang_system), "en" to "English", "fr" to "Français"), amp.lang, onChoose = a.setLang)
    Column {
        val title = stringResource(R.string.volume_limit_fmt, amp.maxVolume.toInt())
        Label(title, stringResource(R.string.volume_limit_sub))
        Slider(amp.maxVolume, { a.setMaxVolume(Math.round(it).toFloat()) }, Modifier.semantics { contentDescription = title }, valueRange = -40f..MAX_DB) // whole dB, no tick marks
    }
    Setting(R.string.vol_keys, R.string.vol_keys_sub, amp.volKeys, onChange = a.setVolKeys)
    if (amp.volKeys) Setting(R.string.bg_keys, R.string.bg_keys_sub, amp.bgKeys, onChange = a.setBgKeys)
    Setting(R.string.check_updates, R.string.check_updates_sub, amp.updateCheck, onChange = a.setUpdateCheck)
    Wide(R.string.check_now, onClick = a.checkNow)
    amp.updateMsg?.let { Text(stringResource(it, amp.updateMsgArg), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun AdvancedSection(a: Actions) = Section(R.string.advanced) {
    var raw by rememberSaveable { mutableStateOf("") }
    Label(stringResource(R.string.raw_title), stringResource(R.string.raw_sub))
    OutlinedTextField(raw, { raw = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.raw_title)) }, placeholder = { Text("Main.Key=Value") }, keyboardOptions = KeyboardOptions(autoCorrectEnabled = false))
    Wide(R.string.send, raw.startsWith("Main.")) { a.raw(raw.trim()); raw = "" }

    val ctx = LocalContext.current
    val lines = ConnLog.lines
    var shown by rememberSaveable { mutableStateOf(false) } // collapsed by default: the log is long
    Label(stringResource(R.string.conn_log), stringResource(R.string.conn_log_sub))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ shown = !shown }) { Text(stringResource(if (shown) R.string.hide_log else R.string.show_log)) }
        OutlinedButton({
            ctx.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("log", lines.joinToString("\n")))
        }, enabled = lines.isNotEmpty()) { Text(stringResource(R.string.copy)) }
        OutlinedButton({ ConnLog.clear(ctx) }, enabled = lines.isNotEmpty()) { Text(stringResource(R.string.clear)) }
    }
    if (shown) Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Text(
            if (lines.isEmpty()) stringResource(R.string.log_empty) else lines.takeLast(30).reversed().joinToString("\n"),
            Modifier.padding(12.dp), fontSize = 11.sp, lineHeight = 15.sp, fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun AboutSection(amp: Amp, a: Actions) = Section(R.string.about_app) {
    Text(stringResource(R.string.version_fmt, amp.version), style = MaterialTheme.typography.bodyLarge)
    Text(stringResource(R.string.license_line), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(stringResource(R.string.disclaimer), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(stringResource(R.string.star_line), style = MaterialTheme.typography.bodyLarge)
    Wide(R.string.source_code) { a.open(REPO_URL) }
    Wide(R.string.report_issue) { a.open("$REPO_URL/issues") }
}

@Composable
private fun Section(title: Int, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
    HorizontalDivider(Modifier.padding(top = 10.dp))
    Text(stringResource(title), Modifier.semantics { heading() }, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) { content() }
}

@Composable
private fun Label(title: String, sub: String?, modifier: Modifier = Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(title, style = MaterialTheme.typography.bodyLarge)
    if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Setting(title: Int, sub: Int, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange).heightIn(min = 48.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Label(stringResource(title), stringResource(sub), Modifier.weight(1f).alpha(if (enabled) 1f else 0.5f))
    Switch(checked, null, enabled = enabled)
}

/** One of a few; the names wrap onto the next line rather than being cut. */
@Composable
private fun <T> Choice(title: Int, options: List<Pair<T, String>>, chosen: T?, enabled: Boolean = true, onChoose: (T) -> Unit) =
    Column(Modifier.alpha(if (enabled) 1f else 0.5f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Label(stringResource(title), null)
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val c = MaterialTheme.colorScheme; val shape = RoundedCornerShape(24.dp)
            for ((value, name) in options) {
                val on = value == chosen
                Surface(
                    Modifier.clip(shape).selectable(on, enabled = enabled, role = Role.RadioButton) { onChoose(value) }, shape,
                    color = if (on) c.secondaryContainer else c.surfaceContainer, contentColor = if (on) c.onSecondaryContainer else c.onSurface,
                ) { Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) { Text(name, style = MaterialTheme.typography.bodyLarge) } }
            }
        }
    }

@Composable
private fun Wide(label: Int, enabled: Boolean = true, onClick: () -> Unit) =
    OutlinedButton(onClick, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled) { Text(stringResource(label)) }
