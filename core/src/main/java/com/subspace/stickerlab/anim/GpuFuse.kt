package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RuntimeShader
import android.graphics.Shader
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect

/**
 * Color effects one after the other, and Node effects that only recolor, as one shader ([GpuFast.fuse]). Each only turns a pixel's own
 * color into another, so a run of them needs one picture instead of up to three for each (its
 * result, cut to the layer, put onto the layer). Their sources are put into one ([Fused]): every
 * global gets the number of its effect behind its name, and each reads the color the one before
 * it left instead of the picture. Colors are not rounded to 8 bit in between, so a sharp step
 * (posterize) may fall one level elsewhere.
 */
object GpuFuse {
    /** One effect: a shader source that reads `content.eval(p)` once, and what sets its uniforms. */
    class Part(val src: String, val set: RuntimeShader.() -> Unit)

    /** [part] cut to the layer ([clip]) and put onto it with [blend] at [opacity]. */
    class Step(val part: Part, val clip: Boolean, val blend: ModBlend, val opacity: Float)

    /** Effects in one shader at most (longer runs make several). */
    const val MOST = 6

    private val BLENDS = setOf(ModBlend.REPLACE, ModBlend.OVER, ModBlend.MULTIPLY, ModBlend.SCREEN)
    /** Those that are not generated ([GenK]) and draw nothing but their layer in other colors. */
    private val COLORS = setOf(
        EffectType.ADJUST, EffectType.HUE_CYCLE, EffectType.STROBE, EffectType.INVERT_FLASH, EffectType.POSTERIZE, EffectType.GRADIENT_MAP, EffectType.THRESHOLD, EffectType.CURVES,
    )

    /** [t] draws nothing but its layer in other colors. */
    fun colors(t: EffectType) = t in COLORS

    /** [m] may be part of a run (whether it really can is seen when it is asked for its [Part]). */
    fun may(m: Effect): Boolean = m.blend in BLENDS && !com.subspace.stickerlab.data.SharedFx.used(m) && !com.subspace.stickerlab.data.ExtraSpecs.used(m) && m.spec.direction == null &&
        // (a strobe in a color draws that over the picture)
        (m.type != EffectType.STROBE || (m.p("random") == 0f && android.graphics.Color.alpha(m.c("color")) == 0)) &&
        // (these two look at one color channel, or at all three together, in a pass of their own)
        (m.type != EffectType.THRESHOLD || m.i("by") == 0) && (m.type != EffectType.POSTERIZE || m.i("by") == 0) &&
        (m.type in COLORS || (if (m.type == EffectType.NODE_FX) NodeGpu.pixelOnly(m) else GenFx.kernel(m.type).let { it is GenK.Recolor || it is GenK.Mask }))

    /** Stands in for the layer while an effect gives its [Part]: one that looks at the picture cannot be in a run. */
    object Unread : Layer {
        private fun no(): kotlin.Nothing = throw IllegalStateException("reads the picture")
        override fun draw(c: Canvas, x: Float, y: Float, paint: Paint?) = no()
        override fun draw(c: Canvas, m: Matrix, paint: Paint?) = no()
        override fun draw(c: Canvas, src: Rect, dst: Rect, paint: Paint?) = no()
        override fun drawPart(c: Canvas, part: Rect?, m: Matrix, paint: Paint?) = no()
    }

    private const val MATRIX = """
uniform shader content;
uniform float4 mr;
uniform float4 mg;
uniform float4 mb;
uniform float4 ma;
uniform float4 mo;
half4 main(float2 p) {
    float4 c = float4(content.eval(p));
    float4 s = c.a > 0.0 ? float4(c.rgb / c.a, c.a) : float4(0.0);
    float4 o = clamp(float4(dot(mr, s), dot(mg, s), dot(mb, s), dot(ma, s)) + mo, 0.0, 1.0);
    return half4(o.rgb * o.a, o.a);
}"""

    fun matrix(cm: ColorMatrix): Part {
        val m = cm.array.copyOf()
        return Part(MATRIX) {
            for ((k, name) in listOf("mr", "mg", "mb", "ma").withIndex()) setFloatUniform(name, m[k * 5], m[k * 5 + 1], m[k * 5 + 2], m[k * 5 + 3])
            setFloatUniform("mo", m[4] / 255f, m[9] / 255f, m[14] / 255f, m[19] / 255f)
        }
    }

    private const val LEVELS = """
uniform shader content;
uniform float levels;
half4 main(float2 p) {
    half4 c = content.eval(p);
    if (levels < 2.0 || c.a <= 0.0) return c;
    half3 s = c.rgb / c.a;
    s = floor(s * half(levels - 1.0) + 0.5) / half(levels - 1.0);
    return half4(clamp(s, 0.0, 1.0) * c.a, c.a);
}"""

    fun levels(n: Int) = Part(LEVELS) { setFloatUniform("levels", n.toFloat()) }

    // ---- the sources in one ------------------------------------------------------------------------

    /** A piece of a source: a declaration or a function, by the [name] it declares. */
    private class Piece(val name: String, val text: String, val uniform: Boolean)

    private val DECLARES = Regex("""^(?:uniform|const)\s+\w+\s+(\w+)""")
    private val FUNCTION = Regex("""^\w+\s+(\w+)\s*\(""")
    private val WORD = Regex("""(?<![.\w])[A-Za-z_]\w*""")

