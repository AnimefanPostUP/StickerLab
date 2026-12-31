package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.EffectSpace
import com.subspace.stickerlab.data.ForceFields
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.Effect
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Randomizer [rz] of [el]: a value in its range for an even random number, through its distribution curve. */
internal fun randomOf(el: Element, rz: ParticleSpecs.Randomizer): (Float) -> Float {
    val (lo, hi) = rz.range(el)
    val curve = distOf(el, rz.key)
    return { u -> lo + (hi - lo) * (curve?.invoke(u) ?: u) }
}

/** How the random values [key] of [el] spread over their range (0..1 → 0..1); null = evenly. */
private fun distOf(el: Element, key: String): ((Float) -> Float)? = el.particleDist[key]?.takeIf { it.size >= 2 }
    ?.let { pts -> com.subspace.stickerlab.data.Curves.spline(pts.map { com.subspace.stickerlab.data.Curves.Pt(it.x, it.y) }) }

/** The colors of [el]'s particles in color mode [mode]; [gradient] = its gradient variable's stops (null = color 1 → 2). */
class ParticleColors(el: Element, gradient: List<com.subspace.stickerlab.data.Gradients.Stop>?, private val mode: Int = el.particle("colorMode").roundToInt()) {
    private val ca = el.particleColor("a")
    private val cb = el.particleColor("b")
    private val grad = gradient?.sortedBy { it.pos }
    private val mixR = randomOf(el, ParticleSpecs.randomizer("mixR")!!)
    private val hueR = randomOf(el, ParticleSpecs.randomizer("hueR")!!)
    private val hueOn = ParticleSpecs.randomizer("hueR")!!.range(el).let { (l, h) -> l != 0f || h != 0f }

    /** At [a] of its life (0..1); [u] and [h] = the particle's random numbers for its color and its hue shift. */
    fun at(a: Float, u: Float, h: Float): Int {
        val col = when (mode) {
            1 -> Patterns.lerpColor(ca, cb, a)
            2 -> Patterns.lerpColor(ca, cb, mixR(u).coerceIn(0f, 1f))
            ParticleSpecs.COLOR_GRADIENT_LIFE -> if (grad != null) com.subspace.stickerlab.data.Gradients.colorAt(grad, a) else Patterns.lerpColor(ca, cb, a)
            ParticleSpecs.COLOR_GRADIENT_RANDOM -> mixR(u).coerceIn(0f, 1f).let { m ->
                if (grad != null) com.subspace.stickerlab.data.Gradients.colorAt(grad, m) else Patterns.lerpColor(ca, cb, m)
            }
            3 -> Color.HSVToColor(floatArrayOf(u * 360f, 0.8f, 1f))
            4 -> Color.HSVToColor(floatArrayOf((a * 360f + u * 40f) % 360f, 0.8f, 1f))
            else -> ca
        }
        if (!hueOn) return col
        val hsv = FloatArray(3); Color.colorToHSV(col, hsv)
        hsv[0] = ((hsv[0] + hueR(h)) % 360f + 360f) % 360f
        return Color.HSVToColor(Color.alpha(col), hsv)
    }
}

/** The colors of [el]'s trails in trail color mode [mode] ([ParticleSpecs.TRAIL_COLORS]); [gradient] = the stops of their own gradient (null = trail color 1 → 2). */
class TrailColors(el: Element, gradient: List<com.subspace.stickerlab.data.Gradients.Stop>?, private val mode: Int = el.particle("trailColor").roundToInt()) {
    private val b = el.particleColor("b")
    private val ta = el.particleColor("ta")
    private val tb = el.particleColor("tb")
    private val grad = gradient?.sortedBy { it.pos }
    private fun own(at: Float) = if (grad != null) com.subspace.stickerlab.data.Gradients.colorAt(grad, at) else Patterns.lerpColor(ta, tb, at)

    /** At [f] of the trail (0 = at the particle, 1 = its end), for a particle in color [particle] at [age] of its life with random number [u]. */
    fun at(f: Float, particle: Int, age: Float, u: Float): Int = when (mode) {
        1 -> b
        // (the particle's own alpha all along)
        2 -> (Patterns.lerpColor(particle, b, f) and 0x00FFFFFF) or (particle and 0xFF000000.toInt())
        3 -> ta
        4 -> Patterns.lerpColor(ta, tb, f)
        5 -> own(f)
        6 -> Patterns.lerpColor(ta, tb, age)
        7 -> own(age)
        8 -> Patterns.lerpColor(ta, tb, u)
        9 -> Color.HSVToColor(floatArrayOf((f * 300f + u * 40f) % 360f, 0.8f, 1f))
        10 -> Color.HSVToColor(floatArrayOf((age * 360f + u * 40f) % 360f, 0.8f, 1f))
        else -> particle
    }
}

/**
 * Particle systems that loop: particle i is born at phase φᵢ and lives for [life] of a cycle; a
 * system runs a whole number of cycles per loop ("Repeats"), and every random value of a
 * particle depends only on (i, cycle mod repeats), so frame N equals frame 0 exactly.
 * Positions are in the system's local space (origin = emitter center, frame pixels). Direction
 * and gravity are measured in the system ("Local"), the frame ("Global": turned back by the
 * system's rotation at the particle's birth) or from an anchor ("Anchor"), see [ParticleSpecs.SPACES].
 */
class ParticleSystem(private val frame: Float) {
    companion object {
        /** Steps along a particle's life that its force fields are integrated in. */
        const val FIELD_STEPS = 16
        /** Which way it flies is seen this much of its life later. */
        private const val AHEAD = 0.02f
    }

    /** One particle in one frame. */
    class P(
        val index: Int,
        val x: Float, val y: Float,
        val size: Float,
        val rotation: Float,
        val alpha: Float,
        val color: Int,
        val stretch: Float,
        /** Normalized age (0..1) and the particle's own time offset (for per-particle motion). */
        val age: Float,
        val phase: Float,
        val seed: Int,
        /** Loop time (0..1) the particle was born at. */
        val born: Float = 0f,
        /** Its life as a share of a cycle. */
        val life: Float = 1f,
    )

    private fun v(el: Element, k: String) = el.particle(k)

