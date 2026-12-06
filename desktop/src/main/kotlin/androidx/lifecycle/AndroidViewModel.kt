package androidx.lifecycle

import android.app.Application

/** androidx.lifecycle.AndroidViewModel: a view model that knows the app. */
open class AndroidViewModel(private val application: Application) : ViewModel() {
    @Suppress("UNCHECKED_CAST")
    fun <T : Application> getApplication(): T = application as T
}
