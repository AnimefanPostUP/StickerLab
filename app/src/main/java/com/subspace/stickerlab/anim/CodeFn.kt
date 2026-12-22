package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.ShaderDef

/**
 * The Code function node ([TYPE], docs/shader-import.md): a node that is one function written in
 * GLSL or HLSL. The last function of its code is the node: its parameters are the node's inputs
 * (`float` = number, `float2` / `float3` = vector, `float4` = color, `int` / `bool` = number), its
 * return value the output. The functions above it are helpers.
 *
 * ```
 * // @in amount 0 1 0.5 "Amount"        min max default "Label"   (a color: // @in tint color FF8040 "Tint")
 * float4 tintColor(float4 color, float amount, float4 tint) { return float4(mix(color.rgb, tint.rgb, amount), color.a); }
 * ```
 *
 * Used alone it is a node as it is: unlinked inputs are its own values, the result is a field.
 * **Wired to other code nodes it is combined with them**: the whole chain becomes one generated shader
 * that calls the functions one after the other ([stage]); only one pass is spent. An input that comes
 * from an ordinary node is a uniform when it does not change per pixel, else it is rendered to a
 * picture and read at the pixel (8 bits, 0..1: at most 4 of those per chain). A parameter called
 * `uv` (`float2`) gets the pixel's place (0..1 over the layer, y up); a `float4` called `color`
 * starts as the element's color.
 */
internal object CodeFn {
    const val TYPE = "code_fn"

    /** The function every new Code node starts with. */
    val STARTER = ShaderDef(
        "starter", "Tint",
        """
        // @in amount 0 1 0.5 "Amount"
        // @in tint color FF8040 "Tint"
        vec4 tintColor(vec4 color, float amount, vec4 tint) {
            return vec4(mix(color.rgb, tint.rgb, amount), color.a);
        }
        """.trimIndent(),
    )

    /** A parameter of the function: a socket (or, for `uv`, the pixel's place). */
    class P(
        val name: String, val type: String, val sock: ST, val label: String, val min: Float, val max: Float,
        val def: FloatArray, val defColor: Int, val uv: Boolean, val element: Boolean,
    )

    /** The function of a Code node: [fn] ([ret]), its [params], the top-level [names] it declares and its [lib] (all its code). */
    class Sig(val fn: String, val ret: String, val params: List<P>, val names: List<String>, val lib: String, val error: String?)

