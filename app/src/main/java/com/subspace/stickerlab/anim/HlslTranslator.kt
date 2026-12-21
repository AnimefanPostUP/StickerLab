package com.subspace.stickerlab.anim

/**
 * HLSL → the Shadertoy-style GLSL that [ShadertoyTranslator] takes (docs/shader-import.md, "HLSL").
 *
 * **Pixel (fragment) shader**: the function that returns `SV_Target` is the entry. It is called
 * from a generated `mainImage` with its inputs made from their semantics: `SV_Position` = the
 * pixel (y down, as in D3D), `TEXCOORD0` = uv (0..1, origin top left), `COLOR` = white, others 0.
 * `cbuffer` members and plain globals become uniforms (the `// @range` annotations of the GLSL
 * import work on them), `Texture2D` + `Sample…` read `iChannel0..3` (the first texture is the
 * element's picture), `lerp frac saturate mul rsqrt atan2 fmod ddx clip …` are translated.
 *
 * **Vertex shader**: AGSL has no vertex stage, so the vertex shader is run as a *mesh warp*: it
 * moves the vertices of one quad that covers the layer (its input position is the quad's corner
 * in clip space, -1..1, y up; `TEXCOORD0` its uv). For every pixel the generated code finds the
 * point of the quad the vertex shader moves there (Newton's method on the vertex function), then
 * runs the pixel shader with the vertex outputs at that point. Right for waves, wobbles, bulges,
 * scaling and turning; pixels the moved quad does not cover are transparent. No depth, no
 * several triangles, no instancing.
 *
 * Not translated (a message says which): compute / geometry / hull stages, 3D and cube textures,
 * structured buffers.
 */
internal object HlslTranslator {
    class Fail(msg: String) : RuntimeException(msg)

    class Result(val glsl: String, val warnings: List<String>)

    /** Whether [src] reads as HLSL rather than a Shadertoy shader. */
    fun looksLikeHlsl(src: String): Boolean {
        if (Regex("\\bmainImage\\s*\\(").containsMatchIn(src)) return false
        return Regex("\\bSV_[A-Za-z]+|\\bcbuffer\\b|\\bTexture2D\\b|\\bSamplerState\\b|:\\s*TEXCOORD\\d*|:\\s*COLOR\\d*\\b|\\bfloat[234]x[234]\\b", RegexOption.IGNORE_CASE)
            .containsMatchIn(src)
    }

    private class Field(val type: String, val name: String, val sem: String)
    private class Struct(val name: String, val fields: List<Field>)
    private class Param(val mods: String, val type: String, val name: String, val sem: String)
    private class Func(val ret: String, val name: String, val params: List<Param>, val sem: String, val body: String)
    private class Val(val expr: String, val type: String)

    private val TIME_NAMES = setOf("time", "Time", "gTime", "g_time", "u_time", "uTime", "_Time", "iTime", "totalTime", "TotalTime", "timeSeconds", "g_Time")
    private val RES_NAMES = setOf("resolution", "Resolution", "iResolution", "screenSize", "ScreenSize", "gResolution", "g_resolution", "u_resolution", "uResolution", "viewportSize", "ViewportSize", "g_Resolution")
    private val FLOAT_TYPES = listOf("float", "float2", "float3", "float4")

