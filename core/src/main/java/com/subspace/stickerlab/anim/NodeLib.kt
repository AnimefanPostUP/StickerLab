package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.GNode

/*
 * The nodes of the Node effect (docs/node-effects.md §1): sockets, settings and how each builds its
 * outputs from IR operations ([Ir]). A definition is written once; the CPU and the GPU both run
 * what it builds. Input / texture nodes are here, the others in NodeLib2.kt.
 *
 * Node ids, socket keys and setting keys are stored in projects: never rename or remove them.
 */

/** A socket's type (docs §1.1). ANY: takes the type of what is linked (Reroute). */
enum class ST { FLOAT, VECTOR, COLOR, IMAGE, ANY,
    /** A 2D placement (move, turn, scale, lean) as six numbers ([NB.mat]), from a Motions node. */
    MATRIX }

/** What an unlinked input uses instead of a value of its own. */
enum class Implicit { NONE, UV, OBJECT, ELEMENT, ELEMENT_COLOR }

enum class NodeCat(val label: String, val color: Long) {
    INPUT("Input", 0xFFB0413E), TEXTURE("Texture", 0xFFC97B2E), COLOR("Color", 0xFFB8A12C),
    CONVERTER("Converter", 0xFF3E7CB0), VECTOR("Vector", 0xFF6C4FB8), FILTER("Filter", 0xFF2E8F86),
    /** Nodes that hold others' work (stacks of effects / motions, shaders, code, repeats): a bit special. */
    SPECIAL("Special", 0xFFB0458F),
    OUTPUT("Output", 0xFF5A5A5A), LAYOUT("Layout", 0xFF4A4A4A),
}

/**
 * A socket. Inputs: [def] = own value (float: [0]; vector: x, y, z), [defColor] for colors;
 * [uniformOnly] = must be the same for every pixel (a per-pixel link is an error); [hidden] = not
 * shown as a socket (values the node's own editor sets: the color ramp's stops).
 */
class Sock(
    val key: String,
    val label: String,
    val type: ST,
    val def: FloatArray = floatArrayOf(0f, 0f, 0f),
    val defColor: Int = 0xFF808080.toInt(),
    val min: Float = -1e4f,
    val max: Float = 1e4f,
    val step: Float = 0.01f,
    val implicit: Implicit = Implicit.NONE,
    val uniformOnly: Boolean = false,
    val hidden: Boolean = false,
)

/** A setting: a choice of [options], or a whole number [min]..[max] when there are none, or a toggle ([toggle]). */
class Prop(val key: String, val label: String, val def: Int, val options: List<String> = emptyList(), val min: Int = 0, val max: Int = 8, val toggle: Boolean = false)

class NodeDef(
    val id: String,
    val label: String,
    val cat: NodeCat,
    val desc: String,
    val ins: List<Sock>,
    val outs: List<Sock>,
    val props: List<Prop> = emptyList(),
    /** Which inputs are shown for these settings (null = all that are not hidden). */
    val shown: ((prop: (String) -> Int) -> Set<String>)? = null,
    /** Output labels for these settings (Separate color: H, S, V in HSV mode). */
    val outLabel: ((key: String, prop: (String) -> Int) -> String?)? = null,
    /** Number inputs whose own value 0 switches something off that is left out of the shader then ([NB.off]): the plan depends on whether they are 0. */
    val zero: List<String> = emptyList(),
    /** Only for graphs that have it already: not offered in the menus. */
    val old: Boolean = false,
    val build: NB.() -> Unit,
) {
    fun input(key: String) = ins.firstOrNull { it.key == key }
    fun output(key: String) = outs.firstOrNull { it.key == key }
    fun prop(key: String) = props.firstOrNull { it.key == key }

    fun visibleInputs(prop: (String) -> Int): List<Sock> {
        val s = shown?.invoke(prop)
        return ins.filter { !it.hidden && (s == null || it.key in s) }
    }
}

/**
 * What a node definition builds with: its inputs (converted to the socket's type), its settings,
 * the IR and the coordinates. Outputs are lazy: only those something reads are built.
 */
abstract class NB(val ir: Ir, val node: GNode) {
    val outs = HashMap<String, Lazy<V>>()
    val imgOuts = HashMap<String, Lazy<Int>>()
    val matOuts = HashMap<String, Lazy<IntArray>>()

    /** Input [key] as four values (its socket's type). */
    abstract fun inp(key: String): V
    /** Image input [key]: an image index of [Ir.images]. */
    abstract fun img(key: String): Int
    /** Matrix input [key]: a, b, tx, c, d, ty (x' = a·x + b·y + tx, y' = c·x + d·y + ty); unlinked: none (identity). */
    abstract fun mat(key: String): IntArray
    /** Input [key], which must not vary per pixel (else an error and its own value). */
    abstract fun uni(key: String): Int
    abstract fun prop(key: String): Int
    abstract fun linked(key: String): Boolean
    /** How many values vector input [key] has ([NodeWidths.input]): 2, 3 or 4 (only then its W counts). */
    abstract fun width(key: String): Int
    /** How many values the Swizzle node gives. */
    abstract fun swizzleWidth(): Int
    /** The image of a field (a stage of its own, see docs §3.3). */
    abstract fun bake(c: V): Int
    /** [img] blurred by [rx] / [ry] px (uniform values). */
    abstract fun blur(img: Int, rx: Int, ry: Int): Int
    /** [img] through this node's effect stack ([com.subspace.stickerlab.data.GNode.mods]), run when the frame is drawn; its driven values ([EffectDrives]) set from its inputs. [upTo]: only up to the effect of this id. */
    abstract fun stack(img: Int, upTo: String? = null): Int
    /** The pictures [srcs] (-1 = none) through shader [def] with [unis] as its uniforms (a Shader node). */
    abstract fun shader(srcs: IntArray, def: com.subspace.stickerlab.data.ShaderDef, unis: List<ShUni>): Int
    /** The Code node (through reroutes) whose output is linked into input [key], if any ([CodeFn]). */
    abstract fun codeSource(key: String): GNode?
    /** The builder of another node of the graph (to read its inputs). */
    abstract fun peer(id: String): NB?
    abstract fun error(msg: String)

    fun f(key: String) = inp(key).x
    fun v(key: String) = inp(key)
    fun col(key: String) = inp(key)

