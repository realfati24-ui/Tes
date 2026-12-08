// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.projects

import android.app.Application
import app.concat.editor.R
import androidx.compose.ui.res.stringResource
import android.graphics.BitmapFactory
import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.concat.editor.api.ProjectInfo
import app.concat.editor.concat
import app.concat.editor.ui.components.ChoiceChip
import app.concat.editor.ui.components.VexIcon
import app.concat.editor.ui.components.IconAction
import app.concat.editor.ui.icons.VexIcons
import app.concat.editor.ui.secondsLabel
import app.concat.editor.ui.theme.VexColors
import app.concat.editor.ui.theme.VexType
import app.concat.editor.ui.theme.Radii
import app.concat.editor.ui.theme.Spacing
import app.concat.editor.ui.theme.VexBackdrop
import app.concat.editor.ui.theme.VexRedButton
import app.concat.editor.ui.vex.VexCrown
import app.concat.editor.ui.vex.VexHomeIcon
import app.concat.editor.ui.vex.VexLogo
import app.concat.editor.ui.vex.vexGlass
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** One project's card: its recents entry, its frame and its length when the editor left them. */
data class ProjectCard(val info: ProjectInfo, val thumbnail: ImageBitmap?, val duration: Double?)

data class ProjectsUi(
    val projects: List<ProjectCard> = emptyList(),
    val loading: Boolean = true,
    val message: String? = null,
    val fake: Boolean = false,
)

/** The aspect choices for a new project, as frame sizes. */
enum class Aspect(val label: String, val width: Int, val height: Int) {
    Portrait("9:16", 1080, 1920),
    Landscape("16:9", 1920, 1080),
    Square("1:1", 1080, 1080),
}

private const val THUMBNAIL = ".concat-thumb.png"
private const val CARD = ".concat-card.json"

class ProjectsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application.concat
    private val _ui = MutableStateFlow(ProjectsUi())
    val ui: StateFlow<ProjectsUi> = _ui

    fun reload() {
        viewModelScope.launch {
            try {
                val list = app.api.listProjects()
                val cards = withContext(Dispatchers.IO) {
                    list.filter { File(it.path).isDirectory }.map { info -> card(info) }
                }
                _ui.update { it.copy(projects = cards, loading = false, fake = app.api.engine.isFake) }
            } catch (error: Exception) {
                _ui.update { it.copy(loading = false, message = error.message) }
            }
        }
    }

    /** The frame the editor left in the folder; the in-memory engine paints one on asking. */
    private suspend fun card(info: ProjectInfo): ProjectCard {
        val folder = File(info.path)
        val thumb = File(folder, THUMBNAIL)
        if (!thumb.exists() && app.api.engine.isFake) {
            try {
                app.api.previewFrameTo(info.path, 0.5, thumb.absolutePath, 270, (270.0 * info.height / info.width.coerceAtLeast(1)).toInt())
            } catch (_: Exception) {
            }
        }
        val image = if (thumb.exists()) {
            try {
                BitmapFactory.decodeFile(thumb.absolutePath)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
        val duration = try {
            File(folder, CARD).takeIf { it.exists() }?.let { JSONObject(it.readText()).optDouble("duration").takeIf { d -> !d.isNaN() && d > 0 } }
        } catch (_: Exception) {
            null
        }
        return ProjectCard(info, image, duration)
    }

    fun create(name: String, aspect: Aspect, onOpen: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val path = app.api.createProject(app.projectsDir.absolutePath, name.trim(), aspect.width, aspect.height, 30)
                onOpen(path)
            } catch (error: Exception) {
                _ui.update { it.copy(message = error.message) }
            }
        }
    }

    /** A new name: open, `project.save` with the name, close. */
    fun rename(project: ProjectInfo, name: String) {
        viewModelScope.launch {
            try {
                app.api.open(project.path)
                app.api.rename(project.path, name.trim())
                app.api.close(project.path, save = false)
            } catch (error: Exception) {
                _ui.update { it.copy(message = error.message) }
            }
            reload()
        }
    }

    /** The folder copied beside itself, then renamed as a project of its own. */
    fun duplicate(project: ProjectInfo) {
        viewModelScope.launch {
            try {
                val source = File(project.path)
                val name = uniqueName(getApplication<Application>().getString(R.string.phoneProjects_copyName, project.name))
                val target = File(source.parentFile, name.replace(Regex("[^A-Za-z0-9 _.-]"), "_"))
                withContext(Dispatchers.IO) { source.copyRecursively(target, overwrite = false) }
                app.api.open(target.absolutePath)
                app.api.rename(target.absolutePath, name)
                app.api.close(target.absolutePath, save = false)
            } catch (error: Exception) {
                _ui.update { it.copy(message = error.message ?: getApplication<Application>().getString(R.string.phoneProjects_copyFailed)) }
            }
            reload()
        }
    }

    /** The project packed into a template, as the window's Save as template does: open, `template.save`, close. */
    fun saveTemplate(project: ProjectInfo) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            try {
                app.api.open(project.path)
                val saved = try {
                    app.api.saveTemplate(project.path, project.name)
                } finally {
                    app.api.close(project.path, save = false)
                }
                _ui.update {
                    it.copy(
                        message = if (saved.slots.isEmpty()) context.getString(R.string.phoneTemplates_savedNoSlots, saved.name)
                        else context.getString(R.string.studio_savedTemplate, saved.name),
                    )
                }
            } catch (error: Exception) {
                _ui.update { it.copy(message = error.message) }
            }
        }
    }

    private fun uniqueName(base: String): String {
        val taken = _ui.value.projects.map { it.info.name }.toSet()
        if (base !in taken) return base
        var n = 2
        while ("$base $n" in taken) n++
        return "$base $n"
    }

    fun delete(project: ProjectInfo) {
        viewModelScope.launch {
            try {
                try {
                    app.api.close(project.path, save = false)
                } catch (_: Exception) {
                }
                withContext(Dispatchers.IO) { File(project.path).deleteRecursively() }
            } catch (error: Exception) {
                _ui.update { it.copy(message = error.message) }
            }
            reload()
        }
    }

    fun dismissMessage() = _ui.update { it.copy(message = null) }
}

