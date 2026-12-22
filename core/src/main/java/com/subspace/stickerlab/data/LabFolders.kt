package com.subspace.stickerlab.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import kotlinx.serialization.Serializable
import java.io.File

/**
 * A folder of projects: its name, color ([color] ARGB, null = default) and picture: [icon] is the
 * finished icon, [iconSource] the picture it was cut from with [iconFrame] (to adjust it again).
 */
@Serializable
data class FolderInfo(
    val name: String,
    val color: Int? = null,
    val icon: String? = null,
    val iconSource: String? = null,
    val iconFrame: IconFrame? = null,
)

/**
 * How a picture sits in the icon box (aspect [FOLDER_ICON_ASPECT]): [zoom] 1 = it just covers
 * the box (below 1 it gets smaller than the box, the rest stays transparent); [x], [y] = its
 * center's offset from the box's center, in box widths.
 */
@Serializable
data class IconFrame(val zoom: Float = 1f, val x: Float = 0f, val y: Float = 0f)

/** Width / height of a folder icon: the folder symbol it fills (and is cut to the shape of). */
const val FOLDER_ICON_ASPECT = 20f / 16f

/**
 * Folders of the home screen (as in StickerCreator). Folders are only names: a project belongs
 * to the folder named in its [LabMeta.folder]; the list of folders (with their looks) is kept in
 * folders.json so empty folders exist too.
 */
object LabFolders {
    private const val FOLDERS = "folders.json"
    private val json get() = LabStore.json

    /** All folders with their look. */
    fun infos(ctx: Context): List<FolderInfo> {
        val text = runCatching { File(LabStore.root(ctx), FOLDERS).readText() }.getOrNull() ?: return emptyList()
        return runCatching { json.decodeFromString<List<FolderInfo>>(text) }.getOrDefault(emptyList())
    }

    fun names(ctx: Context): List<String> = infos(ctx).map { it.name }

    private fun save(ctx: Context, list: List<FolderInfo>) {
        val f = File(LabStore.root(ctx), FOLDERS)
        val tmp = File(f.parentFile, "$FOLDERS.tmp")
        tmp.writeText(json.encodeToString(list.distinctBy { it.name }.sortedBy { it.name.lowercase() }))
        replace(tmp, f)
    }

    /** Changes folder [name] (added first if it is only known from a project). */
    private fun update(ctx: Context, name: String, change: (FolderInfo) -> FolderInfo) {
        val list = infos(ctx)
        save(ctx, if (list.any { it.name == name }) list.map { if (it.name == name) change(it) else it } else list + change(FolderInfo(name)))
    }

    /** False if the name is blank or taken. */
    fun create(ctx: Context, name: String): Boolean {
        val n = name.trim()
        val list = infos(ctx)
        if (n.isEmpty() || list.any { it.name.equals(n, ignoreCase = true) }) return false
        save(ctx, list + FolderInfo(n))
        return true
    }

    fun rename(ctx: Context, old: String, new: String): Boolean {
        val n = new.trim()
        val list = infos(ctx)
        if (n.isEmpty() || (n != old && list.any { it.name.equals(n, ignoreCase = true) && it.name != old })) return false
        update(ctx, old) { it.copy(name = n) }
        forEachProject(ctx) { d, m -> if (m.folder == old) LabStore.saveMeta(d, m.copy(folder = n)) }
        return true
    }

    /** Removes the folder; its projects move to the top level (nothing is deleted). */
    fun delete(ctx: Context, name: String) {
        val list = infos(ctx)
        list.find { it.name == name }?.let { deleteIconFiles(ctx, it) }
        save(ctx, list.filter { it.name != name })
        forEachProject(ctx) { d, m -> if (m.folder == name) LabStore.saveMeta(d, m.copy(folder = null)) }
    }

    /** Puts project [id] into [folder] (null = top level). */
    fun move(ctx: Context, id: String, folder: String?) {
        val d = LabStore.dir(ctx, id)
        LabStore.saveMeta(d, LabStore.meta(d).copy(folder = folder))
    }

    /** [argb] null = the default color. */
    fun setColor(ctx: Context, name: String, argb: Int?) = update(ctx, name) { it.copy(color = argb) }

    private fun iconsDir(ctx: Context) = File(LabStore.root(ctx), ".folder_icons").apply { mkdirs() }

    fun iconFile(ctx: Context, info: FolderInfo): File? = info.icon?.let { File(iconsDir(ctx), it) }?.takeIf { it.exists() }

    /** The picture the folder's icon was cut from, or null. */
    fun iconSource(ctx: Context, info: FolderInfo): File? = info.iconSource?.let { File(iconsDir(ctx), it) }?.takeIf { it.exists() }

    /** Loads a picture (e.g. from the gallery) to cut an icon from. */
    fun loadIconSource(ctx: Context, uri: Uri): Bitmap = LabStore.decode(ctx, uri)

    /**
     * Cuts the folder's icon from [source] as placed by [frame] and stores it. [newSource]: the
     * picture is new and is stored too (otherwise the stored one is kept).
     */
    fun setIcon(ctx: Context, name: String, source: Bitmap, frame: IconFrame, newSource: Boolean) {
        val old = infos(ctx).find { it.name == name }
        old?.let { iconFile(ctx, it)?.delete() }
        val stamp = System.currentTimeMillis()
        val iconName = "icon_$stamp.png"
        savePng(renderIcon(source, frame, ICON_W, ICON_H), File(iconsDir(ctx), iconName))
        var srcName = old?.iconSource
        if (newSource || srcName == null) {
            old?.let { iconSource(ctx, it)?.delete() }
            srcName = "src_$stamp.png"
            savePng(source, File(iconsDir(ctx), srcName))
        }
        update(ctx, name) { it.copy(icon = iconName, iconSource = srcName, iconFrame = frame) }
    }

    fun removeIcon(ctx: Context, name: String) {
        infos(ctx).find { it.name == name }?.let { deleteIconFiles(ctx, it) }
        update(ctx, name) { it.copy(icon = null, iconSource = null, iconFrame = null) }
    }

    private fun deleteIconFiles(ctx: Context, info: FolderInfo) {
        iconFile(ctx, info)?.delete()
        iconSource(ctx, info)?.delete()
    }

    /** [tmp] becomes [f] (replacing it). */
    private fun replace(tmp: File, f: File) {
        java.nio.file.Files.move(tmp.toPath(), f.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
    }

    private fun savePng(b: Bitmap, f: File) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        replace(tmp, f)
    }

    /** [source] placed by [frame] into a transparent [w] x [h] image. */
    fun renderIcon(source: Bitmap, frame: IconFrame, w: Int, h: Int): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cover = maxOf(w.toFloat() / source.width, h.toFloat() / source.height)
        val d = cover * frame.zoom
        val m = Matrix().apply {
            postScale(d, d)
            postTranslate(w / 2f + frame.x * w - source.width * d / 2f, h / 2f + frame.y * w - source.height * d / 2f)
        }
        Canvas(out).drawBitmap(source, m, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    private const val ICON_W = 440
    private val ICON_H = (ICON_W / FOLDER_ICON_ASPECT).toInt()

    private fun forEachProject(ctx: Context, f: (File, LabMeta) -> Unit) {
        LabStore.list(ctx).forEach { f(it, LabStore.meta(it)) }
    }
}
