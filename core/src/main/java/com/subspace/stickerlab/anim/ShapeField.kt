package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import com.subspace.stickerlab.data.ParticleSpecs
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Particle shapes and trail textures for patterns computed pixel by pixel (Background styles, dot screens): a shape as its
 * distances ([sd]), a trail texture as its strength ([trail]). The same for shaders: [AGSL_SHAPE] and [AGSL_TRAIL].
 */
object ShapeField {
    /** Points along each side of a shape's field; it covers -[REACH]..[REACH], the shape itself -1..1. */
    private const val N = 128
    private const val REACH = 1.25f

    /** How much bigger than a dot a shape in its place is: most shapes fill less of their square. */
    const val GROW = 1.2f

    private val fields = ConcurrentHashMap<Int, FloatArray>()
    private val pictures = ConcurrentHashMap<Int, Bitmap>()
    private val trails = ConcurrentHashMap<Int, FloatArray>()

    /** Shape [id]'s distances, -1..1 (below 0 inside), in shape radii. */
    fun field(id: Int): FloatArray = known(id).let { k -> fields.getOrPut(k) { build(k) } }

    /** A particle shape, or an outline from elsewhere ([OwnShape.outline]). */
    private fun known(id: Int) = if (id in ParticleSpecs.SHAPES.indices || id >= com.subspace.stickerlab.data.ParamPick.TRAILS) id else 0

    /** Shape [id] is not used any more. */
    internal fun forget(id: Int) { fields.remove(id); pictures.remove(id) }

    /** Distance of ([x], [y]) (y down) to the edge of the shape of [f] as big as a dot of radius [r]; below 0 inside. */
    fun sd(f: FloatArray, x: Float, y: Float, r: Float): Float {
        val s = max(r * GROW, 1e-4f)
        val lim = REACH * (1f - 1f / N)
        val qx = x / s; val qy = y / s
        val cx = qx.coerceIn(-lim, lim); val cy = qy.coerceIn(-lim, lim)
        val u = (cx / REACH + 1f) * 0.5f * N - 0.5f; val v = (cy / REACH + 1f) * 0.5f * N - 0.5f
        val i = u.toInt().coerceIn(0, N - 2); val j = v.toInt().coerceIn(0, N - 2)
        val fx = u - i; val fy = v - j; val o = j * N + i
        val a = f[o] + (f[o + 1] - f[o]) * fx; val b = f[o + N] + (f[o + N + 1] - f[o + N]) * fx
        val dx = qx - cx; val dy = qy - cy
        return (a + (b - a) * fy + sqrt(dx * dx + dy * dy)) * s
    }

