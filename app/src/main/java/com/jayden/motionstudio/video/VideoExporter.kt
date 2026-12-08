package com.jayden.motionstudio.video

import android.content.Context
import android.graphics.Bitmap
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import com.jayden.motionstudio.engine.EffectRenderer
import com.jayden.motionstudio.effects.FxPreset
import com.jayden.motionstudio.effects.PresetCatalog
import com.jayden.motionstudio.data.UserPresets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class ExportSettings(val shortSide: Int, val fps: Int)

/**
 * Ekspor MP4 (H.264 + AAC) tanpa library tambahan:
 *  1. audio semua layer di-decode ke PCM sementara, dicampur, di-encode AAC (m4a sementara)
 *  2. setiap frame: compositor CPU -> efek GPU (EffectRenderer) -> encoder H.264 (ByteBuffer, timestamp eksak)
 *  3. audio disalin ke MP4 akhir
 */
object VideoExporter {
    private const val SR = 44100
    private const val VIDEO_MIME = "video/avc"

    fun targetSize(p: Project, shortSide: Int): Pair<Int, Int> {
        val aspect = p.width.toFloat() / p.height.toFloat()
        var w: Int; var h: Int
        if (aspect >= 1f) { h = shortSide; w = (shortSide * aspect).roundToInt() } else { w = shortSide; h = (shortSide / aspect).roundToInt() }
        val big = max(w, h)
        if (big > 4096) { val k = 4096f / big; w = (w * k).toInt(); h = (h * k).toInt() }
        return Pair(max(16, w and 1.inv()), max(16, h and 1.inv()))
    }

    suspend fun export(ctx: Context, project: Project, st: ExportSettings, onProgress: (Float, String) -> Unit): File =
        withContext(Dispatchers.Default) {
            val app = ctx.applicationContext
            val (w, h) = targetSize(project, st.shortSide)
            val fps = st.fps.coerceIn(10, 60)
            val durMs = project.durationMs
            val tmpDir = File(app.cacheDir, "export_tmp").also { it.deleteRecursively(); it.mkdirs() }
            val outDir = File(app.cacheDir, "exports").also { it.mkdirs() }
            val outFile = File(outDir, "Jayden_${System.currentTimeMillis()}.mp4")
            val audioFile = File(tmpDir, "mix.m4a")
            val cache = MediaCache(app)
            var renderer: EffectRenderer? = null
            var codec: MediaCodec? = null
            var muxer: MediaMuxer? = null
            var audioEx: MediaExtractor? = null
            var muxStarted = false
            try {
                // ---------------------------------------------------------------- audio
                onProgress(0f, "Menyiapkan audio…")
                val sources = ArrayList<Pair<Layer, File>>()
                val soundLayers = project.layers.filter { it.hasSound }
                soundLayers.forEachIndexed { i, l ->
                    currentCoroutineContext().ensureActive()
                    val f = File(tmpDir, "a$i.pcm")
                    if (decodeToPcm(app, l, f)) sources.add(Pair(l, f))
                    onProgress(0.08f * (i + 1) / max(1, soundLayers.size), "Menyiapkan audio…")
                }
                var hasAudio = false
                if (sources.isNotEmpty()) hasAudio = encodeMix(sources, durMs, audioFile)
                onProgress(0.1f, "Menyiapkan video…")

                // ---------------------------------------------------------------- encoder + muxer
                val bitrate = (w.toLong() * h * fps * 0.11).toLong().coerceIn(2_000_000L, 60_000_000L).toInt()
                val fmt = MediaFormat.createVideoFormat(VIDEO_MIME, w, h).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                    setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                    setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                }
                val enc = MediaCodec.createEncoderByType(VIDEO_MIME)
                codec = enc
                enc.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                enc.start()
                val mux = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                muxer = mux
                var audioIdx = -1
                if (hasAudio) {
                    val ae = MediaExtractor(); audioEx = ae
                    ae.setDataSource(audioFile.absolutePath)
                    ae.selectTrack(0)
                    audioIdx = mux.addTrack(ae.getTrackFormat(0))
                }
                var videoIdx = -1
                val info = MediaCodec.BufferInfo()

                fun drain(wait: Boolean): Boolean {
                    while (true) {
                        val oi = enc.dequeueOutputBuffer(info, if (wait) 10_000L else 0L)
                        if (oi == MediaCodec.INFO_TRY_AGAIN_LATER) return false
                        if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                            videoIdx = mux.addTrack(enc.outputFormat); mux.start(); muxStarted = true
                        } else if (oi >= 0) {
                            val ob = enc.getOutputBuffer(oi)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) info.size = 0
                            if (ob != null && info.size > 0 && muxStarted) {
                                ob.position(info.offset); ob.limit(info.offset + info.size)
                                mux.writeSampleData(videoIdx, ob, info)
                            }
                            enc.releaseOutputBuffer(oi, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return true
                        }
                    }
                }

