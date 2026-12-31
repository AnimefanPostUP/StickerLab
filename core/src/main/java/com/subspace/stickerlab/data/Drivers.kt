package com.subspace.stickerlab.data

import kotlinx.serialization.Serializable
import kotlin.math.floor

/** How a curve drives its value. */
@Serializable
enum class DriveMode(val label: String) {
    /** The value set with the slider × the curve (× [ValueDriver.gain]). */
    MULTIPLY("Multiply"),
    /** The curve is the value: bottom = the slider's minimum, top = its maximum ([Drivers.ends]). */
    INPUT("Input"),
    /** A random value between [ValueDriver.lo] and [ValueDriver.hi], a new one [ValueDriver.values] times per loop. */
    RANDOM("Random"),
}

/** How the joints of a value curve are joined. */
@Serializable
enum class CurveShape(val label: String, /** [CurveShapes.FALLOFFS] */ val falloff: Int) {
    SMOOTH("Smooth", CurveShapes.SMOOTH),
    LINEAR("Linear", CurveShapes.LINEAR),
    STEPS("Steps", CurveShapes.CONSTANT),
    EASE_IN("Ease in", 2),
    EASE_OUT("Ease out", 3),
    EASE_IN_OUT("Ease in-out", 4),
    ROOT("Root", 5),
    SPHERE("Sphere", 6),
    SHARP("Sharp", 7),
}

/**
 * A number (property [path], see [Props]) driven over the loop by a curve: [points] are joints
 * (x = time in the loop, y = 0..1), joined by [shape]; the curve wraps around (the end runs into
 * the start), so the loop stays seamless. It plays [repeats] times per loop. [MULTIPLY]: value ×
 * curve × [gain]; [INPUT]: the curve across the value's range.
 */
