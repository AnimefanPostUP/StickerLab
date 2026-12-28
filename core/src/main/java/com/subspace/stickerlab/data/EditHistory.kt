package com.subspace.stickerlab.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** Elements deleted in one step ([EditHistory.gone]), with where they were in the list and what was linked to them. */
@Serializable
data class Deleted(
    val at: Long,
    val elements: List<Element>,
    val places: List<Int> = emptyList(),
    val links: List<PropLink> = emptyList(),
    @kotlinx.serialization.SerialName("inputs") val globals: List<GlobalField> = emptyList(),
)

/** The undo steps of a project, kept with it while it is closed, and the elements deleted from it. */
object EditHistory {
    const val UNDO = "undo.gz"
    const val DELETED = "deleted.json"
    const val MOST_DELETED = 30
    /** Steps kept while the project is closed. */
    const val MOST_STEPS = 50

    /** [elements] once each, however many steps have them: a step mostly changes one. */
    @Serializable
    private class Stored(val pos: Int, val elements: List<Element>, val steps: List<Step>)

    @Serializable
    private class Step(val doc: AnimDoc, val use: List<Int>)

    /** Keeps [steps], of which [pos] is the present one. */
    fun save(d: File, steps: List<AnimDoc>, pos: Int) {
        runCatching {
            val from = (minOf(pos + MOST_STEPS / 5, steps.lastIndex) - MOST_STEPS + 1).coerceIn(0, pos)
            val kept = steps.subList(from, minOf(from + MOST_STEPS, steps.size))
            val at = java.util.IdentityHashMap<Element, Int>()
            val pool = ArrayList<Element>()
            val out = kept.map { s -> Step(s.copy(elements = emptyList()), s.elements.map { e -> at.getOrPut(e) { pool += e; pool.lastIndex } }) }
            val text = LabStore.json.encodeToString(Stored.serializer(), Stored(pos - from, pool, out))
            SafeFile.write(File(d, UNDO)) { o -> GZIPOutputStream(o).apply { write(text.encodeToByteArray()); finish() } }
        }.onFailure { android.util.Log.w("EditHistory", "The undo steps could not be kept", it) }
    }

    internal fun undoText(d: File): String =
        runCatching { GZIPInputStream(File(d, UNDO).inputStream().buffered()).use { it.readBytes().decodeToString() } }.getOrDefault("")

    /** The steps kept of project [d] and which is the present one, [doc] (one more step, when it is not as it was then). */
    fun load(d: File, doc: AnimDoc): Pair<List<AnimDoc>, Int> {
        val text = undoText(d)
        if (text.isEmpty()) return listOf(doc) to 0
        return runCatching {
            val s = LabStore.json.decodeFromString(Stored.serializer(), text)
            val steps = s.steps.map { Migration.upgrade(it.doc.copy(elements = it.use.map(s.elements::get))) }
            if (steps[s.pos] == doc) steps to s.pos else (steps.take(s.pos + 1) + doc).let { it to it.lastIndex }
        }.getOrDefault(listOf(doc) to 0)
    }

    /** What [now] lacks of the elements of [was]; null = nothing. */
    fun gone(was: AnimDoc, now: AnimDoc): Deleted? {
        if (was.elements === now.elements) return null
        val ids = now.elements.mapTo(HashSet()) { it.id }
        val lost = was.elements.withIndex().filter { it.value.id !in ids }
        if (lost.isEmpty()) return null
        return Deleted(System.currentTimeMillis(), lost.map { it.value }, lost.map { it.index }, was.links.filter { it !in now.links }, was.globals.filter { it !in now.globals })
    }

    /** [doc] with what [x] holds; an element whose parent is gone is on its own. */
    fun putBack(doc: AnimDoc, x: Deleted): AnimDoc {
        val list = doc.elements.toMutableList()
        x.elements.forEachIndexed { i, e -> if (list.none { it.id == e.id }) list.add((x.places.getOrNull(i) ?: list.size).coerceAtMost(list.size), e) }
        val ids = list.mapTo(HashSet()) { it.id }
        return Links.prune(
            doc.copy(
                elements = list.map { if (it.parentId != null && it.parentId !in ids) it.copy(parentId = null, parentBone = null) else it },
                links = doc.links + x.links.filter { l -> doc.links.none { it.id == l.id } },
                globals = doc.globals + x.globals.filter { l -> doc.globals.none { it.id == l.id } },
            ),
        )
    }

    fun deleted(d: File): List<Deleted> =
        SafeFile.read(File(d, DELETED)) { LabStore.json.decodeFromString(ListSerializer(Deleted.serializer()), it) }.orEmpty()
            .filter { it.elements.isNotEmpty() && System.currentTimeMillis() - it.at < LabStore.TRASH_DAYS * 86_400_000L }

    fun saveDeleted(d: File, list: List<Deleted>) =
        SafeFile.store(File(d, DELETED), LabStore.json.encodeToString(ListSerializer(Deleted.serializer()), list))
}
