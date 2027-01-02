package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.RectF
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.AnchorRef
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bundles
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.EffectSpace
import com.subspace.stickerlab.data.MotionTarget
import com.subspace.stickerlab.data.PatternPlace
import com.subspace.stickerlab.data.moves
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Bend / Jiggle solutions for anchors that ride on bones (the scene evaluation needs the pose
 * too, not only the effect when it draws). Kept per document while it stays the same.
 */
object BoneSolver {
    /** Solutions of the last few documents (by identity: each edit makes a new one). */
    private val docs = ArrayDeque<Pair<AnimDoc, HashMap<String, JiggleSol>>>()

    /** The last documents without what the bones do not depend on ([moves]), and the last one asked for. */
    private val bare = ArrayDeque<AnimDoc>()
    private var lastOf: Pair<java.lang.ref.WeakReference<AnimDoc>, AnimDoc>? = null

    /**
     * [d] as far as its bones' swing goes: without the effects but the Bones. The same object for documents that only differ
     * in other effects, so what was solved for one is there for the next.
     */
    fun moves(d: AnimDoc): AnimDoc = synchronized(bare) {
        lastOf?.let { (of, b) -> if (of.get() === d) return b }
        val b = d.copy(elements = d.elements.map { e -> if (e.mods.all { it.type == com.subspace.stickerlab.data.EffectType.BEND }) e else e.copy(mods = e.mods.filter { it.type == com.subspace.stickerlab.data.EffectType.BEND }) })
        val same = bare.firstOrNull { it == b }?.also { bare.remove(it) } ?: b
        bare.addFirst(same); if (bare.size > 6) bare.removeLast()
        lastOf = java.lang.ref.WeakReference(d) to same
        same
    }

    private fun cacheOf(d: AnimDoc): HashMap<String, JiggleSol> {
        docs.firstOrNull { it.first === d }?.let { return it.second }
        if (docs.size >= 4) docs.removeLast()
        return HashMap<String, JiggleSol>().also { docs.addFirst(d to it) }
    }
    /** Solving now (on this thread): anchors on bones met meanwhile stay rigid (no endless loop). */
    private val busy = ThreadLocal<Boolean>()
    val solving: Boolean get() = busy.get() == true

    fun solve(ev: SceneEval, el: Element, m: com.subspace.stickerlab.data.Effect, plan: BonePlan): JiggleSol? {
        if (busy.get() == true) return null
        val amount = m.p("amount"); val stiff = m.p("stiffness"); val spring = m.p("spring")
        val limit = if (m.p("limits") > 0.5f) m.p("limit") / 100f else -1f
        val keyedPhysics = el.boneSystem.anim.takeIf { it.active && it.physics }
        val key = "${el.id}/${ev.size}/$amount/$stiff/$spring/$limit/${el.forceFields.hashCode()}/${keyedPhysics?.hashCode()}/${plan.key}/${(ev.source as? ImageCache)?.generation}"
        val moves = moves(ev.base)
        synchronized(this) { cacheOf(moves)[key]?.let { return it } }
        val tree = plan.tree
        busy.set(true)
        var rough = false
        val sol = try {
            val states = List(Jiggle.N) { k ->
                val tt = k / Jiggle.N.toFloat()
                (if (tt == ev.t) ev else SceneEval(ev.base, tt, ev.size, ev.source, ev)).state(el.id)
            }
            val worlds = states.map { it?.felt ?: Matrix() }
            val drift = driftOf(states)
            val lim = plan.limits(limit)
            val scene = SceneFields.onBones(ev, el) { tt -> if (tt == ev.t) ev else SceneEval(ev.base, tt, ev.size, ev.source, ev) }
            Jiggle.solveFull(tree, worlds, ev.s, amount, stiff, spring, lim, el.forceFields,
                keyedPhysics?.let { plan.posed(it, ev.s) }, plan.amounts, plan.like, scene?.fields, drift)
                .let { held(it, el, plan, scene, ev.s, stiff, spring) }
                .let { sol -> ev.state(el.id)?.let { GridPhysics.extend(sol, it, ev.base.bones(el.id) ?: m, amount, plan, lim, worlds, ev.s, if (ev.quick) ({ rough = true }) else null, drift) } ?: sol }
                .let { if (it.grid == null) it else held(it, el, plan, scene, ev.s, stiff, spring) }
        } finally {
            busy.set(false)
        }
        if (!rough) synchronized(this) { cacheOf(moves)[key] = sol }
        return sol
    }

    /**
     * What the drift felt over the loop ([ElementState.pan]) does to the bones, as the acceleration it is like: the air holds them back
     * ([Jiggle.DRIFT_K]), and when it changes (a curve on the panning) it speeds up or slows down as well. Null = none.
     */
    internal fun driftOf(states: List<ElementState?>): List<PointF>? {
        val n = states.size
        fun x(k: Int): Float = states[(k + n) % n]?.pan?.x ?: 0f
        fun y(k: Int): Float = states[(k + n) % n]?.pan?.y ?: 0f
        if ((0 until n).all { x(it) == 0f && y(it) == 0f }) return null
        return List(n) { k -> PointF(x(k) * Jiggle.DRIFT_K + (x(k + 1) - x(k - 1)) * n / 2f, y(k) * Jiggle.DRIFT_K + (y(k + 1) - y(k - 1)) * n / 2f) }
    }

    /** [sol] with the bones held out of the scene's Colliders. */
    internal fun held(sol: JiggleSol, el: Element, plan: BonePlan, scene: SceneFields.OnBones?, s: Float, stiff: Float, spring: Float): JiggleSol {
        if (scene == null || scene.walls.isEmpty()) return sol
        val keyed = el.boneSystem.anim.takeIf { it.active }
        return BoneColliders.hold(
            sol, plan.tree, scene.places, scene.walls, s, stiff, spring,
            keyed?.let { a -> { k -> plan.angles(a, k / Jiggle.N.toFloat()) } }, keyed?.let { a -> { k -> plan.stretches(a, k / Jiggle.N.toFloat()) } },
        )
    }

    /** Index of the tree bone closest to local point ([x], [y]) (pixels; joints are relative to [s]). */
    fun closest(tree: List<com.subspace.stickerlab.data.TreeBone>, x: Float, y: Float, s: Float): Int {
        var best = 0; var bestD = Float.MAX_VALUE
        tree.forEachIndexed { i, tb ->
            val ax = tb.from.x * s; val ay = tb.from.y * s
            val vx = tb.to.x * s - ax; val vy = tb.to.y * s - ay
            val l2 = (vx * vx + vy * vy).coerceAtLeast(1e-6f)
            val u = (((x - ax) * vx + (y - ay) * vy) / l2).coerceIn(0f, 1f)
            val d = (x - ax - vx * u).let { it * it } + (y - ay - vy * u).let { it * it }
            if (d < bestD) { bestD = d; best = i }
        }
        return best
    }
}

/** A bone system at one moment: its bones as a tree, each one's turn (local pixels), and the effect's Smooth. */
class BoneNow(val tree: List<com.subspace.stickerlab.data.TreeBone>, val bones: Array<Matrix>, val smooth: Float, val skin: Skin? = null, val grid: GridNow? = null) {
    /** Skin weights of local point ([x], [y], pixels; [s] = frame size): painted, else by distance. */
    fun weights(x: Float, y: Float, s: Float, out: FloatArray) {
        if (skin != null) skin.weights(x, y, out) else Jiggle.weights(tree, x, y, s, smooth, out)
    }

    /** Where joint ([x], [y], local pixels) of [id] is now: carried by the bone ending at it (roots stay). */
    fun joint(id: String, x: Float, y: Float): PointF {
        val i = tree.indexOfFirst { it.to.id == id }
        return if (i < 0) PointF(x, y) else MatrixMath.map(bones[i], x, y)
    }

    /** The turn that carries joint [id] (null = a root joint, it does not move). */
    fun carrying(id: String): Matrix? = tree.indexOfFirst { it.to.id == id }.takeIf { it >= 0 }?.let { bones[it] }
}

/** The Bones settings of [id] as they are set (without what changes over the loop). */
private fun AnimDoc.bones(id: String) = element(id)?.mods?.firstOrNull { it.on && it.type == com.subspace.stickerlab.data.EffectType.BEND }

private val NO_RIG = BoneNow(emptyList(), emptyArray(), 0f)

/** Elements whose effects a point is being carried through now (on this thread): no endless loops. */
private val sticking = ThreadLocal.withInitial { HashSet<String>() }

/** The pictures of a scene, ready for drawing (color key applied per element). */
fun interface ImageSource {
    fun get(el: Element): PreparedImage?
}

/**
 * An element in one frame. [rest] maps its local space (pixels, origin = its center) to the
 * frame without its own motion (placement and parents); [motion] is its own animation in local
 * space; [world] = rest ∘ motion. [hw] / [hh] = half its size in local pixels.
 */
class ElementState(
    val el: Element,
    val rest: Matrix,
    val motion: Matrix,
    val world: Matrix,
    val wrapX: Float,
    val hw: Float,
    val hh: Float,
    /** IMAGE: bitmap → frame. */
    val content: Matrix?,
    val picture: PreparedImage?,
    /**
     * Where the element *feels* it is (local → frame): [world], plus the motion of the Fake motion
     * containers it is in. Physics and motion effects (Jiggle, motion blur, trails, particles
     * left behind) work with this; the picture is drawn at [world].
     */
    val felt: Matrix = world,
    /** The steady drift (frame pixels per loop) of the Fake motion containers it is in; null = none. */
    val pan: PointF? = null,
    /** Its motions in depth ([DepthMotions]), with its parents': added to its depth for the camera. */
    val depth: Float = 0f,
    /** How much of it they leave to see (0..1). */
    val fade: Float = 1f,
    /** The element its Orbit in depth circles (its depth is counted from there). */
    val around: String? = null,
    /** It passes behind (over 0) and in front of others now; null = it keeps its layer. */
    val pass: Float? = null,
) {
    /** The same place, drawn as [e] (this element with other effects). */
    fun drawnAs(e: Element) = ElementState(e, rest, motion, world, wrapX, hw, hh, content, picture, felt, pan, depth, fade, around, pass)
}

/**
 * Evaluates a scene at loop time [t]: where every element is (parents first), and where the
 * anchors are. Anchors attached to an element follow its animation as their flags say.
 * Cycles (an element whose anchor depends on itself through others) fall back to rest positions.
 */
