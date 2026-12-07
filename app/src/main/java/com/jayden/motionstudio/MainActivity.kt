package com.jayden.motionstudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.jayden.motionstudio.ui.EditorScreen
import com.jayden.motionstudio.ui.HomeScreen
import com.jayden.motionstudio.ui.ImageSource
import com.jayden.motionstudio.ui.JaydenTheme

/** Satu-satunya Activity: Beranda -> Editor. Tidak ada login atau akun. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { JaydenTheme { AppRoot() } }
    }
}

@Composable
private fun AppRoot() {
    var source by remember { mutableStateOf<ImageSource?>(null) }
    AnimatedContent(
        targetState = source,
        transitionSpec = {
            if (targetState != null) {   // BUKA editor: membesar sambil muncul
                (fadeIn(tween(380)) + scaleIn(tween(380), initialScale = 0.92f)) togetherWith fadeOut(tween(220))
            } else {                      // TUTUP editor: kembali ke beranda
                fadeIn(tween(320)) togetherWith (fadeOut(tween(260)) + scaleOut(tween(260), targetScale = 1.06f))
            }
        },
        label = "root"
    ) { s ->
        if (s == null) {
            HomeScreen(onPick = { source = it })
        } else {
            BackHandler { source = null }
            EditorScreen(initial = s, onBack = { source = null })
        }
    }
}
