package com.subspace.stickerlab.data

import kotlinx.serialization.Serializable

/** A joint of an element's bone system, in the element's local space (frame units, 0 / 0 = its center, like [Anchor]). */
@Serializable
data class Joint(val id: String, val x: Float, val y: Float)

/**
 * A bone between two joints. [stiffness] 0 = floppy … 1 = stiff (how far it bends and how fast it
 * swings back); [spring] 0 = settles at once … 1 = keeps bouncing; [stretch] 0 = keeps its length
 * … 1 = gets much longer when pulled; [squish] the same for shorter when pushed. All are painted
 * with the brush.
 */
@Serializable
data class Bone(
    val id: String, val a: String, val b: String, val stiffness: Float = 0.5f, val spring: Float = 0.5f,
    /** Angle limit of this bone (0..1 of the room to its neighbors); null = the effect's limit. Painted with the Limits tool. */
    val limit: Float? = null,
    /** How much it stretches (gets longer) along itself as it is pulled (0..1). */
    val stretch: Float = 0f,
    /** How much it squishes (gets shorter) as it is pushed (0..1); null = as [stretch] (older projects: one value for both). */
    val squish: Float? = null,
    /** Its name (Bones tab; empty = an automatic one, [BoneSystem.nameOf]). */
    val name: String = "",
    /** The name is shown on the preview while the bone is selected. */
    val showName: Boolean = false,
    /** Listed in the hierarchy (Layers), so elements can be dropped onto it; one with elements on it is listed anyway. */
    val inHierarchy: Boolean = false,
    /** It carries nothing of the picture: it only joins other bones, which move with it. */
    val weightless: Boolean = false,
    /** Grid physics, on top of the effect's own values (-1..1, 0 = as they are): how firmly what it carries holds together, its outline, how much the net turns it, how far that falls behind and how long it swings. */
    val gridHold: Float = 0f, val gridSkin: Float = 0f, val gridPull: Float = 0f, val gridSquish: Float = 0f, val gridBounce: Float = 0f,
)

/** How much [this] bone squishes (0..1): its own value, or its stretch when it has none. */
val Bone.squishNow: Float get() = squish ?: stretch

/** A bone of the bone system's tree: from the joint closer to the root to the other one; [parent] = index of the bone it hangs on (-1 = a root bone). */
data class TreeBone(val bone: Bone, val from: Joint, val to: Joint, val parent: Int)

/**
 * Painted skin weights: a [res] × [res] grid over the element's local box [x0]..[x1] × [y0]..[y1]
 * (frame units, like the joints). Every cell belongs to the [channels] (bone ids; "" = the body,
 * which never moves) by shares that add up to 1. [data] = base64 of one byte per cell and
 * channel (cell by cell, row by row).
 */
@Serializable
data class WeightMap(
    val res: Int,
    val x0: Float,
    val y0: Float,
    val x1: Float,
    val y1: Float,
    val channels: List<String>,
    val data: String,
)

/** A closed line (x, y, x, y… in local frame units, like the joints) that adds to an area or ([add] false) cuts from it. */
@Serializable
data class AreaLine(val loop: List<Float>, val add: Boolean = true,
    /** The Bezier curve [loop] runs along ([com.subspace.stickerlab.anim.AreaCurve.pack]); empty = only the line (older projects). */
    val curve: List<Float> = emptyList(),
) {
    val points: List<Pair<Float, Float>> get() = loop.chunked(2).filter { it.size == 2 }.map { it[0] to it[1] }

    /** Its curve's points; made to fit the line when it has none. */
    fun curvePoints(): List<com.subspace.stickerlab.anim.CurvePoint> =
        if (curve.isNotEmpty()) com.subspace.stickerlab.anim.AreaCurve.unpack(curve) else com.subspace.stickerlab.anim.AreaCurve.fit(points)

    /** Along the curve [c] instead. */
    fun along(c: List<com.subspace.stickerlab.anim.CurvePoint>): AreaLine = if (c.size < 2) this else
        copy(loop = com.subspace.stickerlab.anim.AreaCurve.line(c).flatMap { listOf(it.first, it.second) }, curve = com.subspace.stickerlab.anim.AreaCurve.pack(c))
}

