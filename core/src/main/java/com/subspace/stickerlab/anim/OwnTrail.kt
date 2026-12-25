package com.subspace.stickerlab.anim

import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Shader
import com.subspace.stickerlab.data.ParamPick
import com.subspace.stickerlab.data.ShapePicks
import kotlin.math.max
import kotlin.math.sqrt

/** An effect's trail is drawn with one of the particles' trail textures ("Trail look"). */
internal val Gx.trailPicked: Boolean get() = ParamPick.of(p(ShapePicks.TRAIL_KEY)) != null

/**
 * The effect's trail with the picked trail texture: a ribbon along [at] (0 = at the head … 1 = its end), [half] wide to each
 * side at the head, narrower by [taper] and see-through at its end, in [color]. false = none is picked: the effect draws its own.
 */
internal fun Gx.ownTrail(c: Canvas, steps: Int, half: Float, color: Int, taper: Float = 0.5f, at: (f: Float, o: PointF) -> Unit): Boolean {
    val id = ParamPick.of(p(ShapePicks.TRAIL_KEY)) ?: return false
    if (half <= 0.05f || color ushr 24 == 0) return true
    val tex = TrailTextures.bitmap(id)
    val n = steps.coerceIn(1, 200) + 1
    val xs = FloatArray(n); val ys = FloatArray(n); val o = PointF()
    for (i in 0 until n) { at(i / (n - 1f), o); xs[i] = o.x; ys[i] = o.y }
    val v = FloatArray(n * 4); val uv = FloatArray(n * 4); val cs = IntArray(n * 2); val ix = ShortArray((n - 1) * 6)
    var nx = 0f; var ny = 0f
    for (i in 0 until n) {
        val dx = xs[max(i - 1, 0)] - xs[minOf(i + 1, n - 1)]; val dy = ys[max(i - 1, 0)] - ys[minOf(i + 1, n - 1)]
        val l = sqrt(dx * dx + dy * dy)
        // (standing still: as wide the way it last went)
        if (l > 1e-4f) { nx = -dy / l; ny = dx / l }
        val f = i / (n - 1f); val hw = half * (1f - taper * f)
        val k = i * 4
        v[k] = xs[i] + nx * hw; v[k + 1] = ys[i] + ny * hw; v[k + 2] = xs[i] - nx * hw; v[k + 3] = ys[i] - ny * hw
        val u = f * (tex.width - 1f) + 0.5f
        uv[k] = u; uv[k + 1] = 0.5f; uv[k + 2] = u; uv[k + 3] = tex.height - 0.5f
        val a = ((color ushr 24) * (1f - f)).toInt().coerceIn(0, 255)
        cs[i * 2] = (color and 0xFFFFFF) or (a shl 24); cs[i * 2 + 1] = cs[i * 2]
    }
    for (i in 0 until n - 1) {
        val b = i * 2; val k = i * 6
        ix[k] = b.toShort(); ix[k + 1] = (b + 1).toShort(); ix[k + 2] = (b + 2).toShort()
        ix[k + 3] = (b + 1).toShort(); ix[k + 4] = (b + 3).toShort(); ix[k + 5] = (b + 2).toShort()
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    paint.shader = BitmapShader(tex, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    c.drawVertices(Canvas.VertexMode.TRIANGLES, v.size, v, 0, uv, 0, cs, 0, ix, 0, ix.size, paint)
    return true
}

/** The categories of [TrailTextures] that are one thing from head to tail; the others repeat along a long line. */
private val WHOLE = setOf("Lines", "Energy & fire")

/** A straight line drawn as trail texture [id], its head at ([x0], [y0]), [half] wide to each side at 0..1 along it. */
internal fun trailLine(c: Canvas, id: Int, x0: Float, y0: Float, x1: Float, y1: Float, color: Int, half: (Float) -> Float) {
    val dx = x1 - x0; val dy = y1 - y0
    val l = sqrt(dx * dx + dy * dy)
    if (l < 0.5f || color ushr 24 == 0) return
    val tex = TrailTextures.bitmap(id)
    val steps = 8
    var most = 0f
    for (i in 0..steps) most = max(most, half(i / steps.toFloat()))
    if (most < 0.05f) return
    val whole = TrailTextures.defs[id.coerceIn(0, TrailTextures.defs.size - 1)].cat in WHOLE
    val times = if (whole) 1f else max(1f, Math.round(l / (most * 2f * TrailTextures.W / TrailTextures.H)).toFloat())
    val n = steps + 1
    val v = FloatArray(n * 4); val uv = FloatArray(n * 4); val cs = IntArray(n * 2) { color }; val ix = ShortArray(steps * 6)
    for (i in 0 until n) {
        val f = i / steps.toFloat(); val h = half(f); val x = x0 + dx * f; val y = y0 + dy * f; val k = i * 4
        v[k] = x - dy / l * h; v[k + 1] = y + dx / l * h; v[k + 2] = x + dy / l * h; v[k + 3] = y - dx / l * h
        val u = if (whole) f * (tex.width - 1f) + 0.5f else f * times * tex.width
        uv[k] = u; uv[k + 1] = 0.5f; uv[k + 2] = u; uv[k + 3] = tex.height - 0.5f
    }
    for (i in 0 until steps) {
        val b = i * 2; val k = i * 6
        ix[k] = b.toShort(); ix[k + 1] = (b + 1).toShort(); ix[k + 2] = (b + 2).toShort()
        ix[k + 3] = (b + 1).toShort(); ix[k + 4] = (b + 3).toShort(); ix[k + 5] = (b + 2).toShort()
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    paint.shader = BitmapShader(tex, if (whole) Shader.TileMode.CLAMP else Shader.TileMode.REPEAT, Shader.TileMode.CLAMP)
    c.drawVertices(Canvas.VertexMode.TRIANGLES, v.size, v, 0, uv, 0, cs, 0, ix, 0, ix.size, paint)
}