@Serializable
data class ValueDriver(
    val id: String = Ids.new("dr"),
    val path: String,
    val on: Boolean = true,
    val mode: DriveMode = DriveMode.MULTIPLY,
    val points: List<CurvePoint> = DEFAULT_POINTS,
    val shape: CurveShape = CurveShape.SMOOTH,
    val repeats: Int = 1,
    /** The end runs back into the start; off: the value holds before the first joint and after the last. */
    val loop: Boolean = true,
    val gain: Float = 1f,
    /** The curve shifted later in the loop by this share of it (0..1). */
    val offset: Float = 0f,
    /** A global CURVE [GlobalVariable] used instead of [points] / [shape] / [repeats] (null = its own curve). */
    val variable: String? = null,
    /** [DriveMode.RANDOM]: the range (in the value's own numbers), how many values per loop, and which ones. */
    val lo: Float = 0f,
    val hi: Float = 1f,
    val values: Int = 8,
    val seed: Int = 1,
    /** Where the lowest and the highest random value are over the loop (0 = at [lo], 1 = at [hi]); empty = they stay at [lo] and [hi]. */
    val low: List<CurvePoint> = emptyList(),
    val high: List<CurvePoint> = emptyList(),
    /** Which values of the range come more often, as the particles' ([ParticleSpecs.DISTRIBUTIONS]); empty = all alike. */
    val dist: List<CurvePoint> = emptyList(),
) {
    /** The lowest random value there can be at loop time [t]. */
    fun lowAt(t: Float): Float = if (low.isEmpty()) lo else lo + (hi - lo) * eval(low, CurveShape.SMOOTH, frac(t))

    /** The highest. */
    fun highAt(t: Float): Float = if (high.isEmpty()) hi else lo + (hi - lo) * eval(high, CurveShape.SMOOTH, frac(t))

    /** The random value (between [lowAt] and [highAt]) at loop time [t]; the last one of the loop runs into the first. */
    fun random(t: Float): Float { val a = lowAt(t); return a + (highAt(t) - a) * eval(randomPoints(), shape, frac(t - offset)) }

    private fun randomPoints(): List<CurvePoint> {
        val n = values.coerceIn(2, 64)
        val spread = if (dist.size < 2) null else Curves.spline(dist.map { Curves.Pt(it.x, it.y) })
        return List(n) { i ->
            var h = i * 374761393 + seed * 668265263
            h = (h xor (h ushr 13)) * 1274126177
            h = h xor (h ushr 16)
            val y = (h and 0xFFFFFF) / 16777215f
            CurvePoint(i / n.toFloat(), if (spread == null) y else spread(y).coerceIn(0f, 1f))
        }
    }


    /** The curve (0..1) at loop time [t]. */
    fun curve(t: Float): Float = eval(points, shape, frac((t - offset) * repeats.coerceAtLeast(1)), loop)

    /** This driver with the curve of its global variable (if it uses one that still exists). */
    fun resolved(doc: AnimDoc): ValueDriver {
        val v = Variables.of(doc, variable)?.takeIf { it.type == VarType.CURVE } ?: return this
        return copy(points = v.points, shape = v.shape, repeats = v.repeats, loop = v.loop)
    }

    companion object {
        /** Up and down once: 0 → 1 → 0. */
        val DEFAULT_POINTS = listOf(CurvePoint(0f, 0f), CurvePoint(0.5f, 1f))

        val PRESETS: List<Pair<String, List<CurvePoint>>> = listOf(
            "Up & down" to DEFAULT_POINTS,
            "Ramp up" to listOf(CurvePoint(0f, 0f), CurvePoint(0.97f, 1f)),
            "Ramp down" to listOf(CurvePoint(0f, 1f), CurvePoint(0.97f, 0f)),
            "Pulse" to listOf(CurvePoint(0f, 0f), CurvePoint(0.1f, 1f), CurvePoint(0.35f, 0f)),
            "On / off" to listOf(CurvePoint(0f, 1f), CurvePoint(0.49f, 1f), CurvePoint(0.5f, 0f), CurvePoint(0.99f, 0f)),
            "Fade in, hold" to listOf(CurvePoint(0f, 0f), CurvePoint(0.3f, 1f), CurvePoint(0.85f, 1f)),
        )

        private fun frac(x: Float) = x - floor(x)

        /** The curve through [pts] at [u] (0..1), wrapping around when [loop]. */
        fun eval(pts: List<CurvePoint>, shape: CurveShape, u: Float, loop: Boolean = true): Float {
            if (pts.isEmpty()) return 1f
            val p = pts.sortedBy { it.x }
            if (p.size == 1) return p[0].y.coerceIn(0f, 1f)
            val n = p.size
            // the segment u lies in: from joint i to joint i + 1 (the last one wraps to the first)
            val before = u < p[0].x
            if (!loop && (before || u >= p[n - 1].x)) return (if (before) p[0] else p[n - 1]).y.coerceIn(0f, 1f)
            var i = n - 1
            if (!before) for (k in 0 until n) if (p[k].x <= u) i = k
            val x0 = if (before) p[n - 1].x - 1f else p[i].x
            val x1 = if (i + 1 < n) p[i + 1].x else p[0].x + (if (before) 0f else 1f)
            val y0 = p[i].y; val y1 = p[(i + 1) % n].y
            if (shape == CurveShape.STEPS && p[i].fall < 0 || p[i].type == CurveShapes.STEP) return y0.coerceIn(0f, 1f)
            val span = (x1 - x0).takeIf { it > 1e-5f } ?: return y1
            val s = ((u - x0) / span).coerceIn(0f, 1f)
            val fall = if (p[i].fall >= 0) p[i].fall else shape.falloff
            if (fall == CurveShapes.CONSTANT) return y0.coerceIn(0f, 1f)
            if (fall != CurveShapes.SMOOTH) return (y0 + (y1 - y0) * CurveShapes.ease(fall, s)).coerceIn(0f, 1f)
            // Catmull-Rom through the neighbors (wrapping, or the ends themselves), kept inside 0..1
            val ym = if (!loop && i == 0) y0 else p[(i - 1 + n) % n].y
            val y2 = if (!loop && i + 2 >= n) y1 else p[(i + 2) % n].y
            fun slope(k: Int, auto: Float) = when (p[k].type) { CurveShapes.CORNER -> y1 - y0; CurveShapes.FLAT -> 0f; else -> auto }
            val m0 = slope(i, (y1 - ym) / 2f); val m1 = slope((i + 1) % n, (y2 - y0) / 2f)
            val s2 = s * s; val s3 = s2 * s
            val v = (2 * s3 - 3 * s2 + 1) * y0 + (s3 - 2 * s2 + s) * m0 + (-2 * s3 + 3 * s2) * y1 + (s3 - s2) * m1
            return v.coerceIn(0f, 1f)
        }
    }
}

