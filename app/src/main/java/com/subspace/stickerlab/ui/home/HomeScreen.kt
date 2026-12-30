package com.subspace.stickerlab.ui.home

import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.filled.Search
import com.subspace.stickerlab.ui.editor.sidePanelResize
import com.subspace.stickerlab.ui.editor.ADD_GREEN
import com.subspace.stickerlab.ui.editor.ColumnsButton
import com.subspace.stickerlab.ui.common.holdHint
import android.graphics.Bitmap
import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Share
import com.subspace.stickerlab.anim.GifExport
import com.subspace.stickerlab.data.LabArchive
import kotlinx.coroutines.Job
import androidx.compose.foundation.border
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.subspace.stickerlab.data.IconFrame
import com.subspace.stickerlab.data.LabFolders
import android.net.Uri
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FileOpen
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.subspace.stickerlab.data.AppPrefs
import com.subspace.stickerlab.data.LabMeta
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.ui.common.HoverPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** The order of the projects on the home screen (kept between visits). */
private enum class ProjectSort(val label: String, val icon: ImageVector, val comparator: Comparator<LabItem>) {
    RECENT("Recently changed", Icons.Filled.History, compareByDescending { it.meta.changedAt }),
    CREATED("Creation date", Icons.Filled.CalendarMonth, compareByDescending<LabItem> { it.meta.createdAt.takeIf { c -> c > 0 } ?: it.meta.changedAt }),
    NAME(
        "Name (A–Z)", Icons.Filled.SortByAlpha,
        // untitled ones last, newest first
        compareBy<LabItem> { it.meta.title.isBlank() }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.meta.title.trim() }.thenByDescending { it.meta.changedAt },
    );

    companion object {
        fun from(name: String?) = entries.firstOrNull { it.name == name } ?: RECENT
    }
}

/** [gif]: the animated preview, if written yet ([gifStamp]: its time, so a newer one is shown). [waiting]: a new one is being made. */
private class LabItem(val id: String, val meta: LabMeta, val thumb: Bitmap?, val gif: java.io.File? = null, val gifStamp: Long = 0L, val waiting: Boolean = false)

/** Project [d] with its pictures as they are now. */
private fun readItem(d: java.io.File, meta: LabMeta): LabItem {
    // (the number first: what is written while the pictures are read is then seen as new)
    val stamp = com.subspace.stickerlab.anim.PreviewGifs.stamp(d)
    return LabItem(d.name, meta, LabStore.loadThumb(d, 320), com.subspace.stickerlab.anim.PreviewGifs.shown(d), stamp, com.subspace.stickerlab.anim.PreviewGifs.waiting(d))
}

private val COLUMN_MODES = 2..4

/** New folder ([rename] null) in [parent], or rename; a new folder can take [moveProjects] or [moveFolder] right away. */
private class FolderInput(val rename: String? = null, val moveProjects: List<String> = emptyList(), val moveFolder: String? = null, val parent: String? = null)

/** A picture being placed into [folder]'s icon; [newSource]: not stored yet. */
private class IconEdit(val folder: String, val source: Bitmap, val initial: IconFrame?, val newSource: Boolean)

/** Text to type before several projects are deleted at once. */
private const val MASS_DELETE_PHRASE = "YES Delete"

