package com.subspace.stickerlab.anim

import java.util.concurrent.FutureTask
import java.util.stream.IntStream
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A picture worked out from the one before it (water, smoke…), on a square grid of [n] × [n] cells.
 * [LoopSim] runs it and keeps one loop. What drives it repeats every loop, so it only depends on
 * the settings and where in the loop it is: never on the frames that were drawn before.
 */
abstract class SimRun(val n: Int, val channels: Int) {
    /** Steps in one loop. */
    abstract val steps: Int
    /** Loops run before the one that is kept, until nothing of the start is left. */
    abstract val warm: Int
    /** Moments of the loop that are kept (it is blended between them): [steps] is a multiple of it, or it would move in jerks. */
    abstract val frames: Int
    /** Its picture now, one plane of n × n after the other. */
    abstract val state: FloatArray
    abstract fun step(k: Int)
    /** The run itself is led back to where the loop began, for ones that never come back on their own; else only the pictures are blended. */
    open val led = false
}

/** One loop of a [SimRun]. */
class LoopSim private constructor(val n: Int, val channels: Int, private val kept: Array<ShortArray>, private val most: Float) {
    private val bytes = kept.sumOf { it.size * 2L }

    /** Its planes at loop time [t]. */
    fun at(t: Float): FloatArray {
        val f = (t - floor(t)) * kept.size
        val i = f.toInt().coerceAtMost(kept.size - 1); val k = f - i
        val a = kept[i]; val b = kept[(i + 1) % kept.size]
        val s = most / 32767f
        return FloatArray(a.size) { (a[it] + (b[it] - a[it]) * k) * s }
    }

    /** How strong it usually gets: all but the strongest 2 % of the first plane stay under this. */
    val level: Float by lazy {
        val v = FloatArray(4096) { k -> abs(kept[k * 7 % kept.size][(k * 7919L % (n * n)).toInt()] * most / 32767f) }
        v.sort()
        v[(v.size * 0.98f).toInt()].coerceAtLeast(1e-6f)
    }

    /** As [level], for how steep the first plane is (per cell). */
    val steep: Float by lazy {
        val v = FloatArray(4096) { k ->
            val p = kept[k * 7 % kept.size]; val x = 1 + (k * 7919 % (n - 2)); val y = 1 + (k * 6151 % (n - 2)); val i = y * n + x
            val a = (p[i + 1] - p[i - 1]) * 0.5f; val b = (p[i + n] - p[i - n]) * 0.5f
            sqrt(a * a + b * b) * most / 32767f
        }
        v.sort()
        v[(v.size * 0.95f).toInt()].coerceAtLeast(1e-6f)
    }

    companion object {
        /** The last part of the loop, over which it goes over into its beginning. */
        private const val SEAM = 0.25f
        /** Memory for the loops kept. */
        private const val MOST_BYTES = 24L shl 20

        private val cache = LinkedHashMap<Any, FutureTask<LoopSim>>(16, 0.75f, true)

        /** The loop of these settings ([key]), run once: other threads that need it too wait for it. */
        fun of(key: Any, make: () -> SimRun): LoopSim {
            var mine = false
            val task = synchronized(cache) { cache.getOrPut(key) { mine = true; FutureTask { record(make()) } } }
            if (mine) {
                task.run()
                synchronized(cache) {
                    var sum = 0L
                    // (from the last used on; the newest always stays)
                    for (k in cache.keys.toList().reversed()) {
                        val done = cache[k]?.takeIf { it.isDone } ?: continue
                        sum += runCatching { done.get().bytes }.getOrDefault(0L)
                        if (sum > MOST_BYTES && k != key) cache.remove(k)
                    }
                }
            }
            return task.get()
        }

        fun clear() = synchronized(cache) { cache.clear() }

        internal fun record(run: SimRun): LoopSim {
            val count = run.frames
            val first = (count * (1f - SEAM)).toInt()
            fun at(i: Int) = i * run.steps / count
            fun steps(i: Int) { for (k in at(i) until at(i + 1)) run.step(k) }
            repeat(max(0, run.warm - 1)) { for (k in 0 until run.steps) run.step(k) }
            // the end of the loop before: it runs into the beginning of the one that is kept
            val before = arrayOfNulls<FloatArray>(count)
            for (i in 0 until count) {
                if (i >= first) before[i] = run.state.copyOf()
                steps(i)
            }
            val out = Array(count) { i ->
                val b = before[i]
                val s = run.state
                val pic = if (b == null) s.copyOf() else {
                    val u = (i - first).toFloat() / (count - first)
                    val e = u * u * (3f - 2f * u)
                    FloatArray(s.size) { s[it] + (b[it] - s[it]) * e }.also { if (run.led) it.copyInto(s) }
                }
                steps(i)
                pic
            }
            var most = 1e-6f
            for (p in out) for (v in p) if (abs(v) > most) most = abs(v)
            return LoopSim(run.n, run.channels, Array(count) { i -> out[i].let { p -> ShortArray(p.size) { (p[it] / most * 32767f).toInt().toShort() } } }, most)
        }
    }
}

