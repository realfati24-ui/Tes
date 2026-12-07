package com.jayden.motionstudio.effects

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.jayden.motionstudio.engine.StackItem
import java.io.File
import java.util.Locale

/** Ekspor susunan efek menjadi file XML Jayden (bisa diimpor lagi / dibagikan). */
object PresetExporter {
    /** Ambil layer dari item PRESET yang aktif. Item lain (efek dasar, LUT, overlay, stiker, bingkai) tidak bisa dimasukkan ke format preset. */
    fun layersFromStack(stack: List<StackItem>, presets: Map<String, FxPreset>): Pair<List<FxLayer>, List<String>> {
        val layers = ArrayList<FxLayer>(); val skipped = ArrayList<String>()
        for (it in stack) {
            if (!it.enabled) continue
            if (it.kind == StackItem.Kind.PRESET) {
                val p = presets[it.refId]
                if (p != null) layers.addAll(p.layers) else skipped.add(it.name)
            } else skipped.add(it.name)
        }
        return Pair(layers, skipped)
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun fmt(v: Float): String {
        val s = String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')
        return if (s.isEmpty() || s == "-") "0" else s
    }
    private fun csv(a: FloatArray) = a.joinToString(",") { fmt(it) }

    fun toXml(name: String, layers: List<FxLayer>): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<jayden-presets>\n  <preset name=\"").append(esc(name)).append("\">\n")
        for (l in layers) {
            sb.append("    <layer family=\"").append(l.family).append("\" mode=\"").append(fmt(l.mode))
                .append("\" a=\"").append(csv(l.a)).append("\" b=\"").append(csv(l.b)).append("\" c=\"").append(csv(l.c))
                .append("\" c1=\"").append(csv(l.col1)).append("\" c2=\"").append(csv(l.col2)).append("\"/>\n")
        }
        sb.append("  </preset>\n</jayden-presets>\n")
        return sb.toString()
    }

    /** Tulis ke cache lalu buka lembar bagikan. Mengembalikan false bila gagal. */
    fun share(ctx: Context, name: String, layers: List<FxLayer>): Boolean {
        return try {
            val dir = File(ctx.cacheDir, "share"); dir.mkdirs()
            val safe = name.replace(Regex("[^A-Za-z0-9_-]+"), "_").trim('_').ifEmpty { "preset" }.take(40)
            val f = File(dir, "$safe.xml")
            f.writeText(toXml(name, layers))
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/xml"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(send, "Bagikan preset").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: Throwable) { false }
    }
}
