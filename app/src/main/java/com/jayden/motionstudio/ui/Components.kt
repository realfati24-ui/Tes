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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jayden.motionstudio.effects.LibItem
import com.jayden.motionstudio.engine.StackItem

/** Tombol utama dengan gradasi merek. */
@Composable
fun GradientButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: Ic? = null, enabled: Boolean = true, height: Dp = 48.dp) {
    Row(
        modifier.height(height).clip(RoundedCornerShape(height / 2))
            .background(if (enabled) BrandBrush else androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(C.CardHi, C.CardHi)))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) { Icon24(icon, tint = Color.White, size = 18.dp); androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp)) }
        Text(text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Tombol sekunder berbingkai. */
@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: Ic? = null, height: Dp = 48.dp) {
    Row(
        modifier.height(height).clip(RoundedCornerShape(height / 2)).border(1.dp, C.Line, RoundedCornerShape(height / 2))
            .background(Color(0x14FFFFFF)).clickable(onClick = onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) { Icon24(icon, tint = C.TextHi, size = 18.dp); androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp)) }
        Text(text, color = C.TextHi, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** Tombol ikon bulat. */
@Composable
fun IconBtn(ic: Ic, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, tint: Color = C.TextHi, size: Dp = 40.dp, bg: Color = Color(0x16FFFFFF)) {
    Box(
        modifier.size(size).clip(CircleShape).background(bg).alpha(if (enabled) 1f else 0.35f).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon24(ic, tint = tint, size = size * 0.5f) }
}

/** Tombol ikon yang aktif selama ditekan-tahan (dipakai untuk bandingkan dengan gambar asli). */
@Composable
fun HoldIconBtn(ic: Ic, onHold: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, size: Dp = 40.dp) {
    Box(
        modifier.size(size).clip(CircleShape).background(Color(0x16FFFFFF)).alpha(if (enabled) 1f else 0.35f)
            .pointerInput(enabled) {
                if (enabled) detectTapGestures(onPress = { onHold(true); tryAwaitRelease(); onHold(false) })
            },
        contentAlignment = Alignment.Center
    ) { Icon24(ic, tint = C.TextHi, size = size * 0.5f) }
}

@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(50)).background(if (selected) C.Violet else C.Card)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (selected) Color.White else C.TextLo, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
    }
}

@Composable
fun StackChip(item: StackItem, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50))
            .background(if (selected) C.Violet else C.Card)
            .border(1.dp, if (selected) Color(0x55FFFFFF) else C.Line, RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp).alpha(if (item.enabled) 1f else 0.5f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(item.name, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 2.dp))
        if (!item.enabled) Text(" • mati", color = C.TextLo, fontSize = 10.sp)
    }
}

/** Kartu item pustaka. Ketuk = tambah, tekan lama = favorit. */
@Composable
fun LibCard(item: LibItem, favorite: Boolean, onTap: () -> Unit, onLong: () -> Unit, modifier: Modifier = Modifier, inStack: Boolean = false) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(if (inStack) C.CardHi else C.Card)
            .then(if (inStack) Modifier.border(1.5.dp, C.Violet, RoundedCornerShape(14.dp)) else Modifier)
            .pointerInput(item.key) { detectTapGestures(onTap = { onTap() }, onLongPress = { onLong() }) }
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp)).background(C.Surface)) {
            if (item.thumb != 0) {
                val fit = item.kind == StackItem.Kind.STICKER
                Image(
                    painterResource(item.thumb), item.name,
                    Modifier.fillMaxSize().padding(if (fit) 6.dp else 0.dp),
                    contentScale = if (fit) ContentScale.Fit else ContentScale.Crop
                )
            } else {   // preset impor: gambar dari file bila sudah dibuat, kalau belum kotak gradasi
                val path = item.thumbPath
                val bmp by produceState<ImageBitmap?>(null, path) {
                    value = if (path == null) null else withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull() }
                }
                val b = bmp
                if (b != null) Image(b, item.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Box(Modifier.fillMaxSize().background(BrandBrush), contentAlignment = Alignment.Center) { Icon24(Ic.Spark, tint = Color.White, size = 22.dp) }
            }
            if (favorite) Box(Modifier.align(Alignment.TopEnd).padding(4.dp)) { Icon24(Ic.Star, tint = C.Gold, size = 14.dp) }
        }
        Text(item.name, color = C.TextHi, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 1.dp))
    }
}

/** Slider bergaya merek dengan label di kiri. */
@Composable
fun LabeledSlider(label: String, value: Float, onChange: (Float) -> Unit, range: ClosedFloatingPointRange<Float>, valueText: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = C.TextLo, fontSize = 11.sp, modifier = Modifier.size(width = 58.dp, height = 20.dp))
        Slider(
            value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = C.Violet, inactiveTrackColor = C.CardHi)
        )
        Text(valueText, color = C.TextHi, fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.size(width = 40.dp, height = 20.dp))
    }
}

@Composable
fun Banner(text: String, color: Color, onClose: (() -> Unit)?, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(color).padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = Color.White, fontSize = 12.sp, maxLines = 4, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) Text(action, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onAction).padding(horizontal = 10.dp, vertical = 6.dp))
        if (onClose != null) Text("Tutup", color = Color(0xCCFFFFFF), fontSize = 12.sp,
            modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClose).padding(horizontal = 10.dp, vertical = 6.dp))
    }
}
