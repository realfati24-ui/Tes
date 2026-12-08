package com.jayden.motionstudio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Tombol di tray bawah: ikon + label kecil, seperti toolbar Alight Motion. */
@Composable
fun ToolButton(ic: Ic, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, selected: Boolean = false, enabled: Boolean = true, tint: Color = C.TextHi) {
    Column(
        modifier.width(64.dp).clip(RoundedCornerShape(12.dp))
            .background(if (selected) C.CardHi else Color.Transparent)
            .alpha(if (enabled) 1f else 0.35f)
            .clickable(enabled = enabled, onClick = onClick).padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon24(ic, tint = if (selected) C.Accent else tint, size = 22.dp)
        Spacer(Modifier.height(3.dp))
        Text(label, color = if (selected) C.Accent else C.TextLo, fontSize = 10.sp, maxLines = 1, textAlign = TextAlign.Center)
    }
}

/** Baris slider properti dengan tombol keyframe (belah ketupat) di kanan. */
@Composable
fun PropRow(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>, valueText: String,
    onChange: (Float) -> Unit, hasKeys: Boolean, keyHere: Boolean, onKey: (() -> Unit)?, modifier: Modifier = Modifier
) {
    Row(modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = C.TextLo, fontSize = 11.sp, modifier = Modifier.width(64.dp))
        Slider(
            value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = C.Accent, inactiveTrackColor = C.CardHi)
        )
        Text(valueText, color = C.TextHi, fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
        if (onKey != null) {
            Box(
                Modifier.padding(start = 4.dp).size(30.dp).clip(CircleShape).clickable(onClick = onKey),
                contentAlignment = Alignment.Center
            ) {
                Icon24(Ic.Diamond, tint = if (keyHere) C.Accent else if (hasKeys) Color(0xFFFFC857) else C.TextLo, size = 16.dp)
            }
        } else Spacer(Modifier.width(34.dp))
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, color = C.TextLo, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = modifier.padding(top = 6.dp, bottom = 2.dp))
}

@Composable
fun ColorDot(color: Color, selected: Boolean, onClick: () -> Unit, size: Dp = 28.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(color)
            .then(if (selected) Modifier.background(Color.Transparent) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { if (selected) Icon24(Ic.Check, tint = if (color.red + color.green + color.blue > 1.8f) Color.Black else Color.White, size = 16.dp) }
}

fun formatTime(ms: Long): String {
    val t = ms.coerceAtLeast(0L)
    val m = t / 60000L; val s = (t / 1000L) % 60L; val c = (t % 1000L) / 10L
    return String.format("%d:%02d.%02d", m, s, c)
}
