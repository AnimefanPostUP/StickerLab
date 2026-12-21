package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ShaderColor
import com.subspace.stickerlab.data.ShaderParam
import kotlin.math.abs
import kotlin.math.pow

/** A number in the source the user may turn into a setting (`#define X 1.5`, `const float X = 1.5;`). */
internal class ShaderCandidate(val name: String, val value: Float)

/** The AGSL for a pasted shader and what it exposes; [error] set = [agsl] is not usable. */
internal class ShaderTranslation(
    val agsl: String,
    val params: List<ShaderParam>,
    val colors: List<ShaderColor>,
    val usesInput: Boolean,
    val usesMouse: Boolean,
    val candidates: List<ShaderCandidate>,
    val warnings: List<String>,
    val error: String?,
)

/**
 * Shadertoy / GLSL ES image shader → AGSL (docs/shader-import.md). AGSL has no preprocessor, no
 * `while`, no bool uniforms, no `%`, no array constructors, constant-only global initializers and
 * a smaller library, so the source is preprocessed here and rewritten. Shadertoy's inputs are
 * provided: `iResolution`, `iTime`, `iFrame`, `iMouse`, `iDate`, and `iChannel0` = the element's
 * picture (the other channels are noise).
 *
 * Settings come from `uniform` declarations (float, int, bool, vec2, vec3 / vec4 = color), with an
 * optional comment: `// @range min max default "Label"`, `// @toggle on "Label"`,
 * `// @color FF8040 "Label"`, `// @choice "A|B|C" default "Label"`; and from the constants the user
 * chose in [exposed].
 */
internal object ShadertoyTranslator {
    private class Fail(msg: String) : RuntimeException(msg)

    private val FIXED_UNIFORMS = setOf(
        "iResolution", "iTime", "iTimeDelta", "iFrame", "iFrameRate", "iMouse", "iDate", "iChannelTime", "iChannelResolution", "iSampleRate",
        "iChannel0", "iChannel1", "iChannel2", "iChannel3", "content",
    )

    /** Words AGSL reserves that GLSL programs use as names. */
    private val RESERVED = listOf("half", "input", "output", "sample", "filter", "common", "active", "fixed", "short", "long", "packed", "content", "partition", "resource", "inline", "static", "extern", "public", "volatile", "template", "namespace", "using", "this", "cast", "asm", "class", "union", "enum", "typedef", "goto", "interface", "noinline", "sizeof")

    /**
     * [node]: the AGSL for a Shader node ([ShaderNode]): its pictures come from one atlas (`sh_atlas`, the
     * cells `sh_c0..3`) instead of the layer. [hlsl]: [glsl] is HLSL ([HlslTranslator]).
     */
    fun translate(glsl: String, exposed: Collection<String> = emptyList(), node: Boolean = false, hlsl: Boolean = false): ShaderTranslation {
        val warnings = ArrayList<String>()
        return try {
            build(glsl, exposed.toSet(), warnings, node, hlsl)
        } catch (e: HlslTranslator.Fail) {
            ShaderTranslation("", emptyList(), emptyList(), false, false, emptyList(), warnings, e.message)
        } catch (e: Fail) {
            ShaderTranslation("", emptyList(), emptyList(), false, false, emptyList(), warnings, e.message)
        } catch (e: RuntimeException) {
            ShaderTranslation("", emptyList(), emptyList(), false, false, emptyList(), warnings, "Could not read the shader: ${e.message}")
        }
    }

    // ---- the whole thing ------------------------------------------------------------------------

    private class Ann(val kind: String, val nums: List<String>, val strs: List<String>)

