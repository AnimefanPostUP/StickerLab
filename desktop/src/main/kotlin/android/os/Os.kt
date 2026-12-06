package android.os

import java.io.File

/** android.os.Build: the desktop reports the newest Android level the shared code checks for. */
object Build {
    @JvmField val FINGERPRINT = "desktop"
    @JvmField val MODEL = System.getProperty("os.name") ?: "Desktop"
    @JvmField val MANUFACTURER = System.getProperty("java.vendor") ?: "JVM"
    @JvmField val BRAND = "desktop"
    @JvmField val DEVICE = "desktop"
    @JvmField val PRODUCT = "desktop"
    @JvmField val HARDWARE = System.getProperty("os.arch") ?: ""

    object VERSION {
        @JvmField val SDK_INT = 36
        @JvmField val RELEASE = "16"
    }

    object VERSION_CODES {
        const val O = 26; const val P = 28; const val Q = 29; const val R = 30; const val S = 31; const val S_V2 = 32
        const val TIRAMISU = 33; const val UPSIDE_DOWN_CAKE = 34; const val VANILLA_ICE_CREAM = 35; const val BAKLAVA = 36
    }
}

/** android.os.Environment: the user's folders. */
object Environment {
    const val DIRECTORY_PICTURES = "Pictures"
    const val DIRECTORY_MOVIES = "Videos"
    const val DIRECTORY_DOWNLOADS = "Downloads"
    const val DIRECTORY_DOCUMENTS = "Documents"
    const val DIRECTORY_DCIM = "Pictures"

    @JvmStatic fun getExternalStoragePublicDirectory(type: String): File = File(System.getProperty("user.home"), type)
    @JvmStatic fun getExternalStorageDirectory(): File = File(System.getProperty("user.home"))
}

/** android.os.Debug: memory figures of the JVM. */
object Debug {
    class MemoryInfo {
        @JvmField var dalvikPss = 0
        @JvmField var nativePss = 0
        @JvmField var otherPss = 0
        val totalPss: Int get() = dalvikPss + nativePss + otherPss
        fun getMemoryStat(statName: String): String? = when (statName) {
            "summary.java-heap" -> dalvikPss.toString()
            "summary.native-heap" -> nativePss.toString()
            "summary.graphics" -> "0"
            "summary.total-pss" -> totalPss.toString()
            else -> null
        }
    }

    @JvmStatic fun getMemoryInfo(memoryInfo: MemoryInfo) {
        val rt = Runtime.getRuntime()
        memoryInfo.dalvikPss = ((rt.totalMemory() - rt.freeMemory()) / 1024).toInt()
        memoryInfo.nativePss = 0
    }

    @JvmStatic fun getNativeHeapAllocatedSize(): Long = 0L
}

/** android.os.Bundle (only as a placeholder). */
class Bundle

/** android.os.CancellationSignal */
class CancellationSignal {
    @Volatile var isCanceled = false
        private set
    fun cancel() { isCanceled = true }
}

/** android.os.SystemClock */
object SystemClock {
    @JvmStatic fun uptimeMillis(): Long = System.nanoTime() / 1_000_000
    @JvmStatic fun elapsedRealtime(): Long = System.nanoTime() / 1_000_000
    @JvmStatic fun elapsedRealtimeNanos(): Long = System.nanoTime()
}

/** android.os.Looper / Handler: posts to the UI thread (Swing). */
class Looper private constructor() {
    companion object {
        private val main = Looper()
        @JvmStatic fun getMainLooper(): Looper = main
        @JvmStatic fun myLooper(): Looper? = if (javax.swing.SwingUtilities.isEventDispatchThread()) main else null
    }
}

open class Handler(looper: Looper? = null) {
    fun post(r: Runnable): Boolean { javax.swing.SwingUtilities.invokeLater(r); return true }
    fun postDelayed(r: Runnable, delayMillis: Long): Boolean {
        javax.swing.Timer(delayMillis.toInt().coerceAtLeast(0)) { r.run() }.apply { isRepeats = false; start() }
        return true
    }
    fun removeCallbacksAndMessages(token: Any?) {}
}
