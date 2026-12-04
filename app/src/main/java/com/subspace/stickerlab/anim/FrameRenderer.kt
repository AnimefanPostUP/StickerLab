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
import com.subspace.stickerlab.data.ModSpace
import com.subspace.stickerlab.data.PatternPlace
import kotlin.math.max
import kotlin.math.sign

/** The pictures of a scene, ready for drawing (color key applied per element). */
fun interface StickerSource {
    fun get(el: Element): PreparedSticker?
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
    /** STICKER: bitmap → frame. */
    val content: Matrix?,
    val sticker: PreparedSticker?,
)

/**
 * Evaluates a scene at loop time [t]: where every element is (parents first), and where the
 * anchors are. Anchors attached to an element follow its animation as their flags say.
 * Cycles (an element whose anchor depends on itself through others) fall back to rest positions.
 */
class SceneEval(val doc: AnimDoc, val t: Float, val size: Int, private val src: StickerSource) {
    val s = size.toFloat()
    private val states = HashMap<String, ElementState>()
    private val restCache = HashMap<String, Matrix>()
    private val busy = HashSet<String>()
    /** Which FX Bundles reach which elements. */
    val bundles = Bundles(doc)

    fun state(id: String): ElementState? {
        states[id]?.let { return it }
        val el0 = doc.element(id) ?: return null
        // effects of FX Bundles join the element's own
        val el = if (bundles.effects.containsKey(id)) el0.copy(mods = bundles.modsOf(el0)) else el0
        if (!busy.add(id)) return null
        try {
            var hw = 0f; var hh = 0f
            var content: Matrix? = null
            var sticker: PreparedSticker? = null
            when (el.kind) {
                ElementKind.STICKER -> {
                    sticker = src.get(el)
                    sticker?.let { p ->
                        val w = p.sticker.width; val h = p.sticker.height
                        val base = s * el.transform.size / max(w, h).coerceAtLeast(1)
                        hw = w * base / 2; hh = h * base / 2
                        content = Matrix().apply { setTranslate(-w / 2f, -h / 2f); postScale(base, base) }
                    }
                }
                ElementKind.PARTICLES -> { hw = el.particle("emitW") * s / 2; hh = el.particle("emitH") * s / 2 }
                ElementKind.GROUP, ElementKind.FOLDER, ElementKind.FX_BUNDLE -> {}
            }
            val rest = rest(el)
            val restInv = MatrixMath.inverse(rest)
            val mo = Matrix()
            val pivots = resolver(el, restInv)
            var wrap = if ((el.kind == ElementKind.PARTICLES && el.motionSpace == ModSpace.PER_PARTICLE) || el.kind == ElementKind.FOLDER || !bundles.movesItself(el)) 0f
            else Motion.compute(el.motion, t, s, hw, hh, pivots, mo)
            // motion of FX Bundles on top of its own
            bundles.motion[id]?.forEach { b ->
                val bm = Matrix()
                wrap += Motion.compute(b.motion, t, s, hw, hh, pivots, bm)
                mo.postConcat(bm)
            }
            val world = Matrix(mo).apply { postConcat(rest) }
            content?.postConcat(world)
            return ElementState(el, rest, mo, world, wrap, hw, hh, content, sticker).also { states[id] = it }
        } finally {
            busy.remove(id)
        }
    }

    /**
     * Local → frame without the element's own motion: its placement inside its parent's coordinate
     * system (parent = [AnimDoc.spaceParent], folders are skipped), and its parent's animation as
     * the follow flags say. A folder has no space of its own: it maps like its parent.
     */
    fun rest(el: Element): Matrix {
        restCache[el.id]?.let { return it }
        if (el.kind == ElementKind.FOLDER) {
            val m = doc.spaceParent(el)?.let { p -> state(p.id)?.world ?: rest(p) }?.let { Matrix(it) } ?: Matrix()
            restCache[el.id] = m
            return m
        }
        val tr = el.transform
        val m = Matrix()
        m.setScale(tr.scale, tr.scale)
        m.postRotate(tr.rotation)
        val parent = doc.spaceParent(el)
        if (parent != null) {
            m.postTranslate((tr.x - 0.5f) * s, (tr.y - 0.5f) * s)
            val ps = state(parent.id)
            val pr = ps?.rest ?: rest(parent)
            ps?.let { m.postConcat(MatrixMath.filter(it.motion, tr.followMove, tr.followScale, tr.followRotate)) }
            m.postConcat(pr)
        } else {
            m.postTranslate(tr.x * s, tr.y * s)
        }
        restCache[el.id] = m
        return m
    }

