package android.util

/** android.util.Log: to the console (errors and warnings to stderr). */
object Log {
    const val VERBOSE = 2; const val DEBUG = 3; const val INFO = 4; const val WARN = 5; const val ERROR = 6

    /** Debug / verbose output only with -Dstickerlab.debug=true. */
    private val debug = System.getProperty("stickerlab.debug") == "true"

    private fun out(level: String, tag: String?, msg: String?, tr: Throwable? = null, err: Boolean = false): Int {
        val s = "$level/$tag: $msg"
        if (err) System.err.println(s) else println(s)
        tr?.printStackTrace()
        return 0
    }

    @JvmStatic fun v(tag: String?, msg: String): Int = if (debug) out("V", tag, msg) else 0
    @JvmStatic fun v(tag: String?, msg: String?, tr: Throwable?): Int = if (debug) out("V", tag, msg, tr) else 0
    @JvmStatic fun d(tag: String?, msg: String): Int = if (debug) out("D", tag, msg) else 0
    @JvmStatic fun d(tag: String?, msg: String?, tr: Throwable?): Int = if (debug) out("D", tag, msg, tr) else 0
    @JvmStatic fun i(tag: String?, msg: String): Int = out("I", tag, msg)
    @JvmStatic fun i(tag: String?, msg: String?, tr: Throwable?): Int = out("I", tag, msg, tr)
    @JvmStatic fun w(tag: String?, msg: String): Int = out("W", tag, msg, err = true)
    @JvmStatic fun w(tag: String?, msg: String?, tr: Throwable?): Int = out("W", tag, msg, tr, true)
    @JvmStatic fun w(tag: String?, tr: Throwable?): Int = out("W", tag, tr?.toString(), tr, true)
    @JvmStatic fun e(tag: String?, msg: String): Int = out("E", tag, msg, err = true)
    @JvmStatic fun e(tag: String?, msg: String?, tr: Throwable?): Int = out("E", tag, msg, tr, true)
    @JvmStatic fun isLoggable(tag: String?, level: Int) = level >= INFO || debug
    @JvmStatic fun getStackTraceString(tr: Throwable?): String = tr?.stackTraceToString() ?: ""
}

/** android.util.Size */
class Size(val width: Int, val height: Int) {
    override fun equals(other: Any?) = other is Size && other.width == width && other.height == height
    override fun hashCode() = width * 31 + height
    override fun toString() = "${width}x$height"
}

/** android.util.SizeF */
class SizeF(val width: Float, val height: Float)

/** android.util.LruCache (same contract: sizeOf / entryRemoved / create to override). */
open class LruCache<K : Any, V : Any>(private var maxSize: Int) {
    private val map = LinkedHashMap<K, V>(0, 0.75f, true)
    private var size = 0
    private var hits = 0
    private var misses = 0

    init { require(maxSize > 0) { "maxSize <= 0" } }

    fun get(key: K): V? {
        synchronized(this) { map[key]?.let { hits++; return it }; misses++ }
        val created = create(key) ?: return null
        synchronized(this) {
            val prev = map.put(key, created)
            if (prev != null) map[key] = prev else size += safeSizeOf(key, created)
        }
        trimToSize(maxSize)
        return created
    }

    fun put(key: K, value: V): V? {
        val prev: V?
        synchronized(this) {
            size += safeSizeOf(key, value)
            prev = map.put(key, value)
            if (prev != null) size -= safeSizeOf(key, prev)
        }
        if (prev != null) entryRemoved(false, key, prev, value)
        trimToSize(maxSize)
        return prev
    }

    open fun trimToSize(maxSize: Int) {
        while (true) {
            val k: K; val v: V
            synchronized(this) {
                if (size <= maxSize || map.isEmpty()) return
                val e = map.entries.iterator().next()
                k = e.key; v = e.value
                map.remove(k)
                size -= safeSizeOf(k, v)
            }
            entryRemoved(true, k, v, null)
        }
    }

    fun remove(key: K): V? {
        val prev = synchronized(this) { map.remove(key)?.also { size -= safeSizeOf(key, it) } }
        if (prev != null) entryRemoved(false, key, prev, null)
        return prev
    }

    fun resize(maxSize: Int) { synchronized(this) { this.maxSize = maxSize }; trimToSize(maxSize) }

    protected open fun entryRemoved(evicted: Boolean, key: K, oldValue: V, newValue: V?) {}
    protected open fun create(key: K): V? = null
    protected open fun sizeOf(key: K, value: V): Int = 1
    private fun safeSizeOf(key: K, value: V) = sizeOf(key, value).also { check(it >= 0) { "Negative size: $key=$value" } }

    fun evictAll() = trimToSize(-1)
    @Synchronized fun size() = size
    @Synchronized fun maxSize() = maxSize
    @Synchronized fun hitCount() = hits
    @Synchronized fun missCount() = misses
    @Synchronized fun snapshot(): Map<K, V> = LinkedHashMap(map)
}

/** android.util.DisplayMetrics (desktop: 1 px per dp unless the window says otherwise). */
class DisplayMetrics {
    @JvmField var density = 1f
    @JvmField var densityDpi = 160
    @JvmField var scaledDensity = 1f
    @JvmField var widthPixels = 1920
    @JvmField var heightPixels = 1080
}
