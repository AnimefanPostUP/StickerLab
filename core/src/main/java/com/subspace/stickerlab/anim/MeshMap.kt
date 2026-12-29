package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import java.util.concurrent.atomic.AtomicInteger

/**
 * A mesh warp (Bones) drawn inside the frame ([GpuFast.mesh]). Drawing a mesh *with* a layer needs
 * the layer as a finished picture: the frame stopped, had it drawn and waited for the GPU. Here
 * the mesh is drawn with its own texture coordinates as colors instead (where each pixel comes
 * from, 16 bits per axis), next to the layer in one node, and a shader reads the layer there.
 *
 * A map holds one place per pixel, but a bent mesh soon lies over itself (from 12° at a joint):
 * it is sorted into [sheets] that do not, each with maps of its own, put over each other in order.
 */
object MeshMap {
    /** While [GpuFast.mesh] is on: meshes drawn in the frame / as before after all (Settings → Debug). */
    val inFrame = AtomicInteger()
    val apart = AtomicInteger()

    /** Colors = the coordinate it is asked at along [axis], as a share of the layer's size: high byte in r, low in g. */
    const val MAP = """
uniform float2 wh;
uniform float axis;
half4 main(float2 p) {
    float s = axis < 0.5 ? p.x / wh.x : p.y / wh.y;
    float v = floor(clamp(s, 0.0, 1.0) * 65535.0 + 0.5);
    float hi = floor(v / 256.0);
    return half4(half(hi / 255.0), half((v - hi * 256.0) / 255.0), 0.0, 1.0);
}"""

    /** The most sheets of a mesh drawn this way (bends up to 80° need 7). */
    const val SHEETS = 8

    /** In the cells of `atlas`, `cols` in a row: the layer, then per sheet (the lowest first) the map of x and of y. */
    const val PULL = """
uniform shader atlas;
uniform float2 wh;
uniform float cols;
uniform float sheets;
float2 cell(float i) {
    float r = floor((i + 0.5) / cols);
    return float2(i - r * cols, r) * wh;
}
float part(float2 q) {
    float4 c = floor(float4(atlas.eval(q)) * 255.0 + 0.5);
    return c.a < 128.0 ? -1.0 : (c.r * 256.0 + c.g) / 65535.0;
}
half4 main(float2 p) {
    if (p.x < 0.0 || p.y < 0.0 || p.x >= wh.x || p.y >= wh.y) return half4(0.0);
    float2 q = floor(p) + 0.5;
    float4 acc = float4(0.0);
    for (int i = 0; i < $SHEETS; i++) {
        float k = float(i);
        if (k < sheets) {
            float2 s = float2(part(q + cell(2.0 * k + 1.0)), part(q + cell(2.0 * k + 2.0)));
            if (s.x >= 0.0 && s.y >= 0.0) {
                float4 c = float4(atlas.eval(clamp(s * wh, float2(0.5), wh - 0.5)));
                acc = c + acc * (1.0 - c.a);
            }
        }
    }
    return half4(acc);
}"""

    fun set(pull: RuntimeShader, w: Int, h: Int, sheets: Int) {
        pull.setFloatUniform("wh", w.toFloat(), h.toFloat())
        pull.setFloatUniform("cols", OnePass.columns(2 * sheets + 1, w).toFloat())
        pull.setFloatUniform("sheets", sheets.toFloat())
    }

    /** A paint that draws a mesh as its map along [axis] (0 = x, 1 = y). */
    fun mapPaint(shader: RuntimeShader, w: Int, h: Int, axis: Int) = Paint().apply {
        shader.setFloatUniform("wh", w.toFloat(), h.toFloat())
        shader.setFloatUniform("axis", axis.toFloat())
        this.shader = shader
        blendMode = BlendMode.SRC
        isDither = false
    }

