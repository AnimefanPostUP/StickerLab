package android.content.res

/** android.content.res.Configuration (placeholder). */
class Configuration {
    @JvmField var orientation = ORIENTATION_LANDSCAPE
    @JvmField var screenWidthDp = 1280
    @JvmField var screenHeightDp = 800
    @JvmField var uiMode = 0
    companion object {
        const val ORIENTATION_PORTRAIT = 1
        const val ORIENTATION_LANDSCAPE = 2
        const val UI_MODE_NIGHT_MASK = 0x30
        const val UI_MODE_NIGHT_YES = 0x20
    }
}
