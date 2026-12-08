package com.jayden.motionstudio.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import com.jayden.motionstudio.CrashLogger
import com.jayden.motionstudio.effects.EffectCatalog
import com.jayden.motionstudio.effects.FxLayer
import com.jayden.motionstudio.effects.FxPreset
import com.jayden.motionstudio.effects.PresetCatalog
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.min

/**
 * Mesin render GPU OFF-SCREEN: berjalan di thread sendiri (EGL pbuffer), TIDAK memakai GLSurfaceView/SurfaceView.
 * Hasil dikirim ke UI sebagai Bitmap biasa (onFrame) sehingga Compose tidak pernah menunggu GPU,
 * tidak ada masalah resize/urutan lapisan/siklus hidup surface.
 *
 * Anti-crash:
 *  - Setiap pass dibungkus try/catch + glGetError. Efek yang gagal dilewati dan dilaporkan lewat onItemFailed.
 *  - Semua pekerjaan GL ada di satu thread; exception tidak pernah keluar dari thread itu.
 *  - Permintaan render digabung (coalesce): jika GPU sibuk, hanya status terbaru yang dirender.
 *  - Jika sebuah frame lambat, resolusi PREVIEW diturunkan otomatis. Ekspor selalu resolusi penuh.
 *  - Ukuran dibatasi GL_MAX_TEXTURE_SIZE; OOM saat upload/ekspor dilaporkan, bukan crash.
 *
 * Bitmap masukan HARUS sudah di-flip vertikal (lihat ImageLoader); hasil keluar sudah tegak.
 */
