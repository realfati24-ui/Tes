package com.jayden.motionstudio.video

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Typeface
import kotlin.math.max
import kotlin.math.min

/**
 * Menggabungkan layer visual (video/foto/teks) menjadi satu frame di CPU.
 * Bitmap hasil sudah di-FLIP vertikal (konvensi EffectRenderer: input di-flip, output tegak).
 */
object Compositor {
    class Result(val bitmap: Bitmap, val quads: Map<Long, FloatArray>)   // quads: 8 angka dinormalisasi 0..1 (TL,TR,BR,BL), koordinat tegak

    private val modes = arrayOf<PorterDuff.Mode?>(null, PorterDuff.Mode.MULTIPLY, PorterDuff.Mode.SCREEN, PorterDuff.Mode.OVERLAY,
        PorterDuff.Mode.ADD, PorterDuff.Mode.DARKEN, PorterDuff.Mode.LIGHTEN)

    fun compose(p: Project, t: Long, w: Int, h: Int, reuse: Bitmap?, fetch: (Layer, Long) -> Bitmap?): Result {
        val bmp = if (reuse != null && reuse.width == w && reuse.height == h && reuse.isMutable) reuse
        else Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.translate(0f, h.toFloat()); c.scale(1f, -1f)              // flip untuk GL
        c.drawColor(p.bg)
        val quads = HashMap<Long, FloatArray>()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        for (l in p.layers) {
            if (!l.isVisual || !l.activeAt(t)) continue
            val opa = l.valueAt(Prop.O, t).coerceIn(0f, 1f)
            val m = Matrix()
            paint.reset(); paint.isAntiAlias = true; paint.isFilterBitmap = true
            paint.alpha = (opa * 255f).toInt().coerceIn(0, 255)
            paint.xfermode = modes.getOrNull(l.blend)?.let { PorterDuffXfermode(it) }
            val sc = l.valueAt(Prop.S, t)
            val cx = w / 2f + l.valueAt(Prop.X, t) * w / 2f
            val cy = h / 2f - l.valueAt(Prop.Y, t) * h / 2f
            val rot = l.valueAt(Prop.R, t)
            val box: FloatArray
            if (l.type == LayerType.TEXT) {
                paint.textSize = (l.textSize * h).coerceAtLeast(4f)
                paint.color = l.textColor
                paint.alpha = (opa * 255f).toInt().coerceIn(0, 255)
                paint.typeface = if (l.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                paint.textAlign = Paint.Align.CENTER
                val lines = l.text.split("\n")
                val lh = paint.fontSpacing
                var tw = 1f
                for (ln in lines) tw = max(tw, paint.measureText(ln))
                val th = lh * lines.size
                m.postScale(sc, sc); m.postRotate(rot); m.postTranslate(cx, cy)
                c.save(); c.concat(m)
                var y = -th / 2f - paint.fontMetrics.ascent
                for (ln in lines) { c.drawText(ln, 0f, y, paint); y += lh }
                c.restore()
                box = floatArrayOf(-tw / 2f, -th / 2f, tw / 2f, -th / 2f, tw / 2f, th / 2f, -tw / 2f, th / 2f)
            } else {
                val b = fetch(l, t) ?: continue
                val bw = b.width.toFloat(); val bh = b.height.toFloat()
                val fit = min(w / bw, h / bh)
                m.postScale(fit * sc, fit * sc); m.postRotate(rot); m.postTranslate(cx, cy)
                c.save(); c.concat(m)
                c.drawBitmap(b, -bw / 2f, -bh / 2f, paint)
                c.restore()
                box = floatArrayOf(-bw / 2f, -bh / 2f, bw / 2f, -bh / 2f, bw / 2f, bh / 2f, -bw / 2f, bh / 2f)
            }
            val q = box.copyOf()
            m.mapPoints(q)
            for (i in 0 until 8 step 2) { q[i] = q[i] / w; q[i + 1] = q[i + 1] / h }
            quads[l.id] = q
        }
        return Result(bmp, quads)
    }
}
