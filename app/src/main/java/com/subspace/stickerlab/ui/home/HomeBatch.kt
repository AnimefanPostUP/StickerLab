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
import com.subspace.stickerlab.anim.VideoExport
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.OUTPUT_SIZES
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.editor.ExportFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.coroutineContext

/** What a batch export writes: the rendered animations or project files (.stickerlab.zip). */
internal enum class BatchKind(val title: String, val noun: String) {
    ANIMATIONS("Export animations", "animation"),
    PROJECTS("Export project files", "project file"),
}

/** How a batch export writes the animations: the format, and twice the frame rate for all or (with [onlyBelow]) those slower than [below] fps. */
internal data class BatchOptions(
    val format: ExportFormat = ExportFormat.GIF, val double: Boolean = false, val onlyBelow: Boolean = false, val below: Int = 30,
    /** How often a video plays the loop; 0 = until it is at least 3 s long. */
    val loops: Int = 0,
    /** The edge of every animation (px); 0 = as each project is set. */
    val size: Int = 0,
) {
    private val gif get() = format == ExportFormat.GIF
    /** What one file is called ("1 GIF saved"). */
    val noun: String get() = when (format) { ExportFormat.GIF -> "GIF"; ExportFormat.WEBP -> "WebP"; ExportFormat.VIDEO -> "video" }

    /** A project's output settings [o] for this export. */
    fun output(o: OutputSettings): OutputSettings {
        val timed = if (double && (!onlyBelow || o.exportFps(gif) < below - 0.01f)) o.doubled(gif) else o
        return if (size > 0) timed.copy(size = size) else timed
    }

    /** How often the video of [doc] plays its loop. */
    fun loopsOf(doc: AnimDoc): Int = if (loops > 0) loops else VideoExport.autoLoops(doc)

    fun save(ctx: Context) = ctx.getSharedPreferences("home", Context.MODE_PRIVATE).edit()
        .putString("batchFormat", format.name).putBoolean("batchDouble", double).putBoolean("batchOnlyBelow", onlyBelow).putInt("batchBelow", below).putInt("batchLoops", loops).putInt("batchSize", size).apply()

    companion object {
        /** As chosen last time. */
        fun saved(ctx: Context): BatchOptions = ctx.getSharedPreferences("home", Context.MODE_PRIVATE).let { p ->
            BatchOptions(
                ExportFormat.entries.firstOrNull { it.name == p.getString("batchFormat", null) } ?: ExportFormat.GIF,
                p.getBoolean("batchDouble", false), p.getBoolean("batchOnlyBelow", false), p.getInt("batchBelow", 30), p.getInt("batchLoops", 0), p.getInt("batchSize", 0),
            )
        }
    }
}

/** One project to export. */
internal class BatchEntry(val dir: File, val title: String)

/** A choice of what to export: [key] stays the same while the dialog is open. */
internal class BatchScope(val key: String, val label: String, val entries: List<BatchEntry>)

/** A running / finished batch export; [part]: how far the current one is (animations: 0..1). */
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
    /** What one of the files is called. */
    val noun: String = kind.noun,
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
 * ("name: reason"). Animations are drawn with each project's own output settings, as [options] say. Cancellable.
 */
internal suspend fun runBatch(
    ctx: Context, kind: BatchKind, entries: List<BatchEntry>, tree: Uri, oneFile: Boolean = false, options: BatchOptions = BatchOptions(),
    onProgress: (done: Int, current: String, part: Float, failures: List<String>) -> Unit,
): List<String> {
    // (no project previews are drawn meanwhile)
    com.subspace.stickerlab.anim.PreviewGifs.export(true)
    try { return writeAll(ctx, kind, entries, tree, oneFile, options, onProgress) } finally { com.subspace.stickerlab.anim.PreviewGifs.export(false) }
}