class SceneEval(
    /** The document as edited (other moments of the scene are evaluated from it). */
    val base: AnimDoc,
    val t: Float,
    val size: Int,
    private val src: ImageSource,
    /** Another moment of the same scene: what depends on the document alone is taken from it when the document is the same. */
    like: SceneEval? = null,
    /**
     * Already the time of the elements inside Fake time containers ([sub]): every element is
     * evaluated at [t] as it is (no Fake time applied again).
     */
    val warped: Boolean = false,
) {
    /** The document at this moment: values driven by curves set to their value now ([Drivers]). */
    val doc: AnimDoc = com.subspace.stickerlab.data.Masks.resolve(SourceNodes.resolve(com.subspace.stickerlab.data.FxSwitch.apply(com.subspace.stickerlab.data.Drivers.apply(base, t))))
    /** Where the images come from (for evaluating other moments of the same scene). */
    val source: ImageSource get() = src
    val s = size.toFloat()
    private val states = HashMap<String, ElementState>()
    private val restCache = HashMap<String, Matrix>()
    private val busy = HashSet<String>()
    private val same = like?.takeIf { it.doc === doc }
    /** Which FX Bundles reach which elements. */
    val bundles: Bundles = same?.bundles ?: Bundles(doc)
    /** Element id → elements whose motion targets it ([MotionTarget.OTHER]). */
    private val motionFrom: Map<String, List<Element>> = same?.motionFrom ?: doc.elements
        .filter { it.motionTarget == MotionTarget.OTHER && it.motion.anyOn && it.motion.targetId != it.id && doc.element(it.motion.targetId) != null && doc.shown(it) }
        .groupBy { it.motion.targetId }

    /** Fake time containers that turn their content's time (not whole-scene ones, see [FrameRenderer.render]). */
    private val localTimes: Boolean = !warped && doc.elements.any { it.kind == ElementKind.FAKE_TIME && !it.fakeTime.global && doc.shown(it) }
    private val subs = HashMap<Int, SceneEval>()

    /** The scene at loop time [tl] as seen by elements inside Fake time containers ([warped]). */
    fun sub(tl: Float): SceneEval = subs.getOrPut(tl.toRawBits()) { SceneEval(base, tl, size, src, this, warped = true) }

    /** The loop time [el] is drawn at: [t] turned by the Fake time containers it is in ([com.subspace.stickerlab.data.FakeTime.local]). */
    fun localTime(el: Element): Float = if (!localTimes) t else com.subspace.stickerlab.data.FakeTime.local(doc, el, t)

    fun state(id: String): ElementState? {
        states[id]?.let { return it }
        val el0 = doc.element(id) ?: return null
        // inside a Fake time container: as it is at its own time
        if (localTimes) {
            val tl = com.subspace.stickerlab.data.FakeTime.local(doc, el0, t)
            if (tl != t) return sub(tl).state(id)?.also { states[id] = it }
        }
        // effects of FX Bundles join the element's own
        val el = if (bundles.effects.containsKey(id)) el0.copy(mods = bundles.modsOf(el0)) else el0
        if (!busy.add(id)) return null
        try {
            var hw = 0f; var hh = 0f
            var content: Matrix? = null
            var picture: PreparedImage? = null
            when (el.kind) {
                ElementKind.IMAGE, ElementKind.TEXT, ElementKind.SHAPE, ElementKind.TEXTURE -> {
                    picture = if (el.kind != ElementKind.IMAGE) {
                        // drawn sharp for its size in the frame (in steps, so small changes reuse the picture)
                        val edge = ceil(s * el.transform.size * max(1f, el.transform.maxScale) * 1.3f / 32f).toInt() * 32
                        when {
                            el.kind == ElementKind.TEXT -> TextPictures.get(el.text, edge)
                            el.art != null -> com.subspace.stickerlab.art.ArtPictures.get(el.art, edge, t) { cameraShift(el) }
                            else -> ShapePictures.get(el, edge)
                        }
                    } else src.get(el)?.let { p ->
                        // a spritesheet: the frame shown now, cut out
                        if (!el.sheet.active) p else SpriteSheets.frame(p, el.sheet, SpriteSheets.index(el.sheet, t, doc.output.seconds))
                    }
                    picture?.let { p ->
                        val w = p.width; val h = p.height
                        val base = s * el.transform.size / max(w, h).coerceAtLeast(1)
                        hw = w * base / 2; hh = h * base / 2
                        val fx = if (el.transform.flipX) -1f else 1f
                        val fy = if (el.transform.flipY) -1f else 1f
                        content = Matrix().apply { setTranslate(-w / 2f, -h / 2f); postScale(base * fx, base * fy) }
                    }
                }
                ElementKind.PARTICLES -> { hw = el.particle("emitW") * s / 2; hh = el.particle("emitH") * s / 2 }
                ElementKind.BACKGROUND, ElementKind.CAMERA -> { hw = s / 2; hh = s / 2 }
                ElementKind.GROUP, ElementKind.FOLDER, ElementKind.FX_BUNDLE, ElementKind.FAKE_MOTION, ElementKind.FAKE_TIME, ElementKind.FORCE_FIELD, ElementKind.COLLIDER -> {}
            }
            val rest = rest(el)
            val restInv = MatrixMath.inverse(rest)
            val mo = Matrix()
            val pivots = resolver(el, restInv)
            val ownMotion = !((el.kind == ElementKind.PARTICLES && el.motionSpace == EffectSpace.PER_PARTICLE) || el.kind.folderLike ||
                !bundles.movesItself(el) || el.motionTarget == MotionTarget.OTHER)
            val deep = DepthMotions.Out()
            if (ownMotion) DepthMotions.add(el.motion, t, deep)
            var wrap = if (!ownMotion) 0f else Motion.compute(el.motion, t, s, hw, hh, pivots, mo, el.transform)
            // motion of other elements that target this one
            motionFrom[id]?.forEach { o ->
                val om = Matrix()
                wrap += Motion.compute(o.motion, t, s, hw, hh, pivots, om, el.transform)
                mo.postConcat(om)
                DepthMotions.add(o.motion, t, deep)
            }
            // motion of FX Bundles on top of its own
            bundles.motion[id]?.forEach { b ->
                val bm = Matrix()
                wrap += Motion.compute(b.motion, t, s, hw, hh, pivots, bm, el.transform)
                mo.postConcat(bm)
                DepthMotions.add(b.motion, t, deep)
            }
            val moved = Matrix(mo).apply { postConcat(rest) }
            // what the Fake motion containers above it add to where it feels it is (frame → frame)
            val shift = doc.spaceParent(el)?.let { feltShift(it) }
            val parentPan = doc.spaceParent(el)?.let { state(it.id)?.pan }
            if (el.kind == ElementKind.FAKE_MOTION) {
                // stays at its placement; its motion is only felt (by itself and its content)
                val felt = moved.apply { shift?.let { postConcat(it) } }
                val px = el.fake.panX * s + (parentPan?.x ?: 0f); val py = el.fake.panY * s + (parentPan?.y ?: 0f)
                val pan = if (px == 0f && py == 0f) null else PointF(px, py)
                return ElementState(el, rest, Matrix(), Matrix(rest), 0f, hw, hh, null, null, felt, pan).also { states[id] = it }
            }
            val world = moved
            content?.postConcat(world)
            // a parent's roll across the frame (drawn as a wrap offset) carries its children along
            var around = deep.around?.takeIf { it.mode == AnchorMode.NAMED }?.let { r -> doc.anchor(r.anchorId)?.elementId?.takeIf { it != el.id } }
            doc.spaceParent(el)?.takeIf { it.passesMotion && el.transform.followMove && passed(it, el).move }?.let { p ->
                val ps = state(p.id) ?: return@let
                wrap += ps.wrapX
                // and so does its way in depth
                deep.fade *= ps.fade
                // (one circling a parent is counted from that parent's depth already, see [depthOf])
                if (around == null || !doc.isInside(el.id, around!!)) deep.depth += ps.depth
                if (around == null) around = ps.around
            }
            val felt = shift?.let { Matrix(world).apply { postConcat(it) } } ?: world
            return ElementState(el, rest, mo, world, wrap, hw, hh, content, picture, felt, parentPan, deep.depth, deep.fade, around, deep.pass).also { states[id] = it }
        } finally {
            busy.remove(id)
        }
    }

    /**
     * Frame → frame: where the content of [parent] feels it is against where it is drawn (the
     * motion of Fake motion containers, [parent] and those above it); null = the same.
     */
    private fun feltShift(parent: Element): Matrix? {
        val st = state(parent.id) ?: return null
        if (st.felt === st.world) return null
        return MatrixMath.inverse(st.world).apply { postConcat(st.felt) }
    }

    /**
     * Local → frame without the element's own motion: its placement inside its parent's coordinate
     * system (parent = [AnimDoc.spaceParent], folders are skipped), and its parent's animation as
     * the follow flags say. A folder has no space of its own: it maps like its parent.
     */
    fun rest(el: Element): Matrix {
        restCache[el.id]?.let { return it }
        if (el.kind.folderLike) {
            val m = doc.spaceParent(el)?.let { p -> (if (p.passesMotion) state(p.id)?.world else null) ?: rest(p) }?.let { Matrix(it) } ?: Matrix()
            restCache[el.id] = m
            return m
        }
        val tr = el.transform
        val m = Matrix()
        // rotation and scale turn about the element's own anchor
        val pv = el.pivot.takeIf { it.on }
        if (pv != null) m.setTranslate(-pv.x * s, -pv.y * s)
        m.postScale(tr.scale * tr.scaleX, tr.scale * tr.scaleY)
        m.postRotate(tr.rotation)
        if (pv != null) m.postTranslate(pv.x * s, pv.y * s)
        val parent = doc.spaceParent(el)
        if (parent != null) {
            m.postTranslate((tr.x - 0.5f) * s, (tr.y - 0.5f) * s)
            m.postConcat(childSpace(parent.id, tr.followMove, tr.followScale, tr.followRotate, el))
        } else {
            m.postTranslate(tr.x * s, tr.y * s)
        }
        restCache[el.id] = m
        return m
    }

    /**
     * The camera's motion: it moves by its own motion (about the frame center); what it films
     * moves the other way (the inverse). Null = the camera does not move.
     */
    private val motionView: Matrix? by lazy {
        val cam = doc.camera
        if (!cam.visible || !cam.motion.on || !cam.motion.anyOn) return@lazy null
        val world = state(cam.id)?.world ?: return@lazy null
        // the camera's place now vs. at rest (the frame center)
        val rest = Matrix().apply { setTranslate(s / 2, s / 2) }
        val moved = Matrix(MatrixMath.inverse(rest)).apply { postConcat(world) }
        MatrixMath.inverse(moved).takeUnless { it.isIdentity }
    }

    /**
     * The camera's lens at rest ([LensSpecs]), about the frame center: framed off center (the
     * scene the other way), rolled, then zoomed and stretched in the picture. Null = plain.
     */
    private val lensView: Matrix? by lazy {
        val cam = doc.camera
        if (!cam.visible || com.subspace.stickerlab.data.LensSpecs.isDefault(cam.lens)) return@lazy null
        val c = s / 2
        val z = cam.lensValue("zoom")
        Matrix().apply {
            postTranslate(-cam.lensValue("panX") * s, -cam.lensValue("panY") * s)
            postRotate(-cam.lensValue("roll"), c, c)
            postScale(z * cam.lensValue("scaleX"), z * cam.lensValue("scaleY"), c, c)
        }.takeUnless { it.isIdentity }
    }

    /**
     * The camera's view (frame -> picture) without depth: its motion, then its lens. Null = the
     * picture is the frame. The elements themselves never move with the camera: the view is
     * applied when the picture is put together ([FrameRenderer.render] with cameraView).
     */
    val cameraView: Matrix? by lazy {
        var out: Matrix? = null
        for (v in listOf(motionView, lensView, movesView)) if (v != null) out = out?.apply { postConcat(v) } ?: Matrix(v)
        out
    }

    /**
     * The camera's move effects (Handheld, Crash zoom…, see [CameraMoves]) as part of its view:
     * they move what it films, so what they bring into the frame is drawn instead of empty.
     */
    private val movesView: Matrix? by lazy {
        val cam = doc.camera
        if (!cam.visible) return@lazy null
        var out: Matrix? = null
        for (m in cam.mods) {
            if (!CameraMoves.folds(m)) continue
            val def = PointF(s / 2, s / 2)
            val c = if (m.anchor.mode == com.subspace.stickerlab.data.AnchorMode.DEFAULT) {
                if (cam.pivot.on) PointF(cam.pivot.x * s, cam.pivot.y * s) else def
            } else refWorld(cam, m.anchor) ?: def
            val mm = CameraMoves.matrix(m, CameraMoves.timeOf(m, t), c.x, c.y, s) ?: continue
            out = out?.apply { postConcat(mm) } ?: mm
        }
        out
    }

    /**
     * Each drawn element's camera view as the frame films it: [cameraViewFor] at its place among
     * the drawn elements (backgrounds at the very back). The same for the renderer and for the
     * editor's marks drawn over the camera's picture ([filmedView]).
     */
    private val filmedViews: Map<String, Matrix?> by lazy {
        filmedOrder.mapValues { (id, order) -> doc.element(id)?.let { cameraViewFor(it, order) } }
    }

    /** Where in the drawing order (as in Layers) each drawn element is (0 = the back; backgrounds too). */
    private val filmedOrder: Map<String, Float> by lazy {
        val solo = base.solo
        val drawn = doc.drawOrder().filter { it.kind.draws && doc.shown(it) && (solo == null || it.id in solo) && state(it.id) != null }
        val filmed = drawn.count { it.kind != ElementKind.BACKGROUND }
        var place = 0
        drawn.associate { it.id to if (it.kind == ElementKind.BACKGROUND) 0f else if (filmed > 1) place++ / (filmed - 1f) else 0.5f }
    }

    /** What the camera's own motions in depth do to the scene now; null = nothing. */
    private val sceneMove: DepthMotions.Scene? by lazy { DepthMotions.scene(doc.camera, t) }

    /** Elements whose depth is being worked out (one circling another that circles it). */
    private val deepening = HashSet<String>()

    /**
     * The depth of [el] at [order] in the drawing order (null: it has no place there): its layer, its own
     * depth and its parents', its Node effects' and its motions' ([DepthMotions]). One that orbits another
     * element is counted from that one's depth.
     */
    fun depthOf(el: Element, order: Float?): Float {
        val st = state(el.id)
        val own = com.subspace.stickerlab.data.SceneDepth.own(doc, el)
        val moves = nodeDepthShift(doc, el, t, s) + (st?.depth ?: 0f)
        val center = st?.around?.let { doc.element(it) }
        if (center != null && deepening.add(el.id)) try {
            if (center.id !in deepening) {
                val shared = if (doc.isInside(el.id, center.id)) com.subspace.stickerlab.data.SceneDepth.own(doc, center) else 0f
                return depthOf(center, filmedOrder[center.id]) + own - shared + moves
            }
        } finally { deepening.remove(el.id) }
        val mv = sceneMove
        val spread = doc.camera.lensValue("spread") + (mv?.spacing ?: 0f)
        val layer = if (order == null) 0f else com.subspace.stickerlab.data.LensSpecs.layerDepth(spread, order)
        // (backgrounds fill the frame: the wave leaves them)
        val wave = if (mv == null || order == null || el.kind == ElementKind.BACKGROUND) 0f else mv.wave(order)
        return (layer + own) * (mv?.open ?: 1f) + wave + moves
    }

    /** The depth of [el] at its place in the drawing order. */
    fun placeDepth(el: Element): Float = depthOf(el, filmedOrder[el.id])

    /**
     * How far away [el] is for the depth effects ([DepthPicture]): 0 = near, 0.5 = the camera's zero depth,
     * 1 = far; with or without a field of view. Backgrounds count as further back than their place, so
     * what stands before them does so also with the layers set close together.
     */
    fun depthShade(el: Element, shift: Float = 0f): Float {
        val d = depthOf(el, filmedOrder[el.id]) + (sceneMove?.depth ?: 0f) + shift - zeroDepth + if (el.kind == ElementKind.BACKGROUND) 0.4f else 0f
        return 0.5f + 0.5f * kotlin.math.tanh(d)
    }

    /**
     * The elements back to front as they are drawn now: the drawing order, but those that pass behind
     * and in front of others ([ElementState.pass]) with their content where their way in depth has them.
     */
    fun layered(): List<Element> {
        val order = doc.drawOrder()
        val moving = order.filter { doc.shown(it) && state(it.id)?.pass != null }
        if (moving.isEmpty()) return order
        val out = ArrayList(order)
        fun inside(e: Element, id: String) = e.id == id || doc.isInside(e.id, id)
        for (m in moving) {
            val pass = state(m.id)?.pass ?: continue
            val block = out.filter { inside(it, m.id) }
            val from = out.indexOfFirst { inside(it, m.id) }
            out.removeAll(block.toSet())
            val center = state(m.id)?.around
            var at = from
            if (center != null) {
                // behind or in front of what it circles; it moves only when it is on the wrong side
                val first = out.indexOfFirst { inside(it, center) }; val last = out.indexOfLast { inside(it, center) }
                if (first >= 0 && doc.element(center)?.kind != ElementKind.BACKGROUND) at = if (pass > 0f) minOf(from, first) else maxOf(from, last + 1)
            } else {
                // past its neighbors that are nearer (going away) or further (coming closer) than it
                val d = depthOf(m, filmedOrder[m.id])
                fun deepAt(i: Int) = out[i].let { if (it.kind.draws) depthOf(it, filmedOrder[it.id]) else null }
                if (pass > 0f) while (at > 0 && out[at - 1].kind != ElementKind.BACKGROUND && deepAt(at - 1).let { it == null || it < d - 1e-4f }) at--
                else while (at < out.size && out[at].kind != ElementKind.BACKGROUND && deepAt(at).let { it == null || it > d + 1e-4f }) at++
            }
            out.addAll(at, block)
        }
        return out
    }

    /** The camera's view of element [id] as filmed, [shift] further away (a copy at its own depth: [NodeCopies]). */
    fun filmedView(id: String, shift: Float): Matrix? {
        val at = filmedView(id)
        val el = doc.element(id) ?: return at
        return if (shift == 0f) at else cameraViewFor(el, filmedOrder[id] ?: return at, shift)
    }

    /** The camera's view (frame -> picture) of element [id] as filmed; not drawn (groups, folders…): the plain [cameraView]. */
    fun filmedView(id: String?): Matrix? = if (id != null && id in filmedViews) filmedViews[id] else cameraView

    /**
     * The camera's view of [id] for a stored picture of it ([GrabPass]): [filmedView], and for one
     * that is not drawn (only read) the view it would have at its place in the drawing order.
     * [moved] = false: without its motions in depth.
     */
    fun grabView(id: String, moved: Boolean = true): Matrix? {
        val el = doc.element(id)
        if (el == null || !el.kind.draws || cameraFov <= 0f) return filmedView(id)
        val order = filmedOrder[id] ?: if (el.kind == ElementKind.BACKGROUND) 0f else {
            val ids = doc.drawOrder().filter { it.kind != ElementKind.BACKGROUND && (it.id == id || it.id in filmedOrder) }
            if (ids.size > 1) ids.indexOfFirst { it.id == id } / (ids.size - 1f) else 0.5f
        }
        return if (moved && id in filmedOrder) filmedView(id) else cameraViewFor(el, order, if (moved) 0f else -(state(id)?.depth ?: 0f))
    }

    /**
     * How far the camera's moves have shifted the middle of the picture, as [el]'s drawing sees it
     * (its own directions, in shares of its size), for the parallax inside a drawing; null = not at all.
     */
    private fun cameraShift(el: Element): Pair<Float, Float>? {
        val view = cameraView ?: return null
        val mid = floatArrayOf(s / 2, s / 2)
        view.mapPoints(mid)
        val v = floatArrayOf(s / 2 - mid[0], s / 2 - mid[1])
        MatrixMath.inverse(rest(el)).mapVectors(v)
        val long = s * el.transform.size
        if (long <= 0f || !v[0].isFinite() || !v[1].isFinite()) return null
        return (v[0] / long).coerceIn(-1f, 1f) to (v[1] / long).coerceIn(-1f, 1f)
    }

    /** The camera's fake field of view (0 = depth changes nothing). */
    val cameraFov: Float get() = doc.camera.let { if (it.visible) it.lensValue("fov") else 0f }

    /** The depth that counts as zero: the camera's chosen element's (as filmed), else its fixed focus depth. */
    private val zeroDepth: Float by lazy {
        val cam = doc.camera
        val el = cam.zeroAt?.let { doc.element(it) } ?: return@lazy cam.lensValue("focus")
        // (hidden, or a group: no place in the order, only its own depth)
        // without its motions in depth: it is seen moving, not everything else
        depthOf(el, if (el.kind == ElementKind.BACKGROUND) 0f else filmedOrder[el.id]) - (state(el.id)?.depth ?: 0f)
    }

    /**
     * The camera's view of [el] at [order] in the drawing order (0 = the back, 1 = the front):
     * [cameraView], scaled about the frame center by its depth when the camera has a field of
     * view, so far elements look smaller and follow the camera's moves less (parallax). In
     * parallax mode ([com.subspace.stickerlab.data.LensSpecs.PARALLAX]) only the moves differ.
     */
    fun cameraViewFor(el: Element, order: Float, shift: Float = 0f): Matrix? {
        val base = cameraView
        val fov = cameraFov
        if (fov <= 0f) return base
        val cam = doc.camera
        val mv = sceneMove
        val depth = depthOf(el, order) + (mv?.depth ?: 0f) + shift
        var k = com.subspace.stickerlab.data.LensSpecs.scaleFor(cam.lens, fov, depth, zeroDepth)
        if (com.subspace.stickerlab.data.LensSpecs.parallax(cam.lens)) {
            // (inverted, a panel at the back moves the most: no further than its layer has room for)
            if (el.kind == ElementKind.BACKGROUND && com.subspace.stickerlab.data.LensSpecs.inverted(cam.lens)) k = min(k, FrameRenderer.PANEL_MAX_FOLLOW)
            // where the camera moved the middle of the picture, followed by the share [k]
            if (k == 1f) return base
            if (base == null) return swung(Matrix(), k).takeUnless { it.isIdentity }
            val mid = floatArrayOf(s / 2, s / 2)
            base.mapPoints(mid)
            return swung(Matrix(base).apply { postTranslate((mid[0] - s / 2) * (k - 1f), (mid[1] - s / 2) * (k - 1f)) }, k)
        }
        // a panel fills the frame: however far, it shrinks to a quarter at most (it still follows
        // the camera less), so its layer needs at most [PANEL_ROOM] frames of room on each side
        if (el.kind == ElementKind.BACKGROUND) k = max(k, FrameRenderer.PANEL_MIN_SCALE)
        if (k == 1f) return base
        return swung(Matrix(base ?: Matrix()).apply { postScale(k, k, s / 2, s / 2) }, k)
    }

    /** View [m] of something seen [k] times as big as at the focus, with the camera swung around the focus ([DepthMotions.Scene]): what is there stays. */
    private fun swung(m: Matrix, k: Float): Matrix {
        val mv = sceneMove ?: return m
        val by = 1f - min(k, 3f)
        return m.apply { postTranslate(mv.swayX * s * by, mv.swayY * s * by) }
    }

    private fun resolver(el: Element, restInv: Matrix) = PivotResolver { ref, def0, cur ->
        // the element's own anchor replaces the effects' default points
        val def = if (el.pivot.on) PointF(el.pivot.x * s, el.pivot.y * s) else def0
        when (ref.mode) {
            AnchorMode.DEFAULT -> MatrixMath.map(MatrixMath.filter(cur, ref.followMove, ref.followScale, ref.followRotate), def.x, def.y)
            AnchorMode.CUSTOM -> MatrixMath.map(MatrixMath.filter(cur, ref.followMove, ref.followScale, ref.followRotate), ref.x * s, ref.y * s)
            AnchorMode.NAMED -> {
                val a = doc.anchor(ref.anchorId)
                when {
                    a == null -> MatrixMath.map(cur, def.x, def.y)
                    a.elementId == el.id -> MatrixMath.map(MatrixMath.filter(cur, a.followMove, a.followScale, a.followRotate), a.x * s, a.y * s)
                    else -> {
                        val w = anchorWorld(a.id) ?: PointF(s / 2, s / 2)
                        MatrixMath.map(restInv, w.x, w.y)
                    }
                }
            }
        }
    }

    /** Matrix placing a point of [elementId]'s local space in the frame, following its motion as the flags say. */
    fun anchorMatrix(elementId: String?, move: Boolean, scale: Boolean, rotate: Boolean): Matrix {
        val el = doc.element(elementId) ?: return Matrix()
        val st = state(el.id)
        val f = st?.let { MatrixMath.filter(it.motion, move, scale, rotate) } ?: Matrix()
        f.postConcat(st?.rest ?: rest(el))
        return f
    }

    /**
     * The coordinate system children of [parentId] live in: its placement (and its motion when it
     * passes it on, see [Element.passesMotion]), reduced to the parts the child follows ([move],
     * [scale], [rotate], as in [Transform]). Not following the position = around the frame center.
     */
    fun childSpace(parentId: String, move: Boolean, scale: Boolean, rotate: Boolean, child: Element? = null): Matrix {
        val p = doc.element(parentId) ?: return Matrix()
        val st = state(p.id)
        val full0 = (if (p.passesMotion) st?.let { motionFor(it, child?.let { c -> passed(p, c) } ?: p.motion.passToChildren) } else null) ?: st?.rest ?: rest(p)
        // hung on a bone of the parent's bone system: carried by that bone's swing (in the parent's local space)
        val full = child?.parentBone?.let { bid ->
            boneNow(p.id)?.let { pose -> pose.tree.indexOfFirst { it.bone.id == bid }.takeIf { it >= 0 }?.let { Matrix(pose.bones[it]).apply { postConcat(full0) } } }
        } ?: full0
        if (move && scale && rotate) return Matrix(full)
        return MatrixMath.filter(full, move, scale, rotate).also { if (!move) it.postTranslate(s / 2, s / 2) }
    }

    /** The parts of [parent]'s motion [child] gets: what the parent passes on and the child takes. */
    fun passed(parent: Element, child: Element): com.subspace.stickerlab.data.MotionParts =
        parent.motion.passToChildren and child.motion.fromParent

    /** [st]'s placement with only the [parts] of its motion (all = its world matrix). */
    private fun motionFor(st: ElementState, parts: com.subspace.stickerlab.data.MotionParts): Matrix {
        if (parts.all) return st.world
        val m = if (parts.none) Matrix() else MatrixMath.filter(st.motion, parts.move, parts.scale, parts.rotate)
        return m.apply { postConcat(st.rest) }
    }

    /** Frame pixels of a point in [el]'s parent space (units of [Transform.x] / [Transform.y]). */
    fun parentToFrame(el: Element, nx: Float, ny: Float): PointF {
        val sp = doc.spaceParent(el) ?: return PointF(nx * s, ny * s)
        val tr = el.transform
        return MatrixMath.map(childSpace(sp.id, tr.followMove, tr.followScale, tr.followRotate, el), (nx - 0.5f) * s, (ny - 0.5f) * s)
    }

    /** Inverse of [parentToFrame]. */
    fun frameToParent(el: Element, fx: Float, fy: Float): PointF {
        val sp = doc.spaceParent(el) ?: return PointF(fx / s, fy / s)
        val tr = el.transform
        val l = MatrixMath.map(MatrixMath.inverse(childSpace(sp.id, tr.followMove, tr.followScale, tr.followRotate, el)), fx, fy)
        return PointF(l.x / s + 0.5f, l.y / s + 0.5f)
    }

    /** Frame position (pixels) of a named anchor. */
    fun anchorWorld(id: String): PointF? {
        val a = doc.anchor(id) ?: return null
        if (a.elementId == null || doc.element(a.elementId) == null) return PointF(a.x * s, a.y * s)
        val w = MatrixMath.map(anchorMatrix(a.elementId, a.followMove, a.followScale, a.followRotate), a.x * s, a.y * s)
        return if (a.stuck) stick(a.elementId, w, warps = a.onBone, bone = a.catchBone) else w
    }

    /** What moves with a named anchor: its element's coordinates in the frame, with the parts the anchor follows; stuck to the picture also how it is carried and turned there. */
    fun anchorSpace(id: String): Matrix {
        val a = doc.anchor(id) ?: return Matrix()
        if (a.elementId == null || doc.element(a.elementId) == null) return Matrix().apply { setTranslate(a.x * s, a.y * s) }
        val m = Matrix().apply { setTranslate(a.x * s, a.y * s); postConcat(anchorMatrix(a.elementId, a.followMove, a.followScale, a.followRotate)) }
        if (!a.stuck) return m
        fun at(p: PointF) = stick(a.elementId, p, warps = a.onBone, bone = a.catchBone)
        val p = MatrixMath.map(m, 0f, 0f); val q = at(p)
        m.postTranslate(q.x - p.x, q.y - p.y)
        if (a.followRotate) { val d = s * 0.01f; val r = at(PointF(p.x + d, p.y)); if (r.x != q.x || r.y != q.y) m.postRotate(Math.toDegrees(kotlin.math.atan2(r.y - q.y, r.x - q.x).toDouble()).toFloat(), q.x, q.y) }
        return m
    }

    /** [p] (frame pixels) un-carried as anchor [a] is ([stick] undone with its settings). */
    fun unstickAnchor(a: com.subspace.stickerlab.data.Anchor, elementId: String, p: PointF): PointF =
        if (!a.stuck) p else solve2(p) { x, y -> stick(elementId, PointF(x, y), warps = a.onBone, bone = a.catchBone) }

    /**
     * Frame point [p] (pixels) carried through [elementId]'s effects the way the pixel there is:
     * bent by the bone system (Bend / Jiggle), bulged, twirled, rippled, waved. Effects that do not move
     * pixels (colors, blurs, copies) leave it where it is.
     */
    fun stick(elementId: String, p: PointF, warps: Boolean = true, bone: Boolean = false): PointF {
        val st = state(elementId) ?: return p
        val busyNow = sticking.get()
        if (!busyNow.add(elementId)) return p
        try {
            val el = st.el
            val center = MatrixMath.map(st.world, 0f, 0f)
            val b = bounds(st)
            val radius = max(b.width(), b.height()) / 2
            val pivot = if (el.pivot.on) MatrixMath.map(st.world, el.pivot.x * s, el.pivot.y * s) else null
            val inv = MatrixMath.inverse(st.world)
            var q = PointF(p.x, p.y)
            var bendDone = false
            for (m in el.mods) {
                if (!m.on || m.type.isText || m.opacity <= 0f) continue
                // only the bone: the other effects leave it
                if (!warps && m.type != com.subspace.stickerlab.data.EffectType.BEND) continue
                val tm = CameraMoves.timeOf(m, t)
                val ctr = (if (m.anchor.mode == AnchorMode.DEFAULT) pivot ?: center else refWorld(el, m.anchor) ?: center)
                    .let { c -> com.subspace.stickerlab.data.GroupFx.wandered(m, tm)?.let { (x, y) -> PointF(c.x + x * s, c.y + y * s) } ?: c }
                val moved: PointF? = when (m.type) {
                    com.subspace.stickerlab.data.EffectType.BEND -> if (bendDone) null else {
                        bendDone = true
                        val l = MatrixMath.map(inv, q.x, q.y)
                        val turned = if (bone) {
                            // the closest bone carries it all the way
                            boneNow(elementId)?.let { pose -> MatrixMath.map(pose.bones[BoneSolver.closest(pose.tree, l.x, l.y, s)], l.x, l.y) }
                        } else onBone(elementId, l.x, l.y)
                        turned?.let { MatrixMath.map(st.world, it.x, it.y) }
                    }
                    com.subspace.stickerlab.data.EffectType.FISHEYE -> {
                        val k = CoreMore.bulge(m, tm)
                        if (kotlin.math.abs(k) < 0.01f) null else {
                            val e = if (k >= 0f) 1f + 1.5f * k else 1f / (1f + 1.5f * -k)
                            unwarp(Warp.BULGE, q, ctr, max(2f, m.p("radius") * radius), e, 0f, 0f, m.i("form"))
                        }
                    }
                    com.subspace.stickerlab.data.EffectType.TWIRL -> {
                        val deg = CoreMore.twist(m, tm)
                        if (kotlin.math.abs(deg) < 0.5f) null else unwarp(Warp.TWIRL, q, ctr, max(2f, m.p("radius") * radius), deg, 0f, 0f, m.i("form"))
                    }
                    com.subspace.stickerlab.data.EffectType.RIPPLE -> {
                        val amp = m.p("amount") * 0.03f * s
                        if (amp < 0.2f) null else unwarp(Warp.RIPPLE, q, ctr, max(2f, m.p("radius") * radius), amp, max(2f, m.p("length") * s), m.i("speed") * tm + m.p("phase"), m.i("form"), m.p("even"))
                    }
                    com.subspace.stickerlab.data.EffectType.WAVE -> wave(m, q, tm, center, b)
                    else -> null
                }
                if (moved != null) {
                    // a see-through effect moves the point only part of the way
                    val o = m.opacity.coerceIn(0f, 1f)
                    q = PointF(q.x + (moved.x - q.x) * o, q.y + (moved.y - q.y) * o)
                }
            }
            return q
        } finally {
            busyNow.remove(elementId)
        }
    }

    /** The other way ([stick] undone): the frame point that [stick] carries to [p]. */
    fun unstick(elementId: String, p: PointF): PointF = solve2(p) { x, y -> stick(elementId, PointF(x, y)) }

    /** Where a remap warp ([Warp.source]: from where each pixel takes its color) puts the pixel at [p]. */
    private fun unwarp(kind: Int, p: PointF, c: PointF, radius: Float, a: Float, b: Float, cc: Float, form: Int = 0, even: Float = 0f): PointF {
        val out = FloatArray(2)
        // the pixel lands at d with source(d) = p
        return solve2(p) { x, y -> if (Warp.source(kind, x, y, c.x, c.y, radius, a, b, cc, out, form, even)) PointF(out[0], out[1]) else PointF(x, y) }
    }

    /**
     * The point x with f(x) = [target] (Newton steps, the slope measured; halved while a step makes
     * it worse). Starts at [target] itself: the warps here move points by a bit, not across the frame.
     */
    private fun solve2(target: PointF, f: (Float, Float) -> PointF): PointF {
        var x = target.x; var y = target.y
        var v = f(x, y)
        var err = kotlin.math.hypot(v.x - target.x, v.y - target.y)
        val h = 0.25f
        for (it in 0 until 24) {
            if (err < 0.01f) break
            val fx = f(x + h, y); val fy = f(x, y + h)
            val a = (fx.x - v.x) / h; val c = (fx.y - v.y) / h
            val b = (fy.x - v.x) / h; val d = (fy.y - v.y) / h
            val det = a * d - b * c
            val ex = target.x - v.x; val ey = target.y - v.y
            var sx: Float; var sy: Float
            if (kotlin.math.abs(det) < 1e-6f) { sx = ex; sy = ey } else { sx = (d * ex - b * ey) / det; sy = (-c * ex + a * ey) / det }
            var k = 1f
            var moved = false
            while (k > 1f / 64f) {
                val nv = f(x + sx * k, y + sy * k)
                val ne = kotlin.math.hypot(nv.x - target.x, nv.y - target.y)
                if (ne < err) { x += sx * k; y += sy * k; v = nv; err = ne; moved = true; break }
                k /= 2f
            }
            if (!moved) break
        }
        return PointF(x, y)
    }

    /** The Wave effect moves pixels along a sine (turned about the element for a free direction). */
    private fun wave(m: com.subspace.stickerlab.data.Effect, p: PointF, tm: Float, center: PointF, box: RectF): PointF? {
        val amp = m.p("amount") * 0.06f * s
        if (amp < 0.2f) return null
        val len = (0.08f + m.p("length") * 0.9f) * s
        val ph = TAU * m.i("speed") * tm
        var dir = m.i("dir")
        val rot = if (dir == 3) m.p("rot") else 0f
        if (dir == 3) dir = 0
        val r = Matrix().apply { setRotate(-rot, center.x, center.y) }
        val l = MatrixMath.map(r, p.x, p.y)
        val shape = m.i("shape"); val k = CoreMore.loose(CoreMore.hold(m.i("fix"), box), l.x, l.y)
        val dx = if (dir == 0 || dir == 2) amp * CoreMore.crest(shape, TAU * l.y / len + ph) * k else 0f
        val dy = if (dir == 1 || dir == 2) amp * CoreMore.crest(shape, TAU * l.x / len + ph + 1.1f) * k else 0f
        return MatrixMath.map(MatrixMath.inverse(r), l.x + dx, l.y + dy)
    }

    /**
     * Local point ([x], [y], pixels) carried by the closest bone of [elementId]'s bone system as its Bend /
     * Jiggle effect turns it now; null = no bone system, no effect on, or the bone system is being solved already.
     */
    fun onBone(elementId: String, x: Float, y: Float): PointF? {
        val pose = boneNow(elementId) ?: return null
        // the same blend of bones as the bent picture: the point moves with the picture under it
        val wt = FloatArray(pose.tree.size + 1)
        pose.weights(x, y, s, wt)
        var dx = 0f; var dy = 0f
        for (b in pose.tree.indices) {
            if (wt[b] <= 0f) continue
            val q = MatrixMath.map(pose.bones[b], x, y)
            dx += (q.x - x) * wt[b]; dy += (q.y - y) * wt[b]
        }
        pose.grid?.let { g -> FloatArray(2).let { g.shift(x, y, s, it); dx += it[0]; dy += it[1] } }
        return PointF(x + dx, y + dy)
    }

    /** [elementId]'s bone system as its Bend / Jiggle effect turns it now (local pixels); null = no bone system or no effect on. */
    fun boneNow(elementId: String): BoneNow? {
        boneNows[elementId]?.let { return it.takeIf { r -> r !== NO_RIG } }
        val st = state(elementId) ?: return null
        val el = st.el
        val m = el.mods.firstOrNull { it.on && it.type == com.subspace.stickerlab.data.EffectType.BEND }
        val plan = if (m == null) BonePlan(emptyList(), null) else BoneSkin.plan(st, s)
        val tree = plan.tree; val skin = plan.skin
        // the Bone Editor's live physics, instead of the solved swing
        base.livePose?.takeIf { it.elementId == elementId && m != null && it.angles.size == tree.size }?.let { lp ->
            return BoneNow(tree, Jiggle.pose(tree, lp.angles, s, lp.stretch), m!!.p("smooth"), skin, lp.grid).also { boneNows[elementId] = it }
        }
        val sol = if (m == null || tree.isEmpty()) null else BoneSolver.solve(this, el, m, plan)
        // (not kept while the bone system is being solved: that answer is only "rigid for now")
        if (sol == null) { if (BoneSolver.solving) return null; boneNows[elementId] = NO_RIG; return null }
        val keyed = el.boneSystem.anim.takeIf { it.active }
        val ang = Jiggle.at(sol.angles, t).let { a -> if (keyed == null) a else Jiggle.sum(a, plan.angles(keyed, t)) }
        val str = Jiggle.at(sol.stretch, t).let { a -> if (keyed == null) a else Jiggle.sum(a, plan.stretches(keyed, t)) }
        return BoneNow(tree, Jiggle.pose(tree, ang, s, str), m!!.p("smooth"), skin, sol.grid?.at(t)).also { boneNows[elementId] = it }
    }

    private val boneNows = HashMap<String, BoneNow>()

    /** For the finger, on the main thread: does not wait for a Grid physics net that is not worked out yet ([GridPhysics.extend]). */
    var quick = false

    /** The other way ([onBone] undone): where to put an anchor on a bone so it shows at local point ([x], [y]) now. */
    fun offBone(elementId: String, x: Float, y: Float): PointF {
        var p = PointF(x, y)
        // a few rounds: the closest bone depends on the rest position being looked for
        repeat(3) {
            val q = onBone(elementId, p.x, p.y) ?: return p
            p = PointF(p.x + (x - q.x), p.y + (y - q.y))
        }
        return p
    }

    /** Frame position of an effect's anchor on [el] (null = the effect's default). */
    fun refWorld(el: Element, ref: AnchorRef): PointF? = when (ref.mode) {
        AnchorMode.DEFAULT -> null
        AnchorMode.CUSTOM -> MatrixMath.map(anchorMatrix(el.id, ref.followMove, ref.followScale, ref.followRotate), ref.x * s, ref.y * s)
        AnchorMode.NAMED -> anchorWorld(ref.anchorId)
    }

    /** Bounds of an element in the frame. */
    fun bounds(st: ElementState): RectF {
        val r = RectF(-st.hw, -st.hh, st.hw, st.hh)
        if (st.hw <= 0f && st.hh <= 0f) r.inset(-s * 0.1f, -s * 0.1f)
        st.world.mapRect(r)
        return r
    }

    /** Center of an element in the frame. */
    fun center(id: String): PointF? = state(id)?.let { MatrixMath.map(it.world, 0f, 0f) }
}

/**
 * Draws single frames of a scene: the backdrop, then every element (image or particle
 * system) on its own layer with its motion and its stack of visual effects.
 *
 * Two ways to draw, the same scene code for both: on the GPU ([GpuFx]: every layer a render node,
 * the effects as shaders and GPU blurs, the whole frame drawn in one pass, then read back) or on
 * the CPU (software bitmaps; the reference the unit tests check, and the fallback when the GPU is
 * off, fails, or for small frames where it does not pay). Preview, thumbnails and exports go
 * through the same code. One instance per thread ([size]² frames).
 */
