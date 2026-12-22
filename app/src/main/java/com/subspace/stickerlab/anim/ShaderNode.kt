package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ShaderDef

/** A uniform of a Shader node's shader: [name], its [kind] and the plan values (IR indices) that feed it. */
internal class ShUni(val name: String, val kind: Int, val idx: IntArray) {
    companion object {
        const val FLOAT = 0
        const val INT = 1
        const val VEC2 = 2
        const val VEC3 = 3
        const val VEC4 = 4
    }
}

/**
 * The Shader node ([TYPE], docs/shader-import.md): a GLSL (Shadertoy) or HLSL shader in the graph.
 * Its pictures (iChannel0..3) are image inputs, every uniform is a socket (numbers, whole numbers,
 * colors; a toggle or choice is a setting), and the result is an image (and its color at this
 * pixel). The shader runs as a stage of its own ([NodeStage.Shader]), on the GPU only.
 *
 * Like Math stacks and Effect stacks, the node's definition is made per node from its source
 * ([def], [NodeLib.of]); a node without a shader ([base]) passes its picture on.
 */
internal object ShaderNode {
    const val TYPE = "shader"
    const val LOOP = "sh_loop"
    const val START = "sh_start"
    const val TMODE = "sh_tmode"
    const val OUT = "sh_out"

    /** What a new Shader node starts with: it shows every kind of setting, and reads the picture. */
    val STARTER = ShaderDef(
        "starter", "Wavy tint",
        """
        uniform float uWave;   // @range 0 40 12 "Waves"
        uniform float uShift;  // @range 0 0.1 0.02 "Shift"
        uniform vec3  uTint;   // @color FFFFFF "Tint"
        void mainImage(out vec4 fragColor, in vec2 fragCoord) {
            vec2 uv = fragCoord / iResolution.xy;
            uv.x += sin(uv.y * uWave + iTime * 6.2831853) * uShift;
            fragColor = texture(iChannel0, uv) * vec4(uTint, 1.0);
        }
        """.trimIndent(),
    )

