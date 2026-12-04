package com.subspace.stickerlab.ui.editor

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.FormatColorReset
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AppSettings
import com.subspace.stickerlab.data.PatternPlace
import com.subspace.stickerlab.data.Preset
import com.subspace.stickerlab.ui.common.AppIcons
import com.subspace.stickerlab.ui.common.ColorPickerPanel
import com.subspace.stickerlab.ui.common.ColorRequest
import com.subspace.stickerlab.ui.common.FillSlider
import com.subspace.stickerlab.ui.common.HoverPanel
import com.subspace.stickerlab.ui.common.Tracks

/** [isOn] / [toggle]: the effect group that tapping the open tab again switches off / on. */
private enum class EditorTab(
    val label: String,
    val icon: ImageVector,
    val isOn: ((AnimDoc) -> Boolean)? = null,
    val toggle: ((AnimDoc, Boolean) -> AnimDoc)? = null,
) {
    MOTION("Motion", Icons.Filled.Animation, { it.motion.on }, { d, v -> d.copy(motion = d.motion.copy(on = v)) }),
    COLOR("Color", Icons.Filled.Palette, { it.color.on }, { d, v -> d.copy(color = d.color.copy(on = v)) }),
    KEY("Key", Icons.Filled.FormatColorReset, { it.key.on }, { d, v -> d.copy(key = d.key.copy(on = v)) }),
    BACKDROP("Backdrop", Icons.Filled.Wallpaper, { it.backdrop.on }, { d, v -> d.copy(backdrop = d.backdrop.copy(on = v)) }),
    OUTPUT("Output", Icons.Filled.Gif),
    PRESETS("Presets", Icons.Filled.Bookmarks),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(projectId: String, onBack: () -> Unit, vm: EditorViewModel = viewModel()) {
    val ctx = LocalContext.current
    LaunchedEffect(projectId) { vm.load(projectId) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val frame by vm.frame.collectAsStateWithLifecycle()
    val source by vm.sourceImage.collectAsStateWithLifecycle()
    val index by vm.index.collectAsStateWithLifecycle()
    val playing by vm.playing.collectAsStateWithLifecycle()
    val prefs by vm.appPrefs.settings.collectAsStateWithLifecycle()
    val presets by vm.presetRepo.presets.collectAsStateWithLifecycle()
    val thumbs by vm.thumbs.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var tab by remember { mutableStateOf(EditorTab.PRESETS) }
    var saveDialog by remember { mutableStateOf(false) }
    var savePresetDialog by remember { mutableStateOf(false) }
    var deletePreset by remember { mutableStateOf<Preset?>(null) }
    var backgroundOpen by remember { mutableStateOf(false) }
    val doc = ui.doc

    // color picker (hovering panel) and the eyedropper (tap the sticker)
    var colorReq by remember { mutableStateOf<ColorRequest?>(null) }
    var colorCur by remember { mutableIntStateOf(0) }
    var eyedrop by remember { mutableStateOf<ColorRequest?>(null) }
    fun openColor(r: ColorRequest) {
        if (colorReq != null && colorReq !== r) vm.commit()
        colorCur = r.original; colorReq = r; eyedrop = null
    }
    fun cancelColor() { colorReq?.let { it.apply(it.original, true) }; colorReq = null; eyedrop = null }

    fun request(title: String, current: Int, swatches: List<Color>, set: (AnimDoc, Int) -> AnimDoc) =
        ColorRequest(title, current, swatches.map { it.toArgb() }) { c, final ->
            vm.update { set(it, c) }
            if (final) vm.commit()
        }
    val keyRequest = { request("Key color", doc.key.colorArgb, KEY_COLORS) { d, c -> d.copy(key = d.key.copy(colorArgb = c, on = true)) } }
    val tintRequest = { request("Tint color", doc.color.tintArgb, TINT_COLORS) { d, c -> d.copy(color = d.color.copy(tintArgb = c, tint = d.color.tint.copy(on = true))) } }
    fun patternRequest(first: Boolean) = request(
        if (first) "Pattern color 1" else "Pattern color 2",
        if (first) doc.backdrop.colorA else doc.backdrop.colorB, PATTERN_COLORS,
    ) { d, c -> d.copy(backdrop = if (first) d.backdrop.copy(colorA = c, on = true) else d.backdrop.copy(colorB = c, on = true)) }
    val matteRequest = { request("Edge / background color", doc.output.matteArgb, MATTE_COLORS) { d, c -> d.copy(output = d.output.copy(matteArgb = c)) } }
    val customBgRequest = {
        ColorRequest("Preview background", prefs.customBackgroundArgb, listOf(0xFF7E57C2.toInt(), 0xFF26A69A.toInt())) { c, _ ->
            vm.appPrefs.update { it.copy(customBackgroundArgb = c, background = com.subspace.stickerlab.data.PreviewBackground.CUSTOM) }
        }
    }

    LaunchedEffect(ui.message) { ui.message?.let { snackbar.showSnackbar(it); vm.clearMessage() } }
    LaunchedEffect(ui.shareUri) {
        ui.shareUri?.let { uri ->
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/gif"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(send, "Share GIF"))
            vm.clearShare()
        }
    }
    LaunchedEffect(tab, presets, ui.loaded) { if (tab == EditorTab.PRESETS && ui.loaded) vm.requestThumbs(presets) }
    BackHandler(enabled = eyedrop != null || colorReq != null || backgroundOpen) {
        when {
            eyedrop != null && colorReq == null -> eyedrop = null
            colorReq != null -> cancelColor()
            else -> backgroundOpen = false
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                // undo / redo in the middle, away from back and save (as in StickerCreator)
                title = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = vm::undo, enabled = ui.canUndo) { Icon(Icons.AutoMirrored.Filled.Undo, "Undo") }
                        IconButton(onClick = vm::redo, enabled = ui.canRedo) { Icon(Icons.AutoMirrored.Filled.Redo, "Redo") }
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    ui.exportedUri?.let { uri ->
                        IconButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "image/gif"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            ctx.startActivity(Intent.createChooser(send, "Share GIF"))
                        }) { Icon(Icons.Filled.Share, "Share last saved GIF") }
                    }
                    if (ui.exporting) {
                        CircularProgressIndicator(Modifier.size(24.dp).padding(end = 4.dp))
                    } else {
                        IconButton(onClick = { saveDialog = true }, enabled = ui.loaded) { Icon(Icons.Filled.Save, "Save GIF") }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad)) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    PreviewCanvas(
                        frame = frame, source = source, eyedrop = eyedrop != null,
                        background = prefs.background, custom = Color(prefs.customBackgroundArgb), matte = Color(doc.output.matteArgb),
                        onTap = { vm.setPlaying(!playing) },
                        onPick = { nx, ny ->
                            val r = eyedrop ?: return@PreviewCanvas
                            vm.sampleColor(nx, ny)?.let { c ->
                                eyedrop = null
                                if (colorReq === r) { r.apply(c, false); colorCur = c } else r.apply(c, true)
                            }
                        },
                    )
                    Row(Modifier.align(Alignment.TopEnd).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HoldIconButton(
                            AppIcons.Checker, "Preview background (hold for options)", backgroundOpen,
                            onClick = { backgroundOpen = !backgroundOpen }, onLongClick = { backgroundOpen = true },
                        )
                    }
                    if (!ui.loaded || frame == null) {
                        CircularProgressIndicator(Modifier.align(Alignment.TopStart).padding(10.dp).size(20.dp), strokeWidth = 2.dp)
                    }
                    if (eyedrop != null && colorReq == null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.inverseSurface,
                            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp),
                        ) {
                            Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Colorize, null, Modifier.size(18.dp))
                                Text("  Tap the sticker to pick a color", fontSize = 13.sp)
                                TextButton(onClick = { eyedrop = null }) { Text("Cancel") }
                            }
                        }
                    }
                }

                // timeline: play / pause, scrub through the frames
                Timeline(
                    playing = playing, index = index, frames = doc.output.frames,
                    onPlay = vm::setPlaying, onSeek = vm::seek,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp).height(38.dp),
                )
                // icon tabs; tapping the open tab again switches its group off / on
                PrimaryTabRow(selectedTabIndex = tab.ordinal) {
                    EditorTab.entries.forEach { t ->
                        val selected = tab == t
                        val groupOn = t.isOn?.invoke(doc) ?: true
                        // a group that is off is shown faded (only when it has something to switch)
                        Tab(
                            selected = selected,
                            onClick = {
                                val tg = t.toggle
                                if (selected && tg != null) vm.edit { tg(it, !groupOn) } else tab = t
                            },
                            modifier = Modifier.height(46.dp).alpha(if (groupOn || t.toggle == null) 1f else 0.4f),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(t.icon, t.label + if (groupOn) "" else " (off)", Modifier.size(22.dp))
                                if (selected) Text(
                                    if (groupOn) t.label else "${t.label} off", fontSize = 9.sp, lineHeight = 10.sp, maxLines = 1,
                                    textDecoration = if (groupOn) null else TextDecoration.LineThrough,
                                )
                            }
                        }
                    }
                }
                val panelHeight = prefs.panelHeightDp.coerceIn(AppSettings.MIN_PANEL_HEIGHT, AppSettings.MAX_PANEL_HEIGHT).dp
                Column(
                    // fixed height: switching tabs never resizes the preview; longer tabs scroll
                    Modifier.fillMaxWidth().height(panelHeight).verticalScroll(key(tab) { rememberScrollState() })
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    when (tab) {
                        EditorTab.MOTION -> MotionPanel(doc, vm)
                        EditorTab.COLOR -> ColorPanel(doc, vm, onTintColor = { openColor(tintRequest()) })
                        EditorTab.KEY -> KeyPanel(
                            doc, vm,
                            onCustom = { openColor(keyRequest()) },
                            onEyedrop = { eyedrop = keyRequest() },
                        )
                        EditorTab.BACKDROP -> BackdropPanel(doc, vm, onColor = { first -> openColor(patternRequest(first)) })
                        EditorTab.OUTPUT -> OutputPanel(
                            doc, vm, onMatte = { openColor(matteRequest()) },
                            onMakeDefault = {
                                vm.appPrefs.update { it.copy(defaultOutput = doc.output) }
                                vm.showMessage("New projects start with these output settings")
                            },
                        )
                        EditorTab.PRESETS -> PresetsPanel(
                            presets, thumbs,
                            onApply = vm::applyPreset,
                            onDelete = { deletePreset = it },
                            onSave = { savePresetDialog = true },
                        )
                    }
                }
            }
            HoverPanel(
                visible = backgroundOpen,
                onClose = { backgroundOpen = false },
                modifier = Modifier.align(Alignment.BottomCenter),
                header = { Text("Preview background", fontSize = 16.sp, fontWeight = FontWeight.Medium) },
            ) {
                BackgroundGrid(
                    prefs.background, Color(prefs.customBackgroundArgb), Color(doc.output.matteArgb),
                    onSelect = { b -> vm.appPrefs.update { it.copy(background = b) } },
                    onEditCustom = { openColor(customBgRequest()) },
                )
                Hint("Only for viewing: the GIF itself is transparent or uses the Output background.")
            }
            colorReq?.let { r ->
                ColorPickerPanel(
                    r, colorCur,
                    onDismiss = { colorReq = null; eyedrop = null },
                    modifier = Modifier.align(Alignment.BottomCenter),
                    // only the key color is picked from the sticker
                    eyedropper = eyedrop === r,
                    onEyedropper = if (r.title == "Key color") { on -> eyedrop = if (on) r else null } else null,
                )
            }
        }
    }

    if (saveDialog) {
        val o = doc.output
        val opaque = !o.transparent || (doc.backdrop.on && doc.backdrop.place == PatternPlace.BEHIND && doc.backdrop.opacity >= 1f)
        AlertDialog(
            onDismissRequest = { saveDialog = false },
            title = { Text("Save GIF") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${o.size} × ${o.size} px · ${o.frames} frames · %.2f s · %.1f fps".format(o.seconds, o.fps))
                    Text(
                        if (opaque) "Background: filled" else "Background: transparent (edges blended with the edge color)",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Size, frames and colors: Output tab.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                FilledTonalButton(onClick = { saveDialog = false; vm.export(share = false) }) {
                    Icon(Icons.Filled.Save, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { saveDialog = false; vm.export(share = true) }) {
                    Icon(Icons.Filled.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Share")
                }
            },
        )
    }
    if (ui.exporting) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Making GIF…") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(progress = { ui.progress }, modifier = Modifier.fillMaxWidth())
                    Text("Frame ${(ui.progress * doc.output.frames).toInt()} of ${doc.output.frames}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = vm::cancelExport) { Text("Cancel") } },
        )
    }
    if (savePresetDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { savePresetDialog = false },
            title = { Text("Save look as preset") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Motion, colors, key and backdrop (not the output settings).", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Name") })
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = { vm.savePreset(name); savePresetDialog = false }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { savePresetDialog = false }) { Text("Cancel") } },
        )
    }
    deletePreset?.let { p ->
        AlertDialog(
            onDismissRequest = { deletePreset = null },
            title = { Text("Delete preset \"${p.name}\"?") },
            confirmButton = { TextButton(onClick = { vm.deletePreset(p); deletePreset = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deletePreset = null }) { Text("Cancel") } },
        )
    }
}

/** Play / pause, a scrubber over the frames and the frame number. */
@Composable
private fun Timeline(
    playing: Boolean,
    index: Int,
    frames: Int,
    onPlay: (Boolean) -> Unit,
    onSeek: (Int) -> Unit,
    modifier: Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onPlay(!playing) }, modifier = Modifier.size(36.dp)) {
            Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Pause" else "Play")
        }
        FillSlider(
            index.toFloat(), 0f..(frames - 1).coerceAtLeast(1).toFloat(),
            onChange = { v -> onSeek(Math.round(v)) }, onCommit = {},
            track = Tracks.Plain, modifier = Modifier.weight(1f).height(38.dp).padding(horizontal = 6.dp),
        )
        Text(
            "${index + 1}/$frames", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(48.dp),
        )
    }
}
