package com.jayden.motionstudio.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.jayden.motionstudio.data.UserPresets
import com.jayden.motionstudio.effects.FxPreset
import com.jayden.motionstudio.effects.LibItem
import com.jayden.motionstudio.effects.PresetCatalog
import com.jayden.motionstudio.engine.EffectRenderer
import com.jayden.motionstudio.engine.Exporter
import com.jayden.motionstudio.engine.StackItem
import com.jayden.motionstudio.video.AudioPreview
import com.jayden.motionstudio.video.Blend
import com.jayden.motionstudio.video.Compositor
import com.jayden.motionstudio.video.Ease
import com.jayden.motionstudio.video.ExportSettings
import com.jayden.motionstudio.video.Layer
import com.jayden.motionstudio.video.LayerType
import com.jayden.motionstudio.video.MediaCache
import com.jayden.motionstudio.video.Project
import com.jayden.motionstudio.video.ProjectEditor
import com.jayden.motionstudio.video.ProjectStore
import com.jayden.motionstudio.video.Prop
import com.jayden.motionstudio.video.VideoExporter
import com.jayden.motionstudio.video.decodeImage
import com.jayden.motionstudio.video.displayName
import com.jayden.motionstudio.video.fxStackAt
import com.jayden.motionstudio.video.probeAudio
import com.jayden.motionstudio.video.probeVideo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min

private enum class Panel { NONE, TRANSFORM, FX_LIB, FX_PROPS, AUDIO, TEXT }
private class FrameLoop { @Volatile var wanted = -1L; @Volatile var busy = false }

private val TEXT_COLORS = listOf(-1, -16777216, -48060, -26624, -10240, -8325568, -16724737, -16746753, -8388353, -65281)

