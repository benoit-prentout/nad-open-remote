package io.github.benoit_prentout.nadremote

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VolumeControlTest {
    private var t = 0L
    private val v = VolumeControl(now = { t }).apply { powerOn = true }
    private fun amp(db: Float) = v.onAmpVolume(db)

    @Test fun rapidStepsAccumulate() { amp(-30f); assertEquals(-29f, v.stepBy(1f)); assertEquals(-28f, v.stepBy(1f)) }

    @Test fun oldEchoDoesNotCancelRequest() { amp(-30f); v.stepBy(1f); v.stepBy(1f); amp(-29f); assertEquals(-28f, v.shown()) }

    @Test fun confirmedRequestFollowsTheAmpAgain() { amp(-30f); v.stepBy(1f); amp(-29f); amp(-40f); assertEquals(-40f, v.shown()) }

    @Test fun frontPanelWinsAfterTimeout() { amp(-30f); v.stepBy(1f); amp(-40f); t += 1200; assertEquals(-40f, v.shown()) }

    @Test fun stopsAtLimit() {
        v.limit = -20f; amp(-20.5f)
        assertEquals(-20f, v.stepBy(1f)); amp(-20f)
        assertNull(v.stepBy(1f)); assertTrue(v.atLimit())
    }

    @Test fun aboveLimitShowsTruthAndNeverJumps() {
        v.limit = -20f; amp(-10f)
        assertEquals(-10f, v.shown()); assertTrue(v.atLimit())
        assertNull(v.stepBy(1f)); assertNull(v.moveTo(0f))
        assertEquals(-11f, v.stepBy(-1f))
    }

    @Test fun floor() { amp(-80f); assertNull(v.stepBy(-1f)); amp(-79.5f); assertEquals(-80f, v.stepBy(-1f)) }

    @Test fun nothingWhenUnknownOrStandby() {
        assertNull(v.stepBy(1f)); amp(-30f)
        v.powerOn = false
        assertNull(v.stepBy(1f)); assertNull(v.moveTo(-40f))
    }

    @Test fun unreadableVolumeIsUnknown() { amp(-30f); v.onAmpVolume(null); assertNull(v.shown()); assertNull(v.stepBy(-1f)) }

    @Test fun notANumberIsUnknown() { amp(Float.NaN); assertNull(v.shown()) }

    @Test fun resetForgetsEverything() { amp(-30f); v.stepBy(1f); v.reset(); assertNull(v.shown()); assertNull(v.stepBy(1f)) }

    @Test fun knobStartsFromRealValueAboveLimit() {
        assertEquals(-10f, KnobTurn(-10f, -20f).turn(30f))
        assertTrue(KnobTurn(-10f, -20f).turn(-5f) in -11f..-10f)
    }

    @Test fun knobStopsAtLimit() { assertEquals(-20f, KnobTurn(-21f, -20f).turn(170f)) }

    @Test fun formatUsesDot() { assertEquals("-27.0", formatDb(-27f)); assertEquals("5.0", formatDb(5f)) }

    /** A held key must not start from the volume of before the loss: the amp may have been turned down meanwhile. */
    @Test fun afterALossWaitsForTheAmpsOwnVolume() {
        amp(-20f); v.connectionLost(); v.powerOn = true
        assertEquals(-20f, v.shown())
        assertNull(v.stepBy(1f)); assertNull(v.moveTo(-10f))
        amp(-50f); assertEquals(-49f, v.stepBy(1f))
    }
}
