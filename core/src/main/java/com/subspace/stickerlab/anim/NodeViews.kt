package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import com.subspace.stickerlab.data.NodeDefaults
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.VisualMod

/**
 * The results of many nodes of one Node effect from a single run of its graph, for the node
 * editor's small pictures: the same scene is rendered once per node with that node previewed
 * ([NodeThumbs.doc]), and on its own each would compute everything before its node again (about
 * n² / 2 nodes for a chain of n). [around] those renders, the first computes the results of all
 * [ids] at once ([NodeCpu.views]) and the others draw theirs.
 *
 * Only on the CPU (where pictures this small are drawn), and not for graphs drawn in passes
 * (Repeat) or with grab passes; whatever it does not do is drawn as usual.
 */
class NodeViews(private val mod: String, private val ids: List<String>) {
    companion object {
        val current = ThreadLocal<NodeViews?>()

        fun <T> around(v: NodeViews, block: () -> T): T {
            val before = current.get()
            current.set(v)
            try { return block() } finally { current.set(before) }
        }
    }

    private var given = false
    private var made: Map<String, IntArray>? = null
    /** What [made] was computed from. */
    private var from: List<Any?> = emptyList()
    private var input: IntArray? = null

    /** How often the results were computed (tests). */
    var runs = 0
        private set

    /** Draws effect [m]'s previewed node into [c]; false = not one of [ids] or not possible here. */
    internal fun draw(fx: Effects, m: VisualMod, ctx: ModContext, c: Canvas): Boolean {
        if (given || m.id != mod || fx !is ModRenderer) return false
        val g0 = m.graph ?: NodeDefaults.graph
        val id = g0.view ?: g0.nodes.firstOrNull { it.type == NodeLib.OUTPUT }?.id ?: return false
        if (id !in ids) return false
        val g = g0.copy(view = null)
        val px = fx.readPixels(ctx.layer)
        val now = listOf(m.copy(graph = g), fx.w, fx.h, ctx.t, ctx.unit, ctx.center, ctx.bounds, ctx.frame, ctx.seed, EdgeClamp.on)
        if (made == null || now != from || !px.contentEquals(input)) {
            made = runCatching { compute(fx, m.copy(graph = g), g, ctx) }.getOrNull() ?: run { given = true; return false }
            from = now; input = px.copyOf(); runs++
        }
        val out = made?.get(id) ?: return false
        c.drawBitmap(Bitmap.createBitmap(out, fx.w, fx.h, Bitmap.Config.ARGB_8888), 0f, 0f, null)
        return true
    }

    private fun compute(fx: Effects, m: VisualMod, g: NodeGraph, ctx: ModContext): Map<String, IntArray>? {
        val plan = NodePlans.ofViews(g, m, ids)
        if (plan.repeat >= 0 || plan.grabs.isNotEmpty() || plan.ir.images.any { it is ImgSrc.Grab || it is ImgSrc.Buffer }) return null
        val env = NodeEnv(fx, m, ctx)
        val vals = FloatArray(plan.ir.size)
        plan.uniformPass(env.inputs(plan.ir), vals, arrayOfNulls(plan.ir.size))
        return NodeCpu.views(fx, plan, env, vals)
    }
}