    /**
     * [library]: only functions, structs and constants are wanted (a Code node's source, [CodeFn]): no entry point is
     * needed or made, uniforms / buffers / textures are left out.
     */
    fun convert(raw: String, library: Boolean = false): Result {
        val warn = ArrayList<String>()
        if (Regex("\\b(Texture3D|TextureCube|TextureCubeArray|RWTexture\\w*|StructuredBuffer|RWStructuredBuffer|ByteAddressBuffer|groupshared)\\b|\\[\\s*(numthreads|maxvertexcount|domain|partitioning|outputcontrolpoints)").containsMatchIn(raw)) {
            throw Fail("Compute, geometry and tessellation shaders, 3D / cube textures and buffers are not supported (a pixel shader with an optional vertex shader is).")
        }
        // the comment after a uniform: kept for the import's annotations
        val notes = HashMap<String, String>()
        val noteRe = Regex("(\\w+)\\s*(?:\\[[^\\]]*])?\\s*(?::\\s*\\w+(?:\\([^)]*\\))?)?\\s*;\\s*//\\s*(@\\w+.*)$")
        for (line in raw.replace("\r", "").lines()) noteRe.find(line)?.let { notes[it.groupValues[1]] = it.groupValues[2].trim() }

        var text = stripComments(raw.replace("\r\n", "\n").replace('\r', '\n'))
        // AGSL's own entry point is main()
        text = text.replace(Regex("\\bmain\\b"), "hl_main")
        text = text.replace(Regex("\\[\\s*(unroll|loop|branch|flatten|fastopt|call|forcecase)\\s*(\\(\\s*\\d*\\s*\\))?\\s*]"), " ")
        // types of other precisions
        text = text.replace(Regex("\\b(?:half|min16float|min10float|double)([234]?)\\b")) { "float${it.groupValues[1]}" }
        text = text.replace(Regex("\\bmin16int\\b|\\bmin12int\\b"), "int").replace(Regex("\\bmin16uint\\b"), "int")
        // suffixes of numbers (1.0f, 1.0h, 2f)
        text = text.replace(Regex("(?<![\\w.])((?:\\d+\\.\\d*|\\.\\d+|\\d+)(?:[eE][-+]?\\d+)?)[fFhH]\\b")) { it.groupValues[1] }

        val structs = LinkedHashMap<String, Struct>()
        val funcs = ArrayList<Func>()
        val textures = ArrayList<Pair<String, Int>>() // name, register (or -1)
        val uniforms = ArrayList<Triple<String, String, String>>() // type, name, note
        val keptFuncs = ArrayList<Pair<Func?, String>>() // parsed function or plain text, in order

        for (chunk0 in topLevel(text)) {
            val chunk = chunk0.trim()
            if (chunk.isEmpty() || chunk == ";") continue
            when {
                chunk.startsWith("#") -> keptFuncs += null to chunk
                Regex("^(cbuffer|tbuffer)\\b").containsMatchIn(chunk) -> {
                    val open = chunk.indexOf('{'); val close = chunk.lastIndexOf('}')
                    if (open < 0 || close < open) throw Fail("A cbuffer without { } was found.")
                    for (m in chunk.substring(open + 1, close).split(';')) {
                        val d = declaration(m) ?: continue
                        uniforms += Triple(d.first, d.second, notes[d.second] ?: "")
                    }
                }
                Regex("^struct\\b").containsMatchIn(chunk) -> {
                    val s = parseStruct(chunk)
                    structs[s.name] = s
                    keptFuncs += null to ("struct ${s.name} {\n" + s.fields.joinToString("") { "    ${it.type} ${it.name};\n" } + "};")
                }
                Regex("^(Texture2D|Texture2DArray)\\b").containsMatchIn(chunk) || Regex("^(sampler2D|sampler)\\s+\\w+").containsMatchIn(chunk) -> {
                    val m = Regex("^\\w+\\s*(?:<[^>]*>)?\\s+(\\w+)\\s*(?::\\s*register\\s*\\(\\s*[ts](\\d+)\\s*\\))?").find(chunk) ?: throw Fail("Could not read the texture declaration: $chunk")
                    textures += m.groupValues[1] to (m.groupValues[2].toIntOrNull() ?: -1)
                }
                Regex("^(SamplerState|SamplerComparisonState)\\b").containsMatchIn(chunk) -> {} // the sampler is the picture's own filtering
                isFunction(chunk) -> {
                    val f = parseFunction(chunk)
                    if (f == null) keptFuncs += null to chunk else { funcs += f; keptFuncs += f to "" }
                }
                else -> {
                    val c = chunk.removeSuffix(";").trim()
                    val isConst = Regex("^(static\\s+)?const\\b").containsMatchIn(c) || Regex("^static\\b").containsMatchIn(c)
                    if (isConst) keptFuncs += null to (c.replace(Regex("^static\\s+const\\b"), "const").replace(Regex("^static\\s+"), "") + ";")
                    else {
                        val d = declaration(c.replace(Regex("^uniform\\s+"), "").substringBefore('=')) ?: run { warn += "Skipped: $c"; null }
                        if (d != null) uniforms += Triple(d.first, d.second, notes[d.second] ?: "")
                    }
                }
            }
        }

        // textures: by register, else in order, to iChannel0..3
        val ordered = textures.withIndex().sortedWith(compareBy({ if (it.value.second < 0) 1000 else it.value.second }, { it.index })).map { it.value.first }
        if (ordered.size > 4) warn += "Only 4 textures are supported (iChannel0–3); the rest read as noise."
        val chan = ordered.withIndex().associate { it.value to it.index }
        for (tn in chan.keys) if (chan[tn]!! > 0) warn += "Texture $tn is iChannel${chan[tn]}: a picture in a Shader node (channel input), random noise as an effect."

        // entries
        fun semOf(f: Func): String = norm(f.sem)
        fun isPixel(f: Func) = semOf(f).startsWith("SV_TARGET") || semOf(f).startsWith("COLOR") || structs[f.ret]?.fields?.any { norm(it.sem).startsWith("SV_TARGET") } == true
        fun isVertex(f: Func) = !isPixel(f) && (semOf(f) == "SV_POSITION" || semOf(f) == "POSITION" || structs[f.ret]?.fields?.any { norm(it.sem) == "SV_POSITION" } == true)
        fun pick(list: List<Func>, names: List<String>) = list.firstOrNull { it.name in names } ?: list.firstOrNull()
        val ps = if (library) null else pick(funcs.filter { isPixel(it) }, listOf("hl_main", "PS", "ps_main", "PSMain", "psmain", "pixel", "frag", "fragment", "mainPS"))
        val vs = if (library) null else pick(funcs.filter { isVertex(it) }, listOf("VS", "vs_main", "VSMain", "vsmain", "vertex", "vert", "mainVS"))
        if (library && (uniforms.isNotEmpty() || textures.isNotEmpty())) warn += "Uniforms, buffers and textures are ignored in a code function: its inputs are its parameters."
        if (!library && ps == null && vs == null) throw Fail("No shader entry found: a pixel shader is a function that returns SV_Target (float4 main(float2 uv : TEXCOORD0) : SV_Target), a vertex shader one that returns SV_Position.")

        val out = StringBuilder()
        // uniforms: the usual names for time and size are the import's own
        if (!library) for ((type, name, note) in uniforms) {
            when {
                type == "float" && name in TIME_NAMES -> if (name != "iTime") out.append("#define $name iTime\n")
                type == "float2" && name in RES_NAMES -> if (name != "iResolution") out.append("#define $name iResolution.xy\n")
                type == "float3" && name in RES_NAMES -> if (name != "iResolution") out.append("#define $name iResolution\n")
                type == "float4" && name in RES_NAMES -> out.append("#define $name float4(iResolution.xy, 1.0 / iResolution.xy)\n")
                else -> out.append("uniform $type $name;").append(if (note.isNotEmpty()) " // $note" else "").append('\n')
            }
        }
        val used = HashSet<String>()
        val bodyText = StringBuilder()
        for ((f, plain) in keptFuncs) {
            if (f == null) { bodyText.append(plain).append('\n'); continue }
            var body = f.body
            if (f === ps && f.ret in FLOAT_TYPES) {
                val z = zero(f.ret)
                body = body.replace(Regex("\\bdiscard\\s*;"), "return $z;")
                body = rewriteCalls(body, "clip") { a -> "if ((${a[0]}) < 0.0) return $z" }
            } else if (Regex("\\bdiscard\\b|\\bclip\\s*\\(").containsMatchIn(body)) {
                warn += "discard / clip in ${f.name}() is ignored (only the pixel shader's entry can discard)."
                body = body.replace(Regex("\\bdiscard\\s*;"), ";"); body = rewriteCalls(body, "clip") { "" }
            }
            val ps2 = f.params.joinToString(", ") { p -> (p.mods.split(' ').filter { it in setOf("in", "out", "inout", "const") }.joinToString(" ").let { if (it.isEmpty()) "" else "$it " }) + "${p.type} ${p.name}" }
            bodyText.append("${f.ret} ${f.name}($ps2) $body\n")
        }
        var code = out.toString() + bodyText.toString()
        code = body(code, chan, used, warn)

        val w = if (library) "" else wrapper(ps, vs, structs, used)
        val helpers = StringBuilder()
        if ("hl_flip" in used) helpers.append("float2 hl_flip(float2 p) { return float2(p.x, 1.0 - p.y); }\n")
        if ("hl_fmod" in used) for (t in FLOAT_TYPES) {
            helpers.append("$t hl_fmod($t a, $t b) { $t q = a / b; return a - b * (sign(q) * floor(abs(q))); }\n")
            if (t != "float") helpers.append("$t hl_fmod($t a, float b) { $t q = a / b; return a - b * (sign(q) * floor(abs(q))); }\n")
        }
        if ("hl_log10" in used) for (t in FLOAT_TYPES) helpers.append("$t hl_log10($t x) { return log(x) / 2.302585; }\n")

        // the helpers must come before the code that calls them; the wrapper after everything
        return Result(helpers.toString() + code + "\n" + w, warn)
    }

