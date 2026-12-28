package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.CutLine
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.TreeBone
import com.subspace.stickerlab.data.WeightMap
import java.util.Base64
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** How a weight brush stroke changes the painted weights. */
enum class WeightOp(val label: String) { ADD("Add"), SET("Set"), BLUR("Blur"), SMEAR("Smear") }

/**
 * Painted skin weights ([WeightMap]): every cell of the grid belongs to the bones (and the body)
 * by shares that add up to 1, so weakening one bone somewhere always strengthens another one
 * there (the ones already sharing the cell, else the nearest bone).
 */
object Weights {
    /** Grid cells per side of a new map. */
    const val RES = 64

    /** Of one painted on: edges stay sharp, and narrow gaps lie between cells. */
    const val PAINT_RES = 128

    /** Frame size in pixels the automatic weights are taken at (the blend is the same at any size). */
    private const val AUTO_PX = 512f

    // (the last few only: the undo steps keep every map's text, not its shares)
    private val decoded = object : LinkedHashMap<String, FloatArray>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, FloatArray>?) = size > 8
    }

    /** The shares [f] ([ch] per cell) of a [from]² grid on a [to]² one, blended between the cells. */
    fun resized(f: FloatArray, from: Int, ch: Int, to: Int): FloatArray {
        val out = FloatArray(to * to * ch)
        for (y in 0 until to) for (x in 0 until to) {
            val gx = ((x + 0.5f) * from / to - 0.5f).coerceIn(0f, from - 1f); val gy = ((y + 0.5f) * from / to - 0.5f).coerceIn(0f, from - 1f)
            sample(f, from, ch, gx, gy, out, (y * to + x) * ch)
        }
        return out
    }

    /** The shares at ([gx], [gy]) cells into a [res]² grid, blended between the cells, put at [at] of [out]. */
    private fun sample(f: FloatArray, res: Int, ch: Int, gx: Float, gy: Float, out: FloatArray, at: Int) {
        val ix = gx.toInt().coerceIn(0, maxOf(0, res - 2)); val iy = gy.toInt().coerceIn(0, maxOf(0, res - 2))
        val fx = gx - ix; val fy = gy - iy
        val a = (iy * res + ix) * ch; val b = if (res > 1) a + ch else a; val c = if (res > 1) a + res * ch else a; val d = c + (b - a)
        for (j in 0 until ch) out[at + j] = (f[a + j] * (1 - fx) + f[b + j] * fx) * (1 - fy) + (f[c + j] * (1 - fx) + f[d + j] * fx) * fy
    }

    /** The shares of [m] (cell by cell, [WeightMap.channels] per cell), 0..1. Cached per map. */
    fun decode(m: WeightMap): FloatArray {
        val n = m.res * m.res * m.channels.size
        synchronized(decoded) { decoded[m.data]?.let { if (it.size == n) return it } }
        val bytes = runCatching { Base64.getDecoder().decode(m.data) }.getOrDefault(ByteArray(0))
        val f = FloatArray(n) { i -> if (i < bytes.size) (bytes[i].toInt() and 255) / 255f else 0f }
        synchronized(decoded) { decoded[m.data] = f }
        return f
    }

    fun encode(f: FloatArray): String =
        Base64.getEncoder().encodeToString(ByteArray(f.size) { i -> (f[i].coerceIn(0f, 1f) * 255f).roundToInt().toByte() })

    /** [m] with the shares [f] (and [channels], when they changed). */
    fun with(m: WeightMap, f: FloatArray, channels: List<String> = m.channels): WeightMap {
        val s = encode(f)
        // the working copy is what the map now holds (no decoding it again)
        synchronized(decoded) { decoded[s] = f.copyOf() }
        return m.copy(channels = channels, data = s)
    }

    /** Skin weights of [tree] from map [m] (local pixels; [s] = frame size in pixels). */
    fun skin(m: WeightMap, tree: List<TreeBone>, s: Float, cuts: List<CutLine> = emptyList()): Skin = skin(m, decode(m), m, tree, s, cuts)

    /** As above with the shares [f] over [m]'s grid; [of] = what tells them from others. */
    internal fun skin(m: WeightMap, f: FloatArray, of: Any, tree: List<TreeBone>, s: Float, cuts: List<CutLine> = emptyList()): Skin {
        val ch = m.channels.size
        val res = m.res
        val body = tree.size
        // channel -> tree bone (a bone left out of the tree, or gone, counts as the body)
        val idx = IntArray(ch) { c ->
            val id = m.channels[c]
            if (id.isEmpty()) body else tree.indexOfFirst { it.bone.id == id }.let { if (it < 0) body else it }
        }
        val sx = res / (m.x1 - m.x0).coerceAtLeast(1e-4f)
        val sy = res / (m.y1 - m.y0).coerceAtLeast(1e-4f)
        return object : Skin {
            /** The middle of a cell is in sight. */
            private fun seen(cx: Int, cy: Int, open: (Float, Float) -> Boolean) = open((m.x0 + (cx + 0.5f) / sx) * s, (m.y0 + (cy + 0.5f) / sy) * s)
            override val key = Triple(of, s, cuts)
            override val cuts = cuts
            override val step = s / minOf(sx, sy)
            override fun weights(x: Float, y: Float, out: FloatArray) = weights(x, y, out, null)
            override fun weights(x: Float, y: Float, out: FloatArray, open: ((Float, Float) -> Boolean)?) {
                out.fill(0f)
                val gx = ((x / s - m.x0) * sx - 0.5f).coerceIn(0f, res - 1f)
                val gy = ((y / s - m.y0) * sy - 0.5f).coerceIn(0f, res - 1f)
                val ix = gx.toInt().coerceAtMost(maxOf(0, res - 2)); val iy = gy.toInt().coerceAtMost(maxOf(0, res - 2))
                val fx = gx - ix; val fy = gy - iy
                for (k in 0 until 4) {
                    val cx = ix + (k and 1); val cy = iy + (k shr 1)
                    val w = (if (k and 1 == 0) 1 - fx else fx) * (if (k shr 1 == 0) 1 - fy else fy)
                    if (w <= 0f || cx >= res || cy >= res || open != null && !seen(cx, cy, open)) continue
                    val base = (cy * res + cx) * ch
                    for (c in 0 until ch) out[idx[c]] += f[base + c] * w
                }
                var sum = 0f
                for (v in out) sum += v
                // all of them behind a cut: the nearest that is not
                if (sum <= 1e-5f && open != null) {
                    var best = Float.MAX_VALUE; var at = -1
                    for (cy in (iy - 2).coerceAtLeast(0)..(iy + 3).coerceAtMost(res - 1)) for (cx in (ix - 2).coerceAtLeast(0)..(ix + 3).coerceAtMost(res - 1)) {
                        val d = (cx - gx) * (cx - gx) + (cy - gy) * (cy - gy)
                        if (d < best && seen(cx, cy, open)) { best = d; at = cy * res + cx }
                    }
                    if (at < 0) return weights(x, y, out, null)
                    for (c in 0 until ch) { out[idx[c]] += f[at * ch + c]; sum += f[at * ch + c] }
                }
                if (sum <= 1e-5f) { out.fill(0f); out[body] = 1f } else for (i in out.indices) out[i] /= sum
            }
        }
    }

    /**
     * A new map over the local box [x0]..[x1] × [y0]..[y1] (frame units) filled from the
     * automatic blend by distance ([Jiggle.weights] with [smooth]), so switching to painted
     * weights changes nothing until something is painted.
     */
    fun fromAuto(boneSystem: BoneSystem, x0: Float, y0: Float, x1: Float, y1: Float, smooth: Float, res: Int = RES): WeightMap {
        val channels = listOf("") + boneSystem.bones.map { it.id }
        return WeightMap(res, x0, y0, x1, y1, channels, encode(auto(boneSystem, channels, x0, y0, x1, y1, smooth, res)))
    }

    /** The shares of the automatic blend ([fromAuto]); [channels] = the body, then every bone. */
    internal fun auto(boneSystem: BoneSystem, channels: List<String>, x0: Float, y0: Float, x1: Float, y1: Float, smooth: Float, res: Int): FloatArray {
        val tree = boneSystem.tree()
        val ch = channels.size
        val f = FloatArray(res * res * ch)
        val wt = FloatArray(tree.size + 1)
        val chOf = IntArray(tree.size + 1) { i -> if (i == tree.size) 0 else channels.indexOf(tree[i].bone.id) }
        for (cy in 0 until res) for (cx in 0 until res) {
            val x = x0 + (x1 - x0) * (cx + 0.5f) / res
            val y = y0 + (y1 - y0) * (cy + 0.5f) / res
            val base = (cy * res + cx) * ch
            if (tree.isEmpty()) { f[base] = 1f; continue }
            // in pixels, as the renderer blends (the blend keeps short bones at least 1 pixel², which
            // in frame units would be every bone, and the weights would not match the automatic ones)
            Jiggle.weights(tree, x * AUTO_PX, y * AUTO_PX, AUTO_PX, smooth, wt)
            for (i in wt.indices) f[base + chOf[i]] += wt[i]
        }
        return f
    }

    /**
     * [boneSystem] with the bones [ids] weightless or not. Painted weights: the shares of those that are now go to the other bones
     * there, or the nearest one (made to carry again, a bone starts without: [weighNewBones]).
     */
    fun weightless(boneSystem: BoneSystem, ids: Set<String>, on: Boolean): BoneSystem {
        val out = boneSystem.copy(bones = boneSystem.bones.map { if (it.id in ids) it.copy(weightless = on) else it })
        val m = boneSystem.weights?.takeIf { on } ?: return out
        val gone = m.channels.indices.filter { m.channels[it] in ids }
        if (gone.isEmpty()) return out
        // (a channel for each bone that may take over)
        val (f, nc) = withAllBones(decode(m).copyOf(), m.res, m.channels, out)
        val n = nc.size
        for (p in 0 until m.res * m.res) {
            val base = p * n
            var lost = 0f
            for (c in gone) { lost += f[base + c]; f[base + c] = 0f }
            if (lost <= 0f) continue
            var rest = 0f
            for (c in 0 until n) rest += f[base + c]
            if (rest > 0.02f) for (c in 0 until n) f[base + c] /= rest
            else f[base + nearestOther(out, nc, gone[0], m.x0 + (m.x1 - m.x0) * (p % m.res + 0.5f) / m.res, m.y0 + (m.y1 - m.y0) * (p / m.res + 0.5f) / m.res).coerceAtLeast(0)] = 1f
        }
        return out.copy(weights = with(m, f, nc))
    }

    /** Bones of [boneSystem] (but the weightless ones) that [m] gives no weight anywhere (added after the weights were made): their ids. */
    fun unweighted(m: WeightMap, boneSystem: BoneSystem): List<String> {
        val f = decode(m)
        val ch = m.channels.size
        return boneSystem.bones.filter { !it.weightless }.map { it.id }.filter { id ->
            val c = m.channels.indexOf(id)
            if (c < 0) return@filter true
            var sum = 0f
            for (cell in 0 until m.res * m.res) sum += f[cell * ch + c]
            sum < 0.5f
        }
    }

    /**
     * [m] with the [unweighted] bones weighted: each takes its share of the automatic blend (of the
     * whole bone system, with [smooth]), the painted shares make room for it in proportion. Null = none to weigh.
     */
    fun weighNewBones(m: WeightMap, boneSystem: BoneSystem, smooth: Float): WeightMap? {
        val add = unweighted(m, boneSystem)
        if (add.isEmpty()) return null
        val auto = fromAuto(boneSystem, m.x0, m.y0, m.x1, m.y1, smooth, m.res)
        val af = decode(auto)
        val ac = auto.channels.size
        val (f0, nc) = withAllBones(decode(m), m.res, m.channels, boneSystem)
        val f = f0.copyOf()
        val ch = nc.size
        val newCh = add.map { nc.indexOf(it) }
        val autoCh = add.map { auto.channels.indexOf(it) }
        for (cell in 0 until m.res * m.res) {
            var taken = 0f
            for (k in add.indices) taken += af[cell * ac + autoCh[k]]
            if (taken <= 1e-4f) continue
            taken = taken.coerceAtMost(1f)
            val base = cell * ch
            // the painted bones keep their proportions, scaled down by what the new ones take
            for (c in 0 until ch) f[base + c] *= 1f - taken
            for (k in add.indices) f[base + newCh[k]] = af[cell * ac + autoCh[k]]
        }
        return with(m, f, nc)
    }

    /** [f] (shares of [channels]) with a channel for every bone of [boneSystem] (new ones start at 0). */
    fun withAllBones(f: FloatArray, res: Int, channels: List<String>, boneSystem: BoneSystem): Pair<FloatArray, List<String>> {
        val add = boneSystem.bones.map { it.id }.filter { it !in channels }
        if (add.isEmpty()) return f to channels
        val nc = channels + add
        val out = FloatArray(res * res * nc.size)
        for (cell in 0 until res * res) for (c in channels.indices) out[cell * nc.size + c] = f[cell * channels.size + c]
        return out to nc
    }

    /**
     * One dab of a weight brush into [f] (shares, changed in place) at ([px], [py]) in the map's
     * local frame units, radius [r] (frame units). [c] = the channel painted (the selected bone);
     * [more] = Add strengthens it (else weakens: its share goes to the neighbors); [target] =
     * Set's goal; ([dx], [dy]) = Smear's stroke since the last dab (frame units); [before] = the
     * shares before this dab (Blur / Smear read from it).
     */
    fun dab(
        m: WeightMap, f: FloatArray, channels: List<String>, boneSystem: BoneSystem, c: Int, op: WeightOp,
        px: Float, py: Float, r: Float, strength: Float, more: Boolean, target: Float, dx: Float, dy: Float,
        /** Only these cells are painted and read (the part under the brush, [PictureMask.reach]); null = all. */
        only: BooleanArray? = null,
        /** How much of a dab's work this one does: fewer, the closer they lie (1 = dabs a third of the radius apart). */
        part: Float = 1f,
        /** As large as [f], to keep what was there before in (Blur / Smear). */
        scratch: FloatArray? = null,
        /** How strong it is from the rim (first) to the center (last); null = smooth. */
        falloff: FloatArray? = null,
    ) {
        val res = m.res
        val ch = channels.size
        val cw = (m.x1 - m.x0) / res; val chh = (m.y1 - m.y0) / res
        val x0 = ((px - r - m.x0) / cw).toInt().coerceIn(0, res - 1); val x1 = ((px + r - m.x0) / cw).toInt().coerceIn(0, res - 1)
        val y0 = ((py - r - m.y0) / chh).toInt().coerceIn(0, res - 1); val y1 = ((py + r - m.y0) / chh).toInt().coerceIn(0, res - 1)
        val tmp = FloatArray(ch)
        // a blur as wide on a finer grid
        val near = maxOf(1, res / RES)
        val reads = op == WeightOp.BLUR || op == WeightOp.SMEAR
        val before = if (!reads) f else (scratch ?: FloatArray(f.size)).also { b ->
            // (the rows read: the brush's, and what blur and smear look at beside it)
            val room = near + kotlin.math.ceil(kotlin.math.abs(dy / chh)).toInt() + 1
            val a = (y0 - room).coerceAtLeast(0) * res * ch; val z = ((y1 + room).coerceAtMost(res - 1) + 1) * res * ch
            f.copyInto(b, a, a, z)
        }
        fun rate(a: Float) = if (part == 1f) a else 1f - (1f - a.coerceIn(0f, 1f)).pow(part)
        // the stroke in cells (smear pulls the shares along it)
        val sdx = dx / cw; val sdy = dy / chh
        for (cy in y0..y1) for (cx in x0..x1) {
            val x = m.x0 + (cx + 0.5f) * cw; val y = m.y0 + (cy + 0.5f) * chh
            val d = sqrt((x - px) * (x - px) + (y - py) * (y - py))
            if (d > r) continue
            if (only != null && !only[cy * res + cx]) continue
            val fall = (1f - d / r).let { t -> if (falloff == null) t * t * (3 - 2 * t) else (t * (falloff.size - 1)).let { p -> val i = p.toInt().coerceIn(0, falloff.size - 2); falloff[i] + (falloff[i + 1] - falloff[i]) * (p - i) } }
            val k = (strength * fall).coerceIn(0f, 1f)
            if (k <= 0f) continue
            val base = (cy * res + cx) * ch
            when (op) {
                WeightOp.ADD -> {
                    val v = f[base + c]
                    val nv = if (more) v + (1f - v) * rate(k * 0.35f) else v - v * rate(k * 0.35f) - 0.02f * k * part
                    setShare(f, base, ch, c, nv) { nearestOther(boneSystem, channels, c, x, y) }
                }
                WeightOp.SET -> {
                    val v = f[base + c]
                    setShare(f, base, ch, c, v + (target - v) * rate(k * 0.5f)) { nearestOther(boneSystem, channels, c, x, y) }
                }
                WeightOp.BLUR -> {
                    tmp.fill(0f)
                    var n = 0
                    for (oy in -near..near) for (ox in -near..near) {
                        val qx = cx + ox; val qy = cy + oy
                        if (qx !in 0 until res || qy !in 0 until res || only?.get(qy * res + qx) == false) continue
                        val qb = (qy * res + qx) * ch
                        for (j in 0 until ch) tmp[j] += before[qb + j]
                        n++
                    }
                    mixInto(f, base, ch, tmp, 1f / n, rate(k * 0.6f))
                }
                WeightOp.SMEAR -> {
                    val gx = (cx - sdx).coerceIn(0f, res - 1f); val gy = (cy - sdy).coerceIn(0f, res - 1f)
                    val qx = (cx - sdx).roundToInt().coerceIn(0, res - 1); val qy = (cy - sdy).roundToInt().coerceIn(0, res - 1)
                    if (only?.get(qy * res + qx) == false) continue
                    // between cells: short steps smear too (at an edge from the one cell: nothing from across it)
                    val ix = gx.toInt().coerceIn(0, maxOf(0, res - 2)); val iy = gy.toInt().coerceIn(0, maxOf(0, res - 2))
                    val inside = only == null || (0..3).all { o -> only[(iy + (o shr 1)) * res + ix + (o and 1)] }
                    if (inside) sample(before, res, ch, gx, gy, tmp, 0) else before.copyInto(tmp, 0, (qy * res + qx) * ch, (qy * res + qx + 1) * ch)
                    mixInto(f, base, ch, tmp, 1f, k)
                }
            }
        }
    }

    /** Cell [base]: blended toward [src] × [scale] by [k], shares adding up to 1 again. */
    private fun mixInto(f: FloatArray, base: Int, ch: Int, src: FloatArray, scale: Float, k: Float) {
        var sum = 0f
        for (j in 0 until ch) { f[base + j] += (src[j] * scale - f[base + j]) * k; sum += f[base + j] }
        if (sum > 1e-5f) for (j in 0 until ch) f[base + j] /= sum
    }

    /**
     * Channel [c] of cell [base] set to [v]; the others take up the rest in proportion to their
     * shares; when they have none, all of it goes to [neighbor] (the nearest other bone).
     */
    private inline fun setShare(f: FloatArray, base: Int, ch: Int, c: Int, v: Float, neighbor: () -> Int) {
        val nv = v.coerceIn(0f, 1f)
        var others = 0f
        for (j in 0 until ch) if (j != c) others += f[base + j]
        val rest = 1f - nv
        if (others > 1e-4f) {
            val k = rest / others
            for (j in 0 until ch) if (j != c) f[base + j] *= k
        } else if (rest > 0f) {
            val nb = neighbor()
            if (nb == c || nb < 0) return
            for (j in 0 until ch) if (j != c) f[base + j] = 0f
            f[base + nb] = rest
        }
        f[base + c] = nv
    }

    /** The channel of the bone nearest to ([x], [y]) other than channel [c] (the body when there is none). */
    fun nearestOther(boneSystem: BoneSystem, channels: List<String>, c: Int, x: Float, y: Float): Int {
        var best = 0; var bestD = Float.MAX_VALUE
        channels.forEachIndexed { j, id ->
            if (j == c || id.isEmpty()) return@forEachIndexed
            val b = boneSystem.bone(id)?.takeIf { !it.weightless } ?: return@forEachIndexed
            val a = boneSystem.joint(b.a) ?: return@forEachIndexed
            val e = boneSystem.joint(b.b) ?: return@forEachIndexed
            val vx = e.x - a.x; val vy = e.y - a.y
            val l2 = (vx * vx + vy * vy).coerceAtLeast(1e-9f)
            val t = (((x - a.x) * vx + (y - a.y) * vy) / l2).coerceIn(0f, 1f)
            val d = (x - a.x - vx * t).let { it * it } + (y - a.y - vy * t).let { it * it }
            if (d < bestD) { bestD = d; best = j }
        }
        return if (best == c) channels.indexOf("").takeIf { it >= 0 && it != c } ?: -1 else best
    }

    /** The distance of ([x], [y]) to the line from ([ax], [ay]) to ([bx], [by]). */
    internal fun segment(x: Float, y: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val vx = bx - ax; val vy = by - ay
        val t = (((x - ax) * vx + (y - ay) * vy) / (vx * vx + vy * vy).coerceAtLeast(1e-12f)).coerceIn(0f, 1f)
        val dx = x - ax - vx * t; val dy = y - ay - vy * t
        return sqrt(dx * dx + dy * dy)
    }
}
