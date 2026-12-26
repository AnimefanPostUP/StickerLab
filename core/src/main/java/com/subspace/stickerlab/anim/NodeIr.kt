package com.subspace.stickerlab.anim

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/*
 * The intermediate form of a Node effect (docs/node-effects.md §3.1): a DAG of scalar operations
 * in SSA form. Node definitions ([NodeLib]) build it, [NodeCompiler] cuts it into stages, the GPU
 * prints it as AGSL ([NodeAgsl]) and the CPU runs it on tiles ([NodeCpu]). Every operation has one
 * meaning, defined once here ([NodeMath]) and mirrored by the AGSL library.
 */

/** An IR operation: [arity] scalar arguments, [outs] results (more than one: read with [PROJ]). */
enum class Op(val arity: Int, val outs: Int = 1) {
    /** A constant ([Ir.k]). */
    CONST(0),
    /** A per-frame input ([Ir.aux] = slot of [Ir.inputs]). */
    IN(0),
    /** The pixel's center in layer pixels. */
    X(0), Y(0),
    ADD(2), SUB(2), MUL(2), DIV(2), MIN(2), MAX(2), POW(2), ATAN2(2),
    /** Floored modulo (Blender's "floored modulo", Python's %). */
    MOD(2),
    /** Truncated modulo (C's fmod). */
    FMOD(2),
    LT(2), GT(2),
    NEG(1), ABS(1), FLOOR(1), CEIL(1), FRACT(1), SQRT(1), EXP(1), LOG(1),
    SIN(1), COS(1), TAN(1), ASIN(1), ACOS(1), ATAN(1), SIGN(1), TRUNC(1),
    /** a[0] > 0.5 ? a[1] : a[2]. */
    SEL(3),
    /** A float hash 0..1 of three numbers ([NodeMath.hsh], the shaders' `hsh`). */
    HASH(3),
    /** Value noise 0..1 at x, y with seed s ([NodeMath.vnoise]). */
    VNOISE(3),
    /** Voronoi of x, y, randomness, seed: nearest distance, second distance, id of the nearest cell, id of the second. */
    VORONOI(4, 4),
    /** Voronoi as [VORONOI]: the nearest cell's point x, y, its id, its distance. */
    VORPOS(4, 4),
    RGB2HSV(3, 3), HSV2RGB(3, 3),
    /** Image [Ir.aux] read at x, y (texture pixels): straight r, g, b, a. [Ir.aux2] = extension × 2 + closest. */
    SAMPLE(2, 4),
    /** Result [Ir.aux] of the multi-result operation a[0]. */
    PROJ(1),
}

/** Where a per-frame input comes from (computed once per frame by [NodeEnv]). */
sealed class InSrc {
    /** An effect value (a socket's own value) with its [def]ault. */
    data class Param(val key: String, val def: Float) : InSrc()
    /** Channel [ch] (0 = r .. 3 = a, 0..1) of an effect color. */
    data class ColorCh(val key: String, val ch: Int, val def: Int) : InSrc()
    data class Builtin(val b: NodeBuiltin) : InSrc()
    /** Size of image [img] in texture pixels: [comp] 0 = width, 1 = height. */
    data class ImgSize(val img: Int, val comp: Int) : InSrc()
    /** Entry [i] (a, b, tx, c, d, ty; element units) of Motion stack node [node]'s matrix this frame. */
    data class Motion(val node: String, val i: Int) : InSrc()
    /** Value [i] of data node [node] (Bone data, Particle system, Particle data) this frame: [NodeData]. */
    data class Data(val node: String, val i: Int) : InSrc()
}

enum class NodeBuiltin {
    /** Loop time 0..1. */
    TIME,
    /** The element's size unit (px). */
    UNIT,
    /** The effect's anchor (px). */
    CX, CY,
    /** The element's box (px): left, top, width, height. */
    BL, BT, BW, BH,
    /** The frame in the layer (px): left, top, width, height. */
    FL, FT, FW, FH,
    /** The element's random seed as a small number. */
    SEED,
    /** The Repeat node's pass: its index (0 ..) and how many passes there are (1 without one). */
    ITER, ITERS,
}