/** Rows of a grid worked on by several threads. */
internal inline fun simRows(n: Int, crossinline row: (Int) -> Unit) {
    val parts = 8
    IntStream.range(0, parts).parallel().forEach { p -> for (y in n * p / parts until n * (p + 1) / parts) row(y) }
}

/** 1 in the middle of the grid, down to [least] at its rim, over [wide] cells. */
internal fun simRim(n: Int, wide: Int, least: Float) = FloatArray(n * n) {
    val x = it % n; val y = it / n
    val d = min(min(x, n - 1 - x), min(y, n - 1 - y))
    if (d >= wide) 1f else { val k = 1f - d.toFloat() / wide; 1f - (1f - least) * k * k }
}

/** A flow of eddies that is the same again after a loop and drifts along with [dx], [dy] cells per loop: sums of waves. */
internal class SimEddies(private val n: Int, seed: Int, size: Float, private val dx: Float, private val dy: Float, turns: Int = 1) {
    private val m = 14
    private val kx = FloatArray(m); private val ky = FloatArray(m); private val amp = FloatArray(m); private val ph = FloatArray(m); private val turn = FloatArray(m)
    /** The flow on a coarse grid (cells per step at strength 1), as [set] made it. */
    private val c = n / STEP + 2
    private val vx = FloatArray(c * c); private val vy = FloatArray(c * c)

    init {
        for (i in 0 until m) {
            val long = size * n * floatArrayOf(1f, 0.55f, 0.3f)[i % 3] * (0.8f + 0.4f * hash01(i, 1, seed))
            val a = TAU * (hash01(i, 2, seed) + i * 0.618f)
            val k = TAU / max(6f, long)
            kx[i] = k * cos(a); ky[i] = k * sin(a)
            amp[i] = floatArrayOf(1f, 0.8f, 0.6f)[i % 3] / sqrt(m / 2f)
            ph[i] = TAU * hash01(i, 3, seed)
            // whole turns per loop: about as far as the drift carries it, and a bit of its own
            turn[i] = Math.round((kx[i] * dx + ky[i] * dy) / TAU) + (if (hash01(i, 4, seed) < 0.5f) -turns else turns).toFloat()
        }
    }

    fun set(u: Float) {
        for (j in 0 until c) for (i in 0 until c) {
            var x = 0f; var y = 0f
            for (w in 0 until m) {
                val v = amp[w] * cos(kx[w] * i * STEP + ky[w] * j * STEP - TAU * turn[w] * u + ph[w])
                val l = sqrt(kx[w] * kx[w] + ky[w] * ky[w])
                x += v * ky[w] / l; y -= v * kx[w] / l
            }
            vx[j * c + i] = x; vy[j * c + i] = y
        }
    }