/**
 * An area of the picture that is less soft: inside its [lines] (one after the other) the bone that carries most of it carries
 * [amount] (0..1) more of it, at 1 all: it moves as one piece. [blend] (0..1) = how wide it goes over into what is around it,
 * other areas too. [slot] = its number, which its name and color come from.
 *
 * The rest is on top of the effect's settings for all bones, in this area only: [floppy] scales the swing, [stiff] and [spring]
 * shift stiffness and springiness, [turn] = the share of the angle limit it may turn, [smooth] = its Smooth skin (null = the
 * effect's). The bones inside the area take them over; an area without a bone of its own swings on its own, on the joint of
 * the bone that carries it.
 */
@Serializable
data class StiffPart(val id: String, val lines: List<AreaLine>, val amount: Float = 1f, val slot: Int = 0, val blend: Float = BLEND,
    val floppy: Float = 1f, val stiff: Float = 0f, val spring: Float = 0f, val turn: Float = 1f, val smooth: Float? = null,
    /** How strongly its outline holds together (0..1), so what bends it does not dent it. */
    val skin: Float = 0f,
    /** Grid physics: added to how firmly its points hold together. */
    val hold: Float = 0f,
    /** Grid physics: how loose and springy its inside is (0..1): not at its edge, more and more towards its middle. */
    val jiggle: Float = 0f,
) {
    /** It moves other than the rest does. */
    val moves: Boolean get() = floppy != 1f || stiff != 0f || spring != 0f || turn != 1f

    /** Some value of it is set: without, it is only an outline and changes nothing. (Its Blend alone does nothing.) */
    val works: Boolean get() = moves || amount > 0f || skin > 0f || hold != 0f || jiggle > 0f || smooth != null

    /** As it is, but moving like the rest again. */
    fun still(): StiffPart = copy(floppy = 1f, stiff = 0f, spring = 0f, turn = 1f, hold = 0f, jiggle = 0f)

    /** Most of the bone from [a] to [b] lies in it. */
    fun holds(a: Joint, b: Joint): Boolean = (0..8).count { i -> holds(a.x + (b.x - a.x) * i / 8f, a.y + (b.y - a.y) * i / 8f) } >= 5

    /** ([x], [y]) lies in it. */
    fun holds(x: Float, y: Float): Boolean = holds(lines.map { it.points to it.add }, x, y)

    /** Its outline (ARGB): far from the ones before it on the color wheel. */
    val color: Int get() = android.graphics.Color.HSVToColor(floatArrayOf((50f + slot * 137.5f) % 360f, if (slot % 2 == 0) 0.85f else 0.55f, 1f))

    companion object {
        const val BLEND = 0.3f

        /** What a new one starts from: nothing set yet. */
        val NEW = StiffPart("", emptyList(), amount = 0f, blend = 0f)

        fun holds(lines: List<Pair<List<Pair<Float, Float>>, Boolean>>, x: Float, y: Float): Boolean {
            var got = false
            for ((line, add) in lines) if (got != add && inside(line, x, y)) got = add
            return got
        }

        /** ([x], [y]) lies inside the closed line [loop]. */
        fun inside(loop: List<Pair<Float, Float>>, x: Float, y: Float): Boolean {
            var got = false
            var j = loop.size - 1
            for (i in loop.indices) {
                val (ax, ay) = loop[i]; val (bx, by) = loop[j]
                if ((ay > y) != (by > y) && x < (bx - ax) * (y - ay) / (by - ay) + ax) got = !got
                j = i
            }
            return got
        }
    }
}

/**
 * A cut drawn into the picture (x, y, x, y… in local frame units, like the joints): it acts like a transparent gap where the
 * picture has none. Bones reach only around its ends, and its two sides come apart. Its last point as its first = a closed one.
 */
@Serializable
data class CutLine(val id: String, val line: List<Float>) {
    val points: List<Pair<Float, Float>> get() = line.chunked(2).filter { it.size == 2 }.map { it[0] to it[1] }
}