    private val cache = object : LinkedHashMap<ShaderDef, Sig>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<ShaderDef, Sig>?) = size > 64
    }

    @Synchronized
    fun sig(def: ShaderDef): Sig = cache.getOrPut(def) { parse(def) }

    private val TYPES = setOf("float", "float2", "float3", "float4", "int", "bool")
    private val RET = setOf("float", "float2", "float3", "float4")
    private val ELEMENT_NAMES = setOf("color", "col", "src", "base", "image", "input", "tex")

    private fun bad(msg: String) = Sig("", "float", emptyList(), emptyList(), "", msg)

    private fun stOf(type: String, color: Boolean) = when {
        type == "float4" || ((type == "float3") && color) -> ST.COLOR
        type == "float2" || type == "float3" -> ST.VECTOR
        else -> ST.FLOAT
    }

    private fun parse(def: ShaderDef): Sig {
        val lib = try {
            if (def.hlsl) HlslTranslator.convert(def.glsl, library = true).glsl else def.glsl
        } catch (e: HlslTranslator.Fail) { return bad(e.message ?: "Could not read the code.") }
        val text = norm(stripComments(lib))
        val depth = IntArray(text.length + 1)
        var d = 0
        for (i in text.indices) { depth[i] = d; if (text[i] == '{') d++ else if (text[i] == '}') d-- }
        class F(val ret: String, val name: String, val params: String)
        val funcs = ArrayList<F>()
        for (m in Regex("\\b(\\w+)\\s+(\\w+)\\s*\\(([^()]*)\\)\\s*\\{").findAll(text)) if (depth[m.range.first] == 0) funcs += F(m.groupValues[1], m.groupValues[2], m.groupValues[3])
        val entry = funcs.lastOrNull { it.ret in RET } ?: return bad("Write a function that returns float, float2, float3 or float4: its parameters are the inputs.")
        val notes = annotations(def.glsl)
        val params = ArrayList<P>()
        for (part in splitTop(entry.params).map { it.trim() }.filter { it.isNotEmpty() && it != "void" }) {
            val m = Regex("^(?:(?:in|const|highp|mediump|lowp)\\s+)*(\\w+)\\s+(\\w+)\\s*$").find(part)
            if (m == null || Regex("\\b(out|inout)\\b").containsMatchIn(part)) return bad("Parameter \"$part\" of ${entry.name}() cannot be an input (use in parameters of float, float2, float3, float4, int or bool).")
            val type = m.groupValues[1]; val name = m.groupValues[2]
            if (type !in TYPES) return bad("Parameter $name of ${entry.name}() has the type $type: use float, float2, float3, float4, int or bool.")
            params += param(name, type, notes[name])
        }
        // names to make unique when several Code nodes share one shader
        val names = LinkedHashSet<String>()
        funcs.forEach { names += it.name }
        for (m in Regex("\\bstruct\\s+(\\w+)").findAll(text)) names += m.groupValues[1]
        for (m in Regex("\\b(?:const\\s+)?(?:float[234]?|int[234]?|bool)\\s+(\\w+)\\s*(?:=|\\[|;)").findAll(text)) if (depth[m.range.first] == 0) names += m.groupValues[1]
        names -= "main"
        return Sig(entry.name, entry.ret, params, names.toList(), lib, null)
    }

    private fun param(name: String, type: String, note: List<String>?): P {
        val toks = note.orEmpty()
        val label = toks.firstOrNull { it.startsWith("\"") }?.trim('"') ?: ShadertoyTranslator.pretty(name)
        val rest = toks.filter { !it.startsWith("\"") }
        val colorNote = rest.firstOrNull() == "color"
        val st = stOf(type, colorNote)
        if (name == "uv" && type == "float2") return P(name, type, ST.VECTOR, label, 0f, 1f, floatArrayOf(0f, 0f, 0f), 0, uv = true, element = false)
        val nums = rest.mapNotNull { it.toFloatOrNull() }
        val hex = if (colorNote) rest.getOrNull(1)?.removePrefix("#")?.takeIf { it.matches(Regex("[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) } else null
        val defColor = when {
            hex == null -> 0xFF808080.toInt()
            hex.length == 6 -> (0xFF000000 or hex.toLong(16)).toInt()
            else -> ((hex.substring(6).toLong(16) shl 24) or hex.substring(0, 6).toLong(16)).toInt()
        }
        val ranged = nums.size >= 3
        val lo = if (ranged) minOf(nums[0], nums[1]) else -1e4f
        val hi = if (ranged) maxOf(nums[0], nums[1]) else 1e4f
        val def = FloatArray(3) { i -> nums.getOrNull(2 + i) ?: 0f }
        val element = type == "float4" && note == null && name.lowercase() in ELEMENT_NAMES
        return P(name, type, st, label, lo, hi, def, defColor, uv = false, element = element)
    }

    /** `// @in name …` lines: the words after the name (quoted text kept with its quotes). */
    private fun annotations(src: String): Map<String, List<String>> {
        val out = HashMap<String, List<String>>()
        for (line in src.lines()) {
            val m = Regex("^\\s*//\\s*@in\\s+(\\w+)\\s*(.*)$").find(line) ?: continue
            out[m.groupValues[1]] = Regex("\"[^\"]*\"|\\S+").findAll(m.groupValues[2]).map { it.value }.toList()
        }
        return out
    }

    private fun norm(t: String): String = t.replace(Regex("\\bvec([234])\\b"), "float$1").replace(Regex("\\bhalf([234]?)\\b"), "float$1")
        .replace(Regex("\\b(highp|mediump|lowp)\\s+"), "")

    private fun stripComments(s: String): String = s.replace(Regex("/\\*[\\s\\S]*?\\*/"), " ").replace(Regex("//[^\\n]*"), "")

    private fun splitTop(s: String): List<String> {
        val out = ArrayList<String>(); var d = 0; var st = 0
        for (i in s.indices) when (s[i]) { '(' , '[' -> d++; ')', ']' -> d--; ',' -> if (d == 0) { out += s.substring(st, i); st = i + 1 } }
        out += s.substring(st)
        return out
    }

    // ---- the node ---------------------------------------------------------------------------------------------

    private val defs0 = object : LinkedHashMap<ShaderDef, NodeDef>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<ShaderDef, NodeDef>?) = size > 64
    }

    /** The definition of a Code node with source [sd]: a socket per parameter, one output. */
    @Synchronized
    fun def(sd: ShaderDef): NodeDef = defs0.getOrPut(sd) { make(sd) }

    val base: NodeDef by lazy { make(null) }
    val defs: List<NodeDef> get() = listOf(base)

    private fun sockOf(p: P): Sock = when (p.sock) {
        ST.COLOR -> Sock(p.name, p.label, ST.COLOR, defColor = p.defColor, implicit = if (p.element) Implicit.ELEMENT_COLOR else Implicit.NONE)
        ST.VECTOR -> Sock(p.name, p.label, ST.VECTOR, p.def, min = p.min, max = p.max)
        else -> Sock(p.name, p.label, ST.FLOAT, p.def, min = p.min, max = p.max, step = if (p.type == "int" || p.type == "bool") 1f else 0.01f)
    }

    private fun make(sd: ShaderDef?): NodeDef {
        val sig = sd?.let { sig(it) }
        val ok = sig != null && sig.error == null
        val ins = if (ok) sig!!.params.filter { !it.uv }.map { sockOf(it) } else emptyList()
        val outs = listOf(Sock("out", if (ok) sig!!.fn else "Result", if (ok) stOf(sig!!.ret, false) else ST.FLOAT), Sock("image", "Image", ST.IMAGE))
        return NodeDef(
            TYPE, "Code function", NodeCat.SPECIAL,
            "One function written in GLSL or HLSL: its parameters are the inputs, its result the output. Wired to other code functions they are combined into one shader. Runs on the GPU only.",
            ins, outs, emptyList(),
        ) {
            if (!ok || sd == null || sig == null) {
                error(sig?.error ?: "No code yet")
                out("out") { V.all(c(0f)) }
                outImg("image") { layerImg() }
            } else {
                val im by lazy { stage(this, sig) }
                outImg("image") { im }
                out("out") {
                    val v = here(im)
                    when (sig.ret) { "float" -> V.all(v.x); "float2" -> V(v.x, v.y, c(0f), c(1f)); "float3" -> V(v.x, v.y, v.z, c(1f)); else -> v }
                }
            }
        }
    }

    // ---- combining ------------------------------------------------------------------------------------------------

    private class Prog {
        val decl = StringBuilder()
        val lib = StringBuilder()
        val body = StringBuilder()
        val unis = ArrayList<ShUni>()
        val srcs = IntArray(4) { -1 }
        var nch = 0
        var count = 0
        val done = HashMap<String, String>()
    }

    private fun dim(t: String) = when (t) { "float2" -> 2; "float3" -> 3; "float4" -> 4; else -> 1 }

    /** [e] of type [from] as type [to]: cut, padded with 0 (and 1 for alpha), or a number widened. */
    private fun fit(e: String, from: String, to: String): String {
        val a = dim(from); val b = dim(to)
        val base = when {
            a == b -> if (from == "int" || from == "bool") "float($e)" else e
            b < a -> if (b == 1) "($e).x" else "($e).${"xyzw".substring(0, b)}"
            a == 1 -> "float$b($e)"
            else -> "float$b($e, ${(a until b).joinToString(", ") { if (it == 3) "1.0" else "0.0" }})"
        }
        return when (to) { "int" -> "int($base)"; "bool" -> "(($base) > 0.5)"; else -> base }
    }

    private fun renamed(sig: Sig, prefix: String): String {
        var t = sig.lib
        for (n in sig.names.sortedByDescending { it.length }) t = t.replace(Regex("\\b${Regex.escape(n)}\\b"), prefix + n)
        return t
    }

    /** The code that calls node [n]'s function (and the functions feeding it) in [p]; the variable holding its result. */
    private fun emit(p: Prog, nb: NB, n: GNode): String {
        p.done[n.id]?.let { return it }
        val def = n.shader ?: return "0.0"
        val s = sig(def)
        val k = p.count++
        p.lib.append(renamed(s, "c${k}_")).append('\n')
        val args = ArrayList<String>()
        for (pa in s.params) {
            if (pa.uv) { args += "uv"; continue }
            val src = nb.codeSource(pa.name)
            if (src != null) {
                val peer = if (src.id == nb.node.id) nb else nb.peer(src.id)
                if (peer != null) {
                    val v = emit(p, peer, src)
                    args += fit(v, sig(src.shader!!).ret, pa.type)
                    continue
                }
            }
            val ir = nb.ir
            val v = nb.inp(pa.name)
            val n1 = dim(pa.type)
            val comps = IntArray(n1) { v[it] }
            if (comps.none { ir.vary[it] }) {
                val name = "cu${k}_${pa.name}"
                p.decl.append("uniform float${if (n1 > 1) n1.toString() else ""} $name;\n")
                p.unis += ShUni(name, when (n1) { 1 -> ShUni.FLOAT; 2 -> ShUni.VEC2; 3 -> ShUni.VEC3; else -> ShUni.VEC4 }, comps)
                args += when (pa.type) { "int" -> "int($name)"; "bool" -> "($name > 0.5)"; else -> name }
            } else if (p.nch < 4) {
                val col = when (pa.sock) {
                    ST.FLOAT -> V(v.x, v.x, v.x, nb.c(1f))
                    ST.VECTOR -> V(v.x, v.y, v.z, nb.c(1f))
                    else -> v
                }
                val ch = p.nch++
                p.srcs[ch] = nb.bake(col)
                args += fit("texture(iChannel$ch, uv)", "float4", pa.type)
            } else {
                nb.error("At most 4 inputs that change per pixel can come from ordinary nodes into one chain of code functions (${pa.label} is the fifth)")
                args += when (pa.type) { "int", "bool" -> "0"; "float" -> "0.0"; else -> "float$n1(0.0)" }
            }
        }
        val name = "v$k"
        p.body.append("    float${if (dim(s.ret) > 1) dim(s.ret).toString() else ""} $name = c${k}_${s.fn}(${args.joinToString(", ")});\n")
        p.done[n.id] = name
        return name
    }

    /** The result of the chain of Code nodes ending in [nb]'s node, as an image: one generated shader, one stage. */
    private fun stage(nb: NB, sig: Sig): Int {
        val p = Prog()
        val root = emit(p, nb, nb.node)
        val color = when (sig.ret) { "float" -> "float4($root, $root, $root, 1.0)"; else -> fit(root, sig.ret, "float4") }
        val glsl = buildString {
            append(p.decl).append(p.lib)
            append("void mainImage(out vec4 fragColor, in vec2 fragCoord) {\n    vec2 uv = fragCoord / iResolution.xy;\n")
            append(p.body).append("    fragColor = $color;\n}\n")
        }
        val sd = ShaderDef("code", "Code", glsl)
        val tr = ShaderNode.translated(sd)
        if (tr.error != null) { nb.error(tr.error); return nb.layerImg() }
        val unis = ArrayList<ShUni>()
        for (n in listOf("sh_t0", "sh_t1", "sh_w")) unis += ShUni(n, ShUni.FLOAT, intArrayOf(nb.c(0f)))
        unis += ShUni("sh_out", ShUni.FLOAT, intArrayOf(nb.c(3f)))
        unis += p.unis
        val srcs = p.srcs.copyOf()
        if (p.nch == 0) srcs[0] = nb.layerImg()
        return nb.shader(srcs, sd, unis)
    }

    /** [sd] as a shader of its own (every input a uniform): for the code editor to check it on this phone. */
    fun standalone(sd: ShaderDef): ShaderTranslation? {
        val s = sig(sd)
        if (s.error != null) return null
        val decl = StringBuilder(); val args = ArrayList<String>()
        for (pa in s.params) {
            if (pa.uv) { args += "uv"; continue }
            val n1 = dim(pa.type)
            decl.append("uniform float${if (n1 > 1) n1.toString() else ""} cu0_${pa.name};\n")
            args += when (pa.type) { "int" -> "int(cu0_${pa.name})"; "bool" -> "(cu0_${pa.name} > 0.5)"; else -> "cu0_${pa.name}" }
        }
        val call = "c0_${s.fn}(${args.joinToString(", ")})"
        val color = if (s.ret == "float") "float4($call, 0.0, 0.0, 1.0)" else fit(call, s.ret, "float4")
        val glsl = decl.toString() + renamed(s, "c0_") + "void mainImage(out vec4 fragColor, in vec2 fragCoord) {\n    vec2 uv = fragCoord / iResolution.xy;\n    fragColor = $color;\n}\n"
        return ShadertoyTranslator.translate(glsl, node = true)
    }

    /** "tintColor(color, amount, tint) → float4" for the editor. */
    fun summary(s: Sig): String = "${s.fn}(${s.params.filter { !it.uv }.joinToString(", ") { it.label }}) → ${s.ret}"
}