    fun x(x: Int, y: Int) = read(vx, x, y)
    fun y(x: Int, y: Int) = read(vy, x, y)

    private fun read(v: FloatArray, x: Int, y: Int): Float {
        val i = x / STEP; val j = y / STEP
        val fx = (x % STEP) / STEP.toFloat(); val fy = (y % STEP) / STEP.toFloat()
        val o = j * c + i
        val a = v[o] + (v[o + 1] - v[o]) * fx; val b = v[o + c] + (v[o + c + 1] - v[o + c]) * fx
        return a + (b - a) * fy
    }

    private companion object { const val STEP = 6 }
}

/** Waves on water: every cell is pulled toward the ones around it. */
internal class WaterRun(
    n: Int, private val source: Int, private val count: Int, speed: Int, private val calm: Float, size: Float, private val bounce: Boolean,
    private val angle: Float, private val seed: Int,
    /** The element's radius in cells. */
    private val rim: Float,
    private val movers: Movers? = null, private val push: Float = 0f,
    /** How much more a quick movement pushes than a slow one (0 = as it comes). */
    private val faster: Float = 0f,
) : SimRun(n, 1) {
    override val steps = 96 * speed.coerceIn(1, 8)
    override val frames = steps / (if (speed <= 3) speed.coerceAtLeast(1) else if (speed <= 6) 3 else 4)
    private val drag = 0.0015f + 0.03f * calm * calm
    override val warm = if (bounce) ceil(4f / (drag * 0.5f * steps)).toInt().coerceIn(1, 6) else ceil(1.6f * n / (SPEED * steps)).toInt().coerceIn(1, 5)
    private var h = FloatArray(n * n); private var old = FloatArray(n * n); private var next = FloatArray(n * n)
    override val state get() = h
    private val soft = if (bounce) null else simRim(n, n / 8, 0.8f)
    /** How wide what pushes the water is (cells). */
    private val wide = 1.6f + 5f * size
    private val mid = (n - 1) / 2f

    /** Where a wave comes from all along the loop, for the sources that stay in place. */
    private val still: FloatArray? = when (source) {
        RIM, SIDE, TWO -> {
            val ca = cos(angle); val sa = sin(angle)
            FloatArray(n * n) {
                val x = it % n - mid; val y = it / n - mid
                val d = when (source) {
                    RIM -> sqrt(x * x + y * y) - rim
                    SIDE -> x * ca + y * sa + min(rim * 1.45f, mid - n / 8f)
                    else -> min(sqrt(sq(x - rim * 0.6f * ca) + sq(y - rim * 0.6f * sa)), sqrt(sq(x + rim * 0.6f * ca) + sq(y + rim * 0.6f * sa)))
                }
                kotlin.math.exp(-d * d / (2 * wide * wide))
            }
        }
        else -> null
    }

    private fun sq(v: Float) = v * v

    /** Pushes the water around ([x], [y]) by [by], and up around it by as much. */
    private fun push(f: FloatArray, x: Float, y: Float, by: Float) {
        val r = ceil(wide * 4.2f).toInt()
        for (j in max(0, (y - r).toInt())..min(n - 1, (y + r).toInt())) for (i in max(0, (x - r).toInt())..min(n - 1, (x + r).toInt())) {
            val q = (sq(i - x) + sq(j - y)) / (2 * wide * wide)
            f[j * n + i] += by * (1f - q) * kotlin.math.exp(-q)
        }
    }

    override fun step(k: Int) {
        val u = k.toFloat() / steps
        val a = h; val b = old; val o = next
        simRows(n) { y ->
            val up = (if (y > 0) y - 1 else 0) * n; val dn = (if (y < n - 1) y + 1 else y) * n; val row = y * n
            for (x in 0 until n) {
                val l = if (x > 0) x - 1 else 0; val r = if (x < n - 1) x + 1 else x
                val c = a[row + x]
                val lap = (4f * (a[row + l] + a[row + r] + a[up + x] + a[dn + x]) + a[up + l] + a[up + r] + a[dn + l] + a[dn + r] - 20f * c) / 6f
                var v = c + (c - b[row + x]) * (1f - drag) + PULL * lap - 0.0006f * c
                soft?.let { v *= it[row + x] }
                o[row + x] = v
            }
        }
        if (soft != null) for (i in a.indices) a[i] *= soft[i]
        when (source) {
            RAIN -> for (d in 0 until count) {
                var dt = u - hash01(d, 1, seed); dt -= Math.round(dt)
                val q = dt * steps / 5f
                if (abs(q) < 3.5f) push(o, spot(d, 2), spot(d, 3), -0.5f * q * kotlin.math.exp(-q * q / 2) * (0.5f + 0.8f * hash01(d, 4, seed)))
            }
            NONE -> {}
            MIDDLE -> push(o, mid, mid, beat(u))
            CIRCLING -> { val w = TAU * u * count; push(o, mid + rim * 0.62f * cos(w + angle), mid + rim * 0.62f * sin(w + angle), 0.12f) }
            else -> { val v = 0.25f * beat(u); if (abs(v) > 1e-5f) { val s = still!!; for (i in s.indices) o[i] += v * s[i] } }
        }
        movers?.let { stir(it, u, o, a) }
        old = a; h = o; next = b
    }

    private val now = FloatArray(6); private val was = FloatArray(6)

    private val lift = if (movers == null) FloatArray(0) else FloatArray(n * n)
    private val tmp = FloatArray(lift.size)

    /**
     * What moves pushes the water up where it comes to and leaves a hollow where it was: on [o] (now) and
     * mostly on [b] (before) too, so it is lifted more than thrown. Smoothed: sharp edges would leave ripples as fine as the grid.
     */
    private fun stir(m: Movers, u: Float, o: FloatArray, b: FloatArray) {
        lift.fill(0f)
        var any = false
        for (e in m.list) {
            if (!e.moves) continue
            if (!e.at(u, 2 * rim, mid, now) or !e.at(u - 1f / steps, 2 * rim, mid, was)) continue
            any = true
            var by = 1f
            if (faster > 0f) {
                // frames it would go in one loop at this speed (its turning counts at its rim)
                val go = (sqrt(sq(now[2] - was[2]) + sq(now[5] - was[5])) + 0.5f * (abs(now[0] - was[0]) + abs(now[1] - was[1]) + abs(now[3] - was[3]) + abs(now[4] - was[4]))) * steps / (2 * rim)
                by = 1f + faster * ((go / BRISK).pow(0.7f).coerceAtMost(3f) - 1f)
            }
            e.cells(now, n) { i, s -> lift[i] += s * by }
            e.cells(was, n) { i, s -> lift[i] -= s * by }
        }
        if (!any) return
        repeat(3) {
            simRows(n) { y -> for (x in 0 until n) { val i = y * n + x; tmp[i] = (lift[if (x > 0) i - 1 else i] + 2 * lift[i] + lift[if (x < n - 1) i + 1 else i]) / 4 } }
            simRows(n) { y -> for (x in 0 until n) { val i = y * n + x; lift[i] = (tmp[if (y > 0) i - n else i] + 2 * tmp[i] + tmp[if (y < n - 1) i + n else i]) / 4 } }
        }
        val k = 1.9f * push
        for (i in lift.indices) { val v = k * lift[i]; o[i] += v; b[i] += v * 0.94f }
    }

    /** [count] pushes per loop, each up and down again: as short as the waves are to be, but no closer than the next one lets them. */
    private fun beat(u: Float): Float {
        val long = min(max(3f, wide * 1.1f / SPEED), steps / (3.2f * count))
        val at = (u * count).let { it - Math.round(it) }
        val q = at * steps / count / long
        return -q * kotlin.math.exp(-q * q / 2)
    }

    private fun spot(d: Int, s: Int) = mid + (hash01(d, s, seed) * 2f - 1f) * min(rim * 1.1f, mid * 0.9f)

    companion object {
        const val RAIN = 0; const val MIDDLE = 1; const val RIM = 2; const val SIDE = 3; const val TWO = 4; const val CIRCLING = 5; const val NONE = 6
        private const val PULL = 0.32f
        /** A movement that pushes as much with [faster] as without: frames per loop. */
        private const val BRISK = 1.6f
        /** Cells a wave goes per step. */
        private val SPEED = sqrt(PULL)
    }
}