/** Joints and bones that make an element floppy (Bones). */
@Serializable
data class BoneSystem(
    val joints: List<Joint> = emptyList(),
    val bones: List<Bone> = emptyList(),
    /** Painted weights (kept while switched off, see [weightsOn]). */
    val weights: WeightMap? = null,
    /** The picture follows the painted [weights] instead of the automatic blend by distance. */
    val weightsOn: Boolean = false,
    /** The bones' keyframes (Bone Editor › Animate). */
    val anim: BoneAnim = BoneAnim(),
    /** Parts of the picture marked stiff with the lasso. */
    val parts: List<StiffPart> = emptyList(),
    /** Cuts drawn into the picture. */
    val cuts: List<CutLine> = emptyList(),
) {
    /** The [parts] that do something. */
    val working: List<StiffPart> by lazy { parts.filter { it.works } }

    fun joint(id: String?) = joints.firstOrNull { it.id == id }
    /** What is painted on when [id] is picked: itself or the body (""), else (none, or a weightless bone) the first that carries something. */
    fun carrier(id: String?): String? = id?.takeIf { it.isEmpty() || bone(it)?.weightless == false } ?: bones.firstOrNull { !it.weightless }?.id

    fun bone(id: String?) = bones.firstOrNull { it.id == id }

    /** How many joints away from the bones [ids] each other bone is that hangs together with them (1 = joined to one of them). */
    fun stepsFrom(ids: Set<String>): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        var at = bones.filter { it.id in ids }
        var step = 0
        while (at.isNotEmpty()) {
            step++
            val joints = at.flatMap { listOf(it.a, it.b) }.toSet()
            at = bones.filter { it.id !in ids && it.id !in out && (it.a in joints || it.b in joints) }
            at.forEach { out[it.id] = step }
        }
        return out
    }

    /** The bones from the ones [ids] to [to], [to] too (the shortest way over the joints); empty when they do not hang together. */
    fun chainTo(ids: Set<String>, to: String): Set<String> {
        val steps = stepsFrom(ids)
        var at = bone(to)?.takeIf { it.id in steps } ?: return emptySet()
        val out = linkedSetOf(at.id)
        while (steps.getValue(at.id) > 1) {
            val b = at
            at = bones.first { steps[it.id] == steps.getValue(b.id) - 1 && (it.a == b.a || it.a == b.b || it.b == b.a || it.b == b.b) }
            out += at.id
        }
        return out
    }

    /** The painted weights when they are in use. */
    val painted: WeightMap? get() = weights?.takeIf { weightsOn }

    /** The bones by how they hang together, worked out once. */
    val strands: BoneStrands by lazy { BoneStrands(this) }

    /** Display name of [b]: its own, else "Bone n" in its strand, "Bone Bn" with the strand's letter when there are several. */
    fun nameOf(b: Bone): String = b.name.ifBlank { "Bone " + (strands.marks[b.id] ?: "${bones.size + 1}") }

    /** The bone area [part] belongs to: the one that lies in it most, else the nearest to its middle. */
    fun boneOf(part: StiffPart): Bone? {
        fun ends(b: Bone) = joint(b.a)?.let { a -> joint(b.b)?.let { a to it } }
        fun along(b: Bone) = ends(b)?.let { (a, c) -> (0..8).map { a.x + (c.x - a.x) * it / 8f to a.y + (c.y - a.y) * it / 8f } }.orEmpty()
        val inside = bones.associateWith { b -> along(b).count { part.holds(it.first, it.second) } }
        bones.maxByOrNull { inside.getValue(it) }?.takeIf { inside.getValue(it) > 0 }?.let { return it }
        val line = part.lines.firstOrNull()?.points.orEmpty().ifEmpty { return null }
        val x = line.sumOf { it.first.toDouble() } / line.size; val y = line.sumOf { it.second.toDouble() } / line.size
        return bones.minByOrNull { b -> along(b).minOfOrNull { kotlin.math.hypot(it.first - x, it.second - y) } ?: Double.MAX_VALUE }
    }

    /** The color of bone [id] (weights, list, preview); the body is gray. */
    fun colorOf(id: String): Int = if (id.isEmpty()) BODY_COLOR else boneColor(bones.indexOfFirst { it.id == id }.coerceAtLeast(0))

    /** The joint everything connected with [joint] hangs on: the first of them in the list (as [tree] starts there). */
    fun rootOf(joint: String?): String? {
        if (joint == null || joints.none { it.id == joint }) return null
        val group = hashSetOf(joint)
        do { val n = group.size; for (b in bones) if (b.a in group || b.b in group) { group += b.a; group += b.b } } while (group.size > n)
        return joints.first { it.id in group }.id
    }

    /**
     * The bones as trees, parents first: each connected group starts at its first joint (in list
     * order); a bone that would close a loop is left out.
     */
    fun tree(): List<TreeBone> {
        val out = ArrayList<TreeBone>()
        val seen = HashSet<String>()
        val used = HashSet<String>()
        for (root in joints) {
            if (!seen.add(root.id)) continue
            // breadth first: (joint, index of the bone that reached it)
            val queue = ArrayDeque(listOf(root.id to -1))
            while (queue.isNotEmpty()) {
                val (j, via) = queue.removeFirst()
                for (b in bones) {
                    if (b.id in used || (b.a != j && b.b != j)) continue
                    val other = if (b.a == j) b.b else b.a
                    if (other in seen) continue
                    val from = joint(j) ?: continue
                    val to = joint(other) ?: continue
                    used += b.id; seen += other
                    out += TreeBone(b, from, to, via)
                    queue.addLast(other to out.lastIndex)
                }
            }
        }
        return out
    }

    /** Ids of the source bones: those hanging on the body (a tree's root joint, see [tree]). */
    fun sourceBones(): Set<String> = tree().filter { it.parent < 0 }.map { it.bone.id }.toSet()

    /**
     * Bone [id] made a source bone (it hangs on the body, the rest of its tree hangs on it): one of
     * its ends becomes its tree's root joint (first in [joints], see [tree]), the end where fewer
     * other bones meet (there it is the only source: a chain's last bone keeps the others hanging
     * on it); when it already is one, its other end (flipped). Bones, their colors and weights
     * stay as they are.
     */
    fun withSourceBone(id: String): BoneSystem {
        val tb = tree().firstOrNull { it.bone.id == id } ?: return this
        fun meet(j: String) = bones.count { it.a == j || it.b == j }
        val root = when {
            tb.parent < 0 -> tb.to
            meet(tb.to.id) < meet(tb.from.id) -> tb.to
            else -> tb.from
        }
        return copy(joints = listOf(root) + joints.filter { it.id != root.id })
    }

    /** Without joint [id] and its bones (and the keyframes of those bones). */
    fun withoutJoint(id: String): BoneSystem {
        val gone = bones.filter { it.a == id || it.b == id }.map { it.id }.toSet()
        return copy(joints = joints.filter { it.id != id }, bones = bones.filter { it.id !in gone }, anim = anim.without(gone))
    }

    companion object {
        /** The body (painted weights that do not move). */
        const val BODY_COLOR = 0xFFB0B0B8.toInt()

        /** Colors that mix well with each other (weights blend them), then hues around the circle. */
        private val PALETTE = intArrayOf(
            0xFFEF5350.toInt(), 0xFF42A5F5.toInt(), 0xFF66BB6A.toInt(), 0xFFFFCA28.toInt(), 0xFFAB47BC.toInt(), 0xFF26C6DA.toInt(),
            0xFFFF7043.toInt(), 0xFF9CCC65.toInt(), 0xFF5C6BC0.toInt(), 0xFFEC407A.toInt(), 0xFF26A69A.toInt(), 0xFFFFA726.toInt(),
        )

        /** The color of the [index]th bone. */
        fun boneColor(index: Int): Int {
            if (index < PALETTE.size) return PALETTE[index]
            val h = (index * 137.508f) % 360f
            return android.graphics.Color.HSVToColor(floatArrayOf(h, 0.62f, 0.95f))
        }
    }
}

