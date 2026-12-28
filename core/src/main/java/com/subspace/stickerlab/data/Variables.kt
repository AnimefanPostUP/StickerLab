package com.subspace.stickerlab.data

import kotlinx.serialization.Serializable
import kotlin.math.floor

/** What an input variable holds. */
@Serializable
enum class VarType(val label: String) {
    TEXT("Text"),
    INT("Int"),
    FLOAT("Float"),
    /** A curve over the loop: used by value curves (∿) instead of their own curve. */
    CURVE("Curve"),
    /** Color stops: used by Gradient effects and particle colors instead of their own. */
    GRADIENT("Gradient"),
}

/** A stop of a GRADIENT [GlobalVariable]: [color] (ARGB) at [pos] (0..1). */
@Serializable
data class GradientStop(val pos: Float, val color: Int)

/**
 * A global input variable (Inputs tab): one named value that drives every value bound to it (a
 * caption on several texts, one size for many images, one curve for many value curves…).
 * INT / FLOAT: [value] in [min]..[max] (the slider's range); TEXT: [text]; CURVE: [points] joined
 * by [shape], [repeats] times per loop (like [ValueDriver]'s own curve); GRADIENT: color [stops]
 * (Gradient effects bound by [Effect.gradientVar], particles by [Element.particleGradient]).
 */
@Serializable
data class GlobalVariable(
    val id: String = Ids.new("var"),
    val name: String,
    val type: VarType,
    val text: String = "",
    val value: Float = 0f,
    val min: Float = 0f,
    val max: Float = 1f,
    val points: List<CurvePoint> = ValueDriver.DEFAULT_POINTS,
    val shape: CurveShape = CurveShape.SMOOTH,
    val repeats: Int = 1,
    /** CURVE: the end runs back into the start ([ValueDriver.loop]). */
    val loop: Boolean = true,
    val stops: List<GradientStop> = DEFAULT_STOPS,
    /** INT / FLOAT: its slider slides freely, by a share of the value at the drag's start, past [min] and [max] too. */
    val free: Boolean = false,
    /** INT / FLOAT: it only takes multiples of [step], and so do the values bound to it. */
    val snap: Boolean = false,
    val step: Float = 0.1f,
) {
    /** GRADIENT: the stops as the renderer uses them (at least two). */
    val gradient: List<Gradients.Stop>
        get() = stops.take(Gradients.MAX_STOPS).map { Gradients.Stop(it.pos.coerceIn(0f, 1f), it.color) }
            .let { if (it.size >= 2) it else Gradients.even(DEFAULT_STOPS.map { s -> s.color }) }

    companion object {
        val DEFAULT_STOPS = listOf(GradientStop(0f, 0xFFFF3D7F.toInt()), GradientStop(0.5f, 0xFFFFC23D.toInt()), GradientStop(1f, 0xFF3DD9FF.toInt()))
        fun stopsOf(s: List<Gradients.Stop>) = s.map { GradientStop(it.pos, it.color) }
    }

    /** The number as it is written into bound values (whole for INT). */
    val number: Float get() = fit(value)

    /** [x] as this variable takes it: whole for INT, the next multiple of [step] with [snap] (the last one inside its range, for an [x] in it). */
    fun fit(x: Float): Float {
        val whole = if (type == VarType.INT) Math.round(x).toFloat() else x
        val st = if (type == VarType.INT) Math.round(step).toFloat() else step
        if (!snap || st <= 0f) return whole
        // in decimals: 3 × 0.1 is 0.3
        val d = java.math.BigDecimal(st.toString())
        fun at(k: Long) = d.multiply(java.math.BigDecimal(k)).toFloat()
        val lo = minOf(min, max); val hi = maxOf(min, max)
        val k = Math.round(x.toDouble() / d.toDouble())
        val v = at(k)
        if (x !in lo..hi || v in lo..hi) return v
        return at(if (v > hi) k - 1 else k + 1).let { if (it in lo..hi) it else v }
    }

    /** CURVE: the curve (0..1) at loop time [t], shifted later by [offset]. */
    fun curve(t: Float, offset: Float = 0f): Float {
        val x = (t - offset) * repeats.coerceAtLeast(1)
        return ValueDriver.eval(points, shape, x - floor(x), loop)
    }
}

object Variables {
    /** The variable type the value at [path] can be bound to; null = none (colors, pictures…). */
    fun typeFor(doc: AnimDoc, path: String): VarType? = when (Props.type(path)) {
        Props.Type.TEXT -> VarType.TEXT
        Props.Type.NUMBER -> {
            val s = Props.spec(doc, path)
            if (s != null && s.kind != ParamKind.FLOAT) VarType.INT else VarType.FLOAT
        }
        else -> null
    }

    fun of(doc: AnimDoc, id: String?): GlobalVariable? = if (id == null) null else doc.variables.firstOrNull { it.id == id }

    /** The variable the value at [path] is bound to (through its global value). */
    fun boundTo(doc: AnimDoc, path: String): GlobalVariable? = of(doc, doc.globals.firstOrNull { it.path == path }?.variable)

    /** What uses variable [id]: bound values, value curves, Gradient effects and particle systems (property paths). */
    fun usages(doc: AnimDoc, id: String): List<String> =
        doc.globals.filter { it.variable == id && Props.exists(doc, it.path) }.map { it.path } +
            doc.drivers.filter { it.variable == id && Props.exists(doc, it.path) }.map { it.path } +
            allElements(doc).flatMap { el -> deep(el.mods).filter { it.gradientVar == id }.map { Props.mod(el.id, it.id) } } +
            allElements(doc).filter { it.particleGradient == id || it.trailGradient == id }.map { Props.particlesAll(it.id) }