/** Smoke carried by a rising flow with eddies in it: how much there is, and how much of it is still fresh. */
internal class SmokeRun(
    n: Int, private val source: Int, speed: Int, length: Float, private val curl: Float, curlSize: Float, private val spread: Float,
    private val puffs: Int, private val width: Float, private val angle: Float, private val seed: Int, private val rim: Float,
    private val movers: Movers? = null, private val push: Float = 0f,
) : SimRun(n, 2) {
    private val far = speed.coerceIn(1, 8) * 0.32f * n
    override val steps = 2 * ceil(far / 2.6f).toInt().coerceIn(32, 110)
    override val frames = steps / 2
    private val rise = far / steps
    private val life = (0.12f + length) * n * 0.75f / rise
    override val warm = ceil(3.8f * life / steps).toInt().coerceIn(1, 7)
    private val keep = kotlin.math.exp(-1f / life); private val fresh = kotlin.math.exp(-3f / life)
    private val ux = cos(angle); private val uy = sin(angle)
    private val eddies = SimEddies(n, seed, 0.12f + 0.5f * curlSize, ux * far * 0.6f, uy * far * 0.6f)
    private val stirred = movers?.let { MoverFlow(n, it, 2 * rim, steps, push) }
    private var now = FloatArray(n * n * 2); private var next = FloatArray(n * n * 2)
    override val state get() = now
    private val soft = simRim(n, n / 7, 0.72f)
    private val mid = (n - 1) / 2f
    /** How much smoke comes out of each cell. */
    private val from = FloatArray(n * n) {
        val x = it % n - mid; val y = it / n - mid
        val along = x * ux + y * uy; val side = -x * uy + y * ux
        val w = 1.5f + rim * width * 0.5f
        val d = when (source) {
            LINE -> { val r = max(0f, abs(side) - rim * (0.25f + 0.7f * width)); sqrt(r * r + (along + rim * 0.95f).let { a -> a * a }) / (1.5f + rim * 0.09f) }
            RING -> abs(sqrt(x * x + y * y) - rim * 0.92f) / (1.5f + rim * width * 0.2f)
            ALL -> max(0f, sqrt(x * x + y * y) - rim * 0.8f) / 4f
            EVERYWHERE -> 0f
            MOVERS -> 9f
            else -> sqrt(x * x + y * y) / w
        }
        kotlin.math.exp(-d * d) * (if (source == ALL) 0.25f else if (source == EVERYWHERE) 0.045f else 1f)
    }

    override fun step(k: Int) {
        val u = k.toFloat() / steps
        eddies.set(u); stirred?.set(u)
        val a = now; val o = next; val nn = n * n
        val beat = if (puffs <= 0) 1f else (0.5f - 0.5f * cos(TAU * puffs * u)).let { it * it * 2.2f }
        val wob = curl * rise * 1.5f
        val most = n - 1.001f
        simRows(n) { y ->
            for (x in 0 until n) {
                val i = y * n + x
                val px = x - mid; val py = y - mid
                // calmer right at the source, more and more torn further up
                val away = ((px * ux + py * uy) / rim + 1f).coerceIn(0f, 2f)
                val w = if (source != POINT && source != LINE) wob else wob * (0.3f + 0.6f * away)
                val pr = spread * rise * 1.1f / max(4f, sqrt(px * px + py * py))
                var sx = x - (ux * rise + eddies.x(x, y) * w + px * pr); var sy = y - (uy * rise + eddies.y(x, y) * w + py * pr)
                stirred?.let { sx -= it.x(x, y); sy -= it.y(x, y) }
                sx = sx.coerceIn(0f, most); sy = sy.coerceIn(0f, most)
                val ix = sx.toInt(); val iy = sy.toInt(); val fx = sx - ix; val fy = sy - iy
                // (a little steeper than straight between the cells: else it blurs away while it is carried)
                val gx = fx + 0.55f * fx * (1f - fx) * (2f * fx - 1f); val gy = fy + 0.55f * fy * (1f - fy) * (2f * fy - 1f)
                val q = iy * n + ix
                fun read(o0: Int): Float {
                    val c = o0 + q
                    val t = a[c] + (a[c + 1] - a[c]) * gx; val b = a[c + n] + (a[c + n + 1] - a[c + n]) * gx
                    return t + (b - t) * gy
                }
                val s = soft[i]
                var d = read(0) * keep * s; var f = read(nn) * fresh * s
                val more = from[i]
                if (more > 0.004f) {
                    // uneven, and moving on with the flow
                    val lump = 0.55f + 0.45f * sin(px * 0.31f * LUMP + TAU * (2 * u + hash01(1, 1, seed))) * sin(py * 0.27f * LUMP - TAU * (3 * u + hash01(1, 2, seed)))
                    val add = more * beat * lump * 0.28f
                    d += add; f += add
                }
                o[i] = d; o[nn + i] = f
            }
        }
        if (source == MOVERS) movers?.let { trail(it, u, o, beat) } else movers?.let { part(it, u, o) }
        now = o; next = a
    }

    private val at = FloatArray(6); private val was = FloatArray(6)

    /** What moves takes the smoke's place: a clear way stays behind it for a while. */
    private fun part(m: Movers, u: Float, o: FloatArray) {
        for (e in m.list) {
            if (!e.moves || !e.at(u, 2 * rim, mid, at) or !e.at(u - 1f / steps, 2 * rim, mid, was)) continue
            val dx = e.x(at) - e.x(was); val dy = e.y(at) - e.y(was)
            val k = min(0.9f, sqrt(dx * dx + dy * dy) * 0.5f) * push
            if (k > 0.001f) e.cells(at, n) { i, s -> o[i] *= 1f - k * s; o[n * n + i] *= 1f - k * s }
        }
    }

    /** Smoke from what moves, the more the faster it is. */
    private fun trail(m: Movers, u: Float, o: FloatArray, beat: Float) {
        for (e in m.list) {
            if (!e.moves || !e.at(u, 2 * rim, mid, at) or !e.at(u - 1f / steps, 2 * rim, mid, was)) continue
            val dx = e.x(at) - e.x(was); val dy = e.y(at) - e.y(was)
            val k = min(1f, sqrt(dx * dx + dy * dy) / 1.2f) * beat * 0.16f
            if (k > 0.001f) e.cells(at, n) { i, s -> o[i] += k * s; o[n * n + i] += k * s }
        }
    }

    companion object { const val POINT = 0; const val LINE = 1; const val RING = 2; const val ALL = 3; const val EVERYWHERE = 4; const val MOVERS = 5; private const val LUMP = 0.8f }
}

