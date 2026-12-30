package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RuntimeShader
import android.graphics.Shader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.common
import com.subspace.stickerlab.data.ColorSpec
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.Effect
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/*
 * The depth effects (ext/DepthFx.kt): each works on the picture and on a depth picture of the same
 * size, gray 0 = near, 0.5 = the camera's zero depth, 1 = far (and wherever nothing is). For the camera
 * the depth picture is the scene's, every element filled with its depth ([EffectContext.depth], drawn by
 * FrameRenderer); on an element, which has one depth only, it is as if the element were round
 * ([DepthPicture.dome]). An effect is one [DepthDef]: its settings, one plan of per-frame values that
 * both versions read, the CPU kernel (the reference) and the AGSL body.
 */

/** The per-frame values of a depth effect: what the shader has as A, B, C and c1, c2, c3. */
internal class DepthPlan {
    val a = FloatArray(4); val b = FloatArray(4); val c = FloatArray(4)
    var c1 = 0; var c2 = 0; var c3 = 0
    private fun set(o: FloatArray, v: FloatArray) { for (i in v.indices) o[i] = v[i] }
    fun a(vararg v: Float) = set(a, v)
    fun b(vararg v: Float) = set(b, v)
    fun c(vararg v: Float) = set(c, v)
}

internal class DepthDef(
    val type: EffectType, val label: String, val description: String, val params: List<ParamSpec>, val colors: List<ColorSpec>,
    val clip: Boolean, val anchor: String?,
    /** Fills the per-frame values; false = the effect does nothing now. */
    val plan: Gx.(DepthPlan) -> Boolean,
    /** One pixel on the CPU: [Dz.r].. hold it and take the result. */
    val cpu: Dz.() -> Unit,
    /** The same in AGSL: `p` = the pixel's middle, `s` = its premultiplied color, `d` = its depth; returns the premultiplied float4. */
    val agsl: String,
)

/** What a depth kernel sees on the CPU: colors premultiplied 0..1, places in pixels from the layer's corner (pixel middles at .5). */
internal class Dz(val g: Gx, val pl: DepthPlan, private val src: IntArray, private val z: FloatArray) {
    val w = g.w; val h = g.h
    val a = pl.a; val b = pl.b; val c = pl.c
    val c1 = rgb(pl.c1); val c2 = rgb(pl.c2); val c3 = rgb(pl.c3)
    private fun rgb(v: Int) = floatArrayOf(((v shr 16) and 255) / 255f, ((v shr 8) and 255) / 255f, (v and 255) / 255f)

    /** The pixel's middle, its depth, its color (and the result). */
    var x = 0f; var y = 0f; var d = 0f
    var r = 0f; var gr = 0f; var bl = 0f; var al = 0f
    /** What [smp] found. */
    var sr = 0f; var sg = 0f; var sb = 0f; var sa = 0f

    fun zz(px: Float, py: Float): Float = z[floor(py).toInt().coerceIn(0, h - 1) * w + floor(px).toInt().coerceIn(0, w - 1)]

    private fun tap(ix: Int, iy: Int, k: Float) {
        val v = src[iy * w + ix]
        val aa = (v ushr 24) * k / 255f
        if (aa <= 0f) return
        sr += ((v shr 16) and 255) / 255f * aa; sg += ((v shr 8) and 255) / 255f * aa; sb += (v and 255) / 255f * aa; sa += aa
    }

    /** The picture at a place between pixels, its edge repeated outside. */
    fun smp(px: Float, py: Float) {
        val fx = (px - 0.5f).coerceIn(0f, w - 1f); val fy = (py - 0.5f).coerceIn(0f, h - 1f)
        val ix = fx.toInt(); val iy = fy.toInt(); val tx = fx - ix; val ty = fy - iy
        val jx = min(w - 1, ix + 1); val jy = min(h - 1, iy + 1)
        sr = 0f; sg = 0f; sb = 0f; sa = 0f
        tap(ix, iy, (1 - tx) * (1 - ty)); tap(jx, iy, tx * (1 - ty)); tap(ix, jy, (1 - tx) * ty); tap(jx, jy, tx * ty)
    }

    /** The pixel becomes what [smp] finds there. */
    fun take(px: Float, py: Float) { smp(px, py); r = sr; gr = sg; bl = sb; al = sa }

    fun cl(v: Float) = if (v < 0f) 0f else if (v > 1f) 1f else v
    fun sm(e0: Float, e1: Float, v: Float): Float { val k = cl((v - e0) / (e1 - e0)); return k * k * (3f - 2f * k) }
    fun fr(v: Float) = v - floor(v)
    fun lerp(p: Float, q: Float, k: Float) = p + (q - p) * k

