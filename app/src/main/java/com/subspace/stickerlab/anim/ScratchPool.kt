package com.subspace.stickerlab.anim

/**
 * Full-frame working arrays for the CPU pixel effects, lent out and given back after each pass
 * instead of made anew for every effect of every frame (at 2048 px each one is 16 MB, and new ones
 * per effect filled the 512 MB Java heap). One pool for the whole app: every renderer, the
 * editor's ahead workers and the export's workers borrow from it, and it holds at most [KEEP]
 * bytes between passes, so idle renderers do not each sit on their own buffers.
 */
internal object ScratchPool {
    private const val KEEP = 96L shl 20

    private val ints = HashMap<Int, ArrayDeque<IntArray>>()
    private val floats = HashMap<Int, ArrayDeque<FloatArray>>()
    private var held = 0L

    /** An int array of [n] (contents undefined). */
    @Synchronized
    fun ints(n: Int): IntArray = ints[n]?.removeLastOrNull()?.also { held -= n * 4L } ?: IntArray(n)

    /** A float array of [n] (contents undefined). */
    @Synchronized
    fun floats(n: Int): FloatArray = floats[n]?.removeLastOrNull()?.also { held -= n * 4L } ?: FloatArray(n)

    /** Gives [a] back (kept for the next pass while the pool has room, else left to the GC). */
    @Synchronized
    fun give(a: IntArray) {
        if (!room(a.size * 4L)) return
        ints.getOrPut(a.size) { ArrayDeque() }.addLast(a)
        held += a.size * 4L
    }

    @Synchronized
    fun give(a: FloatArray) {
        if (!room(a.size * 4L)) return
        floats.getOrPut(a.size) { ArrayDeque() }.addLast(a)
        held += a.size * 4L
    }

    /** Room for [bytes] more; when full, the arrays of other sizes go first (the frame size changed). */
    private fun room(bytes: Long): Boolean {
        if (bytes > KEEP) return false
        if (held + bytes > KEEP) clear()
        return true
    }

    /** Lets go of everything kept (low memory, an export starting). */
    @Synchronized
    fun clear() {
        ints.clear(); floats.clear(); held = 0L
    }
}
