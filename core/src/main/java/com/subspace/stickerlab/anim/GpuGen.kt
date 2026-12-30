package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader

/**
 * What the generated effects' shaders share ([GpuWarps], [GpuRecolors], [GpuPasses]): the
 * common uniforms ([Gx]'s settings), AGSL versions of [Gx]'s helpers, and a port = a body plus
 * the per-frame settings it needs.
 */
object GpuGen {
    /** Uniforms every generated shader has (set by [common]); A, B, C: free for the body. */
    const val UNIFORMS = """
uniform shader content;
uniform float2 ctr;
uniform float rad;
uniform float u;
uniform float t;
uniform float sp;
uniform float amt;
uniform float seed;
uniform float4 bnd;
uniform float2 frameOrg;
uniform float4 A;
uniform float4 B;
uniform float4 C;
"""

    /**
     * [Gx]'s helpers in AGSL (same names where they are not AGSL words). Colors are straight
     * float3/float4 0..1. Hashes are float hashes: the same kind of pattern as the CPU's, not the same one.
     */
    const val LIB = GpuPorts.NOISE + """
const float T = 6.2831855;
const float PI = 3.1415927;
float ghash(float a, float b, float c) { return hsh(a, b, c + seed); }
float gnoise(float x, float y, float s) { return vnoise(x, y, seed + s); }
float gfbm(float x, float y, float s) {
    float sum = 0.0; float amp = 0.5; float f = 1.0;
    for (int i = 0; i < 4; i++) { sum += amp * vnoise(x * f, y * f, seed + s + float(i) * 13.0); amp *= 0.5; f *= 2.0; }
    return sum / 0.9375;
}
float frontAngle(float a) {
    float v = a - T * floor((a + PI) / T);
    return abs(v) > PI / 2.0 ? sign(v) * (PI - abs(v)) : v;
}
float2 turn(float dx, float dy, float th) {
    float ca = cos(th); float sa = sin(th);
    return ctr + float2(dx * ca - dy * sa, dx * sa + dy * ca);
}
float turnsOf(float y, float x) { float a = atan(y, x) / T; return a < 0.0 ? a + 1.0 : a; }
// nearest jittered point in cells of size px: (nearest, second − nearest, id 0..1)
float3 vor(float x, float y, float size, float s) {
    float gx = x / size; float gy = y / size;
    float ix = floor(gx); float iy = floor(gy);
    float f1 = 9.0; float f2 = 9.0; float id = 0.0;
    for (int j = -1; j <= 1; j++) for (int k = -1; k <= 1; k++) {
        float ax = ix + float(k); float ay = iy + float(j);
        float px = ax + 0.15 + 0.7 * ghash(ax, ay, s); float py = ay + 0.15 + 0.7 * ghash(ax, ay, s + 1.0);
        float d = length(float2(gx - px, gy - py));
        if (d < f1) { f2 = f1; f1 = d; id = ghash(ax, ay, s + 2.0); } else if (d < f2) { f2 = d; }
    }
    return float3(f1, f2 - f1, id);
}
float lum(float3 c) { return dot(c, float3(0.299, 0.587, 0.114)); }
float3 sat(float3 c, float k) { float l = lum(c); return clamp(l + (c - l) * k, 0.0, 1.0); }
float3 hueRot(float3 c, float deg) {
    float a = radians(deg); float ca = cos(a); float sa = sin(a);
    return clamp(float3(
        c.r * (0.213 + ca * 0.787 - sa * 0.213) + c.g * (0.715 - ca * 0.715 - sa * 0.715) + c.b * (0.072 - ca * 0.072 + sa * 0.928),
        c.r * (0.213 - ca * 0.213 + sa * 0.143) + c.g * (0.715 + ca * 0.285 + sa * 0.140) + c.b * (0.072 - ca * 0.072 - sa * 0.283),
        c.r * (0.213 - ca * 0.213 - sa * 0.787) + c.g * (0.715 - ca * 0.715 + sa * 0.715) + c.b * (0.072 + ca * 0.928 + sa * 0.072)), 0.0, 1.0);
}
float3 rgb2hsv(float3 c) {
    float mx = max(c.r, max(c.g, c.b)); float mn = min(c.r, min(c.g, c.b)); float d = mx - mn;
    float hh = 0.0;
    if (d >= 1e-5) {
        if (mx == c.r) hh = ((c.g - c.b) / d) / 6.0;
        else if (mx == c.g) hh = ((c.b - c.r) / d + 2.0) / 6.0;
        else hh = ((c.r - c.g) / d + 4.0) / 6.0;
    }
    if (hh < 0.0) hh += 1.0;
    return float3(hh, mx <= 0.0 ? 0.0 : d / mx, mx);
}
float3 hsv2rgb(float hh, float s, float v) {
    float3 k = clamp(abs(fract(hh + float3(1.0, 2.0 / 3.0, 1.0 / 3.0)) * 6.0 - 3.0) - 1.0, 0.0, 1.0);
    return clamp(v, 0.0, 1.0) * mix(float3(1.0), k, clamp(s, 0.0, 1.0));
}
float hueDist(float a, float b) { float d = mod(abs(a - b), 1.0); return min(d, 1.0 - d); }
"""