    /**
     * The particles of [el] at loop time [t]. [rotAt] = the system's rotation (degrees, on screen)
     * at a loop time (for "Global"); [anchor] = the anchor in the system's local space (for
     * "Anchor"; null = the emitter's center); [gradient] = the stops of its gradient variable (the
     * gradient color modes; null = color 1 → 2).
     */
    fun simulate(
        el: Element, t: Float, rotAt: (Float) -> Float = { 0f }, anchor: PointF? = null,
        gradient: List<com.subspace.stickerlab.data.Gradients.Stop>? = null,
        /** More fields than the system's own, for a particle born at a loop time ([SceneFields]). */
        more: ((Float) -> List<com.subspace.stickerlab.data.ForceField>)? = null,
        /** The Colliders it meets ([SceneFields.walls]). */
        walls: Colliders? = null,
        /** That of the "Picture" emitter. */
        picture: EmitterPicture? = null,
        /** Told of every particle there is: its number, its age (0..1), its birth in the loop, and where it is at an age (true = without the noise). */
        trace: ((Int, Float, Float, (Float, Boolean) -> PointF) -> Unit)? = null,
    ): List<P> {
        val s = frame
        // a count that changes over the loop says how many are born: places for the most there are, each taken or left free at its birth
        val births = ParticleSpecs.births(el, "count")
        val n = (births?.max() ?: v(el, "count")).roundToInt().coerceIn(0, 1000)
        fun isBorn(i: Int, at: Float): Boolean {
            // (golden steps would go with the kinds, [ParticleLayers.kindAt])
            return ((i + 0.5) * 0.41421356237309515) % 1.0 < ParticleSpecs.birthAt(births!!, at) / n
        }
        val cycles = v(el, "cycles").roundToInt().coerceAtLeast(1)
        val life = v(el, "life").coerceIn(0.02f, 1f)
        val seed = v(el, "seed").roundToInt()
        val emitter = v(el, "emitter").roundToInt()
        val ew = v(el, "emitW") * s; val eh = v(el, "emitH") * s
        val dirDeg = v(el, "direction"); val spread = v(el, "spread")
        val dist = v(el, "speed") * s
        val gravity = v(el, "gravity") * s * 0.8f
        // where gravity pulls (0° = right, 90° = down, clockwise)
        val gDir = Math.toRadians(v(el, "gravityDir").toDouble())
        val gx = gravity * cos(gDir).toFloat(); val gy = gravity * sin(gDir).toFloat()
        val dirSpace = v(el, "dirSpace").roundToInt()
        val gSpace = v(el, "gravitySpace").roundToInt()
        val ax = anchor?.x ?: 0f; val ay = anchor?.y ?: 0f
        val drag = v(el, "drag")
        // the speed is one over time: how far it gets grows with the life, and drag takes from it
        val bySpeed = v(el, "flyMode") > 0.5f
        val spinDrag = v(el, "spinDrag"); val spinDragF = ParticleSpecs.randomField(el, "spinDrag")?.let { randomOf(el, it) }
        val noise = v(el, "noise") * s * 0.12f
        val noiseF = 1f + v(el, "noiseFreq") * 6f
        val align = v(el, "alignToMotion") > 0.5f
        val stretchK = v(el, "stretch")
        val size = v(el, "size") * s
        val s0 = v(el, "sizeStart"); val s1 = v(el, "sizeEnd")
        val fadeIn = v(el, "fadeIn"); val fadeOut = v(el, "fadeOut")
        val falloff = v(el, "falloff").roundToInt()
        val opacity = v(el, "opacity")
        val spin = v(el, "spin")
        val rnd = ParticleSpecs.RANDOMIZERS.associate { it.key to randomOf(el, it) }
        val sizeR = rnd.getValue("sizeR"); val distR = rnd.getValue("distR"); val spinR = rnd.getValue("spinR")
        val angleR = rnd.getValue("angleR")
        val colors = ParticleColors(el, gradient)
        // settings that are random for every particle: their functions (null = one value for all)
        // (a lifetime that changes over the loop: the one at its birth)
        val lives = ParticleSpecs.births(el, "life")
        val livesLo = ParticleSpecs.births(el, "lifeLo"); val livesHi = ParticleSpecs.births(el, "lifeHi")
        val lifeRange = ParticleSpecs.randomField(el, "life")?.range(el); val lifeDist = distOf(el, "life")
        fun lifeOf(r: Float, at: Float): Float? = when {
            lifeRange != null && (livesLo != null || livesHi != null) -> {
                val a = livesLo?.let { ParticleSpecs.birthAt(it, at) } ?: lifeRange.first; val b = livesHi?.let { ParticleSpecs.birthAt(it, at) } ?: lifeRange.second
                a + (b - a) * (lifeDist?.invoke(r) ?: r)
            }
            lifeRange == null && lives != null -> ParticleSpecs.birthAt(lives, at)
            else -> null
        }
        fun rf(k: String) = ParticleSpecs.randomField(el, k)?.let { randomOf(el, it) }
        val lifeF = rf("life"); val dirF = rf("direction"); val gravF = rf("gravity"); val gDirF = rf("gravityDir"); val dragF = rf("drag")
        val noiseR = rf("noise"); val noiseFreqF = rf("noiseFreq"); val stretchF = rf("stretch"); val s0F = rf("sizeStart"); val s1F = rf("sizeEnd")
        val fadeInF = rf("fadeIn"); val fadeOutF = rf("fadeOut"); val opacityF = rf("opacity")
        val spreadDist = distOf(el, "spread")
        val out = ArrayList<P>(n)
        val own = el.forceFields.filter { it.on && it.strength != 0f }
        fun shape(x: Float): Float = when (falloff) {
            1 -> x * x * (3f - 2f * x)
            2 -> x * x * x
            3 -> sqrt(x)
            else -> x
        }
        val map = EmitterMap.of(el, picture?.bitmap)
        if (map?.empty == true) return out
        val mapOn = if (emitter == ParticleSpecs.EMITTER_PICTURE && v(el, "emitOn") > 0.5f) picture?.on else null
        // (a picture keeps its proportions in the emitter's box)
        val mw = if (map != null && emitter == ParticleSpecs.EMITTER_PICTURE) min(ew, eh * map.aspect) else ew
        val mh = if (map != null && emitter == ParticleSpecs.EMITTER_PICTURE) mw / map.aspect else eh
        val mapColors = map != null && emitter == ParticleSpecs.EMITTER_PICTURE && v(el, "emitColor") > 0.5f
        val place = FloatArray(4); val way = FloatArray(2)
        for (i in 0 until n) {
            val phase = (i + hash01(i, seed, 1) * 0.999f) / n
            val u = cycles * t + phase
            val k = floor(u).toInt().mod(cycles)
            val age = frac(u)
            fun r(j: Int) = hash01(i * 7 + seed * 131, k, j)
            @Suppress("NAME_SHADOWING") val life = (lifeOf(r(20), t - age / cycles) ?: lifeF?.invoke(r(20)))?.coerceIn(0.02f, 1f) ?: life
            if (age > life || births != null && !isBorn(i, t - age / cycles)) continue
            val a = age / life
            @Suppress("NAME_SHADOWING") val dirDeg = dirF?.invoke(r(21)) ?: dirDeg
            @Suppress("NAME_SHADOWING") val gravity = gravF?.let { it(r(22)) * s * 0.8f } ?: gravity
            @Suppress("NAME_SHADOWING") val gDir = gDirF?.let { Math.toRadians(it(r(23)).toDouble()) } ?: gDir
            @Suppress("NAME_SHADOWING") val gx = if (gravF == null && gDirF == null) gx else gravity * cos(gDir).toFloat()
            @Suppress("NAME_SHADOWING") val gy = if (gravF == null && gDirF == null) gy else gravity * sin(gDir).toFloat()
            val dk = (dragF?.invoke(r(24)) ?: drag) * 5f
            fun travel(a: Float) = if (dk < 0.01f) a else (1f - exp(-dk * a)) / (1f - exp(-dk))
            @Suppress("NAME_SHADOWING") val noise = noiseR?.let { it(r(25)) * s * 0.12f } ?: noise
            @Suppress("NAME_SHADOWING") val noiseF = noiseFreqF?.let { 1f + it(r(26)) * 6f } ?: noiseF
            @Suppress("NAME_SHADOWING") val stretchK = stretchF?.invoke(r(27)) ?: stretchK
            @Suppress("NAME_SHADOWING") val s0 = s0F?.invoke(r(28)) ?: s0
            @Suppress("NAME_SHADOWING") val s1 = s1F?.invoke(r(29)) ?: s1
            @Suppress("NAME_SHADOWING") val fadeIn = fadeInF?.invoke(r(30)) ?: fadeIn
            @Suppress("NAME_SHADOWING") val fadeOut = fadeOutF?.invoke(r(31)) ?: fadeOut
            @Suppress("NAME_SHADOWING") val opacity = opacityF?.invoke(r(32)) ?: opacity
            // birth position on the emitter
            var ex = 0f; var ey = 0f
            // which way the emitter's skin faces there (0, 0 = it has none)
            var fx = 0f; var fy = 0f; var pixel = 0
            if (map != null) {
                pixel = map.place(r(2), r(3), r(34), place)
                way[0] = place[2]; way[1] = place[3]
                if (mapOn != null) {
                    place[0] *= picture!!.bitmap.width; place[1] *= picture.bitmap.height
                    mapOn.mapPoints(place, 0, place, 0, 1); mapOn.mapVectors(way)
                    ex = place[0]; ey = place[1]
                } else {
                    ex = (place[0] - 0.5f) * mw; ey = (place[1] - 0.5f) * mh
                    // (stretched: its skin is turned the other way)
                    way[0] *= mh; way[1] *= mw
                }
                fx = way[0]; fy = way[1]
            } else when (emitter) {
                1 -> ex = (r(2) - 0.5f) * ew
                2 -> { val ang = r(2) * TAU; val rr = sqrt(r(3)); ex = cos(ang) * rr * ew / 2; ey = sin(ang) * rr * eh / 2 }
                3 -> { ex = (r(2) - 0.5f) * ew; ey = (r(3) - 0.5f) * eh }
                4 -> { val ang = TAU * (i + r(2) * 0.2f) / n; ex = cos(ang) * ew / 2; ey = sin(ang) * eh / 2 }
                5 -> { ex = (r(2) - 0.5f) * s; ey = (r(3) - 0.5f) * s }
                else -> {}
            }
            if (map == null && dirSpace == ParticleSpecs.SPACE_SKIN) when (emitter) {
                1 -> fy = -1f
                2, 4 -> { fx = ex * eh * eh; fy = ey * ew * ew }
                3 -> if (abs(ex) * eh > abs(ey) * ew) fx = ex else fy = ey
                5 -> if (abs(ex) > abs(ey)) fx = ex else fy = ey
                else -> {}
            }
            val born = frac(t - age / cycles)
            val fields = if (more == null) own else own + more(born)
            // the frame's angles in the system: its rotation at the particle's birth turned back
            val back = if (dirSpace == ParticleSpecs.SPACE_GLOBAL || gSpace == ParticleSpecs.SPACE_GLOBAL) {
                Math.toRadians(-rotAt(born).toDouble()).toFloat()
            } else 0f
            // from the anchor to the birth point ("away"); a particle born on it: a random way
            val dax = ex - ax; val day = ey - ay
            val away = if (dax * dax + day * day > 1e-4f) atan2(day, dax) else r(13) * TAU
            var dir = Math.toRadians((dirDeg + ((spreadDist?.invoke(r(4)) ?: r(4)) - 0.5f) * spread).toDouble()).toFloat()
            when (dirSpace) {
                ParticleSpecs.SPACE_GLOBAL -> dir += back
                // 0° of the anchor's angles = down = toward it: -90° (up) = straight away
                ParticleSpecs.SPACE_ANCHOR -> dir += away + PIF / 2f
                ParticleSpecs.SPACE_SKIN -> dir += (if (fx * fx + fy * fy > 1e-9f) atan2(fy, fx) else r(13) * TAU) + PIF / 2f
            }
            var pgx = gx; var pgy = gy
            when (gSpace) {
                ParticleSpecs.SPACE_GLOBAL -> { val c = cos(back); val sn = sin(back); pgx = gx * c - gy * sn; pgy = gx * sn + gy * c }
                ParticleSpecs.SPACE_ANCHOR -> {
                    val ga = gDir.toFloat() + away + PIF / 2f
                    pgx = gravity * cos(ga); pgy = gravity * sin(ga)
                }
            }
            val d = dist * distR(r(5)) * (if (bySpeed) life / cycles * ParticleSpecs.slowed(dk / 5f) else 1f)
            val bo = FloatArray(2)
            var calm = false
            fun base(aa: Float, o: FloatArray) {
                val tr = travel(aa)
                var x = ex + cos(dir) * d * tr + pgx * aa * aa
                var y = ey + sin(dir) * d * tr + pgy * aa * aa
                if (noise > 0f && !calm) {
                    x += noise * sin(TAU * (noiseF * aa + r(6))) * aa.coerceAtMost(0.3f) / 0.3f
                    y += noise * cos(TAU * (noiseF * 0.8f * aa + r(7))) * aa.coerceAtMost(0.3f) / 0.3f
                }
                o[0] = x; o[1] = y
            }
            // force fields: the way it flies as above, plus what the fields push it into (integrated along its life,
            // from where it is: the same for a given particle and age in every frame, so the loop still closes)
            val fo = FloatArray(2)
            val sized = size * sizeR(r(10))
            /** It vanished at a Collider, at this age. */
            var gone = Float.MAX_VALUE
            // past Colliders: in steps at the same ages in every frame; where it is at age [aa], and a bit later into [then]
            fun pass(w: Colliders, aa: Float, then: PointF?): PointF {
                val way = w.Way(born, life / cycles)
                val h = 1f / Colliders.STEPS
                val at = FloatArray(4); val vel = FloatArray(2); val was = FloatArray(2)
                base(0f, bo); at[0] = bo[0]; at[1] = bo[1]
                fun go(way: Colliders.Way, a0: Float, a1: Float, p: FloatArray, v: FloatArray) {
                    base(a0, was); base(a1, bo)
                    if (fields.isNotEmpty()) { ForceFields.total(fields, p[0], p[1], s, i * 7 + seed * 131 + k, fo); v[0] += fo[0] * (a1 - a0); v[1] += fo[1] * (a1 - a0) }
                    p[2] = p[0] + bo[0] - was[0] + v[0] * (a1 - a0); p[3] = p[1] + bo[1] - was[1] + v[1] * (a1 - a0)
                    way.step(a0, a1, p, v, 0.4f * sized * (s0 + (s1 - s0) * a1))
                    p[0] = p[2]; p[1] = p[3]
                }
                /** From the step at [a0] on to an age before the next one. */
                fun part(a0: Float, a1: Float): PointF { val p = at.copyOf(); go(way.copy(), a0, a1, p, vel.copyOf()); return PointF(p[0], p[1]) }
                // (one born in a collider is put to its edge)
                go(way, 0f, 1e-4f, at, vel)
                var j = 0; var here: PointF? = null
                while (true) {
                    val a0 = max(j * h, 1e-4f); val a1 = (j + 1) * h
                    if (here == null && aa <= a1) { here = part(a0, max(aa, a0 + 1e-6f)); if (then == null) return here }
                    if (here != null && then != null && aa + AHEAD <= a1) { then.set(part(a0, aa + AHEAD)); return here }
                    go(way, a0, a1, at, vel); j++
                    if (way.gone && gone == Float.MAX_VALUE) gone = a1
                }
            }
            fun pos(aa: Float): PointF {
                if (walls != null) return pass(walls, aa, null)
                base(aa, bo)
                if (fields.isEmpty() || aa <= 0f) return PointF(bo[0], bo[1])
                val steps = FIELD_STEPS
                val h = aa / steps
                var dx = 0f; var dy = 0f; var vx = 0f; var vy = 0f
                for (j in 0 until steps) {
                    base(j * h, fo)
                    ForceFields.total(fields, fo[0] + dx, fo[1] + dy, s, i * 7 + seed * 131 + k, fo)
                    vx += fo[0] * h; vy += fo[1] * h
                    dx += vx * h; dy += vy * h
                }
                return PointF(bo[0] + dx, bo[1] + dy)
            }
            trace?.invoke(i, a, born) { aa, still -> calm = still; pos(aa).also { calm = false } }
            val q = PointF()
            val p = if (walls != null) pass(walls, a, q) else pos(a).also { q.set(pos((a + AHEAD).coerceAtMost(1f + AHEAD))) }
            val vx = q.x - p.x; val vy = q.y - p.y
            val speedNow = sqrt(vx * vx + vy * vy) / (0.02f * s).coerceAtLeast(1e-3f)
            var rot = angleR(r(8)) + spin * spinR(r(9)) * 360f * cycles * life * ParticleSpecs.slowed(spinDragF?.invoke(r(33)) ?: spinDrag, a)
            if (align) rot = Math.toDegrees(atan2(vy, vx).toDouble()).toFloat()
            val sz = sized * (s0 + (s1 - s0) * a)
            var al = opacity
            if (fadeIn > 0f) al *= shape((a / fadeIn).coerceIn(0f, 1f))
            if (fadeOut > 0f) al *= shape(((1f - a) / fadeOut).coerceIn(0f, 1f))
            if (a > gone) al *= (1f - (a - gone) / 0.08f).coerceIn(0f, 1f)
            val col = colors.at(a, r(11), r(12)).let { if (mapColors) (it and 0xFF000000.toInt()) or (pixel and 0x00FFFFFF) else it }
            val st = if (stretchK > 0f) 1f + stretchK * 3f * speedNow.coerceAtMost(3f) else 1f
            if (sz <= 0.05f || al <= 0.003f) continue
            out += P(i, p.x, p.y, sz, rot, al, col, st, a, phase, i * 7 + seed * 131 + k, born = born, life = life)
        }
        return out
    }
}