    private fun build(raw0: String, exposed: Set<String>, warnings: MutableList<String>, node: Boolean, hlsl: Boolean): ShaderTranslation {
        val raw = if (hlsl) HlslTranslator.convert(raw0).also { warnings += it.warnings }.glsl else raw0
        val src = raw.replace("\r\n", "\n").replace('\r', '\n')
        val anns = annotations(src)
        val pre = Pre(exposed)
        var text = pre.run(stripComments(src))
        if (!Regex("\\bmainImage\\s*\\(").containsMatchIn(text)) throw Fail("No mainImage(out vec4 fragColor, in vec2 fragCoord) found: paste a Shadertoy \"Image\" shader (or HLSL: a function returning SV_Target).")
        if (Regex("\\bmainVR\\b").containsMatchIn(text)) warnings += "mainVR is ignored."

        text = renameTypes(text)
        for (w in listOf("sampler2D", "samplerCube", "sampler3D")) if (Regex("\\b$w\\b").containsMatchIn(text)) throw Fail("Textures passed around ($w) are not supported.")
        if (Regex("\\b(layout|buffer|shared|atomic_uint|image2D)\\b").containsMatchIn(text)) throw Fail("This shader uses features AGSL does not have (layout / buffers).")
        text = whileToFor(text)
        val used = HashSet<Int>()
        text = rewriteTextures(text, used, warnings)
        text = text.replace(Regex("\\biChannelResolution\\s*\\[\\s*[0-3]\\s*]"), "float3(iResolution.xy, 1.0)")
        text = text.replace(Regex("\\biChannelTime\\s*\\[\\s*[0-3]\\s*]"), "iTime")
        text = text.replace(Regex("\\bgl_FragCoord\\b"), "sh_fragCoord_")
        text = rewriteMod(text)
        for (w in RESERVED) text = text.replace(Regex("\\b$w\\b"), w + "_")
        text = arrayInitsInFunctions(text)
        if (Regex("[^<>=!]\\s*(<<|>>)\\s*[^<>=]|[^&]&[^&=]|[^|]\\|[^|=]").containsMatchIn(stripNumbers(text))) warnings += "Bit operations are not supported by AGSL; the shader may not compile."

        val usesInput = Regex("\\biChannel0\\b").containsMatchIn(text) || 0 in used
        val usesMouse = Regex("\\biMouse\\b").containsMatchIn(text)
        if (Regex("\\b(iChannel[1-3])\\b").containsMatchIn(text) || used.any { it in 1..3 }) warnings += "iChannel1–3 (textures) are replaced by random noise."
        if (Regex("\\biFrame\\b").containsMatchIn(text)) warnings += "iFrame follows the loop time; shaders that need earlier frames (buffers) will not work."

        // the top level: uniforms become settings, global initializers move into the per-pixel call
        val params = ArrayList<ShaderParam>()
        val colors = ArrayList<ShaderColor>()
        val decl = StringBuilder()
        val init = StringBuilder()
        for ((name, v) in pre.exposedValues) {
            val (lo, hi) = autoRange(v)
            params += ShaderParam(name, name, pretty(name), lo, hi, v)
            decl.append("uniform float $name;\n")
        }
        for (item in topLevel(text)) {
            val t = item.trim()
            if (t.isEmpty() || t == ";") continue
            if (t.startsWith("precision ")) continue
            val um = Regex("^uniform\\s+(\\w+)\\s+(\\w+)\\s*;$").find(t)
            if (um != null) {
                val type = um.groupValues[1]; val name = um.groupValues[2]
                if (name in FIXED_UNIFORMS) continue
                uniformParam(type, name, anns[name], params, colors, decl, init, warnings)
                continue
            }
            if (isFunctionOrStruct(t)) { decl.append(t).append("\n"); continue }
            hoist(t, decl, init)
        }

        val (shimCode, userCode) = shims(decl.toString(), used, usesInput, node)
        val code = shimCode + userCode
        val agsl = buildString {
            append(if (node) PRELUDE_NODE else PRELUDE)
            append(code)
            append("float4 sh_call_(float2 frag, float T) {\n    iTime = T; iFrame = int(T * 60.0); sh_fragCoord_ = float4(frag, 0.0, 1.0);\n")
            append(init)
            append("    float4 c = float4(0.0, 0.0, 0.0, 1.0);\n    mainImage(c, frag);\n    return c;\n}\n")
            append(if (node) MAIN_NODE else MAIN)
        }
        val candidates = pre.candidates.filter { it.name !in exposed }
        return ShaderTranslation(agsl, params, colors, usesInput, usesMouse, candidates, warnings, null)
    }

    // ---- uniforms → settings ---------------------------------------------------------------------

