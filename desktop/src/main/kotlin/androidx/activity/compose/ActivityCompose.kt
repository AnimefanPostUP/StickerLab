package androidx.activity.compose

import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import javax.swing.JFileChooser
import javax.swing.SwingUtilities

/** A launcher that runs [contract]'s dialog and hands its result to [onResult]. */
class ManagedActivityResultLauncher<I, O> internal constructor(
    private val contract: ActivityResultContract<I, O>,
    private val onResult: () -> (O) -> Unit,
) : ActivityResultLauncher<I>() {
    override fun launch(input: I) {
        val run = { onResult()(contract.run(input)) }
        // after the click that launched it has been handled (as on Android)
        SwingUtilities.invokeLater(run)
    }
}

@Composable
fun <I, O> rememberLauncherForActivityResult(contract: ActivityResultContract<I, O>, onResult: (O) -> Unit): ManagedActivityResultLauncher<I, O> {
    val current = rememberUpdatedState(onResult)
    return remember(contract::class) { ManagedActivityResultLauncher(contract) { current.value } }
}

/**
 * Back navigation (Android's back gesture): on the desktop Esc or the mouse's back button; the
 * enabled handler added last gets it, as on Android ([BackDispatcher]).
 */
@Composable
fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    val current = rememberUpdatedState(onBack)
    val entry = remember { BackDispatcher.Entry { current.value() } }
    entry.enabled = enabled
    DisposableEffect(entry) {
        BackDispatcher.add(entry)
        onDispose { BackDispatcher.remove(entry) }
    }
}

object BackDispatcher {
    class Entry(val action: () -> Unit) { @Volatile var enabled = true }

    private val entries = ArrayList<Entry>()

    @Synchronized fun add(e: Entry) { entries += e }
    @Synchronized fun remove(e: Entry) { entries -= e }

    /** Goes back one step; false = nothing took it. */
    fun back(): Boolean {
        val e = synchronized(this) { entries.lastOrNull { it.enabled } } ?: return false
        e.action()
        return true
    }
}

/** The desktop's file dialogs (native ones on Windows). */
object DesktopDialogs {
    /** The app window (owner of the dialogs). */
    @Volatile var window: Frame? = null

    /** The folder the last dialog was in. */
    @Volatile private var lastDir: String? = null

    val IMAGES = listOf("png", "webp", "jpg", "jpeg", "gif", "bmp", "heic", "avif")

    fun extensionsOf(mimeTypes: Array<String>): List<String> = mimeTypes.flatMap { m ->
        when {
            m == "*/*" || m.isEmpty() -> emptyList()
            m.startsWith("image/") && m.endsWith("*") -> IMAGES
            m == "image/png" -> listOf("png")
            m == "image/webp" -> listOf("webp")
            m == "image/jpeg" -> listOf("jpg", "jpeg")
            m == "image/gif" -> listOf("gif")
            m.startsWith("font/") || m.contains("font") -> listOf("ttf", "otf")
            m == "application/zip" -> listOf("zip")
            else -> emptyList()
        }
    }.distinct()

    fun open(title: String, extensions: List<String>, multiple: Boolean): List<Uri> {
        val d = FileDialog(window, title, FileDialog.LOAD)
        d.isMultipleMode = multiple
        lastDir?.let { d.directory = it }
        // Windows takes the pattern as the file type filter; others use the name filter
        if (extensions.isNotEmpty()) {
            d.file = extensions.joinToString(";") { "*.$it" }
            d.setFilenameFilter { _, name -> extensions.any { name.endsWith(".$it", ignoreCase = true) } }
        }
        d.isVisible = true
        val files = d.files.orEmpty().toList()
        files.firstOrNull()?.parent?.let { lastDir = it }
        return files.map { Uri.fromFile(it) }
    }

    fun save(title: String, suggestedName: String): Uri? {
        val d = FileDialog(window, title, FileDialog.SAVE)
        lastDir?.let { d.directory = it }
        d.file = suggestedName
        d.isVisible = true
        val name = d.file ?: return null
        val dir = d.directory ?: return null
        lastDir = dir
        return Uri.fromFile(File(dir, name))
    }

    fun folder(title: String, start: Uri?): Uri? {
        val c = JFileChooser(start?.file ?: lastDir?.let(::File))
        c.dialogTitle = title
        c.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        if (c.showOpenDialog(window) != JFileChooser.APPROVE_OPTION) return null
        return c.selectedFile?.let { Uri.fromFile(it) }
    }
}
