package com.subspace.stickerlab.anim

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** A ledge or stone the water falls on: a box with round corners, turned by [turn]. Places are shares of the frame around its middle. */
internal class FallStone(val x: Float, val y: Float, val hx: Float, val hy: Float, val round: Float, val turn: Float = 0f) {
    private val c = cos(turn); private val s = sin(turn)

    /** How far (x, y) is outside of it; below 0 = inside. */
    fun far(px: Float, py: Float): Float {
        val dx = px - x; val dy = py - y
        val ax = abs(dx * c + dy * s) - hx + round; val ay = abs(-dx * s + dy * c) - hy + round
        val ox = max(ax, 0f); val oy = max(ay, 0f)
        return sqrt(ox * ox + oy * oy) + min(max(ax, ay), 0f) - round
    }
}

/** What says how a waterfall runs. Places and lengths are shares of the frame. */
internal data class FallSetup(
    val from: Int, val width: Float, val x: Float, val streams: Int, val water: Float, val speed: Int,
    val ground: Int, val stones: Int, val pool: Float,
    val splash: Float, val mist: Float, val wild: Float, val thick: Float, val front: Float, val seed: Int, val push: Float,
) {
    /** Where the pool begins; far below = there is none. */
    val surface get() = if (pool <= 0f) 9f else 0.5f - 0.45f * pool

    val ledges: List<FallStone> by lazy {
        val end = min(surface, 0.5f)
        when (ground) {
            // tiers, each wider than the one above
            STEPS -> List(stones) { k ->
                val f = (k + 1f) / (stones + 1f)
                FallStone(x, -0.36f + (end + 0.36f) * f, (0.07f + 0.36f * f) * (0.55f + 0.75f * width), 0.024f, 0.02f)
            }
            // from one side to the other
            LEDGES -> List(stones) { k ->
                val side = if ((k + seed) % 2 == 0) -1f else 1f
                FallStone(x + side * 0.13f, -0.36f + (end + 0.36f) * (k + 1f) / (stones + 1f), 0.23f, 0.02f, 0.018f, side * 0.2f)
            }
            ROCKS -> List(stones) { k ->
                val row = (k + 0.5f) / stones
                val a = 0.055f + 0.06f * hash01(k, 1, seed)
                val wide = if (from == WHOLE) 0.42f else 0.1f + 0.3f * width
                // (one beside the other in turn, or two would close the way)
                val side = ((k * 0.618f + hash01(3, 7, seed)) % 1f) * 2f - 1f
                FallStone(if (stones == 1) x else (x + side * wide).coerceIn(-0.46f, 0.46f), -0.26f + (end + 0.2f) * row, a * 1.35f, a, a * 0.85f, (hash01(k, 3, seed) - 0.5f) * 0.8f)
            }
            else -> emptyList()
        }
    }

    companion object {
        const val WHOLE = 0; const val STREAM = 1; const val STREAMS = 2; const val SIDE = 3; const val ELEMENTS = 4
        const val NOTHING = 0; const val STEPS = 1; const val ROCKS = 2; const val LEDGES = 3
    }
}

/**
 * Falling water as many small parts of it: they fall, press each other apart, land on ledges, stones
 * and what moves, splash, turn to mist and run on. Each one starts again at the same moments of every
 * loop, so the loop closes by itself. Kept are their places ([LoopSim] blends between them), so fast
 * water stays sharp: planes of [COUNT] for x, y, how much water (below 0 = mist), how white it is.
 */