    private fun uniformParam(
        type: String, name: String, ann: Ann?, params: MutableList<ShaderParam>, colors: MutableList<ShaderColor>,
        decl: StringBuilder, init: StringBuilder, warnings: MutableList<String>,
    ) {
        fun num(i: Int, d: Float) = ann?.nums?.getOrNull(i)?.toFloatOrNull() ?: d
        val label = (if (ann?.kind == "choice") ann.strs.getOrNull(1) else ann?.strs?.firstOrNull()) ?: pretty(name)
        when (type) {
            "float" -> {
                val hasRange = ann?.kind == "range" && ann.nums.size >= 3
                val lo = if (hasRange) num(0, 0f) else 0f
                val hi = if (hasRange) num(1, 1f) else 1f
                val def = if (hasRange) num(2, (lo + hi) / 2f) else 0.5f
                params += ShaderParam(name, name, label, minOf(lo, hi), maxOf(lo, hi), def)
                decl.append("uniform float $name;\n")
            }
            "int" -> {
                if (ann?.kind == "choice") {
                    val opts = (ann.strs.firstOrNull() ?: "").split('|').map { it.trim() }.filter { it.isNotEmpty() }
                    if (opts.size >= 2) {
                        params += ShaderParam(name, name, label, 0f, (opts.size - 1).toFloat(), num(0, 0f).coerceIn(0f, (opts.size - 1).toFloat()), ParamKind.CHOICE, opts)
                        decl.append("uniform int $name;\n"); return
                    }
                }
                val hasRange = ann?.kind == "range" && ann.nums.size >= 3
                val lo = if (hasRange) num(0, 0f) else 0f
                val hi = if (hasRange) num(1, 10f) else 10f
                val def = if (hasRange) num(2, lo) else 1f
                params += ShaderParam(name, name, label, minOf(lo, hi), maxOf(lo, hi), def, ParamKind.INT)
                decl.append("uniform int $name;\n")
            }
            "bool" -> {
                val d = ann?.nums?.firstOrNull()?.let { it == "1" || it == "on" || it == "true" } ?: false
                params += ShaderParam(name, name + "_f", label, 0f, 1f, if (d) 1f else 0f, ParamKind.BOOL)
                decl.append("uniform float ${name}_f;\nbool $name = false;\n")
                init.append("    $name = ${name}_f > 0.5;\n")
            }
            "float2" -> {
                val hasRange = ann?.kind == "range" && ann.nums.size >= 3
                val lo = if (hasRange) num(0, 0f) else 0f
                val hi = if (hasRange) num(1, 1f) else 1f
                val dx = if (hasRange) num(2, (lo + hi) / 2f) else 0.5f
                val dy = if (hasRange) num(3, dx) else 0.5f
                params += ShaderParam("${name}_x", name, "$label X", minOf(lo, hi), maxOf(lo, hi), dx, comp = 0, width = 2)
                params += ShaderParam("${name}_y", name, "$label Y", minOf(lo, hi), maxOf(lo, hi), dy, comp = 1, width = 2)
                decl.append("uniform float2 $name;\n")
            }
            "float3", "float4" -> {
                val hex = ann?.takeIf { it.kind == "color" }?.nums?.firstOrNull()?.removePrefix("#")?.takeIf { it.matches(Regex("[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) }
                val def = when {
                    hex == null -> 0xFFFFFFFF.toInt()
                    hex.length == 6 -> (0xFF000000 or hex.toLong(16)).toInt()
                    else -> ((hex.substring(6).toLong(16) shl 24) or hex.substring(0, 6).toLong(16)).toInt()
                }
                colors += ShaderColor(name, name, label, def, type == "float4")
                decl.append("uniform $type $name;\n")
            }
            else -> {
                warnings += "Uniform $name ($type) cannot be set; it stays 0."
                decl.append("uniform $type $name;\n")
            }
        }
    }

    private fun annotations(src: String): Map<String, Ann> {
        val out = HashMap<String, Ann>()
        val re = Regex("^\\s*uniform\\s+(?:highp\\s+|mediump\\s+|lowp\\s+)?\\w+\\s+(\\w+)\\s*;\\s*//\\s*@(\\w+)(.*)$")
        for (line in src.lines()) {
            val m = re.find(line) ?: continue
            val nums = ArrayList<String>(); val strs = ArrayList<String>()
            for (t in Regex("\"([^\"]*)\"|(\\S+)").findAll(m.groupValues[3])) {
                val q = t.groups[1]
                if (q != null) strs += q.value else nums += t.groupValues[2]
            }
            out[m.groupValues[1]] = Ann(m.groupValues[2].lowercase(), nums, strs)
        }
        return out
    }

    /** "uSpeed" → "Speed", "light_dir" → "Light dir". */
    fun pretty(name: String): String {
        var n = name
        if (n.length > 2 && n[0] == 'u' && (n[1] == '_' || n[1].isUpperCase())) n = n.substring(1)
        n = n.trimStart('_').replace('_', ' ').replace(Regex("([a-z0-9])([A-Z])"), "$1 $2").trim()
        return n.replaceFirstChar { it.uppercase() }.ifEmpty { name }
    }

    private fun autoRange(d: Float): Pair<Float, Float> {
        if (d == 0f) return -1f to 1f
        val hi = niceCeil(abs(d) * 3f)
        return if (d > 0f) 0f to hi else -hi to hi
    }

    private fun niceCeil(x: Float): Float {
        if (x <= 0f) return 1f
        val e = 10f.pow(kotlin.math.floor(kotlin.math.log10(x)))
        for (m in floatArrayOf(1f, 2f, 5f, 10f)) if (m * e >= x * 0.999f) return m * e
        return 10f * e
    }

    // ---- top level --------------------------------------------------------------------------------

    /** The top-level pieces: functions, structs and declarations ending in `;`. */
    private fun topLevel(text: String): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        var paren = 0; var brace = 0
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            sb.append(ch)
            when (ch) {
                '(', '[' -> paren++
                ')', ']' -> paren--
                '{' -> brace++
                '}' -> {
                    brace--
                    if (brace == 0 && paren == 0) {
                        var j = i + 1
                        while (j < text.length && text[j].isWhitespace()) j++
                        val structLike = Regex("^\\s*struct\\b").containsMatchIn(sb)
                        if (!(j < text.length && text[j] == ';') && !structLike) { out += sb.toString(); sb.setLength(0) }
                    }
                }
                ';' -> if (brace == 0 && paren == 0) { out += sb.toString(); sb.setLength(0) }
            }
            i++
        }
        if (sb.isNotBlank()) out += sb.toString()
        return out
    }

    private fun isFunctionOrStruct(t: String): Boolean {
        val b = t.indexOf('{')
        if (b < 0) return Regex("^[\\w\\s\\[\\]]+\\w\\s*\\([^=]*\\)\\s*;$").matches(t) // a prototype
        val head = t.substring(0, b).trim()
        return head.startsWith("struct") || head.endsWith(")")
    }

    private val LITERAL = Regex("^[-+]?(\\d+\\.?\\d*|\\.\\d+)([eE][-+]?\\d+)?$|^(true|false)$")

    /** A global declaration: constant ones stay; others get their initializer moved into the per-pixel call. */
    private fun hoist(t0: String, decl: StringBuilder, init: StringBuilder) {
        var t = t0.trim().removeSuffix(";").trim()
        val isConst = t.startsWith("const ")
        if (isConst) t = t.removePrefix("const ").trim()
        val head = Regex("^(\\w+)\\s*(\\[[^\\]]*])?\\s+(.*)$", RegexOption.DOT_MATCHES_ALL).find(t)
        if (head == null || !t.contains('=')) { decl.append(t0.trim()).append("\n"); return }
        val type = head.groupValues[1]
        val typeDims = head.groupValues[2]
        val declarators = splitTop(head.groupValues[3], ',')
        for (d in declarators) {
            val m = Regex("^(\\w+)\\s*((?:\\[[^\\]]*]\\s*)*)(?:=\\s*(.*))?$", RegexOption.DOT_MATCHES_ALL).find(d.trim()) ?: run { decl.append("$type ${d.trim()};\n"); return@hoist }
            val name = m.groupValues[1]
            var dims = m.groupValues[2].trim()
            val value = m.groups[3]?.value?.trim()
            if (value == null) { decl.append("$type$typeDims $name$dims;\n"); continue }
            val arr = Regex("^\\w+\\s*\\[\\s*\\d*\\s*]\\s*\\((.*)\\)$", RegexOption.DOT_MATCHES_ALL).find(value)
            if (arr != null) {
                val items = splitTop(arr.groupValues[1], ',').map { it.trim() }
                if (dims.replace(" ", "") == "[]" || dims.isEmpty() && typeDims.isEmpty()) dims = "[${items.size}]"
                decl.append("$type$typeDims $name$dims;\n")
                items.forEachIndexed { k, v -> init.append("    $name[$k] = $v;\n") }
            } else if (isConst && !dims.isNotEmpty()) {
                decl.append("const $type$typeDims $name$dims = $value;\n")
            } else if (LITERAL.matches(value) && dims.isEmpty()) {
                decl.append("$type$typeDims $name = $value;\n")
            } else {
                decl.append("$type$typeDims $name$dims;\n")
                init.append("    $name = $value;\n")
            }
        }
    }

    /** `float a[3] = float[3](...);` inside functions → separate assignments (AGSL has no array constructors). */
    private fun arrayInitsInFunctions(text: String): String {
        val re = Regex("(?:const\\s+)?\\b(float\\d?|int\\d?|bool\\d?|float\\dx\\d)\\s+(\\w+)\\s*\\[\\s*(\\d*)\\s*]\\s*=\\s*\\1\\s*\\[\\s*\\d*\\s*]\\s*\\(")
        val sb = StringBuilder(); var pos = 0
        while (true) {
            val m = re.find(text, pos) ?: break
            val open = m.range.last
            val close = matching(text, open)
            if (close < 0) break
            // only inside a function body (a global one is handled by [hoist])
            if (braceDepth(text, m.range.first) == 0) { sb.append(text, pos, close + 1); pos = close + 1; continue }
            val items = splitTop(text.substring(open + 1, close), ',').map { it.trim() }
            var end = close + 1
            while (end < text.length && text[end].isWhitespace()) end++
            if (end < text.length && text[end] == ';') end++
            sb.append(text, pos, m.range.first)
            val n = m.groupValues[3].ifEmpty { items.size.toString() }
            sb.append("${m.groupValues[1]} ${m.groupValues[2]}[$n]; ")
            items.forEachIndexed { k, v -> sb.append("${m.groupValues[2]}[$k] = $v; ") }
            pos = end
        }
        sb.append(text, pos, text.length)
        return sb.toString()
    }

    private fun braceDepth(text: String, upTo: Int): Int {
        var d = 0
        for (i in 0 until upTo) if (text[i] == '{') d++ else if (text[i] == '}') d--
        return d
    }

    // ---- rewrites ---------------------------------------------------------------------------------

    private fun renameTypes(t: String): String {
        var s = t
        s = s.replace(Regex("\\bvec([2-4])\\b"), "float$1")
        s = s.replace(Regex("\\b[iu]vec([2-4])\\b"), "int$1")
        s = s.replace(Regex("\\bbvec([2-4])\\b"), "bool$1")
        s = s.replace(Regex("\\bmat([2-4])x([2-4])\\b"), "float$1x$2")
        s = s.replace(Regex("\\bmat([2-4])\\b"), "float$1x$1")
        s = s.replace(Regex("\\buint\\b"), "int")
        s = s.replace(Regex("\\b(\\d+)[uU]\\b"), "$1")
        s = s.replace(Regex("\\b(highp|mediump|lowp)\\s+"), "")
        s = s.replace(Regex("\\bprecision\\s+\\w+\\s+\\w+\\s*;"), "")
        return s
    }

    private var whileCounter = 0

    /** `while (c) { … }` → a bounded `for` with a break (AGSL has no while loops). */
    private fun whileToFor(text0: String): String {
        var text = text0
        var from = 0
        val re = Regex("\\bwhile\\s*\\(")
        while (true) {
            val m = re.find(text, from) ?: break
            val open = m.range.last
            val close = matching(text, open)
            if (close < 0) throw Fail("Unbalanced parentheses in a while loop.")
            var j = close + 1
            while (j < text.length && text[j].isWhitespace()) j++
            if (j < text.length && text[j] == ';') throw Fail("do … while loops are not supported by AGSL; rewrite it as a for loop.")
            if (j >= text.length || text[j] != '{') throw Fail("A while loop without braces is not supported; add { }.")
            val n = whileCounter++ % 1000
            val cond = text.substring(open + 1, close)
            val rep = "for (int sh_w${n}_ = 0; sh_w${n}_ < 1024; sh_w${n}_++) { if (!($cond)) break;"
            text = text.substring(0, m.range.first) + rep + text.substring(j + 1)
            from = m.range.first + rep.length
        }
        return text
    }

    /** texture(iChannelK, uv) → the channel's function; the sampler cannot be anything else. */
    private fun rewriteTextures(text0: String, used: MutableSet<Int>, warnings: MutableList<String>): String {
        var text = text0
        val re = Regex("\\b(texture2D|texture|textureLod|texture2DLod|textureGrad|texelFetch|textureSize|textureProj)\\s*\\(")
        var from = 0
        while (true) {
            val m = re.find(text, from) ?: break
            val open = m.range.last
            val close = matching(text, open)
            if (close < 0) throw Fail("Unbalanced parentheses in ${m.groupValues[1]}().")
            val args = splitTop(text.substring(open + 1, close), ',').map { it.trim() }
            val ch = Regex("^iChannel([0-3])$").find(args.firstOrNull() ?: "")?.groupValues?.get(1)?.toInt()
                ?: throw Fail("${m.groupValues[1]}() works on iChannel0–3 only (found \"${args.firstOrNull()}\").")
            used += ch
            val rep = when (m.groupValues[1]) {
                "textureSize" -> "int2(iResolution.xy)"
                "texelFetch" -> "shCh${ch}_((float2(${args.getOrElse(1) { "int2(0)" }}) + 0.5) / iResolution.xy)"
                "textureProj" -> "shCh${ch}_((${args.getOrElse(1) { "float3(0.0)" }}).xy / (${args.getOrElse(1) { "float3(1.0)" }}).z)"
                else -> "shCh${ch}_(${args.getOrElse(1) { "float2(0.0)" }})"
            }
            text = text.substring(0, m.range.first) + rep + text.substring(close + 1)
            from = m.range.first + rep.length
        }
        return text
    }

    /** `a % b` (ints; AGSL has no %) → a - b * (a / b), inline so it stays a constant index expression in loops. */
    private fun rewriteMod(text0: String): String {
        var text = text0
        var from = 0
        while (true) {
            val at = text.indexOf('%', from)
            if (at < 0) break
            if (at + 1 < text.length && text[at + 1] == '=') throw Fail("%= is not supported by AGSL.")
            var l = at - 1
            while (l >= 0 && text[l] == ' ') l--
            val leftEnd = l + 1
            if (l >= 0 && (text[l] == ')' || text[l] == ']')) {
                while (l >= 0 && (text[l] == ')' || text[l] == ']')) {
                    val o = matchingBack(text, l); if (o < 0) throw Fail("Unbalanced brackets near %.")
                    l = o - 1
                    while (l >= 0 && text[l] == ' ') l--
                }
                while (l >= 0 && (text[l].isLetterOrDigit() || text[l] == '_' || text[l] == '.')) l--
            } else {
                while (l >= 0 && (text[l].isLetterOrDigit() || text[l] == '_' || text[l] == '.')) l--
            }
            val leftStart = l + 1
            var r = at + 1
            while (r < text.length && text[r] == ' ') r++
            val rStart = r
            if (r < text.length && (text[r] == '-' || text[r] == '+')) r++
            if (r < text.length && text[r] == '(') {
                r = matching(text, r) + 1
            } else {
                while (r < text.length && (text[r].isLetterOrDigit() || text[r] == '_' || text[r] == '.')) r++
                while (r < text.length && (text[r] == '(' || text[r] == '[')) { val c = matching(text, r); if (c < 0) break; r = c + 1 }
            }
            if (leftStart >= leftEnd || r <= rStart) throw Fail("Could not translate a % operator.")
            val a = text.substring(leftStart, leftEnd); val b = text.substring(rStart, r)
            val rep = "(($a) - ($b) * (($a) / ($b)))"
            text = text.substring(0, leftStart) + rep + text.substring(r)
            from = leftStart + rep.length
        }
        return text
    }

    private fun stripNumbers(t: String) = t.replace(Regex("\\d[\\w.]*"), "0")

    /**
     * Library functions AGSL lacks (it also refuses a program's own `round`, so the calls are
     * renamed `sh_round`…), for the ones the code uses.
     */
    private fun shims(code0: String, used: Set<Int>, usesInput: Boolean, node: Boolean = false): Pair<String, String> {
        var code = code0
        val sb = StringBuilder()
        fun uses(n: String) = Regex("\\b$n\\s*\\(").containsMatchIn(code)
        fun defines(n: String) = Regex("\\b(float\\d?|int\\d?|bool|void)\\s+$n\\s*\\(").containsMatchIn(code)
        val types = listOf("float", "float2", "float3", "float4")
        fun each(name: String, body: (String) -> String) {
            if (!uses(name) || defines(name)) return
            code = code.replace(Regex("\\b$name\\s*\\("), "sh_$name(")
            for (t in types) sb.append(body(t)).append("\n")
        }
        each("round") { t -> "$t sh_round($t x) { return floor(x + 0.5); }" }
        each("trunc") { t -> "$t sh_trunc($t x) { return sign(x) * floor(abs(x)); }" }
        each("tanh") { t -> "$t sh_tanh($t x) { $t e = exp(2.0 * clamp(x, -15.0, 15.0)); return (e - 1.0) / (e + 1.0); }" }
        each("sinh") { t -> "$t sh_sinh($t x) { return (exp(x) - exp(-x)) * 0.5; }" }
        each("cosh") { t -> "$t sh_cosh($t x) { return (exp(x) + exp(-x)) * 0.5; }" }
        for (n in listOf("fwidth", "dFdx", "dFdy")) each(n) { t -> "$t sh_$n($t x) { return $t(0.002); }" }
        if (uses("isnan") && !defines("isnan")) { code = code.replace(Regex("\\bisnan\\s*\\("), "sh_isnan("); sb.append("bool sh_isnan(float x) { return !(x == x); }\n") }
        if (uses("isinf") && !defines("isinf")) { code = code.replace(Regex("\\bisinf\\s*\\("), "sh_isinf("); sb.append("bool sh_isinf(float x) { return abs(x) > 1.0e30; }\n") }
        if (node) { sb.append(NODE_READERS); return sb.toString() to code }
        val noiseCh = used.any { it in 1..3 } || Regex("\\biChannel[1-3]\\b").containsMatchIn(code)
        if (usesInput || 0 in used) {
            sb.append("float4 shCh0_(float2 uv) {\n    half4 s = content.eval(float2(uv.x * iResolution.x, (1.0 - uv.y) * iResolution.y));\n    float a = float(s.a);\n    return float4(a > 0.0 ? float3(s.rgb) / a : float3(0.0), a);\n}\n")
        }
        if (noiseCh) {
            sb.append("float sh_h_(float2 p, float k) {\n    float3 p3 = fract(float3(p.x, p.y, p.x) * float3(0.1031, 0.1030, 0.0973) + k * 0.37);\n    p3 += dot(p3, p3.yzx + 33.33);\n    return fract((p3.x + p3.y) * p3.z);\n}\n")
            sb.append("float4 sh_noise_(float2 uv) { float2 q = floor(uv * 256.0); return float4(sh_h_(q, 0.0), sh_h_(q, 1.0), sh_h_(q, 2.0), sh_h_(q, 3.0)); }\n")
            for (k in 1..3) sb.append("float4 shCh${k}_(float2 uv) { return sh_noise_(uv + ${k}.0); }\n")
        }
        if (!(usesInput || 0 in used)) sb.append("float4 shCh0_(float2 uv) { return float4(0.0); }\n")
        return sb.toString() to code
    }

    // ---- text helpers -----------------------------------------------------------------------------

    private fun stripComments(s: String): String {
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            if (s.startsWith("//", i)) { while (i < s.length && s[i] != '\n') i++ }
            else if (s.startsWith("/*", i)) {
                val e = s.indexOf("*/", i + 2).let { if (it < 0) s.length else it + 2 }
                for (k in i until e) if (s[k] == '\n') sb.append('\n')
                sb.append(' '); i = e
            } else { sb.append(s[i]); i++ }
        }
        return sb.toString()
    }

