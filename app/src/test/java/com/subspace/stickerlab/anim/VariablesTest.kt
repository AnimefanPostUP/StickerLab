package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.CurvePoint
import com.subspace.stickerlab.data.CurveShape
import com.subspace.stickerlab.data.DriveMode
import com.subspace.stickerlab.data.Drivers
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.GlobalField
import com.subspace.stickerlab.data.GlobalVariable
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.ValueDriver
import com.subspace.stickerlab.data.VarType
import com.subspace.stickerlab.data.Variables
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Global input variables: bound values follow them, edits flow back, curves are shared. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VariablesTest {
    private val a = Element(id = "a", name = "A", kind = ElementKind.TEXT)
    private val b = Element(id = "b", name = "B", kind = ElementKind.TEXT)
    private val sizeA = Props.transform("a", "size")
    private val sizeB = Props.transform("b", "size")

    private fun doc(): AnimDoc {
        val size = GlobalVariable(id = "vs", name = "Size", type = VarType.FLOAT, value = 0.7f, min = 0f, max = 2f)
        val text = GlobalVariable(id = "vt", name = "Caption", type = VarType.TEXT, text = "Hello")
        return AnimDoc(
            elements = listOf(a, b),
            variables = listOf(size, text),
            globals = listOf(
                GlobalField(id = "i1", path = sizeA, variable = "vs"),
                GlobalField(id = "i2", path = sizeB, variable = "vs"),
                GlobalField(id = "i3", path = Props.textOf("a"), variable = "vt"),
                GlobalField(id = "i4", path = Props.textOf("b"), variable = "vt"),
            ),
        )
    }

    @Test
    fun boundValuesFollowTheVariable() {
        val d = Variables.apply(doc())
        assertEquals(0.7f, Props.number(d, sizeA)!!, 1e-6f)
        assertEquals(0.7f, Props.number(d, sizeB)!!, 1e-6f)
        assertEquals("Hello", Props.text(d, Props.textOf("b")))
    }

    @Test
    fun editingABoundValueChangesTheVariableAndTheOthers() {
        val before = Variables.apply(doc())
        val after = Variables.sync(before, Props.setNumber(before, sizeA, 1.4f))
        assertEquals(1.4f, Variables.of(after, "vs")!!.value, 1e-6f)
        assertEquals(1.4f, Props.number(after, sizeB)!!, 1e-6f)
        val t = Variables.sync(after, Props.setText(after, Props.textOf("b"), "Bye"))
        assertEquals("Bye", Props.text(t, Props.textOf("a")))
    }

    @Test
    fun editingTheVariableWinsAndNewBindingsTakeItsValue() {
        val before = Variables.apply(doc())
        val edited = before.copy(variables = before.variables.map { if (it.id == "vs") it.copy(value = 0.2f) else it })
        val after = Variables.sync(before, edited)
        assertEquals(0.2f, Props.number(after, sizeA)!!, 1e-6f)
        // a value just bound to the variable takes the variable's value (not the other way round)
        val loose = after.copy(globals = after.globals.map { if (it.id == "i2") it.copy(variable = null) else it })
        val loose2 = Props.setNumber(loose, sizeB, 1.9f)
        val rebound = Variables.sync(loose2, loose2.copy(globals = loose2.globals.map { if (it.id == "i2") it.copy(variable = "vs") else it }))
        assertEquals(0.2f, Props.number(rebound, sizeB)!!, 1e-6f)
    }

    @Test
    fun typesMatchTheValue() {
        val d = doc()
        assertEquals(VarType.FLOAT, Variables.typeFor(d, sizeA))
        assertEquals(VarType.TEXT, Variables.typeFor(d, Props.textOf("a")))
        assertNull(Variables.typeFor(d, Props.textColor("a", "fill")))
    }

    @Test
    fun valueCurvesShareAGlobalCurve() {
        val ramp = listOf(CurvePoint(0f, 0f), CurvePoint(0.5f, 1f))
        val curve = GlobalVariable(id = "vc", name = "Pulse", type = VarType.CURVE, points = ramp, shape = CurveShape.LINEAR)
        val d = Variables.apply(doc()).copy(
            variables = doc().variables + curve,
            drivers = listOf(
                ValueDriver(path = sizeA, mode = DriveMode.MULTIPLY, variable = "vc"),
                ValueDriver(path = sizeB, mode = DriveMode.MULTIPLY, variable = "vc", offset = 0.25f),
            ),
        )
        // at t = 0.25 the global curve is 0.5 for A; at t = 0.5 it is 1 for A, 0.5 for B (shifted a quarter)
        assertEquals(0.35f, Props.number(Drivers.apply(d, 0.25f), sizeA)!!, 1e-4f)
        val at = Drivers.apply(d, 0.5f)
        assertEquals(0.7f, Props.number(at, sizeA)!!, 1e-4f)
        assertEquals(0.35f, Props.number(at, sizeB)!!, 1e-4f)
        // deleting the variable keeps the curve as the drivers' own
        val gone = Variables.remove(d, "vc")
        assertEquals(ramp, gone.drivers[0].points)
        assertNull(gone.drivers[0].variable)
        assertEquals(0.35f, Props.number(Drivers.apply(gone, 0.25f), sizeA)!!, 1e-4f)
    }
}
