package com.subspace.stickerlab.anim

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** What says how bubbles flow. Lengths are shares of the frame. */
internal data class BubbleSetup(
    val flow: Int, val count: Int, val size: Float, val mixed: Float, val speed: Int, val wobble: Float, val gap: Float, val angle: Float, val front: Float, val seed: Int, val push: Float,
) {
    companion object { const val PAST = 0; const val AROUND = 1; const val OUT = 2; const val CLING = 3; const val INTO = 4
        /** So far off the middle bubbles are gone. */
        const val EDGE = 0.85f
        /** The most there are at the same time, and as many as there can always be: up to so many each just looks at all others. */
        const val MOST = 1024; const val FEW = 160
        /** How many cells side by side the grid has that bubbles up to [size] (radius) are sorted into: each as wide as the largest of them. */
        fun cells(size: Float) = (EDGE / size).toInt().coerceIn(1, 64)
        /** How many bubbles up to [size] the grid has room for: four in each cell. More would only push each other, and take long. */
        fun most(size: Float) = cells(size).let { it * it * 4 }.coerceIn(FEW, MOST)
    }
}

/**
 * Bubbles that flow and go around what is in their way ([MoverBody]), and make room for each other.
 * Each starts again at the same moments of every loop. Planes of [BubbleSetup.count] for x, y, how
 * large it is, how much of it is there (0 = gone).
 */
internal class BubbleRun(private val f: BubbleSetup, movers: Movers?, walls: FlowWalls? = null) : SimRun(f.count, 4) {
    private val n0 = f.count
    private val speed = f.speed.coerceIn(1, 6)
    private val life = if (speed <= 2) 96 else 64
    override val steps = life * speed
    override val frames = steps / 2
    override val warm = 2
    private val x = FloatArray(n0); private val y = FloatArray(n0) { 9f }; private val vx = FloatArray(n0); private val vy = FloatArray(n0)
    private val r = FloatArray(n0); private val age = IntArray(n0) { life }
    private val out = FloatArray(n0 * 4)
    private val walls = walls?.bodies().orEmpty()
    private val bodies: List<FlowBody> = movers?.list?.map { MoverBody(it) } ?: if (f.flow == BubbleSetup.PAST) emptyList() else listOf(MoverBody(null))
    private val dt = 1f / life
    private val ux = cos(f.angle); private val uy = sin(f.angle)

    override val state: FloatArray get() = out.also { o ->
        for (i in 0 until n0) { o[i] = x[i]; o[n0 + i] = y[i]; o[2 * n0 + i] = r[i] * grown(age[i]); o[3 * n0 + i] = there(age[i]) }
    }
    private fun grown(a: Int): Float { val k = min(1f, a / (life * 0.14f)); return k * (2f - k) }
    /** It comes and goes at nothing: between two kept moments its place jumps. */
    private fun there(a: Int) = if (a < 2 || a > life - 2) 0f else min(1f, (a - 1) / 5f) * min(1f, (life - 2 - a) / 3f)

    private fun start(i: Int, k: Int) {
        val c = k / life
        fun h(q: Int) = hash01(i * 11 + q, c, f.seed)
        age[i] = 0; vx[i] = 0f; vy[i] = 0f
        r[i] = f.size * (1f - f.mixed * 0.8f * h(1).pow(0.6f))
        val list = bodies.filter { it.on }
        val e = if (list.isEmpty()) null else list[(h(2) * list.size).toInt().coerceAtMost(list.size - 1)]
        if (f.flow == BubbleSetup.PAST || e == null) {
            // from the side they come from, some already on their way
            val along = -0.62f + 0.75f * h(3).pow(1.8f); val side = (h(4) - 0.5f) * 1.25f
            x[i] = ux * along - uy * side; y[i] = uy * along + ux * side
            for (b in list) { var g = 0; while (g++ < 60 && b.far(x[i], y[i]) < r[i] + 0.01f) { x[i] -= ux * 0.02f; y[i] -= uy * 0.02f } }
            return
        }
        // somewhere at its outline
        val a = TAU * h(3); val dx = cos(a); val dy = sin(a)
        var q = 0f; while (q < 0.9f && e.far(e.x + dx * q, e.y + dy * q) < 0f) q += 0.008f
        q += when (f.flow) { BubbleSetup.OUT -> -r[i] * 0.8f; BubbleSetup.INTO -> 0.16f + 0.3f * h(5); else -> r[i] + f.gap * (0.4f + 1.2f * h(5)) }
        x[i] = e.x + dx * q; y[i] = e.y + dy * q; vx[i] = e.mx * 0.5f; vy[i] = e.my * 0.5f
    }

