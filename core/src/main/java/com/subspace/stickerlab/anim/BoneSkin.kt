package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Matrix
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.StiffPart
import com.subspace.stickerlab.data.TreeBone
import com.subspace.stickerlab.data.WeightMap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * An element's bones as they swing: [tree], with one bone more for every area that swings on its own ([StiffPart]), and how
 * they carry the picture ([skin]). [like] = the bone of [base] each stands for, [by] = the area that says how it moves.
 */
class BonePlan(val tree: List<TreeBone>, val skin: Skin?, private val base: List<TreeBone> = tree, val like: IntArray? = null, private val by: List<StiffPart?> = emptyList()) {
    /** Each bone's share of the floppiness; null = all of it. */
    val amounts: FloatArray? = if (like == null) null else FloatArray(tree.size) { by[it]?.floppy ?: 1f }

    /** What tells its swing from others' of the same bone system. */
    val key: String = if (like == null) "" else tree.indices.joinToString(",") { i -> by[i]?.let { "${like[i]}:${it.floppy}:${it.stiff}:${it.spring}:${it.turn}" } ?: "" }

    /** The angle limits with the effect's at [limit] (below 0 = off). */
    fun limits(limit: Float): List<Pair<Float, Float>?>? {
        val all = if (limit < 0f) null else Jiggle.limits(base, limit)
        if (like == null || by.all { it == null || it.turn >= 1f }) return if (like == null) all else all?.let { l -> like.map { l[it] } }
        // (limits off: an area's own is a share of the whole room)
        val room = all ?: Jiggle.limits(base, 1f)
        return tree.indices.map { i -> val t = by[i]?.turn ?: 1f; if (t < 1f) room[like[i]].let { (a, b) -> a * t to b * t } else all?.get(like[i]) }
    }

    /** Values of the bone system's own bones (keyframes), for all of these. */
    fun spread(v: FloatArray): FloatArray = if (like == null || v.size != base.size) v else FloatArray(tree.size) { v[like[it]] }

    /** The bone (of the bone system's own) that number [i] stands for. */
    fun of(i: Int): String = (if (like == null) tree[i] else base[like[i]]).bone.id

    /** The bone system's own bones' keyframed values at loop time [t]. */
    fun angles(a: com.subspace.stickerlab.data.BoneAnim, t: Float): FloatArray = spread(a.angles(base, t))
    fun stretches(a: com.subspace.stickerlab.data.BoneAnim, t: Float): FloatArray = spread(a.stretches(base, t))
    fun posed(a: com.subspace.stickerlab.data.BoneAnim, s: Float): List<Array<Matrix>> =
        Jiggle.posedSamples(base, a, s).let { l -> if (like == null) l else l.map { p -> Array(tree.size) { p[like[it]] } } }
}

/**
 * How much each bone carries every spot of an element: the automatic blend by distance, cut where the picture is
 * transparent between a bone and the spot (Bones › Cut at gaps), or the painted weights; and on top the parts marked stiff
 * with the lasso ([BoneSystem.parts]). Kept until the picture, the bones or a part changes.
 */
object BoneSkin {
    /** Points per side of the picture looked at. */
    private const val MASK = 128

    /** The shares ([f]) of [channels] over a box, as a [WeightMap] has them. */
    class Shares(
        val box: FloatArray, val channels: List<String>, val f: FloatArray,
        /** Per stiff part the bone it hangs on ("" = the body). */
        val main: Map<String, String> = emptyMap(),
    ) {
        /** The same as painted weights. */
        val map: WeightMap by lazy { Weights.with(WeightMap(Weights.RES, box[0], box[1], box[2], box[3], channels, ""), f) }
    }

