package io.github.benoit_prentout.nadremote

import java.util.Locale
import kotlin.math.abs

const val MIN_DB = -80f
const val MAX_DB = 12f

/** How long a requested volume is shown while the amp has not confirmed it. */
const val CONFIRM_MS = 1200L

/**
 * The one volume rule, shared by the knob, the + and - buttons, the phone keys and the background service:
 * never go up past [limit]; if the amp is already above it, up does nothing and down starts from the real value.
 * Commands return the value to send, or null when nothing must be sent. Thread-safe.
 */
class VolumeControl(limit: Float = MAX_DB, private val now: () -> Long) {
    @get:Synchronized @set:Synchronized var limit = limit

    /** In standby (or before the amp said otherwise) no volume command is allowed. */
    @get:Synchronized @set:Synchronized var powerOn = false

    private var actual: Float? = null
    private var known = false // heard from the amp since the connection
    private var requested: Float? = null
    private var requestedAt = 0L

    /** An echo, or a change made on the amp itself; null if the amp sent something unreadable. */
    @Synchronized fun onAmpVolume(db: Float?) {
        actual = db?.takeIf { it.isFinite() }; known = true
        val r = requested
        if (actual == null || (r != null && db != null && abs(db - r) < 0.05f)) requested = null
    }

    /** What to display: the requested value while it waits for its confirmation, otherwise the amp's own value. */
    @Synchronized fun shown(): Float? = requested?.takeIf { now() - requestedAt < CONFIRM_MS } ?: actual

    @Synchronized fun atLimit(): Boolean = shown().let { it != null && it >= limit }

    @Synchronized fun stepBy(delta: Float): Float? = shown()?.let { moveTo(it + delta) }

    @Synchronized fun moveTo(target: Float): Float? {
        val from = shown() ?: return null
        if (!powerOn || !known) return null
        val to = target.coerceIn(MIN_DB, maxOf(limit, from))
        if (to == from) return null
        requested = to; requestedAt = now()
        return to
    }

    /** Keeps showing the last volume, but nothing is sent before the amp has told its state again: it may have changed meanwhile. */
    @Synchronized fun connectionLost() { known = false; requested = null; powerOn = false }

    /** Another amp, or the connection is gone. */
    @Synchronized fun reset() { known = false; actual = null; requested = null; powerOn = false }
}

/** "-27.0": always a dot, whatever the phone's language. This is also the format the amp expects. */
fun formatDb(db: Float): String = "%.1f".format(Locale.US, db)