    private fun matching(s: String, open: Int): Int {
        val o = s[open]; val c = when (o) { '(' -> ')'; '[' -> ']'; else -> '}' }
        var d = 0
        for (i in open until s.length) {
            if (s[i] == o) d++ else if (s[i] == c) { d--; if (d == 0) return i }
        }
        return -1
    }

    private fun matchingBack(s: String, close: Int): Int {
        val c = s[close]; val o = if (c == ')') '(' else '['
        var d = 0
        for (i in close downTo 0) {
            if (s[i] == c) d++ else if (s[i] == o) { d--; if (d == 0) return i }
        }
        return -1
    }

    private fun splitTop(s: String, sep: Char): List<String> {
        val out = ArrayList<String>(); var d = 0; var start = 0
        for (i in s.indices) {
            when (s[i]) { '(', '[', '{' -> d++; ')', ']', '}' -> d--; sep -> if (d == 0) { out += s.substring(start, i); start = i + 1 } }
        }
        out += s.substring(start)
        return out
    }

    // ---- the preprocessor ---------------------------------------------------------------------------

    private class Macro(val params: List<String>?, val body: String)

    private class Pre(val exposed: Set<String>) {
        val macros = HashMap<String, Macro>()
        val candidates = ArrayList<ShaderCandidate>()
        val exposedValues = LinkedHashMap<String, Float>()

