package com.jayden.motionstudio.effects

import android.content.Context
import com.jayden.motionstudio.engine.StackItem

/** Satu item yang bisa dipilih di panel pustaka. */
data class LibItem(
    val key: String,              // "<KIND>:<id>", dipakai juga untuk favorit & terbaru
    val kind: StackItem.Kind,
    val id: String,
    val name: String,
    val thumb: Int,               // id drawable, 0 jika tidak ada
    val thumbPath: String? = null // file gambar (preset impor), dipakai bila thumb == 0
)

data class LibSub(val id: String, val title: String, val items: List<LibItem>)
data class LibSection(val id: String, val title: String, val subs: List<LibSub>) {
    val count: Int get() = subs.sumOf { it.items.size }
}

/** Seluruh pustaka (efek, preset, LUT, overlay, stiker, bingkai) dalam satu struktur. Dibangun di background thread. */
class Library(val sections: List<LibSection>) {
    val byKey: Map<String, LibItem> = HashMap<String, LibItem>().also { m ->
        sections.forEach { s -> s.subs.forEach { sub -> sub.items.forEach { m.putIfAbsent(it.key, it) } } }
    }
    val total: Int get() = byKey.size
    /** Semua item unik, berurutan menurut bagian pustaka (dipakai pencarian). */
    val all: List<LibItem> = sections.flatMap { s -> s.subs.flatMap { it.items } }.distinctBy { it.key }

    fun name(kind: StackItem.Kind, id: String): String? = byKey[key(kind, id)]?.name

    companion object {
        fun key(kind: StackItem.Kind, id: String) = "${kind.name}:$id"
        val EMPTY = Library(emptyList())
        @Volatile private var cached: Library? = null

        /** Bangun sekali lalu simpan; aman dipanggil dari beberapa tempat (Home & Editor). */
        fun get(ctx: Context): Library = cached ?: synchronized(this) {
            cached ?: build(ctx).also { cached = it }
        }
        fun peek(): Library? = cached

        private val PRESET_SUBS = linkedMapOf(
            "filter" to listOf("WARNA" to "Warna", "SINEMA" to "Sinema", "POTRET" to "Potret"),
            "efek" to listOf("SILUET" to "Siluet", "GLITCH" to "Glitch", "DISTORSI" to "Distorsi", "CAHAYA" to "Cahaya", "STILISASI" to "Stilisasi",
                "BLUR" to "Blur", "NEON" to "Neon", "KOMBO" to "Kombo")
        )

        fun build(ctx: Context): Library {
            val app = ctx.applicationContext
            fun res(name: String) = app.resources.getIdentifier(name, "drawable", app.packageName)
            val presets = runCatching { PresetCatalog.all(app) }.getOrDefault(emptyList())
            val sections = ArrayList<LibSection>()

            fun presetItems(cat: String) = presets.filter { it.category == cat }.map {
                LibItem(key(StackItem.Kind.PRESET, it.id), StackItem.Kind.PRESET, it.id, it.name, PresetCatalog.thumbRes(app, it))
            }

            // ---- Filter: warna, sinema, potret, LUT
            val filterSubs = ArrayList<LibSub>()
            PRESET_SUBS.getValue("filter").forEach { (cat, title) ->
                val items = presetItems(cat); if (items.isNotEmpty()) filterSubs.add(LibSub(cat, title, items))
            }
            val luts = runCatching { MediaCatalog.luts(app) }.getOrDefault(emptyList()).map {
                LibItem(key(StackItem.Kind.LUT, it.id), StackItem.Kind.LUT, it.id, it.name.removePrefix("LUT ").trim(), MediaCatalog.lutPreviewRes(app, it.id))
            }
            if (luts.isNotEmpty()) filterSubs.add(LibSub("LUT", "LUT", luts))
            if (filterSubs.isNotEmpty()) sections.add(LibSection("filter", "Filter", filterSubs))

            // ---- Efek: dasar + preset efek
            val efekSubs = ArrayList<LibSub>()
            val basic = EffectCatalog.effects.map {
                LibItem(key(StackItem.Kind.EFFECT, it.id), StackItem.Kind.EFFECT, it.id, it.name, EffectCatalog.drawableRes(app, "fx", it.id))
            }
            efekSubs.add(LibSub("DASAR", "Dasar", basic))
            PRESET_SUBS.getValue("efek").forEach { (cat, title) ->
                val items = presetItems(cat); if (items.isNotEmpty()) efekSubs.add(LibSub(cat, title, items))
            }
            sections.add(LibSection("efek", "Efek", efekSubs))

            // ---- Overlay, Stiker, Bingkai: dikelompokkan per group
            fun grouped(list: List<MediaItem>, kind: StackItem.Kind, maxGroups: Int, thumb: (String) -> Int): List<LibSub> {
                val items = list.map { LibItem(key(kind, it.id), kind, it.id, it.name, thumb(it.id)) }
                val groups = LinkedHashMap<String, MutableList<LibItem>>()
                list.forEachIndexed { i, m -> groups.getOrPut(m.group.ifEmpty { "Lainnya" }) { ArrayList() }.add(items[i]) }
                val subs = ArrayList<LibSub>()
                subs.add(LibSub("ALL", "Semua", items))
                if (groups.size in 2..maxGroups) groups.forEach { (g, l) -> subs.add(LibSub(g, g, l)) }
                return subs
            }
            val ov = runCatching { MediaCatalog.overlays(app) }.getOrDefault(emptyList())
            if (ov.isNotEmpty()) sections.add(LibSection("overlay", "Overlay", grouped(ov, StackItem.Kind.OVERLAY, 30) { MediaCatalog.overlayRes(app, it) }))
            val st = runCatching { MediaCatalog.stickers(app) }.getOrDefault(emptyList())
            if (st.isNotEmpty()) sections.add(LibSection("stiker", "Stiker", grouped(st, StackItem.Kind.STICKER, 1) { MediaCatalog.stickerRes(app, it) }))
            val fr = runCatching { MediaCatalog.frames(app) }.getOrDefault(emptyList())
            if (fr.isNotEmpty()) sections.add(LibSection("bingkai", "Bingkai", grouped(fr, StackItem.Kind.FRAME, 30) { MediaCatalog.frameRes(app, it) }))
            return Library(sections)
        }
    }
}
