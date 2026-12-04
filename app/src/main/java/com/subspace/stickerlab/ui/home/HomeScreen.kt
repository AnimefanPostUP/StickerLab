package com.subspace.stickerlab.ui.home

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.subspace.stickerlab.data.AppPrefs
import com.subspace.stickerlab.data.AppSettings
import com.subspace.stickerlab.data.LabMeta
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.HoverPanel
import com.subspace.stickerlab.ui.common.Tracks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private class LabItem(val id: String, val meta: LabMeta, val thumb: Bitmap?)

private val COLUMN_MODES = listOf(2, 3, 4)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onOpen: (String) -> Unit, onImport: (Uri) -> Unit, importing: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val appPrefs = remember { AppPrefs.get(ctx) }
    val prefs by appPrefs.settings.collectAsState()
    var items by remember { mutableStateOf<List<LabItem>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf<LabItem?>(null) }
    var deleting by remember { mutableStateOf<LabItem?>(null) }
    var settingsOpen by remember { mutableStateOf(false) }
    var faqOpen by remember { mutableStateOf(false) }
    BackHandler(enabled = settingsOpen || faqOpen) { settingsOpen = false; faqOpen = false }

    LifecycleResumeEffect(Unit) { reload++; onPauseOrDispose { } }
    LaunchedEffect(reload) {
        items = withContext(Dispatchers.IO) {
            LabStore.list(ctx).map { d -> LabItem(d.name, LabStore.meta(d), LabStore.loadThumb(d, 320)) }
                .sortedByDescending { it.meta.changedAt }
        }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) onImport(uri) }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onImport(uri) }

    val newOpen = prefs.newOpen
    val barColor by animateColorAsState(
        if (newOpen) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface, label = "bar",
    )
    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = barColor, scrolledContainerColor = barColor),
                title = { Text("Sticker Lab", maxLines = 1) },
                actions = {
                    // the folded "new" panel: its button lives here, so the list gets the room
                    AnimatedVisibility(visible = !newOpen, enter = fadeIn(), exit = fadeOut()) {
                        FilledTonalButton(
                            onClick = { appPrefs.update { it.copy(newOpen = true) } },
                            contentPadding = PaddingValues(start = 8.dp, end = 12.dp),
                            modifier = Modifier.height(36.dp),
                        ) {
                            Icon(Icons.Filled.KeyboardArrowDown, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New", fontSize = 13.sp)
                        }
                    }
                    IconButton(onClick = {
                        val next = COLUMN_MODES[(COLUMN_MODES.indexOf(prefs.columns).coerceAtLeast(0) + 1) % COLUMN_MODES.size]
                        appPrefs.update { it.copy(columns = next) }
                    }) { Icon(Icons.Filled.GridView, "${prefs.columns} columns – tap for more") }
                    IconButton(onClick = { settingsOpen = !settingsOpen; faqOpen = false }) { Icon(Icons.Filled.Settings, "Settings") }
                    IconButton(onClick = { faqOpen = !faqOpen; settingsOpen = false }) { Icon(Icons.AutoMirrored.Filled.HelpOutline, "Help / FAQ") }
                },
            )
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            Column(Modifier.fillMaxSize()) {
                TopDropPanel(open = newOpen, onOpenChange = { v -> appPrefs.update { it.copy(newOpen = v) } }) {
                    Text("From StickerCreator", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 2.dp))
                    CreatorStickerStrip(onPick = onImport)
                    Text("Import", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModeButton(Icons.Filled.PhotoLibrary, "Gallery", "Any picture", Modifier.weight(1f)) {
                            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        ModeButton(Icons.Filled.FileOpen, "Files", "PNG / WebP", Modifier.weight(1f)) {
                            files.launch(arrayOf("image/*"))
                        }
                    }
                }
                val columns = prefs.columns.coerceIn(2, 4)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(top = 14.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (items.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(Modifier.padding(vertical = 32.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Filled.Movie, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.outline)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Pick a sticker above to make a GIF: bounce it, spin it, squeeze it, give it a rainbow.\n" +
                                        "Tip: in StickerCreator, \"Share\" a sticker and choose Sticker Lab.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    items(items, key = { it.id }) { p ->
                        Box {
                            ProjectTile(p, onOpen = { onOpen(p.id) }, onMenu = { menuFor = p.id })
                            DropdownMenu(expanded = menuFor == p.id, onDismissRequest = { menuFor = null }) {
                                MenuItem(Icons.Filled.Movie, "Open") { menuFor = null; onOpen(p.id) }
                                MenuItem(Icons.Filled.Edit, if (p.meta.title.isEmpty()) "Add title" else "Rename") { menuFor = null; renaming = p }
                                MenuItem(Icons.Filled.ContentCopy, "Duplicate") {
                                    menuFor = null
                                    scope.launch { withContext(Dispatchers.IO) { LabStore.duplicate(ctx, p.id) }; reload++ }
                                }
                                HorizontalDivider()
                                MenuItem(Icons.Filled.Delete, "Delete", MaterialTheme.colorScheme.error) { menuFor = null; deleting = p }
                            }
                        }
                    }
                }
            }
            HoverPanel(
                visible = settingsOpen,
                onClose = { settingsOpen = false },
                modifier = Modifier.align(Alignment.BottomCenter),
                header = { Text("Settings", fontSize = 16.sp, fontWeight = FontWeight.Medium) },
            ) {
                CompactToggle("Double-tap a slider to reset it (no reset buttons)", prefs.doubleTapReset) { v ->
                    appPrefs.update { it.copy(doubleTapReset = v) }
                }
                CompactToggle("GPU rendering: preview and exports drawn on the graphics chip (off = CPU, slower)", prefs.gpuEffects) { v ->
                    appPrefs.update { it.copy(gpuEffects = v) }
                }
                CompactSlider(
                    "Panel height", prefs.panelHeightDp.toFloat(),
                    AppSettings.MIN_PANEL_HEIGHT.toFloat()..AppSettings.MAX_PANEL_HEIGHT.toFloat(), AppSettings().panelHeightDp.toFloat(),
                    { v -> appPrefs.update { it.copy(panelHeightDp = v.roundToInt()) } }, {}, "%.0f", track = Tracks.Width,
                )
                Text(
                    "GIFs are saved to Pictures/StickerLab. Output settings for new projects: Output tab → \"Use for new projects\".",
                    fontSize = 11.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(4.dp),
                )
            }
            HoverPanel(
                visible = faqOpen,
                onClose = { faqOpen = false },
                modifier = Modifier.align(Alignment.BottomCenter),
                maxContentHeight = 420.dp,
                header = { Text("Help", fontSize = 16.sp, fontWeight = FontWeight.Medium) },
            ) {
                FaqList()
            }
            if (importing) {
                Surface(
                    shape = RoundedCornerShape(12.dp), shadowElevation = 6.dp,
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("Loading sticker…")
                    }
                }
            }
        }
    }

    renaming?.let { p ->
        var name by remember(p.id) { mutableStateOf(p.meta.title) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Title") },
            text = { OutlinedTextField(name, { name = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    renaming = null
                    scope.launch { withContext(Dispatchers.IO) { LabStore.rename(ctx, p.id, name) }; reload++ }
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancel") } },
        )
    }
    deleting?.let { p ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete this animation?") },
            text = { Text("Saved GIFs in the gallery stay.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    scope.launch {
                        withContext(Dispatchers.IO) { LabStore.delete(ctx, p.id) }
                        Toast.makeText(ctx, "Deleted", Toast.LENGTH_SHORT).show()
                        reload++
                    }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProjectTile(p: LabItem, onOpen: () -> Unit, onMenu: () -> Unit) {
    Box(
        Modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onOpen, onLongClick = onMenu),
        contentAlignment = Alignment.Center,
    ) {
        p.thumb?.let {
            Image(it.asImageBitmap(), null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(6.dp))
        }
        if (p.meta.title.isNotEmpty()) {
            Text(
                p.meta.title, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = Color.White,
                modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(6.dp)).padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun ModeButton(icon: ImageVector, label: String, sub: String, modifier: Modifier, onClick: () -> Unit) {
    Card(modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(label, style = MaterialTheme.typography.titleMedium)
                Text(sub, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
        }
    }
}

@Composable
private fun MenuItem(icon: ImageVector, text: String, color: Color = Color.Unspecified, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, color = color) },
        leadingIcon = { Icon(icon, null, tint = if (color == Color.Unspecified) LocalContentColor.current else color) },
        onClick = onClick,
    )
}

/** Panel hanging from the top bar (as in StickerCreator): drag it up or tap the handle to fold it. */
@Composable
private fun TopDropPanel(open: Boolean, onOpenChange: (Boolean) -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val threshold = with(LocalDensity.current) { 60.dp.toPx() }
    LaunchedEffect(open) { drag.snapTo(0f) }
    AnimatedVisibility(
        visible = open,
        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
    ) {
        Surface(
            shape = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
                .offset { IntOffset(0, drag.value.roundToInt()) }
                .draggable(
                    rememberDraggableState { d -> scope.launch { drag.snapTo((drag.value + d).coerceAtMost(0f)) } },
                    Orientation.Vertical,
                    onDragStopped = { if (drag.value < -threshold) onOpenChange(false) else drag.animateTo(0f) },
                ),
        ) {
            Column(Modifier.padding(horizontal = 12.dp).padding(top = 10.dp)) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content,
                )
                Box(
                    Modifier.fillMaxWidth().clickable { onOpenChange(false) }.padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.KeyboardArrowUp, "Fold up", tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(18.dp))
                        Box(Modifier.width(36.dp).height(4.dp).background(MaterialTheme.colorScheme.outline, RoundedCornerShape(2.dp)))
                    }
                }
            }
        }
    }
}

