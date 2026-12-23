package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader

/**
 * AGSL shaders made once per source and thread, used again in later frames: `RuntimeShader(src)`
 * parses and compiles the source every time (up to several ms for the long ones), which every
 * effect paid on every frame.
 *
 * Safe to use again because Android takes a snapshot of a shader (uniforms and input shaders)
 * whenever it is used: by a Paint at each draw call, by [android.graphics.RenderEffect] and by
 * other shaders' inputs when they are set. A frame's recorded display list never sees later
 * changes. Within one frame an instance is handed out only once ([get]), so a shader drawn later
 * in the same frame still has its own uniforms; at the end of the frame ([frame]) all of them can
 * be handed out again. Outside a frame every call makes a new shader (as before).
 *
 * Callers set every uniform and input their shader has ([GpuPorts.make] and the others do so).
 */
object ShaderPool {
    private class State {
        var depth = 0
        /** Free shaders by source, least recently used first. */
        val free = object : LinkedHashMap<String, ArrayList<RuntimeShader>>(64, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ArrayList<RuntimeShader>>?) = size > MAX_SOURCES
        }
        /** Handed out in the frame being recorded. */
        val used = ArrayList<Pair<String, RuntimeShader>>()
    }

    /** Sources kept per thread (each with the instances one frame needed). */
    private const val MAX_SOURCES = 160

    private val state = ThreadLocal.withInitial { State() }

    /** Off: every call makes a new shader (to compare). */
    @Volatile var enabled = true

    /** Runs [block] as one frame: shaders handed out in it are free again after it (outermost frame only). */
    fun <T> frame(block: () -> T): T {
        val s = state.get()!!
        s.depth++
        try {
            return block()
        } finally {
            if (--s.depth == 0) {
                for ((src, sh) in s.used) s.free.getOrPut(src) { ArrayList(2) }.add(sh)
                s.used.clear()
            }
        }
    }

    /** A shader of [src]: one not used yet in this frame, else a new one. */
    fun get(src: String, make: (String) -> RuntimeShader = ::RuntimeShader): RuntimeShader {
        val s = state.get()!!
        if (s.depth == 0 || !enabled) return make(src)
        val sh = s.free[src]?.removeLastOrNull() ?: make(src)
        s.used += src to sh
        return sh
    }

    /** Lets go of the free shaders of this thread. */
    fun clear() { state.get()!!.free.clear() }
}