    fun out(key: String, f: () -> V) { outs[key] = lazy(f) }
    fun outF(key: String, f: () -> Int) { outs[key] = lazy { V.all(f()) } }
    fun outImg(key: String, f: () -> Int) { imgOuts[key] = lazy(f) }
    fun outMat(key: String, f: () -> IntArray) { matOuts[key] = lazy(f) }

    fun c(v: Float) = ir.c(v)
    fun b(x: NodeBuiltin) = ir.builtin(x)
    val px get() = ir.op(Op.X)
    val py get() = ir.op(Op.Y)
    val time get() = b(NodeBuiltin.TIME)
    val unit get() = b(NodeBuiltin.UNIT)
    val seed get() = b(NodeBuiltin.SEED)

    fun uv() = ir.vec(ir.div(ir.sub(px, b(NodeBuiltin.BL)), b(NodeBuiltin.BW)), ir.div(ir.sub(py, b(NodeBuiltin.BT)), b(NodeBuiltin.BH)))
    fun obj() = ir.vec(ir.div(ir.sub(px, b(NodeBuiltin.CX)), unit), ir.div(ir.sub(py, b(NodeBuiltin.CY)), unit))
    fun frameUv() = ir.vec(ir.div(ir.sub(px, b(NodeBuiltin.FL)), b(NodeBuiltin.FW)), ir.div(ir.sub(py, b(NodeBuiltin.FT)), b(NodeBuiltin.FH)))

    fun layerImg() = ir.image(ImgSrc.Layer)

    /** UV ([u], [v]: 0..1 over the element's box, or over a picture) to the pixels of image [img]. */
    fun uvToImg(img: Int, u: Int, v: Int): Pair<Int, Int> = if (ir.images[img].layerLike) {
        ir.add(b(NodeBuiltin.BL), ir.mul(u, b(NodeBuiltin.BW))) to ir.add(b(NodeBuiltin.BT), ir.mul(v, b(NodeBuiltin.BH)))
    } else {
        ir.mul(u, ir.input(InSrc.ImgSize(img, 0))) to ir.mul(v, ir.input(InSrc.ImgSize(img, 1)))
    }

    /** A point in layer pixels to the pixels of image [img] (a picture lies over the element's box). */
    fun layerToImg(img: Int, x: Int, y: Int): Pair<Int, Int> = if (ir.images[img].layerLike) x to y else
        uvToImg(img, ir.div(ir.sub(x, b(NodeBuiltin.BL)), b(NodeBuiltin.BW)), ir.div(ir.sub(y, b(NodeBuiltin.BT)), b(NodeBuiltin.BH)))

    /** Layer pixels per pixel of image [img] along x (1 for the layer). */
    fun imgScale(img: Int): Int = if (ir.images[img].layerLike) c(1f) else ir.div(ir.input(InSrc.ImgSize(img, 0)), b(NodeBuiltin.BW))

    /** Image [img] at image pixels [x], [y]; [ext] 0 clip, 1 extend, 2 repeat, 3 mirror; [near] = closest pixel. */
    fun sample(img: Int, x: Int, y: Int, ext: Int = 0, near: Boolean = false): V {
        val t = ir.op(Op.SAMPLE, x, y, aux = img, aux2 = ext * 2 + if (near) 1 else 0)
        return V(ir.proj(t, 0), ir.proj(t, 1), ir.proj(t, 2), ir.proj(t, 3))
    }

    /** Image [img] at this pixel. */
    fun here(img: Int): V { val (x, y) = layerToImg(img, px, py); return sample(img, x, y) }

    // ---- vector / color helpers -------------------------------------------------------------------

    fun vadd(a: V, b: V) = ir.vzip(a, b) { x, y -> ir.add(x, y) }
    fun vsub(a: V, b: V) = ir.vzip(a, b) { x, y -> ir.sub(x, y) }
    fun vmul(a: V, b: V) = ir.vzip(a, b) { x, y -> ir.mul(x, y) }
    fun vscale(a: V, s: Int) = ir.vmap(a) { ir.mul(it, s) }
    fun dot(a: V, b: V) = ir.add(ir.add(ir.mul(a.x, b.x), ir.mul(a.y, b.y)), ir.mul(a.z, b.z))
    fun len(a: V) = ir.sqrt(dot(a, a))
    fun gray(v: Int) = V(v, v, v, c(1f))
    fun rgba(r: Int, g: Int, b: Int, a: Int) = V(r, g, b, a)
    fun lerpC(a: V, b: V, f: Int) = V(ir.mix(a.x, b.x, f), ir.mix(a.y, b.y, f), ir.mix(a.z, b.z, f), ir.mix(a.w, b.w, f))
    fun rgb2hsv(c: V): V { val t = ir.op(Op.RGB2HSV, c.x, c.y, c.z); return V(ir.proj(t, 0), ir.proj(t, 1), ir.proj(t, 2), c.w) }
    fun hsv2rgb(h: Int, s: Int, v: Int, a: Int): V { val t = ir.op(Op.HSV2RGB, h, s, v); return V(ir.proj(t, 0), ir.proj(t, 1), ir.proj(t, 2), a) }

    /** [d] (x, y) turned by [rad] radians. */
    fun rot(x: Int, y: Int, rad: Int): Pair<Int, Int> {
        val cs = ir.cos(rad); val sn = ir.sin(rad)
        return ir.sub(ir.mul(x, cs), ir.mul(y, sn)) to ir.add(ir.mul(x, sn), ir.mul(y, cs))
    }

    fun deg(v: Int) = ir.mul(v, c(Math.PI.toFloat() / 180f))

    /** Number input [key] ([NodeDef.zero]) has no wire and is 0: what it scales need not be computed. */
    fun off(key: String): Boolean = !linked(key) && prop(NodePlans.ZERO + key) == 1

    /** Fractal value noise (as Blender's Noise texture, 2D): [octaves], [rough]ness, [lac]unarity. */
    fun fbm(x: Int, y: Int, octaves: Int, rough: Int, lac: Int, s: Int): Int {
        var sum = c(0f); var amp = c(1f); var fq = c(1f); var norm = c(0f)
        for (i in 0 until octaves) {
            val n = ir.vnoise(ir.mul(x, fq), ir.mul(y, fq), ir.add(s, c(i * 13f)))
            sum = ir.add(sum, ir.mul(amp, n)); norm = ir.add(norm, amp)
            amp = ir.mul(amp, rough); fq = ir.mul(fq, lac)
        }
        return ir.div(sum, norm)
    }
}

