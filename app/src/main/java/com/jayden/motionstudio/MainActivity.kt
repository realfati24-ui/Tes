package com.jayden.motionstudio

import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.ui.platform.LocalContext
import com.jayden.motionstudio.ui.EditorScreen
import com.jayden.motionstudio.ui.HomeScreen
import com.jayden.motionstudio.ui.JaydenTheme
import com.jayden.motionstudio.video.ProjectStore

/** Satu-satunya Activity: Beranda (daftar proyek) -> Editor video. Tidak ada login atau akun. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { JaydenTheme { AppRoot() } }
    }
}

@Composable
private fun AppRoot() {
    val ctx = LocalContext.current
    var openId by remember { mutableStateOf<String?>(null) }
    AnimatedContent(
        targetState = openId,
        transitionSpec = {
            if (targetState != null) (fadeIn(tween(340)) + scaleIn(tween(340), initialScale = 0.94f)) togetherWith fadeOut(tween(200))
            else fadeIn(tween(300)) togetherWith (fadeOut(tween(240)) + scaleOut(tween(240), targetScale = 1.05f))
        },
        label = "root"
    ) { id ->
        if (id == null) {
            HomeScreen(onOpen = { openId = it })
        } else {
            val project = remember(id) { ProjectStore.load(ctx, id) }
            if (project == null) HomeScreen(onOpen = { openId = it }) else EditorScreen(initial = project, onClose = { openId = null })
        }
    }
}