internal class FallRun(private val f: FallSetup, movers: Movers?, walls: FlowWalls? = null) : SimRun(COUNT, 4) {
    private val speed = f.speed.coerceIn(1, 6)
    /** Steps from the top until it starts again. */
    private val life = if (speed <= 2) 96 else if (speed <= 4) 72 else 60
    override val steps = life * speed
    private val every = if (steps <= 96) 2 else if (steps <= 216) 2 else 3
    override val frames = steps / every
    override val warm = 2
    private val out = FloatArray(COUNT * 4)
    override val state: FloatArray get() = out.also { o ->
        for (i in 0 until COUNT) { o[i] = px[i]; o[COUNT + i] = py[i]; o[2 * COUNT + i] = amount(i); o[3 * COUNT + i] = white[i] }
    }
    private val px = FloatArray(COUNT); private val py = FloatArray(COUNT) { 2f }
    private val vx = FloatArray(COUNT); private val vy = FloatArray(COUNT)
    private val much = FloatArray(COUNT); private val white = FloatArray(COUNT)
    private val kind = ByteArray(COUNT); private val age = IntArray(COUNT) { life }; private val hits = IntArray(COUNT)
    private val dt = 1f / life
    // (what lands on something needs the longer way)
    private val pull = (if (f.ground == FallSetup.NOTHING) 3f else 5f) * (1f - 0.45f * f.thick)
    private val drag = 0.15f + 5f * f.thick * f.thick
    private val press = FloatArray(G * G); private val soft = FloatArray(G * G)
    private val rest = 1.6f + 2.5f * f.water
    private val bodies: List<FlowBody> = movers?.list.orEmpty().map { MoverBody(it) }
    /** The Colliders of the hierarchy: all of the water meets them. */
    private val walls = walls?.bodies().orEmpty()

    /** What comes and goes does it at nothing: between the two kept moments its place jumps. */
    private fun amount(i: Int): Float {
        val a = age[i]
        if (a < every || a > life - every) return 0f
        val k = min(1f, (a - every + 1) / 4f) * min(1f, (life - every - a) / (life * 0.16f))
        return much[i] * k
    }

    private fun lump(x: Float, u: Float, s: Int): Float {
        // strands that stay for a while and wander
        val a = sin(x * 61f + 5f * hash01(1, s, f.seed) + 0.9f * sin(TAU * u + s)); val b = sin(x * 23f + 9f * hash01(2, s, f.seed) - TAU * u)
        val c = sin(TAU * (3 * speed * u + hash01(3, s, f.seed)) + x * 9f)
        return (0.5f + 0.27f * a + 0.23f * b) * (0.75f + 0.25f * c)
    }

    private fun start(i: Int, k: Int) {
        val u = k.toFloat() / steps; val c = k / life
        fun h(q: Int) = hash01(i * 7 + q, c, f.seed)
        val a = h(1); val b = h(2)
        age[i] = 0; hits[i] = 0; kind[i] = WATER
        val spread = 0.25f * f.wild
        var strand: Float
        when (f.from) {
            FallSetup.SIDE -> {
                val high = -0.3f + (a - 0.5f) * (0.03f + 0.16f * f.width)
                px[i] = -0.62f; py[i] = high; vx[i] = 1.25f + 0.5f * f.x + 0.25f * (0.5f - abs(a - 0.5f)) + (b - 0.5f) * spread; vy[i] = -0.25f + (h(3) - 0.5f) * spread
                strand = lump(a * 0.3f, u, 1)
            }
            FallSetup.ELEMENTS -> {
                val list = bodies.filter { it.on }
                if (list.isEmpty()) { px[i] = f.x + (a - 0.5f) * (0.04f + 0.5f * f.width); py[i] = 0f } else {
                    val e = list[(b * list.size).toInt().coerceAtMost(list.size - 1)]
                    // along its lower edge
                    val w = (a - 0.5f) * 2f * (0.1f + 0.85f * f.width)
                    px[i] = e.x + w * e.far * 0.7f; py[i] = e.y
                    var guard = 0
                    while (guard++ < 40 && e.far(px[i], py[i]) < 0.004f) py[i] += 0.012f
                    if (e.far(px[i], e.y) > 0f) { much[i] = 0f; age[i] = life; py[i] = 2f; return }
                }
                vx[i] = (h(3) - 0.5f) * spread; vy[i] = 0.1f + 0.1f * h(4)
                strand = lump(px[i], u, 2)
            }
            else -> {
                val wide = when (f.from) { FallSetup.WHOLE -> 1.16f; FallSetup.STREAMS -> 0.03f + 0.75f * f.width / f.streams; else -> 0.03f + 0.75f * f.width }
                val s = (b * f.streams).toInt().coerceAtMost(f.streams - 1)
                val mid = when (f.from) { FallSetup.WHOLE -> 0f; FallSetup.STREAMS -> -0.5f + (s + 0.5f + 0.35f * (hash01(s, 5, f.seed) - 0.5f)) / f.streams; else -> f.x }
                px[i] = mid + (a - 0.5f) * wide
                py[i] = -0.62f
                vx[i] = (h(3) - 0.5f) * spread; vy[i] = 0.55f + 0.25f * h(4) + 0.2f * sin(px[i] * 17f + f.seed)
                strand = lump(px[i], u, s)
            }
        }
        much[i] = 0.35f + 1.1f * strand
        white[i] = 0.12f + 0.75f * max(0f, strand - 0.42f) + 0.12f * h(6)
    }

