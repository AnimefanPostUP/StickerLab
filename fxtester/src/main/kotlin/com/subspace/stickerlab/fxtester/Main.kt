package com.subspace.stickerlab.fxtester

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.foundation.Canvas as UiCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.subspace.stickerlab.anim.BitmapLayer
import com.subspace.stickerlab.anim.GenReg
import com.subspace.stickerlab.anim.ModContext
import com.subspace.stickerlab.anim.ModRenderer
import com.subspace.stickerlab.anim.extFx
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.VisualMod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import androidx.compose.ui.graphics.Color as UiColor

private const val SIZE = 420
private const val LOOP_MS = 2400L

private fun testSticker(): Bitmap {
    val b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
    val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG); val k = SIZE / 160f
    p.color = Color.WHITE; c.drawOval(30f * k, 40f * k, 130f * k, 130f * k, p)
    p.color = Color.rgb(255, 140, 40); c.drawOval(36f * k, 46f * k, 124f * k, 124f * k, p)
    p.color = Color.BLACK; c.drawCircle(65f * k, 78f * k, 6f * k, p); c.drawCircle(95f * k, 78f * k, 6f * k, p)
    p.color = Color.rgb(60, 120, 255); c.drawRect(60f * k, 100f * k, 100f * k, 110f * k, p)
    return b
}

