package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction

/**
 * What the keyboard's action key does in a one-line field: the keyboard goes, then [onSubmit] (e.g. what the dialog's button does).
 * With [submitOptions] of [ImeAction.Done] or [ImeAction.Search].
 */
@Composable
fun submitActions(onSubmit: () -> Unit = {}): KeyboardActions {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val submit by rememberUpdatedState(onSubmit)
    return remember(focus, keyboard) {
        val go = { keyboard?.hide(); focus.clearFocus(); submit() }
        KeyboardActions(onDone = { go() }, onSearch = { go() }, onGo = { go() }, onSend = { go() })
    }
}

/** [base] with a check mark (or for a [search] a magnifier) as the keyboard's action key. */
fun submitOptions(search: Boolean = false, base: KeyboardOptions = KeyboardOptions.Default): KeyboardOptions =
    base.copy(imeAction = if (search) ImeAction.Search else ImeAction.Done)