/**
 * Black and white stripes or spots that make themselves: each step the picture is blurred a little
 * and a lot, the difference made strong again, and it is moved on a bit. It never comes back to the
 * same picture on its own, so the end of the loop is led back to the beginning.
 */
internal class InkRun(n: Int, pattern: Int, size: Float, private val moves: Int, private val speed: Int, private val angle: Float, private val seed: Int, movers: Movers? = null, push: Float = 0f, scale: Float = n / 1.5f) : SimRun(n, 1) {
    override val steps = 48 * speed.coerceIn(1, 4)
    override val frames = if (speed <= 2) steps else steps / 2
    override val warm = 2
    override val led = true
    private val r = 1 + (size * 5f + 0.5f).toInt()
    private val bias = when (pattern) { 1 -> -0.16f; 2 -> 0.16f; else -> 0f }
    private var f = FloatArray(n * n); private var g = FloatArray(n * n)
    private val a = FloatArray(n * n); private val b = FloatArray(n * n); private val tmp = FloatArray(n * n)
    override val state get() = f
    private val eddies = if (moves == FLOW) SimEddies(n, seed, 0.75f, 0f, 0f) else null
    private val stirred = movers?.let { MoverFlow(n, it, scale, steps, push) }
    private val mid = (n - 1) / 2f

