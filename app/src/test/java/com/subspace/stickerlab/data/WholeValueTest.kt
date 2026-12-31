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
        val d = Drivers.switched(Props.setNumber(doc, turn, 10f), turn, random = true, on = true)
        val ts = List(24) { it / 24f }
        assertTrue(ts.any { Props.number(Drivers.apply(d, it), turn)!! % 1f != 0f })
        val w = d.copy(wholes = listOf(turn))
        assertTrue(ts.all { Props.number(Drivers.apply(w, it), turn)!! % 1f == 0f })
        val other = Props.transform("b", "rotation")
        val linked = Links.apply(Props.setNumber(doc, turn, 10.4f).copy(wholes = listOf(other), links = listOf(PropLink(kind = LinkKind.VALUE, source = turn, target = other))))
        assertEquals(10f, Props.number(linked, other)!!, 0f)
        assertEquals(1f, doc.copy(wholes = listOf(turn)).stepOf(turn)!!, 0f); assertEquals(null, doc.stepOf(turn))
    }

    @Test fun randomAndCurveKeepTheirSettingsAndWorkTogether() {
        var d = Drivers.switched(Props.setNumber(doc, turn, 10f), turn, random = false, on = true)
        d = d.copy(drivers = d.drivers.map { it.copy(gain = 3f, repeats = 4, shape = CurveShape.LINEAR) }); val curve = d.drivers.single()
        d = Drivers.switched(d, turn, random = true, on = true); val random = Drivers.random(d, turn)!!
        assertTrue(Drivers.randomOn(d, turn) && Drivers.curveOn(d, turn)); assertEquals(curve, Drivers.curve(d, turn))
        fun at(x: AnimDoc, t: Float) = Props.number(Drivers.apply(x, t), turn)!!
        val ts = List(20) { it / 20f }
        // both: the curve scales the random values, or they lie around it
        for (t in ts) assertEquals(random.random(t) * curve.curve(t) * 3f, at(d, t), 1e-3f)
        val input = d.copy(drivers = d.drivers.map { if (it.mode == DriveMode.MULTIPLY) it.copy(mode = DriveMode.INPUT) else it }); val s = Props.spec(d, turn)!!
        for (t in ts) assertEquals((s.min + curve.curve(t) * (s.max - s.min) + random.random(t) - (random.lo + random.hi) / 2).coerceIn(s.min, s.max), at(input, t), 1e-2f)
        d = Drivers.switched(d, turn, random = false, on = false); for (t in ts) assertEquals(random.random(t), at(d, t), 1e-4f)
        // off sets nothing: the document as it is; on again as it was
        d = Drivers.switched(d, turn, random = true, on = false); assertTrue(!d.moves && Drivers.apply(d, 0.3f) === d)
        d = Drivers.switched(d, turn, random = false, on = true); assertEquals(curve, Drivers.curve(d, turn))
        val json = LabStore.json
        val all = MenuParts.set(d.copy(wholes = listOf(turn)), turn, MenuParts.RANDOM, true)
        assertEquals(all, json.decodeFromString(AnimDoc.serializer(), json.encodeToString(AnimDoc.serializer(), all)))
        assertEquals(listOf(MenuParts.SLIDER) + MenuParts.RANDOM, MenuParts.of(all, turn)); assertTrue(MenuParts.set(all, turn, MenuParts.RANDOM, false).menuParts.isEmpty())
    }

    @Test fun lowHighAndDistribution() {
        val dr = ValueDriver(path = turn, mode = DriveMode.RANDOM, lo = 10f, hi = 20f, values = 32)
        val ts = List(64) { it / 64f }
        // high at half: never over 15; low up there too: nothing between them
        val half = dr.copy(high = listOf(CurvePoint(0f, 0.5f)))
        assertTrue(ts.all { half.random(it) in 10f..15f }); assertTrue(ts.any { dr.random(it) > 15f })
        assertTrue(ts.all { half.copy(low = half.high).random(it) == 15f })
        val low = dr.copy(dist = ParticleSpecs.DISTRIBUTIONS.first { it.first == "Mostly low" }.second)
        assertTrue(ts.map { low.random(it) }.average() < ts.map { dr.random(it) }.average() - 1)
    }

    @Test fun aParticleSettingIsRandomForEveryParticle() {
        val d = AnimDoc(elements = listOf(Element(id = "p", kind = ElementKind.PARTICLES))); val path = Props.particle("p", "opacity")
        val r = Drivers.switched(d, path, random = true, on = true)
        assertTrue(r.drivers.isEmpty() && Drivers.randomOn(r, path))
        fun range(x: AnimDoc) = x.element("p")!!.let { el -> ParticleSpecs.randomField(el, "opacity")!!.range(el) }
        // with a curve too: it scales the range they come from
        val c = Drivers.switched(r, path, random = false, on = true); val k = Drivers.curve(c, path)!!.curve(0.2f)
        assertEquals(range(r).first * k, range(Drivers.apply(c, 0.2f)).first, 1e-4f); assertEquals(range(r).second * k, range(Drivers.apply(c, 0.2f)).second, 1e-4f)
        val off = Drivers.switched(c, path, random = true, on = false); assertTrue(!Drivers.randomOn(off, path) && Drivers.curveOn(off, path))
    }
}
