// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor

import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.concat.editor.engine.Wakefulness
import app.concat.editor.ui.EngineFailedScreen
import app.concat.editor.ui.editor.EditorScreen
import app.concat.editor.ui.projects.ProjectsScreen
import app.concat.editor.ui.settings.SettingsScreen
import app.concat.editor.ui.settings.AppLanguage
import app.concat.editor.ui.theme.ConcatTheme
import app.concat.editor.ui.vex.SourceSurvey
import app.concat.editor.ui.vex.VexClosing
import app.concat.editor.ui.vex.VexPrefs
import app.concat.editor.ui.vex.VexSplash
import kotlinx.coroutines.launch

/** Three screens: the projects, the editor on one of them, and settings. */
class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AppLanguage.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        // Light bar icons over the dark theme, whatever the phone's own setting.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // For a run driven over adb: --es open <project folder> [--es tool captions|speech]
        val opening = intent.getStringExtra("open")
        val openingTool = intent.getStringExtra("tool")
        val failure = concat.engineFailure
        if (failure != null) {
            setContent { ConcatTheme { EngineFailedScreen(failure) } }
            return
        }
        Smoke.run(concat)
        // The screen stays on while the engine runs a job (#695).
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                Wakefulness.held.collect { held ->
                    if (held) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }
            }
        }
        setContent {
            ConcatTheme {
                var open by rememberSaveable { mutableStateOf(opening) }
                var tool by rememberSaveable { mutableStateOf(openingTool) }
                // A new editor each time a project opens, even the same one again.
                var session by rememberSaveable { mutableIntStateOf(0) }
                var settings by rememberSaveable { mutableStateOf(false) }
                // VEXMOTION: the opening shutter, the one-time "found us from" question, the closing shutter.
                var splash by rememberSaveable { mutableStateOf(true) }
                var asking by rememberSaveable { mutableStateOf(VexPrefs.source(this@MainActivity) == null) }
                var closing by rememberSaveable { mutableStateOf(false) }
                val path = open
                // 0 projects, 1 settings, 2 editor: each change slides the screen in with a fade and a small zoom.
                val screen = if (path != null) 2 else if (settings) 1 else 0
                BackHandler(enabled = screen == 0 && !splash && !asking && !closing) { closing = true }
                Box(Modifier.fillMaxSize()) {
                    if (asking) {
                        SourceSurvey(onDone = { choice ->
                            VexPrefs.saveSource(this@MainActivity, choice)
                            asking = false
                        })
                    } else {
                        AnimatedContent(
                            targetState = screen,
                            transitionSpec = {
                                (fadeIn(tween(280)) + scaleIn(tween(280), initialScale = 0.94f)) togetherWith
                                    (fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 1.04f))
                            },
                            label = "screen",
                        ) { shown ->
                            when (shown) {
                                1 -> SettingsScreen(onBack = { settings = false })
                                2 -> {
                                    val project = open
                                    if (project != null) {
                                        EditorScreen(project, session, onClosed = {
                                            open = null
                                            tool = null
                                        }, startTool = tool)
                                    }
                                }
                                else -> ProjectsScreen(
                                    onOpen = { project, startTool ->
                                        session += 1
                                        tool = startTool
                                        open = project
                                    },
                                    onSettings = { settings = true },
                                )
                            }
                        }
                    }
                    if (splash) VexSplash(onDone = { splash = false })
                    if (closing) VexClosing(onDone = { finish() })
                }
            }
        }
    }
}
