package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.data.ParamKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Shadertoy → AGSL translation: typical shaders translate and the result compiles. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ShadertoyTranslatorTest {
    private fun ok(name: String, glsl: String, exposed: List<String> = emptyList()): ShaderTranslation {
        val tr = ShadertoyTranslator.translate(glsl, exposed)
        assertNull("$name: ${tr.error}", tr.error)
        try { RuntimeShader(tr.agsl) } catch (e: RuntimeException) { throw AssertionError("$name does not compile: ${e.message}\n${tr.agsl}") }
        return tr
    }

    @Test fun defaultShader() {
        ok("default", """
            void mainImage( out vec4 fragColor, in vec2 fragCoord )
            {
                vec2 uv = fragCoord/iResolution.xy;
                vec3 col = 0.5 + 0.5*cos(iTime+uv.xyx+vec3(0,2,4));
                fragColor = vec4(col,1.0);
            }""")
    }

    @Test fun definesGlobalsAndWhile() {
        val tr = ok("defines", """
            #define PI 3.14159265
            #define SPEED 1.5
            #define rot(a) mat2(cos(a),-sin(a),sin(a),cos(a))
            #ifdef GL_ES
            precision mediump float;
            #endif
            const float K = 2.0;
            vec2 R;
            float t = 0.0;
            vec3 base = vec3(0.2, 0.4, 0.6);
            vec2 center = vec2(0.5);
            float hash(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }
            void mainImage( out vec4 fragColor, in vec2 fragCoord )
            {
                R = iResolution.xy; t = iTime * SPEED;
                vec2 uv = (fragCoord - 0.5 * R) / R.y;
                uv *= rot(t * 0.2);
                float acc = 0.0; int i = 0;
                while (i < 8) { acc += hash(uv + float(i)); i++; }
                int k = 7 % 3;
                float r = round(acc) + tanh(uv.x) + trunc(uv.y) + float(k);
                fragColor = vec4(base * (0.5 + 0.5 * sin(r + PI)), 1.0);
            }""")
        assertTrue(tr.candidates.any { it.name == "SPEED" })
    }

    @Test fun exposedConstantsBecomeSettings() {
        val tr = ok("exposed", """
            #define SPEED 1.5
            const float SCALE = 4.0;
            void mainImage( out vec4 fragColor, in vec2 fragCoord ) {
                vec2 uv = fragCoord / iResolution.xy;
                fragColor = vec4(vec3(sin(uv.x * SCALE + iTime * SPEED)), 1.0);
            }""", listOf("SPEED"))
        assertEquals(listOf("SPEED"), tr.params.map { it.key })
        assertEquals(1.5f, tr.params[0].def, 0f)
        assertTrue(tr.candidates.none { it.name == "SPEED" })
    }

    @Test fun annotatedUniforms() {
        val tr = ok("uniforms", """
            uniform float uSpeed; // @range 0 5 1 "Speed of it"
            uniform int uCount; // @range 1 8 3
            uniform bool uFlip; // @toggle on "Flip"
            uniform vec2 uCenter; // @range 0 1 0.25 0.75
            uniform vec3 uTint; // @color FF8040 "Tint"
            uniform int uMode; // @choice "Soft|Hard|Wild" 1 "Mode"
            uniform float uPlain;
            void mainImage( out vec4 fragColor, in vec2 fragCoord ) {
                vec2 uv = fragCoord / iResolution.xy - uCenter;
                float s = 0.0;
                for (int i = 0; i < 8; i++) { if (i >= uCount) break; s += sin(float(i) * uv.x * uSpeed + iTime); }
                if (uFlip) s = -s;
                s += float(uMode) + uPlain;
                fragColor = vec4(uTint * s, 1.0);
            }""")
        assertEquals(listOf("uSpeed", "uCount", "uFlip", "uCenter_x", "uCenter_y", "uMode", "uPlain"), tr.params.map { it.key })
        assertEquals("Speed of it", tr.params[0].label)
        assertEquals(5f, tr.params[0].max, 0f)
        assertEquals(ParamKind.BOOL, tr.params[2].kind)
        assertEquals(1f, tr.params[2].def, 0f)
        assertEquals(0.75f, tr.params[4].def, 0f)
        assertEquals(listOf("Soft", "Hard", "Wild"), tr.params[5].options)
        assertEquals(1, tr.colors.size)
        assertEquals(0xFFFF8040.toInt(), tr.colors[0].def)
    }

    @Test fun inputPictureAndNoise() {
        val tr = ok("input", """
            void mainImage( out vec4 fragColor, in vec2 fragCoord ) {
                vec2 uv = fragCoord / iResolution.xy;
                vec4 a = texture(iChannel0, uv + 0.01 * sin(iTime));
                vec4 b = texelFetch(iChannel0, ivec2(fragCoord), 0);
                vec4 n = texture(iChannel1, uv * 2.0);
                fragColor = mix(a, b, n.r);
            }""")
        assertTrue(tr.usesInput)
        assertTrue(tr.warnings.any { it.contains("noise") })
    }

    @Test fun arraysAndStructs() {
        ok("arrays", """
            struct Ray { vec3 o; vec3 d; };
            const vec3 COLS[3] = vec3[3](vec3(1,0,0), vec3(0,1,0), vec3(0,0,1));
            float w[3] = float[](0.2, 0.5, 0.3);
            void mainImage( out vec4 fragColor, in vec2 fragCoord ) {
                Ray r; r.o = vec3(0.0); r.d = normalize(vec3(fragCoord / iResolution.xy, 1.0));
                float k[2] = float[2](1.0, 2.0);
                vec3 c = vec3(0.0);
                for (int i = 0; i < 3; i++) c += COLS[i] * w[i] * k[i % 2] * r.d.x;
                fragColor = vec4(c, 1.0);
            }""")
    }


    @Test fun classicShaders() {
        ok("raymarch", """
            #define MAX_STEPS 64
            #define MAX_DIST 50.
            #define SURF_DIST .001
            mat2 Rot(float a) { float s=sin(a), c=cos(a); return mat2(c, -s, s, c); }
            float sdSphere(vec3 p, float r) { return length(p) - r; }
            float GetDist(vec3 p) {
                float d = sdSphere(p - vec3(0, 1, 6), 1.);
                float pd = p.y;
                return min(d, pd);
            }
            float RayMarch(vec3 ro, vec3 rd) {
                float dO = 0.;
                for(int i = 0; i < MAX_STEPS; i++) {
                    vec3 p = ro + rd * dO;
                    float dS = GetDist(p);
                    dO += dS;
                    if(dO > MAX_DIST || dS < SURF_DIST) break;
                }
                return dO;
            }
            vec3 GetNormal(vec3 p) {
                float d = GetDist(p);
                vec2 e = vec2(.01, 0);
                vec3 n = d - vec3(GetDist(p - e.xyy), GetDist(p - e.yxy), GetDist(p - e.yyx));
                return normalize(n);
            }
            void mainImage( out vec4 fragColor, in vec2 fragCoord ) {
                vec2 uv = (fragCoord - .5 * iResolution.xy) / iResolution.y;
                vec3 ro = vec3(0, 1, 0);
                vec3 rd = normalize(vec3(uv.x, uv.y, 1));
                float d = RayMarch(ro, rd);
                vec3 p = ro + rd * d;
                vec3 n = GetNormal(p);
                float dif = dot(n, normalize(vec3(1, 2, 3))) * .5 + .5;
                vec3 col = vec3(dif);
                col = pow(col, vec3(.4545));
                fragColor = vec4(col, 1.0);
            }""")
        ok("plasma-mouse", """
            vec3 palette(float t) { vec3 a = vec3(0.5), b = vec3(0.5), c = vec3(1.0), d = vec3(0.263,0.416,0.557); return a + b*cos(6.28318*(c*t+d)); }
            void mainImage( out vec4 fragColor, in vec2 fragCoord ) {
                vec2 uv = (fragCoord * 2.0 - iResolution.xy) / iResolution.y;
                vec2 uv0 = uv;
                vec3 finalColor = vec3(0.0);
                for (float i = 0.0; i < 4.0; i++) {
                    uv = fract(uv * 1.5) - 0.5;
                    float d = length(uv) * exp(-length(uv0));
                    vec3 col = palette(length(uv0) + i*.4 + iTime*.4);
                    d = sin(d*8. + iTime)/8.;
                    d = abs(d);
                    d = pow(0.01 / d, 1.2);
                    finalColor += col * d;
                }
                if (iMouse.z > 0.0) finalColor *= 0.5;
                fragColor = vec4(finalColor, 1.0);
            }""")
        ok("blur-input", """
            const int N = 6;
            void mainImage( out vec4 fragColor, in vec2 fragCoord ) {
                vec2 uv = fragCoord / iResolution.xy;
                vec4 sum = vec4(0.0);
                for (int i = -N; i <= N; i++) {
                    float w = exp(-float(i*i) / 18.0);
                    sum += texture(iChannel0, uv + vec2(float(i) / iResolution.x * 3.0, 0.0)) * w;
                }
                fragColor = sum / sum.a;
            }""")
        // bit operations do not exist in AGSL: translated, warned about, and the phone's error shown to the user
        val bits = ShadertoyTranslator.translate("float hash(uint x) { x ^= x >> 16u; return float(x); }\nvoid mainImage( out vec4 c, in vec2 p ) { c = vec4(hash(1u)); }")
        assertNull(bits.error)
        assertTrue(bits.warnings.any { it.contains("Bit") })
        assertNotNull(ShaderImport.check(bits.agsl))
    }

    @Test fun unsupportedGetsAMessage() {
        val tr = ShadertoyTranslator.translate("void foo() {}")
        assertNotNull(tr.error)
        val tr2 = ShadertoyTranslator.translate("#include \"x\"\nvoid mainImage(out vec4 c, in vec2 p){c=vec4(1);}")
        assertNotNull(tr2.error)
    }
}

/** The shader effect as data: its settings come from the shader, and it survives a save. */
class ShaderEffectDataTest {
    @Test fun specComesFromTheShader() {
        val def = com.subspace.stickerlab.data.ShaderDef(
            "sh_1", "Waves",
            "uniform float uAmp; // @range 0 2 1 \"Amplitude\"\nuniform vec3 uTint; // @color 00FF00\nvoid mainImage(out vec4 o, in vec2 p){ o = vec4(uTint * uAmp * fract(p.x * 0.01 + iTime), 1.0); }",
        )
        val m = com.subspace.stickerlab.data.VisualMod.create(com.subspace.stickerlab.data.ModType.SHADER_FX).copy(shader = def)
        assertEquals("Waves", m.spec.label)
        assertEquals(1f, m.p("uAmp"), 0f)
        assertEquals(0xFF00FF00.toInt(), m.c("uTint"))
        assertTrue(m.spec.params.any { it.key == ShaderImport.LOOP })
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val back = json.decodeFromString(com.subspace.stickerlab.data.VisualMod.serializer(), json.encodeToString(com.subspace.stickerlab.data.VisualMod.serializer(), m))
        assertEquals(def, back.shader)
    }
}