/** An image a stage can read: the element's layer, another element's picture, or a stage's result. */
sealed class ImgSrc {
    object Layer : ImgSrc()
    data class Picture(val element: String) : ImgSrc()
    data class Stage(val n: Int) : ImgSrc()
    /** What the Grab pass node called [name] stored ([GrabPass]): where it is in the frame, or fitted to the element's box ([place]: [com.subspace.stickerlab.data.Grabs.PLACES]). */
    data class Grab(val name: String, val place: Int) : ImgSrc()
    /** What the Buffer write node called [name] kept in the frame before ([Buffers]). */
    data class Buffer(val name: String) : ImgSrc()

    /** How far away what is seen there is, as gray ([DepthPicture]): [of] the scene, the layers below the element, or the element as if round. */
    data class Depth(val of: Int) : ImgSrc() {
        companion object { const val SCENE = 0; const val BELOW = 1; const val ROUND = 2 }
    }

    /** In layer pixels (the layer, stage results) rather than its own pixels (pictures). */
    val layerLike: Boolean get() = this !is Picture
}

/** Four IR values (a vector uses x, y, z; a float has the same value in all four). */
class V(val x: Int, val y: Int, val z: Int, val w: Int) {
    operator fun get(i: Int) = when (i) { 0 -> x; 1 -> y; 2 -> z; else -> w }
    companion object {
        fun all(v: Int) = V(v, v, v, v)
    }
}

/**
 * The IR being built: instructions in order (every argument comes before its user, so the order
 * is a topological one), shared when equal (hash-consing) and folded when constant.
 */
class Ir {
    val ops = ArrayList<Op>()
    val args = ArrayList<IntArray>()
    val k = ArrayList<Float>()
    val aux = ArrayList<Int>()
    val aux2 = ArrayList<Int>()
    /** Depends on the pixel (x, y or a texture read): computed per pixel; else once per frame. */
    val vary = ArrayList<Boolean>()

    val inputs = ArrayList<InSrc>()
    private val inputIdx = HashMap<InSrc, Int>()
    val images = ArrayList<ImgSrc>()

    private data class Key(val op: Op, val a0: Int, val a1: Int, val a2: Int, val a3: Int, val k: Int, val aux: Int, val aux2: Int)
    private val memo = HashMap<Key, Int>()

    val size get() = ops.size

    fun image(src: ImgSrc): Int {
        val i = images.indexOf(src)
        if (i >= 0) return i
        images += src
        return images.size - 1
    }

    fun c(v: Float): Int = add(Op.CONST, IntArray(0), v, 0, 0)

    fun input(src: InSrc): Int {
        val slot = inputIdx.getOrPut(src) { inputs += src; inputs.size - 1 }
        return add(Op.IN, IntArray(0), 0f, slot, 0)
    }

    fun builtin(b: NodeBuiltin) = input(InSrc.Builtin(b))

    fun isConst(v: Int) = ops[v] == Op.CONST
    fun constOf(v: Int) = k[v]

    /** Operation [o] of [a] (folded when every argument is a constant, shared when already made). */
    fun op(o: Op, vararg a: Int, aux: Int = 0, aux2: Int = 0): Int {
        require(a.size == o.arity) { "$o takes ${o.arity} arguments" }
        var aa = a
        // canonical order of commutative operations (more sharing)
        if ((o == Op.ADD || o == Op.MUL || o == Op.MIN || o == Op.MAX) && aa[0] > aa[1]) aa = intArrayOf(aa[1], aa[0])
        simplify(o, aa)?.let { return it }
        if (o.arity > 0 && o != Op.SAMPLE && o != Op.PROJ && o.outs == 1 && aa.all { isConst(it) }) {
            return c(NodeMath.eval(o, aa.map { k[it] }.toFloatArray()))
        }
        if (o == Op.PROJ && !isConst(aa[0]) && ops[aa[0]] != Op.SAMPLE && args[aa[0]].all { isConst(it) }) {
            val t = NodeMath.tuple(ops[aa[0]], args[aa[0]].map { k[it] }.toFloatArray())
            return c(t[aux])
        }
        return add(o, aa, 0f, aux, aux2)
    }

