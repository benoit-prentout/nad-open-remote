package io.github.benoit_prentout.nadremote

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinishTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @Test fun migratesOldThemes() {
        assertEquals(FinishChoice.Graphite, migrateFinish(null))
        assertEquals(FinishChoice.Auto, migrateFinish("System"))
        assertEquals(FinishChoice.Light, migrateFinish("Light"))
        assertEquals(FinishChoice.Black, migrateFinish("Amoled"))
        for (old in listOf("Dark", "Nad", "Dracula", "whatever")) assertEquals(FinishChoice.Graphite, migrateFinish(old))
        for (f in FinishChoice.entries) assertEquals(f, migrateFinish(f.name))
    }

    @Test fun autoFollowsThePhone() {
        assertEquals(finishOf(FinishChoice.Graphite, false), finishOf(FinishChoice.Auto, true))
        assertEquals(finishOf(FinishChoice.Light, true), finishOf(FinishChoice.Auto, false))
    }

    @Test fun printedTextIsReadable() {
        assertTrue(contrast(Vfd.unlit, Vfd.glass) >= 4.5f)
        for (c in FinishChoice.entries) finishOf(c, true).let { f ->
            for (panel in listOf(f.panelTop, f.panelBottom)) assertTrue("$c", contrast(f.silk, panel) >= 4.5f)
        }
    }

    @Test fun menuTextIsReadable() {
        for (c in FinishChoice.entries) menuColors(finishOf(c, true)).let { m ->
            for ((text, on) in listOf(m.onSurface to m.surface, m.onSurfaceVariant to m.surface, m.primary to m.surface, m.onPrimary to m.primary,
                m.onSecondaryContainer to m.secondaryContainer, m.error to m.surface, m.onSurfaceVariant to m.surfaceContainer))
                assertTrue("$c ${contrast(text, on)}", contrast(text, on) >= 4.5f)
        }
    }
}
