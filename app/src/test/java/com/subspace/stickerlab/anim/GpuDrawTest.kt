package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.bench.DebugSuite
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.NodeGraph
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLog

/** Whole frames by the GPU's way of drawing, in software ([GpuFx.inTests]), against the CPU's: small ones, it says nothing about speed. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class GpuDrawTest {
    private val px = 200
    private val suite = DebugSuite(px, rounds = 0)

    @Before fun on() { GpuFx.inTests(true); GpuFast.set(false, false); LayerCache.clear() }
    @After fun off() { GpuFx.inTests(false); GpuFast.set(false, false); GpuFast.always = false; FrameRenderer.minGpu = FrameRenderer.MIN_GPU }

    private fun doc(t: EffectType) = suite.doc(
        Element(id = "s", kind = ElementKind.IMAGE, motion = MotionSettings(wobble = Fx(true, 0.5f, 2), spin = Fx(true, 0.3f, 1)), mods = listOf(Effect.create(t))),
    )

    /** Share of the pixels plainly off (premultiplied). */
    private fun differ(a: Bitmap, b: Bitmap): Float {
        var n = 0
        for (y in 0 until px) for (x in 0 until px) {
            val p = a.getPixel(x, y); val q = b.getPixel(x, y); val pa = p ushr 24; val qa = q ushr 24
            if (abs(pa - qa) > 30 || listOf(0, 8, 16).any { abs(((p shr it) and 255) * pa / 255 - ((q shr it) and 255) * qa / 255) > 30 }) n++
        }
        return n * 100f / (px * px)
    }

    /** Three frames by the same renderer: what one leaves behind must not show in the next. */
    private fun frames(t: EffectType, gpu: Boolean, bare: Boolean = false): List<Bitmap> {
        val d = doc(t).updateElement("s") { if (bare) it.copy(mods = emptyList()) else it }
        return FrameRenderer(px, allowGpu = gpu).let { r -> listOf(0, 5, 9).map { r.render(suite.image, d, it, 12) } }
    }

    private fun same(t: EffectType, most: Float = 1f) {
        val bare = frames(t, false, bare = true)
        val cpu = frames(t, false); val gpu = frames(t, true)
        assertTrue("$t: ${GpuFx.failReason}", GpuFx.available)
        val off = cpu.indices.map { differ(cpu[it], gpu[it]) }
        println("$t: $off")
        assertTrue("$t changes nothing", bare.indices.any { differ(bare[it], gpu[it]) > 1f })
        assertTrue("$t: $off", off.all { it <= most })
    }

    @Test fun effectsThatReadTheLayerBack() {
        for (t in listOf(EffectType.E_INK, EffectType.INTERLACE, EffectType.STRING_ART, EffectType.WORD_FILL, EffectType.FLOCK_AWAY, EffectType.HISTOGRAM)) same(t)
    }

    @Test fun effectsOfSeveralPasses() {
        GpuFast.set(true, true); GpuFast.always = true
        // (Felt, Leather and the drips have a grain of their own there)
        for (t in listOf(EffectType.ENAMEL_PIN, EffectType.SNOW_PILE, EffectType.INFLATE, EffectType.GOOEY)) same(t)
        for (t in listOf(EffectType.FELT, EffectType.STENCIL_SPRAY, EffectType.LEATHER)) same(t, 7f)
    }

    /** What is slower with the passes is drawn as without them. */
    @Test fun theFasterWayIsKept() {
        for (t in listOf(EffectType.GOLD, EffectType.GUMMY, EffectType.FRAYED_EDGES, EffectType.STENCIL_SPRAY, EffectType.ANAMORPHIC)) {
            GpuFast.set(true, false); val old = frames(t, true)
            GpuFast.set(true, true); val now = frames(t, true)
            for (i in old.indices) assertTrue("$t", old[i].sameAs(now[i]))
        }
        assertTrue(GpuFast.passesFor(EffectType.ANAMORPHIC, 1024) && GpuFast.passesFor(EffectType.SNOW_PILE, 200))
    }

    /** The picture with bright spots makes something shine, the same on both ways (but for the bokeh's random twinkling). */
    @Test fun whatShines() {
        for (t in listOf(EffectType.ANAMORPHIC, EffectType.SHAPED_BOKEH)) {
            val d0 = doc(t).updateElement("s") { it.copy(mods = listOf(suite.shown(t))) }
            fun draw(d: com.subspace.stickerlab.data.AnimDoc) = FrameRenderer(px).render(suite.shining, d, 5, 12)
            GpuFast.set(true, false); val old = draw(d0); val bare = draw(d0.updateElement("s") { it.copy(mods = emptyList()) })
            GpuFast.set(true, true); GpuFast.always = true; val now = draw(d0); GpuFast.always = false
            System.getenv("SHEET_DIR")?.let { dir -> listOf("bare" to bare, "old" to old, "now" to now).forEach { (n, b) -> java.io.File(dir, "shine_${t}_$n.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
            println("$t: ${differ(bare, now)} shown, ${differ(old, now)} off")
            assertTrue("$t shows nothing", differ(bare, now) > 0.5f)
            assertTrue("$t", differ(old, now) < 1f)
        }
    }

    /** Node effects in a row that only recolor are one shader, and show the same as one after the other; also one that fills the whole layer. */
    @Test fun nodeEffectsInOneShader() {
        val d = com.subspace.stickerlab.bench.nodesInARow(suite)
        val fill = suite.nodeFx(NodeGraph(listOf(GNode("n", "noise"), GNode("o", NodeLib.OUTPUT)), listOf(GLink("n", "color", "o", "color")))).copy(clip = false)
        // (the invert flash and what is after it go onto the frame, not into the element's layer: two each frame)
        for ((doc, each) in listOf(d to 1, d.updateElement("s") { it.copy(mods = listOf(fill) + it.mods) } to 1, d.updateElement("s") { it.copy(mods = it.mods + Effect.create(EffectType.INVERT_FLASH) + fill) } to 2)) {
            fun draw(on: Boolean): List<Bitmap> { GpuFast.set(true, false); GpuFast.fuse = on; return FrameRenderer(px, allowGpu = true).let { r -> listOf(0, 5, 9).map { r.render(suite.image, doc, it, 12) } } }
            val was = draw(false)
            val before = GpuFuse.drawn; val refused = GpuFuse.refused
            val now = draw(true)
            assertEquals("refused", refused, GpuFuse.refused)
            println("shaders of several: ${GpuFuse.drawn - before} in 3 frames, off ${was.indices.map { differ(was[it], now[it]) }}")
            assertEquals(3 * each, GpuFuse.drawn - before)
            assertTrue(GpuFx.available && was.indices.all { differ(was[it], now[it]) <= 0.5f })
        }
    }

    /** An effect is made ready once, and draws the same after. */
    @Test fun shadersMadeReady() {
        ShaderWarm.forget()
        val fx = Effect.create(EffectType.GLOW); val d = doc(EffectType.GLOW)
        assertTrue(ShaderWarm().draw(suite.image, d, fx))
        assertTrue(ShaderWarm.isDone(fx) && !ShaderWarm().draw(suite.image, d, fx))
        val row = suite.fastGpu().single { it.name == "First frame of an effect" }.run()
        println("first frames: ${row.detail}")
        assertEquals(DebugSuite.Status.INFO, row.status)
    }

    @Test fun numbersKeptInColors() {
        assertTrue("${GpuChains.numbersOff(false)}", GpuChains.numbersOff(false)!! < 0.003f)
        assertTrue("${GpuChains.numbersOff(true)}", GpuChains.numbersOff(true)!! < 0.003f)
    }

    /** Constants a half float cannot hold came back wrong on a phone (only here as a sign of "infinitely far": 1e6, 1e9). */
    @Test fun noLargeConstantsInTheChains() {
        for ((name, src) in GpuChains.sources()) {
            val large = Regex("""\b\d{5,}\.\d*""").findAll(src).map { it.value.toDouble() }.filter { it > 65504 }.toList()
            assertEquals(name, emptyList<Double>(), large)
        }
    }

    @Test fun depthSlicesDrawnOnce() {
        val rows = suite.fastGpu().filter { it.name.startsWith("Depth slices") && "1024" !in it.name }
        assertEquals(1, rows.size)
        for (c in rows) c.run().let { println("${c.name}: ${it.detail}"); assertEquals(c.name + ": " + it.detail, DebugSuite.Status.PASS, it.status) }
    }

    @Test fun debugRowsOfTheNewEffects() {
        val wrong = suite.gpuEffects().filter { "1024" !in it.name }.mapNotNull { c -> c.run().takeIf { it.status != DebugSuite.Status.PASS }?.let { "${c.name}: ${it.detail}" } }
        assertEquals(emptyList<String>(), wrong)
    }

    /** An effect that fails is left out of the frame without a word. */
    @Test fun noEffectFails() {
        FrameRenderer.minGpu = 48
        GpuFast.set(true, true); GpuFast.ends = true; GpuFast.always = true
        val wrong = ArrayList<String>()
        val r = FrameRenderer(48)
        for (t in EffectType.entries) {
            ShadowLog.clear()
            r.render(suite.image, doc(t), 5, 12)
            ShadowLog.getLogs().firstOrNull { it.throwable != null }?.let { wrong += "$t ${it.msg}: ${it.throwable.toString().take(200)}" }
            if (!GpuFx.available) { wrong += "$t: ${GpuFx.failReason}"; GpuFx.inTests(true) }
        }
        assertEquals(emptyList<String>(), wrong)
    }
}
