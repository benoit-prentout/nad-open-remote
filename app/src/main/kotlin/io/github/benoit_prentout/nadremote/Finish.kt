package io.github.benoit_prentout.nadremote

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** The finishes of the front panel. Auto: light or graphite, like the phone. */
enum class FinishChoice { Auto, Graphite, Black, Light }

/** Reads the saved finish, or the theme saved by versions before 0.2.0. */
fun migrateFinish(stored: String?): FinishChoice = FinishChoice.entries.firstOrNull { it.name == stored } ?: when (stored) {
    "System" -> FinishChoice.Auto
    "Amoled" -> FinishChoice.Black
    else -> FinishChoice.Graphite
}

/** The finish to start with, from everything [saved] by the app. Before 0.2.0 following the phone was the default, and was not saved. */
fun startFinish(saved: Map<String, *>): FinishChoice {
    val chosen = (saved["finish"] ?: saved["theme"]) as? String
    return if (chosen == null && saved.isNotEmpty()) FinishChoice.Auto else migrateFinish(chosen)
}

private fun c(hex: Long) = Color(0xFF000000 or hex)

/** Colors of the painted metal, its printing (silk), the knob, and the domed buttons in their wells. */
data class Finish(
    val panelTop: Color, val panelBottom: Color, val silk: Color, val knobTop: Color, val knobBottom: Color,
    val edge: Color, val rim: Color, val buttonLight: Color, val buttonMid: Color, val buttonDark: Color, val well: Color, val dark: Boolean,
)

private val Graphite = Finish(
    panelTop = c(0x2E2F33), panelBottom = c(0x232428), silk = c(0xDCDDE0), knobTop = c(0x47484E), knobBottom = c(0x393A3F),
    edge = c(0x0C0D0F), rim = c(0x55565C), buttonLight = c(0x55565C), buttonMid = c(0x17181A), buttonDark = c(0x08080A), well = c(0x121315), dark = true,
)
private val PureBlack = Finish(
    panelTop = c(0x000000), panelBottom = c(0x000000), silk = c(0xDCDDE0), knobTop = c(0x26272A), knobBottom = c(0x1A1B1E),
    edge = c(0x08080A), rim = c(0x3A3B40), buttonLight = c(0x45464B), buttonMid = c(0x121315), buttonDark = c(0x050506), well = c(0x0D0E10), dark = true,
)
private val LightMetal = Finish(
    panelTop = c(0xD3D4D7), panelBottom = c(0xBFC0C4), silk = c(0x26272A), knobTop = c(0xE6E7E9), knobBottom = c(0xCCCDD1),
    edge = c(0x77787D), rim = c(0xF7F7F8), buttonLight = c(0xFBFBFC), buttonMid = c(0xBCBDC2), buttonDark = c(0x94959B), well = c(0x8B8C92), dark = false,
)

fun finishOf(choice: FinishChoice, systemDark: Boolean): Finish = when (choice) {
    FinishChoice.Auto -> if (systemDark) Graphite else LightMetal
    FinishChoice.Graphite -> Graphite
    FinishChoice.Black -> PureBlack
    FinishChoice.Light -> LightMetal
}

/** The display is the same black glass in every finish. */
object Vfd {
    val lit = c(0xCFE6FF)
    val unlit = c(0x6F7C8C)
    val ghost = c(0x12161B)
    val glass = c(0x020203)
}

object Led {
    val blue = c(0x5B8CFF)
    val amber = c(0xFFA526)
}

/** Material colors for the menu and the text fields, derived from the finish. */
fun menuColors(f: Finish): ColorScheme {
    if (!f.dark) {
        val blue = c(0x1F4FB8); val quiet = c(0x46474D)
        return lightColorScheme(
            primary = blue, onPrimary = Color.White, secondary = blue, onSecondary = Color.White, secondaryContainer = f.silk, onSecondaryContainer = Color.White,
            background = c(0xDEDFE2), onBackground = f.silk, surface = c(0xDEDFE2), onSurface = f.silk, onSurfaceVariant = quiet, surfaceTint = c(0xDEDFE2),
            surfaceVariant = c(0xD0D1D5), surfaceContainer = c(0xEDEEF0), surfaceContainerHigh = c(0xEDEEF0), surfaceContainerHighest = c(0xC6C7CC),
            outline = c(0x6B6C72), outlineVariant = c(0xB4B5BA), error = c(0x8C2A12), onError = Color.White,
        )
    }
    val raised = if (f === PureBlack) c(0x121315) else c(0x303136)
    return darkColorScheme(
        primary = c(0x8FB1FF), onPrimary = c(0x0B1A3D), secondary = c(0x8FB1FF), onSecondary = c(0x0B1A3D), secondaryContainer = f.silk, onSecondaryContainer = c(0x17181A),
        background = f.panelBottom, onBackground = f.silk, surface = f.panelBottom, onSurface = f.silk, onSurfaceVariant = c(0xA9ABB1), surfaceTint = f.panelBottom,
        surfaceVariant = raised, surfaceContainer = raised, surfaceContainerHigh = raised, surfaceContainerHighest = c(0x45464C),
        outline = c(0x85878D), outlineVariant = c(0x45464C), error = Led.amber, onError = c(0x17181A),
    )
}

val LocalFinish = staticCompositionLocalOf { Graphite }

@Composable
fun FacadeTheme(choice: FinishChoice, content: @Composable () -> Unit) {
    val finish = finishOf(choice, isSystemInDarkTheme())
    CompositionLocalProvider(LocalFinish provides finish) { MaterialTheme(colorScheme = menuColors(finish), content = content) }
}