    override fun step(k: Int) {
        val u = k.toFloat() / steps
        for (b in bodies) b.set(u, 1f / steps, dt)
        for (b in walls) b.set(u, 1f / steps, dt)
        crowd()
        simRows(COUNT) { i -> one(i, k, u) }
    }

    /** How much water is around each place: where it is too much, it is pressed apart. */
    private fun crowd() {
        press.fill(0f)
        for (i in 0 until COUNT) {
            if (age[i] >= life || kind[i] == MIST) continue
            val gx = (px[i] / AREA + 0.5f) * G - 0.5f; val gy = (py[i] / AREA + 0.5f) * G - 0.5f
            if (gx < 0f || gy < 0f || gx >= G - 1 || gy >= G - 1) continue
            val x = gx.toInt(); val y = gy.toInt(); val a = gx - x; val b = gy - y; val q = y * G + x
            press[q] += (1 - a) * (1 - b); press[q + 1] += a * (1 - b); press[q + G] += (1 - a) * b; press[q + G + 1] += a * b
        }
        for (y in 1 until G - 1) for (x in 1 until G - 1) {
            val q = y * G + x
            soft[q] = max(0f, (4 * press[q] + 2 * (press[q - 1] + press[q + 1] + press[q - G] + press[q + G]) + press[q - G - 1] + press[q - G + 1] + press[q + G - 1] + press[q + G + 1]) / 16f - rest).coerceAtMost(3f)
        }
    }

