package com.subspace.stickerlab.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.GpuFx
import com.subspace.stickerlab.anim.LayerCache
import com.subspace.stickerlab.anim.NativeCore
import com.subspace.stickerlab.bench.DebugSuite
import com.subspace.stickerlab.bench.latency
import com.subspace.stickerlab.bench.nodeBenchmarks
import com.subspace.stickerlab.bench.projectBenchmarks
import com.subspace.stickerlab.bench.projectDifferences
import com.subspace.stickerlab.bench.ProjectBench
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.ui.editor.Foldout
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The Debug tab is in the debug and preview apps, not in a release. */
fun showsDebugTab(context: Context): Boolean = context.packageName.endsWith(".debug") || context.packageName.endsWith(".preview")

/** A finished line of a run, of section [section]. */
private class DebugLine(
    val section: String, val name: String, val status: DebugSuite.Status, val detail: String, val seconds: Float,
    /** File name of its picture in [DebugRun.shots]; empty = none. */
    val picture: String = "",
    /** The build that made it ([DebugRun.build]); empty = one from before that was kept. */
    val build: String = "",
)

private class DebugPart(val title: String, val cases: (DebugSuite) -> List<DebugSuite.Case>)

private const val TESTS = "Tests"
private const val BENCH = "Benchmarks"
private const val SHORTCUTS = "Speedups"
private const val PROJECTS = "My projects"
private const val EFFECTS = "Every effect"
private const val NODES = "Node effects"
private const val COSTS = "Project costs"
private const val DIFFS = "Exact vs fast"
private const val GPU_FX = "New GPU effects"
private const val NEWEST = "Newest features"
private const val LATENCY = "Latency"

private val TESTS_PART = DebugPart(TESTS) { it.tests() }
private val BENCH_PART = DebugPart(BENCH) { it.benchmarks() }
private val SHORTCUTS_PART = DebugPart(SHORTCUTS) { it.shortcuts() + it.fastGpu() }
private val GPU_FX_PART = DebugPart(GPU_FX) { it.gpuEffects() }
private val NEWEST_PART = DebugPart(NEWEST) { it.newFeatures() }
private val EFFECTS_PART = DebugPart(EFFECTS) { it.effects() }
private val NODES_PART = DebugPart(NODES) { it.nodeBenchmarks() }
private fun latencyPart(context: Context) = DebugPart(LATENCY) { it.latency(context) }
private fun diffsPart(context: Context) = DebugPart(DIFFS) { projectDifferences(context) }
private fun costsPart(context: Context) = DebugPart(COSTS) { it.projectBenchmarks(context) }
private fun projectsPart(context: Context, dirs: List<File> = LabStore.list(context)) = DebugPart(PROJECTS) { ProjectBench(dirs).cases() }

/** Everything that can be run; those that read the projects last. */
private fun allParts(context: Context) =
    listOf(TESTS_PART, SHORTCUTS_PART, GPU_FX_PART, NEWEST_PART, BENCH_PART, NODES_PART, EFFECTS_PART, latencyPart(context), diffsPart(context), costsPart(context), projectsPart(context))

/**
 * The results, kept here (a run goes on while the settings are closed) and in a file, written after
 * every line: every section stays until it is run again, also after the app was closed or crashed.
 */
private object DebugRun {
    var lines by mutableStateOf(listOf<DebugLine>())
    var running by mutableStateOf<String?>(null)
    var header by mutableStateOf("")
    /** The kept baseline's details by "section/name" (empty = none). */
    var baseline by mutableStateOf(mapOf<String, String>())
    /** The runs ticked, by [key]: what "Run selected" runs. */
    var picked by mutableStateOf(setOf<String>())
        private set
    @Volatile var stop = false
    private val main = Handler(Looper.getMainLooper())
    private var loaded = false

    private fun saved(context: Context) = File(context.filesDir, "debug-results.tsv")

    private fun savedPicks(context: Context) = File(context.filesDir, "debug-picked.txt")