    /**
     * A port: an AGSL body, the per-frame settings it needs (read from [Gx] as the CPU version
     * reads them) and [decl]: extra global declarations (uniform arrays, helper functions).
     */
    class Port(val body: String, val decl: String = "", val set: RuntimeShader.(Gx) -> Unit = {})

    fun RuntimeShader.f4(name: String, a: Float = 0f, b: Float = 0f, c: Float = 0f, d: Float = 0f) =
        setFloatUniform(name, a, b, c, d)

    fun b(v: Boolean) = if (v) 1f else 0f

    /** An ARGB color int as a straight float4 0..1 (r, g, b, a). */
    fun RuntimeShader.color4(name: String, c: Int) =
        setFloatUniform(name, ((c shr 16) and 0xFF) / 255f, ((c shr 8) and 0xFF) / 255f, (c and 0xFF) / 255f, (c ushr 24) / 255f)

    /** Sets the common uniforms from [g] (A, B, C to 0), then the port's own. */
    fun RuntimeShader.common(g: Gx, port: Port) {
        setFloatUniform("ctr", g.cx, g.cy)
        setFloatUniform("rad", g.rad)
        setFloatUniform("u", g.u)
        setFloatUniform("t", g.t)
        setFloatUniform("sp", g.sp.toFloat())
        setFloatUniform("amt", g.amt)
        setFloatUniform("seed", GpuPorts.seedF(g.seed))
        setFloatUniform("bnd", g.bounds.left, g.bounds.top, g.bounds.right, g.bounds.bottom)
        f4("A"); f4("B"); f4("C")
        setFloatUniform("frameOrg", g.orgX.toFloat(), g.orgY.toFloat())
        port.set(this, g)
    }

    /**
     * Every ported shader by name, compiled once at start in debug builds; those that do not
     * compile here are logged (tag GpuPorts). Each registry adds its sources here.
     */
    fun selfCheck() {
        val all = GpuWarps.sources() + GpuRecolors.sources() + GpuPasses.sources() + GpuBgStyles.sources() + GpuPixelOps.sources() + GpuExtraKernels.sources() + SimShaders.sources()
        val bad = all.filter { (name, src) ->
            try { RuntimeShader(src); false }
            catch (e: RuntimeException) { android.util.Log.w("GpuPorts", "$name does not compile: ${e.message}"); true }
        }.keys
        android.util.Log.i("GpuPorts", "self check: ${all.size - bad.size} of ${all.size} shaders compile" + if (bad.isEmpty()) "" else ", not: $bad")
        runCatching { GpuDistance.selfTest() }.onFailure { android.util.Log.w("GpuPorts", "distance self test failed", it) }
    }
}
