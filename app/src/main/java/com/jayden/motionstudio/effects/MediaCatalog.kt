package com.jayden.motionstudio.effects

import android.content.Context
import org.json.JSONObject

data class MediaItem(val id: String, val name: String, val group: String, val duration: Float = 0f)

/** Katalog LUT, stiker, overlay, bingkai, efek suara. Data: file JSON di folder assets/catalog. */
object MediaCatalog {
    private val cache = HashMap<String, List<MediaItem>>()

    private fun load(ctx: Context, path: String): List<MediaItem> = synchronized(cache) {
        cache.getOrPut(path) {
            val root = JSONObject(ctx.assets.open(path).bufferedReader().use { it.readText() })
            val arr = root.getJSONArray("items")
            val out = ArrayList<MediaItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id"); if (id.isEmpty()) continue
                out.add(MediaItem(id, o.optString("name", id), o.optString("group"), o.optDouble("duration", 0.0).toFloat()))
            }
            out
        }
    }

    fun luts(ctx: Context) = load(ctx, "catalog/luts.json")
    fun stickers(ctx: Context) = load(ctx, "catalog/stickers.json")
    fun overlays(ctx: Context) = load(ctx, "catalog/overlays.json")
    fun frames(ctx: Context) = load(ctx, "catalog/frames.json")
    fun sfx(ctx: Context) = load(ctx, "catalog/sfx.json")

    private fun res(ctx: Context, name: String, type: String = "drawable") =
        ctx.resources.getIdentifier(name, type, ctx.packageName)

    fun lutPreviewRes(ctx: Context, id: String) = res(ctx, "lutp_$id")
    fun stickerRes(ctx: Context, id: String) = res(ctx, "st_$id")
    fun overlayRes(ctx: Context, id: String) = res(ctx, "ovp_$id").takeIf { it != 0 } ?: res(ctx, "ov_$id")
    fun frameRes(ctx: Context, id: String) = res(ctx, "frp_$id")
    /** res/raw/sfx_<id>.wav, 22.05 kHz 16-bit mono. */
    fun sfxRes(ctx: Context, id: String) = res(ctx, "sfx_$id", "raw")
}
