package com.jayden.motionstudio.effects

import android.content.Context
import android.opengl.GLES20
import org.json.JSONArray
import org.json.JSONObject

/** Satu layer preset: memakai salah satu dari 6 shader "family". */
class FxLayer(
    val family: String,          // grade | glitch | distort | light | style | blur
    val mode: Float,
    val a: FloatArray, val b: FloatArray, val c: FloatArray,
    val col1: FloatArray, val col2: FloatArray
)

data class FxPreset(val id: String, val name: String, val category: String, val layers: List<FxLayer>) {
    /** nama drawable thumbnail (res/drawable-nodpi/fxp_<id>.jpg) */
    val thumbName get() = "fxp_$id"
}

object PresetCatalog {
    private val VALID_FAMILIES = setOf("grade", "glitch", "distort", "light", "style", "blur")
    private var cache: List<FxPreset>? = null

    @Synchronized
    fun all(ctx: Context): List<FxPreset> = cache ?: load(ctx).also { cache = it }

    fun thumbRes(ctx: Context, p: FxPreset): Int =
        ctx.resources.getIdentifier(p.thumbName, "drawable", ctx.packageName)

    private fun load(ctx: Context): List<FxPreset> {
        val root = JSONObject(ctx.assets.open("presets/presets.json").bufferedReader().use { it.readText() })
        val arr = root.getJSONArray("presets")
        val out = ArrayList<FxPreset>(arr.length())
        for (i in 0 until arr.length()) {
            // Satu entri rusak tidak boleh menggagalkan seluruh katalog.
            runCatching {
                val o = arr.getJSONObject(i)
                val ls = o.getJSONArray("layers")
                val layers = ArrayList<FxLayer>()
                for (j in 0 until ls.length()) {
                    val l = ls.optJSONObject(j) ?: continue
                    layerFromJson(l)?.let { layers.add(it) }
                }
                if (layers.isNotEmpty()) out.add(FxPreset(o.getString("id"), o.getString("name"), o.getString("cat"), layers))
            }
        }
        return out
    }

    /** Satu layer dari JSON ({"f","m","a","b","c","c1","c2"}); null jika family tidak dikenal. Array selalu sepanjang yang dibutuhkan. */
    fun layerFromJson(l: JSONObject): FxLayer? {
        val fam = l.optString("f")
        if (fam !in VALID_FAMILIES) return null
        return FxLayer(
            fam, l.optDouble("m", 0.0).toFloat().let { if (it.isNaN() || it.isInfinite()) 0f else it },
            fa(l.optJSONArray("a"), 4), fa(l.optJSONArray("b"), 4), fa(l.optJSONArray("c"), 4),
            fa(l.optJSONArray("c1"), 3), fa(l.optJSONArray("c2"), 3)
        )
    }

    /** Selalu mengembalikan array tepat [n] elemen, supaya glUniform*fv tidak pernah melempar exception. */
    private fun fa(a: JSONArray?, n: Int) = FloatArray(n) { i ->
        if (a == null || i >= a.length()) 0f else a.optDouble(i, 0.0).toFloat().let { if (it.isNaN() || it.isInfinite()) 0f else it }
    }

    /** Kirim parameter satu layer ke program GL yang sedang aktif (glUseProgram sudah dipanggil). */
    fun applyUniforms(program: Int, l: FxLayer, timeSec: Float, intensity: Float, w: Int, h: Int) {
        fun loc(n: String) = GLES20.glGetUniformLocation(program, n)
        GLES20.glUniform1f(loc("uTime"), timeSec)
        GLES20.glUniform1f(loc("uIntensity"), intensity)
        GLES20.glUniform2f(loc("uRes"), w.toFloat(), h.toFloat())
        GLES20.glUniform1f(loc("uMode"), l.mode)
        GLES20.glUniform4fv(loc("uA"), 1, l.a, 0)
        GLES20.glUniform4fv(loc("uB"), 1, l.b, 0)
        GLES20.glUniform4fv(loc("uC"), 1, l.c, 0)
        GLES20.glUniform3fv(loc("uCol1"), 1, l.col1, 0)
        GLES20.glUniform3fv(loc("uCol2"), 1, l.col2, 0)
    }
}
