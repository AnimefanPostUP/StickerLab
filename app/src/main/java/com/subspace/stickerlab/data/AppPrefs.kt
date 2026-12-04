package com.subspace.stickerlab.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** Preview background behind the transparent parts of the animation (not part of the GIF). */
@Serializable
enum class PreviewBackground(val label: String) {
    CHECKER_LIGHT("Light checker"),
    CHECKER_DARK("Dark checker"),
    CHAT_LIGHT("Chat light"),
    CHAT_DARK("Chat dark"),
    WHITE("White"),
    BLACK("Black"),
    GREEN("Green"),
    MATTE("GIF matte"),
    CUSTOM("Custom"),
}

/** App-wide settings (not per project). */
@Serializable
data class AppSettings(
    val doubleTapReset: Boolean = false,
    val panelHeightDp: Int = 236,
    val background: PreviewBackground = PreviewBackground.CHECKER_LIGHT,
    val customBackgroundArgb: Int = 0xFF7E57C2.toInt(),
    val colorPickerView: Int = 0,
    val colorPickerChannels: Int = 0,
    /** Output settings new projects start with. */
    val defaultOutput: OutputSettings = OutputSettings(),
    val columns: Int = 3,
    val newOpen: Boolean = true,
    /** Blurs and motion blur on the GPU (experimental; off = always the CPU). */
    val gpuEffects: Boolean = true,
) {
    companion object {
        const val MIN_PANEL_HEIGHT = 160
        const val MAX_PANEL_HEIGHT = 380
    }
}

class AppPrefs private constructor(context: Context) {
    private val file = File(context.filesDir, "app_settings.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings = runCatching {
        if (file.exists()) json.decodeFromString<AppSettings>(file.readText()) else AppSettings()
    }.getOrDefault(AppSettings())

    @Synchronized
    fun update(change: (AppSettings) -> AppSettings) {
        _settings.update(change)
        runCatching {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(json.encodeToString(_settings.value))
            tmp.renameTo(file)
        }
    }

    companion object {
        @Volatile private var instance: AppPrefs? = null

        fun get(context: Context): AppPrefs =
            instance ?: synchronized(this) { instance ?: AppPrefs(context.applicationContext).also { instance = it } }
    }
}
