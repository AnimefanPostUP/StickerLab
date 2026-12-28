package com.subspace.stickerlab.ui.art

import android.graphics.ImageDecoder
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.subspace.stickerlab.art.ArtDoc
import com.subspace.stickerlab.ui.common.ColorPickerPanel
import com.subspace.stickerlab.ui.common.ColorRequest
import com.subspace.stickerlab.ui.common.PackedColumn
import com.subspace.stickerlab.ui.editor.ViewButton
import com.subspace.stickerlab.ui.editor.LocalLandscape
import com.subspace.stickerlab.ui.editor.PATTERN_COLORS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ArtTab(val label: String, val icon: ImageVector) {
    LAYERS("Parts", Icons.Filled.Layers),
    TOOL("Tool", Icons.Filled.Construction),
    PART("Part", Icons.Filled.Tune),
    STYLE("Style", Icons.Filled.Palette),
    EFFECTS("Effects", Icons.Filled.AutoAwesome),
    DEPTH("Depth", Icons.Filled.ViewInAr),
    CANVAS("Canvas", Icons.Filled.AspectRatio),
}

/** The screen's settings that are kept by whoever opens it. */
class ArtScreenPrefs(val toolsRight: Boolean, val onToolsRight: (Boolean) -> Unit, val panelHeight: Dp, val sideWidth: Dp, val effectColumns: Int)

/**
 * The Texture Editor: the drawing with its tools beside it, and under it (landscape: next to it) the
 * tiny hierarchy and the panels. Laid out like the editor and the Bone Editor. It covers the whole
 * screen; [onDone] = leave (the caller saves).
 */
@Composable
fun TextureEditor(studio: ArtStudio, title: String, prefs: ArtScreenPrefs, fx: ArtFxSource, onDone: () -> Unit) {
    val ui by studio.ui.collectAsStateWithLifecycle()
    val frame by studio.frame.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(ArtTab.LAYERS) }
    var view by remember { mutableStateOf(ArtCanvasView()) }
    var backing by rememberSaveable { mutableStateOf(ArtBacking.LIGHT) }
    var folded by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var color by remember { mutableStateOf<ColorRequest?>(null) }
    var colorNow by remember { mutableStateOf(0) }
    var sizeHeld by remember { mutableStateOf(false) }
    var sizeShown by remember { mutableStateOf(false) }
    LaunchedEffect(sizeHeld) { if (sizeHeld) sizeShown = true else { delay(700); sizeShown = false } }
    val ask: AskColor = { name, now, set ->
        colorNow = now
        color = ColorRequest(name, now, PATTERN_COLORS.map { it.toArgb() }, alpha = false) { c, final -> colorNow = c; set(c, final) }
    }
    BackHandler { when { color != null -> { color?.let { it.apply(it.original, true) }; color = null }; adding -> adding = false; else -> onDone() } }

    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val picture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val b = withContext(Dispatchers.IO) {
                runCatching {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { d, info, _ ->
                        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val long = maxOf(info.size.width, info.size.height)
                        if (long > ArtDoc.MAX_SIZE) d.setTargetSize((info.size.width.toLong() * ArtDoc.MAX_SIZE / long).toInt().coerceAtLeast(1), (info.size.height.toLong() * ArtDoc.MAX_SIZE / long).toInt().coerceAtLeast(1))
                    }
                }.getOrNull()
            }
            if (b != null) studio.addPicture(b) else studio.say("That picture could not be read")
        }
    }
    val landscape = LocalLandscape.current

    val canvas: @Composable (Modifier) -> Unit = { m ->
        Row(m) {
            val rail: @Composable () -> Unit = { ArtRail(ui, studio, ask) { sizeHeld = it } }
            if (!prefs.toolsRight) rail()
            Box(Modifier.weight(1f).fillMaxHeight()) {
                ArtCanvas(ui, frame, studio, backing, view, { view = it }, sizeShown)
                Row(Modifier.align(Alignment.TopEnd).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!view.isDefault) ViewButton(Icons.Filled.CenterFocusStrong, "Fit the canvas again", false, onClick = { view = ArtCanvasView() })
                    if (!landscape) ViewButton(if (folded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, if (folded) "Show the panels" else "Hide the panels", folded, onClick = { folded = !folded })
                }
                Column(Modifier.align(Alignment.TopStart).padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (ui.onMask) Note("Painting the mask: brush shows, eraser hides") { studio.paintMask(false) }
                    if (ui.pen != null) Note("Tap to end the line") { studio.endPen() }
                    if (ui.area != null) Note("Area selected · tap to drop it") { studio.clearArea() }
                    ui.message?.let { text ->
                        LaunchedEffect(text) { delay(2600); studio.said() }
                        Note(text) { studio.said() }
                    }
                }
            }
            if (prefs.toolsRight) rail()
        }
    }
    val panels: @Composable (Modifier) -> Unit = { m ->
        Column(m.background(MaterialTheme.colorScheme.surface)) {
            Tabs(tab) { tab = it; adding = false }
            Row(Modifier.weight(1f).fillMaxWidth()) {
                if (tab != ArtTab.LAYERS) ArtMiniTree(ui, studio, Modifier.width(ART_RAIL).fillMaxHeight())
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    if (tab == ArtTab.LAYERS) ArtLayersPanel(ui, studio) { picture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    else androidx.compose.runtime.key(tab) {
                        PackedColumn(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp)) {
                            when (tab) {
                                ArtTab.LAYERS -> {}
                                ArtTab.TOOL -> ArtToolPanel(ui, studio)
                                ArtTab.PART -> ArtPartPanel(ui, studio, ask)
                                ArtTab.STYLE -> ArtStylePanel(ui, studio, ask)
                                ArtTab.EFFECTS -> ArtFxPanel(ui, studio, ask) { adding = true }
                                ArtTab.DEPTH -> ArtDepthPanel(ui, studio)
                                ArtTab.CANVAS -> ArtCanvasPanel(ui, studio, backing, { backing = it }, prefs.toolsRight, prefs.onToolsRight)
                            }
                        }
                    }
                }
            }
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))) {
            Column(Modifier.fillMaxSize()) {
                TextureEditorHeader(ui, studio, title, landscape, onDone)
                if (landscape) Row(Modifier.weight(1f)) {
                    canvas(Modifier.weight(1f).fillMaxHeight())
                    panels(Modifier.width(prefs.sideWidth).fillMaxHeight())
                } else {
                    canvas(Modifier.weight(1f).fillMaxWidth())
                    if (!folded) panels(Modifier.height(prefs.panelHeight).fillMaxWidth())
                }
            }
            val over = if (landscape) Modifier.align(Alignment.BottomEnd).width(prefs.sideWidth) else Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            if (adding) ArtFxMenu(studio, fx, prefs.effectColumns, { adding = false }, if (landscape) over.fillMaxHeight() else over.height(prefs.panelHeight + 90.dp))
            color?.let { r -> androidx.compose.runtime.key(r) { ColorPickerPanel(r, colorNow, onDismiss = { color = null }, modifier = over) } }
        }
    }
}

