package com.jayden.motionstudio.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jayden.motionstudio.CrashLogger
import com.jayden.motionstudio.effects.Library
import com.jayden.motionstudio.video.Project
import com.jayden.motionstudio.video.ProjectStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import kotlin.math.max
import kotlin.math.roundToInt

private data class Aspect(val label: String, val w: Float, val h: Float)
private val ASPECTS = listOf(Aspect("9:16", 9f, 16f), Aspect("16:9", 16f, 9f), Aspect("1:1", 1f, 1f), Aspect("4:5", 4f, 5f), Aspect("3:4", 3f, 4f), Aspect("21:9", 21f, 9f))

/** Beranda ala Alight Motion: daftar proyek + tombol proyek baru. */
@Composable
fun HomeScreen(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.applicationContext
    var projects by remember { mutableStateOf<List<Project>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var showNew by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Project?>(null) }
    var crash by remember { mutableStateOf(CrashLogger.read(ctx)) }

    LaunchedEffect(tick) { projects = withContext(Dispatchers.IO) { ProjectStore.list(app) }; loaded = true }
    LaunchedEffect(Unit) { withContext(Dispatchers.Default) { runCatching { Library.get(app) } } }   // siapkan pustaka efek lebih awal

    Column(Modifier.fillMaxSize().background(C.Bg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(BrandBrush), contentAlignment = Alignment.Center) { Icon24(Ic.Spark, tint = Color.White, size = 20.dp) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Jayden Motion Studio", color = C.TextHi, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("Editor video & motion", color = C.TextLo, fontSize = 11.sp)
            }
            Box(Modifier.size(44.dp).clip(CircleShape).background(C.Accent).clickable { showNew = true }, contentAlignment = Alignment.Center) {
                Icon24(Ic.Plus, tint = Color.White, size = 24.dp)
            }
        }

        crash?.let { log ->
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF3A1822)).padding(12.dp)) {
                Text("Aplikasi sempat berhenti pada sesi sebelumnya", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(log.lineSequence().firstOrNull { it.startsWith("GPU:") } ?: "", color = Color(0xCCFFFFFF), fontSize = 10.sp)
                Text(log.lineSequence().firstOrNull { it.contains("Exception") || it.contains("Error") } ?: "", color = Color(0xCCFFFFFF), fontSize = 10.sp, maxLines = 3)
                Text("Sembunyikan", color = C.Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp).clickable { CrashLogger.clear(ctx); crash = null })
            }
        }

        Text("Proyek", color = C.TextHi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 8.dp))

        if (loaded && projects.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(Modifier.size(84.dp).clip(CircleShape).background(C.Card), contentAlignment = Alignment.Center) { Icon24(Ic.Video, tint = C.TextLo, size = 38.dp) }
                Spacer(Modifier.height(16.dp))
                Text("Belum ada proyek", color = C.TextHi, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("Buat proyek baru lalu tambahkan video, foto, audio, teks, dan efek di timeline.", color = C.TextLo, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
                GradientButton("Proyek Baru", { showNew = true }, icon = Ic.Plus, height = 50.dp)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2), modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(span = { GridItemSpan(1) }) { NewCard { showNew = true } }
                items(projects, key = { it.id }) { p -> ProjectCard(p, tick, onTap = { onOpen(p.id) }, onLong = { deleteTarget = p }) }
            }
        }
    }

    if (showNew) NewProjectDialog(onDismiss = { showNew = false }, onCreate = { p ->
        showNew = false
        ProjectStore.save(app, p)
        onOpen(p.id)
    })
    deleteTarget?.let { t ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null }, containerColor = C.Card, titleContentColor = C.TextHi, textContentColor = C.TextLo,
            title = { Text("Hapus proyek?", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
            text = { Text("\"${t.name}\" akan dihapus dari perangkat. File video/foto aslinya tidak ikut terhapus.", fontSize = 13.sp) },
            confirmButton = { TextButton(onClick = { ProjectStore.delete(app, t.id); deleteTarget = null; tick++ }) { Text("Hapus", color = C.Danger) } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Batal", color = C.TextLo) } }
        )
    }
}

@Composable
private fun NewCard(onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(14.dp)).background(C.Card)
                .border(1.5.dp, C.Accent, RoundedCornerShape(14.dp)).clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon24(Ic.Plus, tint = C.Accent, size = 30.dp)
                Text("Proyek baru", color = C.Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun ProjectCard(p: Project, tick: Int, onTap: () -> Unit, onLong: () -> Unit) {
    val ctx = LocalContext.current
    val thumb by produceState<ImageBitmap?>(null, p.id, p.updated, tick) {
        value = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(ProjectStore.thumbFile(ctx, p.id).absolutePath)?.asImageBitmap() }.getOrNull()
        }
    }
    Column(Modifier.fillMaxWidth().pointerInput(p.id) { detectTapGestures(onTap = { onTap() }, onLongPress = { onLong() }) }) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(14.dp)).background(C.Card), contentAlignment = Alignment.Center) {
            val t = thumb
            if (t != null) Image(t, p.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            else Icon24(Ic.Video, tint = C.TextLo, size = 30.dp)
            Box(Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xAA000000)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                Text(formatTime(p.durationMs).dropLast(3), color = Color.White, fontSize = 10.sp)
            }
        }
        Text(p.name, color = C.TextHi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
        Text("${p.width}×${p.height} · ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(p.updated))}", color = C.TextLo, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun NewProjectDialog(onDismiss: () -> Unit, onCreate: (Project) -> Unit) {
    var name by remember { mutableStateOf("Proyek ${DateFormat.getDateInstance(DateFormat.SHORT).format(Date())}") }
    var aspect by remember { mutableIntStateOf(0) }
    var short by remember { mutableIntStateOf(1080) }
    var fps by remember { mutableIntStateOf(30) }
    val a = ASPECTS[aspect]
    val k = short / minOf(a.w, a.h)
    val w = max(16, (a.w * k).roundToInt() and 1.inv())
    val h = max(16, (a.h * k).roundToInt() and 1.inv())
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = C.Card, titleContentColor = C.TextHi, textContentColor = C.TextLo,
        title = { Text("Proyek baru", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                BasicTextField(
                    value = name, onValueChange = { name = it.take(40) }, singleLine = true,
                    textStyle = TextStyle(color = C.TextHi, fontSize = 14.sp), cursorBrush = SolidColor(C.Accent),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.CardHi).padding(horizontal = 14.dp, vertical = 12.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text("Rasio", fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { ASPECTS.forEachIndexed { i, x -> item { Pill(x.label, aspect == i, { aspect = i }) } } }
                Spacer(Modifier.height(10.dp))
                Text("Resolusi", fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(720, 1080).forEach { v -> Pill("${v}p", short == v, { short = v }) } }
                Spacer(Modifier.height(10.dp))
                Text("Frame rate", fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(24, 30, 60).forEach { v -> Pill("$v fps", fps == v, { fps = v }) } }
                Spacer(Modifier.height(10.dp))
                Text("Kanvas ${w}×${h}", color = C.TextHi, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(Project(ProjectStore.newId(), name.trim().ifBlank { "Proyek" }, w, h, fps, updated = System.currentTimeMillis())) }) { Text("Buat", color = C.Accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = C.TextLo) } }
    )
}