                // ---------------------------------------------------------------- render frame
                var rendererError: String? = null
                val r = EffectRenderer(app, { m -> rendererError = m }, { _, _, _ -> })
                renderer = r
                r.setPresets(runCatching { PresetCatalog.all(app) }.getOrDefault(emptyList<FxPreset>()) + runCatching { UserPresets.load(app) }.getOrDefault(emptyList<FxPreset>()))
                val frames = max(1, ceil(durMs * fps / 1000.0).toInt())
                val px = IntArray(w * h)
                var canvasBmp: Bitmap? = null
                for (f in 0 until frames) {
                    currentCoroutineContext().ensureActive()
                    val tMs = f * 1000L / fps
                    val res = Compositor.compose(project, tMs, w, h, canvasBmp) { l, t -> cache.frame(l, t, max(w, h), 0L) }
                    canvasBmp = res.bitmap
                    r.timeOverride = tMs / 1000f
                    r.setStack(fxStackAt(project, tMs))
                    r.setBitmap(res.bitmap)
                    val cap = captureFrame(r) ?: throw IllegalStateException(rendererError ?: "Render GPU gagal pada frame $f")
                    val out = if (cap.width != w || cap.height != h) {
                        val sc = Bitmap.createScaledBitmap(cap, w, h, true)
                        if (sc !== cap) cap.recycle()
                        sc
                    } else cap
                    var idx = -1
                    while (true) {
                        drain(false)
                        idx = enc.dequeueInputBuffer(10_000L)
                        if (idx >= 0) break
                        currentCoroutineContext().ensureActive()
                    }
                    feed(enc, idx, out, px, w, h)
                    enc.queueInputBuffer(idx, 0, w * h * 3 / 2, f * 1_000_000L / fps, 0)
                    out.recycle()
                    if (f % 4 == 0) onProgress(0.1f + 0.87f * f / frames, "Mengekspor frame ${f + 1}/$frames")
                }
                // EOS
                var eIdx = -1
                while (true) { eIdx = enc.dequeueInputBuffer(10_000L); if (eIdx >= 0) break; drain(false) }
                enc.queueInputBuffer(eIdx, 0, 0, frames * 1_000_000L / fps, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                while (!drain(true)) { currentCoroutineContext().ensureActive() }

                // ---------------------------------------------------------------- salin audio
                val ae = audioEx
                if (ae != null && audioIdx >= 0 && muxStarted) {
                    onProgress(0.98f, "Menggabungkan audio…")
                    val bb = ByteBuffer.allocate(1 shl 18)
                    val bi = MediaCodec.BufferInfo()
                    while (true) {
                        val n = ae.readSampleData(bb, 0)
                        if (n < 0) break
                        bi.set(0, n, ae.sampleTime, ae.sampleFlags)
                        mux.writeSampleData(audioIdx, bb, bi)
                        ae.advance()
                    }
                }
                onProgress(1f, "Selesai")
                outFile
            } catch (e: Throwable) {
                runCatching { outFile.delete() }
                throw e
            } finally {
                runCatching { codec?.stop() }; runCatching { codec?.release() }
                if (muxStarted) runCatching { muxer?.stop() }
                runCatching { muxer?.release() }
                runCatching { audioEx?.release() }
                runCatching { renderer?.release() }
                cache.release()
                runCatching { tmpDir.deleteRecursively() }
            }
        }

    private suspend fun captureFrame(r: EffectRenderer): Bitmap? = suspendCancellableCoroutine { cont ->
        r.capture { bmp, _ ->
            if (cont.isActive) cont.resume(bmp) else bmp?.recycle()
        }
    }

    // ------------------------------------------------------------------ Bitmap -> buffer encoder
    private fun feed(enc: MediaCodec, idx: Int, bmp: Bitmap, px: IntArray, w: Int, h: Int) {
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        val img: Image? = runCatching { enc.getInputImage(idx) }.getOrNull()
        if (img != null) {
            val yP = img.planes[0]; val uP = img.planes[1]; val vP = img.planes[2]
            val yb = yP.buffer; val ub = uP.buffer; val vb = vP.buffer
            for (j in 0 until h) {
                val row = j * w
                val yBase = j * yP.rowStride
                for (i in 0 until w) {
                    val c = px[row + i]
                    val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
                    yb.put(yBase + i * yP.pixelStride, ((66 * r + 129 * g + 25 * b + 128 shr 8) + 16).toByte())
                    if ((j and 1) == 0 && (i and 1) == 0) {
                        val ui = (j shr 1) * uP.rowStride + (i shr 1) * uP.pixelStride
                        val vi = (j shr 1) * vP.rowStride + (i shr 1) * vP.pixelStride
                        ub.put(ui, ((-38 * r - 74 * g + 112 * b + 128 shr 8) + 128).toByte())
                        vb.put(vi, ((112 * r - 94 * g - 18 * b + 128 shr 8) + 128).toByte())
                    }
                }
            }
        } else {                                   // cadangan: NV12
            val buf = enc.getInputBuffer(idx) ?: return
            buf.clear()
            val ySize = w * h
            for (j in 0 until h) for (i in 0 until w) {
                val c = px[j * w + i]
                val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
                buf.put(j * w + i, ((66 * r + 129 * g + 25 * b + 128 shr 8) + 16).toByte())
                if ((j and 1) == 0 && (i and 1) == 0) {
                    val o = ySize + (j shr 1) * w + (i and 1.inv())
                    buf.put(o, ((-38 * r - 74 * g + 112 * b + 128 shr 8) + 128).toByte())
                    buf.put(o + 1, ((112 * r - 94 * g - 18 * b + 128 shr 8) + 128).toByte())
                }
            }
        }
    }

    // ------------------------------------------------------------------ audio
    /** Decode bagian audio layer (trim) ke PCM s16le stereo 44.1 kHz. */
    private fun decodeToPcm(ctx: Context, l: Layer, out: File): Boolean {
        val ex = MediaExtractor()
        var dec: MediaCodec? = null
        try {
            ex.setDataSource(ctx, Uri.parse(l.uri), null)
            var ti = -1
            for (i in 0 until ex.trackCount) {
                val mime = ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) { ti = i; break }
            }
            if (ti < 0) return false
            ex.selectTrack(ti)
            val fmt = ex.getTrackFormat(ti)
            val mime = fmt.getString(MediaFormat.KEY_MIME) ?: return false
            val d = MediaCodec.createDecoderByType(mime)
            dec = d
            d.configure(fmt, null, null, 0); d.start()
            val startUs = l.trimInMs * 1000L
            val endUs = (l.trimInMs + l.durMs) * 1000L
            ex.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            var rate = if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) else SR
            var ch = if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
            val info = MediaCodec.BufferInfo()
            var inDone = false; var outDone = false
            val os = BufferedOutputStream(FileOutputStream(out), 1 shl 16)
            val rs = Resampler()
            var ratio = rate.toDouble() / SR
            val bytes = ByteBuffer.allocate(1 shl 16).order(ByteOrder.LITTLE_ENDIAN)
            os.use { stream ->
                while (!outDone) {
                    if (!inDone) {
                        val ii = d.dequeueInputBuffer(5_000L)
                        if (ii >= 0) {
                            val ib = d.getInputBuffer(ii)!!
                            val n = ex.readSampleData(ib, 0)
                            if (n < 0 || ex.sampleTime > endUs) {
                                d.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true
                            } else { d.queueInputBuffer(ii, 0, n, ex.sampleTime, 0); ex.advance() }
                        }
                    }
                    val oi = d.dequeueOutputBuffer(info, 5_000L)
                    if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val of = d.outputFormat
                        if (of.containsKey(MediaFormat.KEY_SAMPLE_RATE)) rate = of.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        if (of.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) ch = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        ratio = rate.toDouble() / SR
                    } else if (oi >= 0) {
                        val ob = d.getOutputBuffer(oi)
                        if (ob != null && info.size > 0) {
                            ob.position(info.offset); ob.limit(info.offset + info.size)
                            val sb = ob.order(ByteOrder.nativeOrder()).asShortBuffer()
                            val frames = sb.remaining() / max(1, ch)
                            var skip = 0
                            if (info.presentationTimeUs < startUs) skip = (((startUs - info.presentationTimeUs) * rate) / 1_000_000L).toInt()
                            val n = frames - skip
                            if (n > 0 && info.presentationTimeUs <= endUs) {
                                val lf = FloatArray(n); val rf = FloatArray(n)
                                for (k in 0 until n) {
                                    val base = (skip + k) * ch
                                    val a = sb.get(base) / 32768f
                                    val b = if (ch > 1) sb.get(base + 1) / 32768f else a
                                    lf[k] = a; rf[k] = b
                                }
                                rs.process(lf, rf, n, ratio) { a, b ->
                                    if (bytes.remaining() < 4) { stream.write(bytes.array(), 0, bytes.position()); bytes.clear() }
                                    bytes.putShort((a.coerceIn(-1f, 1f) * 32767f).toInt().toShort())
                                    bytes.putShort((b.coerceIn(-1f, 1f) * 32767f).toInt().toShort())
                                }
                            }
                        }
                        d.releaseOutputBuffer(oi, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true
                    }
                }
                if (bytes.position() > 0) stream.write(bytes.array(), 0, bytes.position())
            }
            return out.length() > 0L
        } catch (e: Throwable) {
            return false
        } finally {
            runCatching { dec?.stop() }; runCatching { dec?.release() }; runCatching { ex.release() }
        }
    }

    private class Resampler {
        var inBase = 0L; var outCount = 0L; var prevL = 0f; var prevR = 0f
        inline fun process(l: FloatArray, r: FloatArray, n: Int, ratio: Double, emit: (Float, Float) -> Unit) {
            while (true) {
                val p = outCount * ratio
                val i0 = floor(p).toLong()
                val frac = (p - i0).toFloat()
                val i1 = i0 + 1
                if (i1 >= inBase + n) break
                val aL: Float; val aR: Float
                if (i0 < inBase) { aL = prevL; aR = prevR } else { aL = l[(i0 - inBase).toInt()]; aR = r[(i0 - inBase).toInt()] }
                val bL = l[(i1 - inBase).toInt()]; val bR = r[(i1 - inBase).toInt()]
                emit(aL + (bL - aL) * frac, aR + (bR - aR) * frac)
                outCount++
            }
            prevL = l[n - 1]; prevR = r[n - 1]
            inBase += n
        }
    }

    /** Campur semua PCM (volume, posisi mulai) lalu encode AAC ke file m4a. */
    private fun encodeMix(src: List<Pair<Layer, File>>, totalMs: Long, out: File): Boolean {
        val fmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SR, 2).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 160_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 1 shl 16)
        }
        val enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val mux = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val rafs = ArrayList<RandomAccessFile>()
        var started = false
        try {
            enc.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE); enc.start()
            src.forEach { rafs.add(RandomAccessFile(it.second, "r")) }
            val info = MediaCodec.BufferInfo()
            var track = -1
            fun drain(wait: Boolean): Boolean {
                while (true) {
                    val oi = enc.dequeueOutputBuffer(info, if (wait) 10_000L else 0L)
                    if (oi == MediaCodec.INFO_TRY_AGAIN_LATER) return false
                    if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { track = mux.addTrack(enc.outputFormat); mux.start(); started = true }
                    else if (oi >= 0) {
                        val ob = enc.getOutputBuffer(oi)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) info.size = 0
                        if (ob != null && info.size > 0 && started) { ob.position(info.offset); ob.limit(info.offset + info.size); mux.writeSampleData(track, ob, info) }
                        enc.releaseOutputBuffer(oi, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return true
                    }
                }
            }
            val total = totalMs * SR / 1000L
            val chunk = 1024
            val mix = IntArray(chunk * 2)
            val raw = ByteArray(chunk * 4)
            val outBytes = ByteArray(chunk * 4)
            var frame = 0L
            while (true) {
                drain(false)
                val idx = enc.dequeueInputBuffer(10_000L)
                if (idx < 0) continue
                if (frame >= total) { enc.queueInputBuffer(idx, 0, 0, frame * 1_000_000L / SR, MediaCodec.BUFFER_FLAG_END_OF_STREAM); break }
                val n = min(chunk.toLong(), total - frame).toInt()
                java.util.Arrays.fill(mix, 0)
                for (k in src.indices) {
                    val l = src[k].first
                    val ls = l.startMs * SR / 1000L
                    val le = ls + l.durMs * SR / 1000L
                    val a = max(frame, ls); val b = min(frame + n, le)
                    if (b <= a) continue
                    val cnt = (b - a).toInt()
                    val raf = rafs[k]
                    raf.seek((a - ls) * 4L)
                    val got = raf.read(raw, 0, cnt * 4)
                    if (got <= 0) continue
                    val gain = l.volume.coerceIn(0f, 2f)
                    val off = (a - frame).toInt()
                    var q = 0
                    while (q + 3 < got) {
                        val sl = (raw[q].toInt() and 255) or (raw[q + 1].toInt() shl 8)
                        val sr = (raw[q + 2].toInt() and 255) or (raw[q + 3].toInt() shl 8)
                        val mi = (off + q / 4) * 2
                        mix[mi] += (sl.toShort() * gain).toInt()
                        mix[mi + 1] += (sr.toShort() * gain).toInt()
                        q += 4
                    }
                }
                for (i in 0 until n * 2) {
                    val v = mix[i].coerceIn(-32768, 32767)
                    outBytes[i * 2] = (v and 255).toByte(); outBytes[i * 2 + 1] = ((v shr 8) and 255).toByte()
                }
                val ib = enc.getInputBuffer(idx)!!
                ib.clear(); ib.put(outBytes, 0, n * 4)
                enc.queueInputBuffer(idx, 0, n * 4, frame * 1_000_000L / SR, 0)
                frame += n
            }
            while (!drain(true)) { /* tunggu EOS */ }
            return started
        } finally {
            runCatching { enc.stop() }; runCatching { enc.release() }
            if (started) runCatching { mux.stop() }
            runCatching { mux.release() }
            rafs.forEach { runCatching { it.close() } }
        }
    }
}
