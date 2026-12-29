package com.subspace.stickerlab.anim

/**
 * A field stage of a Node effect as one AGSL shader (docs/node-effects.md §3.4). Only the
 * structure is in the source: per-frame values are read from `U[]`, so a source is the same for
 * every value and is compiled once ([ShaderPool]).
 *
 * The stage's layer images come in one input, `atlas`: the layer itself when there is one, else
 * the images side by side ([cells]); cell k is at `cellK.xy`, `cellK.zw` big. Pictures of other
 * elements are their own inputs `picJ` ([pictures]), `picSzJ` big.
 */
class NodeShader(val src: String, val cells: IntArray, val pictures: IntArray, val uniforms: IntArray) {
    val vec4s: Int get() = maxOf(1, (uniforms.size + 3) / 4)
}

object NodeAgsl {
    /** The helpers (same meaning as [NodeMath]). */
    private const val LIB = """
float sdiv(float a, float b) { return b == 0.0 ? 0.0 : a / b; }
float spow(float a, float b) {
    if (a > 0.0) return pow(a, b);
    if (a == 0.0) return b > 0.0 ? 0.0 : (b == 0.0 ? 1.0 : 0.0);
    if (b != floor(b)) return 0.0;
    float r = pow(-a, b);
    return floor(b * 0.5) * 2.0 != b ? -r : r;
}
float slog(float a) { return a > 0.0 ? log(a) : 0.0; }
float ssqrt(float a) { return a > 0.0 ? sqrt(a) : 0.0; }
float strunc(float a) { return a < 0.0 ? -floor(-a) : floor(a); }
float fmodf(float a, float b) { return b == 0.0 ? 0.0 : a - b * floor(a / b); }
float fmodt(float a, float b) { return b == 0.0 ? 0.0 : a - b * strunc(a / b); }
float satan2(float y, float x) { return (x == 0.0 && y == 0.0) ? 0.0 : atan(y, x); }
float hsh(float a, float b, float s) {
    float3 p3 = fract(float3(a, b, s) * float3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}
float vnoise(float x, float y, float s) {
    float x0 = floor(x); float y0 = floor(y);
    float fx = x - x0; float fy = y - y0;
    float ux = fx * fx * (3.0 - 2.0 * fx); float uy = fy * fy * (3.0 - 2.0 * fy);
    float a = hsh(x0, y0, s); float b = hsh(x0 + 1.0, y0, s);
    float c = hsh(x0, y0 + 1.0, s); float e = hsh(x0 + 1.0, y0 + 1.0, s);
    return a + (b - a) * ux + (c - a) * uy + (a - b - c + e) * ux * uy;
}
float4 nvor(float x, float y, float rnd, float s) {
    float ix = floor(x); float iy = floor(y);
    float r = clamp(rnd, 0.0, 1.0);
    float f1 = 9.0; float f2 = 9.0; float id1 = 0.0; float id2 = 0.0;
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            float ax = ix + float(i); float ay = iy + float(j);
            float px = ax + 0.5 + (hsh(ax, ay, s) - 0.5) * r;
            float py = ay + 0.5 + (hsh(ax, ay, s + 1.0) - 0.5) * r;
            float d = length(float2(x - px, y - py));
            if (d < f1) { f2 = f1; id2 = id1; f1 = d; id1 = hsh(ax, ay, s + 2.0); }
            else if (d < f2) { f2 = d; id2 = hsh(ax, ay, s + 2.0); }
        }
    }
    return float4(f1, f2, id1, id2);
}
float4 nvorp(float x, float y, float rnd, float s) {
    float ix = floor(x); float iy = floor(y);
    float r = clamp(rnd, 0.0, 1.0);
    float f1 = 9.0; float bx = 0.0; float by = 0.0; float id1 = 0.0;
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            float ax = ix + float(i); float ay = iy + float(j);
            float px = ax + 0.5 + (hsh(ax, ay, s) - 0.5) * r;
            float py = ay + 0.5 + (hsh(ax, ay, s + 1.0) - 0.5) * r;
            float d = length(float2(x - px, y - py));
            if (d < f1) { f1 = d; bx = px; by = py; id1 = hsh(ax, ay, s + 2.0); }
        }
    }
    return float4(bx, by, id1, f1);
}
float4 nrgb2hsv(float r, float g, float b) {
    float mx = max(r, max(g, b)); float mn = min(r, min(g, b)); float d = mx - mn;
    float h = 0.0;
    if (d >= 1e-5) {
        if (mx == r) h = ((g - b) / d) / 6.0;
        else if (mx == g) h = ((b - r) / d + 2.0) / 6.0;
        else h = ((r - g) / d + 4.0) / 6.0;
    }
    if (h < 0.0) h += 1.0;
    return float4(h, mx <= 0.0 ? 0.0 : d / mx, mx, 0.0);
}
float4 nhsv2rgb(float h, float s, float v) {
    float3 k = clamp(abs(fract(h + float3(1.0, 2.0 / 3.0, 1.0 / 3.0)) * 6.0 - 3.0) - 1.0, 0.0, 1.0);
    return float4(clamp(v, 0.0, 1.0) * mix(float3(1.0), k, clamp(s, 0.0, 1.0)), 0.0);
}
float4 unp(half4 c) { float4 f = float4(c); return f.a > 0.0 ? float4(clamp(f.rgb / f.a, 0.0, 1.0), f.a) : float4(0.0); }
float2 wrapq(float2 q, float2 sz, float ext) {
    if (ext > 2.5) { float2 m = q - 2.0 * sz * floor(q / (2.0 * sz)); return sz - abs(m - sz); }
    if (ext > 1.5) return q - sz * floor(q / sz);
    return q;
}
"""

