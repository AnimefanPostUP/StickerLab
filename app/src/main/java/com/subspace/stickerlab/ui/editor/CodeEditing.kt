package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Undo / redo of the code field: snapshots of its text and cursor. Typing in a quick run is one
 * step (a pause, or a paste / snippet / clear, starts the next one).
 */
internal class CodeHistory {
    private val undo = ArrayList<TextFieldValue>()
    private val redo = ArrayList<TextFieldValue>()
    private var lastAt = 0L
    private var rev by mutableIntStateOf(0)

    val canUndo: Boolean get() { rev; return undo.isNotEmpty() }
    val canRedo: Boolean get() { rev; return redo.isNotEmpty() }

    /** [before] is about to be replaced by new text; [boundary] = never merged with the typing before it. */
    fun record(before: TextFieldValue, boundary: Boolean) {
        val now = System.currentTimeMillis()
        if (boundary || undo.isEmpty() || now - lastAt > 900) {
            undo.add(before)
            if (undo.size > 200) undo.removeAt(0)
        }
        lastAt = if (boundary) 0L else now
        redo.clear()
        rev++
    }

    fun undo(current: TextFieldValue): TextFieldValue? {
        val p = undo.removeLastOrNull() ?: return null
        redo.add(current); lastAt = 0L; rev++
        return p
    }

    fun redo(current: TextFieldValue): TextFieldValue? {
        val n = redo.removeLastOrNull() ?: return null
        undo.add(current); lastAt = 0L; rev++
        return n
    }

    fun clear() { undo.clear(); redo.clear(); rev++ }
}

/** What the code means to the app, for the colors and the "recognized" strip. */
internal object CodeWords {
    val KEYWORDS = setOf(
        "if", "else", "for", "while", "do", "return", "break", "continue", "discard", "struct", "const", "uniform", "in", "out", "inout",
        "varying", "attribute", "precision", "highp", "mediump", "lowp", "void", "cbuffer", "register", "static", "switch", "case", "default",
        "true", "false", "layout", "flat", "define", "ifdef", "ifndef", "endif", "else", "elif", "undef",
    )
    val TYPES = setOf(
        "float", "int", "uint", "bool", "half", "double", "vec2", "vec3", "vec4", "ivec2", "ivec3", "ivec4", "bvec2", "bvec3", "bvec4",
        "mat2", "mat3", "mat4", "float2", "float3", "float4", "int2", "int3", "int4", "half2", "half3", "half4", "float2x2", "float3x3", "float4x4",
        "sampler2D", "Texture2D", "SamplerState", "shader",
    )
    val BUILTINS = setOf(
        "radians", "degrees", "sin", "cos", "tan", "asin", "acos", "atan", "atan2", "sinh", "cosh", "tanh", "pow", "exp", "log", "exp2", "log2",
        "sqrt", "inversesqrt", "rsqrt", "abs", "sign", "floor", "ceil", "fract", "frac", "mod", "fmod", "min", "max", "clamp", "saturate", "mix", "lerp",
        "step", "smoothstep", "length", "distance", "dot", "cross", "normalize", "reflect", "refract", "faceforward", "round", "trunc",
        "texture", "texture2D", "texelFetch", "textureLod", "tex2D", "Sample", "SampleLevel", "Load", "mul", "transpose", "determinant", "inverse",
        "dFdx", "dFdy", "fwidth", "ddx", "ddy", "any", "all", "not", "lessThan", "greaterThan", "equal", "sincos",
    )

