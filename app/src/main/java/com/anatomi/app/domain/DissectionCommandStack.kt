package com.anatomi.app.domain

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentSet

@Immutable
data class DissectionSnapshot(
    val hiddenMeshNames: ImmutableSet<String> = persistentSetOf(),
    val fadedMeshNames: ImmutableSet<String> = persistentSetOf(),
    val isolatedMeshName: String? = null,
    val fadeOthers: Boolean = false
)

class DissectionCommandStack(initial: DissectionSnapshot = DissectionSnapshot()) {
    private val undoHistory = ArrayDeque<DissectionSnapshot>()
    private val redoHistory = ArrayDeque<DissectionSnapshot>()
    var current: DissectionSnapshot = initial
        private set

    val canUndo: Boolean get() = undoHistory.isNotEmpty()
    val canRedo: Boolean get() = redoHistory.isNotEmpty()

    fun push(next: DissectionSnapshot): DissectionSnapshot {
        if (next == current) return current
        undoHistory.addLast(current)
        if (undoHistory.size > 50) undoHistory.removeFirst()
        redoHistory.clear()
        current = next
        return current
    }

    fun hide(meshNames: Collection<String>): DissectionSnapshot = push(
        current.copy(
            hiddenMeshNames = (current.hiddenMeshNames + meshNames).toPersistentSet(),
            isolatedMeshName = if (current.isolatedMeshName in meshNames) null else current.isolatedMeshName
        )
    )

    fun toggleFade(meshNames: Collection<String>): DissectionSnapshot {
        val allFaded = meshNames.isNotEmpty() && meshNames.all { it in current.fadedMeshNames }
        val updated = if (allFaded) current.fadedMeshNames - meshNames.toSet() else current.fadedMeshNames + meshNames
        return push(current.copy(fadedMeshNames = updated.toPersistentSet()))
    }

    fun toggleFadeOthers(): DissectionSnapshot = push(
        current.copy(fadeOthers = !current.fadeOthers)
    )

    fun toggleIsolate(meshName: String): DissectionSnapshot = push(
        current.copy(isolatedMeshName = if (current.isolatedMeshName == meshName) null else meshName)
    )

    fun undo(): DissectionSnapshot {
        if (undoHistory.isEmpty()) return current
        redoHistory.addLast(current)
        current = undoHistory.removeLast()
        return current
    }

    fun redo(): DissectionSnapshot {
        if (redoHistory.isEmpty()) return current
        undoHistory.addLast(current)
        current = redoHistory.removeLast()
        return current
    }

    fun reset(): DissectionSnapshot {
        undoHistory.clear()
        redoHistory.clear()
        current = DissectionSnapshot()
        return current
    }
}