    override fun step(k: Int) {
        val u = k.toFloat() / steps
        for (b in bodies) b.set(u, 1f / steps, dt)
        for (b in walls) b.set(u, 1f / steps, dt)
        for (i in 0 until n0) {
            val first = ((i * 0.6180339887) % 1.0 * life).toInt()
            if ((k + life - first) % life == 0) start(i, k) else if (age[i] < life) age[i]++
        }
        val px = x.copyOf(); val py = y.copyOf()
        sort(px, py)
        simRows(n0) { i -> if (age[i] < life) one(i, u, px, py) }
    }

    // Many of them only look at the ones in the cells around them: [cells] side by side, each as large as the largest bubble is wide
    private val cells = if (n0 <= BubbleSetup.FEW) 0 else BubbleSetup.cells(f.size)
    private val from = IntArray(cells * cells + 1); private val sorted = IntArray(if (cells > 0) n0 else 0)
    private fun cell(v: Float) = ((v + BubbleSetup.EDGE) / (2f * BubbleSetup.EDGE) * cells).toInt().coerceIn(0, cells - 1)

    /** Puts the bubbles into their cells, in their order. */
    private fun sort(px: FloatArray, py: FloatArray) {
        if (cells == 0) return
        from.fill(0)
        for (i in 0 until n0) if (age[i] < life) from[cell(py[i]) * cells + cell(px[i]) + 1]++
        for (q in 1 until from.size) from[q] += from[q - 1]
        val next = from.copyOf()
        for (i in 0 until n0) if (age[i] < life) sorted[next[cell(py[i]) * cells + cell(px[i])]++] = i
    }

