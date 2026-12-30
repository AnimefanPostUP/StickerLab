package com.subspace.stickerlab.anim

import android.graphics.*
import com.subspace.stickerlab.data.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/** Backgrounds that are moved by the elements in front of them ([Movers]). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class MoversTest {
    private val s = 240
    /** An L: its lower right corner is empty. */
    private val pic = PreparedImage(Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).also { b ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF4060.toInt() }
        Canvas(b).apply { drawRoundRect(5f, 5f, 40f, 95f, 10f, 10f, p); drawRoundRect(5f, 60f, 95f, 95f, 10f, 10f, p) }
    }, null)
    private val src = ImageSource { pic }
    private val orbit = MotionSettings(orbit = Fx(true, 0.6f, 1, 1f))

    private fun el(motion: MotionSettings, id: String = "a", x: Float = 0.5f) = Element(id = id, image = "a.png", transform = Transform(x = x, y = 0.5f, scale = 0.35f), motion = motion)
    private fun back(m: Effect) = Element(id = "bg", kind = ElementKind.BACKGROUND, mods = listOf(m.copy(id = "m")))
    private fun draw(doc: AnimDoc, f: Int) = FrameRenderer(s, allowGpu = false).render(src, doc, f)
    private fun px(b: Bitmap) = IntArray(s * s).also { b.getPixels(it, 0, s, 0, 0, s, s) }
    private fun far(a: IntArray, b: IntArray) = a.indices.sumOf { i -> (0..2).sumOf { k -> abs(((a[i] shr 8 * k) and 255) - ((b[i] shr 8 * k) and 255)) }.toLong() } / (a.size * 3f)
    /** The background alone: the element in front hidden to the eye only. */
    private fun doc(m: Effect, motion: MotionSettings) = AnimDoc(elements = listOf(back(m), el(motion).let { it.copy(transform = it.transform.copy(opacity = 0f)) }))

    private fun variants() = listOf(EffectType.SIM_WAVES_BG, EffectType.SIM_SMOKE_BG, EffectType.SIM_INK_BG).flatMap { t ->
        val m = Effect.create(t)
        listOf(m.spec.label to m) + FxVariants.of(t, emptyList()).drop(1).map { it.name to FxVariants.apply(m, it) }
    }

    @Test fun movementShows() {
        for ((name, m) in variants()) {
            val still = px(draw(doc(m, MotionSettings()), 7)); val moved = px(draw(doc(m, orbit), 7)); val off = px(draw(doc(m.copy(params = m.params + ("react" to 0f)), orbit), 7))
            val d = far(still, moved)
            println("%-20s moved %.2f, off %.2f".format(name, d, far(still, off)))
            assertTrue("$name is not moved: $d", d > 1f)
            assertArrayEquals("$name, off", still, off)
        }
        // only the others: the element the effect is on does not count
        val m = Effect.create(EffectType.SIM_WAVES_BG)
        fun own(react: Int) = px(draw(AnimDoc(elements = listOf(el(orbit).copy(mods = listOf(m.copy(id = "m", params = mapOf("react" to react.toFloat(), "source" to 6f)))))), 7))
        val moves = Movers.elements(AnimDoc(elements = listOf(el(orbit), el(orbit, "b"))), "a", Movers.OWN).map { it.id }
        assertEquals(listOf("a"), moves)
        assertEquals(listOf("b"), Movers.elements(AnimDoc(elements = listOf(el(orbit), el(orbit, "b"))), "a", Movers.OTHERS).map { it.id })
        assertTrue(far(own(Movers.OTHERS), own(Movers.OWN)) > 0.5f)
    }

    @Test fun littleMovementMakesLittleWaves() {
        val m = Effect.create(EffectType.SIM_WAVES_BG).copy(params = mapOf("source" to 6f))
        fun by(a: Float) = far(px(draw(doc(m, MotionSettings()), 7)), px(draw(doc(m, MotionSettings(orbit = Fx(true, a, 1, 1f))), 7)))
        val little = by(0.03f); val much = by(0.6f)
        println("a little $little, much $much")
        assertTrue("$little $much", little < much / 3 && much > 1f)
    }

    /** A chosen element moves it, also one that is hidden; the others do not. */
    @Test fun aChosenElementMovesIt() {
        val m = Effect.create(EffectType.SIM_WAVES_BG).copy(id = "m", params = mapOf("source" to 6f, "react" to Movers.CHOSEN.toFloat()))
        fun by(chosen: String?, a: MotionSettings, b: MotionSettings, on: Boolean = true) =
            px(draw(AnimDoc(elements = listOf(back(m.copy(cutElement = chosen))) + listOf(el(a), el(b, "b")).map { it.copy(transform = it.transform.copy(opacity = 0f), visible = on) }), 7))
        val flat = by("a", MotionSettings(), MotionSettings())
        assertTrue(far(flat, by("a", orbit, MotionSettings())) > 1f)
        assertTrue(far(flat, by("a", orbit, MotionSettings(), on = false)) > 1f)
        assertArrayEquals(flat, by("b", orbit, MotionSettings()))
        assertArrayEquals(flat, by(null, orbit, MotionSettings()))
    }

    /** "Stronger when faster": the wave grows with the way and with the speed, more than the movement does. */
    @Test fun fasterMakesStrongerWaves() {
        fun by(way: Float, turns: Int, faster: Float) = Effect.create(EffectType.SIM_WAVES_BG).copy(params = mapOf("source" to 6f, "push" to 1f, "faster" to faster)).let { m ->
            (0..3).map { f -> far(px(draw(doc(m, MotionSettings()), 0)), px(draw(doc(m, MotionSettings(orbit = Fx(true, way, turns, 1f))), f * 6))) }.average()
        }
        val near = by(0.2f, 1, 1f); val wide = by(0.6f, 1, 1f); val quick = by(0.2f, 3, 1f)
        val plain = by(0.2f, 1, 0f); val plainWide = by(0.6f, 1, 0f)
        println("faster: near $near, wide $wide, quick $quick; off: near $plain, wide $plainWide")
        assertTrue(wide > 2 * near && quick > 2 * near && wide / near > 1.3f * plainWide / plain)
    }

    @Test fun theLoopCloses() {
        for ((name, m) in variants().filter { it.first in setOf("Only the wake", "Stirred mist", "Dust trail", "Dragged stripes") }) {
            val d = doc(m, orbit); val n = d.output.frames
            val steps = listOf(-2, -1, 0, 1).map { far(px(draw(d, Math.floorMod(it, n))), px(draw(d, Math.floorMod(it + 1, n)))) }
            println("$name: $steps")
            assertTrue("$name $steps", steps[1] < 1.4f * maxOf(steps[0], steps[3]) + 0.2f && steps[2] < 1.4f * maxOf(steps[0], steps[3]) + 0.2f)
        }
    }

    /** A kept layer of the background is drawn anew when the element in front moves another way, not when it looks another way. */
    @Test fun itsKeyFollowsTheMovement() {
        val m = Effect.create(EffectType.SIM_WAVES_BG)
        fun key(mo: MotionSettings, react: Float = 1f, mods: List<Effect> = emptyList()) = ElementKeys(AnimDoc(elements = listOf(back(m.copy(params = mapOf("react" to react))), el(mo).copy(mods = mods)))).key("bg")
        assertNotEquals(key(orbit), key(MotionSettings()))
        assertEquals(key(orbit), key(orbit, mods = listOf(Effect("g", EffectType.GLOW))))
        assertEquals(key(orbit, 0f), key(MotionSettings(), 0f))
    }

    @Test fun pictures() {
        val dir = System.getenv("SHEET_DIR") ?: return
        val list = variants() + listOf(EffectType.SIM_WATER, EffectType.SIM_WAVES).map { t -> "On it: " + t.name to FxVariants.apply(Effect.create(t), FxVariants.of(t, emptyList()).last()) }
        for ((page, part) in list.chunked(7).withIndex()) {
            val sheet = Bitmap.createBitmap(5 * s, part.size * s, Bitmap.Config.ARGB_8888); val c = Canvas(sheet)
            c.drawColor(0xFF50545E.toInt())
            val p = Paint().apply { color = Color.YELLOW; textSize = 13f }
            part.forEachIndexed { y, (name, m) ->
                val d = if (name.startsWith("On it")) AnimDoc(elements = listOf(el(orbit).copy(mods = listOf(m.copy(id = "m"))))) else AnimDoc(elements = listOf(back(m), el(orbit)))
                for (x in 0 until 5) c.drawBitmap(draw(d, x * d.output.frames / 5), (x * s).toFloat(), (y * s).toFloat(), null)
                c.drawText(name, 6f, y * s + 16f, p)
            }
            File(dir, "movers$page.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 90, it) }
        }
    }
}