    private fun <K, V> lru(most: Int) = object : LinkedHashMap<K, V>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?) = size > most
    }
    private val kept = lru<Any, Shares>(24)
    private val walled = lru<Any, PictureMask>(4)
    /** [most]: as [alpha], but the most opaque pixel of each field instead of the one in its middle: thin parts are never missed. */
    private class Pic(val box: FloatArray, val alpha: ByteArray, val most: ByteArray, val whole: Boolean) { val masks = lru<Any, PictureMask>(4) }
    private val pics = java.util.WeakHashMap<Bitmap, LinkedHashMap<List<Int>, Pic>>()

    /** The channel and bone of a part that swings on its own. */
    private fun ownId(p: StiffPart) = "area:" + p.id

    /** How [st]'s Bones swing and carry it at [s] pixels per frame. */
    fun plan(st: ElementState, s: Float): BonePlan {
        val boneSystem = st.el.boneSystem
        val tree = boneSystem.tree()
        if (tree.isEmpty()) return BonePlan(tree, null)
        val moving = boneSystem.working.filter { it.moves }
        // the last area that holds a bone says how it moves; an area that holds none swings on its own
        val within = tree.map { tb -> moving.lastOrNull { it.holds(tb.from, tb.to) } }
        val own = moving.filter { p -> tree.none { p.holds(it.from, it.to) } }
        val painted = boneSystem.painted
        val sh = if (painted != null && boneSystem.working.isEmpty()) null else shares(st, s, own = own)
        val all = ArrayList<TreeBone>(); val like = ArrayList<Int>(); val by = ArrayList<StiffPart?>()
        fun add(i: Int, p: StiffPart?, id: String) {
            val b = tree[i].bone
            all += if (p == null) tree[i] else tree[i].copy(bone = b.copy(id = id, stiffness = b.stiffness + p.stiff, spring = b.spring + p.spring))
            like += i; by += p
        }
        tree.indices.forEach { add(it, within[it], tree[it].bone.id) }
        for (p in own) { val on = sh?.main?.get(p.id) ?: continue; tree.indexOfFirst { it.bone.id == on }.let { if (it >= 0) add(it, p, ownId(p)) } }
        val skin = when {
            sh != null -> Weights.skin(WeightMap(painted?.res ?: Weights.RES, sh.box[0], sh.box[1], sh.box[2], sh.box[3], sh.channels, ""), sh.f, sh, all, s, boneSystem.cuts)
            painted != null -> Weights.skin(painted, tree, s, boneSystem.cuts)
            else -> null
        }
        return if (moving.isEmpty()) BonePlan(tree, skin) else BonePlan(all, skin, tree, like.toIntArray(), by)
    }

    /**
     * The shares behind [plan]. [always] = also when they are the plain blend (to show them); [parts] false = without the
     * stiff parts; [own] = the parts that swing on their own, each a channel [ownId] more. Null = no bone system, or the plain blend.
     */
    fun shares(st: ElementState, s: Float, always: Boolean = false, parts: Boolean = true, own: List<StiffPart> = emptyList()): Shares? {
        val boneSystem = st.el.boneSystem
        if (boneSystem.bones.isEmpty()) return null
        val stiff = if (parts) boneSystem.working else emptyList()
        val painted = boneSystem.painted
        val m = st.el.mods.firstOrNull { it.type == EffectType.BEND }
        val smooth = m?.p("smooth") ?: 0.5f
        val pic = if (painted == null && (m == null || m.p("gaps") > 0.5f)) picture(st, s)?.takeIf { !it.whole } else null
        if (pic == null && stiff.isEmpty() && boneSystem.cuts.isEmpty() && !always) return null
        val at = m?.p("gapAt") ?: 0.25f
        val box = when {
            painted != null -> floatArrayOf(painted.x0, painted.y0, painted.x1, painted.y1)
            pic != null -> pic.box
            else -> around(boneSystem, st.hw / s, st.hh / s)
        }
        val key = listOf(boneSystem.joints, boneSystem.bones.map { listOf(it.id, it.a, it.b, it.weightless) }, painted, smooth, stiff.map { listOf(it.id, it.lines, it.amount, it.blend, it.smooth) }, own.map { it.id }, boneSystem.cuts, pic, if (pic == null) 0f else at, box.map { (it * 5000f).roundToInt() })
        synchronized(this) {
            kept[key]?.let { return it }
            val res = painted?.res ?: Weights.RES
            val channels: List<String>; val f: FloatArray
            val more = own.map { ownId(it) }
            if (painted != null) Weights.withAllBones(Weights.decode(painted).copyOf(), res, painted.channels, boneSystem).let { (g, c) ->
                channels = c + more
                f = if (more.isEmpty()) g else FloatArray(res * res * channels.size) { i -> val k = i % channels.size; if (k < c.size) g[i / channels.size * c.size + k] else 0f }
            }
            else { channels = listOf("") + boneSystem.bones.map { it.id } + more; f = Weights.auto(boneSystem, channels, box[0], box[1], box[2], box[3], smooth, res) }
            val map = WeightMap(res, box[0], box[1], box[2], box[3], channels, "")
            val plain = pic?.let { p -> p.masks.getOrPut(at) { PictureMask(MASK, p.alpha, at) } }?.takeIf { !it.empty }
            // (the cuts count without gaps in the picture too)
            val mask = if (boneSystem.cuts.isEmpty()) plain else walled.getOrPut(listOf(plain, box.asList(), boneSystem.cuts)) { Walls.into(plain, boneSystem.cuts, box)!! }
            // (painted ones were cut when the cut was drawn, and may be painted over since)
            if (mask != null && painted == null) WeightGaps.cut(map, f, channels, boneSystem, mask)
            val main = WeightGaps.areas(
                map, f, channels.size, stiff, mask, own = own.associate { it.id to channels.indexOf(ownId(it)) },
                softer = { p ->
                    p.smooth?.takeIf { painted == null && it != smooth }?.let { Weights.auto(boneSystem, channels, box[0], box[1], box[2], box[3], it, res) }
                        ?.also { g -> if (mask != null) WeightGaps.cut(map, g, channels, boneSystem, mask) }
                },
            )
            return Shares(box, channels, f, main.mapValues { channels[it.value] }).also { kept[key] = it }
        }
    }

    /** Where [st]'s picture is: the box (local frame units) and the fields with any of it in them, as opaque as [at] or more; null = all over, or not known. */
    fun where(st: ElementState, s: Float, at: Float): Pair<FloatArray, PictureMask>? {
        val pic = picture(st, s)?.takeIf { !it.whole } ?: return null
        return synchronized(this) { pic.masks.getOrPut("most" to at) { PictureMask(MASK, pic.most, at) } }.takeIf { !it.empty }?.let { pic.box to it }
    }

    /** The element's half size [hw], [hh] and its joints, with some room. */
    fun around(boneSystem: BoneSystem, hw: Float, hh: Float): FloatArray {
        var x0 = -hw; var x1 = hw; var y0 = -hh; var y1 = hh
        boneSystem.joints.forEach { j -> x0 = min(x0, j.x); x1 = max(x1, j.x); y0 = min(y0, j.y); y1 = max(y1, j.y) }
        val mx = (x1 - x0) * 0.08f + 0.01f; val my = (y1 - y0) * 0.08f + 0.01f
        return floatArrayOf(x0 - mx, y0 - my, x1 + mx, y1 + my)
    }

    /** Local frame units → [st]'s picture pixels: its own placement, without motion; null = it has no picture. */
    fun toPicture(st: ElementState, s: Float): FloatArray? = st.content?.let { c ->
        val back = Matrix()
        if (!c.invert(back)) return null
        Matrix().apply { setScale(s, s); postConcat(st.world); postConcat(back) }.let { m -> FloatArray(9).also { m.getValues(it) } }
    }

    /** Where [st]'s picture lies and how opaque it is there; null = nothing to go by (no picture, or a new one every frame). */
    private fun picture(st: ElementState, s: Float): Pic? {
        val prep = st.picture?.takeIf { it.sheetOf == null } ?: return null
        val pic = prep.bitmap.takeIf { !it.isRecycled && it.config != Bitmap.Config.HARDWARE } ?: return null
        val v = toPicture(st, s) ?: return null
        // (the same placement at every moment and size, but for the last digits)
        val key = v.take(6).mapIndexed { i, x -> (x / pic.width * (if (i % 3 == 2) 2000f else 1000f)).roundToInt() }
        synchronized(pics) { pics[pic]?.get(key)?.let { return it } }
        val back = Matrix(); if (!Matrix().apply { setValues(v) }.invert(back)) return null
        val r = android.graphics.RectF(0f, 0f, pic.width.toFloat(), pic.height.toFloat()).also { back.mapRect(it) }
        val mx = r.width() * 0.04f; val my = r.height() * 0.04f
        val box = floatArrayOf(r.left - mx, r.top - my, r.right + mx, r.bottom + my)
        val px = IntArray(pic.width * pic.height).also { pic.getPixels(it, 0, pic.width, 0, 0, pic.width, pic.height) }
        val alpha = PictureMask.sample(px, pic.width, pic.height, v, box, MASK)
        val whole = px.all { (it ushr 24) >= 250 }
        val most = alpha.copyOf(); val b = FloatArray(9).also { back.getValues(it) }
        val fx = MASK / (box[2] - box[0]); val fy = MASK / (box[3] - box[1])
        for (y in 0 until pic.height) for (x in 0 until pic.width) {
            val a = px[y * pic.width + x] ushr 24
            if (a == 0) continue
            val u = ((b[0] * (x + 0.5f) + b[1] * (y + 0.5f) + b[2] - box[0]) * fx).toInt(); val v = ((b[3] * (x + 0.5f) + b[4] * (y + 0.5f) + b[5] - box[1]) * fy).toInt()
            if (u in 0 until MASK && v in 0 until MASK && a > (most[v * MASK + u].toInt() and 255)) most[v * MASK + u] = a.toByte()
        }
        return Pic(box, alpha, most, whole).also { p ->
            synchronized(pics) { pics.getOrPut(pic) { LinkedHashMap() }.let { if (it.size > 8) it.clear(); it[key] = p } }
        }
    }
}
