package android.hardware

/** android.hardware.HardwareBuffer: graphics memory does not exist on the desktop build (CPU drawing). */
class HardwareBuffer private constructor() : AutoCloseable {
    override fun close() {}
    val isClosed: Boolean get() = true

    companion object {
        const val RGBA_8888 = 1
        const val USAGE_GPU_SAMPLED_IMAGE = 0x100L
        const val USAGE_GPU_COLOR_OUTPUT = 0x200L
        const val USAGE_CPU_READ_RARELY = 2L
        @JvmStatic fun create(width: Int, height: Int, format: Int, layers: Int, usage: Long): HardwareBuffer =
            throw UnsupportedOperationException("No hardware buffers on the desktop")
    }
}

class SyncFence private constructor() : AutoCloseable {
    fun await(timeout: java.time.Duration) = true
    fun awaitForever() = true
    override fun close() {}
}