private suspend fun writeAll(
    ctx: Context,
    kind: BatchKind,
    entries: List<BatchEntry>,
    tree: Uri,
    oneFile: Boolean,
    options: BatchOptions,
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
                BatchKind.ANIMATIONS -> {
                    val doc = Migration.upgrade(LabStore.loadDoc(e.dir)).let { it.copy(output = options.output(it.output)) }
                    val imgs = (LabStore.images(e.dir) + doc.elements.map { it.image }.filter { it.isNotEmpty() }).distinct()
                        .mapNotNull { n -> runCatching { n to LabStore.loadImage(e.dir, n) }.getOrNull() }.toMap()
                    val tmp = File(File(ctx.cacheDir, "batch").apply { mkdirs() }, "render")
                    try {
                        val part: (Float) -> Unit = { p -> onProgress(i, name, p, failures.toList()) }
                        val file = when (options.format) {
                            ExportFormat.GIF -> { GifExport.write(imgs, doc, tmp, part); GifExport.fileName(e.title) }
                            ExportFormat.WEBP -> { GifExport.writeWebp(imgs, doc, tmp, part); GifExport.webpName(e.title) }
                            ExportFormat.VIDEO -> {
                                VideoExport.write(imgs, doc, tmp, options.loopsOf(doc)) { part(it.written / it.toWrite.toFloat()) }
                                VideoExport.fileName(e.title)
                            }
                        }
                        writeInTree(ctx, tree, file, options.format.mime) { uri ->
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
    saved: BatchOptions,
    onStart: (BatchScope, oneFile: Boolean, BatchOptions) -> Unit,
) {
    var key by remember { mutableStateOf(initial) }
    var oneFile by remember { mutableStateOf(false) }
    var opts by remember { mutableStateOf(saved) }
    val noun = if (kind == BatchKind.ANIMATIONS) opts.noun else kind.noun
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
                if (kind == BatchKind.ANIMATIONS) {
                    Spacer(Modifier.size(8.dp))
                    Text("Format", style = MaterialTheme.typography.labelLarge)
                    FlowRow(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ExportFormat.entries.forEach { f ->
                            FilterChip(selected = opts.format == f, onClick = { opts = opts.copy(format = f) }, label = { Text(if (f.video) "MP4" else f.label, maxLines = 1) })
                        }
                    }
                    CompactSlider(
                        "Resolution", (OUTPUT_SIZES.indexOf(opts.size) + 1).toFloat(), 0f..OUTPUT_SIZES.size.toFloat(), 0f,
                        { v -> opts = opts.copy(size = OUTPUT_SIZES.getOrElse(Math.round(v) - 1) { 0 }) }, {},
                        valueText = { v -> OUTPUT_SIZES.getOrNull(Math.round(v) - 1)?.let { "$it px" } ?: "As set" }, whole = true,
                    )
                    if (opts.format.video) CompactSlider(
                        "Loops", opts.loops.toFloat(), 0f..30f, 0f, { v -> opts = opts.copy(loops = Math.round(v)) }, {},
                        valueText = { v -> Math.round(v).let { if (it == 0) "Auto" else "$it×" } }, whole = true,
                    )
                    CompactToggle("Double the frame rate", opts.double) { opts = opts.copy(double = it) }
                    if (opts.double) {
                        CompactToggle("Only below a frame rate", opts.onlyBelow) { opts = opts.copy(onlyBelow = it) }
                        if (opts.onlyBelow) CompactSlider(
                            "Below", opts.below.toFloat(), 5f..OutputSettings.MAX_FREE_FPS.toFloat(), 30f,
                            { v -> opts = opts.copy(below = Math.round(v)) }, {}, format = "%.0f fps", whole = true,
                        )
                        Text(
                            (if (opts.onlyBelow) "Animations slower than ${opts.below} fps get" else "Every animation gets") +
                                " twice the frames in the same length, up to " + (if (opts.format == ExportFormat.GIF) "50 fps (the most a GIF can do)." else "${OutputSettings.MAX_FREE_FPS} fps.") +
                                " Bigger files that take longer; the projects stay as they are.",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        BatchKind.ANIMATIONS -> "Each animation is drawn with its own output settings (${if (opts.size > 0) "frames, colors" else "size, frames, colors"}), " +
                            "as Save in the editor does. " + when {
                                !opts.format.video -> ""
                                opts.loops == 0 -> "Short loops repeat until the video is at least 3 s long; video has no transparency. "
                                else -> "Every video plays its loop ${if (opts.loops == 1) "once" else "${opts.loops} times"}; video has no transparency. "
                            } + "Big projects take a while."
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
            TextButton(onClick = { onStart(scope, oneFile, opts) }, enabled = treeLabel != null && n > 0) {
                Text(
                    if (kind == BatchKind.PROJECTS && oneFile) "Export $n in one file"
                    else if (n == 1) "Export 1 $noun" else "Export $n ${noun}s",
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
                        (if (ok == 1) "1 ${p.noun}" else "$ok ${p.noun}s") + " saved to ${p.location}." +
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