    /** Every element with the camera (it has effects too). */
    private fun allElements(doc: AnimDoc) = doc.elements + doc.camera

    /** [mods] and the effects inside their Effects nodes. */
    private fun deep(mods: List<Effect>): List<Effect> =
        mods.flatMap { m -> listOf(m) + deep(m.graph?.nodes?.flatMap { it.mods }.orEmpty()) }

    /** The gradient of [id] (a GRADIENT variable), null = none / another type. */
    fun gradient(doc: AnimDoc, id: String?): List<Gradients.Stop>? = of(doc, id)?.takeIf { it.type == VarType.GRADIENT }?.gradient

    /** [doc] with every Gradient effect bound to a gradient variable holding its stops. */
    private fun applyGradients(doc: AnimDoc): AnimDoc {
        var d = doc
        for (el in allElements(doc)) {
            for (m in deep(el.mods)) {
                val g = gradient(doc, m.gradientVar) ?: continue
                if (Gradients.stops(m) != g) d = d.updateElement(el.id) { e -> e.updateMod(m.id) { Gradients.withStops(it, g) } }
            }
        }
        return d
    }

    /** A new variable's name: "<type> n", the first n not taken. */
    fun freeName(doc: AnimDoc, type: VarType): String {
        var n = 1
        while (doc.variables.any { it.name == "${type.label} $n" }) n++
        return "${type.label} $n"
    }

    /** Every variable's value written into the values bound to it. */
    fun apply(doc: AnimDoc): AnimDoc {
        if (doc.variables.isEmpty()) return doc
        var d = applyGradients(doc)
        for (f in doc.globals) {
            val v = of(doc, f.variable) ?: continue
            if (!Props.exists(d, f.path) || typeFor(d, f.path) != v.type) continue
            when (v.type) {
                VarType.TEXT -> if (Props.text(d, f.path) != v.text) d = Props.setText(d, f.path, v.text)
                VarType.INT, VarType.FLOAT -> if (Props.number(d, f.path) != v.number) d = Props.setNumber(d, f.path, v.number)
                VarType.CURVE, VarType.GRADIENT -> Unit
            }
        }
        return d
    }

    /**
     * After an edit from [before] to [after]: a bound value changed directly (its slider or text
     * in another tab) changes its variable, so every value bound to it follows. A variable that
     * was itself edited (or just bound) wins. Then the variables are written out.
     */
    fun sync(before: AnimDoc, after: AnimDoc): AnimDoc {
        if (after.variables.isEmpty()) return after
        var d = after
        for (f in after.globals) {
            val id = f.variable ?: continue
            val v = of(d, id) ?: continue
            if (of(before, id) != v) continue
            if (before.globals.none { it.id == f.id && it.variable == id }) continue
            if (!Props.exists(before, f.path) || !Props.exists(after, f.path)) continue
            val nv = when (v.type) {
                VarType.TEXT -> {
                    val a = Props.text(after, f.path)
                    if (a != null && a != Props.text(before, f.path)) v.copy(text = a) else null
                }
                VarType.INT, VarType.FLOAT -> {
                    val a = Props.number(after, f.path)
                    if (a != null && a != Props.number(before, f.path)) v.copy(value = a) else null
                }
                VarType.CURVE, VarType.GRADIENT -> null
            } ?: continue
            d = d.copy(variables = d.variables.map { if (it.id == id) nv else it })
        }
        // a bound Gradient effect's stops edited directly: its variable takes them
        for (el in allElements(after)) for (m in deep(el.mods)) {
            val id = m.gradientVar ?: continue
            val v = of(d, id)?.takeIf { it.type == VarType.GRADIENT } ?: continue
            if (of(before, id) != v) continue
            val old = before.element(el.id)?.mod(m.id) ?: continue
            if (old.gradientVar != id) continue
            val now = Gradients.stops(m)
            if (now == Gradients.stops(old) || now == v.gradient) continue
            d = d.copy(variables = d.variables.map { if (it.id == id) v.copy(stops = GlobalVariable.stopsOf(now)) else it })
        }
        return apply(d)
    }

    /** Variable [id] removed: what was bound to it keeps its value; value curves keep its curve, Gradient effects their stops. */
    fun remove(doc: AnimDoc, id: String): AnimDoc {
        val v = of(doc, id) ?: return doc
        var d0 = doc
        for (el in allElements(doc)) {
            val bound = deep(el.mods).filter { it.gradientVar == id }
            if (bound.isEmpty() && el.particleGradient != id && el.trailGradient != id) continue
            d0 = d0.updateElement(el.id) { e ->
                bound.fold(e) { acc, m -> acc.updateMod(m.id) { it.copy(gradientVar = null) } }
                    .copy(
                        particleGradient = if (e.particleGradient == id) "" else e.particleGradient,
                        trailGradient = if (e.trailGradient == id) "" else e.trailGradient,
                    )
            }
        }
        val doc = d0
        return doc.copy(
            variables = doc.variables.filter { it.id != id },
            globals = doc.globals.map { if (it.variable == id) it.copy(variable = null) else it },
            drivers = doc.drivers.map {
                if (it.variable == id) it.copy(variable = null, points = v.points, shape = v.shape, repeats = v.repeats, loop = v.loop) else it
            },
        )
    }
}