    /** The layer and the maps of [sheets] sheets into the cells of [c] (see [PULL]). [mesh] draws a sheet with a paint; [maps]: a [MAP] shader per axis. */
    fun atlas(c: Canvas, layer: Layer, w: Int, h: Int, sheets: Int, maps: List<RuntimeShader>, mesh: (Canvas, Int, Paint) -> Unit) {
        val fw = w.toFloat(); val fh = h.toFloat()
        val cols = OnePass.columns(2 * sheets + 1, w)
        val paints = List(2) { mapPaint(maps[it], w, h, it) }
        for (i in 0..2 * sheets) {
            c.save()
            c.translate(fw * (i % cols), fh * (i / cols))
            c.clipRect(0f, 0f, fw, fh)
            if (i == 0) layer.draw(c, 0f, 0f, null) else mesh(c, (i - 1) / 2, paints[(i - 1) % 2])
            c.restore()
        }
    }

    /** The layer warped by the mesh of [sheets] sheets, as a layer of the frame; null = not here (too big, or the shader does not compile). */
    internal fun warp(g: GpuEffects, layer: Layer, sheets: Int, mesh: (Canvas, Int, Paint) -> Unit): Layer? {
        val n = 2 * sheets + 1
        val cols = OnePass.columns(n, g.w); val rows = (n + cols - 1) / cols
        if (!OnePass.fits(cols * g.w, rows * g.h)) return null
        val maps = List(2) { GpuPorts.make("mesh map", MAP) { setFloatUniform("axis", 0f) } ?: return null }
        val pull = GpuPorts.make("mesh pull", PULL) { set(this, g.w, g.h, sheets) } ?: return null
        val s = g.nodeSurface(cols * g.w, rows * g.h)
        atlas(s.canvas, layer, g.w, g.h, sheets, maps, mesh)
        return (s.finish() as NodeLayer).also { it.node.setRenderEffect(RenderEffect.createRuntimeShaderEffect(pull, "atlas")) }
    }

    /** The corners of the triangles of [sheet] ([of]: the sheet per triangle), in drawing order; [idx]: those of all. */
    fun part(idx: ShortArray, of: IntArray, sheet: Int): ShortArray {
        val out = ShortArray(3 * of.count { it == sheet })
        var n = 0
        for (k in of.indices) if (of[k] == sheet) for (i in 0..2) out[n++] = idx[3 * k + i]
        return out
    }

    /**
     * The mesh ([g]² cells of [verts], two triangles each: top left, bottom left, bottom right / top left, bottom
     * right, top right) sorted into sheets in which no two triangles lie over each other: a triangle goes one sheet
     * above the highest it covers of those drawn before it, so the sheets one over the other are the mesh as drawn.
     * The sheet per triangle; null = more than [max] sheets.
     */
    fun sheets(verts: FloatArray, g: Int, max: Int): IntArray? = sheets(verts, grid(g), max)

    /** Two triangles per cell of a [g]² grid of (g + 1)² points, split like drawBitmapMesh (top left to bottom right). */
    fun grid(g: Int): ShortArray {
        val idx = ShortArray(g * g * 6)
        var k = 0
        for (y in 0 until g) for (x in 0 until g) {
            val a = y * (g + 1) + x; val b = a + 1; val c = a + g + 1; val d = c + 1
            idx[k++] = a.toShort(); idx[k++] = c.toShort(); idx[k++] = d.toShort()
            idx[k++] = a.toShort(); idx[k++] = d.toShort(); idx[k++] = b.toShort()
        }
        return idx
    }