@Composable
fun EditorScreen(initial: Project, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.applicationContext
    val scope = rememberCoroutineScope()
    val ed = remember { ProjectEditor(initial) }
    val view = LocalView.current

    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var frame by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var quads by remember { mutableStateOf<Map<Long, FloatArray>>(emptyMap()) }
    var panel by remember { mutableStateOf(Panel.NONE) }
    var showAdd by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(60f) }
    var userPresets by remember { mutableStateOf<List<FxPreset>>(emptyList()) }
    var showProject by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var exportShort by remember { mutableStateOf(1080) }
    var exportFps by remember { mutableStateOf(initial.fps) }
    var exportJob by remember { mutableStateOf<Job?>(null) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var exportLabel by remember { mutableStateOf("") }
    var exportError by remember { mutableStateOf<String?>(null) }
    var exportDone by remember { mutableStateOf<Uri?>(null) }
    var pendingExport by remember { mutableStateOf(false) }

    val lastBmp = remember { arrayOfNulls<Bitmap>(1) }
    val cache = remember { MediaCache(app) }
    val audio = remember { AudioPreview(app) }
    val decode = remember { Executors.newSingleThreadExecutor { r -> Thread(r, "jayden-decode") }.asCoroutineDispatcher() }
    val loop = remember { FrameLoop() }

    val proj = ed.project
    val prevK = min(1f, 720f / max(proj.width, proj.height))
    val prevW = max(16, (proj.width * prevK).toInt() and 1.inv())
    val prevH = max(16, (proj.height * prevK).toInt() and 1.inv())

    val renderer = remember {
        EffectRenderer(app, onError = { error = it }, onItemFailed = { uid, name, msg ->
            ed.update(uid) { it.copy(hidden = true) }
            error = "Efek \"$name\" dimatikan otomatis karena error: $msg"
        }).also { r ->
            r.onFrame = { bmp -> frame = bmp.asImageBitmap(); lastBmp[0] = bmp }
            r.onQualityReduced = { s -> notice = "Preview diturunkan ke ${(s * 100).toInt()}% agar tetap lancar. Ekspor tetap resolusi penuh." }
        }
    }

    // ------------------------------------------------------------ preview
    fun requestFrame() {
        loop.wanted = ed.playheadMs
        if (loop.busy) return
        loop.busy = true
        scope.launch {
            try {
                while (true) {
                    val t = loop.wanted
                    if (t < 0L) break
                    loop.wanted = -1L
                    val p = ed.project
                    val tol = if (ed.playing) 30L else 8L
                    val res = withContext(decode) { Compositor.compose(p, t, prevW, prevH, null) { l, tt -> cache.frame(l, tt, 720, tol) } }
                    quads = res.quads
                    renderer.timeOverride = t / 1000f
                    renderer.setStack(fxStackAt(p, t))
                    renderer.setBitmap(res.bitmap)
                }
            } finally { loop.busy = false }
        }
    }

    LaunchedEffect(ed.playheadMs, ed.project, prevW, prevH) { requestFrame() }
    LaunchedEffect(Unit) { userPresets = withContext(Dispatchers.IO) { runCatching { UserPresets.load(app) }.getOrDefault(emptyList()) } }
    LaunchedEffect(userPresets) {
        val p = withContext(Dispatchers.Default) { runCatching { PresetCatalog.all(app) }.getOrDefault(emptyList()) }
        renderer.setPresets(p + userPresets)
    }
    LaunchedEffect(ed.revision) {
        delay(350); ed.commit()
        delay(650); withContext(Dispatchers.IO) { ProjectStore.save(app, ed.project) }
    }
    LaunchedEffect(notice) { if (notice != null) { delay(3500); notice = null } }
    LaunchedEffect(ed.playing, exportJob) { view.keepScreenOn = ed.playing || exportJob != null }

    // ------------------------------------------------------------ playback
    LaunchedEffect(ed.playing) {
        if (!ed.playing) { audio.stopAll(); return@LaunchedEffect }
        if (ed.playheadMs >= ed.project.durationMs - 30L) ed.seek(0L)
        val startT = ed.playheadMs
        val startWall = SystemClock.elapsedRealtime()
        while (ed.playing) {
            val t = startT + (SystemClock.elapsedRealtime() - startWall)
            if (t >= ed.project.durationMs) { ed.seek(ed.project.durationMs); ed.playing = false; break }
            ed.seek(t)
            audio.sync(ed.project.layers, t, true)
            delay(16)
        }
        audio.stopAll()
    }

    fun saveThumb() {
        runCatching {
            val b = lastBmp[0] ?: return
            val k = 360f / max(b.width, b.height)
            val s = Bitmap.createScaledBitmap(b, max(2, (b.width * k).toInt()), max(2, (b.height * k).toInt()), true)
            FileOutputStream(ProjectStore.thumbFile(app, ed.project.id)).use { s.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        }
    }
    fun leave() {
        ed.playing = false; ed.commit()
        ProjectStore.save(app, ed.project); saveThumb()
        onClose()
    }

    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_PAUSE -> { renderer.paused = true; ed.playing = false; ed.commit(); ProjectStore.save(app, ed.project) }
                Lifecycle.Event.ON_RESUME -> renderer.paused = false
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs); audio.stopAll(); renderer.release(); cache.release(); decode.close() }
    }
    BackHandler {
        when {
            exportJob != null -> Unit
            panel != Panel.NONE -> panel = Panel.NONE
            showAdd && ed.selected != null -> showAdd = false
            else -> leave()
        }
    }

    // ------------------------------------------------------------ tambah media
    fun importMedia(uris: List<Uri>, type: LayerType) {
        if (uris.isEmpty()) return
        scope.launch {
            busy = true
            var at = ed.playheadMs
            for (u in uris) {
                runCatching { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                val st = at
                val name = withContext(Dispatchers.IO) { displayName(app, u) }
                val layer: Layer? = withContext(Dispatchers.IO) {
                    when (type) {
                        LayerType.VIDEO -> probeVideo(app, u)?.let { Layer(0L, LayerType.VIDEO, name, u.toString(), st, it.durMs, 0L, it.durMs, hasAudio = it.hasAudio) }
                        LayerType.AUDIO -> probeAudio(app, u)?.let { Layer(0L, LayerType.AUDIO, name, u.toString(), st, it, 0L, it, hasAudio = true) }
                        LayerType.IMAGE -> decodeImage(app, u, 64)?.let { Layer(0L, LayerType.IMAGE, name, u.toString(), st, 3000L) }
                        else -> null
                    }
                }
                if (layer == null) { error = "Tidak bisa membuka \"$name\""; continue }
                ed.add(layer)
                at = st + layer.durMs
            }
            busy = false
            showAdd = false
            ed.seek(ed.layer(ed.selectedId ?: -1L)?.startMs ?: ed.playheadMs)
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { importMedia(it, LayerType.VIDEO) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { importMedia(it, LayerType.IMAGE) }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { importMedia(it, LayerType.AUDIO) }

    fun addText() {
        ed.add(Layer(0L, LayerType.TEXT, "Teks", startMs = ed.playheadMs, durMs = 3000L, text = "Teks baru"))
        showAdd = false; panel = Panel.TEXT
    }

    fun addFx(item: LibItem) {
        val sel = ed.selected
        val base = sel?.takeIf { it.type != LayerType.EFFECT && it.type != LayerType.AUDIO }
        val start = base?.startMs ?: ed.playheadMs
        val dur = base?.durMs ?: 3000L
        val overlapping = ed.project.layers.count { it.type == LayerType.EFFECT && it.startMs < start + dur && it.endMs > start }
        if (overlapping >= 12) { error = "Maksimal 12 efek pada waktu yang sama agar tetap lancar."; return }
        ed.add(Layer(0L, LayerType.EFFECT, item.name, startMs = start, durMs = dur, fx = StackItem(0L, item.kind, item.id, item.name, size = 0.30f)))
        notice = "\"${item.name}\" ditambahkan sebagai layer efek"
    }

    // ------------------------------------------------------------ ekspor
    fun startExport() {
        showExport = false
        exportError = null; exportDone = null; exportProgress = 0f; exportLabel = "Memulai…"
        ed.playing = false; ed.commit()
        val snapshot = ed.project
        exportJob = scope.launch {
            try {
                val f = VideoExporter.export(app, snapshot, ExportSettings(exportShort, exportFps)) { p, label -> exportProgress = p; exportLabel = label }
                exportLabel = "Menyimpan ke Galeri…"
                val uri = withContext(Dispatchers.IO) { Exporter.saveVideoToGallery(app, f).also { f.delete() } }
                exportDone = uri
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                exportError = e.message ?: e.javaClass.simpleName
            } finally { exportJob = null }
        }
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startExport() else error = "Izin penyimpanan ditolak, video tidak bisa disimpan ke Galeri."
    }
    fun requestExport() {
        if (ed.project.layers.none { it.isVisual || it.hasSound }) { notice = "Tambahkan video, foto, teks, atau audio dulu"; showExport = false; return }
        if (Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            showExport = false; permLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE); return
        }
        startExport()
    }

    // ------------------------------------------------------------ UI
    val sel = ed.selected
    Column(Modifier.fillMaxSize().background(C.Bg).statusBarsPadding().navigationBarsPadding()) {
        // ---- bilah atas
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconBtn(Ic.Back, { leave() }, size = 38.dp, bg = Color.Transparent)
            Column(Modifier.weight(1f).clickable { showProject = true }.padding(horizontal = 4.dp)) {
                Text(proj.name, color = C.TextHi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text("${proj.width}×${proj.height} · ${proj.fps} fps", color = C.TextLo, fontSize = 10.sp)
            }
            IconBtn(Ic.Undo, { ed.undo() }, enabled = ed.canUndo, size = 36.dp, bg = Color.Transparent)
            IconBtn(Ic.Redo, { ed.redo() }, enabled = ed.canRedo, size = 36.dp, bg = Color.Transparent)
            GradientButton("Ekspor", { ed.playing = false; showExport = true }, icon = Ic.Save, height = 36.dp)
        }

        // ---- preview
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
            val ar = proj.width.toFloat() / proj.height.toFloat()
            val pw: Dp; val ph: Dp
            if (maxWidth.value / maxHeight.value > ar) { ph = maxHeight; pw = maxHeight * ar } else { pw = maxWidth; ph = maxWidth / ar }
            Box(Modifier.align(Alignment.Center).size(pw, ph).clip(RoundedCornerShape(4.dp)).background(Color.Black)) {
                frame?.let { Image(it, "Preview", Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
                // seleksi + gestur
                Canvas(Modifier.fillMaxSize()) {
                    val s = ed.selected
                    val q = if (s != null && s.isVisual) quads[s.id] else null
                    if (q != null) {
                        val path = Path()
                        path.moveTo(q[0] * size.width, q[1] * size.height)
                        for (i in 1..3) path.lineTo(q[i * 2] * size.width, q[i * 2 + 1] * size.height)
                        path.close()
                        drawPath(path, Color.White, style = Stroke(width = 1.5.dp.toPx()))
                        for (i in 0..3) {
                            drawCircle(Color.White, 5.dp.toPx(), Offset(q[i * 2] * size.width, q[i * 2 + 1] * size.height))
                            drawCircle(C.Accent, 3.dp.toPx(), Offset(q[i * 2] * size.width, q[i * 2 + 1] * size.height))
                        }
                    }
                }
                Box(
                    Modifier.fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures { pos ->
                                val nx = pos.x / size.width; val ny = pos.y / size.height
                                val t = ed.playheadMs
                                val hit = ed.project.layers.asReversed().firstOrNull { l ->
                                    l.isVisual && l.activeAt(t) && (quads[l.id]?.let { q -> pointInQuad(q, nx, ny) } == true)
                                }
                                ed.selectedId = hit?.id
                                if (hit != null) showAdd = false
                            }
                        }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zm, rot ->
                                val l = ed.selected ?: return@detectTransformGestures
                                val wpx = size.width.toFloat(); val hpx = size.height.toFloat()
                                val t = ed.playheadMs
                                if (l.isVisual) {
                                    ed.update(l.id) { c ->
                                        c.withProp(Prop.X, c.valueAt(Prop.X, t) + pan.x / (wpx / 2f), t)
                                            .withProp(Prop.Y, c.valueAt(Prop.Y, t) - pan.y / (hpx / 2f), t)
                                            .withProp(Prop.S, (c.valueAt(Prop.S, t) * zm).coerceIn(0.05f, 8f), t)
                                            .withProp(Prop.R, c.valueAt(Prop.R, t) + rot, t)
                                    }
                                } else if (l.type == LayerType.EFFECT && l.fx?.isSticker == true) {
                                    ed.update(l.id) { c ->
                                        val f = c.fx ?: return@update c
                                        c.copy(fx = f.copy(
                                            posX = (f.posX + pan.x / (wpx / 2f)).coerceIn(-1.3f, 1.3f),
                                            posY = (f.posY - pan.y / (hpx / 2f)).coerceIn(-1.3f, 1.3f),
                                            size = (f.size * zm).coerceIn(0.04f, 1.8f),
                                            rotation = f.rotation - rot * (PI.toFloat() / 180f)
                                        ))
                                    }
                                }
                            }
                        }
                )
                if (busy) Box(Modifier.align(Alignment.Center).clip(RoundedCornerShape(14.dp)).background(Color(0xCC000000)).padding(18.dp)) {
                    Text("Memuat media…", color = Color.White, fontSize = 12.sp)
                }
            }
            Column(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
                error?.let { Banner(it, Color(0xF04A1A26), { error = null }) }
                notice?.let { Banner(it, Color(0xF02A2A32), null) }
            }
        }

        // ---- transport
        Row(Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(C.Accent).clickable { ed.playing = false; ed.selectedId = null; showAdd = true; panel = Panel.NONE }, contentAlignment = Alignment.Center) {
                Icon24(Ic.Plus, tint = Color.White, size = 22.dp)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(formatTime(ed.playheadMs), color = C.TextHi, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("/ ${formatTime(proj.durationMs)}", color = C.TextLo, fontSize = 10.sp)
            }
            IconBtn(Ic.SkipStart, { ed.playing = false; ed.seek(0L) }, size = 36.dp, bg = Color.Transparent)
            Box(Modifier.size(44.dp).clip(CircleShape).background(C.Card).clickable { ed.playing = !ed.playing }, contentAlignment = Alignment.Center) {
                Icon24(if (ed.playing) Ic.Pause else Ic.Play, tint = Color.White, size = 24.dp)
            }
            IconBtn(Ic.SkipEnd, { ed.playing = false; ed.seek(proj.durationMs) }, size = 36.dp, bg = Color.Transparent)
            Spacer(Modifier.weight(1f))
            IconBtn(Ic.ZoomOut, { zoom = max(12f, zoom / 1.4f) }, size = 34.dp, bg = Color.Transparent)
            IconBtn(Ic.ZoomIn, { zoom = min(400f, zoom * 1.4f) }, size = 34.dp, bg = Color.Transparent)
        }

        // ---- timeline
        TimelineView(ed, zoom, Modifier.fillMaxWidth().height(168.dp))

        // ---- tray / panel
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)).background(C.Surface)) {
            if (panel == Panel.NONE) {
                Tray(
                    ed = ed, sel = sel, showAdd = showAdd,
                    onVideo = { videoPicker.launch(arrayOf("video/*")) },
                    onImage = { imagePicker.launch(arrayOf("image/*")) },
                    onAudio = { audioPicker.launch(arrayOf("audio/*")) },
                    onText = { addText() },
                    onFx = { panel = Panel.FX_LIB },
                    onProject = { showProject = true },
                    onPanel = { panel = it },
                    onSplit = { id -> if (!ed.split(id)) notice = "Geser playhead ke bagian tengah layer dulu" },
                    onAddMode = { ed.selectedId = null; showAdd = true }
                )
            } else {
                val h = if (panel == Panel.FX_LIB) 330.dp else 250.dp
                Column(Modifier.fillMaxWidth().height(h)) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when (panel) { Panel.TRANSFORM -> "Transformasi"; Panel.FX_LIB -> "Efek, filter & stiker"; Panel.FX_PROPS -> "Atur efek"; Panel.AUDIO -> "Audio"; else -> "Teks" },
                            color = C.TextHi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)
                        )
                        IconBtn(Ic.Check, { panel = Panel.NONE }, size = 34.dp, tint = Color.White, bg = C.Accent)
                    }
                    val s2 = ed.selected
                    when {
                        panel == Panel.FX_LIB -> LibraryPanel(userPresets, { userPresets = it }, { addFx(it) }, { notice = it }, Modifier.weight(1f))
                        s2 == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Pilih layer dulu", color = C.TextLo, fontSize = 12.sp) }
                        panel == Panel.TRANSFORM && s2.isVisual -> TransformPanel(ed, s2)
                        panel == Panel.FX_PROPS && s2.type == LayerType.EFFECT -> FxPropsPanel(ed, s2)
                        panel == Panel.AUDIO -> AudioPanel(ed, s2)
                        panel == Panel.TEXT && s2.type == LayerType.TEXT -> TextPanel(ed, s2)
                        else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Pengaturan ini tidak tersedia untuk layer terpilih", color = C.TextLo, fontSize = 12.sp) }
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------ dialog
    if (showProject) ProjectDialog(proj, onDismiss = { showProject = false }, onApply = { name, bg, fps -> ed.edit { it.copy(name = name, bg = bg, fps = fps) }; showProject = false })

    if (showExport) {
        val (ow, oh) = VideoExporter.targetSize(proj, exportShort)
        AlertDialog(
            onDismissRequest = { showExport = false },
            containerColor = C.Card, titleContentColor = C.TextHi, textContentColor = C.TextLo,
            title = { Text("Ekspor video", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    Text("Resolusi", fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(480 to "480p", 720 to "720p", 1080 to "1080p", 1440 to "2K").forEach { (v, n) -> Pill(n, exportShort == v, { exportShort = v }) }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Frame rate", fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(24, 30, 60).forEach { v -> Pill("$v fps", exportFps == v, { exportFps = v }) }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Hasil: ${ow}×${oh}, MP4 (H.264 + AAC), durasi ${formatTime(proj.durationMs)}", fontSize = 12.sp, color = C.TextHi)
                    Text("Ekspor memproses frame demi frame, jadi video panjang butuh waktu. Biarkan layar tetap menyala.", fontSize = 11.sp)
                }
            },
            confirmButton = { TextButton(onClick = { requestExport() }) { Text("Mulai ekspor", color = C.Accent) } },
            dismissButton = { TextButton(onClick = { showExport = false }) { Text("Batal", color = C.TextLo) } }
        )
    }
    if (exportJob != null) {
        AlertDialog(
            onDismissRequest = {}, containerColor = C.Card, titleContentColor = C.TextHi, textContentColor = C.TextLo,
            title = { Text("Mengekspor…", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    LinearProgressIndicator(progress = { exportProgress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(), color = C.Accent, trackColor = C.CardHi)
                    Spacer(Modifier.height(10.dp))
                    Text("${(exportProgress * 100).toInt()}% · $exportLabel", fontSize = 12.sp)
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { exportJob?.cancel(); notice = "Ekspor dibatalkan" }) { Text("Batalkan", color = C.Danger) } }
        )
    }
    exportDone?.let { uri ->
        AlertDialog(
            onDismissRequest = { exportDone = null }, containerColor = C.Card, titleContentColor = C.TextHi, textContentColor = C.TextLo,
            title = { Text("Video tersimpan", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
            text = { Text("Tersimpan di Galeri › Movies › JaydenMotionStudio", fontSize = 13.sp) },
            confirmButton = { TextButton(onClick = { Exporter.shareVideo(ctx, uri); exportDone = null }) { Text("Bagikan", color = C.Accent) } },
            dismissButton = { TextButton(onClick = { exportDone = null }) { Text("Tutup", color = C.TextLo) } }
        )
    }
    exportError?.let { msg ->
        AlertDialog(
            onDismissRequest = { exportError = null }, containerColor = C.Card, titleContentColor = C.TextHi, textContentColor = C.TextLo,
            title = { Text("Ekspor gagal", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
            text = { Text(msg, fontSize = 13.sp) },
            confirmButton = { TextButton(onClick = { exportError = null }) { Text("OK", color = C.Accent) } }
        )
    }
}

private fun pointInQuad(q: FloatArray, x: Float, y: Float): Boolean {
    var pos = false; var neg = false
    for (i in 0..3) {
        val j = (i + 1) % 4
        val cross = (q[j * 2] - q[i * 2]) * (y - q[i * 2 + 1]) - (q[j * 2 + 1] - q[i * 2 + 1]) * (x - q[i * 2])
        if (cross > 0f) pos = true else if (cross < 0f) neg = true
    }
    return !(pos && neg)
}

// ====================================================================== tray alat bawah
@Composable
private fun Tray(
    ed: ProjectEditor, sel: Layer?, showAdd: Boolean,
    onVideo: () -> Unit, onImage: () -> Unit, onAudio: () -> Unit, onText: () -> Unit, onFx: () -> Unit, onProject: () -> Unit,
    onPanel: (Panel) -> Unit, onSplit: (Long) -> Unit, onAddMode: () -> Unit
) {
    LazyRow(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        if (sel == null || showAdd) {
            item { ToolButton(Ic.Video, "Video", onVideo) }
            item { ToolButton(Ic.Image, "Foto", onImage) }
            item { ToolButton(Ic.Music, "Audio", onAudio) }
            item { ToolButton(Ic.Text, "Teks", onText) }
            item { ToolButton(Ic.Spark, "Efek", onFx) }
            item { ToolButton(Ic.Palette, "Proyek", onProject) }
        } else {
            val l = sel
            item { ToolButton(Ic.Plus, "Tambah", onAddMode) }
            if (l.isVisual) item { ToolButton(Ic.Move, "Transform", { onPanel(Panel.TRANSFORM) }) }
            if (l.type == LayerType.TEXT) item { ToolButton(Ic.Text, "Teks", { onPanel(Panel.TEXT) }) }
            if (l.type == LayerType.VIDEO || l.type == LayerType.AUDIO) item { ToolButton(Ic.Volume, "Volume", { onPanel(Panel.AUDIO) }) }
            if (l.type == LayerType.EFFECT) item { ToolButton(Ic.Spark, "Atur", { onPanel(Panel.FX_PROPS) }) }
            if (l.type != LayerType.AUDIO) item { ToolButton(Ic.Spark, "Efek", onFx) }
            item { ToolButton(Ic.Scissors, "Belah", { onSplit(l.id) }) }
            item { ToolButton(Ic.Copy, "Salin", { ed.duplicate(l.id) }) }
            item { ToolButton(Ic.Up, "Naik", { ed.moveZ(l.id, +1) }) }
            item { ToolButton(Ic.Down, "Turun", { ed.moveZ(l.id, -1) }) }
            item { ToolButton(if (l.hidden) Ic.Hidden else Ic.Eye, if (l.hidden) "Tampilkan" else "Sembunyi", { ed.update(l.id) { it.copy(hidden = !it.hidden) } }) }
            item { ToolButton(Ic.Trash, "Hapus", { ed.remove(l.id) }, tint = C.Danger) }
        }
    }
}

// ====================================================================== panel properti
@Composable
private fun PropLine(ed: ProjectEditor, l: Layer, label: String, prop: String, range: ClosedFloatingPointRange<Float>, fmt: (Float) -> String) {
    val t = ed.playheadMs
    val v = l.valueAt(prop, t)
    PropRow(label, v, range, fmt(v), { ed.setProp(l.id, prop, it) }, l.hasKeys(prop), l.hasKeyAt(prop, t), { ed.toggleKey(l.id, prop) })
}

@Composable
private fun TransformPanel(ed: ProjectEditor, l: Layer) {
    val t = ed.playheadMs
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        PropLine(ed, l, "Posisi X", Prop.X, -1.5f..1.5f) { "${(it * 100).toInt()}" }
        PropLine(ed, l, "Posisi Y", Prop.Y, -1.5f..1.5f) { "${(it * 100).toInt()}" }
        PropLine(ed, l, "Skala", Prop.S, 0.05f..4f) { String.format("%.2fx", it) }
        PropLine(ed, l, "Putar", Prop.R, -180f..180f) { "${it.toInt()}°" }
        PropLine(ed, l, "Opasitas", Prop.O, 0f..1f) { "${(it * 100).toInt()}%" }
        Text("Ketuk ◇ untuk menambah keyframe di posisi playhead. Setelah ada keyframe, geser slider atau objek di preview pada waktu berbeda untuk membuat animasi.", color = C.TextLo, fontSize = 10.sp, modifier = Modifier.padding(vertical = 4.dp))
        if (Prop.all.any { l.hasKeyAt(it, t) }) {
            SectionTitle("Kurva keyframe di playhead")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Ease.names.forEachIndexed { i, n -> item { Pill(n, false, { ed.update(l.id) { it.setEaseAt(t, i) } }) } }
            }
        }
        SectionTitle("Mode campur (blend)")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Blend.names.forEachIndexed { i, n -> item { Pill(n, l.blend == i, { ed.update(l.id) { it.copy(blend = i) } }) } }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun FxPropsPanel(ed: ProjectEditor, l: Layer) {
    val f = l.fx ?: return
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Text(f.name, color = C.TextHi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        val opacity = f.kind == StackItem.Kind.STICKER || f.kind == StackItem.Kind.FRAME || f.kind == StackItem.Kind.OVERLAY
        LabeledSlider(if (opacity) "Opasitas" else "Intensitas", f.intensity, { v -> ed.update(l.id) { it.copy(fx = it.fx?.copy(intensity = v)) } }, 0f..1f, "${(f.intensity * 100).toInt()}%")
        if (f.isSticker) {
            LabeledSlider("Ukuran", f.size, { v -> ed.update(l.id) { it.copy(fx = it.fx?.copy(size = v)) } }, 0.05f..1.5f, "${(f.size * 100).toInt()}%")
            LabeledSlider("Putar", f.rotation, { v -> ed.update(l.id) { it.copy(fx = it.fx?.copy(rotation = v)) } }, -PI.toFloat()..PI.toFloat(), "${(f.rotation * 180f / PI.toFloat()).toInt()}°")
            Text("Geser, cubit, dan putar stiker langsung di preview.", color = C.TextLo, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Text("Layer efek memengaruhi semua layer di bawahnya selama durasinya. Tarik tepi bilah di timeline untuk mengatur kapan efek aktif.", color = C.TextLo, fontSize = 10.sp, modifier = Modifier.padding(vertical = 6.dp))
    }
}

@Composable
private fun AudioPanel(ed: ProjectEditor, l: Layer) {
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        LabeledSlider("Volume", l.volume, { v -> ed.update(l.id) { it.copy(volume = v) } }, 0f..2f, "${(l.volume * 100).toInt()}%")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            Pill(if (l.muted) "Suara mati" else "Bisukan", l.muted, { ed.update(l.id) { it.copy(muted = !it.muted) } })
        }
        if (l.type == LayerType.VIDEO && !l.hasAudio) Text("Video ini tidak punya trek audio.", color = C.TextLo, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
        Text("Volume di atas 100% dicampur saat ekspor; preview dibatasi 100%.", color = C.TextLo, fontSize = 10.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun TextPanel(ed: ProjectEditor, l: Layer) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        BasicTextField(
            value = l.text, onValueChange = { v -> ed.update(l.id) { it.copy(text = v.take(300)) } },
            textStyle = TextStyle(color = C.TextHi, fontSize = 14.sp), cursorBrush = SolidColor(C.Accent),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.CardHi).padding(horizontal = 14.dp, vertical = 10.dp)
        )
        LabeledSlider("Ukuran", l.textSize, { v -> ed.update(l.id) { it.copy(textSize = v) } }, 0.02f..0.30f, "${(l.textSize * 100).toInt()}")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("Tebal", l.bold, { ed.update(l.id) { it.copy(bold = !it.bold) } })
            TEXT_COLORS.forEach { c -> ColorDot(Color(c), l.textColor == c, { ed.update(l.id) { it.copy(textColor = c) } }) }
        }
        Spacer(Modifier.height(8.dp))
        Text("Atur posisi, skala, dan putaran lewat Transform atau geser langsung di preview.", color = C.TextLo, fontSize = 10.sp)
    }
}

@Composable
private fun ProjectDialog(p: Project, onDismiss: () -> Unit, onApply: (String, Int, Int) -> Unit) {
    var name by remember { mutableStateOf(p.name) }
    var bg by remember { mutableStateOf(p.bg) }
    var fps by remember { mutableStateOf(p.fps) }
    val bgs = listOf(-16777216, -1, -14540254, -12303292, -48060, -16746753, -16724737, -26624)
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = C.Card, titleContentColor = C.TextHi, textContentColor = C.TextLo,
        title = { Text("Pengaturan proyek", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                BasicTextField(
                    value = name, onValueChange = { name = it.take(40) }, singleLine = true,
                    textStyle = TextStyle(color = C.TextHi, fontSize = 14.sp), cursorBrush = SolidColor(C.Accent),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.CardHi).padding(horizontal = 14.dp, vertical = 12.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text("Warna latar", fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { bgs.forEach { c -> ColorDot(Color(c), bg == c, { bg = c }, size = 26.dp) } }
                Spacer(Modifier.height(12.dp))
                Text("Frame rate", fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(24, 30, 60).forEach { v -> Pill("$v", fps == v, { fps = v }) } }
                Spacer(Modifier.height(8.dp))
                Text("Ukuran kanvas ${p.width}×${p.height} ditentukan saat proyek dibuat.", fontSize = 11.sp)
            }
        },
        confirmButton = { TextButton(onClick = { onApply(name.trim().ifBlank { "Proyek" }, bg, fps) }) { Text("Simpan", color = C.Accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = C.TextLo) } }
    )
}