    private fun one(i: Int, k: Int, u: Float) {
        val first = ((i * 0.6180339887) % 1.0 * life).toInt()
        if ((k + life - first) % life == 0) { start(i, k); return }
        if (age[i] >= life) return
        val a = ++age[i]
        if (a >= life) { much[i] = 0f; return }
        val c = (k + life - first) / life
        fun h(q: Int) = hash01(i * 7 + q, c * 31 + hits[i], f.seed + 77)
        var x = px[i]; var y = py[i]; var sx = vx[i]; var sy = vy[i]
        if (kind[i] == MIST) {
            sx += (sin(y * 9f + TAU * u + i) * 0.35f - sx * 2.2f) * dt; sy += (-0.2f - sy * 3f) * dt
            px[i] = x + sx * dt; py[i] = y + sy * dt; vx[i] = sx; vy[i] = sy
            return
        }
        if (y > 0.72f || abs(x) > 0.75f) { much[i] = 0f; age[i] = life; return }
        val deep = f.surface
        val gx = ((x / AREA + 0.5f) * G).toInt(); val gy = ((y / AREA + 0.5f) * G).toInt()
        if (gx in 1 until G - 1 && gy in 1 until G - 1) {
            val q = gy * G + gx; val on = 1.5f * (1f - 0.6f * f.thick)
            sx -= (soft[q + 1] - soft[q - 1]) * on * dt; sy -= (soft[q + G] - soft[q - G]) * on * 0.5f * dt
        }
        if (y > deep) {
            // foam on the pool: it comes up, drifts away and is gone
            sy += ((deep + 0.006f + 0.05f * h(9) * h(9) - y) * 90f - sy * 14f) * dt; sx += (sin(x * 11f + TAU * u) * 0.25f - sx * 2.5f) * dt
            white[i] *= 1f - 1.1f * dt; much[i] *= 1f - 1.6f * dt
        } else {
            sy += pull * dt
            val w = f.wild * 5f
            sx += w * sin(x * 31f + y * 17f - TAU * (2 * u) + 6f * hash01(i, 5, f.seed)) * dt
            val v = sqrt(sx * sx + sy * sy); val d = 1f - min(0.5f, (drag + 0.12f * v) * dt)
            sx *= d; sy *= d
            // the faster the more air is in it
            white[i] = min(1f, white[i] + (0.1f + 0.35f * f.wild) * v * dt * (1f - f.thick))
        }
        val most = 4.2f; val v = sqrt(sx * sx + sy * sy); if (v > most) { sx *= most / v; sy *= most / v }
        x += sx * dt; y += sy * dt
        if (py[i] <= deep && y > deep) {
            val hit = min(1.6f, sy); white[i] = min(1f, white[i] + 0.35f * hit * (1f - f.thick)); hits[i]++
            sx = sx * 0.5f + (h(1) - 0.5f) * hit * 0.7f
            if (h(2) < f.mist * 0.32f) mist(i, h(3)) else if (h(4) < f.splash * 0.5f) { sy = -hit * (0.25f + 0.7f * h(5)) * (0.4f + 0.6f * f.splash); sx *= 1.6f; y = deep - 0.002f; much[i] *= 0.55f } else sy *= 0.35f
            if (kind[i] == MIST) { px[i] = x; py[i] = y; return }
        }
        for (s in f.ledges) {
            val d = s.far(x, y); if (d >= SKIN) continue
            val nx = s.far(x + 0.003f, y) - d; val ny = s.far(x, y + 0.003f) - d; val l = max(1e-6f, sqrt(nx * nx + ny * ny))
            land(i, x, y, sx, sy, nx / l, ny / l, d, 0f, 0f, 1f, ::h)?.let { r -> x = r[0]; y = r[1]; sx = r[2]; sy = r[3] }
            if (kind[i] == MIST) { px[i] = x; py[i] = y; return }
            // it runs off to the nearer side
            if (s.turn == 0f && ny < 0f) sx += (if (x > s.x) 1f else -1f) * 1.6f * dt
        }
        // (some of it runs over the front of it)
        if (f.push > 0f && f.from != FallSetup.ELEMENTS && hash01(i, 11, f.seed) >= f.front) for (e in bodies) {
            if (!e.on || abs(x - e.x) > e.far || abs(y - e.y) > e.far) continue
            val d = e.far(x, y); if (d >= SKIN) continue
            val nx = e.far(x + 0.004f, y) - d; val ny = e.far(x, y + 0.004f) - d; val l = max(1e-6f, sqrt(nx * nx + ny * ny))
            land(i, x, y, sx, sy, nx / l, ny / l, d, e.mx, e.my, f.push, ::h)?.let { r -> x = r[0]; y = r[1]; sx = r[2]; sy = r[3] }
            if (kind[i] == MIST) break
        }
        if (kind[i] != MIST) for (e in walls) {
            if (!e.on || abs(x - e.x) > e.far || abs(y - e.y) > e.far) continue
            val d = e.far(x, y); if (d >= SKIN) continue
            val c = e.rule!!
            if (c.contact == com.subspace.stickerlab.data.ColliderSettings.VANISH) { much[i] = 0f; age[i] = life; return }
            val gapX = e.far(x + 0.004f, y) - d; val gapY = e.far(x, y + 0.004f) - d; val l = max(1e-6f, sqrt(gapX * gapX + gapY * gapY)); val nx = gapX / l; val ny = gapY / l
            val into = max(0f, -((sx - e.mx) * nx + (sy - e.my) * ny))
            land(i, x, y, sx, sy, nx, ny, d, e.mx, e.my, 1f, ::h)?.let { r -> x = r[0]; y = r[1]; sx = r[2]; sy = r[3] }
            if (kind[i] == MIST) break
            // it springs back a little, and runs along it more slowly the rougher it is
            val back = into * c.bounce * 0.35f; val rub = if (c.contact == com.subspace.stickerlab.data.ColliderSettings.STICK) 0.35f else 1f - min(0.8f, c.friction * 6f * dt)
            sx = e.mx + (sx - e.mx) * rub + nx * back; sy = e.my + (sy - e.my) * rub + ny * back
        }
        px[i] = x; py[i] = y; vx[i] = sx; vy[i] = sy
    }

