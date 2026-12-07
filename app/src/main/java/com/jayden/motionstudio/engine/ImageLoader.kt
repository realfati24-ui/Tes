package com.jayden.motionstudio.engine

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

/** Memuat gambar untuk renderer: EXIF-aware, dikecilkan, lalu di-FLIP vertikal (konvensi UV renderer). */
object ImageLoader {
    /** Resolusi kerja. Perangkat RAM kecil memakai batas lebih rendah. */
    fun defaultMaxSide(ctx: Context): Int {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        return if (am?.isLowRamDevice == true || (am?.memoryClass ?: 256) < 192) 1080 else 1600
    }

    private val FALLBACKS = intArrayOf(1600, 1280, 1080, 800, 560, 360)

    suspend fun load(ctx: Context, uri: Uri, maxSide: Int = defaultMaxSide(ctx)): Bitmap? {
        for (side in FALLBACKS) {
            if (side > maxSide) continue
            val b = once(ctx, side) { decodeUri(ctx, uri, side) }
            if (b != null) return b
        }
        return null
    }

    suspend fun loadRes(ctx: Context, resId: Int, maxSide: Int = defaultMaxSide(ctx)): Bitmap? {
        for (side in FALLBACKS) {
            if (side > maxSide) continue
            val b = once(ctx, side) { decodeRes(ctx, resId, side) }
            if (b != null) return b
        }
        return null
    }

    private suspend fun once(ctx: Context, side: Int, f: () -> Bitmap?): Bitmap? =
        withContext(Dispatchers.IO) { try { f() } catch (e: Throwable) { null } }

    private fun sampleFor(w: Int, h: Int, maxSide: Int): Int {
        var s = 1
        while (max(w, h) / s > maxSide * 2) s *= 2
        return s
    }

    private fun decodeUri(ctx: Context, uri: Uri, maxSide: Int): Bitmap? {
        val cr = ctx.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleFor(bounds.outWidth, bounds.outHeight, maxSide)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val orientation = runCatching {
            cr.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
        return finish(raw, orientation, maxSide)
    }

    private fun decodeRes(ctx: Context, resId: Int, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(ctx.resources, resId, bounds)
        if (bounds.outWidth <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleFor(bounds.outWidth, bounds.outHeight, maxSide)
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeResource(ctx.resources, resId, opts) ?: return null
        return finish(raw, ExifInterface.ORIENTATION_NORMAL, maxSide)
    }

    private fun finish(raw: Bitmap, orientation: Int, maxSide: Int): Bitmap? {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
        }
        val s = min(1f, maxSide.toFloat() / max(raw.width, raw.height))
        m.postScale(s, s)
        m.postScale(1f, -1f)                         // flip untuk GL
        val out = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
        if (out !== raw) raw.recycle()
        return out
    }
}