/** Some value is set by a curve or random values (one that is switched off sets nothing). */
val AnimDoc.moves: Boolean get() = drivers.any { it.on }

object Drivers {
    /** The particle system and setting of [path], if every particle can have its own random value of it. */
    fun perParticle(doc: AnimDoc, path: String): Pair<Element, String>? {
        val p = path.split('/')
        val key = p.getOrNull(3)?.takeIf { p.size == 4 && p[2] == "p" && it in ParticleSpecs.RANDOM_FIELDS } ?: return null
        return doc.element(Props.elementOf(path))?.let { it to key }
    }

    /** The curve of the value at [path] (it may be switched off). */
    fun curve(doc: AnimDoc, path: String): ValueDriver? = doc.drivers.firstOrNull { it.path == path && it.mode != DriveMode.RANDOM }

    /** Its random values over the loop. */
    fun random(doc: AnimDoc, path: String): ValueDriver? = doc.drivers.firstOrNull { it.path == path && it.mode == DriveMode.RANDOM }

    /** Random values set it: over the loop, or for every particle its own. */
    fun randomOn(doc: AnimDoc, path: String): Boolean =
        random(doc, path)?.on == true || perParticle(doc, path)?.let { (el, key) -> ParticleSpecs.randomField(el, key) != null } == true

    fun curveOn(doc: AnimDoc, path: String): Boolean = curve(doc, path)?.on == true

    /** [doc] with the random values ([random]) or the curve of the value at [path] switched on or off; what is off keeps its settings. */
    fun switched(doc: AnimDoc, path: String, random: Boolean, on: Boolean): AnimDoc {
        if (on == if (random) randomOn(doc, path) else curveOn(doc, path)) return doc
        // (of a particle setting it is a range of the particles themselves)
        if (random) perParticle(doc, path)?.let { (el, key) ->
            val d = if (ParticleSpecs.randomField(el, key) != null || on) doc.updateElement(el.id) { ParticleSpecs.setRandom(it, key, on) } else doc
            return d.copy(drivers = d.drivers.filter { it.path != path || it.mode != DriveMode.RANDOM })
        }
        val old = if (random) random(doc, path) else curve(doc, path)
        return if (old != null) doc.copy(drivers = doc.drivers.map { if (it === old) it.copy(on = on) else it })
        else doc.copy(drivers = doc.drivers + if (random) randomAround(doc, path) else ValueDriver(path = path))
    }

    /** Random around what the value at [path] is now. */
    fun randomAround(doc: AnimDoc, path: String): ValueDriver {
        val v = Props.number(doc, path) ?: 0f
        val spec = Props.spec(doc, path)
        val by = if (spec != null) (spec.max - spec.min) * 0.15f else maxOf(0.1f, kotlin.math.abs(v) * 0.25f)
        val lo = (v - by).coerceAtLeast(minOf(v, spec?.min ?: -Float.MAX_VALUE)); val hi = (v + by).coerceAtMost(maxOf(v, spec?.max ?: Float.MAX_VALUE))
        return ValueDriver(path = path, mode = DriveMode.RANDOM, lo = lo, hi = hi)
    }

    /**
     * Values that can have a curve: numbers, except whole "speed" counts (repeats per loop: a
     * value between two would break the loop).
     */
    fun drivable(doc: AnimDoc, path: String): Boolean {
        if (Props.type(path) != Props.Type.NUMBER) return false
        val spec = Props.spec(doc, path) ?: return true
        return !(spec.kind == ParamKind.INT && spec.key == "speed") && spec.kind != ParamKind.BOOL && spec.kind != ParamKind.CHOICE
    }

