package com.subspace.stickerlab.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/** A saved look: motion, colors, key and backdrop (not the output settings). */
@Serializable
data class Preset(val name: String, val doc: AnimDoc, val builtIn: Boolean = false)

private fun look(
    motion: MotionSettings = MotionSettings(),
    color: ColorSettings = ColorSettings(),
    key: KeySettings = KeySettings(),
    backdrop: BackdropSettings = BackdropSettings(),
) = AnimDoc(motion, color, key, backdrop)

private val M = MotionSettings()
private val C = ColorSettings()

/** The presets that come with the app. */
val BUILT_IN_PRESETS: List<Preset> = listOf(
    Preset("Bounce", look(motion = M.copy(bounce = Fx(true, 0.5f, 2, 0.6f)))),
    Preset("Spin", look(motion = M.copy(spin = Fx(true, 0.45f, 1)))),
    Preset("Jelly", look(motion = M.copy(squeeze = Fx(true, 0.35f, 3, 0.8f)))),
    Preset("Wobble", look(motion = M.copy(wobble = Fx(true, 0.4f, 2)))),
    Preset("Roll by", look(motion = M.copy(roll = Fx(true, 0.15f, 1)))),
    Preset("Float", look(motion = M.copy(hover = Fx(true, 0.5f, 1, 0.4f), wobble = Fx(true, 0.12f, 1)))),
    Preset("Flip", look(motion = M.copy(flip = Fx(true, 0.6f, 1)))),
    Preset(
        "Heartbeat",
        look(
            motion = M.copy(pulse = Fx(true, 0.55f, 2, 1f)),
            color = C.copy(tint = Fx(true, 0.35f, 2), tintArgb = 0xFFFF2D55.toInt()),
        ),
    ),
    Preset(
        "Party",
        look(
            motion = M.copy(shake = Fx(true, 0.2f, 6, 0.5f), bounce = Fx(true, 0.25f, 4, 0.4f)),
            color = C.copy(hueCycle = Fx(true, 1f, 1)),
            backdrop = BackdropSettings(on = true, pattern = Pattern.RAYS, colorA = 0xFFFFD43B.toInt(), colorB = 0xFFFF4D8D.toInt(), speed = 1, scale = 0.4f),
        ),
    ),
    Preset(
        "Disco",
        look(
            motion = M.copy(wobble = Fx(true, 0.25f, 4)),
            color = C.copy(strobe = Fx(true, 0.55f, 8), hueCycle = Fx(true, 0.8f, 2)),
        ),
    ),
    Preset(
        "Rainbow wave",
        look(
            motion = M.copy(hover = Fx(true, 0.3f, 1)),
            color = C.copy(rainbow = Fx(true, 0.8f, 1, 0.45f)),
        ),
    ),
    Preset(
        "Rainbow border",
        look(
            motion = M.copy(wobble = Fx(true, 0.15f, 2)),
            key = KeySettings(on = true, colorArgb = 0xFFFFFFFF.toInt(), tolerance = 0.2f, softness = 0.35f, contiguous = true),
            backdrop = BackdropSettings(on = true, pattern = Pattern.RAINBOW, place = PatternPlace.KEYED, speed = 2, scale = 0.35f, angle = 45f),
        ),
    ),
    Preset(
        "Earthquake",
        look(
            motion = M.copy(shake = Fx(true, 0.75f, 10, 0.7f)),
            color = C.copy(strobe = Fx(true, 0.3f, 5)),
        ),
    ),
    Preset(
        "Glitch",
        look(
            motion = M.copy(shake = Fx(true, 0.12f, 12, 0f)),
            color = C.copy(invert = Fx(true, 1f, 3), hueCycle = Fx(true, 0.6f, -2)),
        ),
    ),
    Preset(
        "Zebra",
        look(
            motion = M.copy(squeeze = Fx(true, 0.2f, 2, 0.4f)),
            backdrop = BackdropSettings(
                on = true, pattern = Pattern.STRIPES, place = PatternPlace.INSIDE, blend = PatternBlend.MULTIPLY,
                colorA = 0xFFFFFFFF.toInt(), colorB = 0xFF202020.toInt(), speed = 2, scale = 0.2f, angle = 60f, opacity = 0.8f,
            ),
        ),
    ),
    Preset(
        "Green screen",
        look(
            motion = M.copy(bounce = Fx(true, 0.35f, 2, 0.5f)),
            backdrop = BackdropSettings(on = true, pattern = Pattern.SOLID, colorA = 0xFF00FF00.toInt()),
        ),
    ),
).map { it.copy(builtIn = true) }

/** Built-in presets plus the user's own (presets.json). */
class PresetRepository(context: Context) {
    private val file = File(context.filesDir, "presets.json")
    private val serializer = ListSerializer(Preset.serializer())
    private val _presets = MutableStateFlow(BUILT_IN_PRESETS + loadUser())
    val presets: StateFlow<List<Preset>> = _presets.asStateFlow()

    private fun loadUser(): List<Preset> = runCatching {
        if (file.exists()) LabStore.json.decodeFromString(serializer, file.readText()) else emptyList()
    }.getOrDefault(emptyList())

    private fun store(user: List<Preset>) {
        _presets.value = BUILT_IN_PRESETS + user
        runCatching { file.writeText(LabStore.json.encodeToString(serializer, user)) }
    }

    private fun user() = _presets.value.filter { !it.builtIn }

    /** Saves [doc]'s look as [name] (replaces a user preset with that name). */
    fun save(name: String, doc: AnimDoc) {
        val p = Preset(name.trim(), doc.look())
        store(user().filter { it.name != p.name } + p)
    }

    fun delete(name: String) = store(user().filter { it.name != name })
}
