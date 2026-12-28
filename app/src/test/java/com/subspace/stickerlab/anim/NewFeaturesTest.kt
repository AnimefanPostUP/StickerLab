package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.subspace.stickerlab.data.Anchor
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.AnchorRef
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.CurvePoint
import com.subspace.stickerlab.data.CurveShape
import com.subspace.stickerlab.data.DriveMode
import com.subspace.stickerlab.data.Drivers
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.ValueDriver
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Image flip, Mirror / Kaleidoscope, Look at and curves over time. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class NewFeaturesTest {
    /** Left half red, right half blue. */
    private fun halves(): PreparedImage {
        val b = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(Color.RED)
        c.clipRect(50, 0, 100, 100)
        c.drawColor(Color.BLUE)
        return PreparedImage(b, null)
    }

    private fun frame(el: Element): Bitmap =
        FrameRenderer(100, allowGpu = false).render(halves(), AnimDoc(version = 2, elements = listOf(el), output = OutputSettings(size = 100, frames = 4)), 0, 4)

    private fun isRed(c: Int) = Color.red(c) > 200 && Color.blue(c) < 60
    private fun isBlue(c: Int) = Color.blue(c) > 200 && Color.red(c) < 60

    private val st = Element(id = "s", image = "s.png")

    @Test
    fun flipMirrorsOnlyThePicture() {
        val plain = frame(st)
        assertTrue(isRed(plain.getPixel(30, 50))); assertTrue(isBlue(plain.getPixel(70, 50)))
        val flipped = frame(st.copy(transform = Transform(flipX = true)))
        assertTrue(isBlue(flipped.getPixel(30, 50))); assertTrue(isRed(flipped.getPixel(70, 50)))
    }

    @Test
    fun mirrorKeepsOneHalf() {
        val m = Effect.create(EffectType.MIRROR)
        val left = frame(st.copy(mods = listOf(m)))
        assertTrue(isRed(left.getPixel(30, 50))); assertTrue(isRed(left.getPixel(70, 50)))
        val right = frame(st.copy(mods = listOf(m.copy(params = mapOf("side" to 1f)))))
        assertTrue(isBlue(right.getPixel(30, 50))); assertTrue(isBlue(right.getPixel(70, 50)))
    }

    @Test
    fun kaleidoscopeRepeatsOneWedge() {
        // 4 segments from 0°: the wedge is the bottom right quarter (blue), repeated everywhere
        val k = Effect.create(EffectType.KALEIDOSCOPE).copy(params = mapOf("segments" to 4f, "speed" to 0f))
        val f = frame(st.copy(mods = listOf(k)))
        for ((x, y) in listOf(65 to 35, 65 to 65, 35 to 65, 35 to 35)) assertTrue("($x, $y)", isBlue(f.getPixel(x, y)))
    }

    @Test
    fun lookAtTurnsTheTopToTheTarget() {
        // a fixed anchor right of the element: its top turns to the right (+90°)
        val target = Anchor("an", "Target", elementId = null, x = 1f, y = 0.5f)
        fun turn(strength: Float, offset: Float = 0f): Float {
            val el = Element(
                id = "e", kind = ElementKind.PARTICLES,
                motion = MotionSettings(lookAt = Fx(true, strength, 1, offset, anchor = AnchorRef(AnchorMode.NAMED, "an"))),
            )
            val ev = SceneEval(AnimDoc(version = 2, elements = listOf(el), anchors = listOf(target)), 0f, 100, { null })
            return MatrixMath.rotation(ev.state("e")!!.world)
        }
        assertEquals(90f, turn(1f), 0.01f)
        assertEquals(45f, turn(0.5f), 0.01f)
        assertEquals(180f, kotlin.math.abs(turn(1f, 90f)), 0.01f)
    }

    @Test
    fun curvesWrapAroundTheLoop() {
        val up = listOf(CurvePoint(0f, 0f), CurvePoint(0.5f, 1f))
        for (s in CurveShape.entries) {
            if (s == CurveShape.STEPS) continue
            assertEquals(ValueDriver.eval(up, s, 0f), ValueDriver.eval(up, s, 0.99999f), 1e-3f)
        }
        assertEquals(0.5f, ValueDriver.eval(up, CurveShape.LINEAR, 0.25f), 1e-5f)
        assertEquals(0.5f, ValueDriver.eval(up, CurveShape.LINEAR, 0.75f), 1e-5f)
        assertEquals(1f, ValueDriver.eval(up, CurveShape.STEPS, 0.7f), 1e-5f)
        // before the first joint: between the last one and the first
        val late = listOf(CurvePoint(0.25f, 0f), CurvePoint(0.75f, 1f))
        assertEquals(0.5f, ValueDriver.eval(late, CurveShape.LINEAR, 0f), 1e-5f)
    }

    @Test
    fun timeOffsetsShiftAlongTheLoop() {
        // a curve shifted by a quarter: at t it shows what it showed a quarter earlier
        val d = ValueDriver(path = "x", shape = CurveShape.LINEAR)
        val late = d.copy(offset = 0.25f)
        for (t in listOf(0f, 0.1f, 0.3f, 0.6f, 0.9f)) assertEquals(d.curve(((t - 0.25f) % 1f + 1f) % 1f), late.curve(t), 1e-5f)
        // a motion shifted by a quarter = the same motion a quarter of the loop earlier
        fun world(offset: Float, t: Float): FloatArray {
            val el = Element(id = "e", kind = ElementKind.PARTICLES, motion = MotionSettings(hover = Fx(true, 0.6f, 1, 0.4f, offset = offset)))
            val ev = SceneEval(AnimDoc(version = 2, elements = listOf(el)), t, 100, { null })
            val v = FloatArray(9); ev.state("e")!!.world.getValues(v); return v
        }
        val a = world(0.25f, 0.5f); val b = world(0f, 0.25f)
        for (i in a.indices) assertEquals(b[i], a[i], 1e-3f)
        // offsets are values like any other: addressed by path
        val doc = AnimDoc(version = 2, elements = listOf(Element(id = "e", kind = ElementKind.PARTICLES)))
        val p = Props.motion("e", "hover", "offset")
        assertEquals(0.3f, Props.number(Props.setNumber(doc, p, 0.3f), p)!!, 1e-6f)
        assertTrue(Drivers.drivable(doc, p))
    }

    @Test
    fun textElementsDrawTheirText() {
        val el = Element(
            id = "t", kind = ElementKind.TEXT, transform = Transform(size = 0.8f),
            text = com.subspace.stickerlab.data.TextSettings(text = "HI", colorArgb = Color.RED, outlineArgb = Color.BLUE, outline = 0.5f),
        )
        val doc = AnimDoc(version = 2, elements = listOf(el), output = OutputSettings(size = 100, frames = 4))
        val f = FrameRenderer(100, allowGpu = false).render({ null }, doc, 0)
        var red = 0; var blue = 0; var empty = 0
        for (y in 0 until 100) for (x in 0 until 100) {
            val c = f.getPixel(x, y)
            when { Color.alpha(c) < 10 -> empty++; isRed(c) -> red++; isBlue(c) -> blue++ }
        }
        assertTrue("fill $red", red > 100); assertTrue("outline $blue", blue > 100); assertTrue("background $empty", empty > 2000)
        // as wide as its size says (the long edge), centered
        val ev = SceneEval(doc, 0f, 100, { null })
        val b = ev.bounds(ev.state("t")!!)
        assertEquals(80f, kotlin.math.max(b.width(), b.height()), 1f)
        assertEquals(50f, b.centerX(), 1f)
        // the text is a value like any other: input field, links, clipboard, curves for its numbers
        val path = Props.textOf("t")
        assertEquals(Props.Type.TEXT, Props.type(path))
        assertEquals("YO", Props.text(Props.setText(doc, path, "YO"), path))
        assertEquals(Color.GREEN, Props.color(Props.setColor(doc, Props.textColor("t", "fill"), Color.GREEN), Props.textColor("t", "fill")))
        assertTrue(Drivers.drivable(doc, Props.textNumber("t", "outline")))
        // blank text: nothing drawn
        assertEquals(null, TextPictures.get(el.text.copy(text = " "), 100))
    }

    @Test
    fun motionStillSwingsTheBones() {
        val boneSystem = com.subspace.stickerlab.data.BoneSystem(
            joints = listOf(com.subspace.stickerlab.data.Joint("j0", 0f, 0.22f), com.subspace.stickerlab.data.Joint("j1", 0f, 0f), com.subspace.stickerlab.data.Joint("j2", 0f, -0.22f)),
            bones = listOf(
                com.subspace.stickerlab.data.Bone("b0", "j0", "j1", stiffness = 0.2f, spring = 0.6f),
                com.subspace.stickerlab.data.Bone("b1", "j1", "j2", stiffness = 0.1f, spring = 0.7f),
            ),
        )
        val moving = MotionSettings(wobble = Fx(true, 0.6f, 2), hover = Fx(true, 0.8f, 1, 0.8f))
        val r = FrameRenderer(100, allowGpu = false)
        fun frames(el: Element) = (0 until 8).map { i -> r.render(halves(), AnimDoc(version = 2, elements = listOf(el), output = OutputSettings(size = 100, frames = 8)), i, 8) }
        fun diff(a: Bitmap, b: Bitmap): Int { var n = 0; for (y in 0 until 100) for (x in 0 until 100) if (a.getPixel(x, y) != b.getPixel(x, y)) n++; return n }
        val bent = st.copy(boneSystem = boneSystem, motion = moving, mods = listOf(Effect.create(EffectType.BEND)))
        val withBend = frames(bent)
        val without = frames(bent.copy(mods = emptyList()))
        val swing = withBend.indices.maxOf { diff(withBend[it], without[it]) }
        assertTrue("bend with motion changes the picture ($swing px)", swing > 200)
        // without motion nothing swings: (almost) the plain picture
        val still = frames(bent.copy(motion = MotionSettings()))
        val plain = frames(bent.copy(motion = MotionSettings(), mods = emptyList()))
        val rest = still.indices.maxOf { diff(still[it], plain[it]) }
        assertTrue("bend without motion stays put ($rest px)", rest < swing / 4)
    }

    @Test
    fun driversMultiplyOrSetTheValue() {
        val el = Element(id = "e", kind = ElementKind.PARTICLES, motion = MotionSettings(bounce = Fx(true, 0.5f, 2)))
        val amount = Props.motion("e", "bounce", "amount")
        val x = Props.transform("e", "x")
        val doc = AnimDoc(
            version = 2, elements = listOf(el),
            drivers = listOf(
                ValueDriver(path = amount, shape = CurveShape.LINEAR),
                ValueDriver(path = x, mode = DriveMode.INPUT, points = listOf(CurvePoint(0f, 1f))),
            ),
        )
        val half = Drivers.apply(doc, 0.25f)
        assertEquals(0.25f, half.element("e")!!.motion.bounce.amount, 1e-5f)
        assertEquals(1.25f, half.element("e")!!.transform.x, 1e-5f)
        assertEquals(0.5f, Drivers.apply(doc, 0.5f).element("e")!!.motion.bounce.amount, 1e-5f)
        // applied once: applying the result again changes nothing
        assertEquals(half, Drivers.apply(half, 0.8f))
        // the scene uses the driven values
        assertEquals(125f, SceneEval(doc.copy(elements = listOf(el.copy(motion = MotionSettings()))), 0.3f, 100, { null }).center("e")!!.x, 1e-3f)
    }
}
