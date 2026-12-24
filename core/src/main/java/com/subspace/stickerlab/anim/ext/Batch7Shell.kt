package com.subspace.stickerlab.anim

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The shared "material shell" of the batch 7 materials: per pixel, the surface normal of a dome
 * that rises from the shape's edge, the place in element units and the incoming color; the
 * material's kernel writes the new color. anim/GpuBatch7.kt builds the same in AGSL.
 */

/** What a batch 7 material kernel sees and writes, one object reused for every pixel. */
internal class BkPx {
    /** Pixel center (layer pixels). */
    var px = 0f
    var py = 0f
    /** Place from the element's center, in element sizes. */
    var qx = 0f
    var qy = 0f
    /** Distance inside the shape (pixels), and 0 at the edge .. 1 a bevel inside. */
    var d = 0f
    var k = 0f
    var nx = 0f
    var ny = 0f
    var nz = 1f
    /** Incoming color. */
    var cr = 0f
    var cg = 0f
    var cb = 0f
    var ca = 0f
    /** Resulting color. */
    var r = 0f
    var g = 0f
    var b = 0f
    var a = 0f
    /** The last [tap] (straight color). */
    var tr = 0f
    var tg = 0f
    var tb = 0f
    var ta = 0f

    lateinit var src: IntArray
    var w = 0
    var h = 0

    fun tap(x: Float, y: Float) {
        val s = Px.sample(src, w, h, x, y)
        ta = (s ushr 24) / 255f
        tr = ((s shr 16) and 255) / 255f
        tg = ((s shr 8) and 255) / 255f
        tb = (s and 255) / 255f
    }

    fun lum() = 0.299f * r + 0.587f * g + 0.114f * b
    fun lumIn() = 0.299f * cr + 0.587f * cg + 0.114f * cb

    fun set(x: Float, y: Float, z: Float) { r = x; g = y; b = z }
    fun set(c: FloatArray) { r = c[0]; g = c[1]; b = c[2] }
    fun mixTo(c: FloatArray, f: Float) = mixTo(c[0], c[1], c[2], f)
    fun mixTo(x: Float, y: Float, z: Float, f: Float) {
        val v = if (f < 0f) 0f else if (f > 1f) 1f else f
        r += (x - r) * v; g += (y - g) * v; b += (z - b) * v
    }
    fun add(v: Float) { r += v; g += v; b += v }
    fun mul(v: Float) { r *= v; g *= v; b *= v }

    /** Diffuse light from the upper left. */
    fun dif() = max(0f, -0.45f * nx - 0.6f * ny + 0.66f * nz)
    /** A highlight of sharpness [p]. */
    fun spec(p: Float) = max(0f, -0.247f * nx - 0.329f * ny + 0.911f * nz).pow(p)
}

/** Per-frame values of a material: element size, center, bevel, normal step, strength, speed and five of its own. */
internal fun Gx.bkV(bevel: Float, p1: Float = 0f, p2: Float = 0f, p3: Float = 0f, p4: Float = 0f, p5: Float = 0f): FloatArray {
    val s = elem
    val bv = max(2f, s * bevel)
    return floatArrayOf(
        s, bounds.centerX(), bounds.centerY(), bv,
        max(1f, (bv * 0.2f).roundToInt().toFloat()), amt, sp.toFloat(), p1,
        p2, p3, p4, p5,
    )
}

