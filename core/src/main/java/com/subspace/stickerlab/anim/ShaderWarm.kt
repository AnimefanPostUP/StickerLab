package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Effect
import java.util.concurrent.ConcurrentHashMap

/**
 * Effects drawn once, small and unseen, before they are needed: the graphics chip's driver compiles a shader when it
 * is first drawn, which holds up the first frame an effect is in. The compiled shader does not depend on the
 * frame's size, and the whole app shares it. One thread at a time per [ShaderWarm].
 */
class ShaderWarm {
    private val renderer by lazy { FrameRenderer(FrameRenderer.MIN_GPU) }

    /** Draws a frame of [doc], which shows [fx], unless an effect with the same settings was drawn before; true = drawn. */
    fun draw(src: ImageSource, doc: AnimDoc, fx: Effect): Boolean {
        if (!GpuFx.available || Buffers.used(doc) || !done.add(key(fx))) return false
        val n = doc.output.frames.coerceAtLeast(1)
        return runCatching { renderer.render(src, doc, n / 3, n) }.isSuccess
    }

    companion object {
        /** What was drawn since the app started. */
        private val done: MutableSet<String> = ConcurrentHashMap.newKeySet()
        // (settings can choose between shaders)
        private fun key(fx: Effect) = "${fx.type.name}/${fx.params.hashCode()}/${fx.graph?.hashCode()}"

        fun isDone(fx: Effect) = key(fx) in done
        /** For tests. */
        fun forget() = done.clear()
    }
}
