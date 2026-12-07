package com.jayden.motionstudio.data

import android.content.Context
import com.jayden.motionstudio.effects.FxLayer
import com.jayden.motionstudio.effects.FxPreset
import com.jayden.motionstudio.effects.PresetCatalog
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Preset milik pengguna (hasil impor). Disimpan di penyimpanan internal aplikasi; skema sama dengan presets.json. */
object UserPresets {
    private const val FILE = "user_presets.json"
    private const val MAX_STORED = 500
    private val lock = Any()

    /** Lokasi gambar pratinjau preset impor (belum tentu ada). */
    fun thumbFile(ctx: Context, id: String): File = File(File(ctx.filesDir, "user_thumbs"), "$id.jpg")

    fun load(ctx: Context): List<FxPreset> = synchronized(lock) {
        try {
            val f = File(ctx.filesDir, FILE)
            if (!f.exists()) return emptyList()
            val arr = JSONObject(f.readText()).getJSONArray("presets")
            val out = ArrayList<FxPreset>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val ls = o.optJSONArray("layers") ?: continue
                val layers = ArrayList<FxLayer>()
                for (j in 0 until ls.length()) ls.optJSONObject(j)?.let { l -> PresetCatalog.layerFromJson(l)?.let { layers.add(it) } }
                val id = o.optString("id")
                if (id.isNotEmpty() && layers.isNotEmpty()) out.add(FxPreset(id, o.optString("name", "Preset"), "SAYA", layers))
            }
            out
        } catch (e: Throwable) { emptyList() }
    }

    /** Tambahkan preset hasil impor (id dibuat baru). Mengembalikan daftar terbaru. */
    fun add(ctx: Context, list: List<FxPreset>): List<FxPreset> = synchronized(lock) {
        val cur = ArrayList(load(ctx))
        val stamp = System.currentTimeMillis().toString(36)
        list.forEachIndexed { i, p -> cur.add(FxPreset("user_${stamp}_$i", p.name, "SAYA", p.layers)) }
        val trimmed = if (cur.size > MAX_STORED) cur.subList(cur.size - MAX_STORED, cur.size).toList() else cur
        save(ctx, trimmed); trimmed
    }

    fun delete(ctx: Context, id: String): List<FxPreset> = synchronized(lock) {
        runCatching { thumbFile(ctx, id).delete() }
        val cur = load(ctx).filter { it.id != id }
        save(ctx, cur); cur
    }

    private fun arr(a: FloatArray) = JSONArray().also { j -> a.forEach { j.put(it.toDouble()) } }

    private fun save(ctx: Context, list: List<FxPreset>) {
        try {
            val presets = JSONArray()
            list.forEach { p ->
                val ls = JSONArray()
                p.layers.forEach { l ->
                    ls.put(JSONObject().put("f", l.family).put("m", l.mode.toDouble()).put("a", arr(l.a)).put("b", arr(l.b)).put("c", arr(l.c)).put("c1", arr(l.col1)).put("c2", arr(l.col2)))
                }
                presets.put(JSONObject().put("id", p.id).put("name", p.name).put("layers", ls))
            }
            val tmp = File(ctx.filesDir, "$FILE.tmp")
            tmp.writeText(JSONObject().put("version", 1).put("presets", presets).toString())
            val dst = File(ctx.filesDir, FILE)
            if (!tmp.renameTo(dst)) { dst.writeText(tmp.readText()); tmp.delete() }
        } catch (e: Throwable) { /* gagal menulis: abaikan, preset tetap ada di memori sesi ini */ }
    }
}
