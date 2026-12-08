package com.jayden.motionstudio.video

import android.content.Context
import com.jayden.motionstudio.animation.Easing
import com.jayden.motionstudio.engine.StackItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.abs

enum class LayerType { VIDEO, IMAGE, AUDIO, TEXT, EFFECT }

/** Properti yang bisa di-keyframe. */
object Prop {
    const val X = "x"; const val Y = "y"; const val S = "s"; const val R = "r"; const val O = "o"
    val all = listOf(X, Y, S, R, O)
}

/** t = ms relatif terhadap awal layer. ease = kurva menuju keyframe berikutnya. */
data class Keyframe(val t: Long, val v: Float, val ease: Int = 3)

object Ease {
    val names = listOf("Linear", "Ease In", "Ease Out", "Ease In-Out", "Overshoot", "Hold")
    fun apply(id: Int, p: Float): Float = when (id) {
        0 -> p
        1 -> Easing.cubicBezier(0.42f, 0f, 1f, 1f, p)
        2 -> Easing.cubicBezier(0f, 0f, 0.58f, 1f, p)
        3 -> Easing.cubicBezier(0.42f, 0f, 0.58f, 1f, p)
        4 -> Easing.cubicBezier(0.34f, 1.56f, 0.64f, 1f, p)
        else -> if (p >= 1f) 1f else 0f
    }
}

object Blend {
    val names = listOf("Normal", "Multiply", "Screen", "Overlay", "Add", "Darken", "Lighten")
}

data class Layer(
    val id: Long,
    val type: LayerType,
    val name: String,
    val uri: String = "",
    val startMs: Long = 0L,
    val durMs: Long = 3000L,
    val trimInMs: Long = 0L,
    val srcDurMs: Long = 0L,
    val hasAudio: Boolean = false,
    val volume: Float = 1f,
    val muted: Boolean = false,
    val hidden: Boolean = false,
    val x: Float = 0f,
    val y: Float = 0f,
    val scale: Float = 1f,
    val rot: Float = 0f,
    val opa: Float = 1f,
    val blend: Int = 0,
    val kf: Map<String, List<Keyframe>> = emptyMap(),
    val text: String = "Teks",
    val textColor: Int = -1,
    val textSize: Float = 0.08f,
    val bold: Boolean = true,
    val fx: StackItem? = null
) {
    val endMs: Long get() = startMs + durMs
    fun activeAt(t: Long): Boolean = !hidden && t >= startMs && t < startMs + durMs
    val isVisual: Boolean get() = type == LayerType.VIDEO || type == LayerType.IMAGE || type == LayerType.TEXT
    val hasSound: Boolean get() = (type == LayerType.AUDIO || (type == LayerType.VIDEO && hasAudio)) && !muted && !hidden
    /** Batas durasi maksimum (video/audio dibatasi panjang sumber). */
    val maxDurMs: Long get() = if (type == LayerType.VIDEO || type == LayerType.AUDIO) (srcDurMs - trimInMs).coerceAtLeast(100L) else 600_000L

    private fun base(prop: String): Float = when (prop) {
        Prop.X -> x; Prop.Y -> y; Prop.S -> scale; Prop.R -> rot; else -> opa
    }

    fun valueAt(prop: String, tAbs: Long): Float {
        val list = kf[prop]
        if (list.isNullOrEmpty()) return base(prop)
        val t = tAbs - startMs
        if (t <= list.first().t) return list.first().v
        if (t >= list.last().t) return list.last().v
        var i = 0
        while (i < list.size - 1 && list[i + 1].t <= t) i++
        val a = list[i]; val b = list[i + 1]
        val span = (b.t - a.t).coerceAtLeast(1L)
        val p = (t - a.t).toFloat() / span.toFloat()
        return a.v + (b.v - a.v) * Ease.apply(a.ease, p)
    }

    fun hasKeyAt(prop: String, tAbs: Long): Boolean {
        val lt = tAbs - startMs
        return kf[prop]?.any { abs(it.t - lt) <= KEY_SNAP_MS } == true
    }

    fun hasKeys(prop: String): Boolean = !kf[prop].isNullOrEmpty()

    fun setBase(prop: String, v: Float): Layer = when (prop) {
        Prop.X -> copy(x = v); Prop.Y -> copy(y = v); Prop.S -> copy(scale = v); Prop.R -> copy(rot = v); else -> copy(opa = v)
    }

    /** Ubah nilai properti: bila properti sudah punya keyframe, buat/ubah keyframe di playhead; jika tidak ubah nilai dasar. */
    fun withProp(prop: String, v: Float, tAbs: Long): Layer {
        val list = kf[prop]
        if (list.isNullOrEmpty()) return setBase(prop, v)
        val lt = (tAbs - startMs).coerceIn(0L, durMs)
        val i = list.indexOfFirst { abs(it.t - lt) <= KEY_SNAP_MS }
        val nl: List<Keyframe> = if (i >= 0) {
            val m = list.toMutableList(); m[i] = m[i].copy(v = v); m
        } else (list + Keyframe(lt, v)).sortedBy { it.t }
        return copy(kf = kf + (prop to nl))
    }

    fun toggleKey(prop: String, tAbs: Long): Layer {
        val list = kf[prop] ?: emptyList()
        val lt = (tAbs - startMs).coerceIn(0L, durMs)
        val cur = valueAt(prop, tAbs)
        val i = list.indexOfFirst { abs(it.t - lt) <= KEY_SNAP_MS }
        return if (i >= 0) {
            val m = list.toMutableList(); m.removeAt(i)
            if (m.isEmpty()) setBase(prop, cur).copy(kf = kf - prop) else copy(kf = kf + (prop to m))
        } else copy(kf = kf + (prop to (list + Keyframe(lt, cur)).sortedBy { it.t }))
    }

    fun setEaseAt(tAbs: Long, ease: Int): Layer {
        val lt = tAbs - startMs
        val nk = HashMap<String, List<Keyframe>>()
        for ((k, l) in kf) nk[k] = l.map { if (abs(it.t - lt) <= KEY_SNAP_MS) it.copy(ease = ease) else it }
        return copy(kf = nk)
    }

    companion object { const val KEY_SNAP_MS = 40L }
}

