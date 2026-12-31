package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The frame debugger's trace of a frame ([FrameTrace]) and the list of what is linked ([SceneLinks]). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FrameTraceTest {
    private fun fx(t: EffectType, vararg p: Pair<String, Float>) = Effect.create(t).let { it.copy(params = it.params + p) }
    private fun shape(id: String, vararg m: Effect, parent: String? = null) = Element(id = id, name = id, kind = ElementKind.SHAPE, parentId = parent, transform = Transform(size = 0.4f), mods = m.toList())
    private fun doc(vararg e: Element, camera: List<Effect> = emptyList()) = AnimDoc(version = Migration.VERSION, elements = e.toList()).let { d -> d.copy(camera = d.camera.copy(mods = camera)) }
    private fun trace(d: AnimDoc, pick: Int = -1): Pair<FrameTrace, Bitmap> {
        val t = FrameTrace(24, pick, 96)
        return t to FrameRenderer(96, allowGpu = false).traceRender(ImageSource { null }, d, 2, 12, true, t)
    }

    @Test fun stepsInOrder() {
        val adjust = fx(EffectType.ADJUST, "brightness" to 0.3f); val glow = fx(EffectType.GLOW)
        val d = doc(shape("a", adjust, glow.copy(opacity = 0.5f)), shape("b").copy(blend = ElementBlend.SCREEN), camera = listOf(fx(EffectType.ADJUST, "saturation" to -1f)))
        val (t, frame) = trace(d)
        // the same frame as without it, and nothing of it left behind
        assertTrue(frame.sameAs(FrameRenderer(96, allowGpu = false).debugRender(ImageSource { null }, d, 2, 12, null, true).first))
        val what = t.steps.map { s -> "${s.kind} ${s.from?.fx?.type ?: s.from?.elementId ?: s.row.elementId ?: "frame"}" }
        assertEquals(listOf("PICTURE a", "EFFECT ADJUST", "EFFECT GLOW", "PUT a", "PICTURE b", "PUT b", "PICTURE frame", "EFFECT ADJUST"), what)
        assertEquals(0.5f, t.steps[2].opacity); assertEquals("Screen", t.steps[5].blend)
        // the glow gets into the frame with its element
        assertEquals(listOf(4), t.way(t.steps[2].row).map { it.no })
        assertTrue(t.steps.all { it.picture != null })
        // a step in full size: the last one is the finished frame
        val (p, whole) = trace(d, pick = t.steps.size)
        assertTrue(p.picked!!.sameAs(whole))
    }

    @Test fun groupsGrabsAndRepeats() {
        // an effect on the children: they are put together first
        val d = doc(shape("p", fx(EffectType.GLOW).copy(renderStep = RenderStep.CHILDREN)), shape("c", parent = "p"), shape("e", parent = "p"))
        val (t, _) = trace(d)
        val group = t.all().map { it.first }.single { it.kind == FrameTrace.Kind.GROUP }
        assertEquals(listOf("c", "e"), group.children.filter { it.kind == FrameTrace.Kind.ELEMENT }.map { it.elementId })
        val glow = t.steps.single { it.from?.fx?.type == EffectType.GLOW }
        assertTrue(glow.row === group); assertTrue(t.way(group).single().no > glow.no)
        // an effect that draws the element at other moments
        val (a, _) = trace(doc(shape("a", fx(EffectType.AFTERIMAGE)).copy(motion = MotionSettings().added("spin"))))
        val after = a.all().map { it.first }.single { it.fx != null }
        assertTrue("${after.redraws}", after.redraws > 1); assertEquals(1 + after.redraws, a.draws()["a"])
        // a mask reads another layer: that is drawn inside the mask's step
        val mask = Effect.create(EffectType.MASK).let { it.copy(params = it.params + (Masks.SOURCE to Masks.FROM_PICKED.toFloat()), cutElement = "s") }
        val md = doc(shape("s"), shape("m", mask))
        val (g, _) = trace(md)
        val read = g.all().map { it.first }.single { it.kind == FrameTrace.Kind.GRAB }
        assertEquals("s", read.elementId); assertEquals(EffectType.MASK, read.parent!!.fx!!.type)
        assertEquals(listOf("Layer read" to "s"), SceneLinks.of(md).map { it.kind to it.source.elementId })
    }

    @Test fun links() {
        val g = fx(EffectType.GLOW); val h = fx(EffectType.GLOW)
        val an = Anchor(id = "an", name = "Tip", elementId = "a")
        val d = doc(shape("a", g), shape("b", h.copy(anchor = AnchorRef(mode = AnchorMode.NAMED, anchorId = "an"))), shape("c").copy(linkedTo = "a"), shape("bun").copy(kind = ElementKind.FX_BUNDLE, parentId = "b")).copy(
            anchors = listOf(an), links = listOf(PropLink(source = "e/a/x/${g.id}/radius", target = "e/b/x/${h.id}/radius", enabled = false)),
        )
        val l = SceneLinks.of(d)
        assertEquals(setOf("Link", "Linked element", "Anchor", "FX Bundle"), l.map { it.kind }.toSet())
        l.single { it.kind == "Link" }.let { assertEquals("a" to g.id, it.source.elementId to it.source.modId); assertEquals("b" to h.id, it.target.elementId to it.target.modId); assertTrue(!it.on) }
        assertEquals(3, l.count { it.source.elementId == "a" }); assertNotNull(l.single { it.kind == "Anchor" && it.target.modId == h.id })
    }
}