    private fun build(id: Int): FloatArray {
        val path = Path(OwnShape.outline(id))
        val b = RectF().also { path.computeBounds(it, true) }
        // as big as the dot's square whatever its own size, its middle in the middle
        val half = (max(b.width(), b.height()) / 2f).coerceAtLeast(1e-3f)
        val k = N / (2f * REACH)
        path.transform(Matrix().apply { setTranslate(-b.centerX(), -b.centerY()); postScale(k / half, k / half); postTranslate(N / 2f, N / 2f) })
        val bmp = Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1 })
        val px = IntArray(N * N); bmp.getPixels(px, 0, N, 0, 0, N, N); bmp.recycle()
        val inside = BooleanArray(px.size) { (px[it] ushr 24) >= 128 }
        val out = distances(inside, true); val inn = distances(inside, false)
        return FloatArray(px.size) { i ->
            val a = (px[i] ushr 24) / 255f
            // on the edge the share covered says where it runs, elsewhere the nearest pixel of the other side
            val d = if (a > 0.02f && a < 0.98f) 0.5f - a else if (inside[i]) 0.5f - inn[i] else out[i] - 0.5f
            (d / k).coerceIn(-1f, 1f)
        }
    }

    /** From every point: how far the nearest one that is [to] in [on] is (pixels). */
    private fun distances(on: BooleanArray, to: Boolean): FloatArray {
        val far = 1e6f
        val g = FloatArray(on.size) { if (on[it] == to) 0f else far }
        fun pass(start: Int, step: Int) {
            val f = FloatArray(N) { g[start + it * step] }
            val v = IntArray(N); val z = FloatArray(N + 1)
            var k = 0; z[0] = -far; z[1] = far
            for (q in 1 until N) {
                fun cross() = ((f[q] + q * q) - (f[v[k]] + v[k] * v[k])) / (2f * q - 2f * v[k])
                var s = cross()
                while (k > 0 && s <= z[k]) { k--; s = cross() }
                k++; v[k] = q; z[k] = s; z[k + 1] = far
            }
            k = 0
            for (q in 0 until N) { while (z[k + 1] < q) k++; g[start + q * step] = (q - v[k]) * (q - v[k]) + f[v[k]] }
        }
        for (x in 0 until N) pass(x, N)
        for (y in 0 until N) pass(y * N, 1)
        return FloatArray(g.size) { sqrt(g[it]) }
    }

    /** Shape [id]'s distances as a picture: its alpha 0..1 = -1..1. */
    private fun picture(id: Int): Bitmap = known(id).let { k ->
        pictures.getOrPut(k) {
            val f = field(k)
            Bitmap.createBitmap(IntArray(f.size) { ((f[it] * 0.5f + 0.5f) * 255f + 0.5f).toInt().coerceIn(0, 255) shl 24 }, N, N, Bitmap.Config.ARGB_8888)
        }
    }

    /** Sets the shape of a shader with [AGSL_SHAPE] (null = none is picked: a small blank picture). */
    fun setShape(sh: RuntimeShader, id: Int?) = sh.setInputShader("ownSd", (if (id == null) blank else picture(id)).let { b ->
        BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }
    })

    private val blank by lazy { Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888) }

    /** `ownCell(x, y, r)` = [sd] of the shape set with [setShape]. */
    const val AGSL_SHAPE = """
uniform shader ownSd;
float ownCell(float x, float y, float r) {
    float s = max(r * 1.2, 0.0001);
    float2 q = float2(x, y) / s;
    float2 c = clamp(q, float2(-1.240234), float2(1.240234));
    return (float(ownSd.eval((c / 1.25 + 1.0) * 64.0).a) * 2.0 - 1.0 + length(q - c)) * s;
}
"""

    // ---- trail textures ----

    /** Trail texture [id]'s strengths 0..1, [TrailTextures.W] × [TrailTextures.H]. */
    fun trail(id: Int): FloatArray = id.coerceIn(0, TrailTextures.defs.size - 1).let { k ->
        trails.getOrPut(k) {
            val b = TrailTextures.bitmap(k)
            val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
            FloatArray(px.size) { (px[it] ushr 24) / 255f }
        }
    }

    /** The strength of trail [f] (repeated once per unit) at [along], [across] -1..1 from edge to edge. */
    fun trailAt(f: FloatArray, along: Float, across: Float): Float {
        if (abs(across) >= 1f) return 0f
        val w = TrailTextures.W; val h = TrailTextures.H
        val u = (along - floor(along)) * w - 0.5f; val v = ((across * 0.5f + 0.5f) * h - 0.5f).coerceIn(0f, h - 1f)
        val fu = floor(u); val i0 = Math.floorMod(fu.toInt(), w); val i1 = (i0 + 1) % w
        val j0 = v.toInt().coerceIn(0, h - 2); val fx = u - fu; val fy = v - j0
        val a = f[j0 * w + i0] + (f[j0 * w + i1] - f[j0 * w + i0]) * fx
        val b = f[(j0 + 1) * w + i0] + (f[(j0 + 1) * w + i1] - f[(j0 + 1) * w + i0]) * fx
        return a + (b - a) * fy
    }

    /** Sets the trail of a shader with [AGSL_TRAIL] (null = none is picked). */
    fun setTrail(sh: RuntimeShader, id: Int?) = sh.setInputShader("ownTrail", (if (id == null) blank else TrailTextures.bitmap(id)).let { b ->
        BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }
    })

    /** `trailAt(along, across)` of the trail set with [setTrail]. */
    const val AGSL_TRAIL = """
uniform shader ownTrail;
float trailAt(float along, float across) {
    if (abs(across) >= 1.0) return 0.0;
    return float(ownTrail.eval(float2(fract(along) * 128.0, clamp((across * 0.5 + 0.5) * 32.0, 0.5, 31.5))).a);
}
"""
}
