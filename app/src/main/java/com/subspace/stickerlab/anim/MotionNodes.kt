package com.subspace.stickerlab.anim

/*
 * Motion nodes: the Motion stack (an element's kind of motion list, as a matrix each frame) and
 * Transform matrix (a matrix applied to any vector). One Motion stack can so move many vectors.
 * Vectors are in element units around the effect's anchor (the Object space of the coordinates).
 */
internal object MotionNodes {
    const val STACK = "motion_stack"
    const val TRANSFORM = "transform_matrix"

    /** [v] (x, y) through matrix [m] ([NB.mat]). */
    fun NB.apply(m: IntArray, v: V): V = with(ir) {
        V(add(add(mul(m[0], v.x), mul(m[1], v.y)), m[2]), add(add(mul(m[3], v.x), mul(m[4], v.y)), m[5]), v.z, v.w)
    }

    /** The inverse of matrix [m] (none when it squashes everything flat). */
    fun NB.inverse(m: IntArray): IntArray = with(ir) {
        val det = sub(mul(m[0], m[4]), mul(m[1], m[3]))
        val ok = gt(abs(det), c(1e-8f))
        val inv = div(c(1f), sel(ok, det, c(1f)))
        val a = mul(m[4], inv); val b = neg(mul(m[1], inv)); val cc = neg(mul(m[3], inv)); val d = mul(m[0], inv)
        val tx = neg(add(mul(a, m[2]), mul(b, m[5]))); val ty = neg(add(mul(cc, m[2]), mul(d, m[5])))
        intArrayOf(sel(ok, a, c(1f)), sel(ok, b, c(0f)), sel(ok, tx, c(0f)), sel(ok, cc, c(0f)), sel(ok, d, c(1f)), sel(ok, ty, c(0f)))
    }

    val defs: List<NodeDef> = with(NodeDsl) {
        listOf(
            NodeDef(
                STACK, "Motion stack", NodeCat.SPECIAL,
                "Motions (as in the Motion tab) run on a vector each frame; also gives them as a matrix for Transform matrix nodes.",
                listOf(vIn("vector", "Vector", implicit = Implicit.OBJECT)),
                listOf(vOut("vector", "Vector"), mOut("matrix", "Matrix")),
            ) {
                val m by lazy { IntArray(6) { i -> ir.input(InSrc.Motion(node.id, i)) } }
                out("vector") { apply(m, v("vector")) }
                outMat("matrix") { m }
            },
            NodeDef(
                TRANSFORM, "Transform matrix", NodeCat.VECTOR,
                "Moves, turns and scales a vector by a matrix (from a Motion stack); Invert undoes it (for texture coordinates).",
                listOf(vIn("vector", "Vector", implicit = Implicit.OBJECT), mIn("matrix", "Matrix")),
                listOf(vOut("vector", "Vector")),
                listOf(toggle("invert", "Invert", false)),
            ) {
                out("vector") {
                    val m = mat("matrix")
                    apply(if (prop("invert") == 1) inverse(m) else m, v("vector"))
                }
            },
        )
    }
}
