package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.RenderStep

/**
 * What a frame is made of, written down while it is drawn ([FrameRenderer.traceRender], the frame debugger):
 * every picture that was put together (a [Node] with [Node.steps]: the frame, an element, a group, what an effect
 * asked for in between), in the order it happened, with a small picture after each [Step].
 *
 * [pick] = the number of the step to keep in the size [pickSize] too ([picked]): the same frame has the same steps each time.
 */
class FrameTrace(private val thumb: Int = 96, val pick: Int = -1, private val pickSize: Int = 0) {
    enum class Kind(val label: String) {
        FRAME("Frame"), ELEMENT("Element"), GROUP("Group"), EFFECT("Effect"),
        /** Drawn again because an effect reads it. */
        GRAB("Read by an effect"), SCENE("Scene again"), DEPTH("Depth picture"),
        /** What a border's mask takes away from what is below. */
        CUT("Cuts what is below"),
    }

    class Node(val kind: Kind, val elementId: String?, val fx: Effect?, val renderStep: RenderStep?, val parent: Node?, /** Its place in the loop (0..1), when it is not the frame's. */ val time: Float?) {
        val children = ArrayList<Node>()
        val steps = ArrayList<Step>()
        /** How long it took, with all that is in it. */
        var ns = 0L; internal set
        internal val moments = HashSet<Float>()
        /** At how many other moments its effect put the element in (afterimages, trails…). */
        val redraws: Int get() = moments.size
        /** An effect that drew nothing in this frame. */
        var nothing = false; internal set
        internal var t0 = System.nanoTime()
        /** The picture its parts are put into. */
        internal var onto: Bitmap? = null
        internal var ontoFrame = RectF()
    }

    enum class StepKind { PICTURE, EFFECT, PUT }

    /** Step [no] of the frame: [row]'s picture after [from] (an effect, or a part put into it; null = its own picture) came in by [blend] with [opacity]. */
    class Step(val no: Int, val kind: StepKind, val row: Node, val from: Node?, val blend: String, val opacity: Float, val picture: Bitmap?)

    val root = Node(Kind.FRAME, null, null, null, null, null)
    val steps = ArrayList<Step>()
    /** Step [pick] in full size. */
    var picked: Bitmap? = null; private set
    /** More was drawn than is written down. */
    var cut = false; private set
    private var at = root
    private var nodes = 1

    internal fun begin(kind: Kind, elementId: String?, step: RenderStep? = null, time: Float? = null, fx: Effect? = null): Node {
        val n = Node(kind, elementId, fx, step, at, time)
        if (nodes < MOST_NODES) { nodes++; at.children += n } else cut = true
        at = n
        return n
    }

    /** [n] is finished; without anything in it, it goes ([dropEmpty]). */
    internal fun end(n: Node, dropEmpty: Boolean = false) {
        n.ns = System.nanoTime() - n.t0
        n.onto = null
        val p = n.parent ?: return
        if (dropEmpty && n.children.isEmpty() && n.steps.isEmpty() && p.children.lastOrNull() === n) { p.children.removeAt(p.children.lastIndex); nodes-- }
        at = p
    }

    /** The parts of the node being drawn go into [bitmap], where the frame is at [frame]. */
    internal fun onto(bitmap: Bitmap, frame: RectF) { at.onto = bitmap; at.ontoFrame = RectF(frame) }

    /** The picture effects start from. */
    internal fun base(layer: Layer, frame: RectF) {
        if (at.steps.any { it.kind == StepKind.PICTURE }) return
        size = frame.width()
        step(StepKind.PICTURE, at, null, "", 1f) { c -> c.translate(-frame.left, -frame.top); layer.draw(c, 0f, 0f, plain) }
    }

    internal fun beginFx(m: Effect): Node = begin(Kind.EFFECT, at.elementId, fx = m)

    /** Effect [n] is part of the picture [layer] now; null = it drew nothing. */
    internal fun endFx(n: Node, layer: Layer?, frame: RectF, blend: String, opacity: Float) {
        at = n
        val row = n.parent ?: return
        end(n)
        if (layer == null) { n.nothing = true; return }
        size = frame.width()
        step(StepKind.EFFECT, row, n, blend, opacity) { c -> c.translate(-frame.left, -frame.top); layer.draw(c, 0f, 0f, plain) }
    }

    /** Part [n] was put into the picture it belongs to. */
    internal fun put(n: Node, blend: String, opacity: Float) {
        val row = n.parent ?: return
        val b = row.onto
        val f = row.ontoFrame
        size = f.width()
        step(StepKind.PUT, row, n, blend, opacity, if (b == null) null else { c -> c.translate(-f.left, -f.top); c.drawBitmap(b, 0f, 0f, plain) })
    }

    /** The element is drawn, or its picture moved to where it is, at moment [t] of the loop. */
    internal fun again(t: Float) { at.moments += t }

    private val plain = Paint(Paint.FILTER_BITMAP_FLAG)
    private var size = 1f

    private fun step(kind: StepKind, row: Node, from: Node?, blend: String, opacity: Float, draw: ((Canvas) -> Unit)?) {
        val no = steps.size + 1
        fun shot(px: Int, d: (Canvas) -> Unit) = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { b -> Canvas(b).let { c -> (px / size.coerceAtLeast(1f)).let { k -> c.scale(k, k) }; d(c) } }
        val pic = if (draw != null && steps.size < MOST_PICTURES) shot(thumb, draw) else null
        if (draw != null && no == pick) picked = shot(pickSize, draw)
        val s = Step(no, kind, row, from, blend, opacity, pic)
        row.steps += s; steps += s
    }

    /** The step in which [n] became part of the picture it belongs to. */
    fun stepOf(n: Node): Step? = n.parent?.steps?.firstOrNull { it.from === n } ?: steps.firstOrNull { it.from === n }

    /** From [row] on: each step in which it goes into the next picture, up to the frame. */
    fun way(row: Node): List<Step> {
        val out = ArrayList<Step>()
        var n: Node? = row
        while (n != null && out.size < 64) { val s = stepOf(n) ?: break; out += s; n = s.row }
        return out
    }

    /** Every node, each before what is in it, with how deep it is. */
    fun all(): List<Pair<Node, Int>> {
        val out = ArrayList<Pair<Node, Int>>()
        fun go(n: Node, d: Int) { out += n to d; n.children.forEach { go(it, d + 1) } }
        go(root, 0)
        return out
    }

    /** How often each element was drawn: in the frame, for effects that read it, and at other moments. */
    fun draws(): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        for ((n, _) in all()) {
            val id = n.elementId ?: continue
            val k = if (n.kind == Kind.ELEMENT || n.kind == Kind.GRAB) 1 else n.redraws
            if (k > 0) out[id] = (out[id] ?: 0) + k
        }
        return out
    }

    companion object {
        /** The one being written on this thread. */
        internal val now = ThreadLocal<FrameTrace?>()
        private const val MOST_NODES = 4000
        private const val MOST_PICTURES = 600
    }
}