    private fun one(i: Int, u: Float, px: FloatArray, py: FloatArray) {
        var tx = 0f; var ty = 0f
        val own = hash01(i, 3, f.seed); val s = 0.7f + 0.6f * own; val a = px[i]; val b = py[i]; val big = r[i] * grown(age[i])
        // small ones are slower
        val fast = s * (0.75f + 0.5f * (r[i] / f.size))
        if (f.flow == BubbleSetup.PAST) { tx = ux * fast * 1.15f; ty = uy * fast * 1.15f }
        val w = f.wobble * 0.5f
        val t1 = sin(TAU * (2 * speed * u + own) + b * 21f); val t2 = sin(TAU * (speed * u + 3 * own) + a * 17f)
        tx += w * (-uy * t1 + 0.4f * t2); ty += w * (ux * t1 + 0.4f * t2)
        val passes = f.flow == BubbleSetup.PAST && hash01(i, 11, f.seed) < f.front
        var ox = 0f; var oy = 0f
        if (!passes && f.push > 0f) for (e in bodies) {
            if (!e.on) continue
            val d = e.far(a, b) - big
            val reach = if (f.flow == BubbleSetup.PAST || f.flow == BubbleSetup.OUT) 0.07f + f.gap else 2f
            if (d > reach) continue
            val gx = e.far(a + 0.004f, b) - e.far(a - 0.004f, b); val gy = e.far(a, b + 0.004f) - e.far(a, b - 0.004f); val l = max(1e-6f, sqrt(gx * gx + gy * gy))
            val nx = gx / l; val ny = gy / l
            when (f.flow) {
                BubbleSetup.PAST -> {
                    // turned along its outline before they touch it, to the side they are on
                    val into = -(tx * nx + ty * ny)
                    if (into > 0f) {
                        val near = (1f - d / reach).coerceIn(0f, 1f); val side = -ny * tx + nx * ty
                        // (straight onto it: to the side of its middle it is on)
                        val off = ux * (b - e.y) - uy * (a - e.x)
                        val turn = if (abs(side) > 0.35f * into) (if (side > 0f) 1f else -1f) else if (abs(off) > 0.01f) (if (off > 0f) -1f else 1f) else if (own > 0.5f) 1f else -1f
                        tx += nx * into * near - ny * turn * into * near; ty += ny * into * near + nx * turn * into * near
                    }
                    if (d < f.gap * 0.4f) { ox += nx * (f.gap * 0.4f - d); oy += ny * (f.gap * 0.4f - d) }
                }
                BubbleSetup.OUT -> { val near = (1f - d / reach).coerceIn(0f, 1f); tx += nx * fast * (0.5f + near); ty += ny * fast * (0.5f + near) }
                else -> {
                    val want = f.gap * (0.3f + 1.1f * hash01(i, 5, f.seed))
                    val pull = ((want - d) * if (f.flow == BubbleSetup.INTO) 2.4f else 9f).coerceIn(-1.4f, 1.4f)
                    val round = when (f.flow) { BubbleSetup.AROUND -> fast * 1.5f; BubbleSetup.INTO -> fast * 0.9f; else -> 0f }
                    tx += nx * pull - ny * round + e.mx; ty += ny * pull + nx * round + e.my
                    if (d < 0f) { ox -= nx * d; oy -= ny * d }
                }
            }
        }
        if (f.flow == BubbleSetup.OUT) { tx += ux * fast * 0.5f; ty += uy * fast * 0.5f }
        for (e in walls) {
            if (!e.on) continue
            val d = e.far(a, b) - big; if (d > 0.05f) continue
            if (d <= 0f && e.rule!!.contact == com.subspace.stickerlab.data.ColliderSettings.VANISH) { age[i] = life; return }
            val gx = e.far(a + 0.004f, b) - e.far(a - 0.004f, b); val gy = e.far(a, b + 0.004f) - e.far(a, b - 0.004f); val l = max(1e-6f, sqrt(gx * gx + gy * gy))
            val nx = gx / l; val ny = gy / l; val into = -(tx * nx + ty * ny); val near = 1f - max(0f, d) / 0.05f
            if (into > 0f) { val turn = if (-ny * tx + nx * ty >= 0f) 1f else -1f; tx += nx * into * near - ny * turn * into * near * 0.6f; ty += ny * into * near + nx * turn * into * near * 0.6f }
            if (d < 0f) { ox -= nx * d; oy -= ny * d; if (e.rule!!.contact == com.subspace.stickerlab.data.ColliderSettings.STICK) { tx = e.mx; ty = e.my } }
        }
        // room for each other
        fun room(j: Int) {
            if (j == i || age[j] >= life) return
            val dx = a - px[j]; val dy = b - py[j]; val room = (big + r[j] * grown(age[j])) * 0.96f; val q = dx * dx + dy * dy
            if (q < room * room && q > 1e-9f) { val d = sqrt(q); val k = (room - d) / d * 0.4f * (r[j] / (r[i] + r[j])); ox += dx * k; oy += dy * k }
        }
        if (cells == 0) for (j in 0 until n0) room(j)
        else {
            val cx = cell(a); val cy = cell(b)
            for (yy in max(0, cy - 1)..min(cells - 1, cy + 1)) for (q in from[yy * cells + max(0, cx - 1)] until from[yy * cells + min(cells - 1, cx + 1) + 1]) room(sorted[q])
        }
        val soft = 1f - kotlin.math.exp(-dt * 9f)
        vx[i] += (tx - vx[i]) * soft; vy[i] += (ty - vy[i]) * soft
        val m = 0.02f; val l = sqrt(ox * ox + oy * oy); val hold = if (l > m) m / l else 1f
        x[i] = a + vx[i] * dt + ox * hold * (if (f.push > 0f) max(f.push, 0.3f) else 0.5f); y[i] = b + vy[i] * dt + oy * hold * (if (f.push > 0f) max(f.push, 0.3f) else 0.5f)
        if (abs(x[i]) > BubbleSetup.EDGE || abs(y[i]) > BubbleSetup.EDGE) age[i] = life
    }
}