    private fun mist(i: Int, h: Float) { kind[i] = MIST; much[i] = -(0.5f + h); vx[i] *= 0.4f; vy[i] = -0.15f - 0.4f * h }

    /** It meets something with the outside (nx, ny), [d] away, that itself moves with (mx, my): x, y and speed after it. */
    private inline fun land(i: Int, x: Float, y: Float, sx: Float, sy: Float, nx: Float, ny: Float, d: Float, mx: Float, my: Float, hold: Float, h: (Int) -> Float): FloatArray {
        var vx1 = sx - mx; var vy1 = sy - my
        val into = -(vx1 * nx + vy1 * ny)
        if (into > 0f) {
            vx1 += nx * into; vy1 += ny * into
            val rub = 1f - min(0.4f, (0.6f + 9f * f.thick) * dt); vx1 *= rub; vy1 *= rub
            if (into > 0.35f) {
                hits[i]++
                val hit = min(1.6f, into)
                white[i] = min(1f, white[i] + 0.3f * hit * (1f - f.thick))
                if (h(2) < f.mist * 0.12f * hit) { mist(i, h(3)) }
                else if (h(4) < f.splash * 0.42f) {
                    val up = hit * (0.15f + 0.6f * h(5)) * (0.4f + 0.6f * f.splash); val side = (h(6) - 0.5f) * hit * 1.1f
                    vx1 += nx * up - ny * side; vy1 += ny * up + nx * side; much[i] *= 0.6f
                }
            }
        }
        val out = min(0.05f, SKIN - d) * hold
        if (kind[i] == MIST) return floatArrayOf(x + nx * out, y + ny * out, vx[i], vy[i])
        return floatArrayOf(x + nx * out, y + ny * out, sx + (vx1 + mx - sx) * hold, sy + (vy1 + my - sy) * hold)
    }

    companion object {
        const val COUNT = 9000
        /** How much of the plane the picture shows: a little more than the frame. */
        const val AREA = 1.15f
        const val WATER: Byte = 0; const val MIST: Byte = 1
        private const val G = 72
        /** How far from the ground it runs. */
        private const val SKIN = 0.006f
    }
}

/** The picture of a [FallRun]'s water: how thick it is, how white, and its light. */
internal object FallPicture {
    const val N = 200
    private const val M = 50

