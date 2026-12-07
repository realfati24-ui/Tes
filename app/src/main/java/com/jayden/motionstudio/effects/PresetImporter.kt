package com.jayden.motionstudio.effects

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.StringReader
import java.util.zip.ZipInputStream
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Impor preset dari file. Format yang dibaca:
 *  1. JSON Jayden  : {"name":"..","layers":[{"f":"grade","m":0,"a":[..],"b":[..],"c":[..],"c1":[..],"c2":[..]}]} (atau {"presets":[..]} / [..])
 *  2. XML Jayden   : <jayden-presets><preset name=".."><layer family="grade" mode="0" a="0,1,1,0" .../></preset></jayden-presets>
 *  3. XML lain (mis. hasil ekspor aplikasi editor lain / Alight Motion): dibaca BEST-EFFORT. Nama efek & parameter dicocokkan
 *     dengan kata kunci (brightness, contrast, blur, glitch, bloom, ...) lalu dipetakan ke shader milik aplikasi ini.
 *     Efek yang tidak dikenali dilewati dan dilaporkan. Hasilnya TIDAK identik dengan aplikasi asal.
 *  4. ZIP / .alp  : arsip dibuka, setiap file .xml/.json di dalamnya dibaca dengan aturan di atas (aset gambar/audio diabaikan).
 * Semua angka dibatasi ke rentang aman, ukuran file dan jumlah elemen dibatasi.
 */
object PresetImporter {
    const val MAX_BYTES = 8 * 1024 * 1024
    const val MAX_PRESETS = 300
    const val MAX_LAYERS = 4

    class Summary(val presets: List<FxPreset>, val notes: List<String>)

    // ------------------------------------------------------------------ entry point
    fun importUris(ctx: Context, uris: List<Uri>): Summary {
        val out = ArrayList<FxPreset>(); val notes = ArrayList<String>()
        for (u in uris) {
            val name = displayName(ctx, u)
            val bytes = try { ctx.contentResolver.openInputStream(u)?.use { readLimited(it) } } catch (e: Exception) { null }
            if (bytes == null) { notes.add("$name: tidak bisa dibuka atau lebih dari 8 MB"); continue }
            val r = try { parseBytes(name, bytes) } catch (e: Throwable) { Summary(emptyList(), listOf("$name: gagal dibaca (${e.message ?: e.javaClass.simpleName})")) }
            out.addAll(r.presets); notes.addAll(r.notes)
            if (out.size >= MAX_PRESETS) { notes.add("Dibatasi $MAX_PRESETS preset per impor"); break }
        }
        return Summary(out.take(MAX_PRESETS), notes)
    }

    fun parseBytes(name: String, bytes: ByteArray): Summary {
        if (bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) return parseZip(name, bytes)
        return parseText(name, String(bytes, Charsets.UTF_8))
    }

    private fun displayName(ctx: Context, uri: Uri): String {
        val n = try {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
        } catch (e: Exception) { null }
        return n ?: uri.lastPathSegment ?: "preset"
    }

    private fun readLimited(ins: InputStream): ByteArray? {
        val bo = ByteArrayOutputStream(); val buf = ByteArray(16384); var total = 0
        while (true) {
            val n = ins.read(buf); if (n < 0) break
            total += n; if (total > MAX_BYTES) return null
            bo.write(buf, 0, n)
        }
        return bo.toByteArray()
    }

    private fun baseName(n: String) = n.substringAfterLast('/').substringBeforeLast('.').take(40).ifBlank { "Preset" }

