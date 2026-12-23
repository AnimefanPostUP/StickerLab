package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc

/**
 * What every render thread (the editor's look-ahead workers, an export's) would otherwise work out
 * for itself about the same document: the bones' solved floppiness (the scene evaluated and a
 * simulation run over the whole loop) and the elements' layer keys.
 */
internal object SharedWork {
    /** Debug switch for A/B runs. */
    @Volatile var on = true

    private class Slot { var made: JiggleSol? = null }

    private var solDoc: AnimDoc? = null
    private var solSrc: StickerSource? = null
    private var solGen = 0
    private val sols = HashMap<String, Slot>()

    /** The solution [key] of [doc] drawn at [size] with [src]'s pictures; the first thread to ask runs [solve], the others wait for it. */
    fun solution(doc: AnimDoc, src: StickerSource, size: Int, key: String, solve: () -> JiggleSol): JiggleSol {
        if (!on) return solve()
        val slot = synchronized(sols) {
            // the pictures were loaded again: their sizes may differ
            val gen = (src as? StickerCache)?.generation ?: 0
            if (solDoc !== doc || solSrc !== src || solGen != gen) { sols.clear(); solDoc = doc; solSrc = src; solGen = gen }
            sols.getOrPut("$size/$key") { Slot() }
        }
        return synchronized(slot) { slot.made ?: solve().also { slot.made = it } }
    }

    /** The last documents' keys, oldest first (compared by object). */
    private val recent = ArrayDeque<Pair<AnimDoc, ElementKeys>>()
    private const val KEEP = 16

    fun keys(doc: AnimDoc): ElementKeys {
        if (!on) return ElementKeys(doc)
        synchronized(recent) { recent.lastOrNull { it.first === doc }?.let { return it.second } }
        val made = ElementKeys(doc)
        synchronized(recent) {
            recent.lastOrNull { it.first === doc }?.let { return it.second }
            if (recent.size >= KEEP) recent.removeFirst()
            recent.addLast(doc to made)
        }
        return made
    }
}