    private fun simplify(o: Op, a: IntArray): Int? {
        fun cv(i: Int) = if (isConst(a[i])) k[a[i]] else Float.NaN
        return when (o) {
            Op.ADD -> if (cv(0) == 0f) a[1] else if (cv(1) == 0f) a[0] else null
            Op.SUB -> if (cv(1) == 0f) a[0] else null
            Op.MUL -> if (cv(0) == 1f) a[1] else if (cv(1) == 1f) a[0] else if (cv(0) == 0f || cv(1) == 0f) c(0f) else null
            Op.DIV -> if (cv(1) == 1f) a[0] else null
            Op.SEL -> if (isConst(a[0])) (if (k[a[0]] > 0.5f) a[1] else a[2]) else if (a[1] == a[2]) a[1] else null
            Op.MIN, Op.MAX -> if (a[0] == a[1]) a[0] else null
            else -> null
        }
    }

    private fun add(o: Op, a: IntArray, kv: Float, ax: Int, ax2: Int): Int {
        val key = Key(o, a.getOrElse(0) { -1 }, a.getOrElse(1) { -1 }, a.getOrElse(2) { -1 }, a.getOrElse(3) { -1 }, kv.toRawBits(), ax, ax2)
        memo[key]?.let { return it }
        val v = ops.size
        ops += o; args += a; k += kv; aux += ax; aux2 += ax2
        vary += o == Op.X || o == Op.Y || o == Op.SAMPLE || a.any { vary[it] }
        memo[key] = v
        return v
    }

    // ---- building helpers (the node definitions' vocabulary) --------------------------------------

    fun add(a: Int, b: Int) = op(Op.ADD, a, b)
    fun sub(a: Int, b: Int) = op(Op.SUB, a, b)
    fun mul(a: Int, b: Int) = op(Op.MUL, a, b)
    fun div(a: Int, b: Int) = op(Op.DIV, a, b)
    fun min(a: Int, b: Int) = op(Op.MIN, a, b)
    fun max(a: Int, b: Int) = op(Op.MAX, a, b)
    fun neg(a: Int) = op(Op.NEG, a)
    fun abs(a: Int) = op(Op.ABS, a)
    fun floor(a: Int) = op(Op.FLOOR, a)
    fun fract(a: Int) = op(Op.FRACT, a)
    fun sqrt(a: Int) = op(Op.SQRT, a)
    fun sin(a: Int) = op(Op.SIN, a)
    fun cos(a: Int) = op(Op.COS, a)
    fun lt(a: Int, b: Int) = op(Op.LT, a, b)
    fun gt(a: Int, b: Int) = op(Op.GT, a, b)
    fun sel(c: Int, a: Int, b: Int) = op(Op.SEL, c, a, b)
    fun mod(a: Int, b: Int) = op(Op.MOD, a, b)
    fun pow(a: Int, b: Int) = op(Op.POW, a, b)
    fun clamp01(a: Int) = min(max(a, c(0f)), c(1f))
    fun clamp(a: Int, lo: Int, hi: Int) = min(max(a, lo), hi)
    fun mix(a: Int, b: Int, f: Int) = add(a, mul(sub(b, a), f))
    fun smooth(e0: Int, e1: Int, x: Int): Int {
        val t = clamp01(div(sub(x, e0), sub(e1, e0)))
        return mul(mul(t, t), sub(c(3f), mul(c(2f), t)))
    }
    fun len2(x: Int, y: Int) = sqrt(add(mul(x, x), mul(y, y)))
    fun proj(t: Int, i: Int) = op(Op.PROJ, t, aux = i)

    fun hash(a: Int, b: Int, s: Int) = op(Op.HASH, a, b, s)
    fun vnoise(x: Int, y: Int, s: Int) = op(Op.VNOISE, x, y, s)

