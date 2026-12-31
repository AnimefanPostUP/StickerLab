package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** What an element's effects work on ([RenderSteps]), and whether it is drawn before or after its children. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class RenderStepsTest {
    private val n = 128
    private val red = 0xFFE02020.toInt(); private val green = 0xFF20C020.toInt()

    private fun box(id: String, color: Int, size: Float, x: Float = 0.5f, y: Float = 0.5f, parent: String? = null) = Element(
        id = id, kind = ElementKind.SHAPE, parentId = parent, transform = Transform(x = x, y = y, size = size),
        shapeColors = mapOf("fill" to color, "stroke" to color),
    )
    private val gray = Effect.create(EffectType.ADJUST).let { it.copy(id = "gray", params = it.params + ("saturation" to -1f)) }

    private fun shot(vararg els: Element, frame: Int = 2, change: (AnimDoc) -> AnimDoc = { it }): Bitmap =
        FrameRenderer(n, allowGpu = false).render(ImageSource { null }, change(AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 8), elements = els.toList())), frame, 8)

    private fun Bitmap.at(x: Float, y: Float) = getPixel((x * n).toInt(), (y * n).toInt())
    private fun isGray(c: Int) = Color.alpha(c) > 200 && abs(Color.red(c) - Color.green(c)) < 12 && abs(Color.green(c) - Color.blue(c)) < 12
    /** The middle (the child in front of its parent) and a place where there is only the parent. */
    private fun look(b: Bitmap) = listOf(b.at(0.5f, 0.5f), b.at(0.3f, 0.5f)).map(::isGray)

    @Test fun whatTheEffectsWorkOn() {
        val p = box("p", red, 0.7f); val c = box("c", green, 0.2f, parent = "p")
        assertEquals(listOf(false, false), look(shot(p, c)))
        assertEquals(listOf(false, true), look(shot(p.copy(mods = listOf(gray)), c)))
        assertEquals(listOf(true, false), look(shot(p.copy(mods = listOf(gray), renderStep = RenderStep.CHILDREN), c)))
        assertEquals(listOf(true, true), look(shot(p.copy(mods = listOf(gray), renderStep = RenderStep.TOGETHER), c)))
        // the effect's own render anchor goes before the element's; one effect at each step
        assertEquals(listOf(true, false), look(shot(p.copy(mods = listOf(gray.copy(renderStep = RenderStep.CHILDREN))), c)))
        assertEquals(listOf(false, true), look(shot(p.copy(mods = listOf(gray.copy(renderStep = RenderStep.OWN)), renderStep = RenderStep.TOGETHER), c)))
        // without children: always its own picture; switched off: as without
        assertTrue(isGray(shot(p.copy(mods = listOf(gray), renderStep = RenderStep.TOGETHER)).at(0.5f, 0.5f)))
        assertTrue(shot(p, c).sameAs(shot(p.copy(mods = listOf(gray.copy(on = false)), renderStep = RenderStep.TOGETHER), c)))
        // a folder: its content, and nothing beside it; in a group in a group
        val f = Element(id = "f", kind = ElementKind.FOLDER, mods = listOf(gray), renderStep = RenderStep.CHILDREN)
        assertEquals(listOf(true, false), look(shot(p, f, c.copy(parentId = "f"))))
        assertEquals(listOf(true, true), look(shot(f, p.copy(parentId = "f", mods = listOf(gray), renderStep = RenderStep.CHILDREN), c)))
    }

    @Test fun nothingElseMoves() {
        // an effect that changes nothing: the way through one picture leaves the scene as it was, also in front, behind and blended
        val still = Effect.create(EffectType.ADJUST).copy(id = "still")
        val p = box("p", red, 0.5f); val a = box("a", green, 0.3f, 0.7f, parent = "p"); val b = box("b", 0xFF2040E0.toInt(), 0.3f, 0.3f, parent = "p").withZ(-1)
        val want = shot(p, a, b)
        for (step in RenderStep.entries) assertTrue("$step", off(want, shot(p.copy(mods = listOf(still), renderStep = step), a, b)) == 0)
        // through a camera that moved and turned
        val cam = { d: AnimDoc -> d.copy(camera = d.camera.copy(lens = mapOf("zoom" to 1.3f, "panX" to 0.1f, "roll" to 20f, "fov" to 40f, "spread" to 1f))) }
        val seen = shot(p, a, b, change = cam)
        assertTrue(off(want, seen) > 100)
        for (step in RenderStep.entries) off(seen, shot(p.copy(mods = listOf(still), renderStep = step), a, b, change = cam)).let { assertTrue("$step: $it", it < n * n / 100) }
    }

    @Test fun beforeOrAfter() {
        val p = box("p", red, 0.7f); val c = box("c", green, 0.2f, parent = "p")
        assertEquals(green, shot(p, c).at(0.5f, 0.5f)); assertEquals(red, shot(p.copy(drawsAfter = true), c).at(0.5f, 0.5f))
        val d = AnimDoc(elements = listOf(p.copy(drawsAfter = true), c, box("b", green, 0.2f, parent = "p").withZ(-2)))
        assertEquals(listOf("b", "c", "p"), d.drawOrder().map { it.id })
    }

    @Test fun effectsThatReachOut() {
        val p = Element(id = "p", kind = ElementKind.GROUP, transform = Transform(x = 0.5f, y = 0.5f), renderStep = RenderStep.CHILDREN)
        val c = box("c", green, 0.3f, parent = "p").let { it.copy(motion = it.motion.copy(on = true, spin = Fx(true, 0.5f, 1), hover = Fx(true, 0.8f, 1))) }
        for (type in listOf(EffectType.GLOW, EffectType.OUTLINE, EffectType.SHADOW, EffectType.WAVE, EffectType.AFTERIMAGE, EffectType.MOTION_BLUR, EffectType.BLUR)) {
            val fx = Effect.create(type)
            val group = shot(p.copy(mods = listOf(fx)), c); val alone = shot(p, c.copy(mods = listOf(fx)))
            assertTrue("$type does something", off(shot(p, c), group) > 20)
            System.getenv("SHEET_DIR")?.let { dir -> for ((k, b) in listOf("g" to group, "a" to alone)) java.io.File(dir, "step-$type-$k.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        }
    }

    private fun off(a: Bitmap, b: Bitmap): Int {
        val x = IntArray(n * n); val y = IntArray(n * n)
        a.getPixels(x, 0, n, 0, 0, n, n); b.getPixels(y, 0, n, 0, 0, n, n)
        return x.indices.count { i -> (0..3).any { abs(((x[i] ushr (it * 8)) and 255) - ((y[i] ushr (it * 8)) and 255)) > 6 } }
    }
}
