package io.github.benoit_prentout.nadremote

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.tan

/** Black glass set into the panel. */
@Composable
fun DisplayWindow(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val f = LocalFinish.current
    Box(
        modifier.drawBehind {
            val r = 14.dp.toPx(); val b = 2.dp.toPx(); val e = 1.dp.toPx()
            fun plate(brush: Brush, out: Float) = drawRoundRect(brush, Offset(-out, -out), Size(size.width + 2 * out, size.height + 2 * out), CornerRadius(r + out))
            plate(Brush.verticalGradient(listOf(f.rim.copy(alpha = 0.55f), f.rim)), b + e)
            plate(Brush.verticalGradient(listOf(Color.Black, Color.Black)), b)
            plate(Brush.linearGradient(0f to Color(0xFF0C0E11), 0.45f to Vfd.glass, 1f to Vfd.glass), 0f)
        },
        content = content,
    )
}

/** Four slanted seven-segment cells filling the height: sign, tens, units, tenths. Unlit segments stay faintly visible. */
@Composable
fun VolumeDigits(cells: List<Cell>, lit: Boolean, modifier: Modifier = Modifier) = Canvas(modifier) {
    val pad = size.height * 0.08f
    val h = size.height - 2 * pad
    val w = h * 0.5f; val gap = h * 0.27f; val t = h * 0.1f
    val slant = tan(Math.toRadians(8.0)).toFloat()
    val total = 3 * w + 2 * gap + w * 0.75f + gap + h * slant
    withTransform({
        translate(size.width - total - pad, pad)
        transform(Matrix().apply { values[Matrix.SkewX] = -slant; values[Matrix.TranslateX] = h * slant })
    }) {
        var x = 0f
        cells.forEachIndexed { i, cell ->
            val cw = if (i == 0) w * 0.75f else w
            Seg.entries.forEach { s -> if (i > 0 || s == Seg.G) segment(s, Offset(x, 0f), cw, h, t, lit && s in cell.on, i > 0) }
            if (cell.dot && lit) drawRect(Vfd.lit, Offset(x + cw + gap / 2 - t / 2, h - t / 2), Size(t, t))
            x += cw + gap
        }
    }
}

private fun DrawScope.segment(s: Seg, o: Offset, w: Float, h: Float, t: Float, on: Boolean, ghost: Boolean) {
    val i = t * 0.62f; val m = h / 2
    val (a, b) = when (s) {
        Seg.A -> Offset(i, 0f) to Offset(w - i, 0f)
        Seg.B -> Offset(w, i) to Offset(w, m - i / 2)
        Seg.C -> Offset(w, m + i / 2) to Offset(w, h - i)
        Seg.D -> Offset(i, h) to Offset(w - i, h)
        Seg.E -> Offset(0f, m + i / 2) to Offset(0f, h - i)
        Seg.F -> Offset(0f, i) to Offset(0f, m - i / 2)
        Seg.G -> Offset(i, m) to Offset(w - i, m)
    }
    if (on) {
        for (k in 0..9) // phosphor glow: many faint layers, so that no edge shows
            drawLine(Color(0xFF6DB4FF).copy(alpha = 0.028f), o + a, o + b, t * (1.3f + 0.27f * k), StrokeCap.Round)
        drawLine(Vfd.lit, o + a, o + b, t)
    } else if (ghost) drawLine(Vfd.ghost, o + a, o + b, t)
}

/** A word printed in the display that lights up. [lit] false keeps it readable, as an unlit choice. Shrinks to fit. */
@Composable
fun Legend(text: String, lit: Boolean, modifier: Modifier = Modifier) = PrintScale {
    Text(
        text, modifier, color = if (lit) Vfd.lit else Vfd.unlit, autoSize = TextAutoSize.StepBased(7.sp, 12.sp, 0.5.sp), lineHeight = 1.25.em, letterSpacing = 0.03.em, fontWeight = FontWeight.Medium,
        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        style = if (lit) TextStyle(shadow = Shadow(Color(0xB36DB4FF), blurRadius = 14f)) else TextStyle.Default,
    )
}