    fun vec(x: Int, y: Int, z: Int = c(0f)) = V(x, y, z, c(1f))
    fun vmap(a: V, f: (Int) -> Int) = V(f(a.x), f(a.y), f(a.z), a.w)
    fun vzip(a: V, b: V, f: (Int, Int) -> Int) = V(f(a.x, b.x), f(a.y, b.y), f(a.z, b.z), a.w)
    fun lum(c: V) = add(add(mul(c.x, this.c(0.299f)), mul(c.y, this.c(0.587f))), mul(c.z, this.c(0.114f)))
}

/** The meaning of every scalar operation (constant folding, the per-frame pass, the CPU VM). */
object NodeMath {
    fun fr(v: Float) = v - floor(v)

    fun sdiv(a: Float, b: Float) = if (b == 0f) 0f else a / b

    /** Blender's pow: a negative base only with a whole exponent. */
    fun spow(a: Float, b: Float): Float {
        if (a > 0f) return a.pow(b)
        if (a == 0f) return if (b > 0f) 0f else if (b == 0f) 1f else 0f
        if (b != floor(b)) return 0f
        val r = (-a).pow(b)
        return if (floor(b / 2f) * 2f != b) -r else r
    }

    fun slog(a: Float) = if (a > 0f) ln(a) else 0f
    fun ssqrt(a: Float) = if (a > 0f) sqrt(a) else 0f
    fun fmodF(a: Float, b: Float) = if (b == 0f) 0f else a - b * floor(a / b)
    fun trunc(a: Float) = if (a < 0f) -floor(-a) else floor(a)
    fun fmodT(a: Float, b: Float) = if (b == 0f) 0f else a - b * trunc(a / b)

    fun hsh(a: Float, b: Float, s: Float): Float {
        var x = fr(a * 0.1031f); var y = fr(b * 0.1030f); var z = fr(s * 0.0973f)
        val d = x * (y + 33.33f) + y * (z + 33.33f) + z * (x + 33.33f)
        x += d; y += d; z += d
        return fr((x + y) * z)
    }

    fun vnoise(x: Float, y: Float, s: Float): Float {
        val x0 = floor(x); val y0 = floor(y)
        val fx = x - x0; val fy = y - y0
        val ux = fx * fx * (3f - 2f * fx); val uy = fy * fy * (3f - 2f * fy)
        val a = hsh(x0, y0, s); val b = hsh(x0 + 1f, y0, s)
        val c = hsh(x0, y0 + 1f, s); val e = hsh(x0 + 1f, y0 + 1f, s)
        return a + (b - a) * ux + (c - a) * uy + (a - b - c + e) * ux * uy
    }

    fun voronoi(x: Float, y: Float, rnd: Float, s: Float, o: FloatArray) {
        val ix = floor(x); val iy = floor(y)
        val r = rnd.coerceIn(0f, 1f)
        var f1 = 9f; var f2 = 9f; var id1 = 0f; var id2 = 0f
        for (j in -1..1) for (i in -1..1) {
            val ax = ix + i; val ay = iy + j
            val px = ax + 0.5f + (hsh(ax, ay, s) - 0.5f) * r
            val py = ay + 0.5f + (hsh(ax, ay, s + 1f) - 0.5f) * r
            val dx = x - px; val dy = y - py
            val d = sqrt(dx * dx + dy * dy)
            if (d < f1) { f2 = f1; id2 = id1; f1 = d; id1 = hsh(ax, ay, s + 2f) }
            else if (d < f2) { f2 = d; id2 = hsh(ax, ay, s + 2f) }
        }
        o[0] = f1; o[1] = f2; o[2] = id1; o[3] = id2
    }

    /** The nearest cell point of [voronoi]: x, y, its id, its distance. */
    fun vorpos(x: Float, y: Float, rnd: Float, s: Float, o: FloatArray) {
        val ix = floor(x); val iy = floor(y)
        val r = rnd.coerceIn(0f, 1f)
        var f1 = 9f; var bx = 0f; var by = 0f; var id1 = 0f
        for (j in -1..1) for (i in -1..1) {
            val ax = ix + i; val ay = iy + j
            val px = ax + 0.5f + (hsh(ax, ay, s) - 0.5f) * r
            val py = ay + 0.5f + (hsh(ax, ay, s + 1f) - 0.5f) * r
            val dx = x - px; val dy = y - py
            val d = sqrt(dx * dx + dy * dy)
            if (d < f1) { f1 = d; bx = px; by = py; id1 = hsh(ax, ay, s + 2f) }
        }
        o[0] = bx; o[1] = by; o[2] = id1; o[3] = f1
    }

