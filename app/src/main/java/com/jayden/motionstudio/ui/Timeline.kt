package com.jayden.motionstudio.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jayden.motionstudio.video.Layer
import com.jayden.motionstudio.video.LayerType
import com.jayden.motionstudio.video.ProjectEditor
import com.jayden.motionstudio.video.Thumbs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

fun layerColor(t: LayerType): Color = when (t) {
    LayerType.VIDEO -> Color(0xFF2F6FED)
    LayerType.IMAGE -> Color(0xFF12A594)
    LayerType.AUDIO -> Color(0xFF7C4DFF)
    LayerType.TEXT -> Color(0xFFF59E0B)
    LayerType.EFFECT -> Color(0xFFE5365F)
}

private val STEPS = longArrayOf(100, 200, 500, 1000, 2000, 5000, 10000, 15000, 30000, 60000, 120000, 300000)

/**
 * Timeline ala Alight Motion: playhead tetap di tengah, timeline digeser di bawahnya.
 * Ketuk bilah = pilih, geser bilah = pindah waktu, tarik tepi bilah terpilih = trim.
 */
@Composable
fun TimelineView(ed: ProjectEditor, dpPerSec: Float, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val pxPerMs = with(density) { dpPerSec.dp.toPx() } / 1000f
    val scroll = rememberScrollState()
    val vScroll = rememberScrollState()
    val project = ed.project
    val rows = project.layers.asReversed()

    BoxWithConstraints(modifier.background(C.Bg)) {
        val viewW = constraints.maxWidth
        val half = viewW / 2
        val contentPx = (project.durationMs * pxPerMs).roundToInt() + viewW
        val contentDp = with(density) { contentPx.coerceAtMost(250_000).toDp() }

        LaunchedEffect(ed.playheadMs, pxPerMs) {
            if (!scroll.isScrollInProgress) {
                val target = (ed.playheadMs * pxPerMs).roundToInt()
                if (abs(scroll.value - target) > 1) scroll.scrollTo(target)
            }
        }
        LaunchedEffect(scroll, pxPerMs) {
            snapshotFlow { scroll.value }.collect { v ->
                if (scroll.isScrollInProgress && !ed.playing) ed.seek((v / pxPerMs).toLong())
            }
        }

        Box(Modifier.fillMaxSize().horizontalScroll(scroll)) {
            Column(Modifier.width(contentDp).fillMaxHeight()) {
                Ruler(project.durationMs, pxPerMs, half)
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(vScroll)) {
                    if (rows.isEmpty()) {
                        Text("Ketuk + untuk menambah video, foto, audio, teks atau efek", color = C.TextLo, fontSize = 12.sp,
                            modifier = Modifier.padding(start = with(density) { half.toDp() } + 12.dp, top = 16.dp))
                    }
                    rows.forEach { l -> LayerRow(l, ed, pxPerMs, half, l.id == ed.selectedId) }
                    Box(Modifier.height(24.dp))
                }
            }
        }
        // playhead tetap di tengah
        Box(Modifier.align(Alignment.TopCenter).width(2.dp).fillMaxHeight().background(Color.White))
        Box(Modifier.align(Alignment.TopCenter).width(12.dp).height(8.dp).clip(RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp)).background(C.Accent))
    }
}

@Composable
private fun Ruler(durMs: Long, pxPerMs: Float, half: Int) {
    val density = LocalDensity.current
    val paint = remember { android.graphics.Paint().apply { color = 0xFF8A8A92.toInt(); isAntiAlias = true } }
    Canvas(Modifier.fillMaxWidth().height(24.dp).background(C.Surface)) {
        paint.textSize = 10.sp.toPx()
        val minGap = 64.dp.toPx()
        var step = STEPS.last()
        for (s in STEPS) if (s * pxPerMs >= minGap) { step = s; break }
        var t = 0L
        while (t <= durMs + step) {
            val x = half + t * pxPerMs
            drawLine(Color(0x66FFFFFF), Offset(x, size.height - 7.dp.toPx()), Offset(x, size.height), 1f)
            drawIntoCanvas { it.nativeCanvas.drawText(formatTime(t).dropLast(if (step >= 1000) 3 else 0), x + 3.dp.toPx(), 13.dp.toPx(), paint) }
            // tanda kecil di antara label
            val sub = step / 2
            if (sub >= 50) drawLine(Color(0x33FFFFFF), Offset(x + sub * pxPerMs, size.height - 4.dp.toPx()), Offset(x + sub * pxPerMs, size.height), 1f)
            t += step
        }
    }
}

