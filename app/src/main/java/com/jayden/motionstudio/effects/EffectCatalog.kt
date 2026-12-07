package com.jayden.motionstudio.effects

import android.content.Context

enum class FxCategory(val label: String) {
    WARNA("Warna & Filter"), GLITCH("Glitch & Retro"), DISTORSI("Distorsi"),
    CAHAYA("Cahaya"), STILISASI("Stilisasi"), BLUR("Blur")
}

data class Fx(val id: String, val name: String, val category: FxCategory, val animated: Boolean)
data class TransitionFx(val id: String, val name: String)
data class StickerAsset(val id: String, val name: String)
data class OverlayAsset(val id: String, val name: String) // blend mode: SCREEN (hitam = transparan)

/** Katalog efek Jayden Edit. Gambar: res/drawable-nodpi (fx_*, tr_*, st_*, ov_*). Shader: assets/shaders. */
object EffectCatalog {
    val effects = listOf(
        Fx("bw", "Hitam Putih", FxCategory.WARNA, false),
        Fx("sepia", "Sepia", FxCategory.WARNA, false),
        Fx("vintage", "Vintage", FxCategory.WARNA, false),
        Fx("cinematic", "Sinema", FxCategory.WARNA, false),
        Fx("cyberpunk", "Cyberpunk", FxCategory.WARNA, false),
        Fx("warm", "Hangat", FxCategory.WARNA, false),
        Fx("cold", "Dingin", FxCategory.WARNA, false),
        Fx("vivid", "Cerah", FxCategory.WARNA, false),
        Fx("fade", "Pudar", FxCategory.WARNA, false),
        Fx("noir", "Noir", FxCategory.WARNA, false),
        Fx("dramatic", "Dramatis", FxCategory.WARNA, false),
        Fx("pastel", "Pastel", FxCategory.WARNA, false),
        Fx("sunset", "Senja", FxCategory.WARNA, false),
        Fx("rgb_split", "RGB Split", FxCategory.GLITCH, false),
        Fx("vhs", "VHS", FxCategory.GLITCH, true),
        Fx("scanlines", "Garis Scan", FxCategory.GLITCH, false),
        Fx("pixelate", "Pixel", FxCategory.GLITCH, false),
        Fx("glitch_blocks", "Glitch Blok", FxCategory.GLITCH, true),
        Fx("grain", "Grain Film", FxCategory.GLITCH, true),
        Fx("wave", "Gelombang", FxCategory.DISTORSI, true),
        Fx("swirl", "Pusaran", FxCategory.DISTORSI, false),
        Fx("fisheye", "Fisheye", FxCategory.DISTORSI, false),
        Fx("mirror", "Cermin", FxCategory.DISTORSI, false),
        Fx("kaleido", "Kaleidoskop", FxCategory.DISTORSI, false),
        Fx("zoom_blur", "Blur Zoom", FxCategory.DISTORSI, false),
        Fx("ripple", "Riak Air", FxCategory.DISTORSI, true),
        Fx("glow", "Glow", FxCategory.CAHAYA, false),
        Fx("bloom", "Bloom", FxCategory.CAHAYA, false),
        Fx("vignette", "Vignette", FxCategory.CAHAYA, false),
        Fx("light_leak", "Bocor Cahaya", FxCategory.CAHAYA, false),
        Fx("lens_flare", "Lens Flare", FxCategory.CAHAYA, false),
        Fx("posterize", "Poster", FxCategory.STILISASI, false),
        Fx("sketch", "Sketsa", FxCategory.STILISASI, false),
        Fx("emboss", "Emboss", FxCategory.STILISASI, false),
        Fx("halftone", "Halftone", FxCategory.STILISASI, false),
        Fx("invert", "Negatif", FxCategory.STILISASI, false),
        Fx("solarize", "Solarisasi", FxCategory.STILISASI, false),
        Fx("duotone", "Duotone", FxCategory.STILISASI, false),
        Fx("neon_edge", "Garis Neon", FxCategory.STILISASI, false),
        Fx("gaussian_blur", "Blur Halus", FxCategory.BLUR, false),
        Fx("motion_blur", "Blur Gerak", FxCategory.BLUR, false),
        Fx("tilt_shift", "Tilt Shift", FxCategory.BLUR, false),
    )

    val transitions = listOf(
        TransitionFx("fade", "Pudar"),
        TransitionFx("slide", "Geser"),
        TransitionFx("slide_up", "Geser Atas"),
        TransitionFx("push", "Dorong"),
        TransitionFx("wipe", "Sapu"),
        TransitionFx("zoom", "Zoom"),
        TransitionFx("spin", "Putar"),
        TransitionFx("circle", "Lingkaran"),
        TransitionFx("flip", "Balik"),
        TransitionFx("glitch", "Glitch"),
        TransitionFx("blur", "Blur"),
        TransitionFx("split", "Pintu"),
    )

    val stickers = listOf(
        StickerAsset("star", "Bintang"),
        StickerAsset("heart", "Hati"),
        StickerAsset("circle", "Lingkaran"),
        StickerAsset("arrow", "Panah"),
        StickerAsset("burst", "Ledakan"),
        StickerAsset("sparkle", "Kilau"),
        StickerAsset("bolt", "Petir"),
        StickerAsset("crown", "Mahkota"),
        StickerAsset("bubble", "Balon Teks"),
        StickerAsset("plus", "Plus"),
        StickerAsset("diamond", "Berlian"),
        StickerAsset("check", "Centang"),
    )

    val overlays = listOf(
        OverlayAsset("bokeh", "Bokeh"),
        OverlayAsset("light_leak", "Bocor Cahaya"),
        OverlayAsset("dust", "Debu Film"),
        OverlayAsset("snow", "Salju"),
    )

    fun byCategory(cat: FxCategory) = effects.filter { it.category == cat }

    /** Ambil id drawable tanpa perlu import R. prefix: "fx", "tr", "st", "ov". Mengembalikan 0 jika tidak ada. */
    fun drawableRes(ctx: Context, prefix: String, id: String): Int =
        ctx.resources.getIdentifier("${prefix}_$id", "drawable", ctx.packageName)

    private val cache = HashMap<String, String>()
    private fun asset(ctx: Context, path: String): String =
        cache.getOrPut(path) { ctx.assets.open(path).bufferedReader().use { it.readText() } }

    fun vertexShader(ctx: Context) = asset(ctx, "shaders/common.vert")
    fun effectFragment(ctx: Context, id: String) = asset(ctx, "shaders/effects/fx_$id.frag")
    fun transitionFragment(ctx: Context, id: String) = asset(ctx, "shaders/transitions/tr_$id.frag")
}
