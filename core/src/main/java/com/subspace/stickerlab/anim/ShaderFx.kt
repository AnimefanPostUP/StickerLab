package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.RuntimeShader
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectSpec
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ColorSpec
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.ShaderDef
import com.subspace.stickerlab.data.Effect

/** An imported shader, translated once: its AGSL and the [spec] its settings make. */
class CompiledShader(val def: ShaderDef, val tr: ShaderTranslation, val spec: EffectSpec)

/**
 * Imported Shadertoy-style shaders as effects ([EffectType.SHADER_FX], docs/shader-import.md). The
 * effect is one type; each mod carries its own [ShaderDef], so its settings (the shader's
 * uniforms) come from [compiled] instead of the type's fixed list. GPU only: the CPU renderer
 * leaves such an effect out.
 */
object ShaderImport {
    /** The type's own spec: what a Shader effect without a shader is (never offered in the menu). */
    val baseSpec = EffectSpec(
        EffectType.SHADER_FX, "Imported shader", EffectGroup.OVERLAY,
        description = "A Shadertoy-style GLSL shader, imported with its settings. Add one with the Import shader button.",
    )

    const val LOOP = "sh_loop"
    const val START = "sh_start"
    const val TMODE = "sh_tmode"
    const val OUT = "sh_out"
    const val MOUSE = "sh_mouse"
    const val MOUSE_X = "sh_mx"
    const val MOUSE_Y = "sh_my"

    private val cache = object : LinkedHashMap<ShaderDef, CompiledShader>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<ShaderDef, CompiledShader>?) = size > 48
    }

    @Synchronized
    fun compiled(def: ShaderDef): CompiledShader = cache.getOrPut(def) { build(def) }

    private fun build(def: ShaderDef): CompiledShader {
        val tr = ShadertoyTranslator.translate(def.glsl, def.exposed, hlsl = def.hlsl)
        val params = ArrayList<ParamSpec>()
        for (p in tr.params) {
            params += ParamSpec(p.key, p.label, p.min, p.max, p.def, p.kind, p.options, format = if (p.kind == ParamKind.INT) "%.0f" else null)
        }
        params += ParamSpec(LOOP, "Loop length (s)", 0.5f, 30f, 6f)
        params += ParamSpec(TMODE, "Loop type", 0f, 2f, 0f, ParamKind.CHOICE, listOf("Cross-fade (seamless)", "Ping-pong", "Wrap (may jump)"))
        params += ParamSpec(START, "Start time (s)", 0f, 120f, 0f)
        params += ParamSpec(OUT, "Result", 0f, 2f, if (tr.usesInput) 1f else 0f, ParamKind.CHOICE, listOf("Replace (opaque)", "Keep element shape", "Shader alpha over element"))
        if (tr.usesMouse) {
            params += ParamSpec(MOUSE, "Use mouse", 0f, 1f, 0f, ParamKind.BOOL)
            params += ParamSpec(MOUSE_X, "Mouse X", 0f, 1f, 0.5f, visible = { k -> k(MOUSE) > 0.5f })
            params += ParamSpec(MOUSE_Y, "Mouse Y", 0f, 1f, 0.5f, visible = { k -> k(MOUSE) > 0.5f })
        }
        val colors = tr.colors.map { ColorSpec(it.key, it.label, it.def) }
        val note = when {
            tr.error != null -> "Could not use this shader: ${tr.error}"
            else -> "Imported shader (GLSL). The loop length sets how many seconds of the shader's time one loop shows."
        }
        val spec = EffectSpec(EffectType.SHADER_FX, def.name.ifBlank { "Imported shader" }, EffectGroup.OVERLAY, params, colors, description = note)
        return CompiledShader(def, tr, spec)
    }

    /** The compile error of [agsl] on this device (null = it compiles). */
    fun check(agsl: String): String? = try {
        RuntimeShader(agsl); null
    } catch (e: RuntimeException) {
        (e.message ?: "does not compile").lines().firstOrNull { it.contains("error") }?.trim() ?: e.message
    }
}

/** The shader effect [m]: its AGSL over the layer (the layer is what `iChannel0` reads). */
fun Effects.drawShaderFx(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val def = m.shader ?: return Effects.Out.NONE
    val cs = ShaderImport.compiled(def)
    if (cs.tr.error != null) return Effects.Out.NONE
    val g = this as? GpuEffects ?: return Effects.Out.NONE
    val tr = cs.tr

    // shader time: seamless by default (the end of the loop blends into the start)
    val loop = m.p(ShaderImport.LOOP).coerceAtLeast(0.1f)
    val start = m.p(ShaderImport.START)
    val t = ctx.t
    val t0: Float; var t1 = 0f; var xf = 0f
    when (m.i(ShaderImport.TMODE)) {
        1 -> t0 = start + (if (t < 0.5f) 2f * t else 2f - 2f * t) * loop
        2 -> t0 = start + t * loop
        else -> { t0 = start + t * loop; t1 = t0 - loop; xf = t * t * (3f - 2f * t) }
    }
    val mouse = m.p(ShaderImport.MOUSE) > 0.5f
    val sh = GpuPorts.make("shader ${def.name}", tr.agsl) {
        setFloatUniform("iResolution", this@drawShaderFx.w.toFloat(), this@drawShaderFx.h.toFloat(), 1f)
        if (mouse) {
            val mx = m.p(ShaderImport.MOUSE_X) * this@drawShaderFx.w; val my = (1f - m.p(ShaderImport.MOUSE_Y)) * this@drawShaderFx.h
            setFloatUniform("iMouse", mx, my, mx, my)
        } else setFloatUniform("iMouse", 0f, 0f, 0f, 0f)
        setFloatUniform("iDate", 2025f, 5f, 15f, 43200f + t0)
        setFloatUniform("sh_t0", t0)
        setFloatUniform("sh_t1", t1)
        setFloatUniform("sh_w", xf)
        setFloatUniform("sh_out", m.i(ShaderImport.OUT).toFloat())
        for (p in tr.params) {
            when {
                p.kind == ParamKind.BOOL -> setFloatUniform(p.uniform, if (m.p(p.key) > 0.5f) 1f else 0f)
                p.kind == ParamKind.INT || p.kind == ParamKind.CHOICE -> setIntUniform(p.uniform, m.i(p.key))
                p.width == 2 -> if (p.comp == 0) {
                    val y = tr.params.firstOrNull { it.uniform == p.uniform && it.comp == 1 }
                    setFloatUniform(p.uniform, m.p(p.key), y?.let { m.p(it.key) } ?: 0f)
                }
                else -> setFloatUniform(p.uniform, m.p(p.key))
            }
        }
        for (col in tr.colors) {
            val v = m.c(col.key)
            val r = ((v shr 16) and 0xFF) / 255f; val gr = ((v shr 8) and 0xFF) / 255f; val b = (v and 0xFF) / 255f
            if (col.alpha) setFloatUniform(col.uniform, r, gr, b, (v ushr 24) / 255f) else setFloatUniform(col.uniform, r, gr, b)
        }
    } ?: return Effects.Out.NONE
    g.drawInPlace(ctx.layer, sh, c)
    return Effects.Out.DRAWN
}
