package com.jayden.motionstudio.engine

/** Satu entri di effect stack. Urutan list = urutan render (yang di bawah dirender lebih dulu). */
data class StackItem(
    val uid: Long,
    val kind: Kind,
    val refId: String,          // id efek / preset / LUT / overlay / stiker / bingkai
    val name: String,
    val intensity: Float = 1f,  // 0..1 (untuk stiker/bingkai = opasitas)
    val enabled: Boolean = true,
    val posX: Float = 0f,       // stiker: pusat, NDC -1..1 (x ke kanan)
    val posY: Float = 0f,       // stiker: pusat, NDC -1..1 (y ke atas)
    val size: Float = 0.30f,    // stiker: lebar sebagai fraksi lebar gambar
    val rotation: Float = 0f    // stiker: radian, berlawanan arah jarum jam
) {
    enum class Kind { EFFECT, PRESET, LUT, OVERLAY, STICKER, FRAME }

    val isSticker: Boolean get() = kind == Kind.STICKER
}
