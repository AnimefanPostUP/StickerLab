package android.content

import android.net.Uri

/**
 * android.content.Intent: on the desktop only "view" and "send" (share) are acted on, see
 * [DesktopHost.handle].
 */
open class Intent(var action: String? = null) {
    var type: String? = null
    var data: Uri? = null
    var flags: Int = 0
        private set
    private val extras = LinkedHashMap<String, Any?>()

    constructor(action: String?, uri: Uri?) : this(action) { data = uri }

    fun addFlags(f: Int) = apply { flags = flags or f }
    fun setFlags(f: Int) = apply { flags = f }
    fun setDataAndType(data: Uri?, type: String?) = apply { this.data = data; this.type = type }
    fun setType(type: String?) = apply { this.type = type }
    fun setAction(action: String?) = apply { this.action = action }
    fun setPackage(packageName: String?) = this
    fun putExtra(name: String, value: Any?) = apply { extras[name] = value }
    fun putExtra(name: String, value: String?) = apply { extras[name] = value }
    fun putExtra(name: String, value: Int) = apply { extras[name] = value }
    fun putExtra(name: String, value: Boolean) = apply { extras[name] = value }
    fun putExtra(name: String, value: Uri?) = apply { extras[name] = value }
    fun putParcelableArrayListExtra(name: String, value: ArrayList<Uri>?) = apply { extras[name] = value }
    fun putStringArrayListExtra(name: String, value: ArrayList<String>?) = apply { extras[name] = value }
    fun hasExtra(name: String) = name in extras
    fun getStringExtra(name: String): String? = extras[name] as? String
    fun getIntExtra(name: String, default: Int): Int = extras[name] as? Int ?: default
    fun getBooleanExtra(name: String, default: Boolean): Boolean = extras[name] as? Boolean ?: default
    @Suppress("UNCHECKED_CAST")
    fun <T> extra(name: String): T? = extras[name] as? T
    var clipData: Any? = null

    companion object {
        const val ACTION_MAIN = "android.intent.action.MAIN"
        const val ACTION_VIEW = "android.intent.action.VIEW"
        const val ACTION_SEND = "android.intent.action.SEND"
        const val ACTION_SEND_MULTIPLE = "android.intent.action.SEND_MULTIPLE"
        const val ACTION_CHOOSER = "android.intent.action.CHOOSER"
        const val ACTION_EDIT = "android.intent.action.EDIT"
        const val EXTRA_STREAM = "android.intent.extra.STREAM"
        const val EXTRA_TEXT = "android.intent.extra.TEXT"
        const val EXTRA_TITLE = "android.intent.extra.TITLE"
        const val EXTRA_SUBJECT = "android.intent.extra.SUBJECT"
        const val EXTRA_INTENT = "android.intent.extra.INTENT"
        const val CATEGORY_LAUNCHER = "android.intent.category.LAUNCHER"
        const val CATEGORY_OPENABLE = "android.intent.category.OPENABLE"
        const val FLAG_GRANT_READ_URI_PERMISSION = 0x1
        const val FLAG_GRANT_WRITE_URI_PERMISSION = 0x2
        const val FLAG_GRANT_PERSISTABLE_URI_PERMISSION = 0x40
        const val FLAG_ACTIVITY_NEW_TASK = 0x10000000

        @JvmStatic fun createChooser(target: Intent, title: CharSequence?): Intent =
            Intent(ACTION_CHOOSER).putExtra(EXTRA_INTENT, target).putExtra(EXTRA_TITLE, title?.toString())
    }
}

/**
 * What the desktop does where Android hands over to other apps: viewing opens the file in its
 * default app; sharing shows it in Explorer (to drag into a chat or mail). The desktop app sets
 * [toast] to show short messages in the window.
 */
object DesktopHost {
    @Volatile var toast: (String, Boolean) -> Unit = { msg, _ -> println(msg) }

    fun handle(intent: Intent) {
        val i = if (intent.action == Intent.ACTION_CHOOSER) intent.extra<Intent>(Intent.EXTRA_INTENT) ?: return else intent
        val uri = when (i.action) {
            Intent.ACTION_SEND -> i.extra<Uri>(Intent.EXTRA_STREAM)
            else -> i.data
        }
        val file = uri?.file
        when {
            file == null && uri != null -> open(uri)
            file == null -> {}
            i.action == Intent.ACTION_SEND -> reveal(file)
            else -> open(file)
        }
    }

    fun open(file: java.io.File) {
        runCatching { java.awt.Desktop.getDesktop().open(file) }.onFailure { reveal(file) }
    }

    fun open(uri: Uri) {
        runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(uri.toString())) }
    }

    /** Shows [file] selected in its folder (Explorer on Windows). */
    fun reveal(file: java.io.File) {
        val win = System.getProperty("os.name").orEmpty().startsWith("Windows")
        runCatching {
            if (win) ProcessBuilder("explorer.exe", "/select,", file.absolutePath).start()
            else java.awt.Desktop.getDesktop().open(file.parentFile)
        }
        toast("Saved to ${file.absolutePath}", false)
    }
}
