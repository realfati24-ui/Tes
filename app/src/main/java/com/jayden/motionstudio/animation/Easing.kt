package com.jayden.motionstudio.animation

import android.content.Context
import org.json.JSONObject
import kotlin.math.abs

/** Kurva cubic-bezier (x1,y1,x2,y2) seperti CSS/Alight Motion. Dasar untuk Graph Editor. */
data class EasingCurve(val id: String, val name: String, val group: String, val x1: Float, val y1: Float, val x2: Float, val y2: Float) {
    /** t = progres waktu 0..1 -> nilai 0..1 (bisa keluar rentang untuk overshoot). */
    fun value(t: Float): Float = Easing.cubicBezier(x1, y1, x2, y2, t)
}

object Easing {
    private fun bez(a: Float, b: Float, s: Float): Float {
        val u = 1f - s
        return 3f * a * u * u * s + 3f * b * u * s * s + s * s * s
    }
    private fun dbez(a: Float, b: Float, s: Float): Float {
        val u = 1f - s
        return 3f * a * u * u + 6f * (b - a) * u * s + 3f * (1f - b) * s * s
    }

    fun cubicBezier(x1: Float, y1: Float, x2: Float, y2: Float, t: Float): Float {
        if (t <= 0f) return 0f
        if (t >= 1f) return 1f
        var s = t
        repeat(8) {                                   // Newton-Raphson
            val x = bez(x1, x2, s) - t
            if (abs(x) < 1e-5f) return bez(y1, y2, s)
            val d = dbez(x1, x2, s)
            if (abs(d) < 1e-6f) return@repeat
            s -= x / d
        }
        var lo = 0f; var hi = 1f; s = t                // fallback: bisection
        repeat(24) {
            val x = bez(x1, x2, s)
            if (abs(x - t) < 1e-5f) return bez(y1, y2, s)
            if (x < t) lo = s else hi = s
            s = (lo + hi) / 2f
        }
        return bez(y1, y2, s)
    }
}

object CurvePresets {
    private var cache: List<EasingCurve>? = null
    fun all(ctx: Context): List<EasingCurve> = synchronized(this) {
        cache ?: run {
            val arr = JSONObject(ctx.assets.open("curves/curves.json").bufferedReader().use { it.readText() }).getJSONArray("curves")
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                EasingCurve(o.getString("id"), o.getString("name"), o.optString("group"),
                    o.getDouble("x1").toFloat(), o.getDouble("y1").toFloat(), o.getDouble("x2").toFloat(), o.getDouble("y2").toFloat())
            }.also { cache = it }
        }
    }
}
