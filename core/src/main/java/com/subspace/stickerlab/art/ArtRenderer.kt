package com.subspace.stickerlab.art

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Draws a drawing. Parts next to each other that look the same as last time are put together into
 * one kept picture; only what moves is drawn again for every moment: parts with animated effects,
 * parts at a depth while the view moves, and the parts being drawn on ([Shot.live]).
 *
 * Kept pictures are drawn without parallax: the shift of a part (and all in it) is applied on the
 * canvas when its picture is put in place. One thread at a time.
 */
class ArtRenderer(
    private val pixels: ArtPixelSource = ArtPixelStore,
    private val fx: ArtFxRunner = ArtFx,
    private val maxKept: Long = 64L * 1024 * 1024,
) {
    /** One picture to make: [scale] = output pixels per art unit. */
    class Shot(
        val scale: Float,
        val t: Float = 0f,
        /** The camera's shift since rest, in canvas shares ([ArtView]). */
        val camX: Float = 0f,
        val camY: Float = 0f,
        /** Parts changing right now: drawn directly, their effects left out so painting stays quick. */
        val live: Set<String> = emptySet(),
        /** Effects are drawn no larger than this (then scaled up). */
        val maxFx: Int = 1536,
        /** The view moves over time (its own sway, or the camera). */
        val moves: Boolean = false,
    )

    /** A picture and where its top left is on the canvas (output pixels), [scale] = enlarged by this. */
    private class Pic(val bitmap: Bitmap, val left: Float, val top: Float, val scale: Float = 1f)

    private class Same(val o: Any) {
        override fun equals(other: Any?) = other is Same && other.o === o
        override fun hashCode() = System.identityHashCode(o)
    }

    private data class Key(val what: String, val nodes: List<Same>, val at: List<Float>, val w: Int, val h: Int)

    private val kept = LinkedHashMap<Key, Pic?>(32, 0.75f, true)
    private var bytes = 0L

    fun clear() { kept.clear(); bytes = 0L }

    fun width(doc: ArtDoc, scale: Float) = max(1, Math.round(doc.w * scale))
    fun height(doc: ArtDoc, scale: Float) = max(1, Math.round(doc.h * scale))

    fun render(doc: ArtDoc, shot: Shot, into: Bitmap? = null): Bitmap {
        val w = width(doc, shot.scale); val h = height(doc, shot.scale)
        val out = into?.takeIf { it.width == w && it.height == h && it.isMutable }?.apply { eraseColor(0) }
            ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val m = ArtMatrix.scale(shot.scale) * ArtMatrix.move(-doc.x, -doc.y)
        Pass(doc, shot, w, h).run { list(Canvas(out), doc.nodes, m, keep = doc.nodes.any { placedLive(it) }) }
        return out
    }

    /** A part with the parts clipped to it. */
    private class Stack(val base: ArtNode, val clipped: List<ArtNode>)

    /** One [render] call. */
    private inner class Pass(doc: ArtDoc, val shot: Shot, val w: Int, val h: Int) {
        private val view = ArtView(doc.parallax, shot.t, shot.camX, shot.camY)
        private val deep = doc.parallax.on
        private val moving = shot.moves && deep

        /** Room around the canvas in kept pictures: what a shift may bring in. */
        private val pad: Int = if (!deep) 0 else {
            val d = ArtTree.all(doc.nodes).maxOfOrNull { kotlin.math.abs(it.depth) } ?: 0f
            val p = doc.parallax
            val far = d * (p.amount * (1.5f * p.swaySize + max(kotlin.math.abs(p.viewX), kotlin.math.abs(p.viewY))) + max(kotlin.math.abs(shot.camX), kotlin.math.abs(shot.camY)) * p.camera)
            // (in steps, so a small change of the view keeps the pictures)
            (ceil(min(far + d * p.zoom / 2, 0.5f) * 8f) / 8f * max(w, h)).toInt()
        }

        /** Kept pictures depend on the view only when it stands still (else no part at a depth is in them). */
        private val viewKey = if (!deep || moving) emptyList() else listOf(view.x, view.y, doc.parallax.amount, doc.parallax.zoom, shot.camX, shot.camY)
        private val liveMemo = java.util.IdentityHashMap<ArtNode, Boolean>()

        /** What [n] shows differs from the last time or will the next (its own place aside). */
        private fun contentLive(n: ArtNode): Boolean = liveMemo.getOrPut(n) {
            n.id in shot.live || (n.activeFx.isNotEmpty() && !fx.still(n.activeFx)) || n.children.any { it.visible && placedLive(it) }
        }

        fun placedLive(n: ArtNode): Boolean = n.visible && ((moving && n.depth != 0f) || contentLive(n))

        private fun units(nodes: List<ArtNode>): List<Stack> {
            val out = ArrayList<Stack>()
            var i = 0
            while (i < nodes.size) {
                val base = nodes[i++]
                val from = i
                while (i < nodes.size && nodes[i].clip) i++
                if (base.visible && base.opacity > 0f) out += Stack(base, nodes.subList(from, i).filter { it.visible && it.opacity > 0f })
            }
            return out
        }

        /** [nodes] onto [c]; [keep] = put the settled ones together into kept pictures. */
        fun list(c: Canvas, nodes: List<ArtNode>, m: ArtMatrix, keep: Boolean) {
            val units = units(nodes)
            var i = 0
            while (i < units.size) {
                var j = i
                // parts that blend with what is below may only join a picture that starts at the bottom
                while (keep && j < units.size && !live(units[j]) && (i == 0 || units[j].base.blend == ArtBlend.NORMAL)) j++
                if (j == i) { unit(c, units[i], m, keep); i++; continue }
                val run = units.subList(i, j)
                val pic = kept("run", run.flatMap { listOf(it.base) + it.clipped }, m) { cc -> run.forEach { unit(cc, it, m, false) } }
                draw(c, pic, null)
                i = j
            }
        }

        private fun live(u: Stack) = placedLive(u.base) || u.clipped.any { placedLive(it) }

        private fun unit(c: Canvas, u: Stack, m: ArtMatrix, keep: Boolean) {
            val at = c.save()
            shift(c, u.base)
            if (u.clipped.isEmpty()) single(c, u.base, m, keep) else {
                c.saveLayer(null, paint(u.base))
                look(c, u.base, m, keep)
                for (n in u.clipped) {
                    val plain = n.blend == ArtBlend.NORMAL
                    c.saveLayer(null, paint(n).apply { if (plain) blendMode = BlendMode.SRC_ATOP })
                    val s = c.save()
                    shift(c, n)
                    look(c, n, m, keep)
                    c.restoreToCount(s)
                    if (!plain) { c.saveLayer(null, DST_IN); look(c, u.base, m, keep); c.restore() }
                    c.restore()
                }
                c.restore()
            }
            c.restoreToCount(at)
        }

        /** The parallax of [n]'s own depth (its groups' are on the canvas already). */
        private fun shift(c: Canvas, n: ArtNode) {
            if (!deep || n.depth == 0f) return
            val long = max(w, h).toFloat()
            c.translate(view.shiftX(n.depth) * long, view.shiftY(n.depth) * long)
            val s = view.scale(n.depth)
            if (s != 1f) c.scale(s, s, w / 2f, h / 2f)
        }

        private fun single(c: Canvas, n: ArtNode, m: ArtMatrix, keep: Boolean) {
            val p = paint(n)
            val simple = n.blend == ArtBlend.NORMAL && n.opacity >= 1f
            val withFx = n.activeFx.isNotEmpty() && n.id !in shot.live
            when {
                withFx -> draw(c, effects(n, m), p)
                // a settled part that only moves with the view
                keep && !contentLive(n) -> draw(c, kept("part", listOf(n), m) { content(it, n, m, false) }, p)
                n.kind == ArtKind.PIXELS && n.mask?.on != true -> picture(c, n.pixels, m * ArtMatrix.of(n.place), p)
                simple && !(n.isGroup && !n.combine && n.children.any { it.blend != ArtBlend.NORMAL }) -> content(c, n, m, keep)
                else -> { c.saveLayer(null, p); content(c, n, m, keep); c.restore() }
            }
        }

        /** [n] with its effects, but without its opacity and blend mode. */
        private fun look(c: Canvas, n: ArtNode, m: ArtMatrix, keep: Boolean) {
            if (n.activeFx.isNotEmpty() && n.id !in shot.live) draw(c, effects(n, m), null)
            else if (n.isGroup && !n.combine) { c.saveLayer(null, null); content(c, n, m, keep); c.restore() }
            else content(c, n, m, keep)
        }

        /** [n] and its mask, without effects. */
        private fun content(c: Canvas, n: ArtNode, m: ArtMatrix, keep: Boolean) {
            val own = m * ArtMatrix.of(n.place)
            val mask = n.mask?.takeIf { it.on }
            if (mask != null) c.saveLayer(null, null)
            when {
                n.styled -> outline(c, n, own)
                n.isGroup -> list(c, n.children, own, keep)
                else -> picture(c, n.pixels, own, null)
            }
            if (mask != null) {
                // the mask moves with the part from where it was made
                val mm = ArtMatrix.of(mask.at).inverse()?.let { own * it } ?: own
                c.saveLayer(null, if (mask.invert) DST_OUT else DST_IN)
                picture(c, mask.pixels, mm, null)
                c.restore()
                c.restore()
            }
        }

        private fun outline(c: Canvas, n: ArtNode, m: ArtMatrix) {
            val p = ArtOutlines.of(n) ?: return
            val box = RectF().also { p.computeBounds(it, true) }
            val fill = ArtOutlines.paint(n.style.fill, box)
            val line = ArtOutlines.linePaint(n.style, box)
            val at = c.save()
            c.concat(m.android())
            if (n.style.lineBehind && line != null) c.drawPath(p, line)
            if (fill != null) c.drawPath(p, fill)
            if (!n.style.lineBehind && line != null) c.drawPath(p, line)
            c.restoreToCount(at)
        }

        private fun picture(c: Canvas, p: ArtPixels?, m: ArtMatrix, paint: Paint?) {
            val b = p?.let { pixels.bitmap(it) } ?: return
            val mx = Matrix().apply { setScale(p.w / b.width.toFloat(), p.h / b.height.toFloat()); postTranslate(p.x, p.y); postConcat(m.android()) }
            c.drawBitmap(b, mx, (paint ?: Paint()).apply { isFilterBitmap = true; isAntiAlias = true })
        }

        /** [n]'s finished effects as a picture (kept per moment when only time changes it). */
        private fun effects(n: ArtNode, m: ArtMatrix): Pic? {
            val mods = n.activeFx
            val settled = !contentLive(n)
            // what goes into the effects changes only with the part itself, unless something in it moves
            val inside = n.children.any { it.visible && placedLive(it) }
            val src = if (inside) make { content(it, n, m, true) } else kept("ink", listOf(n), m) { content(it, n, m, false) }
            val make = { src?.let { trimmed(it) }?.let { ink -> withEffects(ink, mods, n.id) } }
            if (inside) return make()
            return keep(key(if (settled) "fx" else "fx${shot.t.toRawBits()}", listOf(n), m), make)
        }

        private fun withEffects(ink: Pic, mods: List<com.subspace.stickerlab.data.VisualMod>, id: String): Pic? {
            val ww = w + 2 * pad; val hh = h + 2 * pad
            val k = min(1f, shot.maxFx / max(ww, hh).toFloat())
            fun s(v: Float) = Math.round(v * k)
            val pic = if (k == 1f) ink.bitmap else Bitmap.createScaledBitmap(ink.bitmap, s(ink.bitmap.width.toFloat()).coerceAtLeast(1), s(ink.bitmap.height.toFloat()).coerceAtLeast(1), true)
            val done = fx.apply(pic, s(ink.left + pad), s(ink.top + pad), s(ww.toFloat()).coerceAtLeast(1), s(hh.toFloat()).coerceAtLeast(1), mods, shot.t, id)
                // (effects that cannot be drawn: the part without them)
                ?: return ink
            return Pic(done, -pad.toFloat(), -pad.toFloat(), 1f / k)
        }

        /** Only the part of [p] with something in it (effects measure the picture they get); null = empty. */
        private fun trimmed(p: Pic): Pic? {
            val b = p.bitmap
            val row = IntArray(b.width)
            var l = b.width; var r = -1; var t = -1; var bot = -1
            for (y in 0 until b.height) {
                b.getPixels(row, 0, b.width, 0, y, b.width, 1)
                var x = 0
                while (x < b.width && row[x] ushr 24 == 0) x++
                if (x == b.width) continue
                var e = b.width - 1
                while (row[e] ushr 24 == 0) e--
                if (t < 0) t = y
                bot = y; l = min(l, x); r = max(r, e)
            }
            if (t < 0) return null
            return Pic(Bitmap.createBitmap(b, l, t, r - l + 1, bot - t + 1), p.left + l, p.top + t)
        }

        private fun key(what: String, nodes: List<ArtNode>, m: ArtMatrix) =
            Key("$what/$pad/${shot.maxFx}", nodes.map { Same(it) }, listOf(m.a, m.b, m.c, m.d, m.e, m.f) + viewKey, w, h)

        private fun kept(what: String, nodes: List<ArtNode>, m: ArtMatrix, draw: (Canvas) -> Unit): Pic? = keep(key(what, nodes, m)) { make(draw) }

        /** A new picture of the canvas with its room around, drawn by [draw]. */
        private fun make(draw: (Canvas) -> Unit): Pic {
            val b = Bitmap.createBitmap(w + 2 * pad, h + 2 * pad, Bitmap.Config.ARGB_8888)
            draw(Canvas(b).apply { translate(pad.toFloat(), pad.toFloat()) })
            return Pic(b, -pad.toFloat(), -pad.toFloat())
        }
    }

    private fun keep(k: Key, make: () -> Pic?): Pic? {
        if (kept.containsKey(k)) return kept[k]
        val p = make()
        kept[k] = p
        bytes += size(p)
        val it = kept.entries.iterator()
        // (the newest is the last: it always stays)
        while (bytes > maxKept && kept.size > 1 && it.hasNext()) {
            val e = it.next()
            if (e.key == k) break
            bytes -= size(e.value); it.remove()
        }
        return p
    }

    private fun size(p: Pic?) = if (p == null) 64L else p.bitmap.width * 4L * p.bitmap.height

    private fun draw(c: Canvas, p: Pic?, paint: Paint?) {
        p ?: return
        val pt = (paint ?: Paint()).apply { isFilterBitmap = true }
        if (p.scale == 1f) c.drawBitmap(p.bitmap, p.left, p.top, pt)
        else c.drawBitmap(p.bitmap, Matrix().apply { setScale(p.scale, p.scale); postTranslate(p.left, p.top) }, pt)
    }

    private fun paint(n: ArtNode) = Paint().apply {
        alpha = Math.round(n.opacity.coerceIn(0f, 1f) * 255)
        blendMode = blendOf(n.blend)
    }

    companion object {
        private val DST_IN = Paint().apply { blendMode = BlendMode.DST_IN }
        private val DST_OUT = Paint().apply { blendMode = BlendMode.DST_OUT }

        fun blendOf(b: ArtBlend): BlendMode = when (b) {
            ArtBlend.NORMAL -> BlendMode.SRC_OVER
            ArtBlend.MULTIPLY -> BlendMode.MULTIPLY
            ArtBlend.SCREEN -> BlendMode.SCREEN
            ArtBlend.OVERLAY -> BlendMode.OVERLAY
            ArtBlend.ADD -> BlendMode.PLUS
            ArtBlend.SOFT_LIGHT -> BlendMode.SOFT_LIGHT
            ArtBlend.HARD_LIGHT -> BlendMode.HARD_LIGHT
            ArtBlend.DARKEN -> BlendMode.DARKEN
            ArtBlend.LIGHTEN -> BlendMode.LIGHTEN
            ArtBlend.COLOR_DODGE -> BlendMode.COLOR_DODGE
            ArtBlend.COLOR_BURN -> BlendMode.COLOR_BURN
            ArtBlend.DIFFERENCE -> BlendMode.DIFFERENCE
            ArtBlend.EXCLUSION -> BlendMode.EXCLUSION
            ArtBlend.HUE -> BlendMode.HUE
            ArtBlend.SATURATION -> BlendMode.SATURATION
            ArtBlend.COLOR -> BlendMode.COLOR
            ArtBlend.LUMINOSITY -> BlendMode.LUMINOSITY
        }
    }
}