    fun of(f: FallSetup, now: FloatArray, before: FloatArray, t: Float): Array<FloatArray> {
        val c = FallRun.COUNT; val n = N
        val d = FloatArray(n * n); val w = FloatArray(n * n); val fog = FloatArray(M * M)
        fun put(to: FloatArray, m: Int, gx: Float, gy: Float, v: Float) {
            if (gx < 0f || gy < 0f || gx >= m - 1 || gy >= m - 1) return
            val x = gx.toInt(); val y = gy.toInt(); val a = gx - x; val b = gy - y; val q = y * m + x
            to[q] += (1 - a) * (1 - b) * v; to[q + 1] += a * (1 - b) * v; to[q + m] += (1 - a) * b * v; to[q + m + 1] += a * b * v
        }
        for (i in 0 until c) {
            val much = now[2 * c + i]
            if (much == 0f) continue
            val x = now[i] / FallRun.AREA + 0.5f; val y = now[c + i] / FallRun.AREA + 0.5f
            if (much < 0f) { put(fog, M, x * M - 0.5f, y * M - 0.5f, -much); continue }
            // drawn out along its way
            var ox = (now[i] - before[i]) / FallRun.AREA; var oy = (now[c + i] - before[c + i]) / FallRun.AREA
            if (before[2 * c + i] <= 0f || ox * ox + oy * oy > 0.04f) { ox = 0f; oy = 0f }
            val more = (sqrt(ox * ox + oy * oy) * n / 1.4f).toInt().coerceIn(1, 14)
            val v = much / (1f + more * 0.55f) * 0.75f
            for (k in 0..more) {
                val gx = (x - ox * k / more) * n - 0.5f; val gy = (y - oy * k / more) * n - 0.5f
                put(d, n, gx, gy, v); put(w, n, gx, gy, v * now[3 * c + i])
            }
        }
        val thick = f.thick
        repeat(1 + (thick * 6f).toInt()) { smooth(d, n); smooth(w, n) }
        repeat(3) { smooth(fog, M) }
        val r = FloatArray(n * n); val g = FloatArray(n * n); val b = FloatArray(n * n)
        val gain = 0.7f + 1.5f * f.water
        val pool = f.surface
        simRows(n) { y ->
            for (x in 0 until n) {
                val q = y * n + x
                var a = 1f - kotlin.math.exp(-d[q] * gain); var white = if (d[q] > 1e-3f) (w[q] / d[q]).coerceIn(0f, 1f) * min(1f, a * 1.6f) else 0f
                val u = d[max(0, y - 1) * n + max(0, x - 1)]; val v = d[min(n - 1, y + 1) * n + min(n - 1, x + 1)]
                var l = ((v - u) / (0.35f + 0.8f * d[q])).coerceIn(-1f, 1f)
                val wx = ((x + 0.5f) / n - 0.5f) * FallRun.AREA; val wy = ((y + 0.5f) / n - 0.5f) * FallRun.AREA
                val under = wy - pool - 0.004f * sin(wx * 40f + TAU * 2 * t) - 0.003f * sin(wx * 71f - TAU * 3 * t)
                if (under > -0.006f) {
                    val on = min(1f, (under + 0.006f) / 0.008f)
                    // long flat waves, longer the nearer they are
                    val row = kotlin.math.ln(under + 0.03f) * 11f
                    val wave = sin(wx * 26f / (1f + under * 5f) + 2.2f * sin(row * 1.3f + TAU * t) + TAU * 2 * t) * sin(row * 2f - TAU * 2 * t)
                    a = max(a, on * (0.72f + 0.2f * min(1f, under * 5f))); l = l * 0.6f + on * (wave * 0.4f + 0.35f * kotlin.math.exp(-under * 60f))
                }
                r[q] = a; b[q] = 0.5f + 0.5f * l.coerceIn(-1f, 1f)
                val fx = ((x + 0.5f) * M / n - 0.5f).coerceIn(0f, M - 1.001f); val fy = ((y + 0.5f) * M / n - 0.5f).coerceIn(0f, M - 1.001f)
                val ix = fx.toInt(); val iy = fy.toInt(); val kx = fx - ix; val ky = fy - iy; val e = iy * M + ix
                val m = (fog[e] * (1 - kx) + fog[e + 1] * kx) * (1 - ky) + (fog[e + M] * (1 - kx) + fog[e + M + 1] * kx) * ky
                val h = (1f - kotlin.math.exp(-m * 0.55f)) * 0.75f
                g[q] = 1f - (1f - white) * (1f - h)
            }
        }
        return arrayOf(r, g, b)
    }

    private fun smooth(v: FloatArray, n: Int) {
        val h = FloatArray(n * n)
        simRows(n) { y -> val o = y * n; for (x in 0 until n) h[o + x] = (v[o + max(0, x - 1)] + 2 * v[o + x] + v[o + min(n - 1, x + 1)]) / 4f }
        simRows(n) { y -> val o = y * n; val up = max(0, y - 1) * n; val dn = min(n - 1, y + 1) * n; for (x in 0 until n) v[o + x] = (h[up + x] + 2 * h[o + x] + h[dn + x]) / 4f }
    }
}