    // ---- entry point code ------------------------------------------------------------------------------

    private fun norm(sem: String): String {
        val s = sem.uppercase()
        return when {
            s == "TEXCOORD" -> "TEXCOORD0"
            s == "COLOR" -> "COLOR0"
            s == "SV_TARGET" -> "SV_TARGET0"
            s == "POSITION0" || s == "SV_POSITION0" -> "POSITION"
            else -> s
        }
    }

    private fun dim(type: String): Int = when (type) { "float" -> 1; "float2" -> 2; "float3" -> 3; "float4" -> 4; else -> 0 }

    private fun zero(type: String): String = when (type) {
        "float" -> "0.0"; "int", "uint" -> "0"; "bool" -> "false"
        "float2", "float3", "float4" -> "$type(0.0)"
        "int2", "int3", "int4" -> "$type(0)"
        "bool2", "bool3", "bool4" -> "$type(false)"
        else -> "0.0"
    }

    /** [expr] of float type [from] as type [to]: cut or padded (…, 0, 1). */
    private fun fit(expr: String, from: String, to: String): String {
        val a = dim(from); val b = dim(to)
        if (from == to || a == 0 || b == 0) return expr
        val sw = "xyzw"
        if (b < a) return if (b == 1) "($expr).x" else "($expr).${sw.substring(0, b)}"
        if (a == 1) return "$to($expr)"
        val pad = (a until b).joinToString(", ") { if (it == 3) "1.0" else "0.0" }
        return "$to($expr, $pad)"
    }