/** Socket and setting helpers for the definitions. */
object NodeDsl {
    fun fIn(key: String, label: String, def: Float = 0f, min: Float = -1e4f, max: Float = 1e4f, step: Float = 0.01f, uniform: Boolean = false, hidden: Boolean = false) =
        Sock(key, label, ST.FLOAT, floatArrayOf(def, 0f, 0f), min = min, max = max, step = step, uniformOnly = uniform, hidden = hidden)
    fun vIn(key: String, label: String, x: Float = 0f, y: Float = 0f, z: Float = 0f, implicit: Implicit = Implicit.NONE, w: Float = 0f) =
        Sock(key, label, ST.VECTOR, floatArrayOf(x, y, z, w), implicit = implicit)
    fun cIn(key: String, label: String, def: Long = 0xFF808080, implicit: Implicit = Implicit.NONE, hidden: Boolean = false) =
        Sock(key, label, ST.COLOR, defColor = def.toInt(), implicit = implicit, hidden = hidden)
    fun iIn(key: String = "image", label: String = "Image") = Sock(key, label, ST.IMAGE, implicit = Implicit.ELEMENT)
    fun fOut(key: String, label: String) = Sock(key, label, ST.FLOAT)
    fun vOut(key: String, label: String) = Sock(key, label, ST.VECTOR)
    fun cOut(key: String, label: String) = Sock(key, label, ST.COLOR)
    fun iOut(key: String = "image", label: String = "Image") = Sock(key, label, ST.IMAGE)
    fun mIn(key: String = "matrix", label: String = "Matrix") = Sock(key, label, ST.MATRIX)
    fun mOut(key: String = "matrix", label: String = "Matrix") = Sock(key, label, ST.MATRIX)
    fun choice(key: String, label: String, def: Int, vararg options: String) = Prop(key, label, def, options.toList())
    fun count(key: String, label: String, def: Int, min: Int, max: Int) = Prop(key, label, def, min = min, max = max)
    /** How far back a buffer goes ([Buffers.history]). */
    fun history() = arrayOf(choice(Buffers.RUN, "Run", Buffers.LIMITED, "Limited", "Whole loop"), count(Buffers.HISTORY, "History", Buffers.HISTORY_DEF, 1, 60))
    fun toggle(key: String, label: String, def: Boolean) = Prop(key, label, if (def) 1 else 0, toggle = true, min = 0, max = 1)
}

/** Every node, by id. */
object NodeLib {
    private val defs: List<NodeDef> by lazy { (NodeLib1.defs + TextureNodes.defs + NodeLib2.defs + EffectNodes.defs + MotionNodes.defs + FloatCurve.defs + ExtraNodes.defs + DataNodes.defs + WarpNodes.defs + SourceNodes.defs + ShaderNode.defs + CodeFn.defs).map { carrying(it) } }

    /** Setting of the nodes that give a color and its alpha: the color has the alpha in it (as ever), or is opaque. On the card it is a switch at the Alpha output. */
    const val CARRY = "color_alpha"

    private fun carrying(d: NodeDef): NodeDef {
        if (d.output("color")?.type != ST.COLOR || d.output("alpha")?.type != ST.FLOAT) return d
        return NodeDef(d.id, d.label, d.cat, d.desc, d.ins, d.outs, d.props + NodeDsl.toggle(CARRY, "Alpha in Color", true), d.shown, d.outLabel, d.zero, d.old) {
            d.build(this)
            if (prop(CARRY) == 0) outs["color"]?.let { whole -> outs["color"] = lazy { whole.value.let { V(it.x, it.y, it.z, c(1f)) } } }
        }
    }
    private val byId: Map<String, NodeDef> by lazy { defs.associateBy { it.id } }
    /** What there is to add. */
    val all: List<NodeDef> by lazy { defs.filter { !it.old } }

    fun def(id: String): NodeDef? = byId[id]

    /** Node [n]'s definition: its type's, or a Math stack's own (its steps' sockets and settings, [MathStack]). */
    fun of(n: GNode): NodeDef? = when {
        n.type in MathStack.TYPES && n.steps.isNotEmpty() -> MathStack.def(n.type, n.steps)
        // an Effects node: a socket for every number value of its effects ([EffectDrives])
        n.type == EFFECTS && n.mods.isNotEmpty() -> EffectDrives.def(n) ?: def(n.type)
        // a Shader node: the uniforms of its shader as sockets ([ShaderNode])
        n.type == ShaderNode.TYPE && n.shader != null -> ShaderNode.def(n.shader)
        n.type == CodeFn.TYPE && n.shader != null -> CodeFn.def(n.shader)
        else -> def(n.type)
    }

    /**
     * The outputs a stack's own items have: an operation's value ([MathStack]) or the picture after
     * an effect ([EffectDrives]), by the item's id. Their sockets sit at the item, not among the node's.
     */
    fun itemOut(id: String) = "at~$id"
    fun isItemOut(key: String) = key.startsWith("at~")
    fun outItem(key: String) = key.removePrefix("at~")

    const val OUTPUT = "output"
    /** Draws into the depth picture ([DepthOut]). */
    const val DEPTH_OUT = "depth_out"
    /** Keep a picture for the next frame, and give it back there ([Buffers]). */
    const val BUFFER_WRITE = "buffer_write"
    const val BUFFER_READ = "buffer_read"
    /** A buffer and what is done with it in one node. */
    const val TRAIL = "trail"
    const val DISPLACE = "displace"
    const val REROUTE = "reroute"
    /** The Preview node: what is linked into it is shown alone (made by tapping an output's socket). */
    const val VIEWER = "viewer"
    /** The Effects node: an effect stack of its own run on an image ([com.subspace.stickerlab.data.GNode.mods]). */
    const val EFFECTS = "effects"
    const val COLOR_RAMP = "color_ramp"
    const val PICTURE = "picture"
    /** The Depth node: how far away what is at a pixel is ([DepthPicture]). */
    const val DEPTH = "depth"
}

/** Input and texture nodes. */
object NodeLib1 {
    private const val TAU = 6.2831855f