/**
 * Home: a big New project card, quick actions, and the projects as a grid
 * of cards with their frames, lengths and dates. A long press on a card
 * renames, duplicates or deletes it.
 */
@Composable
fun ProjectsScreen(
    onOpen: (path: String, tool: String?) -> Unit,
    onSettings: () -> Unit = {},
    model: ProjectsViewModel = viewModel(),
) {
    val ui by model.ui.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var creating by remember { mutableStateOf<String?>(null) }
    var templates by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<ProjectInfo?>(null) }
    var deleting by remember { mutableStateOf<ProjectInfo?>(null) }
    LaunchedEffect(Unit) { model.reload() }
    val matched = ui.projects.filter { query.isBlank() || it.info.name.contains(query.trim(), ignoreCase = true) }
    val shown = if (showAll || searching) matched else matched.take(2)

    val gridState = rememberLazyGridState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Box(Modifier.fillMaxSize().background(VexBackdrop)) {
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.md, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VexLogo(38.dp, glow = false)
                    Spacer(Modifier.width(Spacing.md))
                    Text("VEXMOTION", style = VexType.display.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = Color.White, modifier = Modifier.weight(1f))
                    VexCrown(Modifier.padding(horizontal = Spacing.sm))
                    IconAction(VexIcons.Settings, stringResource(R.string.common_settings), onSettings)
                }
                if (ui.fake) {
                    Text(stringResource(R.string.phoneProjects_inMemory), style = VexType.caption, color = VexColors.fgDim)
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { NewProjectCard { creating = "" } }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.fillMaxWidth().vexGlass(RoundedCornerShape(Radii.xl))) {
                MenuRow(VexIcons.Slot, stringResource(R.string.mediaPane_templates)) { templates = true }
                MenuRow(VexIcons.Folder, stringResource(R.string.phoneProjects_projects)) { scope.launch { gridState.animateScrollToItem(3) } }
                MenuRow(VexIcons.Rows, stringResource(R.string.mediaPane_autoCaptions)) { creating = "captions" }
                MenuRow(VexIcons.Waveform, stringResource(R.string.speech_textToSpeech)) { creating = "speech" }
                MenuRow(VexIcons.Settings, stringResource(R.string.common_settings), onClick = onSettings)
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text("Your Projects", style = VexType.title.copy(fontSize = 20.sp), color = Color.White)
                Spacer(Modifier.weight(1f))
                IconAction(if (searching) VexIcons.Close else VexIcons.Search, stringResource(if (searching) R.string.phoneProjects_stopSearching else R.string.phoneCommon_search), {
                    searching = !searching
                    if (!searching) query = ""
                }, size = 20.dp)
                if (matched.size > 2 && !searching) {
                    Text(
                        if (showAll) "Show Less" else "See All  >",
                        style = VexType.label,
                        color = VexColors.fgMuted,
                        modifier = Modifier.clip(RoundedCornerShape(Radii.sm)).clickable { showAll = !showAll }.padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                    )
                }
            }
        }
        if (searching) {
            item(span = { GridItemSpan(maxLineSpan) }) { SearchField(query) { query = it } }
        }
        if (!ui.loading && shown.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    if (ui.projects.isEmpty()) stringResource(R.string.phoneProjects_none) else stringResource(R.string.phoneProjects_noMatch, query),
                    style = VexType.body,
                    color = VexColors.fgMuted,
                    modifier = Modifier.padding(vertical = Spacing.xl),
                )
            }
        }
        items(shown, key = { it.info.path }) { card ->
            ProjectTile(
                card,
                onOpen = { onOpen(card.info.path, null) },
                onRename = { renaming = card.info },
                onDuplicate = { model.duplicate(card.info) },
                onSaveTemplate = { model.saveTemplate(card.info) },
                onDelete = { deleting = card.info },
            )
        }
    }
    VexBottomBar(
        modifier = Modifier.align(Alignment.BottomCenter),
        onHome = { scope.launch { gridState.animateScrollToItem(0) } },
        onTemplates = { templates = true },
        onNew = { creating = "" },
        onProjects = { scope.launch { gridState.animateScrollToItem(3) } },
        onSettings = onSettings,
    )
    }

    creating?.let { tool ->
        NewProjectDialog(
            onDismiss = { creating = null },
            onCreate = { name, aspect ->
                creating = null
                model.create(name, aspect) { path -> onOpen(path, tool.ifEmpty { null }) }
            },
        )
    }
    renaming?.let { project ->
        NameDialog(stringResource(R.string.phoneProjects_renameProject), project.name, stringResource(R.string.phoneCommon_rename), onDismiss = { renaming = null }) {
            model.rename(project, it)
            renaming = null
        }
    }
    deleting?.let { project ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = VexColors.launchRaised,
            title = { Text(stringResource(R.string.phoneProjects_deleteTitle, project.name), style = VexType.title) },
            text = { Text(stringResource(R.string.phoneProjects_deleteBody), style = VexType.body, color = VexColors.fgMuted) },
            confirmButton = {
                TextButton(onClick = {
                    model.delete(project)
                    deleting = null
                }) { Text(stringResource(R.string.common_delete), color = VexColors.danger) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
    if (templates) {
        TemplatesSheet(onDismiss = { templates = false }, onOpen = { path ->
            templates = false
            model.reload()
            onOpen(path, null)
        })
    }
    ui.message?.let { message ->
        AlertDialog(
            onDismissRequest = model::dismissMessage,
            containerColor = VexColors.launchRaised,
            confirmButton = { TextButton(onClick = model::dismissMessage) { Text(stringResource(R.string.phoneCommon_ok)) } },
            text = { Text(message) },
        )
    }
}

@Composable
private fun NewProjectCard(onClick: () -> Unit) {
    val shape = RoundedCornerShape(Radii.xl)
    Row(
        Modifier.fillMaxWidth().height(76.dp)
            .shadow(20.dp, shape, ambientColor = VexColors.accent, spotColor = VexColors.accent)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Color(0xFF8E0F1A), Color(0xFF4A0A10), Color(0xFF2A0609))))
            .border(1.dp, Brush.verticalGradient(listOf(Color(0xFFFF5A66), Color(0x55FF1E2D))), shape)
            .clickable(onClickLabel = stringResource(R.string.start_newProject), onClick = onClick)
            .padding(horizontal = Spacing.xl),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VexIcon(VexIcons.Plus, tint = Color.White, size = 36.dp)
        Spacer(Modifier.width(Spacing.lg))
        Text(stringResource(R.string.start_newProject), style = VexType.title.copy(fontSize = 20.sp), color = Color.White, modifier = Modifier.weight(1f))
        VexIcon(VexIcons.ChevronRight, tint = Color.White, size = 26.dp)
    }
}