/**
 * How the movement is blended on one side of a keyframe. [BEZIER]: a smooth curve (eases in / out
 * through the key); [LINEAR]: a straight line to / from the neighbor; [CONSTANT]: no blending, the
 * value jumps (a segment whose left key is constant holds that key's value until the next key; one
 * whose right key is constant jumps to that key's value at once).
 */
@Serializable
enum class KeyEase(val label: String) { BEZIER("Bezier"), LINEAR("Linear"), CONSTANT("Constant") }

/**
 * A keyframe of one bone: at loop time [time] (0..1) the bone is turned by [angle] (degrees, on top
 * of its rest pose and its parent's turn) and stretched by [stretch] (share of its length, as
 * [Bone.stretch] / [Bone.squish] allow). [left] / [right] = the blending of the movement before /
 * after this key.
 */
@Serializable
data class BoneKey(
    val id: String = Ids.new("bk"),
    val time: Float = 0f,
    val angle: Float = 0f,
    val stretch: Float = 0f,
    val left: KeyEase = KeyEase.BEZIER,
    val right: KeyEase = KeyEase.BEZIER,
)

/** The keyframes of one bone, in no particular order. */
@Serializable
data class BoneTrack(val boneId: String, val keys: List<BoneKey> = emptyList())

/**
 * The bone animation of a bone system: a [BoneTrack] per animated bone. With [loop] (on by default) the
 * last key blends into the first one round the end of the loop (so the loop is seamless);
 * without it the bone holds its first / last key before / after them. [on] off = the keys are
 * kept but not played. Bones without keys keep their rest pose (plus what the physics does).
 */
