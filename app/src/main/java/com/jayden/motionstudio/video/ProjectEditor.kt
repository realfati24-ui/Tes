package com.jayden.motionstudio.video

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** State editor video: proyek (immutable, mudah di-snapshot untuk undo/redo), seleksi, playhead. */
class ProjectEditor(initial: Project) {
    var project by mutableStateOf(initial)
        private set
    var selectedId by mutableStateOf<Long?>(null)
    var playheadMs by mutableLongStateOf(0L)
    var playing by mutableStateOf(false)
    var revision by mutableIntStateOf(0)
    var canUndo by mutableStateOf(false)
    var canRedo by mutableStateOf(false)

    private val undoStack = ArrayList<Project>()
    private val redoStack = ArrayList<Project>()
    private var committed: Project = initial

    val selected: Layer? get() = selectedId?.let { id -> project.layers.firstOrNull { it.id == id } }
    fun layer(id: Long): Layer? = project.layers.firstOrNull { it.id == id }

    fun edit(f: (Project) -> Project) { project = f(project); revision++ }

    fun update(id: Long, f: (Layer) -> Layer) =
        edit { p -> p.copy(layers = p.layers.map { if (it.id == id) f(it) else it }) }

    fun seek(ms: Long) { playheadMs = ms.coerceIn(0L, project.durationMs) }

    fun add(l: Layer): Long {
        var newId = 0L
        edit { p ->
            newId = p.nextId
            p.copy(layers = p.layers + l.copy(id = newId, fx = l.fx?.copy(uid = newId)), nextId = newId + 1L)
        }
        selectedId = newId
        return newId
    }

    fun remove(id: Long) {
        edit { p -> p.copy(layers = p.layers.filter { it.id != id }) }
        if (selectedId == id) selectedId = null
        if (playheadMs > project.durationMs) playheadMs = project.durationMs
    }

    fun duplicate(id: Long) {
        val src = layer(id) ?: return
        var newId = 0L
        edit { p ->
            newId = p.nextId
            val i = p.layers.indexOfFirst { it.id == id }
            val copy = src.copy(id = newId, name = src.name, x = src.x + 0.05f, y = src.y - 0.05f, fx = src.fx?.copy(uid = newId))
            val list = p.layers.toMutableList(); list.add(i + 1, copy)
            p.copy(layers = list, nextId = newId + 1L)
        }
        selectedId = newId
    }

    /** Belah layer di playhead. Mengembalikan false bila playhead di luar/terlalu dekat tepi layer. */
    fun split(id: Long): Boolean {
        val l = layer(id) ?: return false
        val at = playheadMs
        if (at <= l.startMs + 100L || at >= l.endMs - 100L) return false
        val off = at - l.startMs
        var secondId = 0L
        edit { p ->
            secondId = p.nextId
            val first = l.copy(durMs = off)
            val shifted = HashMap<String, List<Keyframe>>()
            for ((k, list) in l.kf) shifted[k] = list.map { it.copy(t = it.t - off) }
            val second = l.copy(
                id = secondId, startMs = at, durMs = l.durMs - off,
                trimInMs = if (l.type == LayerType.VIDEO || l.type == LayerType.AUDIO) l.trimInMs + off else l.trimInMs,
                kf = shifted, fx = l.fx?.copy(uid = secondId)
            )
            val out = ArrayList<Layer>()
            for (x in p.layers) { if (x.id == id) { out.add(first); out.add(second) } else out.add(x) }
            p.copy(layers = out, nextId = secondId + 1L)
        }
        selectedId = secondId
        return true
    }

    fun moveZ(id: Long, delta: Int) = edit { p ->
        val i = p.layers.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j !in p.layers.indices) p
        else { val m = p.layers.toMutableList(); val t = m.removeAt(i); m.add(j, t); p.copy(layers = m) }
    }

    fun setProp(id: Long, prop: String, v: Float) { val t = playheadMs; update(id) { it.withProp(prop, v, t) } }
    fun toggleKey(id: Long, prop: String) { val t = playheadMs; update(id) { it.toggleKey(prop, t) } }
    fun valueOf(l: Layer, prop: String): Float = l.valueAt(prop, playheadMs)

    // ---------------------------------------------------------------- undo / redo
    fun commit() {
        if (project == committed) return
        undoStack.add(committed)
        if (undoStack.size > 80) undoStack.removeAt(0)
        redoStack.clear()
        committed = project
        flags()
    }

    fun undo() {
        commit()
        if (undoStack.isEmpty()) return
        redoStack.add(project)
        apply(undoStack.removeAt(undoStack.size - 1))
    }

    fun redo() {
        commit()
        if (redoStack.isEmpty()) return
        undoStack.add(project)
        apply(redoStack.removeAt(redoStack.size - 1))
    }

    private fun apply(p: Project) {
        project = p; committed = p
        if (selectedId != null && p.layers.none { it.id == selectedId }) selectedId = null
        playheadMs = playheadMs.coerceAtMost(p.durationMs)
        flags(); revision++
    }

    private fun flags() { canUndo = undoStack.isNotEmpty(); canRedo = redoStack.isNotEmpty() }
}
