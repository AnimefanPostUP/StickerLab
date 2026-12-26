package com.subspace.stickerlab.anim

import android.graphics.Matrix
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ForceField
import com.subspace.stickerlab.data.ForceFields
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * The force fields that stand in the hierarchy ([ElementKind.FORCE_FIELD]): they act on every
 * particle system of the scene (or, [Element.fieldLocal], only on those beside them), each as
 * strongly as the system lets them ("fieldPull": 0 = not at all, negative = the other way round).
 */
object SceneFields {
    /** The shown field elements that reach system [el], whatever its own setting says. */
    fun reaching(doc: AnimDoc, el: Element): List<Element> = doc.elements.filter { f ->
        f.kind == ElementKind.FORCE_FIELD && f.forceFields.isNotEmpty() && doc.shown(f) &&
            (!f.fieldLocal || f.parentId.let { p -> p == null || doc.element(p) == null || doc.isInside(el.id, p) })
    }

    /** The field elements that move the particles of [el]. */
    fun acting(doc: AnimDoc, el: Element): List<Element> =
        if (el.kind != ElementKind.PARTICLES || el.particle("fieldPull") == 0f) emptyList() else reaching(doc, el)

    /**
     * The fields acting on system [el] now, for a particle whose place in the system is brought
     * into the frame by the given matrix, in that particle's own coordinates (like the system's own
     * fields). Null = none act on it.
     */
    fun of(ev: SceneEval, el: Element): ((Matrix) -> List<ForceField>)? {
        val from = acting(ev.doc, el).ifEmpty { return null }
        val s = ev.s
        val pull = el.particle("fieldPull")
        // where each one is in the frame: center, reach, strength and the way it blows
        val fields = ArrayList<ForceField>()
        for (e in from) {
            val w = ev.state(e.id)?.world ?: continue
            val k = MatrixMath.scale(w); val turn = MatrixMath.rotation(w)
            val strength = pull * ev.doc.opacityOf(e)
            for (f in e.forceFields) {
                if (!f.on || f.strength * strength == 0f) continue
                val c = MatrixMath.map(w, f.x * s, f.y * s)
                fields += f.copy(x = c.x / s, y = c.y / s, radius = f.radius * k, strength = f.strength * strength, angle = f.angle + turn)
            }
        }
        if (fields.isEmpty()) return null
        val made = java.util.IdentityHashMap<Matrix, List<ForceField>>()
        return { m -> made.getOrPut(m) { into(m, fields, s) } }
    }

    /** [fields] (in the frame) in the coordinates [m] brings into the frame. */
    private fun into(m: Matrix, fields: List<ForceField>, s: Float): List<ForceField> {
        val inv = MatrixMath.inverse(m)
        val k = MatrixMath.scale(m).coerceAtLeast(1e-3f)
        return fields.map { f ->
            val c = MatrixMath.map(inv, f.x * s, f.y * s)
            var angle = f.angle
            if (f.kind == ForceFields.WIND) {
                val a = Math.toRadians(f.angle.toDouble())
                val v = floatArrayOf(cos(a).toFloat(), sin(a).toFloat()).also { inv.mapVectors(it) }
                angle = Math.toDegrees(atan2(v[1], v[0]).toDouble()).toFloat()
            }
            f.copy(x = c.x / s, y = c.y / s, radius = f.radius / k, strength = f.strength / k, angle = angle)
        }
    }
}
