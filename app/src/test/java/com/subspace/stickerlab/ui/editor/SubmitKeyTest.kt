package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The keyboard's action key ends a search and does what a dialog's button does. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class SubmitKeyTest : RealEditor() {
    private fun field() = nodes().first { it.config.getOrNull(SemanticsActions.SetText) != null }
    private fun type(t: String) { field().config[SemanticsActions.SetText].action!!(AnnotatedString(t)); idle(10) }
    private fun key(): ImeAction { val n = field(); val a = n.config[SemanticsProperties.ImeAction]; n.config[SemanticsActions.OnImeAction].action!!(); idle(20); return a }

    @Test fun submits() {
        open(AnimDoc(elements = listOf(Element(id = "r", name = "Top", kind = ElementKind.SHAPE, mods = listOf(Effect.create(EffectType.GRAB_PASS).copy(id = "k", text = "Mine"))))))
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        repeat(100) { if (!vm.ui.value.loaded) idle(3) }; vm.select("r"); prefs.update { it.copy(panelHeightDp = 560) }; idle(20); settings()
        // a dialog: the key does what its button does
        click("Mine"); inMenu { type("Glass"); assertEquals(ImeAction.Done, key()) }
        assertEquals("Glass", vm.ui.value.doc.element("r")!!.mods.single().text)
        // a search: the key ends the typing, what was found stays
        click("Add an effect"); if (nodes().none { it.config.getOrNull(SemanticsActions.SetText) != null }) click("Search")
        type("movie old"); assertEquals(ImeAction.Search, key())
        find("Old film")
    }
}