    fun rgb2hsv(r: Float, g: Float, b: Float, o: FloatArray) {
        val mx = max(r, max(g, b)); val mn = min(r, min(g, b)); val d = mx - mn
        var h = 0f
        if (d >= 1e-5f) {
            h = when (mx) {
                r -> ((g - b) / d) / 6f
                g -> ((b - r) / d + 2f) / 6f
                else -> ((r - g) / d + 4f) / 6f
            }
        }
        if (h < 0f) h += 1f
        o[0] = h; o[1] = if (mx <= 0f) 0f else d / mx; o[2] = mx; o[3] = 0f
    }

    fun hsv2rgb(h: Float, s: Float, v: Float, o: FloatArray) {
        val ss = s.coerceIn(0f, 1f); val vv = v.coerceIn(0f, 1f)
        fun ch(off: Float): Float {
            val k = (abs(fr(h + off) * 6f - 3f) - 1f).coerceIn(0f, 1f)
            return vv * (1f + (k - 1f) * ss)
        }
        o[0] = ch(1f); o[1] = ch(2f / 3f); o[2] = ch(1f / 3f); o[3] = 0f
    }

    /** A single-result operation of the constants [a]. */
    fun eval(o: Op, a: FloatArray): Float = when (o) {
        Op.ADD -> a[0] + a[1]
        Op.SUB -> a[0] - a[1]
        Op.MUL -> a[0] * a[1]
        Op.DIV -> sdiv(a[0], a[1])
        Op.MIN -> min(a[0], a[1])
        Op.MAX -> max(a[0], a[1])
        Op.POW -> spow(a[0], a[1])
        Op.ATAN2 -> atan2(a[0], a[1])
        Op.MOD -> fmodF(a[0], a[1])
        Op.FMOD -> fmodT(a[0], a[1])
        Op.LT -> if (a[0] < a[1]) 1f else 0f
        Op.GT -> if (a[0] > a[1]) 1f else 0f
        Op.NEG -> -a[0]
        Op.ABS -> abs(a[0])
        Op.FLOOR -> floor(a[0])
        Op.CEIL -> kotlin.math.ceil(a[0])
        Op.FRACT -> fr(a[0])
        Op.SQRT -> ssqrt(a[0])
        Op.EXP -> exp(a[0])
        Op.LOG -> slog(a[0])
        Op.SIN -> sin(a[0])
        Op.COS -> cos(a[0])
        Op.TAN -> tan(a[0])
        Op.ASIN -> asin(a[0].coerceIn(-1f, 1f))
        Op.ACOS -> acos(a[0].coerceIn(-1f, 1f))
        Op.ATAN -> atan(a[0])
        Op.SIGN -> sign(a[0])
        Op.TRUNC -> trunc(a[0])
        Op.SEL -> if (a[0] > 0.5f) a[1] else a[2]
        Op.HASH -> hsh(a[0], a[1], a[2])
        Op.VNOISE -> vnoise(a[0], a[1], a[2])
        else -> throw IllegalArgumentException("$o is not a single-result operation of constants")
    }

    /** A multi-result operation of the constants [a] (not SAMPLE). */
    fun tuple(o: Op, a: FloatArray): FloatArray {
        val out = FloatArray(4)
        when (o) {
            Op.VORONOI -> voronoi(a[0], a[1], a[2], a[3], out)
            Op.VORPOS -> vorpos(a[0], a[1], a[2], a[3], out)
            Op.RGB2HSV -> rgb2hsv(a[0], a[1], a[2], out)
            Op.HSV2RGB -> hsv2rgb(a[0], a[1], a[2], out)
            else -> throw IllegalArgumentException("$o has no constant results")
        }
        return out
    }
}
