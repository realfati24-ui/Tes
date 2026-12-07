package com.jayden.motionstudio.engine

import android.content.Context
import android.graphics.Bitmap
import com.jayden.motionstudio.data.UserPresets
import com.jayden.motionstudio.effects.FxPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.FileOutputStream
import kotlin.coroutines.resume

/** Membuat gambar pratinjau (jpg 256 px) untuk preset impor, memakai mesin GPU yang sama pada gambar sampel bawaan. */
object UserThumbMaker {
    /** Mengembalikan jumlah thumbnail yang berhasil dibuat. Aman dipanggil berulang; yang sudah ada dilewati. */
    suspend fun makeMissing(ctx: Context, presets: List<FxPreset>): Int {
        val app = ctx.applicationContext
        val missing = presets.filter { !UserPresets.thumbFile(app, it.id).exists() }
        if (missing.isEmpty()) return 0
        val resId = app.resources.getIdentifier("fx_original", "drawable", app.packageName)
        if (resId == 0) return 0
        val base = ImageLoader.loadRes(app, resId, 512) ?: return 0
        val r = EffectRenderer(app, onError = {}, onItemFailed = { _, _, _ -> })
        var made = 0
        try {
            r.setPresets(presets)
            r.setBitmap(base)
            UserPresets.thumbFile(app, "x").parentFile?.mkdirs()
            for (p in missing) {
                r.setStack(listOf(StackItem(StackSerializer.nextUid(), StackItem.Kind.PRESET, p.id, p.name)))
                val bmp: Bitmap? = withTimeoutOrNull(8000L) {
                    suspendCancellableCoroutine<Bitmap?> { cont -> r.capture { b, _ -> if (cont.isActive) cont.resume(b) } }
                }
                if (bmp != null) {
                    val ok = withContext(Dispatchers.IO) {
                        try { FileOutputStream(UserPresets.thumbFile(app, p.id)).use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) } } catch (e: Throwable) { false }
                    }
                    bmp.recycle()
                    if (ok) made++
                }
            }
        } finally {
            r.release()
        }
        return made
    }
}
