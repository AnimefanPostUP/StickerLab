package com.subspace.stickerlab.ui.home

/** The home screen's search: every word of [query] is somewhere in one of [texts] (title, folder), case aside. */
internal fun found(query: String, vararg texts: String?): Boolean =
    query.split(' ').filter { it.isNotBlank() }.all { word -> texts.any { it?.contains(word, ignoreCase = true) == true } }
