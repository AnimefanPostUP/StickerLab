package com.subspace.stickerlab.ui.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.GifExport
import com.subspace.stickerlab.data.LabArchive
import com.subspace.stickerlab.data.LabStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.coroutineContext

/** What a batch export writes: the rendered GIFs or project files (.stickerlab.zip). */
internal enum class BatchKind(val title: String, val noun: String) {
    GIFS("Export GIFs", "GIF"),
    PROJECTS("Export project files", "project file"),
}

/** One project to export. */
internal class BatchEntry(val dir: File, val title: String)

/** A choice of what to export: [key] stays the same while the dialog is open. */
internal class BatchScope(val key: String, val label: String, val entries: List<BatchEntry>)

/** A running / finished batch export; [part]: how far the current one is (GIFs: 0..1). */
internal data class BatchProgress(
    val kind: BatchKind,
    val total: Int,
    val done: Int = 0,
    val current: String = "",
    val part: Float = 0f,
    val failures: List<String> = emptyList(),
    val finished: Boolean = false,
    val cancelled: Boolean = false,
    val location: String = "",
)

private const val TREE_KEY = "exportTree"

/** The export folder picked last time, if the app may still write there. */
internal fun savedExportTree(ctx: Context): Uri? {
    val s = ctx.getSharedPreferences("home", Context.MODE_PRIVATE).getString(TREE_KEY, null) ?: return null
    val uri = Uri.parse(s)
    return uri.takeIf { u -> ctx.contentResolver.persistedUriPermissions.any { it.uri == u && it.isWritePermission } }
}

/** Keeps the app's access to the picked export folder (also after a restart) and remembers it. */
internal fun rememberExportTree(ctx: Context, uri: Uri) {
    val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    runCatching { ctx.contentResolver.takePersistableUriPermission(uri, flags) }
    val prefs = ctx.getSharedPreferences("home", Context.MODE_PRIVATE)
    // the earlier folder is not needed any more
    prefs.getString(TREE_KEY, null)?.let(Uri::parse)?.takeIf { it != uri }?.let { old ->
        runCatching { ctx.contentResolver.releasePersistableUriPermission(old, flags) }
    }
    prefs.edit().putString(TREE_KEY, uri.toString()).apply()
}

/** The picked folder's name, null if it is gone. */
internal fun treeName(ctx: Context, tree: Uri): String? = runCatching {
    val doc = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
    ctx.contentResolver.query(doc, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }
}.getOrNull()

/** A new file [name] in the picked folder [tree] (the folder's app adds " (1)" etc. if taken). */
private fun createInTree(ctx: Context, tree: Uri, name: String, mime: String): Uri {
    val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
    return requireNotNull(DocumentsContract.createDocument(ctx.contentResolver, parent, mime, name)) { "Could not create $name" }
}

/** Creates [name] in [tree] and fills it with [write]; a half-written file is removed again. */
private inline fun writeInTree(ctx: Context, tree: Uri, name: String, mime: String, write: (Uri) -> Unit) {
    val uri = createInTree(ctx, tree, name, mime)
    try {
        write(uri)
    } catch (t: Throwable) {
        runCatching { DocumentsContract.deleteDocument(ctx.contentResolver, uri) }
        throw t
    }
}

/**
 * Writes every entry into the folder [tree], one after another, and returns the failures
 * ("name: reason"). GIFs are drawn with each project's own output settings. Cancellable.
 */
internal suspend fun runBatch(
    ctx: Context,
    kind: BatchKind,
    entries: List<BatchEntry>,
    tree: Uri,
    oneFile: Boolean = false,
    onProgress: (done: Int, current: String, part: Float, failures: List<String>) -> Unit,
): List<String> {
    val failures = ArrayList<String>()
    if (kind == BatchKind.PROJECTS && oneFile) {
        // all projects in one bundle file; a project that fails is left out of it
        val name = "stickerlab-projects-" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) + LabArchive.EXT
        writeInTree(ctx, tree, name, LabArchive.MIME) { uri ->
            val out = requireNotNull(runCatching { ctx.contentResolver.openOutputStream(uri, "wt") }.getOrNull() ?: ctx.contentResolver.openOutputStream(uri)) {
                "Cannot write the file"
            }
            out.use { o ->
                val w = LabArchive.BundleWriter(ctx, o)
                entries.forEachIndexed { i, e ->
                    coroutineContext.ensureActive()
                    val title = e.title.ifEmpty { "Untitled" }
                    onProgress(i, title, 0f, failures.toList())
                    runCatching { w.add(e.dir) }.onFailure { t -> failures += "$title: ${t.message ?: t.javaClass.simpleName}" }
                }
                w.finish()
            }
        }
        onProgress(entries.size, "", 0f, failures.toList())
        return failures
    }
    entries.forEachIndexed { i, e ->
        coroutineContext.ensureActive()
        val name = e.title.ifEmpty { "Untitled" }
        onProgress(i, name, 0f, failures.toList())
        runCatching {
            when (kind) {
                BatchKind.GIFS -> {
                    val doc = LabStore.loadDoc(e.dir)
                    val imgs = (LabStore.images(e.dir) + doc.elements.map { it.image }.filter { it.isNotEmpty() }).distinct()
                        .mapNotNull { n -> runCatching { n to LabStore.loadImage(e.dir, n) }.getOrNull() }.toMap()
                    val tmp = File(File(ctx.cacheDir, "batch").apply { mkdirs() }, "render.gif")
                    try {
                        GifExport.write(imgs, doc, tmp) { p -> onProgress(i, name, p, failures.toList()) }
                        writeInTree(ctx, tree, GifExport.fileName(e.title), "image/gif") { uri ->
                            val out = requireNotNull(ctx.contentResolver.openOutputStream(uri)) { "Cannot write the file" }
                            out.use { o -> tmp.inputStream().use { it.copyTo(o) } }
                        }
                    } finally {
                        tmp.delete()
                    }
                }
                BatchKind.PROJECTS -> writeInTree(ctx, tree, LabArchive.fileName(e.title, e.dir.name), LabArchive.MIME) { uri ->
                    LabArchive.export(ctx, e.dir, uri)
                }
            }
        }.onFailure { t ->
            if (t is CancellationException) throw t
            failures += "$name: ${t.message ?: t.javaClass.simpleName}"
        }
    }
    onProgress(entries.size, "", 0f, failures.toList())
    return failures
}

