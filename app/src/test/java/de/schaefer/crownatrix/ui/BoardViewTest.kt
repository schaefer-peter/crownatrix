package de.schaefer.crownatrix.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class BoardViewTest {
    // --- Line swipe cell ordering -------------------------------------------------------------

    @Test
    fun horizontalSweepStartsAtStartCellInBothDirections() {
        // Left to right on row 2.
        val right = lineCells(8, startRow = 2, startCol = 1, endRow = 2, endCol = 6, horizontal = true)
        assertEquals(listOf(17, 18, 19, 20, 21, 22), right)
        // Right to left on row 2: still starts at the cell the finger went down on.
        val left = lineCells(8, startRow = 2, startCol = 6, endRow = 2, endCol = 1, horizontal = true)
        assertEquals(listOf(22, 21, 20, 19, 18, 17), left)
        assertEquals(22, left.first())
    }

    @Test
    fun verticalSweepStartsAtStartCellInBothDirections() {
        // Top to bottom in column 5.
        val down = lineCells(8, startRow = 0, startCol = 5, endRow = 4, endCol = 5, horizontal = false)
        assertEquals(listOf(5, 13, 21, 29, 37), down)
        // Bottom to top in column 5: first element is the bottom cell, not row 0.
        val up = lineCells(8, startRow = 7, startCol = 5, endRow = 3, endCol = 5, horizontal = false)
        assertEquals(listOf(61, 53, 45, 37, 29), up)
        assertEquals(61, up.first())
    }

    @Test
    fun sweepWithNoExtensionStillStartsWithStartCell() {
        assertEquals(listOf(8), lineCells(8, startRow = 1, startCol = 0, endRow = 1, endCol = 0, horizontal = true))
        assertEquals(listOf(27), lineCells(8, startRow = 3, startCol = 3, endRow = 3, endCol = 3, horizontal = false))
    }
}
