package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.Grabs
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectSpace
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.Effect

/**
 * Trail nodes put together from a stack of the plain images they get, one per frame: each step
 * fades and moves what is there and puts the next image on top, as the node does. The images do not
 * depend on the node's own settings, so changing Keep, Move, Grow or Turn draws none of them again.
 *
 * Only when those are plain values (not linked), without Blur, images on top, and nothing else in
 * the scene hands pictures around ([of] = null: [Buffers] runs the nodes instead).
 */
internal class TrailStack private constructor(
    private val r: FrameRenderer, private val src: ImageSource, private val doc: AnimDoc, private val n: Int, private val cameraView: Boolean,
    private val trails: List<Trail>, private val kept: Images,
) {
    private class Trail(val name: String, val node: String, val frames: List<Effect>)

    /** Where the element is in the frame, and its unit (px): what a Trail turns, grows and moves by. */
    class Place(val x: Float, val y: Float, val unit: Float)

    private class Shot(val pics: Map<String, Bitmap>, val places: Map<String, Place>)
    private class Images(n: Int) { val at = java.util.concurrent.atomic.AtomicReferenceArray<Shot?>(n) }

    /** Collects the [Place]s while the images are drawn. */
    class Placing { var name = ""; val places = HashMap<String, Place>() }

    private fun shot(i: Int): Shot = kept.at.get(i) ?: run {
        val p = Placing()
        placing.set(p)
        try { Shot(r.bufferPass(src, doc, i / n.toFloat(), cameraView, ::plain), p.places) } finally { placing.set(null) }
    }.also { kept.at.set(i, it) }

    /** [before] with frame [i] on top; null = this frame cannot be done so. */
    fun step(before: Map<String, Bitmap>, i: Int): Map<String, Bitmap>? {
        val s = shot(i)
        val out = HashMap(before)
        for (t in trails) {
            // (not drawn in this frame: what was there stays)
            val new = s.pics[t.name] ?: continue
            val old = before[t.name]
            if (old == null) { out[t.name] = new; continue }
            val at = s.places[t.name] ?: return null
            val m = t.frames[i]
            fun v(k: String, def: Float = 0f) = m.params[NodeGraph.key(t.node, k)] ?: def
            val mx = v("move.x")
            val my = if (m.graph?.node(t.node)?.ints?.get(NodeGraph.SINGLE + "move") == true) mx else v("move.y")
            val z = (1f + v("grow")).coerceAtLeast(0.05f)
            var keep = v("keep", 0.8f).coerceIn(0f, 1f)
            if (NodePlans.prop(m, t.node, Buffers.RUN) == Buffers.LIMITED) keep = minOf(keep, Buffers.keepCap(NodePlans.prop(m, t.node, Buffers.HISTORY)))
            val mat = Matrix()
            mat.setTranslate(-at.x, -at.y)
            mat.postRotate(v("turn"))
            mat.postScale(z, z)
            mat.postTranslate(at.x + mx * at.unit, at.y + my * at.unit)
            val pic = Bitmap.createBitmap(new.width, new.height, Bitmap.Config.ARGB_8888)
            val c = Canvas(pic)
            c.drawBitmap(old, mat, Paint(Paint.FILTER_BITMAP_FLAG).also { it.alpha = Math.round(keep * 255f) })
            c.drawBitmap(new, 0f, 0f, null)
            out[t.name] = pic
        }
        return out
    }

    companion object {
        /** Set while the images are drawn. */
        val placing = ThreadLocal<Placing?>()
        private const val PLAIN = "\u0001plain:"

        /** Is [m] drawn for the image a Trail gets? */
        fun drawing(m: Effect) = m.graph?.view?.startsWith(PLAIN) == true

        private fun nodes(m: Effect) = if (m.on && m.type == EffectType.NODE_FX) m.graph?.nodes.orEmpty().filter { !it.muted } else emptyList()
        private fun trail(m: Effect) = nodes(m).firstOrNull { it.type == NodeLib.TRAIL }

        /** The effects of [el] up to its Trail node, showing what goes into it. */
        private fun plain(el: Element): List<Buffers.Write> {
            val i = el.mods.indexOfFirst { trail(it) != null }
            if (i < 0) return emptyList()
            val mods = el.mods.map { it.copy(screen = false) }
            val m = mods[i]; val g = m.graph!!; val t = trail(m)!!
            val at = PLAIN + t.id
            val only = m.copy(
                opacity = 1f, clip = false, blend = ModBlend.REPLACE, space = if (m.space == EffectSpace.PER_PARTICLE) EffectSpace.SYSTEM else m.space,
                graph = g.copy(
                    nodes = g.nodes + GNode(at, NodeLib.BUFFER_WRITE), view = at,
                    links = g.links + g.links.filter { it.to == t.id && it.input == "image" }.map { it.copy(to = at) },
                ),
            )
            return listOf(Buffers.Write(Buffers.trail(el.id, m.id, t.id), el.copy(mods = mods.subList(0, i) + only)))
        }

        private data class Key(val doc: AnimDoc, val size: Int, val cameraView: Boolean, val pictures: Int)
        private const val KEPT = 2
        private val images = object : LinkedHashMap<Key, Images>(4, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Images>?) = size > KEPT
        }

        fun clear() = synchronized(images) { images.clear() }

        fun of(r: FrameRenderer, src: ImageSource, doc: AnimDoc, n: Int, cameraView: Boolean): TrailStack? {
            val all = doc.elements + doc.camera
            val used = all.flatMap { it.mods }
            // pictures handed from one effect to another: a frame's images may hold trails themselves
            val hands = setOf(NodeLib.BUFFER_READ, NodeLib.BUFFER_WRITE, Grabs.STORE, Grabs.READ)
            if (used.any { m -> m.on && (m.type == EffectType.GRAB_PASS || m.type == EffectType.MASK || Grabs.bends(m) || Moments.watches(m)) || nodes(m).any { it.type in hands } }) return null
            if (all.any { el -> el.mods.sumOf { m -> nodes(m).count { it.type == NodeLib.TRAIL } } > 1 }) return null
            val on = all.filter { el -> el.mods.any { trail(it) != null } }
            if (on.isEmpty() || on.size > 1 && doc.camera in on) return null
            val own = listOf("keep", "move", "grow", "turn", "blur")
            for (el in on) for (m in el.mods) trail(m)?.let { t -> if (m.graph!!.links.any { it.to == t.id && it.input in own }) return null }
            // the settings as they are in each frame (they may be animated)
            val docs = List(n) { r.evaluated(src, doc, it / n.toFloat()) }
            val trails = on.map { el ->
                val m = el.mods.first { trail(it) != null }; val t = trail(m)!!
                val frames = docs.map { d -> (d.elements + d.camera).firstOrNull { it.id == el.id }?.mods?.firstOrNull { it.id == m.id } ?: return null }
                if (frames.any { (it.params[NodeGraph.key(t.id, "blur")] ?: 0f) != 0f || NodePlans.prop(it, t.id, "mix") != 0 }) return null
                Trail(Buffers.trail(el.id, m.id, t.id), t.id, frames)
            }
            fun bare(el: Element) = el.copy(mods = el.mods.map { m -> trail(m)?.let { t -> m.copy(params = m.params.filterKeys { !it.startsWith(t.id + ".") }) } ?: m })
            val key = Buffers.picture(doc).let { it.copy(elements = it.elements.map(::bare), camera = bare(it.camera)) }
            val kept = synchronized(images) { images.getOrPut(Key(key, r.size, cameraView, (src as? ImageCache)?.generation ?: 0)) { Images(n) } }
            return TrailStack(r, src, doc, n, cameraView, trails, kept)
        }
    }
}