data class Project(
    val id: String,
    val name: String,
    val width: Int,
    val height: Int,
    val fps: Int = 30,
    val bg: Int = -16777216,
    val layers: List<Layer> = emptyList(),
    val nextId: Long = 1L,
    val updated: Long = 0L
) {
    val durationMs: Long get() = (layers.maxOfOrNull { it.endMs } ?: 0L).coerceAtLeast(1000L)
}

/** Efek aktif pada waktu t (urutan = urutan layer; layer atas dirender belakangan). */
fun fxStackAt(p: Project, t: Long): List<StackItem> =
    p.layers.filter { it.type == LayerType.EFFECT && it.activeAt(t) && it.fx != null }.map { it.fx!!.copy(uid = it.id) }

// ------------------------------------------------------------------ JSON
private fun stackToJson(s: StackItem) = JSONObject().put("k", s.kind.name).put("id", s.refId).put("n", s.name)
    .put("i", s.intensity.toDouble()).put("e", s.enabled).put("x", s.posX.toDouble()).put("y", s.posY.toDouble())
    .put("s", s.size.toDouble()).put("r", s.rotation.toDouble())

private fun stackFromJson(o: JSONObject): StackItem? {
    val kind = runCatching { StackItem.Kind.valueOf(o.getString("k")) }.getOrNull() ?: return null
    return StackItem(0L, kind, o.optString("id"), o.optString("n"), o.optDouble("i", 1.0).toFloat(), o.optBoolean("e", true),
        o.optDouble("x", 0.0).toFloat(), o.optDouble("y", 0.0).toFloat(), o.optDouble("s", 0.3).toFloat(), o.optDouble("r", 0.0).toFloat())
}

fun Layer.toJson(): JSONObject {
    val o = JSONObject().put("id", id).put("type", type.name).put("name", name).put("uri", uri)
        .put("start", startMs).put("dur", durMs).put("trim", trimInMs).put("src", srcDurMs)
        .put("aud", hasAudio).put("vol", volume.toDouble()).put("mute", muted).put("hid", hidden)
        .put("x", x.toDouble()).put("y", y.toDouble()).put("s", scale.toDouble()).put("r", rot.toDouble()).put("o", opa.toDouble())
        .put("blend", blend).put("text", text).put("tc", textColor).put("ts", textSize.toDouble()).put("tb", bold)
    val k = JSONObject()
    for ((p, list) in kf) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("t", it.t).put("v", it.v.toDouble()).put("e", it.ease)) }
        k.put(p, a)
    }
    o.put("kf", k)
    fx?.let { o.put("fx", stackToJson(it)) }
    return o
}