/** A row of the main menu: icon, name, chevron. */
@Composable
private fun MenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(56.dp).clickable(onClick = onClick).padding(horizontal = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VexIcon(icon, tint = Color.White, size = 26.dp)
        Spacer(Modifier.width(Spacing.lg))
        Text(label, style = VexType.body.copy(fontSize = 17.sp), color = Color.White, modifier = Modifier.weight(1f), maxLines = 1)
        VexIcon(VexIcons.ChevronRight, tint = VexColors.fgMuted, size = 22.dp)
    }
}

/** The bar along the bottom: Home, Templates, a big red +, Projects and Settings. */
@Composable
private fun VexBottomBar(
    modifier: Modifier,
    onHome: () -> Unit,
    onTemplates: () -> Unit,
    onNew: () -> Unit,
    onProjects: () -> Unit,
    onSettings: () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xF01A0A0C), Color(0xFF080304))))
            .border(1.dp, VexColors.line).navigationBarsPadding().height(70.dp).padding(horizontal = Spacing.sm),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarItem("Home", true, onHome) { VexHomeIcon(it) }
        BarItem(stringResource(R.string.mediaPane_templates), false, onTemplates) { VexIcon(VexIcons.Slot, tint = it, size = 24.dp) }
        val shape = RoundedCornerShape(16.dp)
        Box(
            Modifier.size(56.dp)
                .shadow(16.dp, shape, ambientColor = VexColors.accent, spotColor = VexColors.accent)
                .clip(shape).background(VexRedButton).border(1.dp, Color.White.copy(alpha = 0.35f), shape).clickable(onClick = onNew),
            contentAlignment = Alignment.Center,
        ) { VexIcon(VexIcons.Plus, tint = Color.White, size = 30.dp) }
        BarItem(stringResource(R.string.phoneProjects_projects), false, onProjects) { VexIcon(VexIcons.Folder, tint = it, size = 24.dp) }
        BarItem(stringResource(R.string.common_settings), false, onSettings) { VexIcon(VexIcons.Settings, tint = it, size = 24.dp) }
    }
}