internal fun bkRgb(c: Int) = floatArrayOf(((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f, (c and 255) / 255f)

/**
 * Runs [f] on every pixel of the shape ([all]: on transparent ones too, for materials that reach
 * past it) with the values [v] of [bkV]; [dist] = the kernel needs the edge distance.
 */
internal fun Gx.bkShell(v: FloatArray, dist: Boolean = true, all: Boolean = false, f: BkPx.() -> Unit): PassFn {
    val s = v[0]; val bx = v[1]; val by = v[2]; val bv = v[3]; val e = v[4].toInt(); val k = v[5]
    return PassFn { src, dst ->
        val dd = if (dist) Px.distance(src, w, h, cap = bv + e * 2 + 2f) else null
        val p = BkPx()
        p.src = src; p.w = w; p.h = h
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val c = src[i]
            if (!all && (c ushr 24) == 0) continue
            p.px = x + 0.5f; p.py = y + 0.5f
            p.qx = (p.px - bx) / s; p.qy = (p.py - by) / s
            p.ca = (c ushr 24) / 255f
            p.cr = ((c shr 16) and 255) / 255f; p.cg = ((c shr 8) and 255) / 255f; p.cb = (c and 255) / 255f
            if (dd != null) {
                p.d = dd[i]
                p.k = min(1f, p.d / bv)
                val gx = (dd[y * w + min(w - 1, x + e)] - dd[y * w + max(0, x - e)]) / (2f * e)
                val gy = (dd[min(h - 1, y + e) * w + x] - dd[max(0, y - e) * w + x]) / (2f * e)
                val m = 1f - p.k
                val nx = -gx * m; val ny = -gy * m; val nz = sqrt(max(0f, 1f - m * m)) + 0.25f
                val l = sqrt(nx * nx + ny * ny + nz * nz)
                p.nx = nx / l; p.ny = ny / l; p.nz = nz / l
            }
            p.r = p.cr; p.g = p.cg; p.b = p.cb; p.a = p.ca
            p.f()
            val oa = min(1f, max(0f, p.a))
            val na = p.ca + (oa - p.ca) * k
            if (na <= 0.002f) continue
            fun ch(src0: Float, out: Float): Int {
                val pm = src0 * p.ca + (min(1f, max(0f, out)) * oa - src0 * p.ca) * k
                return min(255, max(0, (pm / na * 255f + 0.5f).toInt()))
            }
            dst[i] = ((na * 255f + 0.5f).toInt() shl 24) or (ch(p.cr, p.r) shl 16) or (ch(p.cg, p.g) shl 8) or ch(p.cb, p.b)
        }
    }
}

/** A turn of [k] loops at [t] as a circle offset, for the looping noise. */
internal fun Gx.bkLoop(x: Float, y: Float, s: Int): Float {
    val a = TAU * sp * t
    return noise(x + 0.8f * cos(a), y + 0.8f * sin(a), s)
}

/** Nearest jittered cell points: o = (f1, f2, f3, site x, site y) in cell units. */
internal fun Gx.bkVor(x: Float, y: Float, s: Int, o: FloatArray) {
    val ix = kotlin.math.floor(x).toInt(); val iy = kotlin.math.floor(y).toInt()
    var f1 = 9f; var f2 = 9f; var f3 = 9f; var sx = 0f; var sy = 0f
    for (j in -1..1) for (i in -1..1) {
        val ax = ix + i; val ay = iy + j
        val px = ax + 0.15f + 0.7f * hash(ax, ay, s); val py = ay + 0.15f + 0.7f * hash(ax, ay, s + 1)
        val d = sqrt((x - px) * (x - px) + (y - py) * (y - py))
        if (d < f1) { f3 = f2; f2 = f1; f1 = d; sx = px; sy = py } else if (d < f2) { f3 = f2; f2 = d } else if (d < f3) f3 = d
    }
    o[0] = f1; o[1] = f2; o[2] = f3; o[3] = sx; o[4] = sy
}

/** Distance from (x, y) to the bisector of the two nearest sites: a border line of even width (cell units). */
internal fun Gx.bkEdge(x: Float, y: Float, s: Int): Float {
    val ix = kotlin.math.floor(x).toInt(); val iy = kotlin.math.floor(y).toInt()
    var f1 = 99f; var ax0 = 0f; var ay0 = 0f
    for (j in -1..1) for (i in -1..1) {
        val ax = ix + i; val ay = iy + j
        val px = ax + 0.15f + 0.7f * hash(ax, ay, s); val py = ay + 0.15f + 0.7f * hash(ax, ay, s + 1)
        val d = (x - px) * (x - px) + (y - py) * (y - py)
        if (d < f1) { f1 = d; ax0 = px; ay0 = py }
    }
    var best = 9f
    for (j in -1..1) for (i in -1..1) {
        val ax = ix + i; val ay = iy + j
        val px = ax + 0.15f + 0.7f * hash(ax, ay, s); val py = ay + 0.15f + 0.7f * hash(ax, ay, s + 1)
        val dx = px - ax0; val dy = py - ay0
        val l = sqrt(dx * dx + dy * dy)
        if (l < 1e-4f) continue
        val e = (((ax0 + px) * 0.5f - x) * dx + ((ay0 + py) * 0.5f - y) * dy) / l
        if (e < best) best = e
    }
    return best
}

internal fun bkSin(v: Float) = sin(TAU * v)
