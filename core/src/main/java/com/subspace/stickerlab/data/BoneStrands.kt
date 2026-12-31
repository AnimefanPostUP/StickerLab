package com.subspace.stickerlab.data

import kotlin.math.hypot

/** A run of bones one behind the other: from where it starts to a tip; [from] = the bone it branches off (null: it starts on the body). */
class Strand(val bones: List<String>, val from: String?)

/**
 * The bones by how they hang together. Where several go on from a joint, the straightest one carries the strand on and each
 * other one starts a strand of its own, listed after the one it branches off.
 */
class BoneStrands(system: BoneSystem) {
    private val tree = system.tree()
    private val at = tree.withIndex().associate { (i, t) -> t.bone.id to i }
    private val next: Map<Int, List<Int>> = tree.indices.filter { tree[it].parent >= 0 }.groupBy { tree[it].parent }

    /** All bones, each in one strand. */
    val all: List<Strand> = buildList {
        fun strand(first: Int, from: String?) {
            val run = ArrayList<Int>(); val off = ArrayList<Pair<Int, String>>()
            var b: Int? = first
            while (b != null) {
                run += b
                val on = straightest(b); val id = tree[b].bone.id
                next[b].orEmpty().filter { it != on }.forEach { off += it to id }
                b = on
            }
            add(Strand(run.map { tree[it].bone.id }, from))
            off.forEach { (i, id) -> strand(i, id) }
        }
        tree.indices.filter { tree[it].parent < 0 }.forEach { strand(it, null) }
        // (one that closes a ring hangs on none)
        system.bones.filter { it.id !in at }.forEach { add(Strand(listOf(it.id), null)) }
    }

    /** Every bone's place in the list: strand after strand. */
    val order: Map<String, Int> = all.flatMap { it.bones }.withIndex().associate { (i, id) -> id to i }

    /** What each bone is called without a name of its own: its number in its strand, with the strand's letter once there are several. */
    val marks: Map<String, String> = all.flatMapIndexed { s, st -> st.bones.mapIndexed { i, id -> id to (if (all.size > 1) letters(s) else "") + (i + 1) } }.toMap()

    /** Of the bones that go on from [b], the one that turns least. */
    private fun straightest(b: Int): Int? = next[b]?.maxByOrNull { c ->
        val u = tree[b]; val v = tree[c]
        val ux = u.to.x - u.from.x; val uy = u.to.y - u.from.y; val vx = v.to.x - v.from.x; val vy = v.to.y - v.from.y
        (ux * vx + uy * vy) / (hypot(ux, uy) * hypot(vx, vy)).coerceAtLeast(1e-9f)
    }

    /**
     * The bones that follow [id] to the end of its strand, the straightest way ([back]: toward the body instead). [toBranch]: no
     * further than the bone at which others branch off.
     */
    fun along(id: String, back: Boolean, toBranch: Boolean): List<String> {
        val out = ArrayList<String>()
        var b = at[id] ?: return out
        // (going back from a bone that branches: it is the first, not the one to stop at)
        while (true) {
            if (!back && toBranch && next[b].orEmpty().size > 1) break
            b = (if (back) tree[b].parent.takeIf { it >= 0 } else straightest(b)) ?: break
            out += tree[b].bone.id
            if (back && toBranch && next[b].orEmpty().size > 1) break
        }
        return out
    }

    companion object {
        /** A, B … Z, AA, AB … */
        fun letters(n: Int): String = (if (n >= 26) letters(n / 26 - 1) else "") + ('A' + n % 26)
    }
}

/**
 * [ids] called [name] and a number, in the order of the strands. [keep]: the number each has now, with its strand's letter where
 * numbers would come twice; else (or when they still would) counted from 1. A # in [name] is where the number goes. An empty
 * [name] gives them their automatic names back.
 */
fun BoneSystem.batchNames(ids: Set<String>, name: String, keep: Boolean): Map<String, String> {
    val list = bones.filter { it.id in ids }.sortedBy { strands.order[it.id] ?: Int.MAX_VALUE }
    val to = name.trim()
    if (to.isEmpty()) return list.associate { it.id to "" }
    val now = list.map { Regex("([A-Z]*)(\\d+)$").find(nameOf(it)) }
    val numbers = now.map { it?.groupValues?.get(2) }; val whole = now.map { it?.value }
    fun good(l: List<String?>) = l.none { it == null } && l.distinct().size == l.size
    val marks = when { keep && good(numbers) -> numbers; keep && good(whole) -> whole; else -> list.indices.map { "${it + 1}" } }
    return list.indices.associate { i -> list[i].id to if ('#' in to) to.replaceFirst("#", marks[i]!!) else "$to ${marks[i]}" }
}