    /** [src] in its global pieces. */
    private fun pieces(src: String): List<Piece> {
        val s = src.replace(Regex("//[^\n]*"), "")
        val out = ArrayList<Piece>()
        var from = 0; var depth = 0
        for (i in s.indices) {
            when (s[i]) { '{' -> depth++; '}' -> depth-- }
            if (depth != 0 || (s[i] != ';' && s[i] != '}')) continue
            val text = s.substring(from, i + 1).trim(); from = i + 1
            if (text == ";") continue
            val name = (DECLARES.find(text) ?: FUNCTION.find(text))?.groupValues?.get(1) ?: throw IllegalArgumentException("not understood: ${text.take(40)}")
            out += Piece(name, text, text.startsWith("uniform"))
        }
        return out
    }

    private const val READ = "content.eval(p)"

    /** [src] with [k] behind the names of its globals, its main taking the color it reads; null = it reads more than that. */
    private fun numbered(src: String, k: Int): String? {
        val all = pieces(src)
        val by = all.groupBy { it.name }
        val main = by["main"]?.singleOrNull() ?: return null
        if (src.split("content.eval(").size != 2 || READ !in main.text) return null
        // only what the main uses (all share one long library), but every uniform: they are set
        val used = HashSet<String>()
        fun use(p: Piece) { for (w in WORD.findAll(p.text)) if (w.value != p.name && w.value in by && used.add(w.value)) by.getValue(w.value).forEach(::use) }
        use(main)
        return all.filter { it.name != "content" && (it.uniform || it === main || it.name in used) }.joinToString("\n") { p ->
            val t = if (p === main) p.text.replaceFirst("float2 p)", "float2 p, half4 read_)").replace(READ, "read_") else p.text
            WORD.replace(t) { if (it.value in by) "${it.value}_$k" else it.value }
        }
    }

    // (Node effects bring a new source with every edit of their graph)
    private val numbered = object : LinkedHashMap<Pair<String, Int>, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<String, Int>, String>?) = size > 256
    }

    /** The one shader of [steps]; null = one of them reads more than its own pixel. */
    fun source(steps: List<Step>): String? {
        val sb = StringBuilder("uniform shader content ;\n")
        for ((k, st) in steps.withIndex()) {
            val t = synchronized(numbered) { numbered.getOrPut(st.part.src to k) { runCatching { numbered(st.part.src, k) }.getOrNull() ?: "" } }
            if (t.isEmpty()) return null
            sb.append(t).append("\nuniform float op_").append(k).append(";\n")
        }
        sb.append("half4 main(float2 p) {\n    half4 c = content.eval(p); half4 r;\n")
        for ((k, st) in steps.withIndex()) {
            sb.append("    r = main_").append(k).append("(p, c);\n")
            if (st.clip) sb.append("    r *= c.a;\n")
            when (st.blend) {
                ModBlend.REPLACE -> sb.append("    c = mix(c, r, half(op_$k));\n")
                ModBlend.MULTIPLY -> sb.append("    r *= half(op_$k); c = r * (1.0 - c.a) + c * (1.0 - r.a) + r * c;\n")
                ModBlend.SCREEN -> sb.append("    r *= half(op_$k); c = r + c - r * c;\n")
                else -> sb.append("    r *= half(op_$k); c = r + c * (1.0 - r.a);\n")
            }
        }
        return sb.append("    return c;\n}\n").toString()
    }

    /** A shader of several: a uniform set while [part] is k is the one of effect k. */
    class Fused(src: String) : RuntimeShader(src) {
        /** -1: the names as they are. */
        var part = -1
        private fun of(name: String) = if (part < 0) name else "${name}_$part"
        override fun setFloatUniform(name: String, a: Float) = super.setFloatUniform(of(name), a)
        override fun setFloatUniform(name: String, a: Float, b: Float) = super.setFloatUniform(of(name), a, b)
        override fun setFloatUniform(name: String, a: Float, b: Float, c: Float) = super.setFloatUniform(of(name), a, b, c)
        override fun setFloatUniform(name: String, a: Float, b: Float, c: Float, d: Float) = super.setFloatUniform(of(name), a, b, c, d)
        override fun setFloatUniform(name: String, v: FloatArray) = super.setFloatUniform(of(name), v)
        override fun setInputShader(name: String, s: Shader) = super.setInputShader(of(name), s)
    }

    /** Sources that do not compile here. Guarded by itself. */
    private val failed = HashSet<String>()

    /** How many shaders of several were drawn, and how many were refused, since the app started (for tests). */
    @Volatile var drawn = 0
        private set
    val refused: Int get() = synchronized(failed) { failed.size }

    /** [steps] as one shader over the layer (`content`); null = not in one here. */
    fun shader(steps: List<Step>): RuntimeShader? {
        val src = source(steps) ?: return null
        if (synchronized(failed) { src in failed }) return null
        return try {
            (ShaderPool.get(src, ::Fused) as Fused).apply {
                for ((k, st) in steps.withIndex()) { part = k; st.part.set(this); setFloatUniform("op", Math.round(st.opacity.coerceIn(0f, 1f) * 255) / 255f) }
                part = -1
                drawn++
            }
        } catch (e: RuntimeException) {
            synchronized(failed) { failed += src }
            android.util.Log.w("GpuFuse", "color effects do not go into one shader here", e)
            null
        }
    }
}
