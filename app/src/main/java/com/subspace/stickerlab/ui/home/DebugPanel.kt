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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.GpuFx
import com.subspace.stickerlab.anim.LayerCache
import com.subspace.stickerlab.anim.NativeCore
import com.subspace.stickerlab.bench.DebugSuite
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

private val TESTS_PART = DebugPart(TESTS) { it.tests() }
private val BENCH_PART = DebugPart(BENCH) { it.benchmarks() }
private val SHORTCUTS_PART = DebugPart(SHORTCUTS) { it.shortcuts() + it.fastGpu() }
private val EFFECTS_PART = DebugPart(EFFECTS) { it.effects() }
private val NODES_PART = DebugPart(NODES) { it.nodeBenchmarks() }
private fun diffsPart(context: Context) = DebugPart(DIFFS) { projectDifferences(context) }
private fun costsPart(context: Context) = DebugPart(COSTS) { it.projectBenchmarks(context) }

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
    @Volatile var stop = false
    private val main = Handler(Looper.getMainLooper())
    private var loaded = false

    private fun saved(context: Context) = File(context.filesDir, "debug-results.tsv")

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

    fun start(context: Context, parts: List<DebugPart>) {
        if (running != null) return
        stop = false; running = "Starting…"
        header = header(context)
        val build = build(context)
        // the sections run again start over; the others stay
        var all = lines.filter { l -> parts.none { it.title == l.section } }
        drop(context, lines - all.toSet())
        lines = all
        LayerCache.updateBudget(context)
        Thread({
            try {
                val suite = DebugSuite()
                for (part in parts) {
                    val list = part.cases(suite)
                    for ((i, c) in list.withIndex()) {
                        if (stop) break
                        main.post { running = "${part.title} ${i + 1}/${list.size}  ${c.name}" }
                        // on disk before it runs: a crash of the app then names the line it was in
                        save(context, all + DebugLine(part.title, c.name, DebugSuite.Status.FAIL, "did not finish (the app ended here)", 0f, build = build))
                        val t0 = System.nanoTime()
                        val r = try {
                            c.run()
                        } catch (e: Throwable) {
                            DebugSuite.Result(DebugSuite.Status.FAIL, "${e.javaClass.simpleName}: ${e.message}")
                        }
                        val seconds = (System.nanoTime() - t0) / 1e9f
                        all = all + DebugLine(part.title, c.name, r.status, r.detail, seconds, keep(context, part.title, c.name, r.picture), build)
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

    fun key(l: DebugLine) = "${l.section}/${flat(l.name)}"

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
            "native ${NativeCore.available}, layer cache ${LayerCache.available}, heat $heat"
    }

    /** The sections in their order, those that have lines (effects slowest first). */
    fun sections(): List<Pair<String, List<DebugLine>>> = listOf(TESTS, SHORTCUTS, DIFFS, PROJECTS, COSTS, BENCH, NODES, EFFECTS).mapNotNull { title ->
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
                DebugRun.start(context, listOf(DebugPart(PROJECTS) { ProjectBench(dirs).cases() }))
            },
            enabled = !busy && picked.isNotEmpty(), modifier = Modifier.fillMaxWidth(),
        ) { Text("Benchmark ${picked.size} project${if (picked.size == 1) "" else "s"} with every setting", fontSize = 12.sp) }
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
            { DebugRun.start(context, listOf(TESTS_PART, SHORTCUTS_PART, BENCH_PART, costsPart(context), NODES_PART, EFFECTS_PART)) }, enabled = busy == null, modifier = Modifier.fillMaxWidth(),
        ) { Text("Full run: everything (takes several minutes)", fontSize = 12.sp) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton({ DebugRun.start(context, listOf(TESTS_PART)) }, enabled = busy == null, modifier = Modifier.weight(1f)) { Text("Run tests", fontSize = 12.sp) }
            FilledTonalButton({ DebugRun.start(context, listOf(BENCH_PART)) }, enabled = busy == null, modifier = Modifier.weight(1f)) { Text("Benchmarks", fontSize = 12.sp) }
        }
        FilledTonalButton(
            { DebugRun.start(context, listOf(SHORTCUTS_PART)) }, enabled = busy == null, modifier = Modifier.fillMaxWidth(),
        ) { Text("Test the new speedups (same picture? how much faster?)", fontSize = 12.sp) }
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
    ProjectBenchmark(context)
    for ((title, mine) in DebugRun.sections()) Foldout("settings/debuglines/$title", "Results: $title (${mine.size})", Icons.Filled.Speed, defaultOpen = title != EFFECTS) {
        DebugRun.older(mine, DebugRun.build(context)).let { if (it.isNotEmpty()) Text(it, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE5484D)) }
        // (every effect: the slowest here, all of them in the copied / shared results)
        for (l in if (title == EFFECTS) mine.take(60) else mine) Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