        init {
            macros["GL_ES"] = Macro(null, "1")
            macros["HW_PERFORMANCE"] = Macro(null, "1")
        }

        private class Cond(val parent: Boolean, var on: Boolean, var taken: Boolean)

        fun run(text: String): String {
            val out = StringBuilder()
            val stack = ArrayList<Cond>()
            fun active() = stack.lastOrNull()?.on ?: true
            for (line in text.replace("\\\n", " ").split('\n')) {
                val t = line.trim()
                if (!t.startsWith("#")) {
                    if (active()) out.append(expand(line, emptySet(), 0)).append('\n') else out.append('\n')
                    continue
                }
                val d = Regex("^#\\s*(\\w+)\\s*(.*)$").find(t) ?: continue
                val arg = d.groupValues[2].trim()
                when (d.groupValues[1]) {
                    "define" -> if (active()) define(arg)
                    "undef" -> if (active()) macros.remove(arg)
                    "if" -> { val p = active(); val v = p && cond(arg); stack += Cond(p, v, v) }
                    "ifdef" -> { val p = active(); val v = p && isDefined(arg); stack += Cond(p, v, v) }
                    "ifndef" -> { val p = active(); val v = p && !isDefined(arg); stack += Cond(p, v, v) }
                    "elif" -> stack.lastOrNull()?.let { c -> if (c.taken || !c.parent) c.on = false else { val v = cond(arg); c.on = v; c.taken = v } }
                    "else" -> stack.lastOrNull()?.let { c -> c.on = c.parent && !c.taken; c.taken = true }
                    "endif" -> if (stack.isNotEmpty()) stack.removeAt(stack.size - 1)
                    "include" -> throw Fail("#include is not supported (paste the \"Common\" code into the shader).")
                    else -> {} // version, extension, pragma, line, error…
                }
                out.append('\n')
            }
            return out.toString()
        }

