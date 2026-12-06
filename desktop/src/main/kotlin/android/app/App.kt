package android.app

import android.content.Context
import java.lang.management.ManagementFactory

/** android.app.Application: the desktop app's one context. */
open class Application : Context() {
    open fun onCreate() {}
}

/** android.app.ActivityManager: memory figures of the machine (and the JVM's own limit). */
class ActivityManager private constructor() {
    class MemoryInfo {
        @JvmField var availMem = 0L
        @JvmField var totalMem = 0L
        @JvmField var threshold = 0L
        @JvmField var lowMemory = false
    }

    fun getMemoryInfo(outInfo: MemoryInfo) {
        val os = ManagementFactory.getOperatingSystemMXBean() as? com.sun.management.OperatingSystemMXBean
        val free = os?.freeMemorySize ?: (512L shl 20)
        val total = os?.totalMemorySize ?: (4L shl 30)
        outInfo.availMem = free
        outInfo.totalMem = total
        outInfo.threshold = total / 16
        outInfo.lowMemory = free < outInfo.threshold
    }

    val memoryClass: Int get() = (Runtime.getRuntime().maxMemory() shr 20).toInt()
    val largeMemoryClass: Int get() = memoryClass
    val isLowRamDevice: Boolean get() = false

    companion object {
        val instance = ActivityManager()
    }
}
