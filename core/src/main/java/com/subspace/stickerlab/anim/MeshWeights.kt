package com.subspace.stickerlab.anim

/**
 * The points of a Bones mesh and how much each bone carries them, kept between frames: they only
 * change when the element moves, its bone system is edited or the blend is set anew, not when bones turn.
 */
object MeshWeights {
    /** Debug switch for A/B runs. */
    @Volatile var on = true

    private const val KEEP = 24
    private val kept = object : LinkedHashMap<Any, Any>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Any, Any>?) = size > KEEP
    }

    /** What [make] gives for [pose]'s bone system, the blend [smooth] and the mesh's place [at] (read only). */
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> of(pose: BonePose, smooth: Float, at: FloatArray, make: () -> T): T {
        val skin = pose.skin?.let { it.key ?: return make() }
        if (!on) return make()
        val key = listOf(pose.tree, pose.s, smooth, skin, at.asList())
        synchronized(kept) { kept[key] }?.let { return it as T }
        return make().also { synchronized(kept) { kept[key] = it } }
    }
}