        private fun isDefined(n: String) = n in macros || n in exposedValues

        private val NUM = Regex("^[-+]?(\\d+\\.\\d*|\\.\\d+|\\d+)([eE][-+]?\\d+)?[fF]?$")

        private fun define(arg: String) {
            val m = Regex("^(\\w+)(?:\\(([^)]*)\\))?(?:\\s+(.*))?$", RegexOption.DOT_MATCHES_ALL).find(arg) ?: return
            val name = m.groupValues[1]
            val params = m.groups[2]?.value?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
            val body = (m.groups[3]?.value ?: "").trim().replace(Regex("\\s*##\\s*"), "")
            if (params == null && name !in FIXED_UNIFORMS && NUM.matches(body) && (body.contains('.') || body.contains('e') || body.contains('E'))) {
                val v = body.trimEnd('f', 'F').toFloatOrNull()
                if (v != null) {
                    if (candidates.none { it.name == name }) candidates += ShaderCandidate(name, v)
                    if (name in exposed) { exposedValues[name] = v; macros.remove(name); return }
                }
            }
            macros[name] = Macro(params, body)
        }

        private fun cond(expr: String): Boolean {
            val e = expr.replace(Regex("defined\\s*\\(\\s*(\\w+)\\s*\\)|defined\\s+(\\w+)")) { r ->
                if (isDefined(r.groupValues[1].ifEmpty { r.groupValues[2] })) "1" else "0"
            }
            return CondParser(expand(e, emptySet(), 0)).parse() != 0.0
        }