    /** App-provided names → what they are. */
    val INPUTS = mapOf(
        "iTime" to "seconds into the loop", "iResolution" to "layer size (px)", "iMouse" to "mouse X / Y setting",
        "iFrame" to "frame number (60 fps)", "iFrameRate" to "frames per second (60)", "iSampleRate" to "audio rate (unused)", "iTimeDelta" to "seconds per frame", "iDate" to "date from iTime",
        "iChannel0" to "the element's picture", "iChannel1" to "input 1 (noise if unlinked)", "iChannel2" to "input 2 (noise if unlinked)",
        "iChannel3" to "input 3 (noise if unlinked)", "fragCoord" to "pixel position", "fragColor" to "the result color",
        "gl_FragCoord" to "pixel position", "time" to "seconds into the loop", "Time" to "seconds into the loop", "gTime" to "seconds into the loop",
        "u_time" to "seconds into the loop", "resolution" to "layer size (px)", "screenSize" to "layer size (px)",
    )
    /** Parameter names a Code function node reads from the pixel. */
    val FN_INPUTS = mapOf("uv" to "the pixel's place (0..1)", "color" to "the element's color", "col" to "the element's color")

    private val DECL = Regex("""\b(?:float|int|bool|half|vec[234]|float[234]|int[234]|half[234]|mat[234]|void|uint)\s+([A-Za-z_]\w*)\s*\(""")
    private val UNIFORM = Regex("""\buniform\s+\w+\s+([A-Za-z_]\w*)""")
    private val IN_DIRECTIVE = Regex("""@in\s+([A-Za-z_]\w*)""")
    private val MEMBER = Regex("""^\s*(?:float|int|bool|half|vec[234]|float[234])\s+([A-Za-z_]\w*)\s*;\s*//\s*@""", RegexOption.MULTILINE)

    /** Functions the code declares, in order. */
    fun functions(code: String): List<String> = DECL.findAll(code).map { it.groupValues[1] }.toList()

    /** Names that are settings: uniforms, `@in` inputs, annotated cbuffer members. */
    fun settings(code: String): List<String> =
        (UNIFORM.findAll(code).map { it.groupValues[1] } + IN_DIRECTIVE.findAll(code).map { it.groupValues[1] } + MEMBER.findAll(code).map { it.groupValues[1] })
            .distinct().toList()
}

private class Palette(dark: Boolean) {
    val keyword = if (dark) Color(0xFFC678DD) else Color(0xFF8E24AA)
    val type = if (dark) Color(0xFF56B6C2) else Color(0xFF00796B)
    val builtin = if (dark) Color(0xFF61AFEF) else Color(0xFF1565C0)
    val number = if (dark) Color(0xFFD19A66) else Color(0xFFE65100)
    val comment = if (dark) Color(0xFF7F8794) else Color(0xFF78909C)
    val preproc = if (dark) Color(0xFFE06C75) else Color(0xFFC2185B)
    val input = if (dark) Color(0xFFE5C07B) else Color(0xFF9A5B00)
    val setting = if (dark) Color(0xFF98C379) else Color(0xFF2E7D32)
    val userFn = if (dark) Color(0xFFEBCB8B) else Color(0xFF6D4C41)
    val directive = if (dark) Color(0xFF7FDBCA) else Color(0xFF00897B)
    val error = if (dark) Color(0xFFFF6B6B) else Color(0xFFD32F2F)
    val brackets = if (dark) listOf(Color(0xFFE5C07B), Color(0xFFC678DD), Color(0xFF56B6C2), Color(0xFF98C379))
    else listOf(Color(0xFFB26A00), Color(0xFF8E24AA), Color(0xFF00838F), Color(0xFF388E3C))
    val inputBg = input.copy(alpha = 0.16f)
    val matchBg = if (dark) Color(0x55FFFFFF) else Color(0x55000000)
}

/** The Color a kind of word gets (also used by the chips under the field). */
@Composable
internal fun codeColors(): CodeKindColors {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val p = Palette(dark)
    return CodeKindColors(p.input, p.setting, p.userFn, p.builtin, p.type)
}

internal class CodeKindColors(val input: Color, val setting: Color, val fn: Color, val builtin: Color, val type: Color)

/**
 * Colors the code as it is typed: keywords, types, the library's functions, numbers, comments,
 * preprocessor lines, the names the app provides (iTime, iChannel0 … with a tint), the code's own
 * settings and functions, and brackets by depth (a bracket without a partner is red; the partner
 * of the one at the cursor is lit). The text itself is never changed.
 */