    private fun resolver(el: Element, restInv: Matrix) = PivotResolver { ref, def, cur ->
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

    /** Frame position (pixels) of a named anchor. */
    fun anchorWorld(id: String): PointF? {
        val a = doc.anchor(id) ?: return null
        if (a.elementId == null || doc.element(a.elementId) == null) return PointF(a.x * s, a.y * s)
        return MatrixMath.map(anchorMatrix(a.elementId, a.followMove, a.followScale, a.followRotate), a.x * s, a.y * s)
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
 * Draws single frames of a scene: the backdrop, then every element (sticker or particle
 * system) on its own layer with its motion and its stack of visual effects. Software canvas, so
 * preview, thumbnails and the GIF look the same. One instance per thread ([size]² frames).
 */
class FrameRenderer(val size: Int) {
    private val layer = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    private val mods by lazy { ModRenderer(size, size) }
    private val particles by lazy { ParticleDrawer(size.toFloat()) }
    private val stickerPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val patternPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val layerPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    /** Renders frame [index] into a new bitmap. */
    fun render(src: StickerSource, doc: AnimDoc, index: Int, frames: Int = doc.output.frames): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        render(src, doc, index / frames.coerceAtLeast(1).toFloat(), out)
        return out
    }

    /** One picture for every sticker (tests, single-sticker previews). */
    fun render(p: PreparedSticker, doc: AnimDoc, index: Int, frames: Int = doc.output.frames): Bitmap =
        render({ p }, Migration.upgrade(doc), index, frames)

    fun render(p: PreparedSticker, doc: AnimDoc, t: Float, out: Bitmap) = render({ p }, Migration.upgrade(doc), t, out)

    /** Renders loop time [t] (0..1) into [out] ([size]²). */
    fun render(src: StickerSource, doc0: AnimDoc, t: Float, out: Bitmap) {
        val doc = Migration.upgrade(doc0)
        val s = size.toFloat()
        val oc = Canvas(out)
        oc.drawColor(0, PorterDuff.Mode.CLEAR)
        val bd = doc.backdrop
        if (bd.on && bd.place == PatternPlace.BEHIND) Patterns.draw(oc, bd, size, t, patternPaint)
        val ev = SceneEval(doc, t, size, src)
        for (el in doc.drawOrder()) {
            if (!el.kind.draws || !doc.shown(el)) continue
            val st = ev.state(el.id) ?: continue
            if (!drawElement(ev, st, t)) continue
            layerPaint.alpha = (doc.opacityOf(el) * 255).toInt()
            oc.drawBitmap(layer, st.wrapX, 0f, layerPaint)
            if (st.wrapX != 0f) oc.drawBitmap(layer, st.wrapX - sign(st.wrapX) * s, 0f, layerPaint)
        }
    }

    /** Draws [st] into [layer] with its effects; false = nothing to draw. */
    private fun drawElement(ev: SceneEval, st: ElementState, t: Float): Boolean {
        val el = st.el
        val lc = Canvas(layer)
        lc.drawColor(0, PorterDuff.Mode.CLEAR)
        val s = size.toFloat()
        when (el.kind) {
            ElementKind.STICKER -> {
                val p = st.sticker ?: return false
                lc.drawBitmap(p.sticker, st.content!!, stickerPaint)
            }
            ElementKind.PARTICLES -> drawParticles(ev, st, t, lc)
            ElementKind.GROUP, ElementKind.FOLDER, ElementKind.FX_BUNDLE -> return false
        }
        val active = el.mods.filter { it.on && (el.kind != ElementKind.PARTICLES || it.space != ModSpace.PER_PARTICLE) }
        if (active.isEmpty()) return true
        val global = el.kind == ElementKind.PARTICLES
        val sysCenter = MatrixMath.map(st.world, 0f, 0f)
        val b = ev.bounds(st)
        val globalSpaceOnly = global && active.all { it.space == ModSpace.GLOBAL }
        val center = if (globalSpaceOnly) PointF(s / 2, s / 2) else sysCenter
        val radius = if (global) max(max(b.width(), b.height()) / 2, s * 0.25f) else max(b.width(), b.height()) / 2
        val ctx = ModContext(
            size, size, t, s, layer, center, radius,
            if (globalSpaceOnly) RectF(0f, 0f, s, s) else b,
            keyMask = st.sticker?.keyMask, keyMatrix = st.content,
            anchor = { ref -> ev.refWorld(el, ref) },
            drawBase = { tt, c, paint -> drawBase(ev.doc, el.id, tt, c, paint, ev) },
            seed = el.id.hashCode(),
        )
        mods.apply(active, ctx)
        return true
    }

    private fun drawParticles(ev: SceneEval, st: ElementState, t: Float, c: Canvas) {
        val el = st.el
        val spriteEl = ev.doc.element(el.particleSprite)?.takeIf { it.kind == ElementKind.STICKER }
        val sprite = spriteEl?.let { ev.state(it.id)?.sticker?.sticker }
        particles.draw(c, el, st.world, t, sprite)
    }

    /** The element without effects at loop time [tt] (for the motion trail). */
    private fun drawBase(doc: AnimDoc, id: String, tt: Float, c: Canvas, paint: Paint, ev: SceneEval) {
        val e2 = SceneEval(doc, tt, size, { el -> ev.state(el.id)?.sticker })
        val st = e2.state(id) ?: return
        when (st.el.kind) {
            ElementKind.STICKER -> st.sticker?.let { p ->
                c.save(); c.translate(st.wrapX, 0f)
                c.drawBitmap(p.sticker, st.content!!, paint)
                c.restore()
            }
            ElementKind.PARTICLES -> {
                // ghosts of a particle system: draw into a scratch layer, then with the paint
                val tmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                drawParticles(e2, st, tt, Canvas(tmp))
                c.drawBitmap(tmp, 0f, 0f, paint)
            }
            ElementKind.GROUP, ElementKind.FOLDER, ElementKind.FX_BUNDLE -> {}
        }
    }

    companion object {
        /** Element bounds etc. for the editor overlay, at loop time [t]. */
        fun eval(doc: AnimDoc, t: Float, size: Int, src: StickerSource) = SceneEval(Migration.upgrade(doc), t, size, src)
    }
}
