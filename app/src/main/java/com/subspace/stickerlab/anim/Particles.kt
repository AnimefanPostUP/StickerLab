package com.subspace.stickerlab.anim

import android.graphics.Bitmap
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
import com.subspace.stickerlab.data.ModSpace
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Particle systems that loop: particle i is born at phase φᵢ and lives for [life] of a cycle; a
 * system runs a whole number of cycles per loop ("Repeats"), and every random value of a
 * particle depends only on (i, cycle mod repeats), so frame N equals frame 0 exactly.
 * Positions are in the system's local space (origin = emitter center, frame pixels). Direction
 * and gravity are measured in the system ("Local"), the frame ("Global": turned back by the
 * system's rotation at the particle's birth) or from an anchor ("Anchor"), see [ParticleSpecs.SPACES].
 */
class ParticleSystem(private val frame: Float) {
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
    ): List<P> {
        val s = frame
        val n = v(el, "count").roundToInt().coerceIn(0, 1000)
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
        val colorMode = v(el, "colorMode").roundToInt()
        // the randomizers: a value in each one's range, through its distribution curve
        val rnd = ParticleSpecs.RANDOMIZERS.associate { rz ->
            val (lo, hi) = rz.range(el)
            val curve = el.particleDist[rz.key]?.takeIf { it.size >= 2 }
                ?.let { pts -> com.subspace.stickerlab.data.Curves.spline(pts.map { com.subspace.stickerlab.data.Curves.Pt(it.x, it.y) }) }
            rz.key to { u: Float -> lo + (hi - lo) * (curve?.invoke(u) ?: u) }
        }
        val sizeR = rnd.getValue("sizeR"); val distR = rnd.getValue("distR"); val spinR = rnd.getValue("spinR")
        val angleR = rnd.getValue("angleR"); val hueR = rnd.getValue("hueR"); val mixR = rnd.getValue("mixR")
        val hueOn = ParticleSpecs.randomizer("hueR")!!.range(el).let { (l, h) -> l != 0f || h != 0f }
        val grad = gradient?.sortedBy { it.pos }
        val ca = el.particleColor("a"); val cb = el.particleColor("b")
        val out = ArrayList<P>(n)
        val dk = drag * 5f
        fun travel(a: Float) = if (dk < 0.01f) a else (1f - exp(-dk * a)) / (1f - exp(-dk))
        fun shape(x: Float): Float = when (falloff) {
            1 -> x * x * (3f - 2f * x)
            2 -> x * x * x
            3 -> sqrt(x)
            else -> x
        }
        for (i in 0 until n) {
            val phase = (i + hash01(i, seed, 1) * 0.999f) / n
            val u = cycles * t + phase
            val k = floor(u).toInt().mod(cycles)
            val age = frac(u)
            if (age > life) continue
            val a = age / life
            fun r(j: Int) = hash01(i * 7 + seed * 131, k, j)
            // birth position on the emitter
            var ex = 0f; var ey = 0f
            when (emitter) {
                1 -> ex = (r(2) - 0.5f) * ew
                2 -> { val ang = r(2) * TAU; val rr = sqrt(r(3)); ex = cos(ang) * rr * ew / 2; ey = sin(ang) * rr * eh / 2 }
                3 -> { ex = (r(2) - 0.5f) * ew; ey = (r(3) - 0.5f) * eh }
                4 -> { val ang = TAU * (i + r(2) * 0.2f) / n; ex = cos(ang) * ew / 2; ey = sin(ang) * eh / 2 }
                5 -> { ex = (r(2) - 0.5f) * s; ey = (r(3) - 0.5f) * s }
                else -> {}
            }
            val born = frac(t - age / cycles)
            // the frame's angles in the system: its rotation at the particle's birth turned back
            val back = if (dirSpace == ParticleSpecs.SPACE_GLOBAL || gSpace == ParticleSpecs.SPACE_GLOBAL) {
                Math.toRadians(-rotAt(born).toDouble()).toFloat()
            } else 0f
            // from the anchor to the birth point ("away"); a particle born on it: a random way
            val dax = ex - ax; val day = ey - ay
            val away = if (dax * dax + day * day > 1e-4f) atan2(day, dax) else r(13) * TAU
            var dir = Math.toRadians((dirDeg + (r(4) - 0.5f) * spread).toDouble()).toFloat()
            when (dirSpace) {
                ParticleSpecs.SPACE_GLOBAL -> dir += back
                // 0° of the anchor's angles = down = toward it: -90° (up) = straight away
                ParticleSpecs.SPACE_ANCHOR -> dir += away + PIF / 2f
            }
            var pgx = gx; var pgy = gy
            when (gSpace) {
                ParticleSpecs.SPACE_GLOBAL -> { val c = cos(back); val sn = sin(back); pgx = gx * c - gy * sn; pgy = gx * sn + gy * c }
                ParticleSpecs.SPACE_ANCHOR -> {
                    val ga = gDir.toFloat() + away + PIF / 2f
                    pgx = gravity * cos(ga); pgy = gravity * sin(ga)
                }
            }
            val d = dist * distR(r(5))
            fun pos(aa: Float): PointF {
                val tr = travel(aa)
                var x = ex + cos(dir) * d * tr + pgx * aa * aa
                var y = ey + sin(dir) * d * tr + pgy * aa * aa
                if (noise > 0f) {
                    x += noise * sin(TAU * (noiseF * aa + r(6))) * aa.coerceAtMost(0.3f) / 0.3f
                    y += noise * cos(TAU * (noiseF * 0.8f * aa + r(7))) * aa.coerceAtMost(0.3f) / 0.3f
                }
                return PointF(x, y)
            }
            val p = pos(a)
            val q = pos((a + 0.02f).coerceAtMost(1.02f))
            val vx = q.x - p.x; val vy = q.y - p.y
            val speedNow = sqrt(vx * vx + vy * vy) / (0.02f * s).coerceAtLeast(1e-3f)
            var rot = angleR(r(8)) + spin * spinR(r(9)) * 360f * age * cycles
            if (align) rot = Math.toDegrees(atan2(vy, vx).toDouble()).toFloat()
            val sz = size * sizeR(r(10)) * (s0 + (s1 - s0) * a)
            var al = opacity
            if (fadeIn > 0f) al *= shape((a / fadeIn).coerceIn(0f, 1f))
            if (fadeOut > 0f) al *= shape(((1f - a) / fadeOut).coerceIn(0f, 1f))
            var col = when (colorMode) {
                1 -> Patterns.lerpColor(ca, cb, a)
                2 -> Patterns.lerpColor(ca, cb, mixR(r(11)).coerceIn(0f, 1f))
                ParticleSpecs.COLOR_GRADIENT_LIFE -> if (grad != null) com.subspace.stickerlab.data.Gradients.colorAt(grad, a) else Patterns.lerpColor(ca, cb, a)
                ParticleSpecs.COLOR_GRADIENT_RANDOM -> mixR(r(11)).coerceIn(0f, 1f).let { u ->
                    if (grad != null) com.subspace.stickerlab.data.Gradients.colorAt(grad, u) else Patterns.lerpColor(ca, cb, u)
                }
                3 -> Color.HSVToColor(floatArrayOf(r(11) * 360f, 0.8f, 1f))
                4 -> Color.HSVToColor(floatArrayOf((a * 360f + r(11) * 40f) % 360f, 0.8f, 1f))
                else -> ca
            }
            if (hueOn) {
                val hsv = FloatArray(3); Color.colorToHSV(col, hsv)
                hsv[0] = ((hsv[0] + hueR(r(12))) % 360f + 360f) % 360f
                col = Color.HSVToColor(Color.alpha(col), hsv)
            }
            val st = if (stretchK > 0f) 1f + stretchK * 3f * speedNow.coerceAtMost(3f) else 1f
            if (sz <= 0.05f || al <= 0.003f) continue
            out += P(i, p.x, p.y, sz, rot, al, col, st, a, phase, i * 7 + seed * 131 + k, born = born)
        }
        return out
    }
}

