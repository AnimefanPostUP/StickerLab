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
}

/**
 * A global input variable (Inputs tab): one named value that drives every value bound to it (a
 * caption on several texts, one size for many stickers, one curve for many value curves…).
 * INT / FLOAT: [value] in [min]..[max] (the slider's range); TEXT: [text]; CURVE: [points] joined
 * by [shape], [repeats] times per loop (like [ValueDriver]'s own curve).
 */
@Serializable
data class InputVariable(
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
) {
    /** The number as it is written into bound values (whole for INT). */
    val number: Float get() = if (type == VarType.INT) Math.round(value).toFloat() else value

    /** CURVE: the curve (0..1) at loop time [t], shifted later by [offset]. */
    fun curve(t: Float, offset: Float = 0f): Float {
        val x = (t - offset) * repeats.coerceAtLeast(1)
        return ValueDriver.eval(points, shape, x - floor(x))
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

    fun of(doc: AnimDoc, id: String?): InputVariable? = if (id == null) null else doc.variables.firstOrNull { it.id == id }

    /** The variable the value at [path] is bound to (through its input field). */
    fun boundTo(doc: AnimDoc, path: String): InputVariable? = of(doc, doc.inputs.firstOrNull { it.path == path }?.variable)

    /** What uses variable [id]: bound values and value curves (property paths). */
    fun usages(doc: AnimDoc, id: String): List<String> =
        doc.inputs.filter { it.variable == id && Props.exists(doc, it.path) }.map { it.path } +
            doc.drivers.filter { it.variable == id && Props.exists(doc, it.path) }.map { it.path }

    /** A new variable's name: "<type> n", the first n not taken. */
    fun freeName(doc: AnimDoc, type: VarType): String {
        var n = 1
        while (doc.variables.any { it.name == "${type.label} $n" }) n++
        return "${type.label} $n"
    }

    /** Every variable's value written into the values bound to it. */
    fun apply(doc: AnimDoc): AnimDoc {
        if (doc.variables.isEmpty()) return doc
        var d = doc
        for (f in doc.inputs) {
            val v = of(doc, f.variable) ?: continue
            if (!Props.exists(d, f.path) || typeFor(d, f.path) != v.type) continue
            when (v.type) {
                VarType.TEXT -> if (Props.text(d, f.path) != v.text) d = Props.setText(d, f.path, v.text)
                VarType.INT, VarType.FLOAT -> if (Props.number(d, f.path) != v.number) d = Props.setNumber(d, f.path, v.number)
                VarType.CURVE -> Unit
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
        for (f in after.inputs) {
            val id = f.variable ?: continue
            val v = of(d, id) ?: continue
            if (of(before, id) != v) continue
            if (before.inputs.none { it.id == f.id && it.variable == id }) continue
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
                VarType.CURVE -> null
            } ?: continue
            d = d.copy(variables = d.variables.map { if (it.id == id) nv else it })
        }
        return apply(d)
    }

    /** Variable [id] removed: what was bound to it keeps its value; value curves keep its curve as their own. */
    fun remove(doc: AnimDoc, id: String): AnimDoc {
        val v = of(doc, id) ?: return doc
        return doc.copy(
            variables = doc.variables.filter { it.id != id },
            inputs = doc.inputs.map { if (it.variable == id) it.copy(variable = null) else it },
            drivers = doc.drivers.map {
                if (it.variable == id) it.copy(variable = null, points = v.points, shape = v.shape, repeats = v.repeats) else it
            },
        )
    }
}
