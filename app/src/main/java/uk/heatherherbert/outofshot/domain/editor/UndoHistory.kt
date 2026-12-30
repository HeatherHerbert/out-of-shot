package uk.heatherherbert.outofshot.domain.editor

private const val DEFAULT_MAX_HISTORY_SIZE = 40

/**
 * Bounded immutable undo/redo stack for non-destructive editor states.
 *
 * @param T Immutable snapshot type representing the full project state.
 * @param initial Initial snapshot.
 * @param maxEntries Maximum number of undo steps retained in memory.
 */
class UndoHistory<T>(
    initial: T,
    private val maxEntries: Int = DEFAULT_MAX_HISTORY_SIZE,
) {
    private val undoStack = ArrayDeque<T>()
    private val redoStack = ArrayDeque<T>()

    /** Current active state snapshot. */
    var current: T = initial
        private set

    /** True when at least one prior state can be restored. */
    val canUndo: Boolean
        get() = undoStack.isNotEmpty()

    /** True when at least one undone state can be re-applied. */
    val canRedo: Boolean
        get() = redoStack.isNotEmpty()

    /** Records a new committed [nextState] and clears the redo stack. */
    fun push(nextState: T): T {
        if (nextState == current) {
            return current
        }
        undoStack.addLast(current)
        while (undoStack.size > maxEntries) {
            undoStack.removeFirst()
        }
        redoStack.clear()
        current = nextState
        return current
    }

    /** Steps back to the previous snapshot, if available. */
    fun undo(): T? {
        if (undoStack.isEmpty()) {
            return null
        }
        redoStack.addLast(current)
        current = undoStack.removeLast()
        return current
    }

    /** Re-applies the most recently undone snapshot, if available. */
    fun redo(): T? {
        if (redoStack.isEmpty()) {
            return null
        }
        undoStack.addLast(current)
        current = redoStack.removeLast()
        return current
    }

    /** Replaces the active state and resets both stacks (for example when loading a draft). */
    fun reset(state: T) {
        undoStack.clear()
        redoStack.clear()
        current = state
    }
}