@Serializable
data class BoneAnim(
    val tracks: List<BoneTrack> = emptyList(),
    val loop: Boolean = true,
    val on: Boolean = true,
    /** The physics (Bend / Jiggle) also reacts to the animated pose: the keyed pose counts as the rest pose, and the motion swings the bones around it. Off: the physics works on the rest pose and the keys are added on top. */
    val physics: Boolean = false,
) {
    /** Something to play. */
    val active: Boolean get() = on && tracks.any { it.keys.isNotEmpty() }

    fun track(boneId: String?): BoneTrack? = tracks.firstOrNull { it.boneId == boneId }

    /** The key of [boneId] at [time] (within half a [tol]); null = none. */
    fun keyAt(boneId: String?, time: Float, tol: Float = 1e-4f): BoneKey? =
        track(boneId)?.keys?.firstOrNull { kotlin.math.abs(it.time - time) <= tol }

    /**
     * [boneId]'s turn over the loop as [n] + 1 samples scaled to 0..1 (a flat curve = 0.5), for
     * drawing; also the lowest and highest turn (degrees) as the second and third value of the pair.
     */
    fun curve(boneId: String, n: Int = 96): Pair<FloatArray, ClosedFloatingPointRange<Float>>? {
        val keys = track(boneId)?.keys?.takeIf { it.isNotEmpty() } ?: return null
        val v = FloatArray(n + 1) { channel(keys, it / n.toFloat(), loop) { k -> k.angle } }
        val lo = v.min(); val hi = v.max()
        val span = (hi - lo).takeIf { it > 1e-3f }
        for (i in v.indices) v[i] = if (span == null) 0.5f else (v[i] - lo) / span
        return v to lo..hi
    }

    /** The tracks of the bones not in [ids]. */
    fun without(ids: Set<String>) = copy(tracks = tracks.filter { it.boneId !in ids })

    /** [boneId]'s keys changed by [f] (a track is added for the first key and dropped when none are left). */
    fun edit(boneId: String, f: (List<BoneKey>) -> List<BoneKey>): BoneAnim {
        val old = track(boneId)
        val keys = f(old?.keys.orEmpty()).sortedBy { it.time }
        return copy(
            tracks = when {
                keys.isEmpty() -> tracks.filter { it.boneId != boneId }
                old == null -> tracks + BoneTrack(boneId, keys)
                else -> tracks.map { if (it.boneId == boneId) it.copy(keys = keys) else it }
            },
        )
    }

    /**
     * [boneId] set to ([angle], [stretch]) at [time]: the key there is changed, else a new one is
     * made, its blending taken from the neighbor before it (or the defaults). The first key of a
     * bone brings a rest pose key at 0 with it.
     */
    fun withKey(boneId: String, time: Float, angle: Float, stretch: Float): BoneAnim = edit(boneId) { keys ->
        val t = time.coerceIn(0f, MAX_TIME)
        val at = keys.firstOrNull { kotlin.math.abs(it.time - t) <= 1e-4f }
        if (at != null) keys.map { if (it === at) it.copy(angle = angle, stretch = stretch) else it }
        else {
            val near = keys.lastOrNull { it.time < t } ?: keys.firstOrNull()
            val key = BoneKey(time = t, angle = angle, stretch = stretch, left = near?.left ?: KeyEase.BEZIER, right = near?.right ?: KeyEase.BEZIER)
            // the first key of a bone: it starts from its rest pose (a key at 0), else it would hold this pose all loop long
            if (keys.isEmpty() && t > 1e-4f) listOf(BoneKey(time = 0f), key) else keys + key
        }
    }

    /** The turn (degrees) of each bone of [tree] at loop time [t]; 0 for a bone without keys. */
    fun angles(tree: List<TreeBone>, t: Float): FloatArray = FloatArray(tree.size) { i ->
        track(tree[i].bone.id)?.let { channel(it.keys, t, loop) { k -> k.angle } } ?: 0f
    }

    /** The stretch of each bone of [tree] at loop time [t]. */
    fun stretches(tree: List<TreeBone>, t: Float): FloatArray = FloatArray(tree.size) { i ->
        track(tree[i].bone.id)?.let { channel(it.keys, t, loop) { k -> k.stretch } } ?: 0f
    }

    companion object {
        /** The last time a key can have (a key at 1 would be the one at 0 of the next round). */
        const val MAX_TIME = 0.9999f

        /**
         * One value of a track at loop time [t]: between two keys a cubic through both (Hermite),
         * whose slope at each key is that of a smooth curve through its neighbors ([KeyEase.BEZIER])
         * or of the straight line to the other key ([KeyEase.LINEAR]); [KeyEase.CONSTANT] holds
         * the value. [loop]: round the end of the loop the last key runs into the first one.
         */
        fun channel(keys: List<BoneKey>, t: Float, loop: Boolean, pick: (BoneKey) -> Float): Float {
            if (keys.isEmpty()) return 0f
            val ks = if (keys.size > 1) keys.sortedBy { it.time } else keys
            if (ks.size == 1) return pick(ks[0])
            val n = ks.size
            val u = if (loop) t - kotlin.math.floor(t) else t
            if (!loop) {
                if (u <= ks[0].time) return pick(ks[0])
                if (u >= ks[n - 1].time) return pick(ks[n - 1])
            }
            // the keys as a line of points (time, value), the loop as three copies of the keys in a row
            val copies = if (loop) 3 else 1
            val tm = FloatArray(n * copies) { ks[it % n].time + (it / n - (if (loop) 1 else 0)) }
            val vl = FloatArray(n * copies) { pick(ks[it % n]) }
            var i = -1
            for (k in 0 until n) if (ks[k].time <= u) i = k
            var tq = u
            if (i < 0) { i = n - 1; tq = u + 1f }
            val m = if (loop) n + i else i
            val a = ks[i]; val b = ks[(i + 1) % n]
            val h = (tm[m + 1] - tm[m]).takeIf { it > 1e-6f } ?: return vl[m + 1]
            val ya = vl[m]; val yb = vl[m + 1]
            if (a.right == KeyEase.CONSTANT) return ya
            if (b.left == KeyEase.CONSTANT) return yb
            val s = ((tq - tm[m]) / h).coerceIn(0f, 1f)
            fun slope(j: Int) = if (j - 1 < 0 || j + 1 >= tm.size) 0f else {
                val dt = tm[j + 1] - tm[j - 1]
                if (dt > 1e-6f) (vl[j + 1] - vl[j - 1]) / dt else 0f
            }
            val chord = (yb - ya) / h
            val ma = if (a.right == KeyEase.LINEAR) chord else slope(m)
            val mb = if (b.left == KeyEase.LINEAR) chord else slope(m + 1)
            val s2 = s * s; val s3 = s2 * s
            return (2 * s3 - 3 * s2 + 1) * ya + (s3 - 2 * s2 + s) * h * ma + (-2 * s3 + 3 * s2) * yb + (s3 - s2) * h * mb
        }
    }
}
