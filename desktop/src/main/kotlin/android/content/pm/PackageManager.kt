package android.content.pm

import java.io.File

/** android.content.pm.PackageManager: this app's version; every permission is granted. */
class PackageManager private constructor() {
    fun getPackageInfo(packageName: String, flags: Int): PackageInfo = info
    fun getPackageInfo(packageName: String, flags: PackageInfoFlags): PackageInfo = info

    class PackageInfoFlags private constructor(val value: Long) {
        companion object { @JvmStatic fun of(value: Long) = PackageInfoFlags(value) }
    }

    companion object {
        const val PERMISSION_GRANTED = 0
        const val PERMISSION_DENIED = -1
        val instance = PackageManager()

        /** Version of the desktop build (set by the launcher), changed with each build of the jar. */
        private val info: PackageInfo by lazy {
            val jar = runCatching { File(PackageManager::class.java.protectionDomain.codeSource.location.toURI()) }.getOrNull()
            PackageInfo().apply {
                versionName = System.getProperty("stickerlab.version") ?: "desktop"
                longVersionCode = 4
                lastUpdateTime = jar?.lastModified() ?: 0L
                firstInstallTime = lastUpdateTime
            }
        }
    }
}

class PackageInfo {
    @JvmField var packageName = "com.subspace.stickerlab"
    @JvmField var versionName: String? = null
    @JvmField var lastUpdateTime = 0L
    @JvmField var firstInstallTime = 0L
    var longVersionCode: Long = 0L
    @Deprecated("") @JvmField var versionCode = 4
}