    val defs: List<NodeDef> = with(NodeDsl) {
        listOf(
            // ---- input ----------------------------------------------------------------------------
            NodeDef(
                "element", "Element", NodeCat.INPUT, "The element this effect is on: its picture and its color and alpha here.",
                emptyList(), listOf(iOut(), cOut("color", "Color"), fOut("alpha", "Alpha")),
            ) {
                outImg("image") { layerImg() }
                out("color") { here(layerImg()) }
                outF("alpha") { here(layerImg()).w }
            },
            NodeDef(
                NodeLib.PICTURE, "Picture", NodeCat.INPUT, "Another element's picture as a texture, laid over this element's box.",
                emptyList(), listOf(iOut(), cOut("color", "Color"), fOut("alpha", "Alpha")),
            ) {
                if (node.ref.isEmpty()) error("Pick an element")
                val im = ir.image(ImgSrc.Picture(node.ref))
                outImg("image") { im }
                out("color") { here(im) }
                outF("alpha") { here(im).w }
            },
            NodeDef(
                NodeLib.DEPTH, "Depth", NodeCat.INPUT,
                "How far away what is at this pixel is: 0 = near, 1 = far. Of: the scene (each layer's distance, see Layers › Depth), only the layers below this element, or the element as if it were round. On the camera always the scene. " +
                    "Near at / Far at: the distances that give 0 and 1 (swapped: near is 1). Out of focus: 0 at the focus distance, up to 1 away from it. Image: the depth as a gray picture, to blur or to sample.",
                listOf(fIn("near", "Near at", 0f, 0f, 1f), fIn("far", "Far at", 1f, 0f, 1f), fIn("focus", "Focus", 0.5f, 0f, 1f), fIn("range", "Sharp range", 0.05f, 0f, 1f)),
                listOf(fOut("depth", "Depth"), fOut("blur", "Out of focus"), iOut()),
                listOf(choice("of", "Of", ImgSrc.Depth.SCENE, "Scene", "Layers below", "Element, as if round")),
            ) {
                val im = ir.image(ImgSrc.Depth(prop("of")))
                outF("depth") { ir.clamp01(ir.div(ir.sub(here(im).x, f("near")), ir.sub(f("far"), f("near")))) }
                outF("blur") { ir.clamp01(ir.mul(ir.sub(ir.abs(ir.sub(here(im).x, f("focus"))), f("range")), c(4f))) }
                outImg("image") { im }
            },
            NodeDef(
                NodeLib.DEPTH_OUT, "Depth output", NodeCat.OUTPUT,
                "Draws into the scene's depth picture, which the camera's depth effects and Depth nodes read; no pixels are drawn. Depth: 0 = near, 1 = far. " +
                    "Mask: where it is drawn (not linked: the element's shape), so it also works where the Output is transparent. Added to the layer's: 0.5 = the layer's own distance, less = nearer (a relief). It needs no link to the Output.",
                listOf(fIn("depth", "Depth", 0.5f, 0f, 1f), fIn("mask", "Mask", 1f, 0f, 1f)), listOf(iOut()),
                listOf(choice("add", "Depth is", 0, "As given", "Added to the layer's")),
            ) {
                outImg("image") {
                    val d = ir.clamp01(f("depth"))
                    val m = ir.clamp01(f("mask"))
                    bake(rgba(d, d, d, if (linked("mask")) m else ir.mul(m, here(layerImg()).w)))
                }
            },
            NodeDef(
                ElementNow.MOTION, "Element motion", NodeCat.INPUT,
                "How the element moved over the Window. Move: by how much (element units), Speed: how far, Direction: which way in degrees (0 = right, 90 = down), Spin: degrees turned, Growth: change of scale.",
                emptyList(), listOf(vOut("move", "Move"), fOut("speed", "Speed"), fOut("angle", "Direction"), fOut("spin", "Spin"), fOut("growth", "Growth")),
                listOf(choice("window", "Window", 1, "1/48 loop", "1/24 loop", "1/12 loop", "1/6 loop")),
            ) {
                fun d(i: Int) = ir.input(InSrc.Data(node.id, i))
                out("move") { ir.vec(d(0), d(1)) }
                outF("speed") { d(2) }
                outF("angle") { d(3) }
                outF("spin") { d(4) }
                outF("growth") { d(5) }
            },
            NodeDef(
                NodeLib.TRAIL, "Trail", NodeCat.SPECIAL,
                "Leaves the image behind: what it showed the frame before, moved, grown, turned, blurred and faded, with the image on top. Keep: how much stays each frame. " +
                    "Move: per frame, in element units. Run: Limited fades it out within the History frames (quick to work out), Whole loop keeps all of it (slow; for Keep near 1). Plug Element motion in to shape it by how the element moves.",
                listOf(
                    iIn(), fIn("keep", "Keep", 0.8f, 0f, 0.99f), vIn("move", "Move"), fIn("grow", "Grow", 0f, -0.5f, 0.5f, 0.005f),
                    fIn("turn", "Turn", 0f, -180f, 180f, 0.5f), fIn("blur", "Blur", 0f, 0f, 0.3f, 0.002f, uniform = true),
                ),
                listOf(iOut(), cOut("color", "Color"), fOut("alpha", "Alpha")),
                listOf(choice("mix", "Mix", 0, "Image on top", "Add (glow)"), *history()),
            ) {
                val mixed by lazy {
                    var before = ir.image(ImgSrc.Buffer(Buffers.TRAIL + node.id))
                    val r = ir.mul(uni("blur"), unit)
                    if (linked("blur") || f("blur") != c(0f)) before = blur(before, r, r)
                    // where this pixel's color was the frame before
                    val move = v("move")
                    val x = ir.sub(ir.sub(px, b(NodeBuiltin.CX)), ir.mul(move.x, unit))
                    val y = ir.sub(ir.sub(py, b(NodeBuiltin.CY)), ir.mul(move.y, unit))
                    val (rx, ry) = rot(x, y, deg(ir.sub(c(0f), f("turn"))))
                    val z = ir.max(ir.add(c(1f), f("grow")), c(0.05f))
                    val (ix, iy) = layerToImg(before, ir.add(b(NodeBuiltin.CX), ir.div(rx, z)), ir.add(b(NodeBuiltin.CY), ir.div(ry, z)))
                    val old = sample(before, ix, iy)
                    val new = here(img("image"))
                    var keep = ir.clamp01(f("keep"))
                    if (prop(Buffers.RUN) == Buffers.LIMITED) keep = ir.min(keep, c(Buffers.keepCap(prop(Buffers.HISTORY))))
                    val oa = ir.mul(old.w, keep)
                    val add = prop("mix") == 1
                    val ba = if (add) oa else ir.mul(oa, ir.sub(c(1f), new.w))
                    val a = ir.add(new.w, ba)
                    fun ch(n: Int, o: Int) = ir.div(ir.add(ir.mul(n, new.w), ir.mul(o, ba)), ir.max(a, c(1e-4f)))
                    V(ch(new.x, old.x), ch(new.y, old.y), ch(new.z, old.z), ir.clamp01(a))
                }
                outImg("image") { bake(mixed) }
                out("color") { mixed }
                outF("alpha") { mixed.w }
            },
            NodeDef(
                NodeLib.BUFFER_WRITE, "Buffer write", NodeCat.SPECIAL,
                "Keeps the image it gets, under a name, for the next frame: a Buffer read node of this name gives it there. Read it, change it (fade, move, blur) and write it again for trails and spreading paint. Run: before the first frame, Limited runs only the last History frames (quick), Whole loop all of them, so the loop starts where it ends (for what builds up or fades slowly). The image also passes through; it need not reach the Output.",
                listOf(iIn()), listOf(iOut()), history().toList(),
            ) {
                outImg("image") { img("image") }
            },
            NodeDef(
                NodeLib.BUFFER_READ, "Buffer read", NodeCat.SPECIAL,
                "What the Buffer write node of this name kept in the frame before, where it was in the frame. Fade it (by less than all of it) before writing it again, or it only piles up and the loop shows a jump.",
                emptyList(), listOf(iOut(), cOut("color", "Color"), fOut("alpha", "Alpha")),
            ) {
                if (node.ref.isEmpty()) error("Pick a buffer")
                val im = ir.image(ImgSrc.Buffer(node.ref))
                outImg("image") { im }
                out("color") { here(im) }
                outF("alpha") { here(im).w }
            },
            NodeDef(
                com.subspace.stickerlab.data.Grabs.STORE, "Grab write", NodeCat.SPECIAL,
                "Stores the image it gets under a name (Grab pass), for Grab read nodes anywhere in the scene: other effects, other elements, the camera. The image also passes through; it need not reach the Output, and the element may be hidden. Take: the image alone, or on top of everything drawn below its element (the whole frame; it still passes through alone). " +
                    "From: the image linked into it, or the picture as it was before this Node effect: the element alone, or everything drawn before (the layers below with the element over them), which it also gives out as its image. Picture of: this frame, the last frame (Frames apart: how many frames ago), or all previous frames of the loop on top of each other (every how manieth; Older ones fade: 10 = the oldest is gone). Read by the same element before it is stored, the last frame echoes itself.",
                listOf(iIn()), listOf(iOut()),
                listOf(Prop(com.subspace.stickerlab.data.Grabs.FROM, "From", 0, com.subspace.stickerlab.data.Grabs.FROMS),
                    choice(com.subspace.stickerlab.data.Grabs.BELOW, "Take", 0, "Element only", "With layers below"),
                    Prop(com.subspace.stickerlab.data.Grabs.WHEN, "Picture of", 0, com.subspace.stickerlab.data.Grabs.WHENS),
                    count(com.subspace.stickerlab.data.Grabs.APART, "Frames apart", 1, 1, 60),
                    count(com.subspace.stickerlab.data.Grabs.FADE, "Older ones fade", 0, 0, 10)),
                shown = { p -> if (p(com.subspace.stickerlab.data.Grabs.FROM) == com.subspace.stickerlab.data.Grabs.FROM_INPUT) setOf("image") else emptySet() },
            ) {
                outImg("image") {
                    when (prop(com.subspace.stickerlab.data.Grabs.FROM)) {
                        com.subspace.stickerlab.data.Grabs.FROM_ELEMENT -> layerImg()
                        com.subspace.stickerlab.data.Grabs.FROM_ALL -> {
                            val bg = here(ir.image(ImgSrc.Grab(com.subspace.stickerlab.data.Grabs.BEFORE, 0)))
                            val fg = here(layerImg())
                            val ba = ir.mul(bg.w, ir.sub(c(1f), fg.w))
                            val a = ir.add(fg.w, ba)
                            fun ch(x: Int, y: Int) = ir.div(ir.add(ir.mul(x, fg.w), ir.mul(y, ba)), a)
                            bake(V(ch(fg.x, bg.x), ch(fg.y, bg.y), ch(fg.z, bg.z), a))
                        }
                        else -> img("image")
                    }
                }
            },
            NodeDef(
                com.subspace.stickerlab.data.Grabs.READ, "Grab read", NodeCat.SPECIAL,
                "The image a Grab write of this name stored, as a texture (Grab texture). Place: where it is in the frame, or fitted to this element's box (from where the source is at rest, so its motion is seen; held still: without its own motion).",
                emptyList(), listOf(iOut(), cOut("color", "Color"), fOut("alpha", "Alpha")),
                listOf(Prop("place", "Place", 0, com.subspace.stickerlab.data.Grabs.PLACES)),
            ) {
                if (node.ref.isEmpty()) error("Pick a grab write")
                val im = ir.image(ImgSrc.Grab(node.ref, prop("place")))
                outImg("image") { im }
                out("color") { here(im) }
                outF("alpha") { here(im).w }
            },
            NodeDef(
                "texcoord", "Texture coordinate", NodeCat.INPUT,
                "Where this pixel is. UV: 0..1 over the element's box. Object: from the anchor, 1 = the element's size. Frame: 0..1 over the frame.",
                emptyList(), listOf(vOut("uv", "UV"), vOut("object", "Object"), vOut("frame", "Frame")),
            ) {
                out("uv") { uv() }
                out("object") { obj() }
                out("frame") { frameUv() }
            },
            NodeDef(
                "time", "Time", NodeCat.INPUT,
                "The loop time: 0 at the start, 1 at the end (use whole multiples to stay seamless). Ping-pong: 0 → 1 → 0 over the loop " +
                    "(seamless). Range: 0 – 1 or −1 – 1. Scale ÷: the result that many times smaller.",
                emptyList(), listOf(fOut("time", "Time")),
                listOf(toggle("pingpong", "Ping-pong", false), choice("range", "Range", 0, "0 – 1", "−1 – 1"), count("div", "Scale ÷", 1, 1, 64)),
            ) {
                outF("time") {
                    // ping-pong, then the range, then smaller by the divisor
                    var v = if (prop("pingpong") == 1) ir.sub(c(1f), ir.abs(ir.sub(ir.mul(c(2f), time), c(1f)))) else time
                    if (prop("range") == 1) v = ir.sub(ir.mul(c(2f), v), c(1f))
                    val d = prop("div").coerceAtLeast(1)
                    if (d > 1) ir.div(v, c(d.toFloat())) else v
                }
            },
            NodeDef(
                "loop", "Loop wave", NodeCat.INPUT, "A value that goes from Min to Max and back a whole number of times per loop: always seamless.",
                listOf(fIn("cycles", "Cycles", 1f, -16f, 16f, 1f), fIn("phase", "Phase", 0f, -1f, 1f), fIn("min", "Min", 0f), fIn("max", "Max", 1f)),
                listOf(fOut("value", "Value")),
                listOf(choice("shape", "Shape", 0, "Sine", "Triangle", "Saw", "Square", "Pulse")),
            ) {
                outF("value") {
                    val k = ir.floor(ir.add(f("cycles"), c(0.5f)))
                    val p = ir.fract(ir.add(ir.mul(k, time), f("phase")))
                    val w = when (prop("shape")) {
                        1 -> ir.sub(c(1f), ir.abs(ir.sub(c(1f), ir.mul(c(2f), p))))
                        2 -> p
                        3 -> ir.lt(p, c(0.5f))
                        4 -> { val q = ir.max(c(0f), ir.cos(ir.mul(c(TAU), p))); ir.mul(ir.mul(q, q), ir.mul(q, q)) }
                        else -> ir.sub(c(0.5f), ir.mul(c(0.5f), ir.cos(ir.mul(c(TAU), p))))
                    }
                    ir.mix(f("min"), f("max"), w)
                }
            },
            NodeDef("value", "Value", NodeCat.INPUT, "A number.", listOf(fIn("value", "Value", 0.5f)), listOf(fOut("value", "Value"))) {
                outF("value") { f("value") }
            },
            NodeDef("rgb", "RGB", NodeCat.INPUT, "A color.", listOf(cIn("color", "Color", 0xFFFF5C8A)), listOf(cOut("color", "Color"))) {
                out("color") { col("color") }
            },
            NodeDef(
                "info", "Element info", NodeCat.INPUT,
                "Random: a number 0..1 that differs per element and particle. Aspect: width / height of the element. Center: the anchor in UV. " +
                    "As it is now: Position (of its anchor) and Size as shares of the frame, Rotation in degrees, Scale of its motion (1 = as placed), Opacity. " +
                    "Index / Count: its place among the scene's elements (0 = the lowest) and how many there are. These are 0 on the camera.",
                emptyList(), listOf(
                    fOut("random", "Random"), fOut("aspect", "Aspect"), vOut("center", "Center"),
                    vOut("position", "Position"), fOut("rotation", "Rotation"), fOut("scale", "Scale"), vOut("size", "Size"),
                    fOut("opacity", "Opacity"), fOut("index", "Index"), fOut("count", "Count"),
                ),
            ) {
                fun d(i: Int) = ir.input(InSrc.Data(node.id, i))
                out("position") { ir.vec(d(0), d(1)) }
                outF("rotation") { d(2) }
                outF("scale") { d(3) }
                out("size") { ir.vec(d(4), d(5)) }
                outF("opacity") { d(6) }
                outF("index") { d(7) }
                outF("count") { d(8) }
                outF("random") { ir.hash(seed, c(7.31f), c(1.7f)) }
                outF("aspect") { ir.div(b(NodeBuiltin.BW), b(NodeBuiltin.BH)) }
                out("center") {
                    ir.vec(
                        ir.div(ir.sub(b(NodeBuiltin.CX), b(NodeBuiltin.BL)), b(NodeBuiltin.BW)),
                        ir.div(ir.sub(b(NodeBuiltin.CY), b(NodeBuiltin.BT)), b(NodeBuiltin.BH)),
                    )
                }
            },

            // ---- texture --------------------------------------------------------------------------
            NodeDef(
                "noise", "Noise texture", NodeCat.TEXTURE,
                "Smooth fractal noise. Detail: layers of finer noise. Loops: how often it swirls per loop (0 = still).",
                listOf(
                    vIn("vector", "Vector", implicit = Implicit.OBJECT), fIn("scale", "Scale", 5f, 0f, 1000f, 0.1f),
                    fIn("rough", "Roughness", 0.5f, 0f, 1f), fIn("lac", "Lacunarity", 2f, 0f, 1000f), fIn("distort", "Distortion", 0f, -1000f, 1000f),
                ),
                listOf(fOut("fac", "Fac"), cOut("color", "Color"), vOut("vector", "Vector")),
                listOf(count("detail", "Detail", 2, 0, 8), count("loops", "Loops", 0, 0, 8)),
                zero = listOf("distort"),
            ) {
                val p = vscale(v("vector"), f("scale"))
                var x = p.x; var y = p.y
                val loops = prop("loops")
                if (loops > 0) {
                    val a = ir.mul(c(TAU * loops), time)
                    x = ir.add(x, ir.mul(c(1.5f), ir.cos(a))); y = ir.add(y, ir.mul(c(1.5f), ir.sin(a)))
                }
                // Blender's distortion: the point moved by noise of itself
                if (!off("distort")) {
                    val d = f("distort")
                    val dx = ir.sub(ir.mul(ir.vnoise(ir.add(x, c(5.3f)), y, ir.add(seed, c(71f))), c(2f)), c(1f))
                    val dy = ir.sub(ir.mul(ir.vnoise(x, ir.add(y, c(9.1f)), ir.add(seed, c(83f))), c(2f)), c(1f))
                    x = ir.add(x, ir.mul(dx, d)); y = ir.add(y, ir.mul(dy, d))
                }
                val oct = prop("detail") + 1
                val r = f("rough"); val l = f("lac")
                outF("fac") { fbm(x, y, oct, r, l, seed) }
                out("color") {
                    rgba(fbm(x, y, oct, r, l, seed), fbm(x, y, oct, r, l, ir.add(seed, c(101f))), fbm(x, y, oct, r, l, ir.add(seed, c(211f))), c(1f))
                }
                // the three channels around 0 (-1..1): an offset to push other vectors with
                out("vector") {
                    fun ch(s: Int) = ir.sub(ir.mul(fbm(x, y, oct, r, l, s), c(2f)), c(1f))
                    ir.vec(ch(seed), ch(ir.add(seed, c(101f))), ch(ir.add(seed, c(211f))))
                }
            },
            NodeDef(
                "voronoi", "Voronoi texture", NodeCat.TEXTURE, "Cells around random points. Distance: to the nearest point (F1), the second (F2) or the cell's edge.",
                listOf(vIn("vector", "Vector", implicit = Implicit.OBJECT), fIn("scale", "Scale", 5f, 0f, 1000f, 0.1f), fIn("random", "Randomness", 1f, 0f, 1f)),
                listOf(fOut("distance", "Distance"), cOut("color", "Color"), fOut("cell", "Cell"), vOut("position", "Position")),
                listOf(choice("feature", "Feature", 0, "F1", "F2", "Edge")),
            ) {
                val p = vscale(v("vector"), f("scale"))
                val t = ir.op(Op.VORONOI, p.x, p.y, f("random"), seed)
                val f1 = ir.proj(t, 0); val f2 = ir.proj(t, 1); val id = ir.proj(t, 2)
                outF("distance") { when (prop("feature")) { 1 -> f2; 2 -> ir.sub(f2, f1); else -> f1 } }
                outF("cell") { id }
                // the nearest cell's point, in the vector's own space (as Blender's Position)
                out("position") {
                    val q = ir.op(Op.VORPOS, p.x, p.y, f("random"), seed)
                    val s = f("scale")
                    ir.vec(ir.div(ir.proj(q, 0), s), ir.div(ir.proj(q, 1), s))
                }
                out("color") { rgba(id, ir.hash(ir.mul(id, c(97f)), c(3f), seed), ir.hash(ir.mul(id, c(57f)), c(11f), seed), c(1f)) }
            },
            NodeDef(
                "wave", "Wave texture", NodeCat.TEXTURE, "Bands or rings. Loops: how many waves move past per loop (seamless).",
                listOf(
                    vIn("vector", "Vector", implicit = Implicit.OBJECT), fIn("scale", "Scale", 1f, 0f, 1000f, 0.1f), fIn("distort", "Distortion", 0f),
                    fIn("dscale", "Detail scale", 1f), fIn("phase", "Phase offset", 0f),
                ),
                listOf(fOut("fac", "Fac"), cOut("color", "Color")),
                listOf(
                    choice("type", "Type", 0, "Bands", "Rings"), choice("dir", "Direction", 0, "X", "Y", "Diagonal"),
                    choice("profile", "Profile", 0, "Sine", "Saw", "Triangle"), count("loops", "Loops", 0, -8, 8),
                ),
                zero = listOf("distort"),
            ) {
                val p = vscale(v("vector"), f("scale"))
                var n = if (prop("type") == 1) ir.mul(len(ir.vec(p.x, p.y)), c(20f)) else when (prop("dir")) {
                    1 -> ir.mul(p.y, c(20f))
                    2 -> ir.mul(ir.add(p.x, p.y), c(10f))
                    else -> ir.mul(p.x, c(20f))
                }
                if (!off("distort")) {
                    val ds = f("dscale")
                    val fb = fbm(ir.mul(p.x, ds), ir.mul(p.y, ds), 2, c(0.5f), c(2f), ir.add(seed, c(5f)))
                    n = ir.add(n, ir.mul(f("distort"), ir.sub(ir.mul(fb, c(2f)), c(1f))))
                }
                n = ir.add(n, f("phase"))
                val loops = prop("loops")
                if (loops != 0) n = ir.sub(n, ir.mul(c(TAU * loops), time))
                val fac = when (prop("profile")) {
                    1 -> ir.fract(ir.div(n, c(TAU)))
                    2 -> { val q = ir.div(n, c(TAU)); ir.mul(ir.abs(ir.sub(q, ir.floor(ir.add(q, c(0.5f))))), c(2f)) }
                    else -> ir.add(c(0.5f), ir.mul(c(0.5f), ir.sin(ir.sub(n, c(Math.PI.toFloat() / 2f)))))
                }
                outF("fac") { fac }
                out("color") { gray(fac) }
            },
            NodeDef(
                "gradient", "Gradient texture", NodeCat.TEXTURE, "A ramp from 0 to 1 along the vector (as Blender's: linear goes along x from 0 to 1 of UV).",
                listOf(vIn("vector", "Vector", implicit = Implicit.UV)),
                listOf(fOut("fac", "Fac"), cOut("color", "Color")),
                listOf(choice("type", "Type", 0, "Linear", "Quadratic", "Easing", "Diagonal", "Spherical", "Quadratic sphere", "Radial")),
            ) {
                val p = v("vector")
                val g = when (prop("type")) {
                    1 -> { val q = ir.max(p.x, c(0f)); ir.mul(q, q) }
                    2 -> { val r = ir.clamp01(p.x); val t = ir.mul(r, r); ir.sub(ir.mul(c(3f), t), ir.mul(c(2f), ir.mul(t, r))) }
                    3 -> ir.mul(ir.add(p.x, p.y), c(0.5f))
                    4 -> ir.max(ir.sub(c(1f), len(p)), c(0f))
                    5 -> { val q = ir.max(ir.sub(c(1f), len(p)), c(0f)); ir.mul(q, q) }
                    6 -> ir.add(ir.div(ir.op(Op.ATAN2, p.y, p.x), c(TAU)), c(0.5f))
                    else -> p.x
                }
                val fac = ir.clamp01(g)
                outF("fac") { fac }
                out("color") { gray(fac) }
            },
            NodeDef(
                "checker", "Checker texture", NodeCat.TEXTURE, "A checkerboard of two colors.",
                listOf(vIn("vector", "Vector", implicit = Implicit.UV), cIn("color1", "Color 1", 0xFFCCCCCC), cIn("color2", "Color 2", 0xFF333333), fIn("scale", "Scale", 5f, 0f, 1000f, 0.1f)),
                listOf(cOut("color", "Color"), fOut("fac", "Fac"), vOut("tile_uv", "Tile UV"), vOut("tile", "Tile")),
            ) {
                val p = vscale(v("vector"), f("scale"))
                val fac = ir.sub(c(1f), ir.mod(ir.add(ir.floor(p.x), ir.floor(p.y)), c(2f)))
                outF("fac") { fac }
                // inside each square 0..1, and which square it is
                out("tile_uv") { ir.vec(ir.fract(p.x), ir.fract(p.y)) }
                out("tile") { ir.vec(ir.floor(p.x), ir.floor(p.y)) }
                out("color") { lerpC(col("color2"), col("color1"), fac) }
            },
            NodeDef(
                "brick", "Brick texture", NodeCat.TEXTURE, "Rows of bricks with mortar; each brick a random mix of the two colors.",
                listOf(
                    vIn("vector", "Vector", implicit = Implicit.UV), cIn("color1", "Color 1", 0xFFB5543C), cIn("color2", "Color 2", 0xFF8A3A2A),
                    cIn("mortar", "Mortar", 0xFFD9D2C5), fIn("scale", "Scale", 5f, 0f, 1000f, 0.1f), fIn("msize", "Mortar size", 0.02f, 0f, 0.125f),
                    fIn("offset", "Offset", 0.5f, 0f, 1f), fIn("bw", "Brick width", 0.5f, 0.01f, 100f), fIn("rh", "Row height", 0.25f, 0.01f, 100f),
                ),
                listOf(cOut("color", "Color"), fOut("fac", "Fac"), vOut("brick_uv", "Brick UV"), vOut("brick", "Brick")),
            ) {
                val p = vscale(v("vector"), f("scale"))
                val rh = f("rh"); val bw = f("bw")
                val row = ir.floor(ir.div(p.y, rh))
                val x = ir.add(p.x, ir.mul(ir.mul(f("offset"), bw), ir.mod(row, c(2f))))
                val col = ir.floor(ir.div(x, bw))
                val fx = ir.sub(x, ir.mul(col, bw)); val fy = ir.sub(p.y, ir.mul(row, rh))
                val d = ir.min(ir.min(fx, ir.sub(bw, fx)), ir.min(fy, ir.sub(rh, fy)))
                val mortar = ir.lt(d, f("msize"))
                outF("fac") { mortar }
                // inside each brick 0..1, and which brick it is (column, row)
                out("brick_uv") { ir.vec(ir.div(fx, bw), ir.div(fy, rh)) }
                out("brick") { ir.vec(col, row) }
                out("color") { lerpC(lerpC(col("color1"), col("color2"), ir.hash(col, row, seed)), col("mortar"), mortar) }
            },
            NodeDef(
                "magic", "Magic texture", NodeCat.TEXTURE, "Swirly psychedelic colors (Depth: how many folds).",
                listOf(vIn("vector", "Vector", implicit = Implicit.OBJECT), fIn("scale", "Scale", 5f, 0f, 1000f, 0.1f), fIn("distort", "Distortion", 1f)),
                listOf(cOut("color", "Color"), fOut("fac", "Fac")),
                listOf(count("depth", "Depth", 2, 0, 10)),
            ) {
                val p = vscale(v("vector"), f("scale"))
                val d = f("distort")
                val zero = c(0f)
                fun s(a: Int) = ir.sin(a)
                fun co(a: Int) = ir.cos(a)
                fun sum(a: Int, b: Int, cc: Int) = ir.add(ir.add(a, b), cc)
                var x = s(ir.mul(sum(p.x, p.y, zero), c(5f)))
                var y = co(ir.mul(sum(ir.neg(p.x), p.y, zero), c(5f)))
                var z = ir.neg(co(ir.mul(sum(ir.neg(p.x), ir.neg(p.y), zero), c(5f))))
                val n = prop("depth")
                if (n > 0) {
                    x = ir.mul(x, d); y = ir.mul(y, d); z = ir.mul(z, d)
                    y = ir.mul(ir.neg(co(sum(x, ir.neg(y), z))), d)
                    if (n > 1) x = ir.mul(co(sum(x, ir.neg(y), ir.neg(z))), d)
                    if (n > 2) z = ir.mul(s(sum(ir.neg(x), ir.neg(y), ir.neg(z))), d)
                    if (n > 3) x = ir.mul(ir.neg(co(sum(ir.neg(x), y, ir.neg(z)))), d)
                    if (n > 4) y = ir.mul(ir.neg(s(sum(ir.neg(x), y, z))), d)
                    if (n > 5) y = ir.mul(ir.neg(co(sum(ir.neg(x), y, z))), d)
                    if (n > 6) x = ir.mul(co(sum(x, y, z)), d)
                    if (n > 7) z = ir.mul(s(sum(x, y, ir.neg(z))), d)
                    if (n > 8) x = ir.mul(ir.neg(co(sum(ir.neg(x), ir.neg(y), z))), d)
                    if (n > 9) y = ir.mul(ir.neg(s(sum(x, ir.neg(y), z))), d)
                }
                val d2 = ir.mul(d, c(2f))
                x = ir.div(x, d2); y = ir.div(y, d2); z = ir.div(z, d2)
                val r = ir.sub(c(0.5f), x); val g = ir.sub(c(0.5f), y); val bb = ir.sub(c(0.5f), z)
                out("color") { rgba(r, g, bb, c(1f)) }
                outF("fac") { ir.div(sum(r, g, bb), c(3f)) }
            },
            NodeDef(
                "white_noise", "White noise", NodeCat.TEXTURE, "A random value for every point of the vector (snap the vector for blocks).",
                listOf(vIn("vector", "Vector", implicit = Implicit.OBJECT), fIn("seed", "Seed", 0f, 0f, 1000f, 1f)),
                listOf(fOut("value", "Value"), cOut("color", "Color"), vOut("vector", "Vector")),
            ) {
                val p = v("vector")
                val qx = ir.floor(ir.mul(p.x, c(4096f))); val qy = ir.floor(ir.mul(p.y, c(4096f)))
                val s = ir.add(seed, ir.mul(f("seed"), c(13f)))
                outF("value") { ir.hash(qx, qy, s) }
                out("color") { rgba(ir.hash(qx, qy, s), ir.hash(qx, qy, ir.add(s, c(1f))), ir.hash(qx, qy, ir.add(s, c(2f))), c(1f)) }
                // a random direction per point (-1..1)
                out("vector") {
                    fun ch(k: Float) = ir.sub(ir.mul(ir.hash(qx, qy, ir.add(s, c(k))), c(2f)), c(1f))
                    ir.vec(ch(0f), ch(1f), ch(2f))
                }
            },
            NodeDef(
                "sample", "Sample image", NodeCat.TEXTURE, "Reads an image at the vector's place (UV: 0..1 over the element's box; move or scale the vector to move the image).",
                listOf(iIn(), vIn("vector", "Vector", implicit = Implicit.UV)),
                listOf(cOut("color", "Color"), fOut("alpha", "Alpha")),
                listOf(choice("interp", "Interpolation", 0, "Linear", "Closest"), choice("ext", "Extension", 0, "Clip", "Extend", "Repeat", "Mirror")),
            ) {
                val im = img("image")
                val p = v("vector")
                val (x, y) = uvToImg(im, p.x, p.y)
                val s = sample(im, x, y, prop("ext"), prop("interp") == 1)
                out("color") { s }
                outF("alpha") { s.w }
            },
        )
    }
}
