package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.toggleMark
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.SpriteSheet
import com.subspace.stickerlab.data.TrackHint
import com.subspace.stickerlab.ui.common.CompactToggle
import kotlin.math.roundToInt

private fun n(key: String, label: String, min: Int, max: Int, def: Int) =
    ParamSpec(key, label, min.toFloat(), max.toFloat(), def.toFloat(), ParamKind.INT, track = TrackHint.PLAIN, format = "%.0f")

private val COLS = n("cols", "Columns", 1, 16, 1)
private val ROWS = n("rows", "Rows", 1, 16, 1)
private val FRAMES = n("frames", "Frames used (0 = all)", 0, 256, 0)
private val PLAYS = n("plays", "Plays / loop", 1, 20, 1)
private val FPS = ParamSpec("fps", "Frames / second", 1f, 60f, 12f, ParamKind.FLOAT, track = TrackHint.SPEED, format = "%.0f")
private val OFFSET = ParamSpec("offset", "Start frame", 0f, 1f, 0f, ParamKind.FLOAT, track = TrackHint.WIDTH, format = "%.2f")

/**
 * Element › Spritesheet: the image's picture as a grid of animation frames ([SpriteSheet]), and
 * an import that keeps a picture whole (a GIF is packed into a grid by itself).
 */
@Composable
fun SheetSection(el: Element, vm: EditorViewModel) {
    val sh = el.sheet
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importSheet(uri, el.id)
    }
    fun set(live: Boolean, f: (SpriteSheet) -> SpriteSheet) = vm.editSel(live) { it.copy(sheet = f(it.sheet)) }
    Foldout("sheet", "Spritesheet" + if (sh.active) ": ${sh.count} frames" else "", Icons.Filled.GridOn, defaultOpen = sh.on) {
        CompactToggle("Picture is a spritesheet (a grid of frames)", sh.on) { v -> set(false) { it.copy(on = v) } }
        OutlinedButton(onClick = { importer.launch(arrayOf("image/gif", "image/png", "image/webp", "image/*")) }, modifier = Modifier.fillMaxWidth().height(36.dp)) {
            Icon(Icons.Filled.FileOpen, null, Modifier.size(16.dp))
            Text("  Import GIF or spritesheet", fontSize = 12.sp)
        }
        if (!sh.on) {
            Hint("A GIF becomes a spritesheet by itself (its frames in a grid). Pictures picked here are kept whole, so a sheet's grid stays.")
            return@Foldout
        }
        ParamControl(COLS, sh.cols.toFloat(), { v -> set(true) { it.copy(cols = v.roundToInt().coerceAtLeast(1)) } }, vm::commit, null)
        ParamControl(ROWS, sh.rows.toFloat(), { v -> set(true) { it.copy(rows = v.roundToInt().coerceAtLeast(1)) } }, vm::commit, null)
        ParamControl(FRAMES.copy(max = sh.cells.toFloat()), sh.frames.toFloat(), { v -> set(true) { it.copy(frames = v.roundToInt().coerceAtLeast(0)) } }, vm::commit, null)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(sh.fps <= 0f, { set(false) { it.copy(fps = 0f) } }, label = { Text("Plays per loop", fontSize = 11.sp) }, modifier = Modifier.height(28.dp).toggleMark(sh.fps <= 0f))
            FilterChip(sh.fps > 0f, { set(false) { it.copy(fps = if (it.fps > 0f) it.fps else 12f) } }, label = { Text("Frames per second", fontSize = 11.sp) }, modifier = Modifier.height(28.dp).toggleMark(sh.fps > 0f))
        }
        if (sh.fps > 0f) {
            ParamControl(FPS, sh.fps, { v -> set(true) { it.copy(fps = v.coerceAtLeast(1f)) } }, vm::commit, null)
            Hint("Frames per second may not meet the loop's end exactly: Plays per loop always loops seamlessly.")
        } else {
            ParamControl(PLAYS, sh.plays.toFloat(), { v -> set(true) { it.copy(plays = v.roundToInt().coerceAtLeast(1)) } }, vm::commit, null)
        }
        ParamControl(OFFSET, sh.offset, { v -> set(true) { it.copy(offset = v) } }, vm::commit, null)
        CompactToggle("Ping-pong (forward, then back)", sh.pingPong) { v -> set(false) { it.copy(pingPong = v) } }
        val out = vm.ui.collectAsState().value.doc.output
        CompactToggle("The loop gets ${framesText(out)} frames, so every picture is shown equally long. Your own frame count and the length stay", out.fitSheets, title = "Fit the frame count (whole project)") { v ->
            vm.edit { it.copy(output = it.output.copy(fitSheets = v)) }
        }
        if (sh.cells <= 1) Hint("Set the columns and rows of the grid: the picture is cut into that many frames.")
        else Hint("Effects, motion and particles that use this image see one frame at a time. Particles can also pick their own frame (Particles › Visual › Shape).")
    }
}