    /**
     * [doc] at loop time [t]: every driven value set from its curve (the slider values are the
     * base) or its random values; with both, a multiplying curve scales the random values and an [DriveMode.INPUT] one is
     * the middle they lie around. Then the links run again so values linked to a driven one follow it. The result has
     * no drivers left (applying it again changes nothing).
     */
    fun apply(doc: AnimDoc, t: Float): AnimDoc {
        if (!doc.moves) return doc
        // the same moment of the same document is asked for again and again (each render thread, the
        // blur and trail copies of every frame): one result, so what is kept per document instance
        // (layer keys, evaluations) is reused
        if (!keep) return withBirths(doc, driven(doc, t))
        val k = t.toRawBits()
        synchronized(kept) {
            if (keptOf?.get() !== doc) { kept.clear(); keptOf = java.lang.ref.WeakReference(doc) }
            kept[k]?.let { return it }
        }
        val out = withBirths(doc, driven(doc, t))
        synchronized(kept) {
            if (keptOf?.get() !== doc) return out
            return kept.getOrPut(k) { out }
        }
    }

    /** Keep them ([kept]). Debug switch for A/B runs. */
    @Volatile var keep = true

    /** The moments of the document asked for last ([keptOf]), the most recent [MAX_KEPT] of them. */
    private val kept = object : LinkedHashMap<Int, AnimDoc>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, AnimDoc>?) = size > MAX_KEPT
    }
    private var keptOf: java.lang.ref.WeakReference<AnimDoc>? = null
    private const val MAX_KEPT = 256

    /** What counts at a particle's birth, over the loop, for the systems it changes in ([ParticleSpecs.BIRTH_KEYS]), for the document asked for last. */
    private var births: Pair<java.lang.ref.WeakReference<AnimDoc>, Map<String, Map<String, Float>>>? = null

    /**
     * [now] = [doc] at a moment, its particle systems told how their count and lifetime run over the whole loop: a curve on them
     * says how many are born and how long those live; the ones that fly already live on as they were born.
     */
    private fun withBirths(doc: AnimDoc, now: AnimDoc): AnimDoc {
        fun atBirth(path: String) = path.substringAfterLast("/p/", "") in ParticleSpecs.BIRTH_KEYS
        if (doc.drivers.none { it.on && atBirth(it.path) } && doc.links.none { it.enabled && atBirth(it.target) }) return now
        val all = synchronized(this) { births?.takeIf { it.first.get() === doc }?.second } ?: run {
            val n = ParticleSpecs.BIRTH_STEPS
            val runs = HashMap<Pair<String, String>, FloatArray>()
            for (k in 0 until n) for (el in driven(doc, k / n.toFloat()).elements) if (el.kind == ElementKind.PARTICLES) for (key in ParticleSpecs.BIRTH_KEYS) {
                val v = if (key == "count" || key == "life") el.particle(key) else el.particles[key] ?: continue
                runs.getOrPut(el.id to key) { FloatArray(n) }[k] = v
            }
            val out = HashMap<String, Map<String, Float>>()
            for ((of, r) in runs) if (r.any { it != r[0] }) out[of.first] = out[of.first].orEmpty() + r.indices.associate { ParticleSpecs.birthKey(of.second, it) to r[it] }
            out
                .also { synchronized(this) { births = java.lang.ref.WeakReference(doc) to it } }
        }
        if (all.isEmpty()) return now
        return now.copy(elements = now.elements.map { el -> all[el.id]?.let { el.copy(particles = el.particles + it) } ?: el })
    }

    /** What a curve that is the value ([DriveMode.INPUT]) runs from and to: the range set for it, else its usual one. */
    fun ends(doc: AnimDoc, path: String, spec: ParamSpec? = Props.spec(doc, path)): Pair<Float, Float> =
        doc.ranges.lastOrNull { it.path == path && it.curve }?.let { minOf(it.min, it.max) to maxOf(it.min, it.max) } ?: if (spec != null) spec.min to spec.max else 0f to 1f

    /** The number a driven value has at a moment, and if that is the slider's own times a curve ([times]) or something in its place. */
    class Output(val value: Float, val times: Boolean)

    /** What the curve and the random values of the value at [path] make of it at loop time [t]; null = nothing drives it (or each particle has its own). */
    fun output(doc: AnimDoc, path: String, t: Float): Output? {
        val curve = curve(doc, path)?.takeIf { it.on }; val random = random(doc, path)?.takeIf { it.on }
        if (curve == null && random == null) return null
        if (perParticle(doc, path)?.let { (el, key) -> ParticleSpecs.randomField(el, key) } != null) return null
        val base = Props.number(doc, path) ?: return null
        val spec = Props.spec(doc, path); val c = curve?.resolved(doc)?.curve(t) ?: 1f
        val input = ends(doc, path, spec).let { (a, b) -> a + c * (b - a) }
        return Output(doc.wholeAt(path, value(base, spec, curve, random, c, input, t)), random == null && curve?.mode == DriveMode.MULTIPLY)
    }

    /** The driven value: [base] × [curve] (at [c]), [input] in its place, or [random] values with either. */
    private fun value(base: Float, spec: ParamSpec?, curve: ValueDriver?, random: ValueDriver?, c: Float, input: Float, t: Float): Float {
        val times = curve == null || curve.mode == DriveMode.MULTIPLY; val by = c * (curve?.gain ?: 1f)
        return when {
            random == null -> if (times) base * by else input
            times -> random.random(t) * by
            else -> (input + random.random(t) - (random.lo + random.hi) / 2f).let { x -> if (spec != null) x.coerceIn(minOf(minOf(spec.min, input), random.lo, random.hi), maxOf(maxOf(spec.max, input), random.lo, random.hi)) else x }
        }
    }

    private fun driven(doc: AnimDoc, t: Float): AnimDoc {
        var d = doc.copy(drivers = emptyList())
        var any = false
        val done = HashSet<String>()
        for (dr in doc.drivers) {
            if (!dr.on || !Props.exists(doc, dr.path)) continue
            val path = dr.path
            val base = Props.number(doc, path) ?: continue
            if (!done.add(path)) continue
            val spec = Props.spec(doc, path)
            val random = doc.drivers.firstOrNull { it.on && it.path == path && it.mode == DriveMode.RANDOM }
            val curve = doc.drivers.firstOrNull { it.on && it.path == path && it.mode != DriveMode.RANDOM }
            val c = curve?.resolved(doc)?.curve(t) ?: 1f
            val times = curve == null || curve.mode == DriveMode.MULTIPLY
            val by = c * (curve?.gain ?: 1f)
            val input = ends(doc, path, spec).let { (a, b) -> a + c * (b - a) }
            // every particle has its own random value: the curve moves the range they come from
            val own = if (curve == null) null else perParticle(doc, path)?.let { (el, key) -> ParticleSpecs.randomField(el, key)?.let { el to it } }
            if (own != null) {
                val (el, rz) = own
                val (a, b) = rz.range(el)
                fun at(x: Float) = (if (times) x * by else input + x - (a + b) / 2f).coerceIn(rz.min, rz.max)
                d = d.updateElement(el.id) { it.copy(particles = it.particles + (rz.loKey to at(a)) + (rz.hiKey to at(b))) }
                any = true
                continue
            }
            d = Props.setNumber(d, path, doc.wholeAt(path, value(base, spec, curve, random, c, input, t)))
            any = true
        }
        if (any && (d.links.isNotEmpty() || d.elements.any { it.linkedTo != null })) d = Links.apply(d)
        return d
    }
}

