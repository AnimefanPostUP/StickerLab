package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue

/**
 * Checks settings of effects from a table, one line per effect:
 *
 *     TYPE base=1 other=0.5 | key=value key=value @color
 *
 * Each setting after the bar is tried on its own, on top of those before it (which are only needed
 * when a setting shows only together with others; without a bar everything is tried). `@color` turns
 * that color green, and `#0.9` before the bar sets the element's size (0.55 otherwise). Each must change the picture at some moment, and the loop must still close.
 */
object SettingsCheck {
    private const val N = 12
    private const val FINE = 40
    private const val SIZE = 112

    fun run(table: String) {
        val bad = ArrayList<String>()
        for (line in table.trimIndent().lines().map { it.trim() }.filter { it.isNotEmpty() }) {
            val name = line.substringBefore(' ')
            val type = ModType.entries.find { it.name == name } ?: run { bad += "no effect $name"; null } ?: continue
            val rest = line.substringAfter(' ', "")
            val (before, tried) = if ('|' in rest) rest.substringBefore('|') to rest.substringAfter('|') else "" to rest
            val size = words(before).find { it.startsWith("#") }?.drop(1)?.toFloat() ?: 0.55f
            val base = words(before).filter { !it.startsWith("#") }.fold(VisualMod.create(type)) { m, w -> with(m, w, bad) }
            val plain = (0 until N).map { px(base, it, size) }
            // Random jerks jump anywhere, the loop's end included: only a jump the setting brings is its fault.
            val closed by lazy { LoopSeam.closes(base, size - 0.05f) }
            for (w in words(tried)) {
                val m = with(base, w, bad)
                // what moves in steps can stand still in all 12 moments: 40 are looked at before it is called idle
                val shows = (0 until N).any { !px(m, it, size).contentEquals(plain[it]) } || (0 until FINE).any { !px(m, it, size, FINE).contentEquals(px(base, it, size, FINE)) }
                if (!shows) bad += "$name $w changes nothing"
                else if (!LoopSeam.closes(m, size - 0.05f) && closed) bad += "$name $w: the loop jumps"
            }
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    private fun words(s: String) = s.split(' ').filter { it.isNotEmpty() }

    private fun with(m: VisualMod, word: String, bad: MutableList<String>): VisualMod {
        if (word.startsWith("@")) {
            val key = word.drop(1)
            if (m.spec.color(key) == null) bad += "${m.type} has no color $key"
            return m.copy(colors = m.colors + (key to 0xFF12D36B.toInt()))
        }
        val key = word.substringBefore('='); val v = word.substringAfter('=').toFloat()
        val p = m.spec.param(key)
        if (p == null) bad += "${m.type} has no $key" else if (v < p.min || v > p.max) bad += "${m.type} $key=$v is out of range"
        return m.copy(params = m.params + (key to v))
    }

    private fun px(m: VisualMod, frame: Int, size: Float, frames: Int = N): IntArray {
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = frames), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = size), mods = listOf(m)),
        ))
        val b = FrameRenderer(SIZE, allowGpu = false).render(StickerSource { null }, d, frame, frames)
        return IntArray(SIZE * SIZE).also { b.getPixels(it, 0, SIZE, 0, 0, SIZE, SIZE) }
    }
}