    private val translations = object : LinkedHashMap<ShaderDef, ShaderTranslation>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<ShaderDef, ShaderTranslation>?) = size > 48
    }

    /** [def] translated for the node (made once). */
    @Synchronized
    fun translated(def: ShaderDef): ShaderTranslation = translations.getOrPut(def) {
        ShadertoyTranslator.translate(def.glsl, def.exposed, node = true, hlsl = def.hlsl)
    }

    private val defs0 = object : LinkedHashMap<ShaderDef, NodeDef>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<ShaderDef, NodeDef>?) = size > 48
    }

    /** The definition of a Shader node with source [sd]. */
    @Synchronized
    fun def(sd: ShaderDef): NodeDef = defs0.getOrPut(sd) { make(sd) }

    /** The node without a shader (what the add menu offers; a new node gets [STARTER]). */
    val base: NodeDef by lazy { make(null) }

    val defs: List<NodeDef> get() = listOf(base)

    private fun make(sd: ShaderDef?): NodeDef = with(NodeDsl) {
        val tr = sd?.let { translated(it) }
        val ok = tr != null && tr.error == null
        val ins = ArrayList<Sock>()
        val props = ArrayList<Prop>()
        for (k in 0..3) ins += Sock("ch$k", if (k == 0) "iChannel0" else "iChannel$k (noise)", ST.IMAGE, implicit = if (k == 0) Implicit.ELEMENT else Implicit.NONE)
        if (tr != null && ok) {
            for (p in tr.params) when {
                p.kind == ParamKind.BOOL -> props += toggle(p.key, p.label, p.def > 0.5f)
                p.kind == ParamKind.CHOICE -> props += Prop(p.key, p.label, p.def.toInt(), p.options)
                p.kind == ParamKind.INT -> ins += fIn(p.key, p.label, p.def, p.min, p.max, 1f, uniform = true)
                else -> ins += fIn(p.key, p.label, p.def, p.min, p.max, ((p.max - p.min) / 100f).coerceIn(0.0001f, 0.01f), uniform = true)
            }
            for (c in tr.colors) ins += Sock(c.key, c.label, ST.COLOR, defColor = c.def, uniformOnly = true)
            ins += fIn(LOOP, "Loop length (s)", 6f, 0.5f, 30f, 0.1f, uniform = true)
            ins += fIn(START, "Start time (s)", 0f, 0f, 120f, 0.1f, uniform = true)
            props += choice(TMODE, "Loop type", 0, "Cross-fade (seamless)", "Ping-pong", "Wrap (may jump)")
            props += choice(OUT, "Result", if (tr.usesInput) 1 else 0, "Replace (opaque)", "Keep element shape", "Shader alpha over element")
        }
        NodeDef(
            TYPE, "Shader", NodeCat.SPECIAL,
            "A GLSL (Shadertoy) or HLSL shader. Its pictures and settings are sockets. Runs on the GPU only.",
            ins, listOf(iOut("image", "Image"), cOut("color", "Color")), props,
        ) {
            if (sd == null || tr == null || !ok) {
                if (tr?.error != null) error(tr.error)
                outImg("image") { img("ch0") }
                out("color") { here(img("ch0")) }
            } else {
                val srcs = IntArray(4) { k -> if (k == 0 || linked("ch$k")) img("ch$k") else -1 }
                val im by lazy {
                    val unis = ArrayList<ShUni>()
                    // the shader's time: the loop length, how the loop closes
                    val loop = ir.max(uni(LOOP), c(0.1f))
                    val start = uni(START)
                    val t = time
                    val mode = prop(TMODE)
                    val phase = if (mode == 1) ir.sub(c(1f), ir.abs(ir.sub(ir.mul(t, c(2f)), c(1f)))) else t
                    val t0 = ir.add(start, ir.mul(phase, loop))
                    unis += ShUni("sh_t0", ShUni.FLOAT, intArrayOf(t0))
                    unis += ShUni("sh_t1", ShUni.FLOAT, intArrayOf(ir.sub(t0, loop)))
                    unis += ShUni("sh_w", ShUni.FLOAT, intArrayOf(if (mode == 0) ir.mul(ir.mul(t, t), ir.sub(c(3f), ir.mul(c(2f), t))) else c(0f)))
                    unis += ShUni("sh_out", ShUni.FLOAT, intArrayOf(c(prop(OUT).toFloat())))
                    for (p in tr.params) when {
                        p.kind == ParamKind.BOOL -> unis += ShUni(p.uniform, ShUni.FLOAT, intArrayOf(c(prop(p.key).toFloat())))
                        p.kind == ParamKind.CHOICE -> unis += ShUni(p.uniform, ShUni.INT, intArrayOf(c(prop(p.key).toFloat())))
                        p.kind == ParamKind.INT -> unis += ShUni(p.uniform, ShUni.INT, intArrayOf(uni(p.key)))
                        p.width == 2 -> if (p.comp == 0) {
                            val y = tr.params.firstOrNull { it.uniform == p.uniform && it.comp == 1 }
                            unis += ShUni(p.uniform, ShUni.VEC2, intArrayOf(uni(p.key), y?.let { uni(it.key) } ?: c(0f)))
                        }
                        else -> unis += ShUni(p.uniform, ShUni.FLOAT, intArrayOf(uni(p.key)))
                    }
                    for (cl in tr.colors) {
                        val v = col(cl.key)
                        if ((0 until 4).any { ir.vary[v[it]] }) error("${cl.label} must be the same everywhere (not per pixel)")
                        unis += if (cl.alpha) ShUni(cl.uniform, ShUni.VEC4, intArrayOf(v.x, v.y, v.z, v.w)) else ShUni(cl.uniform, ShUni.VEC3, intArrayOf(v.x, v.y, v.z))
                    }
                    shader(srcs, sd, unis)
                }
                outImg("image") { im }
                out("color") { here(im) }
            }
        }
    }

    /** Sets the shader's uniforms [unis] from the plan's values [vals]. */
    fun apply(rs: RuntimeShader, unis: List<ShUni>, vals: FloatArray) {
        fun v(i: Int) = vals.getOrElse(i) { 0f }
        for (u in unis) runCatching {
            when (u.kind) {
                ShUni.FLOAT -> rs.setFloatUniform(u.name, v(u.idx[0]))
                ShUni.INT -> rs.setIntUniform(u.name, Math.round(v(u.idx[0])))
                ShUni.VEC2 -> rs.setFloatUniform(u.name, v(u.idx[0]), v(u.idx[1]))
                ShUni.VEC3 -> rs.setFloatUniform(u.name, v(u.idx[0]), v(u.idx[1]), v(u.idx[2]))
                else -> rs.setFloatUniform(u.name, v(u.idx[0]), v(u.idx[1]), v(u.idx[2]), v(u.idx[3]))
            }
        }
    }
}
