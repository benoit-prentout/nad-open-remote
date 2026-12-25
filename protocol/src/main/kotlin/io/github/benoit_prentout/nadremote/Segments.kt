package io.github.benoit_prentout.nadremote

import io.github.benoit_prentout.nadremote.Seg.*
import kotlin.math.abs

/** Seven-segment digit: A on top, then clockwise to F, G in the middle. */
enum class Seg { A, B, C, D, E, F, G }

data class Cell(val on: Set<Seg>, val dot: Boolean)

private val BLANK = Cell(emptySet(), false)
private val DASH = Cell(setOf(G), false)
private val DIGITS = listOf(
    setOf(A, B, C, D, E, F), setOf(B, C), setOf(A, B, D, E, G), setOf(A, B, C, D, G), setOf(B, C, F, G),
    setOf(A, C, D, F, G), setOf(A, C, D, E, F, G), setOf(A, B, C), Seg.entries.toSet(), setOf(A, B, C, D, F, G),
)

/** The amp's own display: sign, tens, units with a dot, tenths. "---" when muted (like the amp) or unknown. */
fun displayCells(db: Float?, muted: Boolean): List<Cell> {
    val tenths = db?.takeIf { abs(it) < 99.95f }?.let { Math.round(it * 10) }
    if (muted || tenths == null) return listOf(BLANK, DASH, DASH, DASH)
    val n = abs(tenths)
    return listOf(
        if (tenths < 0) DASH else BLANK,
        if (n >= 100) Cell(DIGITS[n / 100], false) else BLANK,
        Cell(DIGITS[n / 10 % 10], true),
        Cell(DIGITS[n % 10], false),
    )
}