internal class CodeTransformation(private val dark: Boolean, private val cursor: Int) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText = TransformedText(highlight(text.text), OffsetMapping.Identity)

    private fun highlight(code: String): AnnotatedString {
        val p = Palette(dark)
        val settings = CodeWords.settings(code).toSet()
        val fns = CodeWords.functions(code).toSet()
        val spans = ArrayList<Triple<Int, Int, SpanStyle>>()
        fun add(a: Int, b: Int, st: SpanStyle) { if (b > a) spans.add(Triple(a, b, st)) }

        val open = ArrayList<Int>()          // indexes of the open brackets
        val partner = HashMap<Int, Int>()    // bracket index → its partner
        val depthOf = HashMap<Int, Int>()
        val stray = HashSet<Int>()
        val n = code.length
        var i = 0
        while (i < n) {
            val c = code[i]
            when {
                c == '/' && i + 1 < n && code[i + 1] == '/' -> {
                    var e = code.indexOf('\n', i); if (e < 0) e = n
                    add(i, e, SpanStyle(color = p.comment))
                    // the @in / @range … words of a setting's comment
                    var k = code.indexOf('@', i)
                    while (k in 0 until e) {
                        var m = k + 1; while (m < e && code[m].isLetter()) m++
                        add(k, m, SpanStyle(color = p.directive, fontWeight = FontWeight.Bold)); k = code.indexOf('@', m)
                    }
                    i = e
                }
                c == '/' && i + 1 < n && code[i + 1] == '*' -> {
                    var e = code.indexOf("*/", i + 2); e = if (e < 0) n else e + 2
                    add(i, e, SpanStyle(color = p.comment)); i = e
                }
                c == '#' -> {
                    var e = code.indexOf('\n', i); if (e < 0) e = n
                    add(i, e, SpanStyle(color = p.preproc)); i = e
                }
                c.isDigit() || (c == '.' && i + 1 < n && code[i + 1].isDigit()) -> {
                    var e = i + 1
                    while (e < n && (code[e].isLetterOrDigit() || code[e] == '.' || ((code[e] == '+' || code[e] == '-') && (code[e - 1] == 'e' || code[e - 1] == 'E') && !code.startsWith("0x", i)))) e++
                    add(i, e, SpanStyle(color = p.number)); i = e
                }
                c.isLetter() || c == '_' -> {
                    var e = i + 1; while (e < n && (code[e].isLetterOrDigit() || code[e] == '_')) e++
                    val w = code.substring(i, e)
                    var q = e; while (q < n && (code[q] == ' ' || code[q] == '\t')) q++
                    val call = q < n && code[q] == '('
                    val st = when {
                        w in CodeWords.INPUTS -> SpanStyle(color = p.input, fontWeight = FontWeight.SemiBold, background = p.inputBg)
                        w in settings -> SpanStyle(color = p.setting, fontWeight = FontWeight.SemiBold)
                        w in fns -> SpanStyle(color = p.userFn, fontWeight = FontWeight.SemiBold)
                        w in CodeWords.KEYWORDS -> SpanStyle(color = p.keyword)
                        w in CodeWords.TYPES -> SpanStyle(color = p.type)
                        w in CodeWords.BUILTINS && call -> SpanStyle(color = p.builtin)
                        else -> null
                    }
                    if (st != null) add(i, e, st)
                    i = e
                }
                c == '(' || c == '[' || c == '{' -> { depthOf[i] = open.size; open.add(i); i++ }
                c == ')' || c == ']' || c == '}' -> {
                    val o = open.lastOrNull()
                    val want = when (c) { ')' -> '('; ']' -> '['; else -> '{' }
                    if (o != null && code[o] == want) {
                        open.removeAt(open.size - 1); partner[o] = i; partner[i] = o; depthOf[i] = depthOf[o] ?: 0
                    } else stray.add(i)
                    i++
                }
                else -> i++
            }
        }
        stray.addAll(open)
        // brackets: by depth, red when alone
        for ((idx, d) in depthOf) {
            if (idx in stray) add(idx, idx + 1, SpanStyle(color = p.error, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline))
            else add(idx, idx + 1, SpanStyle(color = p.brackets[d % p.brackets.size], fontWeight = FontWeight.Bold))
        }
        // the bracket at the cursor and its partner
        for (at in intArrayOf(cursor - 1, cursor)) {
            val m = partner[at] ?: continue
            add(at, at + 1, SpanStyle(background = p.matchBg)); add(m, m + 1, SpanStyle(background = p.matchBg)); break
        }
        // later spans win over earlier ones where they overlap: comments first, brackets last
        return AnnotatedString.Builder(code).apply { for ((a, b, st) in spans) addStyle(st, a, b) }.toAnnotatedString()
    }
}

