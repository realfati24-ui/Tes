package com.jayden.motionstudio.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Palet warna aplikasi. */
object C {
    val Bg = Color(0xFF07090F)
    val Surface = Color(0xFF0F1320)
    val Card = Color(0xFF171C2B)
    val CardHi = Color(0xFF222942)
    val Violet = Color(0xFF7B5CFF)
    val Cyan = Color(0xFF22D3EE)
    val Pink = Color(0xFFFF5FA2)
    val Gold = Color(0xFFFFC857)
    val TextHi = Color(0xFFF4F6FF)
    val TextLo = Color(0xFF9AA4BF)
    val Danger = Color(0xFFFF5A6E)
    val Line = Color(0x22FFFFFF)
}

val BrandBrush: Brush get() = Brush.horizontalGradient(listOf(C.Violet, C.Cyan))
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
