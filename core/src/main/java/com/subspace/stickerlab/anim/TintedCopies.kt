package com.subspace.stickerlab.anim

import android.graphics.Color
import android.graphics.RuntimeShader

/**
 * Many copies of one mask in one color, one over the other ([Effects.drawTintedAll]: an outline is up to
 * 96 of them, a strong glow several), put together by one shader: every copy was a layer of its own put
 * onto the picture so far. The same copies in the same order, rounded where the picture they were put
 * onto was.
 */
object TintedCopies {
    /** The shader for up to so many copies: a loop is written out for its most. */
    private val SIZES = intArrayOf(8, 32, 64, 96)
    val MOST = SIZES.last()

    private fun source(n: Int) = """
uniform shader content;
uniform float4 tint;
uniform float count;
uniform float4 copy[$n];
half4 main(float2 p) {
    float4 acc = float4(0.0);
    for (int i = 0; i < $n; i++) {
        if (float(i) < count) {
            // (a copy's own layer had whole steps too)
            float a = floor(float(content.eval(p - copy[i].xy).a) * 255.0 + 0.5) / 255.0;
            float4 v = tint * (a * copy[i].z);
            acc = floor(clamp(v + acc * (1.0 - v.a), 0.0, 1.0) * 255.0 + 0.5) / 255.0;
        }
    }
    return half4(acc);
}"""

    private val SOURCES = SIZES.associateWith(::source)
    fun sources(): Map<String, String> = SOURCES.map { (n, s) -> "$n tinted copies" to s }.toMap()

    /** The source for [n] copies. */
    fun of(n: Int): String = SOURCES.getValue(SIZES.first { it >= n })

    /** [xy]: how far each copy is off; [alphas]: how strong it is (0..255). */
    fun set(rs: RuntimeShader, xy: FloatArray, color: Int, alphas: IntArray) {
        val n = alphas.size
        val copies = FloatArray(4 * SIZES.first { it >= n })
        for (k in 0 until n) { copies[4 * k] = xy[2 * k]; copies[4 * k + 1] = xy[2 * k + 1]; copies[4 * k + 2] = alphas[k].coerceIn(0, 255) / 255f }
        rs.setFloatUniform("tint", Color.red(color) / 255f, Color.green(color) / 255f, Color.blue(color) / 255f, 1f)
        rs.setFloatUniform("count", n.toFloat())
        rs.setFloatUniform("copy", copies)
    }
}

/** Mask [al] in [color], [strength] times (the last time as strong as what is left): a glow. */
internal fun Effects.drawTintedTimes(c: android.graphics.Canvas, al: Effects.Mask, color: Int, strength: Float, alpha: (Float) -> Int) {
    val a = ArrayList<Int>()
    var s = strength
    while (s > 0f) { a += alpha(minOf(1f, s)); s -= 1f }
    if (a.isNotEmpty()) drawTintedAll(c, al, FloatArray(2 * a.size), color, a.toIntArray())
}

/** Mask [al] in [color] all around itself, [width] px out (rings of copies), and [middle]: once where it is. */
internal fun Effects.drawTintedRings(c: android.graphics.Canvas, al: Effects.Mask, color: Int, width: Float, middle: Boolean = false) {
    val rings = if (width > 6f) 3 else if (width > 2.5f) 2 else 1
    val xy = ArrayList<Float>()
    for (ring in 1..rings) {
        val rr = width * ring / rings
        val steps = (8 + rr * 2).toInt().coerceIn(8, 32)
        for (k in 0 until steps) {
            val ang = TAU * k / steps
            xy += rr * kotlin.math.cos(ang); xy += rr * kotlin.math.sin(ang)
        }
    }
    drawTintedAll(c, al, xy.toFloatArray(), color, IntArray(xy.size / 2) { Color.alpha(color) })
    if (middle) drawTinted(c, al, 0f, 0f, color, Color.alpha(color))
}