    fun pick(context: Context, keys: Collection<String>, on: Boolean) {
        picked = if (on) picked + keys else picked - keys.toSet()
        runCatching { savedPicks(context).writeText(picked.joinToString("\n")) }
    }

    private fun savedBaseline(context: Context) = File(context.filesDir, "debug-baseline.tsv")

    /** Where the lines' pictures are kept. */
    fun shots(context: Context) = File(context.filesDir, "debug-shots")

    private fun keep(context: Context, section: String, name: String, picture: android.graphics.Bitmap?): String {
        if (picture == null) return ""
        return runCatching {
            val safe = "$section $name".replace(Regex("[^A-Za-z0-9]+"), "_").take(80) + "_" + Integer.toHexString("$section/$name".hashCode()) + ".png"
            File(shots(context).apply { mkdirs() }, safe).outputStream().use { picture.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            picture.recycle()
            safe
        }.getOrDefault("")
    }

    private fun drop(context: Context, lines: List<DebugLine>) {
        for (l in lines) if (l.picture.isNotEmpty()) File(shots(context), l.picture).delete()
    }

    private fun flat(t: String) = t.replace('\t', ' ').replace('\n', ' ')

    /** What was saved last (once). A line left "running" means the app ended in it. */
    fun load(context: Context) {
        if (loaded) return
        loaded = true
        runCatching {
            savedPicks(context).takeIf { it.exists() }?.let { f -> picked = f.readLines().filterTo(HashSet()) { it.isNotBlank() } }
        }
        runCatching {
            baseline = savedBaseline(context).readLines().mapNotNull { l -> l.split('\t').takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
        }
        if (running != null) return
        runCatching {
            val all = saved(context).readLines()
            header = all.firstOrNull()?.replace(" | ", "\n").orEmpty()
            lines = all.drop(1).mapNotNull { l ->
                val p = l.split('\t')
                if (p.size < 5) null else DebugLine(p[0], p[1], DebugSuite.Status.valueOf(p[2]), p[3], p[4].toFloat(), p.getOrElse(5) { "" }, p.getOrElse(6) { "" })
            }
        }
    }

    private fun save(context: Context, now: List<DebugLine>) {
        runCatching {
            saved(context).writeText(
                (listOf(header.replace("\n", " | ")) + now.map { "${it.section}\t${flat(it.name)}\t${it.status}\t${flat(it.detail)}\t${it.seconds}\t${it.picture}\t${it.build}" }).joinToString("\n"),
            )
        }
    }

    /** [line] where its last result was, or at the end. */
    fun placed(all: List<DebugLine>, line: DebugLine): List<DebugLine> {
        val i = all.indexOfFirst { key(it) == key(line) }
        return if (i < 0) all + line else all.toMutableList().also { it[i] = line }
    }

    /** Runs [parts] ([only]: just the runs with these keys; all other results stay as they are). */
    fun start(context: Context, parts: List<DebugPart>, only: Set<String>? = null) {
        if (running != null) return
        stop = false; running = "Starting…"
        header = header(context)
        val build = build(context)
        // the sections run again start over; the others stay
        var all = if (only != null) lines else lines.filter { l -> parts.none { it.title == l.section } }
        drop(context, lines - all.toSet())
        lines = all
        LayerCache.updateBudget(context)
        Thread({
            try {
                val suite = DebugSuite()
                for (part in parts) {
                    if (only != null && only.none { it.startsWith(part.title + "/") }) continue
                    val list = part.cases(suite).filter { only == null || key(part.title, it.name) in only }
                    for ((i, c) in list.withIndex()) {
                        if (stop) break
                        main.post { running = "${part.title} ${i + 1}/${list.size}  ${c.name}" }
                        // on disk before it runs: a crash of the app then names the line it was in
                        save(context, placed(all, DebugLine(part.title, c.name, DebugSuite.Status.FAIL, "did not finish (the app ended here)", 0f, build = build)))
                        val t0 = System.nanoTime()
                        val r = try {
                            c.run()
                        } catch (e: Throwable) {
                            DebugSuite.Result(DebugSuite.Status.FAIL, "${e.javaClass.simpleName}: ${e.message}")
                        }
                        val seconds = (System.nanoTime() - t0) / 1e9f
                        all = placed(all, DebugLine(part.title, c.name, r.status, r.detail, seconds, keep(context, part.title, c.name, r.picture), build))
                        save(context, all)
                        val now = all
                        main.post { lines = now }
                    }
                }
            } finally {
                LayerCache.clear()
                main.post { running = null }
            }
        }, "debug-run").start()
    }

    fun clear(context: Context) {
        lines = emptyList()
        saved(context).delete()
        shots(context).deleteRecursively()
    }

    /** The benchmark lines shown now are what later runs are compared with (until kept again). */
    fun keepBaseline(context: Context) {
        val now = lines.filter { it.status == DebugSuite.Status.INFO }.associate { key(it) to flat(it.detail) }
        baseline = baseline + now
        runCatching { savedBaseline(context).writeText(baseline.entries.joinToString("\n") { "${it.key}\t${it.value}" }) }
    }

    fun dropBaseline(context: Context) {
        baseline = emptyMap()
        savedBaseline(context).delete()
    }

    fun key(l: DebugLine) = key(l.section, l.name)

    fun key(section: String, name: String) = "$section/${flat(name)}"

    /** The commit this app was built from. */
    fun build(context: Context): String = context.getString(com.subspace.stickerlab.R.string.build_id)

    /** Results stay when the app is updated: what to say about [mine] when not all of them are of build [now]; empty = they are. */
    fun older(mine: List<DebugLine>, now: String): String {
        val others = mine.filter { it.build != now }.map { it.build.ifEmpty { "an older build" } }.distinct()
        return if (others.isEmpty()) "" else "OLD RESULTS, made by ${others.joinToString()}, not by this app ($now): run it again"
    }

    private fun header(context: Context): String {
        val app = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
        val heat = context.getSystemService(PowerManager::class.java)?.currentThermalStatus ?: -1
        return "Sticker Lab $app, build ${build(context)}, ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} (${android.os.Build.SOC_MODEL}), Android ${android.os.Build.VERSION.RELEASE}\n" +
            "cores ${Runtime.getRuntime().availableProcessors()}, GPU ${GpuFx.available}${GpuFx.failReason?.let { " ($it)" } ?: ""}, " +
            "native ${NativeCore.available}, layer cache ${LayerCache.available}, heat $heat" +
            lastEnds(context)
    }

    /** Why the app's last runs ended, as Android noted it (a line "did not finish" alone does not say whether it crashed or was updated). */
    private fun lastEnds(context: Context): String = runCatching {
        val all = context.getSystemService(android.app.ActivityManager::class.java).getHistoricalProcessExitReasons(context.packageName, 0, 4)
        val at = java.text.SimpleDateFormat("dd.MM. HH:mm", java.util.Locale.ROOT)
        all.joinToString("") { e ->
            val why = when (e.reason) {
                android.app.ApplicationExitInfo.REASON_CRASH -> "crash"
                android.app.ApplicationExitInfo.REASON_CRASH_NATIVE -> "crash in native code or the graphics driver"
                android.app.ApplicationExitInfo.REASON_ANR -> "did not respond"
                android.app.ApplicationExitInfo.REASON_LOW_MEMORY -> "out of memory"
                android.app.ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "used too much of the phone"
                android.app.ApplicationExitInfo.REASON_SIGNALED -> "killed (signal ${e.status})"
                android.app.ApplicationExitInfo.REASON_USER_REQUESTED -> "closed by the user or updated"
                android.app.ApplicationExitInfo.REASON_EXIT_SELF -> "closed itself"
                else -> "reason ${e.reason}"
            }
            "\nended ${at.format(java.util.Date(e.timestamp))}: $why${e.description?.let { " (${it.take(80)})" }.orEmpty()}, ${e.rss / 1024} MB"
        }
    }.getOrDefault("")

    /** The sections in their order, those that have lines (effects slowest first). */
    fun sections(): List<Pair<String, List<DebugLine>>> = listOf(TESTS, SHORTCUTS, GPU_FX, NEWEST, LATENCY, DIFFS, PROJECTS, COSTS, BENCH, NODES, EFFECTS).mapNotNull { title ->
        val mine = lines.filter { it.section == title }
        if (mine.isEmpty()) null
        else title to if (title == EFFECTS) mine.sortedByDescending { it.detail.substringBefore(' ').replace(',', '.').toFloatOrNull() ?: 0f } else mine
    }

    /** What is sent back: the header and every section. */
    fun report(context: Context): String = buildString {
        val now = build(context)
        appendLine(header)
        val failed = lines.count { it.status == DebugSuite.Status.FAIL }
        appendLine("${lines.count { it.status == DebugSuite.Status.PASS }} passed, $failed failed, ${lines.count { it.status == DebugSuite.Status.SKIP }} skipped")
        for ((title, mine) in sections()) {
            appendLine()
            appendLine("== $title")
            older(mine, now).let { if (it.isNotEmpty()) appendLine(it) }
            for (l in mine) {
                appendLine("${if (l.status == DebugSuite.Status.INFO) "" else "${l.status} "}${l.name}: ${l.detail}")
                baseline[key(l)]?.let { appendLine("    baseline: $it") }
            }
        }
    }

    /** The lines' pictures, for the share sheet. */
    fun sharePictures(context: Context) {
        runCatching {
            val dir = File(context.cacheDir, "share/pictures").apply { deleteRecursively(); mkdirs() }
            val uris = ArrayList(lines.filter { it.picture.isNotEmpty() }.map { File(shots(context), it.picture) }.filter { it.exists() }.map {
                FileProvider.getUriForFile(context, "${context.packageName}.files", it.copyTo(File(dir, it.name), overwrite = true))
            })
            if (uris.isEmpty()) return
            val send = Intent(Intent.ACTION_SEND_MULTIPLE).setType("image/png").putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(Intent.createChooser(send, "Share pictures").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** The report as a file, for the share sheet. */
    fun share(context: Context) {
        runCatching {
            val file = File(File(context.cacheDir, "share").apply { mkdirs() }, "stickerlab-debug.txt")
            file.writeText(report(context))
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(Intent.createChooser(send, "Share results").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

/** Real projects drawn with one setting after the other ([ProjectBench]): which ones, and start. */
@Composable
private fun ProjectBenchmark(context: Context) {
    // folder, title; the last edited first
    var projects by remember { mutableStateOf(listOf<Pair<File, String>>()) }
    var picked by remember { mutableStateOf(setOf<File>()) }
    var all by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        projects = withContext(Dispatchers.IO) {
            LabStore.list(context).sortedByDescending { File(it, LabStore.DOC).lastModified() }.map { it to LabStore.meta(it).title.ifBlank { it.name } }
        }
        picked = projects.take(1).mapTo(HashSet()) { it.first }
    }
    Foldout("settings/projectbench", "Benchmark my projects", Icons.Filled.Speed) {
        Note("Draws up to 24 frames of each project at its preview size, as the editor does after an edit: with every speed setting, each against the way it was drawn before. About a minute or two per project; nothing is changed or saved in them. Their names are in the results.")
        if (projects.isEmpty()) Note("No projects yet.")
        val busy = DebugRun.running != null
        for ((dir, title) in if (all) projects else projects.take(8)) Row(
            Modifier.fillMaxWidth().clickable(enabled = !busy) { picked = if (dir in picked) picked - dir else picked + dir }, verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(dir in picked, null, enabled = !busy, modifier = Modifier.padding(6.dp))
            Text(title, fontSize = 12.sp, maxLines = 1)
        }
        if (projects.size > 8) OutlinedButton({ all = !all }, modifier = Modifier.fillMaxWidth()) { Text(if (all) "Show fewer" else "Show all ${projects.size} projects", fontSize = 12.sp) }
        FilledTonalButton(
            {
                val dirs = projects.map { it.first }.filter { it in picked }
                DebugRun.start(context, listOf(projectsPart(context, dirs)))
            },
            enabled = !busy && picked.isNotEmpty(), modifier = Modifier.fillMaxWidth(),
        ) { Text("Benchmark ${picked.size} project${if (picked.size == 1) "" else "s"} with every setting", fontSize = 12.sp) }
    }
}

/** The tick at the left of a run ([keys]: one, or a whole section's). */
@Composable
private fun PickBox(context: Context, keys: List<String>, name: String) {
    val on = keys.count { it in DebugRun.picked }
    androidx.compose.material3.TriStateCheckbox(
        state = if (on == 0) androidx.compose.ui.state.ToggleableState.Off else if (on == keys.size) androidx.compose.ui.state.ToggleableState.On else androidx.compose.ui.state.ToggleableState.Indeterminate,
        onClick = { DebugRun.pick(context, keys, on < keys.size) }, enabled = DebugRun.running == null,
        modifier = Modifier.requiredSize(32.dp).semantics { contentDescription = "Select $name" },
    )
}

/** Runs the ticked ones; what is ticked in results is ticked in the list and the other way round. */
@Composable
private fun RunPicked(context: Context) {
    val n = DebugRun.picked.size
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton({ DebugRun.start(context, allParts(context), DebugRun.picked) }, enabled = DebugRun.running == null && n > 0, modifier = Modifier.weight(1f)) {
            Text(if (n == 0) "Run selected (tick some below)" else "Run selected ($n)", fontSize = 12.sp)
        }
        if (n > 0) OutlinedButton({ DebugRun.pick(context, DebugRun.picked, false) }, enabled = DebugRun.running == null) { Text("None", fontSize = 12.sp) }
    }
}

/** Runs of a section listed at once. */
private const val LISTED = 60

/** Every run there is, to tick, also those that were never run. */
@Composable
private fun ChooseRuns(context: Context) {
    Foldout("settings/debugchoose", "Choose tests to run", Icons.Filled.BugReport, defaultOpen = false) {
        var parts by remember { mutableStateOf(listOf<Pair<String, List<String>>>()) }
        androidx.compose.runtime.LaunchedEffect(Unit) {
            // (the projects are read for their names)
            parts = withContext(Dispatchers.IO) { val suite = DebugSuite(); allParts(context).map { p -> p.title to runCatching { p.cases(suite).map { it.name } }.getOrDefault(emptyList()) } }
        }
        if (parts.isEmpty()) Note("Reading the list…")
        var open by remember { mutableStateOf<String?>(null) }
        var find by remember(open) { mutableStateOf("") }
        for ((title, names) in parts) if (names.isNotEmpty()) {
            val keys = names.map { DebugRun.key(title, it) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                PickBox(context, keys, title)
                Text("$title: ${keys.count { it in DebugRun.picked }} of ${names.size}", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).clickable { open = if (open == title) null else title }.padding(vertical = 8.dp))
                Text(if (open == title) "Hide" else "Show", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { open = if (open == title) null else title }.padding(8.dp))
            }
            // (a long list: found by name, not all of it drawn at once)
            if (open == title && names.size > LISTED) androidx.compose.material3.OutlinedTextField(
                find, { find = it }, label = { Text("Find by name", fontSize = 12.sp) }, singleLine = true, keyboardOptions = com.subspace.stickerlab.ui.common.submitOptions(search = true), keyboardActions = com.subspace.stickerlab.ui.common.submitActions(), modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            )
            val found = if (open != title) emptyList() else keys.zip(names).filter { names.size <= LISTED || it.second.contains(find.trim(), ignoreCase = true) }
            for ((k, name) in found.take(LISTED)) Row(
                Modifier.fillMaxWidth().padding(start = 20.dp).clickable(enabled = DebugRun.running == null) { DebugRun.pick(context, listOf(k), k !in DebugRun.picked) }, verticalAlignment = Alignment.CenterVertically,
            ) {
                PickBox(context, listOf(k), name)
                Text(name, fontSize = 12.sp)
            }
            if (found.size > LISTED) Note("${found.size - LISTED} more: type a part of the name.")
        }
    }
}

/** A line's difference picture; a tap shows it large, to scroll around in. */
@Composable
private fun DebugPicture(file: File, name: String, run: Float) {
    var image by remember(file, run) { mutableStateOf<ImageBitmap?>(null) }
    var large by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(file, run) {
        image = withContext(Dispatchers.IO) { android.graphics.BitmapFactory.decodeFile(file.path)?.asImageBitmap() }
    }
    val shown = image ?: return
    Image(shown, "Differences of $name", Modifier.fillMaxWidth().padding(top = 4.dp).clickable { large = true }, contentScale = ContentScale.FillWidth)
    if (large) Dialog({ large = false }, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
                OutlinedButton({ large = false }) { Text("Close", fontSize = 12.sp) }
            }
            // every pixel of the sheet on two of the screen, unfiltered
            val width = with(LocalDensity.current) { (shown.width * 2).toDp() }
            val height = with(LocalDensity.current) { (shown.height * 2).toDp() }
            Box(Modifier.horizontalScroll(rememberScrollState())) {
                Image(shown, null, Modifier.requiredSize(width, height), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.None)
            }
        }
    }
}

@Composable
fun DebugSettings() {
    val context = LocalContext.current.applicationContext
    val clipboard = LocalClipboardManager.current
    androidx.compose.runtime.LaunchedEffect(Unit) { DebugRun.load(context) }
    Foldout("settings/debugrun", "Tests and benchmarks", Icons.Filled.BugReport) {
        Note("They draw test scenes of their own; only the project benchmarks read your projects (never changes them), and its results carry their titles. Close other apps and pause the preview for steady numbers; the phone's heat changes them.")
        val busy = DebugRun.running
        FilledTonalButton(
            { DebugRun.start(context, listOf(TESTS_PART, SHORTCUTS_PART, GPU_FX_PART, NEWEST_PART, BENCH_PART, NODES_PART, EFFECTS_PART)) }, enabled = busy == null, modifier = Modifier.fillMaxWidth(),
        ) { Text("Full run: everything but your projects (several minutes)", fontSize = 12.sp) }
        RunPicked(context)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton({ DebugRun.start(context, listOf(TESTS_PART)) }, enabled = busy == null, modifier = Modifier.weight(1f)) { Text("Run tests", fontSize = 12.sp) }
            FilledTonalButton({ DebugRun.start(context, listOf(BENCH_PART)) }, enabled = busy == null, modifier = Modifier.weight(1f)) { Text("Benchmarks", fontSize = 12.sp) }
        }
        FilledTonalButton(
            { DebugRun.start(context, listOf(SHORTCUTS_PART)) }, enabled = busy == null, modifier = Modifier.fillMaxWidth(),
        ) { Text("Test the new speedups (same picture? how much faster?)", fontSize = 12.sp) }
        FilledTonalButton({ DebugRun.start(context, listOf(NEWEST_PART)) }, enabled = busy == null, modifier = Modifier.fillMaxWidth()) { Text("Test today's new features (GPU = CPU?)", fontSize = 12.sp) }
        FilledTonalButton({ DebugRun.start(context, listOf(GPU_FX_PART)) }, enabled = busy == null, modifier = Modifier.fillMaxWidth()) { Text("Test the new GPU effects (1 to 2 minutes)", fontSize = 12.sp) }
        FilledTonalButton({ DebugRun.start(context, listOf(latencyPart(context))) }, enabled = busy == null, modifier = Modifier.fillMaxWidth()) { Text("Find delays: tiny 64 px frames, your 3 last projects too", fontSize = 12.sp) }
        FilledTonalButton({ DebugRun.start(context, listOf(costsPart(context))) }, enabled = busy == null, modifier = Modifier.fillMaxWidth()) { Text("Benchmark your projects: what costs the most", fontSize = 12.sp) }
        FilledTonalButton({ DebugRun.start(context, listOf(diffsPart(context))) }, enabled = busy == null, modifier = Modifier.fillMaxWidth()) { Text("Compare my projects: exact vs fast (512 and 1024 px)", fontSize = 12.sp) }
        FilledTonalButton({ DebugRun.start(context, listOf(NODES_PART)) }, enabled = busy == null, modifier = Modifier.fillMaxWidth()) { Text("Node effect benchmarks", fontSize = 12.sp) }
        OutlinedButton({ DebugRun.start(context, listOf(EFFECTS_PART)) }, enabled = busy == null, modifier = Modifier.fillMaxWidth()) { Text("Time every effect (takes minutes)", fontSize = 12.sp) }
        if (busy != null) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Running $busy", fontSize = 12.sp, modifier = Modifier.weight(1f))
            OutlinedButton({ DebugRun.stop = true }) { Text("Stop", fontSize = 12.sp) }
        }
        if (DebugRun.lines.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ clipboard.setText(AnnotatedString(DebugRun.report(context))) }, modifier = Modifier.weight(1f)) { Text("Copy all", fontSize = 12.sp) }
            OutlinedButton({ DebugRun.share(context) }, modifier = Modifier.weight(1f)) { Text("Share file", fontSize = 12.sp) }
            OutlinedButton({ DebugRun.clear(context) }, enabled = busy == null, modifier = Modifier.weight(1f)) { Text("Clear", fontSize = 12.sp) }
        }
        val pictures = DebugRun.lines.count { it.picture.isNotEmpty() }
        if (pictures > 0) OutlinedButton({ DebugRun.sharePictures(context) }, modifier = Modifier.fillMaxWidth()) { Text("Share the difference pictures ($pictures)", fontSize = 12.sp) }
        if (DebugRun.lines.isNotEmpty() || DebugRun.baseline.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ DebugRun.keepBaseline(context) }, enabled = busy == null, modifier = Modifier.weight(1f)) { Text("Keep as baseline", fontSize = 12.sp) }
            OutlinedButton({ DebugRun.dropBaseline(context) }, enabled = busy == null && DebugRun.baseline.isNotEmpty(), modifier = Modifier.weight(1f)) { Text("Drop baseline", fontSize = 12.sp) }
        }
    }
    ChooseRuns(context)
    ProjectBenchmark(context)
    for ((title, mine) in DebugRun.sections()) Foldout("settings/debuglines/$title", "Results: $title (${mine.size})", Icons.Filled.Speed, defaultOpen = title != EFFECTS) {
        DebugRun.older(mine, DebugRun.build(context)).let { if (it.isNotEmpty()) Text(it, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE5484D)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            PickBox(context, mine.map { DebugRun.key(it) }, "all of $title")
            Text("All ${mine.size}", fontSize = 12.sp)
        }
        // (every effect: the slowest here, all of them in the copied / shared results)
        for (l in if (title == EFFECTS) mine.take(60) else mine) Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PickBox(context, listOf(DebugRun.key(l)), l.name)
                if (l.status != DebugSuite.Status.INFO) Text(
                    l.status.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 6.dp),
                    color = when (l.status) { DebugSuite.Status.PASS -> Color(0xFF2E9E6B); DebugSuite.Status.FAIL -> Color(0xFFE5484D); else -> MaterialTheme.colorScheme.onSurfaceVariant },
                )
                Text(l.name, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text("%.1f s".format(l.seconds), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(l.detail, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            DebugRun.baseline[DebugRun.key(l)]?.let { Text("baseline: $it", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary) }
            if (l.picture.isNotEmpty()) DebugPicture(File(DebugRun.shots(context), l.picture), l.name, l.seconds)
        }
    }
}