    /** What an input of semantic [sem] and [type] gets in the pixel shader (hl_pos, hl_uv: the pixel and its uv). */
    private fun pixelInput(sem: String, type: String): String {
        val s = norm(sem)
        return when {
            s == "SV_POSITION" || s == "POSITION" -> fit("hl_pos", "float4", type)
            s == "TEXCOORD0" -> fit("hl_uv", "float2", type)
            s.startsWith("COLOR") -> if (dim(type) == 1) "1.0" else "$type(1.0)"
            s == "SV_ISFRONTFACE" -> "true"
            s == "NORMAL" -> fit("float3(0.0, 0.0, 1.0)", "float3", type)
            else -> zero(type)
        }
    }

    /** What an input of the vertex shader gets: the quad's corner [n] (clip space), its uv. */
    private fun vertexInput(sem: String, type: String): String {
        val s = norm(sem)
        return when {
            s == "POSITION" || s == "SV_POSITION" -> fit("float4(n, 0.0, 1.0)", "float4", type)
            s == "TEXCOORD0" -> fit("float2(n.x * 0.5 + 0.5, 0.5 - n.y * 0.5)", "float2", type)
            s.startsWith("COLOR") -> if (dim(type) == 1) "1.0" else "$type(1.0)"
            s == "NORMAL" -> fit("float3(0.0, 0.0, 1.0)", "float3", type)
            else -> zero(type)
        }
    }