@Composable
private fun BarItem(label: String, active: Boolean, onClick: () -> Unit, icon: @Composable (Color) -> Unit) {
    val tint = if (active) VexColors.accent else Color.White.copy(alpha = 0.85f)
    Column(
        Modifier.width(64.dp).clip(RoundedCornerShape(Radii.md)).clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon(tint)
        Spacer(Modifier.height(3.dp))
        Text(label, style = VexType.badge, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, modifier: Modifier, note: String? = null, enabled: Boolean = true, onClick: () -> Unit) {
    Column(
        modifier.height(88.dp).clip(RoundedCornerShape(Radii.lg)).background(VexColors.launchPanel)
            .clickable(enabled = enabled, onClick = onClick).padding(Spacing.md),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(VexColors.raised), contentAlignment = Alignment.Center) {
                VexIcon(icon, tint = if (enabled) VexColors.accent else VexColors.fgDim, size = 18.dp)
            }
            Spacer(Modifier.weight(1f))
            if (note != null) {
                Text(note, style = VexType.badge, color = VexColors.fgDim,
                    modifier = Modifier.clip(RoundedCornerShape(Radii.xs)).background(VexColors.raised).padding(horizontal = 5.dp, vertical = 2.dp))
            }
        }
        Text(label, style = VexType.label, color = if (enabled) VexColors.fg else VexColors.fgDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    BasicTextField(
        value = query,
        onValueChange = onChange,
        singleLine = true,
        textStyle = VexType.body.copy(color = VexColors.fg),
        cursorBrush = SolidColor(VexColors.accent),
        decorationBox = { field ->
            Row(
                Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(Radii.md)).background(VexColors.launchField).padding(horizontal = Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VexIcon(VexIcons.Search, tint = VexColors.fgDim, size = 18.dp)
                Spacer(Modifier.width(Spacing.sm))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(stringResource(R.string.start_searchProjects), style = VexType.body, color = VexColors.fgDim)
                    field()
                }
            }
        },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProjectTile(card: ProjectCard, onOpen: () -> Unit, onRename: () -> Unit, onDuplicate: () -> Unit, onSaveTemplate: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val project = card.info
    Column(
        Modifier.clip(RoundedCornerShape(Radii.lg)).combinedClickable(
            onClick = onOpen,
            onLongClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                menu = true
            },
            onLongClickLabel = stringResource(R.string.trackHeader_more),
        ),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.35f).vexGlass(RoundedCornerShape(Radii.lg))) {
            if (card.thumbnail != null) {
                Image(card.thumbnail, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(
                    Modifier.fillMaxSize().background(VexColors.launchRaised),
                    contentAlignment = Alignment.Center,
                ) { VexIcon(VexIcons.Film, tint = Color.White.copy(alpha = 0.5f), size = 28.dp) }
            }
            Box(Modifier.align(Alignment.TopEnd)) {
                IconAction(VexIcons.More, stringResource(R.string.trackHeader_more), { menu = true }, tint = Color.White, size = 18.dp, box = 36.dp)
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = VexColors.launchRaised) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.phoneCommon_rename)) }, leadingIcon = { VexIcon(VexIcons.TextMark, size = 18.dp) }, onClick = {
                        menu = false
                        onRename()
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.studio_duplicate)) }, leadingIcon = { VexIcon(VexIcons.Copy, size = 18.dp) }, onClick = {
                        menu = false
                        onDuplicate()
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.phoneTemplates_saveAs)) }, leadingIcon = { VexIcon(VexIcons.Slot, size = 18.dp) }, onClick = {
                        menu = false
                        onSaveTemplate()
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.common_delete), color = VexColors.danger) }, leadingIcon = { VexIcon(VexIcons.Trash, tint = VexColors.danger, size = 18.dp) }, onClick = {
                        menu = false
                        onDelete()
                    })
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(project.name, style = VexType.label.copy(fontSize = VexType.body.fontSize), color = VexColors.fg, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp))
        Text(
            "${clockLabel(card.duration ?: 0.0)}  •  ${minOf(project.width, project.height)}p",
            style = VexType.caption, color = VexColors.fgMuted, modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp),
        )
    }
}

