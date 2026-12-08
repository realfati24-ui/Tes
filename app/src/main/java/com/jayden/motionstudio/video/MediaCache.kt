package com.jayden.motionstudio.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class MediaInfo(val durMs: Long, val w: Int, val h: Int, val hasAudio: Boolean)

fun displayName(ctx: Context, uri: Uri): String = runCatching {
    ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
}.getOrNull() ?: (uri.lastPathSegment ?: "Media")

fun probeVideo(ctx: Context, uri: Uri): MediaInfo? {
    val r = MediaMetadataRetriever()
    return try {
        r.setDataSource(ctx, uri)
        val d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        var w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        var h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        if (rot == 90 || rot == 270) { val t = w; w = h; h = t }
        val aud = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
        if (d <= 0L || w <= 0) null else MediaInfo(d, w, h, aud)
    } catch (e: Throwable) { null } finally { runCatching { r.release() } }
}

fun probeAudio(ctx: Context, uri: Uri): Long? {
    val r = MediaMetadataRetriever()
    return try {
        r.setDataSource(ctx, uri)
        r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.takeIf { it > 0L }
    } catch (e: Throwable) { null } finally { runCatching { r.release() } }
}

fun decodeImage(ctx: Context, uri: Uri, maxSide: Int): Bitmap? = try {
    val cr = ctx.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) null else {
        var s = 1
        while (max(bounds.outWidth, bounds.outHeight) / s > maxSide * 2) s *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = s; inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val raw = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        if (raw == null) null else {
            val ori = runCatching {
                cr.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
            }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
            val m = Matrix()
            when (ori) {
                ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
                else -> Unit
            }
            val sc = min(1f, maxSide.toFloat() / max(raw.width, raw.height))
            m.postScale(sc, sc)
            val out = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
            if (out !== raw) raw.recycle()
            out
        }
    }
} catch (e: Throwable) { null }

/** Cache frame video/gambar untuk compositor. Dipakai dari SATU thread decode (dibungkus @Synchronized untuk keamanan). */
class MediaCache(private val ctx: Context) {
    private class Vid(val r: MediaMetadataRetriever, val dw: Int, val dh: Int) { var unscaled = false }
    private class Cached(val ms: Long, val side: Int, val bmp: Bitmap)

    private val vids = HashMap<String, Vid?>()
    private val images = HashMap<String, Bitmap>()
    private val last = HashMap<Long, Cached>()

    @Synchronized
    fun frame(l: Layer, tAbs: Long, maxSide: Int, tolMs: Long = 8L): Bitmap? = when (l.type) {
        LayerType.IMAGE -> image(l.uri, maxSide)
        LayerType.VIDEO -> video(l, tAbs, maxSide, tolMs)
        else -> null
    }

    private fun image(uri: String, maxSide: Int): Bitmap? {
        val key = "$uri#$maxSide"
        images[key]?.let { return it }
        val b = decodeImage(ctx, Uri.parse(uri), maxSide) ?: return null
        if (images.size > 6) images.clear()
        images[key] = b
        return b
    }

    private fun openVid(uri: String): Vid? = try {
        val r = MediaMetadataRetriever()
        r.setDataSource(ctx, Uri.parse(uri))
        var w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        var h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        if (rot == 90 || rot == 270) { val t = w; w = h; h = t }
        if (w <= 0 || h <= 0) { r.release(); null } else Vid(r, w, h)
    } catch (e: Throwable) { null }