    private fun wrapper(ps: Func?, vs: Func?, structs: Map<String, Struct>, used: MutableSet<String>): String {
        val w = StringBuilder()
        /** Statements making the arguments of [f] with [value] (sem, type → expression); the argument names. */
        fun args(f: Func, tag: String, value: (String, String) -> String): Pair<String, List<String>> {
            val pre = StringBuilder(); val names = ArrayList<String>()
            f.params.forEachIndexed { i, p ->
                val st = structs[p.type]
                if (st != null) {
                    val n = "hl_${tag}a$i"
                    pre.append("    ${p.type} $n;\n")
                    for (fl in st.fields) pre.append("    $n.${fl.name} = ${value(fl.sem, fl.type)};\n")
                    names += n
                } else if (p.mods.split(' ').contains("out")) {
                    val n = "hl_${tag}a$i"
                    pre.append("    ${p.type} $n = ${zero(p.type)};\n"); names += n
                } else names += value(p.sem, p.type)
            }
            return pre.toString() to names
        }
        /** The result [r] of [f] as the pixel's color. */
        fun color(f: Func, r: String, outs: List<String>): String {
            val st = structs[f.ret]
            if (st != null) {
                val t = st.fields.firstOrNull { norm(it.sem).startsWith("SV_TARGET") || norm(it.sem).startsWith("COLOR") } ?: throw Fail("${f.ret} has no SV_Target member.")
                return fit("$r.${t.name}", t.type, "float4")
            }
            if (f.sem.isEmpty() || !(norm(f.sem).startsWith("SV_TARGET") || norm(f.sem).startsWith("COLOR"))) {
                // a function with an out SV_Target parameter
                f.params.forEachIndexed { i, p -> if (p.mods.split(' ').contains("out") && norm(p.sem).startsWith("SV_TARGET")) return fit(outs[i], p.type, "float4") }
                throw Fail("${f.name}() returns nothing as SV_Target.")
            }
            return fit(r, f.ret, "float4")
        }
        w.append("void mainImage(out float4 fragColor, in float2 fragCoord) {\n")
        w.append("    float2 hl_uv = float2(fragCoord.x / iResolution.x, 1.0 - fragCoord.y / iResolution.y);\n")
        w.append("    float4 hl_pos = float4(fragCoord.x, iResolution.y - fragCoord.y, 0.5, 1.0);\n")
        if (vs == null) {
            val (pre, names) = args(ps!!, "p") { sem, type -> pixelInput(sem, type) }
            w.append(pre)
            val r = if (ps.ret == "void") "" else "${ps.ret} hl_r = "
            w.append("    $r${ps.name}(${names.joinToString(", ")});\n")
            w.append("    fragColor = ${color(ps, "hl_r", names)};\n}\n")
            return w.toString()
        }
        // the vertex shader as a warp of the quad
        val vOut = structs[vs.ret]
        val posMember = if (vOut != null) vOut.fields.firstOrNull { norm(it.sem) == "SV_POSITION" || norm(it.sem) == "POSITION" }?.name?.let { ".$it" }
            ?: throw Fail("${vs.ret} has no SV_Position member.") else ""
        val (vpre, vnames) = args(vs, "v") { sem, type -> vertexInput(sem, type) }
        // the function that says where the quad's corner n goes
        val head = StringBuilder()
        head.append("float4 hl_vs(float2 n) {\n").append(vpre).append("    ${vs.ret} hl_vr = ${vs.name}(${vnames.joinToString(", ")});\n")
        head.append("    return hl_vr$posMember;\n}\n")
        head.append("float2 hl_vsXY(float2 n) {\n    float4 o = hl_vs(n);\n    return o.xy / (abs(o.w) > 0.00001 ? o.w : 1.0);\n}\n")
        val sb = StringBuilder()
        sb.append(head)
        sb.append("void mainImage(out float4 fragColor, in float2 fragCoord) {\n")
        sb.append("    float2 q = float2(fragCoord.x / iResolution.x * 2.0 - 1.0, fragCoord.y / iResolution.y * 2.0 - 1.0);\n")
        sb.append("    float2 n = q;\n")
        sb.append("    for (int k = 0; k < 8; k++) {\n")
        sb.append("        float2 f0 = hl_vsXY(n);\n        float2 f = f0 - q;\n")
        sb.append("        float2 jx = (hl_vsXY(n + float2(0.002, 0.0)) - f0) / 0.002;\n        float2 jy = (hl_vsXY(n + float2(0.0, 0.002)) - f0) / 0.002;\n")
        sb.append("        float det = jx.x * jy.y - jy.x * jx.y;\n        if (abs(det) < 0.0001) break;\n")
        sb.append("        float2 d = float2(jy.y * f.x - jy.x * f.y, -jx.y * f.x + jx.x * f.y) / det;\n")
        sb.append("        n -= clamp(d, float2(-0.5), float2(0.5));\n    }\n")
        sb.append("    if (length(hl_vsXY(n) - q) > 0.01 || abs(n.x) > 1.0 || abs(n.y) > 1.0) { fragColor = float4(0.0); return; }\n")
        sb.append("    float2 hl_uv = float2(fragCoord.x / iResolution.x, 1.0 - fragCoord.y / iResolution.y);\n")
        sb.append("    float4 hl_pos = float4(fragCoord.x, iResolution.y - fragCoord.y, 0.5, 1.0);\n")
        // what the vertex shader gives, by semantic
        val vsPrev = StringBuilder()
        val (vp2, vn2) = args(vs, "w") { sem, type -> vertexInput(sem, type) }
        vsPrev.append(vp2).append("    ${vs.ret} hl_o = ${vs.name}(${vn2.joinToString(", ")});\n")
        sb.append(vsPrev)
        val outs = LinkedHashMap<String, Val>()
        if (vOut != null) for (fl in vOut.fields) outs[norm(fl.sem)] = Val("hl_o.${fl.name}", fl.type) else outs[norm(vs.sem)] = Val("hl_o", vs.ret)
        val restUv = "float2(n.x * 0.5 + 0.5, 0.5 - n.y * 0.5)"
        if (ps == null) {
            val tc = outs["TEXCOORD0"]
            val uv = if (tc != null) fit(tc.expr, tc.type, "float2") else restUv
            used += "hl_flip"
            sb.append("    fragColor = texture(iChannel0, hl_flip($uv));\n}\n")
            return sb.toString()
        }
        fun fromVs(sem: String, type: String): String {
            val s = norm(sem)
            if (s == "SV_POSITION" || s == "POSITION") return fit("hl_pos", "float4", type)
            outs[s]?.let { return fit(it.expr, it.type, type) }
            return pixelInput(sem, type)
        }
        val (ppre, pnames) = args(ps, "p") { sem, type -> fromVs(sem, type) }
        sb.append(ppre)
        sb.append("    ${ps.ret} hl_r = ${ps.name}(${pnames.joinToString(", ")});\n")
        sb.append("    fragColor = ${color(ps, "hl_r", pnames)};\n}\n")
        return sb.toString()
    }

    // ---- the text of the functions ---------------------------------------------------------------------