/** Draws particle systems (shapes or an image as the sprite), with per-particle motion and effects. */
class ParticleDrawer(private val frame: Float) {
    private val sim = ParticleSystem(frame)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val path = Path()
    private val spriteRenderers = HashMap<Int, Pair<Bitmap, EffectRenderer>>()

    fun draw(
        c: Canvas,
        el: Element,
        system: Matrix,
        t: Float,
        sprite: Bitmap?,
        /**
         * Where the system was at another loop time ("Leave behind": a particle stays where it was
         * born instead of moving with the system); null = always [system].
         */
        systemAt: ((Float) -> Matrix)? = null,
        /** The anchor of "Anchor" space in the system's local space (null = the emitter's center). */
        anchor: PointF? = null,
        /** The stops of the system's gradient variable (gradient color modes). */
        gradient: List<com.subspace.stickerlab.data.Gradients.Stop>? = null,
        /** The sprite is this spritesheet (all of it in [sprite]): each particle shows one of its frames ("sheetMode"). */
        sheet: com.subspace.stickerlab.data.SpriteSheet? = null,
        /** The loop's length in seconds (a sheet's frames per second). */
        seconds: Float = 1f,
        /** The hierarchy's force fields, by where the system was at a particle's birth ([SceneFields.of]). */
        fields: ((Matrix) -> List<com.subspace.stickerlab.data.ForceField>)? = null,
        /** The stops of the trails' own gradient variable. */
        trailGradient: List<com.subspace.stickerlab.data.Gradients.Stop>? = null,
        /** The Colliders its particles meet ([SceneFields.walls]). */
        walls: Colliders? = null,
        /** That of the "Picture" emitter. */
        emitter: EmitterPicture? = null,
    ) {
        // a built-in animation stands in for the shape and the sprite, with its own colors
        val anim = el.particle("anim").roundToInt().coerceIn(0, AnimSheets.defs.size)
        @Suppress("NAME_SHADOWING")
        val sprite = if (anim > 0) AnimSheets.bitmap(anim - 1) else sprite
        this.sheet = if (anim > 0) {
            // (on the image's timing: once through each second or so)
            AnimSheets.SHEET.copy(plays = seconds.roundToInt().coerceAtLeast(1))
        } else if (sprite != null && sheet != null && sheet.active) sheet else null
        sheetMode = el.particle("sheetMode").roundToInt()
        sheetT = t; sheetSeconds = seconds
        stacks = if (com.subspace.stickerlab.data.ParticleStack.stacked(el)) com.subspace.stickerlab.data.ParticleStack.kinds(el).map { stackOf(el, sprite, it) } else emptyList()
        shares = if (stacks.size > 1) com.subspace.stickerlab.data.ParticleStack.shares(el) else emptyList()
        val behind0 = systemAt != null && el.particle("leaveBehind") > 0.5f
        val rot0 = MatrixMath.rotation(system)
        val rotAt = { tb: Float -> if (behind0) MatrixMath.rotation(systemAt!!(tb)) else rot0 }
        val more = fields?.let { f -> { tb: Float -> f(if (behind0) systemAt!!(tb) else system) } }
        val ps = sim.simulate(el, t, rotAt, anchor, gradient, more, walls, emitter)
        if (ps.isEmpty()) return
        if (el.particle("trail") > 0.5f) {
            drawTrails(c, el, ps, t, rotAt, anchor, gradient, system, if (behind0) systemAt else null, com.subspace.stickerlab.data.PARTICLE_BLENDS[com.subspace.stickerlab.data.trailBlendIndex(el)].second, more, TrailColors(el, trailGradient), walls, emitter)
            paint.reset()
        }
        val shape = if (anim > 0) ParticleSpecs.SHAPE_IMAGE else el.particle("shape").roundToInt()
        val softness = el.particle("softness")
        val blend = com.subspace.stickerlab.data.PARTICLE_BLENDS[com.subspace.stickerlab.data.particleBlendIndex(el)].second
        val wrap = el.particle("clipToFrame") > 0.5f
        val perMotion = el.motionSpace == EffectSpace.PER_PARTICLE && el.motion.anyOn
        val perMods = el.mods.filter { it.on && it.space == EffectSpace.PER_PARTICLE }
        val behind = systemAt != null && el.particle("leaveBehind") > 0.5f
        val sysScale0 = MatrixMath.scale(system)
        val sysRot0 = MatrixMath.rotation(system)
        // no per-particle motion or effects: every particle in one draw call ([drawBatch])
        if (stacks.isNotEmpty()) stackPx = pxFor(ps.maxOf { it.size } * sysScale0 * stacks.maxOf { it.biggest })
        if (batching && perMods.isEmpty() && !perMotion && stacks.isEmpty()) {
            drawBatch(c, ps, shape, softness, blend, sprite, wrap, if (behind) systemAt else null, system)
            paint.reset()
            return
        }
        val pivots = LocalPivots(frame)
        val mm = Matrix()
        val pt = FloatArray(2)
        for (p in ps) {
            pt[0] = p.x; pt[1] = p.y
            val sys = if (behind) systemAt!!(p.born) else system
            val sysScale = if (behind) MatrixMath.scale(sys) else sysScale0
            val sysRot = if (behind) MatrixMath.rotation(sys) else sysRot0
            sys.mapPoints(pt)
            var x = pt[0]; var y = pt[1]
            if (wrap) { x = ((x % frame) + frame) % frame; y = ((y % frame) + frame) % frame }
            val r = p.size * sysScale
            // per-particle motion: the element's motion in the particle's own coordinates
            val local = Matrix()
            if (perMotion) Motion.compute(el.motion, frac(t + p.phase), frame, r, r, pivots, local, flat = true)
            if (perMods.isEmpty()) {
                c.save()
                c.translate(x, y)
                c.rotate(p.rotation + sysRot)
                if (perMotion) c.concat(local)
                drawShape(c, shape, r, p, softness, blend, sprite)
                c.restore()
            } else {
                // render the particle on its own, apply its effects, then place it
                val box = (ceil(r * maxOf(2.6f, (stackFor(p)?.half ?: 0f) * 2f + 0.2f) / 16f) * 16).toInt().coerceIn(16, 512)
                val (bmp, mr) = spriteRenderers.getOrPut(box) { Bitmap.createBitmap(box, box, Bitmap.Config.ARGB_8888) to EffectRenderer(box, box) }
                bmp.eraseColor(0)
                val sc = Canvas(bmp)
                sc.save()
                sc.translate(box / 2f, box / 2f)
                sc.rotate(p.rotation + sysRot)
                if (perMotion) sc.concat(local)
                drawShape(sc, shape, r, p, softness, null, sprite)
                sc.restore()
                mr.apply(
                    perMods,
                    EffectContext(
                        box, box, frac(t + p.phase), r * 2f, BitmapLayer(bmp), PointF(box / 2f, box / 2f), r,
                        RectF(box / 2f - r, box / 2f - r, box / 2f + r, box / 2f + r), seed = p.seed,
                    ),
                )
                paint.reset(); paint.isFilterBitmap = true
                if (blend != null) paint.blendMode = blend
                mm.setTranslate(x - box / 2f, y - box / 2f)
                // a GPU canvas reads the bitmap only when the frame is drawn: the next particle
                // reuses it, so each one gets a copy of its own there
                c.drawBitmap(if (c.isHardwareAccelerated) bmp.copy(Bitmap.Config.ARGB_8888, false) else bmp, mm, paint)
            }
        }
        paint.reset()
    }

