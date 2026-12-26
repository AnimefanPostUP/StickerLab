package com.subspace.stickerlab.anim

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** The more life-like spritesheets of [AnimSheets]: smoke, clouds and fire from layered noise, sparks as glowing streaks. */
internal object RealisticSheets {
    private const val CATEGORY = "Realistic"

    // ---- noise that repeats every [per] cells, so what scrolls by it loops

    private fun hash(x: Int, y: Int, z: Int): Float {
        var h = x * 374761393 + y * 668265263 + z * 1440662683
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0xFFFF) / 65535f
    }

    private fun noise(x: Float, y: Float, z: Float, per: Int): Float {
        val x0 = floor(x).toInt(); val y0 = floor(y).toInt(); val z0 = floor(z).toInt()
        var fx = x - x0; var fy = y - y0; var fz = z - z0
        fx *= fx * (3f - 2f * fx); fy *= fy * (3f - 2f * fy); fz *= fz * (3f - 2f * fz)
        fun at(i: Int, j: Int, k: Int) = hash((x0 + i).mod(per), (y0 + j).mod(per), (z0 + k).mod(per))
        fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
        return mix(
            mix(mix(at(0, 0, 0), at(1, 0, 0), fx), mix(at(0, 1, 0), at(1, 1, 0), fx), fy),
            mix(mix(at(0, 0, 1), at(1, 0, 1), fx), mix(at(0, 1, 1), at(1, 1, 1), fx), fy), fz,
        )
    }

    /** Four layers of noise (0..1) at [x], [y], [z]; shifting one of them by [PER] loops. */
    private const val PER = 8
    private fun fbm(x: Float, y: Float, z: Float = 0f): Float {
        var sum = 0f; var amp = 0.53f; var f = 1f
        for (o in 0 until 4) { sum += amp * noise(x * f, y * f, z * f, PER * (1 shl o)); amp *= 0.5f; f *= 2f }
        return sum
    }

    private fun smooth(a: Float, b: Float, x: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3f - 2f * t) }

    private fun argb(a: Float, r: Float, g: Float, b: Float): Int =
        ((a.coerceIn(0f, 1f) * 255).toInt() shl 24) or ((r.coerceIn(0f, 1f) * 255).toInt() shl 16) or
            ((g.coerceIn(0f, 1f) * 255).toInt() shl 8) or (b.coerceIn(0f, 1f) * 255).toInt()

    /** Fire's color at heat [h]: dark red, orange, yellow, nearly white. */
    private fun fireColor(h: Float, a: Float) = argb(a, smooth(0f, 0.3f, h) * 0.55f + smooth(0.2f, 0.45f, h) * 0.45f, smooth(0.3f, 0.8f, h) * 0.9f, smooth(0.65f, 1f, h) * 0.75f)

    private fun blueColor(h: Float, a: Float) = argb(a, smooth(0.55f, 1f, h) * 0.85f, smooth(0.2f, 0.85f, h) * 0.95f, smooth(0f, 0.3f, h) * 0.6f + smooth(0.25f, 0.5f, h) * 0.4f)

    /** Fades out towards the frame's edge, so nothing ends in a straight cut. */
    private fun edge(x: Float, y: Float) = smooth(1f, 0.72f, hypot(x, y))

    /** A burning column: [wide] at its foot, [tall] how far up it reaches, [tongues] how torn it is. */
    private fun fire(x: Float, y: Float, p: Float, wide: Float, tall: Float, tongues: Float, color: (Float, Float) -> Int): Int {
        val h = ((0.82f - y) / (1.7f * tall)).coerceIn(-0.2f, 1.2f)
        val sway = (fbm(x * 1.5f + 3f, y * 1.5f + p * PER) - 0.5f) * 0.55f * max(0f, h)
        val w = wide * (1f - smooth(0.1f, 1.05f, h) * 0.85f)
        val n = fbm(x * 3.2f, y * 2.4f + p * PER, 1.5f) - 0.5f
        var d = 1f - abs(x + sway) / max(0.03f, w) + n * tongues - max(0f, h) * 0.75f
        d *= smooth(0.95f, 0.7f, y)
        if (d <= 0f) return 0
        return color((d * 0.95f).coerceIn(0f, 1f), smooth(0f, 0.28f, d) * smooth(1f, 0.85f, max(abs(x), abs(y))))
    }

    /** A lit puff of smoke: how thick at [x], [y] (bigger [r] = wider), shaded from the upper left. */
    private fun puff(x: Float, y: Float, z: Float, scroll: Float, r: Float): Float {
        val n = fbm(x * 2.4f + 5f, y * 2.4f + scroll, z)
        return smooth(r, r * 0.25f, hypot(x, y) + (n - 0.5f) * 1.25f)
    }

    private fun smoke(x: Float, y: Float, p: Float, r: Float, dark: Float, light: Float, alpha: Float, z: Float): Int {
        val d = puff(x, y, z, p * PER, r * 0.9f) * edge(x, y)
        if (d <= 0.01f) return 0
        // thicker towards the light = in shadow
        val lit = (0.55f + (d - puff(x - 0.12f, y - 0.16f, z, p * PER, r)) * 1.6f).coerceIn(0f, 1f)
        val g = dark + (light - dark) * lit
        return argb(d * alpha, g, g, g * 1.04f)
    }

    private fun cloud(x: Float, y: Float, p: Float, dark: Float, light: Float, flat: Float, z: Float): Int {
        // a few round heaps on a flat base
        fun blob(cx: Float, cy: Float, r: Float) = max(0f, 1f - hypot(x - cx, (y - cy) * flat) / r)
        val shape = max(max(blob(0f, -0.08f, 0.68f), blob(-0.42f, 0.14f, 0.5f)), max(blob(0.45f, 0.1f, 0.52f), blob(0.14f, 0.18f, 0.55f)))
        val n = fbm(x * 3f + z, y * 3f, p * PER)
        val d = smooth(0.08f, 0.45f, shape + (n - 0.5f) * 0.75f) * smooth(0.55f, 0.3f, y + (n - 0.5f) * 0.3f)
        if (d <= 0.01f) return 0
        val g = dark + (light - dark) * smooth(0.45f, -0.45f, y + (0.5f - n) * 0.8f)
        return argb(d * edge(x, y), g, g, min(1f, g * 1.06f))
    }

    /** Glowing streaks: [n] of them thrown from [y0] within [spread] (1 = all around), falling by [gravity]. */
    private fun AnimSheets.Pen.sparks(p: Float, n: Int, y0: Float, speed: Float, spread: Float, gravity: Float, loop: Boolean, hot: Long, cool: Long) {
        for (i in 0 until n) {
            val q = if (loop) frac(p + rnd(i, 9)) else p
            val an = -0.25f + (rnd(i) - 0.5f) * spread
            val v = speed * (0.45f + 0.75f * rnd(i, 1))
            fun x(t: Float) = k(an) * v * t + (rnd(i, 2) - 0.5f) * 0.12f
            fun y(t: Float) = y0 + s(an) * v * t + gravity * t * t
            val t0 = max(0f, q - 0.14f)
            val fade = (1f - q) * (0.7f + 0.3f * s(q * 3f + rnd(i, 3)))
            line(x(t0), y(t0), x(q), y(q), 0.12f, a(cool, fade * 0.45f))
            line(x((t0 + q) / 2f), y((t0 + q) / 2f), x(q), y(q), 0.055f, a(hot, fade * 1.3f))
            dot(x(q), y(q), 0.05f, a(0xFFFFFFFF, fade))
        }
    }

    val defs: List<AnimSheets.Def> = listOf(
        // ---- fire
        AnimSheets.Def("Real fire", CATEGORY, pixel = { x, y, p -> fire(x, y, p, 0.62f, 1f, 1.9f, ::fireColor) }),
        AnimSheets.Def("Campfire", CATEGORY, pixel = { x, y, p -> fire(x, y, p, 0.92f, 0.8f, 2.4f, ::fireColor) }),
        AnimSheets.Def("Gas flame", CATEGORY, pixel = { x, y, p -> fire(x, y, p, 0.42f, 0.95f, 1.1f, ::blueColor) }),
        AnimSheets.Def("Fire blast", CATEGORY, pixel = { x, y, p ->
            val r = 0.3f + 0.68f * sqrt(p)
            val n = fbm(x * 3f, y * 3f, p * 4f)
            val d = smooth(r, r * 0.35f, hypot(x, y) + (n - 0.5f) * 0.9f) * edge(x, y)
            val heat = (1f - p * 1.25f) + (fbm(x * 4f + 7f, y * 4f, p * 5f) - 0.5f) * 1.1f
            if (d <= 0.01f) 0
            else if (heat > 0.18f) fireColor(heat.coerceIn(0f, 1f), d)
            else { val g = 0.16f + 0.25f * n; argb(d * (1f - smooth(0.55f, 1f, p)), g + max(0f, heat), g, g) }
        }),
        // ---- smoke
        AnimSheets.Def("Real smoke", CATEGORY, pixel = { x, y, p -> smoke(x, y, p, 0.98f, 0.35f, 0.85f, 0.9f, 0f) }),
        AnimSheets.Def("Black smoke", CATEGORY, pixel = { x, y, p -> smoke(x, y, p, 0.98f, 0.05f, 0.38f, 0.95f, 3f) }),
        AnimSheets.Def("Dust puff", CATEGORY, pixel = { x, y, p ->
            val c = smoke(x, y, p * 0.5f, 0.45f + 0.6f * sqrt(p), 0.45f, 0.9f, 1f - p * p, 5f)
            // sandy
            argb((c ushr 24) / 255f, ((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f * 0.88f, (c and 255) / 255f * 0.68f)
        }),
        AnimSheets.Def("Smoke burst", CATEGORY, pixel = { x, y, p -> smoke(x, y, p * 0.5f, 0.4f + 0.65f * sqrt(p), 0.3f, 0.82f, 1f - p * p * p, 2f) }),
        // ---- clouds
        AnimSheets.Def("Real cloud", CATEGORY, pixel = { x, y, p -> cloud(x, y, p, 0.72f, 1f, 1.25f, 0f) }),
        AnimSheets.Def("Storm cloud", CATEGORY, pixel = { x, y, p -> cloud(x, y, p, 0.18f, 0.55f, 1.35f, 4f) }),
        AnimSheets.Def("Wispy cloud", CATEGORY, pixel = { x, y, p ->
            val n = fbm(x * 1.8f + p * PER, y * 6f, 2f)
            val d = smooth(1f, 0.1f, hypot(x, y * 2.1f)) * smooth(0.34f, 0.72f, n)
            argb(d * 0.92f, 0.96f, 0.98f, 1f)
        }),
        // ---- sparks
        AnimSheets.Def("Spark shower", CATEGORY) { p -> sparks(p, 34, -0.6f, 1.5f, 0.45f, 1.5f, true, 0xFFFFE9A0, 0xFFFF7A18); glow(0f, -0.55f, 0.28f, a(0xFFFFC860)) },
        AnimSheets.Def("Welding", CATEGORY) { p ->
            sparks(p, 40, 0.3f, 1.7f, 0.6f, 2f, true, 0xFFFFF6D0, 0xFFFFA030)
            val f = 0.6f + 0.4f * s(p * 7f); glow(0f, 0.3f, 0.5f * f, a(0xFF9FD0FF)); dot(0f, 0.3f, 0.09f * f, a(0xFFFFFFFF))
        },
        AnimSheets.Def("Spark blast", CATEGORY) { p -> if (p < 0.25f) glow(0f, 0f, 0.8f, a(0xFFFFE8A0, 1f - p * 4f)); sparks(p, 46, 0f, 1.5f, 1f, 0.55f, false, 0xFFFFE9A0, 0xFFFF7A18) },
        AnimSheets.Def("Electric sparks", CATEGORY) { p ->
            val f = floor(p * 16f).toInt()
            for (i in 0 until 7) {
                var an = rnd(i, f); var x = 0f; var y = 0f
                for (j in 0 until 3) {
                    an += (rnd(i * 7 + j, f) - 0.5f) * 0.25f
                    val len = 0.16f + 0.2f * rnd(i + j, f + 3)
                    val nx = x + k(an) * len; val ny = y + s(an) * len
                    line(x, y, nx, ny, 0.085f, a(0xFF4890FF, 0.5f)); line(x, y, nx, ny, 0.028f, a(0xFFEFF8FF, 1f - j * 0.2f))
                    x = nx; y = ny
                }
            }
            glow(0f, 0f, 0.4f, a(0xFF80C0FF))
        },
        // ---- more (new ones only at the end: projects keep the number)
        AnimSheets.Def("Magic fire", CATEGORY, pixel = { x, y, p -> fire(x, y, p, 0.6f, 0.95f, 1.7f) { h, a -> argb(a, 0.35f + 0.65f * smooth(0.3f, 0.9f, h), smooth(0.5f, 1f, h) * 0.85f, 0.55f + 0.45f * smooth(0f, 0.5f, h)) } }),
        AnimSheets.Def("Toxic fire", CATEGORY, pixel = { x, y, p -> fire(x, y, p, 0.6f, 0.95f, 1.7f) { h, a -> argb(a, smooth(0.45f, 1f, h) * 0.9f, 0.25f + 0.75f * smooth(0f, 0.6f, h), smooth(0.7f, 1f, h) * 0.6f) } }),
        AnimSheets.Def("Smoke column", CATEGORY, pixel = { x, y, p ->
            // narrow at the foot, wider and thinner on its way up
            val h = ((0.9f - y) / 1.8f).coerceIn(0f, 1f)
            val n = fbm(x * 2.6f, y * 2.2f + p * PER, 4f)
            val bend = (fbm(1f, y * 1.2f + p * PER, 6f) - 0.5f) * 0.9f * h
            val d = smooth(1f, 0.25f, abs(x + bend) / (0.14f + 0.55f * h) + (n - 0.5f) * 1.3f) * smooth(1f, 0.6f, h) * smooth(0f, 0.08f, h) * smooth(1f, 0.85f, abs(x))
            val g = 0.45f + 0.45f * smooth(0.3f, 0.7f, fbm(x * 2.6f - 0.25f, y * 2.2f + p * PER - 0.25f, 4f))
            argb(d * 0.9f, g, g, g * 1.04f)
        }),
        AnimSheets.Def("Toxic gas", CATEGORY, pixel = { x, y, p ->
            val c = smoke(x, y, p, 0.98f, 0.35f, 0.95f, 0.8f, 7f)
            argb((c ushr 24) / 255f, ((c shr 16) and 255) / 255f * 0.62f, ((c shr 8) and 255) / 255f, (c and 255) / 255f * 0.25f)
        }),
        AnimSheets.Def("Smoke ring", CATEGORY, pixel = { x, y, p ->
            val r = 0.2f + 0.52f * sqrt(p)
            val n = fbm(x * 3f, y * 3f, p * 3f)
            val d = smooth(0.24f, 0.04f, abs(hypot(x, y) - r) + (n - 0.5f) * 0.28f) * (1f - p * p) * edge(x, y)
            val g = 0.6f + 0.35f * smooth(0.4f, -0.4f, y + (n - 0.5f))
            argb(d, g, g, g * 1.04f)
        }),
        AnimSheets.Def("Fog bank", CATEGORY, pixel = { x, y, p ->
            val n = fbm(x * 1.6f + p * PER, y * 2.6f, 3f) * 0.6f + fbm(x * 2.2f - p * PER, y * 3f, 5f) * 0.4f
            val d = smooth(0.3f, 0.65f, n) * smooth(1f, 0.2f, hypot(x, y * 1.4f))
            argb(d * 0.75f, 0.86f, 0.9f, 0.95f)
        }),
        AnimSheets.Def("Thundercloud", CATEGORY, pixel = { x, y, p ->
            // two flashes a loop light it from inside
            val f = max(smooth(0.05f, 0f, abs(p - 0.3f)), smooth(0.07f, 0f, abs(p - 0.42f)) * 0.7f)
            val c = cloud(x, y, p, 0.16f, 0.5f, 1.35f, 9f)
            val lit = f * smooth(0.8f, 0f, hypot(x - 0.1f, y - 0.05f)) * 0.95f
            argb((c ushr 24) / 255f, ((c shr 16) and 255) / 255f + lit * 0.75f, ((c shr 8) and 255) / 255f + lit * 0.82f, (c and 255) / 255f + lit)
        }),
        AnimSheets.Def("Shockwave", CATEGORY, pixel = { x, y, p ->
            val r = hypot(x, y * 1.05f)
            val n = fbm(x * 4f, y * 4f, p * 3f)
            val ring = smooth(0.14f, 0f, abs(r - 0.92f * sqrt(p)) + (n - 0.5f) * 0.12f) * (1f - p)
            val core = smooth(0.55f * (1f - p), 0f, r + (n - 0.5f) * 0.4f) * smooth(0.7f, 0.2f, p)
            val h = max(core, ring * 0.75f)
            fireColor((h * 0.6f + 0.4f * (1f - p)).coerceIn(0f, 1f), max(core, ring) * edge(x, y))
        }),
        AnimSheets.Def("Plasma ball", CATEGORY, pixel = { x, y, p ->
            val r = hypot(x, y)
            // thin bright veins where two noises meet
            val v = abs(fbm(x * 2.4f, y * 2.4f, p * PER) - fbm(x * 2.4f + 4f, y * 2.4f + 4f, p * PER))
            val vein = smooth(0.07f, 0f, v)
            val rim = smooth(0.12f, 0f, abs(r - 0.72f))
            val inside = smooth(0.76f, 0.7f, r)
            val h = max(vein * inside, max(rim * 0.8f, smooth(0.35f, 0f, r)))
            argb(max(h, inside * 0.35f) + smooth(0.95f, 0.7f, r) * 0.15f, 0.45f + 0.55f * h * h, 0.25f + 0.65f * h * h, 0.85f + 0.15f * h)
        }),
        AnimSheets.Def("Lava", CATEGORY, pixel = { x, y, p ->
            val n = fbm(x * 2.6f, y * 2.6f, p * PER)
            val crack = smooth(0.11f, 0f, abs(n - 0.5f))
            val d = smooth(0.86f, 0.74f, hypot(x, y) + (fbm(x * 3f + 9f, y * 3f) - 0.5f) * 0.3f)
            val c = fireColor((0.25f + 0.7f * crack).coerceIn(0f, 1f), 1f)
            val k = 0.25f + 0.75f * crack
            argb(d, ((c shr 16) and 255) / 255f * k + 0.05f, ((c shr 8) and 255) / 255f * k, (c and 255) / 255f * k)
        }),
        AnimSheets.Def("Firework", CATEGORY) { p ->
            for (ring in 0 until 2) for (i in 0 until 26) {
                val an = i / 26f + ring * 0.02f; val v = (if (ring == 0) 0.86f else 0.5f) * (0.92f + 0.12f * rnd(i, ring))
                val q = 1f - (1f - p) * (1f - p); val q0 = 1f - (1f - max(0f, p - 0.13f)).let { it * it }
                val col = if (ring == 0) 0xFFFF5088 else 0xFF60D8FF
                line(k(an) * v * q0, s(an) * v * q0 + 0.18f * p * p, k(an) * v * q, s(an) * v * q + 0.22f * p * p, 0.06f, a(col, (1f - p) * 0.8f))
                dot(k(an) * v * q, s(an) * v * q + 0.22f * p * p, 0.032f, a(0xFFFFFFFF, (1f - p) * (0.6f + 0.4f * s(p * 5f + rnd(i)))))
            }
            if (p < 0.2f) glow(0f, 0f, 0.7f, a(0xFFFFF0E0, 1f - p * 5f))
        },
        AnimSheets.Def("Ember swirl", CATEGORY) { p ->
            for (i in 0 until 26) {
                val q = frac(p + rnd(i)); val an = rnd(i, 1) + q * 0.9f; val r = 0.12f + q * 0.6f
                val x = k(an) * r; val y = 0.55f - q * 1.25f + s(an) * r * 0.3f; val f = s(q * 0.5f)
                glow(x, y, 0.13f * f, a(0xFFFF7A18, 0.9f)); dot(x, y, 0.036f * f, a(0xFFFFE6A0))
            }
        },
    )
}