    /** As above for the triangles [idx] (three corners each). */
    fun sheets(verts: FloatArray, idx: ShortArray, max: Int): IntArray? {
        val n = idx.size / 3
        val tri = FloatArray(n * 6)
        var x0 = Float.MAX_VALUE; var y0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var y1 = -Float.MAX_VALUE
        for (k in 0 until n) {
            val a = idx[3 * k].toInt() and 0xFFFF; val b = idx[3 * k + 1].toInt() and 0xFFFF; val c = idx[3 * k + 2].toInt() and 0xFFFF
            // all turned the same way round (a folded one is seen from behind)
            val flip = (verts[2 * b] - verts[2 * a]) * (verts[2 * c + 1] - verts[2 * a + 1]) - (verts[2 * b + 1] - verts[2 * a + 1]) * (verts[2 * c] - verts[2 * a]) < 0f
            val o = k * 6
            put(tri, o, verts, a); put(tri, o + 2, verts, if (flip) c else b); put(tri, o + 4, verts, if (flip) b else c)
            for (i in 0..2) {
                val x = tri[o + 2 * i]; val y = tri[o + 2 * i + 1]
                if (!x.isFinite() || !y.isFinite()) return null
                x0 = minOf(x0, x); x1 = maxOf(x1, x); y0 = minOf(y0, y); y1 = maxOf(y1, y)
            }
        }
        // the triangles by where they are: only those in the same places can lie over each other
        val sx = BUCKETS / (x1 - x0).coerceAtLeast(1f); val sy = BUCKETS / (y1 - y0).coerceAtLeast(1f)
        val buckets = arrayOfNulls<IntArray>(BUCKETS * BUCKETS); val used = IntArray(BUCKETS * BUCKETS)
        val seen = IntArray(n) { -1 }
        val sheet = IntArray(n)
        for (k in 0 until n) {
            val o = k * 6
            val l = minOf(tri[o], tri[o + 2], tri[o + 4]); val r = maxOf(tri[o], tri[o + 2], tri[o + 4])
            val t = minOf(tri[o + 1], tri[o + 3], tri[o + 5]); val b = maxOf(tri[o + 1], tri[o + 3], tri[o + 5])
            val bx0 = ((l - x0) * sx).toInt().coerceIn(0, BUCKETS - 1); val bx1 = ((r - x0) * sx).toInt().coerceIn(0, BUCKETS - 1)
            val by0 = ((t - y0) * sy).toInt().coerceIn(0, BUCKETS - 1); val by1 = ((b - y0) * sy).toInt().coerceIn(0, BUCKETS - 1)
            var up = 0
            for (by in by0..by1) for (bx in bx0..bx1) {
                val at = by * BUCKETS + bx
                val list = buckets[at] ?: IntArray(16).also { buckets[at] = it }
                for (i in 0 until used[at]) {
                    val j = list[i]
                    if (seen[j] == k) continue
                    seen[j] = k
                    if (sheet[j] >= up && over(tri, o, j * 6)) up = sheet[j] + 1
                }
                if (up >= max) return null
                val room = if (used[at] == list.size) list.copyOf(list.size * 2).also { buckets[at] = it } else list
                room[used[at]++] = k
            }
            sheet[k] = up
        }
        return sheet
    }

    private const val BUCKETS = 32

    /** Triangles closer than this (px) to only touching do not lie over each other. */
    private const val TOUCH = 0.02f

    private fun put(to: FloatArray, o: Int, verts: FloatArray, v: Int) { to[o] = verts[2 * v]; to[o + 1] = verts[2 * v + 1] }

    /** Triangles at [a] and [b] of [t] (same way round) share more than an edge: no edge of either has the other wholly outside. */
    private fun over(t: FloatArray, a: Int, b: Int): Boolean = !apart(t, a, b) && !apart(t, b, a)

    private fun apart(t: FloatArray, a: Int, b: Int): Boolean {
        for (i in 0..2) {
            val px = t[a + 2 * i]; val py = t[a + 2 * i + 1]
            val ex = t[a + 2 * ((i + 1) % 3)] - px; val ey = t[a + 2 * ((i + 1) % 3) + 1] - py
            val len = kotlin.math.sqrt(ex * ex + ey * ey)
            // nothing of a triangle without area is drawn
            if (len < 1e-6f) return true
            var most = -Float.MAX_VALUE
            for (j in 0..2) most = maxOf(most, (ex * (t[b + 2 * j + 1] - py) - ey * (t[b + 2 * j] - px)) / len)
            if (most <= TOUCH) return true
        }
        return false
    }
}