    private val mx = FloatArray(3)
    /** From the first color ([k] 0) to the second (1). */
    fun mixed(k: Float): FloatArray { for (i in 0..2) mx[i] = c1[i] + (c2[i] - c1[i]) * k; return mx }

    /** Brightness of the pixel's straight color. */
    fun lum(): Float = if (al <= 0f) 0f else (0.299f * r + 0.587f * gr + 0.114f * bl) / al

    /** The pixel's color toward (cr, cg, cb), its alpha kept. */
    fun tint(cr: Float, cg: Float, cb: Float, k: Float) { val q = cl(k); r += (cr * al - r) * q; gr += (cg * al - gr) * q; bl += (cb * al - bl) * q }
    fun tint(co: FloatArray, k: Float) = tint(co[0], co[1], co[2], k)
    /** Covered by [k] of an opaque color, also where nothing is. */
    fun cover(co: FloatArray, k: Float) { val q = cl(k); r += (co[0] - r) * q; gr += (co[1] - gr) * q; bl += (co[2] - bl) * q; al += (1f - al) * q }
    /** Light of a color laid over (screen). */
    fun light(cr: Float, cg: Float, cb: Float, k: Float) { val q = cl(k); r += cr * q * (1f - r); gr += cg * q * (1f - gr); bl += cb * q * (1f - bl); al += q * (1f - al) }
    fun light(co: FloatArray, k: Float) = light(co[0], co[1], co[2], k)
    fun mul(k: Float) { r = min(al, r * k); gr = min(al, gr * k); bl = min(al, bl * k) }
    fun fade(k: Float) { r *= k; gr *= k; bl *= k; al *= k }

    private val hue = FloatArray(3)
    /** The full color of hue [q] (turns). */
    fun hue(q: Float): FloatArray {
        for (i in 0..2) hue[i] = cl(abs(fr(q + (if (i == 0) 1f else if (i == 1) 2f / 3f else 1f / 3f)) * 6f - 3f) - 1f)
        return hue
    }

    /** The highest step in depth between here and the points [e] pixels beside it. */
    fun step(px: Float, py: Float, e: Float): Float {
        val m = zz(px, py)
        return max(max(abs(zz(px + e, py) - m), abs(zz(px - e, py) - m)), max(abs(zz(px, py + e) - m), abs(zz(px, py - e) - m)))
    }

    fun run(dst: IntArray, k: Dz.() -> Unit) {
        for (yy in 0 until h) for (xx in 0 until w) {
            val i = yy * w + xx
            val v = src[i]
            x = xx + 0.5f; y = yy + 0.5f; d = z[i]
            al = (v ushr 24) / 255f; r = ((v shr 16) and 255) / 255f * al; gr = ((v shr 8) and 255) / 255f * al; bl = (v and 255) / 255f * al
            k()
            val o = cl(al)
            dst[i] = if (o < 0.5f / 255f) 0 else ((o * 255f + 0.5f).toInt() shl 24) or (ch(r / o) shl 16) or (ch(gr / o) shl 8) or ch(bl / o)
        }
    }

    private fun ch(v: Float) = (v * 255f + 0.5f).toInt().coerceIn(0, 255)
}

object DepthPicture {
    /** Gray [v] (0 near .. 1 far) as a color. */
    fun gray(v: Float): Int = (v * 255f + 0.5f).toInt().coerceIn(0, 255).let { Color.rgb(it, it, it) }

    /** The scene's picture for [ctx] (an element's: only if [of] asks for it); null = the element as if round. */
    private fun scene(ctx: EffectContext, of: Int): Layer? =
        ctx.depth?.invoke() ?: if (of == ImgSrc.Depth.ROUND) null else ctx.sceneDepth?.invoke(of == ImgSrc.Depth.BELOW)

    /** The scene's depth is being drawn for an element's effect: effects in it that read it get the round one, or it would never end. */
    val drawing: ThreadLocal<Boolean> = ThreadLocal.withInitial { false }

    /** A Node effect among [mods] reads the depth of more than its own element ([ImgSrc.Depth]). */
    fun readsScene(mods: List<Effect>): Boolean = mods.any { m ->
        m.on && m.type == EffectType.NODE_FX && m.graph?.nodes?.any { it.type == NodeLib.DEPTH && !it.muted && NodePlans.prop(m, it.id, "of") != ImgSrc.Depth.ROUND } == true
    }