    init {
        for (i in f.indices) f[i] = hash01(i % n, i / n, seed)
        repeat(12) { shape() }
    }

    private fun shape() {
        blur(f, a, r); blur(a, b, r + (r + 1) / 2)
        for (i in f.indices) { val v = 0.5f + 5f * (a[i] - b[i]) + bias + 0.55f * (f[i] - 0.5f); f[i] = if (v < 0f) 0f else if (v > 1f) 1f else v }
    }

    /** Twice the average of 2r + 1 cells, both ways; past one side the picture goes on at the other. */
    private fun blur(from: FloatArray, to: FloatArray, r: Int) { box(from, tmp, r); box(tmp, to, r); box(to, tmp, r); box(tmp, to, r) }

    /** One way, written turned by 90°: the next one does the other. */
    private fun box(src: FloatArray, dst: FloatArray, r: Int) = simRows(n) { y ->
        val row = y * n; val k = 1f / (2 * r + 1)
        fun at(x: Int) = src[row + if (x < 0) x + n else if (x >= n) x - n else x]
        var s = 0f
        for (x in -r..r) s += at(x)
        for (x in 0 until n) { dst[x * n + y] = s * k; s += at(x + r + 1) - at(x - r) }
    }

    override fun step(k: Int) {
        val u = k.toFloat() / steps
        val per = speed.coerceIn(1, 4).toFloat() / steps
        eddies?.set(u); stirred?.set(u)
        val zoom = when (moves) { GROW -> Math.pow(0.62, per.toDouble()).toFloat(); SHRINK -> Math.pow(1 / 0.62, per.toDouble()).toFloat(); else -> 1f }
        val turn = if (moves == TURN) -0.9f * per else 0f
        val ca = cos(turn) * zoom; val sa = sin(turn) * zoom
        val dx = if (moves == DRIFT) cos(angle) * 0.4f * n * per else 0f; val dy = if (moves == DRIFT) sin(angle) * 0.4f * n * per else 0f
        val src = f; val out = g
        simRows(n) { y ->
            for (x in 0 until n) {
                val px = x - mid; val py = y - mid
                var sx = mid + px * ca - py * sa - dx; var sy = mid + px * sa + py * ca - dy
                eddies?.let { sx -= it.x(x, y) * 0.3f * n * per; sy -= it.y(x, y) * 0.3f * n * per }
                stirred?.let { sx -= it.x(x, y); sy -= it.y(x, y) }
                val lx = floor(sx); val ly = floor(sy); val fx = sx - lx; val fy = sy - ly
                val ix = Math.floorMod(lx.toInt(), n); val iy = Math.floorMod(ly.toInt(), n) * n
                val jx = if (ix == n - 1) 0 else ix + 1; val jy = if (iy == (n - 1) * n) 0 else iy + n
                val t = src[iy + ix] + (src[iy + jx] - src[iy + ix]) * fx; val b = src[jy + ix] + (src[jy + jx] - src[jy + ix]) * fx
                out[y * n + x] = t + (b - t) * fy
            }
        }
        f = out; g = src
        shape()
    }

    companion object { const val FLOW = 0; const val GROW = 1; const val SHRINK = 2; const val TURN = 3; const val DRIFT = 4; const val STILL = 5 }
}
