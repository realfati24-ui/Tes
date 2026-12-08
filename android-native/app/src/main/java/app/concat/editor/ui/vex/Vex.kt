// SPDX-License-Identifier: AGPL-3.0-or-later

package app.concat.editor.ui.vex

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.concat.editor.R
import app.concat.editor.ui.theme.VexColors
import app.concat.editor.ui.theme.VexType
import app.concat.editor.ui.theme.VexBackdrop
import app.concat.editor.ui.theme.VexRedButton
import kotlinx.coroutines.delay

private val Ink = Color(0xFF050505)

/** Where the app was found, kept once on the phone. */
object VexPrefs {
    private const val FILE = "vexmotion"
    private const val SOURCE = "found_from"

    fun source(context: Context): String? =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(SOURCE, null)

    fun saveSource(context: Context, value: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(SOURCE, value).apply()
    }
}

/** The logo with a soft red bloom behind it. */
@Composable
fun VexLogo(size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier, glow: Boolean = true) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        if (glow) {
            Box(
                Modifier.size(size * 1.9f).background(
                    Brush.radialGradient(listOf(VexColors.glow, Color.Transparent)),
                    CircleShape,
                ),
            )
        }
        Image(
            painter = painterResource(R.drawable.vex_logo),
            contentDescription = "VEXMOTION",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(size).clip(RoundedCornerShape(size * 0.22f)),
        )
    }
}

/**
 * The opening: the logo blooms in on black, then the screen splits open
 * like a shutter (top half up, bottom half down) onto the app.
 */
@Composable
fun VexSplash(onDone: () -> Unit) {
    val bloom = remember { Animatable(0f) }
    val shutter = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        bloom.animateTo(1f, tween(750, easing = FastOutSlowInEasing))
        delay(450)
        shutter.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        onDone()
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val half = maxHeight / 2
        Box(
            Modifier.fillMaxWidth().height(half).align(Alignment.TopCenter)
                .offset(y = -half * shutter.value).background(Ink),
        )
        Box(
            Modifier.fillMaxWidth().height(half).align(Alignment.BottomCenter)
                .offset(y = half * shutter.value).background(Ink),
        )
        // A thin red seam where the two halves meet.
        Box(
            Modifier.fillMaxWidth().height(2.dp).align(Alignment.Center)
                .alpha((1f - shutter.value) * bloom.value)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, VexColors.accent, Color.Transparent))),
        )
        Column(
            Modifier.align(Alignment.Center).alpha(1f - shutter.value),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            VexLogo(120.dp, Modifier.scale(0.6f + 0.4f * bloom.value).alpha(bloom.value))
            Spacer(Modifier.height(28.dp))
            Text(
                "VEXMOTION",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (6 * bloom.value).sp,
                modifier = Modifier.alpha(bloom.value),
            )
        }
    }
}

/** The closing: the two halves slide shut over the app, then [onDone] ends it. */
@Composable
fun VexClosing(onDone: () -> Unit) {
    val shut = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        shut.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
        delay(380)
        onDone()
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val half = maxHeight / 2
        Box(
            Modifier.fillMaxWidth().height(half).align(Alignment.TopCenter)
                .offset(y = -half * (1f - shut.value)).background(Ink),
        )
        Box(
            Modifier.fillMaxWidth().height(half).align(Alignment.BottomCenter)
                .offset(y = half * (1f - shut.value)).background(Ink),
        )
        Box(
            Modifier.fillMaxWidth().height(2.dp).align(Alignment.Center).alpha(shut.value)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, VexColors.accent, Color.Transparent))),
        )
        VexLogo(96.dp, Modifier.align(Alignment.Center).alpha(shut.value).scale(0.8f + 0.2f * shut.value))
    }
}

private data class Source(val key: String, val title: String, val note: String, val badge: String)

private val sources = listOf(
    Source("tiktok", "TikTok", "Lihat dari video atau live", "T"),
    Source("youtube", "YouTube", "Lihat dari video atau tutorial", "Y"),
    Source("share", "Share", "Dibagikan teman, grup atau komunitas", "S"),
    Source("website", "Website Resmi", "Download dari situs resmi VEXMOTION", "W"),
)