    /** The depth picture for an effect in [ctx], into [c]. */
    fun draw(ctx: EffectContext, c: Canvas, of: Int = ImgSrc.Depth.ROUND) {
        val scene = scene(ctx, of)
        if (scene != null) scene.draw(c, 0f, 0f, null) else dome(ctx, c)
    }

    /** The layer as if it were round: nearest at its middle, everything around it far. */
    private fun dome(ctx: EffectContext, c: Canvas) {
        c.drawColor(Color.WHITE)
        val b = ctx.bounds
        val rx = max(1f, b.width() / 2f) * 1.05f; val ry = max(1f, b.height() / 2f) * 1.05f
        val n = 9
        val stops = FloatArray(n) { it / (n - 1f) }
        val colors = IntArray(n) { i -> gray(0.62f - 0.5f * sqrt(max(0f, 1f - stops[i] * stops[i]))) }
        val p = Paint()
        p.shader = RadialGradient(0f, 0f, 1f, colors, stops, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply { setScale(rx, ry); postTranslate(b.centerX(), b.centerY()) })
        }
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        val s = c.saveLayer(null, null)
        ctx.layer.draw(c, 0f, 0f, null)
        c.drawRect(0f, 0f, ctx.w.toFloat(), ctx.h.toFloat(), p)
        c.restoreToCount(s)
    }

    /** The depth picture as pixels, for an effect run on the CPU (inside a GPU frame too). */
    fun pixels(fx: Effects, ctx: EffectContext, of: Int = ImgSrc.Depth.ROUND): IntArray {
        val w = ctx.w; val h = ctx.h
        // the layer first: reading makes it independent of the scene's nodes, which reading the depth empties
        val own = fx.readPixels(ctx.layer)
        val scene = scene(ctx, of)
        val bmp = if (scene is NodeLayer) GpuFx.render(w, h) { scene.draw(it, 0f, 0f, null) } ?: throw IllegalStateException("GPU: could not read the depth back")
        else Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
            if (scene != null) scene.draw(Canvas(b), 0f, 0f, null)
            else dome(ctx.withLayer(BitmapLayer(Bitmap.createBitmap(own, w, h, Bitmap.Config.ARGB_8888))), Canvas(b))
        }
        return IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }
    }

    /** The depth picture as numbers. */
    fun read(fx: Effects, ctx: EffectContext): FloatArray = pixels(fx, ctx).let { px -> FloatArray(px.size) { (px[it] and 255) / 255f } }
}

object DepthFx {
    internal val DEFS: List<DepthDef> by lazy { DepthReg().apply { depthFocus(); depthLight(); depthLooks(); depthMoves() }.out }
    private val byType: Map<EffectType, DepthDef> by lazy { DEFS.associateBy { it.type } }

    /** The effects that read the depth picture. */
    val TYPES: Set<EffectType> = EffectType.entries.filterTo(HashSet()) { it.name.startsWith("DEPTH_") && it.ordinal > EffectType.PRISM_STREAKS.ordinal }

    /** [mods] read the scene's depth (Node effects: a Depth node, or an effect of an Effects node). */
    fun wanted(mods: List<Effect>): Boolean = mods.any { m -> m.on && (m.type in TYPES || m.graph?.nodes?.any { n -> !n.muted && (n.type == NodeLib.DEPTH || wanted(n.mods)) } == true) }

    /** The same for an element's effects too, which read it when their Depth node asks for the scene's. */
    fun readsAny(mods: List<Effect>): Boolean = wanted(mods) || DepthPicture.readsScene(mods)

    private const val LIB = """
uniform float4 c1;
uniform float4 c2;
uniform float4 c3;
float zz(float2 q) { return float(content.eval(clamp(floor(q), float2(0.0), wh - 1.0) + float2(wh.x + 0.5, 0.5)).r); }
float4 S(float2 q) { return float4(content.eval(clamp(q, float2(0.5), wh - 0.5))); }
float lumOf(float4 s) { return s.a <= 0.0 ? 0.0 : lum(s.rgb) / s.a; }
float4 tint(float4 s, float3 c, float k) { return float4(mix(s.rgb, c * s.a, clamp(k, 0.0, 1.0)), s.a); }
float4 cover(float4 s, float3 c, float k) { return mix(s, float4(c, 1.0), clamp(k, 0.0, 1.0)); }
float4 light(float4 s, float3 c, float k) { float q = clamp(k, 0.0, 1.0); return s + float4(c, 1.0) * q * (1.0 - s); }
float4 mulc(float4 s, float k) { return float4(min(float3(s.a), s.rgb * k), s.a); }
float defoc(float z, float focus, float side) { return side < 0.5 ? abs(z - focus) : (side < 1.5 ? z - focus : focus - z); }
float3 hue(float q) { return clamp(abs(fract(q + float3(1.0, 2.0 / 3.0, 1.0 / 3.0)) * 6.0 - 3.0) - 1.0, 0.0, 1.0); }
float stepz(float2 q, float e) {
    float m = zz(q);
    return max(max(abs(zz(q + float2(e, 0.0)) - m), abs(zz(q - float2(e, 0.0)) - m)), max(abs(zz(q + float2(0.0, e)) - m), abs(zz(q - float2(0.0, e)) - m)));
}
"""

