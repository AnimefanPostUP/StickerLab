package com.subspace.stickerlab.ui.common

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A text field being typed into, shown in the [TypingBar] above the keyboard. */
class TypingRequest(
    val label: String,
    val text: String,
    val singleLine: Boolean,
    val keyboardOptions: KeyboardOptions,
    val onChange: (String) -> Unit,
    /** Typing ended (Done, back, keyboard closed): e.g. one undo step. */
    val onDone: () -> Unit,
    /** The [HoverPanel] the field is in ([LocalTypingPanel]): it moves up over the keyboard. */
    val panel: Any? = null,
    /** The keyboard's action key or the check button was pressed (not: typing just ended); after [onDone]. */
    val onSubmit: () -> Unit = {},
)

/** Which field is typed into right now (null = none); one per screen. */
class TypingHost {
    var request by mutableStateOf<TypingRequest?>(null)
        internal set

    /** How much of the screen's bottom the bar and the keyboard cover (pixels). */
    var covered by androidx.compose.runtime.mutableIntStateOf(0)
        internal set

    /** Bumped when the field is tapped again while its bar is open: the bar takes the typing back. */
    internal var refocus by androidx.compose.runtime.mutableIntStateOf(0)

    fun close() {
        val r = request ?: return
        request = null
        r.onDone()
    }
}

/** The [HoverPanel] around a field. */
internal val LocalTypingPanel = staticCompositionLocalOf<Any?> { null }

/** The screen's [TypingHost] (null = fields are typed into in place, as usual). */
val LocalTypingHost = staticCompositionLocalOf<TypingHost?> { null }

/**
 * Typing into this field happens in the [TypingBar] right above the keyboard instead, which
 * would otherwise cover the field (the panels sit at the bottom): tapping the field opens the bar
 * with its text, every change goes to [onValueChange] as if typed here. Without a [TypingHost]
 * (e.g. in a dialog) the field works as usual.
 */
fun Modifier.typeAboveKeyboard(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onDone: () -> Unit = {},
    onSubmit: () -> Unit = {},
): Modifier = composed {
    val host = LocalTypingHost.current ?: return@composed Modifier
    val panel = LocalTypingPanel.current
    // the newest callbacks (the field's panel recomposes behind the keyboard while typing)
    val change by rememberUpdatedState(onValueChange)
    val done by rememberUpdatedState(onDone)
    val submit by rememberUpdatedState(onSubmit)
    val current by rememberUpdatedState(value)
    var mine by remember { mutableStateOf<TypingRequest?>(null) }
    // the field goes away (other element picked…): its bar too
    DisposableEffect(host) { onDispose { if (host.request != null && host.request === mine) host.close() } }
    Modifier.onFocusChanged { f ->
        if (!f.isFocused) return@onFocusChanged
        if (host.request != null && host.request === mine) { host.refocus++; return@onFocusChanged }
        val r = TypingRequest(label, current, singleLine, keyboardOptions, { change(it) }, { done() }, panel) { submit() }
        host.close()
        mine = r
        host.request = r
    }
}

/**
 * The input box above the keyboard: the field's name, its text (all of it selected: typing replaces it) and Done.
 * Put it last in the screen's root box (on top of everything); it is only there while typing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TypingBar(host: TypingHost, modifier: Modifier = Modifier) {
    val r = host.request ?: return
    val focus = LocalFocusManager.current
    val requester = remember(r) { FocusRequester() }
    var value by remember(r) { mutableStateOf(allSelected(r.text)) }
    fun finish() {
        host.close()
        focus.clearFocus()
    }
    fun submit() { finish(); r.onSubmit() }
    LaunchedEffect(r, host.refocus) { requester.requestFocus() }
    // the keyboard closed (back gesture, its own hide key): typing is over. Not on a short blink
    // of it while the typing moves from the field to this box.
    val ime = WindowInsets.isImeVisible
    var seenIme by remember(r) { mutableStateOf(false) }
    LaunchedEffect(ime) {
        if (ime) seenIme = true
        else if (seenIme) { kotlinx.coroutines.delay(300); finish() }
    }
    BackHandler { finish() }
    DisposableEffect(host) { onDispose { host.covered = 0 } }
    Surface(
        modifier = modifier.fillMaxWidth().imePadding().onGloballyPositioned { c -> host.covered = (c.findRootCoordinates().size.height - c.positionInRoot().y).toInt() },
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shadowElevation = 10.dp,
    ) {
        Row(Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                OutlinedTextField(
                    value, { v ->
                        val changed = v.text != value.text
                        value = v
                        if (changed) r.onChange(v.text)
                    },
                    label = { Text(r.label, fontSize = 11.sp, maxLines = 1) },
                    singleLine = r.singleLine, maxLines = if (r.singleLine) 1 else 4,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    keyboardOptions = r.keyboardOptions.copy(imeAction = if (!r.singleLine) ImeAction.Default else if (r.keyboardOptions.imeAction == ImeAction.Search) ImeAction.Search else ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }, onSearch = { submit() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(requester),
                )
            }
            FilledIconButton(onClick = { submit() }, modifier = Modifier.padding(start = 6.dp).size(40.dp)) {
                Icon(Icons.Filled.Check, "Done")
            }
        }
    }
}
