package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** HLSL pixel and vertex shaders → AGSL (docs/shader-import.md): typical shaders translate and the result compiles. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class HlslTranslatorTest {
    private fun ok(name: String, hlsl: String, node: Boolean = false): ShaderTranslation {
        val tr = ShadertoyTranslator.translate(hlsl, node = node, hlsl = true)
        assertNull("$name: ${tr.error}", tr.error)
        try { RuntimeShader(tr.agsl) } catch (e: RuntimeException) { throw AssertionError("$name does not compile: ${e.message}\n${tr.agsl}") }
        return tr
    }

    private val pixel = """
        cbuffer Params : register(b0) {
            float uSpeed;   // @range 0 5 1 "Speed"
            float3 uTint;   // @color FF8040 "Tint"
        };
        Texture2D tex : register(t0);
        SamplerState samp : register(s0);
        struct PSInput { float4 pos : SV_Position; float2 uv : TEXCOORD0; };
        float3 palette(float t) { return 0.5 + 0.5 * cos(6.28318 * (t + float3(0.0, 0.33, 0.67))); }
        float4 main(PSInput i) : SV_Target {
            float2 uv = i.uv;
            float4 c = tex.Sample(samp, uv + 0.01 * sin(uv.yx * 20.0 + iTime * uSpeed));
            float3 rgb = lerp(c.rgb, palette(frac(uv.x + iTime)), 0.3) * uTint;
            float k = fmod(uv.x * 10, 2);
            return float4(saturate(rgb) * (0.5 + 0.5 * k), c.a);
        }
    """

    @Test fun pixelShader() {
        val tr = ok("pixel", pixel)
        assertTrue(tr.usesInput)
        assertEquals(listOf("uSpeed"), tr.params.map { it.key })
        assertEquals(listOf("uTint"), tr.colors.map { it.key })
        ok("pixel as node", pixel, node = true)
    }

    @Test fun bareFunctionAndGlobals() {
        val tr = ok("bare", """
            float uZoom;   // @range 1 4 2 "Zoom"
            static const float PI = 3.14159f;
            float time;
            float2 resolution;
            float4 PS(float4 pos : SV_POSITION, float2 uv : TEXCOORD0) : SV_TARGET {
                float2 p = (pos.xy / resolution - 0.5) * uZoom;
                float a = atan2(p.y, p.x) + time;
                clip(0.9 - length(p));
                [unroll] for (int k = 0; k < 3; k++) { a += sin(a * 2.0); }
                float2x2 m = float2x2(cos(a), -sin(a), sin(a), cos(a));
                p = mul(p, m);
                return float4(frac(p * 4.0), 0.5, 1.0);
            }
        """)
        assertEquals(listOf("uZoom"), tr.params.map { it.key })
    }

    @Test fun vertexAndPixelShader() {
        val tr = ok("vertex", """
            cbuffer C { float uAmp; // @range 0 0.3 0.1 "Amp"
            };
            Texture2D tex;
            SamplerState samp;
            struct VSIn { float4 pos : POSITION; float2 uv : TEXCOORD0; };
            struct VSOut { float4 pos : SV_Position; float2 uv : TEXCOORD0; };
            VSOut VS(VSIn v) {
                VSOut o;
                float2 p = v.pos.xy;
                p.y += sin(p.x * 6.0 + iTime * 6.2831) * uAmp;
                o.pos = float4(p, 0.0, 1.0);
                o.uv = v.uv;
                return o;
            }
            float4 PS(VSOut i) : SV_Target { return tex.Sample(samp, i.uv); }
        """)
        assertEquals(listOf("uAmp"), tr.params.map { it.key })
        ok("vertex as node", ShaderNodeTest.VERTEX, node = true)
    }

    @Test fun vertexShaderAlone() {
        ok("vertex only", """
            float4 VS(float4 pos : POSITION) : SV_Position { return float4(pos.xy * 0.8 + float2(0.1, 0.0), 0.0, 1.0); }
        """)
    }

    @Test fun detectsHlsl() {
        assertTrue(HlslTranslator.looksLikeHlsl(pixel))
        assertFalse(HlslTranslator.looksLikeHlsl("void mainImage(out vec4 c, in vec2 f) { c = vec4(1.0); }"))
    }

    @Test fun unsupportedSaysSo() {
        val tr = ShadertoyTranslator.translate("TextureCube t; float4 main() : SV_Target { return 0; }", hlsl = true)
        assertNotNull(tr.error)
    }
}
