package android.content

import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Drawable
import android.graphics.drawable.VectorDrawable
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * android.content.Context on the desktop: one per app ([android.app.Application]); its folders
 * live in the user's app data (%APPDATA%\StickerLab on Windows), laid out as on Android
 * (files/projects/…), so a project folder can be copied between the two.
 */
open class Context {
    open val applicationContext: Context get() = this
    open val packageName: String get() = "com.subspace.stickerlab"

    open val dataDir: File get() = HOME
    open val filesDir: File get() = File(HOME, "files").apply { mkdirs() }
    open val cacheDir: File get() = File(HOME, "cache").apply { mkdirs() }
    open val noBackupFilesDir: File get() = File(HOME, "no_backup").apply { mkdirs() }
    fun getExternalFilesDir(type: String?): File = File(HOME, "external/" + (type ?: "")).apply { mkdirs() }
    fun getDir(name: String, mode: Int): File = File(HOME, "app_$name").apply { mkdirs() }

    open val contentResolver: ContentResolver get() = ContentResolver.instance
    open val packageManager: PackageManager get() = PackageManager.instance
    open val resources: Resources get() = Resources.instance

    fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
        prefs.getOrPut(name) { FileSharedPreferences(File(File(HOME, "shared_prefs").apply { mkdirs() }, "$name.properties")) }

    @Suppress("UNCHECKED_CAST")
    open fun <T> getSystemService(serviceClass: Class<T>): T? = when (serviceClass) {
        android.app.ActivityManager::class.java -> android.app.ActivityManager.instance as T
        else -> null
    }

    fun getSystemService(name: String): Any? = null

    private val callbacks = java.util.concurrent.CopyOnWriteArrayList<ComponentCallbacks>()
    fun registerComponentCallbacks(callback: ComponentCallbacks) { callbacks += callback }
    fun unregisterComponentCallbacks(callback: ComponentCallbacks) { callbacks -= callback }
    /** Tells the registered callbacks that memory runs short (e.g. the window was minimized). */
    fun trimMemory(level: Int) = callbacks.forEach { (it as? ComponentCallbacks2)?.onTrimMemory(level) }

    fun getDrawable(id: Int): Drawable? = VectorDrawable.load(id)
    fun getString(id: Int): String = Resources.instance.getString(id)
    fun getColor(id: Int): Int = 0xFF000000.toInt()

    open fun startActivity(intent: Intent) = DesktopHost.handle(intent)

    fun checkSelfPermission(permission: String): Int = PackageManager.PERMISSION_GRANTED

    companion object {
        const val MODE_PRIVATE = 0
        const val MODE_APPEND = 0x8000
        const val ACTIVITY_SERVICE = "activity"
        const val CLIPBOARD_SERVICE = "clipboard"

        /** The app's data folder (tests: a fresh one per test, see [useHome]). */
        val HOME: File get() = home ?: defaultHome

        private val defaultHome: File by lazy {
            System.getProperty("stickerlab.home")?.let { File(it) }
                ?: System.getenv("APPDATA")?.let { File(it, "StickerLab") }
                ?: File(System.getProperty("user.home"), ".stickerlab")
        }

        @Volatile private var home: File? = null

        /** Moves the data folder (unit tests). */
        fun useHome(dir: File?) { home = dir; prefs.clear() }

        private val prefs = ConcurrentHashMap<String, SharedPreferences>()
    }
}

open class ContextWrapper(private val base: Context) : Context() {
    override val applicationContext: Context get() = base.applicationContext
}

/** android.content.res.Resources (the few strings / drawables the shared code asks for). */
class Resources {
    val configuration = Configuration()
    val displayMetrics = android.util.DisplayMetrics()
    fun getString(id: Int): String = ""
    companion object { val instance = Resources() }
}

/** android.content.ComponentCallbacks / ComponentCallbacks2 */
interface ComponentCallbacks {
    fun onConfigurationChanged(newConfig: Configuration)
    @Deprecated("Deprecated in Java") fun onLowMemory()
}

interface ComponentCallbacks2 : ComponentCallbacks {
    fun onTrimMemory(level: Int)

    companion object {
        const val TRIM_MEMORY_RUNNING_MODERATE = 5
        const val TRIM_MEMORY_RUNNING_LOW = 10
        const val TRIM_MEMORY_RUNNING_CRITICAL = 15
        const val TRIM_MEMORY_UI_HIDDEN = 20
        const val TRIM_MEMORY_BACKGROUND = 40
        const val TRIM_MEMORY_MODERATE = 60
        const val TRIM_MEMORY_COMPLETE = 80
    }
}

/** android.content.ContentValues */
class ContentValues {
    private val values = LinkedHashMap<String, Any?>()
    fun put(key: String, value: String?) { values[key] = value }
    fun put(key: String, value: Int?) { values[key] = value }
    fun put(key: String, value: Long?) { values[key] = value }
    fun put(key: String, value: Boolean?) { values[key] = value }
    fun put(key: String, value: Float?) { values[key] = value }
    fun put(key: String, value: Double?) { values[key] = value }
    fun getAsString(key: String): String? = values[key]?.toString()
    fun getAsInteger(key: String): Int? = (values[key] as? Number)?.toInt() ?: values[key]?.toString()?.toIntOrNull()
    fun getAsLong(key: String): Long? = (values[key] as? Number)?.toLong() ?: values[key]?.toString()?.toLongOrNull()
    fun containsKey(key: String) = key in values
    fun remove(key: String) { values.remove(key) }
    fun size() = values.size
    fun keySet(): Set<String> = values.keys
}

/** android.content.ContentUris */
object ContentUris {
    @JvmStatic fun withAppendedId(contentUri: android.net.Uri, id: Long): android.net.Uri =
        android.net.Uri.withAppendedPath(contentUri, id.toString())
    @JvmStatic fun parseId(contentUri: android.net.Uri): Long = contentUri.lastPathSegment?.toLongOrNull() ?: -1L
}
