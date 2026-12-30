package com.subspace.stickerlab.ui.common

import android.os.SystemClock
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/** [text] with all of it selected: the next key typed replaces it. */
fun allSelected(text: String) = TextFieldValue(text, TextRange(0, text.length))

/**
 * A one-line text field for a name: getting the focus selects all of it, so typing replaces it at
 * once; another tap puts the cursor as usual. [open] = it takes the focus (and the keyboard opens)
 * as soon as it is there, for a dialog that asks for nothing else.
 */
@Composable
fun SelectAllField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    open: Boolean = false,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    /** The keyboard's action key: as the dialog's button (null = on to the next field). */
    onSubmit: (() -> Unit)? = null,
) {
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    // changed from outside
    if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
    var focused by remember { mutableStateOf(false) }
    // the tap that gives the focus also puts the cursor, right after it: that once is overruled
    var fresh by remember { mutableLongStateOf(-FRESH_MS) }
    val requester = remember { FocusRequester() }
    if (open) LaunchedEffect(Unit) { requester.requestFocus() }
    OutlinedTextField(
        field, { v ->
            if (v.text == field.text && SystemClock.uptimeMillis() - fresh < FRESH_MS) field = allSelected(v.text)
            else {
                val changed = v.text != field.text
                field = v
                if (changed) onValueChange(v.text)
            }
        },
        keyboardOptions = if (onSubmit != null) submitOptions() else androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Next),
        keyboardActions = if (onSubmit != null) submitActions(onSubmit) else androidx.compose.foundation.text.KeyboardActions.Default,
        singleLine = true, label = label, placeholder = placeholder, supportingText = supportingText, isError = isError,
        modifier = modifier.focusRequester(requester).onFocusChanged { f ->
            if (f.isFocused && !focused) { fresh = SystemClock.uptimeMillis(); field = allSelected(field.text) }
            if (!f.isFocused && focused) field = field.copy(selection = TextRange(field.text.length))
            focused = f.isFocused
        },
    )
}

/** How long after getting the focus a moved cursor still counts as that same tap. */
private const val FRESH_MS = 250L