    /** Growing vertex data of [drawTrails]. */
    private var tv = FloatArray(0); private var tt = FloatArray(0); private var tc = IntArray(0); private var ti = ShortArray(0)

    /**
     * The trail of every particle: a ribbon through where it was over the last Trail length of the loop (the system is
     * simulated at earlier times and the same particle, born at the same time, is followed), tapering and fading toward its
     * end, textured along its length ([TrailTextures]), tinted by the particle's color. Drawn under the particles.
     */
    private fun drawTrails(
        c: Canvas, el: Element, ps: List<ParticleSystem.P>, t: Float, rotAt: (Float) -> Float, anchor: PointF?,
        gradient: List<com.subspace.stickerlab.data.Gradients.Stop>?, system: Matrix, systemAt: ((Float) -> Matrix)?, blend: BlendMode?,
        more: ((Float) -> List<com.subspace.stickerlab.data.ForceField>)?, colors: TrailColors, walls: Colliders?, emitter: EmitterPicture? = null,
    ) {
        val len = el.particle("trailLen"); val steps = el.particle("trailSteps").roundToInt().coerceIn(3, 40)
        val widthK = el.particle("trailWidth"); val taper = el.particle("trailTaper"); val fade = el.particle("trailFade")
        // Color 2 was always as solid as the particle
        val asParticle = el.particle("trailColor").roundToInt() < ParticleSpecs.TRAIL_OWN
        val opacity = el.particle("trailOpacity")
        val n = ps.size
        val cycles = el.particle("cycles").roundToInt().coerceAtLeast(1)
        // history in system space: point 0 = now
        val hx = Array(n) { FloatArray(steps + 1) }; val hy = Array(n) { FloatArray(steps + 1) }
        val cnt = IntArray(n) { 1 }
        val slot = HashMap<Int, Int>(n * 2)
        for ((k, p) in ps.withIndex()) { slot[p.index] = k; hx[k][0] = p.x; hy[k][0] = p.y }
        for (j in 1..steps) {
            val tj = frac(t - len * j / steps)
            for (q in sim.simulate(el, tj, rotAt, anchor, gradient, more, walls, emitter)) {
                val k = slot[q.index] ?: continue
                if (cnt[k] != j) continue
                // (one repeat per loop: its life before looks like the same one, by its birth time)
                // (a particle younger than this share of its life was not born yet then)
                if (len * j / steps * cycles / ps[k].life > ps[k].age + 1e-4f) continue
                val d = abs(q.born - ps[k].born).let { if (it > 0.5f) 1f - it else it }
                if (d > 2e-3f) continue
                hx[k][j] = q.x; hy[k][j] = q.y; cnt[k] = j + 1
            }
        }
        val tex = TrailTextures.bitmap(el.particle("trailTex").roundToInt())
        val tw = tex.width.toFloat(); val th = tex.height.toFloat()
        var nv = 0; var ni = 0
        fun flush() {
            if (nv == 0) return
            paint.reset(); paint.isAntiAlias = true; paint.isFilterBitmap = true
            if (blend != null) paint.blendMode = blend
            paint.shader = BitmapShader(tex, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            c.drawVertices(Canvas.VertexMode.TRIANGLES, nv * 2, tv, 0, tt, 0, tc, 0, ti, 0, ni, paint)
            paint.shader = null; nv = 0; ni = 0
        }
        val pt = FloatArray(2)
        for ((k, p) in ps.withIndex()) {
            val m = cnt[k]
            if (m < 2) continue
            val sys = systemAt?.invoke(p.born) ?: system
            val r = p.size * MatrixMath.scale(sys) * widthK
            if (r <= 0.05f) continue
            if (nv + m * 2 > 30000) flush()
            if (tv.size < (nv + m * 2) * 2) { val s = (nv + m * 2) * 2 * 3 / 2 + 64; tv = tv.copyOf(s); tt = tt.copyOf(s); tc = tc.copyOf(s / 2 + 1); ti = ti.copyOf(s * 3) }
            // the points in the frame
            val fx = FloatArray(m); val fy = FloatArray(m)
            for (i in 0 until m) { pt[0] = hx[k][i]; pt[1] = hy[k][i]; sys.mapPoints(pt); fx[i] = pt[0]; fy[i] = pt[1] }
            val u = hash01(p.seed, 92, 5)
            val first = nv
            for (i in 0 until m) {
                val a = fx[maxOf(i - 1, 0)] - fx[minOf(i + 1, m - 1)]; val b = fy[maxOf(i - 1, 0)] - fy[minOf(i + 1, m - 1)]
                val l = sqrt(a * a + b * b).coerceAtLeast(1e-4f)
                val f = i / (m - 1f)
                val hw = r * (1f - taper * f)
                val nx = -b / l * hw; val ny = a / l * hw
                val rgb = colors.at(f, p.color, p.age, u)
                val al = (Color.alpha(if (asParticle) p.color else rgb) * p.alpha * opacity * (1f - fade * f)).roundToInt().coerceIn(0, 255)
                val col = (rgb and 0x00FFFFFF) or (al shl 24)
                val tu = f * (tw - 1f) + 0.5f
                val v0 = (first + i * 2) * 2
                tv[v0] = fx[i] + nx; tv[v0 + 1] = fy[i] + ny; tv[v0 + 2] = fx[i] - nx; tv[v0 + 3] = fy[i] - ny
                tt[v0] = tu; tt[v0 + 1] = 0.5f; tt[v0 + 2] = tu; tt[v0 + 3] = th - 0.5f
                tc[first + i * 2] = col; tc[first + i * 2 + 1] = col
            }
            nv += m * 2
            for (i in 0 until m - 1) {
                val b0 = (first + i * 2).toShort()
                ti[ni++] = b0; ti[ni++] = (b0 + 1).toShort(); ti[ni++] = (b0 + 2).toShort()
                ti[ni++] = (b0 + 1).toShort(); ti[ni++] = (b0 + 3).toShort(); ti[ni++] = (b0 + 2).toShort()
            }
        }
        flush()
    }

    private fun drawShape(c: Canvas, shape: Int, r: Float, p: ParticleSystem.P, softness: Float, blend: BlendMode?, sprite: Bitmap?) {
        paint.reset(); paint.isAntiAlias = true; paint.isFilterBitmap = true
        if (blend != null) paint.blendMode = blend
        paint.color = p.color
        paint.alpha = (Color.alpha(p.color) * p.alpha).roundToInt().coerceIn(0, 255)
        if (p.stretch != 1f) c.scale(p.stretch, 1f / sqrt(p.stretch))
        stackFor(p)?.let { drawStack(c, it, r, p, blend); return }
        if (shape == ParticleSpecs.SHAPE_IMAGE && sprite != null) {
            // tint only through the alpha (keep the image's colors)
            paint.color = Color.WHITE
            paint.alpha = (255 * p.alpha).roundToInt().coerceIn(0, 255)
            val sh = sheet
            if (sh != null) {
                val cr = SpriteSheets.cell(sh, sprite.width, sprite.height, frameOf(p))
                val k = 2f * r / max(cr.width(), cr.height())
                val hw = cr.width() * k / 2f; val hh = cr.height() * k / 2f
                c.drawBitmap(sprite, cr, RectF(-hw, -hh, hw, hh), paint)
                return
            }
            val k = 2f * r / max(sprite.width, sprite.height)
            val m = Matrix()
            m.setTranslate(-sprite.width / 2f, -sprite.height / 2f)
            m.postScale(k, k)
            c.drawBitmap(sprite, m, paint)
            return
        }
        // library shapes: their picture tinted (they have soft parts the plain paint would flatten)
        if (shape >= ParticleShapes.FIRST) {
            val cl = cell(shape, 0f)
            val a = (Color.alpha(p.color) * p.alpha).roundToInt().coerceIn(0, 255)
            paint.reset(); paint.isFilterBitmap = true
            paint.colorFilter = android.graphics.PorterDuffColorFilter((p.color and 0x00FFFFFF) or (a shl 24), android.graphics.PorterDuff.Mode.SRC_IN)
            if (blend != null) paint.blendMode = blend
            c.save(); c.scale(r / CELL_R, r / CELL_R)
            c.drawBitmap(cl.bmp, -cl.bmp.width / 2f, -cl.bmp.height / 2f, paint)
            c.restore()
            paint.colorFilter = null
            return
        }
        // confetti: a flat piece turning in 3D (width follows its rotation)
        val k = if (shape == 9) confettiWidth(p.rotation) else 1f
        shapeBody(c, shape, r, softness, p.color, k)
    }

    /** The spritesheet of the sprite this draw (null = a plain picture), and how its frames are picked. */
    private var sheet: com.subspace.stickerlab.data.SpriteSheet? = null
    private var sheetMode = 0
    private var sheetT = 0f
    private var sheetSeconds = 1f

    /** The sheet frame particle [p] shows now. */
    private fun frameOf(p: ParticleSystem.P): Int {
        val sh = sheet ?: return 0
        return SpriteSheets.particleFrame(sh, sheetMode, sheetT, sheetSeconds, p.age, hash01(p.seed, 91, 5))
    }

    /** Several shapes that make up a particle: what their pictures depend on besides its color and frame. */
    private class Stack(val key: Any, val el: Element, val layers: List<com.subspace.stickerlab.data.ParticleLayer>, val sprite: Bitmap?, val kind: String) {
        /** Half the box they need, in radii of the particle. */
        var half = 1f
        /** The size of the largest one (they are drawn sharp enough for it). */
        val biggest = layers.maxOfOrNull { it.size }?.coerceIn(0.1f, 2f) ?: 1f
        /** The pictures by color, sharpness and frames: most particles share one with others or with the last frame. */
        val made = LinkedHashMap<List<Int>, Bitmap>(64, 0.75f, true)
        var bytes = 0L
    }

    /** The system's particles when they are put together, one per [com.subspace.stickerlab.data.ParticleStack.kinds], and what part of all each is. */
    private var stacks: List<Stack> = emptyList()
    private var shares: List<Float> = emptyList()
    private fun stackFor(p: ParticleSystem.P): Stack? = if (stacks.size < 2) stacks.firstOrNull() else stacks[com.subspace.stickerlab.data.ParticleStack.kindAt(shares, p.index)]
    private var stackPx = 32
    private val keptStacks = LinkedHashMap<Any, Stack>(8, 0.75f, true)

    private fun stackOf(el: Element, sprite: Bitmap?, kind: String): Stack {
        val layers = com.subspace.stickerlab.data.ParticleStack.ofKind(el, kind).filter { it.on && it.opacity > 0f && it.size > 0f }
        val shape = el.particle("shape").roundToInt(); val anim = el.particle("anim").roundToInt()
        val own = layers.filter { it.ownColor }.map { el.particleColor(com.subspace.stickerlab.data.ParticleStack.colorKey(it.id)) }
        val key = listOf(kind, layers, shape, anim, el.particle("softness"), sprite, own)
        keptStacks[key]?.let { return it }
        val s = Stack(key, el, layers, sprite, kind)
        s.half = layers.maxOfOrNull { l ->
            val sh = if (l.id.isEmpty()) shape else l.shape
            val (ex, ey) = if (l.anim > 0 || (l.id.isEmpty() && anim > 0) || sh == ParticleSpecs.SHAPE_IMAGE) 1f to 1f else extents(sh)
            (if (l.turn == 0f) max(ex, ey) else sqrt(ex * ex + ey * ey)) * l.size + max(abs(l.x), abs(l.y))
        } ?: 0.1f
        // (while a slider moves, every step is another one: only the last few are kept)
        while (keptStacks.size >= 6 + com.subspace.stickerlab.data.ParticleStack.MOST_KINDS) keptStacks.remove(keptStacks.keys.first())
        keptStacks[key] = s
        return s
    }

    /** The radius (px) a particle's shapes are drawn at to be sharp at radius [r]. */
    private fun pxFor(r: Float) = when { r <= 16f -> 16; r <= 32f -> 32; r <= 64f -> 64; r <= 128f -> 128; else -> 192 }

    /** The shapes of [s] over each other for a particle of color [rgb] at radius [px], each with its own blend mode. */
    private fun picture(s: Stack, rgb: Int, px: Int, frame: (com.subspace.stickerlab.data.SpriteSheet) -> Int): Bitmap {
        val el = s.el
        val baseAnim = el.particle("anim").roundToInt().coerceIn(0, AnimSheets.defs.size)
        val lib = AnimSheets.SHEET.copy(plays = sheetSeconds.roundToInt().coerceAtLeast(1))
        fun animOf(l: com.subspace.stickerlab.data.ParticleLayer) = if (l.id.isEmpty()) baseAnim else l.anim.coerceIn(0, AnimSheets.defs.size)
        // (the color in steps of 8: not to be seen, and many particles share a picture)
        fun step(v: Int) = (v and 0xF8) or (v shr 5)
        val col = Color.rgb(step(Color.red(rgb)), step(Color.green(rgb)), step(Color.blue(rgb)))
        val sheets = s.layers.map { l -> if (animOf(l) > 0) frame(lib) else if (l.id.isEmpty()) sheet?.let(frame) ?: 0 else 0 }
        val key = sheets + listOf(col, px)
        s.made[key]?.let { return it }
        val side = (ceil(s.half * px) * 2 + 4).toInt().coerceIn(4, 1600)
        val bmp = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val over = Paint()
        s.layers.forEachIndexed { i, l ->
            over.alpha = (l.opacity.coerceIn(0f, 1f) * 255).roundToInt()
            over.blendMode = com.subspace.stickerlab.data.ParticleStack.BLENDS.getOrNull(l.blend)?.second ?: BlendMode.SRC_OVER
            // (a layer of its own: the blend counts for the whole shape, soft parts and holes too)
            c.saveLayer(0f, 0f, side.toFloat(), side.toFloat(), over)
            c.translate(side / 2f + l.x * px, side / 2f + l.y * px)
            c.rotate(l.turn)
            val r = px * l.size
            val anim = animOf(l)
            val shape = if (l.id.isEmpty()) el.particle("shape").roundToInt() else l.shape
            val pic = if (anim > 0) AnimSheets.bitmap(anim - 1) else if (l.id.isEmpty() && shape == ParticleSpecs.SHAPE_IMAGE) s.sprite else null
            if (pic != null) {
                val sh = if (anim > 0) lib else sheet
                val cr = if (sh != null) SpriteSheets.cell(sh, pic.width, pic.height, sheets[i]) else android.graphics.Rect(0, 0, pic.width, pic.height)
                val k = r / max(cr.width(), cr.height())
                paint.reset(); paint.isAntiAlias = true; paint.isFilterBitmap = true
                c.drawBitmap(pic, cr, RectF(-cr.width() * k, -cr.height() * k, cr.width() * k, cr.height() * k), paint)
            } else {
                val own = if (l.ownColor) el.particleColor(com.subspace.stickerlab.data.ParticleStack.colorKey(l.id)) else col
                val softness = el.particle("softness")
                paint.reset(); paint.isFilterBitmap = true
                val cl = cell(shape, softness)
                paint.reset(); paint.isAntiAlias = true; paint.isFilterBitmap = true
                paint.colorFilter = android.graphics.PorterDuffColorFilter(own, android.graphics.PorterDuff.Mode.SRC_IN)
                c.scale(r / CELL_R, r / CELL_R)
                c.drawBitmap(cl.bmp, -cl.bmp.width / 2f, -cl.bmp.height / 2f, paint)
            }
            c.restore()
        }
        paint.reset()
        s.made[key] = bmp; s.bytes += bmp.byteCount
        val old = s.made.entries.iterator()
        while (s.bytes > STACK_BYTES / stacks.size.coerceAtLeast(1) && s.made.size > 1 && old.hasNext()) { s.bytes -= old.next().value.byteCount; old.remove() }
        return bmp
    }

    /** Particle [p] of radius [r] at the origin, put together from the shapes of [s]. */
    private fun drawStack(c: Canvas, s: Stack, r: Float, p: ParticleSystem.P, blend: BlendMode?) {
        if (s.layers.isEmpty()) return
        val bmp = picture(s, p.color, stackPx) { sh -> SpriteSheets.particleFrame(sh, sheetMode, sheetT, sheetSeconds, p.age, hash01(p.seed, 91, 5)) }
        paint.reset(); paint.isAntiAlias = true; paint.isFilterBitmap = true
        if (blend != null) paint.blendMode = blend
        paint.alpha = (Color.alpha(p.color) * p.alpha).roundToInt().coerceIn(0, 255)
        val k = r / stackPx
        val flat = if (if (s.kind.isEmpty()) s.el.particle("shape").roundToInt() == 9 && s.el.particle("anim") < 0.5f else s.layers.all { it.shape == 9 && it.anim == 0 }) confettiWidth(p.rotation) else 1f
        c.save(); c.scale(k * flat, k)
        c.drawBitmap(bmp, -bmp.width / 2f, -bmp.height / 2f, paint)
        c.restore()
    }

    /** What one particle of [el] in color [rgb] looks like, for the menus: its shapes over each other, [px] per radius. [sprite]: its image's picture; [kind]: which of its different particles. */
    fun picture(el: Element, rgb: Int, px: Int, sprite: Bitmap?, kind: String = ""): Bitmap {
        sheet = null; sheetSeconds = 1f
        return picture(stackOf(el, sprite, kind), rgb, px) { AnimSheets.SHEET.count / 3 }
    }

    /** A shape drawn once in white ([cell]): its picture and its half size in particle radii (with the edge room). */
    private class Cell(val bmp: Bitmap, val ex: Float, val ey: Float)

    /** The shapes' pictures by shape (and softness step of a soft dot): drawn once, kept. */
    private val cells = HashMap<Int, Cell>()

    /** Vertex data of [drawBatch], grown as needed (a recording canvas copies it). */
    private var verts = FloatArray(0)
    private var texs = FloatArray(0)
    private var colors = IntArray(0)
    private var indices = ShortArray(0)

    /** Half the box shape [shape] needs around its center, in radii (x, y). */
    private fun extents(shape: Int): Pair<Float, Float> = when (shape) {
        3 -> 1.15f to 1.15f
        4 -> 1f to 1.3f
        5 -> 2f to 0.2f
        7, 10 -> 1.1f to 1.1f
        9 -> 1f to 0.55f
        12 -> 1.15f to 1.05f
        13 -> 0.9f to 1.35f
        else -> if (shape >= ParticleShapes.FIRST) ParticleShapes.extents(shape) else 1f to 1f
    }

    /** Shape [shape] alone in white on a transparent picture (its box, at 64 px per radius): for the shape menu. */
    fun thumb(shape: Int): Bitmap = cell(shape, 0f).bmp

    /** Shape [shape] of radius [r] at the origin, plain white. */
    fun body(c: Canvas, shape: Int, r: Float) {
        paint.reset(); paint.isAntiAlias = true; paint.color = Color.WHITE
        shapeBody(c, shape, r, 0f, Color.WHITE, 1f)
        paint.reset()
    }

    /** Shape [shape] (a soft dot: [softness]) drawn once in white at [CELL_R], kept for every frame. */
    private fun cell(shape: Int, softness: Float): Cell {
        val soft = if (shape == 0 && softness > 0.01f) (softness * SOFT_STEPS).roundToInt().coerceIn(1, SOFT_STEPS) else 0
        val key = shape * 100 + soft
        cells[key]?.let { return it }
        val (ex0, ey0) = extents(shape)
        val pad = 3f
        val w = ceil(2 * ex0 * CELL_R + 2 * pad).toInt()
        val h = ceil(2 * ey0 * CELL_R + 2 * pad).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cc = Canvas(bmp)
        cc.translate(w / 2f, h / 2f)
        paint.reset(); paint.isAntiAlias = true; paint.color = Color.WHITE
        shapeBody(cc, shape, CELL_R, soft / SOFT_STEPS.toFloat(), Color.WHITE, 1f)
        paint.reset()
        return Cell(bmp, w / 2f / CELL_R, h / 2f / CELL_R).also { cells[key] = it }
    }

    /**
     * Every particle of [ps] as a quad of one picture (its shape in white, tinted by the vertex
     * colors; or the sprite, faded by them) in one [Canvas.drawVertices] call: one draw for the
     * whole system instead of one (and a shader) per particle. Placed as the per-particle path
     * places them: where the system ([systemAt] at their birth, else [system]) puts them, turned,
     * stretched, at their size.
     */
    private fun drawBatch(
        c: Canvas, ps: List<ParticleSystem.P>, shape: Int, softness: Float, blend: BlendMode?, sprite: Bitmap?,
        wrap: Boolean, systemAt: ((Float) -> Matrix)?, system: Matrix,
    ) {
        val useSprite = shape == ParticleSpecs.SHAPE_IMAGE && sprite != null && !sprite.isRecycled
        val cell = if (useSprite) null else cell(shape, softness)
        val tex = if (useSprite) sprite!! else cell!!.bmp
        val n = ps.size
        if (verts.size < n * 8) { verts = FloatArray(n * 8); texs = FloatArray(n * 8); colors = IntArray(n * 4); indices = ShortArray(n * 6) }
        val sysScale0 = MatrixMath.scale(system)
        val sysRot0 = MatrixMath.rotation(system)
        val sh = if (useSprite) sheet else null
        // one cell of a sheet, or the whole picture
        val cell0 = sh?.let { SpriteSheets.cell(it, tex.width, tex.height, 0) }
        // (a cell is read half a pixel inside its edges: no bleeding from the cells beside it)
        val tw = cell0?.let { it.width() - 1f } ?: tex.width.toFloat(); val th = cell0?.let { it.height() - 1f } ?: tex.height.toFloat()
        // the sprite fills 2 radii along its longer side
        val spriteK = 2f / max(tw, th)
        val pt = FloatArray(2)
        var q = 0
        for (p in ps) {
            pt[0] = p.x; pt[1] = p.y
            val sys = systemAt?.invoke(p.born) ?: system
            val sysScale = if (systemAt != null) MatrixMath.scale(sys) else sysScale0
            val sysRot = if (systemAt != null) MatrixMath.rotation(sys) else sysRot0
            sys.mapPoints(pt)
            var x = pt[0]; var y = pt[1]
            if (wrap) { x = ((x % frame) + frame) % frame; y = ((y % frame) + frame) % frame }
            val r = p.size * sysScale
            val a = (if (useSprite) 255 * p.alpha else Color.alpha(p.color) * p.alpha).roundToInt().coerceIn(0, 255)
            if (a == 0 || r <= 0f) continue
            // half size along the particle's own axes: its box, stretched (and a confetti piece's width)
            val sx = p.stretch * (if (shape == 9 && !useSprite) confettiWidth(p.rotation) else 1f)
            val sy = 1f / sqrt(p.stretch)
            val hx = r * sx * (if (useSprite) tw * spriteK / 2f else cell!!.ex)
            val hy = r * sy * (if (useSprite) th * spriteK / 2f else cell!!.ey)
            val ang = Math.toRadians((p.rotation + sysRot).toDouble())
            val ca = cos(ang).toFloat(); val sa = sin(ang).toFloat()
            // corners: (-,-) (+,-) (+,+) (-,+)
            val v = q * 8
            fun corner(i: Int, lx: Float, ly: Float) { verts[v + i * 2] = x + lx * ca - ly * sa; verts[v + i * 2 + 1] = y + lx * sa + ly * ca }
            corner(0, -hx, -hy); corner(1, hx, -hy); corner(2, hx, hy); corner(3, -hx, hy)
            var u0 = 0f; var v0 = 0f
            if (sh != null) { val cr = SpriteSheets.cell(sh, tex.width, tex.height, frameOf(p)); u0 = cr.left + 0.5f; v0 = cr.top + 0.5f }
            texs[v] = u0; texs[v + 1] = v0; texs[v + 2] = u0 + tw; texs[v + 3] = v0
            texs[v + 4] = u0 + tw; texs[v + 5] = v0 + th; texs[v + 6] = u0; texs[v + 7] = v0 + th
            val col = if (useSprite) Color.argb(a, 255, 255, 255) else (p.color and 0x00FFFFFF) or (a shl 24)
            val ci = q * 4
            colors[ci] = col; colors[ci + 1] = col; colors[ci + 2] = col; colors[ci + 3] = col
            val ii = q * 6; val b = (q * 4).toShort()
            indices[ii] = b; indices[ii + 1] = (b + 1).toShort(); indices[ii + 2] = (b + 2).toShort()
            indices[ii + 3] = b; indices[ii + 4] = (b + 2).toShort(); indices[ii + 5] = (b + 3).toShort()
            q++
        }
        if (q == 0) return
        paint.reset(); paint.isAntiAlias = true; paint.isFilterBitmap = true
        if (blend != null) paint.blendMode = blend
        paint.shader = BitmapShader(tex, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        c.drawVertices(Canvas.VertexMode.TRIANGLES, q * 8, verts, 0, texs, 0, colors, 0, indices, 0, q * 6, paint)
        paint.shader = null
    }

    /** A confetti piece's width (0.15..1): it turns in 3D with its rotation. */
    private fun confettiWidth(rotation: Float) = abs(cos(Math.toRadians((rotation * 2.3f).toDouble()))).toFloat().coerceAtLeast(0.15f)

    companion object {
        /** Radius the shapes' pictures are drawn at ([cell]); larger particles are drawn from it scaled up. */
        private const val CELL_R = 64f
        /** The most a particle's put-together pictures may take ([picture]). */
        private const val STACK_BYTES = 24L * 1024 * 1024
        /** Soft dots: pictures for this many softness steps. */
        private const val SOFT_STEPS = 16
        /** Batched drawing on (off = one draw per particle, for comparing in tests). */
        @Volatile var batching = true
    }

    /**
     * Shape [shape] of radius [r] at the origin in [paint] (its color and alpha set) on [c]; [col] =
     * the color of a soft dot's gradient, [k] = a confetti piece's width (0..1).
     */
    private fun shapeBody(c: Canvas, shape: Int, r: Float, softness: Float, col0: Int, k: Float) {
        when (shape) {
            0 -> if (softness > 0.01f) {
                val col = col0
                paint.shader = RadialGradient(
                    0f, 0f, r, intArrayOf(col, col, col and 0x00FFFFFF), floatArrayOf(0f, (1f - softness).coerceIn(0f, 0.98f), 1f), Shader.TileMode.CLAMP,
                )
                c.drawCircle(0f, 0f, r, paint)
                paint.shader = null
            } else c.drawCircle(0f, 0f, r, paint)
            1 -> c.drawRect(-r, -r, r, r, paint)
            2 -> { Shapes.star(path, 0f, 0f, r); c.drawPath(path, paint) }
            3 -> { Shapes.heart(path, 0f, 0f, r); c.drawPath(path, paint) }
            4 -> {
                path.reset()
                path.moveTo(0f, -r * 1.3f)
                path.cubicTo(r * 0.9f, -r * 0.1f, r * 0.8f, r, 0f, r)
                path.cubicTo(-r * 0.8f, r, -r * 0.9f, -r * 0.1f, 0f, -r * 1.3f)
                path.close()
                c.drawPath(path, paint)
            }
            5 -> c.drawRoundRect(-r * 2f, -r * 0.18f, r * 2f, r * 0.18f, r * 0.18f, r * 0.18f, paint)
            6 -> {
                val k = r * 0.18f
                path.reset()
                path.moveTo(0f, -r); path.quadTo(k, -k, r, 0f); path.quadTo(k, k, 0f, r); path.quadTo(-k, k, -r, 0f); path.quadTo(-k, -k, 0f, -r)
                path.close()
                c.drawPath(path, paint)
            }
            7 -> {
                paint.style = Paint.Style.STROKE; paint.strokeWidth = max(1f, r * 0.18f)
                c.drawCircle(0f, 0f, r * 0.9f, paint)
                paint.style = Paint.Style.FILL
            }
            8 -> {
                path.reset()
                path.moveTo(0f, -r); path.lineTo(r * 0.87f, r * 0.5f); path.lineTo(-r * 0.87f, r * 0.5f); path.close()
                c.drawPath(path, paint)
            }
            9 -> c.drawRect(-r * k, -r * 0.55f, r * k, r * 0.55f, paint)
            10 -> {
                paint.style = Paint.Style.STROKE; paint.strokeWidth = max(1f, r * 0.16f); paint.strokeCap = Paint.Cap.ROUND
                for (j in 0 until 3) {
                    val a = PIF * j / 3
                    c.drawLine(-cos(a) * r, -sin(a) * r, cos(a) * r, sin(a) * r, paint)
                }
                paint.style = Paint.Style.FILL
            }
            // smoke puff: soft lumps
            12 -> {
                val cc = col0 and 0x00FFFFFF
                for (j in 0 until 4) {
                    val a = TAU * j / 4f + 0.6f; val d = if (j == 0) 0f else r * 0.38f
                    val lx = cos(a) * d; val ly = sin(a) * d * 0.8f; val lr = r * (if (j == 0) 0.75f else 0.55f)
                    paint.shader = RadialGradient(lx, ly, lr, intArrayOf(col0, (cc or (0x88 shl 24)), cc), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
                    c.drawCircle(lx, ly, lr, paint)
                }
                paint.shader = null
            }
            // flame: a tongue pointing up, soft at its base
            13 -> {
                path.reset()
                path.moveTo(0f, -r * 1.3f)
                path.cubicTo(r * 0.25f, -r * 0.7f, r * 0.85f, -r * 0.1f, r * 0.7f, r * 0.45f)
                path.cubicTo(r * 0.55f, r * 0.95f, -r * 0.55f, r * 0.95f, -r * 0.7f, r * 0.45f)
                path.cubicTo(-r * 0.85f, -r * 0.1f, -r * 0.25f, -r * 0.7f, 0f, -r * 1.3f)
                path.close()
                c.drawPath(path, paint)
            }
            // rock: a lumpy stone
            14 -> {
                path.reset()
                for (j in 0 until ROCK.size) {
                    val a = TAU * j / ROCK.size; val rr = r * ROCK[j]
                    if (j == 0) path.moveTo(cos(a) * rr, sin(a) * rr) else path.lineTo(cos(a) * rr, sin(a) * rr)
                }
                path.close()
                c.drawPath(path, paint)
            }
            // shard: a thin broken splinter
            15 -> {
                path.reset()
                path.moveTo(-r, -r * 0.15f); path.lineTo(r * 0.2f, -r * 0.35f); path.lineTo(r, r * 0.05f); path.lineTo(-r * 0.3f, r * 0.3f)
                path.close()
                c.drawPath(path, paint)
            }
            // ember: a hot core with a glow
            16 -> {
                val cc = col0 and 0x00FFFFFF
                paint.shader = RadialGradient(0f, 0f, r, intArrayOf(col0, col0, cc or (0x55 shl 24), cc), floatArrayOf(0f, 0.22f, 0.45f, 1f), Shader.TileMode.CLAMP)
                c.drawCircle(0f, 0f, r, paint)
                paint.shader = null
            }
            else -> if (shape >= ParticleShapes.FIRST) ParticleShapes.draw(c, shape, r, paint) else c.drawCircle(0f, 0f, r, paint)
        }
    }
}

/** The rock particle's outline: radius per corner. */
private val ROCK = floatArrayOf(1f, 0.82f, 0.95f, 0.7f, 0.9f, 0.78f, 1f, 0.86f)