/** A picture fitted into the preview square (transparent around). */
private fun fitted(src: Bitmap): Bitmap {
    val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
    val s = minOf(SIZE * 0.8f / src.width, SIZE * 0.8f / src.height)
    val w = src.width * s; val h = src.height * s
    Canvas(out).drawBitmap(src, null, RectF((SIZE - w) / 2, (SIZE - h) / 2, (SIZE + w) / 2, (SIZE + h) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
    return out
}

private fun alphaBounds(b: Bitmap): RectF {
    val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
    var x0 = b.width; var y0 = b.height; var x1 = 0; var y1 = 0
    for (y in 0 until b.height) for (x in 0 until b.width) if (px[y * b.width + x] ushr 24 > 8) { if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y }
    return if (x1 <= x0) RectF(0f, 0f, b.width.toFloat(), b.height.toFloat()) else RectF(x0.toFloat(), y0.toFloat(), x1.toFloat(), y1.toFloat())
}

/** One frame: the effect [m] on [src] at loop time [t]. Never throws (the error text comes back instead). */
private fun render(src: Bitmap, bounds: RectF, m: VisualMod, t: Float, mr: ModRenderer): Pair<Bitmap?, String?> = try {
    val ctx = ModContext(
        SIZE, SIZE, t, SIZE.toFloat(), BitmapLayer(src.copy(Bitmap.Config.ARGB_8888, true)),
        PointF(bounds.centerX(), bounds.centerY()), maxOf(bounds.width(), bounds.height()) / 2f, bounds,
        drawBase = { _, c, p -> c.drawBitmap(src, 0f, 0f, p) },
    )
    val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
    mr.apply(listOf(m), ctx).draw(Canvas(out), 0f, 0f, null)
    out to null
} catch (e: Throwable) { null to "$e\n" + e.stackTrace.take(6).joinToString("\n") }

/** `--shot <png>`: renders every effect once at t=0.4 into a contact sheet and exits (no window). */
private fun shot(path: String) {
    val specs = GenReg().apply { extFx() }.out.map { it.spec }
    val src = testSticker(); val b = alphaBounds(src); val mr = ModRenderer(SIZE, SIZE)
    val sheet = Bitmap.createBitmap(SIZE * maxOf(1, specs.size), SIZE, Bitmap.Config.ARGB_8888)
    val sc = Canvas(sheet); val bgp = Paint().apply { color = Color.rgb(70, 70, 70) }
    for ((k, s) in specs.withIndex()) {
        val (f, e) = render(src, b, VisualMod.create(s.type), 0.4f, mr)
        println("${s.label}: " + (e ?: "ok"))
        sc.drawRect(k * SIZE.toFloat(), 0f, (k + 1f) * SIZE, SIZE.toFloat(), bgp)
        f?.let { sc.drawBitmap(it, k * SIZE.toFloat(), 0f, null) }
    }
    File(path).outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
}

fun main(args: Array<String>) {
    if (args.size == 2 && args[0] == "--shot") { shot(args[1]); return }
    application {
        val specs = remember { GenReg().apply { extFx() }.out.map { it.spec } }
    Window(onCloseRequest = ::exitApplication, title = "FX Tester") {
        MaterialTheme(colorScheme = darkColorScheme()) { Surface(Modifier.fillMaxSize()) { Tester(specs) } }
    }
    }
}

@Composable
private fun Tester(specs: List<com.subspace.stickerlab.data.ModSpec>) {
    var sel by remember { mutableStateOf(specs.firstOrNull()) }
    var mod by remember(sel) { mutableStateOf(sel?.let { VisualMod.create(it.type) }) }
    var playing by remember { mutableStateOf(true) }
    var t by remember { mutableStateOf(0f) }
    var src by remember { mutableStateOf(testSticker()) }
    var bg by remember { mutableStateOf(0) }
    var frame by remember { mutableStateOf<Bitmap?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var ms by remember { mutableStateOf(0L) }
    val mr = remember { ModRenderer(SIZE, SIZE) }
    val bounds = remember(src) { alphaBounds(src) }

    LaunchedEffect(playing) {
        var last = System.nanoTime()
        while (playing) {
            val now = System.nanoTime(); t = (t + (now - last) / 1e6f / LOOP_MS) % 1f; last = now; delay(16)
        }
    }
    LaunchedEffect(mod, t, src) {
        val m = mod ?: return@LaunchedEffect
        val t0 = System.nanoTime()
        val r = withContext(Dispatchers.Default) { render(src, bounds, m, t, mr) }
        ms = (System.nanoTime() - t0) / 1_000_000
        if (r.first != null) frame = r.first
        err = r.second
    }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(220.dp).fillMaxHeight().padding(8.dp)) {
            Text("Effects (${specs.size})", style = MaterialTheme.typography.titleSmall)
            if (specs.isEmpty()) Text("None. Add files to anim/ext/ and restart.", style = MaterialTheme.typography.bodySmall)
            LazyColumn {
                items(specs) { s ->
                    Text(
                        s.label, Modifier.fillMaxWidth().clickable { sel = s; t = 0f }
                            .background(if (s == sel) MaterialTheme.colorScheme.primaryContainer else UiColor.Transparent).padding(6.dp),
                    )
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(SIZE.dp, SIZE.dp)) {
                UiCanvas(Modifier.fillMaxSize()) {
                    val cell = 20f
                    for (j in 0 until (size.height / cell).toInt() + 1) for (i in 0 until (size.width / cell).toInt() + 1) {
                        val c = when (bg) { 0 -> if ((i + j) % 2 == 0) UiColor(0xFF3A3A3A) else UiColor(0xFF4A4A4A); 1 -> UiColor.Black; 2 -> UiColor.White; else -> UiColor(0xFF2E7D32) }
                        drawRect(c, Offset(i * cell, j * cell), Size(cell, cell))
                    }
                }
                frame?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), filterQuality = FilterQuality.Medium) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button({ playing = !playing }) { Text(if (playing) "Pause" else "Play") }
                Slider(t, { t = it; playing = false }, Modifier.width(260.dp))
                Text("t=%.2f  %d ms".format(t, ms))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ bg = (bg + 1) % 4 }) { Text("Background") }
                OutlinedButton({
                    val d = FileDialog(null as Frame?, "Sticker picture", FileDialog.LOAD).apply { isVisible = true }
                    if (d.file != null) File(d.directory, d.file).readBytes().let { BitmapFactory.decodeByteArray(it, 0, it.size) }?.let { src = fitted(it) }
                }) { Text("Open picture…") }
                OutlinedButton({ src = testSticker() }) { Text("Test sticker") }
            }
            err?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
        val m = mod
        Column(Modifier.width(280.dp).fillMaxHeight().padding(8.dp).verticalScroll(rememberScrollState())) {
            if (m != null) {
                Text(m.spec.label, style = MaterialTheme.typography.titleSmall)
                Text(m.spec.description, style = MaterialTheme.typography.bodySmall)
                for (p in m.spec.params) {
                    if (p.visible?.invoke { k -> m.p(k) } == false) continue
                    val v = m.p(p.key)
                    Text("${p.label}: " + (if (p.kind == ParamKind.CHOICE) p.options.getOrNull(v.toInt()) ?: "" else "%.2f".format(v)), style = MaterialTheme.typography.labelMedium)
                    Slider(
                        v, { mod = m.copy(params = m.params + (p.key to if (p.kind == ParamKind.FLOAT) it else Math.round(it).toFloat())) },
                        valueRange = p.min..p.max,
                        steps = if (p.kind == ParamKind.FLOAT) 0 else (p.max - p.min).toInt() - 1,
                    )
                }
                TextButton({ mod = VisualMod.create(m.type) }) { Text("Reset settings") }
            }
        }
    }
}
