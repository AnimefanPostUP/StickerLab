package com.subspace.stickerlab.data

import android.content.Context
import android.net.Uri
import com.subspace.stickerlab.anim.Fonts
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** What a project file holds besides the project folder (stickerlab.json). */
@Serializable
data class ArchiveManifest(
    val format: String = LabArchive.FORMAT,
    val version: Int = 1,
    /** Font references of the project's text elements → their bundled file ("fonts/…"). */
    val fonts: Map<String, String> = emptyMap(),
    /** The color of the project's folder, so it looks the same where it is imported. */
    val folderColor: Int? = null,
)

/** The first entry of a bundle: several project files (and maybe a backup) in one file. */
@Serializable
data class BundleManifest(val format: String = LabArchive.BUNDLE_FORMAT, val version: Int = 1)

/**
 * Project files: one project as a .zip to keep or hand to someone else. Everything it needs is
 * in it: the project folder (pictures, animation, title, previews) and the font files its text
 * elements use that are not built in (imported fonts are shared by all projects, device fonts
 * differ from phone to phone). Importing makes a new project; bundled fonts are added to the
 * app's fonts.
 */
object LabArchive {
    const val FORMAT = "stickerlab-project"
    const val MANIFEST = "stickerlab.json"
    const val EXT = ".stickerlab.zip"
    const val MIME = "application/zip"
    /** What the file picker offers when importing (zip files are named differently by apps). */
    val PICK_TYPES = arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")
    private const val FONTS = "fonts/"
    /** Safety limit for one project file (unpacked). */
    private const val MAX_BYTES = 1L shl 30

    const val BUNDLE_FORMAT = "stickerlab-bundle"
    const val BUNDLE_MANIFEST = "stickerlab-bundle.json"
    /** A backup's presets and settings ([LabBackup]), when the bundle is a backup with projects. */
    const val BUNDLE_BACKUP = "backup.json"
    private const val BUNDLE_PROJECTS = "projects/"
    /** Safety limit for the backup text in a bundle. */
    private const val MAX_BACKUP_BYTES = 64L shl 20

    /**
     * Several projects in one file: a zip with the manifest first, then (for a backup) the
     * backup's text, then each project as its own project file. Call [add] per project, then
     * [finish]; [out] is left open.
     */
    class BundleWriter(private val ctx: Context, out: OutputStream, backupJson: String? = null) {
        // the project files inside are zips already: packing them again gains nothing
        private val zip = ZipOutputStream(out.buffered()).apply { setLevel(Deflater.NO_COMPRESSION) }
        private var n = 0

        init {
            put(BUNDLE_MANIFEST, LabStore.json.encodeToString(BundleManifest()).toByteArray())
            backupJson?.let { put(BUNDLE_BACKUP, it.toByteArray()) }
        }

        private fun put(name: String, bytes: ByteArray) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(bytes)
            zip.closeEntry()
        }

        /** Adds project [d]; if packing it fails, nothing of it is in the bundle. */
        fun add(d: File) {
            val tmp = File.createTempFile("bundle", ".zip", ctx.cacheDir)
            try {
                tmp.outputStream().use { write(ctx, d, it) }
                n++
                zip.putNextEntry(ZipEntry(BUNDLE_PROJECTS + "%04d_".format(n) + fileName(LabStore.meta(d).title, d.name)))
                tmp.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            } finally {
                tmp.delete()
            }
        }