/** Texture Editor Top Bar */
@Composable
private fun TextureEditorHeader(ui: ArtUi, studio: ArtStudio, title: String, landscape: Boolean, onDone: () -> Unit) =
    Row(Modifier.fillMaxWidth().height(if (landscape) 44.dp else 52.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to the scene (keeps the drawing)") }
        Text(title, fontSize = 14.sp, maxLines = 1, modifier = Modifier.weight(1f))
        IconButton(studio::undo, enabled = ui.canUndo) { Icon(Icons.AutoMirrored.Filled.Undo, "Undo") }
        IconButton(studio::redo, enabled = ui.canRedo) { Icon(Icons.AutoMirrored.Filled.Redo, "Redo") }
        Spacer(Modifier.weight(0.3f))
        IconButton({ studio.setPlaying(!ui.playing) }) { Icon(if (ui.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (ui.playing) "Stop" else "Play its effects and movement") }
        IconButton(onDone) { Icon(Icons.Filled.Check, "Done") }
    }

@Composable
private fun Tabs(tab: ArtTab, onTab: (ArtTab) -> Unit) {
    Row(Modifier.fillMaxWidth().height(40.dp).background(MaterialTheme.colorScheme.surfaceContainer)) {
        ArtTab.entries.forEach { t ->
            val sel = t == tab
            Column(
                Modifier.weight(1f).fillMaxHeight()
                    .then(if (sel) Modifier.background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)) else Modifier).clickable { onTab(t) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                val tint = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                Icon(t.icon, t.label, Modifier.size(20.dp), tint = tint)
                Text(t.label, fontSize = 8.sp, lineHeight = 9.sp, maxLines = 1, color = tint)
            }
        }
    }
}

/** A note over the canvas; a tap ends what it is about. */
@Composable
private fun Note(text: String, onTap: () -> Unit) = Text(
    text, color = Color.White, fontSize = 11.sp, lineHeight = 13.sp,
    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.55f)).clickable(onClick = onTap).padding(horizontal = 8.dp, vertical = 5.dp),
)