private fun clockLabel(seconds: Double): String {
    val t = seconds.toInt().coerceAtLeast(0)
    return "%02d:%02d:%02d".format(t / 3600, t % 3600 / 60, t % 60)
}

/** When it was last opened: recents give milliseconds (the in-memory engine) or seconds (the engine). */
private fun openedLabel(openedAt: Long): String {
    if (openedAt <= 0) return ""
    val ms = if (openedAt < 100_000_000_000L) openedAt * 1000 else openedAt
    return DateUtils.getRelativeTimeSpanString(ms, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
}

@Composable
private fun NewProjectDialog(onDismiss: () -> Unit, onCreate: (String, Aspect) -> Unit) {
    // A name of its own by default: a second "Untitled" would be refused as a folder that exists.
    val initial = stringResource(R.string.phoneProjects_defaultName, SimpleDateFormat("MMM d HH.mm", Locale.getDefault()).format(Date()))
    val untitled = stringResource(R.string.phoneProjects_untitled)
    var name by remember { mutableStateOf(initial) }
    var aspect by remember { mutableStateOf(Aspect.Portrait) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VexColors.launchRaised,
        title = { Text(stringResource(R.string.start_newProject), style = VexType.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, label = { Text(stringResource(R.string.common_name)) })
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    for (option in Aspect.entries) {
                        ChoiceChip(option.label, selected = aspect == option, onClick = { aspect = option })
                    }
                }
                Text("30 fps", style = VexType.caption, color = VexColors.fgDim)
            }
        },
        confirmButton = { TextButton(onClick = { onCreate(name.ifBlank { untitled }, aspect) }) { Text(stringResource(R.string.start_create)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

@Composable
private fun NameDialog(title: String, current: String, action: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var name by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VexColors.launchRaised,
        title = { Text(title, style = VexType.title) },
        text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onDone(name) }, enabled = name.isNotBlank()) { Text(action) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