/**
 * The parts of a value's settings that also show in the menus, right under its slider there ([AnimDoc.menuParts]): those of the value
 * itself, and of its random values and its curve while they are on.
 */
object MenuParts {
    const val SLIDER = "slider"; const val RANGE = "range"; const val SNAP = "snap"
    const val ENDS = "random.ends"; const val LINES = "random.lines"; const val SPREAD = "random.spread"; const val PACE = "random.pace"
    const val MODE = "curve.mode"; const val LINE = "curve.line"; const val TIMES = "curve.times"

    val VALUE = listOf(SLIDER, RANGE, SNAP)
    val RANDOM = listOf(ENDS, LINES, SPREAD, PACE)
    val CURVE = listOf(MODE, LINE, TIMES)
    private val USUAL = listOf(SLIDER)

    /** Those of the value at [path]; not set: only its slider. */
    fun of(doc: AnimDoc, path: String): List<String> = doc.menuParts[path] ?: USUAL

    /** [doc] with [parts] of [path] shown there, or no more. */
    fun set(doc: AnimDoc, path: String, parts: List<String>, on: Boolean): AnimDoc {
        val now = of(doc, path)
        val next = if (on) now + (parts - now.toSet()) else now - parts.toSet()
        return doc.copy(menuParts = if (next == USUAL) doc.menuParts - path else doc.menuParts + (path to next))
    }
}