        fun finish() {
            zip.finish()
            zip.flush()
        }
    }

    /** What a bundle held: the new projects, the ones that failed ("name: reason"), the backup text. */
    class BundleResult(val ids: List<String>, val failures: List<String>, val backup: String?)

    /** Whether the file at [uri] is a bundle (not a single project file). */
    fun isBundle(ctx: Context, uri: Uri): Boolean = runCatching {
        ctx.contentResolver.openInputStream(uri)?.use { ZipInputStream(it).nextEntry?.name == BUNDLE_MANIFEST } ?: false
    }.getOrDefault(false)

    /**
     * Imports every project of the bundle at [uri] ([folder]: as in [import]). A project that
     * fails is skipped and listed. [withProjects] false: only the backup text is read.
     */
    fun importBundle(ctx: Context, uri: Uri, folder: String?, withProjects: Boolean = true): BundleResult {
        val input = requireNotNull(ctx.contentResolver.openInputStream(uri)) { "Cannot open the file" }
        val ids = ArrayList<String>()
        val failures = ArrayList<String>()
        var backup: String? = null
        ZipInputStream(input.buffered()).use { zip ->
            require(zip.nextEntry?.name == BUNDLE_MANIFEST) { "This is not a Sticker Lab bundle" }
            // each project file is read straight from the bundle; it must not close the bundle
            val entry = object : FilterInputStream(zip) { override fun close() {} }
            while (true) {
                val e = zip.nextEntry ?: break
                when {
                    e.name == BUNDLE_BACKUP -> {
                        val bytes = zip.readNBytesCompat(MAX_BACKUP_BYTES)
                        backup = bytes.decodeToString()
                        if (!withProjects) break
                    }
                    withProjects && e.name.startsWith(BUNDLE_PROJECTS) && !e.isDirectory -> runCatching { read(ctx, entry, folder) }
                        .onSuccess { ids += it }
                        .onFailure { failures += e.name.removePrefix(BUNDLE_PROJECTS).substringAfter('_') + ": " + (it.message ?: it.javaClass.simpleName) }
                }
            }
        }
        return BundleResult(ids, failures, backup)
    }

    private fun InputStream.readNBytesCompat(max: Long): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(1 shl 16)
        while (true) {
            val n = read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            check(out.size() <= max) { "The backup is too large" }
        }
        return out.toByteArray()
    }

    /** A file name for project [id] titled [title]. */
    fun fileName(title: String, id: String): String {
        val clean = title.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().replace(' ', '_').take(60)
        return clean.ifEmpty { id } + EXT
    }

    /** Writes project [d] as a project file to [uri]. */
    fun export(ctx: Context, d: File, uri: Uri) {
        val r = ctx.contentResolver
        // "wt": an existing file picked to save over is truncated (not every provider supports it)
        val out = requireNotNull(runCatching { r.openOutputStream(uri, "wt") }.getOrNull() ?: r.openOutputStream(uri)) {
            "Cannot write the file"
        }
        out.use { write(ctx, d, it) }
    }

    /** Writes project [d] as a project file to [out] (left open). */
    fun write(ctx: Context, d: File, out: OutputStream) {
        require(File(d, LabStore.DOC).exists() || File(d, LabStore.STICKER).exists()) { "The project is missing" }
        // fonts the text elements use that are not built in, each once
        // (a damaged project is stored as it is, not left out)
        val doc = runCatching { LabStore.loadDoc(d) }.getOrDefault(AnimDoc.NEW)
        val docText = File(d, LabStore.DOC).takeIf { it.exists() }?.readText().orEmpty()
        val fonts = LinkedHashMap<String, String>()
        val files = LinkedHashMap<String, File>()
        (doc.elements + doc.camera).map { it.text.fontFile }.filter { it.isNotEmpty() }.distinct().forEach { ref ->
            val f = Fonts.file(ref) ?: return@forEach // missing here too: drawn with the built-in font
            var name = f.name
            var n = 2
            while (FONTS + name in files) { name = "${f.nameWithoutExtension}_$n.${f.extension}"; n++ }
            fonts[ref] = FONTS + name
            files[FONTS + name] = f
        }
        val folderColor = LabStore.meta(d).folder?.let { name -> LabFolders.infos(ctx).find { it.name == name }?.color }
        val zip = ZipOutputStream(out.buffered())
        zip.putNextEntry(ZipEntry(MANIFEST))
        zip.write(LabStore.json.encodeToString(ArchiveManifest(fonts = fonts, folderColor = folderColor)).toByteArray())
        zip.closeEntry()
        d.walkTopDown().onEnter { it.name != LabStore.VERSIONS || !File(d, LabStore.DOC).exists() }.filter {
            it.isFile && !it.name.endsWith(".tmp") && !it.name.endsWith(".bak") && it.name != EditHistory.UNDO && it.name != EditHistory.DELETED && (it.parentFile?.name != LabStore.REMOVED || "\"${it.name}\"" in docText)
        }.forEach { f ->
            val e = ZipEntry(f.relativeTo(d).invariantSeparatorsPath).apply { time = f.lastModified() }
            zip.putNextEntry(e)
            f.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
        files.forEach { (path, f) ->
            zip.putNextEntry(ZipEntry(path))
            f.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
        zip.finish()
        zip.flush()
    }

    /**
     * Unpacks the project file at [uri] as a new project and returns its id. [folder]: where it
     * goes (null = the folder it was in when it was saved). Throws if it is not a Sticker Lab
     * project file.
     */
    fun import(ctx: Context, uri: Uri, folder: String?): String {
        val input = requireNotNull(ctx.contentResolver.openInputStream(uri)) { "Cannot open the file" }
        return input.use { read(ctx, it, folder) }
    }

    /** As [import], from [input] (left open). */
    fun read(ctx: Context, input: InputStream, folder: String?): String {
        val root = LabStore.root(ctx)
        val id = newId(root)
        val tmp = File(root, ".import_$id").apply { deleteRecursively(); mkdirs() }
        try {
            unzip(input, tmp)
            val manifest = File(tmp, MANIFEST).takeIf { it.exists() }?.let { f ->
                runCatching { LabStore.json.decodeFromString<ArchiveManifest>(f.readText()) }.getOrNull()
            }
            if (!File(tmp, LabStore.DOC).exists() && !File(tmp, LabStore.STICKER).exists()) {
                // StickerCreator's project files have a manifest.json and no animation
                require(!File(tmp, "manifest.json").exists()) { "This is a StickerCreator project file: open it in StickerCreator" }
                error("This is not a Sticker Lab project file")
            }
            require(manifest == null || manifest.format == FORMAT) { "This is not a Sticker Lab project file" }

            // bundled fonts: added to the app's fonts (a font this device has itself is used as it is)
            val remap = HashMap<String, String>()
            manifest?.fonts?.forEach { (ref, path) ->
                if (ref.startsWith("sys:") && Fonts.file(ref) != null) return@forEach
                val f = File(tmp, path).takeIf { it.isFile && it.canonicalPath.startsWith(tmp.canonicalPath + File.separator) } ?: return@forEach
                val installed = Fonts.install(ctx, f, f.name) ?: return@forEach
                if (installed != ref) remap[ref] = installed
            }
            File(tmp, FONTS).deleteRecursively()
            File(tmp, MANIFEST).delete()
            if (remap.isNotEmpty()) {
                val docFile = File(tmp, LabStore.DOC)
                val tree = LabStore.json.parseToJsonElement(docFile.readText())
                val t = docFile.lastModified()
                docFile.writeText(LabStore.json.encodeToString(JsonElement.serializer(), remapFonts(tree, remap)))
                docFile.setLastModified(t) // (the preview GIF stays valid: the look is the same)
            }

            // title and dates kept, the folder set
            val now = System.currentTimeMillis()
            val m = if (File(tmp, LabStore.META).exists()) LabStore.meta(tmp) else LabMeta(createdAt = now, changedAt = now)
            val to = folder ?: m.folder
            LabStore.saveMeta(tmp, m.copy(folder = to))
            if (to != null && LabFolders.create(ctx, to) && folder == null) {
                manifest?.folderColor?.let { LabFolders.setColor(ctx, to, it) }
            }
            val d = File(root, id)
            check(tmp.renameTo(d)) { "Could not store the project" }
            return id
        } finally {
            tmp.deleteRecursively()
        }
    }

    private fun newId(root: File): String {
        while (true) {
            val id = "lab_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().take(4)
            if (!File(root, id).exists() && !File(root, ".import_$id").exists()) return id
        }
    }

    /** Unpacks [input] into [dir]; no entry may lead outside it. */
    private fun unzip(input: InputStream, dir: File) {
        val base = dir.canonicalPath + File.separator
        var total = 0L
        var any = false
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                any = true
                val target = File(dir, e.name)
                require(target.canonicalPath.startsWith(base)) { "Invalid entry ${e.name}" }
                if (e.isDirectory) { target.mkdirs(); continue }
                target.parentFile?.mkdirs()
                target.outputStream().use { out ->
                    val buf = ByteArray(1 shl 16)
                    while (true) {
                        val n = zip.read(buf)
                        if (n < 0) break
                        total += n
                        check(total <= MAX_BYTES) { "The file is too large" }
                        out.write(buf, 0, n)
                    }
                }
                if (e.time > 0) target.setLastModified(e.time)
            }
        }
        require(any) { "This is not a Sticker Lab project file" }
    }

    /** [e] with every "fontFile" value in [remap] replaced (the rest of the document untouched). */
    fun remapFonts(e: JsonElement, remap: Map<String, String>): JsonElement = when (e) {
        is JsonObject -> JsonObject(e.mapValues { (k, v) ->
            if (k == "fontFile" && v is JsonPrimitive && v.isString) remap[v.content]?.let(::JsonPrimitive) ?: v
            else remapFonts(v, remap)
        })
        is JsonArray -> JsonArray(e.map { remapFonts(it, remap) })
        else -> e
    }
}