/** Brackets left open / closed too often, per kind: "{ missing }" … or null when all pair up. */
internal fun bracketProblem(code: String): String? {
    val st = ArrayList<Char>()
    var i = 0
    while (i < code.length) {
        val c = code[i]
        if (c == '/' && i + 1 < code.length && code[i + 1] == '/') { i = code.indexOf('\n', i).let { if (it < 0) code.length else it }; continue }
        if (c == '/' && i + 1 < code.length && code[i + 1] == '*') { i = code.indexOf("*/", i + 2).let { if (it < 0) code.length else it + 2 }; continue }
        when (c) {
            '(', '[', '{' -> st.add(c)
            ')', ']', '}' -> {
                val want = when (c) { ')' -> '('; ']' -> '['; else -> '{' }
                if (st.lastOrNull() == want) st.removeAt(st.size - 1) else return "Extra $c"
            }
        }
        i++
    }
    return st.lastOrNull()?.let { "Missing " + when (it) { '(' -> ")"; '[' -> "]"; else -> "}" } }
}

/**
 * Under the code: what the app recognized in it. The names it provides (iTime …), the code's own
 * settings and functions (the last function of a Code node is the node), the cursor's place and
 * whether the brackets pair up. A chip is the same color as the word in the code.
 */
@Composable
internal fun CodeIndicators(code: String, cursor: Int, asFunction: Boolean, nodeFn: String?) {
    val k = codeColors()
    val used = remember(code) {
        val ids = Regex("""[A-Za-z_]\w*""").findAll(code).map { it.value }.toSet()
        (CodeWords.INPUTS.keys.filter { it in ids } + if (asFunction) CodeWords.FN_INPUTS.keys.filter { it in ids } else emptyList()).distinct()
    }
    val settings = remember(code) { CodeWords.settings(code) }
    val fns = remember(code) { CodeWords.functions(code) }
    val problem = remember(code) { bracketProblem(code) }
    val before = code.substring(0, cursor.coerceIn(0, code.length))
    val line = before.count { it == '\n' } + 1
    val col = before.length - (before.lastIndexOf('\n') + 1) + 1
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Ln $line, Col $col", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${code.count { it == '\n' } + 1} lines", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (problem == null) Text("Brackets pair up", fontSize = 10.sp, color = k.setting)
            else Text(problem, fontSize = 10.sp, color = Color(0xFFE5484D), fontWeight = FontWeight.SemiBold)
        }
        if (used.isNotEmpty()) ChipRow("Provided") {
            for (w in used) Chip(w, CodeWords.INPUTS[w] ?: CodeWords.FN_INPUTS[w] ?: "", k.input)
        }
        if (settings.isNotEmpty()) ChipRow("Settings") { for (w in settings) Chip(w, "a setting of the effect", k.setting) }
        if (fns.isNotEmpty()) ChipRow("Functions") {
            for (w in fns) Chip(w + "()", if (asFunction && w == nodeFn) "the node" else "", k.fn, strong = asFunction && w == nodeFn)
        }
    }
}

@Composable
private fun ChipRow(title: String, content: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 2.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) { content() }
    }
}

@Composable
private fun Chip(name: String, info: String, color: Color, strong: Boolean = false) {
    Row(
        Modifier.background(color.copy(alpha = if (strong) 0.28f else 0.14f), RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.size(6.dp).background(color, CircleShape))
        Text(name, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1)
        if (info.isNotEmpty()) Text(info, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}