/** Asked once, on the first launch: where the person found the app. */
@Composable
fun SourceSurvey(onDone: (String) -> Unit) {
    var picked by remember { mutableStateOf<String?>(null) }
    val pulse = rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "pulse",
    )
    Box(Modifier.fillMaxSize().background(VexBackdrop)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(12.dp))
            VexLogo(72.dp)
            Spacer(Modifier.height(18.dp))
            Text("VEXMOTION", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
            Spacer(Modifier.height(18.dp))
            Text(
                "Kamu tahu VEXMOTION dari mana?",
                style = VexType.title.copy(fontSize = 20.sp),
                color = VexColors.fg,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Pilih salah satu. Ini membantu kami tahu dari mana kamu datang.",
                style = VexType.body,
                color = VexColors.fgMuted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                sources.forEachIndexed { index, item ->
                    val enter = remember { Animatable(0f) }
                    LaunchedEffect(Unit) {
                        delay(120L * index)
                        enter.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
                    }
                    val selected = picked == item.key
                    val shape = RoundedCornerShape(18.dp)
                    Row(
                        Modifier.fillMaxWidth().height(72.dp)
                            .graphicsLayer { alpha = enter.value; translationY = (1f - enter.value) * 60f }
                            .shadow(if (selected) 14.dp else 0.dp, shape, ambientColor = VexColors.accent, spotColor = VexColors.accent)
                            .clip(shape)
                            .background(if (selected) Brush.horizontalGradient(listOf(VexColors.redDeep, VexColors.accent)) else Brush.horizontalGradient(listOf(VexColors.launchRaised, VexColors.launchPanel)))
                            .border(1.dp, if (selected) VexColors.redBright else VexColors.lineStrong, shape)
                            .clickable { picked = item.key }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(42.dp).clip(CircleShape)
                                .background(if (selected) Color.White.copy(alpha = 0.18f) else VexColors.accentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(item.badge, color = if (selected) Color.White else VexColors.redBright, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.title, style = VexType.heading.copy(fontSize = 16.sp), color = Color.White)
                            Text(item.note, style = VexType.caption, color = if (selected) Color.White.copy(alpha = 0.85f) else VexColors.fgMuted)
                        }
                        if (selected) {
                            Box(Modifier.size(10.dp).alpha(pulse.value).background(Color.White, CircleShape))
                        }
                    }
                }
            }
            val ready = picked != null
            val buttonShape = RoundedCornerShape(18.dp)
            Box(
                Modifier.fillMaxWidth().height(56.dp)
                    .shadow(if (ready) 16.dp else 0.dp, buttonShape, ambientColor = VexColors.accent, spotColor = VexColors.accent)
                    .clip(buttonShape)
                    .background(if (ready) VexRedButton else Brush.horizontalGradient(listOf(VexColors.launchField, VexColors.launchField)))
                    .clickable(enabled = ready) { picked?.let(onDone) },
                contentAlignment = Alignment.Center,
            ) {
                Text("Lanjutkan", color = if (ready) Color.White else VexColors.fgDim, style = VexType.title)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Lewati",
                color = VexColors.fgMuted,
                style = VexType.label,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onDone("skipped") }.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

/** The dark glass panel the reference uses: near-black fill, a red hairline fading downward. */
fun Modifier.vexGlass(shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(20.dp)): Modifier = this
    .clip(shape)
    .background(Brush.verticalGradient(listOf(Color(0xE61C0E10), Color(0xE60A0506))))
    .border(1.dp, Brush.verticalGradient(listOf(Color(0x80FF3B4A), Color(0x14FF3B4A))), shape)

/** A small crown, drawn, for the header's premium mark. */
@Composable
fun VexCrown(modifier: Modifier = Modifier, tint: Color = Color.White) {
    androidx.compose.foundation.Canvas(modifier.size(26.dp)) {
        val w = size.width
        val h = size.height
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.08f, h * 0.78f)
            lineTo(w * 0.04f, h * 0.28f)
            lineTo(w * 0.30f, h * 0.50f)
            lineTo(w * 0.50f, h * 0.14f)
            lineTo(w * 0.70f, h * 0.50f)
            lineTo(w * 0.96f, h * 0.28f)
            lineTo(w * 0.92f, h * 0.78f)
            close()
        }
        drawPath(path, tint)
        drawRect(tint, topLeft = androidx.compose.ui.geometry.Offset(w * 0.10f, h * 0.84f), size = androidx.compose.ui.geometry.Size(w * 0.80f, h * 0.10f))
    }
}

/** A small house, drawn, for the Home tab. */
@Composable
fun VexHomeIcon(tint: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val roof = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.96f, h * 0.50f)
            lineTo(w * 0.82f, h * 0.50f)
            lineTo(w * 0.82f, h * 0.90f)
            lineTo(w * 0.60f, h * 0.90f)
            lineTo(w * 0.60f, h * 0.62f)
            lineTo(w * 0.40f, h * 0.62f)
            lineTo(w * 0.40f, h * 0.90f)
            lineTo(w * 0.18f, h * 0.90f)
            lineTo(w * 0.18f, h * 0.50f)
            lineTo(w * 0.04f, h * 0.50f)
            close()
        }
        drawPath(roof, tint)
    }
}
