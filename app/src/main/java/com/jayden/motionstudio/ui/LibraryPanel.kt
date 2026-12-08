package com.jayden.motionstudio.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jayden.motionstudio.data.Prefs
import com.jayden.motionstudio.data.UserPresets
import com.jayden.motionstudio.effects.FxPreset
import com.jayden.motionstudio.effects.LibItem
import com.jayden.motionstudio.effects.Library
import com.jayden.motionstudio.effects.PresetImporter
import com.jayden.motionstudio.engine.StackItem
import com.jayden.motionstudio.engine.UserThumbMaker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Pustaka efek/filter/LUT/overlay/stiker/bingkai. Ketuk item = tambahkan sebagai layer efek di timeline. */
@Composable
fun LibraryPanel(
    userPresets: List<FxPreset>,
    onUserPresets: (List<FxPreset>) -> Unit,
    onPick: (LibItem) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val app = ctx.applicationContext
    val scope = rememberCoroutineScope()
    val prefs = remember { Prefs(ctx) }
    val library by produceState(Library.peek() ?: Library.EMPTY) {
        if (Library.peek() == null) value = withContext(Dispatchers.Default) { runCatching { Library.get(app) }.getOrElse { Library.EMPTY } }
    }
    var tab by remember { mutableIntStateOf(2) }
    var subIdx by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var thumbTick by remember { mutableIntStateOf(0) }
    val favorites = remember { mutableStateListOf<String>().apply { addAll(prefs.favorites()) } }
    val recents = remember { mutableStateListOf<String>().apply { addAll(prefs.recents()) } }

    LaunchedEffect(userPresets) {
        if (userPresets.isNotEmpty() && withContext(Dispatchers.IO) { runCatching { UserThumbMaker.makeMissing(app, userPresets) }.getOrDefault(0) } > 0) thumbTick++
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            val res = withContext(Dispatchers.IO) { runCatching { PresetImporter.importUris(app, uris) } }
            res.onSuccess { r ->
                if (r.presets.isEmpty()) onMessage("Tidak ada preset yang bisa dibaca dari file itu.")
                else {
                    onUserPresets(withContext(Dispatchers.IO) { UserPresets.add(app, r.presets) })
                    tab = library.sections.size + 2; subIdx = 0
                    onMessage("${r.presets.size} preset berhasil diimpor")
                }
            }.onFailure { onMessage("Impor gagal: ${it.message}") }
        }
    }

    val myTab = library.sections.size + 2
    val q = query.trim()
    val shown: List<LibItem> = remember(tab, subIdx, q, library, userPresets, thumbTick, favorites.toList(), recents.toList()) {
        when {
            q.isNotEmpty() -> library.all.filter { it.name.contains(q, ignoreCase = true) }.take(300)
            tab == 0 -> favorites.mapNotNull { library.byKey[it] }
            tab == 1 -> recents.mapNotNull { library.byKey[it] }
            tab == myTab -> userPresets.map { up ->
                val tf = UserPresets.thumbFile(app, up.id)
                LibItem(Library.key(StackItem.Kind.PRESET, up.id), StackItem.Kind.PRESET, up.id, up.name, 0, if (tf.exists()) tf.absolutePath else null)
            }
            else -> {
                val sec = library.sections.getOrNull(tab - 2)
                if (sec == null || sec.subs.isEmpty()) emptyList() else sec.subs[subIdx.coerceIn(0, sec.subs.size - 1)].items
            }
        }
    }
    val currentSection = library.sections.getOrNull(tab - 2)

    Column(modifier.fillMaxSize()) {
        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { Pill("Favorit", tab == 0, { tab = 0; subIdx = 0 }) }
            item { Pill("Terbaru", tab == 1, { tab = 1; subIdx = 0 }) }
            library.sections.forEachIndexed { i, s -> item { Pill("${s.title} ${s.count}", tab == i + 2, { tab = i + 2; subIdx = 0 }) } }
            item { Pill("Preset Saya ${userPresets.size}", tab == myTab, { tab = myTab; subIdx = 0 }) }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (searchOpen) {
                BasicTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    textStyle = TextStyle(color = C.TextHi, fontSize = 13.sp), cursorBrush = SolidColor(C.Accent),
                    modifier = Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(50)).background(C.Card).padding(horizontal = 14.dp, vertical = 8.dp),
                    decorationBox = { inner -> Box(contentAlignment = Alignment.CenterStart) { if (query.isEmpty()) Text("Cari efek, LUT, stiker…", color = C.TextLo, fontSize = 13.sp); inner() } }
                )
            } else {
                LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val subs = currentSection?.subs ?: emptyList()
                    if (tab >= 2 && tab != myTab && subs.size > 1) subs.forEachIndexed { i, sub -> item { Pill(sub.title, subIdx == i, { subIdx = i }) } }
                    else if (tab == myTab) item { GradientButton("＋ Impor preset", { importLauncher.launch(arrayOf("*/*")) }, height = 34.dp) }
                    else item { Text(if (tab == 0) "Tekan lama untuk favorit" else "${shown.size} item", color = C.TextLo, fontSize = 11.sp, modifier = Modifier.padding(vertical = 8.dp)) }
                }
            }
            IconBtn(if (searchOpen) Ic.Close else Ic.Search, { searchOpen = !searchOpen; if (!searchOpen) query = "" }, size = 34.dp, modifier = Modifier.padding(start = 6.dp))
        }
        Spacer(Modifier.height(6.dp))
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (library.sections.isEmpty()) "Memuat pustaka…" else if (q.isNotEmpty()) "Tidak ada hasil" else if (tab == myTab) "Belum ada preset. Ketuk Impor preset" else "Kosong", color = C.TextLo, fontSize = 12.sp)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(5), modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                gridItems(shown.distinctBy { it.key }, key = { it.key }) { it0 ->
                    LibCard(it0, favorites.contains(it0.key), onTap = {
                        recents.remove(it0.key); recents.add(0, it0.key)
                        while (recents.size > 60) recents.removeAt(recents.size - 1)
                        prefs.pushRecent(it0.key)
                        onPick(it0)
                    }, onLong = {
                        if (tab == myTab) {
                            scope.launch { onUserPresets(withContext(Dispatchers.IO) { UserPresets.delete(app, it0.id) }); onMessage("Preset dihapus") }
                        } else {
                            if (favorites.contains(it0.key)) favorites.remove(it0.key) else favorites.add(0, it0.key)
                            prefs.saveFavorites(favorites.toList())
                        }
                    })
                }
            }
        }
    }
}
