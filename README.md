# Jayden Motion Studio (v2.0, editor video)

Editor video & motion untuk Android dengan tampilan terinspirasi **Alight Motion**: beranda proyek, preview di atas,
timeline berlayer dengan playhead tetap di tengah, tray alat di bawah. Tanpa login, tanpa akun, tanpa internet.

## Yang baru di v2.0
- **Proyek**: buat proyek (rasio 9:16, 16:9, 1:1, 4:5, 3:4, 21:9; 720p/1080p; 24/30/60 fps), tersimpan otomatis, daftar proyek di beranda (tekan lama = hapus).
- **Layer**: Video, Foto, Audio, Teks, dan Efek. Ketuk bilah untuk memilih, geser untuk memindah waktu, tarik tepi bilah terpilih untuk trim.
- **Timeline**: pinch/zoom lewat tombol, penggaris waktu, thumbnail video di bilah, penanda keyframe, undo/redo.
- **Transformasi**: geser / cubit / putar objek langsung di preview. Posisi, skala, rotasi, opasitas, mode campur (Multiply, Screen, Overlay, Add, dll).
- **Keyframe**: tombol ◇ per properti, kurva Linear / Ease In / Ease Out / Ease In-Out / Overshoot / Hold.
- **Efek**: seluruh pustaka lama (1.650+ preset, 320 LUT, overlay, stiker, bingkai) kini dipasang sebagai **layer efek** yang aktif selama durasinya.
- **Audio**: volume per layer (hingga 200% saat ekspor), bisukan, audio dari video ikut diekspor dan dicampur.
- **Belah, salin, urutan layer, sembunyikan, hapus.**
- **Ekspor MP4** (H.264 + AAC) 480p-2K, 24/30/60 fps, disimpan ke Galeri > Movies > JaydenMotionStudio, bisa dibagikan.

## Batasan yang perlu diketahui
- Preview memakai `MediaMetadataRetriever` (bukan decoder streaming), jadi pemutaran preview bisa kurang dari 30 fps pada video 4K atau GOP panjang. Hasil ekspor tidak terpengaruh: setiap frame diambil tepat.
- Efek bekerja sebagai layer penyesuaian (memengaruhi semua layer di bawahnya), belum per-layer terpisah.
- Kecepatan/reverse, transisi antar klip, mask, dan waveform audio belum ada.
- Ekspor berjalan frame demi frame di CPU+GPU: video panjang butuh waktu.

---

# Jayden Motion Studio

Editor foto berbasis GPU (OpenGL ES 2.0) untuk Android. **Tanpa login, tanpa akun, tanpa internet.**
Foto tidak pernah keluar dari perangkat.

## Fitur
- Beranda baru dengan galeri efek yang bergerak, animasi buka-tutup antar layar, panel bawah yang bisa dilipat
- **Siluet** (50 preset): area gelap jadi siluet dengan latar gradasi warna, ada versi terbalik
- **1.650+ preset** (Siluet, Warna, Sinema, Potret, Neon, Glitch, Distorsi, Cahaya, Stilisasi, Blur, Kombo), **320 LUT 3D**, 42 efek dasar
- **Stiker** (262): geser, cubit untuk memperbesar, putar dengan dua jari; atur opasitas
- **Bingkai** (60, 9-slice sehingga tebal bingkai konsisten di semua rasio) dan **Overlay** (120)
- Effect stack hingga 12 lapisan: intensitas, urutan, duplikat, nyalakan/matikan, hapus
- **Undo / Redo**, tahan tombol mata untuk membandingkan dengan foto asli
- **Simpan ke Galeri** (resolusi penuh) dan **Bagikan**
- **Impor preset** dari file `.xml` / `.json` / `.alp` / `.zip` (tab *Preset Saya*), lihat `docs/FORMAT_PRESET.md`, lengkap dengan pratinjau otomatis, **ekspor/bagikan preset** sebagai XML
- Favorit (tekan lama), Terbaru, pencarian, dan tombol Acak

## Build
Android Studio Koala+ / Gradle 8.7, JDK 17. Buka folder ini lalu **Run**. minSdk 26, targetSdk 34.
Tidak ada konfigurasi tambahan (tanpa keystore, tanpa `credentials.properties`).

## Ketahanan terhadap crash render
- **Render off-screen**: GPU bekerja di thread sendiri (EGL pbuffer), tanpa `GLSurfaceView`. UI hanya menampilkan gambar hasil, jadi tidak pernah menunggu GPU dan tidak terpengaruh resize layout.
- Setiap pass GL dibungkus try/catch + `glGetError`. Efek yang gagal dimatikan otomatis dan sisa stack tetap tampil.
- Semua exception di thread GPU ditangkap; permintaan render beruntun digabung sehingga GPU yang sibuk tidak menumpuk antrean.
- Ukuran gambar kerja 1600 px (1080 px di HP RAM kecil) dan dibatasi `GL_MAX_TEXTURE_SIZE`; ada fallback bertingkat jika memori kurang.
- Jika sebuah frame terlalu lama (GPU lemah), resolusi *preview* diturunkan otomatis. Ekspor selalu resolusi penuh.
- Data preset divalidasi saat dimuat (array uniform selalu sepanjang yang dibutuhkan; entri rusak dilewati).
- Shader diperbaiki: `smoothstep` dengan edge sama (NaN di beberapa GPU), `atan(0,0)`, pembagian dengan nol.
- Crash yang tetap terjadi dicatat ke `crash.log` dan ditampilkan di Beranda saat app dibuka lagi.

## Jumlah file
Proyek ini berisi **3.200+ file** (aset gambar, shader, katalog, kode). Rinciannya: 1.602 thumbnail preset, 320 LUT (strip + preview),
262 stiker, 120 overlay (+ thumbnail), 60 bingkai (+ preview), 60 efek suara, 120 file `.cube`, shader, kode Kotlin, skrip.

## Membuat ulang aset (opsional)
Skrip Python di `tools/` (butuh `numpy`, `opencv-python`, `Pillow`). Jalankan dari root proyek:
`gen_presets.py`, `gen_luts.py`, `gen_stickers.py`, `gen_overlays.py`, `gen_frames_demo.py`, `gen_siluet.py`.
`fxlib.py` adalah port numpy dari shader family yang dipakai untuk membuat thumbnail.

## Struktur kode
```
engine/   EffectRenderer (GL), GlUtil, ImageLoader, Exporter, StackItem, StackSerializer
effects/  PresetCatalog, PresetImporter, PresetExporter, MediaCatalog, Library (gabungan seluruh pustaka), EffectCatalog
ui/       HomeScreen, EditorScreen, EditorState (undo/redo), Components, Icons, Theme
data/     Prefs (favorit, terbaru), UserPresets (preset hasil impor)
```

## Build otomatis di GitHub Actions
Workflow ada di `.github/workflows/build-apk.yml`. Setiap push ke `main`/`master` (atau klik **Run workflow**),
GitHub membuat APK debug yang sudah ditandatangani debug key dan bisa langsung dipasang.
Unduh dari **Actions → run terbaru → Artifacts → JaydenMotionStudio-APK**.
Push tag `v1.0` dan seterusnya untuk otomatis membuat halaman **Releases** berisi APK.
