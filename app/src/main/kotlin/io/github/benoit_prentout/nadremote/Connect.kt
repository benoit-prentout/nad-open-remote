package io.github.benoit_prentout.nadremote

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The same front panel while there is no amp: the display says what is going on, the rest is there to find one. */
@Composable
fun ConnectScreen(amp: Amp, a: Actions, onMenu: () -> Unit) = Faceplate {
    Box(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 10.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Header(amp, a, AmpStatus.None, onMenu, switches = false)
            DisplayWindow(Modifier.fillMaxWidth()) {
                Text(
                    amp.message?.let { stringResource(it) }
                        ?: if (amp.found.isNotEmpty()) stringResource(R.string.amps_found)
                        else if (amp.host.isNotEmpty()) stringResource(R.string.connecting_fmt, amp.host) else stringResource(R.string.find_title),
                    Modifier.fillMaxWidth().heightIn(min = 82.dp).padding(18.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    color = Vfd.lit, fontSize = 16.sp, lineHeight = 23.sp,
                )
            }
            if (amp.found.isNotEmpty()) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                amp.found.forEach { (host, model) -> FoundAmp(host, model) { a.connect(host, 30001) } }
            }
            PanelButton(stringResource(R.string.panel_search), stringResource(R.string.search), a.find, enabled = !amp.scanning, size = 56.dp)
            ByAddress(a)
        }
    }
}

@Composable
private fun FoundAmp(host: String, model: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).border(1.dp, MaterialTheme.colorScheme.outline, shape).clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(modelLabel(model), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.titleMedium)
        Text(host, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ByAddress(a: Actions) = Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    var text by rememberSaveable { mutableStateOf("") }
    var bad by rememberSaveable { mutableStateOf(false) }
    fun go() { val p = parseAddress(text); if (p == null) bad = true else a.connect(p.first, p.second) }
    Text(stringResource(R.string.manual_title), Modifier.semantics { heading() }, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(
        text, { text = it; bad = false }, Modifier.fillMaxWidth(), singleLine = true, isError = bad,
        label = { Text(stringResource(R.string.manual_label)) }, placeholder = { Text(stringResource(R.string.manual_hint)) },
        supportingText = if (bad) ({ Text(stringResource(R.string.manual_invalid)) }) else null,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { if (text.isNotBlank()) go() }),
    )
    Button(::go, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = text.isNotBlank()) { Text(stringResource(R.string.connect)) }
}
