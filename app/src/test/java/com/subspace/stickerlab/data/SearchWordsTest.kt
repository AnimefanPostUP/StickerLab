package com.subspace.stickerlab.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The menus' search: words in any order, words that mean the same, descriptions after names. */
class SearchWordsTest {
    private fun rank(q: String, vararg names: String, about: String = "") = SearchWords(q).rank(names.toList(), about)

    @Test fun words() {
        assertEquals(SearchWords.BY_OWN, rank("rain neon", "Neon rain"))
        assertEquals("a part of a word, as before", SearchWords.BY_OWN, rank("eon", "Neon rain"))
        assertEquals("one word by its category", SearchWords.BY_NAME, rank("snow weather", "Snow", "Weather"))
        assertEquals(SearchWords.NONE, rank("neon snow", "Neon rain"))
        assertEquals(SearchWords.NONE, rank("  ", "Neon rain"))
    }

    @Test fun meanings() {
        assertEquals(SearchWords.OWN_MEANING, rank("shake", "Jitter")); assertEquals(SearchWords.OWN_MEANING, rank("shaking", "Wobbles"))
        assertEquals(SearchWords.OWN_MEANING, rank("flames", "Fire ring")); assertEquals(SearchWords.OWN_MEANING, rank("colour", "Color wash"))
        // whole words only: "ice" is not in "Slice", though "cold" things are
        assertEquals(SearchWords.NONE, rank("frost", "Slices"))
    }

    @Test fun descriptionsLast() {
        assertEquals(SearchWords.BY_TEXT, rank("negative", "Invert flash".replace("Invert", "Quick"), about = "Flips to the negative and back"))
        val (named, told) = SearchWords.sort(listOf("a" to listOf("Jitter", "Shake"), "b" to listOf("Calm", "Dull"))) { _, n ->
            SearchWords("shake").rank(listOf(n), if (n == "Dull") "It shakes a little" else "")
        }
        // the closest group first
        assertEquals("y", SearchWords.sort(listOf("x" to listOf("Jitter"), "y" to listOf("Shake"))) { _, n -> SearchWords("shake").rank(listOf(n)) }.first.first().first)
        assertEquals(listOf("a" to listOf("Shake", "Jitter")), named); assertEquals(listOf("Dull"), told)
    }

    @Test fun everyEffectIsDescribed() {
        val bare = ModType.entries.map { ModSpecs.spec(it) }.filter { it.description.isBlank() }
        assertTrue(bare.joinToString { it.label }, bare.isEmpty())
    }

    @Test fun onTheRealEffects() {
        val all = ModType.entries.filter { it !in FxVariants.merged }.map { ModSpecs.spec(it) }
        for (q in listOf("shake", "fire", "rain neon", "old movie", "spooky", "money")) {
            val t = System.nanoTime(); val find = SearchWords(q)
            val by = all.groupBy { find.rank(listOf(it.label) + FxVariants.namesOf(it.type), FxVariants.about(it.type)) }
            println("$q: ${(5 downTo 1).joinToString { r -> "${by[r].orEmpty().size}" }} (${(System.nanoTime() - t) / 1_000_000} ms) " + (5 downTo 1).joinToString(" | ") { r -> by[r].orEmpty().take(5).joinToString { it.label } })
            assertTrue(q, all.size / 4 > by.filterKeys { it > 0 }.values.sumOf { it.size } && by.keys.any { it > 0 })
        }
    }
}
