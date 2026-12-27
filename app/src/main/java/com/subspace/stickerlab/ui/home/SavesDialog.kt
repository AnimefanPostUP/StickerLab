package com.subspace.stickerlab.ui.home

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.FrameRenderer
import com.subspace.stickerlab.anim.StickerCache
import com.subspace.stickerlab.anim.StickerPrep
import com.subspace.stickerlab.data.LabStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlin.math.ceil

private const val PIC = 96
/** The pictures of the list are drawn one after the other. */
private val drawing = Mutex()

/** Save [v] of project [d] as a small picture; [images]: the project's pictures loaded so far. */
private fun picture(d: File, v: File, images: HashMap<String, Bitmap>): Bitmap {
    val doc = LabStore.readVersion(v)
    for (n in doc.elements.map { it.image }) if (n.isNotEmpty() && n !in images) runCatching { StickerPrep.scaleTo(LabStore.loadImage(d, n), PIC * 2) }.onSuccess { images[n] = it }
    val src = StickerCache({ images }) { el -> ceil(PIC * el.transform.size * 1.3f).toInt() }
    return FrameRenderer(PIC, allowGpu = false).render(src, doc, doc.output.frames / 4, doc.output.frames)
}

private fun time(t: Long) = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(t))

private fun ago(t: Long): String {
    val min = (System.currentTimeMillis() - t) / 60_000L
    return when {
        min < 1 -> "just now"
        min < 60 -> "$min min ago"
        min < 60 * 48 -> "${min / 60} h ago"
        else -> "${min / 1440} days ago"
    }
}

/**
 * The saves of project [d] ([LabStore.versions]): go back to one ([onBack]), open one as a project of
 * its own ([onCopied] gets it), or keep how it is now ([onKeep]).
 */
@Composable
internal fun SavesDialog(
    d: File, onKeep: suspend () -> Unit, onBack: suspend (File) -> Unit, onCopied: (String) -> Unit,
    deleted: List<com.subspace.stickerlab.data.Deleted> = emptyList(), onPutBack: (com.subspace.stickerlab.data.Deleted) -> Unit = {}, onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var turn by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val list by produceState<List<File>?>(null, d, turn) { value = withContext(Dispatchers.IO) { LabStore.versions(d) } }
    val images = remember(d) { HashMap<String, Bitmap>() }
    fun act(done: String?, close: Boolean, f: suspend () -> Unit) {
        busy = true
        scope.launch {
            val r = runCatching { f() }
            busy = false; turn++
            (r.exceptionOrNull()?.let { "Did not work: ${it.message}" } ?: done)?.let { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show() }
            if (r.isSuccess && close) onClose()
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Saves of this project") },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(onClick = { act("Saved", false, onKeep) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Save, null, Modifier.size(18.dp)); Text("Keep how it is now", Modifier.padding(start = 8.dp))
                }
                list?.forEach { v ->
                    key(v.name) {
                        val pic by produceState<Bitmap?>(null, v.name) { value = withContext(Dispatchers.Default) { drawing.withLock { runCatching { picture(d, v, images) }.getOrNull() } } }
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)).padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surface)) {
                                pic?.let { Image(it.asImageBitmap(), null, Modifier.size(56.dp)) }
                            }
                            Column(Modifier.weight(1f)) {
                                val t = LabStore.versionTime(v)
                                Text(ago(t) + if (LabStore.isOwn(v)) " · kept by you" else "", fontSize = 13.sp)
                                Text(time(t), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { act("Back to the save from ${time(t)}", true) { onBack(v) } }, enabled = !busy) { Text("Go back", fontSize = 12.sp) }
                                    TextButton(
                                        onClick = {
                                            act("Opened as a new project", true) { onCopied(withContext(Dispatchers.IO) { LabStore.versionCopy(ctx, d.name, v) }) }
                                        },
                                        enabled = !busy,
                                    ) { Icon(Icons.Filled.ContentCopy, null, Modifier.size(14.dp)); Text("As a copy", fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp)) }
                                }
                            }
                        }
                    }
                }
                Text(
                    (if (list?.isEmpty() == true) "No saves yet: the first is made when you change the project. " else "") +
                        "While you edit, saves are kept from minutes back to days back, up to ${LabStore.keepVersions} (Settings), and as many of your own. " +
                        "Going back keeps how the project is now as a save.",
                    fontSize = 11.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (deleted.isNotEmpty()) Text("Deleted elements", fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
                deleted.forEach { x ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            val e = x.elements.first()
                            Text(e.name.ifBlank { e.kind.label } + if (x.elements.size > 1) " + ${x.elements.size - 1}" else "", fontSize = 13.sp, maxLines = 1)
                            Text("deleted ${ago(x.at)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { onPutBack(x) }) { Text("Put back", fontSize = 12.sp) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
    )
}

/** Settings: the deleted projects, to put back or to delete for good. */
@Composable
internal fun TrashSetting() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var turn by remember { mutableIntStateOf(0) }
    var sure by remember { mutableStateOf<LabStore.Trashed?>(null) }
    var list by remember { mutableStateOf<List<LabStore.Trashed>?>(null) }
    LaunchedEffect(turn) { list = withContext(Dispatchers.IO) { LabStore.trashed(ctx) } }
    fun act(done: String, f: () -> Unit) {
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching(f) }
            Toast.makeText(ctx, r.exceptionOrNull()?.message ?: done, Toast.LENGTH_SHORT).show()
            turn++
        }
    }
    Column(Modifier.fillMaxWidth().padding(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        list?.forEach { t ->
            key(t.dir.name) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t.title.ifEmpty { "Untitled" }, fontSize = 13.sp, maxLines = 1)
                        Text("deleted ${ago(t.at)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { act("Put back") { LabStore.restore(ctx, t) } }) { Text("Put back", fontSize = 12.sp) }
                    IconButton(onClick = { sure = t }) { Icon(Icons.Filled.DeleteForever, "Delete for good", tint = MaterialTheme.colorScheme.error) }
                }
            }
        }
        Text(
            (if (list?.isEmpty() == true) "The trash is empty. " else "") + "Deleted projects stay here for ${LabStore.TRASH_DAYS} days.",
            fontSize = 11.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    sure?.let { t ->
        AlertDialog(
            onDismissRequest = { sure = null },
            title = { Text("Delete “${t.title.ifEmpty { "Untitled" }}” for good?") },
            text = { Text("It cannot be brought back.") },
            confirmButton = { TextButton(onClick = { sure = null; act("Deleted") { t.dir.deleteRecursively() } }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { sure = null }) { Text("Cancel") } },
        )
    }
}