/** Draws particle systems (shapes or a sticker as the sprite), with per-particle motion and effects. */
class ParticleDrawer(private val frame: Float) {
    private val sim = ParticleSystem(frame)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val path = Path()
    private val spriteRenderers = HashMap<Int, Pair<Bitmap, ModRenderer>>()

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
    ) {
        val behind0 = systemAt != null && el.particle("leaveBehind") > 0.5f
        val rot0 = MatrixMath.rotation(system)
        val ps = sim.simulate(el, t, { tb -> if (behind0) MatrixMath.rotation(systemAt!!(tb)) else rot0 }, anchor, gradient)
        if (ps.isEmpty()) return
        val shape = el.particle("shape").roundToInt()
        val softness = el.particle("softness")
        val blend = com.subspace.stickerlab.data.PARTICLE_BLENDS[com.subspace.stickerlab.data.particleBlendIndex(el)].second
        val wrap = el.particle("clipToFrame") > 0.5f
        val perMotion = el.motionSpace == ModSpace.PER_PARTICLE && el.motion.anyOn
        val perMods = el.mods.filter { it.on && it.space == ModSpace.PER_PARTICLE }
        val behind = systemAt != null && el.particle("leaveBehind") > 0.5f
        val sysScale0 = MatrixMath.scale(system)
        val sysRot0 = MatrixMath.rotation(system)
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
            if (perMotion) Motion.compute(el.motion, frac(t + p.phase), frame, r, r, pivots, local)
            if (perMods.isEmpty()) {
                c.save()
                c.translate(x, y)
                c.rotate(p.rotation + sysRot)
                if (perMotion) c.concat(local)
                drawShape(c, shape, r, p, softness, blend, sprite)
                c.restore()
            } else {
                // render the particle on its own, apply its effects, then place it
                val box = (ceil(r * 2.6f / 16f) * 16).toInt().coerceIn(16, 512)
                val (bmp, mr) = spriteRenderers.getOrPut(box) { Bitmap.createBitmap(box, box, Bitmap.Config.ARGB_8888) to ModRenderer(box, box) }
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
                    ModContext(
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

    private fun drawShape(c: Canvas, shape: Int, r: Float, p: ParticleSystem.P, softness: Float, blend: BlendMode?, sprite: Bitmap?) {
        paint.reset(); paint.isAntiAlias = true; paint.isFilterBitmap = true
        if (blend != null) paint.blendMode = blend
        paint.color = p.color
        paint.alpha = (Color.alpha(p.color) * p.alpha).roundToInt().coerceIn(0, 255)
        if (p.stretch != 1f) c.scale(p.stretch, 1f / sqrt(p.stretch))
        when (shape) {
            0 -> if (softness > 0.01f) {
                val col = p.color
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
            9 -> {
                // confetti: a flat piece turning in 3D (width follows its rotation)
                val k = abs(cos(Math.toRadians((p.rotation * 2.3f).toDouble()))).toFloat().coerceAtLeast(0.15f)
                c.drawRect(-r * k, -r * 0.55f, r * k, r * 0.55f, paint)
            }
            10 -> {
                paint.style = Paint.Style.STROKE; paint.strokeWidth = max(1f, r * 0.16f); paint.strokeCap = Paint.Cap.ROUND
                for (j in 0 until 3) {
                    val a = PIF * j / 3
                    c.drawLine(-cos(a) * r, -sin(a) * r, cos(a) * r, sin(a) * r, paint)
                }
                paint.style = Paint.Style.FILL
            }
            ParticleSpecs.SHAPE_STICKER -> if (sprite != null) {
                val k = 2f * r / max(sprite.width, sprite.height)
                val m = Matrix()
                m.setTranslate(-sprite.width / 2f, -sprite.height / 2f)
                m.postScale(k, k)
                // tint only through the alpha (keep the sticker's colors)
                paint.color = Color.WHITE
                paint.alpha = (255 * p.alpha).roundToInt().coerceIn(0, 255)
                c.drawBitmap(sprite, m, paint)
            } else c.drawCircle(0f, 0f, r, paint)
            else -> c.drawCircle(0f, 0f, r, paint)
        }
    }
}
