# Impor Preset

Di editor buka tab **Preset Saya** lalu ketuk **＋ Impor preset**. Pilih satu atau beberapa file.
Format yang dibaca: `.xml`, `.json`, serta arsip `.alp` / `.zip` (setiap `.xml` / `.json` di dalamnya dibaca; gambar & audio diabaikan).
Tekan lama sebuah preset di tab itu untuk menghapusnya. Contoh file ada di `docs/contoh/`.

## 1. Format Jayden (hasil sama persis)
Satu preset berisi 1–4 *layer*. Tiap layer memakai salah satu shader (`family`):
`grade`, `glitch`, `distort`, `light`, `style`, `blur`.

XML:
```xml
<jayden-presets>
  <preset name="Nama">
    <layer family="grade" mode="0" a="0,1.1,1.1,0.1" b="0,0,0.2,0.03" c="0.8,0,0,0" c1="-0.08,0,0.08" c2="0.1,0.04,-0.08"/>
  </preset>
</jayden-presets>
```
JSON: `{"presets":[{"name":"Nama","layers":[{"f":"grade","m":0,"a":[..4],"b":[..4],"c":[..4],"c1":[..3],"c2":[..3]}]}]}`

### Arti parameter (a, b, c = 4 angka; c1, c2 = warna RGB)
| family | a | b | c | c1 / c2 |
|---|---|---|---|---|
| grade | eksposur, kontras, saturasi, kehangatan | tint, fade, vignette, grain | split-tone, desaturasi | warna bayangan / highlight |
| glitch | geser RGB, peluang blok, scanline, noise | piksel (jumlah grid), goyang | – | – |
| distort (mode 0 gelombang, 1 pusaran, 2 lensa, 3 cermin, 4 kaleidoskop, 5 zoom, 6 riak) | kekuatan, frekuensi/segmen, kecepatan, varian cermin | – | – | – |
| light | bloom, ambang, vignette, radius | glow, x, y, radius | flare, x, y | warna bloom / glow |
| style (mode 0 poster, 1 duotone, 2 halftone, 3 sketsa, 4 garis neon, 5 emboss, 6 solarisasi, 7 siluet) | parameter utama, kehalusan (siluet), detail latar (siluet), balik (siluet) | warna dasar latar (siluet) | – | warna 1 / 2 |
| blur (mode 0 halus, 1 arah, 2 putar, 3 miniatur) | radius/kekuatan, sudut/fokus | – | – | – |

Semua angka otomatis dibatasi ke rentang aman, jadi nilai yang salah tidak membuat aplikasi crash.

## 2. XML dari aplikasi lain (mis. Alight Motion) – best-effort
Format internal aplikasi lain **tidak terdokumentasi** dan bisa berubah, jadi pembacaan ini bersifat tebakan:
nama efek (atribut `id`, `name`, `type`, … atau nama tag) dicocokkan dengan kata kunci seperti *brightness, contrast,
saturation, blur, glitch, chromatic, bloom, vignette, grain, pixelate, kaleidoscope, swirl*, lalu dipetakan ke shader di aplikasi ini.
Nilai `-100..100` atau `-1..1` sama-sama dipahami.

Yang perlu diketahui:
- Hasilnya **mirip, tidak identik** dengan aplikasi asal; efek yang tidak punya padanan (mis. color balance, sharpen, keyframe animasi, masking) dilewati dan dicantumkan di **Catatan impor**.
- Keyframe, transisi, teks, dan layer video/audio tidak diimpor; hanya efek warna/visual.
- Maksimal 4 layer per preset; sisanya dipotong dan dilaporkan.
- Batas keamanan: file ≤ 8 MB, ≤ 64 isi arsip, ≤ 20.000 elemen XML, ≤ 300 preset per impor.
- Jika file `.alp` terenkripsi atau memakai format biner, file tidak bisa dibaca dan akan dilaporkan.

## 3. Ekspor & bagikan
Pasang satu atau lebih preset di stack, lalu ketuk **Simpan preset** di baris stack. Anda bisa menyimpannya ke *Preset Saya*
atau **Bagikan sebagai XML** (format Jayden di atas) agar bisa diimpor di HP lain. Hanya layer dari item *preset* yang ikut; efek dasar,
LUT, overlay, stiker, bingkai, dan intensitas per lapisan tidak masuk ke format preset.

## 4. Jika impor file aplikasi lain gagal
**Catatan impor** akan menyebut nama elemen/efek yang ditemukan di file (atau isi arsip `.alp`). Kirimkan catatan itu beserta satu
file contohnya agar pemetaan bisa disesuaikan dengan format aslinya.
