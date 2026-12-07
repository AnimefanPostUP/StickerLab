package com.subspace.stickerlab.data

import android.content.Context
import android.net.Uri
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Presets (the user's prefabs) and app settings to and from files the user picks: a preset file
 * ("stickerlab-prefabs") to share or move presets, and a backup ("stickerlab-backup") of the
 * presets and the settings together, optionally with every project (then a zip bundle, see
 * [LabArchive.BundleWriter]). Either file can be read where presets are imported.
 */
object LabBackup {
    const val PREFABS_FORMAT = "stickerlab-prefabs"
    const val BACKUP_FORMAT = "stickerlab-backup"
    const val VERSION = 1

    @Serializable
    data class PrefabFile(val format: String = PREFABS_FORMAT, val version: Int = VERSION, val prefabs: List<Prefab> = emptyList())

    @Serializable
    data class Backup(
        val format: String = BACKUP_FORMAT,
        val version: Int = VERSION,
        val createdAt: Long = 0L,
        val settings: AppSettings? = null,
        val prefabs: List<Prefab> = emptyList(),
    )

    /** What a file held. */
    data class Content(val prefabs: List<Prefab>, val settings: AppSettings?)

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    /** Writes the user's presets to [uri]; returns how many. */
    fun exportPrefabs(ctx: Context, uri: Uri): Int {
        val list = PrefabRepository.get(ctx).userPrefabs()
        write(ctx, uri, json.encodeToString(PrefabFile.serializer(), PrefabFile(prefabs = list)))
        return list.size
    }

    /** The presets and the settings as a backup's text. */
    private fun backupJson(ctx: Context): Pair<String, Int> {
        val list = PrefabRepository.get(ctx).userPrefabs()
        val b = Backup(createdAt = System.currentTimeMillis(), settings = AppPrefs.get(ctx).settings.value, prefabs = list)
        return json.encodeToString(Backup.serializer(), b) to list.size
    }

    /**
     * Writes the presets and the settings to [uri]; returns how many presets and projects.
     * [withProjects]: every project goes in as well, the file is then a bundle (zip,
     * [LabArchive.BundleWriter]); [onProject] is told before each (index, count).
     */
    fun exportBackup(ctx: Context, uri: Uri, withProjects: Boolean = false, onProject: (Int, Int) -> Unit = { _, _ -> }): Pair<Int, Int> {
        val (text, n) = backupJson(ctx)
        if (!withProjects) {
            write(ctx, uri, text)
            return n to 0
        }
        val dirs = LabStore.list(ctx)
        var done = 0
        val out = ctx.contentResolver.openOutputStream(uri, "wt") ?: error("Could not write the file")
        out.use {
            val w = LabArchive.BundleWriter(ctx, it, text)
            dirs.forEachIndexed { i, d ->
                onProject(i, dirs.size)
                w.add(d)
                done++
            }
            w.finish()
        }
        return n to done
    }

    /** Reads a preset file or a backup (or a bare list of prefabs); throws when it is neither. */
    fun read(ctx: Context, uri: Uri): Content {
        val text = if (LabArchive.isBundle(ctx, uri)) {
            LabArchive.importBundle(ctx, uri, null, withProjects = false).backup ?: error("This bundle has no backup in it (only projects)")
        } else {
            ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: error("Could not open the file")
        }
        return parse(text)
    }

    private fun parse(text: String): Content {
        val t = text.trimStart()
        if (t.startsWith("[")) return Content(json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(Prefab.serializer()), t), null)
        val fmt = runCatching { json.parseToJsonElement(t).let { (it as kotlinx.serialization.json.JsonObject)["format"] } }
            .getOrNull()?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }
        return when (fmt) {
            BACKUP_FORMAT -> json.decodeFromString(Backup.serializer(), t).let { Content(it.prefabs, it.settings) }
            PREFABS_FORMAT -> Content(json.decodeFromString(PrefabFile.serializer(), t).prefabs, null)
            else -> error("Not a StickerLab preset or backup file")
        }
    }

    /** Adds the presets in [uri] to the user's (same kind and name: replaced); returns how many. */
    fun importPrefabs(ctx: Context, uri: Uri): Int = PrefabRepository.get(ctx).import(read(ctx, uri).prefabs)

    /** What a restore did. */
    class Restored(val prefabs: Int, val settings: Boolean, val projects: Int, val projectFailures: List<String>)

    /**
     * Restores a backup: the user's presets become the backup's, and its settings (if it has
     * them) replace the current ones. A backup with projects adds them (as new projects; the
     * ones already here stay).
     */
    fun restoreBackup(ctx: Context, uri: Uri): Restored {
        if (LabArchive.isBundle(ctx, uri)) {
            val r = LabArchive.importBundle(ctx, uri, null)
            val c = r.backup?.let(::parse)
            val n = c?.let { PrefabRepository.get(ctx).import(it.prefabs, replaceAll = true) } ?: 0
            c?.settings?.let { AppPrefs.get(ctx).replace(it) }
            return Restored(n, c?.settings != null, r.ids.size, r.failures)
        }
        val c = read(ctx, uri)
        val n = PrefabRepository.get(ctx).import(c.prefabs, replaceAll = true)
        c.settings?.let { AppPrefs.get(ctx).replace(it) }
        return Restored(n, c.settings != null, 0, emptyList())
    }

    private fun write(ctx: Context, uri: Uri, text: String) {
        ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.encodeToByteArray()) }
            ?: error("Could not write the file")
    }
}
