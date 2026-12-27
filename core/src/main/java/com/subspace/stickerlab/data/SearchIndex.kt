package com.subspace.stickerlab.data

/**
 * [things] ready to be searched ([SearchWords]): every word they are called or described with, once, with the things it is
 * in. A search goes over these words only instead of over every name and description; what it finds is the same.
 */
class SearchIndex<T>(private val things: List<T>, names: (T) -> List<String>, about: (T) -> String = { "" }) {
    private val vocabulary: Array<String>
    /** Each word without its ending. */
    private val singles: Array<String>
    /** Per word the things it is in, as thing * 4 + where ([OWN], [NAME] or [TEXT], the best of them). */
    private val holders: Array<IntArray>
    private val at = HashMap<T, Int>(things.size * 2)

    init {
        val found = HashMap<String, Holders>()
        things.forEachIndexed { i, t ->
            at[t] = i
            // the best place first: a word already noted for this thing stays as it is
            names(t).forEachIndexed { k, n -> for (w in SearchWords.split(n)) found.getOrPut(w) { Holders() }.add(i, if (k == 0) OWN else NAME) }
            for (w in SearchWords.split(about(t))) found.getOrPut(w) { Holders() }.add(i, TEXT)
        }
        vocabulary = found.keys.toTypedArray()
        singles = Array(vocabulary.size) { SearchWords.single(vocabulary[it]) }
        holders = Array(vocabulary.size) { found.getValue(vocabulary[it]).done() }
    }

    private class Holders {
        private var a = IntArray(4); private var n = 0
        fun add(thing: Int, where: Int) {
            if (n > 0 && a[n - 1] shr 2 == thing) return
            if (n == a.size) a = a.copyOf(n * 2)
            a[n++] = thing * 4 + where
        }
        fun done() = a.copyOf(n)
    }

    /** How well each thing fits [text], as [SearchWords.rank] says. */
    fun find(text: String): (T) -> Int {
        val q = SearchWords(text)
        val worst = ByteArray(things.size) { if (q.words.isEmpty()) 0 else SearchWords.BY_OWN.toByte() }
        for ((i, w) in q.words.withIndex()) {
            val best = ByteArray(things.size)
            for (v in vocabulary.indices) {
                val word = vocabulary[v]
                val from = word.indexOf(w)
                val alike = q.means(word, i, singles[v])
                if (from < 0 && !alike) continue
                val own = if (from >= 0) SearchWords.BY_OWN else SearchWords.OWN_MEANING
                val name = if (from >= 0) SearchWords.BY_NAME else SearchWords.BY_MEANING
                val told = if (from == 0 || alike) SearchWords.BY_TEXT else SearchWords.NONE
                for (h in holders[v]) {
                    val r = when (h and 3) { OWN -> own; NAME -> name; else -> told }
                    if (r > best[h shr 2]) best[h shr 2] = r.toByte()
                }
            }
            for (t in worst.indices) if (best[t] < worst[t]) worst[t] = best[t]
        }
        return { t -> at[t]?.let { worst[it].toInt() } ?: SearchWords.NONE }
    }

    private companion object { const val TEXT = 0; const val NAME = 1; const val OWN = 2 }
}
