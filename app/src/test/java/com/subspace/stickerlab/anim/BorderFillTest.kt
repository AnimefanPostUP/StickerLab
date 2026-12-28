package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Every border's gradient Fill (CPU). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class BorderFillTest {
    private val n = 96

    private fun shot(type: EffectType, fill: Int, i: Int = 0, flow: Int = 0): Bitmap {
        val m = Effect.create(type).let { it.copy(params = it.params + mapOf("fill" to fill.toFloat(), "flow" to flow.toFloat(), "motion" to 0f, "size" to 0.9f), colors = mapOf("main" to Color.RED, "accent" to Color.BLUE)) }
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 8), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.3f), mods = listOf(m)),
        ))
        return FrameRenderer(n, allowGpu = false).render(ImageSource { null }, d, i, 8)
    }

    private fun differ(a: Bitmap, b: Bitmap): Int {
        var c = 0
        for (y in 0 until n) for (x in 0 until n) {
            val p = a.getPixel(x, y); val q = b.getPixel(x, y)
            if (abs(Color.red(p) - Color.red(q)) + abs(Color.blue(p) - Color.blue(q)) + abs(Color.alpha(p) - Color.alpha(q)) > 40) c++
        }
        return c
    }

    @Test fun theLineRunsFromMainToAccent() {
        val down = shot(EffectType.valueOf("BORDER_LINE"), 2)
        fun inked(y: IntProgression): Int { for (yy in y) { val p = down.getPixel(n / 2, yy); if (Color.alpha(p) > 200) return p }; error("no line") }
        val top = inked(0 until n / 2); val bottom = inked((n - 1) downTo n / 2)
        assertTrue("top ${Integer.toHexString(top)}", Color.red(top) > 180 && Color.blue(top) < 90)
        assertTrue("bottom ${Integer.toHexString(bottom)}", Color.blue(bottom) > 180 && Color.red(bottom) < 90)
    }

    @Test fun everyBorderTakesAFillAndFlowsWithoutAJump() {
        var checked = 0
        val none = ArrayList<String>()
        for (t in EffectType.entries.filter { it.name.startsWith("BORDER_") }) {
            val spec = Effect.create(t)
            if (!BorderFill.on(spec.copy(params = spec.params + ("fill" to 1f)))) continue
            val own = shot(t, 0)
            val filled = (1..5).maxOf { differ(own, shot(t, it)) }
            if (filled == 0) none += t.name
            checked++
        }
        assertTrue("checked $checked", checked > 130)
        assertTrue("no difference with a fill: $none", none.size <= 3)
        val line = EffectType.valueOf("BORDER_LINE")
        for (kind in 1..5) assertTrue("flow $kind moves", differ(shot(line, kind, 0, 1), shot(line, kind, 2, 1)) > 0)
    }
}
