package com.subspace.stickerlab.data

import java.io.File
import java.io.FileDescriptor
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * Writing files so that a crash, a frozen phone or a pulled battery at any moment leaves either the
 * old content or the new one. Renaming a new file over the old is not enough: the rename can reach
 * the storage before the content does, and after a restart the file is empty. So the content is made
 * to reach it first ([FileDescriptor.sync]).
 */
object SafeFile {
    /** [write]s [f] anew. Throws when it could not be stored; [f] is as it was then. */
    fun write(f: File, write: (OutputStream) -> Unit) {
        // (a name of its own: two writers at once must not mix)
        val tmp = File.createTempFile(f.name + ".", ".tmp", f.parentFile)
        try {
            FileOutputStream(tmp).use { out ->
                val b = out.buffered()
                write(b)
                b.flush()
                out.fd.sync()
            }
            java.nio.file.Files.move(tmp.toPath(), f.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE)
            syncFolder(f.parentFile)
        } finally {
            tmp.delete()
        }
    }

    fun write(f: File, text: String) = write(f) { it.write(text.encodeToByteArray()) }

    /**
     * What [parse] makes of [f]; null = there is nothing (yet). A file that cannot be read is never
     * taken for an empty one, which the next [store] would write over it: it is set aside
     * (name.broken-…) and the content before the last [store] is read instead.
     */
    fun <T> read(f: File, parse: (String) -> T): T? {
        if (f.exists()) try { return parse(f.readText()) } catch (e: Exception) {
            android.util.Log.w("SafeFile", "${f.name} cannot be read, set aside", e)
            runCatching { java.nio.file.Files.move(f.toPath(), File(f.parentFile, f.name + ".broken-" + System.currentTimeMillis()).toPath()) }
        }
        return before(f).takeIf { it.exists() }?.let { b -> runCatching { parse(b.readText()) }.getOrNull() }
    }

    /** [write], and what [f] held until now stays for [read]. */
    fun store(f: File, text: String) {
        if (f.exists()) runCatching { java.nio.file.Files.copy(f.toPath(), before(f).toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING) }
        write(f, text)
    }

    private fun before(f: File) = File(f.parentFile, f.name + ".bak")

    /** The rename itself on the storage, where the system allows it. */
    private fun syncFolder(d: File?) {
        runCatching {
            val fd = android.system.Os.open(d!!.path, android.system.OsConstants.O_RDONLY, 0)
            try { android.system.Os.fsync(fd) } finally { android.system.Os.close(fd) }
        }
    }
}
