package com.jayden.motionstudio.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jayden.motionstudio.effects.LibItem
import com.jayden.motionstudio.engine.StackItem
import com.jayden.motionstudio.engine.StackSerializer

/** State editor: effect stack + riwayat undo/redo. Perubahan beruntun digabung lewat commit() (debounce dari UI). */
class EditorState {
    companion object { const val MAX_STACK = 12; private const val MAX_HISTORY = 60 }

    val stack = mutableStateListOf<StackItem>()
    var selected by mutableStateOf<Long?>(null)
    /** Naik setiap ada perubahan; UI memakainya untuk debounce commit(). */
    var revision by mutableIntStateOf(0)
    var canUndo by mutableStateOf(false)
    var canRedo by mutableStateOf(false)

    private val undoStack = ArrayList<List<StackItem>>()
    private val redoStack = ArrayList<List<StackItem>>()
    private var committed: List<StackItem> = emptyList()

    val selectedItem: StackItem? get() = stack.firstOrNull { it.uid == selected }

    private fun touch() { revision++ }
    private fun refreshFlags() { canUndo = undoStack.isNotEmpty(); canRedo = redoStack.isNotEmpty() }

    /** Tambahkan item dari pustaka. Mengembalikan false bila stack penuh. */
    fun add(item: LibItem): Boolean {
        // Hanya satu bingkai: bingkai baru menggantikan yang lama.
        if (item.kind == StackItem.Kind.FRAME) stack.removeAll { it.kind == StackItem.Kind.FRAME }
        if (stack.size >= MAX_STACK) return false
        val s = StackItem(StackSerializer.nextUid(), item.kind, item.id, item.name,
            size = 0.30f)
        stack.add(s); selected = s.uid; touch()
        return true
    }

    fun update(uid: Long, f: (StackItem) -> StackItem) {
        val i = stack.indexOfFirst { it.uid == uid }
        if (i >= 0) { stack[i] = f(stack[i]); touch() }
    }

    fun remove(uid: Long) {
        stack.removeAll { it.uid == uid }
        if (selected == uid) selected = stack.lastOrNull()?.uid
        touch()
    }

    fun move(uid: Long, delta: Int) {
        val i = stack.indexOfFirst { it.uid == uid }
        val j = i + delta
        if (i >= 0 && j in stack.indices) { val t = stack.removeAt(i); stack.add(j, t); touch() }
    }

    fun duplicate(uid: Long): Boolean {
        val i = stack.indexOfFirst { it.uid == uid }
        if (i < 0 || stack.size >= MAX_STACK) return false
        val src = stack[i]
        val copy = src.copy(uid = StackSerializer.nextUid(), posX = (src.posX + 0.08f).coerceIn(-1.2f, 1.2f), posY = (src.posY - 0.08f).coerceIn(-1.2f, 1.2f))
        stack.add(i + 1, copy); selected = copy.uid; touch()
        return true
    }

    fun clear() { stack.clear(); selected = null; touch() }

    fun replaceAll(list: List<StackItem>) {
        stack.clear(); stack.addAll(list.take(MAX_STACK)); selected = stack.lastOrNull()?.uid; touch()
    }

    // ---------------------------------------------------------------- riwayat
    fun commit() {
        val cur = stack.toList()
        if (cur == committed) return
        undoStack.add(committed)
        if (undoStack.size > MAX_HISTORY) undoStack.removeAt(0)
        redoStack.clear()
        committed = cur
        refreshFlags()
    }

    fun undo() {
        commit()
        if (undoStack.isEmpty()) return
        redoStack.add(stack.toList())
        val prev = undoStack.removeAt(undoStack.size - 1)
        applySnapshot(prev)
    }

    fun redo() {
        commit()
        if (redoStack.isEmpty()) return
        undoStack.add(stack.toList())
        val next = redoStack.removeAt(redoStack.size - 1)
        applySnapshot(next)
    }

    private fun applySnapshot(list: List<StackItem>) {
        stack.clear(); stack.addAll(list)
        if (selected == null || stack.none { it.uid == selected }) selected = stack.lastOrNull()?.uid
        committed = list
        refreshFlags(); revision++
    }
}
