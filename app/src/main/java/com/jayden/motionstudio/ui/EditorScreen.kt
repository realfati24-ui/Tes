package com.jayden.motionstudio.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.jayden.motionstudio.data.Prefs
import com.jayden.motionstudio.data.UserPresets
import com.jayden.motionstudio.effects.FxPreset
import com.jayden.motionstudio.effects.PresetExporter
import com.jayden.motionstudio.effects.PresetImporter
import com.jayden.motionstudio.engine.UserThumbMaker
import com.jayden.motionstudio.effects.LibItem
import com.jayden.motionstudio.effects.Library
import com.jayden.motionstudio.effects.PresetCatalog
import com.jayden.motionstudio.engine.EffectRenderer
import com.jayden.motionstudio.engine.Exporter
import com.jayden.motionstudio.engine.ImageLoader
import com.jayden.motionstudio.engine.StackItem
import com.jayden.motionstudio.engine.StackSerializer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI

/** Sumber gambar: Uri dari galeri atau drawable contoh (res). */
data class ImageSource(val uri: Uri? = null, val res: Int = 0)

@Composable
fun EditorScreen(initial: ImageSource, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.applicationContext
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val prefs = remember { Prefs(ctx) }
    val editor = remember { EditorState() }

    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var hasImage by remember { mutableStateOf(false) }
    var aspect by remember { mutableFloatStateOf(1f) }
    var source by remember { mutableStateOf<ImageSource?>(initial) }
    var comparing by remember { mutableStateOf(false) }
    var frame by remember { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember { mutableStateOf<Triple<Long, String, String>?>(null) }
    var boxW by remember { mutableIntStateOf(1) }
    var boxH by remember { mutableIntStateOf(1) }
    var exportRequest by remember { mutableIntStateOf(0) }          // 0 tidak ada, 1 simpan, 2 simpan + bagikan
    var pendingShare by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(2) }                    // 0 Favorit, 1 Terbaru, 2.. = bagian pustaka
    var subIdx by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var controlsOpen by remember { mutableStateOf(true) }
    var panelOpen by remember { mutableStateOf(true) }
    var userPresets by remember { mutableStateOf<List<FxPreset>>(emptyList()) }
    var deleteTarget by remember { mutableStateOf<LibItem?>(null) }
    var importReport by remember { mutableStateOf<String?>(null) }
    var thumbTick by remember { mutableIntStateOf(0) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }
    val favorites = remember { mutableStateListOf<String>().apply { addAll(prefs.favorites()) } }
    val recents = remember { mutableStateListOf<String>().apply { addAll(prefs.recents()) } }

    val renderer = remember {
        EffectRenderer(
            app,
            onError = { error = it },
            onItemFailed = { uid, name, msg -> failed = Triple(uid, name, msg) }
        ).also {
            it.onFrame = { bmp -> frame = bmp.asImageBitmap() }
            it.onQualityReduced = { s ->
                notice = "Preview diturunkan ke ${(s * 100).toInt()}% agar tetap lancar. Hasil ekspor tetap resolusi penuh."
            }
        }
    }

    // ------------------------------------------------------------ pustaka & preset (background thread)
    val library by produceState(Library.peek() ?: Library.EMPTY) {
        if (Library.peek() == null) {
            value = withContext(Dispatchers.Default) {
                runCatching { Library.get(app) }.getOrElse { e -> error = "Gagal memuat pustaka: ${e.message}"; Library.EMPTY }
            }
        }
    }
    LaunchedEffect(Unit) { userPresets = withContext(Dispatchers.IO) { UserPresets.load(app) } }
    LaunchedEffect(userPresets) {                          // buat gambar pratinjau untuk preset impor yang belum punya
        if (userPresets.isNotEmpty() && UserThumbMaker.makeMissing(app, userPresets) > 0) thumbTick++
    }
    LaunchedEffect(library, userPresets) {
        val p = withContext(Dispatchers.Default) { runCatching { PresetCatalog.all(app) }.getOrDefault(emptyList()) }
        renderer.setPresets(p + userPresets)
    }
    LaunchedEffect(Unit) { snapshotFlow { editor.stack.toList() }.collect { renderer.setStack(it) } }
    LaunchedEffect(comparing) { renderer.showOriginal = comparing }
    LaunchedEffect(editor.revision) { delay(350); editor.commit() }              // gabungkan perubahan beruntun jadi satu langkah undo
    LaunchedEffect(notice) { if (notice != null) { delay(3800); notice = null } }
    LaunchedEffect(failed) {
        failed?.let { (uid, name, msg) ->
            editor.update(uid) { it.copy(enabled = false) }
            error = "Efek \"$name\" dimatikan otomatis karena error: $msg"
            failed = null
        }
    }

    // ------------------------------------------------------------ lifecycle GL
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_PAUSE -> renderer.paused = true
                Lifecycle.Event.ON_RESUME -> renderer.paused = false
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs); renderer.release() }
    }

    // ------------------------------------------------------------ muat gambar
    LaunchedEffect(source) {
        val s = source ?: return@LaunchedEffect
        loading = true
        val u = s.uri
        val bmp = when {
            u != null -> ImageLoader.load(ctx, u)
            s.res != 0 -> ImageLoader.loadRes(ctx, s.res)
            else -> null
        }
        if (bmp == null) error = "Gagal membuka gambar. Coba foto lain."
        else {
            renderer.setBitmap(bmp)
            aspect = bmp.width.toFloat() / bmp.height.toFloat()
            hasImage = true
        }
        loading = false
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) source = ImageSource(uri = uri)
    }

    // ------------------------------------------------------------ ekspor
    fun doExport(share: Boolean) {
        exporting = true
        renderer.capture { bmp, err ->
            if (bmp == null) { exporting = false; error = err ?: "Ekspor gagal"; return@capture }
            scope.launch {
                val r = withContext(Dispatchers.IO) { runCatching { Exporter.saveToGallery(ctx, bmp) } }
                bmp.recycle()
                exporting = false
                r.onSuccess { uri ->
                    notice = "Tersimpan di Galeri › JaydenMotionStudio"
                    if (share) Exporter.share(ctx, uri)
                }.onFailure { error = "Gagal menyimpan: ${it.message}" }
            }
        }
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            exportRequest = if (pendingShare) 2 else 1
        } else {
            error = "Izin penyimpanan ditolak, hasil tidak bisa disimpan ke Galeri."
        }
    }
    LaunchedEffect(exportRequest) {
        if (exportRequest != 0) { val share = exportRequest == 2; exportRequest = 0; doExport(share) }
    }
    fun requestExport(share: Boolean) {
        if (!hasImage) { notice = "Pilih foto dulu"; return }
        if (exporting) return
        if (Build.VERSION.SDK_INT < 29 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) { pendingShare = share; permLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE); return }
        doExport(share)
    }

    // ------------------------------------------------------------ aksi pustaka
    fun addItem(item: LibItem) {
        if (!hasImage) { notice = "Pilih foto dulu"; return }
        if (!editor.add(item)) { error = "Maksimal ${EditorState.MAX_STACK} lapisan agar tetap lancar. Hapus salah satu dulu."; return }
        recents.remove(item.key); recents.add(0, item.key)
        while (recents.size > 60) recents.removeAt(recents.size - 1)
        prefs.pushRecent(item.key)
        controlsOpen = true
    }
    fun toggleFavorite(item: LibItem) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (favorites.contains(item.key)) { favorites.remove(item.key); notice = "Dihapus dari Favorit" }
        else { favorites.add(0, item.key); notice = "\"${item.name}\" ditambahkan ke Favorit" }
        prefs.saveFavorites(favorites.toList())
    }

    // ------------------------------------------------------------ daftar item panel
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            val res = withContext(Dispatchers.IO) { runCatching { PresetImporter.importUris(app, uris) } }
            res.onSuccess { r ->
                if (r.presets.isEmpty()) {
                    error = "Tidak ada preset yang bisa dibaca dari file itu."
                } else {
                    userPresets = withContext(Dispatchers.IO) { UserPresets.add(app, r.presets) }
                    tab = library.sections.size + 2; subIdx = 0; panelOpen = true
                    notice = "${r.presets.size} preset berhasil diimpor"
                }
                if (r.notes.isNotEmpty()) importReport = r.notes.joinToString("\n• ", prefix = "• ")
            }.onFailure { error = "Impor gagal: ${it.message}" }
        }
    }

    val q = query.trim()
    val shown: List<LibItem> = remember(tab, subIdx, q, library, userPresets, thumbTick, favorites.toList(), recents.toList()) {
        when {
            q.isNotEmpty() -> library.all.filter { it.name.contains(q, ignoreCase = true) }.take(400)
            tab == 0 -> favorites.mapNotNull { library.byKey[it] }
            tab == 1 -> recents.mapNotNull { library.byKey[it] }
            tab == library.sections.size + 2 -> userPresets.map { up -> val tf = UserPresets.thumbFile(app, up.id); LibItem(Library.key(StackItem.Kind.PRESET, up.id), StackItem.Kind.PRESET, up.id, up.name, 0, if (tf.exists()) tf.absolutePath else null) }
            else -> {
                val sec = library.sections.getOrNull(tab - 2)
                if (sec == null || sec.subs.isEmpty()) emptyList()
                else sec.subs[subIdx.coerceIn(0, sec.subs.size - 1)].items
            }
        }
    }
    val currentSection = library.sections.getOrNull(tab - 2)

    // ------------------------------------------------------------ UI
    val screenH = LocalConfiguration.current.screenHeightDp
    val panelH by animateDpAsState(if (panelOpen) (screenH * 0.44f).dp else 138.dp, tween(320), label = "panel")
    val reveal by animateFloatAsState(if (frame != null) 1f else 0f, tween(550), label = "reveal")
    val inStackKeys = editor.stack.map { Library.key(it.kind, it.refId) }.toSet()

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0D1122), C.Bg)))) {
        // ---- bilah atas
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconBtn(Ic.Back, onBack, size = 38.dp)
            Text("Editor", color = C.TextHi, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 6.dp))
            IconBtn(Ic.Undo, { editor.undo() }, enabled = editor.canUndo, size = 38.dp)
            IconBtn(Ic.Redo, { editor.redo() }, enabled = editor.canRedo, size = 38.dp)
            HoldIconBtn(Ic.Eye, { comparing = it }, enabled = hasImage, size = 38.dp)
            IconBtn(Ic.Share, { requestExport(true) }, enabled = hasImage && !exporting, size = 38.dp)
            GradientButton("Simpan", { requestExport(false) }, icon = Ic.Save, enabled = hasImage && !exporting, height = 38.dp)
        }

        // ---- preview
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF05060B)).onSizeChanged { boxW = it.width; boxH = it.height }
        ) {
            frame?.let { f ->
                Image(f, contentDescription = "Pratinjau", modifier = Modifier.fillMaxSize().graphicsLayer(alpha = reveal, scaleX = 1.04f - 0.04f * reveal, scaleY = 1.04f - 0.04f * reveal), contentScale = ContentScale.Fit)
            }
            // geser / cubit / putar stiker yang sedang dipilih
            val stickerSel = editor.selectedItem?.takeIf { it.isSticker }
            if (stickerSel != null && hasImage) {
                Box(
                    Modifier.fillMaxSize().pointerInput(stickerSel.uid, aspect) {
                        detectTransformGestures { _, pan, zoom, rotationDeg ->
                            val bw = boxW.toFloat(); val bh = boxH.toFloat()
                            val rw: Float; val rh: Float
                            if (bw / bh > aspect) { rh = bh; rw = bh * aspect } else { rw = bw; rh = bw / aspect }
                            val dx = pan.x / (rw / 2f); val dy = -pan.y / (rh / 2f)
                            editor.update(stickerSel.uid) {
                                it.copy(
                                    posX = (it.posX + dx).coerceIn(-1.3f, 1.3f),
                                    posY = (it.posY + dy).coerceIn(-1.3f, 1.3f),
                                    size = (it.size * zoom).coerceIn(0.04f, 1.8f),
                                    rotation = it.rotation - rotationDeg * (PI.toFloat() / 180f)
                                )
                            }
                        }
                    }
                )
            }
            if (hasImage) {
                Box(Modifier.align(Alignment.TopStart).padding(10.dp).clip(RoundedCornerShape(50)).background(Color(0x99000000))
                    .clickable { picker.launch("image/*") }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon24(Ic.Image, size = 14.dp); Spacer(Modifier.size(6.dp)); Text("Ganti foto", color = Color.White, fontSize = 11.sp)
                    }
                }
            }
            if (comparing) Box(Modifier.align(Alignment.TopCenter).padding(10.dp).clip(RoundedCornerShape(50)).background(Color(0xCC000000)).padding(horizontal = 14.dp, vertical = 6.dp)) {
                Text("ASLI", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            if (!hasImage && !loading) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon24(Ic.Image, tint = C.TextLo, size = 40.dp)
                    Spacer(Modifier.height(10.dp))
                    Text("Belum ada foto", color = C.TextLo, fontSize = 13.sp)
                    Spacer(Modifier.height(14.dp))
                    GradientButton("Pilih Foto", { picker.launch("image/*") }, icon = Ic.Image)
                }
            }
            if (loading || exporting) {
                Column(Modifier.align(Alignment.Center).clip(RoundedCornerShape(18.dp)).background(Color(0xCC000000)).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = C.Cyan, modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.height(10.dp))
                    Text(if (exporting) "Menyimpan hasil…" else "Membuka foto…", color = Color.White, fontSize = 12.sp)
                }
            }
            Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(top = 46.dp)) {
                error?.let { Banner(it, Color(0xF04A1A26), { error = null }) }
                notice?.let { Banner(it, Color(0xF01B2F4E), null) }
            }
            val selC = editor.selectedItem
            SlideVisibility(selC != null && controlsOpen, Modifier.align(Alignment.BottomCenter)) {
            selC?.let { sel ->
                Column(Modifier.fillMaxWidth().padding(10.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xEA0F1320)).padding(horizontal = 14.dp, vertical = 8.dp)) {
                    val opacity = sel.kind == StackItem.Kind.STICKER || sel.kind == StackItem.Kind.FRAME || sel.kind == StackItem.Kind.OVERLAY
                    LabeledSlider(if (opacity) "Opasitas" else "Intensitas", sel.intensity, { v -> editor.update(sel.uid) { it.copy(intensity = v) } }, 0f..1f, "${(sel.intensity * 100).toInt()}%")
                    if (sel.isSticker) {
                        LabeledSlider("Ukuran", sel.size, { v -> editor.update(sel.uid) { it.copy(size = v) } }, 0.05f..1.5f, "${(sel.size * 100).toInt()}%")
                        LabeledSlider("Putar", sel.rotation, { v -> editor.update(sel.uid) { it.copy(rotation = v) } }, -PI.toFloat()..PI.toFloat(), "${(sel.rotation * 180f / PI.toFloat()).toInt()}°")
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(sel.name, color = C.TextHi, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f))
                        IconBtn(Ic.Back, { editor.move(sel.uid, -1) }, size = 34.dp)
                        IconBtn(Ic.Right, { editor.move(sel.uid, +1) }, size = 34.dp)
                        IconBtn(Ic.Copy, { if (!editor.duplicate(sel.uid)) error = "Maksimal ${EditorState.MAX_STACK} lapisan." }, size = 34.dp)
                        IconBtn(Ic.Power, { editor.update(sel.uid) { it.copy(enabled = !it.enabled) } }, size = 34.dp, tint = if (sel.enabled) C.Cyan else C.TextLo)
                        IconBtn(Ic.Trash, { editor.remove(sel.uid) }, size = 34.dp, tint = C.Danger)
                        IconBtn(Ic.Close, { controlsOpen = false }, size = 34.dp)
                    }
                }
            }
            }
        }

        // ---- panel bawah
        Column(Modifier.fillMaxWidth().height(panelH).clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(C.Surface)) {
            Box(Modifier.fillMaxWidth().clickable { panelOpen = !panelOpen }.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(width = 44.dp, height = 5.dp).clip(RoundedCornerShape(50)).background(C.CardHi))
            }
            // stack
            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (editor.stack.isEmpty()) item { Text("Ketuk efek di bawah untuk menambahkan", color = C.TextLo, fontSize = 11.sp, modifier = Modifier.padding(start = 6.dp)) }
                items(editor.stack, key = { it.uid }) { it0 -> StackChip(it0, it0.uid == editor.selected) { editor.selected = it0.uid; controlsOpen = true } }
                if (editor.stack.any { it.kind == StackItem.Kind.PRESET && it.enabled }) item { Pill("Simpan preset", false, { presetName = "Preset ${userPresets.size + 1}"; showSaveDialog = true }) }
                if (editor.stack.isNotEmpty()) item { Pill("Reset", false, { editor.clear() }) }
            }
            Spacer(Modifier.height(6.dp))
            // tab bagian
            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { Pill("★ Favorit", tab == 0, { tab = 0; subIdx = 0; panelOpen = true }) }
                item { Pill("Terbaru", tab == 1, { tab = 1; subIdx = 0; panelOpen = true }) }
                library.sections.forEachIndexed { i, s ->
                    item { Pill("${s.title} ${s.count}", tab == i + 2, { tab = i + 2; subIdx = 0; panelOpen = true }) }
                }
                item { Pill("Preset Saya ${userPresets.size}", tab == library.sections.size + 2, { tab = library.sections.size + 2; subIdx = 0; panelOpen = true }) }
            }
            Spacer(Modifier.height(6.dp))
            // sub-kategori + pencarian + acak
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (searchOpen) {
                    BasicTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        textStyle = TextStyle(color = C.TextHi, fontSize = 13.sp), cursorBrush = SolidColor(C.Cyan),
                        modifier = Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(50)).background(C.Card).padding(horizontal = 14.dp, vertical = 8.dp),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty()) Text("Cari efek, LUT, stiker…", color = C.TextLo, fontSize = 13.sp)
                                inner()
                            }
                        }
                    )
                } else {
                    LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val subs = currentSection?.subs ?: emptyList()
                        if (tab >= 2 && subs.size > 1) subs.forEachIndexed { i, sub -> item { Pill(sub.title, subIdx == i, { subIdx = i }) } }
                        else if (tab == library.sections.size + 2) {
                            item { GradientButton("＋ Impor preset", { importLauncher.launch(arrayOf("*/*")) }, height = 34.dp) }
                            item { Text("XML · JSON · ALP · ZIP", color = C.TextLo, fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp, top = 8.dp)) }
                        }
                        else item { Text(if (tab == 0) "Tekan lama item untuk jadikan favorit" else if (tab == 1) "Item yang terakhir kamu pakai" else "${shown.size} item", color = C.TextLo, fontSize = 11.sp, modifier = Modifier.padding(vertical = 8.dp)) }
                    }
                }
                IconBtn(if (searchOpen) Ic.Close else Ic.Search, { searchOpen = !searchOpen; if (!searchOpen) query = "" }, size = 34.dp, modifier = Modifier.padding(start = 6.dp))
                if (tab >= 2 && !searchOpen) IconBtn(Ic.Dice, { shown.randomOrNull()?.let { addItem(it) } }, size = 34.dp, modifier = Modifier.padding(start = 6.dp))
            }
            Spacer(Modifier.height(6.dp))
            // grid
            if (library.sections.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { Text("Memuat pustaka…", color = C.TextLo, fontSize = 12.sp) }
            } else if (shown.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text(if (q.isNotEmpty()) "Tidak ada hasil untuk \"$q\"" else if (tab == 0) "Belum ada favorit" else if (tab == library.sections.size + 2) "Belum ada preset. Ketuk \"Impor preset\" lalu pilih file .xml / .json / .alp" else "Belum ada riwayat", color = C.TextLo, fontSize = 12.sp)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    gridItems(shown.distinctBy { it.key }, key = { it.key }) { it0 ->
                        LibCard(it0, favorites.contains(it0.key), onTap = { addItem(it0) }, onLong = { if (tab == library.sections.size + 2) deleteTarget = it0 else toggleFavorite(it0) }, inStack = it0.key in inStackKeys)
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------ dialog hapus preset & catatan impor
    deleteTarget?.let { t ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = C.Card, titleContentColor = C.TextHi, textContentColor = C.TextLo,
            title = { Text("Hapus preset?", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
            text = { Text("\"${t.name}\" akan dihapus dari Preset Saya.", fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        userPresets = withContext(Dispatchers.IO) { UserPresets.delete(app, t.id) }
                        editor.stack.filter { it.refId == t.id }.forEach { editor.remove(it.uid) }
                        deleteTarget = null
                    }
                }) { Text("Hapus", color = C.Danger) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Batal", color = C.TextLo) } }
        )
    }
    if (showSaveDialog) {
        val presetMap = remember(userPresets) { (runCatching { PresetCatalog.all(app) }.getOrDefault(emptyList()) + userPresets).associateBy { it.id } }
        val exported = remember(showSaveDialog) { PresetExporter.layersFromStack(editor.stack.toList(), presetMap) }
        val layers = exported.first.take(PresetImporter.MAX_LAYERS)
        val skippedNames = exported.second
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = C.Card, titleContentColor = C.TextHi, textContentColor = C.TextLo,
            title = { Text("Simpan sebagai preset", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    BasicTextField(
                        value = presetName, onValueChange = { presetName = it.take(40) }, singleLine = true,
                        textStyle = TextStyle(color = C.TextHi, fontSize = 14.sp), cursorBrush = SolidColor(C.Cyan),
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.CardHi).padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("${layers.size} layer dari preset di stack" + if (exported.first.size > layers.size) " (dipotong maksimal ${PresetImporter.MAX_LAYERS})" else "", fontSize = 12.sp)
                    Text("Intensitas per lapisan tidak ikut tersimpan.", fontSize = 11.sp)
                    if (skippedNames.isNotEmpty()) Text("Tidak bisa dimasukkan: ${skippedNames.take(6).joinToString(", ")}", fontSize = 11.sp)
                    Spacer(Modifier.height(12.dp))
                    GhostButton("Bagikan sebagai XML", {
                        val nm = presetName.trim().ifBlank { "Preset" }
                        if (layers.isEmpty() || !PresetExporter.share(ctx, nm, layers)) error = "Tidak ada layer untuk dibagikan atau gagal membuat file."
                    }, modifier = Modifier.fillMaxWidth(), icon = Ic.Share, height = 42.dp)
                }
            },
            confirmButton = {
                TextButton(enabled = layers.isNotEmpty(), onClick = {
                    val nm = presetName.trim().ifBlank { "Preset" }
                    scope.launch {
                        userPresets = withContext(Dispatchers.IO) { UserPresets.add(app, listOf(FxPreset("", nm, "SAYA", layers))) }
                        notice = "Preset \"$nm\" disimpan di Preset Saya"
                        showSaveDialog = false
                    }
                }) { Text("Simpan", color = C.Cyan) }
            },
            dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text("Batal", color = C.TextLo) } }
        )
    }
    importReport?.let { rep ->
        AlertDialog(
            onDismissRequest = { importReport = null },
            containerColor = C.Card, titleContentColor = C.TextHi, textContentColor = C.TextLo,
            title = { Text("Catatan impor", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
            text = { Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) { Text(rep, fontSize = 12.sp) } },
            confirmButton = { TextButton(onClick = { importReport = null }) { Text("OK", color = C.Cyan) } }
        )
    }
}


/** Dipanggil dari fungsi tanpa receiver supaya tidak bentrok dengan ColumnScope/BoxScope di sekitarnya. */
@Composable
private fun SlideVisibility(visible: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible, modifier = modifier,
        enter = slideInVertically(tween(300)) { it } + fadeIn(tween(300)),
        exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(200))
    ) { content() }
}
