package io.github.benoit_prentout.nadremote

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.roundToInt

/**
 * The amp's smooth volume knob: turn it in circles, from anywhere on it (relative, no jumps), one haptic tick per dB.
 * No mark and no scale, like the real one: the display tells the volume.
 * [onMove] gets whole dB, at most once per 80 ms while turning, and the final value on release.
 */
@Composable
fun VolumeKnob(value: Float?, limit: Float, enabled: Boolean, description: String, onMove: (Float) -> Unit, modifier: Modifier = Modifier) {
    val f = LocalFinish.current
    val haptic = LocalHapticFeedback.current
    val current by rememberUpdatedState(value)
    val move by rememberUpdatedState(onMove)
    val input = if (!enabled) Modifier else Modifier.pointerInput(limit) {
        var last = 0f; var turn: KnobTurn? = null; var db = 0; var sentDb = 0; var sentAt = -CONFIRM_MS
        fun angle(o: Offset) = Math.toDegrees(atan2((o.y - size.height / 2f).toDouble(), (o.x - size.width / 2f).toDouble())).toFloat()
        fun done() { if (turn != null && db != sentDb) move(db.toFloat()); turn = null }
        detectDragGestures(
            onDragStart = { o -> last = angle(o); turn = current?.let { KnobTurn(it, limit) }; db = (current ?: 0f).roundToInt(); sentDb = db },
            onDragEnd = { done() }, onDragCancel = { done() },
        ) { change, _ ->
            change.consume()
            val a = angle(change.position)
            var d = a - last; if (d > 180) d -= 360; if (d < -180) d += 360
            last = a
            val amp = current // changed on the amp itself while the finger rests here: go on from there, never jump back
            if (amp != null && amp.roundToInt() != sentDb && change.uptimeMillis - sentAt >= CONFIRM_MS) { turn = KnobTurn(amp, limit); db = amp.roundToInt(); sentDb = db }
            val new = turn?.turn(d)?.roundToInt() ?: return@detectDragGestures
            if (new != db) { db = new; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
            if (db != sentDb && change.uptimeMillis - sentAt >= 80) { sentAt = change.uptimeMillis; sentDb = db; move(db.toFloat()) }
        }
    }
    Canvas(
        modifier.semantics {
            contentDescription = description
            stateDescription = value?.let { "${it.roundToInt()} dB" } ?: "---"
            progressBarRangeInfo = maxOf(limit, value ?: MIN_DB).let { top -> ProgressBarRangeInfo(value ?: MIN_DB, MIN_DB..top, steps = (top - MIN_DB).roundToInt() - 1) } // steps of 1 dB
            if (enabled) setProgress { v -> move(v.roundToInt().toFloat()); true } else disabled() // TalkBack: swipe up or down to adjust
        }.then(input),
    ) {
        val r = size.minDimension / 2 - 6.dp.toPx(); val c = center
        val low = Offset(c.x, c.y + r * 0.1f); val reach = r * 1.13f
        drawCircle(Brush.radialGradient(0.84f to Color.Black.copy(alpha = if (f.dark) 0.5f else 0.28f), 1f to Color.Transparent, center = low, radius = reach), reach, low)
        drawCircle(f.edge, r, c)                                              // side of the knob, seen slightly from the right
        val face = r - 3.dp.toPx(); val fc = Offset(c.x + 2.dp.toPx(), c.y - 1.5.dp.toPx())
        drawCircle(Brush.linearGradient(listOf(f.knobTop, f.knobBottom), Offset(fc.x - face * 0.5f, fc.y - face), Offset(fc.x + face * 0.4f, fc.y + face)), face, fc)
        drawCircle(Brush.verticalGradient(0f to f.rim, 0.35f to Color.Transparent, startY = fc.y - face, endY = fc.y + face), face - 0.5.dp.toPx(), fc, style = Stroke(1.dp.toPx()))
    }
}
