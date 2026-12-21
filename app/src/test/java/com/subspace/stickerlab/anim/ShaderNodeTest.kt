package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.ShaderDef
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Shader node: its sockets come from the shader, its plan has a shader stage with the uniforms as values. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ShaderNodeTest {
    companion object {
        val VERTEX = """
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
        """
    }

    private fun plan(def: ShaderDef?, extra: List<GNode> = emptyList(), links: List<GLink> = emptyList(), params: Map<String, Float> = emptyMap()): Pair<NodePlan, VisualMod> {
        val g = NodeGraph(
            nodes = listOf(GNode("s", ShaderNode.TYPE, shader = def), GNode("o", NodeLib.OUTPUT, 400f, 0f)) + extra,
            links = listOf(GLink("s", "image", "o", "color")) + links,
        )
        val m = VisualMod.create(ModType.NODE_FX).copy(graph = g, params = params)
        return NodeCompiler.compile(g) { node, k -> NodePlans.prop(m, node, k) } to m
    }

    private fun values(p: NodePlan, m: VisualMod): FloatArray {
        val ins = FloatArray(p.ir.inputs.size) { i ->
            when (val s = p.ir.inputs[i]) {
                is InSrc.Param -> m.params[s.key] ?: s.def
                is InSrc.ColorCh -> { val c = m.colors[s.key] ?: s.def; when (s.ch) { 0 -> ((c shr 16) and 0xFF) / 255f; 1 -> ((c shr 8) and 0xFF) / 255f; 2 -> (c and 0xFF) / 255f; else -> (c ushr 24) / 255f } }
                is InSrc.Builtin -> if (s.b == NodeBuiltin.TIME) 0.25f else 0f
                else -> 0f
            }
        }
        val vals = FloatArray(p.ir.size)
        p.uniformPass(ins, vals, arrayOfNulls(p.ir.size))
        return vals
    }

    @Test fun starterTranslatesAndCompiles() {
        val tr = ShaderNode.translated(ShaderNode.STARTER)
        assertNull(tr.error)
        RuntimeShader(tr.agsl)
        val d = NodeLib.of(GNode("s", ShaderNode.TYPE, shader = ShaderNode.STARTER))!!
        for (k in listOf("ch0", "ch1", "ch2", "ch3", "uWave", "uShift", "uTint", ShaderNode.LOOP, ShaderNode.START)) assertNotNull(k, d.input(k))
        assertNotNull(d.prop(ShaderNode.TMODE))
        assertNotNull(d.output("image"))
        // the add menu's definition is there too
        assertNotNull(NodeLib.def(ShaderNode.TYPE))
    }

    @Test fun planHasAShaderStageWithItsValues() {
        val (p, m) = plan(ShaderNode.STARTER, params = mapOf("s.uWave" to 7f))
        assertTrue(p.errors.toString(), p.errors.isEmpty())
        val st = p.stages.filterIsInstance<NodeStage.Shader>().single()
        assertEquals(-1, st.srcs[1]); assertEquals(-1, st.srcs[2]); assertEquals(-1, st.srcs[3])
        assertTrue(st.srcs[0] >= 0)
        val vals = values(p, m)
        fun one(name: String) = vals[st.unis.first { it.name == name }.idx[0]]
        assertEquals(7f, one("uWave"), 0f)
        assertEquals(0.02f, one("uShift"), 1e-6f)
        // cross-fade: shader time = start + t * loop (t = 0.25, loop 6 s)
        assertEquals(1.5f, one("sh_t0"), 1e-5f)
        assertEquals(-4.5f, one("sh_t1"), 1e-5f)
        val tint = st.unis.first { it.name == "uTint" }
        assertEquals(1f, vals[tint.idx[0]], 1e-6f)
    }

    @Test fun linkedChannelIsBound() {
        val (p, _) = plan(
            ShaderNode.STARTER, listOf(GNode("n", "noise")),
            listOf(GLink("n", "color", "s", "ch1")),
        )
        val st = p.stages.filterIsInstance<NodeStage.Shader>().single()
        assertTrue(st.srcs[1] >= 0)
    }

    @Test fun badShaderIsReported() {
        val (p, _) = plan(ShaderDef("x", "Bad", "float f(float x) { return x; }"))
        assertNotNull(p.errors["s"])
        assertTrue(p.stages.none { it is NodeStage.Shader })
    }

    @Test fun hlslNodeHasItsSockets() {
        val def = ShaderDef("h", "Wave mesh", VERTEX, hlsl = true)
        val d = NodeLib.of(GNode("s", ShaderNode.TYPE, shader = def))!!
        assertNotNull(d.input("uAmp"))
        val (p, _) = plan(def)
        assertTrue(p.errors.toString(), p.errors.isEmpty())
        assertEquals(1, p.stages.count { it is NodeStage.Shader })
    }
}
