package com.subspace.stickerlab.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/** The imported shaders kept on this device (app-wide), to add again to any project. */
class ShaderLibrary private constructor(context: Context) {
    private val file = File(context.filesDir, "shader_library.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val ser = ListSerializer(ShaderDef.serializer())

    private val _entries = MutableStateFlow(load())
    val entries: StateFlow<List<ShaderDef>> = _entries.asStateFlow()

    private fun load(): List<ShaderDef> = runCatching {
        if (file.exists()) json.decodeFromString(ser, file.readText()) else emptyList()
    }.getOrDefault(emptyList())

    /** Adds [def], or replaces the one with its id. */
    @Synchronized
    fun save(def: ShaderDef) = change { l -> if (l.any { it.id == def.id }) l.map { if (it.id == def.id) def else it } else l + def }

    @Synchronized
    fun remove(id: String) = change { l -> l.filter { it.id != id } }

    private fun change(f: (List<ShaderDef>) -> List<ShaderDef>) {
        _entries.update(f)
        runCatching {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(json.encodeToString(ser, _entries.value))
            tmp.renameTo(file)
        }
    }

    companion object {
        @Volatile private var instance: ShaderLibrary? = null

        fun get(context: Context): ShaderLibrary =
            instance ?: synchronized(this) { instance ?: ShaderLibrary(context.applicationContext).also { instance = it } }
    }
}