/**
 * The projects, in folders as in StickerCreator: Folders view (folder tiles, then the projects of
 * the top level; tap a folder to open it) or All. Hold a project for its menu, hold and drag it
 * onto a folder to move it, or onto another project to make a folder of both. Folders can be in folders; the checklist button selects several. Imports go into the open folder.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onOpen: (String) -> Unit, onImport: (Uri, String?) -> Unit, importing: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val appPrefs = remember { AppPrefs.get(ctx) }
    val prefs by appPrefs.settings.collectAsState()
    val homePrefs = remember { ctx.getSharedPreferences("home", Context.MODE_PRIVATE) }
    var items by remember { mutableStateOf<List<LabItem>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf<LabItem?>(null) }
    var deleting by remember { mutableStateOf<LabItem?>(null) }
    var settingsOpen by remember { mutableStateOf(false) }
    var settingsTab by rememberSaveable { mutableIntStateOf(0) }
    var faqOpen by remember { mutableStateOf(false) }
    // the hover panel with the images saved in StickerCreator
    var creatorOpen by remember { mutableStateOf(false) }
    // folders: the one shown (null = top level), all that exist and their looks
    var folders by remember { mutableStateOf<List<String>>(emptyList()) }
    /** The folder each folder is in ([LabFolders.parents]); [folders] has every folder right before those inside it. */
    var parents by remember { mutableStateOf<Map<String, String?>>(emptyMap()) }
    var folderLooks by remember { mutableStateOf<Map<String, FolderLook>>(emptyMap()) }
    var folder by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    // the search bar is only there once its button is tapped; while it is, the screen is the results alone
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val searching = query.isNotBlank()
    fun endSearch() { query = ""; searchOpen = false; focus.clearFocus() }
    var viewAll by remember { mutableStateOf(homePrefs.getBoolean("viewAll", false)) }
    fun setViewAll(v: Boolean) { viewAll = v; folder = null; homePrefs.edit().putBoolean("viewAll", v).apply() }
    var sort by remember { mutableStateOf(ProjectSort.from(homePrefs.getString("sort", null))) }
    fun setSort(v: ProjectSort) { sort = v; homePrefs.edit().putString("sort", v.name).apply() }
    var sortMenu by remember { mutableStateOf(false) }
    var folderMenu by remember { mutableStateOf<String?>(null) }
    var folderInput by remember { mutableStateOf<FolderInput?>(null) }
    var confirmDeleteFolder by remember { mutableStateOf<String?>(null) }
    var moving by remember { mutableStateOf<List<LabItem>?>(null) }
    var movingFolder by remember { mutableStateOf<String?>(null) }
    var styling by remember { mutableStateOf<String?>(null) } // folder whose icon & color are edited
    var iconFor by remember { mutableStateOf<String?>(null) } // folder waiting for a picked picture
    var iconEdit by remember { mutableStateOf<IconEdit?>(null) }
    // multiselect and drag & drop onto folders
    var selecting by remember { mutableStateOf(false) }
    var selection by remember { mutableStateOf<Set<String>>(emptySet()) }
    fun endSelect() { selecting = false; selection = emptySet() }
    var savesOf by remember { mutableStateOf<LabItem?>(null) }
    var confirmDeleteMany by remember { mutableStateOf<List<LabItem>?>(null) }
    val drag = remember { DragState() }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(folder, viewAll) { endSelect() }
    fun toggle(p: LabItem) { selection = if (p.id in selection) selection - p.id else selection + p.id }
    BackHandler(enabled = settingsOpen || faqOpen || creatorOpen) { settingsOpen = false; faqOpen = false; creatorOpen = false }
    BackHandler(enabled = !settingsOpen && !faqOpen && !creatorOpen && folder != null) { folder = parents[folder] }
    BackHandler(enabled = !settingsOpen && !faqOpen && !creatorOpen && searchOpen) { endSearch() }
    BackHandler(enabled = !settingsOpen && !faqOpen && !creatorOpen && selecting) { endSelect() }

    LifecycleResumeEffect(Unit) {
        com.subspace.stickerlab.anim.PreviewGifs.show(true)
        reload++
        onPauseOrDispose { com.subspace.stickerlab.anim.PreviewGifs.show(false) }
    }
    LaunchedEffect(Unit) { LabStore.listChanged.drop(1).collectLatest { reload++ } }
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { runCatching { LabStore.purgeTrash(ctx) } } }
    // new animated previews: only what is new of them is read again, however many come one after another
    val listed by androidx.compose.runtime.rememberUpdatedState(items)
    var lists by remember { mutableStateOf(0) }
    LaunchedEffect(lists) {
        com.subspace.stickerlab.anim.PreviewGifs.changed.collect {
            val fresh = withContext(Dispatchers.IO) {
                listed.mapNotNull { p ->
                    val d = LabStore.dir(ctx, p.id)
                    val stamp = com.subspace.stickerlab.anim.PreviewGifs.stamp(d)
                    if (stamp == p.gifStamp) null else p.id to readItem(d, p.meta)
                }.toMap()
            }
            if (fresh.isNotEmpty()) items = items.map { p -> fresh[p.id]?.let { LabItem(p.id, p.meta, it.thumb, it.gif, it.gifStamp, it.waiting) } ?: p }
            kotlinx.coroutines.delay(300)
        }
    }
    LaunchedEffect(reload) {
        val (list, all, looks) = withContext(Dispatchers.IO) {
            val dirs = LabStore.list(ctx)
            val list = dirs.map { d -> readItem(d, LabStore.meta(d)) }.sortedByDescending { it.meta.changedAt }
            // animated previews that are missing or older than their project: drawn in the background
            com.subspace.stickerlab.anim.PreviewGifs.ensure(dirs)
            val infos = LabFolders.infos(ctx)
            val looks = infos.associate { fi ->
                fi.name to FolderLook(
                    fi.color?.let { Color(it) },
                    LabFolders.iconFile(ctx, fi)?.let { runCatching { LabStore.decodeFile(it, 256) }.getOrNull() },
                )
            }
            val known = infos.map { it.name }.toSet()
            val into = LabFolders.parents(infos + list.mapNotNull { it.meta.folder }.distinct().filter { it !in known }.map { com.subspace.stickerlab.data.FolderInfo(it) })
            Triple(list, into, looks)
        }
        items = list
        // (previews finished while it was read are looked for once more)
        lists++
        parents = all
        folders = buildList {
            fun put(at: String?) { all.keys.filter { all[it] == at }.sortedBy { it.lowercase() }.forEach { add(it); put(it) } }
            put(null)
        }
        folderLooks = looks
        selection = selection.filterTo(HashSet()) { n -> list.any { it.id == n } }
        if (folder != null && folder !in all) folder = null
    }
    fun moveProjects(ids: List<String>, to: String?) {
        val moved = ids.filter { id -> items.firstOrNull { it.id == id }?.meta?.folder != to }
        scope.launch {
            withContext(Dispatchers.IO) { moved.forEach { LabFolders.move(ctx, it, to) } }
            endSelect()
            reload++
            if (moved.isNotEmpty()) {
                val what = if (moved.size == 1) "1 animation" else "${moved.size} animations"
                Toast.makeText(ctx, "Moved $what to ${to ?: "the top level"}", Toast.LENGTH_SHORT).show()
            }
        }
    }
    fun moveFolder(name: String, to: String?) {
        if (parents[name] == to) return
        scope.launch {
            val ok = withContext(Dispatchers.IO) { LabFolders.moveFolder(ctx, name, to) }
            reload++
            Toast.makeText(ctx, if (ok) "Moved “$name” to ${to ?: "the top level"}" else "A folder cannot go into itself", Toast.LENGTH_SHORT).show()
        }
    }
    /** Projects dropped onto another one: all of them in a new folder with that one's preview. */
    fun folderOf(ids: List<String>, onto: String) {
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { LabFolders.fromProjects(ctx, ids, onto) } }
            endSelect()
            reload++
            Toast.makeText(ctx, r.fold({ "Made the folder “$it”. Hold it to rename it" }, { "Could not make the folder: ${it.message}" }), Toast.LENGTH_LONG).show()
        }
    }
    fun drop() {
        val t = drag.hover
        val ids = drag.ids; val dragged = drag.folder
        drag.end()
        when {
            t == null -> {}
            t.newFolder -> folderInput = FolderInput(moveProjects = ids, moveFolder = dragged, parent = folder.takeIf { !viewAll })
            dragged != null -> moveFolder(dragged, t.folder)
            t.project != null -> folderOf(ids, t.project)
            else -> moveProjects(ids, t.folder)
        }
    }
    // new projects go into the open folder
    val importTo = if (viewAll) null else folder
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) onImport(uri, importTo) }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onImport(uri, importTo) }
    // a picture for a folder's icon
    val iconPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val f = iconFor
        iconFor = null
        if (uri != null && f != null) scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { LabFolders.loadIconSource(ctx, uri) } }
            r.onSuccess { iconEdit = IconEdit(f, it, null, newSource = true) }
                .onFailure { Toast.makeText(ctx, "Could not use the picture: ${it.message}", Toast.LENGTH_LONG).show() }
        }
    }

    // ---- project files in / out, animations out in bulk ----
    var ioMenu by remember { mutableStateOf(false) }
    var selExportMenu by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf<String?>(null) } // a project file being read / written
    var archiveFor by remember { mutableStateOf<LabItem?>(null) }
    var batchKind by remember { mutableStateOf<BatchKind?>(null) }
    var batchInitial by remember { mutableStateOf("all") }
    var exportTree by remember { mutableStateOf(savedExportTree(ctx)) }
    val treeLabel = remember(exportTree) { exportTree?.let { treeName(ctx, it) ?: "Chosen folder" } }
    var batch by remember { mutableStateOf<BatchProgress?>(null) }
    var batchJob by remember { mutableStateOf<Job?>(null) }
    // one project file, saved where the user picks
    val archiveSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(LabArchive.MIME)) { uri ->
        val p = archiveFor
        archiveFor = null
        if (uri != null && p != null) scope.launch {
            working = "Saving project file…"
            val r = withContext(Dispatchers.IO) { runCatching { LabArchive.export(ctx, LabStore.dir(ctx, p.id), uri) } }
            working = null
            Toast.makeText(ctx, r.fold({ "Project file saved" }, { "Saving failed: ${it.message}" }), Toast.LENGTH_LONG).show()
        }
    }
    // one project file handed to another app (messenger, mail, Drive…)
    fun shareArchive(p: LabItem) {
        scope.launch {
            working = "Packing project file…"
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val f = GifExport.shareFile(ctx, LabArchive.fileName(p.meta.title, p.id))
                    f.outputStream().use { LabArchive.write(ctx, LabStore.dir(ctx, p.id), it) }
                    GifExport.shareUri(ctx, f)
                }
            }
            working = null
            r.onSuccess { uri ->
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = LabArchive.MIME
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                ctx.startActivity(Intent.createChooser(send, "Share project file"))
            }.onFailure { Toast.makeText(ctx, "Could not pack the project: ${it.message}", Toast.LENGTH_LONG).show() }
        }
    }
    // one or several project files at once, each a new project (in the open folder)
    val archivePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            working = if (uris.size == 1) "Importing project…" else "Importing ${uris.size} projects…"
            // a bundle (several projects in one file) counts each project inside it
            val results = withContext(Dispatchers.IO) {
                uris.flatMap { u ->
                    if (LabArchive.isBundle(ctx, u)) runCatching { LabArchive.importBundle(ctx, u, importTo) }.fold(
                        { r -> r.ids.map { Result.success(it) } + r.failures.map { Result.failure<String>(Exception(it)) } },
                        { listOf(Result.failure(it)) },
                    )
                    else listOf(runCatching { LabArchive.import(ctx, u, importTo) })
                }
            }
            working = null
            reload++
            val ok = results.count { it.isSuccess }
            val failed = results.mapNotNull { it.exceptionOrNull() }
            val msg = when {
                failed.isEmpty() -> if (ok == 1) "Project imported" else "$ok projects imported"
                ok == 0 && failed.size == 1 -> "Import failed: ${failed.first().message}"
                else -> "$ok imported, ${failed.size} failed: ${failed.first().message}"
            }
            Toast.makeText(ctx, msg, if (failed.isEmpty()) Toast.LENGTH_SHORT else Toast.LENGTH_LONG).show()
        }
    }
    // the folder batch exports are saved to (kept for next time)
    val treePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            rememberExportTree(ctx, uri)
            exportTree = uri
        }
    }
    fun openBatch(kind: BatchKind) {
        batchInitial = when {
            selection.isNotEmpty() -> "sel"
            folder != null && !viewAll -> "f:$folder"
            else -> "all"
        }
        batchKind = kind
    }
    fun startBatch(kind: BatchKind, chosen: BatchScope, oneFile: Boolean, options: BatchOptions) {
        val tree = exportTree ?: return
        batchKind = null
        if (kind == BatchKind.ANIMATIONS) options.save(ctx)
        batch = BatchProgress(
            kind, chosen.entries.size, location = treeLabel ?: "the chosen folder", noun = if (kind == BatchKind.ANIMATIONS) options.noun else kind.noun,
        )
        batchJob = scope.launch {
            val failed = runCatching {
                withContext(Dispatchers.Default) {
                    runBatch(ctx, kind, chosen.entries, tree, oneFile, options) { d, c, part, f ->
                        batch = batch?.copy(done = d, current = c, part = part, failures = f)
                    }
                }
            }.isFailure
            batch = batch?.copy(finished = true, cancelled = failed || batch?.cancelled == true)
            if (selecting) endSelect()
        }
    }

    val newOpen = prefs.newOpen
    val barColor by animateColorAsState(
        if (newOpen) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface, label = "bar",
    )
    val sorted = remember(items, sort) { items.sortedWith(sort.comparator) }
    // a search looks through every project, whatever folder is open
    val shown = when {
        searching -> sorted.filter { found(query, it.meta.title, it.meta.folder) }
        viewAll -> sorted
        else -> sorted.filter { it.meta.folder == folder }
    }
    val shownFolders = when {
        searching -> folders.filter { found(query, it) }
        viewAll -> emptyList()
        else -> folders.filter { parents[it] == folder }
    }
    Scaffold(
        topBar = {
            // HomeHeader: Home Top Bar (while picking projects: the selection's)
            if (selecting) {
                val chosen = items.filter { it.id in selection }
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = com.subspace.stickerlab.ui.common.headerColor(true)),
                    navigationIcon = { IconButton(onClick = ::endSelect) { Icon(Icons.Filled.Close, "End selection") } },
                    title = { Text(if (selection.isEmpty()) "Tap to select" else "${selection.size} selected") },
                    actions = {
                        IconButton(onClick = {
                            val all = shown.map { it.id }.toSet()
                            selection = if (selection == all) emptySet() else all
                        }) { Icon(Icons.Filled.SelectAll, "Select all") }
                        Box {
                            IconButton(onClick = { selExportMenu = true }, enabled = chosen.isNotEmpty()) {
                                Icon(Icons.Filled.IosShare, "Export")
                            }
                            DropdownMenu(expanded = selExportMenu, onDismissRequest = { selExportMenu = false }) {
                                MenuItem(Icons.Filled.Archive, "Export project files…") { selExportMenu = false; openBatch(BatchKind.PROJECTS) }
                                MenuItem(Icons.Filled.Gif, "Export animations…") { selExportMenu = false; openBatch(BatchKind.ANIMATIONS) }
                            }
                        }
                        IconButton(onClick = { moving = chosen }, enabled = chosen.isNotEmpty()) {
                            Icon(Icons.AutoMirrored.Filled.DriveFileMove, "Move to folder")
                        }
                        IconButton(
                            onClick = { if (chosen.size == 1) deleting = chosen.first() else confirmDeleteMany = chosen },
                            enabled = chosen.isNotEmpty(),
                        ) {
                            Icon(Icons.Filled.Delete, "Delete", tint = if (chosen.isNotEmpty()) MaterialTheme.colorScheme.error else LocalContentColor.current)
                        }
                    },
                )
            } else TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = barColor, scrolledContainerColor = barColor),
                title = {
                    val debuggable = LocalContext.current.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("Sticker Lab", maxLines = 1)
                        if (debuggable) {
                            Spacer(Modifier.width(8.dp))
                            Text("DEBUG", color = Color(0xFFFF9800), fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                        }
                    }
                },
                actions = {
                    // the folded "new" panel: its button lives here, so the list gets the room
                    AnimatedVisibility(visible = !newOpen && !searchOpen, enter = fadeIn(), exit = fadeOut()) {
                        FilledTonalButton(
                            onClick = { appPrefs.update { it.copy(newOpen = true) } },
                            contentPadding = PaddingValues(start = 8.dp, end = 12.dp),
                            modifier = Modifier.height(36.dp),
                        ) {
                            Icon(Icons.Filled.Add, null, Modifier.size(20.dp), tint = ADD_GREEN)
                            Spacer(Modifier.width(4.dp))
                            Text("New", fontSize = 13.sp)
                        }
                    }
                    // the images saved in StickerCreator, in a hover panel
                    androidx.compose.material3.FilledTonalIconButton(
                        onClick = { creatorOpen = !creatorOpen; settingsOpen = false; faqOpen = false }, modifier = Modifier.padding(start = 6.dp).size(36.dp),
                    ) { Icon(Icons.Filled.EmojiEmotions, "Stickers from StickerCreator", Modifier.size(20.dp)) }
                    // project files in / out, animations out in bulk
                    Box {
                        IconButton(onClick = { ioMenu = true }) { Icon(Icons.Filled.ImportExport, "Import / export") }
                        DropdownMenu(expanded = ioMenu, onDismissRequest = { ioMenu = false }) {
                            MenuItem(Icons.Filled.FileOpen, "Import project files…") {
                                ioMenu = false
                                archivePicker.launch(LabArchive.PICK_TYPES)
                            }
                            MenuItem(Icons.Filled.Archive, "Export project files…") { ioMenu = false; openBatch(BatchKind.PROJECTS) }
                            HorizontalDivider()
                            MenuItem(Icons.Filled.Gif, "Export animations…") { ioMenu = false; openBatch(BatchKind.ANIMATIONS) }
                        }
                    }
                    IconButton(onClick = { settingsOpen = !settingsOpen; faqOpen = false; creatorOpen = false }) { Icon(Icons.Filled.Settings, "Settings") }
                    IconButton(onClick = { faqOpen = !faqOpen; settingsOpen = false; creatorOpen = false }) { Icon(Icons.AutoMirrored.Filled.HelpOutline, "Help / FAQ") }
                },
            )
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad).onGloballyPositioned { rootOrigin = it.positionInWindow() }) {
            Column(Modifier.fillMaxSize().consumeWindowInsets(pad).imePadding()) {
                TopDropPanel(open = newOpen && !searchOpen, onOpenChange = { v -> appPrefs.update { it.copy(newOpen = v) } }) {
                    Text("Import", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModeButton(Icons.Filled.PhotoLibrary, "Gallery", "Any picture", Modifier.weight(1f)) {
                            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        ModeButton(Icons.Filled.FileOpen, "Files", "PNG / WebP", Modifier.weight(1f)) {
                            files.launch(arrayOf("image/*"))
                        }
                    }
                    if (importTo != null) Text(
                        "New animations go into the folder “$importTo”.",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp),
                    )
                }
                val columns = prefs.columns.coerceIn(COLUMN_MODES)
                if (!searchOpen && (items.isNotEmpty() || folders.isNotEmpty())) {
                    com.subspace.stickerlab.ui.common.MenuHead { Row(
                        Modifier.padding(start = if (folder != null) 4.dp else 16.dp, end = 4.dp, top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val open = folder
                        if (open != null) {
                            // arrow + name: one big back button (up to the folder it is in)
                            Row(
                                Modifier.weight(1f).padding(start = 4.dp, end = 8.dp).height(44.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                                    .clickable(onClickLabel = parents[open]?.let { "Back to $it" } ?: "Back to all folders") { folder = parents[open] }
                                    .padding(end = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.padding(horizontal = 10.dp))
                                FolderGlyph(folderLooks[open], 24.dp, MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(6.dp))
                                Text(LabFolders.path(parents, open).joinToString(" › "), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.StartEllipsis, modifier = Modifier.weight(1f))
                            }
                        } else {
                            com.subspace.stickerlab.ui.common.SubNavbar(
                                listOf("Folders", "All"), if (viewAll) 1 else 0, Modifier.weight(1f).padding(end = 4.dp), height = 38.dp, looks = listOf(Icons.Filled.Folder, Icons.Filled.Apps).mapIndexed { i, icon -> com.subspace.stickerlab.ui.common.NavLook(icon, MaterialTheme.colorScheme.run { if (viewAll == (i == 1)) primary else onSurfaceVariant }) },
                            ) { setViewAll(it == 1) }
                        }
                        if (items.isNotEmpty()) IconButton(onClick = { searchOpen = true }) { Icon(Icons.Filled.Search, "Search projects") }
                        Box {
                            IconButton(onClick = { sortMenu = true }) { Icon(Icons.AutoMirrored.Filled.Sort, "Sort: ${sort.label}") }
                            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                Text("Sort by", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                                ProjectSort.entries.forEach { o ->
                                    DropdownMenuItem(
                                        text = { Text(o.label, fontWeight = if (o == sort) FontWeight.SemiBold else FontWeight.Normal) },
                                        leadingIcon = { Icon(o.icon, null, tint = if (o == sort) MaterialTheme.colorScheme.primary else LocalContentColor.current) },
                                        trailingIcon = if (o == sort) ({ Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary) }) else null,
                                        onClick = { setSort(o); sortMenu = false },
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { if (selecting) endSelect() else selecting = true }) {
                            Icon(Icons.Filled.Checklist, "Select animations", tint = if (selecting) MaterialTheme.colorScheme.primary else LocalContentColor.current)
                        }
                        if (!viewAll) {
                            IconButton(onClick = { folderInput = FolderInput(parent = open) }) { PlusGlyph(Icons.Filled.Folder, "New folder") }
                        }
                        ColumnsButton(columns, range = COLUMN_MODES) { n -> appPrefs.update { it.copy(columns = n) } }
                        Spacer(Modifier.width(8.dp))
                    } }
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(top = 14.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (items.isEmpty() && folders.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(Modifier.padding(vertical = 32.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Filled.Movie, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.outline)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Pick an image (New or the smiley above) to make a GIF: bounce it, spin it, squeeze it, give it a rainbow.\n" +
                                        "Tip: in StickerCreator, \"Share\" a sticker and choose Sticker Lab.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    items(shownFolders, key = { "folder:$it" }) { f ->
                        val count = LabFolders.under(parents, f).let { all -> items.count { it.meta.folder in all } }
                        val target = DropTarget(f)
                        Box(Modifier.dropTarget(drag, "tile:$f", target)) {
                            FolderEntry(
                                f, count, columns, folderLooks[f], hovered = drag.active && drag.hover == target,
                                onOpen = { endSearch(); folder = f }, onMenu = { folderMenu = f },
                                holdMark = f == shownFolders.first(),
                                // hold: its menu; hold and drag: into another folder
                                gesture = Modifier.longPressDrag(
                                    key = f, onLongPress = { folderMenu = f }, onRelease = {},
                                    onDragStart = {
                                        folderMenu = null
                                        val own = LabFolders.under(parents, f)
                                        drag.start(emptyList(), folderLooks[f]?.icon, folder = f) { t -> t.project == null && t.folder !in own }
                                    },
                                    onDrag = drag::moveTo, onDrop = ::drop, onCancel = drag::end,
                                ),
                            )
                            DropdownMenu(expanded = folderMenu == f, onDismissRequest = { folderMenu = null }) {
                                MenuItem(Icons.Filled.Edit, "Rename") { folderMenu = null; folderInput = FolderInput(rename = f) }
                                MenuItem(Icons.Filled.Palette, "Icon & color") { folderMenu = null; styling = f }
                                MenuItem(Icons.AutoMirrored.Filled.DriveFileMove, "Move to folder") { folderMenu = null; movingFolder = f }
                                HorizontalDivider()
                                MenuItem(Icons.Filled.FolderOff, "Remove folder", MaterialTheme.colorScheme.error) { folderMenu = null; confirmDeleteFolder = f }
                            }
                        }
                    }
                    items(shown, key = { it.id }) { p ->
                        // tap: open (selecting: select). Hold: menu (selecting: select on release);
                        // hold and drag: move it (or the whole selection) onto a folder, or onto a project: a folder of both
                        val gesture = Modifier.longPressDrag(
                            key = p.id,
                            onLongPress = { if (!selecting) menuFor = p.id },
                            onRelease = { if (selecting) toggle(p) },
                            onDragStart = {
                                menuFor = null
                                val ids = if (p.id in selection) shown.filter { it.id in selection }.map { it.id } else listOf(p.id)
                                drag.start(ids, p.thumb) { t -> t.project !in ids }
                            },
                            onDrag = drag::moveTo,
                            onDrop = ::drop,
                            onCancel = drag::end,
                        )
                        val here = DropTarget(null, project = p.id)
                        Box(Modifier.dropTarget(drag, "project:${p.id}", here)) {
                            ProjectTile(
                                p, folderLabel = p.meta.folder.takeIf { viewAll || searching },
                                holdMark = p === shown.first(),
                                selected = p.id in selection, selecting = selecting,
                                dragged = drag.active && p.id in drag.ids, hovered = drag.active && drag.hover == here, gesture = gesture,
                                onOpen = { if (selecting) toggle(p) else onOpen(p.id) },
                            )
                            DropdownMenu(expanded = menuFor == p.id, onDismissRequest = { menuFor = null }) {
                                MenuItem(Icons.Filled.Movie, "Open") { menuFor = null; onOpen(p.id) }
                                MenuItem(Icons.Filled.CheckCircle, "Select") { menuFor = null; selecting = true; selection = setOf(p.id) }
                                MenuItem(Icons.Filled.Edit, if (p.meta.title.isEmpty()) "Add title" else "Rename") { menuFor = null; renaming = p }
                                MenuItem(Icons.AutoMirrored.Filled.DriveFileMove, "Move to folder") { menuFor = null; moving = listOf(p) }
                                MenuItem(Icons.Filled.ContentCopy, "Duplicate") {
                                    menuFor = null
                                    scope.launch { withContext(Dispatchers.IO) { LabStore.duplicate(ctx, p.id) }; reload++ }
                                }
                                MenuItem(Icons.Filled.History, "Saves…") { menuFor = null; savesOf = p }
                                HorizontalDivider()
                                MenuItem(Icons.Filled.Share, "Share project file") { menuFor = null; shareArchive(p) }
                                MenuItem(Icons.Filled.Archive, "Save project file…") {
                                    menuFor = null
                                    archiveFor = p
                                    archiveSaver.launch(LabArchive.fileName(p.meta.title, p.id))
                                }
                                HorizontalDivider()
                                MenuItem(Icons.Filled.Delete, "Delete", MaterialTheme.colorScheme.error) { menuFor = null; deleting = p }
                            }
                        }
                    }
                    if (searching && shown.isEmpty() && shownFolders.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                "Nothing is named “${query.trim()}”.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp),
                            )
                        }
                    }
                    if (!searching && folder != null && shown.isEmpty() && shownFolders.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                "This folder is empty. Drag animations onto the folder (long-press, then move) or use " +
                                    "Move to folder; images imported while it is open go in here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp),
                            )
                        }
                    }
                }
                // under the results, so right above the keyboard while typing
                if (searchOpen) SearchBar(query, { query = it }, { focus.clearFocus() }, ::endSearch)
            }
            // landscape: at the side, as in the editor
            val wide = com.subspace.stickerlab.ui.editor.isLandscape(prefs.screenLayout)
            HoverPanel(
                visible = creatorOpen,
                onClose = { creatorOpen = false },
                modifier = if (wide) Modifier.align(Alignment.BottomEnd).width(com.subspace.stickerlab.ui.editor.sidePanelWidth(prefs)) else Modifier.align(Alignment.BottomCenter),
                maxContentHeight = 430.dp,
                header = { Text("From StickerCreator", fontSize = 16.sp, fontWeight = FontWeight.Medium) },
            ) {
                CreatorStickerGrid(onPick = { creatorOpen = false; onImport(it, importTo) })
            }
            val settingsEdge = if (wide) Modifier.sidePanelResize(appPrefs) else null
            Box(if (wide) Modifier.align(Alignment.BottomEnd).width(com.subspace.stickerlab.ui.editor.sidePanelWidth(prefs)) else Modifier.align(Alignment.BottomCenter)) { com.subspace.stickerlab.ui.common.DeviceSize { HoverPanel(
                visible = settingsOpen,
                onClose = { settingsOpen = false },
                height = com.subspace.stickerlab.ui.editor.settingsHeight(prefs, wide),
                onHeight = { com.subspace.stickerlab.ui.editor.keepSettingsHeight(appPrefs, wide, it) },
                edge = settingsEdge,
                header = { SettingsHeader(settingsTab) },
                subHeader = { SettingsTabs(settingsTab) { settingsTab = it } },
            ) {
                SettingsContent(settingsTab, prefs, appPrefs)
            } } }
            HoverPanel(
                visible = faqOpen,
                onClose = { faqOpen = false },
                modifier = Modifier.align(Alignment.BottomCenter),
                maxContentHeight = 420.dp,
                header = { Text("Help", fontSize = 16.sp, fontWeight = FontWeight.Medium) },
            ) {
                FaqList()
            }
            val busy = working ?: if (importing) "Loading…" else null
            if (busy != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp), shadowElevation = 6.dp,
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(busy)
                    }
                }
            }
            // while dragging: every place to drop on, also folders scrolled out of view
            if (drag.active) {
                val from = items.filter { it.id in drag.ids }.map { it.meta.folder }.toSet()
                DropBar(
                    drag,
                    targets = buildList {
                        val dragged = drag.folder
                        if (if (dragged != null) parents[dragged] != null else from.any { it != null }) add(DropTarget(null))
                        val own = dragged?.let { LabFolders.under(parents, it) }.orEmpty()
                        folders.filter { f -> f !in own && (if (dragged != null) parents[dragged] != f else from != setOf(f)) }.forEach { add(DropTarget(it)) }
                        add(DropTarget(null, newFolder = true))
                    },
                    count = drag.ids.size,
                    modifier = Modifier.align(Alignment.TopCenter),
                    label = { f -> LabFolders.path(parents, f).joinToString(" › ") },
                )
                DragPreview(drag, rootOrigin)
            }
        }
    }

    iconEdit?.let { e ->
        IconAdjustDialog(
            source = e.source,
            initial = e.initial,
            folderColor = folderLooks[e.folder]?.color ?: MaterialTheme.colorScheme.secondaryContainer,
            onCancel = { iconEdit = null },
        ) { frame ->
            iconEdit = null
            scope.launch {
                val r = withContext(Dispatchers.IO) { runCatching { LabFolders.setIcon(ctx, e.folder, e.source, frame, e.newSource) } }
                r.onFailure { Toast.makeText(ctx, "Could not save the icon: ${it.message}", Toast.LENGTH_LONG).show() }
                reload++
            }
        }
    }
    batchKind?.let { kind ->
        val scopes = remember(items, folders, selection) {
            fun entries(list: List<LabItem>) = list.map { BatchEntry(LabStore.dir(ctx, it.id), it.meta.title) }
            buildList {
                if (selection.isNotEmpty()) add(BatchScope("sel", "Selected", entries(items.filter { it.id in selection })))
                add(BatchScope("all", "All", entries(items)))
                add(BatchScope("top", "Not in a folder", entries(items.filter { it.meta.folder == null })))
                folders.forEach { f -> val all = LabFolders.under(parents, f); add(BatchScope("f:$f", LabFolders.path(parents, f).joinToString(" › "), entries(items.filter { it.meta.folder in all }))) }
            }.filter { it.key == "all" || it.entries.isNotEmpty() } // (nothing to export: not offered)
        }
        BatchExportDialog(
            kind, scopes, batchInitial, treeLabel,
            onPickTree = { treePicker.launch(exportTree) },
            onCancel = { batchKind = null },
            saved = remember { BatchOptions.saved(ctx) },
            onStart = { sc, one, o -> startBatch(kind, sc, one, o) },
        )
    }
    batch?.let { b ->
        BatchProgressDialog(
            b,
            onCancel = { batch = b.copy(cancelled = true); batchJob?.cancel() },
            onClose = { batch = null; batchJob = null },
        )
    }
    renaming?.let { p ->
        TextInputDialog(
            "Title", p.meta.title, "Title", "OK",
            onDismiss = { renaming = null }, allowEmpty = true,
        ) { t ->
            renaming = null
            scope.launch { withContext(Dispatchers.IO) { LabStore.rename(ctx, p.id, t) }; reload++ }
        }
    }
    moving?.let { list ->
        val ids = list.map { it.id }
        MoveToFolderDialog(
            folders, list.map { it.meta.folder }.distinct().singleOrNull(),
            count = list.size, depth = { LabFolders.path(parents, it).size - 1 },
            onDismiss = { moving = null },
            onNewFolder = { moving = null; folderInput = FolderInput(moveProjects = ids, parent = folder.takeIf { !viewAll }) },
        ) { f ->
            moving = null
            moveProjects(ids, f)
        }
    }
    movingFolder?.let { f ->
        val own = LabFolders.under(parents, f)
        MoveToFolderDialog(
            folders.filter { it !in own }, parents[f], depth = { LabFolders.path(parents, it).size - 1 }, title = "Move “$f” to",
            onDismiss = { movingFolder = null },
            onNewFolder = { movingFolder = null; folderInput = FolderInput(moveFolder = f, parent = parents[f]) },
        ) { to -> movingFolder = null; moveFolder(f, to) }
    }
    folderInput?.let { fi ->
        val old = fi.rename
        TextInputDialog(
            if (old != null) "Rename folder" else "New folder", old ?: "", "Folder name",
            if (old != null) "Rename" else "Create",
            onDismiss = { folderInput = null },
            validate = { n -> if (n != old && folders.any { it.equals(n, ignoreCase = true) }) "A folder with this name exists" else null },
        ) { n ->
            folderInput = null
            scope.launch {
                val renamed = withContext(Dispatchers.IO) {
                    if (old != null) n != old && LabFolders.rename(ctx, old, n) else { LabFolders.create(ctx, n, fi.parent); false }
                }
                if (renamed && folder == old) folder = n
                if (old == null && fi.moveProjects.isNotEmpty()) moveProjects(fi.moveProjects, n)
                if (old == null && fi.moveFolder != null) moveFolder(fi.moveFolder, n)
                reload++
            }
        }
    }
    styling?.let { f ->
        FolderStyleDialog(
            name = f,
            color = folderLooks[f]?.color,
            icon = folderLooks[f]?.icon,
            onDismiss = { styling = null },
            onPickIcon = {
                iconFor = f
                iconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onAdjustIcon = {
                scope.launch {
                    // the stored original picture (else the icon itself)
                    val edit = withContext(Dispatchers.IO) {
                        runCatching {
                            val info = LabFolders.infos(ctx).first { it.name == f }
                            val src = LabFolders.iconSource(ctx, info)
                            val file = src ?: LabFolders.iconFile(ctx, info) ?: error("No picture")
                            IconEdit(f, LabStore.decodeFile(file, 1600) ?: error("Cannot read the picture"), info.iconFrame.takeIf { src != null }, newSource = src == null)
                        }
                    }
                    edit.onSuccess { iconEdit = it }
                        .onFailure { Toast.makeText(ctx, "Could not open the picture: ${it.message}", Toast.LENGTH_LONG).show() }
                }
            },
            onRemoveIcon = {
                scope.launch { withContext(Dispatchers.IO) { LabFolders.removeIcon(ctx, f) }; reload++ }
            },
            onColor = { c ->
                scope.launch { withContext(Dispatchers.IO) { LabFolders.setColor(ctx, f, c?.toArgb()) }; reload++ }
            },
        )
    }
    confirmDeleteFolder?.let { f ->
        AlertDialog(
            onDismissRequest = { confirmDeleteFolder = null },
            title = { Text("Remove folder “$f”?") },
            text = { Text("What is in it is not deleted: it moves to ${parents[f]?.let { "“$it”" } ?: "the top level"}.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteFolder = null
                    scope.launch { withContext(Dispatchers.IO) { LabFolders.delete(ctx, f) }; reload++ }
                }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteFolder = null }) { Text("Cancel") } },
        )
    }
    savesOf?.let { p ->
        SavesDialog(
            LabStore.dir(ctx, p.id), onKeep = { withContext(Dispatchers.IO) { LabStore.keepNow(LabStore.dir(ctx, p.id)) } },
            onBack = { v -> withContext(Dispatchers.IO) { LabStore.goBack(LabStore.dir(ctx, p.id), v) }; reload++ },
            onCopied = { reload++ },
        ) { savesOf = null }
    }
    confirmDeleteMany?.let { list ->
        var typed by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { confirmDeleteMany = null },
            title = { Text("Delete ${list.size} animations?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("These projects go to the trash (Settings) for ${LabStore.TRASH_DAYS} days. Saved GIFs in the gallery stay.")
                    Text("Type $MASS_DELETE_PHRASE to confirm:", fontWeight = FontWeight.Medium)
                    OutlinedTextField(
                        typed, { typed = it }, singleLine = true, placeholder = { Text(MASS_DELETE_PHRASE) },
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Done),
                        // (only the red button deletes)
                        keyboardActions = com.subspace.stickerlab.ui.common.submitActions(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteMany = null
                        scope.launch {
                            withContext(Dispatchers.IO) { list.forEach { runCatching { LabStore.delete(ctx, it.id) } } }
                            endSelect()
                            reload++
                        }
                    },
                    enabled = typed.trim() == MASS_DELETE_PHRASE,
                ) { Text("Delete ${list.size}", color = if (typed.trim() == MASS_DELETE_PHRASE) MaterialTheme.colorScheme.error else Color.Unspecified) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteMany = null }) { Text("Cancel") } },
        )
    }
    deleting?.let { p ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete this animation?") },
            text = { Text("It goes to the trash (Settings) for ${LabStore.TRASH_DAYS} days. Saved GIFs in the gallery stay.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    scope.launch {
                        val r = withContext(Dispatchers.IO) { runCatching { LabStore.delete(ctx, p.id) } }
                        selection = selection - p.id
                        Toast.makeText(ctx, r.fold({ "Moved to the trash" }, { "Could not delete: ${it.message}" }), Toast.LENGTH_SHORT).show()
                        reload++
                    }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

/** The corners of the home screen's pictures: nearly square. */
internal val TILE_SHAPE = RoundedCornerShape(4.dp)

@Composable
private fun ProjectTile(
    p: LabItem,
    /** The project's folder, shown in the "All" view. */
    folderLabel: String?,
    /** The first project: shows that projects can be held. */
    holdMark: Boolean,
    selected: Boolean,
    selecting: Boolean,
    /** Being dragged: shown faded. */
    dragged: Boolean,
    /** Projects are held over it: they would go into a folder with it. */
    hovered: Boolean,
    /** Long-press / drag handling ([longPressDrag]), placed after the click handling. */
    gesture: Modifier,
    onOpen: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        Modifier.alpha(if (dragged) 0.35f else 1f).aspectRatio(1f).clip(TILE_SHAPE)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
            .then(if (selected || hovered) Modifier.border(3.dp, primary, TILE_SHAPE) else Modifier)
            .clickable(onClick = onOpen)
            .then(gesture)
            .holdHint(holdMark, inset = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedThumb(p.gif, p.gifStamp, p.thumb, Modifier.fillMaxSize().padding(if (selected) 10.dp else 6.dp))
        // (what is shown is of an earlier state, or does not move yet)
        if (p.waiting) Icon(
            Icons.Filled.Autorenew, "Preview is being updated",
            Modifier.align(Alignment.BottomEnd).padding(4.dp).size(16.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape).padding(2.dp), tint = Color.White,
        )
        val label = listOfNotNull(p.meta.title.takeIf { it.isNotEmpty() }, folderLabel?.let { "📁 $it" }).joinToString(" · ")
        if (label.isNotEmpty()) {
            Text(
                label, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = Color.White,
                modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(3.dp)).padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
        if (hovered) Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.CreateNewFolder, "Makes a folder", Modifier.size(34.dp), tint = Color.White)
        }
        if (selecting) SelectMark(selected, Modifier.align(Alignment.TopEnd).padding(4.dp))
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

/** The search field of the home screen, with the keyboard up as it opens; ✕ empties it, on an empty one it ends the search. */
@Composable
private fun SearchBar(query: String, onQuery: (String) -> Unit, onSearch: () -> Unit, onClose: () -> Unit) {
    val field = remember { FocusRequester() }
    LaunchedEffect(Unit) { field.requestFocus() }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 6.dp) {
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).focusRequester(field),
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            placeholder = { Text("Search projects", maxLines = 1) },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = { IconButton(onClick = { if (query.isEmpty()) onClose() else onQuery("") }) { Icon(Icons.Filled.Close, if (query.isEmpty()) "End search" else "Clear search") } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        )
    }
}

/** [icon] with a green + at its corner, as adding looks everywhere in the app. */
@Composable
private fun PlusGlyph(icon: ImageVector, label: String) = Box(Modifier.size(26.dp)) {
    Icon(icon, label, Modifier.align(Alignment.CenterStart).size(22.dp))
    Box(Modifier.align(Alignment.BottomEnd).size(14.dp).background(MaterialTheme.colorScheme.surface, CircleShape), contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.Add, null, Modifier.size(14.dp), tint = ADD_GREEN)
    }
}
