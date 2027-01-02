package com.subspace.stickerlab.anim

import android.graphics.Matrix
import com.subspace.stickerlab.data.Affects
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ForceField
import com.subspace.stickerlab.data.ForceFields
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * The force fields that stand in the hierarchy ([ElementKind.FORCE_FIELD]): they act on every
 * particle system and / or bone system of the scene ([Element.affects]; or, [Element.fieldLocal], only on
 * those beside them), each as strongly as that one lets them ("fieldPull": 0 = not at all, negative = the
 * other way round). The Colliders ([ElementKind.COLLIDER]) reach them the same way.
 */
object SceneFields {
    private fun bones(el: Element) = if (el.boneSystem.bones.isEmpty()) null else el.mods.firstOrNull { it.on && it.type == EffectType.BEND }

    /** The shown field elements that reach system [el] (or its bones), whatever its own setting says. */
    fun reaching(doc: AnimDoc, el: Element): List<Element> = offered(doc, el).filter { from(doc, el).let { f -> f == null || doc.isInside(it.id, f.id) } }

    /** The same, wherever they are: what [Element.fieldsFrom] picks from. */
    fun offered(doc: AnimDoc, el: Element): List<Element> = reaching(doc, el, ElementKind.FORCE_FIELD).filter { it.forceFields.isNotEmpty() }

    /** The element only whose fields act on [el]; null = all do. */
    fun from(doc: AnimDoc, el: Element): Element? = if (el.fieldsFrom.isEmpty()) null else doc.element(el.fieldsFrom)

    /** What [el]'s fields can be limited to: the folders, whatever else has a field inside, and the fields themselves. */
    fun sources(doc: AnimDoc, el: Element): List<Element> {
        val with = HashSet<String>()
        for (f in offered(doc, el)) { var e: Element? = f; while (e != null && with.add(e.id)) e = e.parentId?.let(doc::element) }
        return doc.elements.filter { it.id in with || it.kind == ElementKind.FOLDER }
    }

    /** The Colliders the particles or bones of [el] meet. */
    fun colliders(doc: AnimDoc, el: Element): List<Element> = reaching(doc, el, ElementKind.COLLIDER)

    /** The Colliders an effect of [el] that flows can meet (those for particles). */
    fun standing(doc: AnimDoc, el: Element): List<Element> =
        doc.elements.filter { f -> f.kind == ElementKind.COLLIDER && doc.shown(f) && Affects.particles(f.affects) && beside(doc, f, el) }

    /** [f] acts on [el] by where the two are in the hierarchy. */
    private fun beside(doc: AnimDoc, f: Element, el: Element) = !f.fieldLocal || f.parentId.let { p -> p == null || doc.element(p) == null || doc.isInside(el.id, p) }

    private fun reaching(doc: AnimDoc, el: Element, kind: ElementKind): List<Element> = if (el.kind != ElementKind.PARTICLES && bones(el) == null) emptyList() else doc.elements.filter { f ->
        f.kind == kind && doc.shown(f) && (if (el.kind == ElementKind.PARTICLES) Affects.particles(f.affects) else Affects.bones(f.affects)) &&
            beside(doc, f, el)
    }

    /** The field elements that move the particles or bones of [el]. */
    fun acting(doc: AnimDoc, el: Element): List<Element> =
        if (pull(el) == 0f) emptyList() else reaching(doc, el)

    private fun pull(el: Element) = if (el.kind == ElementKind.PARTICLES) el.particle("fieldPull") else bones(el)?.p("fieldPull") ?: 0f

    /**
     * The fields acting on system [el] now, for a particle whose place in the system is brought
     * into the frame by the given matrix, in that particle's own coordinates (like the system's own
     * fields). Null = none act on it.
     */
    fun of(ev: SceneEval, el: Element): ((Matrix) -> List<ForceField>)? {
        if (el.kind != ElementKind.PARTICLES) return null
        val s = ev.s
        val fields = now(ev, el).ifEmpty { return null }
        val made = java.util.IdentityHashMap<Matrix, List<ForceField>>()
        return { m -> made.getOrPut(m) { into(m, fields, s) } }
    }

    /** The fields acting on [el] as they are in the frame now. */
    private fun now(ev: SceneEval, el: Element): List<ForceField> {
        val from = acting(ev.doc, el).ifEmpty { return emptyList() }
        val s = ev.s
        val pull = pull(el)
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
        return fields
    }

    /** What the scene does to the bones of an element at each of the [Jiggle.N] samples: the fields in the frame ([fields]; null = none), and the Colliders with where it is ([places]). */
    class OnBones(val fields: List<List<ForceField>>?, val walls: List<Collider>, val places: List<Matrix>)

    /** [OnBones] for [el]; [at] = the scene at another loop time. Null = nothing acts on them. */
    fun onBones(ev: SceneEval, el: Element, at: (Float) -> SceneEval): OnBones? {
        val met = colliders(ev.doc, el)
        val blown = acting(ev.doc, el).isNotEmpty()
        if (met.isEmpty() && !blown) return null
        val all = List(Jiggle.N) { at(it / Jiggle.N.toFloat()) }
        val fields = if (blown) all.map { now(it, it.doc.element(el.id) ?: el) } else null
        return OnBones(fields, walls(met, all, ev.s), if (met.isEmpty()) emptyList() else all.map { it.state(el.id)?.world ?: Matrix() })
    }

    private fun walls(met: List<Element>, all: List<SceneEval>, s: Float): List<Collider> = met.mapNotNull { w ->
        val shape = all[0].doc.element(w.id)?.collider ?: return@mapNotNull null
        Collider(shape, PlaceTrack(all.map { it.state(w.id)?.world ?: return@mapNotNull null }, s))
    }

    /**
     * The Colliders the particles of [st] meet; null = none. [born] = where the system was (shown)
     * at a particle's birth, for one that leaves them behind (carried on by the anchor of their [ParticleSpace]).
     */
    fun walls(ev: SceneEval, st: ElementState, born: ((Float) -> Matrix)?, at: (Float) -> SceneEval): Colliders? {
        val met = colliders(ev.doc, st.el).ifEmpty { return null }
        val all = List(Jiggle.N) { at(it / Jiggle.N.toFloat()) }
        ParticleSpace.anchor(ev, st.el)?.takeIf { born != null }?.let { id ->
            val now = MatrixMath.inverse(ev.anchorSpace(id))
            return Colliders(walls(met, all, ev.s), PlaceTrack(listOf(st.world), ev.s), { tb -> Matrix(born!!(tb)).apply { postConcat(now) } }, ev.s, PlaceTrack(all.map { it.anchorSpace(id) }, ev.s))
        }
        return Colliders(walls(met, all, ev.s), PlaceTrack(if (born == null) all.map { it.state(st.el.id)?.world ?: st.world } else listOf(st.world), ev.s), born, ev.s)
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
