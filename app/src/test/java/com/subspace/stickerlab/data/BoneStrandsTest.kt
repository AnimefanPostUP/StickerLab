package com.subspace.stickerlab.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Bones as strands: their order, names, what goes on from one, names for several at once. */
class BoneStrandsTest {
    // a trunk upward (t1..t4), an arm off its second bone (with a finger of its own), and a tail that starts at the root
    private val sys = BoneSystem(
        listOf("a" to (0f to 0f), "b" to (0f to -1f), "c" to (0f to -2f), "d" to (0.1f to -3f), "e" to (0f to -4f), "f" to (1f to -2.2f), "g" to (2f to -2.4f), "h" to (1.2f to -3f), "k" to (0f to 1f))
            .map { (id, p) -> Joint(id, p.first, p.second) },
        listOf(Bone("arm1", "c", "f"), Bone("t1", "a", "b"), Bone("t2", "b", "c"), Bone("t3", "c", "d"), Bone("t4", "d", "e"), Bone("finger", "f", "h"), Bone("arm2", "f", "g"), Bone("tail", "a", "k")),
    )

    @Test fun strandsFollowTheStraightestWay() {
        val s = sys.strands
        assertEquals(listOf(listOf("t1", "t2", "t3", "t4"), listOf("arm1", "arm2"), listOf("finger"), listOf("tail")), s.all.map { it.bones })
        assertEquals(listOf(null, "t2", "arm1", null), s.all.map { it.from })
        assertEquals("Bone A3", sys.nameOf(sys.bone("t3")!!)); assertEquals("Bone B2", sys.nameOf(sys.bone("arm2")!!)); assertEquals("Bone D1", sys.nameOf(sys.bone("tail")!!))
        // one strand only: numbers will do
        assertEquals(listOf("Bone 1", "Bone 2"), BoneSystem(sys.joints, listOf(Bone("1", "a", "b"), Bone("2", "b", "c"))).let { b -> b.bones.map(b::nameOf) })
        // a ring: the bone that closes it is not lost
        assertEquals(3, BoneSystem(sys.joints, listOf(Bone("1", "a", "b"), Bone("2", "b", "c"), Bone("3", "c", "a"))).strands.all.sumOf { it.bones.size })
        assertEquals("AA", BoneStrands.letters(26)); assertEquals("BC", BoneStrands.letters(54))
    }

    @Test fun onAlongTheBones() {
        val s = sys.strands
        assertEquals(listOf("t2", "t3", "t4"), s.along("t1", back = false, toBranch = false))
        assertEquals(listOf("t2"), s.along("t1", back = false, toBranch = true)); assertEquals(emptyList<String>(), s.along("t2", back = false, toBranch = true))
        assertEquals(listOf("arm1", "t2", "t1"), s.along("arm2", back = true, toBranch = false))
        assertEquals(listOf("arm1"), s.along("arm2", back = true, toBranch = true))
        assertEquals(emptyList<String>(), s.along("gone", back = true, toBranch = true))
    }

    @Test fun severalNamedAtOnce() {
        assertEquals(mapOf("t2" to "Leg 2", "t3" to "Leg 3"), sys.batchNames(setOf("t3", "t2"), " Leg ", true))
        assertEquals(mapOf("t2" to "Leg 1", "t3" to "Leg 2"), sys.batchNames(setOf("t3", "t2"), "Leg", false))
        // numbers that would come twice bring their letters
        assertEquals(mapOf("t1" to "X A1", "arm1" to "X B1"), sys.batchNames(setOf("t1", "arm1"), "X", true))
        assertEquals(mapOf("t1" to "left 1 leg", "t2" to "left 2 leg"), sys.batchNames(setOf("t1", "t2"), "left # leg", true))
        assertEquals(mapOf("t1" to "", "t2" to ""), sys.batchNames(setOf("t1", "t2"), "", true))
        // their own names without a number: counted
        val own = sys.copy(bones = sys.bones.map { if (it.id == "t1") it.copy(name = "Hip") else it })
        assertEquals(mapOf("t1" to "Leg 1", "t2" to "Leg 2"), own.batchNames(setOf("t1", "t2"), "Leg", true))
    }

    @Test fun anAreaBelongsToTheBoneInIt() {
        fun area(x: Float, y: Float) = StiffPart("p", listOf(AreaLine(listOf(x - 0.3f, y - 0.3f, x + 0.3f, y - 0.3f, x + 0.3f, y + 0.3f, x - 0.3f, y + 0.3f))))
        assertEquals("t1", sys.boneOf(area(0f, -0.5f))!!.id); assertEquals("arm2", sys.boneOf(area(3f, -2.5f))!!.id); assertNull(BoneSystem().boneOf(area(0f, 0f)))
    }
}
