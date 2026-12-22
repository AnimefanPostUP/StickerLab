package com.subspace.stickerlab.ui.home

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.subspace.stickerlab.ui.editor.Foldout

/** The Debug tab is in the debug and preview apps, not in a release. */
fun showsDebugTab(context: Context): Boolean = context.packageName.endsWith(".debug") || context.packageName.endsWith(".preview")

/** A finished line of a run. */
private class DebugLine(val name: String, val status: DebugSuite.Status, val detail: String, val seconds: Float)

/** The run going on (or the last one): kept here, so it goes on while the settings are closed. */
private object DebugRun {
    var title by mutableStateOf("")
    var lines by mutableStateOf(listOf<DebugLine>())
    var running by mutableStateOf<String?>(null)
    var header by mutableStateOf("")
    @Volatile var stop = false
    private val main = Handler(Looper.getMainLooper())

    fun start(context: Context, name: String, cases: (DebugSuite) -> List<DebugSuite.Case>) {
        if (running != null) return
        stop = false; title = name; lines = emptyList(); running = "Starting…"
        header = header(context)
        LayerCache.updateBudget(context)
        Thread({
            try {
                val list = cases(DebugSuite())
                for ((i, c) in list.withIndex()) {
                    if (stop) break
                    main.post { running = "${i + 1}/${list.size}  ${c.name}" }
                    val t0 = System.nanoTime()
                    val r = try {
                        c.run()
                    } catch (e: Throwable) {
                        DebugSuite.Result(DebugSuite.Status.FAIL, "${e.javaClass.simpleName}: ${e.message}")
                    }
                    val line = DebugLine(c.name, r.status, r.detail, (System.nanoTime() - t0) / 1e9f)
                    main.post { lines = lines + line }
                }
            } finally {
                LayerCache.clear()
                main.post { running = null }
            }
        }, "debug-run").start()
    }

    private fun header(context: Context): String {
        val app = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
        val heat = context.getSystemService(PowerManager::class.java)?.currentThermalStatus ?: -1
        return "Sticker Lab $app, ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} (${android.os.Build.SOC_MODEL}), Android ${android.os.Build.VERSION.RELEASE}\n" +
            "cores ${Runtime.getRuntime().availableProcessors()}, GPU ${GpuFx.available}${GpuFx.failReason?.let { " ($it)" } ?: ""}, " +
            "native ${NativeCore.available}, layer cache ${LayerCache.available}, heat $heat"
    }

    /** What is sent back: the header and every line (benchmarks of effects slowest first). */
    fun report(): String = buildString {
        appendLine(header)
        appendLine("== $title")
        val shown = if (title == EFFECTS) lines.sortedByDescending { it.detail.substringBefore(' ').replace(',', '.').toFloatOrNull() ?: 0f } else lines
        for (l in shown) appendLine("${if (l.status == DebugSuite.Status.INFO) "" else "${l.status} "}${l.name}: ${l.detail}")
        if (lines.any { it.status == DebugSuite.Status.FAIL }) appendLine("${lines.count { it.status == DebugSuite.Status.FAIL }} FAILED")
    }
}

private const val TESTS = "Tests"
private const val BENCH = "Benchmarks"
private const val EFFECTS = "Every effect"

@Composable
fun DebugSettings() {
    val context = LocalContext.current.applicationContext
    val clipboard = LocalClipboardManager.current
    val share = LocalContext.current
    Foldout("settings/debugrun", "Tests and benchmarks", Icons.Filled.BugReport) {
        Note("They draw test scenes of their own (your projects are not read). Close other apps and pause the preview for steady numbers; the phone's heat changes them.")
        val busy = DebugRun.running
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton({ DebugRun.start(context, TESTS) { it.tests() } }, enabled = busy == null, modifier = Modifier.weight(1f)) { Text("Run tests", fontSize = 12.sp) }
            FilledTonalButton({ DebugRun.start(context, BENCH) { it.benchmarks() } }, enabled = busy == null, modifier = Modifier.weight(1f)) { Text("Benchmarks", fontSize = 12.sp) }
        }
        OutlinedButton({ DebugRun.start(context, EFFECTS) { it.effects() } }, enabled = busy == null, modifier = Modifier.fillMaxWidth()) { Text("Time every effect (takes minutes)", fontSize = 12.sp) }
        if (busy != null) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Running $busy", fontSize = 12.sp, modifier = Modifier.weight(1f))
            OutlinedButton({ DebugRun.stop = true }) { Text("Stop", fontSize = 12.sp) }
        }
        if (DebugRun.lines.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ clipboard.setText(AnnotatedString(DebugRun.report())) }, modifier = Modifier.weight(1f)) { Text("Copy results", fontSize = 12.sp) }
            OutlinedButton({
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, DebugRun.report())
                runCatching { share.startActivity(Intent.createChooser(send, "Share results")) }
            }, modifier = Modifier.weight(1f)) { Text("Share", fontSize = 12.sp) }
        }
    }
    if (DebugRun.lines.isNotEmpty()) Foldout("settings/debuglines", "Results: ${DebugRun.title}", Icons.Filled.Speed) {
        for (l in DebugRun.lines) Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (l.status != DebugSuite.Status.INFO) Text(
                    l.status.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 6.dp),
                    color = when (l.status) { DebugSuite.Status.PASS -> Color(0xFF2E9E6B); DebugSuite.Status.FAIL -> Color(0xFFE5484D); else -> MaterialTheme.colorScheme.onSurfaceVariant },
                )
                Text(l.name, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text("%.1f s".format(l.seconds), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(l.detail, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