    /** The rewrites that apply everywhere: intrinsics, casts, textures, matrices, whole numbers. */
    private fun body(text0: String, chan: Map<String, Int>, used: MutableSet<String>, warn: MutableList<String>): String {
        var t = text0
        // Texture2D.Sample… and tex2D
        for ((name, ch) in chan) {
            val re = Regex("\\b${Regex.escape(name)}\\s*\\.\\s*(SampleLevel|SampleBias|SampleGrad|Sample|Load|GetDimensions)\\s*\\(")
            var from = 0
            while (true) {
                val m = re.find(t, from) ?: break
                val open = m.range.last; val close = matching(t, open)
                if (close < 0) throw Fail("Unbalanced parentheses in $name.${m.groupValues[1]}().")
                val a = splitTop(t.substring(open + 1, close), ',').map { it.trim() }
                val rep = when (m.groupValues[1]) {
                    "SampleLevel" -> { used += "hl_flip"; "textureLod(iChannel$ch, hl_flip(${a.getOrElse(1) { "float2(0.0)" }}), ${a.getOrElse(2) { "0.0" }})" }
                    "Load" -> "texelFetch(iChannel$ch, int2(int((${a.getOrElse(0) { "int3(0)" }}).x), int(iResolution.y) - 1 - int((${a.getOrElse(0) { "int3(0)" }}).y)), 0)"
                    "GetDimensions" -> { warn += "GetDimensions is not supported (the size is iResolution)."; "0" }
                    else -> { used += "hl_flip"; "texture(iChannel$ch, hl_flip(${a.getOrElse(1) { "float2(0.0)" }}))" }
                }
                t = t.substring(0, m.range.first) + rep + t.substring(close + 1)
                from = m.range.first + rep.length
            }
        }
        t = rewriteCalls(t, "tex2D") { a -> val ch = chan[a[0]] ?: 0; used += "hl_flip"; "texture(iChannel$ch, hl_flip(${a.getOrElse(1) { "float2(0.0)" }}))" }
        t = rewriteCalls(t, "tex2Dlod") { a -> val ch = chan[a[0]] ?: 0; used += "hl_flip"; "texture(iChannel$ch, hl_flip((${a.getOrElse(1) { "float4(0.0)" }}).xy))" }
        // casts: (float3)x → float3(x)
        t = casts(t)
        // intrinsics
        t = rewriteCalls(t, "mul") { a -> if (a.size != 2) throw Fail("mul() takes two values.") else "((${a[0]}) * (${a[1]}))" }
        t = rewriteCalls(t, "mad") { a -> if (a.size != 3) throw Fail("mad() takes three values.") else "((${a[0]}) * (${a[1]}) + (${a[2]}))" }
        t = rewriteCalls(t, "saturate") { a -> "clamp(${a[0]}, 0.0, 1.0)" }
        t = rewriteCalls(t, "rcp") { a -> "(1.0 / (${a[0]}))" }
        t = rewriteCalls(t, "sincos") { a -> if (a.size != 3) throw Fail("sincos() takes three values.") else "${a[1]} = sin(${a[0]}); ${a[2]} = cos(${a[0]})" }
        for ((from, to) in listOf("lerp" to "mix", "frac" to "fract", "rsqrt" to "inversesqrt", "atan2" to "atan", "ddx" to "dFdx", "ddy" to "dFdy", "ddx_fine" to "dFdx", "ddy_fine" to "dFdy", "ddx_coarse" to "dFdx", "ddy_coarse" to "dFdy")) {
            t = t.replace(Regex("\\b$from\\s*\\("), "$to(")
        }
        if (Regex("\\bfmod\\s*\\(").containsMatchIn(t)) { t = t.replace(Regex("\\bfmod\\s*\\("), "hl_fmod("); used += "hl_fmod" }
        if (Regex("\\blog10\\s*\\(").containsMatchIn(t)) { t = t.replace(Regex("\\blog10\\s*\\("), "hl_log10("); used += "hl_log10" }
        if (Regex("\\b(asfloat|asint|asuint|f16tof32|f32tof16|countbits|reversebits|firstbithigh|firstbitlow|InterlockedAdd|GroupMemoryBarrierWithGroupSync)\\s*\\(").containsMatchIn(t)) warn += "Bit-level intrinsics are not supported by AGSL; the shader may not compile."
        if (Regex("\\._m?\\d\\d\\b").containsMatchIn(t)) warn += "Matrix member access (._11) is not translated."
        t = matrixCtors(t)
        t = floatLiterals(t)
        if ("hl_flip" in used || t.contains("hl_flip(")) used += "hl_flip"
        return t
    }

    /** `float3x3(a, b, c, d, e, f, g, h, i)` fills rows in HLSL, columns in AGSL: the nine values turned. */
    private fun matrixCtors(t0: String): String {
        var t = t0
        val re = Regex("\\bfloat([234])x\\1\\s*\\(")
        var from = 0
        while (true) {
            val m = re.find(t, from) ?: break
            val n = m.groupValues[1].toInt()
            val open = m.range.last; val close = matching(t, open)
            if (close < 0) break
            val a = splitTop(t.substring(open + 1, close), ',').map { it.trim() }
            val rep = if (a.size == n * n) "float${n}x$n(" + (0 until n * n).joinToString(", ") { a[(it % n) * n + it / n] } + ")" else t.substring(m.range.first, close + 1)
            t = t.substring(0, m.range.first) + rep + t.substring(close + 1)
            from = m.range.first + rep.length
        }
        return t
    }