/**
 * Choosing what to export ([scopes], [initial] preselected) and where to ([treeLabel], picked
 * with [onPickTree]; needed before exporting).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BatchExportDialog(
    kind: BatchKind,
    scopes: List<BatchScope>,
    initial: String,
    treeLabel: String?,
    onPickTree: () -> Unit,
    onCancel: () -> Unit,
    onStart: (BatchScope, oneFile: Boolean) -> Unit,
) {
    var key by remember { mutableStateOf(initial) }
    var oneFile by remember { mutableStateOf(false) }
    val scope = scopes.find { it.key == key } ?: scopes.first()
    val n = scope.entries.size
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(kind.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Animations", style = MaterialTheme.typography.labelLarge)
                FlowRow(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    scopes.forEach { s ->
                        FilterChip(
                            selected = s.key == scope.key,
                            onClick = { key = s.key },
                            label = { Text("${s.label} (${s.entries.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }
                Spacer(Modifier.size(8.dp))
                Text("Save to", style = MaterialTheme.typography.labelLarge)
                OutlinedButton(onClick = onPickTree, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Icon(if (treeLabel == null) Icons.Filled.FolderOpen else Icons.Filled.Folder, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(treeLabel ?: "Choose a folder…", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (treeLabel != null) Text("Change", fontSize = 12.sp)
                }
                if (kind == BatchKind.PROJECTS) Row(
                    Modifier.fillMaxWidth().clickable { oneFile = !oneFile },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(oneFile, { oneFile = it })
                    Text("Save as one file", fontSize = 14.sp)
                }
                if (treeLabel == null) Text(
                    "Choose where the files go first. All of them are saved into that folder.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    when (kind) {
                        BatchKind.GIFS -> "Each animation is drawn with its own output settings (size, frames, colors), " +
                            "as Save in the editor does. Big projects take a while."
                        BatchKind.PROJECTS -> if (oneFile) "All animations are saved together in one file (${LabArchive.EXT}) with " +
                            "everything they need. Import project files opens it again: each becomes its own project."
                        else "Each animation is saved as its own project file (${LabArchive.EXT}) with everything " +
                            "it needs: pictures, animation, title and the fonts its texts use. Open them again (also on " +
                            "another phone) with Import project files."
                    },
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onStart(scope, oneFile) }, enabled = treeLabel != null && n > 0) {
                Text(
                    if (kind == BatchKind.PROJECTS && oneFile) "Export $n in one file"
                    else if (n == 1) "Export 1 ${kind.noun}" else "Export $n ${kind.noun}s",
                )
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

/** Progress of a batch export, then its result. */
@Composable
internal fun BatchProgressDialog(p: BatchProgress, onCancel: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = { if (p.finished) onClose() },
        title = {
            Text(
                when {
                    !p.finished -> p.kind.title + "…"
                    p.cancelled -> "Export stopped"
                    p.failures.isEmpty() -> "Export done"
                    else -> "Export done, with problems"
                },
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val ok = p.done - p.failures.size
                if (!p.finished) {
                    Text(
                        if (p.cancelled) "Stopping…" else "${(p.done + 1).coerceAtMost(p.total)} of ${p.total}: ${p.current}",
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    LinearProgressIndicator(
                        progress = { if (p.total == 0) 0f else ((p.done + p.part) / p.total).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    )
                    Text("Saving to ${p.location}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(
                        (if (ok == 1) "1 ${p.kind.noun}" else "$ok ${p.kind.noun}s") + " saved to ${p.location}." +
                            (if (p.cancelled) " Stopped before the rest." else ""),
                    )
                    if (p.failures.isNotEmpty()) {
                        Text(
                            "Failed (${p.failures.size}):", fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                        )
                        p.failures.forEach { Text(it, fontSize = 12.sp) }
                    }
                }
            }
        },
        confirmButton = {
            if (p.finished) TextButton(onClick = onClose) { Text("OK") }
            else TextButton(onClick = onCancel, enabled = !p.cancelled) { Text("Stop") }
        },
    )
}
