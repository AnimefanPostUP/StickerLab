package androidx.core.content

import android.content.Context
import android.net.Uri
import java.io.File

/** androidx FileProvider: on the desktop a file is shared as itself. */
open class FileProvider {
    companion object {
        @JvmStatic fun getUriForFile(context: Context, authority: String, file: File): Uri = Uri.fromFile(file)
    }
}

/** androidx ContextCompat (the parts the shared code uses). */
object ContextCompat {
    @JvmStatic fun checkSelfPermission(context: Context, permission: String): Int = android.content.pm.PackageManager.PERMISSION_GRANTED
    @JvmStatic fun getDrawable(context: Context, id: Int) = context.getDrawable(id)
    @JvmStatic fun getColor(context: Context, id: Int) = context.getColor(id)
}

/** androidx IntentCompat */
object IntentCompat {
    @JvmStatic fun <T> getParcelableExtra(intent: android.content.Intent, name: String, clazz: Class<T>): T? = intent.extra(name)
    @JvmStatic fun <T> getParcelableArrayListExtra(intent: android.content.Intent, name: String, clazz: Class<T>): ArrayList<T>? = intent.extra(name)
}
