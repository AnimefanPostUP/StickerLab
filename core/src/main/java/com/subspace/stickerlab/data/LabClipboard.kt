package com.subspace.stickerlab.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/** Clipboard slots: one per kind of value, so copying a number never replaces a copied effect. */
@Serializable
enum class ClipKind(val label: String) {
    NUMBER("Numbers"),
    COLOR("Colors"),
    TEXT("Texts"),
    ANCHOR("Anchors"),
    EFFECT("Effects"),
    MOTION("Motion"),
    PARTICLES("Particles"),
    LINK("Links"),
    CURVE("Speed curves"),
    /** A value's curve over time ([ValueDriver]). */
    VALUE_CURVE("Value curves"),
    /** Whole elements with their content ([ElementClips]). */
    ELEMENT("Elements"),
}

/**
 * One copied thing. [sourcePath] remembers where it came from, so a link can be made to it
 * ("paste as link"). Only the field(s) of its [kind] are used.
 */
@Serializable
data class ClipEntry(
    val kind: ClipKind,
    val label: String,
    val sourcePath: String = "",
    val projectId: String = "",
    val number: Float = 0f,
    val color: Int = 0,
    val text: String = "",
    /** ANCHOR: an effect's anchor setting, or a named anchor ([anchor] then holds its position). */
    val anchorRef: AnchorRef? = null,
    val anchor: Anchor? = null,
    /** EFFECT: one effect, or a whole stack. */
    val mods: List<Effect> = emptyList(),
    /** MOTION: all motion, or one effect ([fxName]). */
    val motion: MotionSettings? = null,
    val fxName: String = "",
    val fx: Fx? = null,
    /** MOTION: one Linear Path or Recorded component (with its points and speed curve). */
    val path: PathMotion? = null,
    val recorded: RecordedMotion? = null,
    val motionSpace: EffectSpace? = null,
    /** CURVE: a speed curve (of a motion or an effect). */
    val curve: TimeCurve? = null,
    /** VALUE_CURVE: a value's curve over time (its global curve kept in [driver]'s variable, same project only). */
    val driver: ValueDriver? = null,
    /** PARTICLES */
    val particles: Map<String, Float> = emptyMap(),
    val particleColors: Map<String, Int> = emptyMap(),
    val particleLayers: List<ParticleLayer> = emptyList(),
    /** LINK: the link with its settings (target is replaced when pasted). */
    val link: PropLink? = null,
    /** ELEMENT: the elements with what is in them, the anchors on them and the links among them. */
    val elements: List<Element> = emptyList(),
    val anchors: List<Anchor> = emptyList(),
    val links: List<PropLink> = emptyList(),
    val time: Long = System.currentTimeMillis(),
)

/** App-wide clipboard (works across projects), kept in clipboard.json. Every slot keeps its last [PER_SLOT] entries. */
class LabClipboard private constructor(context: Context) {
    private val file = File(context.filesDir, "clipboard.json")
    private val serializer = ListSerializer(ClipEntry.serializer())
    private val _slots = MutableStateFlow(load())
    /** Newest first, per kind. */
    val slots: StateFlow<Map<ClipKind, List<ClipEntry>>> = _slots.asStateFlow()

    private fun load(): Map<ClipKind, List<ClipEntry>> = SafeFile.read(file) { t -> LabStore.json.decodeFromString(serializer, t).groupBy { it.kind } } ?: emptyMap()

    private fun store(m: Map<ClipKind, List<ClipEntry>>) {
        _slots.value = m
        runCatching {
            SafeFile.store(file, LabStore.json.encodeToString(serializer, m.values.flatten()))
        }
    }

    @Synchronized
    fun put(e: ClipEntry) {
        val cur = _slots.value
        val list = listOf(e) + cur[e.kind].orEmpty().filter { it.time != e.time }
        store(cur + (e.kind to list.take(PER_SLOT)))
    }

    fun latest(kind: ClipKind): ClipEntry? = _slots.value[kind]?.firstOrNull()
    fun list(kind: ClipKind): List<ClipEntry> = _slots.value[kind].orEmpty()

    @Synchronized
    fun remove(e: ClipEntry) {
        val cur = _slots.value
        store(cur + (e.kind to cur[e.kind].orEmpty().filter { it != e }))
    }

    @Synchronized
    fun clear(kind: ClipKind) = store(_slots.value - kind)

    companion object {
        const val PER_SLOT = 6
        @Volatile private var instance: LabClipboard? = null

        fun get(context: Context): LabClipboard =
            instance ?: synchronized(this) { instance ?: LabClipboard(context.applicationContext).also { instance = it } }
    }
}