    private val XYZW = charArrayOf('x', 'y', 'z', 'w')

    fun lit(v: Float): String {
        if (v.isNaN() || v.isInfinite()) return "0.0"
        if (v == kotlin.math.floor(v) && kotlin.math.abs(v) < 1e7f) return "${v.toLong()}.0"
        return java.lang.Float.toString(v).replace('E', 'e')
    }

    /** [split]: only the first layer image comes in `atlas`, the others as textures of their own, `imgK` ([GpuFast.textures]); [own]: which do, by their number. */
    fun build(plan: NodePlan, code: StageCode, split: Boolean = false, own: Set<Int> = emptySet()): NodeShader = make(plan, code, split, own, false)

    /** For a field that reads nothing but its own pixel ([NodeGpu.pixelCode]): from `content`, read once, so it can go into one shader with others ([GpuFuse]). */
    fun pixel(plan: NodePlan, code: StageCode): NodeShader = make(plan, code, false, emptySet(), true)

    private fun make(plan: NodePlan, code: StageCode, split: Boolean, own: Set<Int>, pixel: Boolean): NodeShader {
        val ir = plan.ir
        val uniIdx = HashMap<Int, Int>()
        code.uniforms.filter { ir.ops[it] != Op.CONST }.forEachIndexed { i, id -> uniIdx[id] = i }
        val cells = if (pixel) IntArray(0) else code.images.filter { ir.images[it].layerLike }.toIntArray()
        val pics = code.images.filter { !ir.images[it].layerLike }.toIntArray()
        val sb = StringBuilder(4096)
        val nvec = maxOf(1, (uniIdx.size + 3) / 4)
        sb.append(if (pixel) "uniform shader content;\nuniform float4 U[" else "uniform shader atlas;\nuniform float2 wh;\nuniform float edge;\nuniform float4 U[").append(nvec).append("];\n")
        for (k in cells.indices) sb.append("uniform float4 cell").append(k).append(";\n")
        for (k in cells.indices) if ((split && k > 0) || k in own) sb.append("uniform shader img").append(k).append(";\n")
        for (j in pics.indices) sb.append("uniform shader pic").append(j).append(";\nuniform float2 picSz").append(j).append(";\n")
        sb.append(LIB)
        // a reader per image: extension, closest, clamped into its cell (no bleeding between cells)
        for (k in cells.indices) {
            sb.append("float4 smp").append(cells[k]).append("(float2 q, float ext, float near) {\n")
                .append("    float2 sz = cell").append(k).append(".zw;\n")
                .append("    if (ext < 0.5 && edge < 0.5 && (q.x < 0.0 || q.y < 0.0 || q.x >= sz.x || q.y >= sz.y)) return float4(0.0);\n")
                .append("    q = wrapq(q, sz, ext);\n    if (near > 0.5) q = floor(q) + 0.5;\n")
                .append("    q = clamp(q, float2(0.5), sz - 0.5);\n")
                .append(if ((split && k > 0) || k in own) "    return unp(img$k.eval(q));\n}\n" else "    return unp(atlas.eval(q + cell$k.xy));\n}\n")
        }
        for (j in pics.indices) {
            sb.append("float4 smp").append(pics[j]).append("(float2 q, float ext, float near) {\n")
                .append("    float2 sz = picSz").append(j).append(";\n")
                .append("    if (sz.x < 0.5) return float4(0.0);\n")
                .append("    if (ext < 0.5 && (q.x < 0.0 || q.y < 0.0 || q.x >= sz.x || q.y >= sz.y)) return float4(0.0);\n")
                .append("    q = wrapq(q, sz, ext);\n    if (near > 0.5) q = floor(q) + 0.5;\n")
                .append("    q = clamp(q, float2(0.5), sz - 0.5);\n")
                .append("    return unp(pic").append(j).append(".eval(q));\n}\n")
        }
        fun name(id: Int): String = when {
            ir.ops[id] == Op.CONST -> lit(ir.k[id])
            !ir.vary[id] -> uniIdx[id]!!.let { "U[${it / 4}].${XYZW[it % 4]}" }
            ir.ops[id] == Op.X -> "p.x"
            ir.ops[id] == Op.Y -> "p.y"
            ir.ops[id] == Op.PROJ -> "t${ir.args[id][0]}.${XYZW[ir.aux[id]]}"
            else -> "v$id"
        }
        if (pixel) sb.append("half4 main(float2 p) {\n    float4 own = unp(content.eval(p));\n")
        else sb.append("half4 main(float2 p) {\n    if (p.x >= wh.x || p.y >= wh.y) return half4(0.0);\n")
        for (id in code.list) {
            val o = ir.ops[id]
            val a = ir.args[id].map { name(it) }
            fun f(e: String) { sb.append("    float v").append(id).append(" = ").append(e).append(";\n") }
            fun t(e: String) { sb.append("    float4 t").append(id).append(" = ").append(e).append(";\n") }
            when (o) {
                Op.X, Op.Y, Op.PROJ, Op.CONST, Op.IN -> {}
                Op.ADD -> f("${a[0]} + ${a[1]}")
                Op.SUB -> f("${a[0]} - ${a[1]}")
                Op.MUL -> f("${a[0]} * ${a[1]}")
                Op.DIV -> f("sdiv(${a[0]}, ${a[1]})")
                Op.MIN -> f("min(${a[0]}, ${a[1]})")
                Op.MAX -> f("max(${a[0]}, ${a[1]})")
                Op.POW -> f("spow(${a[0]}, ${a[1]})")
                Op.ATAN2 -> f("satan2(${a[0]}, ${a[1]})")
                Op.MOD -> f("fmodf(${a[0]}, ${a[1]})")
                Op.FMOD -> f("fmodt(${a[0]}, ${a[1]})")
                Op.LT -> f("${a[0]} < ${a[1]} ? 1.0 : 0.0")
                Op.GT -> f("${a[0]} > ${a[1]} ? 1.0 : 0.0")
                Op.NEG -> f("-(${a[0]})")
                Op.ABS -> f("abs(${a[0]})")
                Op.FLOOR -> f("floor(${a[0]})")
                Op.CEIL -> f("ceil(${a[0]})")
                Op.FRACT -> f("fract(${a[0]})")
                Op.SQRT -> f("ssqrt(${a[0]})")
                Op.EXP -> f("exp(${a[0]})")
                Op.LOG -> f("slog(${a[0]})")
                Op.SIN -> f("sin(${a[0]})")
                Op.COS -> f("cos(${a[0]})")
                Op.TAN -> f("tan(${a[0]})")
                Op.ASIN -> f("asin(clamp(${a[0]}, -1.0, 1.0))")
                Op.ACOS -> f("acos(clamp(${a[0]}, -1.0, 1.0))")
                Op.ATAN -> f("atan(${a[0]})")
                Op.SIGN -> f("sign(${a[0]})")
                Op.TRUNC -> f("strunc(${a[0]})")
                Op.SEL -> f("${a[0]} > 0.5 ? ${a[1]} : ${a[2]}")
                Op.HASH -> f("hsh(${a[0]}, ${a[1]}, ${a[2]})")
                Op.VNOISE -> f("vnoise(${a[0]}, ${a[1]}, ${a[2]})")
                Op.VORPOS -> t("nvorp(${a[0]}, ${a[1]}, ${a[2]}, ${a[3]})")
                Op.VORONOI -> t("nvor(${a[0]}, ${a[1]}, ${a[2]}, ${a[3]})")
                Op.RGB2HSV -> t("nrgb2hsv(${a[0]}, ${a[1]}, ${a[2]})")
                Op.HSV2RGB -> t("nhsv2rgb(${a[0]}, ${a[1]}, ${a[2]})")
                Op.SAMPLE -> if (pixel) t("own") else {
                    val m = ir.aux2[id]
                    t("smp${ir.aux[id]}(float2(${a[0]}, ${a[1]}), ${lit((m shr 1).toFloat())}, ${lit((m and 1).toFloat())})")
                }
            }
        }
        val v = code.v
        sb.append("    float al = clamp(").append(name(v.w)).append(", 0.0, 1.0);\n")
            .append("    float3 rgb = clamp(float3(").append(name(v.x)).append(", ").append(name(v.y)).append(", ").append(name(v.z)).append("), 0.0, 1.0);\n")
            .append("    return half4(half3(rgb * al), half(al));\n}\n")
        val uniforms = IntArray(uniIdx.size).also { arr -> uniIdx.forEach { (id, i) -> arr[i] = id } }
        return NodeShader(sb.toString(), cells, pics, uniforms)
    }
}
