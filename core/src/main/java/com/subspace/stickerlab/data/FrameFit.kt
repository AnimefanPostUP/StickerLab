package com.subspace.stickerlab.data

import com.subspace.stickerlab.anim.AnimSheets
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The frame count fitted to what moves in steps: a sheet of 8 pictures in a loop of 30 frames shows some of them for 3
 * and some for 4 frames; in 32 each has 4. The count that was set stays ([OutputSettings.ownFrames]) and so does the
 * loop's length; only [OutputSettings.fitAdd] is worked out again after every change.
 */
object FrameFit {
    /** How many steps per loop each spritesheet of [doc] takes (one with its own rate that does not come out even: none). */
    fun needs(doc: AnimDoc): List<Int> {
        val seconds = doc.output.unfitted().seconds
        fun steps(s: SpriteSheet): Int? {
            val n = s.count
            if (!s.active || n < 2) return null
            val around = if (s.pingPong && n > 2) 2 * n - 2 else n
            val all = if (s.fps > 0f) seconds * s.fps else (s.plays.coerceAtLeast(1) * around).toFloat()
            return all.roundToInt().takeIf { it > 1 && abs(all - it) < 0.02f }
        }
        val sprites = HashSet<String>()
        val out = LinkedHashSet<Int>()
        // (particles on the loop's time, not those that go by each one's life)
        for (e in doc.elements) if (e.visible && e.kind == ElementKind.PARTICLES && e.particle("sheetMode").roundToInt() !in 1..2) {
            if (e.particle("anim").roundToInt() > 0 || e.particleLayers.any { it.on && it.anim > 0 }) steps(AnimSheets.SHEET.copy(plays = seconds.roundToInt().coerceAtLeast(1)))?.let { out += it }
            else e.particleSprite?.let { sprites += it }
        }
        for (e in doc.elements) if (e.visible || e.id in sprites) steps(e.sheet)?.let { out += it }
        return out.toList()
    }

    /**
     * What to add to [own] frames: the nearest count within [least]..[most] that is a multiple of [step] and gives every
     * picture of the sheets the same time (or shows every second, third… of them); when not all can, as many as can.
     */
    fun add(own: Int, needs: List<Int>, step: Int, least: Int, most: Int): Int {
        if (needs.isEmpty() && step <= 1) return 0
        var best = own; var bestEven = -1
        for (d in 0..most) for (n in if (d == 0) intArrayOf(own) else intArrayOf(own + d, own - d)) {
            if (n < least || n > most || (step > 1 && n % step != 0)) continue
            val even = needs.count { n % it == 0 || (it % n == 0) }
            if (even > bestEven) { best = n; bestEven = even }
        }
        return best - own
    }

    /** [doc] with its frame count fitted (the same object when nothing changes). */
    fun apply(doc: AnimDoc): AnimDoc {
        val o = doc.output
        val own = o.ownFrames
        val needs = if (o.fitSheets) needs(doc) else emptyList()
        // never less than half or more than double, and a GIF frame needs its time
        val most = minOf(own * 2, o.maxFrames, if (o.fpsUnlocked) Int.MAX_VALUE else o.actualCs / OutputSettings.MIN_DELAY_CS)
        val add = add(own, needs, o.frameStep, maxOf(OutputSettings.MIN_FRAMES, (own + 1) / 2), maxOf(own, most))
        return if (add == o.fitAdd) doc else doc.copy(output = o.copy(frames = own + add, fitAdd = add))
    }
}
