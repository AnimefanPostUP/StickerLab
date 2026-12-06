package android.net

import java.io.File
import java.net.URI

/**
 * android.net.Uri on the desktop: mostly file URIs (what the file dialogs pick, where exports go);
 * other schemes are kept as text.
 */
class Uri private constructor(private val text: String) : Comparable<Uri> {
    private val parsed: URI? by lazy { runCatching { URI(text) }.getOrNull() }

    val scheme: String? get() = parsed?.scheme ?: text.substringBefore(':', "").ifEmpty { null }
    val path: String? get() = if (isFile) file?.path else parsed?.path
    val lastPathSegment: String? get() = (if (isFile) file?.name else parsed?.path?.trimEnd('/')?.substringAfterLast('/'))?.ifEmpty { null }
    val pathSegments: List<String> get() = parsed?.path?.split('/')?.filter { it.isNotEmpty() }.orEmpty()
    val host: String? get() = parsed?.host
    val authority: String? get() = parsed?.authority
    val query: String? get() = parsed?.query
    val fragment: String? get() = parsed?.fragment
    val isAbsolute: Boolean get() = scheme != null
    val isRelative: Boolean get() = scheme == null

    fun getQueryParameter(key: String): String? =
        query?.split('&')?.map { it.split('=', limit = 2) }?.firstOrNull { it[0] == key }?.getOrNull(1)

    /** A file URI's file. */
    val isFile: Boolean get() = scheme.equals("file", ignoreCase = true)
    val file: File? get() = if (isFile) runCatching { File(parsed!!) }.getOrElse { File(text.removePrefix("file:").trimStart('/')) } else null

    fun buildUpon(): Builder = Builder().also { it.base = text }

    override fun toString() = text
    override fun equals(other: Any?) = other is Uri && other.text == text
    override fun hashCode() = text.hashCode()
    override fun compareTo(other: Uri) = text.compareTo(other.text)

    class Builder {
        internal var base = ""
        private val parts = ArrayList<String>()
        private val params = ArrayList<String>()
        private var scheme: String? = null
        private var authority: String? = null

        fun scheme(s: String?) = apply { scheme = s }
        fun authority(a: String?) = apply { authority = a }
        fun appendPath(p: String) = apply { parts += p }
        fun path(p: String) = apply { parts.clear(); parts += p.trim('/') }
        fun appendQueryParameter(k: String, v: String) = apply { params += "$k=$v" }
        fun build(): Uri {
            val head = if (scheme != null) "$scheme://${authority ?: ""}" else base
            val path = parts.joinToString("/") { it }.let { if (it.isEmpty()) "" else "/$it" }
            val q = if (params.isEmpty()) "" else "?" + params.joinToString("&")
            return Uri(head.trimEnd('/') + path + q)
        }
    }

    companion object {
        @JvmField val EMPTY = Uri("")

        @JvmStatic fun parse(uriString: String): Uri = Uri(uriString)
        @JvmStatic fun fromFile(file: File): Uri = Uri(file.absoluteFile.toURI().toString())
        @JvmStatic fun encode(s: String?): String? = s?.let { java.net.URLEncoder.encode(it, Charsets.UTF_8).replace("+", "%20") }
        @JvmStatic fun decode(s: String?): String? = s?.let { java.net.URLDecoder.decode(it, Charsets.UTF_8) }
        @JvmStatic fun withAppendedPath(baseUri: Uri, pathSegment: String): Uri = Uri(baseUri.text.trimEnd('/') + "/" + pathSegment)
    }
}