class EffectRenderer(
    private val context: Context,
    private val onError: (String) -> Unit,
    private val onItemFailed: (uid: Long, name: String, message: String) -> Unit
) {
    /** Frame preview baru (dipanggil di main thread). */
    @Volatile var onFrame: (Bitmap) -> Unit = {}
    /** Resolusi preview diturunkan (main thread); argumen = skala baru 0..1. */
    @Volatile var onQualityReduced: (Float) -> Unit = {}

    private val main = Handler(Looper.getMainLooper())
    private val thread = HandlerThread("jayden-gpu").also { it.start() }
    private val gl = Handler(thread.looper)
    @Volatile private var released = false
    @Volatile private var pendingRender = false

    private val lock = Any()
    private var bitmap: Bitmap? = null
    private var needUpload = false

    @Volatile private var stack: List<StackItem> = emptyList()
    @Volatile private var presets: Map<String, FxPreset> = emptyMap()
    @Volatile private var animatedNow = false
    private val faulty = HashSet<Long>()
    private val faultyLock = Any()

    /** >= 0: waktu (detik) untuk efek beranimasi, dipakai preview/ekspor video agar sinkron dengan timeline. */
    @Volatile var timeOverride: Float = -1f

    var showOriginal: Boolean = false
        set(v) { field = v; requestRender() }

    /** true saat app di background: animasi berhenti. */
    var paused: Boolean = false
        set(v) { field = v; if (!v) requestRender() }

    private class CaptureReq(val callback: (Bitmap?, String?) -> Unit)
    @Volatile private var captureReq: CaptureReq? = null

    // --- EGL
    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    @Volatile private var glReady = false

    private var imgW = 0
    private var imgH = 0
    private var maxTex = 2048
    private var srcTex = 0
    private val fbo = IntArray(2)
    private val fboTex = IntArray(2)
    private var fboW = 0
    private var fboH = 0
    @Volatile private var previewScale = 1f
    @Volatile private var lastFrameMs = 0L
    private var compiledThisFrame = false   // frame yang meng-compile shader/tekstur baru tidak dipakai untuk menilai kecepatan GPU
    private val programs = HashMap<String, Int>()
    private val failedPrograms = HashMap<String, String>()
    private val auxTex = HashMap<String, Int>()
    private val auxSize = HashMap<String, IntArray>()
    private val auxFailed = HashMap<String, String>()
    private var vertexSrc = ""
    private var passthrough = 0
    private var frameErrorReported = false
    private val t0 = SystemClock.elapsedRealtime()
    private val animatedEffectIds: Set<String> by lazy {
        EffectCatalog.effects.filter { it.animated }.map { it.id }.toSet()
    }

    private val posBuf: FloatBuffer = buf(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
    private val uvBuf: FloatBuffer = buf(floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f))

    private fun buf(a: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(a); position(0) }

    init { gl.post { initGl() } }

    // ------------------------------------------------------------ API (aman dari thread mana pun)
    fun setBitmap(b: Bitmap) {
        synchronized(lock) { bitmap = b; needUpload = true }
        requestRender()
    }

    fun setStack(list: List<StackItem>) {
        stack = list.toList()
        synchronized(faultyLock) {
            val enabledUids = list.filter { it.enabled }.map { it.uid }.toSet()
            faulty.retainAll(enabledUids)       // item yang dimatikan/dihapus boleh dicoba lagi bila diaktifkan
        }
        requestRender()
    }

    fun setPresets(list: List<FxPreset>) { presets = list.associateBy { it.id }; requestRender() }

    /** Render seluruh stack pada resolusi penuh; callback di main thread. */
    fun capture(callback: (Bitmap?, String?) -> Unit) {
        val prev = captureReq
        captureReq = CaptureReq(callback)
        prev?.let { p -> main.post { p.callback(null, "Permintaan ekspor digantikan") } }
        requestRender()
    }

    /** Hentikan thread GPU. Panggil saat editor ditutup. */
    fun release() {
        released = true
        gl.removeCallbacksAndMessages(null)
        gl.post {
            runCatching { destroyGl() }
            thread.quitSafely()
        }
    }

    /** Minta satu render; permintaan beruntun digabung. */
    fun requestRender() {
        if (released || pendingRender) return
        pendingRender = true
        gl.post { renderOnce() }
    }

    // ------------------------------------------------------------ EGL / GL init
    private fun initGl() {
        try {
            val d = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (d == EGL14.EGL_NO_DISPLAY) throw IllegalStateException("EGL display tidak tersedia")
            val ver = IntArray(2)
            if (!EGL14.eglInitialize(d, ver, 0, ver, 1)) throw IllegalStateException("eglInitialize gagal")
            eglDisplay = d
            val cfgs = arrayOfNulls<EGLConfig>(1)
            val n = IntArray(1)
            var ok = EGL14.eglChooseConfig(d, intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_NONE
            ), 0, cfgs, 0, 1, n, 0)
            if (!ok || n[0] == 0) {        // cadangan: tanpa syarat alpha
                ok = EGL14.eglChooseConfig(d, intArrayOf(
                    EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE
                ), 0, cfgs, 0, 1, n, 0)
            }
            val cfg = cfgs[0]
            if (!ok || n[0] == 0 || cfg == null) throw IllegalStateException("Tidak ada konfigurasi EGL yang cocok")
            val ctx = EGL14.eglCreateContext(d, cfg, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
            if (ctx == EGL14.EGL_NO_CONTEXT) throw IllegalStateException("eglCreateContext gagal")
            eglContext = ctx
            val surf = EGL14.eglCreatePbufferSurface(d, cfg, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
            if (surf == EGL14.EGL_NO_SURFACE) throw IllegalStateException("eglCreatePbufferSurface gagal")
            eglSurface = surf
            if (!EGL14.eglMakeCurrent(d, surf, surf, ctx)) throw IllegalStateException("eglMakeCurrent gagal")

            GLES20.glDisable(GLES20.GL_DEPTH_TEST); GLES20.glDisable(GLES20.GL_BLEND)
            val v = IntArray(1)
            GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, v, 0)
            maxTex = if (v[0] > 0) v[0] else 2048
            CrashLogger.gpuInfo = "${GLES20.glGetString(GLES20.GL_RENDERER)} | ${GLES20.glGetString(GLES20.GL_VERSION)} | maxTex=$maxTex"
            vertexSrc = readAsset("shaders/common.vert")
            passthrough = GlUtil.link(vertexSrc, readAsset("shaders/passthrough.frag"))
            glReady = true
        } catch (e: Throwable) {
            glReady = false
            report("GPU tidak bisa diinisialisasi: ${e.message ?: e.javaClass.simpleName}")
        }
        if (pendingRender) { pendingRender = false; requestRender() }
    }

    private fun destroyGl() {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
            if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
            EGL14.eglTerminate(eglDisplay)
        }
        eglDisplay = EGL14.EGL_NO_DISPLAY; eglContext = EGL14.EGL_NO_CONTEXT; eglSurface = EGL14.EGL_NO_SURFACE
        glReady = false
    }

    private fun renderOnce() {
        pendingRender = false
        if (released) return
        if (!glReady) {
            captureReq?.let { c -> captureReq = null; main.post { c.callback(null, "GPU belum siap") } }
            return
        }
        try {
            drawFrame()
        } catch (e: Throwable) {
            if (!frameErrorReported) { frameErrorReported = true; report("Render gagal: ${e.message ?: e.javaClass.simpleName}") }
            runCatching { GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0) }
            runCatching { GLES20.glDisable(GLES20.GL_BLEND) }
            captureReq?.let { c -> captureReq = null; main.post { c.callback(null, "Ekspor gagal: ${e.message ?: e.javaClass.simpleName}") } }
        }
        if (animatedNow && !paused && !released) {            // animasi: maks ~15 fps dan GPU idle >= 2/3 waktu
            gl.postDelayed({ requestRender() }, max(66L, min(lastFrameMs * 3L, 500L)))
        }
    }

    // ------------------------------------------------------------ render
    private class Pass(val type: Int, val frag: String, val layer: FxLayer?, val aux: String?, val item: StackItem)

    private fun clearGlErrors() {
        var n = 0
        while (n < 8 && GLES20.glGetError() != GLES20.GL_NO_ERROR) n++     // dibatasi: context lost bisa mengembalikan error terus
    }

    private fun drawFrame() {
        val cap = captureReq
        if (cap != null) captureReq = null

        val pending: Bitmap? = synchronized(lock) { if (needUpload) { needUpload = false; bitmap } else null }
        if (pending != null) {
            try { upload(pending) } catch (e: Throwable) {
                srcTex = 0; report("Gagal mengunggah gambar ke GPU: ${e.message ?: e.javaClass.simpleName}")
            }
        }
        if (srcTex == 0 || passthrough == 0 || imgW <= 0 || imgH <= 0) {
            animatedNow = false
            cap?.let { c -> main.post { c.callback(null, "Belum ada gambar") } }
            return
        }

        compiledThisFrame = false
        val scale = if (cap != null) 1f else previewScale
        val rw = max((imgW * scale).toInt(), 16)
        val rh = max((imgH * scale).toInt(), 16)
        try {
            ensureTargets(rw, rh)
        } catch (e: Throwable) {
            if (cap == null && previewScale > 0.36f) {          // GPU tidak sanggup: coba lebih kecil
                previewScale = max(0.35f, previewScale * 0.6f)
                main.post { onQualityReduced(previewScale) }
                requestRender(); return
            }
            throw e
        }

        var input = srcTex
        var cur = -1
        var anim = false
        var ranPass = false
        val time = if (timeOverride >= 0f) timeOverride else ((SystemClock.elapsedRealtime() - t0) % 600000L) / 1000f
        val tStart = System.nanoTime()

        if (!showOriginal || cap != null) {
            for (item in stack) {
                if (!item.enabled || isFaulty(item.uid)) continue
                if (isAnimated(item)) anim = true
                val passes = layersOf(item)
                if (passes.isEmpty()) { failItem(item, "Tidak ditemukan di katalog"); continue }
                for (pass in passes) {
                    try {
                        val target = if (cur == 0) 1 else 0
                        renderPass(pass, input, target, rw, rh, time)
                        input = fboTex[target]; cur = target       // hanya maju jika pass sukses
                        ranPass = true
                    } catch (e: Throwable) {
                        failItem(item, e.message ?: e.javaClass.simpleName)
                        runCatching { GLES20.glDisable(GLES20.GL_BLEND) }
                        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
                        break
                    }
                }
            }
        }
        animatedNow = anim && cap == null

        var measured = false
        if (cap == null && ranPass && !compiledThisFrame) {
            // Penjaga kelancaran: jika GPU terlalu lambat, turunkan resolusi preview.
            GLES20.glFinish()
            val ms = (System.nanoTime() - tStart) / 1_000_000L
            lastFrameMs = ms
            measured = true
            if (ms > 120L && previewScale > 0.31f) {
                previewScale = max(0.3f, previewScale * 0.75f)
                main.post { onQualityReduced(previewScale) }
                requestRender()
            }
        }

        val bmp: Bitmap? = try {
            readBack(input, cur, rw, rh)
        } catch (e: Throwable) {
            val m = e.message ?: e.javaClass.simpleName
            if (cap != null) main.post { cap.callback(null, "Ekspor gagal: $m") } else report("Gagal membaca hasil render: $m")
            null
        }
        if (bmp != null) {
            if (cap != null) main.post { cap.callback(bmp, null) }
            else main.post { onFrame(bmp) }
        }
        if (!measured && cap == null) lastFrameMs = max(lastFrameMs / 2, 0L)
    }

    /** Satu pass: input (tekstur) -> fbo[target]. Melempar exception jika gagal. */
    private fun renderPass(pass: Pass, input: Int, target: Int, rw: Int, rh: Int, time: Float) {
        val item = pass.item
        val inten = item.intensity.coerceIn(0f, 1f)
        when (pass.type) {
            TYPE_FX -> {
                val prog = program(pass.frag)
                val auxId = if (pass.aux != null) auxTexture(pass.aux) else 0
                clearGlErrors()
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[target])
                GLES20.glViewport(0, 0, rw, rh)
                GLES20.glUseProgram(prog)
                bindInput(prog, input)
                if (auxId != 0) bindAux(prog, auxId)
                val layer = pass.layer
                if (layer != null) {
                    PresetCatalog.applyUniforms(prog, layer, time, inten, rw, rh)
                } else {
                    GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uTime"), time)
                    GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uIntensity"), inten)
                    GLES20.glUniform2f(GLES20.glGetUniformLocation(prog, "uRes"), rw.toFloat(), rh.toFloat())
                }
                drawQuad(prog)
            }
            TYPE_STICKER, TYPE_FRAME -> {
                val auxName = pass.aux ?: throw IllegalStateException("Aset tidak ada")
                val auxId = auxTexture(auxName)
                val prog = if (pass.type == TYPE_STICKER) program(pass.frag, "shaders/sticker.vert") else program(pass.frag)
                clearGlErrors()
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[target])
                GLES20.glViewport(0, 0, rw, rh)
                // 1) salin input apa adanya
                GLES20.glUseProgram(passthrough)
                bindInput(passthrough, input)
                drawQuad(passthrough)
                // 2) gambar stiker / bingkai dengan alpha blending (premultiplied)
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                try {
                    GLES20.glUseProgram(prog)
                    bindAux(prog, auxId)
                    GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uIntensity"), inten)
                    GLES20.glUniform2f(GLES20.glGetUniformLocation(prog, "uRes"), rw.toFloat(), rh.toFloat())
                    if (pass.type == TYPE_STICKER) {
                        val sz = auxSize[auxName] ?: intArrayOf(1, 1)
                        val halfW = item.size.coerceIn(0.03f, 2f) * rw / 2f
                        val halfH = halfW * sz[1].toFloat() / max(sz[0], 1)
                        GLES20.glUniform2f(GLES20.glGetUniformLocation(prog, "uCenter"), item.posX, item.posY)
                        GLES20.glUniform2f(GLES20.glGetUniformLocation(prog, "uHalfPx"), halfW, halfH)
                        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uRot"), item.rotation)
                    } else {
                        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uSlice"), FRAME_SLICE)
                    }
                    drawQuad(prog)
                } finally {
                    GLES20.glDisable(GLES20.GL_BLEND)
                }
            }
        }
        val err = GLES20.glGetError()
        if (err != GLES20.GL_NO_ERROR) throw IllegalStateException("GL error 0x${err.toString(16)}")
    }

    /** Baca hasil akhir menjadi Bitmap tegak (GL bottom-up -> flip). */
    private fun readBack(input: Int, cur: Int, w: Int, h: Int): Bitmap {
        clearGlErrors()
        if (cur >= 0) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[cur])
        } else {                                   // belum ada pass: salin gambar asli ke fbo[0]
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[0])
            GLES20.glViewport(0, 0, w, h)
            GLES20.glUseProgram(passthrough)
            bindInput(passthrough, input)
            drawQuad(passthrough)
        }
        val bb = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
        GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, bb)
        val err = GLES20.glGetError()
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        if (err != GLES20.GL_NO_ERROR) throw IllegalStateException("glReadPixels gagal (0x${err.toString(16)})")
        bb.rewind()
        val raw = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        raw.copyPixelsFromBuffer(bb)
        val flip = Matrix().apply { postScale(1f, -1f) }
        val out = Bitmap.createBitmap(raw, 0, 0, w, h, flip, false)
        if (out !== raw) raw.recycle()
        return out
    }

    // ------------------------------------------------------------ item gagal
    private fun isFaulty(uid: Long) = synchronized(faultyLock) { uid in faulty }
    private fun failItem(item: StackItem, msg: String) {
        val first = synchronized(faultyLock) { faulty.add(item.uid) }
        if (first) main.post { onItemFailed(item.uid, item.name, msg) }
    }

    private fun isAnimated(item: StackItem): Boolean = when (item.kind) {
        StackItem.Kind.EFFECT -> item.refId in animatedEffectIds
        StackItem.Kind.PRESET -> presets[item.refId]?.layers?.any { l ->
            when (l.family) {
                "glitch" -> l.a[3] > 0f || l.a[1] > 0f || l.b[1] > 0f
                "distort" -> l.mode == 0f || l.mode == 6f
                else -> false
            }
        } ?: false
        else -> false
    }

    private fun layersOf(item: StackItem): List<Pass> = when (item.kind) {
        StackItem.Kind.EFFECT -> listOf(Pass(TYPE_FX, "shaders/effects/fx_${item.refId}.frag", null, null, item))
        StackItem.Kind.PRESET -> presets[item.refId]?.layers
            ?.map { Pass(TYPE_FX, "shaders/family/fx_${it.family}.frag", it, null, item) } ?: emptyList()
        StackItem.Kind.LUT -> listOf(Pass(TYPE_FX, "shaders/lut.frag", null, "lut_${item.refId}", item))
        StackItem.Kind.OVERLAY -> listOf(Pass(TYPE_FX, "shaders/overlay.frag", null, "ov_${item.refId}", item))
        StackItem.Kind.STICKER -> listOf(Pass(TYPE_STICKER, "shaders/sticker.frag", null, "st_${item.refId}", item))
        StackItem.Kind.FRAME -> listOf(Pass(TYPE_FRAME, "shaders/frame.frag", null, "fr_${item.refId}", item))
    }

    // ------------------------------------------------------------ GL helper
    /** Compile + link dengan cache. Melempar exception (ditangkap per pass) dan mengingat kegagalan. */
    private fun program(fragPath: String, vertPath: String = "shaders/common.vert"): Int {
        val key = "$vertPath|$fragPath"
        programs[key]?.let { return it }
        failedPrograms[key]?.let { throw IllegalStateException(it) }
        return try {
            val vs = if (vertPath == "shaders/common.vert" && vertexSrc.isNotEmpty()) vertexSrc else readAsset(vertPath)
            GlUtil.link(vs, readAsset(fragPath)).also { programs[key] = it; compiledThisFrame = true }
        } catch (e: Throwable) {
            val m = "Shader gagal ($fragPath): ${e.message}"
            failedPrograms[key] = m
            throw IllegalStateException(m)
        }
    }

    /** Muat drawable (strip LUT / overlay / stiker / bingkai) sebagai tekstur, di-cache. Tanpa scaling density. */
    private fun auxTexture(name: String): Int {
        auxTex[name]?.let { return it }
        auxFailed[name]?.let { throw IllegalStateException(it) }
        try {
            val resId = context.resources.getIdentifier(name, "drawable", context.packageName)
            if (resId == 0) throw IllegalStateException("Aset tidak ditemukan: $name")
            val opts = BitmapFactory.Options().apply { inScaled = false; inPreferredConfig = Bitmap.Config.ARGB_8888 }
            val bmp = BitmapFactory.decodeResource(context.resources, resId, opts)
                ?: throw IllegalStateException("Gagal decode aset: $name")
            val t = IntArray(1)
            GLES20.glGenTextures(1, t, 0)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0])
            texParams()
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            auxSize[name] = intArrayOf(bmp.width, bmp.height)
            bmp.recycle()
            auxTex[name] = t[0]
            compiledThisFrame = true
            return t[0]
        } catch (e: Throwable) {
            val m = e.message ?: e.javaClass.simpleName
            auxFailed[name] = m
            throw IllegalStateException(m)
        }
    }

    private fun bindInput(prog: Int, tex: Int) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uTex"), 0)
    }

    private fun bindAux(prog: Int, tex: Int) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uAux"), 1)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }

    private fun drawQuad(prog: Int) {
        val aPos = GLES20.glGetAttribLocation(prog, "aPos")
        val aUv = GLES20.glGetAttribLocation(prog, "aUv")
        if (aPos < 0 || aUv < 0) throw IllegalStateException("Atribut aPos/aUv tidak ditemukan di program")
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, posBuf)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 0, uvBuf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(aPos); GLES20.glDisableVertexAttribArray(aUv)
    }

    private fun texParams() {
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    }

    private fun upload(src: Bitmap) {
        var b = src
        val longest = max(b.width, b.height)
        if (longest > maxTex) {                       // GPU tidak sanggup tekstur sebesar ini
            val k = maxTex.toFloat() / longest
            b = Bitmap.createScaledBitmap(b, max((b.width * k).toInt(), 1), max((b.height * k).toInt(), 1), true)
        }
        if (srcTex == 0) { val t = IntArray(1); GLES20.glGenTextures(1, t, 0); srcTex = t[0] }
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, srcTex)
        texParams()
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0)
        imgW = b.width; imgH = b.height
        previewScale = min(1f, PREVIEW_MAX_SIDE / max(imgW, imgH).toFloat())   // preview ringan; ekspor selalu penuh
        if (b !== src) b.recycle()
    }

    private fun ensureTargets(w: Int, h: Int) {
        if (w == fboW && h == fboH && fbo[0] != 0) return
        if (fbo[0] != 0) { GLES20.glDeleteFramebuffers(2, fbo, 0); GLES20.glDeleteTextures(2, fboTex, 0); fbo.fill(0); fboTex.fill(0) }
        GLES20.glGenTextures(2, fboTex, 0); GLES20.glGenFramebuffers(2, fbo, 0)
        for (i in 0..1) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTex[i]); texParams()
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[i])
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, fboTex[i], 0)
            val st = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
            if (st != GLES20.GL_FRAMEBUFFER_COMPLETE) {
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
                GLES20.glDeleteFramebuffers(2, fbo, 0); GLES20.glDeleteTextures(2, fboTex, 0)
                fbo.fill(0); fboTex.fill(0); fboW = 0; fboH = 0
                throw IllegalStateException("Framebuffer tidak lengkap (status=0x${st.toString(16)}); gambar terlalu besar untuk GPU ini?")
            }
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        fboW = w; fboH = h
    }

    private fun readAsset(path: String): String =
        context.assets.open(path).bufferedReader().use { it.readText() }

    private fun report(msg: String) { main.post { onError(msg) } }

    private companion object {
        const val TYPE_FX = 0
        const val TYPE_STICKER = 1
        const val TYPE_FRAME = 2
        const val FRAME_SLICE = 0.18f
        const val PREVIEW_MAX_SIDE = 1000f
    }
}
