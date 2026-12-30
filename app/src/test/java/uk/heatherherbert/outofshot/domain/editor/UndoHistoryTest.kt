package uk.heatherherbert.outofshot.domain.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoHistoryTest {
    @Test
    fun pushUndoRedo_restoresStatesInOrder() {
        val history = UndoHistory(initial = "v0")
        assertFalse(history.canUndo)
        assertFalse(history.canRedo)

        history.push("v1")
        history.push("v2")
        assertTrue(history.canUndo)
        assertEquals("v2", history.current)

        assertEquals("v1", history.undo())
        assertEquals("v1", history.current)
        assertTrue(history.canRedo)

        assertEquals("v0", history.undo())
        assertNull(history.undo())

        assertEquals("v1", history.redo())
        history.push("v3")
        assertFalse(history.canRedo)
        assertEquals("v3", history.current)
    }

    @Test
    fun push_whenOverCapacity_dropsOldestEntry() {
        val history = UndoHistory(initial = 0, maxEntries = 2)
        history.push(1)
        history.push(2)
        history.push(3)

        assertEquals(2, history.undo())
        assertEquals(1, history.undo())
        assertNull(history.undo())
    }
}
