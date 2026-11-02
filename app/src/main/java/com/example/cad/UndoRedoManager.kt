package com.example.cad

/**
 * Immutable snapshot-based Undo/Redo stack for CAD drawing operations.
 */
class UndoRedoManager<T>(
    private val maxHistory: Int = 50
) {
    private val undoStack = ArrayDeque<T>()
    private val redoStack = ArrayDeque<T>()

    val canUndo: Boolean
        get() = undoStack.isNotEmpty()

    val canRedo: Boolean
        get() = redoStack.isNotEmpty()

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }

    fun recordBeforeMutation(previousSnapshot: T) {
        if (undoStack.lastOrNull() == previousSnapshot) return
        if (undoStack.size >= maxHistory) {
            undoStack.removeFirst()
        }
        undoStack.addLast(previousSnapshot)
        redoStack.clear()
    }

    fun undo(currentSnapshot: T): T? {
        if (undoStack.isEmpty()) return null
        val target = undoStack.removeLast()
        redoStack.addLast(currentSnapshot)
        return target
    }

    fun redo(currentSnapshot: T): T? {
        if (redoStack.isEmpty()) return null
        val target = redoStack.removeLast()
        undoStack.addLast(currentSnapshot)
        return target
    }
}