fun layerFromJson(o: JSONObject): Layer? {
    val type = runCatching { LayerType.valueOf(o.getString("type")) }.getOrNull() ?: return null
    val kfMap = HashMap<String, List<Keyframe>>()
    val ko = o.optJSONObject("kf")
    if (ko != null) {
        val it2 = ko.keys()
        while (it2.hasNext()) {
            val key = it2.next()
            val a = ko.optJSONArray(key) ?: continue
            val list = ArrayList<Keyframe>()
            for (i in 0 until a.length()) {
                val e = a.optJSONObject(i) ?: continue
                list.add(Keyframe(e.optLong("t"), e.optDouble("v").toFloat(), e.optInt("e", 3)))
            }
            if (list.isNotEmpty()) kfMap[key] = list.sortedBy { it.t }
        }
    }
    val id = o.optLong("id")
    return Layer(
        id = id, type = type, name = o.optString("name"), uri = o.optString("uri"),
        startMs = o.optLong("start"), durMs = o.optLong("dur", 3000L), trimInMs = o.optLong("trim"), srcDurMs = o.optLong("src"),
        hasAudio = o.optBoolean("aud"), volume = o.optDouble("vol", 1.0).toFloat(), muted = o.optBoolean("mute"), hidden = o.optBoolean("hid"),
        x = o.optDouble("x", 0.0).toFloat(), y = o.optDouble("y", 0.0).toFloat(), scale = o.optDouble("s", 1.0).toFloat(),
        rot = o.optDouble("r", 0.0).toFloat(), opa = o.optDouble("o", 1.0).toFloat(), blend = o.optInt("blend"),
        kf = kfMap, text = o.optString("text", "Teks"), textColor = o.optInt("tc", -1), textSize = o.optDouble("ts", 0.08).toFloat(),
        bold = o.optBoolean("tb", true), fx = o.optJSONObject("fx")?.let { stackFromJson(it) }?.copy(uid = id)
    )
}

fun Project.toJson(): JSONObject {
    val arr = JSONArray(); layers.forEach { arr.put(it.toJson()) }
    return JSONObject().put("v", 1).put("id", id).put("name", name).put("w", width).put("h", height).put("fps", fps)
        .put("bg", bg).put("next", nextId).put("updated", updated).put("layers", arr)
}

fun projectFromJson(o: JSONObject): Project {
    val arr = o.optJSONArray("layers") ?: JSONArray()
    val layers = ArrayList<Layer>()
    for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { j -> layerFromJson(j)?.let { layers.add(it) } }
    return Project(o.getString("id"), o.optString("name", "Proyek"), o.optInt("w", 1080), o.optInt("h", 1920), o.optInt("fps", 30),
        o.optInt("bg", -16777216), layers, o.optLong("next", (layers.maxOfOrNull { it.id } ?: 0L) + 1L), o.optLong("updated"))
}

object ProjectStore {
    private fun dir(ctx: Context): File = File(ctx.filesDir, "projects").also { it.mkdirs() }
    fun newId(): String = java.lang.Long.toString(System.currentTimeMillis(), 36)
    fun thumbFile(ctx: Context, id: String) = File(dir(ctx), "$id.jpg")
    fun save(ctx: Context, p: Project) {
        runCatching {
            val f = File(dir(ctx), "${p.id}.json")
            val tmp = File(dir(ctx), "${p.id}.tmp")
            tmp.writeText(p.copy(updated = System.currentTimeMillis()).toJson().toString())
            if (!tmp.renameTo(f)) { f.writeText(tmp.readText()); tmp.delete() }
        }
    }
    fun load(ctx: Context, id: String): Project? = runCatching { projectFromJson(JSONObject(File(dir(ctx), "$id.json").readText())) }.getOrNull()
    fun list(ctx: Context): List<Project> =
        (dir(ctx).listFiles { f -> f.name.endsWith(".json") } ?: emptyArray())
            .mapNotNull { f -> runCatching { projectFromJson(JSONObject(f.readText())) }.getOrNull() }
            .sortedByDescending { it.updated }
    fun delete(ctx: Context, id: String) {
        runCatching { File(dir(ctx), "$id.json").delete(); File(dir(ctx), "$id.jpg").delete() }
    }
}
