package com.subspace.stickerlab.ui.common

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.platform.LocalContext

/**
 * Which foldouts, effect cards and list rows are open, by key. Kept in one place (not in the
 * composables) so it survives switching tabs and elements, adding / moving / deleting effects and
 * restarting the app. Keys name what they fold, e.g. "transform", "fx/<element>/<effect>".
 */
object Folds {
    private const val MAX = 400
    private val open = mutableStateMapOf<String, Boolean>()
    private val index = mutableStateMapOf<String, Int>()
    private var prefs: SharedPreferences? = null

    /** Loads the saved states once (call from any composable that reads them). */
    @Composable
    fun Init() {
        if (prefs != null) return
        val p = LocalContext.current.applicationContext.getSharedPreferences("folds", Context.MODE_PRIVATE)
        prefs = p
        // old entries of deleted elements pile up: past the cap, start over
        if (p.all.size > MAX) p.edit().clear().apply()
        p.all.forEach { (k, v) ->
            when (v) {
                is Boolean -> open[k] = v
                is Int -> index[k] = v
            }
        }
    }

    /** The panel being composed (set around a tab's content): the folds read in it are remembered for [collapse]. */
    var scope: String? = null
    private val scoped = HashMap<String, MutableSet<String>>()

    fun isOpen(key: String, default: Boolean = true): Boolean {
        scope?.let { sc -> scoped.getOrPut(sc) { HashSet() }.add(key) }
        return open[key] ?: default
    }

    /** Folds up every foldout seen in the panel [scope] (e.g. holding its tab). */
    fun collapse(scope: String) {
        val keys = scoped[scope] ?: return
        val e = prefs?.edit()
        keys.forEach { k -> open[k] = false; e?.putBoolean(k, false) }
        e?.apply()
    }

    fun set(key: String, value: Boolean) {
        open[key] = value
        prefs?.edit()?.putBoolean(key, value)?.apply()
    }

    fun toggle(key: String, default: Boolean = true) = set(key, !isOpen(key, default))

    /** The open row of a list (e.g. a path point), -1 = none. */
    fun openIndex(key: String, default: Int = 0): Int = index[key] ?: default

    fun setIndex(key: String, value: Int) {
        index[key] = value
        prefs?.edit()?.putInt(key, value)?.apply()
    }
}