        fun expand(s: String, hiding: Set<String>, depth: Int): String {
            if (depth > 24 || (macros.isEmpty() && exposedValues.isEmpty())) return s
            val sb = StringBuilder()
            var i = 0
            while (i < s.length) {
                val ch = s[i]
                if (ch.isLetter() || ch == '_') {
                    var j = i + 1
                    while (j < s.length && (s[j].isLetterOrDigit() || s[j] == '_')) j++
                    val name = s.substring(i, j)
                    val mac = if (name in hiding) null else macros[name]
                    if (mac == null) { sb.append(name); i = j; continue }
                    if (mac.params == null) { sb.append(expand(mac.body, hiding + name, depth + 1)); i = j; continue }
                    var k = j
                    while (k < s.length && s[k] == ' ') k++
                    if (k >= s.length || s[k] != '(') { sb.append(name); i = j; continue }
                    val close = matching(s, k)
                    if (close < 0) { sb.append(name); i = j; continue }
                    val args = splitTop(s.substring(k + 1, close), ',').map { expand(it.trim(), hiding, depth + 1) }
                    val body = Regex("\\b[A-Za-z_]\\w*\\b").replace(mac.body) { r ->
                        val idx = mac.params.indexOf(r.value)
                        if (idx >= 0 && idx < args.size) args[idx] else r.value
                    }
                    sb.append(expand(body, hiding + name, depth + 1))
                    i = close + 1
                } else if (ch.isDigit() || (ch == '.' && i + 1 < s.length && s[i + 1].isDigit())) {
                    var j = i + 1
                    while (j < s.length && (s[j].isLetterOrDigit() || s[j] == '.' || ((s[j] == '-' || s[j] == '+') && (s[j - 1] == 'e' || s[j - 1] == 'E') && !s.startsWith("0x", i)))) j++
                    sb.append(s, i, j); i = j
                } else { sb.append(ch); i++ }
            }
            return sb.toString()
        }
    }

    /** Integer / float expressions of `#if`. */
    private class CondParser(val s: String) {
        var i = 0
        fun parse(): Double = try { or() } catch (e: RuntimeException) { 0.0 }
        private fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
        private fun eat(op: String): Boolean { ws(); return if (s.startsWith(op, i)) { i += op.length; true } else false }
        private fun or(): Double { var v = and(); while (eat("||")) { val r = and(); v = if (v != 0.0 || r != 0.0) 1.0 else 0.0 }; return v }
        private fun and(): Double { var v = eq(); while (eat("&&")) { val r = eq(); v = if (v != 0.0 && r != 0.0) 1.0 else 0.0 }; return v }
        private fun eq(): Double {
            var v = rel()
            while (true) { v = if (eat("==")) b(v == rel()) else if (eat("!=")) b(v != rel()) else return v }
        }
        private fun rel(): Double {
            var v = add()
            while (true) { v = if (eat("<=")) b(v <= add()) else if (eat(">=")) b(v >= add()) else if (eat("<")) b(v < add()) else if (eat(">")) b(v > add()) else return v }
        }
        private fun add(): Double {
            var v = mul()
            while (true) { v = if (eat("+")) v + mul() else if (eat("-")) v - mul() else return v }
        }
        private fun mul(): Double {
            var v = un()
            while (true) { v = if (eat("*")) v * un() else if (eat("/")) { val r = un(); if (r == 0.0) 0.0 else v / r } else return v }
        }
        private fun un(): Double {
            ws()
            if (eat("!")) return b(un() == 0.0)
            if (eat("-")) return -un()
            if (eat("+")) return un()
            if (eat("(")) { val v = or(); eat(")"); return v }
            val st = i
            while (i < s.length && (s[i].isLetterOrDigit() || s[i] == '.' || s[i] == '_')) i++
            val tok = s.substring(st, i)
            if (tok.isEmpty()) throw IllegalStateException()
            return tok.trimEnd('u', 'U', 'f', 'F').toDoubleOrNull() ?: 0.0
        }
        private fun b(x: Boolean) = if (x) 1.0 else 0.0
    }

