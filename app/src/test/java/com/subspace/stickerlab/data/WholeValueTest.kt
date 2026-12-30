package com.subspace.stickerlab.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Values held to whole numbers, and what sets a value. */
@RunWith(RobolectricTestRunner::class)
class WholeValueTest {
    private val turn = Props.transform("a", "rotation")
    private val doc = AnimDoc(elements = listOf(Element(id = "a", kind = ElementKind.IMAGE), Element(id = "b", kind = ElementKind.IMAGE)))

    @Test fun curvesRandomAndLinksAreRounded() {
        val d = Drivers.withMode(Props.setNumber(doc, turn, 10f), turn, ValueMode.RANDOM)
        val ts = List(24) { it / 24f }
        assertTrue(ts.any { Props.number(Drivers.apply(d, it), turn)!! % 1f != 0f })
        val w = d.copy(wholes = listOf(turn))
        assertTrue(ts.all { Props.number(Drivers.apply(w, it), turn)!! % 1f == 0f })
        val other = Props.transform("b", "rotation")
        val linked = Links.apply(Props.setNumber(doc, turn, 10.4f).copy(wholes = listOf(other), links = listOf(PropLink(kind = LinkKind.VALUE, source = turn, target = other))))
        assertEquals(10f, Props.number(linked, other)!!, 0f)
        assertEquals(1f, doc.copy(wholes = listOf(turn)).stepOf(turn)!!, 0f); assertEquals(null, doc.stepOf(turn))
    }

    @Test fun modesKeepTheirSettings() {
        var d = Drivers.withMode(doc, turn, ValueMode.CURVE)
        d = d.copy(drivers = d.drivers.map { it.copy(gain = 3f, repeats = 4, shape = CurveShape.LINEAR) }); val curve = d.drivers.single()
        d = Drivers.withMode(d, turn, ValueMode.RANDOM); assertEquals(ValueMode.RANDOM, Drivers.mode(d, turn)); assertEquals(CurveShape.SMOOTH, d.drivers.single().shape)
        // off sets nothing: the document as it is
        d = Drivers.withMode(d, turn, ValueMode.VALUE); assertTrue(!d.moves && Drivers.apply(d, 0.3f) === d)
        d = Drivers.withMode(d, turn, ValueMode.CURVE); assertEquals(curve, d.drivers.single().copy(other = null))
        val json = LabStore.json
        assertEquals(d.copy(wholes = listOf(turn)), json.decodeFromString(AnimDoc.serializer(), json.encodeToString(AnimDoc.serializer(), d.copy(wholes = listOf(turn)))))
    }

    @Test fun aParticleSettingIsRandomForEveryParticle() {
        val d = AnimDoc(elements = listOf(Element(id = "p", kind = ElementKind.PARTICLES))); val path = Props.particle("p", "opacity")
        val r = Drivers.withMode(d, path, ValueMode.RANDOM)
        assertTrue(r.drivers.isEmpty()); assertEquals(ValueMode.RANDOM, Drivers.mode(r, path))
        val c = Drivers.withMode(r, path, ValueMode.CURVE)
        assertEquals(ValueMode.CURVE, Drivers.mode(c, path)); assertEquals(null, ParticleSpecs.randomField(c.element("p")!!, "opacity"))
        assertEquals(ValueMode.RANDOM, Drivers.mode(Drivers.withMode(c, path, ValueMode.RANDOM), path))
    }
}
