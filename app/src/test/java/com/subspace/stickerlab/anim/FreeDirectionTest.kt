package com.subspace.stickerlab.anim

import android.graphics.*
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLog
import java.io.File
import kotlin.math.abs

/** The free direction ([FreeDirection]): at the angle of one of the effect's own directions it is that one, in between it is something else, and nothing gets lost. */
abstract class FreeDirectionChecks {
    private val n = 96
    private val at = intArrayOf(20, 57)

    private fun shot(m: VisualMod, i: Int): IntArray {
        val doc = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = 120), elements = listOf(
            Element(id = "a", kind = ElementKind.TEXT, text = TextSettings(text = "Ag", colorArgb = Color.rgb(60, 130, 240), outlineArgb = Color.rgb(250, 200, 60)), transform = Transform(x = 0.5f, y = 0.5f, size = 0.6f), mods = listOf(m)),
        ))
        val b = FrameRenderer(n, allowGpu = false).render(StickerSource { null }, doc, i, 120)
        return IntArray(n * n).also { b.getPixels(it, 0, n, 0, 0, n, n) }
    }
    private fun differing(a: IntArray, b: IntArray) = a.indices.count { k -> var d = 0; for (s in intArrayOf(0, 8, 16, 24)) d = maxOf(d, abs((a[k] ushr s and 255) - (b[k] ushr s and 255))); d > 24 }

    protected fun check(part: Int, of: Int) {
        val types = FreeDirection.types.toList().filterIndexed { i, _ -> i % of == part }
        val sheet = Bitmap.createBitmap(n * 6, n * types.size, Bitmap.Config.ARGB_8888); val c = Canvas(sheet); c.drawColor(0xFF9090A0.toInt()); val ink = Paint().apply { textSize = 10f; color = -1 }
        val wrong = ArrayList<String>()
        for ((r, type) in types.withIndex()) {
            val spec = ModSpecs.spec(type); val base = VisualMod.create(type)
            val p = spec.params.first { it.options.lastOrNull() == Directions.FREE }
            fun way(v: Int, deg: Float = 0f) = base.copy(params = base.params + mapOf(p.key to v.toFloat(), FreeDirection.ANGLE to deg))
            val free = p.options.size - 1; val sign = Directions.signs(p).indexOfFirst { it is DirSign.Arrow || it is DirSign.Both }
            val deg = when (val s = Directions.signs(p)[sign]) { is DirSign.Arrow -> s.deg; is DirSign.Both -> s.deg; else -> 0f }
            ShadowLog.clear()
            val own = at.map { shot(way(sign), it) }; val same = at.map { shot(way(free, deg), it) }; val slant = at.map { shot(way(free, deg + 40f), it) }
            ShadowLog.getLogsForTag("StickerLab").firstOrNull { "failed" in it.msg }?.let { wrong += "$type: ${it.msg} ${it.throwable}" }
            (own + slant + listOf(shot(way(free, deg + 90f), at[0]), shot(way(free, deg + 90f), at[1]))).forEachIndexed { k, px -> c.drawBitmap(Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888), (k * n).toFloat(), (r * n).toFloat(), null) }
            c.drawText(type.name, 2f, r * n + 10f, ink)
            if (at.indices.any { differing(own[it], same[it]) > 0 }) wrong += "$type: its own direction as a free angle looks different"
            if (at.indices.all { differing(own[it], slant[it]) < 12 }) wrong += "$type: turning it changes nothing"
            fun full(l: List<IntArray>) = l.sumOf { px -> px.count { it ushr 24 > 40 } }
            if (full(slant) < full(own) * 0.6f) wrong += "$type: a lot is missing when turned (${full(slant)} of ${full(own)})"
        }
        File("build/render-check").mkdirs(); File("build/render-check/free-direction-$part.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }
}

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [35])
class FreeDirectionTest : FreeDirectionChecks() { @Test fun first() = check(0, 4); @Test fun second() = check(1, 4) }

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [35])
class FreeDirectionMoreTest : FreeDirectionChecks() { @Test fun third() = check(2, 4); @Test fun fourth() = check(3, 4) }

class DirectionsTest {
    private fun signs(vararg o: String) = Directions.signs(ParamSpec("x", "X", 0f, o.size - 1f, 0f, ParamKind.CHOICE, o.toList()))
    @Test fun names() {
        assertEquals(listOf(DirSign.Arrow(0f), DirSign.Arrow(180f), DirSign.Arrow(270f), DirSign.Arrow(90f), DirSign.Free), signs("Up", "Down", "Left", "Right", "Free"))
        assertEquals(listOf(DirSign.Arrow(90f), DirSign.Arrow(270f), DirSign.Middle, DirSign.Random), signs("Left → right", "Right → left", "Center out", "Random"))
        // the order things happen in: from the bottom is upward
        assertEquals(listOf(DirSign.All, DirSign.Arrow(0f)), signs("All over", "From the bottom"))
        assertEquals(listOf(DirSign.Both(90f), DirSign.Arrow(270f), DirSign.Arrow(90f)), signs("Both", "Left", "Right"))
        assertEquals(listOf(DirSign.All, DirSign.Both(90f), DirSign.Both(0f)), signs("Both ways", "Sideways", "Up and down"))
        assertTrue(signs("Circle", "Left").isEmpty()); assertTrue(signs("Random", "None").isEmpty())
    }
    @Test fun freeIsOffAtFirstAndKeepsTheOldOptions() {
        for (t in FreeDirection.types) { val m = VisualMod.create(t); assertTrue("$t", !FreeDirection.on(m) && !ExtraSpecs.used(m)) }
        val m = VisualMod.create(ModType.BIRDS_FLYING).let { it.copy(params = it.params + mapOf("dir" to 2f, FreeDirection.ANGLE to -60f)) }
        // to the left is nearer: turned by 30 from there
        val (own, deg) = FreeDirection.parts(m)!!; assertEquals(1f, own.params["dir"]); assertEquals(30f, deg, 0.01f)
    }
}
