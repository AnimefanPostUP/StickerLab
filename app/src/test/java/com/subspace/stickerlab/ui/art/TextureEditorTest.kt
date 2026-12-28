package com.subspace.stickerlab.ui.art

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.art.ArtDoc
import com.subspace.stickerlab.art.ArtKind
import com.subspace.stickerlab.art.ArtNode
import com.subspace.stickerlab.art.ArtOp
import com.subspace.stickerlab.art.ArtPaint
import com.subspace.stickerlab.art.ArtPlace
import com.subspace.stickerlab.art.ArtSelection
import com.subspace.stickerlab.art.ArtShape
import com.subspace.stickerlab.art.ArtShapeKind
import com.subspace.stickerlab.art.ArtStyle
import com.subspace.stickerlab.art.ArtTree
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The Shape Builder used as a finger would: tools, undo, masks, converting, saving; and its screen drawn. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class TextureEditorTest {
    private val square = ArtNode(
        id = "sq", name = "Square", kind = ArtKind.SHAPE, shape = ArtShape(ArtShapeKind.RECT, 100f, 100f, mapOf("corner" to 0f)),
        style = ArtStyle(fill = ArtPaint(color = Color.RED)), place = ArtPlace(100f, 100f),
    )

    private fun studio(vararg n: ArtNode = arrayOf(square)) = ArtStudio().also { it.open("k", ArtDoc(w = 200, h = 200, nodes = n.toList()), 2f); it.settle() }

    /** Until the worker has done all it was asked for. */
    private fun ArtStudio.settle() {
        val done = java.util.concurrent.CountDownLatch(1)
        work { done.countDown() }
        val end = System.currentTimeMillis() + 20_000
        while (done.count > 0) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(2); check(System.currentTimeMillis() < end) { "the worker hangs" } }
    }

    private fun ArtStudio.now(): Bitmap { settle(); var b: Bitmap? = null; work { b = picture(doc) }; settle(); return b!! }
    private fun ArtStudio.stroke(vararg p: Pair<Float, Float>) {
        down(p[0].first, p[0].second, 1f, 10f)
        p.drop(1).forEach { dragTo(it.first, it.second, 1f) }
        up(); settle()
    }
    private fun ArtStudio.back() { undo(); settle() }
    private fun ArtStudio.forth() { redo(); settle() }

    @Test fun paintingMakesALayerAndCanBeUndone() {
        val s = studio()
        val before = s.now()
        s.setTool(ArtTool.BRUSH); s.setColor(Color.BLUE); s.editBrush { it.copy(size = 20f, hardness = 1f, opacity = 1f, flow = 1f, grain = 0f, pressureOpacity = 0f, pressureSize = 0f, stabilize = 0f) }
        s.stroke(20f to 20f, 100f to 20f, 180f to 20f)
        assertEquals("a new layer in front of the shape", ArtKind.PIXELS, s.selected?.kind)
        assertEquals(Color.BLUE, s.now().getPixel(100, 20))
        s.stroke(100f to 100f, 100f to 180f)
        assertEquals(Color.BLUE, s.now().getPixel(100, 170))
        assertEquals("the same layer", 2, s.doc.nodes.size)
        s.back()
        assertEquals(0, s.now().getPixel(100, 170)); assertEquals(Color.BLUE, s.now().getPixel(100, 20))
        s.forth()
        assertEquals(Color.BLUE, s.now().getPixel(100, 170))
        s.back(); s.back(); s.back()
        assertTrue(before.sameAs(s.now())); assertFalse(s.ui.value.canUndo)
        s.forth(); s.forth(); s.forth()
        assertEquals(Color.BLUE, s.now().getPixel(100, 170))
    }

    @Test fun quickStrokesAreAllKept() {
        val s = studio(); s.addPixels(); s.settle()
        val before = s.now()
        s.setTool(ArtTool.BRUSH); s.setColor(Color.BLUE); s.editBrush { it.copy(size = 8f, hardness = 1f, opacity = 1f, flow = 1f, grain = 0f, pressureOpacity = 0f, pressureSize = 0f, stabilize = 0f) }
        // the worker is still busy while the finger is down again
        s.work { Thread.sleep(150) }
        for (i in 0..7) { s.down(10f, 10f + i * 20f, 1f, 10f); s.dragTo(190f, 10f + i * 20f, 1f); s.up() }
        val all = s.now()
        for (i in 0..7) assertEquals("stroke $i", Color.BLUE, all.getPixel(100, 10 + i * 20))
        for (i in 0..7) s.undo()
        assertTrue(before.sameAs(s.now()))
        for (i in 0..7) s.redo()
        assertTrue(all.sameAs(s.now()))
    }

    @Test fun aSecondFingerTakesTheStrokeBack() {
        val s = studio(); s.addPixels(); s.settle()
        val before = s.now()
        s.setTool(ArtTool.BRUSH)
        s.down(20f, 20f, 1f, 10f); s.dragTo(150f, 150f, 1f); s.cancelTouch(); s.settle()
        assertTrue(before.sameAs(s.now()))
        assertNull(s.painting)
    }

    @Test fun savedDrawingsCarryTheirPixels() {
        val s = studio()
        s.setTool(ArtTool.FILL); s.setColor(Color.GREEN)
        s.down(10f, 10f, 1f, 10f); s.up(); s.settle()
        val seen = s.now()
        assertEquals(Color.GREEN, seen.getPixel(10, 10)); assertEquals("the bucket stops at the square", Color.RED, seen.getPixel(100, 100))
        var out: ArtDoc? = null; var calls = 0
        s.save { out = it; calls++ }; s.settle(); shadowOf(Looper.getMainLooper()).idle()
        assertTrue(ArtTree.all(out!!.nodes).filter { it.kind == ArtKind.PIXELS }.all { it.pixels!!.png.isNotEmpty() })
        // opened by another studio, from the text alone
        val t = ArtStudio(); t.open("other", out!!, 2f)
        assertTrue(seen.sameAs(t.now()))
        s.save { out = it; calls++ }; s.settle(); shadowOf(Looper.getMainLooper()).idle()
        assertEquals(2, calls); assertNull("nothing changed since", out)
        // a stroke right on the reopened layer is undone to what it was
        t.setTool(ArtTool.ERASER); t.select(t.doc.nodes.last().id); t.stroke(5f to 5f, 60f to 5f)
        assertNotEquals(Color.GREEN, t.now().getPixel(30, 5)); t.back()
        assertTrue(seen.sameAs(t.now()))
    }

    @Test fun movingSizingAndTurning() {
        val s = studio()
        s.setTool(ArtTool.MOVE)
        s.stroke(100f to 100f, 130f to 100f, 140f to 110f)
        assertEquals(140f, s.selected!!.place.x, 0.01f); assertEquals(110f, s.selected!!.place.y, 0.01f)
        s.back()
        assertEquals(100f, s.selected!!.place.x, 0f)
        // the lower right corner: the shape itself grows, the upper left corner stays
        s.stroke(150f to 150f, 160f to 160f, 190f to 190f)
        val n = s.selected!!
        assertEquals(140f, n.shape!!.w, 0.01f); assertEquals(1f, n.place.scaleX, 0f); assertEquals(120f, n.place.x, 0.01f)
        s.back()
        // the turning handle, to the right: a quarter turn
        s.stroke(100f to 34f, 150f to 60f, 166f to 100f)
        assertEquals(90f, s.selected!!.place.rotation, 0.5f); assertEquals(100f, s.selected!!.place.x, 0.1f)
        // a tap beside it lets go
        s.stroke(5f to 5f); assertNull(s.selected)
        s.stroke(100f to 100f); assertEquals("sq", s.selected?.id)
    }

    @Test fun penAndPoints() {
        val s = studio(); s.select(null)
        s.setTool(ArtTool.PEN)
        for (p in listOf(20f to 20f, 80f to 20f, 80f to 80f)) s.stroke(p)
        s.stroke(20f to 20f)
        val path = s.selected!!.path!!
        assertEquals(3, path.subs.single().points.size); assertTrue(path.subs.single().closed); assertNull(s.ui.value.pen)
        s.setTool(ArtTool.POINTS)
        s.stroke(50f to 20f)
        assertEquals("a tap on the line adds a point", 4, s.selected!!.path!!.subs.single().points.size)
        s.stroke(50f to 20f, 50f to 10f, 50f to 5f)
        assertTrue(s.selected!!.path!!.subs.single().points.any { kotlin.math.abs(it.y - 5f) < 0.5f })
        s.removePoint(); s.settle()
        assertEquals(3, s.selected!!.path!!.subs.single().points.size)
        s.setTool(ArtTool.LINE)
        s.stroke(*(0..40).map { (10f + it * 4f) to (150f + 10f * kotlin.math.sin(it / 6f)) }.toTypedArray())
        assertEquals(ArtKind.PATH, s.selected!!.kind)
        assertTrue("few points: ${s.selected!!.path!!.subs[0].points.size}", s.selected!!.path!!.subs[0].points.size in 2..12)
    }

    @Test fun shapesTurnIntoPathsAndPixels() {
        val s = studio()
        val before = s.now()
        s.toPath(); assertEquals(ArtKind.PATH, s.selected!!.kind); assertEquals(Color.RED, s.now().getPixel(100, 100))
        s.toPixels(withFx = false); s.settle()
        assertEquals(ArtKind.PIXELS, s.selected!!.kind); assertEquals("sq", s.selected!!.id)
        val px = s.now()
        for (p in listOf(100 to 100, 55 to 55, 20 to 20)) assertEquals(before.getPixel(p.first, p.second), px.getPixel(p.first, p.second))
        s.back(); s.back()
        assertEquals(ArtKind.SHAPE, s.selected!!.kind)
        // with an effect painted in
        s.editNode { it.copy(fx = listOf(VisualMod(id = "o", type = ModType.OUTLINE))) }
        val fx = s.now(); s.toPixels(withFx = true); s.settle()
        assertTrue(s.selected!!.fx.isEmpty())
        val got = s.now()
        assertTrue((0..199).all { kotlin.math.abs((fx.getPixel(it, 100) ushr 24) - (got.getPixel(it, 100) ushr 24)) <= 3 })
    }

    @Test fun masksArePaintedWithEraserAndBrush() {
        val s = studio()
        s.addMask(); s.settle()
        assertTrue(s.ui.value.onMask); assertEquals(ArtTool.ERASER, s.ui.value.tool)
        s.editBrush { it.copy(size = 30f, hardness = 1f, opacity = 1f, flow = 1f, stabilize = 0f) }
        s.stroke(100f to 60f, 100f to 140f)
        assertEquals("hidden", 0, s.now().getPixel(100, 100)); assertEquals(Color.RED, s.now().getPixel(60, 100))
        assertEquals("the part is still a shape", ArtKind.SHAPE, s.selected!!.kind)
        s.back(); assertEquals(Color.RED, s.now().getPixel(100, 100))
        // from a selected area
        s.removeMask()
        s.set { it.copy(area = ArtSelection.rect(200, 200, android.graphics.RectF(50f, 50f, 100f, 150f))) }
        s.addMask(); s.settle()
        assertEquals(Color.RED, s.now().getPixel(70, 100)); assertEquals(0, s.now().getPixel(130, 100)); assertNull(s.ui.value.area)
    }

    @Test fun areasLimitPaintingAndCutPiecesOut() {
        val s = studio(); s.toPixels(false); s.settle()
        s.setTool(ArtTool.SELECT); s.set { it.copy(areaKind = ArtSelectKind.RECT) }
        s.stroke(40f to 40f, 90f to 100f, 100f to 160f)
        assertNotNull(s.ui.value.area)
        s.setColor(Color.BLUE); s.fillArea(); s.settle()
        assertEquals(Color.BLUE, s.now().getPixel(60, 60)); assertEquals(Color.RED, s.now().getPixel(130, 100))
        s.back()
        s.liftArea(cut = true); s.settle()
        assertEquals(2, s.doc.nodes.size); assertEquals(Color.RED, s.now().getPixel(70, 100))
        s.editNode { it.copy(visible = false) }
        assertEquals("cut out below", 0, s.now().getPixel(70, 100)); assertEquals(Color.RED, s.now().getPixel(130, 100))
        s.setTool(ArtTool.GRADIENT); s.addPixels(); s.settle(); s.setColor(Color.BLACK); s.stroke(0f to 0f, 199f to 0f)
        val g = s.now(); assertTrue(Color.red(g.getPixel(5, 5)) < 40 && Color.red(g.getPixel(195, 5)) > 215)
    }

    @Test fun arrangingAndCombining() {
        val round = square.copy(id = "c", name = "Round", shape = ArtShape(ArtShapeKind.ELLIPSE, 40f, 40f))
        val s = studio(square, round)
        s.combineBelow(ArtOp.SUBTRACT); s.settle()
        assertEquals(1, s.doc.nodes.size); assertTrue(s.selected!!.combine)
        assertEquals("a hole", 0, s.now().getPixel(100, 100)); assertEquals(Color.RED, s.now().getPixel(60, 60))
        s.toPath(); assertEquals(0, s.now().getPixel(100, 100))
        s.back(); s.back()
        s.duplicate(); s.settle(); assertEquals(3, s.doc.nodes.size)
        s.mergeDown(); s.settle(); assertEquals(2, s.doc.nodes.size)
        s.groupSelected(); assertTrue(s.selected!!.isGroup); s.ungroup(); s.settle(); assertEquals(2, s.doc.nodes.size)
        s.remove(); s.settle(); assertEquals("sq", s.selected?.id)
        s.cropCanvas(0f); s.settle()
        assertEquals(100, s.doc.w); assertEquals(50f, s.doc.x, 0f)
        assertEquals(Color.RED, s.now().getPixel(1, 1))
    }

    /** Every brush on one picture, to be looked at; each leaves a mark (or changes the bars under it). */
    @Test fun brushSheet() {
        val all = com.subspace.stickerlab.art.ArtBrushes.presets
        val w = 900; val row = 70
        val b = Bitmap.createBitmap(w, row * all.size, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        val c = Canvas(b); val p = android.graphics.Paint().apply { textSize = 20f; color = Color.BLACK }
        val bars = android.graphics.Paint()
        all.forEachIndexed { i, br ->
            c.drawText(br.name, 8f, i * row + 40f, p)
            for (x in 200 until w step 40) { bars.color = if (x / 40 % 2 == 0) 0xFFFFD43B.toInt() else 0xFF845EF7.toInt(); if (x > 620 || br.mode != com.subspace.stickerlab.art.ArtBrushMode.PAINT) c.drawRect(x.toFloat(), i * row + 15f, x + 40f, i * row + 55f, bars) }
        }
        all.forEachIndexed { i, br ->
            val was = Bitmap.createBitmap(b, 0, i * row, w, row).copy(Bitmap.Config.ARGB_8888, true)
            val s = com.subspace.stickerlab.art.ArtStroke(b, br.copy(size = br.size.coerceAtMost(36f)), 0xFF1971C2.toInt())
            for (k in 0..60) { val x = 200f + k * 11f; val y = i * row + 35f + 14f * kotlin.math.sin(k / 6f); val pr = 0.3f + 0.7f * kotlin.math.sin(k / 60f * Math.PI.toFloat()); if (k == 0) s.moveTo(x, y, pr) else s.lineTo(x, y, pr) }
            s.finish()
            assertFalse(br.name, was.sameAs(Bitmap.createBitmap(b, 0, i * row, w, row)))
        }
        File("build/render-check").apply { mkdirs() }.resolve("art-brushes.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    // ---- the screen ----------------------------------------------------------------------------

    private val shots = HashMap<String, Bitmap>()

    private fun shot(name: String, landscape: Boolean, prepare: (ArtStudio) -> Unit, tab: String?) {
        RuntimeEnvironment.setQualifiers(if (landscape) "w891dp-h411dp-land-xhdpi" else "w411dp-h891dp-port-xhdpi")
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        val s = studio(); prepare(s); s.settle()
        val c = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val a = c.get()
        var right = true
        a.setContent {
            MaterialTheme(darkColorScheme()) {
                androidx.compose.runtime.CompositionLocalProvider(com.subspace.stickerlab.ui.editor.LocalLandscape provides landscape) {
                    TextureEditor(
                        s, "Star", ArtScreenPrefs(right, { right = it }, 330.dp, 380.dp, 4),
                        ArtFxSource(emptyMap(), emptyMap(), {}, {}, { VisualMod.create(ModType.OUTLINE) }), {},
                    )
                }
            }
        }
        fun wait() = repeat(12) { shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(60)); s.settle() }
        wait()
        val v = a.window.decorView
        if (tab != null) { tap(v, tab); wait() }
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        File("build/render-check").apply { mkdirs() }.resolve("art-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("$name: the drawing is on the screen", (0 until b.height step 5).any { y -> (0 until b.width step 5).any { x -> b.getPixel(x, y) == Color.RED } })
        if (tab != null) shots.values.forEach { assertFalse("$name: a tab of its own", it.sameAs(b)) }
        shots[name] = b
        c.pause().stop().destroy()
    }

    /** A tap on the tab named [tab], by its place in the row of seven. */
    private fun tap(v: android.view.View, tab: String) {
        val i = listOf("Parts", "Tool", "Part", "Style", "Effects", "Depth", "Canvas").indexOf(tab)
        val d = v.resources.displayMetrics.density
        val land = v.width > v.height
        val left = if (land) v.width - 380 * d else 0f
        val x = left + (v.width - left) * (i + 0.5f) / 7f
        val y = if (land) 44 * d + 20 * d else v.height - 330 * d + 20 * d
        val t = android.os.SystemClock.uptimeMillis()
        for ((act, dt) in listOf(android.view.MotionEvent.ACTION_DOWN to 0L, android.view.MotionEvent.ACTION_UP to 40L)) {
            val e = android.view.MotionEvent.obtain(t, t + dt, act, x, y, 0)
            v.dispatchTouchEvent(e); e.recycle()
        }
    }

    private val rich: (ArtStudio) -> Unit = { s ->
        s.addShape(ArtShapeKind.STAR)
        s.editNode { it.copy(style = ArtStyle(ArtPaint(com.subspace.stickerlab.art.ArtPaintKind.LINEAR), ArtPaint(color = Color.BLACK), 4f), fx = listOf(VisualMod.create(ModType.OUTLINE)), depth = 0.4f) }
        s.groupSelected()
        s.setTool(ArtTool.BRUSH); s.setColor(0xFF4DABF7.toInt()); s.stroke(20f to 180f, 60f to 150f, 120f to 185f, 180f to 150f)
    }

    // (one test: Compose stays bound to the main thread of the first test that uses it)
    @Test fun screens() {
        shot("parts", false, rich, null)
        shot("tool", false, rich, "Tool")
        shot("part", false, { rich(it); it.setTool(ArtTool.MOVE); it.select("sq") }, "Part")
        shot("style", false, { rich(it); it.setTool(ArtTool.SHAPE); it.select("sq") }, "Style")
        shot("effects", false, { rich(it); it.select(ArtTree.all(it.doc.nodes).first { n -> n.fx.isNotEmpty() }.id) }, "Effects")
        shot("depth", false, rich, "Depth")
        shot("canvas", false, { rich(it); it.select("sq"); it.toPath(); it.setTool(ArtTool.SELECT); it.stroke(30f to 30f, 100f to 30f, 100f to 120f) }, "Canvas")
        shot("landscape", true, rich, "Part")
    }
}
