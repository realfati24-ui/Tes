package com.jayden.motionstudio.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jayden.motionstudio.CrashLogger
import com.jayden.motionstudio.effects.Library
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext


@Composable
fun HomeScreen(onPick: (ImageSource) -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.applicationContext
    val lib by produceState(Library.peek() ?: Library.EMPTY) {
        if (Library.peek() == null) value = withContext(Dispatchers.Default) { runCatching { Library.get(app) }.getOrDefault(Library.EMPTY) }
    }
    var crash by remember { mutableStateOf(CrashLogger.read(ctx)) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onPick(ImageSource(uri = uri))
    }
    // thumbnail untuk marquee: contoh merata dari seluruh preset
    val marquee: List<List<Int>> = remember(lib) {
        val pool = lib.all.filter { it.thumb != 0 && it.kind != com.jayden.motionstudio.engine.StackItem.Kind.STICKER }
        if (pool.isEmpty()) emptyList()
        else {
            val step = (pool.size / 54).coerceAtLeast(1)
            val picked = pool.filterIndexed { i, _ -> i % step == 0 }.take(54).map { it.thumb }
            picked.chunked(18)
        }
    }

    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val t = rememberInfiniteTransition(label = "bg")
    val drift by t.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse), label = "drift")

    Box(Modifier.fillMaxSize().background(C.Bg)) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Brush.radialGradient(listOf(Color(0x557B5CFF), Color.Transparent), Offset(size.width * (0.15f + 0.25f * drift), size.height * 0.12f), size.width * 0.7f),
                size.width * 0.7f, Offset(size.width * (0.15f + 0.25f * drift), size.height * 0.12f))
            drawCircle(Brush.radialGradient(listOf(Color(0x4422D3EE), Color.Transparent), Offset(size.width * (0.9f - 0.3f * drift), size.height * 0.55f), size.width * 0.8f),
                size.width * 0.8f, Offset(size.width * (0.9f - 0.3f * drift), size.height * 0.55f))
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 28.dp)) {
            // logo
            Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(BrandBrush), contentAlignment = Alignment.Center) { Icon24(Ic.Spark, tint = Color.White, size = 20.dp) }
                Spacer(Modifier.width(10.dp))
                Text("Jayden Motion Studio", color = C.TextHi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(18.dp))
            // marquee
            if (marquee.isNotEmpty()) {
                marquee.forEachIndexed { i, row ->
                    MarqueeRow(row, reverse = i % 2 == 1, speed = 0.9f + i * 0.35f, size = 78.dp)
                    Spacer(Modifier.height(8.dp))
                }
            } else Spacer(Modifier.height(78.dp * 3 + 16.dp))
            Spacer(Modifier.height(18.dp))
            AnimatedVisibility(shown, enter = fadeIn(tween(700)) + slideInVertically(tween(700)) { it / 8 }) {
            Column {
            Text(
                buildAnnotatedString {
                    append("Jadikan fotomu\n")
                    withStyle(SpanStyle(color = C.Cyan)) { append("sinematik") }
                    append(" dalam sekali ketuk")
                },
                color = C.TextHi, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 36.sp, modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Ribuan preset warna, glitch, neon, LUT, stiker dan bingkai. Diproses langsung oleh GPU, tanpa akun, tanpa internet.",
                color = C.TextLo, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(16.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val total = if (lib.total > 0) lib.total else 3000
                item { Stat("${(total / 100) * 100}+", "aset") }
                item { Stat("GPU", "real-time") }
                item { Stat("HD", "ekspor") }
                item { Stat("0", "login") }
            }
            Spacer(Modifier.height(22.dp))
            GradientButton("Pilih Foto dari Galeri", { picker.launch("image/*") }, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), icon = Ic.Image, height = 54.dp)
            }
            }
            Spacer(Modifier.height(26.dp))
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Feature("Real-time", "Lihat hasil saat menggeser slider", Modifier.weight(1f))
                Feature("Berlapis", "Susun hingga 12 efek, atur urutan", Modifier.weight(1f))
                Feature("Privat", "Foto tidak pernah meninggalkan HP", Modifier.weight(1f))
            }
            crash?.let { log ->
                Spacer(Modifier.height(22.dp))
                Column(Modifier.padding(horizontal = 20.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF3A1822)).padding(14.dp)) {
                    Text("Aplikasi sempat berhenti pada sesi sebelumnya", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(log.lineSequence().firstOrNull { it.startsWith("GPU:") } ?: "", color = Color(0xCCFFFFFF), fontSize = 11.sp)
                    Text(log.lineSequence().firstOrNull { it.contains("Exception") || it.contains("Error") } ?: "", color = Color(0xCCFFFFFF), fontSize = 11.sp, maxLines = 3)
                    Spacer(Modifier.height(8.dp))
                    Text("Sembunyikan", color = C.Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { CrashLogger.clear(ctx); crash = null })
                }
            }
        }
    }
}

@Composable
private fun MarqueeRow(thumbs: List<Int>, reverse: Boolean, speed: Float, size: Dp) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = thumbs.size * 400)
    LaunchedEffect(Unit) { while (true) { state.scrollBy(speed); delay(16) } }
    LazyRow(state = state, userScrollEnabled = false, reverseLayout = reverse, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(Int.MAX_VALUE) { i ->
            Image(painterResource(thumbs[i % thumbs.size]), null, Modifier.size(size).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
private fun Stat(big: String, small: String) {
    Row(Modifier.clip(RoundedCornerShape(50)).background(Color(0x14FFFFFF)).border(1.dp, C.Line, RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(big, color = C.TextHi, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(5.dp))
        Text(small, color = C.TextLo, fontSize = 12.sp)
    }
}

@Composable
private fun Feature(title: String, body: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Color(0x12FFFFFF)).border(1.dp, C.Line, RoundedCornerShape(16.dp)).padding(12.dp)) {
        Text(title, color = C.TextHi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(body, color = C.TextLo, fontSize = 11.sp, lineHeight = 15.sp)
    }
}
