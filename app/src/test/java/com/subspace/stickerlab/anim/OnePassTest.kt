package com.subspace.stickerlab.anim

import android.graphics.*
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The shaders of the one-pass Bones and Glare, run in software against the way they replace. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class OnePassTest {
    private val s = 160
    /** A software canvas that takes AGSL shaders (Skia runs them; only a check in the framework says no). */
    private fun soft(b: Bitmap) = Canvas(b).also {
        Class.forName("android.graphics.BaseCanvas").getDeclaredMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType).apply { isAccessible = true }.invoke(it, true)
    }
    private fun bitmap(w: Int = s, h: Int = s, draw: (Canvas) -> Unit) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { draw(soft(it)) }
    private fun picture() = bitmap { c ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(30f, 20f, 130f, 140f, intArrayOf(Color.RED, Color.CYAN, Color.YELLOW), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(35f, 25f, 125f, 140f, 20f, 20f, p)
        p.shader = null; p.color = 0x80FFFFFF.toInt()
        c.drawCircle(70f, 70f, 22f, p)
    }

    /** Share of pixels off by more than [tol] in a channel. */
    private fun differ(a: Bitmap, b: Bitmap, tol: Int): Float {
        var n = 0
        for (y in 0 until s) for (x in 0 until s) {
            val p = a.getPixel(x, y); val q = b.getPixel(x, y)
            val pa = p ushr 24; val qa = q ushr 24
            // premultiplied: what is seen
            if (abs(pa - qa) > tol || listOf(0, 8, 16).any { abs(((p shr it) and 255) * pa / 255 - ((q shr it) and 255) * qa / 255) > tol }) n++
        }
        return n * 100f / (s * s)
    }

    private fun through(sh: RuntimeShader, atlas: Bitmap) = bitmap { c ->
        sh.setInputShader("atlas", BitmapShader(atlas, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
        c.drawPaint(Paint().apply { shader = sh })
    }

    private fun mesh(g: Int, bend: Float) = FloatArray((g + 1) * (g + 1) * 2).also { v ->
        for (y in 0..g) for (x in 0..g) {
            val k = 2 * (y * (g + 1) + x)
            val px = x * s / g.toFloat(); val py = y * s / g.toFloat()
            v[k] = px + bend * sin(py / 25f); v[k + 1] = py + bend * 0.5f * sin(px / 30f)
        }
    }

    private fun corners(g: Int) = ShortArray(g * g * 6).also { idx ->
        var k = 0
        for (y in 0 until g) for (x in 0 until g) {
            val a = y * (g + 1) + x; val b = a + 1; val d = a + g + 1; val e = d + 1
            for (i in intArrayOf(a, d, e, a, e, b)) idx[k++] = i.toShort()
        }
    }

    private fun draw(c: Canvas, verts: FloatArray, g: Int, p: Paint, idx: ShortArray = corners(g)) {
        val texs = FloatArray(verts.size)
        var k = 0
        for (y in 0..g) for (x in 0..g) { texs[k++] = x * s / g.toFloat(); texs[k++] = y * s / g.toFloat() }
        c.drawVertices(Canvas.VertexMode.TRIANGLES, verts.size, verts, 0, texs, 0, null, 0, idx, 0, idx.size, p)
    }

    /** The mesh drawn with the picture, and through maps; how much they differ. */
    private fun compare(verts: FloatArray, what: String) {
        val g = 28
        val src = picture()
        val old = bitmap { c ->
            draw(c, verts, g, Paint(Paint.FILTER_BITMAP_FLAG).apply { shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) })
        }
        val of = MeshMap.sheets(verts, g, MeshMap.SHEETS)!!
        val n = of.max() + 1
        val atlas = bitmap((2 * n + 1) * s, s) { c ->
            MeshMap.atlas(c, BitmapLayer(src), s, s, n, List(2) { RuntimeShader(MeshMap.MAP) }) { cc, i, p -> draw(cc, verts, g, p, MeshMap.part(corners(g), of, i)) }
        }
        val new = through(RuntimeShader(MeshMap.PULL).apply { MeshMap.set(this, s, s, n) }, atlas)
        val d = differ(old, new, 3)
        println("$what, $n sheets: $d % differ (against the picture unbent: ${differ(old, src, 3)} %)")
        assertTrue("$what: $d", d < 0.5f)
        // big frames: the cells in several rows
        val rows = bitmap(3 * s, (2 * n + 3) / 3 * s) { c ->
            for (i in 0..2 * n) c.drawBitmap(atlas, Rect(i * s, 0, i * s + s, s), Rect(i % 3 * s, i / 3 * s, i % 3 * s + s, i / 3 * s + s), null)
        }
        val wrapped = through(RuntimeShader(MeshMap.PULL).apply { MeshMap.set(this, s, s, n); setFloatUniform("cols", 3f) }, rows)
        assertTrue(differ(new, wrapped, 0) == 0f)
        assertTrue(differ(old, src, 3) > 5f)
    }

    @Test fun aMeshAsMapsIsTheMesh() {
        compare(mesh(28, 9f), "waves")
        compare(mesh(28, 32f), "folded waves")
        assertTrue("more sheets than there is room for: drawn as before", MeshMap.sheets(mesh(28, 60f), 28, MeshMap.SHEETS) == null)
        for (deg in listOf(12f, 30f, 45f, 60f, 80f)) {
            // the bend's own mesh, laid over the picture
            val v = boned(deg, 0.5f)
            for (i in v.indices) v[i] = v[i] * s / 400f + s / 2f
            compare(v, "bones $deg")
        }
    }

    private fun one(v: FloatArray, g: Int) = MeshMap.sheets(v, g, 1) != null

    @Test fun foldedMeshesAreFound() {
        val g = 28
        assertTrue(one(mesh(g, 0f), g))
        assertFalse(one(mesh(g, 60f), g))
        // no triangle turned over, but bent round into itself like a C that closes
        val ring = FloatArray((g + 1) * (g + 1) * 2)
        for (y in 0..g) for (x in 0..g) {
            val a = x / g.toDouble() * 7.2; val r = 80.0 - 50.0 * y / g
            ring[2 * (y * (g + 1) + x)] = (r * Math.cos(a)).toFloat(); ring[2 * (y * (g + 1) + x) + 1] = (r * Math.sin(a)).toFloat()
        }
        assertFalse(one(ring, g))
    }

    @Test fun lightAddedInOneShaderIsTheSame() {
        val src = picture()
        val parts = listOf(LightPart(BitmapLayer(src), 0f, 0.6f), LightPart(BitmapLayer(src), 45f, 2.5f), LightPart(BitmapLayer(src), 117f, 0.3f))
        val cx = 80f; val cy = 76f
        val old = bitmap { c ->
            val add = Paint(Paint.FILTER_BITMAP_FLAG).apply { blendMode = BlendMode.PLUS }
            for (p in parts) {
                val turned = bitmap { t -> t.rotate(p.deg, cx, cy); t.drawBitmap(src, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)) }
                var left = p.strength
                while (left > 0f) { add.alpha = (min(1f, left) * 255).roundToInt(); c.drawBitmap(turned, 0f, 0f, add); left -= 1f }
            }
        }
        val pad = OnePass.pad(parts, s, s, cx, cy)
        val atlas = bitmap(parts.size * (s + 2 * pad), s) { c -> OnePass.lay(c, parts, s, s, pad) }
        val new = through(RuntimeShader(OnePass.SUM).apply { OnePass.set(this, parts, s, s, cx, cy) }, atlas)
        val d = differ(old, new, 3)
        println("light: $d % differ (against one part: ${differ(old, src, 3)} %)")
        assertTrue("$d", d < 0.5f)
    }

    /** Faint light added many times over: rounded where the pictures were, not only at the end. */
    @Test fun faintLightIsRoundedTheSame() {
        val src = bitmap { c -> c.drawBitmap(picture(), 0f, 0f, Paint().apply { alpha = 22 }) }
        val parts = listOf(0f, 45f, 90f, 135f).map { LightPart(BitmapLayer(src), it, 4.4f) } + LightPart(BitmapLayer(src), 0f, 0.9f)
        fun oneByOne(config: Bitmap.Config) = Bitmap.createBitmap(s, s, config).also { b ->
            val c = soft(b)
            val add = Paint(Paint.FILTER_BITMAP_FLAG).apply { blendMode = BlendMode.PLUS }
            for (p in parts) {
                val turned = Bitmap.createBitmap(s, s, config).also { t -> soft(t).apply { rotate(p.deg, 80f, 76f); drawBitmap(src, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)) } }
                var left = p.strength
                while (left > 0f) { add.alpha = (min(1f, left) * 255).roundToInt(); c.drawBitmap(turned, 0f, 0f, add); left -= 1f }
            }
        }
        val old = oneByOne(Bitmap.Config.ARGB_8888)
        val pad = OnePass.pad(parts, s, s, 80f, 76f)
        val atlas = bitmap(parts.size * (s + 2 * pad), s) { c -> OnePass.lay(c, parts, s, s, pad) }
        val new = through(RuntimeShader(OnePass.SUM).apply { OnePass.set(this, parts, s, s, 80f, 76f) }, atlas)
        println("faint light: ${differ(old, new, 3)} % differ by more than 3, ${differ(old, new, 8)} % by 8; without the rounding ${differ(old, oneByOne(Bitmap.Config.RGBA_F16), 3)} % / ${differ(old, oneByOne(Bitmap.Config.RGBA_F16), 8)} %")
        assertTrue(differ(old, new, 3) < differ(old, oneByOne(Bitmap.Config.RGBA_F16), 3) / 2)
        assertTrue(differ(old, new, 8) < 0.1f)
    }

    /** A streak blurred past the frame's sides (as a GPU layer keeps it) comes back into the corners when it is turned. */
    /** An outline's rings and a strong glow: the copies one by one, and by one shader. */
    @Test fun tintedCopiesAreTheSame() {
        val mask = bitmap { c -> c.drawBitmap(picture(), 0f, 0f, Paint().apply { colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN) }) }
        fun one(what: String, xy: List<Pair<Float, Float>>, color: Int, alphas: IntArray) {
            val old = bitmap { c ->
                for ((k, d) in xy.withIndex()) {
                    // (as the GPU does it: the copy on a layer, that in the color onto the picture)
                    c.saveLayer(null, Paint().apply { alpha = alphas[k]; colorFilter = PorterDuffColorFilter(color or (0xFF shl 24), PorterDuff.Mode.SRC_IN) })
                    c.drawBitmap(mask, d.first, d.second, Paint(Paint.FILTER_BITMAP_FLAG))
                    c.restore()
                }
            }
            val sh = RuntimeShader(TintedCopies.of(alphas.size)).apply { TintedCopies.set(this, xy.flatMap { listOf(it.first, it.second) }.toFloatArray(), color, alphas) }
            sh.setInputShader("content", BitmapShader(mask, Shader.TileMode.DECAL, Shader.TileMode.DECAL).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
            val new = bitmap { c -> c.drawPaint(Paint().apply { shader = sh }) }
            println("$what: % off by more than 1, 2, 4, 8: ${listOf(1, 2, 4, 8).map { differ(old, new, it) }}, ${differ(old, mask, 1)} % against the plain mask")
            // (up to 96 times rounded, not in the same places)
            assertTrue(what, differ(old, new, 4) == 0f)
        }
        // (on whole 16ths of a pixel: the software canvas puts pictures nowhere else)
        fun at(v: Float) = (v * 16).roundToInt() / 16f
        fun rings(r: Float) = (1..3).flatMap { q -> List(32) { k -> val a = 6.2831855f * k / 32; at(r * q / 3 * kotlin.math.cos(a)) to at(r * q / 3 * sin(a)) } }
        one("outline", rings(9.3f), 0xFFE04020.toInt(), IntArray(96) { 255 })
        one("clear outline", rings(9.3f), 0xFFE04020.toInt(), IntArray(96) { 40 })
        one("thin outline", rings(2f).take(12), Color.WHITE, IntArray(12) { 200 })
        one("glow", List(3) { 0f to 0f }, 0xFF40C0FF.toInt(), intArrayOf(255, 255, 90))
    }

    @Test fun lightPastTheSidesIsKept() {
        val far = 80
        val wide = bitmap(s + 2 * far) { c -> c.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, s + 2f * far, 0f, intArrayOf(0, 0x60FFB040, 0x6040B0FF, 0), null, Shader.TileMode.CLAMP) }) }
        val streak = object : Layer {
            override fun draw(c: Canvas, x: Float, y: Float, paint: Paint?) = c.drawBitmap(wide, x - far, y, paint)
            override fun draw(c: Canvas, m: Matrix, paint: Paint?) = throw UnsupportedOperationException()
            override fun draw(c: Canvas, src: Rect, dst: Rect, paint: Paint?) = throw UnsupportedOperationException()
            override fun drawPart(c: Canvas, part: Rect?, m: Matrix, paint: Paint?) = throw UnsupportedOperationException()
        }
        val parts = listOf(20f, 65f, 110f, 155f).map { LightPart(streak, it, 0.7f) }
        val old = bitmap { c ->
            val add = Paint(Paint.FILTER_BITMAP_FLAG).apply { blendMode = BlendMode.PLUS; alpha = (0.7f * 255).roundToInt() }
            for (p in parts) c.drawBitmap(bitmap { t -> t.rotate(p.deg, 80f, 76f); streak.draw(t, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)) }, 0f, 0f, add)
        }
        val pad = OnePass.pad(parts, s, s, 80f, 76f)
        assertTrue("$pad", pad in 1..far)
        val atlas = bitmap(parts.size * (s + 2 * pad), s) { c -> OnePass.lay(c, parts, s, s, pad) }
        val new = through(RuntimeShader(OnePass.SUM).apply { OnePass.set(this, parts, s, s, 80f, 76f) }, atlas)
        val cut = through(RuntimeShader(OnePass.SUM).apply { OnePass.set(this, parts, s, s, 80f, 76f); setFloatUniform("pad", 0f) }, atlas)
        println("light past the sides: ${differ(old, new, 8)} % differ by more than 8, cut at the sides ${differ(old, cut, 8)} %")
        assertTrue(differ(old, cut, 8) > 5f)
        assertTrue(differ(old, new, 8) < 1f)
    }

    /** The mesh Bones make of two bones up a sticker, the lower turned by [deg], the upper back (as `bend`). */
    private fun boned(deg: Float, smooth: Float): FloatArray {
        val g = 28; val fs = 400f
        val boneSystem = com.subspace.stickerlab.data.BoneSystem(
            joints = listOf(com.subspace.stickerlab.data.Joint("a", 0f, 0.15f), com.subspace.stickerlab.data.Joint("b", 0f, -0.05f), com.subspace.stickerlab.data.Joint("c", 0f, -0.25f)),
            bones = listOf(com.subspace.stickerlab.data.Bone("1", "a", "b"), com.subspace.stickerlab.data.Bone("2", "b", "c")),
        )
        val tree = boneSystem.tree()
        val pose = Jiggle.pose(tree, floatArrayOf(deg, -deg), fs, FloatArray(2))
        val wt = FloatArray(3); val q = FloatArray(2)
        return FloatArray((g + 1) * (g + 1) * 2).also { v ->
            for (y in 0..g) for (x in 0..g) {
                val px = fs * (x / g.toFloat() - 0.5f); val py = fs * (y / g.toFloat() - 0.5f)
                Jiggle.weights(tree, px, py, fs, smooth, wt)
                var dx = 0f; var dy = 0f
                for (b in 0..1) { q[0] = px; q[1] = py; pose[b].mapPoints(q); dx += (q[0] - px) * wt[b]; dy += (q[1] - py) * wt[b] }
                val k = 2 * (y * (g + 1) + x)
                v[k] = px + dx; v[k + 1] = py + dy
            }
        }
    }
}
