package com.jayden.motionstudio.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Palet warna aplikasi. */
object C {
    // Palet ala Alight Motion: abu-abu netral gelap + aksen merah muda (nama lama dipertahankan agar kode lain tetap jalan)
    val Bg = Color(0xFF0C0C0E)
    val Surface = Color(0xFF17171A)
    val Card = Color(0xFF212125)
    val CardHi = Color(0xFF2C2C32)
    val Accent = Color(0xFFFF2D6F)
    val Violet = Accent
    val Cyan = Color(0xFFFF6B96)
    val Pink = Color(0xFFFF5FA2)
    val Gold = Color(0xFFFFC857)
    val TextHi = Color(0xFFF4F6FF)
    val TextLo = Color(0xFF9AA4BF)
    val Danger = Color(0xFFFF5A6E)
    val Line = Color(0x22FFFFFF)
}

val BrandBrush: Brush get() = Brush.horizontalGradient(listOf(C.Accent, Color(0xFFFF5A5F)))
val WarmBrush: Brush get() = Brush.horizontalGradient(listOf(C.Pink, C.Gold))

@Composable
fun JaydenTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.Violet, secondary = C.Cyan, background = C.Bg, surface = C.Surface,
            onPrimary = Color.White, onBackground = C.TextHi, onSurface = C.TextHi, onSurfaceVariant = C.TextLo
        )
    ) { content() }
}