    // ------------------------------------------------------------------ ZIP / .alp
    private fun parseZip(name: String, bytes: ByteArray): Summary {
        val presets = ArrayList<FxPreset>(); val notes = ArrayList<String>()
        var seen = 0
        val entryNames = ArrayList<String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
            var e = z.nextEntry
            var n = 0
            while (e != null && n < 64) {
                n++
                if (entryNames.size < 12) entryNames.add(e.name)
                val lower = e.name.lowercase()
                if (!e.isDirectory && (lower.endsWith(".xml") || lower.endsWith(".json"))) {
                    val data = readLimited(z)
                    if (data != null) {
                        seen++
                        val r = parseText(if (seen == 1) baseName(name) else baseName(e.name), String(data, Charsets.UTF_8))
                        presets.addAll(r.presets); notes.addAll(r.notes)
                    }
                }
                e = z.nextEntry
            }
        }
        if (seen == 0) notes.add("$name: arsip tidak berisi file XML/JSON yang bisa dibaca. Isi arsip: ${entryNames.joinToString(", ")}")
        return Summary(presets, notes)
    }

    // ------------------------------------------------------------------ teks
    private fun parseText(name: String, text: String): Summary {
        val t = text.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        return when {
            t.startsWith("{") || t.startsWith("[") -> parseJson(name, t)
            t.startsWith("<") -> parseXml(name, t)
            else -> Summary(emptyList(), listOf("$name: format tidak dikenali"))
        }
    }

    private fun parseJson(name: String, t: String): Summary {
        val objs = ArrayList<JSONObject>()
        try {
            if (t.startsWith("[")) { val a = JSONArray(t); for (i in 0 until a.length()) a.optJSONObject(i)?.let { objs.add(it) } }
            else {
                val o = JSONObject(t)
                val arr = o.optJSONArray("presets")
                if (arr != null) { for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { objs.add(it) } } else objs.add(o)
            }
        } catch (e: Exception) { return Summary(emptyList(), listOf("$name: JSON tidak valid")) }
        val out = ArrayList<FxPreset>(); val notes = ArrayList<String>()
        objs.forEachIndexed { i, o ->
            val ls = o.optJSONArray("layers")
            val layers = ArrayList<FxLayer>()
            if (ls != null) for (j in 0 until ls.length()) ls.optJSONObject(j)?.let { l -> PresetCatalog.layerFromJson(l)?.let { layers.add(sanitize(it)) } }
            val nm = o.optString("name", "").ifBlank { if (objs.size > 1) "${baseName(name)} ${i + 1}" else baseName(name) }
            if (layers.isEmpty()) notes.add("$nm: tidak ada layer valid") else out.add(FxPreset("", nm.take(40), "SAYA", layers.take(MAX_LAYERS)))
        }
        return Summary(out, notes)
    }

    // ------------------------------------------------------------------ XML
    private class XNode(val tag: String, val attrs: Map<String, String>) {
        val kids = ArrayList<XNode>(); var text = ""
    }

    private fun domOf(text: String): XNode? {
        return try {
            val p = Xml.newPullParser()
            p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            p.setInput(StringReader(text))
            val stack = ArrayList<XNode>(); var root: XNode? = null; var count = 0
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                when (ev) {
                    XmlPullParser.START_TAG -> {
                        count++
                        if (count > 20000 || stack.size > 64) return root
                        val a = LinkedHashMap<String, String>()
                        for (i in 0 until p.attributeCount) a[p.getAttributeName(i)] = p.getAttributeValue(i)
                        val n = XNode(p.name ?: "", a)
                        if (stack.isEmpty()) root = n else stack[stack.size - 1].kids.add(n)
                        stack.add(n)
                    }
                    XmlPullParser.END_TAG -> if (stack.isNotEmpty()) stack.removeAt(stack.size - 1)
                    XmlPullParser.TEXT -> if (stack.isNotEmpty()) { val last = stack[stack.size - 1]; if (last.text.length < 200) last.text += (p.text ?: "").trim() }
                    else -> Unit
                }
                ev = p.next()
            }
            root
        } catch (e: Throwable) { null }
    }

    private fun parseXml(name: String, t: String): Summary {
        val root = domOf(t) ?: return Summary(emptyList(), listOf("$name: XML tidak valid"))
        val rt = root.tag.lowercase()
        if (rt == "jayden-presets" || rt == "jayden-preset") return parseNativeXml(name, root, rt)
        return parseGenericXml(name, root)
    }

    private fun csv(s: String?, n: Int): FloatArray {
        val out = FloatArray(n)
        s?.split(',', ' ', ';')?.filter { it.isNotBlank() }?.take(n)?.forEachIndexed { i, v -> out[i] = v.trim().toFloatOrNull() ?: 0f }
        return out
    }

    private fun parseNativeXml(name: String, root: XNode, rt: String): Summary {
        val nodes = if (rt == "jayden-preset") listOf(root) else root.kids.filter { it.tag.lowercase() == "preset" }
        val out = ArrayList<FxPreset>(); val notes = ArrayList<String>()
        nodes.forEachIndexed { i, n ->
            val layers = ArrayList<FxLayer>()
            for (k in n.kids) {
                if (k.tag.lowercase() != "layer") continue
                val fam = (k.attrs["family"] ?: "").lowercase()
                if (fam !in FAMILIES) { notes.add("layer dengan family \"$fam\" dilewati"); continue }
                layers.add(sanitize(FxLayer(fam, k.attrs["mode"]?.toFloatOrNull() ?: 0f, csv(k.attrs["a"], 4), csv(k.attrs["b"], 4), csv(k.attrs["c"], 4), csv(k.attrs["c1"], 3), csv(k.attrs["c2"], 3))))
            }
            val nm = (n.attrs["name"] ?: "").ifBlank { if (nodes.size > 1) "${baseName(name)} ${i + 1}" else baseName(name) }
            if (layers.isEmpty()) notes.add("$nm: tidak ada layer valid") else out.add(FxPreset("", nm.take(40), "SAYA", layers.take(MAX_LAYERS)))
        }
        return Summary(out, notes)
    }

    // ------------------------------------------------------------------ XML umum (best-effort)
    private val FAMILIES = setOf("grade", "glitch", "distort", "light", "style", "blur")
    private val ID_KEYS = setOf("id", "name", "type", "effect", "effectid", "class", "kind", "title", "label", "key")
    private val MAIN_KEYS = listOf("amount", "intensity", "strength", "value", "radius", "size", "level", "percent", "scale", "angle")

    private class Acc {
        var exp = 0f; var con = 1f; var sat = 1f; var warm = 0f; var tint = 0f
        var fade = 0f; var vig = 0f; var grain = 0f; var sepia = false; var used = false
        val others = ArrayList<FxLayer>()
    }

    private fun z4() = FloatArray(4)
    private fun z3() = FloatArray(3)
    private fun f4(a: Float = 0f, b: Float = 0f, c: Float = 0f, d: Float = 0f) = floatArrayOf(a, b, c, d)
    private fun f3(a: Float, b: Float, c: Float) = floatArrayOf(a, b, c)
    private fun nv(x: Float) = if (abs(x) > 2f) x / 100f else x               // 50 -> 0.5, 0.5 tetap
    private fun cl(x: Float, lo: Float, hi: Float) = x.coerceIn(lo, hi)

    private fun numeric(s: String?): Float? {
        if (s == null) return null
        val t = s.trim().removeSuffix("%").removeSuffix("px").removeSuffix("f").trim()
        val v = t.toFloatOrNull() ?: return null
        return if (v.isNaN() || v.isInfinite()) null else v
    }

    /** Kumpulkan parameter numerik: atribut node + anak (tag/name -> value/text), kedalaman 2. */
    private fun params(n: XNode): Map<String, Float> {
        val m = LinkedHashMap<String, Float>()
        for ((k, v) in n.attrs) if (k.lowercase() !in ID_KEYS) numeric(v)?.let { m[k.lowercase()] = it }
        fun addKid(k: XNode, depth: Int) {
            val key = (k.attrs["name"] ?: k.attrs["key"] ?: k.tag).lowercase()
            val v = numeric(k.attrs["value"]) ?: numeric(k.attrs["val"]) ?: numeric(k.text)
            if (v != null) m.putIfAbsent(key, v)
            if (depth < 2) for (g in k.kids) addKid(g, depth + 1)
        }
        for (k in n.kids) addKid(k, 1)
        return m
    }

    private fun mainValue(p: Map<String, Float>): Float {
        for (k in MAIN_KEYS) for ((pk, v) in p) if (pk.contains(k)) return v
        return p.values.firstOrNull() ?: 0.5f
    }

    private fun angleOf(p: Map<String, Float>): Float {
        val a = p.entries.firstOrNull { it.key.contains("angle") || it.key.contains("rotation") }?.value ?: 0f
        return if (abs(a) > 6.5f) Math.toRadians(a.toDouble()).toFloat() else a
    }

    private fun parseGenericXml(name: String, root: XNode): Summary {
        val acc = Acc(); val skipped = LinkedHashSet<String>(); var mapped = 0
        val all = ArrayList<XNode>()
        fun walk(n: XNode) { all.add(n); for (k in n.kids) walk(k) }
        walk(root)

        fun hd(rx: String, f: (Float, Map<String, Float>) -> Unit): Pair<Regex, (Float, Map<String, Float>) -> Unit> = Pair(Regex(rx), f)
        val handlers: List<Pair<Regex, (Float, Map<String, Float>) -> Unit>> = listOf(
            hd("motion.?blur") { v, p -> acc.others.add(FxLayer("blur", 1f, f4(cl(abs(nv(v)) * 0.04f, 0.002f, 0.04f), angleOf(p)), z4(), z4(), z3(), z3())) },
            hd("radial.?blur|spin.?blur|rotational") { v, _ -> acc.others.add(FxLayer("blur", 2f, f4(cl(abs(nv(v)) * 0.5f, 0.03f, 0.5f)), z4(), z4(), z3(), z3())) },
            hd("zoom.?blur") { v, _ -> acc.others.add(FxLayer("distort", 5f, f4(cl(abs(nv(v)) * 0.5f, 0.05f, 0.5f)), z4(), z4(), z3(), z3())) },
            hd("tilt.?shift|miniature") { v, _ -> acc.others.add(FxLayer("blur", 3f, f4(cl(abs(nv(v)) * 4f, 0.6f, 3f), 0.15f), z4(), z4(), z3(), z3())) },
            hd("blur|gaussian|defocus|soften") { v, _ -> acc.others.add(FxLayer("blur", 0f, f4(cl(0.5f + abs(nv(v)) * 5f, 0.5f, 5f)), z4(), z4(), z3(), z3())) },
            hd("chromatic|aberration|rgb.?split|channel.?shift|glitch|ghost") { v, _ -> acc.others.add(FxLayer("glitch", 0f, f4(cl(abs(nv(v)) * 0.03f, 0.002f, 0.03f), 0.12f), z4(), z4(), z3(), z3())) },
            hd("scan.?line|crt|vhs|\\btv\\b") { _, _ -> acc.others.add(FxLayer("glitch", 0f, f4(0.004f, 0.1f, 0.5f, 0.06f), f4(0f, 1.2f), z4(), z3(), z3())) },
            hd("pixel|mosaic") { v, _ -> acc.others.add(FxLayer("glitch", 0f, f4(0f), f4(20f + 120f * (1f - cl(abs(nv(v)), 0f, 0.95f))), z4(), z3(), z3())) },
            hd("bloom|glow|halation|soft.?light") { v, _ -> acc.others.add(FxLayer("light", 0f, f4(cl(abs(nv(v)) * 1.2f, 0.3f, 1.4f), 0.5f, 0.1f, 1f), f4(0f, 0.5f, 0.5f, 0.5f), z4(), f3(1f, 1f, 1f), f3(1f, 1f, 1f))) },
            hd("flare") { v, _ -> acc.others.add(FxLayer("light", 0f, f4(0.2f, 0.7f, 0.05f, 0.6f), f4(0f, 0.5f, 0.5f, 0.5f), f4(cl(abs(nv(v)), 0.4f, 1f), 0.7f, 0.7f), f3(1f, 1f, 1f), f3(1f, 1f, 1f))) },
            hd("vignett") { v, _ -> acc.used = true; acc.vig = cl(abs(nv(v)), 0f, 1f) * 0.9f },
            hd("grain|noise") { v, _ -> acc.used = true; acc.grain = cl(abs(nv(v)), 0f, 1f) * 0.12f },
            hd("sepia") { _, _ -> acc.used = true; acc.sepia = true; acc.sat = 0.2f },
            hd("black.?(and|&)?.?white|b&w|gr[ae]y.?scale|monochrome|desaturat") { _, _ -> acc.used = true; acc.sat = 0f },
            hd("invert|negative") { _, _ -> acc.others.add(FxLayer("style", 6f, f4(0f), z4(), z4(), z3(), z3())) },
            hd("poster") { v, _ -> acc.others.add(FxLayer("style", 0f, f4(if (v in 2f..16f) v else 5f), z4(), z4(), f3(1f, 1f, 1f), z3())) },
            hd("halftone") { _, _ -> acc.others.add(FxLayer("style", 2f, f4(48f), z4(), z4(), f3(1f, 1f, 1f), z3())) },
            hd("emboss") { _, _ -> acc.others.add(FxLayer("style", 5f, f4(4f), z4(), z4(), z3(), z3())) },
            hd("edge|outline|sketch|cartoon") { _, _ -> acc.others.add(FxLayer("style", 3f, f4(6f), z4(), z4(), f3(0.98f, 0.95f, 0.85f), f3(0.1f, 0.1f, 0.1f))) },
            hd("duotone|two.?tone") { _, _ -> acc.others.add(FxLayer("style", 1f, z4(), z4(), z4(), f3(0.1f, 0.02f, 0.3f), f3(1f, 0.85f, 0.2f))) },
            hd("silhou") { _, _ -> acc.others.add(FxLayer("style", 7f, f4(0.42f, 0.05f), f4(1f, 0.55f, 0.15f), z4(), f3(0.03f, 0.02f, 0.05f), f3(0.35f, 0.1f, 0.35f))) },
            hd("kaleido") { _, p -> acc.others.add(FxLayer("distort", 4f, f4(0f, cl(p.entries.firstOrNull { it.key.contains("seg") || it.key.contains("count") }?.value ?: 6f, 3f, 16f)), z4(), z4(), z3(), z3())) },
            hd("mirror|reflect") { _, _ -> acc.others.add(FxLayer("distort", 3f, f4(0f, 0f, 0f, 0f), z4(), z4(), z3(), z3())) },
            hd("ripple|water") { v, _ -> acc.others.add(FxLayer("distort", 6f, f4(cl(abs(nv(v)) * 0.02f, 0.003f, 0.02f), 40f, 3f), z4(), z4(), z3(), z3())) },
            hd("wave") { v, _ -> acc.others.add(FxLayer("distort", 0f, f4(cl(abs(nv(v)) * 0.025f, 0.003f, 0.025f), 18f, 2f), z4(), z4(), z3(), z3())) },
            hd("swirl|twirl|twist|spiral") { v, _ -> acc.others.add(FxLayer("distort", 1f, f4(cl(nv(v) * 6f, -9f, 9f)), z4(), z4(), z3(), z3())) },
            hd("fisheye|bulge|pinch|lens.?distort|spherize") { v, _ -> acc.others.add(FxLayer("distort", 2f, f4(cl(nv(v) * 0.8f, -0.6f, 0.9f)), z4(), z4(), z3(), z3())) },
            hd("white.?balance|temperature|warmth|hue") { v, _ -> acc.used = true; acc.warm = cl(nv(v), -1f, 1f) },
            hd("brightness|exposure") { v, _ -> acc.used = true; acc.exp = cl(nv(v), -1f, 1f) * 0.6f },
            hd("contrast") { v, _ -> acc.used = true; acc.con = 1f + cl(nv(v), -1f, 1f) * 0.6f },
            hd("saturat|vibran") { v, _ -> acc.used = true; acc.sat = cl(1f + nv(v), 0f, 2f) },
            hd("tint") { v, _ -> acc.used = true; acc.tint = cl(nv(v), -1f, 1f) },
            hd("fade|matte") { v, _ -> acc.used = true; acc.fade = cl(abs(nv(v)), 0f, 1f) * 0.3f }
        )

        for (n in all) {
            val ident = (n.tag + " " + n.attrs.filterKeys { it.lowercase() in ID_KEYS }.values.joinToString(" ")).lowercase()
            val effectish = n.tag.lowercase().let { it.contains("effect") || it.contains("filter") || it.contains("fx") } ||
                n.attrs.keys.any { k -> k.lowercase().let { it.contains("effect") || it.contains("filter") } } ||
                (n.attrs["id"]?.startsWith("com.") == true)
            val p = params(n)
            var matched: Pair<Regex, (Float, Map<String, Float>) -> Unit>? = null
            if (effectish) {
                val h = handlers.firstOrNull { it.first.containsMatchIn(ident) }
                if (h != null) { h.second(mainValue(p), p); mapped++; matched = h }
                else skipped.add((n.attrs["name"] ?: n.attrs["id"] ?: n.tag).take(40))
            }
            // parameter bernama langsung (brightness="0.2", <contrast>0.3</contrast>, dst.), selain yang sudah dipakai sebagai nilai utama
            for ((k, v) in p) {
                val h = handlers.firstOrNull { it.first.containsMatchIn(k) } ?: continue
                if (h === matched) continue
                if (k.contains("angle") || k.contains("rotation")) continue
                val pat = h.first.pattern
                if (pat.startsWith("brightness") || pat.startsWith("contrast") || pat.startsWith("saturat") || pat.startsWith("white") ||
                    pat.startsWith("tint") || pat.startsWith("fade") || pat.startsWith("vignett") || pat.startsWith("grain")
                ) { h.second(v, p); mapped++ }
            }
        }

        val layers = ArrayList<FxLayer>()
        if (acc.used) {
            layers.add(FxLayer("grade", 0f, f4(acc.exp, acc.con, acc.sat, acc.warm), f4(acc.tint, acc.fade, acc.vig, acc.grain),
                f4(if (acc.sepia) 1f else 0f), if (acc.sepia) f3(0.04f, 0.02f, 0f) else z3(), if (acc.sepia) f3(0.14f, 0.08f, 0f) else z3()))
        }
        layers.addAll(acc.others)
        val notes = ArrayList<String>()
        val nm = (root.attrs["name"] ?: root.attrs["title"] ?: "").ifBlank { baseName(name) }.take(40)
        if (layers.size > MAX_LAYERS) notes.add("$nm: hanya $MAX_LAYERS efek pertama dipakai (${layers.size - MAX_LAYERS} lainnya dipotong)")
        if (skipped.isNotEmpty()) notes.add("$nm: efek tidak didukung & dilewati → ${skipped.take(8).joinToString(", ")}${if (skipped.size > 8) "…" else ""}")
        if (layers.isEmpty()) {
            notes.add("$nm: tidak ada efek yang bisa dipetakan")
            val seenTags = LinkedHashSet<String>()
            for (n in all) { seenTags.add(n.tag); (n.attrs["id"] ?: n.attrs["name"])?.let { seenTags.add(it.take(50)) }; if (seenTags.size >= 18) break }
            notes.add("Elemen yang ditemukan: ${seenTags.joinToString(", ")}")
            return Summary(emptyList(), notes)
        }
        return Summary(listOf(FxPreset("", nm, "SAYA", layers.take(MAX_LAYERS).map { sanitize(it) })), notes)
    }

    // ------------------------------------------------------------------ batas aman
    private val LIM: Map<String, Array<FloatArray>> = mapOf(
        //               aLo                          aHi                         bLo                     bHi                   cLo                  cHi
        "grade" to arrayOf(floatArrayOf(-2f, 0.2f, 0f, -1.5f), floatArrayOf(2f, 3f, 3f, 1.5f), floatArrayOf(-1.5f, 0f, 0f, 0f), floatArrayOf(1.5f, 0.8f, 1.5f, 0.3f), floatArrayOf(0f, 0f, 0f, 0f), floatArrayOf(2f, 1f, 0f, 0f)),
        "glitch" to arrayOf(floatArrayOf(0f, 0f, 0f, 0f), floatArrayOf(0.05f, 1f, 1f, 0.5f), floatArrayOf(0f, 0f, 0f, 0f), floatArrayOf(300f, 5f, 0f, 0f), floatArrayOf(0f, 0f, 0f, 0f), floatArrayOf(0f, 0f, 0f, 0f)),
        "distort" to arrayOf(floatArrayOf(-20f, -20f, -20f, 0f), floatArrayOf(20f, 200f, 20f, 2f), floatArrayOf(0f, 0f, 0f, 0f), floatArrayOf(0f, 0f, 0f, 0f), floatArrayOf(0f, 0f, 0f, 0f), floatArrayOf(0f, 0f, 0f, 0f)),
        "light" to arrayOf(floatArrayOf(0f, 0f, 0f, 0.2f), floatArrayOf(3f, 1f, 1.5f, 3f), floatArrayOf(0f, 0f, 0f, 0.05f), floatArrayOf(2f, 1f, 1f, 2f), floatArrayOf(0f, 0f, 0f, 0f), floatArrayOf(2f, 1f, 1f, 0f)),
        "style" to arrayOf(floatArrayOf(-50f, 0f, 0f, 0f), floatArrayOf(300f, 1f, 1f, 1f), floatArrayOf(-1f, -1f, -1f, 0f), floatArrayOf(2f, 2f, 2f, 0f), floatArrayOf(0f, 0f, 0f, 0f), floatArrayOf(0f, 0f, 0f, 0f)),
        "blur" to arrayOf(floatArrayOf(0f, -7f, 0f, 0f), floatArrayOf(8f, 7f, 0f, 0f), floatArrayOf(0f, 0f, 0f, 0f), floatArrayOf(0f, 0f, 0f, 0f), floatArrayOf(0f, 0f, 0f, 0f), floatArrayOf(0f, 0f, 0f, 0f))
    )

    private fun clampArr(src: FloatArray, lo: FloatArray, hi: FloatArray) =
        FloatArray(4) { i -> (if (i < src.size) src[i] else 0f).let { if (it.isNaN() || it.isInfinite()) 0f else it }.coerceIn(lo[i], hi[i]) }

    /** Paksa semua nilai ke rentang aman supaya shader tidak menghasilkan NaN / pembagian nol / beban berlebih. */
    fun sanitize(l: FxLayer): FxLayer {
        val lim = LIM[l.family] ?: return l
        val maxMode = when (l.family) { "distort" -> 6; "style" -> 7; "blur" -> 3; else -> 0 }
        val mode = l.mode.let { if (it.isNaN() || it.isInfinite()) 0f else it }.roundToInt().coerceIn(0, maxMode).toFloat()
        val a = clampArr(l.a, lim[0], lim[1])
        val b = clampArr(l.b, lim[2], lim[3])
        val c = clampArr(l.c, lim[4], lim[5])
        when (l.family) {
            "distort" -> if (mode == 4f) a[1] = a[1].coerceIn(1f, 24f)
            "style" -> when (mode) {
                0f -> a[0] = a[0].coerceIn(2f, 16f)
                2f -> a[0] = a[0].coerceIn(8f, 200f)
                1f, 7f -> if (mode == 7f) a[0] = a[0].coerceIn(0f, 1f)
                else -> Unit
            }
            "blur" -> when (mode) {
                0f -> a[0] = a[0].coerceIn(0f, 8f)
                1f -> a[0] = a[0].coerceIn(0f, 0.08f)
                2f -> a[0] = a[0].coerceIn(0f, 1f)
                else -> { a[0] = a[0].coerceIn(0.2f, 6f); a[1] = a[1].coerceIn(0f, 0.5f) }
            }
            "glitch" -> if (b[0] in 0.5f..8f) b[0] = 20f
        }
        fun col(x: FloatArray) = FloatArray(3) { i -> (if (i < x.size) x[i] else 0f).let { v -> if (v.isNaN() || v.isInfinite()) 0f else v }.coerceIn(-1f, 2f) }
        return FxLayer(l.family, mode, a, b, c, col(l.col1), col(l.col2))
    }
}
