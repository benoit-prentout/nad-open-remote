package io.github.benoit_prentout.nadremote

import android.provider.Settings
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Fine paint grain, tiled over the panel. The same every time. */
private val grain: ImageBitmap by lazy {
    val n = 128; val rnd = java.util.Random(338)
    val px = IntArray(n * n) { val on = rnd.nextInt(100); (if (on < 50) 0x00FFFFFF else 0x00000000) or (rnd.nextInt(12) shl 24) }
    android.graphics.Bitmap.createBitmap(px, n, n, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** The painted metal front, over the whole screen. */
@Composable
fun Faceplate(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val f = LocalFinish.current
    val noise = remember { ShaderBrush(ImageShader(grain, TileMode.Repeated, TileMode.Repeated)) }
    Box(
        modifier.fillMaxSize().drawBehind {
            drawRect(Brush.verticalGradient(listOf(f.panelTop, f.panelBottom)))
            if (f.panelTop != Color.Black) drawRect(noise) // pure black keeps OLED pixels off
        },
        content = content,
    )
}

/** Text printed on hardware follows the phone's font size up to 1.3x: beyond that, labels would run into each other. */
@Composable
fun PrintScale(content: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale.coerceAtMost(1.3f)), content = content)
}

/** Small print on the panel, above a control. Shrinks rather than being cut when there is little room. */
@Composable
fun Silk(text: AnnotatedString, modifier: Modifier = Modifier, size: TextUnit = 12.sp) = PrintScale {
    Text(text, modifier, color = LocalFinish.current.silk, autoSize = TextAutoSize.StepBased(7.sp, size, 0.5.sp), lineHeight = 1.25.em, letterSpacing = 0.03.em, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
}

enum class LedState { Off, Blue, BlueBlink, Amber, White }

/** False when the user turned animations off in the phone's settings. */
@Composable
fun animationsOn(): Boolean {
    val ctx = LocalContext.current
    return remember { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
}

@Composable
private fun ledAlpha(led: LedState): Float {
    if (led != LedState.BlueBlink || !animationsOn()) return 1f
    val a by rememberInfiniteTransition(label = "led").animateFloat(1f, 0.1f, infiniteRepeatable(tween(550), RepeatMode.Reverse), label = "blink")
    return a
}

private fun DrawScope.led(c: Color, center: Offset, alpha: Float) {
    val w = 3.5.dp.toPx(); val h = 8.dp.toPx()
    drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.55f * alpha), Color.Transparent), center, 13.dp.toPx()), 13.dp.toPx(), center)
    drawRoundRect(c.copy(alpha = alpha), Offset(center.x - w / 2, center.y - h / 2), Size(w, h), CornerRadius(w / 2))
}

/**
 * Domed push button in its well, like the amp's own, with its print above ([label], decorative).
 * Screen readers get [description], [state] and [selected].
 */
@Composable
fun PanelButton(
    label: String?, description: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, state: String? = null, selected: Boolean? = null, led: LedState = LedState.Off, size: Dp = 48.dp, labelSize: TextUnit = 12.sp,
) {
    val f = LocalFinish.current
    val haptic = LocalHapticFeedback.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val push by animateFloatAsState(if (pressed) 1f else 0f, tween(90), label = "push")
    val blink = ledAlpha(led)
    Column(modifier.alpha(if (enabled || led != LedState.Off) 1f else 0.55f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label != null) Silk(AnnotatedString(label), Modifier.clearAndSetSemantics {}, labelSize)
        Canvas(
            Modifier.size(size)
                .clickable(src, indication = null, enabled = enabled, role = Role.Button) { haptic.performHapticFeedback(HapticFeedbackType.ContextClick); onClick() }
                .semantics {
                    contentDescription = description
                    if (state != null) stateDescription = state
                    if (selected != null) this.selected = selected
                },
        ) {
            val r = this.size.minDimension / 2 - 1.dp.toPx(); val c = center
            drawCircle(Brush.verticalGradient(listOf(f.well, f.rim), c.y - r, c.y + r * 1.8f), r, c)            // lip catching the light below
            drawCircle(f.well, r - 1.dp.toPx(), c)
            val dome = (r - 4.dp.toPx()) * (1f - 0.05f * push)
            drawCircle(Brush.radialGradient(0f to f.buttonLight, 0.52f to f.buttonMid, 1f to f.buttonDark, center = Offset(c.x - dome * 0.18f, c.y - dome * 0.42f), radius = dome * 1.5f), dome, c)
            if (push > 0f) drawCircle(Color.Black.copy(alpha = 0.22f * push), dome, c)
            val on = when (led) { LedState.Off -> null; LedState.Blue, LedState.BlueBlink -> Led.blue; LedState.Amber -> Led.amber; LedState.White -> if (f.dark) Vfd.lit else Led.blue }
            if (on != null) led(on, Offset(c.x, c.y - dome * 0.72f), blink)
        }
    }
}