@Composable
private fun LayerRow(l: Layer, ed: ProjectEditor, pxPerMs: Float, half: Int, selected: Boolean) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val barPx = (l.durMs * pxPerMs).coerceAtLeast(24f)
    val barDp = with(density) { barPx.toDp() }
    val startPx = (half + l.startMs * pxPerMs).roundToInt()
    val col = layerColor(l.type)

    Box(Modifier.fillMaxWidth().height(42.dp)) {
        Box(
            Modifier.offset { IntOffset(startPx, 0) }.align(Alignment.CenterStart)
                .width(barDp).height(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (selected) col else col.copy(alpha = 0.62f))
                .then(if (selected) Modifier.border(2.dp, Color.White, RoundedCornerShape(8.dp)) else Modifier)
                .alpha(if (l.hidden) 0.35f else 1f)
                .pointerInput(l.id) { detectTapGestures(onTap = { ed.selectedId = l.id }) }
                .pointerInput(l.id, pxPerMs) {
                    detectDragGestures(onDragStart = { ed.selectedId = l.id }) { change, drag ->
                        change.consume()
                        val d = (drag.x / pxPerMs).toLong()
                        if (d != 0L) ed.update(l.id) { it.copy(startMs = (it.startMs + d).coerceAtLeast(0L)) }
                    }
                }
        ) {
            if (l.type == LayerType.VIDEO || l.type == LayerType.IMAGE) {
                val thumbs by produceState<List<Bitmap>>(emptyList(), l.uri) {
                    value = withContext(Dispatchers.IO) { Thumbs.get(ctx, l) }
                }
                if (thumbs.isNotEmpty()) {
                    val images = remember(thumbs) { thumbs.map { it.asImageBitmap() } }
                    val tileDp = 58.dp
                    val tileCount = ceil(barDp.value / tileDp.value).toInt().coerceIn(1, 80)
                    Row(Modifier.fillMaxSize().alpha(0.85f)) {
                        for (i in 0 until tileCount) {
                            val idx = if (l.type == LayerType.IMAGE) 0 else {
                                val srcMs = l.trimInMs + ((i + 0.5f) * (l.durMs.toFloat() / tileCount)).toLong()
                                ((srcMs.toFloat() / l.srcDurMs.coerceAtLeast(1L)) * images.size).toInt().coerceIn(0, images.size - 1)
                            }
                            Image(images[idx], null, Modifier.fillMaxHeight().width(tileDp), contentScale = ContentScale.Crop)
                        }
                    }
                }
            }
            // keyframe di bilah layer terpilih
            if (selected && l.kf.isNotEmpty()) {
                val times = l.kf.values.flatten().map { it.t }.distinct()
                Canvas(Modifier.fillMaxSize()) {
                    times.forEach { t ->
                        val cx = t * pxPerMs; val cy = size.height - 7.dp.toPx(); val r = 4.5.dp.toPx()
                        val p = Path().apply { moveTo(cx, cy - r); lineTo(cx + r, cy); lineTo(cx, cy + r); lineTo(cx - r, cy); close() }
                        drawPath(p, Color.White)
                    }
                }
            }
            Row(Modifier.align(Alignment.TopStart).padding(start = 8.dp, top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                val ic = when (l.type) { LayerType.VIDEO -> Ic.Video; LayerType.IMAGE -> Ic.Image; LayerType.AUDIO -> Ic.Music; LayerType.TEXT -> Ic.Text; LayerType.EFFECT -> Ic.Spark }
                Icon24(ic, tint = Color.White, size = 12.dp)
                Text(" " + (if (l.type == LayerType.TEXT) l.text.replace("\n", " ") else l.name), color = Color.White, fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (l.muted && (l.type == LayerType.AUDIO || l.type == LayerType.VIDEO)) Text("  mute", color = Color(0xFFFFD1D9), fontSize = 9.sp)
            }
            if (selected) {
                // handle trim kiri
                Box(
                    Modifier.align(Alignment.CenterStart).width(16.dp).fillMaxHeight().background(Color.White.copy(alpha = 0.9f), RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp))
                        .pointerInput(l.id, pxPerMs) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                val d0 = (drag.x / pxPerMs).toLong()
                                ed.update(l.id) { cur ->
                                    val media = cur.type == LayerType.VIDEO || cur.type == LayerType.AUDIO
                                    var d = d0
                                    if (cur.startMs + d < 0L) d = -cur.startMs
                                    if (media && cur.trimInMs + d < 0L) d = -cur.trimInMs
                                    if (cur.durMs - d < 200L) d = cur.durMs - 200L
                                    cur.copy(startMs = cur.startMs + d, durMs = cur.durMs - d, trimInMs = if (media) cur.trimInMs + d else cur.trimInMs)
                                }
                            }
                        }
                ) { Box(Modifier.align(Alignment.Center).width(2.dp).height(14.dp).background(Color(0xFF444444))) }
                // handle trim kanan
                Box(
                    Modifier.align(Alignment.CenterEnd).width(16.dp).fillMaxHeight().background(Color.White.copy(alpha = 0.9f), RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
                        .pointerInput(l.id, pxPerMs) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                val d = (drag.x / pxPerMs).toLong()
                                ed.update(l.id) { cur -> cur.copy(durMs = (cur.durMs + d).coerceIn(200L, cur.maxDurMs.coerceAtLeast(200L))) }
                            }
                        }
                ) { Box(Modifier.align(Alignment.Center).width(2.dp).height(14.dp).background(Color(0xFF444444))) }
            }
        }
    }
}
