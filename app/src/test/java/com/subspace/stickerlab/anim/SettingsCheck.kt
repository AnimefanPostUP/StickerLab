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
 * that color green. Each must change the picture at some moment, and the loop must still close.
 */
object SettingsCheck {
    private const val N = 12
    private const val SIZE = 112

    fun run(table: String) {
        val bad = ArrayList<String>()
        for (line in table.trimIndent().lines().map { it.trim() }.filter { it.isNotEmpty() }) {
            val name = line.substringBefore(' ')
            val type = ModType.entries.find { it.name == name } ?: run { bad += "no effect $name"; null } ?: continue
            val rest = line.substringAfter(' ', "")
            val (before, tried) = if ('|' in rest) rest.substringBefore('|') to rest.substringAfter('|') else "" to rest
            val base = words(before).fold(VisualMod.create(type)) { m, w -> with(m, w, bad) }
            val plain = (0 until N).map { px(base, it) }
            // Random jerks jump anywhere, the loop's end included: only a jump the setting brings is its fault.
            val closed by lazy { LoopSeam.closes(base) }
            for (w in words(tried)) {
                val m = with(base, w, bad)
                if ((0 until N).none { !px(m, it).contentEquals(plain[it]) }) bad += "$name $w changes nothing"
                else if (!LoopSeam.closes(m) && closed) bad += "$name $w: the loop jumps"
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

    private fun px(m: VisualMod, frame: Int): IntArray {
        val d = AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = N), elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.55f), mods = listOf(m)),
        ))
        val b = FrameRenderer(SIZE, allowGpu = false).render(StickerSource { null }, d, frame, N)
        return IntArray(SIZE * SIZE).also { b.getPixels(it, 0, SIZE, 0, 0, SIZE, SIZE) }
    }
}