    /**
     * HLSL turns whole numbers into floats where it needs to; GLSL ES does not. In statements that
     * touch no whole-number variable, `2` becomes `2.0` (loop headers, indexes and `#` lines stay).
     */
    private fun floatLiterals(t0: String): String {
        // float3 c = 0.5;  (HLSL widens a number to a vector, GLSL ES does not)
        val t = t0.replace(Regex("\\b(float[234])\\s+(\\w+)\\s*=\\s*(-?(?:\\d+\\.?\\d*|\\.\\d+))\\s*;")) { "${it.groupValues[1]} ${it.groupValues[2]} = ${it.groupValues[1]}(${it.groupValues[3]});" }
        val ints = HashSet<String>()
        for (m in Regex("\\b(?:int|int[234]|uint[234]?)\\s+([^;)]*)").findAll(t)) {
            for (part in m.groupValues[1].split(',')) Regex("^\\s*(\\w+)").find(part)?.let { ints += it.groupValues[1] }
        }
        val intWord = Regex("\\b(int|int[234]|uint[234]?|bool|bool[234]|for|while|switch|case)\\b")
        val intVars = if (ints.isEmpty()) null else Regex("\\b(" + ints.joinToString("|") { Regex.escape(it) } + ")\\b")
        val num = Regex("(?<![\\w.])(\\d+)(?![\\w.])")
        val out = StringBuilder()
        val block = StringBuilder()
        fun flush() {
            if (block.isEmpty()) return
            val parts = Regex("[^;{}]*[;{}]?").findAll(block.toString())
            for (p in parts) {
                val s = p.value
                if (s.isEmpty()) continue
                val skip = intWord.containsMatchIn(s) || s.contains('[') || (intVars?.containsMatchIn(s) == true)
                out.append(if (skip) s else num.replace(s) { it.groupValues[1] + ".0" })
            }
            block.setLength(0)
        }
        for (line in t.split('\n')) {
            if (line.trimStart().startsWith("#")) { flush(); out.append(line).append('\n') } else block.append(line).append('\n')
        }
        flush()
        return out.toString()
    }

    private fun casts(t0: String): String {
        var t = t0
        val re = Regex("\\(\\s*(float|float[234]|int|int[234]|bool|bool[234]|uint)\\s*\\)\\s*")
        var from = 0
        while (true) {
            val m = re.find(t, from) ?: break
            val end = operandEnd(t, m.range.last + 1)
            if (end <= m.range.last + 1) { from = m.range.last + 1; continue }
            val type = if (m.groupValues[1] == "uint") "int" else m.groupValues[1]
            val rep = "$type(" + t.substring(m.range.last + 1, end) + ")"
            t = t.substring(0, m.range.first) + rep + t.substring(end)
            from = m.range.first + rep.length
        }
        return t
    }

    /** The end of the operand starting at [i]: a name or number with calls, indexes and members, or a parenthesis. */
    private fun operandEnd(t: String, i0: Int): Int {
        var i = i0
        while (i < t.length && t[i] == ' ') i++
        if (i < t.length && (t[i] == '-' || t[i] == '+' || t[i] == '!')) return operandEnd(t, i + 1)
        if (i < t.length && t[i] == '(') { val c = matching(t, i); return if (c < 0) i else c + 1 }
        val start = i
        while (i < t.length && (t[i].isLetterOrDigit() || t[i] == '_' || t[i] == '.')) i++
        while (i < t.length && (t[i] == '(' || t[i] == '[')) {
            val c = matching(t, i); if (c < 0) break
            i = c + 1
            while (i < t.length && (t[i].isLetterOrDigit() || t[i] == '_' || t[i] == '.')) i++
        }
        return if (i == start) i0 else i
    }

    /** Every call of [name] replaced by what [f] makes of its arguments. */
    private fun rewriteCalls(text0: String, name: String, f: (List<String>) -> String): String {
        var text = text0
        val re = Regex("\\b${Regex.escape(name)}\\s*\\(")
        var from = 0
        while (true) {
            val m = re.find(text, from) ?: break
            val open = m.range.last; val close = matching(text, open)
            if (close < 0) throw Fail("Unbalanced parentheses in $name().")
            val a = splitTop(text.substring(open + 1, close), ',').map { it.trim() }
            val rep = f(a)
            text = text.substring(0, m.range.first) + rep + text.substring(close + 1)
            from = m.range.first + rep.length
        }
        return text
    }

    // ---- parsing -------------------------------------------------------------------------------------------

