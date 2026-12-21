package com.subspace.stickerlab.ui.editor

import android.os.Build
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.subspace.stickerlab.anim.CodeFn
import com.subspace.stickerlab.anim.HlslTranslator
import com.subspace.stickerlab.anim.ShaderImport
import com.subspace.stickerlab.anim.ShadertoyTranslator
import com.subspace.stickerlab.data.Ids
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ShaderDef
import com.subspace.stickerlab.data.ShaderLibrary

private const val FN_HELP = "A Code function: the last function is the node, its parameters are its inputs (float = number, float2 / float3 = vector, float4 = color, int / bool = number), what it returns is the output. " +
    "Name a float2 parameter uv to get the pixel's place; a float4 called color starts as the element's color. Describe an input with  // @in amount 0 1 0.5 \"Amount\"  (or  // @in tint color FF8040 \"Tint\") above the function. " +
    "Wired to other code functions they become one shader."

private const val HELP = "Paste the code of a Shadertoy \"Image\" shader (void mainImage), or HLSL: a pixel shader (returns SV_Target), optionally with its vertex shader. " +
    "iChannel0 (HLSL: the first Texture2D) is the element's picture, iTime follows the loop. " +
    "Settings: write  uniform float uSpeed; // @range 0 5 1 \"Speed\"  (also @toggle, @color, @choice; HLSL: the same comments on cbuffer members) or tick a constant below."

/**
 * Import a Shadertoy-style shader as an effect (docs/shader-import.md): paste the GLSL, see what
 * it exposes and whether the phone compiles it, choose constants to turn into settings, and add it
 * (optionally keeping it in the library). A saved shader loads back into the editor with its chip.
 */
