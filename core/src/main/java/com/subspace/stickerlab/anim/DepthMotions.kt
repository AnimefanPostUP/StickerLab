package com.subspace.stickerlab.anim

import android.graphics.Matrix
import android.graphics.PointF
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.MotionBlend
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.MoreMotionSpecs
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The motions that move in depth. An element's ([MoreMotionSpecs.DEPTH_NAMES]) add to its depth for
 * the camera's field of view (+ = further away, − = nearer, as [com.subspace.stickerlab.data.Transform.depth])
 * and may fade it at the ends of its way; what they do besides (a swerve, a squash) is a matrix like
 * any motion's. The camera's ([MoreMotionSpecs.SCENE_NAMES]) move the depth of the whole scene. Every
 * one repeats a whole number of times per loop, so the loop stays seamless.
 */
object DepthMotions {
    /** What an element's depth motions do now. */
    class Out {
        /** Added to its depth. */
        var depth = 0f
        /** How much of it is seen (0..1). */
        var fade = 1f
        /** Passes behind and in front of others: its depth against what it circles; null = keeps its layer. */
        var pass: Float? = null
        /** The anchor it circles. */
        var around: com.subspace.stickerlab.data.AnchorRef? = null
        val still: Boolean get() = depth == 0f && fade == 1f && pass == null
    }

    /** What the camera's depth motions do to the scene now. */
    class Scene(
        /** Added to every element's depth (the camera's own way in depth). */
        val depth: Float,
        /** How far apart the layers are (1 = as set), and spacing added to the camera's. */
        val open: Float, val spacing: Float,
        /** The way the camera swings (shares of the frame). */
        val swayX: Float, val swayY: Float,
        private val waves: List<FloatArray>,
    ) {
        /** The layer wave's depth at place [order] (0 = the back, 1 = the front). */
        fun wave(order: Float): Float {
            var d = 0f
            for (w in waves) d += w[0] * sin(TAU * (w[1] - w[2] * order))
            return d
        }
    }

    private val NAMES = MoreMotionSpecs.DEPTH_NAMES + MoreMotionSpecs.SCENE_NAMES

    fun handles(name: String) = name in NAMES

    /** [mo] has a depth motion switched on (cheap: asked for every element of every frame). */
    fun any(mo: MotionSettings): Boolean = mo.on && mo.more.isNotEmpty() && mo.more.any { (k, f) -> f.on && k in NAMES }

    private fun smooth(x: Float): Float { val k = x.coerceIn(0f, 1f); return k * k * (3 - 2 * k) }

    /** A jitter of whole-numbered frequencies over a cycle. */
    private fun jit(t: Float, n: Int): Float = sin(TAU * n * t) * 0.6f + sin(TAU * (2 * n + 1) * t + 1.3f) * 0.4f

    private fun orbitAngle(fx: Fx, t: Float) = TAU * fx.speed * t

    /** One motion's depth and fade at its own time [t]. */
    private fun one(name: String, fx: Fx, t: Float): Pair<Float, Float> {
        val a = fx.amount; val e = fx.extra
        val n = abs(fx.speed).coerceAtLeast(1)
        val f = frac(t * n)
        return when (name) {
            "depthFloat" -> a * sin(TAU * n * t) to 1f
            "depthFly" -> {
                // comes in, stays, leaves; unseen at the seam
                val stay = 0.1f + 0.7f * e.coerceIn(0f, 1f)
                val way = (1f - stay) / 2f
                val far = 1f + 3f * a; val near = -(0.8f + 1.4f * a)
                val (from, to) = when (fx.v("way").roundToInt()) { 1 -> far to far; 2 -> near to far; 3 -> near to near; else -> far to near }
                when {
                    f < way -> { val u = f / way; val k = 1f - u; from * k * k * k to smooth(u / 0.4f) }
                    f < way + stay -> 0f to 1f
                    else -> { val u = (f - way - stay) / way; to * u * u * u to smooth((1f - u) / 0.4f) }
                }
            }
            "depthOrbit" -> -fx.v("deep", 0.6f) * cos(orbitAngle(fx, t)) to 1f
            "depthBounce" -> -a * 1.6f * 4f * f * (1f - f) to 1f
            "depthTunnel" -> {
                val far = 1f + 3f * a; val near = 0.8f + 1.2f * a
                far - (far + near) * f to smooth(f / 0.18f) * smooth((1f - f) / 0.12f)
            }
            "depthShake" -> {
                val gate = 1f - e * (0.5f + 0.5f * cos(TAU * t))
                a * 0.6f * gate * jit(t, n) to 1f
            }
            else -> 0f to 1f
        }
    }

    /** What the depth motions of [mo] do at loop time [t], added to [out] (their order and Overwrite as the other motions'). */
    fun add(mo: MotionSettings, t: Float, out: Out) {
        if (!any(mo)) return
        for (name in mo.components()) {
            if (!mo.isOn(name)) continue
            if (mo.blendOf(name) == MotionBlend.OVERWRITE) { out.depth = 0f; out.fade = 1f; out.pass = null; out.around = null }
            if (name !in MoreMotionSpecs.DEPTH_NAMES) continue
            val fx = mo.fx(name)
            val (d, fade) = one(name, fx, Motion.timeOf(fx, t))
            val w = fx.wMove * Motion.envelope(fx, t)
            out.depth += d * w
            out.fade *= fade
            if (name == "depthOrbit" && fx.v("pass", 1f) > 0.5f) {
                out.pass = d
                out.around = fx.anchor
            }
        }
    }