    private fun video(l: Layer, tAbs: Long, maxSide: Int, tol: Long): Bitmap? {
        val srcMs = (l.trimInMs + (tAbs - l.startMs)).coerceIn(0L, max(0L, l.srcDurMs - 1L))
        last[l.id]?.let { c -> if (abs(c.ms - srcMs) <= tol && c.side == maxSide) return c.bmp }
        val v = vids.getOrPut(l.uri) { openVid(l.uri) } ?: return null
        val us = srcMs * 1000L
        val scale = min(1f, maxSide.toFloat() / max(v.dw, v.dh))
        val tw = max(2, (v.dw * scale).toInt())
        val th = max(2, (v.dh * scale).toInt())
        var bmp: Bitmap? = null
        try {
            if (!v.unscaled && Build.VERSION.SDK_INT >= 27 && scale < 1f) {
                bmp = v.r.getScaledFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST, tw, th)
                if (bmp != null) {
                    val ea = v.dw.toFloat() / v.dh.toFloat()
                    val ra = bmp.width.toFloat() / bmp.height.toFloat()
                    if (abs(ea - ra) / ea > 0.06f) { v.unscaled = true; bmp = null }   // perangkat salah menskalakan video berotasi
                }
            }
            if (bmp == null) {
                val full = v.r.getFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST)
                if (full != null) {
                    val s2 = min(1f, maxSide.toFloat() / max(full.width, full.height))
                    bmp = if (s2 < 1f) {
                        val sc = Bitmap.createScaledBitmap(full, max(2, (full.width * s2).toInt()), max(2, (full.height * s2).toInt()), true)
                        if (sc !== full) full.recycle()
                        sc
                    } else full
                }
            }
        } catch (e: Throwable) { return last[l.id]?.bmp }
        val out = bmp ?: return last[l.id]?.bmp
        last[l.id] = Cached(srcMs, maxSide, out)
        return out
    }

    @Synchronized
    fun release() {
        vids.values.forEach { runCatching { it?.r?.release() } }
        vids.clear(); images.clear(); last.clear()
    }
}

/** Thumbnail kecil untuk bilah timeline (satu set per sumber, dibuat sekali). */
object Thumbs {
    private val cache = HashMap<String, List<Bitmap>>()
    const val COUNT = 10

    fun get(ctx: Context, l: Layer): List<Bitmap> {
        synchronized(cache) { cache[l.uri]?.let { return it } }
        val out = ArrayList<Bitmap>()
        if (l.type == LayerType.IMAGE) {
            decodeImage(ctx, Uri.parse(l.uri), 160)?.let { out.add(it) }
        } else if (l.type == LayerType.VIDEO) {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(ctx, Uri.parse(l.uri))
                for (i in 0 until COUNT) {
                    val ms = (l.srcDurMs * (i + 0.5) / COUNT).toLong()
                    val full = r.getFrameAtTime(ms * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                    val k = min(1f, 120f / full.height)
                    val b = if (k < 1f) Bitmap.createScaledBitmap(full, max(2, (full.width * k).toInt()), max(2, (full.height * k).toInt()), true) else full
                    if (b !== full) full.recycle()
                    out.add(b)
                }
            } catch (e: Throwable) { /* thumbnail opsional */ } finally { runCatching { r.release() } }
        }
        if (out.isNotEmpty()) synchronized(cache) { cache[l.uri] = out }
        return out
    }
}

/** Audio preview: satu MediaPlayer per layer yang bersuara. Dipanggil dari main thread. */
class AudioPreview(private val ctx: Context) {
    private class P(val mp: MediaPlayer) { @Volatile var ready = false; @Volatile var started = false; @Volatile var want = false }
    private val players = HashMap<Long, P>()

    fun sync(layers: List<Layer>, tMs: Long, playing: Boolean) {
        val live = HashSet<Long>()
        if (playing) {
            for (l in layers) {
                if (!l.hasSound || !l.activeAt(tMs)) continue
                live.add(l.id)
                var p = players[l.id]
                if (p == null) { p = create(l) ?: continue; players[l.id] = p }
                p.want = true
                runCatching { p.mp.setVolume(l.volume.coerceIn(0f, 1f), l.volume.coerceIn(0f, 1f)) }
                if (p.ready && !p.started) startAt(p, l, tMs)
            }
        }
        val it = players.entries.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (e.key !in live) {
                e.value.want = false
                runCatching { e.value.mp.release() }
                it.remove()
            }
        }
    }

    private fun startAt(p: P, l: Layer, tMs: Long) {
        p.started = true
        val pos = (l.trimInMs + (tMs - l.startMs)).coerceAtLeast(0L).toInt()
        runCatching {
            p.mp.setOnSeekCompleteListener { if (p.want) runCatching { it.start() } }
            p.mp.seekTo(pos)
        }
    }

    private fun create(l: Layer): P? = try {
        val mp = MediaPlayer()
        val p = P(mp)
        mp.setDataSource(ctx, Uri.parse(l.uri))
        mp.setOnPreparedListener { p.ready = true }
        mp.setOnErrorListener { _, _, _ -> p.want = false; true }
        mp.prepareAsync()
        p
    } catch (e: Throwable) { null }

    fun stopAll() {
        players.values.forEach { it.want = false; runCatching { it.mp.release() } }
        players.clear()
    }
}