@Composable
internal fun ShaderImportDialog(
    onAdd: (ShaderDef) -> Unit, onDismiss: () -> Unit,
    /** Edit this shader (a Shader node's) instead of importing a new one. */
    initial: ShaderDef? = null,
    /** The shader is for a Shader node: checked as the node's AGSL. */
    forNode: Boolean = false,
    /** A Code function node's code: its last function is the node ([CodeFn]) instead of a mainImage shader. */
    asFunction: Boolean = false,
    title: String = "Import a shader",
    addLabel: String = "Add",
) {
    val ctx = LocalContext.current
    val library = remember { ShaderLibrary.get(ctx) }
    val saved by library.entries.collectAsState()
    var id by remember { mutableStateOf(initial?.id ?: Ids.new("sh")) }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var glsl by remember { mutableStateOf(initial?.glsl ?: "") }
    var hlsl by remember { mutableStateOf(initial?.hlsl ?: false) }
    var exposed by remember { mutableStateOf(initial?.exposed?.toSet() ?: setOf<String>()) }
    var keep by remember { mutableStateOf(true) }
    val clipboard = LocalClipboardManager.current

    val fn = remember(glsl, hlsl, asFunction) { if (!asFunction || glsl.isBlank()) null else CodeFn.sig(ShaderDef("x", "x", glsl, emptyList(), hlsl)) }
    val tr = remember(glsl, exposed, hlsl, fn) {
        when {
            glsl.isBlank() -> null
            asFunction -> if (fn == null || fn.error != null) null else CodeFn.standalone(ShaderDef("x", "x", glsl, emptyList(), hlsl))
            else -> ShadertoyTranslator.translate(glsl, exposed.toList(), node = forNode, hlsl = hlsl)
        }
    }
    val compileError = remember(tr) {
        if (tr == null || tr.error != null) null
        else if (Build.VERSION.SDK_INT < 33) "Shaders need Android 13 or newer."
        else ShaderImport.check(tr.agsl)
    }
    // candidates stay listed while ticked (they leave the translation's list then)
    var seen by remember { mutableStateOf(listOf<com.subspace.stickerlab.anim.ShaderCandidate>()) }
    if (tr != null && tr.candidates.isNotEmpty()) {
        val merged = (seen + tr.candidates).distinctBy { it.name }
        if (merged.size != seen.size) seen = merged
    }
    val ready = tr != null && tr.error == null && compileError == null && (fn == null || fn.error == null)

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 6.dp, modifier = Modifier.padding(12.dp).fillMaxWidth().heightIn(max = 700.dp)) {
            Column(Modifier.padding(14.dp)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (asFunction) FN_HELP else HELP, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (saved.isNotEmpty()) {
                        Text("Your shaders", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (s in saved) AssistChip(
                                onClick = { id = s.id; name = s.name; glsl = s.glsl; hlsl = s.hlsl; exposed = s.exposed.toSet(); seen = emptyList() },
                                label = { Text(s.name, fontSize = 11.sp, maxLines = 1) },
                                trailingIcon = { Icon(Icons.Filled.Close, "Delete from the library", Modifier.size(16.dp).clickable { library.remove(s.id) }) },
                            )
                        }
                    }
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("GLSL code", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        TextButton({ clipboard.getText()?.text?.let { glsl = it; hlsl = HlslTranslator.looksLikeHlsl(it); exposed = emptySet(); seen = emptyList(); if (name.isBlank()) name = "Imported shader" } }) {
                            Icon(Icons.Filled.ContentPaste, null, Modifier.size(14.dp)); Text(" Paste", fontSize = 12.sp)
                        }
                        TextButton({ glsl = ""; exposed = emptySet(); seen = emptyList() }, enabled = glsl.isNotEmpty()) { Text("Clear", fontSize = 12.sp) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Language", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        FilterChip(!hlsl, { hlsl = false; exposed = emptySet(); seen = emptyList() }, label = { Text("GLSL (Shadertoy)", fontSize = 11.sp) })
                        FilterChip(hlsl, { hlsl = true; exposed = emptySet(); seen = emptyList() }, label = { Text("HLSL", fontSize = 11.sp) })
                    }
                    OutlinedTextField(
                        glsl, { glsl = it; exposed = exposed; if (!hlsl && HlslTranslator.looksLikeHlsl(it) && it.length - glsl.length > 20) hlsl = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 240.dp),
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp), keyboardOptions = KeyboardOptions.Default,
                        placeholder = { Text(if (hlsl) "float4 main(float2 uv : TEXCOORD0) : SV_Target { … }" else "void mainImage( out vec4 fragColor, in vec2 fragCoord ) { … }", fontSize = 11.sp) },
                    )
                    when {
                        fn?.error != null -> Text(fn.error, fontSize = 12.sp, color = Color(0xFFE5484D))
                        asFunction && tr != null && tr.error == null && compileError == null && fn != null ->
                            Text("Ready: " + CodeFn.summary(fn), fontSize = 12.sp, color = Color(0xFF2E9E5B))
                        tr == null -> {}
                        tr.error != null -> Text(tr.error, fontSize = 12.sp, color = Color(0xFFE5484D))
                        compileError != null -> Text("The phone's shader compiler says: $compileError", fontSize = 12.sp, color = Color(0xFFE5484D))
                        else -> {
                            val names = tr.params.filter { it.comp != 1 }.map { it.label.removeSuffix(" X") } + tr.colors.map { it.label }
                            Text(
                                "Ready. " + if (names.isEmpty()) "No settings of its own (loop length and result are always there)." else "Settings: " + names.joinToString(", "),
                                fontSize = 12.sp, color = Color(0xFF2E9E5B),
                            )
                            if (tr.usesInput) Text("Uses the element's picture (iChannel0): result starts as \"Keep element shape\".", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (tr != null) for (w in tr.warnings) Text(w, fontSize = 11.sp, color = Color(0xFFE5A100))
                    if (seen.isNotEmpty()) {
                        Text("Turn constants into settings", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        for (c in seen.take(24)) Row(
                            Modifier.fillMaxWidth().clickable { exposed = if (c.name in exposed) exposed - c.name else exposed + c.name },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(c.name in exposed, { exposed = if (it) exposed + c.name else exposed - c.name })
                            Text("${c.name} = ${c.value}", fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(keep, { keep = it })
                    Text("Keep in my shaders", fontSize = 12.sp, modifier = Modifier.weight(1f))
                    TextButton(onDismiss) { Text("Cancel") }
                    Button(
                        onClick = {
                            val def = ShaderDef(id, name.ifBlank { "Imported shader" }, glsl, exposed.filter { e -> seen.any { it.name == e } }, hlsl)
                            if (keep) library.save(def)
                            onAdd(def)
                        },
                        enabled = ready,
                    ) { Text(addLabel) }
                }
            }
        }
    }
}