    // ---- the fixed parts of the AGSL ------------------------------------------------------------------

    private const val PRELUDE_COMMON = """uniform float3 iResolution;
uniform float4 iMouse;
uniform float4 iDate;
uniform float sh_t0;
uniform float sh_t1;
uniform float sh_w;
uniform float sh_out;
float iTime = 0.0;
float iTimeDelta = 0.016667;
float iFrameRate = 60.0;
float iSampleRate = 44100.0;
int iFrame = 0;
float4 sh_fragCoord_ = float4(0.0);
"""

    private const val PRELUDE = "uniform shader content;\n" + PRELUDE_COMMON

    /** The Shader node's: one atlas holds the pictures, each at its cell (x, y, width, height; width 0 = none bound). */
    private const val PRELUDE_NODE = "uniform shader sh_atlas;\nuniform float4 sh_c0;\nuniform float4 sh_c1;\nuniform float4 sh_c2;\nuniform float4 sh_c3;\n" + PRELUDE_COMMON


    private const val MAIN = """half4 main(float2 p) {
    float2 frag = float2(p.x, iResolution.y - p.y);
    float4 c = sh_call_(frag, sh_t0);
    if (sh_w > 0.0) c = mix(c, sh_call_(frag, sh_t1), sh_w);
    half4 s = content.eval(p);
    float3 rgb = clamp(c.rgb, 0.0, 1.0);
    if (sh_out < 0.5) return half4(half3(rgb), 1.0);
    if (sh_out < 1.5) return half4(half3(rgb * float(s.a)), s.a);
    float a = clamp(c.a, 0.0, 1.0);
    return half4(half3(rgb * a + float3(s.rgb) * (1.0 - a)), half(a + float(s.a) * (1.0 - a)));
}
"""

    /** The Shader node's picture readers: `shCh0_`…`shCh3_` over the atlas (a channel with no picture is noise, as in an effect). */
    private const val NODE_READERS = """float sh_h_(float2 p, float k) {
    float3 p3 = fract(float3(p.x, p.y, p.x) * float3(0.1031, 0.1030, 0.0973) + k * 0.37);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}
float4 sh_noise_(float2 uv) { float2 q = floor(uv * 256.0); return float4(sh_h_(q, 0.0), sh_h_(q, 1.0), sh_h_(q, 2.0), sh_h_(q, 3.0)); }
float4 shRead_(float4 cell, float2 uv) {
    half4 s = sh_atlas.eval(cell.xy + clamp(float2(uv.x * cell.z, (1.0 - uv.y) * cell.w), float2(0.5), cell.zw - 0.5));
    float a = float(s.a);
    return float4(a > 0.0 ? float3(s.rgb) / a : float3(0.0), a);
}
float4 shCh0_(float2 uv) { return sh_c0.z > 0.0 ? shRead_(sh_c0, uv) : float4(0.0); }
float4 shCh1_(float2 uv) { return sh_c1.z > 0.0 ? shRead_(sh_c1, uv) : sh_noise_(uv + 1.0); }
float4 shCh2_(float2 uv) { return sh_c2.z > 0.0 ? shRead_(sh_c2, uv) : sh_noise_(uv + 2.0); }
float4 shCh3_(float2 uv) { return sh_c3.z > 0.0 ? shRead_(sh_c3, uv) : sh_noise_(uv + 3.0); }
"""

    private const val MAIN_NODE = """half4 main(float2 p) {
    if (p.x >= iResolution.x || p.y >= iResolution.y) return half4(0.0);
    float2 frag = float2(p.x, iResolution.y - p.y);
    float4 c = sh_call_(frag, sh_t0);
    if (sh_w > 0.0) c = mix(c, sh_call_(frag, sh_t1), sh_w);
    half4 s = sh_atlas.eval(sh_c0.xy + p);
    float3 rgb = clamp(c.rgb, 0.0, 1.0);
    // 3: the shader's own color and alpha as they are (a code function's result)
    if (sh_out > 2.5) { float ra = clamp(c.a, 0.0, 1.0); return half4(half3(rgb * ra), half(ra)); }
    if (sh_out < 0.5) return half4(half3(rgb), 1.0);
    if (sh_out < 1.5) return half4(half3(rgb * float(s.a)), s.a);
    float a = clamp(c.a, 0.0, 1.0);
    return half4(half3(rgb * a + float3(s.rgb) * (1.0 - a)), half(a + float(s.a) * (1.0 - a)));
}
"""
}