    private val QUALIFIERS = Regex("\\b(row_major|column_major|nointerpolation|linear|centroid|noperspective|sample|precise|snorm|unorm|volatile|inline|extern|shared|uniform|in)\\s+")

    /** `float4 name` (arrays and qualifiers dropped) of a declaration without its `;`. */
    private fun declaration(d: String): Pair<String, String>? {
        val s = d.replace(QUALIFIERS, "").replace(Regex("\\[[^\\]]*]"), "").replace(Regex(":\\s*\\w+(\\([^)]*\\))?"), "").trim()
        val m = Regex("^(\\w+)\\s+(\\w+)$").find(s) ?: return null
        return m.groupValues[1] to m.groupValues[2]
    }

    private fun parseStruct(chunk: String): Struct {
        val open = chunk.indexOf('{'); val close = chunk.lastIndexOf('}')
        val name = Regex("^struct\\s+(\\w+)").find(chunk)?.groupValues?.get(1) ?: throw Fail("A struct without a name was found.")
        if (open < 0 || close < open) return Struct(name, emptyList())
        val fields = ArrayList<Field>()
        for (m in chunk.substring(open + 1, close).split(';')) {
            val s = m.trim(); if (s.isEmpty()) continue
            val sem = Regex(":\\s*(\\w+)\\s*$").find(s)?.groupValues?.get(1) ?: ""
            val d = declaration(s.replace(Regex(":\\s*\\w+\\s*$"), "")) ?: continue
            fields += Field(d.first, d.second, sem)
        }
        return Struct(name, fields)
    }

    private fun isFunction(chunk: String): Boolean {
        val b = chunk.indexOf('{')
        val head = if (b < 0) chunk else chunk.substring(0, b)
        return Regex("^[\\w\\s<>]*\\w\\s+\\w+\\s*\\(").containsMatchIn(head.trim()) && !head.contains('=')
    }

    /** A function with a body; a prototype is null (kept as it is). */
    private fun parseFunction(chunk: String): Func? {
        val m = Regex("^((?:(?:static|inline|precise|const)\\s+)*)([\\w<>]+)\\s+(\\w+)\\s*\\(").find(chunk) ?: return null
        val open = m.range.last; val close = matching(chunk, open)
        if (close < 0) return null
        var rest = chunk.substring(close + 1).trim()
        var sem = ""
        Regex("^:\\s*(\\w+)").find(rest)?.let { sem = it.groupValues[1]; rest = rest.substring(it.range.last + 1).trim() }
        if (!rest.startsWith("{")) return null
        val params = splitTop(chunk.substring(open + 1, close), ',').map { it.trim() }.filter { it.isNotEmpty() && it != "void" }.map { p ->
            val pm = Regex("^((?:(?:in|out|inout|uniform|const|linear|nointerpolation|centroid|noperspective|precise|sample)\\s+)*)([\\w<>]+)\\s+(\\w+)\\s*(?:\\[[^\\]]*])?\\s*(?::\\s*(\\w+))?\\s*(?:=.*)?$", RegexOption.DOT_MATCHES_ALL).find(p)
                ?: throw Fail("Could not read the parameter \"$p\" of ${m.groupValues[3]}().")
            val mods = pm.groupValues[1].trim().replace(Regex("\\s+"), " ")
            Param(mods, pm.groupValues[2], pm.groupValues[3], pm.groupValues[4])
        }
        return Func(m.groupValues[2], m.groupValues[3], params, sem, rest)
    }

    /** The top-level pieces: `#` lines, functions, structs, buffers and declarations ending in `;`. */
    private fun topLevel(text: String): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        var paren = 0; var brace = 0
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch == '#' && brace == 0 && paren == 0 && sb.isBlank()) {
                var j = i
                while (j < text.length && text[j] != '\n') { if (text[j] == '\\' && j + 1 < text.length && text[j + 1] == '\n') j++; j++ }
                out += text.substring(i, j)
                i = j; sb.setLength(0); continue
            }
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
                        val semi = j < text.length && text[j] == ';'
                        if (!semi) { out += sb.toString(); sb.setLength(0) }
                    }
                }
                ';' -> if (brace == 0 && paren == 0) { out += sb.toString(); sb.setLength(0) }
            }
            i++
        }
        if (sb.isNotBlank()) out += sb.toString()
        return out
    }

    // ---- text helpers ------------------------------------------------------------------------------------------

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

    private fun splitTop(s: String, sep: Char): List<String> {
        val out = ArrayList<String>(); var d = 0; var start = 0
        for (i in s.indices) {
            when (s[i]) { '(', '[', '{' -> d++; ')', ']', '}' -> d--; sep -> if (d == 0) { out += s.substring(start, i); start = i + 1 } }
        }
        out += s.substring(start)
        return out
    }
}
