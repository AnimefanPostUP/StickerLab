package com.subspace.stickerlab.data

import com.subspace.stickerlab.art.ArtDoc
import com.subspace.stickerlab.art.ArtElements
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Projects from before Sticker was called Image, inputs globals, and drawings Textures: they open, and are stored under the same names. */
@RunWith(RobolectricTestRunner::class)
class RenamedKindsTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test fun oldProjectsOpen() {
        val old = """{"version":2,"elements":[{"id":"a","kind":"STICKER","image":"sticker.png"},{"id":"b","kind":"SHAPE"},
            {"id":"c","kind":"SHAPE","art":{"w":64,"h":64}},{"id":"f","kind":"FX_BUNDLE","bundle":{"only":"STICKERS"}}],
            "inputs":[{"id":"i","path":"e/a/t/x"}]}"""
        val d = Migration.upgrade(json.decodeFromString(AnimDoc.serializer(), old))
        assertEquals(listOf(ElementKind.IMAGE, ElementKind.SHAPE, ElementKind.TEXTURE, ElementKind.FX_BUNDLE), listOf("a", "b", "c", "f").map { d.element(it)!!.kind })
        assertEquals(BundleFilter.IMAGES, d.element("f")!!.bundle.only)
        assertEquals("e/a/t/x", d.globals.single().path)
        // nothing left to do: the same document (it runs on every frame)
        assertSame(d, Migration.upgrade(d))
        val text = json.encodeToString(AnimDoc.serializer(), d)
        assertTrue("\"kind\":\"STICKER\"" in text && "\"STICKERS\"" in text && "\"inputs\":[{" in text)
        assertEquals(d, json.decodeFromString(AnimDoc.serializer(), text))
    }

    /** The names in code changed (Rig, VisualMod, ModType, the stacks and grabs): what is stored did not. */
    @Test fun bonesEffectsAndNodesKeepTheirStoredNames() {
        val old = """{"version":2,"elements":[{"id":"a","kind":"SHAPE",
            "rig":{"joints":[{"id":"1","x":0.0,"y":0.0},{"id":"2","x":0.5,"y":0.0}],"bones":[{"id":"b","a":"1","b":"2"}]},
            "mods":[{"id":"m","type":"GRAB_PASS","text":"Grab 1"},{"id":"n","type":"NODE_FX","graph":{"nodes":[
            {"id":"1","type":"effects","mods":[{"id":"x","type":"GLOW"}]},{"id":"2","type":"motion_stack"},{"id":"3","type":"grab_store"},
            {"id":"4","type":"grab_read"},{"id":"5","type":"reroute"}]}}]}]}"""
        val d = json.decodeFromString(AnimDoc.serializer(), old); val e = d.element("a")!!
        assertEquals(listOf("b"), e.boneSystem.bones.map { it.id }); assertEquals(2, e.boneSystem.joints.size)
        assertEquals(listOf(EffectType.GRAB_PASS, EffectType.NODE_FX), e.mods.map { it.type })
        val nodes = e.mods[1].graph!!.nodes
        assertEquals(EffectType.GLOW, nodes[0].mods.single().type)
        assertEquals(
            listOf("Effects", "Motions", "Grab write", "Grab read", "Wire joint"),
            nodes.map { com.subspace.stickerlab.anim.NodeLib.def(it.type)!!.label },
        )
        val text = json.encodeToString(AnimDoc.serializer(), d)
        assertTrue("\"rig\":{\"joints\"" in text && "boneSystem" !in text)
        assertEquals(d, json.decodeFromString(AnimDoc.serializer(), text))
    }

    @Test fun shapeToTextureAndBack() {
        val shape = Element(id = "s", kind = ElementKind.SHAPE, shape = mapOf("shape" to 3f))
        val t = ArtElements.withDrawing(shape)
        assertEquals(ElementKind.TEXTURE, t.kind); assertNotNull(t.art)
        val back = ArtElements.plain(t)
        assertEquals(ElementKind.SHAPE, back.kind); assertNull(back.art)
        assertEquals(ElementKind.TEXTURE, ArtElements.put(shape, ArtDoc()).kind)
    }
}
