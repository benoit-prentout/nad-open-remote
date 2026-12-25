package io.github.benoit_prentout.nadremote

import io.github.benoit_prentout.nadremote.Seg.*
import kotlin.test.Test
import kotlin.test.assertEquals

class SegmentsTest {
    private val blank = Cell(emptySet(), false)
    private val dash = Cell(setOf(G), false)

    @Test fun negative() = assertEquals(
        listOf(dash, Cell(setOf(A, B, D, E, G), false), Cell(setOf(A, B, C), true), Cell(setOf(A, B, C, D, E, F), false)),
        displayCells(-27f, muted = false),
    )

    @Test fun oneDigitKeepsItsPlace() {
        assertEquals(listOf(blank, blank), displayCells(5f, muted = false).take(2))
        assertEquals(listOf(dash, blank), displayCells(-5f, muted = false).take(2))
        assertEquals(Cell(setOf(A, C, D, F, G), true), displayCells(5f, muted = false)[2])
    }

    @Test fun positiveHasNoSign() = assertEquals(listOf(blank, Cell(setOf(B, C), false)), displayCells(12f, muted = false).take(2))

    @Test fun roundsToZeroWithoutSign() = assertEquals(displayCells(0f, muted = false), displayCells(-0.04f, muted = false))

    @Test fun mutedUnknownOrTooLongShowsDashes() {
        val dashes = listOf(blank, dash, dash, dash)
        assertEquals(dashes, displayCells(-27f, muted = true))
        assertEquals(dashes, displayCells(null, muted = false))
        assertEquals(dashes, displayCells(-120f, muted = false))
    }
}
