package android.content

import java.io.File
import java.util.Properties

/** android.content.SharedPreferences */
interface SharedPreferences {
    val all: Map<String, *>
    fun getString(key: String, defValue: String?): String?
    fun getStringSet(key: String, defValues: Set<String>?): Set<String>?
    fun getInt(key: String, defValue: Int): Int
    fun getLong(key: String, defValue: Long): Long
    fun getFloat(key: String, defValue: Float): Float
    fun getBoolean(key: String, defValue: Boolean): Boolean
    fun contains(key: String): Boolean
    fun edit(): Editor
    fun registerOnSharedPreferenceChangeListener(listener: OnSharedPreferenceChangeListener) {}
    fun unregisterOnSharedPreferenceChangeListener(listener: OnSharedPreferenceChangeListener) {}

    fun interface OnSharedPreferenceChangeListener {
        fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences, key: String?)
    }

    interface Editor {
        fun putString(key: String, value: String?): Editor
        fun putStringSet(key: String, values: Set<String>?): Editor
        fun putInt(key: String, value: Int): Editor
        fun putLong(key: String, value: Long): Editor
        fun putFloat(key: String, value: Float): Editor
        fun putBoolean(key: String, value: Boolean): Editor
        fun remove(key: String): Editor
        fun clear(): Editor
        fun commit(): Boolean
        fun apply()
    }
}

/** Preferences kept in a properties file (values typed by a prefix). */
internal class FileSharedPreferences(private val file: File) : SharedPreferences {
    private val map = HashMap<String, Any>()

    init {
        runCatching {
            if (file.isFile) Properties().apply { file.inputStream().use { load(it) } }.forEach { (k, v) ->
                val s = v.toString()
                val value: Any? = when (s.take(2)) {
                    "s:" -> s.drop(2)
                    "i:" -> s.drop(2).toIntOrNull()
                    "l:" -> s.drop(2).toLongOrNull()
                    "f:" -> s.drop(2).toFloatOrNull()
                    "b:" -> s.drop(2).toBooleanStrictOrNull()
                    "S:" -> s.drop(2).split('\u0001').filter { it.isNotEmpty() }.toSet()
                    else -> null
                }
                if (value != null) map[k.toString()] = value
            }
        }
    }

    override val all: Map<String, *> get() = synchronized(map) { HashMap(map) }
    private inline fun <reified T> get(key: String, def: T): T = synchronized(map) { map[key] as? T ?: def }
    override fun getString(key: String, defValue: String?): String? = synchronized(map) { map[key] as? String ?: defValue }
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: Set<String>?): Set<String>? = synchronized(map) { map[key] as? Set<String> ?: defValues }
    override fun getInt(key: String, defValue: Int) = get(key, defValue)
    override fun getLong(key: String, defValue: Long) = get(key, defValue)
    override fun getFloat(key: String, defValue: Float) = get(key, defValue)
    override fun getBoolean(key: String, defValue: Boolean) = get(key, defValue)
    override fun contains(key: String) = synchronized(map) { key in map }

    private fun save() {
        val p = Properties()
        synchronized(map) {
            map.forEach { (k, v) ->
                p[k] = when (v) {
                    is String -> "s:$v"; is Int -> "i:$v"; is Long -> "l:$v"; is Float -> "f:$v"; is Boolean -> "b:$v"
                    is Set<*> -> "S:" + v.joinToString("\u0001")
                    else -> return@forEach
                }
            }
        }
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.path + ".tmp")
            tmp.outputStream().use { p.store(it, null) }
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        }
    }

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val changes = LinkedHashMap<String, Any?>()
        private var clear = false
        override fun putString(key: String, value: String?) = apply { changes[key] = value }
        override fun putStringSet(key: String, values: Set<String>?) = apply { changes[key] = values?.toSet() }
        override fun putInt(key: String, value: Int) = apply { changes[key] = value }
        override fun putLong(key: String, value: Long) = apply { changes[key] = value }
        override fun putFloat(key: String, value: Float) = apply { changes[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { changes[key] = value }
        override fun remove(key: String) = apply { changes[key] = null }
        override fun clear() = apply { clear = true }
        override fun commit(): Boolean {
            synchronized(map) {
                if (clear) map.clear()
                changes.forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
            }
            save()
            return true
        }
        override fun apply() { commit() }
    }
}
