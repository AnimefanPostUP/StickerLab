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
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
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
    var tfv by remember { mutableStateOf(TextFieldValue(initial?.glsl ?: "")) }
    val glsl = tfv.text
    fun setCode(t: String) { tfv = TextFieldValue(t, TextRange(t.length)) }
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
                                onClick = { id = s.id; name = s.name; setCode(s.glsl); hlsl = s.hlsl; exposed = s.exposed.toSet(); seen = emptyList() },
                                label = { Text(s.name, fontSize = 11.sp, maxLines = 1) },
                                trailingIcon = { Icon(Icons.Filled.Close, "Delete from the library", Modifier.size(16.dp).clickable { library.remove(s.id) }) },
                            )
                        }
                    }
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("GLSL code", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        TextButton({ clipboard.getText()?.text?.let { setCode(it); hlsl = HlslTranslator.looksLikeHlsl(it); exposed = emptySet(); seen = emptyList(); if (name.isBlank()) name = "Imported shader" } }) {
                            Icon(Icons.Filled.ContentPaste, null, Modifier.size(14.dp)); Text(" Paste", fontSize = 12.sp)
                        }
                        TextButton({ setCode(""); exposed = emptySet(); seen = emptyList() }, enabled = glsl.isNotEmpty()) { Text("Clear", fontSize = 12.sp) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Language", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        FilterChip(!hlsl, { hlsl = false; exposed = emptySet(); seen = emptyList() }, label = { Text("GLSL (Shadertoy)", fontSize = 11.sp) })
                        FilterChip(hlsl, { hlsl = true; exposed = emptySet(); seen = emptyList() }, label = { Text("HLSL", fontSize = 11.sp) })
                    }
                    SnippetLibrary(hlsl, asFunction) { snip ->
                        val a = minOf(tfv.selection.start, tfv.selection.end).coerceIn(0, glsl.length)
                        val b = maxOf(tfv.selection.start, tfv.selection.end).coerceIn(0, glsl.length)
                        tfv = TextFieldValue(glsl.replaceRange(a, b, snip), TextRange(a + snip.length))
                    }
                    OutlinedTextField(
                        tfv, { v -> val old = glsl; tfv = v; if (!hlsl && HlslTranslator.looksLikeHlsl(v.text) && v.text.length - old.length > 20) hlsl = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 240.dp),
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

private class Snip(val label: String, val text: String, val info: String)
private class SnipGroup(val name: String, val items: List<Snip>)

private val GLSL_SNIPS = listOf(
    SnipGroup("Time", listOf(
        Snip("iTime", "iTime", "Seconds into the loop"),
        Snip("loop 0..1", "fract(iTime / uLoop)", "Position in the loop (declare uniform float uLoop)"),
        Snip("sin wave", "sin(iTime * 6.2831853)", "One sine cycle per second"),
        Snip("iFrame", "iFrame", "Frame number (60 fps)"),
        Snip("iTimeDelta", "iTimeDelta", "Seconds per frame"),
    )),
    SnipGroup("Position", listOf(
        Snip("uv", "vec2 uv = fragCoord / iResolution.xy;", "0..1 across the layer"),
        Snip("centered uv", "vec2 p = (fragCoord - 0.5 * iResolution.xy) / iResolution.y;", "Centered, aspect-correct"),
        Snip("iResolution", "iResolution.xy", "Layer size in pixels"),
        Snip("aspect", "(iResolution.x / iResolution.y)", "Width / height"),
        Snip("fragCoord", "fragCoord", "Pixel position"),
        Snip("iMouse", "iMouse.xy", "Mouse X / Y setting (needs Use mouse)"),
    )),
    SnipGroup("Texture", listOf(
        Snip("element", "texture(iChannel0, uv)", "The element's picture at uv"),
        Snip("element rgb", "texture(iChannel0, uv).rgb", "Picture color only"),
        Snip("element alpha", "texture(iChannel0, uv).a", "Picture alpha (shape)"),
        Snip("channel 1", "texture(iChannel1, uv)", "Second input (noise when unlinked)"),
        Snip("offset sample", "texture(iChannel0, uv + vec2(0.01, 0.0))", "Sample shifted sideways"),
        Snip("blur 4", "(texture(iChannel0, uv + vec2(1.,0.)/iResolution.xy) + texture(iChannel0, uv - vec2(1.,0.)/iResolution.xy) + texture(iChannel0, uv + vec2(0.,1.)/iResolution.xy) + texture(iChannel0, uv - vec2(0.,1.)/iResolution.xy)) * 0.25", "Cheap 4-tap blur"),
    )),
    SnipGroup("Settings", listOf(
        Snip("range", "uniform float uAmount; // @range 0 1 0.5 \"Amount\"\n", "Slider"),
        Snip("toggle", "uniform bool uOn; // @toggle on \"On\"\n", "On/off"),
        Snip("color", "uniform vec3 uTint; // @color FF8040 \"Tint\"\n", "Color picker"),
        Snip("choice", "uniform int uMode; // @choice \"A|B|C\" 0 \"Mode\"\n", "Dropdown"),
    )),
    SnipGroup("Helpers", listOf(
        Snip("PI", "3.14159265", "π"),
        Snip("hash", "float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }\n", "Random from a vec2"),
        Snip("rotate", "mat2 rot(float a) { float c = cos(a), s = sin(a); return mat2(c, -s, s, c); }\n", "2D rotation matrix"),
        Snip("luma", "dot(c.rgb, vec3(0.299, 0.587, 0.114))", "Brightness of a color c"),
        Snip("output", "fragColor = vec4(col, 1.0);", "Write the result"),
    )),
)

private val HLSL_SNIPS = listOf(
    SnipGroup("Time", listOf(
        Snip("time", "time", "Seconds into the loop (also Time, gTime, u_time)"),
        Snip("sin wave", "sin(time * 6.2831853)", "One sine cycle per second"),
    )),
    SnipGroup("Position", listOf(
        Snip("resolution", "resolution", "Layer size (float2)"),
        Snip("uv", "uv", "0..1 across the layer (the pixel shader's TEXCOORD0)"),
    )),
    SnipGroup("Texture", listOf(
        Snip("Texture2D", "Texture2D tex : register(t0);\nSamplerState smp : register(s0);\n", "Declare the element picture"),
        Snip("sample", "tex.Sample(smp, uv)", "Element picture at uv"),
        Snip("sample offset", "tex.Sample(smp, uv + float2(0.01, 0.0))", "Sample shifted sideways"),
    )),
    SnipGroup("Settings", listOf(
        Snip("range", "float uAmount; // @range 0 1 0.5 \"Amount\"\n", "Slider (inside a cbuffer)"),
        Snip("color", "float3 uTint; // @color FF8040 \"Tint\"\n", "Color picker (inside a cbuffer)"),
    )),
    SnipGroup("Helpers", listOf(
        Snip("PI", "3.14159265", "π"),
        Snip("frac hash", "frac(sin(dot(p, float2(127.1, 311.7))) * 43758.5453)", "Random from a float2 p"),
    )),
)

private val FN_SNIPS = listOf(
    SnipGroup("Inputs", listOf(
        Snip("@in range", "// @in amount 0 1 0.5 \"Amount\"\n", "Number input with range"),
        Snip("@in color", "// @in tint color FF8040 \"Tint\"\n", "Color input"),
        Snip("uv param", "float2 uv", "The pixel's place"),
        Snip("color param", "float4 color", "Starts as the element's color"),
    )),
    SnipGroup("Helpers", listOf(
        Snip("function", "float4 fx(float2 uv, float4 color) {\n    return color;\n}\n", "Skeleton: the last function is the node"),
        Snip("PI", "3.14159265", "π"),
        Snip("mix", "lerp(a, b, t)", "Blend a to b"),
        Snip("luma", "dot(color.rgb, float3(0.299, 0.587, 0.114))", "Brightness"),
    )),
)

/** A collapsible list of ready-made code pieces; tapping one inserts it at the code field's cursor. */
@Composable
private fun SnippetLibrary(hlsl: Boolean, asFunction: Boolean, insert: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var group by remember { mutableStateOf(0) }
    val groups = when {
        asFunction -> FN_SNIPS + GLSL_SNIPS.filter { it.name == "Time" || it.name == "Position" || it.name == "Texture" }
        hlsl -> HLSL_SNIPS
        else -> GLSL_SNIPS
    }
    val g = groups[group.coerceIn(0, groups.size - 1)]
    Column {
        TextButton({ open = !open }) { Text(if (open) "Snippets ▲" else "Snippets ▼", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
        if (open) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                groups.forEachIndexed { i, sg -> FilterChip(sg === g, { group = i }, label = { Text(sg.name, fontSize = 11.sp) }) }
            }
            Column(Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState())) {
                for (sn in g.items) Row(Modifier.fillMaxWidth().clickable { insert(sn.text) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(sn.label, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.4f))
                    Text(sn.info, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.6f))
                }
            }
        }
    }
}
