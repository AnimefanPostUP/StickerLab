package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/** [ElementKeys.literals] finds the same strings as the regex it replaced. */
class LiteralsTest {
    private val regex = Regex("\"((?:[^\"\\\\]|\\\\.)*)\"")
    private fun old(t: String) = regex.findAll(t).mapTo(HashSet()) { it.groupValues[1] }

    @Test
    fun sameAsRegex() {
        val json = Json { encodeDefaults = true }
        val texts = listOf(
            "",
            "no strings",
            "\"a\"",
            "{\"id\":\"x\",\"t\":\"say \\\"hi\\\" \\\\ ok\",\"e\":\"\",\"u\":\"\\u00e9\"}",
            "[\"a\\\\\",\"b\"]",
            "\"unterminated",
            json.encodeToString(Element.serializer(), Element(id = "el_1", name = "Hero \"quoted\"", image = "a.png\nTwo\t\\", mods = ModType.entries.take(40).map { VisualMod.create(it) })),
            json.encodeToString(AnimDoc.serializer(), AnimDoc(elements = listOf(Element(id = "a", image = "a.png"), Element(id = "b", parentId = "a")))),
        )
        for (t in texts) assertEquals(t, old(t), ElementKeys.literals(t))
    }
}