    /** What the camera's depth motions do to the scene at loop time [t]; null = nothing. */
    fun scene(camera: Element, t: Float): Scene? {
        val mo = camera.motion
        if (!camera.visible || !any(mo)) return null
        var depth = 0f; var open = 1f; var spacing = 0f; var sx = 0f; var sy = 0f
        val waves = ArrayList<FloatArray>()
        for (name in mo.components()) {
            if (!mo.isOn(name)) continue
            if (mo.blendOf(name) == MotionBlend.OVERWRITE) { depth = 0f; open = 1f; spacing = 0f; sx = 0f; sy = 0f; waves.clear() }
            if (!handles(name)) continue
            val fx = mo.fx(name)
            val tt = Motion.timeOf(fx, t)
            val w = fx.wMove * Motion.envelope(fx, t)
            val a = fx.amount; val e = fx.extra
            when (name) {
                // the camera going in and out: everything comes nearer or goes away
                in MoreMotionSpecs.CAMERA_DEPTH -> depth += one(name, fx, tt).first * w
                "layerWave" -> waves += floatArrayOf(a * 0.8f * w, fx.speed * tt, 0.25f + 1.75f * e)
                "layerUnfold" -> {
                    // flat, spread apart, held, flat again
                    val f = frac(tt * abs(fx.speed).coerceAtLeast(1))
                    val hold = 0.1f + 0.7f * e.coerceIn(0f, 1f); val way = (1f - hold) / 2f
                    val k = when { f < way -> smooth(f / way); f < way + hold -> 1f; else -> smooth((1f - f) / way) }
                    open *= k; spacing += a * 1.2f * w
                }
                "parallaxSway" -> {
                    val ph = TAU * fx.speed * tt
                    sx += a * 0.35f * w * sin(ph); sy += a * 0.35f * w * e * cos(ph)
                }
            }
        }
        return Scene(depth, open, spacing, sx, sy, waves)
    }

    /**
     * What depth motion [name] does besides the depth, added to [m]. [target] = the point Orbit in
     * depth circles (null: its own place). [flat]: there is no camera to show the depth (particles, a
     * Motions node): it is shown as size.
     */
    fun apply(name: String, fx: Fx, t: Float, s: Float, hh: Float, m: Matrix, target: PointF?, flat: Boolean, pv: (PointF) -> PointF) {
        val a = fx.amount; val e = fx.extra
        val n = abs(fx.speed).coerceAtLeast(1)
        val f = frac(t * n)
        if (flat && name in MoreMotionSpecs.DEPTH_NAMES) {
            val (d, fade) = one(name, fx, t)
            val k = (exp(-FLAT * d) * fade).coerceAtLeast(0.02f)
            val c = MatrixMath.map(m, 0f, 0f)
            m.postScale(k, k, c.x, c.y)
        }
        when (name) {
            "depthFloat" -> if (e > 0f) m.postTranslate(e * 0.08f * s * cos(TAU * n * t), 0f)
            "depthOrbit" -> {
                val th = orbitAngle(fx, t); val r = a * 0.45f * s
                val x = r * sin(th); val y = r * e * cos(th)
                val c = MatrixMath.map(m, 0f, 0f)
                if (target != null) m.postTranslate(target.x + x - c.x, target.y + y - c.y) else m.postTranslate(x, y)
            }
            "depthBounce" -> if (e > 0f) {
                // flattens as it lands
                val hit = (1f - minOf(f, 1f - f) / 0.12f).coerceAtLeast(0f).let { it * it }
                val p = pv(PointF(0f, hh))
                m.postScale(1f + e * 0.22f * hit, 1f - e * 0.28f * hit, p.x, p.y)
            }
            "depthTunnel" -> {
                val c = MatrixMath.map(m, 0f, 0f)
                val turns = fx.v("twist").roundToInt()
                if (turns != 0) m.postRotate(360f * turns * f, c.x, c.y)
                if (e > 0f) m.postTranslate(e * 0.12f * s * sin(TAU * f), e * 0.06f * s * sin(2f * TAU * f))
            }
        }
    }

    /** How much a depth changes the size where no camera shows it (the camera's field of view at a half). */
    private const val FLAT = 0.7f

    /** The camera's field of view when a depth motion switches it on. */
    const val FOV = 0.5f

    /**
     * [doc] with a camera that shows depth motion [name]: its field of view on, unless it is already.
     * Layers keep the look they had: their spacing starts at 0, except for the motions that are about it.
     */
    fun shownBy(doc: AnimDoc, name: String): AnimDoc {
        if (!handles(name)) return doc
        val cam = doc.camera
        if (cam.visible && cam.lensValue("fov") > 0f) return doc
        val spread = if (name == "parallaxSway") 0.5f else 0f
        return doc.updateElement(AnimDoc.CAMERA_ID) { it.copy(visible = true, lens = it.lens - com.subspace.stickerlab.data.LensSpecs.OFF + mapOf("fov" to FOV, "spread" to spread)) }
    }

    /** A document showing motion [name] on [moved] ([plain] = the same element without it), for the menus' previews; null = not a depth motion. */
    fun preview(name: String, moved: Element, plain: Element, base: AnimDoc = AnimDoc(version = 2)): AnimDoc? {
        if (!handles(name)) return null
        if (name !in MoreMotionSpecs.SCENE_NAMES) return shownBy(base.copy(elements = listOf(moved)), name)
        // the scene's: three layers behind each other
        val layers = List(3) { i ->
            plain.copy(id = "layer$i", transform = plain.transform.let { t -> t.copy(x = t.x + (i - 1) * 0.2f, y = t.y + (i - 1) * 0.12f, size = t.size * 0.8f) })
        }
        val cam = Element(id = AnimDoc.CAMERA_ID, name = "Camera", kind = ElementKind.CAMERA, motion = MotionSettings().added(name))
        return shownBy(base.copy(elements = layers, camera = cam), name)
    }
}