class FrameRenderer(
    val size: Int,
    /** Fixed room around the frame for elements with copies (tests); null = as much as they need. */
    private val fixedPad: Int? = null,
    /** Allow the GPU (still only when [GpuFx.available] and the frame is big enough to pay off). */
    private val allowGpu: Boolean = true,
    /** The GPU nodes of the frame this renderer draws into (the camera's ghosts share their owner's). */
    shared: NodePool? = null,
    /** Keep finished element layers on the GPU for later frames ([LayerCache]; the editor's preview). */
    private val keepLayers: Boolean = false,
    /** Exact distortions ([ShaderChain]): exports; the preview only when set in Settings. */
    private val exact: Boolean = false,
    /** Its frames are only shown, never read: they may stay on the GPU as hardware bitmaps ([GpuFast.frames]; the editor's preview). */
    private val onScreen: Boolean = false,
) {
    private val chainMode: Boolean get() = exact || ShaderChain.preview

    /** The live preview: does not wait for the Buffer passes ([Buffers]), draws with what there is. */
    var draftBuffers = false

    /** Told how far the Buffer passes this renderer runs are, and asked if they are still of use. */
    var buffersWatch: Buffers.Watch? = null

    /**
     * [el] is drawn as a [ShaderChain] first (on the GPU): a Background (no old pattern of its
     * own) always, an image / text / shape without moving letters in [chainMode], with effects; not when its effects
     * as they are now already failed to chain ([chainFailed]).
     */
    private fun chainable(el: Element): Boolean {
        val ok = when (el.kind) {
            // always: a background's layer changes every frame anyway, and as a shader it needs
            // no room around the frame however the camera moves or zooms
            ElementKind.BACKGROUND -> !el.pattern.on
            // the preview keeps image layers (cheaper) unless set otherwise
            ElementKind.IMAGE, ElementKind.TEXT, ElementKind.SHAPE, ElementKind.TEXTURE -> chainMode && textMods(el).isEmpty()
            else -> false
        }
        if (!ok) return false
        val active = activeMods(el)
        return active.isNotEmpty() && chainFailed[el.id] != active.hashCode()
    }

    /** Elements whose effects (by their hash) did not chain: drawn (and kept) as pictures without trying again. */
    private val chainFailed = HashMap<String, Int>()

    private val layer by lazy { Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888) }
    private val mods by lazy { EffectRenderer(size, size) }
    private val particles by lazy { ParticleDrawer(size.toFloat()) }
    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val patternPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val layerPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    /** GPU: the nodes of the frame being recorded, and the effects per layer size. */
    private val nodes = shared ?: NodePool()
    private val ownsNodes = shared == null
    private val gpuEffects = HashMap<Int, GpuEffects>()
    private fun gpuEffects(edge: Int) = gpuEffects.getOrPut(edge) { GpuEffects(edge, edge, nodes) }.also { it.sheet = sheet }

    /** What the cells of the sheet being recorded share ([renderSheet]); null = a single frame. */
    private var sheet: BlendSheet? = null

    /** True when this frame is drawn on the GPU. */
    private val gpu: Boolean get() = allowGpu && size >= minGpu && GpuFx.available

    /**
     * Room around the frame for elements with copies (afterimage, trail, motion blur): the copies
     * move the element's finished layer to where it was, so what is outside the frame now must
     * still be in the layer, else copies coming into the frame show a straight cut. The room
     * grows (in quarter frames, up to a frame on each side) when an element needs more, see [reach].
     */
    private var pad = -1
    private var padLayer: Bitmap? = null
    private var padMods: EffectRenderer? = null
    /** The most room an element asked for in the frame being rendered (see [shrinkRoom]). */
    private var frameRoom = 0
    /** Frames in a row that needed less room than there is. */
    private var smallFrames = 0

    /** [need] pixels rounded up to eighth frames (fewer reallocations while values change). */
    private fun roomFor(need: Int, most: Int = size): Int {
        val q = max(1, size / 8)
        return (((need + q - 1) / q) * q).coerceIn(q, max(q, most))
    }

    /** The padded layer and its effects, with at least [need] pixels of room on each side. */
    private fun padded(need: Int, most: Int = size): Triple<Bitmap, EffectRenderer, Int> {
        val want = fixedPad ?: roomFor(need, most)
        frameRoom = max(frameRoom, want)
        if (padLayer == null || (if (fixedPad != null) want != pad else want > pad)) {
            pad = want
            padLayer = Bitmap.createBitmap(size + 2 * pad, size + 2 * pad, Bitmap.Config.ARGB_8888)
            padMods = EffectRenderer(size + 2 * pad, size + 2 * pad)
        }
        return Triple(padLayer!!, padMods!!, pad)
    }

    /** GPU: the room for [need] pixels; layers stay within [MAX_GPU_LAYER] (textures have a size limit). */
    private fun gpuPad(need: Int): Int = (fixedPad ?: roomFor(need, max(size, need))).coerceAtMost(max(0, (MAX_GPU_LAYER - size) / 2))

    /**
     * Gives back room nobody needs any more: every effect of an element with copies runs on the
     * padded layer, so a layer once grown for a far afterimage (e.g. while dragging a slider)
     * would slow every later frame. After a dozen frames that needed less, it is dropped (and
     * made again at the size then needed).
     */
    private fun shrinkRoom() {
        if (fixedPad != null || padLayer == null) return
        if (frameRoom < pad) {
            if (++smallFrames >= 12) { padLayer = null; padMods = null; pad = -1; smallFrames = 0 }
        } else smallFrames = 0
        frameRoom = 0
    }

    /**
     * How far outside the frame an element with copies can have content the copies bring into
     * the frame: what sticks out of the frame now, an eighth of the frame for the copies' own
     * movement, the spread of effects (glow, outline, afterimage offsets… see [EffectReach]),
     * and copies of copies (trail after afterimage…).
     */
    private fun reach(active: List<com.subspace.stickerlab.data.Effect>, b0: RectF): Int {
        val s = size.toFloat()
        // bones warp the element's box with room around it (see the Bones effect)
        val b = if (active.any { it.type == com.subspace.stickerlab.data.EffectType.BEND }) bendArea(b0) else b0
        val half = max(b.width(), b.height()) / 2
        var r = stickOut(b) + 0.12f * s + EffectReach.of(active, s, half)
        if (EffectReach.deep(active).count { it.on && it.type in COPIES } > 1) r += 0.5f * s
        return kotlin.math.ceil(r).toInt()
    }

    /** How far box [b] sticks out of the frame (0 = inside it). */
    private fun stickOut(b: RectF): Float { val s = size.toFloat(); return maxOf(0f, -b.left, -b.top, b.right - s, b.bottom - s) }

    /**
     * Room an element with box [b] needs so its effects [active] find the picture sticking out of
     * the frame that they spread or move into it ([EffectReach]): no further out than it sticks
     * out, nor than they reach. 0 = they bring nothing in (inside the frame, or effects in place).
     */
    private fun spreadRoom(active: List<com.subspace.stickerlab.data.Effect>, b: RectF, seed: Int): Int {
        val out = stickOut(b)
        if (out <= 0f) return 0
        val s = size.toFloat()
        // (what they spread, and what those that bend and move the picture read)
        val read = SampleReach.of(active, { SampleReach.Area(b.centerX() / s, b.centerY() / s, max(b.width(), b.height()) / 2 / s, RectF(b.left / s, b.top / s, b.right / s, b.bottom / s), seed) })
        val r = kotlin.math.min(out, EffectReach.of(active, s, max(b.width(), b.height()) / 2) + read * s)
        // under a pixel: nothing to see
        return if (r < 1f) 0 else ceil(r + 1f).toInt()
    }

    /** The area the Bones effect warps around an element with bounds [b] (as in its renderer). */
    private fun bendArea(b: RectF) = RectF(b).apply { inset(-b.width() * 0.35f - 4f, -b.height() * 0.35f - 4f) }

    /**
     * True when [el]'s bones warp an area reaching past the frame: the picture out there must be
     * drawn too (room around the layer), or a bone swinging it into view leaves a hard cut.
     */
    private fun bendsPastFrame(el: Element, active: List<com.subspace.stickerlab.data.Effect>, b: RectF): Boolean {
        if (el.boneSystem.bones.isEmpty() || active.none { it.type == com.subspace.stickerlab.data.EffectType.BEND }) return false
        val a = bendArea(b)
        val s = size.toFloat()
        return a.left < 0f || a.top < 0f || a.right > s || a.bottom > s
    }

    /** Renders frame [index] into a new bitmap. */
    fun render(src: ImageSource, doc: AnimDoc, index: Int, frames: Int = doc.output.frames, cameraView: Boolean = true): Bitmap {
        val t = index / frames.coerceAtLeast(1).toFloat()
        val up = Migration.upgrade(doc)
        return Buffers.during(this, src, up, t, cameraView) { renderNew(src, up, t, cameraView) }
    }

    /**
     * The finished frame at loop time [t] left on the GPU as a hardware bitmap when it can be (else a
     * software one): for whoever draws it on ([GpuVideo]). To be recycled by them.
     */
    fun picture(src: ImageSource, doc0: AnimDoc, t: Float): Bitmap {
        val doc = Migration.upgrade(doc0)
        return Buffers.during(this, src, doc, t, true) {
            NodePictures.around({ id -> doc.element(id)?.let { el -> runCatching { src.get(el)?.bitmap }.getOrNull() } }) {
                (if (gpu) gpuFrame(src, doc, t, cameraFx = true, cameraView = true, show = true) else null)
                    ?: Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { renderCpu(src, doc, com.subspace.stickerlab.data.FakeTime.global(doc, t), it, cameraFx = true, cameraView = true) }
            }
        }
    }

    private fun renderNew(src: ImageSource, doc: AnimDoc, t: Float, cameraView: Boolean): Bitmap {
        // on the GPU the frame read back is handed out as it is (no second copy)
        if (gpu) gpuFrame(src, doc, t, cameraView, cameraView, show = onScreen && GpuFast.frames)?.let { return it }
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        render(src, doc, t, out, cameraFx = cameraView, cameraView = cameraView)
        return out
    }

    /** The frame drawn on the GPU into a new bitmap; null = the GPU failed (now off: draw on the CPU). */
    private fun gpuFrame(src: ImageSource, doc: AnimDoc, t: Float, cameraFx: Boolean, cameraView: Boolean, show: Boolean = false): Bitmap? = ShaderPool.frame {
        try {
            // whole-scene Fake time: the frame's own time turned
            renderGpu(src, doc, com.subspace.stickerlab.data.FakeTime.global(doc, t), cameraFx, cameraView, show)
        } catch (e: Throwable) {
            GpuFx.fail(e)
            null
        } finally {
            if (ownsNodes) nodes.reset()
        }
    }

    /**
     * Frame [index] of each of [docs] (the same scene, differing only in the blend of effect
     * [shared].modId) as the cells of one picture, [columns] in a row, [gap] pixels between them:
     * recorded together, drawn on the GPU in one pass and read back once (see [BlendSheet]).
     * However small the frames. Null = not done (no GPU): render them one by one.
     */
    fun renderSheet(
        src: ImageSource, docs: List<AnimDoc>, index: Int, frames: Int, columns: Int, gap: Int, shared: BlendSheet,
        cameraView: Boolean = true, alive: () -> Boolean = { true },
    ): Bitmap? {
        if (!allowGpu || !GpuFx.available || docs.isEmpty()) return null
        val t = index / frames.coerceAtLeast(1).toFloat()
        val all = docs.map { Migration.upgrade(it) }
        val step = size + gap
        val cols = columns.coerceIn(1, all.size)
        val rows = (all.size + cols - 1) / cols
        fun cell(d: AnimDoc) = recordFrame(src, d, com.subspace.stickerlab.data.FakeTime.global(d, t), cameraFx = cameraView, cameraView = cameraView)
        fun <T> frame(block: () -> T): T = NodePictures.around({ id -> all[0].element(id)?.let { el -> runCatching { src.get(el)?.bitmap }.getOrNull() } }) {
            ShaderPool.frame { try { block() } finally { if (ownsNodes) nodes.reset() } }
        }
        val whole = if (!sheetsTogether) null else frame {
            sheet = shared
            try {
                val at = GpuFx.drawn.get()!![0]
                val cells = ArrayList<NodeLayer>()
                for (d in all) {
                    cells += cell(d)
                    // an effect read a picture back: that left the nodes it was made of empty ([GpuFx.drawn]), also
                    // those the other cells draw, which came out blank or without a layer
                    if (GpuFx.drawn.get()!![0] != at) { sheetsTogether = false; break }
                }
                if (!sheetsTogether) null else GpuFx.render(cols * step - gap, rows * step - gap) { c ->
                    cells.forEachIndexed { k, one -> one.draw(c, (k % cols * step).toFloat(), (k / cols * step).toFloat(), null) }
                }
            } catch (e: Throwable) {
                // only the sheet failed: the preview keeps its GPU
                android.util.Log.w("StickerLabPerf", "sheet not drawn", e)
                null
            } finally {
                sheet = null
                gpuEffects.values.forEach { it.sheet = null }
            }
        }
        if (whole != null) { sheetsTogether = true; return whole }
        // each cell a frame of its own, as the preview draws it
        val out = Bitmap.createBitmap(cols * step - gap, rows * step - gap, Bitmap.Config.ARGB_8888)
        val oc = Canvas(out)
        all.forEachIndexed { k, d ->
            if (!alive()) return null
            val one = try { frame { cell(d).let { l -> GpuFx.render(size, size) { c -> l.draw(c, 0f, 0f, null) } } } } catch (e: Throwable) {
                android.util.Log.w("StickerLabPerf", "sheet cell not drawn", e)
                null
            } ?: return null
            oc.drawBitmap(one, (k % cols * step).toFloat(), (k / cols * step).toFloat(), null)
        }
        return out
    }

    /** The scene's effects leave the cells of a sheet whole when drawn together ([renderSheet]); tried again by a new sheet ([newSheet]). */
    private var sheetsTogether = true
    /** The next [renderSheet] is of another scene. */
    fun newSheet() { sheetsTogether = true }

    /** One picture for every image (tests, single-image previews). */
    fun render(p: PreparedImage, doc: AnimDoc, index: Int, frames: Int = doc.output.frames): Bitmap =
        render({ p }, Migration.upgrade(doc), index, frames)

    fun render(p: PreparedImage, doc: AnimDoc, t: Float, out: Bitmap) = render({ p }, Migration.upgrade(doc), t, out)

    /** Renders loop time [t] (0..1) into [out] ([size]²). */
    fun render(src: ImageSource, doc0: AnimDoc, t: Float, out: Bitmap) = render(src, doc0, t, out, cameraFx = true, cameraView = true)

    /** [cameraView] = through the camera (its motion and effects, as exported); false = the scene as it is. */
    fun render(src: ImageSource, doc0: AnimDoc, t: Float, out: Bitmap, cameraView: Boolean) =
        render(src, doc0, t, out, cameraFx = cameraView, cameraView = cameraView)

    /** The scene for the camera's effects: everything drawn, before the camera's effects. */
    private val scene by lazy { Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888) }
    /** Renders other loop times of the scene for the camera's copies (trail, motion blur…); on the GPU into the same frame. */
    private val ghost by lazy { FrameRenderer(size, fixedPad, allowGpu, nodes, keepLayers, exact).also { it.over = over } }

    /**
     * Room drawn around the frame for camera effects that read past it ([SampleReach]): this
     * renderer's [size] is the frame ([inner]) and [over] px on each side, the scene is seen that
     * much wider, and the frame is cut out of the camera's finished picture.
     */
    private var over = 0
    private val inner get() = size - 2 * over
    private val wider = HashMap<Int, FrameRenderer>()

    /** The renderer for camera effects [camFx]: one with the room they read past the frame; this one when they read none. */
    private fun forCamera(camFx: List<com.subspace.stickerlab.data.Effect>): FrameRenderer {
        if (over != 0 || camFx.isEmpty()) return this
        val need = SampleReach.of(camFx, { SampleReach.Area.frame(AnimDoc.CAMERA_ID.hashCode()) })
        // (in steps, so a slider dragged does not make a new one each time)
        val px = ceil(need * size / 16f).toInt() * 16
        if (px <= 0) return this
        return wider.getOrPut(px) { FrameRenderer(size + 2 * px, fixedPad, allowGpu, nodes, false, exact).also { it.over = px } }
    }

    /** [view] of the scene as drawn here: with room around the frame, the frame's picture lies in the middle. */
    private fun widened(view: Matrix?): Matrix? = if (over == 0) view
    else Matrix(view ?: Matrix()).apply { postScale(inner / size.toFloat(), inner / size.toFloat(), size / 2f, size / 2f) }

    /**
     * [cameraFx] = apply the camera's effects (off for the camera's own ghosts); [cameraView] =
     * look through the moving camera (backgrounds stay: they fill the frame).
     */
    private fun render(src: ImageSource, doc0: AnimDoc, t: Float, out: Bitmap, cameraFx: Boolean, cameraView: Boolean) {
        val doc = Migration.upgrade(doc0)
        // Picture nodes of Node effects read other elements' pictures
        Buffers.during(this, src, doc, t, cameraView) {
            NodePictures.around({ id -> doc.element(id)?.let { el -> runCatching { src.get(el)?.bitmap }.getOrNull() } }) {
                renderIn(src, doc, t, out, cameraFx, cameraView)
            }
        }
    }

    /** A renderer of its own for the Buffer passes: on the CPU, the same whoever asks. */
    fun forBuffers() = FrameRenderer(size, allowGpu = false)

    /** [doc] with its animated values as they are at loop time [t]. */
    internal fun evaluated(src: ImageSource, doc: AnimDoc, t: Float): AnimDoc = evalAt(doc, src, t).doc

    /** What the Buffer write nodes of [doc] store at loop time [t] ([size]² each, in frame coordinates). */
    fun bufferPass(src: ImageSource, doc: AnimDoc, t: Float, cameraView: Boolean, writes: (Element) -> List<Buffers.Write> = Buffers::writes): Map<String, Bitmap> {
        val out = HashMap<String, Bitmap>()
        NodePictures.around({ id -> doc.element(id)?.let { el -> runCatching { src.get(el)?.bitmap }.getOrNull() } }) {
            grabbing(src, doc, t, cameraView, gpu = false, copies = false) { grabs ->
                val ev = evalAt(doc, src, t)
                for (el in ev.doc.elements) for (w in writes(el)) {
                    TrailStack.placing.get()?.name = w.name
                    val st = ev.state(el.id) ?: continue
                    val (layer, pad) = drawElementNow(ev, st.drawnAs(w.el), t, false) ?: continue
                    out[w.name] = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { layer.draw(Canvas(it), -pad, -pad, null) }
                    shrinkRoom()
                }
                val cam = writes(ev.doc.camera)
                if (cam.isNotEmpty()) {
                    val scene = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                    val drawn = drawScene(Canvas(scene), src, doc, t, cameraView, gpu = false, target = scene)
                    for (w in cam) {
                        TrailStack.placing.get()?.name = w.name
                        val pic = scene.copy(Bitmap.Config.ARGB_8888, true)
                        val ctx = cameraContext(drawn, BitmapLayer(pic), t) { _, _, _ -> }
                        grabs.camera(w.el.mods, ctx)
                        mods.apply(com.subspace.stickerlab.data.Masks.paired(w.el.mods.filter { it.on }), ctx)
                        out[w.name] = pic
                    }
                }
            }
        }
        return out
    }

    private fun renderIn(src: ImageSource, doc: AnimDoc, t: Float, out: Bitmap, cameraFx: Boolean, cameraView: Boolean) {
        if (gpu) {
            gpuFrame(src, doc, t, cameraFx, cameraView)?.let { bmp ->
                val fc = Canvas(out)
                fc.drawColor(0, PorterDuff.Mode.CLEAR)
                fc.drawBitmap(bmp, 0f, 0f, null)
                bmp.recycle()
                return
            }
        }
        renderCpu(src, doc, com.subspace.stickerlab.data.FakeTime.global(doc, t), out, cameraFx, cameraView)
    }

    /** The camera's effects, if they apply (as at [t]: the scene's evaluation there, which drawing it uses again). */
    private fun cameraFx(src: ImageSource, doc: AnimDoc, t: Float, cameraFx: Boolean) = (if (!doc.moves && !com.subspace.stickerlab.data.Masks.onCamera(doc) && !SourceNodes.used(doc.camera)) doc.camera else evalAt(doc, src, t).doc.camera).let { cam ->
        if (!cameraFx || !cam.visible) emptyList() else com.subspace.stickerlab.data.Masks.paired(listOfNotNull(cam.adjustMod()) + cam.mods.filter { it.on && cam.fxOn && !CameraMoves.folds(it) })
    }

    /** The camera's effects context on the finished scene [layer]. */
    private fun elementNow(ev: SceneEval, el: Element): ElementNow {
        val shown = ev.doc.elements.filter { ev.doc.shown(it) }
        return ElementNow(el.id, shown.indexOfFirst { it.id == el.id }.coerceAtLeast(0), shown.size) { tt ->
            val e = if (tt == ev.t) ev else SceneEval(ev.base, tt, ev.size, ev.source, ev, ev.warped)
            val st = e.state(el.id) ?: return@ElementNow null
            ElementNow.values(st.world, st.rest, st.hw, st.hh, e.s, e.doc.opacityOf(st.el))
        }
    }

    private fun cameraContext(ev: SceneEval, layer: Layer, t: Float, drawBase: (Float, Canvas, Paint) -> Unit): EffectContext {
        val s = inner.toFloat()
        val o = over.toFloat()
        val cam = ev.doc.camera
        val frame = RectF(o, o, o + s, o + s)
        val moved = widened(null)
        return EffectContext(
            size, size, t, s, layer, PointF(o + s / 2, o + s / 2), s / 2, frame,
            anchor = { ref -> ev.refWorld(cam, ref)?.let { p -> moved?.let { m -> MatrixMath.map(m, p.x, p.y) } ?: p } },
            drawBase = drawBase,
            seed = cam.id.hashCode(),
            pivot = if (cam.pivot.on) PointF(o + cam.pivot.x * s, o + cam.pivot.y * s) else null,
            frame = frame,
        ).also { it.element = ElementNow(cam.id) }
    }

    private fun renderCpu(src: ImageSource, doc: AnimDoc, t: Float, out: Bitmap, cameraFx: Boolean, cameraView: Boolean) {
        val camFx = cameraFx(src, doc, t, cameraFx)
        forCamera(camFx).let { if (it !== this) return it.renderCpu(src, doc, t, out, cameraFx, cameraView) }
        val into = if (camFx.isEmpty() || out.width != inner || out.height != inner) out else scene
        grabbing(src, doc, t, cameraView, gpu = false) { grabs ->
        val oc = Canvas(into)
        oc.drawColor(0, PorterDuff.Mode.CLEAR)
        wantDepth = into === scene && DepthFx.wanted(camFx)
        val trace = FrameTrace.now.get()
        // (the frame itself, or the whole scene once more for an effect)
        val traced = if (trace == null || trace.steps.isEmpty() && trace.root.children.isEmpty()) null else trace.begin(FrameTrace.Kind.SCENE, null, time = t)
        trace?.onto(into, if (into === scene) RectF(over.toFloat(), over.toFloat(), (over + inner).toFloat(), (over + inner).toFloat()) else RectF(0f, 0f, into.width.toFloat(), into.height.toFloat()))
        try {
        val ev = drawScene(oc, src, doc, t, cameraView, gpu = false, target = into.takeIf { it.width == size && it.height == size })
        shrinkRoom()
        if (into === scene) {
            // the camera's effects on the finished picture
            val ctx = cameraContext(ev, BitmapLayer(scene), t) { tt, c, paint ->
                val tmp = Bitmap.createBitmap(inner, inner, Bitmap.Config.ARGB_8888)
                ghost.renderCpu(src, doc, tt, tmp, cameraFx = false, cameraView = true)
                c.drawBitmap(tmp, over.toFloat(), over.toFloat(), paint)
                tmp.recycle()
            }
            grabs.camera(camFx, ctx)
            ctx.depth = depthSource(ev, cameraView, gpu = false)
            mods.apply(camFx, ctx)
            val fc = Canvas(out)
            fc.drawColor(0, PorterDuff.Mode.CLEAR)
            fc.drawBitmap(scene, -over.toFloat(), -over.toFloat(), null)
        }
        } finally { traced?.let { trace?.end(it) } }
        }
    }

    /** The whole frame recorded into render nodes, drawn on the GPU in one pass, read back into a new bitmap. */
    private fun renderGpu(src: ImageSource, doc: AnimDoc, t: Float, cameraFx: Boolean, cameraView: Boolean, show: Boolean = false): Bitmap = FramePerf.time("frame (gpu) $size") {
        if (show) {
            val f = recordFrame(src, doc, t, cameraFx, cameraView)
            val shown = FramePerf.time("gpu submit") { GpuFx.frame(f.node, size, size) }
            if (shown != null) {
                if (ownsNodes) FramePerf.frameDone()
                return@time shown
            }
        }
        val frame = recordFrame(src, doc, t, cameraFx, cameraView)
        val out = FramePerf.time("gpu submit + read back") { GpuFx.flat(frame.node) { GpuFx.render(size, size) { c -> c.drawRenderNode(frame.node) } } } ?: throw IllegalStateException("GPU frame not drawn")
        if (ownsNodes) FramePerf.frameDone()
        out
    }

    /** Frames left in which grab writes are drawn for their readers instead of copied ([recordFrame]). */
    private var grabsApart = 0

    /**
     * The whole frame recorded into render nodes (drawn when its node is). A Grab write's picture is
     * the very node its element drew ([GrabScope.copied]); when something was drawn on the GPU after
     * it was read (an effect read back, a layer kept), that node may be empty: then the frame is
     * recorded again without copies, and so are the next ones for a while.
     */
    private fun recordFrame(src: ImageSource, doc: AnimDoc, t: Float, cameraFx: Boolean, cameraView: Boolean): NodeLayer {
        if (grabsApart > 0) grabsApart--
        else {
            val (frame, spoiled) = recordOnce(src, doc, t, cameraFx, cameraView, copies = true)
            if (!spoiled) return frame
            grabsApart = GRABS_APART
        }
        return recordOnce(src, doc, t, cameraFx, cameraView, copies = false).first
    }

    /** The frame, and whether a copied grab in it may have been lost ([GrabScope.spoiled]). */
    private fun recordOnce(src: ImageSource, doc: AnimDoc, t: Float, cameraFx: Boolean, cameraView: Boolean, copies: Boolean): Pair<NodeLayer, Boolean> {
        val camFx = FramePerf.time("camera fx list") { cameraFx(src, doc, t, cameraFx) }
        forCamera(camFx).let { if (it !== this) return it.recordOnce(src, doc, t, cameraFx, cameraView, copies) }
        val root = nodes.surface(inner, inner)
        // the camera's finished picture, when it is the frame as it is
        var whole: NodeLayer? = null
        val spoiled = grabbing(src, doc, t, cameraView, gpu = true, copies = copies) { grabs ->
        if (camFx.isEmpty()) {
            FramePerf.time("scene") { drawScene(root.canvas, src, doc, t, cameraView, gpu = true) }
        } else {
            val sc = nodes.surface(size, size)
            wantDepth = DepthFx.wanted(camFx)
            val ev = FramePerf.time("scene") { drawScene(sc.canvas, src, doc, t, cameraView, gpu = true) }
            FramePerf.time("camera fx") {
                val ctx = cameraContext(ev, sc.finish(), t) { tt, c, paint -> ghost.recordGhost(c, paint, src, doc, tt) }
                grabs.camera(camFx, ctx)
                ctx.depth = depthSource(ev, cameraView, gpu = true)
                // a scene with a background fills the frame: distortions repeat its edge instead of leaving it blank
                val made = EdgeClamp.around(size, size, fillsFrame(ev)) { gpuEffects(size).apply(camFx, ctx) }
                whole = (made as? NodeLayer)?.takeIf { GpuFast.flat && over == 0 && it.w == size && it.h == size }
                if (whole == null) made.draw(root.canvas, -over.toFloat(), -over.toFloat(), null)
            }
        }
        grabs.spoiled
        }
        val drawn = root.finish() as NodeLayer
        return (whole ?: drawn) to spoiled
    }

    /** GPU: the scene at loop time [tt] (no camera effects) drawn into [c] of the frame being recorded. */
    private fun recordGhost(c: Canvas, paint: Paint, src: ImageSource, doc: AnimDoc, tt: Float) {
        val s = nodes.surface(size, size)
        grabbing(src, doc, tt, cameraView = true, gpu = true, copies = false) { drawScene(s.canvas, src, doc, tt, cameraView = true, gpu = true) }
        s.finish().draw(c, 0f, 0f, paint)
    }

    /** The next [drawScene] also draws the depth picture ([depthLayer]). */
    private var wantDepth = false
    /** The depth picture being drawn along with the scene; null = none. */
    private var depthInto: Canvas? = null
    /** The depth picture of the last scene drawn with [wantDepth], with [GpuFx.drawn] then. */
    private var depthLayer: Pair<Layer, Int>? = null
    /** Draws the scene again for its depth picture ([depthSource]). */
    private val deepRenderer by lazy { FrameRenderer(size, fixedPad, allowGpu, nodes, keepLayers, exact) }
    private val depthPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    /**
     * The scene's depth picture for the camera's effects: every element filled with its depth over
     * white (far), drawn along with the scene. On the GPU it holds the very nodes the scene does: once
     * one was drawn on its own (an effect read the scene back) they are empty, and it is drawn anew.
     */
    private fun depthSource(ev: SceneEval, cameraView: Boolean, gpu: Boolean): () -> Layer? {
        var kept = depthLayer
        depthLayer = null
        return {
            val now = GpuFx.drawn.get()!![0]
            kept?.takeIf { !gpu || it.second == now }?.first ?: deepRenderer.run {
                wantDepth = true
                val sf: Surface = if (gpu) nodes.surface(size, size) else BitmapSurface(Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888))
                drawScene(sf.canvas, ev.source, ev.base, ev.t, cameraView, gpu)
                sf.finish()
                shrinkRoom()
                depthLayer?.first.also { depthLayer = null }?.also { kept = it to GpuFx.drawn.get()!![0] }
            }
        }
    }

    /** The element [drawScene] draws without its effects: the one whose effect reads the depth ([elementDepth]). */
    private var bare: String? = null
    /** Draws the scene for the depth pictures its elements' effects read ([elementDepth]). */
    private val elementDeep by lazy { FrameRenderer(size, fixedPad, allowGpu, nodes, keepLayers, exact) }

    /**
     * The depth picture of the scene of [ev] (or only of what is [below] element [id]) for an effect
     * of that element: put into its layer ([edge] big, with [o] room around the frame) so that each
     * pixel has the depth of what is seen there; [onScreen]: the effect works on the camera's picture.
     */
    private fun elementDepth(ev: SceneEval, id: String, below: Boolean, gpu: Boolean, edge: Int, o: Float, onScreen: Boolean = false): Layer? {
        if (DepthPicture.drawing.get() == true) return null
        val scope = GrabPass.current.get() as? GrabScope ?: return null
        DepthPicture.drawing.set(true)
        try {
            val r = elementDeep
            fun surface(n: Int): Surface = if (gpu) nodes.surface(n, n) else BitmapSurface(Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888))
            val got = grabbing(ev.source, ev.base, scope.time, scope.filmed, gpu, copies = false) {
                r.wantDepth = true
                r.bare = id
                val sf = surface(size)
                FrameTrace.now.get().part(FrameTrace.Kind.DEPTH, null) { r.drawScene(sf.canvas, ev.source, ev.base, scope.time, scope.filmed, gpu, until = if (below) id else null) }
                sf.finish()
                r.shrinkRoom()
                r.depthLayer?.first.also { r.depthLayer = null }
            } ?: return null
            val back = if (onScreen) null else scope.viewOf(id)?.let { MatrixMath.inverse(it) }
            if (edge == size && back == null) return got
            val sf = surface(edge)
            sf.canvas.drawColor(android.graphics.Color.WHITE)
            sf.canvas.translate(o, o)
            back?.let { sf.canvas.concat(it) }
            got.draw(sf.canvas, 0f, 0f, depthMove)
            return sf.finish()
        } finally { DepthPicture.drawing.set(false) }
    }

    private val depthMove = Paint(Paint.FILTER_BITMAP_FLAG)

    /**
     * [elementDepth] for [el]; an element drawn in copies ([NodeCopies]) reads the same picture in each:
     * it is the whole scene, drawn once for all of them (as a picture: nodes are empty once drawn).
     */
    private fun depthOnce(ev: SceneEval, el: Element, below: Boolean, gpu: Boolean, edge: Int, o: Float, onScreen: Boolean = false): Layer? {
        if (!gpu || NodeCopies.mark(el.mods).isEmpty() || DepthPicture.drawing.get() == true) return elementDepth(ev, el.id, below, gpu, edge, o, onScreen)
        val key = "${el.id}|${ev.t.toRawBits()}|$below|$edge|$o|$onScreen|${(GrabPass.current.get() as? GrabScope)?.let { "${it.filmed}${it.time.toRawBits()}" }}"
        nodes.depths[key]?.let { return it }
        val l = elementDepth(ev, el.id, below, true, edge, o, onScreen) as? NodeLayer ?: return null
        val pic = GpuFx.piece(l.node, l.w, l.h) ?: return l
        nodes.hold(pic.second, pic.first)
        return BitmapLayer(pic.second).also { nodes.depths[key] = it }
    }

    /** Draws stored pictures ([GrabPass]) while an effect of this renderer runs: one for each depth of grabs reading grabs. */
    private val grabbers = ArrayList<FrameRenderer>()

    private fun grabber(depth: Int): FrameRenderer {
        while (grabbers.size <= depth) grabbers += FrameRenderer(size, fixedPad, allowGpu, nodes, keepLayers, exact)
        return grabbers[depth]
    }

    /** [block] draws the scene [doc] at [t]: its Grab read nodes find the scene's grab writes. */
    private inline fun <T> grabbing(src: ImageSource, doc: AnimDoc, t: Float, cameraView: Boolean, gpu: Boolean, copies: Boolean = true, block: (GrabScope) -> T): T {
        val scope = GrabScope({ evalAt(doc, src, t) }, cameraView, gpu, copies)
        return GrabPass.around(scope) { block(scope) }
    }

    /**
     * The grab writes of the frame being drawn: copied from their element when it is drawn first
     * ([copies]), else drawn when read. On the CPU each once; on the GPU for every reader unless it
     * could be kept ([LayerCache]): a layer read back leaves the nodes it draws empty
     * ([GpuEffects.readPixels]), so a node shared by two readers could vanish from the other.
     */
    private inner class GrabScope(eval: () -> SceneEval, private val cameraView: Boolean, override val gpu: Boolean, private val copies: Boolean) : GrabPass.Lookup {
        private val ev by lazy(LazyThreadSafetyMode.NONE, eval)
        private val got = HashMap<String, Grabbed?>()
        private val readers by lazy(LazyThreadSafetyMode.NONE) { (ev.doc.elements.map { it.id } + ev.doc.camera.id).associateBy { it.hashCode() } }
        private var camFx: List<com.subspace.stickerlab.data.Effect>? = null
        private var camCtx: EffectContext? = null
        override var onScreen = false

        /** GPU: copies of nodes, with [GpuFx.drawn] when they were taken. */
        private val nodesOf = HashMap<String, Pair<Grabbed, Int>>()
        /** [GpuFx.drawn] when a copied node was read last; -1 = none was. */
        private var sharedAt = -1
        /** A copied node was read and nodes were drawn on the GPU after that: it may be empty. */
        val spoiled: Boolean get() = sharedAt >= 0 && GpuFx.drawn.get()!![0] != sharedAt

        /** What the scene's effects read, by name. */
        private val readNames by lazy(LazyThreadSafetyMode.NONE) {
            (ev.doc.elements + ev.doc.camera).flatMapTo(HashSet()) { com.subspace.stickerlab.data.Grabs.read(it.mods) }
        }

        /** What was drawn below an element (by id) as the frame shows it, with [GpuFx.drawn] when it was taken. */
        private val belowOf = HashMap<String, Pair<Layer, Int>>()

        /** Whether the scene is seen through the camera. */
        val filmed: Boolean get() = cameraView
        val time: Float get() = ev.t

        /** The camera's view of the element [id] that reads a picture; null = the scene as it is. */
        fun viewOf(id: String): Matrix? = if (cameraView && id != ev.doc.camera.id) ev.grabView(id) else null

        override fun readerView(seed: Int): Matrix? = if (onScreen) null else readers[seed]?.let(::viewOf)?.let { MatrixMath.inverse(it) }

        /** The elements whose grab writes take the layers below them too, and are read. */
        private val takesBelow: Set<String> by lazy(LazyThreadSafetyMode.NONE) {
            if (readNames.isEmpty()) emptySet()
            else com.subspace.stickerlab.data.Grabs.sources(ev.doc)
                .filter { it.node.ref in readNames && com.subspace.stickerlab.data.Grabs.below(it.mod, it.node.id) && com.subspace.stickerlab.data.Grabs.past(it.mod, it.node.id) == null }.mapTo(HashSet()) { it.el.id }
                .also { s -> if (com.subspace.stickerlab.data.Grabs.BEFORE in readNames) ev.doc.elements.filterTo(ArrayList()) { com.subspace.stickerlab.data.Grabs.BEFORE in com.subspace.stickerlab.data.Grabs.read(it.mods) }.mapTo(s) { it.id } }
        }

        /** The elements before which [drawScene] hands over what is drawn so far ([takeBelow]). */
        val cuts: Set<String> get() = if (copies && GrabPass.busy.get()!!.isEmpty()) takesBelow else emptySet()

        fun takeBelow(id: String, layer: Layer) { belowOf[id] = layer to GpuFx.drawn.get()!![0] }

        /** What is drawn below element [id], as the camera shows it: taken while the scene is drawn ([takeBelow]), else drawn by [r]. */
        private fun belowNow(r: () -> FrameRenderer, id: String): Layer {
            val taken = belowOf[id]?.takeIf { (_, at) -> !gpu || GpuFx.drawn.get()!![0] == at }
            if (gpu && taken != null && sharedAt < 0) sharedAt = taken.second
            return taken?.first ?: r().drawBelow(ev, id, cameraView, gpu)
        }

        /** The scene as it was before element [id] ([com.subspace.stickerlab.data.Grabs.BEFORE]). */
        private fun sceneBefore(id: String): Grabbed? {
            if (id.isEmpty() || id == ev.doc.camera.id) return null
            val key = "$id/before"
            if (got.containsKey(key)) return got[key]
            val busy = GrabPass.busy.get()!!
            // (an element below that reads this one's picture: without it)
            val mark = "$key@${ev.t}"
            if (mark in busy || depthNow(busy) >= GrabPass.MAX_DEPTH) return null
            val screen = onScreen
            val at = busy.size
            busy += mark
            try {
                onScreen = false
                val f = size.toFloat()
                return Grabbed(belowNow({ grabber(at) }, id), 0f, RectF(0f, 0f, f, f)).also { if (!gpu) got[key] = it }
            } finally {
                onScreen = screen
                busy.removeAt(busy.size - 1)
            }
        }

        /** [g] (element [s]'s picture) over what is drawn below the element: a picture of the frame, as the camera shows it. */
        private fun withBelow(r: FrameRenderer, s: com.subspace.stickerlab.data.Grabs.Source, g: Grabbed): Grabbed {
            val f = size.toFloat()
            val below = belowNow({ r }, s.el.id)
            val sf: Surface = if (gpu) nodes.surface(size, size) else BitmapSurface(Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888))
            below.draw(sf.canvas, 0f, 0f, null)
            val p = Paint(Paint.FILTER_BITMAP_FLAG)
            p.alpha = (ev.doc.opacityOf(s.el) * g.alpha * 255).toInt()
            val mode = ontoScene(s.el)
            p.blendMode = blendOf(mode)
            if (MultiplyAdd.on(mode)) MultiplyAdd.draw(p) { g.inFrame(sf.canvas, f, true, it) } else g.inFrame(sf.canvas, f, true, p)
            return Grabbed(sf.finish(), 0f, RectF(0f, 0f, f, f))
        }

        /** [layer] (with [pad] room) as the picture of element [st] of [e]. */
        fun pictureOf(e: SceneEval, st: ElementState, layer: Layer, pad: Float): Grabbed {
            val id = st.el.id
            val view = if (cameraView) ev.grabView(id) else null
            val deep = if (!cameraView || st.depth == 0f || ev.cameraFov <= 0f) null
            else MatrixMath.inverse(ev.grabView(id, moved = false) ?: Matrix()).apply { postConcat(view ?: Matrix()) }
            return Grabbed(layer, pad, grabBox(e, st), restBox(ev.base, ev.source, st), st.wrapX, view, deep, st.fade)
        }

        /** Grab write [node] of effect [m] running in [ctx], when it is the one readers find by its name. */
        private fun sourceOf(ctx: EffectContext, m: com.subspace.stickerlab.data.Effect, node: String): com.subspace.stickerlab.data.Grabs.Source? {
            val name = m.graph?.node(node)?.ref?.takeIf { it in readNames } ?: return null
            val id = readers[ctx.seed] ?: return null
            return com.subspace.stickerlab.data.Grabs.find(ev.doc, name, id)?.takeIf { it.el.id == id && it.mod.id == m.id && it.node.id == node }
        }

        override fun wants(ctx: EffectContext, m: com.subspace.stickerlab.data.Effect, node: String): Boolean {
            // (not while a grab is drawn: that is the picture itself)
            if (!copies || GrabPass.busy.get()!!.isNotEmpty()) return false
            val s = sourceOf(ctx, m, node) ?: return false
            // (an earlier frame's picture is wanted)
            if (com.subspace.stickerlab.data.Grabs.past(s.mod, s.node.id) != null) return false
            // an element's effect on the camera's picture stores that, not the element in the scene
            return onScreen == (s.el.id == ev.doc.camera.id)
        }

        override fun copied(ctx: EffectContext, m: com.subspace.stickerlab.data.Effect, node: String, layer: Layer) {
            // drawn on the CPU inside a GPU frame, or the other way round: not the same picture
            if (gpu != (layer !is BitmapLayer || layer.bitmap.config == Bitmap.Config.HARDWARE)) return
            val s = sourceOf(ctx, m, node) ?: return
            val g = if (s.el.id == ev.doc.camera.id) Grabbed(layer, 0f, RectF(0f, 0f, size.toFloat(), size.toFloat())) else {
                val (e, st) = stateOf(ev, s.el) ?: return
                pictureOf(e, st, layer, ctx.frame.left)
            }
            val key = keyOf(s)
            if (gpu) nodesOf[key] = g to GpuFx.drawn.get()!![0] else got[key] = g
        }

        private fun keyOf(s: com.subspace.stickerlab.data.Grabs.Source) = "${s.el.id}/${s.mod.id}/${s.node.id}"

        /** From here on the camera's effects [fx] run on the finished scene ([ctx]). */
        fun camera(fx: List<com.subspace.stickerlab.data.Effect>, ctx: EffectContext) {
            onScreen = true
            camFx = fx
            // on the CPU they change the scene in place: a grab among them starts from the scene as it was
            camCtx = if (gpu || fx.none { m -> com.subspace.stickerlab.data.Grabs.nodes(m).graph?.nodes?.any { it.type == com.subspace.stickerlab.data.Grabs.STORE } == true }) ctx else ctx.withLayer(copied(ctx.layer))
        }

        override fun has(name: String, seed: Int): Boolean = com.subspace.stickerlab.data.Grabs.finds(ev.doc, name, readers[seed] ?: "").isNotEmpty()

        override fun grab(name: String, seed: Int, fit: Boolean): Grabbed? {
            if (name == com.subspace.stickerlab.data.Grabs.BEFORE) return sceneBefore(readers[seed] ?: "")
            if (com.subspace.stickerlab.data.Masks.isLayers(name)) return grabLayers(name, readers[seed] ?: "", fit)
            val s = com.subspace.stickerlab.data.Grabs.find(ev.doc, name, readers[seed] ?: "") ?: return null
            val past = com.subspace.stickerlab.data.Grabs.past(s.mod, s.node.id)
            // (a loop of one frame has no earlier one)
            return if (past == null || ev.base.output.frames < 2) grabNow(s) else grabPast(s, past, fit)
        }

        /** The whole layers [name] stands for, over one another, as see-through as they are in the scene. */
        private fun grabLayers(name: String, reader: String, fit: Boolean): Grabbed? {
            val key = "$name/$reader/$fit"
            if (got.containsKey(key)) return got[key]
            fun one(s: com.subspace.stickerlab.data.Grabs.Source): Grabbed? {
                val o = ev.doc.opacityOf(s.el)
                if (o <= 0f) return null
                return grabNow(s)?.let { Grabbed(it.layer, it.pad, it.bounds, it.rest, it.wrapX, it.view, it.deep, it.alpha * o) }
            }
            val all = com.subspace.stickerlab.data.Grabs.finds(ev.doc, name, reader)
            if (all.size <= 1) return all.firstOrNull()?.let(::one)
            // (what lies past the frame's edge is still there for a box)
            val pad = if (fit) size / 4 else 0
            val edge = size + 2 * pad
            val sf: Surface = if (gpu) nodes.surface(edge, edge) else BitmapSurface(Bitmap.createBitmap(edge, edge, Bitmap.Config.ARGB_8888))
            val c = sf.canvas
            c.translate(pad.toFloat(), pad.toFloat())
            val p = Paint(Paint.FILTER_BITMAP_FLAG)
            var box: RectF? = null; var rest: RectF? = null
            for (s in all) {
                val g = one(s) ?: continue
                p.alpha = (g.alpha * 255).roundToInt()
                if (fit) g.inScene(c, size.toFloat(), true, p) else g.inFrame(c, size.toFloat(), true, p)
                box = (box ?: RectF(g.bounds)).apply { union(g.bounds) }
                rest = (rest ?: RectF(g.rest)).apply { union(g.rest) }
            }
            val out = box?.let { Grabbed(sf.finish(), pad.toFloat(), it, rest!!) }
            // (nothing read while it is being drawn itself is kept: it may be there for others)
            if (!gpu && GrabPass.busy.get()!!.isEmpty()) got[key] = out
            return out
        }

        /** [s] is the camera's, or takes the layers below it: a picture of the frame. */
        private fun wholeFrame(s: com.subspace.stickerlab.data.Grabs.Source) = s.el.id == ev.doc.camera.id || com.subspace.stickerlab.data.Grabs.below(s.mod, s.node.id)

        /** What [s] stores in this frame. */
        private fun grabNow(s: com.subspace.stickerlab.data.Grabs.Source): Grabbed? {
            val key = keyOf(s)
            // (the camera holds every layer already)
            if (s.el.id != ev.doc.camera.id && wholeFrame(s)) return grabBelow(s, key)
            return grabAlone(s, key)
        }

        /** [age] frames earlier in the loop (which goes round). */
        private fun earlier(age: Int): Float {
            val n = ev.base.output.frames
            val f = ev.t * n
            val i = Math.round(f)
            if (kotlin.math.abs(f - i) < 1e-3f) return Math.floorMod(i - age, n) / n.toFloat()
            val t = ev.t - age / n.toFloat()
            return t - kotlin.math.floor(t)
        }

        /**
         * What [s] stored in earlier frames ([past]), drawn anew: nothing is kept from frame to frame,
         * so every frame of the loop can be drawn on its own and the loop has no seam. A picture that
         * reads its own last frame is followed a few frames back. [fit]: to be fitted to a box.
         */
        private fun grabPast(s: com.subspace.stickerlab.data.Grabs.Source, past: com.subspace.stickerlab.data.Grabs.Past, fit: Boolean): Grabbed? {
            val key = keyOf(s) + "/past/$fit"
            if (got.containsKey(key)) return got[key]
            val busy = GrabPass.busy.get()!!
            val inAll = busy.any { it.startsWith(GrabPass.PAST_ALL) }
            val whole = wholeFrame(s)
            if (busy.count { it.startsWith(GrabPass.PAST) } >= (if (inAll) 2 else if (whole) 3 else 8)) return null
            val n = ev.base.output.frames
            val g = if (!past.all || inAll) pastFrame(s, past.apart, GrabPass.PAST) else {
                // (a long loop: spread over all of it)
                val most = if (whole) GrabPass.MAX_PAST_SCENES else GrabPass.MAX_PAST
                val step = max(past.apart, ceil((n - 1f) / most).toInt())
                val ages = (step until n step step).toList()
                // what flies through the frame's edge is still there for a box
                val pad = if (fit && !whole) size / 4 else 0
                val edge = size + 2 * pad
                val sf: Surface = if (gpu) nodes.surface(edge, edge) else BitmapSurface(Bitmap.createBitmap(edge, edge, Bitmap.Config.ARGB_8888))
                val c = sf.canvas
                c.translate(pad.toFloat(), pad.toFloat())
                val p = Paint(Paint.FILTER_BITMAP_FLAG)
                var box: Grabbed? = null
                for ((i, age) in ages.withIndex().reversed()) {
                    val one = pastFrame(s, age, GrabPass.PAST_ALL) ?: continue
                    p.alpha = (one.alpha * (1f - past.fade * (i + 1f) / ages.size) * 255).toInt()
                    if (p.alpha > 0) if (fit) one.inScene(c, size.toFloat(), true, p) else one.inFrame(c, size.toFloat(), true, p)
                    box = one
                }
                box?.let { Grabbed(sf.finish(), pad.toFloat(), it.bounds, it.rest) }
            }
            if (!gpu) got[key] = g
            return g
        }

        /** What [s] stored [age] frames earlier; [mark]: noted in [GrabPass.busy] meanwhile. */
        private fun pastFrame(s: com.subspace.stickerlab.data.Grabs.Source, age: Int, mark: String): Grabbed? {
            val busy = GrabPass.busy.get()!!
            val r = grabber(busy.size)
            busy += mark + keyOf(s)
            try {
                return grabbing(ev.source, ev.base, earlier(age), cameraView, gpu, copies = false) { then ->
                    val s1 = com.subspace.stickerlab.data.Grabs.sources(then.ev.doc).firstOrNull { it.el.id == s.el.id && it.mod.id == s.mod.id && it.node.id == s.node.id } ?: return@grabbing null
                    if (s1.el.id == ev.doc.camera.id) then.film(r)
                    then.grabNow(s1)
                }
            } finally { busy.removeAt(busy.size - 1) }
        }

        /** The scene of this moment drawn by [r], for the camera's effects to run on. */
        private fun film(r: FrameRenderer) {
            val fx = r.cameraFx(ev.source, ev.base, ev.t, true)
            val ctx = r.cameraContext(ev, r.drawBelow(ev, null, cameraView, gpu), ev.t) { tt, c, paint ->
                if (gpu) r.ghost.recordGhost(c, paint, ev.source, ev.base, tt)
                else {
                    val tmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                    r.ghost.renderCpu(ev.source, ev.base, tt, tmp, cameraFx = false, cameraView = true)
                    c.drawBitmap(tmp, 0f, 0f, paint)
                    tmp.recycle()
                }
            }
            ctx.depth = r.depthSource(ev, cameraView, gpu)
            camera(fx, ctx)
        }

        /** Grab writes being read through one another at this moment of the loop. */
        private fun depthNow(busy: List<String>) = busy.size - 1 - busy.indexOfLast { it.startsWith(GrabPass.PAST) }

        /** [s] with the layers below it. */
        private fun grabBelow(s: com.subspace.stickerlab.data.Grabs.Source, key: String): Grabbed? {
            if (got.containsKey("$key/below")) return got["$key/below"]
            val busy = GrabPass.busy.get()!!
            // an element below it that reads it: without itself
            val mark = "$key@${ev.t}/below"
            if (mark in busy || depthNow(busy) >= GrabPass.MAX_DEPTH) return null
            val g = grabAlone(s, key) ?: return null
            val screen = onScreen
            val r = grabber(busy.size)
            busy += mark
            try {
                onScreen = false
                return withBelow(r, s, g).also { if (!gpu) got["$key/below"] = it }
            } finally {
                onScreen = screen
                busy.removeAt(busy.size - 1)
            }
        }

        /** The picture [s] stores, alone. */
        private fun grabAlone(s: com.subspace.stickerlab.data.Grabs.Source, key: String): Grabbed? {
            if (got.containsKey(key)) return got[key]
            nodesOf[key]?.let { (g, at) ->
                // nothing drawn on the GPU since it was copied: the node is whole
                if (GpuFx.drawn.get()!![0] == at) { if (sharedAt < 0) sharedAt = at; return g }
            }
            val busy = GrabPass.busy.get()!!
            // read by itself in the same frame, or too deep: nothing
            val mark = "$key@${ev.t}"
            if (mark in busy || depthNow(busy) >= GrabPass.MAX_DEPTH) return null
            val screen = onScreen
            val r = grabber(busy.size)
            busy += mark
            try {
                val g = if (s.el.id == ev.doc.camera.id) fromCamera(r, s) else { onScreen = false; keptGrab(r, s) }
                // the renderer's bitmaps are used again
                if (gpu) return g
                return g?.let { it.with(copied(it.layer)) }.also { got[key] = it }
            } finally {
                onScreen = screen
                busy.removeAt(busy.size - 1)
            }
        }

        /** [s] drawn by [r]; in the editor's preview kept for later frames once it is asked for again, as element layers are. */
        private fun keptGrab(r: FrameRenderer, s: com.subspace.stickerlab.data.Grabs.Source): Grabbed? {
            if (!gpu || !keepLayers || !LayerCache.available || ev.base.livePose != null || s.el.kind == ElementKind.BACKGROUND || (filmedWithRoom(s.el) && cameraView && ev.grabView(s.el.id) != null) || LayerHistory.active(s.el.id)) return r.grabElement(ev, s, cameraView, gpu, ::pictureOf)
            val (e, st) = stateOf(ev, s.el) ?: return null
            val key = "grab|${s.mod.id}/${s.node.id}|${keysOf(e.doc).key(s.el.id)}|${keyTail(e, st, st.el.mods.filter { it.on })}"
            fun of(k: LayerCache.Entry) = pictureOf(e, st, BitmapLayer(k.bitmap), k.pad)
            LayerCache.get(key, nodes.pins)?.let { return of(it) }
            val t0 = System.nanoTime()
            val g = r.grabElement(ev, s, cameraView, gpu, ::pictureOf) ?: return null
            if (!LayerCache.admit(key)) return g
            return keep(key, g.layer, size + 2 * g.pad.roundToInt(), g.pad, t0 = t0, owners = setOf(s.el.id))?.let(::of) ?: g
        }

        /** A grab among the camera's effects: only for the camera itself (the elements are drawn before it). */
        private fun fromCamera(r: FrameRenderer, s: com.subspace.stickerlab.data.Grabs.Source): Grabbed? {
            val fx = camFx ?: return null
            val ctx = camCtx ?: return null
            val i = fx.indexOfFirst { it.id == s.mod.id }
            if (i < 0) return null
            val run = fx.subList(0, i) + grabbedMod(fx[i], s.node.id)
            val out = if (gpu) r.gpuEffects(size).apply(run, ctx) else r.mods.apply(run, ctx.withLayer(copied(ctx.layer)))
            return Grabbed(out, 0f, RectF(0f, 0f, size.toFloat(), size.toFloat()))
        }

        private fun copied(l: Layer): Layer = if (l is BitmapLayer) BitmapLayer(l.bitmap.copy(Bitmap.Config.ARGB_8888, true)) else l
    }

    /** Node effect [m] giving only what its Grab write [node] stores. */
    private fun grabbedMod(m0: com.subspace.stickerlab.data.Effect, node: String) = com.subspace.stickerlab.data.Grabs.nodes(m0).let { m -> m.copy(
        on = true, opacity = 1f, clip = false, screen = false, blend = com.subspace.stickerlab.data.ModBlend.REPLACE,
        space = if (m.space == EffectSpace.PER_PARTICLE) EffectSpace.SYSTEM else m.space,
        graph = m.graph?.copy(view = node),
    ) }

    /** What is drawn below element [id] in the frame of [ev] (the element may be hidden); null = the whole scene. */
    private fun drawBelow(ev: SceneEval, id: String?, cameraView: Boolean, gpu: Boolean): Layer {
        val bmp = if (gpu) null else Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val sf: Surface = if (bmp == null) nodes.surface(size, size) else BitmapSurface(bmp)
        val trace = FrameTrace.now.get()
        trace.part(FrameTrace.Kind.SCENE, null, time = ev.t) {
            if (bmp != null) trace?.onto(bmp, RectF(0f, 0f, size.toFloat(), size.toFloat()))
            drawScene(sf.canvas, ev.source, ev.base, ev.t, cameraView, gpu, until = id)
        }
        return sf.finish()
    }

    /** Element [el] in the scene [ev0], inside a Fake time container at its own time. */
    private fun stateOf(ev0: SceneEval, el: Element): Pair<SceneEval, ElementState>? {
        val tl = ev0.localTime(el)
        val ev = if (tl != ev0.t) ev0.sub(tl) else ev0
        return ev.state(el.id)?.let { ev to it }
    }

    /** The box (frame pixels) of [st] that a fitted grab of it shows. */
    private fun grabBox(ev: SceneEval, st: ElementState): RectF =
        if (st.el.kind == ElementKind.BACKGROUND) RectF(0f, 0f, size.toFloat(), size.toFloat()) else RectF(ev.bounds(st))

    private var stillScene: Pair<AnimDoc, SceneEval>? = null

    /** The box of [st] with nothing in the scene moving: no motions, no curves. */
    private fun restBox(base: AnimDoc, src: ImageSource, st: ElementState): RectF {
        val s = size.toFloat()
        if (st.el.kind == ElementKind.BACKGROUND) return RectF(0f, 0f, s, s)
        val still = stillScene?.takeIf { it.first === base }?.second ?: SceneEval(
            base.copy(elements = base.elements.map { if (it.motion.on && it.motion.anyOn) it.copy(motion = com.subspace.stickerlab.data.MotionSettings()) else it }, drivers = emptyList()), 0f, size, src,
        ).also { stillScene = base to it }
        val r = RectF(-st.hw, -st.hh, st.hw, st.hh)
        if (st.hw <= 0f && st.hh <= 0f) r.inset(-s * 0.1f, -s * 0.1f)
        (still.doc.element(st.el.id)?.let(still::rest) ?: st.rest).mapRect(r)
        return r
    }

    /** Element [s] at the time of [ev0] with its effects up to the Grab write, which gives what it stores ([wrap]ped with where it is). */
    private fun grabElement(ev0: SceneEval, s: com.subspace.stickerlab.data.Grabs.Source, cameraView: Boolean, gpu: Boolean, wrap: (SceneEval, ElementState, Layer, Float) -> Grabbed): Grabbed? {
        val (ev, st) = stateOf(ev0, s.el) ?: return null
        val i = st.el.mods.indexOfFirst { it.id == s.mod.id }
        val whole = s.mod === com.subspace.stickerlab.data.Grabs.WHOLE
        if (i < 0 && !whole) return null
        val el = st.el.copy(mods = if (whole) st.el.mods.map { if (ScreenDefault.on(it, st.el)) it.copy(screen = false) else it } else st.el.mods.subList(0, i) + grabbedMod(st.el.mods[i], s.node.id))
        val only = ElementState(el, st.rest, st.motion, st.world, st.wrapX, st.hw, st.hh, st.content, st.picture, st.felt, st.pan, st.depth, st.fade, st.around, st.pass)
        val view = if (cameraView) ev0.grabView(el.id) else null
        bgView = if (filmedWithRoom(el)) view else null
        bgViewParticles = el.kind == ElementKind.PARTICLES
        val got = try { FrameTrace.now.get().part(FrameTrace.Kind.GRAB, el.id, time = ev.t) { drawElementNow(ev, only, ev.t, gpu) } } finally { bgView = null; shrinkRoom() }
        val (layer, pad) = got ?: return null
        return wrap(ev, st, layer, pad)
    }

    /** What the pictures that [mods] of [el] read from grab writes depend on ([keyTail]). */
    private fun grabKeys(ev: SceneEval, el: Element, mods: List<com.subspace.stickerlab.data.Effect>, seen: Set<String> = emptySet()): String {
        val names = com.subspace.stickerlab.data.Grabs.read(mods)
        val deep = DepthPicture.readsScene(mods)
        val watched = Moments.watchesScene(mods)
        if (names.isEmpty() && !deep && !watched) return ""
        val scope = GrabPass.current.get() as? GrabScope
        fun StringBuilder.matrix(m: Matrix?) { if (m != null) { val v = FloatArray(9); m.getValues(v); for (x in v) append(x.toRawBits()).append(',') }; append(';') }
        // any change of the scene counts
        fun StringBuilder.scene() = append(ElementKeys.serial(ev.base)).append(',').append((ev.source as? ImageCache)?.generation ?: 0).append(',').append((scope?.time ?: ev.t).toRawBits()).append('/')
        return buildString {
            // where the camera shows the reader: what it reads is put where it is seen
            append("|seen ").append(scope?.filmed == true)
            matrix(scope?.viewOf(el.id))
            if (deep) { append("|depth"); scene() }
            if (watched) { append("|watched"); scene() }
            if (com.subspace.stickerlab.data.Grabs.BEFORE in names) { append("|before"); scene() }
            for (n in names) if (n != com.subspace.stickerlab.data.Grabs.BEFORE) for (s in com.subspace.stickerlab.data.Grabs.finds(ev.doc, n, el.id).ifEmpty { listOf(null) }) {
                append("|grab ").append(n).append('=')
                val st = s?.let { ev.state(it.el.id) }
                if (s == null || st == null) { append('-'); continue }
                matrix(scope?.viewOf(s.el.id))
                if (s.mod === com.subspace.stickerlab.data.Grabs.WHOLE) append(ev.doc.opacityOf(s.el)).append(',')
                // the layers below it, other moments
                if (com.subspace.stickerlab.data.Grabs.below(s.mod, s.node.id) || com.subspace.stickerlab.data.Grabs.past(s.mod, s.node.id) != null) scene()
                append(keysOf(ev.doc).key(s.el.id)).append('/').append(s.mod.id).append('/').append(s.node.id)
                if (s.el.id in seen) continue
                append('|').append(keyTail(ev, st, st.el.mods.filter { it.on }, seen + el.id))
            }
        }
    }

    /**
     * The backdrop and every element, back to front, into [oc0]; [until]: only what is below that
     * element. [target] = the bitmap [oc0] draws into (CPU), to copy what is drawn so far for grab
     * passes that take the layers below them; on the GPU the scene is recorded in pieces for that.
     */
    private fun drawScene(oc0: Canvas, src: ImageSource, doc0: AnimDoc, t: Float, cameraView: Boolean, gpu: Boolean, until: String? = null, target: Bitmap? = null): SceneEval {
        val grabs = GrabPass.current.get() as? GrabScope
        val cuts = if (until != null || (!gpu && target == null)) emptySet() else grabs?.cuts ?: emptySet()
        val before = nodes.pending
        nodes.starts.scenes++
        var piece: Surface? = null
        var oc = oc0
        val ev = FramePerf.time("evaluate scene") { evalAt(doc0, src, t) }
        // (a mask by itself: white on black; the camera's is of the scene, which stays clear)
        if (doc0.maskView?.first.let { it != null && it != doc0.camera.id } && until == null) oc0.drawColor(android.graphics.Color.BLACK)
        // values driven by curves: as they are at this moment
        val doc = ev.doc
        val bd = doc.backdrop
        val solo = doc0.solo
        val behind = solo == null && bd.on && bd.place == PatternPlace.BEHIND
        // the camera's depth effects: a picture of how far away everything is, drawn along
        var deep: Surface? = if (!wantDepth) null else if (gpu) nodes.surface(size, size) else BitmapSurface(Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888))
        wantDepth = false
        // (a mask draws the scene up to its element while that one is drawn)
        val outer = depthInto
        deep?.canvas?.drawColor(android.graphics.Color.WHITE)
        // (elements in one kept layer have no depth of their own)
        val bundling = gpu && keepLayers && LayerCache.available && deep == null
        val drawn = ArrayList<ElementState>()
        // layers that are only there as masks
        val masks = com.subspace.stickerlab.data.Masks.hidden(doc)
        // (elements whose effects work on their children: those are drawn into one picture first)
        val steps = RenderGroups.of(ev, bare)
        val layered = ev.layered()
        val groups = java.util.IdentityHashMap<ElementState, DrawItem>()
        val pieces = if (steps == null) layered else steps.pieces(if (until == null) layered else layered.takeWhile { it.id != until }, emptySet())
        for (pc in pieces) {
            if (pc is RenderGroups.Group) {
                groupItem(ev, steps!!, pc, cameraView, null, null)?.let { drawn += it.st; groups[it.st] = it }
                continue
            }
            val el = pc as Element
            if (el.id == until) break
            if (!el.kind.draws || !doc.shown(el) || el.id in masks) continue
            // shown alone: the others only place their children
            if (solo != null && el.id !in solo) continue
            val st = ev.state(el.id) ?: continue
            drawn += if (el.id == bare) st.drawnAs(st.el.copy(mods = emptyList())) else steps?.own(st) ?: st
        }
        // through the camera: every element at its depth; backgrounds at the very back, drawn
        // with room around the frame so they still fill it as the camera moves
        val items = ArrayList<DrawItem>(drawn.size)
        // the copies that go in among the other elements by their depth: whose, from which item on, how far away each
        val among = ArrayList<Triple<Element, Int, List<Float>>>()
        for (st in drawn) {
            groups[st]?.let { items += it; continue }
            val el = st.el
            val view = widened(if (cameraView) ev.filmedView(el.id) else null)
            // inside a Fake time container: drawn at its own time
            val tl = ev.localTime(el)
            // the copies of a Repeat node or of an effect ([CopyDepth]) at different depths: each an element of its own for the camera
            // (fewer slices when there are many of them already: each is a layer of its own)
            val copies = if (cameraView && ev.cameraFov > 0f) DepthSlices.atMost(DepthSlices.MOST_IN_FRAME - items.size) { NodeCopies.of(el, t, size.toFloat()) } else null
            // nothing of it to see (kept when asked for: the frame debugger, grab writes that take what is below it)
            if (GpuFast.cull && debugTimes == null && debugUpTo == null && el.id !in cuts &&
                (if (copies == null) unseen(ev, st, view, (doc.opacityOf(el) * st.fade * 255).toInt()) else (doc.opacityOf(el) * st.fade * 255).toInt() <= 0)) continue
            val settled = bundling && steps?.has(el.id) != true && el.id !in cuts && screenMods(el).isEmpty() && !cutsBelow(el) && el.mods.none { it.on && com.subspace.stickerlab.data.Grabs.bends(it) } && FramePerf.time("bundle check") { settled(ev, el) }
            for (k in 0 until (copies?.size ?: 1)) items += DrawItem(
                copies?.let { st.drawnAs(it[k].el) } ?: st, (doc.opacityOf(el) * st.fade * (copies?.get(k)?.alpha ?: 1f) * 255).toInt(), copies?.get(k)?.blend ?: ontoScene(el),
                view = copies?.let { widened(ev.filmedView(el.id, it[k].shift)) } ?: view,
                ev = if (tl != t) ev.sub(tl) else null,
                t = if (tl != t) tl else null,
                // screen space effects are drawn per element after the camera: not in a bundle;
                // nor a border that cuts off what is below it ([cutBelow]: inside a bundle it could not)
                settled = settled,
                depth = if (deep == null) 0f else ev.depthShade(el, copies?.let { it[k].shift } ?: 0f),
            )
            if (copies != null && copies.any { it.among } && el.id !in cuts) among += Triple(el, items.size - copies.size, copies.map { it.shift })
        }
        if (among.isNotEmpty()) spread(ev, items, among)
        // on the GPU a scene of many layers is drawn in pieces ([NodePool.PIECE_BYTES])
        // (what makes them many and big: copies, and the camera, for which they get room around the frame)
        val inPieces = gpu && sheet == null && items.size >= MIN_PIECES && (ev.cameraFov > 0f || items.any { it.view != null } || items.size >= MANY)
        if (gpu && (cuts.isNotEmpty() || inPieces)) piece = nodes.surface(size, size).also { oc = it.canvas }
        if (behind) Patterns.draw(oc, bd, size, t, patternPaint)
        var i = 0
        while (i < items.size) {
            if (inPieces && i > 0 && nodes.pending - before > NodePool.PIECE_BYTES) {
                val (scene, depth) = drawnSoFar(piece!!, deep)
                piece = scene; oc = scene.canvas
                deep = depth
                // (everything recorded is drawn: what no later slice needs goes, the rest still counts)
                nodes.pending = before + nodes.starts.only(items.subList(i, items.size).mapTo(HashSet()) { it.st.el.id })
            }
            // a run of settled elements goes into one kept layer: inside it each is put onto the
            // ones below it in the run, so only plain (normal blend) elements may join, unless the
            // run is at the very bottom (then nothing else is below them anyway)
            val bottom = i == 0 && !behind
            val reading = if (cuts.isEmpty()) emptyList() else items[i].group?.ids?.filter { it in cuts } ?: listOf(items[i].st.el.id).filter { it in cuts }
            if (reading.isNotEmpty() && (items[i].group != null || items.getOrNull(i - 1)?.st?.el?.id != items[i].st.el.id)) {
                val done = piece
                if (done != null) {
                    // the scene so far is one layer: the grab's, and what the rest is drawn onto
                    val below = done.finish()
                    reading.forEach { grabs?.takeBelow(it, below) }
                    val next = nodes.surface(size, size)
                    below.draw(next.canvas, 0f, 0f, null)
                    piece = next
                    oc = next.canvas
                } else target?.let { val below = BitmapLayer(it.copy(Bitmap.Config.ARGB_8888, false)); reading.forEach { id -> grabs?.takeBelow(id, below) } }
            }
            var j = i
            while (j < items.size && items[j].settled && (bottom || items[j].blend == com.subspace.stickerlab.data.ElementBlend.NORMAL)) j++
            if (j - i >= MIN_BUNDLE) {
                drawBundle(oc, ev, items.subList(i, j), t)
                i = j
            } else {
                val dbg = debugTimes
                val t0 = if (dbg != null) System.nanoTime() else 0L
                val id = items[i].st.el.id
                debugEl = id
                depthInto = deep?.canvas
                drawItem(oc, ev, items[i], t, gpu, keep = true, below = i > 0 || behind)
                if (dbg != null) dbg[id] = (if (items.getOrNull(i - 1)?.st?.el?.id == id) dbg[id] ?: 0L else 0L) + System.nanoTime() - t0
                // the frame debugger: drawn up to this element
                if ((debugUpTo == id || items[i].group?.ids?.contains(debugUpTo) == true) && items.getOrNull(i + 1)?.st?.el?.id != id) break
                i++
            }
        }
        depthInto = outer
        if (deep != null) depthLayer = deep.finish() to GpuFx.drawn.get()!![0]
        piece?.finish()?.draw(oc0, 0f, 0f, null)
        // what comes after (the camera's effects) is not one element's
        debugEl = null
        nodes.starts.scenes--
        return ev
    }

    /**
     * GPU: what the scene [piece] (and its depth picture [deep]) shows so far drawn now, so that the
     * layers it is made of are freed: new surfaces with that picture on them. Both at once, side by
     * side: they draw the same nodes, which are empty after they were drawn.
     */
    private fun drawnSoFar(piece: Surface, deep: Surface?): Pair<Surface, Surface?> {
        val parts = listOfNotNull(piece.finish(), deep?.finish())
        val both = nodes.surface(size * parts.size, size)
        parts.forEachIndexed { k, l ->
            both.canvas.save()
            both.canvas.translate((k * size).toFloat(), 0f)
            both.canvas.clipRect(0, 0, size, size)
            l.draw(both.canvas, 0f, 0f, null)
            both.canvas.restore()
        }
        val whole = both.finish() as NodeLayer
        val pic = FramePerf.time("scene piece") { GpuFx.piece(whole.node, size * parts.size, size) }
        pic?.let { nodes.hold(it.second, it.first) }
        val out = List(parts.size) { k ->
            nodes.surface(size, size).also { sf ->
                val c = sf.canvas
                // (before Android 14 it cannot be drawn on its own: all in one go, as it was)
                if (pic == null) parts[k].draw(c, 0f, 0f, null)
                else c.drawBitmap(pic.second, android.graphics.Rect(k * size, 0, (k + 1) * size, size), android.graphics.Rect(0, 0, size, size), null)
            }
        }
        return out[0] to out.getOrNull(1)
    }

    /**
     * The copies [among] says put among the other [items] by their depth: those in front of the element
     * go up past the elements that are further away than them, those behind it down past the nearer
     * ones, as elements do that pass each other ([SceneEval.layered]); backgrounds stay at the back.
     */
    private fun spread(ev: SceneEval, items: MutableList<DrawItem>, among: List<Triple<Element, Int, List<Float>>>) {
        val depths = HashMap<String, Float>()
        fun at(it: DrawItem) = depths.getOrPut(it.st.el.id) { ev.placeDepth(it.st.el) }
        // (by object: moving some changes where the others are)
        for ((own, list) in among.map { (el, from, shifts) -> el to shifts.indices.map { items[from + it] to shifts[it] } }) {
            val d = ev.placeDepth(own)
            fun move(it: DrawItem, z: Float, up: Boolean) {
                val i0 = items.indexOfFirst { o -> o === it }
                var i = i0
                fun passes(o: DrawItem) = o.st.el.id != own.id && o.st.el.kind != ElementKind.BACKGROUND && (if (up) at(o) > z + 1e-4f else at(o) < z - 1e-4f)
                // the furthest place all the way to which it only passes such elements
                var to = i0
                while (true) {
                    i += if (up) 1 else -1
                    val o = items.getOrNull(i) ?: break
                    if (o.st.el.id == own.id) continue
                    if (!passes(o)) break
                    to = i
                }
                if (to != i0) { items.removeAt(i0); items.add(to, it) }
            }
            for ((it, shift) in list.asReversed()) if (shift < 0f) move(it, d + shift, true)
            for ((it, shift) in list) if (shift > 0f) move(it, d + shift, false)
        }
    }

    /**
     * [st] leaves the frame as it is: faded out ([alpha] of 255), or a picture outside the frame as
     * the camera shows it ([view]) with only effects that stay on it ([staysOnIt]).
     */
    private fun unseen(ev: SceneEval, st: ElementState, view: Matrix?, alpha: Int): Boolean {
        val el = st.el
        // see-through elements put nothing in, and a border's mask erases nothing at 0 either ([cutBelow])
        if (alpha <= 0) return true
        if (!el.kind.pictured || textMods(el).isNotEmpty() || cutsBelow(el) || screenMods(el).isNotEmpty() || !activeMods(el).all(::staysOnIt)) return false
        val s = size.toFloat()
        fun outside(dx: Float): Boolean {
            val b = RectF(ev.bounds(st)); b.offset(dx, 0f)
            view?.mapRect(b)
            b.inset(-2f, -2f)
            return b.right <= 0f || b.bottom <= 0f || b.left >= s || b.top >= s
        }
        return outside(st.wrapX) && (st.wrapX == 0f || outside(st.wrapX - sign(st.wrapX) * s))
    }

    /** Effect [m] only changes pixels its element has: a color effect, a mask. */
    private fun staysOnIt(m: com.subspace.stickerlab.data.Effect): Boolean =
        // (a strobe can flash a color over everything)
        GpuFuse.colors(m.type) && m.type != com.subspace.stickerlab.data.EffectType.STROBE ||
        GenFx.kernel(m.type).let { it is GenK.Recolor || it is GenK.Mask }

    /** Frame debugger ([debugRender]): stop after this element; null = draw all. */
    private var debugUpTo: String? = null
    /** Frame debugger: the time each element took to draw (ns), when set; its effects as "element/effect id". */
    private var debugTimes: MutableMap<String, Long>? = null
    /** Frame debugger: the element being drawn (its effects' times go under it). */
    private var debugEl: String? = null

    /**
     * The frame debugger: frame [index] of [frames] drawn up to and with element [upTo] (null = the
     * whole frame, with the camera's effects), and the time each element drawn took (ns, in the
     * order drawn). Rough: per element as this renderer draws it (on the CPU, no kept layers).
     */
    fun debugRender(src: ImageSource, doc: AnimDoc, index: Int, frames: Int, upTo: String?, cameraView: Boolean): Pair<Bitmap, LinkedHashMap<String, Long>> {
        val times = LinkedHashMap<String, Long>()
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        debugUpTo = upTo; debugTimes = times; debugEl = null
        Effects.debugFx.set { m, ns ->
            val k = "${debugEl ?: "camera"}/${m.id}"
            times[k] = (times[k] ?: 0L) + ns
        }
        try {
            render(src, doc, index / frames.coerceAtLeast(1).toFloat(), out, cameraFx = cameraView && upTo == null, cameraView = cameraView)
        } finally {
            debugUpTo = null; debugTimes = null; debugEl = null
            Effects.debugFx.set(null)
        }
        return out to times
    }

    /** Frame [index] of [frames] drawn as [debugRender] does, with all that happens written into [trace]; the frame. */
    fun traceRender(src: ImageSource, doc: AnimDoc, index: Int, frames: Int, cameraView: Boolean, trace: FrameTrace): Bitmap {
        FrameTrace.now.set(trace)
        try { return debugRender(src, doc, index, frames, null, cameraView).first.also { trace.end(trace.root) } } finally { FrameTrace.now.set(null) }
    }

    /**
     * The camera's view of the background or particle system being drawn ([drawItem]), for its
     * room around the frame ([camRoom]): particles flying past the frame edge are still filmed
     * when the camera (or a moving parent) brings that part into view, instead of cut off there.
     */
    private var bgView: Matrix? = null

    /** Room (pixels) a background or particle system needs around the frame so [bgView] still finds it everywhere in the frame (at most a frame). */
    private fun camRoom(): Int {
        val v = bgView ?: return 0
        val s = size.toFloat()
        val pts = floatArrayOf(0f, 0f, s, 0f, 0f, s, s, s)
        MatrixMath.inverse(v).mapPoints(pts)
        var r = 0f
        for (p in pts) r = max(r, max(-p, p - s))
        // a particle system (one with effects of its own, see [filmedDirect]) gets at most half a
        // frame: a far layer seen through a field of view would ask for a huge layer every frame
        val most = if (bgViewParticles) size / 2 else max(size, (MAX_GPU_LAYER - size) / 2)
        return ceil(r + 1f).toInt().coerceIn(0, most)
    }

    /** [bgView] is of a particle system ([camRoom]). */
    private var bgViewParticles = false

    /**
     * [el] may be drawn with room around the frame for the camera's view of it ([camRoom]):
     * pictured ones too, so what they or their effects draw past the frame is there to be seen.
     */
    private fun filmedWithRoom(el: Element) = el.kind == ElementKind.BACKGROUND || el.kind.pictured || (el.kind == ElementKind.PARTICLES && activeMods(el).isNotEmpty())

    /**
     * A particle system without effects of its own seen through the camera: its particles are drawn
     * straight through the camera's view into a frame-sized layer ([particleView]), exact and with
     * no room around the frame, and that layer is put in as it is.
     */
    private fun filmedDirect(st: ElementState, view: Matrix?) =
        view != null && st.el.kind == ElementKind.PARTICLES && st.wrapX == 0f && activeMods(st.el).isEmpty()

    /** The camera's view the particle system being drawn is drawn through ([filmedDirect]). */
    private var particleView: Matrix? = null

    /** True when [ev] shows a background (its picture fills the frame). */
    private fun fillsFrame(ev: SceneEval) = ev.doc.drawOrder().any { it.kind == ElementKind.BACKGROUND && ev.doc.shown(it) }

    /** [el]'s screen space effects ([com.subspace.stickerlab.data.ScreenSpace]), in their order. */
    private fun screenMods(el: Element): List<com.subspace.stickerlab.data.Effect> =
        com.subspace.stickerlab.data.Masks.paired(el.mods.filter { it.on && ScreenDefault.on(it, el) && com.subspace.stickerlab.data.RenderSteps.of(el, it) == com.subspace.stickerlab.data.RenderStep.OWN })

    /** CPU: the element as the camera shows it, for its screen space effects. */
    private val screenBitmap by lazy { Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888) }
    private val screenWide = HashMap<Int, Pair<Bitmap, EffectRenderer>>()

    /** Effect [m] puts picture of its own around the element (a backdrop, weather…), also where it is not. */
    private fun paintsAround(m: com.subspace.stickerlab.data.Effect): Boolean =
        m.on && (m.blend == com.subspace.stickerlab.data.ModBlend.BEHIND ||
            m.spec.group == com.subspace.stickerlab.data.EffectGroup.BACKGROUND || m.spec.group == com.subspace.stickerlab.data.EffectGroup.OVERLAY)

    /** How far past the frame (px) the screen effects [screen] of [el] read it. */
    private fun screenReach(el: Element, screen: List<com.subspace.stickerlab.data.Effect>): Int =
        if (screen.isEmpty() || el.kind.pictured && el.mods.none(::paintsAround)) 0 else ceil(SampleReach.of(screen, { SampleReach.Area.frame(el.id.hashCode()) }) * inner / 8f).toInt() * 8

    /**
     * [item]'s finished layer [drawn] put through the camera's view into a frame-sized picture,
     * then its screen space effects [screen] on that (frame pixels: the camera does not move,
     * zoom or cut them), then put into [oc].
     */
    private fun drawOnScreen(oc: Canvas, ev: SceneEval, item: DrawItem, drawn: Layer, pad: Float, screen: List<com.subspace.stickerlab.data.Effect>, t: Float, gpu: Boolean) {
        val st = item.st
        val el = st.el
        val s = size.toFloat()
        val q = screenReach(el, screen)
        val edge = size + 2 * q
        val wide = if (gpu || q == 0) null else screenWide.getOrPut(edge) { Bitmap.createBitmap(edge, edge, Bitmap.Config.ARGB_8888) to EffectRenderer(edge, edge) }
        val surface: Surface = if (gpu) nodes.surface(edge, edge) else BitmapSurface((wide?.first ?: screenBitmap).also { it.eraseColor(0) })
        val sc = surface.canvas
        sc.translate(q.toFloat(), q.toFloat())
        item.view?.let { sc.concat(it) }
        drawn.draw(sc, st.wrapX - pad, -pad, null)
        if (st.wrapX != 0f) drawn.draw(sc, st.wrapX - sign(st.wrapX) * s - pad, -pad, null)
        val base = surface.finish()
        // where the element is on the screen
        val b = RectF(if (el.kind == ElementKind.BACKGROUND || el.kind == ElementKind.PARTICLES) RectF(0f, 0f, s, s) else ev.bounds(st))
        item.view?.mapRect(b)
        val ctr = floatArrayOf(b.centerX(), b.centerY())
        if (el.kind.pictured) {
            val c0 = MatrixMath.map(st.world, 0f, 0f)
            ctr[0] = c0.x; ctr[1] = c0.y
            item.view?.mapPoints(ctr)
        }
        // the screen is the frame: what lies around it here is only there to be read
        val o = q.toFloat() + over
        val f = inner.toFloat()
        b.offset(q.toFloat(), q.toFloat())
        val ctx = EffectContext(
            edge, edge, t, f, base, PointF(ctr[0] + q, ctr[1] + q), max(b.width(), b.height()) / 2, b,
            anchor = { ref -> ev.refWorld(el, ref)?.let { p -> floatArrayOf(p.x, p.y).also { a -> item.view?.mapPoints(a) }.let { a -> PointF(a[0] + q, a[1] + q) } } },
            seed = el.id.hashCode(),
            frame = RectF(o, o, o + f, o + f),
        )
        ctx.need = over / f
        ctx.element = elementNow(ev, el)
        ctx.drawOther = { id, c -> drawShapeOf(ev, id, el.id, c, q.toFloat()) }
        ctx.otherBox = { id -> shapeBox(ev, id, el.id, q.toFloat()) }
        ctx.sceneDepth = { below -> depthOnce(ev, el, below, gpu, edge, q.toFloat(), onScreen = true) }
        ctx.movers = { react, chosen -> moversOf(ev, el.id, react, chosen) }
        ctx.walls = { wallsFor(ev, el) }
        ctx.moments = { of, chosen -> momentsOf(ev, el.id, of, chosen) }
        val grabs = GrabPass.current.get() as? GrabScope
        val before = grabs?.onScreen
        grabs?.onScreen = true
        val out = try { if (gpu) gpuEffects(edge).apply(screen, ctx) else (wide?.second ?: mods).apply(screen, ctx) } finally { if (grabs != null) grabs.onScreen = before == true }
        layerPaint.alpha = item.alpha
        layerPaint.blendMode = blendOf(item.blend)
        if (MultiplyAdd.on(item.blend)) MultiplyAdd.draw(layerPaint) { out.draw(oc, -q.toFloat(), -q.toFloat(), it) } else out.draw(oc, -q.toFloat(), -q.toFloat(), layerPaint)
    }

    /** [m] is a border in the Mask blend mode: it erases the layers below outside it ([cutBelow]). */
    private fun masks(m: com.subspace.stickerlab.data.Effect) =
        m.on && m.opacity > 0f && m.blend == com.subspace.stickerlab.data.ModBlend.MASK &&
            com.subspace.stickerlab.data.BorderSets.isBorder(m.type)

    /**
     * The effects that make the mask from the drawn ones [mods] (in order): the first masking border
     * and everything above it, so effects over the border change the mask as they change the border.
     * Masking borders always cut to their outer edge here ("Cut off outside" is for the element itself).
     * Empty = nothing masks.
     */
    private fun maskChain(mods: List<com.subspace.stickerlab.data.Effect>): List<com.subspace.stickerlab.data.Effect> {
        val i = mods.indexOfFirst { masks(it) }
        if (i < 0) return emptyList()
        return mods.subList(i, mods.size).map { if (masks(it)) it.copy(params = it.params + ("cut" to 1f)) else it }
    }

    /** True when [el] has a border that erases the frame outside it ([cutBelow]). */
    private fun cutsBelow(el: Element) = el.mods.any { masks(it) }

    /** CPU: the opaque picture a border mask is made from ([cutBelow]). */
    private val maskBase by lazy { Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888) }
    private val cutPaint = Paint().apply { blendMode = android.graphics.BlendMode.DST_IN }
    private val maskAddPaint = Paint().apply { blendMode = android.graphics.BlendMode.PLUS }

    /**
     * A border in the Mask blend mode erases the whole frame outside it, not only its own element:
     * what is already drawn below [item] (a Background, other images) is cut by the alpha of the
     * border drawn over an opaque frame, followed by the effects above it, at their opacities and
     * the element's.
     */
    private fun cutBelow(oc: Canvas, ev: SceneEval, item: DrawItem, t: Float, gpu: Boolean) {
        val el = item.st.el
        if (!cutsBelow(el) || item.alpha <= 0) return
        val screen = screenMods(el)
        val active = activeMods(el)
        // screen effects run after the layer's, so they are above a masking border on the layer too
        val layerMasks = active.any { masks(it) }
        val onLayer = if (layerMasks) maskChain(active + screen) else emptyList()
        val onScreen = if (layerMasks) emptyList() else maskChain(screen)
        // borders on the layer go through the camera's view with it; those on the screen do not
        if (onLayer.isNotEmpty()) cutBy(oc, ev, item.st, onLayer, t, gpu, item.view, item.alpha)
        if (onScreen.isNotEmpty()) cutBy(oc, ev, item.st, onScreen, t, gpu, null, item.alpha)
    }

    private fun cutBy(oc: Canvas, ev: SceneEval, st: ElementState, borders: List<com.subspace.stickerlab.data.Effect>, t: Float, gpu: Boolean, view: Matrix?, alpha: Int = 255) {
        val s = size.toFloat()
        val base: Layer = if (gpu) {
            nodes.surface(size, size).let { sf -> sf.canvas.drawColor(android.graphics.Color.WHITE); sf.finish() }
        } else BitmapLayer(maskBase.also { it.eraseColor(android.graphics.Color.WHITE) })
        val ctx = EffectContext(size, size, t, s, base, PointF(s / 2, s / 2), s / 2, RectF(0f, 0f, s, s), seed = st.el.id.hashCode())
        val mask = if (gpu) gpuEffects(size).apply(borders, ctx) else mods.apply(borders, ctx)
        val n = oc.save()
        view?.let { oc.concat(it) }
        // seen through the camera the mask may not cover the whole frame: clear what is outside it
        if (view != null) { oc.save(); oc.clipOutRect(0f, 0f, s, s); oc.drawColor(0, PorterDuff.Mode.CLEAR); oc.restore() }
        if (alpha >= 255) mask.draw(oc, 0f, 0f, cutPaint)
        else {
            // a see-through element erases less: keep = 1 − a·(1 − mask)
            val a = alpha.coerceIn(0, 255)
            oc.saveLayer(0f, 0f, s, s, cutPaint)
            oc.drawColor(android.graphics.Color.argb(255 - a, 255, 255, 255), PorterDuff.Mode.SRC)
            maskAddPaint.alpha = a
            mask.draw(oc, 0f, 0f, maskAddPaint)
            oc.restore()
        }
        oc.restoreToCount(n)
    }

    /**
     * The effect of [item]'s element that shows what is below it bent ([com.subspace.stickerlab.data.Grabs.bends]) in its place, so
     * that has to go: else see-through scenes would show it twice. null = there is none, or something changes its picture after it.
     */
    private fun lens(item: DrawItem): com.subspace.stickerlab.data.Effect? {
        val el = item.st.el
        if (el.mods.none { it.on && com.subspace.stickerlab.data.Grabs.bends(it) }) return null
        if (el.kind == ElementKind.PARTICLES || item.blend != com.subspace.stickerlab.data.ElementBlend.NORMAL || item.st.wrapX != 0f || screenMods(el).isNotEmpty()) return null
        return activeMods(el).lastOrNull()?.takeIf { m ->
            com.subspace.stickerlab.data.Grabs.bends(m) && !com.subspace.stickerlab.data.Grabs.bendsChosen(m) && m.opacity >= 1f &&
                (if (m.clip) m.blend == com.subspace.stickerlab.data.ModBlend.REPLACE else m.blend == com.subspace.stickerlab.data.ModBlend.REPLACE || m.blend == com.subspace.stickerlab.data.ModBlend.OVER || m.blend == com.subspace.stickerlab.data.ModBlend.BEHIND)
        }
    }

    private val lensPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { blendMode = android.graphics.BlendMode.DST_OUT }

    /** Takes what is below [item] away in the shape of its element, for a [lens] that shows it bent there (one that fills the layer: [drawItem]). */
    private fun cutForLens(oc: Canvas, ev: SceneEval, item: DrawItem, t: Float, gpu: Boolean) {
        val m = lens(item)?.takeIf { it.clip } ?: return
        val st = item.st
        bgView = if (filmedWithRoom(st.el)) item.view else null
        bgViewParticles = false
        val (layer, pad) = (try { drawElementNow(ev, st.drawnAs(st.el.copy(mods = st.el.mods.filter { it.id != m.id })), t, gpu) } finally { bgView = null }) ?: return
        lensPaint.alpha = item.alpha
        val n = oc.save()
        item.view?.let { oc.concat(it) }
        layer.draw(oc, -pad, -pad, lensPaint)
        oc.restoreToCount(n)
    }

    /** An element to put into the frame, and how. [settled] = may be bundled ([LayerHistory]). */
    private class DrawItem(
        val st: ElementState,
        val alpha: Int,
        val blend: com.subspace.stickerlab.data.ElementBlend,
        /** The camera's view of it (frame -> picture); null = put in as it is. */
        val view: Matrix?,
        val settled: Boolean,
        /** Its own evaluation and time (inside a Fake time container); null = the frame's. */
        val ev: SceneEval? = null,
        val t: Float? = null,
        /** How far away it is (0..1, [SceneEval.depthShade]), for the depth picture. */
        val depth: Float = 0f,
        /** Several elements drawn into one picture, with the effects of [st]'s element on it; null = just that element. */
        val group: GroupNow? = null,
        /** What of the frame its layer needs to hold, when that is more than the [view] shows (inside a [group]). */
        val room: Matrix? = null,
    )

    /**
     * The elements of a [RenderGroups.Group] at one moment: [items] in the space of its owner (the camera comes
     * after), [box] = where they are, [spread] = how far past the frame its effects read them, [own] = the owner itself.
     */
    private class GroupNow(val group: RenderGroups.Group, val steps: RenderGroups, val own: ElementState, val items: List<DrawItem>, val box: RectF, val spread: Int, val seen: Matrix?, val filmed: Boolean) {
        val ids: Set<String> get() = group.members.mapTo(HashSet()) { it.id }
    }

    /**
     * Group [g] as one item of the scene, or of the group around it: seen through [outer] there, whose
     * effects need [wide] more of it than the frame shows. null = nothing in it to see.
     */
    private fun groupItem(ev: SceneEval, steps: RenderGroups, g: RenderGroups.Group, filmed: Boolean, outer: Matrix?, wide: Matrix?): DrawItem? {
        val own = ev.state(g.owner.id) ?: return null
        val el = steps.content(own.el, g)
        val s = size.toFloat()
        val view = widened(if (filmed) ev.filmedView(g.owner.id) else null)
        val fills = g.members.any { it.kind == ElementKind.BACKGROUND }
        // (a panel fills the frame: its edges are drawn on instead of more of it)
        val spread = if (fills) 0 else ceil(EffectReach.of(activeMods(el) + screenMods(el), s)).toInt().coerceIn(0, size / 2)
        val more = if (spread == 0) wide else Matrix().apply { (s / (s + 2 * spread)).let { setScale(it, it, s / 2, s / 2) }; wide?.let { postConcat(it) } }
        val items = groupItems(ev, steps, g, filmed, view, more)
        if (items.isEmpty()) return null
        val box = RectF()
        for (it in items) {
            val b = if (it.group != null) RectF(it.group.box) else if (it.st.el.kind == ElementKind.BACKGROUND || it.st.el.kind == ElementKind.PARTICLES) RectF(0f, 0f, s, s) else ev.bounds(it.st)
            it.view?.mapRect(b)
            if (box.isEmpty) box.set(b) else box.union(b)
        }
        val at = Matrix().apply { setTranslate(box.centerX(), box.centerY()) }
        val st = ElementState(el, at, Matrix(), at, 0f, box.width() / 2, box.height() / 2, null, null, at, own.pan, own.depth, 1f)
        val tl = ev.localTime(g.owner)
        return DrawItem(
            st, 255, if (g.step == com.subspace.stickerlab.data.RenderStep.TOGETHER) g.owner.blend else com.subspace.stickerlab.data.ElementBlend.NORMAL,
            seenFrom(view, outer), settled = false, ev = if (tl != ev.t) ev.sub(tl) else null, t = if (tl != ev.t) tl else null,
            depth = if (g.owner.kind.draws) ev.depthShade(g.owner) else 0.5f, group = GroupNow(g, steps, own, items, box, spread, view, filmed),
            room = if (wide == null) view else Matrix(wide).apply { view?.let { preConcat(it) } },
        )
    }

    /** The members of [g] at the time of [ev], back to front, seen from the group's own [view]. */
    private fun groupItems(ev: SceneEval, steps: RenderGroups, g: RenderGroups.Group, filmed: Boolean, view: Matrix?, wide: Matrix?): List<DrawItem> {
        val doc = ev.doc
        val masks = com.subspace.stickerlab.data.Masks.hidden(doc)
        val solo = ev.base.solo
        val out = ArrayList<DrawItem>()
        for (pc in steps.pieces(g.members, g.opened)) {
            if (pc is RenderGroups.Group) { groupItem(ev, steps, pc, filmed, view, wide)?.let { out += it }; continue }
            val el = pc as Element
            if (!el.kind.draws || !doc.shown(el) || el.id in masks || (solo != null && el.id !in solo)) continue
            val st0 = ev.state(el.id) ?: continue
            val st = if (el.id == bare) st0.drawnAs(st0.el.copy(mods = emptyList())) else steps.own(st0) ?: st0
            val alpha = (doc.opacityOf(el) * st.fade * 255).toInt()
            if (alpha <= 0) continue
            val v = widened(if (filmed) ev.filmedView(el.id) else null)
            val tl = ev.localTime(el)
            // (the owner of the whole is put in plainly: how it blends is up to the finished picture)
            val whole = g.step == com.subspace.stickerlab.data.RenderStep.TOGETHER && el.id == g.owner.id
            out += DrawItem(
                st, alpha, if (whole) com.subspace.stickerlab.data.ElementBlend.NORMAL else ontoScene(st.el), seenFrom(v, view), settled = false,
                ev = if (tl != ev.t) ev.sub(tl) else ev, t = tl,
                depth = ev.depthShade(el),
                room = if (wide == null || el.kind == ElementKind.BACKGROUND) v else Matrix(wide).apply { v?.let { preConcat(it) } },
            )
        }
        return out
    }

    /** [view] (space → picture) as it is before [outer] is applied on top of it; null = the same. */
    private fun seenFrom(view: Matrix?, outer: Matrix?): Matrix? {
        if (outer == null) return view
        if (view == outer) return null
        return Matrix(view ?: Matrix()).apply { postConcat(MatrixMath.inverse(outer)) }
    }

    /** CPU: the layers of groups, one per depth of groups in groups. */
    private val groupLayers = ArrayList<Pair<Bitmap, EffectRenderer>>()
    private var groupDepth = 0

    /** [item]'s group put together on a layer of its own, with the effects on it ([drawElementNow]). */
    private fun drawGroup(ev: SceneEval, item: DrawItem, t: Float, gpu: Boolean): Pair<Layer, Float> {
        val g = item.group!!
        val st = item.st
        val el = st.el
        val s = size.toFloat()
        val fills = g.group.members.any { it.kind == ElementKind.BACKGROUND }
        bgView = item.room; bgViewParticles = true
        val need = try { camRoom() } finally { bgView = null }
        val screen = screenMods(el)
        val screenNeed = screenReach(el, screen)
        val active = activeMods(el)
        val sampled = SampleReach.of(active, { SampleReach.Area(g.box.centerX() / s, g.box.centerY() / s, max(g.box.width(), g.box.height()) / 2 / s, RectF(g.box.left / s, g.box.top / s, g.box.right / s, g.box.bottom / s), el.id.hashCode()) }, screenNeed / inner.toFloat())
        val want = need + max(g.spread, if (fills) 0 else ceil(sampled * size).toInt().coerceAtMost(size / 2))
        val pad = if (want <= 0) 0 else if (gpu) gpuPad(want) else roomFor(want, size)
        val edge = size + 2 * pad
        val o = pad.toFloat()
        // (what is drawn into it has its depth as a whole)
        val outer = depthInto
        depthInto = null
        val level = groupDepth++
        try {
            val cpu = if (gpu) null else {
                val had = groupLayers.getOrNull(level)
                if (had != null && had.first.width == edge) had
                else (Bitmap.createBitmap(edge, edge, Bitmap.Config.ARGB_8888) to EffectRenderer(edge, edge)).also { if (level < groupLayers.size) groupLayers[level] = it else groupLayers += it }
            }
            val surface: Surface = if (cpu == null) nodes.surface(edge, edge) else BitmapSurface(cpu.first.also { it.eraseColor(0) })
            surface.canvas.translate(o, o)
            if (cpu != null) FrameTrace.now.get()?.onto(cpu.first, RectF(o, o, o + s, o + s))
            fun put(c: Canvas, at: SceneEval, items: List<DrawItem>, tt: Float, keep: Boolean) = items.forEachIndexed { i, it -> drawItem(c, at, it, tt, gpu, keep, below = i > 0) }
            put(surface.canvas, ev, g.items, t, true)
            val base = surface.finish()
            if (active.isEmpty()) { FrameTrace.now.get()?.base(base, RectF(o, o, o + s, o + s)); return base to o }
            fun pt(p: PointF) = PointF(p.x + o, p.y + o)
            val own = g.own
            val lb = RectF(g.box).apply { offset(o, o) }
            val ctx = EffectContext(
                edge, edge, t, s, base, PointF(lb.centerX(), lb.centerY()), max(lb.width(), lb.height()) / 2, lb,
                anchor = { ref -> ev.refWorld(own.el, ref)?.let(::pt) },
                // the same elements at another moment
                drawBase = { tt, c, paint ->
                    FrameTrace.now.get()?.again(tt)
                    val then = if (ev.warped) ev.sub(tt) else evalAt(ev.base, ev.source, tt, ev)
                    val n = c.saveLayer(null, paint)
                    c.translate(o, o)
                    put(c, then, groupItems(then, g.steps, g.group, g.filmed, widened(if (g.filmed) then.filmedView(own.el.id) else null), null), tt, false)
                    c.restoreToCount(n)
                },
                seed = el.id.hashCode(),
                pivot = if (own.el.pivot.on) pt(MatrixMath.map(own.world, own.el.pivot.x * s, own.el.pivot.y * s)) else null,
                particles = { id, tt -> particleView(ev, id, tt, o) },
                frame = RectF(o, o, o + s, o + s),
                view = g.seen?.let { v -> RectF(0f, 0f, s, s).also { MatrixMath.inverse(v).mapRect(it); it.offset(o, o) } },
            )
            ctx.element = elementNow(ev, own.el)
            ctx.need = screenNeed / inner.toFloat()
            ctx.sceneDepth = { below -> depthOnce(ev, el, below, gpu, edge, o) }
            ctx.drawOther = { id, c -> drawShapeOf(ev, id, el.id, c, o) }
            ctx.otherBox = { id -> shapeBox(ev, id, el.id, o) }
            ctx.movers = { react, chosen -> moversOf(ev, el.id, react, chosen) }
            ctx.walls = { wallsFor(ev, el) }
            ctx.moments = { of, chosen -> momentsOf(ev, el.id, of, chosen) }
            return EdgeClamp.around(edge, edge, fills) { (if (cpu == null) gpuEffects(edge).apply(active, ctx) else cpu.second.apply(active, ctx)) } to o
        } finally { groupDepth = level; depthInto = outer }
    }

    /** [item]'s finished layer put into [oc] (through the camera's view when it has one). */
    private fun drawItem(oc: Canvas, ev0: SceneEval, item: DrawItem, t0: Float, gpu: Boolean, keep: Boolean, below: Boolean = false) {
        // inside a Fake time container: its own evaluation and time
        val ev = item.ev ?: ev0
        val t = item.t ?: t0
        val st = item.st
        val s = size.toFloat()
        // before the element is drawn: its mask uses the same effect renderer as its layer
        val trace = FrameTrace.now.get()
        if (item.group != null) {
            if (below) trace.part(FrameTrace.Kind.CUT, st.el.id) { cutBelow(oc, ev, item, t, gpu) }
            // (its members by the scene as a whole: each knows its own time)
            val plain = if (depthInto != null) DepthOut.without(st.el) else null
            trace.part(FrameTrace.Kind.GROUP, st.el.id, item.group.group.step, item.t, { trace?.put(it, item.blend.label, item.alpha / 255f) }) {
                val (drawn, pad) = FramePerf.time("group ${st.el.name}") { drawGroup(ev, item, t, gpu) }
                drawItem(oc, ev, item, drawn, pad, t, gpu, deep = plain == null)
            }
            if (plain != null) trace.part(FrameTrace.Kind.DEPTH, st.el.id) { onlyDepth(depthInto!!, ev, item, t, gpu) }
            return
        }
        if (below) trace.part(FrameTrace.Kind.CUT, st.el.id) { cutBelow(oc, ev, item, t, gpu); cutForLens(oc, ev, item, t, gpu) }
        trace.part(FrameTrace.Kind.ELEMENT, st.el.id, null, item.t, { trace?.put(it, item.blend.label, item.alpha / 255f) }) { drawAlone(oc, ev, item, t, gpu, keep) }
    }

    /** What the frame debugger's [FrameTrace] (if one is written) notes as a part of the picture: all that [block] draws; [then] when it is done. */
    private inline fun <T> FrameTrace?.part(kind: FrameTrace.Kind, id: String?, step: com.subspace.stickerlab.data.RenderStep? = null, time: Float? = null, then: (FrameTrace.Node) -> Unit = {}, block: () -> T): T {
        if (this == null) return block()
        val n = begin(kind, id, step, time)
        try { return block() } finally { end(n, dropEmpty = kind != FrameTrace.Kind.ELEMENT); then(n) }
    }

    /** [item], a single element, drawn and put into [oc]. */
    private fun drawAlone(oc: Canvas, ev: SceneEval, item: DrawItem, t: Float, gpu: Boolean, keep: Boolean) {
        val st = item.st
        // (the depth picture without the effects that do not write there: drawn once more for it)
        val plain = if (depthInto != null) DepthOut.without(st.el) else null
        layerOf(ev, item, st, t, gpu, keep)?.let { (it, drawn, pad) -> drawItem(oc, ev, it, drawn, pad, t, gpu, deep = plain == null) } ?: if (plain == null) return else Unit
        if (plain != null) FrameTrace.now.get().part(FrameTrace.Kind.DEPTH, st.el.id) { onlyDepth(depthInto!!, ev, item, t, gpu) }
        depthInto?.let { depthOut(it, ev, item, t, gpu) }
    }

    /** The finished layer of [st] (the element of [item], or as it is drawn for something else), its room, and how it is put in. */
    private fun layerOf(ev: SceneEval, item: DrawItem, st: ElementState, t: Float, gpu: Boolean, keep: Boolean): Triple<DrawItem, Layer, Float>? {
        val direct = filmedDirect(st, item.view)
        bgView = if (filmedWithRoom(st.el)) item.room ?: item.view else null
        bgViewParticles = st.el.kind == ElementKind.PARTICLES
        particleView = if (direct) item.view else null
        val (drawn, pad) = (try { drawElement(ev, st, t, gpu, keep) } finally { bgView = null; particleView = null }) ?: return null
        // drawn through the camera already: put in as it is
        return Triple(if (direct) DrawItem(st, item.alpha, item.blend, null, item.settled, item.ev, item.t, item.depth) else item, drawn, pad)
    }

    /**
     * [item] drawn into the depth picture [dc] alone, without the effects that do not write there ([DepthOut.without]). Of a group
     * whose effects are all like that, each member with its own depth, as if they were not drawn together.
     */
    private fun onlyDepth(dc: Canvas, ev0: SceneEval, item: DrawItem, t0: Float, gpu: Boolean) {
        val ev = item.ev ?: ev0; val t = item.t ?: t0
        val st = DepthOut.without(item.st.el)?.let(item.st::drawnAs) ?: item.st
        val g = item.group
        if (g == null) { layerOf(ev, item, st, t, gpu, false)?.let { (it, drawn, pad) -> putDepth(dc, it, drawn, pad) }; return }
        if (st.el.mods.none { it.on }) {
            val n = dc.save()
            item.view?.let { dc.concat(it) }
            g.items.forEach { onlyDepth(dc, ev, it, t, gpu) }
            dc.restoreToCount(n)
            return
        }
        val p = DrawItem(st, item.alpha, item.blend, item.view, item.settled, item.ev, item.t, item.depth, g, item.room)
        val (drawn, pad) = drawGroup(ev, p, t, gpu)
        putDepth(dc, p, drawn, pad)
    }

    /** [item]'s layer [drawn] filled with its depth, into the depth picture [dc]. */
    private fun putDepth(dc: Canvas, item: DrawItem, drawn: Layer, drawnPad: Float) {
        val st = item.st; val s = size.toFloat()
        depthPaint.alpha = item.alpha
        depthPaint.colorFilter = android.graphics.PorterDuffColorFilter(DepthPicture.gray(item.depth), PorterDuff.Mode.SRC_IN)
        item.view?.let { dc.save(); dc.concat(it) }
        drawn.draw(dc, st.wrapX - drawnPad, -drawnPad, depthPaint)
        if (st.wrapX != 0f) drawn.draw(dc, st.wrapX - sign(st.wrapX) * s - drawnPad, -drawnPad, depthPaint)
        if (item.view != null) dc.restore()
    }

    /** What [item]'s Depth output nodes draw, into the depth picture [dc] over the element's own depth. */
    private fun depthOut(dc: Canvas, ev: SceneEval, item: DrawItem, t: Float, gpu: Boolean) {
        val st = item.st
        val s = size.toFloat()
        for (d in DepthOut.of(st.el)) FrameTrace.now.get().part(FrameTrace.Kind.DEPTH, st.el.id) {
            bgView = if (filmedWithRoom(st.el)) item.view else null
            bgViewParticles = st.el.kind == ElementKind.PARTICLES
            val (layer, pad) = (try { drawElementNow(ev, st.drawnAs(d.el), t, gpu) } finally { bgView = null }) ?: return@part
            depthPaint.alpha = item.alpha
            depthPaint.colorFilter = if (d.added) DepthOut.addedTo(item.depth) else null
            val n = dc.save()
            item.view?.let { dc.concat(it) }
            layer.draw(dc, st.wrapX - pad, -pad, depthPaint)
            if (st.wrapX != 0f) layer.draw(dc, st.wrapX - sign(st.wrapX) * s - pad, -pad, depthPaint)
            dc.restoreToCount(n)
        }
    }

    /** [item]'s finished layer [drawn] (with [drawnPad] room) put into [oc]. */
    private fun drawItem(oc: Canvas, ev: SceneEval, item: DrawItem, drawn: Layer, drawnPad: Float, t: Float, gpu: Boolean, deep: Boolean = true) {
        val st = item.st
        val s = size.toFloat()
        if (deep) depthInto?.let { putDepth(it, item, drawn, drawnPad) }
        val screen = screenMods(st.el)
        if (screen.isNotEmpty()) { drawOnScreen(oc, ev, item, drawn, drawnPad, screen, t, gpu); return }
        layerPaint.alpha = item.alpha
        layerPaint.blendMode = blendOf(item.blend)
        val view = item.view
        val through = view != null
        if (through) { oc.save(); oc.concat(view) }
        if (item.group == null) lens(item)?.let { m ->
            // its picture instead of what is below: each as much as the element is to be seen
            if (!m.clip) { lensPaint.alpha = item.alpha; oc.drawRect(-drawnPad, -drawnPad, s + drawnPad, s + drawnPad, lensPaint) }
            layerPaint.blendMode = android.graphics.BlendMode.PLUS
        }
        fun put(p: Paint) {
            drawn.draw(oc, st.wrapX - drawnPad, -drawnPad, p)
            if (st.wrapX != 0f) drawn.draw(oc, st.wrapX - sign(st.wrapX) * s - drawnPad, -drawnPad, p)
        }
        if (MultiplyAdd.on(item.blend)) MultiplyAdd.draw(layerPaint) { put(it) } else put(layerPaint)
        if (through) oc.restore()
    }

    /**
     * GPU: the elements of [run] (back to front) put together into one layer kept in the
     * [LayerCache], so a later frame draws one texture instead of each of them. The key holds
     * every member's own key and how it is put in (opacity, blend, roll offset, the camera's view);
     * members that look the same all loop long make it reusable across frames,
     * so the bundle is only reused when each of them would look the same. When it is drawn anew,
     * members are taken from the cache if kept there, else drawn and kept on their own too: when
     * the bundle changes (an element joins or leaves it, one of them is edited, one is hidden),
     * the unchanged members are put together again from their kept layers instead of redrawn.
     */
    private fun drawBundle(oc: Canvas, ev: SceneEval, run: List<DrawItem>, t: Float) = FramePerf.time("bundle") { drawBundleTimed(oc, ev, run, t) }

    private fun drawBundleTimed(oc: Canvas, ev: SceneEval, run: List<DrawItem>, t: Float) {
        val key = buildString {
            // no time of its own: each member's key holds the time, or its place when it looks the same all loop long
            append("bundle|").append(size).append('|').append(fixedPad)
            val v = FloatArray(9)
            for (m in run) {
                append('\n').append(elementKey(m.ev ?: ev, m.st)).append('|').append(m.alpha).append('|').append(m.blend.ordinal)
                    .append('|').append(m.st.wrapX.toRawBits())
                // the camera's view of each member (with a field of view they differ)
                m.view?.let { mv -> mv.getValues(v); append("|v"); for (x in v) append(',').append(x.toRawBits()) }
            }
        }
        LayerCache.get(key, nodes.pins)?.let { oc.drawBitmap(it.bitmap, 0f, 0f, null); return }
        val t0 = System.nanoTime()
        val sf = nodes.surface(size, size)
        for (m in run) drawItem(sf.canvas, ev, m, t, gpu = true, keep = true)
        val layer = sf.finish() as NodeLayer
        // kept only when asked for again (see LayerCache.admit)
        if (!LayerCache.admit(key)) { layer.draw(oc, 0f, 0f, null); return }
        val kept = try { GpuFx.keep(layer.node, size, size) } catch (e: Throwable) { LayerCache.failed(e); null }
        if (kept == null) { layer.draw(oc, 0f, 0f, null); return }
        val e = LayerCache.Entry(key, kept.first, kept.second, 0f, costNs = System.nanoTime() - t0, owners = run.mapTo(HashSet()) { it.st.el.id })
        LayerCache.put(e, nodes.pins)
        oc.drawBitmap(e.bitmap, 0f, 0f, null)
    }

    /** Element keys of the document as edited (without curve values at a time), for [LayerHistory]. */
    private var baseKeys: ElementKeys? = null
    private var baseKeysDoc: AnimDoc? = null

    /** Notes [el] in the [LayerHistory]: true = it has not changed lately (may be bundled). */
    private fun settled(ev: SceneEval, el: com.subspace.stickerlab.data.Element): Boolean {
        // the document as edited: curve-driven values differ at every time but are no edit
        val base = ev.base
        // live physics: every frame is new
        if (base.livePose != null || Buffers.fresh(el.mods)) return false
        if (baseKeysDoc !== base) {
            baseKeys = if (keysDoc === base) keys else SharedWork.keys(base)
            baseKeysDoc = base
        }
        val be = base.element(el.id) ?: return false
        val k = baseKeys!!.key(el.id)
        var sig = k.hashCode().toLong()
        sig = sig * 31 + k.length
        sig = sig * 31 + be.blend.ordinal
        sig = sig * 31 + base.opacityOf(be).toRawBits()
        val unchanged = LayerHistory.settled(el.id, sig, el = be)
        // combining around the element being edited: all others may join the kept runs below and
        // above it (each run's key holds every member's look at this moment, so a run is only
        // reused when none of them changed); not when a group or bundle is edited (it changes others)
        if (LayerHistory.combineAround) {
            val f = LayerHistory.focus?.let { base.element(it) }
            if (f != null && f.kind.draws && f.kind != com.subspace.stickerlab.data.ElementKind.FX_BUNDLE) {
                var p: com.subspace.stickerlab.data.Element? = be
                while (p != null) { if (p.id == f.id) return false; p = p.parentId?.let { base.element(it) } }
                return true
            }
        }
        return unchanged
    }

    /**
     * How [el]'s finished layer goes onto the scene. A Background has no picture of its own under
     * its first effect, so in its layer that effect's blend mode has nothing to mix with: it is
     * the mode the layer mixes with the scene below by (unless the element has one of its own).
     */
    private fun ontoScene(el: Element): com.subspace.stickerlab.data.ElementBlend {
        if (el.kind != ElementKind.BACKGROUND || el.pattern.on || el.blend != com.subspace.stickerlab.data.ElementBlend.NORMAL) return el.blend
        val first = activeMods(el).firstOrNull { it.opacity > 0f && it.id != "adjust" } ?: return el.blend
        return com.subspace.stickerlab.data.ElementBlend.entries.firstOrNull { it.name == first.blend.name } ?: el.blend
    }

    private fun blendOf(b: com.subspace.stickerlab.data.ElementBlend): android.graphics.BlendMode = when (b) {
        com.subspace.stickerlab.data.ElementBlend.NORMAL -> android.graphics.BlendMode.SRC_OVER
        com.subspace.stickerlab.data.ElementBlend.MULTIPLY -> android.graphics.BlendMode.MULTIPLY
        com.subspace.stickerlab.data.ElementBlend.SCREEN -> android.graphics.BlendMode.SCREEN
        com.subspace.stickerlab.data.ElementBlend.OVERLAY -> android.graphics.BlendMode.OVERLAY
        com.subspace.stickerlab.data.ElementBlend.ADD, com.subspace.stickerlab.data.ElementBlend.MULTIPLY_ADD -> android.graphics.BlendMode.PLUS
        com.subspace.stickerlab.data.ElementBlend.SOFT_LIGHT -> android.graphics.BlendMode.SOFT_LIGHT
        com.subspace.stickerlab.data.ElementBlend.DARKEN -> android.graphics.BlendMode.DARKEN
        com.subspace.stickerlab.data.ElementBlend.LIGHTEN -> android.graphics.BlendMode.LIGHTEN
        com.subspace.stickerlab.data.ElementBlend.DIFFERENCE -> android.graphics.BlendMode.DIFFERENCE
        com.subspace.stickerlab.data.ElementBlend.COLOR -> android.graphics.BlendMode.COLOR
        com.subspace.stickerlab.data.ElementBlend.HUE -> android.graphics.BlendMode.HUE
        com.subspace.stickerlab.data.ElementBlend.LUMINOSITY -> android.graphics.BlendMode.LUMINOSITY
    }

    /** What element layers depend on, for the document being drawn ([LayerCache]). */
    private var keys: ElementKeys? = null
    private var keysDoc: AnimDoc? = null

    /**
     * Element keys of the document at this moment. Compared by object: a deep comparison of two
     * documents (every frame with curves makes a new one) costs about as much as new keys, whose
     * texts are mostly shared with the last ones anyway ([ElementKeys]).
     */
    private fun keysOf(doc: AnimDoc): ElementKeys {
        if (keysDoc !== doc) { keys = if (baseKeysDoc === doc) baseKeys else SharedWork.keys(doc); keysDoc = doc }
        return keys!!
    }

    /**
     * What else [st]'s layer at the time of [ev] depends on: size, room, its pictures, and the time
     * ([timePart]: or, when [mods] look the same all loop long, only where the element is).
     */
    private fun keyTail(ev: SceneEval, st: ElementState, mods: List<com.subspace.stickerlab.data.Effect> = activeMods(st.el), grabbedBy: Set<String> = emptySet(), time: String = timePart(ev, st, mods)): String {
        val sprite = ev.doc.element(st.el.particleSprite)?.let { ev.state(it.id)?.picture }
        val born = if (st.el.particleEmitter.isEmpty()) "" else "|e" + (EmitterPictures.of(ev, st)?.let { "${ElementKeys.serial(it.bitmap)}/${it.on?.toShortString()}" } ?: "")
        // (the pictures a Background is cut to)
        val cut = EffectReach.deep(mods).mapNotNull { it.cutElement }.flatMap { CutShapes.elements(ev.doc, it, st.el.id) }
            .joinToString("") { "|c" + ElementKeys.serial(ev.state(it.id)?.picture) }
        // (the pictures of what an effect is moved by)
        val moved = EffectReach.deep(mods).filter(Movers::used).flatMap { Movers.elements(ev.doc, st.el.id, it) }
            .joinToString("") { "|m" + ElementKeys.serial(ev.state(it.id)?.picture) }
        return "$size|$fixedPad${GpuFast.keyMark}${NodeCopies.mark(mods)}|$time|${ElementKeys.serial(st.picture)}|${ElementKeys.serial(sprite)}$cut$moved$born" + grabKeys(ev, st.el, mods, grabbedBy)
    }

    /**
     * The time in a layer key, or, for an element that looks the same at every moment of the loop
     * (a picture whose effects do not change over time, see [still]), where it is in the frame
     * instead: then every frame with the element in the same place (all of them when it does not
     * move) shares one kept layer instead of one per frame. The world matrix fixes where the
     * picture is drawn, and the bounds, center and anchors the effects work with.
     */
    private fun timePart(ev: SceneEval, st: ElementState, mods: List<com.subspace.stickerlab.data.Effect>): String {
        if (!still(st.el, mods)) return repeatingTime(ev, st) ?: "t${ev.t.toRawBits()}"
        val v = FloatArray(9)
        st.world.getValues(v)
        val f = FloatArray(9).also { if (st.felt !== st.world) st.felt.getValues(it) }
        return buildString {
            append('w')
            for (x in v) append(x.toRawBits()).append(',')
            if (st.felt !== st.world) { append('f'); for (x in f) append(x.toRawBits()).append(',') }
            st.pan?.let { append('p').append(it.x.toRawBits()).append(',').append(it.y.toRawBits()) }
            append(st.hw.toRawBits()).append(',').append(st.hh.toRawBits())
        }
    }

    /**
     * The [timePart]s a layer of [st] with only its effects [mods] may have been kept under: this
     * moment, or, if it repeated before more effects came on top (they may not repeat), its place
     * in any period that divides the loop.
     */
    private fun timeParts(ev: SceneEval, st: ElementState, mods: List<com.subspace.stickerlab.data.Effect>): List<String> {
        val now = timePart(ev, st, mods)
        if (still(st.el, mods)) return listOf(now)
        val n = ev.base.output.frames
        val f = ev.t * n
        val i = Math.round(f)
        if (kotlin.math.abs(f - i) > 1e-3f) return listOf(now)
        return (listOf(now, "t${ev.t.toRawBits()}") + (1 until n).filter { n % it == 0 }.map { "r${Math.floorMod(i, it)}/$it/$n" }).distinct()
    }

    /**
     * For an element that repeats within the loop ([LoopPeriod]): where [ev]'s frame is in its
     * period, so that each repeat finds the layer of the first; null = it does not repeat, or
     * this moment is not one of the loop's frames.
     */
    private fun repeatingTime(ev: SceneEval, st: ElementState): String? {
        val n = ev.base.output.frames
        val f = ev.t * n
        val i = Math.round(f)
        if (kotlin.math.abs(f - i) > 1e-3f) return null
        val p = LoopPeriod.cached(ev.base, size, ev.source).element[st.el.id] ?: return null
        return "r${Math.floorMod(i, p)}/$p/$n"
    }

    /**
     * The effects drawn on [el]'s layer (the color adjustment first), as in [drawElementNow]. A
     * Background's picture is its leading Background effects: the adjustment comes after them.
     */
    private fun activeMods(el: Element): List<com.subspace.stickerlab.data.Effect> {
        // screen space effects come after the camera ([drawOnScreen])
        val mods = el.mods.filter {
            it.on && !it.type.isText && !ScreenDefault.on(it, el) && com.subspace.stickerlab.data.RenderSteps.of(el, it) == com.subspace.stickerlab.data.RenderStep.OWN &&
                (el.kind != ElementKind.PARTICLES || it.space != EffectSpace.PER_PARTICLE)
        }
        val adj = el.adjustMod() ?: return com.subspace.stickerlab.data.Masks.paired(mods)
        val at = if (el.kind == ElementKind.BACKGROUND) mods.indexOfFirst { it.type != com.subspace.stickerlab.data.EffectType.BACKGROUND }.let { if (it < 0) mods.size else it } else 0
        return com.subspace.stickerlab.data.Masks.paired(mods.subList(0, at) + adj + mods.subList(at, mods.size))
    }

    /**
     * How many of the drawn effects [active] (see [activeMods]) come before effect [hot] of [el]
     * (an effect id, "adjust" for the color adjustment): those are kept while it is edited. Also
     * when [hot] was just switched off and so is not drawn: then the ones before where it sits.
     * -1 = not known (the adjustment set back to none).
     */
    private fun splitAt(el: Element, active: List<com.subspace.stickerlab.data.Effect>, hot: String): Int {
        active.indexOfFirst { it.id == hot }.let { if (it >= 0 || hot == "adjust") return it }
        // where an effect sits among the drawn ones (they run in the list's order)
        fun at(id: String): Int = el.mods.indexOfFirst { it.id == id }
        val h = at(hot)
        if (h < 0) return -1
        // where the adjustment sits among the effects (see [activeMods])
        val adjAt = if (el.kind != ElementKind.BACKGROUND) -1f else {
            val firstOther = active.filter { it.id != "adjust" && it.type != com.subspace.stickerlab.data.EffectType.BACKGROUND }
                .minOfOrNull { a -> at(a.id) }
            firstOther?.let { it - 0.5f } ?: Float.MAX_VALUE
        }
        return active.count { a -> (if (a.id == "adjust") adjAt else at(a.id).toFloat()) < h }
    }

    /** Which of the element's effects are on its own picture, when some work on its children ([RenderGroups]). */
    private fun stepMark(ev: SceneEval, el: Element): String =
        if (ev.doc.element(el.id)?.let(com.subspace.stickerlab.data.RenderSteps::used) != true) "" else "|own" + activeMods(el).joinToString(",") { it.id }

    /** The [LayerCache] key of [st]'s finished layer at loop time [t] of [ev]. */
    private fun elementKey(ev: SceneEval, st: ElementState): String =
        "${keysOf(ev.doc).key(st.el.id)}${stepMark(ev, st.el)}|${keyTail(ev, st)}" + keyEnd(ev, st) + screenReach(st.el, screenMods(st.el)).let { if (it == 0) "" else "|read$it" }

    /** The end of an [elementKey]: the room for the camera, the view it is drawn through, a live pose. */
    private fun keyEnd(ev: SceneEval, st: ElementState): String =
        (if (filmedWithRoom(st.el)) camRoom().let { room -> if (room == 0 || !st.el.kind.pictured) "|cam$room" else "|cam$room" + FloatArray(9).also { a -> bgView?.getValues(a) }.joinToString(",") { it.toRawBits().toString() } } else "") + (particleView?.let { v -> FloatArray(9).also { v.getValues(it) }.joinToString(",", "|pv") { it.toRawBits().toString() } } ?: "") + (ev.base.livePose?.let { "|live${System.identityHashCode(it)}" } ?: "")

    /** [layer] ([edge]² with [pad] room) kept in the [LayerCache] as [key] ([protectFor]: see [LayerCache.Entry]); null = could not be kept. */
    /**
     * [t0] = when drawing the layer started: the time until it is kept is its cost
     * ([LayerCache.Entry.costNs]); [sig] = the element as it is now, to note that cost under
     * ([LayerCache.noteCost]).
     */
    private fun keep(key: String, layer: Layer, edge: Int, pad: Float, protectFor: String? = null, t0: Long = System.nanoTime(), sig: String? = null, owners: Set<String> = emptySet(), crop: Boolean = false): LayerCache.Entry? {
        val node = (layer as? NodeLayer)?.takeIf { it.w == edge && it.h == edge }?.node
            ?: nodes.surface(edge, edge).let { sf -> layer.draw(sf.canvas, 0f, 0f, null); (sf.finish() as NodeLayer).node }
        // [crop]: only the part with anything in it, so more layers fit in the memory
        val part = if (crop && GpuFast.areas) Areas.crop(layer.area, edge, edge) else null
        if (!LayerCache.fits((part?.let { it.width().toLong() * it.height() } ?: (edge.toLong() * edge)) * 4)) return null
        val kept = try { GpuFx.keep(node, edge, edge, part) } catch (e: Throwable) { LayerCache.failed(e); null } ?: return null
        val cost = System.nanoTime() - t0
        sig?.let { LayerCache.noteCost(it, cost) }
        return LayerCache.Entry(key, kept.first, kept.second, pad, protectFor, cost, owners, part, edge, layer.area).also { LayerCache.put(it, nodes.pins) }
    }

    /**
     * [st]'s finished layer and its room around the frame (see [drawElementNow]); on the GPU with
     * [keepLayers], taken from the [LayerCache] when the element is unchanged, else drawn and kept
     * ([keep]; false = drawn but not kept, for a bundle that is kept as a whole).
     */
    private fun drawElement(ev: SceneEval, st: ElementState, t: Float, gpu: Boolean, keep: Boolean = true): Pair<Layer, Float>? =
        FramePerf.time("element ${st.el.name}") { drawElementTimed(ev, st, t, gpu, keep) }

    private fun drawElementTimed(ev: SceneEval, st: ElementState, t: Float, gpu: Boolean, keep: Boolean): Pair<Layer, Float>? {
        // a sheet: an element that looks the same in its cells is recorded once
        val sh = sheet
        if (sh != null && gpu && !chainable(st.el)) {
            val key = elementKey(ev, st)
            sh.elements[key]?.let { return it }
            return drawElementNow(ev, st, t, gpu)?.also { if (it.first is NodeLayer) sh.elements[key] = it }
        }
        // a chained background is only a shader: nothing worth keeping
        if (!gpu || !keepLayers || !LayerCache.available || chainable(st.el) || Buffers.fresh(st.el.mods)) return drawElementNow(ev, st, t, gpu)
        val key = FramePerf.time("layer keys") { elementKey(ev, st) }
        LayerCache.get(key, nodes.pins)?.let { return it.layer to it.pad }
        // being changed right now (a slider dragged): the next change makes it stale before any
        // later frame could use it, so waiting for the GPU to keep it is wasted
        if (!keep || LayerHistory.active(st.el.id)) return drawElementNow(ev, st, t, gpu)
        // RAM saver: an element that was quick to draw is drawn every frame instead of kept
        val sig = keysOf(ev.doc).key(st.el.id)
        if (LayerCache.isCheap(sig)) return drawElementNow(ev, st, t, gpu)
        val t0 = System.nanoTime()
        val (layer, pad) = drawElementNow(ev, st, t, gpu) ?: return null
        // drawn as a layer kept already (the start of a stack that is all of it now): not kept twice
        if (layer is PartLayer || (layer as? BitmapLayer)?.bitmap?.config == Bitmap.Config.HARDWARE) return layer to pad
        // (a repeating element's layer is sure to be asked for again: kept at once)
        if (!LayerCache.admit(key) && repeatingTime(ev, st) == null) return layer to pad
        val e = FramePerf.time("keep layer") { keep(key, layer, size + 2 * pad.roundToInt(), pad, t0 = t0, sig = sig, owners = setOf(st.el.id), crop = true) } ?: return layer to pad
        return e.layer to pad
    }

    /**
     * Draws [st] onto a layer of its own with its effects: the finished layer and how much room it
     * has around the frame (its top left is that far outside the frame); null = nothing to draw.
     */
    private fun drawElementNow(ev: SceneEval, st: ElementState, t: Float, gpu: Boolean, chainTry: Boolean = false): Pair<Layer, Float>? {
        val el = st.el
        // exact distortions: its effects as one shader without edges; when one of them cannot
        // join the chain, drawn again as a picture with room around the frame
        // (not while one of its effects is tried on the CPU: see [CpuTry])
        if (!chainTry && gpu && chainable(el) && !(keepLayers && CpuTry.modFor(el.id) != null)) {
            drawElementNow(ev, st, t, gpu, chainTry = true)?.let { if (it.first is ShaderLayer) return it }
            chainFailed[el.id] = activeMods(el).hashCode()
        }
        when (el.kind) {
            ElementKind.IMAGE, ElementKind.TEXT, ElementKind.SHAPE, ElementKind.TEXTURE -> if (st.picture == null) return null
            ElementKind.GROUP, ElementKind.FOLDER, ElementKind.FX_BUNDLE, ElementKind.FAKE_MOTION, ElementKind.FAKE_TIME, ElementKind.FORCE_FIELD, ElementKind.COLLIDER, ElementKind.CAMERA -> return null
            ElementKind.PARTICLES, ElementKind.BACKGROUND -> {}
        }
        val active = activeMods(el)
        // images with copies get room around the frame (see [padded])
        // bones reaching past the frame (e.g. peeking in from an edge) need the picture there too: they swing it into view
        // a background with effects that move or warp its picture: room around the frame too, so
        // they pull in more background instead of the empty edge (it looked cut off)
        val isBg = el.kind == ElementKind.BACKGROUND
        val bgMoves = isBg && active.any { it.type !in FLAT_FX && it.spec.group !in FLAT_GROUPS }
        // seen through a moving / zoomed camera: room for what the camera's view brings into the frame
        // (a plain picture inside the frame has nothing out there to show)
        val camRoom = if (filmedWithRoom(el) && !(el.kind.pictured && active.isEmpty() && stickOut(ev.bounds(st)) <= 0f)) camRoom() else 0
        val bgRoom = !chainTry && (bgMoves || camRoom > 0)
        val copies = !chainTry && el.kind.pictured && (EffectReach.deep(active).any { it.on && it.type in COPIES } || bendsPastFrame(el, active, ev.bounds(st)))
        // picture past the frame edge that a blur, glow, shadow… spreads into the frame
        val spread = if (chainTry || isBg || !el.kind.pictured || copies) 0 else spreadRoom(active, ev.bounds(st), el.id.hashCode())
        // particles fly anywhere: what their effects pull in from past what the camera sees
        val camSpread = if (bgRoom && !isBg) ceil(EffectReach.of(active, size.toFloat())).toInt() else 0
        // what its effects (and its screen effects above them) read past the frame: drawn too
        val screenNeed = screenReach(el, screenMods(el))
        // (a picture has nothing out there unless an effect paints around it)
        val around = isBg || !el.kind.pictured || active.any(::paintsAround)
        val sampled = if (chainTry || !around) 0 else ceil(
            SampleReach.of(active, {
                val s = size.toFloat()
                val b = if (isBg) RectF(0f, 0f, s, s) else ev.bounds(st)
                SampleReach.Area(b.centerX() / s, b.centerY() / s, max(b.width(), b.height()) / 2 / s, RectF(b.left / s, b.top / s, b.right / s, b.bottom / s), el.id.hashCode())
            }, screenNeed / inner.toFloat()) * size / 8f,
        ).toInt() * 8
        val withCopies = bgRoom || copies || spread > 0 || sampled > 0
        val room0 = {
            when {
                bgRoom -> max(camRoom + camSpread + (if (bgMoves) ceil(size * BG_ROOM).toInt() else 0), if (copies) reach(active, ev.bounds(st)) else 0)
                copies -> reach(active, ev.bounds(st))
                else -> spread
            }
        }
        val need = { max(room0(), if (sampled > 0) sampled + camRoom else 0) }
        val surface: Surface
        val pad: Int
        val effects: () -> Effects
        if (gpu) {
            pad = if (withCopies) gpuPad(need()) else 0
            val edge = size + 2 * pad
            surface = nodes.surface(edge, edge)
            effects = { gpuEffects(edge) }
        } else {
            val room = if (withCopies) padded(need(), if (isBg) (size * PANEL_ROOM).toInt() else size) else null
            pad = room?.third ?: 0
            val target = room?.first ?: layer
            surface = BitmapSurface(target)
            surface.canvas.drawColor(0, PorterDuff.Mode.CLEAR)
            effects = { room?.second ?: mods }
        }
        val o = pad.toFloat()
        val lc = surface.canvas
        lc.translate(o, o)
        val s = size.toFloat()
        // chaining: the base is a shader (below), nothing drawn
        if (!chainTry) when (el.kind) {
            ElementKind.IMAGE, ElementKind.TEXT, ElementKind.SHAPE, ElementKind.TEXTURE -> drawPicture(st, lc, imagePaint, t)
            ElementKind.PARTICLES -> drawParticles(ev, st, t, lc)
            // (old documents: its own pattern, now a Background effect, see Migration.patternsToEffects)
            ElementKind.BACKGROUND -> if (el.pattern.on) lc.drawRect(-o, -o, s + o, s + o, Patterns.paint(el.pattern, size, t, patternPaint))
            ElementKind.GROUP, ElementKind.FOLDER, ElementKind.FX_BUNDLE, ElementKind.FAKE_MOTION, ElementKind.FAKE_TIME, ElementKind.FORCE_FIELD, ElementKind.COLLIDER, ElementKind.CAMERA -> {}
        }
        val drawnBase = surface.finish()
        // a picture (its letters not moving on their own) lies within its box
        if (GpuFast.areas && el.kind.pictured && textMods(el).isEmpty()) (drawnBase as? NodeLayer)?.let { l ->
            l.area = Areas.of(RectF(ev.bounds(st)).apply { offset(o, o) })
            // (the mesh of the bones asks)
            if (GpuFast.cells && active.firstOrNull()?.type == com.subspace.stickerlab.data.EffectType.BEND) l.plain = st.picture?.let { p -> st.content?.let { m -> PlainPicture(p.bitmap, Matrix(m).apply { postTranslate(o, o) }) } }
        }
        val base = if (!chainTry) drawnBase else when (el.kind) {
            // the picture itself, placed in the frame: later effects read it straight from the image
            ElementKind.IMAGE, ElementKind.TEXT, ElementKind.SHAPE, ElementKind.TEXTURE -> {
                val p = st.picture ?: return null
                ShaderLayer(android.graphics.BitmapShader(p.bitmap, android.graphics.Shader.TileMode.DECAL, android.graphics.Shader.TileMode.DECAL).apply {
                    setLocalMatrix(st.content!!)
                    filterMode = android.graphics.BitmapShader.FILTER_MODE_LINEAR
                })
            }
            else -> ShaderLayer(null)
        }
        if (active.isEmpty()) { FrameTrace.now.get()?.base(base, RectF(o, o, o + s, o + s)); return base to o }
        val global = el.kind == ElementKind.PARTICLES
        val sysCenter = MatrixMath.map(st.world, 0f, 0f)
        // a background fills the frame: its effects work on the whole frame
        val b = if (el.kind == ElementKind.BACKGROUND) RectF(0f, 0f, s, s) else ev.bounds(st)
        val globalSpaceOnly = global && active.all { it.space == EffectSpace.GLOBAL }
        val center = if (globalSpaceOnly) PointF(s / 2, s / 2) else sysCenter
        val radius = if (global) max(max(b.width(), b.height()) / 2, s * 0.25f) else max(b.width(), b.height()) / 2
        // frame -> layer pixels (shifted by the room around the frame, if any)
        fun pt(p: PointF) = PointF(p.x + o, p.y + o)
        fun mx(m: Matrix) = Matrix(m).apply { postTranslate(o, o) }
        val lb = RectF(if (globalSpaceOnly) RectF(0f, 0f, s, s) else b).apply { offset(o, o) }
        val edge = size + 2 * pad
        val ctx = EffectContext(
            edge, edge, t, s, base, pt(center), radius, lb,
            keyMask = st.picture?.keyMask, keyMatrix = st.content?.let(::mx),
            anchor = { ref -> ev.refWorld(el, ref)?.let(::pt) },
            drawBase = { tt, c, paint -> c.save(); c.translate(o, o); drawBase(ev.base, el.id, tt, c, paint, ev); c.restore() },
            seed = el.id.hashCode(),
            pivot = if (el.pivot.on) pt(MatrixMath.map(st.world, el.pivot.x * s, el.pivot.y * s)) else null,
            boneSystem = if (el.boneSystem.bones.isEmpty()) null else { amount, stiff, spring, limit ->
                boneSystemPose(ev, st, amount, stiff, spring, limit)?.let { BonePose(it.tree, mx(it.world), it.bones, it.s, it.skin, it.grid) }
            },
            particles = { id, tt -> particleView(ev, id, tt, o) },
            boneSystemAt = if (el.boneSystem.bones.isEmpty()) null else { tt, amount, stiff, spring, limit ->
                boneSystemPose(ev, st, amount, stiff, spring, limit, tt)?.let { BonePose(it.tree, mx(it.world), it.bones, it.s, it.skin, it.grid) }
            },
            boneSettings = el.mods.firstOrNull { it.on && it.type == com.subspace.stickerlab.data.EffectType.BEND }
                ?.let { floatArrayOf(it.p("amount"), it.p("stiffness"), it.p("spring"), if (it.p("limits") > 0.5f) it.p("limit") / 100f else -1f, it.p("smooth")) }
                ?: floatArrayOf(1f, 0f, 0f, -1f, 0.5f),
            moveTo = if (el.kind.pictured) { tt -> FrameTrace.now.get()?.again(tt); moveTo(ev, st, tt)?.apply { preTranslate(-o, -o); postTranslate(o, o) } } else null,
            frame = RectF(o, o, o + s, o + s),
            // seen through a moving / zooming camera: what it sees (layer pixels)
            view = if (isBg || (camRoom > 0 && el.kind.pictured)) bgView?.let { v -> RectF(0f, 0f, s, s).also { MatrixMath.inverse(v).mapRect(it); it.offset(o, o) } } else null,
        )
        ctx.element = elementNow(ev, el)
        ctx.need = screenNeed / inner.toFloat()
        ctx.sceneDepth = { below -> depthOnce(ev, el, below, gpu, edge, o) }
        ctx.drawOther = { id, c -> drawShapeOf(ev, id, el.id, c, o) }
        ctx.otherBox = { id -> shapeBox(ev, id, el.id, o) }
        ctx.movers = { react, chosen -> moversOf(ev, el.id, react, chosen) }
        ctx.walls = { wallsFor(ev, el) }
        ctx.moments = { of, chosen -> momentsOf(ev, el.id, of, chosen) }
        // what the camera sees of the layer, for the key of effects that look at it
        fun seen(mods: List<com.subspace.stickerlab.data.Effect>): String =
            ctx.view?.takeIf { EffectReach.deep(mods).any(EffectNeeds::view) }?.let { v ->
                "|v" + floatArrayOf(v.left, v.top, v.right, v.bottom).joinToString(",") { it.toRawBits().toString() }
            } ?: ""
        // the element after only its first [at] effects, when that is kept: as the start of its
        // stack, or as its finished layer from before the others were added
        fun kept(at: Int): Layer? {
            val prefix = active.subList(0, at)
            val later = active.subList(at, active.size)
            val keys = keysOf(ev.doc)
            // (Bones bend with settings other effects read; particles in global space sit elsewhere)
            val finished = if (later.any { it.type == com.subspace.stickerlab.data.EffectType.BEND } || (global && globalSpaceOnly != prefix.all { it.space == EffectSpace.GLOBAL })) null
            else keys.keyWithout(el.id, later.mapTo(HashSet()) { it.id })
            val start = keys.prefixKey(el.id, prefix)
            val end = keyEnd(ev, st)
            val sees = seen(prefix)
            for (time in timeParts(ev, st, prefix)) {
                val tail = keyTail(ev, st, prefix, time = time)
                LayerCache.find("prefix|$start|$tail|$pad|$globalSpaceOnly$sees", nodes.pins)?.let { return it.layer }
                val e = finished?.let { LayerCache.find("$it|$tail$end", nodes.pins) } ?: continue
                if (e.pad == o) return e.layer
                // kept with more room than needed now: its middle (with less, what is out there is missing)
                if (e.pad > o) return nodes.surface(edge, edge).let { sf -> e.layer.draw(sf.canvas, o - e.pad, o - e.pad, null); sf.finish() }
            }
            return null
        }
        // (kept starts of the stack were drawn without what the effects on top read past the frame)
        val mayReuse = gpu && keepLayers && !chainTry && !Buffers.fresh(active) && sampled == 0 && sheet == null && LayerHistory.ontoKept && LayerCache.available && !LayerCache.paused
        // the most of the first [most] effects that is kept already, and how many those are
        fun longestKept(most: Int): Pair<Layer, Int>? {
            if (!mayReuse || most < 1 || !LayerCache.holds(el.id)) return null
            for (k in most downTo 1) kept(k)?.let { return it to k }
            return null
        }
        // the effects before [at] drawn on the GPU, kept in the [LayerCache] when it can
        fun prefixLayer(at: Int): Layer {
            val prefix = active.subList(0, at)
            sheet?.let { s ->
                return s.prefixes.getOrPut("${keysOf(ev.doc).prefixKey(el.id, prefix)}|${keyTail(ev, st, prefix)}|$pad|$globalSpaceOnly") {
                    EdgeClamp.around(edge, edge, isBg) { effects().apply(prefix, ctx) }
                }
            }
            if (!LayerCache.available) return EdgeClamp.around(edge, edge, isBg) { effects().apply(prefix, ctx) }
            val key = "prefix|${keysOf(ev.doc).prefixKey(el.id, prefix)}|${keyTail(ev, st, prefix)}|$pad|$globalSpaceOnly${seen(prefix)}"
            return LayerCache.get(key, nodes.pins)?.layer ?: run {
                val t0 = System.nanoTime()
                val had = longestKept(at)
                if (had != null && had.second == at) return had.first
                val l = EdgeClamp.around(edge, edge, isBg) {
                    if (had == null) effects().apply(prefix, ctx) else effects().apply(prefix.subList(had.second, at), ctx.withLayer(had.first))
                }
                // the selected element: the next change of the effect on top (or another one tried) needs it again
                val again = mayReuse && !LayerCache.ramSaver && el.id == LayerHistory.focus
                if (!LayerCache.admit(key) && !again) l else keep(key, l, edge, o, protectFor = el.id, t0 = t0, owners = setOf(el.id))?.layer ?: l
            }
        }
        // an effect tried from the add menu: the effects below it from the GPU, only it (and any
        // after it) on the CPU over them, so its shader is not compiled while the menu is held
        val tryId = if (gpu && keepLayers && !chainTry) CpuTry.modFor(el.id) else null
        if (tryId != null) {
            val at = splitAt(el, active, tryId)
            if (at >= 0) cpuTail(if (at == 0) ctx.layer else prefixLayer(at), active.subList(at, active.size), ctx, edge, isBg)?.let { return it to o }
        }
        // an effect being edited: the effects before it are kept as they were (only it and those
        // after it are drawn again while its sliders move)
        // (a sheet: the effect its cells differ in; the layer before it is the same in all of them)
        val cells = sheet?.takeIf { gpu && !chainTry && it.elId == el.id }
        val hot = if (cells != null) cells.modId else if (gpu && keepLayers && LayerCache.available) LayerHistory.hotEffect(el.id) else null
        val split = if (chainTry) -1 else hot?.let { splitAt(el, active, it) } ?: -1
        if (split >= 1 || (cells != null && split == 0)) {
            val pre = prefixLayer(split)
            if (split == active.size) return pre to o
            return EdgeClamp.around(edge, edge, isBg) { effects().apply(active.subList(split, active.size), ctx.withLayer(pre)) } to o
        }
        // the element after its first [n] effects, from as much of that as is kept
        fun upTo(n: Int): Layer {
            longestKept(n)?.let { (pre, k) ->
                if (k == n) return pre
                return EdgeClamp.around(edge, edge, isBg) { effects().apply(active.subList(k, n), ctx.withLayer(pre)) }
            }
            // the start of the stack looks the same all loop long and the element stays where it is:
            // drawn once for all frames (this place was asked for in the frame before too)
            if (gpu && keepLayers && !chainTry && sheet == null && GpuFast.still && !LayerCache.ramSaver && LayerCache.available && !LayerHistory.active(el.id)) {
                val k = active.indexOfFirst { !stillFx(it) }.let { if (it < 0 || it > n) n else it }
                if (k >= 1 && k < active.size && still(el, active.subList(0, k)) && (sampled == 0 || seen(active.subList(0, k)).isEmpty())) {
                    val place = timePart(ev, st, active.subList(0, k)) + seen(active.subList(0, k))
                    if (places.put(el.id, place) == place) {
                        val pre = prefixLayer(k)
                        return if (k == n) pre else EdgeClamp.around(edge, edge, isBg) { effects().apply(active.subList(k, n), ctx.withLayer(pre)) }
                    }
                }
            }
            return EdgeClamp.around(edge, edge, isBg) { effects().apply(active.subList(0, n), ctx) }
        }
        // drawn once per slice or copy: what comes before the effect that makes them is the same picture in all
        val at = if (GpuFast.starts && gpu && !chainTry && sheet == null && debugTimes == null && !isBg && sampled == 0) active.indexOfFirst(NodeCopies::marked) else -1
        if (at >= 1 && active.subList(0, at).any { it.opacity > 0f }) {
            val prefix = active.subList(0, at)
            val pre = nodes.starts.of(el.id, "${keysOf(ev.doc).prefixKey(el.id, prefix)}|${keyTail(ev, st, prefix)}|$globalSpaceOnly${seen(prefix)}", edge, pad) { upTo(at) }
            return EdgeClamp.around(edge, edge, isBg) { effects().apply(active.subList(at, active.size), ctx.withLayer(pre)) } to o
        }
        if (!chainTry) return upTo(active.size) to o
        return ShaderChain.around(true) { effects().apply(active, ctx) } to o
    }

    /** Where each element with a still start was in the last frame this drew ([timePart]). */
    private val places = HashMap<String, String>()

    /** CPU effects per layer edge, for [cpuTail]. */
    private val cpuTryMods = HashMap<Int, EffectRenderer>()

    /**
     * [tail] drawn on the CPU over [pre] (a GPU layer, read back once): the effect being tried
     * ([CpuTry]). A new software bitmap: the frame being recorded draws it later, so nothing may
     * reuse it. Null = could not read back (drawn on the GPU as usual).
     */
    private fun cpuTail(pre: Layer, tail: List<com.subspace.stickerlab.data.Effect>, ctx: EffectContext, edge: Int, isBg: Boolean): Layer? = FramePerf.time("cpu tried effect") {
        val soft = when (pre) {
            // a kept layer (hardware bitmap): copied back from the GPU
            is BitmapLayer -> pre.bitmap.copy(Bitmap.Config.ARGB_8888, true)
            // drawn this frame: drawn on its own and read back (it is not used afterwards)
            else -> GpuFx.render(edge, edge) { c -> pre.draw(c, 0f, 0f, null) }
        }
        if (soft == null || soft.width != edge || soft.height != edge) return@time null
        val cpu = cpuTryMods.getOrPut(edge) { if (cpuTryMods.size >= 3) cpuTryMods.clear(); EffectRenderer(edge, edge) }
        val out = EdgeClamp.around(edge, edge, isBg) { cpu.apply(tail, ctx.withLayer(BitmapLayer(soft))) }
        val bmp = (out as? BitmapLayer)?.bitmap ?: return@time null
        BitmapLayer(if (bmp === soft) soft else bmp.copy(Bitmap.Config.ARGB_8888, false))
    }

    /** The hierarchy's force fields on the system [st], by where the system was at a particle's birth ([SceneFields.of]). */
    private fun fieldsOf(ev: SceneEval, st: ElementState): ((Matrix) -> List<com.subspace.stickerlab.data.ForceField>)? {
        val f = SceneFields.of(ev, st.el) ?: return null
        if (st.felt === st.world) return f
        // in a Fake motion container: by where it is shown
        val shown = MatrixMath.inverse(st.felt).apply { postConcat(st.world) }
        val made = java.util.IdentityHashMap<Matrix, Matrix>()
        return { m -> f(made.getOrPut(m) { Matrix(m).apply { postConcat(shown) } }) }
    }

    /** The Colliders the system [st] meets, [born] = where it was at a particle's birth (as felt). */
    private fun wallsOf(ev: SceneEval, st: ElementState, born: ((Float) -> Matrix)?): Colliders? {
        val shown = if (st.felt !== st.world) MatrixMath.inverse(st.felt).apply { postConcat(st.world) } else null
        return SceneFields.walls(ev, st, born?.let { f -> { tb -> f(tb).let { m -> if (shown == null) m else Matrix(m).apply { postConcat(shown) } } } }) { tt -> if (tt == ev.t) ev else evalAt(ev.base, ev.source, tt, ev) }
    }

    private fun drawParticles(ev: SceneEval, st: ElementState, t: Float, c: Canvas) {
        val el = st.el
        val spriteEl = ev.doc.element(el.particleSprite)?.takeIf { it.kind.pictured }
        val prep = spriteEl?.let { ev.state(it.id)?.picture }
        // a spritesheet image: the whole sheet, each particle picks its own frame
        val sprite = prep?.sheetOf?.bitmap ?: prep?.bitmap
        val sheet = prep?.sheet?.takeIf { prep.sheetOf != null }
        // "Leave behind": where the system was when a particle was born (sampled, cached per frame)
        val at = HashMap<Int, Matrix>()
        // "Anchor" space: the anchor in the system's own space
        val anchor = el.particleAnchor.takeIf { it.isNotEmpty() }?.let { ev.anchorWorld(it) }
            ?.let { w -> MatrixMath.map(MatrixMath.inverse(st.world), w.x, w.y) }
        // in a Fake motion container: simulated where the system feels it is, then shown where it is
        val n = c.save()
        // seen through the camera without effects of its own: drawn through its view ([filmedDirect])
        particleView?.let { c.concat(it) }
        if (st.felt !== st.world) c.concat(MatrixMath.inverse(st.felt).apply { postConcat(st.world) })
        val behind = { tb: Float ->
            val k = (tb * BIRTH_STEPS).roundToInt().mod(BIRTH_STEPS)
            at.getOrPut(k) {
                val tk = k / BIRTH_STEPS.toFloat()
                val then = evalAt(ev.base, ev.source, tk, ev)
                ParticleSpace.carried(ev, then, st)?.let { return@getOrPut it }
                val m = then.state(el.id)?.felt ?: st.felt
                // a felt drift: where it was then, the short way round the loop
                drift(ev, el.id, tk)?.let { p -> Matrix(m).apply { postTranslate(p.x, p.y) } } ?: m
            }
        }
        particles.draw(
            c, el, st.felt, t, sprite, behind, anchor, com.subspace.stickerlab.data.Variables.gradient(ev.doc, el.particleGradient), sheet, ev.doc.output.seconds, fieldsOf(ev, st),
            com.subspace.stickerlab.data.Variables.gradient(ev.doc, el.trailGradient), wallsOf(ev, st, if (ParticleSpace.leaves(el)) behind else null), EmitterPictures.of(ev, st),
        )
        c.restoreToCount(n)
    }

    /**
     * The scene at other moments, kept while the document (and where its pictures come from) stays
     * the same: trail and motion blur copies, particles left behind and floppiness all evaluate the
     * scene at other loop times, many of them the same ones for every element and for later frames.
     */
    private val evals = object : LinkedHashMap<Int, SceneEval>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, SceneEval>?) = size > MAX_EVALS
    }
    private var evalsBase: AnimDoc? = null
    private var evalsSrc: ImageSource? = null
    private var evalsGen = 0

    /** The scene [base] at loop time [tt] ([like]: an evaluation of the same scene to share with). */
    private fun evalAt(base: AnimDoc, src: ImageSource, tt: Float, like: SceneEval? = null): SceneEval {
        // the pictures were loaded again: evaluations hold the old ones
        val gen = (src as? ImageCache)?.generation ?: 0
        if (evalsBase !== base || evalsSrc !== src || evalsGen != gen) { evals.clear(); evalsBase = base; evalsSrc = src; evalsGen = gen }
        // other moments asked for an element inside a Fake time container are its own times
        val warped = like?.warped == true
        val k = if (warped) tt.toRawBits().inv() else tt.toRawBits()
        evals[k]?.let { return it }
        return SceneEval(base, tt, size, src, like ?: evals.values.firstOrNull(), warped).also { evals[k] = it }
    }

    /** Bend / Jiggle solutions of the current document: (element, settings) → bend angles over the loop. */
    private var jiggleDoc: AnimDoc? = null
    private val jiggleCache = HashMap<String, JiggleSol>()
    private var jigglePictures = 0

    /** [st]'s bone system at the scene's time, its bones turned by the solved floppiness. */
    private fun boneSystemPose(ev: SceneEval, st0: ElementState, amount: Float, stiff: Float, spring: Float, limit: Float, tt: Float = ev.t): BonePose? {
        // another moment: where the element is then, the same solved swing
        val st = if (tt == ev.t) st0 else evalAt(ev.base, ev.source, tt, ev).state(st0.el.id) ?: return null
        val el = st.el
        val s = size.toFloat()
        val plan = BoneSkin.plan(st0, s)
        val tree = plan.tree; val skin = plan.skin
        if (tree.isEmpty()) return null
        // the Bone Editor's live physics, instead of the solved swing
        ev.base.livePose?.takeIf { tt == ev.t && it.elementId == el.id && it.angles.size == tree.size }?.let { lp ->
            return BonePose(tree, st.world, Jiggle.pose(tree, lp.angles, s, lp.stretch), s, skin, lp.grid)
        }
        val moves = BoneSolver.moves(ev.base); val pictures = (ev.source as? ImageCache)?.generation ?: 0
        if (jiggleDoc !== moves || jigglePictures != pictures) { jiggleDoc = moves; jigglePictures = pictures; jiggleCache.clear() }
        val keyedPhysics = el.boneSystem.anim.takeIf { it.active && it.physics }
        val key = "${el.id}/$amount/$stiff/$spring/$limit/${el.forceFields.hashCode()}/${keyedPhysics?.hashCode()}/${plan.key}"
        val sol = jiggleCache.getOrPut(key) { SharedWork.solution(moves, ev.source, size, key) {
            val states = List(Jiggle.N) { k -> if (k == 0 && ev.t == 0f) st else evalAt(ev.base, ev.source, k / Jiggle.N.toFloat(), ev).state(el.id) }
            val worlds = states.map { it?.felt ?: st.felt }
            val drift = BoneSolver.driftOf(states)
            val lim = plan.limits(limit)
            val scene = SceneFields.onBones(ev, el) { tt -> if (tt == ev.t) ev else evalAt(ev.base, ev.source, tt, ev) }
            Jiggle.solveFull(tree, worlds, s, amount, stiff, spring, lim, el.forceFields,
                keyedPhysics?.let { plan.posed(it, s) }, plan.amounts, plan.like, scene?.fields, drift)
                .let { BoneSolver.held(it, el, plan, scene, s, stiff, spring) }
                .let { GridPhysics.extend(it, st0, ev.base.bones(el.id), amount, plan, lim, worlds, s, drift = drift) }
                .let { if (it.grid == null) it else BoneSolver.held(it, el, plan, scene, s, stiff, spring) }
        } }
        // the keyframes of the bones (Bone Editor › Animate) on top of the solved swing
        val keyed = el.boneSystem.anim.takeIf { it.active }
        val ang = Jiggle.at(sol.angles, tt).let { a -> if (keyed == null) a else Jiggle.sum(a, plan.angles(keyed, tt)) }
        val str = Jiggle.at(sol.stretch, tt).let { a -> if (keyed == null) a else Jiggle.sum(a, plan.stretches(keyed, tt)) }
        return BonePose(tree, st.world, Jiggle.pose(tree, ang, s, str), s, skin, sol.grid?.at(tt))
    }

    private val particleQuery by lazy { ParticleSystem(size.toFloat()) }
    private var viewsEv: SceneEval? = null
    private val views = HashMap<String, ParticleView?>()

    /**
     * Particle system [id] at loop time [tt] with its particles placed in the layer (frame pixels
     * shifted by [o]): what [ParticleDrawer] draws, without drawing (Node effects' particle nodes).
     */
    private fun particleView(ev0: SceneEval, id: String, tt: Float, o: Float): ParticleView? {
        if (viewsEv !== ev0) { viewsEv = ev0; views.clear() }
        return views.getOrPut("$id/${tt.toRawBits()}/$o") {
            val ev = if (tt == ev0.t) ev0 else evalAt(ev0.base, ev0.source, tt, ev0)
            val el = ev.doc.element(id)?.takeIf { it.kind == ElementKind.PARTICLES } ?: return@getOrPut null
            val st = ev.state(id) ?: return@getOrPut null
            val at = HashMap<Int, Matrix>()
            val anchor = el.particleAnchor.takeIf { it.isNotEmpty() }?.let { ev.anchorWorld(it) }
                ?.let { w -> MatrixMath.map(MatrixMath.inverse(st.world), w.x, w.y) }
            fun sysAt(tb: Float): Matrix {
                val k = (tb * BIRTH_STEPS).roundToInt().mod(BIRTH_STEPS)
                return at.getOrPut(k) {
                    val tk = k / BIRTH_STEPS.toFloat()
                    val then = evalAt(ev.base, ev.source, tk, ev)
                    ParticleSpace.carried(ev, then, st)?.let { return@getOrPut it }
                    val m = then.state(el.id)?.felt ?: st.felt
                    drift(ev, el.id, tk)?.let { p -> Matrix(m).apply { postTranslate(p.x, p.y) } } ?: m
                }
            }
            val behind = ParticleSpace.leaves(el)
            val rot0 = MatrixMath.rotation(st.felt)
            val ps = particleQuery.simulate(el, tt, { tb -> if (behind) MatrixMath.rotation(sysAt(tb)) else rot0 }, anchor,
                com.subspace.stickerlab.data.Variables.gradient(ev.doc, el.particleGradient),
                fieldsOf(ev, st)?.let { f -> { tb -> f(if (behind) sysAt(tb) else st.felt) } }, wallsOf(ev, st, if (behind) ::sysAt else null), EmitterPictures.of(ev, st))
            // in a Fake motion container: simulated where the system feels it is, then shown where it is
            val shown = if (st.felt !== st.world) MatrixMath.inverse(st.felt).apply { postConcat(st.world) } else null
            val pt = FloatArray(2)
            val list = ps.map { p ->
                val sys = if (behind) sysAt(p.born) else st.felt
                pt[0] = p.x; pt[1] = p.y
                sys.mapPoints(pt)
                shown?.mapPoints(pt)
                PlacedParticle(
                    p.index, pt[0] + o, pt[1] + o, p.size * MatrixMath.scale(sys), p.rotation + MatrixMath.rotation(sys),
                    p.alpha, p.color, p.age, p.born, p.phase,
                )
            }
            val c0 = MatrixMath.map(st.world, 0f, 0f)
            ParticleView(c0.x + o, c0.y + o, MatrixMath.rotation(st.world), MatrixMath.scale(st.world), el.particle("count").roundToInt().coerceIn(0, 1000), list)
        }
    }

    /** Loop time [tt] − [t], the short way round the loop (−0.5 … 0.5). */
    private fun loopDiff(tt: Float, t: Float): Float { val d = tt - t; return d - kotlin.math.round(d) }

    /** Fake motion panning per element over the loop ([PAN_STEPS] samples; curves on it), for the current document. */
    private var panDoc: AnimDoc? = null
    private val panTables = HashMap<String, Array<PointF?>?>()

    /**
     * How far element [id] feels it drifted (frame pixels) from now ([ev]'s time) to loop time
     * [tt], the short way round the loop: the panning of its Fake motion containers added up
     * over that time (it can change, driven by curves). Null = no drift.
     */
    private fun drift(ev: SceneEval, id: String, tt: Float): PointF? {
        val d = loopDiff(tt, ev.t)
        if (d == 0f) return null
        if (!ev.base.moves) return ev.state(id)?.pan?.let { PointF(it.x * d, it.y * d) }
        val table = synchronized(panTables) {
            if (panDoc !== ev.base) { panDoc = ev.base; panTables.clear() }
            panTables.getOrPut(id) {
                val tb = Array(PAN_STEPS) { k -> evalAt(ev.base, ev.source, k / PAN_STEPS.toFloat(), ev).state(id)?.pan }
                if (tb.all { it == null }) null else tb
            }
        } ?: return null
        // the panning between the samples is linear: added up in steps of at most half a sample
        val n = kotlin.math.ceil(kotlin.math.abs(d) * PAN_STEPS * 2f).toInt().coerceAtLeast(1)
        var x = 0f; var y = 0f
        for (k in 0 until n) {
            val tk = ev.t + d * (k + 0.5f) / n
            val q = (tk - floor(tk)) * PAN_STEPS
            val i = floor(q).toInt() % PAN_STEPS; val f = q - floor(q)
            val a = table[i]; val b = table[(i + 1) % PAN_STEPS]
            x += (a?.x ?: 0f) * (1f - f) + (b?.x ?: 0f) * f
            y += (a?.y ?: 0f) * (1f - f) + (b?.y ?: 0f) * f
        }
        return if (x == 0f && y == 0f) null else PointF(x * d / n, y * d / n)
    }

    /** Layer → layer: where [st]'s pixels are at loop time [tt] (its motion since now, and its roll). */
    private fun moveTo(ev: SceneEval, st: ElementState, tt: Float): Matrix? {
        val then = evalAt(ev.base, ev.source, tt, ev).state(st.el.id) ?: return null
        val inv = Matrix()
        if (!st.world.invert(inv)) return null
        val s = size.toFloat()
        var dx = then.wrapX - st.wrapX
        dx -= s * kotlin.math.round(dx / s)
        val dr = drift(ev, st.el.id, tt)
        if (st.felt === st.world && then.felt === then.world && dr == null) return inv.apply { postConcat(then.world); postTranslate(dx, 0f) }
        // in a Fake motion container: moved as it feels it moves (and drifts), seen from where it is drawn now
        return inv.apply {
            postConcat(then.felt); postConcat(MatrixMath.inverse(st.felt)); postConcat(st.world)
            postTranslate(dx + (dr?.x ?: 0f), dr?.y ?: 0f)
        }
    }

    /** The element without effects at loop time [tt] (for the motion trail). */
    /** How the elements an effect on [reader] is moved by move over the loop; null = none do. */
    /** Draws the small pictures of [Moments]. */
    private val small by lazy { FrameRenderer(Moments.N, allowGpu = false) }
    private var watched: Triple<AnimDoc, String, Moments?>? = null

    private fun momentsOf(ev: SceneEval, reader: String, of: Int, chosen: String?): Moments? {
        val id = "$reader|$of|$chosen|${(ev.source as? ImageCache)?.generation}"
        watched?.takeIf { it.first === ev.base && it.second == id }?.let { return it.third }
        val src = ev.source
        val part = Moments.part(ev.base, reader, of, chosen)
        return part?.let { d -> Moments(Moments.keyOf(d, "${(src as? ImageCache)?.generation}" + ElementKeys.serial(src))) { t ->
            Bitmap.createBitmap(Moments.N, Moments.N, Bitmap.Config.ARGB_8888).also { small.render(src, d, t, it, cameraView = false) }
        } }.also { watched = Triple(ev.base, id, it) }
    }

    private fun moversOf(ev: SceneEval, reader: String, react: Int, chosen: String?): Movers? = Movers.cached(ev.base, "$reader|$react|$chosen|${(ev.source as? ImageCache)?.generation}") {
        val ids = Movers.elements(ev.base, reader, react % Movers.STILL, chosen).map { it.id }
        val s = size.toFloat()
        val evs = (0 until Mover.POSES).map { val tt = it / Mover.POSES.toFloat(); if (tt == ev.t) ev else SceneEval(ev.base, tt, size, ev.source, ev, ev.warped) }
        Movers.of(ids.mapNotNull { id ->
            val pic = evs[0].state(id)?.picture ?: return@mapNotNull null
            val poses = evs.map { e -> e.state(id)?.let { st -> val b = st.picture?.bitmap ?: return@let null; st.content?.let { Mover.pose(it, b.width, b.height, s) } } ?: return@mapNotNull null }
            Mover(poses.toTypedArray(), Movers.mask(pic.bitmap))
        }.filter { react >= Movers.STILL || it.moves }.sortedByDescending { it.room }.take(Movers.MOST))
    }

    /** The Colliders an effect of [el] that flows meets ([FlowWalls]), over the loop. */
    private fun wallsFor(ev: SceneEval, el: Element): FlowWalls? {
        val met = SceneFields.standing(ev.base, el).ifEmpty { return null }
        return FlowWalls.cached(ev.base, el.id) {
            val evs = (0 until Mover.POSES).map { val tt = it / Mover.POSES.toFloat(); if (tt == ev.t) ev else SceneEval(ev.base, tt, size, ev.source, ev, ev.warped) }
            FlowWalls.of(met.mapNotNull { w -> (evs[0].doc.element(w.id) ?: w).collider to evs.map { it.state(w.id)?.world ?: return@mapNotNull null } }, ev.s)
        }
    }

    /** The box around what [drawShapeOf] draws; null = nothing. */
    private fun shapeBox(ev: SceneEval, id: String, reader: String, o: Float): RectF? {
        val boxes = CutShapes.elements(ev.doc, id, reader).mapNotNull { e -> ev.state(e.id)?.let { ev.bounds(it) } }
        if (boxes.isEmpty()) return null
        return RectF(boxes.minOf { it.left } + o, boxes.minOf { it.top } + o, boxes.maxOf { it.right } + o, boxes.maxOf { it.bottom } + o)
    }

    /** The pictures [CutShapes.elements] of [id] at the time of [ev], without their effects, in a layer with [o] room; false = there are none. */
    private fun drawShapeOf(ev: SceneEval, id: String, reader: String, c: Canvas, o: Float): Boolean {
        val els = CutShapes.elements(ev.doc, id, reader)
        if (els.isEmpty()) return false
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        c.save(); c.translate(o, o)
        for (e in els) drawBase(ev.base, e.id, ev.t, c, p, ev)
        c.restore()
        return true
    }

    /**
     * [st]'s picture placed in the frame; a text with text effects ([TextFx]) letter by letter at
     * loop time [t] instead.
     */
    private fun drawPicture(st: ElementState, c: Canvas, paint: Paint, t: Float) {
        val p = st.picture ?: return
        val tm = textMods(st.el)
        if (tm.isEmpty()) { c.drawBitmap(p.bitmap, st.content!!, paint); return }
        val plain = paint.alpha == 255 && paint.colorFilter == null && (paint.blendMode == null || paint.blendMode == android.graphics.BlendMode.SRC_OVER)
        val n = if (plain) c.save() else c.saveLayer(null, paint)
        c.concat(st.content!!)
        TextFx.draw(c, TextPictures.layout(st.el.text, p.edge), tm, t)
        c.restoreToCount(n)
    }

    private fun drawBase(doc: AnimDoc, id: String, tt: Float, c: Canvas, paint: Paint, ev: SceneEval) {
        FrameTrace.now.get()?.again(tt)
        val e2 = evalAt(doc, ev.source, tt, ev)
        val st = e2.state(id) ?: return
        // the layer is drawn shifted by the current roll (wrap) offset, so a ghost only moves by the
        // difference, the short way round the seam (else it lands outside the layer and is cut off)
        val s = size.toFloat()
        val now = ev.state(id)
        var dx = st.wrapX - (now?.wrapX ?: 0f)
        dx -= s * kotlin.math.round(dx / s)
        // in a Fake motion container: where it felt it was then, seen from where it is drawn now
        val dr = drift(ev, id, tt)
        val fake = now?.takeIf { it.felt !== it.world || st.felt !== st.world || dr != null }?.let { n ->
            MatrixMath.inverse(st.world).apply {
                postConcat(st.felt); postConcat(MatrixMath.inverse(n.felt)); postConcat(n.world)
                dr?.let { postTranslate(it.x, it.y) }
            }
        }
        when (st.el.kind) {
            ElementKind.IMAGE, ElementKind.TEXT, ElementKind.SHAPE, ElementKind.TEXTURE -> if (st.picture != null) {
                c.save(); c.translate(dx, 0f); fake?.let { c.concat(it) }
                drawPicture(st, c, paint, tt)
                c.restore()
            }
            ElementKind.PARTICLES -> {
                // ghosts of a particle system: draw into a scratch layer, then with the paint
                val tmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                drawParticles(e2, st, tt, Canvas(tmp))
                if (fake == null) c.drawBitmap(tmp, dx, 0f, paint)
                else c.drawBitmap(tmp, Matrix(fake).apply { postTranslate(dx, 0f) }, paint)
            }
            // ghosts of a background: it is the same everywhere, nothing to trail
            ElementKind.BACKGROUND, ElementKind.GROUP, ElementKind.FOLDER, ElementKind.FX_BUNDLE, ElementKind.FAKE_MOTION, ElementKind.FAKE_TIME, ElementKind.FORCE_FIELD, ElementKind.COLLIDER, ElementKind.CAMERA -> {}
        }
    }

    companion object {
        /** Birth times of particles left behind are rounded to this many steps per loop. */
        private const val BIRTH_STEPS = 120

        /** Fewest settled elements in a row put together into one kept layer. */
        private const val MIN_BUNDLE = 2
        /** Scenes of fewer layers are recorded in one go. */
        private const val MIN_PIECES = 4
        private const val MANY = 12

        /** Moments of the scene kept per renderer ([evalAt]). */
        private const val MAX_EVALS = 256
        /** Samples of Fake motion panning over the loop (see drift). */
        private const val PAN_STEPS = 32

        /** Smaller frames (thumbnails) are drawn on the CPU: the GPU round trip costs more than it saves there. */
        const val MIN_GPU = 200
        /** [MIN_GPU], or less while a benchmark looks at what a frame takes besides its pixels. */
        @Volatile var minGpu = MIN_GPU

        /** Largest layer edge on the GPU (room around the frame is cut to fit). */
        const val MAX_GPU_LAYER = 4096

        /** The smallest a far panel is filmed (its depth scale): it must still fill the frame. */
        const val PANEL_MIN_SCALE = 0.25f
        /** How many times the camera's movement a panel follows at most in the inverted parallax. */
        const val PANEL_MAX_FOLLOW = 2.5f
        /** Room (in frames, each side) a panel's layer may get on the CPU: enough for [PANEL_MIN_SCALE] and a camera move. */
        const val PANEL_ROOM = 2f

        /**
         * Effects that look the same at every moment of the loop when their "speed" is 0 (or they
         * have none) and they use the element's own default anchor: they depend on the element's
         * picture and place only. Effects not listed here are taken to change over time.
         */
        private val STILL = setOf(
            com.subspace.stickerlab.data.EffectType.ADJUST, com.subspace.stickerlab.data.EffectType.COLOR_KEY,
            com.subspace.stickerlab.data.EffectType.POSTERIZE, com.subspace.stickerlab.data.EffectType.GLOW,
            com.subspace.stickerlab.data.EffectType.OUTLINE, com.subspace.stickerlab.data.EffectType.SHADOW,
            com.subspace.stickerlab.data.EffectType.BLUR, com.subspace.stickerlab.data.EffectType.VIGNETTE,
            com.subspace.stickerlab.data.EffectType.PIXELATE, com.subspace.stickerlab.data.EffectType.RGB_SPLIT,
            com.subspace.stickerlab.data.EffectType.GRADIENT_MAP, com.subspace.stickerlab.data.EffectType.HUE_CYCLE,
            com.subspace.stickerlab.data.EffectType.ZOOM_BLUR, com.subspace.stickerlab.data.EffectType.GRADIENT,
            com.subspace.stickerlab.data.EffectType.CURVES, com.subspace.stickerlab.data.EffectType.PHOTO_FILTER,
            com.subspace.stickerlab.data.EffectType.THRESHOLD, com.subspace.stickerlab.data.EffectType.NOISE,
            com.subspace.stickerlab.data.EffectType.GLARE, com.subspace.stickerlab.data.EffectType.LED,
            com.subspace.stickerlab.data.EffectType.SCREEN, com.subspace.stickerlab.data.EffectType.FUZZ,
            com.subspace.stickerlab.data.EffectType.FOG, com.subspace.stickerlab.data.EffectType.FISHEYE,
            com.subspace.stickerlab.data.EffectType.TWIRL, com.subspace.stickerlab.data.EffectType.RIPPLE,
        ) + CamLooks.TYPES // the camera filters: one fixed grade, grain that does not move

        /** [el]'s text effects (letters drawn one by one): only a Text has them. */
        fun textMods(el: Element): List<com.subspace.stickerlab.data.Effect> =
            if (el.kind != ElementKind.TEXT) emptyList() else el.mods.filter { it.on && it.opacity > 0f && it.type.isText }

        /**
         * True when [el]'s layer with the effects [mods] is the same at every moment of the loop,
         * wherever the element is ([timePart]): an image or text whose effects are all still ([stillFx]).
         * Particles and backgrounds (patterns move) always change.
         */
        fun still(el: Element, mods: List<com.subspace.stickerlab.data.Effect>): Boolean {
            if (!el.kind.pictured) return false
            // moving letters
            if (textMods(el).isNotEmpty()) return false
            return mods.all(::stillFx)
        }

        /** Effect [m] looks the same at every moment of the loop ([STILL]; a Node effect: when nothing in its graph moves). */
        private fun stillFx(m: com.subspace.stickerlab.data.Effect): Boolean {
            if (m.anchor.mode != AnchorMode.DEFAULT || m.cutElement != null) return false
            if (com.subspace.stickerlab.data.SharedFx.used(m) || com.subspace.stickerlab.data.ExtraSpecs.used(m)) return false
            if (m.type == com.subspace.stickerlab.data.EffectType.NODE_FX) return NodePlans.still(m, ::stillFx)
            // a rainbow or flickering glow moves without a speed
            if (m.type == com.subspace.stickerlab.data.EffectType.GLOW && (m.p("rainbow") > 0f || m.p("flicker") > 0f)) return false
            if (m.type in STILL) return m.spec.param("speed") == null || m.i("speed") == 0
            // (one that looks at how the element moves can differ with it in the same place)
            return GpuFast.timeless && !EffectNeeds.motion(m) && !DepthPicture.readsScene(listOf(m)) && LoopPeriod.timeless(m)
        }

        /** How many frames draw grab writes for their readers after a copy was lost ([recordFrame]). */
        private const val GRABS_APART = 120

        /** Effects that copy the element's layer to where it was (need room around the frame). */
        /** Room around the frame for a background with effects that move it (share of the frame). */
        private const val BG_ROOM = 0.25f

        /** Effects that only recolor or fill a background: they need no room around the frame. */
        private val FLAT_FX = setOf(com.subspace.stickerlab.data.EffectType.BACKGROUND, com.subspace.stickerlab.data.EffectType.PATTERN, com.subspace.stickerlab.data.EffectType.GRADIENT)
        private val FLAT_GROUPS = setOf(com.subspace.stickerlab.data.EffectGroup.COLOR, com.subspace.stickerlab.data.EffectGroup.FILTER)

        private val COPIES = setOf(com.subspace.stickerlab.data.EffectType.AFTERIMAGE, com.subspace.stickerlab.data.EffectType.TRAIL, com.subspace.stickerlab.data.EffectType.MOTION_BLUR)

        /** Element bounds etc. for the editor overlay, at loop time [t]. */
        fun eval(doc: AnimDoc, t: Float, size: Int, src: ImageSource) =
            Migration.upgrade(doc).let { d -> SceneEval(d, com.subspace.stickerlab.data.FakeTime.global(d, t), size, src) }
    }
}