    private fun source(def: DepthDef) = EdgeClamp.wide(GpuGen.UNIFORMS) + "uniform float2 wh;\n" + GpuGen.LIB + GpuPasses.PLIB.substringBefore("float a8(") + LIB +
        "float4 fx(float2 p, float4 s, float d) {\n${def.agsl}\n}\n" +
        "half4 main(float2 p) {\n    if (p.x >= wh.x) return half4(0.0);\n    float2 q = floor(p) + 0.5;\n    return half4(clamp(fx(q, S(q), zz(q)), 0.0, 1.0));\n}\n"

    private val cache = HashMap<EffectType, String>()

    fun sources(): Map<String, String> = DEFS.associate { "pass ${it.type}" to source(it) }

    /** The shader of [type] with its values of this frame; null = it does nothing now, or does not compile here. */
    fun shader(type: EffectType, g: Gx): RuntimeShader? {
        val def = byType[type] ?: return null
        val pl = DepthPlan()
        if (!def.plan(g, pl)) return null
        val src = synchronized(cache) { cache.getOrPut(type) { source(def) } }
        return GpuPorts.make("pass ${type.name.lowercase()}", src) {
            common(g, PLAIN)
            setFloatUniform("wh", g.w.toFloat(), g.h.toFloat())
            setFloatUniform("A", pl.a[0], pl.a[1], pl.a[2], pl.a[3])
            setFloatUniform("B", pl.b[0], pl.b[1], pl.b[2], pl.b[3])
            setFloatUniform("C", pl.c[0], pl.c[1], pl.c[2], pl.c[3])
            color4("c1", pl.c1); color4("c2", pl.c2); color4("c3", pl.c3)
        }
    }

    /** Effect [type] on the GPU: the layer and its depth picture side by side in one node, read by one shader; null = not one of these. */
    fun draw(fx: GpuEffects, type: EffectType, g: Gx, c: Canvas): Effects.Out? {
        val sh = shader(type, g) ?: return null
        val pack = fx.nodeSurface(g.w * 2, g.h)
        val pc = pack.canvas
        pc.save(); pc.clipRect(0, 0, g.w, g.h); g.ctx.layer.draw(pc, 0f, 0f, null); pc.restore()
        pc.save(); pc.translate(g.w.toFloat(), 0f); pc.clipRect(0, 0, g.w, g.h); DepthPicture.draw(g.ctx, pc); pc.restore()
        GpuDistance.pass(fx, pack.finish() as NodeLayer, sh).draw(c, 0f, 0f, null)
        return Effects.Out.DRAWN
    }

    private val PLAIN = Port("")

    internal fun kernel(def: DepthDef): GenK.Pass = GenK.Pass {
        val pl = DepthPlan()
        if (!def.plan(this, pl)) null else PassFn { src, dst -> Dz(this, pl, src, DepthPicture.read(fx, ctx)).run(dst, def.cpu) }
    }
}

/** Collects the depth effects, with the slider helpers of [GenReg]. */
internal class DepthReg {
    val out = ArrayList<DepthDef>()
    val s = GenReg()

    fun fx(
        type: EffectType, label: String, description: String, params: List<ParamSpec>, colors: List<ColorSpec> = emptyList(), clip: Boolean = true, anchor: String? = null,
        plan: Gx.(DepthPlan) -> Boolean, agsl: String, cpu: Dz.() -> Unit,
    ) { out += DepthDef(type, label, description, params, colors, clip, anchor, plan, cpu, agsl) }
}

/** The depth effects ([DepthFx]) as generated effects. */
internal fun GenReg.depthFx() {
    for (d in DepthFx.DEFS) fx(d.type, d.label, EffectGroup.CAMERA, d.description, d.params, DepthFx.kernel(d), d.colors, clip = d.clip, anchor = d.anchor)
}
