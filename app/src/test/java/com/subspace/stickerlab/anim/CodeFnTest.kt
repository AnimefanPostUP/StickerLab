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

/** Code function nodes: sockets from the parameters, chains combined into one shader stage. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class CodeFnTest {
    private val twice = ShaderDef("a", "Twice", "// @in x 0 10 1 \"X\"\nfloat twice(float x) { return x * 2.0; }")
    private val shade = ShaderDef(
        "b", "Shade",
        """
        float gain(float v) { return v * 0.5; }
        // @in k 0 1 0.5 "K"
        vec4 shade(vec4 color, float k, vec2 uv) { return vec4(color.rgb * gain(k) + uv.x * 0.0, color.a); }
        """.trimIndent(),
    )

    private fun compile(g: NodeGraph, params: Map<String, Float> = emptyMap()): Pair<NodePlan, VisualMod> {
        val m = VisualMod.create(ModType.NODE_FX).copy(graph = g, params = params)
        return NodeCompiler.compile(g) { node, k -> NodePlans.prop(m, node, k) } to m
    }

    @Test fun socketsComeFromTheParameters() {
        val d = NodeLib.of(GNode("s", CodeFn.TYPE, shader = shade))!!
        assertEquals(ST.COLOR, d.input("color")!!.type)
        assertEquals(Implicit.ELEMENT_COLOR, d.input("color")!!.implicit)
        assertEquals(ST.FLOAT, d.input("k")!!.type)
        assertEquals(0.5f, d.input("k")!!.def[0], 0f)
        assertNull("uv is the pixel's place, not a socket", d.input("uv"))
        assertEquals(ST.COLOR, d.output("out")!!.type)
        assertNotNull(NodeLib.def(CodeFn.TYPE))
    }

    @Test fun aloneItIsANodeAndCompiles() {
        for (sd in listOf(CodeFn.STARTER, twice, shade)) {
            val tr = CodeFn.standalone(sd)!!
            assertNull(tr.error, tr.error)
            RuntimeShader(tr.agsl)
        }
    }

    @Test fun hlslFunction() {
        val sd = ShaderDef("h", "Lift", "float4 lift(float4 color, float k) { return lerp(color, float4(1, 1, 1, 1), saturate(k)); }", hlsl = true)
        val s = CodeFn.sig(sd)
        assertNull(s.error, s.error)
        assertEquals("lift", s.fn)
        val tr = CodeFn.standalone(sd)!!
        assertNull(tr.error, tr.error)
        RuntimeShader(tr.agsl)
    }

    @Test fun chainedNodesAreOneShader() {
        val g = NodeGraph(
            nodes = listOf(
                GNode("v", "value"), GNode("a", CodeFn.TYPE, shader = twice), GNode("b", CodeFn.TYPE, shader = shade),
                GNode("o", NodeLib.OUTPUT, 600f, 0f),
            ),
            links = listOf(GLink("v", "value", "a", "x"), GLink("a", "out", "b", "k"), GLink("b", "out", "o", "color")),
        )
        val (p, m) = compile(g, mapOf("v.value" to 0.4f))
        assertTrue(p.errors.toString(), p.errors.isEmpty())
        val st = p.stages.filterIsInstance<NodeStage.Shader>().single()
        assertTrue(st.def.glsl.contains("c0_") && st.def.glsl.contains("c1_"))
        val tr = ShaderNode.translated(st.def)
        assertNull(tr.error, tr.error)
        RuntimeShader(tr.agsl)
        // the element's color (per pixel) went in through a picture; the number through uniforms
        assertTrue(st.srcs[0] >= 0)
        assertTrue(st.unis.any { it.name == "cu1_x" })
    }

    @Test fun unwiredFirstNodeUsesItsOwnValue() {
        val g = NodeGraph(
            nodes = listOf(GNode("a", CodeFn.TYPE, shader = twice), GNode("o", NodeLib.OUTPUT, 400f, 0f)),
            links = listOf(GLink("a", "out", "o", "color")),
        )
        val (p, _) = compile(g, mapOf("a.x" to 3f))
        val st = p.stages.filterIsInstance<NodeStage.Shader>().single()
        val ins = FloatArray(p.ir.inputs.size) { i -> (p.ir.inputs[i] as? InSrc.Param)?.let { if (it.key == "a.x") 3f else it.def } ?: 0f }
        val vals = FloatArray(p.ir.size)
        p.uniformPass(ins, vals, arrayOfNulls(p.ir.size))
        assertEquals(3f, vals[st.unis.first { it.name == "cu0_x" }.idx[0]], 0f)
    }

    @Test fun badCodeIsReported() {
        assertNotNull(CodeFn.sig(ShaderDef("x", "x", "void f() {}")).error)
        assertNotNull(CodeFn.sig(ShaderDef("x", "x", "float f(out float a) { a = 1.0; return a; }")).error)
        assertNotNull(CodeFn.sig(ShaderDef("x", "x", "float f(sampler2D t) { return 1.0; }")).error)
    }
}
