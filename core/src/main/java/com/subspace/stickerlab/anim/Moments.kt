package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Masks
import java.util.concurrent.FutureTask

/**
 * Small pictures ([N] pixels) of part of the scene at [COUNT] moments of the loop, each drawn when it is first
 * asked for and kept: what the effects that light up changing pixels compare. [key] = what is in them.
 */
class Moments(private val key: String, private val draw: (t: Float) -> Bitmap) {
    /** The picture of moment [k] (any number: the loop goes on), straight ARGB. */
    fun at(k: Int): IntArray {
        val i = Math.floorMod(k, COUNT)
        var mine = false
        val id = "$key|$i"
        val task = synchronized(kept) {
            kept.getOrPut(id) { mine = true; FutureTask { draw(i / COUNT.toFloat()).let { b -> IntArray(N * N).also { b.getPixels(it, 0, N, 0, 0, N, N) } } } }.also {
                if (kept.size > MOST) kept.remove(kept.keys.first())
            }
        }
        if (mine) task.run()
        return try { task.get() } catch (e: java.util.concurrent.ExecutionException) { synchronized(kept) { kept.remove(id) }; throw e }
    }

    companion object {
        const val N = 128
        const val COUNT = 48
        /** Pictures kept (64 KB each). */
        private const val MOST = 144

        /** The setting of what is watched: the element itself, what is drawn below it, both. */
        const val OF = "of"
        const val OWN = 0; const val BELOW = 1; const val BOTH = 2
        /** Only [Effect.cutElement], wherever it is drawn. */
        const val CHOSEN = 3

        private val kept = LinkedHashMap<String, FutureTask<IntArray>>(16, 0.75f, true)

        fun watches(m: Effect) = m.type == EffectType.CHANGE_GLOW || m.type == EffectType.CHANGE_GLOW_BG
        /** One of [mods] looks at more than its own element. */
        fun watchesScene(mods: List<Effect>) = mods.any { it.on && watches(it) && it.i(OF) != OWN }

        /** The part of [doc] that an effect of [reader] watches, without the effects that watch (they would watch each other); null = nothing. */
        fun part(doc: AnimDoc, reader: String, of: Int, chosen: String? = null): AnimDoc? {
            val below = if (of == OWN || of == CHOSEN && chosen == null) emptyList() else Masks.layers(doc, if (of == CHOSEN) Masks.PICKED + chosen else Masks.BELOW, reader).orEmpty().map { it.id }
            val ids = (if (of == BELOW || of == CHOSEN) below else below + reader).toSet()
            if (ids.isEmpty() || doc.livePose != null) return null
            return doc.copy(solo = ids, elements = doc.elements.map { e -> if (e.mods.any(::watches)) e.copy(mods = e.mods.filterNot(::watches)) else e })
        }

        /** What the pictures of [part] show, as text; [pictures] = the state of the elements' images. */
        fun keyOf(part: AnimDoc, pictures: String): String {
            val keys = ElementKeys(part)
            return ElementKeys.hash(buildString {
                append(pictures).append('|').append(part.drivers).append(part.links).append(part.wholes)
                // (what they refer to is in their keys; in the order they are drawn)
                for (e in part.drawOrder()) if (e.id in part.solo.orEmpty()) append('|').append(keys.key(e.id)).append(part.opacityOf(e)).append(e.blend).append(part.shown(e))
            })
        }
    }
}
