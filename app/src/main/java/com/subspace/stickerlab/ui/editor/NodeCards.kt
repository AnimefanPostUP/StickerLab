package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.toggleMark
import com.subspace.stickerlab.ui.common.propTap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.Implicit
import com.subspace.stickerlab.anim.NodeDef
import com.subspace.stickerlab.anim.MathStack
import com.subspace.stickerlab.data.NodeSides
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.Prop
import com.subspace.stickerlab.anim.ST
import com.subspace.stickerlab.anim.Sock
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.Gradients
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.ui.common.LocalPropHost
import com.subspace.stickerlab.ui.common.NumberEntryDialog
import com.subspace.stickerlab.ui.common.detectSliderDrags
import com.subspace.stickerlab.ui.common.SliderKind
import com.subspace.stickerlab.ui.common.SliderLook
import com.subspace.stickerlab.ui.common.drawSliderBar
import com.subspace.stickerlab.ui.common.whole
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.draw.drawWithContent
import com.subspace.stickerlab.ui.common.SliderTrack
import com.subspace.stickerlab.ui.common.Tracks
import com.subspace.stickerlab.ui.common.sliderKindOf
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import kotlin.math.roundToInt

/**
 * Where everything of a node card is, in canvas dp: rows of fixed heights (header, settings, the
 * extra row of the color ramp / picture, outputs, inputs), so the editor knows where every socket
 * is without measuring.
 */
internal class NodeLayout(
    val n: GNode, val def: NodeDef?, val props: List<Prop>, val extra: Boolean, val outs: List<Sock>, val ins: List<Sock>,
    /** Inputs with a wire in (the Math stack's rows depend on them). */
    val wired: Set<String> = emptySet(),
    /** Every number a one-bar row, its name and value inside ([SliderLook]); else rows of name over track, and the bank. */
    val compact: Boolean = SliderLook.compact,
    /** The Mask node: where its mask is from. */
    val from: Int = 0,
) {
    /** A junction (Reroute: a dot) or a Jump (a one-row pill): its sockets at its middle height. */
    val pill = n.type == NodeLib.REROUTE || n.type == NodeGraph.JUMP_IN || n.type == NodeGraph.JUMP_OUT
    val stack = n.type == NodeLib.EFFECTS
    /** The Math node: a stack of operations ([MathRow]s under its in / out row). */
    val mstack = n.type in MathStack.TYPES && def != null
    /** The Motions node: its motions listed under its sockets ([MotionList]). */
    val mostack = n.type == com.subspace.stickerlab.anim.MotionNodes.STACK

    /** Its picture is inside the card, under its settings, not over it: the nodes that bring a picture in, and the grab write. */
    val pic = NodePics.on && n.type in PICS

    /** The Mask node: its rows in two sections, mask source and mask target ([maskRows]). */
    val masked = n.type == com.subspace.stickerlab.data.Masks.NODE && def != null

    /** Min / max inputs shown as one range slider with two handles ([RANGE_PAIRS]), both shown. */
    val pairs: List<Pair<Sock, Sock>> = RANGE_PAIRS[n.type].orEmpty().mapNotNull { (a, b) ->
        val sa = ins.firstOrNull { it.key == a && it.type == ST.FLOAT }; val sb = ins.firstOrNull { it.key == b && it.type == ST.FLOAT }
        if (sa != null && sb != null) sa to sb else null
    }
    private val paired = pairs.flatMap { listOf(it.first.key, it.second.key) }.toSet()
    // (an Effects node's driven values: rows beside its image, see [side])
    private val numbers = if (mstack || stack || masked) emptyList() else ins.filter { it.type == ST.FLOAT && it.key !in paired }
    /**
     * Few numbers alone in a row of the bank (1 or 2 left over after its full rows of [COLS]):
     * those go horizontal, the bank keeps full rows. Under [MIN_BANK] numbers all are horizontal.
     */
    private val loose = when {
        compact || numbers.size < MIN_BANK -> numbers.size
        numbers.size % COLS in 1..2 -> numbers.size % COLS
        else -> 0
    }
    /** Number inputs: vertical slider columns ([COLS] a row), their sockets on the left edge. */
    val sliders = numbers.drop(loose)
    /** Few numbers: horizontal slider rows (a bank would take more room than it saves). */
    val hsliders = numbers.take(loose)
    /** Vectors to type in (x and y): full rows under the sliders. */
    val wide = ins.filter { it.type == ST.VECTOR && it.implicit == Implicit.NONE }
    /** The most fields a vector's row on the card has (unlinked, not set as one number). */
    private val fields = ins.filter { it.type == ST.VECTOR && it.implicit == Implicit.NONE && !isSingle(n, it) }.maxOfOrNull { com.subspace.stickerlab.anim.NodeWidths.set(n, it.key) } ?: 2
    /** The other inputs (images, colors, implicit vectors…): beside the outputs, under the settings. */
    val side = if (masked) emptyList()
        else if (mstack) ins.filter { it.key == "a" }
        // an Effects node: its image; its driven values too unless they sit at their sliders in the list
        else if (stack) (if (NodeStack.socketsInList(n)) ins.filter { !NodeStack.isDriveSock(it.key) } else ins)
        else ins.filter { it.type != ST.FLOAT && !(it.type == ST.VECTOR && it.implicit == Implicit.NONE) }

    val w = when (n.type) {
        NodeLib.REROUTE -> DOT; NodeGraph.JUMP_IN, NodeGraph.JUMP_OUT -> JUMP_W; NodeLib.VIEWER -> 112f; NodeLib.EFFECTS -> NodeStack.W
        MathStack.TYPE -> if (mstack) MATH_W else fitWidth()
        MathStack.VTYPE -> if (mstack) (if (fields > 3) VMATH4_W else VMATH_W) else fitWidth()
        com.subspace.stickerlab.anim.MotionNodes.STACK -> NodeMotion.W
        else -> fitWidth()
    }

    /** As narrow as what the card holds lets it be: its title, settings beside its outputs, slider columns, vectors. */
    private fun fitWidth(): Float {
        val most = if (fields > 3) FIELDS4_W else 240f
        // (the Output's title bar has the effect's switch)
        val title = (if (n.type == NodeLib.OUTPUT) 96f else 64f) + n.title(def?.label ?: n.type).length * 6.4f
        val outW = if (outs.isEmpty()) 0f else 26f + (outs.maxOfOrNull { it.label.length * 6.2f + if (it.key == "alpha" && def?.prop(NodeLib.CARRY) != null) 15f else 0f } ?: 0f)
        val leftW = when {
            props.any { it.options.isNotEmpty() } || extra -> 104f
            props.isNotEmpty() -> 96f
            side.isNotEmpty() -> 34f + (side.maxOfOrNull { it.label.length } ?: 0) * 6f + (if (side.any { it.type == ST.COLOR }) 84f else 0f)
            else -> 0f
        }.let { if (pic) maxOf(it, PIC + 12f) else it }
        val bank = if (sliders.isEmpty()) 0f else 2 * BANK_PAD + COL_W * sliders.size.coerceAtMost(COLS)
        val rows = if (hsliders.isEmpty() && pairs.isEmpty()) 0f else if (!compact) 136f
            // the name and value beside each other in the bar (a whole number: its − and + too)
            else maxOf(140f, hsliders.maxOfOrNull { 80f + it.label.length * 5.4f + (if (isInt(n, it)) 38f else 0f) } ?: 0f)
        val vectors = if (wide.isEmpty()) 0f else when (fields) { 4 -> FIELDS4_W; 3 -> 216f; else -> 176f }
        val picker = if (hasNodePicker(n)) 224f else if (hasCurve(n)) 224f else 0f
        return maxOf(if (masked) 176f else MIN_W, title, leftW + outW + 10f, bank, rows, vectors, picker).coerceAtMost(most)
    }

    /** The settings in their rows: all toggles together as buttons, where the first of them was. */
    val propRows: List<List<Prop>> = props.filter { it.toggle }.let { toggles ->
        // short names go three to a row, longer ones two
        val perRow = if (toggles.all { it.label.length <= 8 }) 3 else 2
        props.flatMap { p -> if (!p.toggle) listOf(listOf(p)) else if (p === toggles.first()) toggles.chunked(perRow) else emptyList() }
    }

    /** The node's own outputs, in the box at the top; the others sit at a stack's operations / effects ([NodeLib.isItemOut]). */
    val boxOuts = outs.filter { !NodeLib.isItemOut(it.key) }

    /** The top section: the settings and side inputs (left) in the rows of the outputs (right, in a box). */
    val leftH = (if (masked) 0 else propRows.size) * PROP + (if (extra) PROP else 0f) + side.size * ROW + (if (pic) PIC + 4f else 0f)
    val outsH = if (boxOuts.isEmpty()) 0f else boxOuts.size * ROW + 2 * BOX_PAD
    val topH = if (leftH == 0f && outsH == 0f) 0f else maxOf(leftH, outsH) + 2 * SEC_PAD
    val hTop = HEAD + topH
    /** A horizontal slider's row and a range slider's height. */
    val hrow = if (compact) BAR_ROW else HROW
    val pairRow = if (compact) BAR_PAIR else PAIR_H
    val hH = if (hsliders.isEmpty()) 0f else hsliders.size * hrow + H_GAP
    /** Where the range sliders start, and their height. */
    val pairTop = hTop + hH
    val pairH = pairs.size * pairRow
    val bankTop = pairTop + pairH
    val bankRows = (sliders.size + COLS - 1) / COLS
    val bankH = if (sliders.isEmpty()) 0f else bankRows * CELL + 2 * BANK_PAD
    val wideTop = bankTop + bankH
    /** Where an Effects node's list starts. */
    val listTop = wideTop + wide.size * ROW

    /**
     * The Math stack's rows from [listTop]: each operation's bar (its first extra input in it while
     * nothing is linked there) and rows for its other inputs, compact until something is linked.
     */
    val mrows: List<MathRow> = if (!mstack) emptyList() else buildList {
        var y = listTop + M_PAD
        val shown = ins.map { it.key }.toSet()
        for (st in MathStack.steps(n)) {
            val x = MathStack.sfx(st)
            val extra = MathStack.extraKeys(n.type).map { it + x }.filter { it in shown }
            // the first extra input sits in the bar, its socket level with it: linked (its name), a number,
            // or a vector set as one number (vector stacks' operations start so); a vector set as x / y gets a row
            val inline = extra.firstOrNull()?.takeIf { k ->
                val s = ins.firstOrNull { it.key == k }
                k in wired || s?.type == ST.FLOAT || (s != null && isSingle(n, s))
            }
            add(MathRow(st, null, inline, y, STEP_H)); y += STEP_H
            for (k in extra) if (k != inline) {
                val hh = ins.firstOrNull { it.key == k }.let { s -> if (k in wired || s == null || (s.type != ST.FLOAT && !isSingle(n, s))) ROW else CROW }
                add(MathRow(st, k, null, y, hh)); y += hh
            }
        }
    }
    private val mathH = if (!mstack) 0f else (mrows.lastOrNull()?.let { it.top + it.h } ?: (listTop + M_PAD)) - listTop + ADD_H

    val maskRows: List<MaskRow> = if (!masked) emptyList() else buildList {
        var y = listTop
        fun row(kind: Char, key: String, h: Float) { add(MaskRow(kind, key, y, h)); y += h }
        fun input(k: String) { if (ins.any { it.key == k }) row('i', k, ROW) }
        row('h', "Mask source", SEC_HEAD)
        row('p', "from", PROP)
        if (from != 0) row('k', if (from == 2) "trail" else "shape", PROP + 6f)
        input("mask"); input("size"); input("turn")
        row('p', "by", PROP); row('p', "keep", PROP); row('p', "hard", PROP)
        input("level"); input("soft")
        row('h', "Mask target", SEC_HEAD)
        input("color"); input("amount")
        row('p', "over", PROP)
        input("under")
    }
    private val maskH = maskRows.lastOrNull()?.let { it.top + it.h - listTop } ?: 0f

    val h = when {
        n.type == NodeLib.REROUTE -> DOT
        pill -> PILL
        n.collapsed -> HEAD
        stack -> listTop + NodeStack.listHeight(n) + FOOT
        mstack -> listTop + mathH + FOOT
        mostack -> listTop + NodeMotion.listHeight(n) + FOOT
        hasNodePicker(n) -> listTop + NODE_PICKER_H + FOOT
        hasCurve(n) -> listTop + CURVE_H + (if (n.type == com.subspace.stickerlab.anim.EffectNodes.RGB_CURVES) CURVE_PICK_H else 0f) + FOOT
        masked -> listTop + maskH + FOOT
        else -> listTop + FOOT
    }

    /** Slider [i]'s column (in its row of the bank): its left x and its row's top y (card dp). */
    fun column(i: Int): Offset {
        val r = i / COLS; val c = i % COLS
        val inRow = (sliders.size - r * COLS).coerceAtMost(COLS)
        val x0 = (w - inRow * COL_W) / 2
        return Offset(x0 + c * COL_W, bankTop + BANK_PAD + r * CELL)
    }

    /** Slider [i]'s socket height (card dp): its row's sockets spread down the tracks, in column order. */
    fun sliderY(i: Int): Float {
        val r = i / COLS; val c = i % COLS
        val inRow = (sliders.size - r * COLS).coerceAtMost(COLS)
        val t0 = bankTop + BANK_PAD + r * CELL + VAL_H + GAP
        return if (inRow == 1) t0 + TRACK / 2 else t0 + SOCK0 + c * (TRACK - 2 * SOCK0) / (inRow - 1)
    }

    /** What the edges hold ([NodeSides]): the inputs' edge, their extra edge, the outputs' extra edge. */
    private val sideStr = NodeSides.of(n)
    val inSide = if (pill) NodeSides.LEFT else NodeSides.inSides(sideStr)[0]
    val altIn: Int? = if (pill) null else NodeSides.inSides(sideStr).getOrNull(1)
    val altOut: Int? = if (pill) null else NodeSides.outAlt(sideStr)
    /** Sockets off the usual edges (extra ones, or the inputs moved off the left). */
    val ports = altIn != null || altOut != null || inSide != NodeSides.LEFT
    /** Something sits on the top edge (the preview picture goes higher). */
    val topUsed = inSide == NodeSides.TOP || altIn == NodeSides.TOP || altOut == NodeSides.TOP

    /** Socket [i] of [count] spread along the top or bottom edge. */
    private fun edge(side: Int, i: Int, count: Int) = Offset(n.x + w * (i + 1) / (count + 1), if (side == NodeSides.TOP) n.y else n.y + h)

    /** Input [key]'s extra socket (null: none). */
    fun topInPos(key: String): Offset? {
        val side = altIn ?: return null
        val i = ins.indexOfFirst { it.key == key }.takeIf { it >= 0 } ?: return null
        return edge(side, i, ins.size)
    }

    /** Output [key]'s extra socket (null: none): on the top or bottom edge, or the left one level with it. */
    fun bottomOutPos(key: String): Offset? {
        val side = altOut ?: return null
        val i = boxOuts.indexOfFirst { it.key == key }.takeIf { it >= 0 } ?: return null
        if (side == NodeSides.LEFT) return outPos(key)?.let { Offset(n.x, it.y) }
        return edge(side, i, boxOuts.size)
    }

    /** Output [key]'s socket is on the card now (an effect's is not while its bar is scrolled out of the list). */
    fun outShown(key: String) = !stack || n.collapsed || !NodeLib.isItemOut(key) || NodeStack.sockY(n, NodeStack.barKey(NodeLib.outItem(key)), false) != null

    fun outPos(key: String): Offset? {
        if (pill) return if (outs.any { it.key == key }) Offset(n.x + w, n.y + h / 2) else null
        if (n.collapsed) return if (outs.any { it.key == key }) Offset(n.x + w, n.y + HEAD / 2) else null
        if (NodeLib.isItemOut(key) && outs.any { it.key == key }) {
            val item = NodeLib.outItem(key)
            // an operation's: level with its bar; an effect's: with its bar in the list (scrolled away: at the list's edge)
            if (mstack) return mrows.firstOrNull { it.step == item && it.key == null }?.let { Offset(n.x + w, n.y + it.top + it.h / 2) }
            return NodeStack.sockY(n, NodeStack.barKey(item), true)?.let { Offset(n.x + w, n.y + listTop + it) }
        }
        val i = boxOuts.indexOfFirst { it.key == key }.takeIf { it >= 0 } ?: return null
        return Offset(n.x + w, n.y + HEAD + SEC_PAD + BOX_PAD + i * ROW + ROW / 2)
    }

    fun inPos(key: String): Offset? {
        if (pill) return if (ins.any { it.key == key }) Offset(n.x, n.y + h / 2) else null
        if (inSide != NodeSides.LEFT) return ins.indexOfFirst { it.key == key }.takeIf { it >= 0 }?.let { edge(inSide, it, ins.size) }
        if (n.collapsed) return if (ins.any { it.key == key }) Offset(n.x, n.y + HEAD / 2) else null
        // an Effects node's driven value: level with its slider in the list. Not shown there (its effect
        // folded, another category picked): no socket, unless a wire is in it (that ends at the effect's bar)
        if (stack && NodeStack.isDriveSock(key) && side.none { it.key == key } && ins.any { it.key == key }) {
            val y = NodeStack.sockY(n, key, key in wired) ?: return null
            return Offset(n.x, n.y + listTop + y)
        }
        side.indexOfFirst { it.key == key }.takeIf { it >= 0 }?.let { j ->
            return Offset(n.x, n.y + HEAD + SEC_PAD + propRows.size * PROP + (if (extra) PROP else 0f) + j * ROW + ROW / 2)
        }
        sliders.indexOfFirst { it.key == key }.takeIf { it >= 0 }?.let { return Offset(n.x, n.y + sliderY(it)) }
        // a horizontal slider's socket: at its track
        hsliders.indexOfFirst { it.key == key }.takeIf { it >= 0 }?.let { return Offset(n.x, n.y + hTop + it * hrow + H_GAP + (if (compact) (BAR_ROW - H_GAP) / 2 else HVAL + H_GAP + HTRACK / 2)) }
        // a range slider: min's socket in its upper half, max's in its lower half
        pairs.indexOfFirst { it.first.key == key || it.second.key == key }.takeIf { it >= 0 }?.let { j ->
            val upper = pairs[j].first.key == key
            return Offset(n.x, n.y + pairTop + j * pairRow + (if (upper) pairRow / 4 else pairRow * 3 / 4))
        }
        wide.indexOfFirst { it.key == key }.takeIf { it >= 0 }?.let { return Offset(n.x, n.y + wideTop + it * ROW + ROW / 2) }
        maskRows.firstOrNull { it.kind == 'i' && it.key == key }?.let { return Offset(n.x, n.y + it.top + it.h / 2) }
        mrows.firstOrNull { it.key == key || it.inline == key }?.let { return Offset(n.x, n.y + it.top + it.h / 2) }
        return null
    }

    /**
     * The field of input [key] (canvas dp), to mark it under a held wire. Null: none level with its
     * socket (a folded card, sockets off the left edge, an effect's setting in a stack's list).
     */
    fun fieldRect(key: String): Rect? {
        if (pill || n.collapsed || n.type == NodeLib.REROUTE || inSide != NodeSides.LEFT || (stack && NodeStack.isDriveSock(key))) return null
        fun box(x: Float, y: Float, w: Float, h: Float) = Rect(n.x + x, n.y + y, n.x + x + w, n.y + y + h)
        sliders.indexOfFirst { it.key == key }.takeIf { it >= 0 }?.let { val c = column(it); return box(c.x, c.y, COL_W, CELL) }
        val y = (inPos(key) ?: return null).y - n.y
        // beside the outputs' box
        if (side.any { it.key == key }) {
            val outW = if (boxOuts.isEmpty()) 0f else 22f + boxOuts.maxOf { it.label.length } * 6.2f
            return box(4f, y - ROW / 2 + 1f, w - 8f - outW, ROW - 2f)
        }
        val h = when {
            hsliders.any { it.key == key } -> if (compact) BAR_ROW - 2f else HTRACK + 4f
            pairs.any { it.first.key == key || it.second.key == key } -> pairRow / 2
            else -> maskRows.firstOrNull { it.kind == 'i' && it.key == key }?.h ?: mrows.firstOrNull { it.key == key || it.inline == key }?.h ?: (ROW - 2f)
        }
        return box(4f, y - h / 2, w - 8f, h)
    }

    companion object {
        const val HEAD = 28f
        const val ROW = 24f
        const val PROP = 28f
        /** A section's title bar (the Mask node). */
        const val SEC_HEAD = 20f
        const val FOOT = 6f
        /** The nodes with their picture inside the card ([pic]), and its edge. */
        val PICS = setOf(com.subspace.stickerlab.anim.SourceNodes.SOURCE, NodeLib.PICTURE, "element", com.subspace.stickerlab.data.Grabs.STORE, com.subspace.stickerlab.data.Grabs.READ)
        const val PIC = 48f
        /** A junction dot's size. */
        const val DOT = 18f
        /** A Jump's height and width. */
        const val PILL = 24f
        const val JUMP_W = 104f
        /** The top section's padding, the outputs box's padding. */
        const val SEC_PAD = 4f
        const val BOX_PAD = 3f
        /** The slider bank: columns a row, a column's width, padding. */
        const val COLS = 4
        const val COL_W = 46f
        const val BANK_PAD = 6f
        /** A slider column: its value, gaps, track and label (and the space under it). */
        const val VAL_H = 14f
        const val GAP = 3f
        const val TRACK = 84f
        const val LABEL_H = 13f
        const val CELL = VAL_H + GAP + TRACK + GAP + LABEL_H + 4f
        /** The first / last socket's distance from its track's ends. */
        const val SOCK0 = 10f
        /** From this many numbers on, a bank of vertical sliders; fewer: horizontal rows. */
        const val MIN_BANK = 3
        /** A horizontal slider row: the gaps, its name / value line, its track. */
        const val H_GAP = 3f
        const val HVAL = 12f
        const val HTRACK = 13f
        const val HROW = H_GAP + HVAL + H_GAP + HTRACK + 1f
        /** Compact: a slider's row (the gap over it and its bar), a range slider's. */
        const val BAR_ROW = 25f
        const val BAR_PAIR = 40f
        /** A range slider's height: room for its two sockets a row apart. */
        const val PAIR_H = 2 * ROW
        /** Inputs shown as one range slider (min, max) by node type. */
        val RANGE_PAIRS = mapOf("map_range" to listOf("fmin" to "fmax", "tmin" to "tmax"), com.subspace.stickerlab.anim.NodeRanges.TYPE to listOf("lo" to "hi", "tmin" to "tmax"))
        /** The narrowest a card gets. */
        const val MIN_W = 128f
        /** The Math stack: its width, an operation's bar, a compact (unlinked) input row, the add row, the list's top gap. */
        const val MATH_W = 212f
        const val VMATH_W = 248f
        /** With vectors of 4 fields: a Vector math card's width, another card's. */
        const val VMATH4_W = 284f
        const val FIELDS4_W = 268f
        const val STEP_H = 28f
        const val CROW = 21f
        const val ADD_H = 30f
        const val M_PAD = 4f

        fun of(n: GNode, prop: (String, String) -> Int): NodeLayout = of(n, prop, null)

        fun of(n: GNode, prop: (String, String) -> Int, wired: ((String) -> Boolean)?): NodeLayout = of(n, prop, wired, 2)

        /** [wired]: input key has a wire in (null: none has); [swizzle]: how many values a Swizzle node shows. */
        fun of(n: GNode, prop: (String, String) -> Int, wired: ((String) -> Boolean)?, swizzle: Int): NodeLayout {
            val def = NodeLib.of(n) ?: return NodeLayout(n, null, emptyList(), false, emptyList(), emptyList())
            // the Math stack's settings are on its operations' bars
            val props = if (n.type in MathStack.TYPES) emptyList() else def.props.filter { !((def.id == NodeLib.COLOR_RAMP || def.id == com.subspace.stickerlab.anim.FloatCurve.TYPE || def.id == com.subspace.stickerlab.anim.EffectNodes.RGB_CURVES) && (it.key == "n" || it.key.endsWith("_n") || it.key.endsWith("types") || it.key.endsWith("falls") || it.key.endsWith("falls2"))) }
                // (a Source is picked as a whole: [SourceRow])
                .filter { def.id != com.subspace.stickerlab.anim.SourceNodes.SOURCE }
                // (the alpha in the color: a switch at the Alpha output)
                .filter { it.key != NodeLib.CARRY }
                // (whose curve is shown: buttons over it)
                .filter { def.id != com.subspace.stickerlab.anim.EffectNodes.RGB_CURVES || it.key != "channel" }
                .filter { def.id != com.subspace.stickerlab.anim.ExtraNodes.SWIZZLE || VEC_PARTS.indexOf(it.key) < swizzle }
                // (with all drawn before it, the layers below are in the picture already)
                .filter { def.id != com.subspace.stickerlab.data.Grabs.STORE || it.key != com.subspace.stickerlab.data.Grabs.BELOW || prop(n.id, com.subspace.stickerlab.data.Grabs.FROM) != com.subspace.stickerlab.data.Grabs.FROM_ALL }
                // (how the element is cut into layers: only with a Depth shift linked)
                .filter { def.id != NodeLib.OUTPUT || it.key == "blend" || wired?.invoke("depth") == true }
            val extra = def.id in com.subspace.stickerlab.anim.SourceNodes.TYPES || def.id == NodeLib.COLOR_RAMP || def.id == NodeLib.PICTURE || def.id == com.subspace.stickerlab.data.Grabs.STORE || def.id == com.subspace.stickerlab.data.Grabs.READ || def.id == NodeLib.BUFFER_WRITE || def.id == NodeLib.BUFFER_READ || def.id == com.subspace.stickerlab.anim.ShaderNode.TYPE || def.id == com.subspace.stickerlab.anim.CodeFn.TYPE || def.id in com.subspace.stickerlab.anim.DataNodes.REF_TYPES
            // an Effects node: a socket for every number value; with the inputs off the left edge only the wired ones show
            val ins = def.visibleInputs { k -> prop(n.id, k) }.let { all ->
                if (n.type == NodeLib.EFFECTS && !NodeStack.socketsInList(n)) all.filter { !NodeStack.isDriveSock(it.key) || wired?.invoke(it.key) == true } else all
            }
            val w = if (n.type in MathStack.TYPES || n.type == NodeLib.EFFECTS) ins.filter { wired?.invoke(it.key) == true }.map { it.key }.toSet() else emptySet()
            return NodeLayout(n, def, props, extra, def.outs, ins, w, from = if (n.type == com.subspace.stickerlab.data.Masks.NODE) prop(n.id, "from") else 0)
        }
    }
}

/** A row of the Mask node: a section's title ('h'), a setting ('p'), an input ('i') or the texture pick ('k'). */
internal class MaskRow(val kind: Char, val key: String, val top: Float, val h: Float)

/** A row of the Math stack: operation [step]'s bar ([key] null; [inline]: the input in it) or its input [key]'s row. */
internal class MathRow(val step: String, val key: String?, val inline: String?, val top: Float, val h: Float)

/** Input [key] of [lay]'s node is linked on its other socket ([top]: this one is the top one). */
internal fun sideTaken(g: NodeGraph, lay: NodeLayout, key: String, top: Boolean): Boolean {
    val l = g.linkInto(lay.n.id, key) ?: return false
    return (l.inTop && lay.altIn != null) != top
}

/** An entry of a card's "…" menu (and the toolbar's actions window). */
internal class NodeAction(
    val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val tint: Color? = null, val on: Boolean = false, val enabled: Boolean = true,
    /** Its kind: a line goes between kinds ([ActionsMenu]). */
    val group: Int = 0,
    /** A small heading over its kind (on its first action, e.g. "Copy"). */
    val heading: String? = null,
    /** Set: a copy / paste row ([run] copies, this pastes), its label between the two buttons. */
    val paste: (() -> Unit)? = null,
    /** There is something to paste here. */
    val canPaste: Boolean = true,
    /** Shown as an icon only, in one row at the top of the panel, on one bar with those of its [group]. */
    val compact: Boolean = false,
    /** A small icon right of the panel's title (renaming it). */
    val inTitle: Boolean = false,
    /** A switch in the panel's header ([on]: switched on; [run] flips it). */
    val toggle: Boolean = false,
    /** Drawn by itself (full width, under the icon row) instead of as a button. */
    val custom: (@Composable () -> Unit)? = null,
    val run: () -> Unit,
)

/**
 * Opens a hover panel of actions over the node editor (as the Effects' menus): its title, the
 * actions (read again while it is open) and whether the clipboard shows under them.
 */
internal val LocalActionPanel = androidx.compose.runtime.compositionLocalOf<((title: String?, actions: () -> List<NodeAction>, clipboard: Boolean) -> Unit)?> { null }

/** Opens the small variant of that panel ([NodePropertyPopup]) of a card: its title, the button it is opened from (px in the window's root: it appears beside it) and actions. */
internal val LocalNodePopup = androidx.compose.runtime.compositionLocalOf<((title: String?, from: androidx.compose.ui.geometry.Rect?, actions: () -> List<NodeAction>) -> Unit)?> { null }

/** The nodes' pictures ([NodeThumbView.stills]) for the cards that show theirs inside ([NodeLayout.pic]). */
internal val LocalNodeStills = androidx.compose.runtime.compositionLocalOf<Map<String, androidx.compose.ui.graphics.ImageBitmap>> { emptyMap() }

/** Whether the nodes have pictures (Settings › Node previews): the cards with one inside make room for it. */
internal object NodePics { var on by mutableStateOf(true) }

/** A card's "…" button: a tap opens its [actions] in the small window ([LocalNodePopup]), held in the hover panel ([LocalActionPanel]); else a menu. */
@Composable
internal fun CardMenu(actions: () -> List<NodeAction>, tint: Color = Color.White, size: Int = 20, title: String? = null) {
    var open by remember { mutableStateOf(false) }
    val panel = LocalActionPanel.current
    val popup = LocalNodePopup.current
    val at = remember { ButtonPlace() }
    Box(at.mark) {
        androidx.compose.material3.Icon(
            Icons.Filled.MoreHoriz, if (popup != null) "Node options (hold: the whole panel)" else "Node options",
            Modifier.size(size.dp).clip(CircleShape).combinedClickable(
                onLongClick = if (popup != null && panel != null) ({ panel(title, actions, false) }) else null,
            ) { if (popup != null) popup(title, at.now(), actions) else if (panel != null) panel(title, actions, false) else open = true }.padding(2.dp), tint = tint.copy(alpha = 0.9f),
        )
        if (open) ActionsMenu(actions(), onDismiss = { open = false }, columns = 2)
    }
}

/**
 * [actions] as two rows of titled boxes: what is done with the node (icons with their names, a box
 * per [NodeAction.group]); under them the drawn ones (the sockets) beside copy / paste.
 */
@Composable
internal fun ActionsBody(actions0: List<NodeAction>, onDismiss: () -> Unit, columns: Int = 2) {
    // switches and renaming go in the header
    val actions = actions0.filter { !it.toggle && !it.inTitle }
    val icons = actions.filter { it.compact }
    val rows = actions.filter { it.paste != null }
    val customs = actions.filter { it.custom != null }
    val rest = actions.filter { !it.compact && it.paste == null && it.custom == null }
    Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (icons.isNotEmpty()) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((group, list) in icons.groupBy { it.group }) {
                val (title, tint) = when (group) {
                    10 -> "Arrange" to GROUP_COLOR
                    11 -> "Remove" to MaterialTheme.colorScheme.error
                    else -> "View" to Color(0xFFB69DF8)
                }
                ActionBox(title, tint, Modifier.weight(list.size.toFloat()).fillMaxHeight()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { for (a in list) LabeledAction(a, Modifier.weight(1f)) { onDismiss(); a.run() } }
                }
            }
        }
        // the sockets box keeps its size; copy / paste (and the number switches) fill the rest
        val sockets = customs.firstOrNull { it.label == "Sockets" }
        val others = customs.filter { it !== sockets }
        if (sockets != null || rows.isNotEmpty() || others.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (sockets != null) ActionBox(null, MaterialTheme.colorScheme.primary, Modifier.width(184.dp)) { sockets.custom?.invoke() }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (rows.isNotEmpty()) ActionBox("Copy · Paste", ACT_COPY, Modifier.fillMaxWidth()) { for (a in rows) CopyPasteRow(a, onDismiss, compact = true) }
                for (a in others) ActionBox(null, MaterialTheme.colorScheme.primary, Modifier.fillMaxWidth()) { a.custom?.invoke() }
            }
        }
        if (rest.isNotEmpty()) ActionBox(null, MaterialTheme.colorScheme.primary, Modifier.fillMaxWidth()) { ActionKinds(rest, onDismiss, columns) }
    }
}

/** A box of a kind of actions, its [title] in its [tint] over it. */
@Composable
internal fun ActionBox(title: String?, tint: Color, modifier: Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) = Column(
    modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerLowest)
        .border(1.dp, tint.copy(alpha = 0.4f), RoundedCornerShape(14.dp)).padding(4.dp),
) {
    if (title != null) Text(title.uppercase(), fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, maxLines = 1, color = tint, modifier = Modifier.padding(start = 4.dp, bottom = 3.dp))
    content()
}

/** An action as its icon over its name; lit while on. */
@Composable
internal fun LabeledAction(a: NodeAction, modifier: Modifier, onClick: () -> Unit) {
    val ink = (a.tint ?: MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = if (a.enabled) 1f else 0.38f)
    Column(
        modifier.height(52.dp).clip(RoundedCornerShape(10.dp))
            .background(ink.copy(alpha = if (a.on) 0.28f else 0.08f))
            .then(if (a.on) Modifier.border(1.5.dp, ink, RoundedCornerShape(10.dp)) else Modifier)
            .clickable(enabled = a.enabled, onClick = onClick).padding(horizontal = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        androidx.compose.material3.Icon(a.icon, null, Modifier.size(20.dp), tint = ink)
        Text(
            a.label, fontSize = 9.sp, lineHeight = 10.sp, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (a.enabled) 1f else 0.38f),
        )
    }
}

/** [actions] by kind, a line between kinds, a heading over a kind that has one. */
@Composable
private fun ActionKinds(actions: List<NodeAction>, onDismiss: () -> Unit, columns: Int) {
    val kinds = actions.groupBy { it.group }.toList()
    kinds.forEachIndexed { k, (_, list) ->
        if (k > 0) androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 3.dp, horizontal = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        list.firstOrNull()?.heading?.let {
            Text(it.uppercase(), fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp, top = 2.dp))
        }
        for (a in list.filter { it.paste != null }) CopyPasteRow(a, onDismiss)
        for (pair in list.filter { it.paste == null }.chunked(columns)) Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            for (a in pair) ActionCell(a, Modifier.weight(1f)) { onDismiss(); a.run() }
            repeat(columns - pair.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** [actions] as a menu (the Effects' hover windows look). */
@Composable
internal fun ActionsMenu(
    actions: List<NodeAction>, onDismiss: () -> Unit, header: (@Composable () -> Unit)? = null, footer: (@Composable () -> Unit)? = null,
    /** 2: short actions side by side, each kind ([NodeAction.group]) in its own rows. */
    columns: Int = 1,
) {
    DropdownMenu(true, onDismiss, modifier = Modifier.width(if (columns > 1) 232.dp else 248.dp)) {
        header?.invoke()
        val kinds = actions.groupBy { it.group }.toList()
        kinds.forEachIndexed { k, (_, list) ->
            // a line between the kinds of actions
            if (k > 0) androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 3.dp, horizontal = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            list.firstOrNull()?.heading?.let {
                Text(it.uppercase(), fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp, top = 2.dp))
            }
            // copy / paste rows: one full-width row each, the rest as before
            for (a in list.filter { it.paste != null }) CopyPasteRow(a, onDismiss)
            val plain = list.filter { it.paste == null }
            if (columns <= 1) for (a in plain) DropdownMenuItem(
                text = { Text(a.label, fontSize = 12.sp, fontWeight = FontWeight.Medium) },
                leadingIcon = { androidx.compose.material3.Icon(a.icon, null, Modifier.size(16.dp), tint = a.tint ?: MaterialTheme.colorScheme.onSurfaceVariant) },
                trailingIcon = if (a.on) ({ Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)) }) else null,
                enabled = a.enabled,
                onClick = { onDismiss(); a.run() },
                modifier = Modifier.height(36.dp),
            ) else for (pair in plain.chunked(columns)) Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                for (a in pair) ActionCell(a, Modifier.weight(1f)) { onDismiss(); a.run() }
                repeat(columns - pair.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        footer?.invoke()
    }
}

/** A copy / paste row of an [ActionsMenu]: copy on the left, the label in the middle, paste on the right. */
@Composable
private fun CopyPasteRow(a: NodeAction, onDismiss: () -> Unit, compact: Boolean = false) {
    val ink = a.tint ?: MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().height(34.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        @Composable
        fun side(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, enabled: Boolean, run: () -> Unit) = Box(
            Modifier.size(width = if (compact) 36.dp else 44.dp, height = 30.dp).clip(RoundedCornerShape(8.dp))
                .background(if (enabled) ink.copy(alpha = 0.14f) else Color.Transparent)
                .clickable(enabled = enabled) { onDismiss(); run() },
            contentAlignment = Alignment.Center,
        ) { androidx.compose.material3.Icon(icon, desc, Modifier.size(16.dp), tint = ink.copy(alpha = if (enabled) 1f else 0.3f)) }
        side(Icons.Filled.ContentCopy, "Copy ${a.label}", a.enabled, a.run)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(a.icon, null, Modifier.size(14.dp), tint = ink)
            Text(a.label, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp))
        }
        side(Icons.Filled.ContentPaste, "Paste ${a.label}", a.canPaste, a.paste ?: {})
    }
}

/** An icon-only action ([NodeAction.compact]): its name for accessibility, lit when on. */
@Composable
internal fun IconAction(a: NodeAction, modifier: Modifier, onClick: () -> Unit) {
    val ink = (a.tint ?: MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = if (a.enabled) 1f else 0.38f)
    Box(
        modifier.height(36.dp).clip(RoundedCornerShape(10.dp))
            .background(if (a.on) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else ink.copy(alpha = 0.1f))
            .clickable(enabled = a.enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { androidx.compose.material3.Icon(a.icon, a.label, Modifier.size(20.dp), tint = ink) }
}

/** One action of a 2-column [ActionsMenu]: its icon and short name (a dot: on). */
@Composable
private fun ActionCell(a: NodeAction, modifier: Modifier, onClick: () -> Unit) {
    val alpha = if (a.enabled) 1f else 0.38f
    Row(
        modifier.height(34.dp).clip(RoundedCornerShape(8.dp)).clickable(enabled = a.enabled, onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Icon(a.icon, null, Modifier.size(16.dp), tint = (a.tint ?: MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = alpha))
        Text(
            a.label, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha), modifier = Modifier.padding(start = 8.dp).weight(1f),
        )
        if (a.on) Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
    }
}

/** The canvas's wire type ([NodeGraph.lineStyle]): the cards take their corners from it. */
internal val LocalWireLook = androidx.compose.runtime.compositionLocalOf { NodeGraph.WIRE_ROUNDED }

/** Corners of a card or a part of it, as the wires turn: [base] dp with rounded wires, rounder with curved ones, square with straight ones. */
@Composable
internal fun nodeCorners(base: Float): RoundedCornerShape = RoundedCornerShape(
    when (LocalWireLook.current) { NodeGraph.WIRE_CURVED -> base * 2f; NodeGraph.WIRE_STRAIGHT -> 0f; else -> base }.dp,
)

/** The header's look: from the card's surface into the category color. */
@Composable
internal fun headerBrush(cat: Color, muted: Boolean): Brush = if (muted) Brush.horizontalGradient(listOf(Color(0xFF3A3A3A), Color.Gray)) else Brush.horizontalGradient(
    0f to MaterialTheme.colorScheme.surfaceContainer, 0.28f to MaterialTheme.colorScheme.surfaceContainerHigh, 1f to cat,
)

internal val headShadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.4f), Offset(0f, 1f), 2f)

/**
 * A socket: a dot of its type's color, a finger wide, at [lx], [ly] (card dp, its middle). Held
 * [SOCKET_GRAB] ms, then dragged: a wire (a quicker swipe pans the canvas instead); [onTap]
 * (outputs): preview it; [ring]: the output being previewed.
 */
@Composable
internal fun SocketDot(
    lx: Float, ly: Float, type: ST, ring: Boolean, keys: Any, onStart: () -> Unit, onMove: (Offset) -> Unit, onEnd: () -> Unit, onTap: (() -> Unit)? = null, visible: Boolean = true, dim: Boolean = false,
) {
    val density = LocalDensity.current.density
    val start by rememberUpdatedState(onStart)
    val mv by rememberUpdatedState(onMove)
    val end by rememberUpdatedState(onEnd)
    val tap by rememberUpdatedState(onTap)
    Box(
        // one gesture: held a moment, then past the touch slop a wire; sooner a pan of the canvas; else (let go) a tap
        Modifier.offset((lx - 12f).dp, (ly - 12f).dp).size(24.dp).claimsCanvas().pointerInput(keys) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val t0 = down.uptimeMillis
                val slop = viewConfiguration.touchSlop
                var dragging = false
                var pending = Offset.Zero
                var lifted = false
                // until it is a wire or a tap
                while (!dragging && !lifted) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    // a second finger anywhere on the canvas: a pan / zoom, not a wire
                    if (CanvasFingers.most > 1) break
                    if (!ch.pressed) { lifted = true; if (tap != null) ch.consume(); break }
                    val d = ch.positionChange()
                    if (d == Offset.Zero) continue
                    ch.consume()
                    pending += d
                    if (pending.getDistance() > slop) {
                        // moved off before it was grabbed: not a wire, the canvas pans with the finger
                        if (ch.uptimeMillis - t0 < SOCKET_GRAB) { CanvasFingers.claimed = false; break }
                        dragging = true; start(); mv(pending / density)
                    }
                }
                while (dragging) {
                    val ev = awaitPointerEvent()
                    // (the canvas has dropped the wire already)
                    if (CanvasFingers.most > 1) break
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) break
                    val d = ch.positionChange()
                    if (d == Offset.Zero) continue
                    ch.consume()
                    mv(d / density)
                }
                when {
                    dragging -> end()
                    lifted -> tap?.invoke()
                }
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        if (ring) Box(Modifier.size(17.dp).border(2.dp, Color.White, CircleShape))
        // dim: taken on its other socket (greyed out, takes no wire)
        if (visible) Box(
            Modifier.size(if (dim) 9.dp else 11.dp).clip(CircleShape).background(if (dim) Color.Gray.copy(alpha = 0.35f) else typeColor(type))
                .border(1.dp, Color.Black.copy(alpha = if (dim) 0.3f else 0.55f), CircleShape),
        )
    }
}

/**
 * A card's place on the screen: at [screen] (px), drawn [zoom] times its size, [pad] dp of room around it for its sockets.
 * Both are read when it is placed and drawn, not when it is composed: moving the view composes nothing again.
 */
internal fun Modifier.cardAt(screen: () -> Offset, zoom: () -> Float, density: Float, pad: Float, w: Float): Modifier = this
    .offset { val s = screen(); IntOffset((s.x - pad * density * zoom()).roundToInt(), s.y.roundToInt()) }
    .graphicsLayer { scaleX = zoom(); scaleY = zoom(); transformOrigin = TransformOrigin(0f, 0f) }
    // (as tall as it is: the canvas's height would cut a tall card off)
    .wrapContentHeight(Alignment.Top, unbounded = true)
    .width((w + 2 * pad).dp)

/** How many fingers are on the node canvas (the canvas counts them before its cards see a move; one canvas is shown at a time). */
internal object CanvasFingers {
    @Volatile var count = 0
    /** The most fingers there were since the first one came down: more than one = a pan / zoom, whatever they do after. */
    @Volatile var most = 0
    /** The finger down now landed on a control ([claimsCanvas]): the canvas does not pan with it. */
    @Volatile var claimed = false
}

/**
 * Drag on the header: moves the card (and every card selected with it) at once (only wires wait,
 * [SOCKET_GRAB]). A second finger on the canvas while moving makes it a pan / zoom: the move is undone and left to the canvas.
 */
internal fun Modifier.headerDrag(key: Any, density: Float, onStart: () -> Unit, onMove: (Offset) -> Unit, onEnd: () -> Unit): Modifier = pointerInput(key) {
    val fingers = CanvasFingers
    val start = onStart; val mv = onMove; val end = onEnd
    run {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val slop = viewConfiguration.touchSlop
            var moving = false
            var pending = Offset.Zero
            var moved = Offset.Zero
            var cancelled = false
            fun go(d: Offset) { mv(d); moved += d }
            while (true) {
                val ev = awaitPointerEvent()
                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                if (fingers.count > 1 || ev.changes.count { it.pressed } > 1) { cancelled = true; break }
                if (!ch.pressed) break
                val d = ch.positionChange()
                if (!moving) {
                    pending += d
                    if (pending.getDistance() > slop) {
                        moving = true; start(); go(pending / density)
                    }
                } else go(d / density)
                // held for the card (the canvas does not pan under it)
                if (d != Offset.Zero) ch.consume()
            }
            when {
                // a pan / zoom after all: back where it was
                cancelled -> if (moving) { mv(-moved); end() }
                moving -> end()
            }
        }
    }
}

/** How long a finger must stay on a socket before dragging it takes a wire (a quicker swipe pans the canvas). */
internal const val SOCKET_GRAB = 156L

/** How long one finger on the empty canvas waits (for a second finger: a pinch) before it pans; the move so far is caught up then. */
internal const val CANVAS_PAN_DELAY = 160L

/** The accent wash and outline over a card picked in the selection mode. */
@Composable
internal fun Modifier.picked(on: Boolean, shape: androidx.compose.ui.graphics.Shape): Modifier {
    if (!on) return this
    val a = MaterialTheme.colorScheme.primary
    return this.drawWithContent { drawContent(); drawRect(a.copy(alpha = 0.14f)) }.border(2.dp, a, shape)
}

/**
 * One node: header (drag to move, tap to select, "…" for its actions), settings, outputs, inputs
 * with their values, sockets. [picked]: chosen in the selection mode (a check instead of the menu).
 */
@Composable
internal fun NodeCard(
    lay: NodeLayout,
    ed: NodeEd,
    m: Effect,
    screen: () -> Offset,
    zoom: () -> Float,
    selected: Boolean,
    error: String?,
    linked: Set<String>,
    onSelect: () -> Unit,
    onMove: (Offset) -> Unit,
    onMoveEnd: () -> Unit,
    onWireStart: (key: String, input: Boolean) -> Unit,
    onWireMove: (Offset) -> Unit,
    onWireEnd: () -> Unit,
    onRamp: () -> Unit,
    /** Tapped output socket [key] (shown in the Preview node). */
    onOutTap: (key: String) -> Unit = {},
    picked: Boolean = false,
    actions: () -> List<NodeAction> = { emptyList() },
) {
    val n = lay.n
    val def = lay.def
    val density = LocalDensity.current.density
    val pad = 12f // room for the sockets over the card's edges
    val move by rememberUpdatedState(onMove)
    val moveEnd by rememberUpdatedState(onMoveEnd)
    val select by rememberUpdatedState(onSelect)
    val cat = def?.cat?.color?.let { Color(it) } ?: Color(0xFF8A2020)
    if (n.type == NodeLib.EFFECTS && def != null) {
        EffectStackCard(lay, ed, screen, zoom, selected, picked, error, onSelect, onMove, onMoveEnd, onWireStart, onWireMove, onWireEnd, onOutTap, actions)
        return
    }
    if (lay.pill) { PillCard(lay, ed, screen, zoom, selected || picked, onSelect, onMove, onMoveEnd, onWireStart, onWireMove, onWireEnd); return }
    val shape = nodeCorners(8f)
    Box(Modifier.cardAt(screen, zoom, density, pad, lay.w)) {
        Column(
            Modifier.padding(horizontal = pad.dp).width(lay.w.dp)
                .shadow(if (selected) 8.dp else 3.dp, shape).clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(
                    if (selected || error != null) 2.dp else 1.dp,
                    when { error != null -> Color(0xFFE5484D); selected -> MaterialTheme.colorScheme.primary; else -> MaterialTheme.colorScheme.outlineVariant },
                    shape,
                )
                .picked(picked, shape)
                .pointerInput(n.id) { detectTapGestures(onTap = { select() }) },
        ) {
            // only the header moves the node (the rest is for its values)
            Row(
                Modifier.fillMaxWidth().height(NodeLayout.HEAD.dp).background(headerBrush(cat, n.muted))
                    .headerDrag(n.id, density, {}, { move(it) }, { moveEnd() })
                    .padding(start = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (def != null) androidx.compose.material3.Icon(nodeLook(def).icon, null, Modifier.size(15.dp), tint = if (n.muted) Color.White else catLight(def.cat))
                Spacer(Modifier.width(4.dp))
                Text(
                    n.title(def?.label ?: n.type), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(shadow = headShadow),
                    textDecoration = if (n.muted) TextDecoration.LineThrough else null, modifier = Modifier.weight(1f),
                )
                if (n.type == NodeLib.VIEWER) {
                    // the Preview node's eye: its preview on / off
                    val on = ed.graph().view == n.id
                    androidx.compose.material3.Icon(
                        if (on) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                        if (on) "Preview on" else "Preview off",
                        Modifier.size(16.dp).clip(CircleShape).clickable { ed.setGraph(false) { g -> g.copy(view = if (g.view == n.id) null else n.id) } },
                        tint = if (on) Color.White else Color.White.copy(alpha = 0.55f),
                    )
                    // X: the Preview node goes (and the preview with it)
                    androidx.compose.material3.Icon(
                        Icons.Filled.Close, "Remove the preview",
                        Modifier.padding(start = 2.dp).size(16.dp).clip(CircleShape).clickable { ed.setGraph(false) { g -> g.without(n.id).copy(view = if (g.view == n.id) null else g.view) } },
                        tint = Color.White.copy(alpha = 0.9f),
                    )
                } else if (ed.graph().view == n.id) androidx.compose.material3.Icon(Icons.Filled.Visibility, "Previewed", Modifier.size(15.dp), tint = Color.White)
                if (picked) androidx.compose.material3.Icon(Icons.Filled.CheckCircle, "Selected", Modifier.padding(start = 2.dp).size(16.dp), tint = MaterialTheme.colorScheme.primary)
                else {
                    // the Node effect on / off (off: the element draws without it)
                    if (n.type == NodeLib.OUTPUT) EffectSwitch(ed.mod().on) { v -> ed.change(false) { mm, g -> mm.copy(graph = g, on = v) } }
                    if (lay.mostack) motionStackActions(lay, ed).let { StackBarButtons("motion", it.paste, it.add) }
                    if (n.type != NodeLib.VIEWER) Text(
                        if (n.collapsed) "▸" else "▾", fontSize = 11.sp, color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.clickable { ed.setGraph(false) { g -> g.copy(nodes = g.nodes.map { if (it.id == n.id) it.copy(collapsed = !it.collapsed) else it }) } }.padding(horizontal = 4.dp),
                    )
                    CardMenu(actions, size = if (n.type == NodeLib.VIEWER) 16 else 20, title = n.title(def?.label ?: n.type))
                }
            }
            if (!n.collapsed && def != null) {
                // the settings beside the outputs, the numbers as a bank of vertical sliders, the vectors to type in
                TopSection(lay, ed, m, linked, cat, onRamp)
                if (lay.hsliders.isNotEmpty()) SliderRows(lay, ed, m, linked)
                if (lay.pairs.isNotEmpty()) RangeRows(lay, ed, m, linked)
                if (lay.sliders.isNotEmpty()) SliderBank(lay, ed, m, linked)
                val exposed = ed.graph().exposed
                for (s in lay.wide) InputRow(n, s, ed, m, s.key in linked, exposed)
                if (lay.masked) MaskRows(lay, ed, m, linked)
                if (hasNodePicker(n)) NodeColorPicker(n, ed, m, "color" in linked)
                if (lay.mstack) MathSteps(lay, ed, m, linked)
                if (lay.mostack) MotionList(lay, ed)
                if (hasCurve(n)) FloatCurveEditor(n, ed, m)
                Spacer(Modifier.height(NodeLayout.FOOT.dp))
            }
        }
        if (!n.collapsed) {
            val g = ed.graph()
            val sockPick = LocalSockPick.current
            for (o in lay.outs) {
                val p = lay.outPos(o.key) ?: continue
                val shown = g.view.let { gv -> gv != null && g.node(gv)?.type == NodeLib.VIEWER && g.linkInto(gv, "in")?.let { it.from == n.id && it.out == o.key } == true }
                SocketDot(p.x - n.x + pad, p.y - n.y, o.type, shown, n.id to o.key, { onWireStart(o.key, false) }, onWireMove, onWireEnd,
                    // the preview: tapping an output of the selected card (a first tap selects it)
                    onTap = { if (selected || picked) onOutTap(o.key) else select(); sockPick?.pick?.invoke(SockRef(n.id, o.key, false)) })
            }
            for (i in lay.ins) {
                val p = lay.inPos(i.key) ?: continue
                // a tap picks the input (Copy takes it; Paste links to it)
                SocketDot(p.x - n.x + pad, p.y - n.y, i.type, sockPick?.picked == SockRef(n.id, i.key, true), n.id to "in:" + i.key, { onWireStart(i.key, true) }, onWireMove, onWireEnd,
                    onTap = sockPick?.let { sp -> { sp.pick(SockRef(n.id, i.key, true)) } }, dim = lay.ports && sideTaken(g, lay, i.key, false))
            }
            // the extra sockets ([GNode.ports]): inputs on the top edge, outputs on the bottom edge
            if (lay.ports) {
                for (i in lay.ins) {
                    val p = lay.topInPos(i.key) ?: continue
                    SocketDot(p.x - n.x + pad, p.y - n.y, i.type, false, n.id to "top:" + i.key, { onWireStart(ALT + i.key, true) }, onWireMove, onWireEnd, dim = sideTaken(g, lay, i.key, true))
                }
                for (o in lay.outs) {
                    val p = lay.bottomOutPos(o.key) ?: continue
                    SocketDot(p.x - n.x + pad, p.y - n.y, o.type, false, n.id to "bottom:" + o.key, { onWireStart(ALT + o.key, false) }, onWireMove, onWireEnd)
                }
            }
        }
    }
    if (error != null && selected) {
        // the error under the selected card
        Text(
            error, fontSize = 10.sp, color = Color(0xFFE5484D), maxLines = 3,
            modifier = Modifier.offset { val s = screen(); IntOffset(s.x.roundToInt(), (s.y + (lay.h + 4f) * density * zoom()).roundToInt()) }.width((lay.w * zoom()).dp),
        )
    }
}

/**
 * A junction (Reroute: a dot where a wire splits) or a Jump (a pill with its name: a wire without
 * the wire). Drag it to move it; its sockets sit just outside it.
 */
@Composable
private fun PillCard(
    lay: NodeLayout, ed: NodeEd, screen: () -> Offset, zoom: () -> Float, selected: Boolean,
    onSelect: () -> Unit, onMove: (Offset) -> Unit, onMoveEnd: () -> Unit,
    onWireStart: (key: String, input: Boolean) -> Unit, onWireMove: (Offset) -> Unit, onWireEnd: () -> Unit,
) {
    val n = lay.n
    val density = LocalDensity.current.density
    val pad = 14f
    val move by rememberUpdatedState(onMove)
    val moveEnd by rememberUpdatedState(onMoveEnd)
    val select by rememberUpdatedState(onSelect)
    val accent = MaterialTheme.colorScheme.primary
    Box(Modifier.cardAt(screen, zoom, density, pad, lay.w).height(lay.h.dp)) {
        val body = Modifier.padding(start = pad.dp).width(lay.w.dp).height(lay.h.dp)
            .pointerInput(n.id) { detectTapGestures(onTap = { select() }) }
            .headerDrag(n.id to "move", density, {}, { move(it) }, { moveEnd() })
        if (n.type == NodeLib.REROUTE) {
            Box(
                body.shadow(3.dp, CircleShape).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .border(2.dp, if (selected) Color.White else accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White)) }
        } else {
            val input = n.type == NodeGraph.JUMP_IN
            val shape = nodeCorners(12f)
            val yellow = Color(0xFFFACC15)
            Row(
                body.shadow(3.dp, shape).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(if (selected) 2.dp else 1.dp, if (selected) accent else yellow.copy(alpha = 0.6f), shape).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (!input) JumpName(n, ed, yellow)
                androidx.compose.material3.Icon(Icons.Filled.Bolt, null, Modifier.size(13.dp), tint = yellow)
                Text(if (input) "Jump in" else "Jump out", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
                if (input) JumpName(n, ed, yellow)
            }
        }
        val g = ed.graph()
        val dot = n.type == NodeLib.REROUTE
        for (o in lay.outs) lay.outPos(o.key)?.let { p ->
            SocketDot(p.x - n.x + pad + (if (dot) 5f else 0f), p.y - n.y, com.subspace.stickerlab.anim.NodeCompiler.outType(g, n.id, o.key), false, n.id to o.key, { onWireStart(o.key, false) }, onWireMove, onWireEnd, visible = !dot)
        }
        // a junction is only its dot: its sockets are there to drag from, not drawn
        for (i in lay.ins) lay.inPos(i.key)?.let { p ->
            SocketDot(p.x - n.x + pad - (if (dot) 5f else 0f), p.y - n.y, ST.ANY, false, n.id to "in:" + i.key, { onWireStart(i.key, true) }, onWireMove, onWireEnd, visible = !dot)
        }
    }
}

/** A Jump's name chip: a Jump out picks which Jump in it gives (the names of the graph's Jump ins). */
@Composable
private fun JumpName(n: GNode, ed: NodeEd, tint: Color) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            n.ref.ifBlank { "?" }, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = tint,
            modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(tint.copy(alpha = 0.15f))
                .clickable(enabled = n.type == NodeGraph.JUMP_OUT) { open = true }.padding(horizontal = 4.dp, vertical = 1.dp),
        )
        if (open) DropdownMenu(true, { open = false }) {
            val names = ed.graph().nodes.filter { it.type == NodeGraph.JUMP_IN }.map { it.ref }.distinct()
            if (names.isEmpty()) Text("No Jump in yet", fontSize = 12.sp, modifier = Modifier.padding(12.dp))
            for (nm in names) DropdownMenuItem(
                text = { Text(nm, fontSize = 13.sp, fontWeight = if (nm == n.ref) FontWeight.SemiBold else FontWeight.Normal) },
                onClick = { open = false; ed.setGraph(false) { g -> g.copy(nodes = g.nodes.map { if (it.id == n.id) it.copy(ref = nm) else it }) } },
                modifier = Modifier.height(34.dp),
            )
        }
    }
}

internal fun fmt(v: Float, step: Float): String = when {
    step >= 1f -> "%.0f".format(v)
    step >= 0.1f -> "%.1f".format(v)
    step >= 0.01f -> "%.2f".format(v)
    else -> "%.3f".format(v)
}

/** The purple of an Input: a value of a node that also shows in the Effects tab ([NodeGraph.exposed]). */
internal val PIN_PURPLE = Color(0xFFA21CF0)

/** A purple frame (and a breath of it over the field) around an Input value. */
internal fun Modifier.inputMark(on: Boolean, corner: Float = 4f): Modifier = if (!on) this else drawWithContent {
    drawContent()
    val w = 2.dp.toPx(); val r = androidx.compose.ui.geometry.CornerRadius(corner.dp.toPx())
    drawRoundRect(PIN_PURPLE.copy(alpha = 0.10f), cornerRadius = r)
    drawRoundRect(
        PIN_PURPLE, Offset(w / 2, w / 2), androidx.compose.ui.geometry.Size(size.width - w, size.height - w), r,
        androidx.compose.ui.graphics.drawscope.Stroke(w),
    )
}

/** An input's row: its name and, unlinked, its own value. */
@Composable
internal fun InputRow(n: GNode, s0: Sock, ed: NodeEd, m: Effect, linked: Boolean, exposed: List<String>, label: String? = null, height: Float = NodeLayout.ROW) {
    val s = if (label == null) s0 else Sock(s0.key, label, s0.type, s0.def, s0.defColor, s0.min, s0.max, s0.step, s0.implicit, s0.uniformOnly, s0.hidden)
    val key = NodeGraph.key(n.id, s.key)
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().height(height.dp)
            .padding(start = 10.dp, end = 6.dp)
            // (numbers carry the mark themselves: x and y can be Inputs one by one)
            .inputMark(!linked && s.type == ST.COLOR && key in exposed),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when {
            linked || s.type == ST.ANY || s.type == ST.MATRIX -> Text(if (!linked && s.type == ST.MATRIX) "${s.label} · none" else s.label, fontSize = 11.sp, maxLines = 1)
            s.type == ST.IMAGE -> Text("${s.label} · element", fontSize = 11.sp, color = dim, maxLines = 1)
            s.type == ST.FLOAT -> NumField(intLabel(s.label, isInt(n, s)), m.params[key] ?: s.def[0], s.def[0], stepOf(n, s), s.min, s.max, key, ed, m, Modifier.weight(1f), nodeTrack(s.key, s.label))
            s.type == ST.VECTOR -> when (s.implicit) {
                Implicit.UV -> Text("${s.label} · UV", fontSize = 11.sp, color = dim, maxLines = 1)
                Implicit.OBJECT -> Text("${s.label} · Object", fontSize = 11.sp, color = dim, maxLines = 1)
                // set as one number (the card's settings): one field, x = y = z
                else -> if (isSingle(n, s)) {
                    NumField(intLabel(s.label, isInt(n, s)), m.params["$key.x"] ?: s.def[0], s.def[0], stepOf(n, s), -1e4f, 1e4f, "$key.x", ed, m, Modifier.weight(1f), Tracks.Plain, SliderKind.TRANSFORM)
                } else {
                    Text(s.label, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(44.dp))
                    // its values are whole numbers or fractions together (the card's settings panel)
                    val int = isInt(n, s); val st = stepOf(n, s)
                    VEC_PARTS.take(com.subspace.stickerlab.anim.NodeWidths.set(n, s.key)).forEachIndexed { i, p ->
                        val d = s.def.getOrElse(i) { 0f }
                        NumField(intLabel(p, int), m.params["$key.$p"] ?: d, d, st, -1e4f, 1e4f, "$key.$p", ed, m, Modifier.weight(1f), Tracks.Plain, SliderKind.TRANSFORM)
                    }
                }
            }
            s.type == ST.COLOR -> if (s.implicit == Implicit.ELEMENT_COLOR) Text("${s.label} · element", fontSize = 11.sp, color = dim, maxLines = 1) else {
                Text(s.label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                val c = m.colors[key] ?: s.defColor
                HueStrip(c, Modifier.padding(end = 4.dp), onChange = { v -> ed.setColor(key, v, true) }, onDone = { ed.commit() })
                val host = LocalPropHost.current
                Swatch(
                    c,
                    onLongClick = host?.let { h -> { if (key !in ed.mod().colors) ed.setColor(key, c, false); h.open(Props.modColor(ed.elId, m.id, key)) } },
                ) {
                    if (key !in ed.mod().colors) ed.setColor(key, c, false)
                    ed.onColor("${NodeLib.of(n)?.label ?: ""}: ${s.label}", Props.modColor(ed.elId, m.id, key), PATTERN_COLORS)
                }
            }
        }
    }
}

/**
 * A small hue slider beside a color: drag along it for the color's hue (its saturation and
 * brightness kept; a gray gets some color). The mark shows the hue it has.
 */
@Composable
private fun HueStrip(c: Int, modifier: Modifier = Modifier, onChange: (Int) -> Unit, onDone: () -> Unit) {
    val hsv = remember(c) { FloatArray(3).also { android.graphics.Color.colorToHSV(c, it) } }
    val cur by rememberUpdatedState(c)
    val change by rememberUpdatedState(onChange)
    val done by rememberUpdatedState(onDone)
    val shape = RoundedCornerShape(3.dp)
    val hues = remember { (0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f, 1f, 1f))) } }
    Box(
        modifier.size(width = 40.dp, height = 10.dp).clip(shape).background(Brush.horizontalGradient(hues))
            .border(1.dp, Color.Black.copy(alpha = 0.4f), shape)
            .drawBehind {
                val x = (hsv[0] / 360f * size.width).coerceIn(1.dp.toPx(), size.width - 1.dp.toPx())
                drawLine(Color.Black.copy(alpha = 0.6f), Offset(x, 0f), Offset(x, size.height), 3.dp.toPx())
                drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx())
            }
            .claimsCanvas()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (CanvasFingers.most > 1) return@awaitEachGesture
                    var moved = false
                    fun set(x: Float) {
                        val h = FloatArray(3); android.graphics.Color.colorToHSV(cur, h)
                        h[0] = (x / size.width).coerceIn(0f, 1f) * 359.9f
                        if (h[1] < 0.05f) h[1] = 0.7f
                        if (h[2] < 0.05f) h[2] = 0.8f
                        change(android.graphics.Color.HSVToColor(android.graphics.Color.alpha(cur), h)); moved = true
                    }
                    down.consume(); set(down.position.x)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        if (ch.positionChange() != Offset.Zero) { ch.consume(); set(ch.position.x) }
                    }
                    if (moved) done()
                }
            },
    )
}

/** A color to pick (tap) or to animate, link and show in the Effects tab ([onLongClick]: the property panel). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun Swatch(c: Int, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    Box(
        Modifier.size(width = 34.dp, height = 16.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF9E9E9E)).background(Color(c))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    )
}

/**
 * A number drawn as the Effects tab's sliders are: the track shows what it drives ([track], e.g. a
 * hue gradient for a hue) and is tinted by its kind ([SliderKind]); a bounded value fills from
 * its neutral point to the value. Drag sideways to scrub (finer when zoomed in). The value on the
 * right: tap for the property panel (animate, link, global, input of the effect), as on
 * the Effects sliders; double tap it or the track to reset to [def]; hold to type a number. Its value is effect
 * value [key].
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun NumField(
    label: String, value: Float, def: Float, step: Float, min: Float, max: Float, key: String, ed: NodeEd, m: Effect,
    modifier: Modifier = Modifier, track: SliderTrack = Tracks.Plain, kind: SliderKind? = null,
    /** Tap on the name (none: the name is not a button). */
    onLabel: (() -> Unit)? = null,
) {
    var typing by remember { mutableStateOf(false) }
    var valueW by remember { mutableIntStateOf(0) }
    val host = LocalPropHost.current
    val density = LocalDensity.current.density
    val cur by rememberUpdatedState(value)
    val path = Props.modParam(ed.elId, m.id, key)
    val linkedHere = host?.linked(path) == true || host?.driven(path) == true
    val free by rememberUpdatedState(host?.free(path) == true)
    val sk = kind ?: remember(label) { sliderKindOf(label) }
    val primary = MaterialTheme.colorScheme.primary
    val accent = sk.tint?.let { lerp(primary, it, sk.mix) } ?: primary
    val dimColor = MaterialTheme.colorScheme.surface
    val outline = MaterialTheme.colorScheme.outline
    val border = sk.tint?.let { lerp(MaterialTheme.colorScheme.outlineVariant, it, 0.35f) } ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    // whole numbers without a range of their own: drawn over −32 … 32 ([intRange])
    // a range set in the property panel (Range) comes first
    val own = host?.range(path)?.takeIf { it.endInclusive > it.start }
    val shownRange = own ?: if (max - min <= 1000f && max > min) min..max else if (step >= 1f) intRange(min, max, value) else null
    val bounded = shownRange != null
    // whole numbers: the track's curve in steps
    val track = remember(track, step, shownRange) { if (step >= 1f && shownRange != null) track.whole(shownRange) else track }
    val lo = shownRange?.start ?: min; val hi = shownRange?.endInclusive ?: max
    val frac = if (bounded) ((value - lo) / (hi - lo)).coerceIn(0f, 1f) else -1f
    val zeroT = if (bounded && lo < 0f && hi > 0f) -lo / (hi - lo) else 0f
    val changed = value != def
    val shape = nodeCorners(4f)
    // the value stays readable on any track: a halo in the surface color
    val halo = androidx.compose.material3.LocalTextStyle.current.copy(shadow = androidx.compose.ui.graphics.Shadow(dimColor, Offset.Zero, 4f))
    Box(
        modifier.height(19.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .then(if (sk.tint != null) Modifier.background(sk.tint.copy(alpha = sk.bg)) else Modifier)
            .drawBehind {
                if (SliderLook.compact) drawSliderBar(track, frac, zeroT, accent, dimColor, outline)
                else if (frac >= 0f) {
                    track.paint(this, size, frac, zeroT, accent)
                    if (track.dim) {
                        val a = minOf(frac, zeroT) * size.width; val b = maxOf(frac, zeroT) * size.width
                        drawRect(dimColor.copy(alpha = 0.55f), size = androidx.compose.ui.geometry.Size(a, size.height))
                        drawRect(dimColor.copy(alpha = 0.55f), Offset(b, 0f), androidx.compose.ui.geometry.Size(size.width - b, size.height))
                    }
                    if (zeroT > 0f) drawLine(outline.copy(alpha = 0.7f), Offset(zeroT * size.width, size.height - 3.dp.toPx()), Offset(zeroT * size.width, size.height), 1.dp.toPx())
                    // the handle: a slim bar, as on the Effects sliders
                    val x = (frac * size.width).coerceIn(1.5.dp.toPx(), size.width - 1.5.dp.toPx())
                    drawLine(Color.Black.copy(alpha = 0.5f), Offset(x, 0f), Offset(x, size.height), 3.5.dp.toPx())
                    drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx())
                } else {
                    // no range to fill: the track faintly, as a hint of what the value does
                    drawIntoCanvas { c ->
                        c.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), androidx.compose.ui.graphics.Paint().apply { alpha = 0.3f })
                        track.paint(this, size, 0f, 0f, accent)
                        c.restore()
                    }
                }
            }
            .border(1.dp, border, shape)
            .inputMark(m.graph?.exposed?.contains(key) == true)
            .claimsCanvas()
            .doubleTapReset { ed.setParam(key, def, false) }
            .pointerInput(key, step, min, max, lo, hi) {
                var v = 0f
                var rate = 0f
                detectSliderDrags(
                    onStart = { v = cur; rate = com.subspace.stickerlab.ui.common.freeRate(cur, if (bounded) (hi - lo) * 0.05f else if (step >= 1f) 2f else 0.1f) },
                    onEnd = { ed.commit() },
                ) { _, dx ->
                    if (free) {
                        v = (v + com.subspace.stickerlab.ui.common.freeStep(rate, dx, size.width)).let { if (bounded) it.coerceIn(minOf(lo, cur), maxOf(hi, cur)) else it }
                        ed.setParam(key, if (step >= 1f) (v / step).roundToInt() * step else com.subspace.stickerlab.ui.common.freeTidy(v, rate), true)
                        return@detectSliderDrags
                    }
                    // fractions move finely, not snapped; whole numbers by their step
                    v = (v + dx / density * (if (step >= 1f) step * 0.5f else 0.005f)).let { if (bounded) it.coerceIn(lo, hi) else it }
                    ed.setParam(key, if (step >= 1f) (v / step).roundToInt() * step else slideTidy(v, 1f), true)
                }
            }
            .padding(horizontal = if (step >= 1f) 3.dp else 5.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // whole numbers: − at the left end, + at the right end
            if (step >= 1f) { IntStep(-1) { ed.setParam(key, cur - step, false) }; Spacer(Modifier.width(4.dp)) }
            Text(label, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = halo, modifier = Modifier.weight(1f).then(if (onLabel != null) Modifier.clickable(onClick = onLabel) else Modifier))
            Text(
                com.subspace.stickerlab.ui.common.withOutput(path, value) { fmt(it, shownStep(step)) } + if (linkedHere) " ∿" else "", fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1, style = halo,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                color = when { max - min <= 1000f && (value < min || value > max) -> MaterialTheme.colorScheme.error; linkedHere -> MaterialTheme.colorScheme.tertiary; changed -> primary; else -> MaterialTheme.colorScheme.onSurface },
                textDecoration = TextDecoration.Underline,
                // only the value takes taps (the field drags, and resets with a double tap): tap: its small menu, double tap: reset, hold: the property panel
                modifier = Modifier.onSizeChanged { valueW = it.width }.padding(start = 4.dp).then(
                    if (host == null) Modifier.combinedClickable(onDoubleClick = { ed.setParam(key, def, false) }) { typing = true }
                    else Modifier.propTap(path, onDouble = { ed.setParam(key, def, false) }) { if (key !in ed.mod().params) ed.setParam(key, cur, false) }
                ),
            )
            if (step >= 1f) { Spacer(Modifier.width(4.dp)); IntStep(1) { ed.setParam(key, cur + step, false) } }
        }
    }
    if (typing) NumberEntryDialog(label.removeSuffix(" #"), value, recommended = if (max - min <= 1000f && max > min) min..max else null) { v -> typing = false; if (v != null) { ed.setParam(key, if (step >= 1f) Math.round(v).toFloat() else v, false) } }
}

/**
 * A card's top section ([NodeLayout.topH]): its settings and side inputs on the left, in the rows of
 * its outputs, which sit on the right in a box tinted with the category's color.
 */
@Composable
internal fun TopSection(lay: NodeLayout, ed: NodeEd, m: Effect, linked: Set<String>, cat: Color, onRamp: () -> Unit = {}) {
    if (lay.topH == 0f) return
    val n = lay.n
    val def = lay.def ?: return
    Row(Modifier.fillMaxWidth().height(lay.topH.dp).padding(vertical = NodeLayout.SEC_PAD.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            if (!lay.masked) for (row in lay.propRows) if (row[0].toggle) ToggleRow(n, row, ed) else PropRow(n, row[0], ed)
            if (def.id == NodeLib.COLOR_RAMP) RampBar(n.id, m, Modifier.padding(horizontal = 8.dp, vertical = 5.dp).fillMaxWidth().height((NodeLayout.PROP - 10).dp).clickable { onRamp() })
            if (def.id == NodeLib.PICTURE) PictureRow(n, ed)
            if (def.id == com.subspace.stickerlab.data.Grabs.STORE || def.id == com.subspace.stickerlab.data.Grabs.READ) GrabRow(n, ed)
            if (def.id == NodeLib.BUFFER_WRITE || def.id == NodeLib.BUFFER_READ) BufferRow(n, ed)
            if (def.id == com.subspace.stickerlab.anim.ShaderNode.TYPE || def.id == com.subspace.stickerlab.anim.CodeFn.TYPE) ShaderRow(n, ed)
            if (def.id in com.subspace.stickerlab.anim.DataNodes.REF_TYPES) DataRefRow(n, ed)
            if (def.id in com.subspace.stickerlab.anim.SourceNodes.TYPES) SourceRow(n, ed)
            val exposed = ed.graph().exposed
            for (s in lay.side) InputRow(n, s, ed, m, s.key in linked, exposed)
            if (lay.pic) Box(
                Modifier.padding(start = 8.dp, top = 2.dp).size(NodeLayout.PIC.dp).clip(nodeCorners(5f)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, nodeCorners(5f)),
            ) {
                CheckerBackdrop()
                LocalNodeStills.current[n.id]?.let {
                    androidx.compose.foundation.Image(it, "Picture of ${n.title(def.label)}", Modifier.fillMaxSize(), filterQuality = androidx.compose.ui.graphics.FilterQuality.Low)
                }
            }
        }
        if (lay.boxOuts.isNotEmpty()) {
            val shape = nodeCorners(8f)
            Column(
                Modifier.padding(start = 4.dp, end = 6.dp).widthIn(min = 52.dp, max = 100.dp).height(lay.outsH.dp).clip(shape)
                    .background(cat.copy(alpha = 0.15f)).border(1.dp, cat.copy(alpha = 0.45f), shape)
                    .padding(vertical = NodeLayout.BOX_PAD.dp, horizontal = 8.dp),
                horizontalAlignment = Alignment.End,
            ) {
                for (o in lay.boxOuts) Box(Modifier.height(NodeLayout.ROW.dp), contentAlignment = Alignment.CenterEnd) {
                    @Composable
                    fun name() = Text(def.outLabel?.invoke(o.key) { k -> ed.prop(n.id, k) } ?: o.label, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (o.key != "alpha" || def.prop(NodeLib.CARRY) == null) name()
                    else {
                        // a switch: the color output has the alpha in it too
                        val on = ed.prop(n.id, NodeLib.CARRY) == 1
                        Row(
                            Modifier.fillMaxHeight().clip(nodeCorners(4f)).clickable { ed.setParam(NodeGraph.key(n.id, NodeLib.CARRY), if (on) 0f else 1f, false) },
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(Modifier.size(11.dp).clip(nodeCorners(3f)).background(if (on) ALPHA_GRAY else Color.Transparent).border(1.2f.dp, ALPHA_GRAY, nodeCorners(3f)), contentAlignment = Alignment.Center) {
                                if (on) androidx.compose.material3.Icon(Icons.Filled.Check, "Alpha is in the color too (tap: an opaque color)", Modifier.size(9.dp), tint = Color.White)
                                else Spacer(Modifier.size(9.dp).semantics { contentDescription = "The color is opaque (tap: with its alpha)" })
                            }
                            name()
                        }
                    }
                }
            }
        }
    }
}

/** The Mask node's two sections ([NodeLayout.maskRows]). */
@Composable
private fun MaskRows(lay: NodeLayout, ed: NodeEd, m: Effect, linked: Set<String>) {
    val n = lay.n
    val def = lay.def ?: return
    val exposed = ed.graph().exposed
    for (r in lay.maskRows) when (r.kind) {
        'h' -> Box(Modifier.fillMaxWidth().height(r.h.dp).padding(horizontal = 6.dp, vertical = 2.dp).clip(nodeCorners(4f)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)), contentAlignment = Alignment.CenterStart) {
            Text(r.key, fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1, modifier = Modifier.padding(start = 6.dp))
        }
        'p' -> def.props.firstOrNull { it.key == r.key }?.let { PropRow(n, it, ed) }
        'i' -> lay.ins.firstOrNull { it.key == r.key }?.let { InputRow(n, it, ed, m, it.key in linked, exposed, height = r.h) }
        else -> Box(Modifier.fillMaxWidth().height(r.h.dp).padding(horizontal = 8.dp)) {
            val trail = r.key == "trail"
            val key = NodeGraph.key(n.id, r.key)
            val cur = ed.prop(n.id, r.key)
            val was = remember(r.key) { intArrayOf(cur) }
            PickRow(
                if (trail) "Mask by a trail" else "Mask by a particle shape", if (trail) com.subspace.stickerlab.data.ParamPick.TRAIL else com.subspace.stickerlab.data.ParamPick.SHAPE, cur,
                onOpen = { was[0] = cur }, onSet = { ed.setParam(key, (it ?: was[0]).toFloat(), true) }, onCommit = ed.commit,
            )
        }
    }
}

/** Toggles side by side: a button each, lit while it is on. */
@Composable
private fun ToggleRow(n: GNode, toggles: List<Prop>, ed: NodeEd) {
    Row(Modifier.fillMaxWidth().height(NodeLayout.PROP.dp).padding(horizontal = 8.dp, vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        for (p in toggles) {
            val on = ed.prop(n.id, p.key) == 1
            ToggleButton(p.label, on, Modifier.weight(1f)) { ed.setParam(NodeGraph.key(n.id, p.key), if (on) 0f else 1f, false) }
        }
    }
}

/** The switch of the whole Node effect, in the Output's title bar. */
@Composable
private fun EffectSwitch(on: Boolean, onChange: (Boolean) -> Unit) = Box(
    Modifier.padding(horizontal = 2.dp).size(width = 28.dp, height = 16.dp).clip(CircleShape).background(if (on) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.35f))
        .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape).clickable { onChange(!on) }
        .semantics { contentDescription = if (on) "Node effect on" else "Node effect off" }.padding(2.5.dp),
    contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
) { Box(Modifier.size(11.dp).clip(CircleShape).background(Color.White.copy(alpha = if (on) 1f else 0.7f))) }

/** A setting that is on or off: a small button, lit while on. */
@Composable
internal fun ToggleButton(label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) = Box(
    modifier.fillMaxHeight().clip(nodeCorners(6f))
        .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest).toggleMark(on)
        .clickable(onClick = onClick).padding(horizontal = 3.dp),
    contentAlignment = Alignment.Center,
) {
    Text(label, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A node setting: a choice (menu), a whole number (− / +) or a toggle. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun PropRow(n: GNode, p: Prop, ed: NodeEd) {
    // the Output's Blend is the effect's own blend mode
    val outBlend = n.type == NodeLib.OUTPUT && p.key == "blend"
    val v = if (outBlend) com.subspace.stickerlab.data.ModBlend.entries.filter { it.general }.indexOf(ed.mod().blend).coerceAtLeast(0) else ed.prop(n.id, p.key)
    val key = NodeGraph.key(n.id, p.key)
    val setParam = { k: String, nv: Float, live: Boolean ->
        if (outBlend) ed.change(live) { m, g -> m.copy(graph = g, blend = com.subspace.stickerlab.data.ModBlend.entries.filter { it.general }[nv.toInt()]) }
        else ed.setParam(k, nv, live)
    }
    Row(Modifier.fillMaxWidth().height(NodeLayout.PROP.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        when {
            p.toggle -> Box(Modifier.weight(1f).padding(vertical = 3.dp)) { ToggleButton(p.label, v == 1, Modifier.fillMaxWidth()) { setParam(key, if (v == 1) 0f else 1f, false) } }
            // blend modes: a tap opens / closes the menu of them (as on the Effects tab), with their previews
            p.options.isNotEmpty() && p.key == "blend" -> {
                var open by remember { mutableStateOf(false) }
                Box(Modifier.weight(1f)) {
                    val tint = com.subspace.stickerlab.ui.common.BLEND_GROUPS[com.subspace.stickerlab.ui.common.blendGroup(p.options.getOrElse(v) { "" })].second
                    Text(
                        p.options.getOrElse(v) { "?" } + " ▾", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().clip(nodeCorners(4f)).background(tint.copy(alpha = 0.18f))
                            .border(1.dp, tint.copy(alpha = 0.5f), nodeCorners(4f))
                            .clickable { open = !open }
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    )
                    val pv = if (open) blendPreviewUi(
                        true,
                        if (outBlend) BlendTarget.Fx(ed.elId, ed.mod().id, com.subspace.stickerlab.data.ModBlend.entries.filter { it.general })
                        else BlendTarget.NodeProp(ed.elId, ed.mod().id, key, p.options.size),
                    ) else null
                    com.subspace.stickerlab.ui.common.BlendMenu(
                        open, { open = false }, p.options, v, p.label,
                        previews = pv?.previews, showPreviews = pv?.show == true, onShowPreviews = pv?.setShow,
                    ) { i -> setParam(key, i.toFloat(), false) }
                }
            }
            p.options.isNotEmpty() && opGlyphs(n.type, p.key) != null -> OpPicker(p, v, opGlyphs(n.type, p.key)!!, Modifier.weight(1f)) { i -> setParam(key, i.toFloat(), false) }
            p.options.isNotEmpty() -> {
                var open by remember { mutableStateOf(false) }
                Box(Modifier.weight(1f)) {
                    // falloffs are picked by their pictures
                    val falls = p.options == com.subspace.stickerlab.data.CurveShapes.FALLOFFS
                    if (falls) Row(
                        Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FallIcon(v)
                        Text(p.options.getOrElse(v) { "?" } + " ▾", fontSize = 11.sp, maxLines = 1)
                    }
                    if (falls) androidx.compose.material3.DropdownMenu(open, { open = false }) {
                        p.options.forEachIndexed { i, l ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(l, fontSize = 13.sp) }, leadingIcon = { FallIcon(i, Modifier.size(36.dp, 26.dp)) },
                                onClick = { open = false; setParam(key, i.toFloat(), false) },
                            )
                        }
                    }
                    if (!falls) Text(
                        p.options.getOrElse(v) { "?" } + " ▾", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().clip(nodeCorners(4f)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .clickable { open = true }.padding(horizontal = 6.dp, vertical = 3.dp),
                    )
                    if (!falls) DropdownMenu(open, { open = false }) {
                        Text(p.label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                        p.options.forEachIndexed { i, o ->
                            DropdownMenuItem(
                                text = { Text(o, fontSize = 13.sp, fontWeight = if (i == v) FontWeight.SemiBold else FontWeight.Normal) },
                                onClick = { setParam(key, i.toFloat(), false); open = false },
                                modifier = Modifier.height(34.dp),
                            )
                        }
                    }
                }
            }
            else -> {
                Text(p.label, fontSize = 11.sp, modifier = Modifier.weight(1f))
                Text("−", fontSize = 14.sp, modifier = Modifier.clickable(enabled = v > p.min) { setParam(key, (v - 1).toFloat(), false) }.padding(horizontal = 8.dp))
                Text("$v", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Text("+", fontSize = 14.sp, modifier = Modifier.clickable(enabled = v < p.max) { setParam(key, (v + 1).toFloat(), false) }.padding(horizontal = 8.dp))
            }
        }
    }
}

/** The Picture node's element: the pictures of the scene (images, texts, shapes) but this element. */
/**
 * The Shader node's row: the shader's name (or why it does not work); a tap opens the code editor
 * ([ShaderImportDialog], also for pasting HLSL). Its settings are the sockets below.
 */
@Composable
private fun ShaderRow(n: GNode, ed: NodeEd) {
    var open by remember { mutableStateOf(false) }
    val sd = n.shader
    val fnNode = n.type == com.subspace.stickerlab.anim.CodeFn.TYPE
    val fnSig = if (fnNode) sd?.let { com.subspace.stickerlab.anim.CodeFn.sig(it) } else null
    val err = if (fnNode) fnSig?.error else sd?.let { com.subspace.stickerlab.anim.ShaderNode.translated(it).error }
    Box(Modifier.fillMaxWidth().height(NodeLayout.PROP.dp).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(
            when {
                sd == null -> "Paste a shader ▸"
                err != null -> "$err"
                fnNode -> "ƒ ${fnSig?.fn ?: sd.name}${if (sd.hlsl) " (HLSL)" else ""} ▸"
                else -> "</> ${sd.name}${if (sd.hlsl) " (HLSL)" else ""} ▸"
            },
            fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (sd == null || err != null) Color(0xFFE5484D) else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth().clip(nodeCorners(4f)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable { open = true }.padding(horizontal = 6.dp, vertical = 3.dp),
        )
    }
    if (open) ShaderImportDialog(
        onAdd = { def -> ed.setGraph(false) { g -> g.copy(nodes = g.nodes.map { if (it.id == n.id) it.copy(shader = def) else it }) }; open = false },
        onDismiss = { open = false }, initial = sd, forNode = true, asFunction = fnNode, title = if (fnNode) "Code function" else "Shader node", addLabel = "Use",
    )
}

@Composable
private fun PictureRow(n: GNode, ed: NodeEd) {
    var open by remember { mutableStateOf(false) }
    val els = ed.doc.elements.filter { it.kind.pictured && it.id != ed.elId }
    val cur = els.firstOrNull { it.id == n.ref }
    Box(Modifier.fillMaxWidth().height(NodeLayout.PROP.dp).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(
            (cur?.let { it.name.ifBlank { it.kind.label } } ?: "Pick an element") + " ▾", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (cur == null) Color(0xFFE5484D) else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth().clip(nodeCorners(4f)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable { open = true }.padding(horizontal = 6.dp, vertical = 3.dp),
        )
        DropdownMenu(open, { open = false }) {
            if (els.isEmpty()) Text("No other images, texts or shapes in the scene", fontSize = 12.sp, modifier = Modifier.padding(12.dp))
            els.forEach { el ->
                DropdownMenuItem(
                    text = { Text(el.name.ifBlank { el.kind.label }, fontSize = 13.sp) },
                    onClick = { ed.setGraph(false) { g -> g.copy(nodes = g.nodes.map { if (it.id == n.id) it.copy(ref = el.id) else it }) }; open = false },
                )
            }
        }
    }
}

/** A grab's name: a Grab write is renamed by a tap (its readers follow), a Grab read picks one of the scene's. */
@Composable
private fun GrabRow(n: GNode, ed: NodeEd) {
    var open by remember { mutableStateOf(false) }
    val store = n.type == com.subspace.stickerlab.data.Grabs.STORE
    // this graph as it is being edited, and the rest of the scene
    val names = remember(ed.doc, n.ref) { com.subspace.stickerlab.data.Grabs.sources(ed.doc) }
    val masks = com.subspace.stickerlab.data.Masks
    val layers = listOf(masks.BEHIND, masks.FRONT, masks.CHILDREN, masks.BELOW, masks.ABOVE)
    val found = store || names.any { it.node.ref == n.ref } || n.ref in layers
    val rename = LocalGrabRename.current
    Box(Modifier.fillMaxWidth().height(NodeLayout.PROP.dp).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(
            when { store -> n.ref.ifBlank { "Name it" }; n.ref.isEmpty() -> "Pick a grab ▾"; else -> masks.label(n.ref) + (if (found) "" else " (missing)") + " ▾" },
            fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (found && n.ref.isNotBlank()) MaterialTheme.colorScheme.onSurface else Color(0xFFE5484D),
            modifier = Modifier.fillMaxWidth().clip(nodeCorners(4f)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable { open = true }.padding(horizontal = 6.dp, vertical = 3.dp),
        )
        fun setRef(to: String) = ed.setGraph(false) { g -> g.copy(nodes = g.nodes.map { if (it.id == n.id) it.copy(ref = to) else it }) }
        if (store) {
            if (open) RenameDialog(n.ref, "Name of the grab write", "Grab read nodes find it by this name") { nm ->
                open = false
                val to = nm?.trim().orEmpty()
                if (to.isNotEmpty() && to != n.ref) { if (rename != null && n.ref.isNotEmpty()) rename(n.ref, to) else setRef(to) }
            }
        } else DropdownMenu(open, { open = false }) {
            layers.forEach { l -> DropdownMenuItem(text = { Text(masks.label(l), fontSize = 13.sp) }, onClick = { setRef(l); open = false }) }
            if (names.isEmpty()) Text("No Grab write node in the scene yet", fontSize = 12.sp, modifier = Modifier.padding(12.dp))
            names.distinctBy { it.node.ref }.forEach { s ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(s.node.ref, fontSize = 13.sp)
                            Text(s.el.name.ifBlank { s.el.kind.label }, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    onClick = { setRef(s.node.ref); open = false },
                )
            }
        }
    }
}

/** A buffer's name: a Buffer write is named by a tap, a Buffer read picks one of the scene's. */
@Composable
private fun BufferRow(n: GNode, ed: NodeEd) {
    var open by remember { mutableStateOf(false) }
    val write = n.type == NodeLib.BUFFER_WRITE
    val names = remember(ed.doc, n.ref) { com.subspace.stickerlab.anim.Buffers.names(ed.doc) }
    val found = write || names.any { it.first == n.ref }
    fun setRef(to: String) = ed.setGraph(false) { g -> g.copy(nodes = g.nodes.map { if (it.id == n.id) it.copy(ref = to) else it }) }
    Box(Modifier.fillMaxWidth().height(NodeLayout.PROP.dp).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(
            when { write -> n.ref.ifBlank { "Name it" }; n.ref.isEmpty() -> "Pick a buffer ▾"; else -> n.ref + (if (found) "" else " (missing)") + " ▾" },
            fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (found && n.ref.isNotBlank()) MaterialTheme.colorScheme.onSurface else Color(0xFFE5484D),
            modifier = Modifier.fillMaxWidth().clip(nodeCorners(4f)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable { open = true }.padding(horizontal = 6.dp, vertical = 3.dp),
        )
        if (write) {
            if (open) RenameDialog(n.ref, "Name of the buffer", "Buffer read nodes find it by this name") { nm ->
                open = false
                val to = nm?.trim().orEmpty()
                if (to.isNotEmpty()) setRef(to)
            }
        } else DropdownMenu(open, { open = false }) {
            if (names.isEmpty()) Text("No Buffer write node in the scene yet", fontSize = 12.sp, modifier = Modifier.padding(12.dp))
            names.forEach { (name, el) ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(name, fontSize = 13.sp)
                            Text(el.name.ifBlank { el.kind.label }, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    onClick = { setRef(name); open = false },
                )
            }
        }
    }
}

/**
 * The data nodes' pick: a bone of this element's bone system (Bone data; none picked = its first), or a particle
 * system of the scene (Particle system, Particle data). Stored in [GNode.ref].
 */
@Composable
private fun DataRefRow(n: GNode, ed: NodeEd) {
    var open by remember { mutableStateOf(false) }
    val bones = n.type == com.subspace.stickerlab.anim.DataNodes.BONE
    val boneSystem = ed.doc.element(ed.elId)?.boneSystem
    val items: List<Pair<String, String>> = if (bones) boneSystem?.tree().orEmpty().map { it.bone.id to boneSystem!!.nameOf(it.bone) }.orEmpty()
    else ed.doc.elements.filter { it.kind == com.subspace.stickerlab.data.ElementKind.PARTICLES }.map { it.id to it.name.ifBlank { it.kind.label } }
    val cur = items.firstOrNull { it.first == n.ref }
    val none = if (bones) "First bone" else "Pick a particle system"
    Box(Modifier.fillMaxWidth().height(NodeLayout.PROP.dp).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(
            (cur?.second ?: none) + " ▾", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (cur == null && !bones) Color(0xFFE5484D) else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth().clip(nodeCorners(4f)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable { open = true }.padding(horizontal = 6.dp, vertical = 3.dp),
        )
        DropdownMenu(open, { open = false }) {
            if (items.isEmpty()) Text(if (bones) "This element has no bones (Edit bones)" else "No particle systems in the scene", fontSize = 12.sp, modifier = Modifier.padding(12.dp))
            items.forEach { (id, name) ->
                DropdownMenuItem(
                    text = { Text(name, fontSize = 13.sp, fontWeight = if (id == n.ref) FontWeight.SemiBold else FontWeight.Normal) },
                    onClick = { ed.setGraph(false) { g -> g.copy(nodes = g.nodes.map { if (it.id == n.id) it.copy(ref = id) else it }) }; open = false },
                )
            }
        }
    }
}

// ---- the color ramp ---------------------------------------------------------------------------------

/** The stops of color ramp [id] in [m] (position, color), in their stored order. */
internal fun rampStops(m: Effect, id: String): List<Pair<Float, Int>> {
    val def = NodeLib.def(NodeLib.COLOR_RAMP)!!
    val n = NodePlansProp.ramp(m, id)
    return (0 until n).map { i ->
        (m.params["$id.s$i"] ?: def.input("s$i")!!.def[0]) to (m.colors["$id.c$i"] ?: def.input("c$i")!!.defColor)
    }
}

/** [m] with ramp [id]'s stops [st] (2..8, kept in this order: the node sorts them by position). */
internal fun withRamp(m: Effect, id: String, st: List<Pair<Float, Int>>): Effect {
    val s = st.take(8)
    if (s.size < 2) return m
    val p = m.params.filterKeys { k -> (0 until 8).none { k == "$id.s$it" } && k != "$id.n" }.toMutableMap()
    val c = m.colors.filterKeys { k -> (0 until 8).none { k == "$id.c$it" } }.toMutableMap()
    p["$id.n"] = s.size.toFloat()
    s.forEachIndexed { i, (pos, col) -> p["$id.s$i"] = pos.coerceIn(0f, 1f); c["$id.c$i"] = col }
    return m.copy(params = p, colors = c)
}

private object NodePlansProp {
    fun ramp(m: Effect, id: String) = com.subspace.stickerlab.anim.NodePlans.prop(m, id, "n").coerceIn(2, 8)
}

@Composable
private fun RampBar(id: String, m: Effect, modifier: Modifier) {
    val st = rampStops(m, id).sortedBy { it.first }
    Canvas(modifier.clip(RoundedCornerShape(4.dp)).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))) {
        // a checkerboard behind (alpha)
        val sq = size.height / 2f
        var x = 0f; var k = 0
        while (x < size.width) {
            drawRect(if (k % 2 == 0) Color(0xFFBDBDBD) else Color.White, Offset(x, 0f), androidx.compose.ui.geometry.Size(sq, sq))
            drawRect(if (k % 2 == 1) Color(0xFFBDBDBD) else Color.White, Offset(x, sq), androidx.compose.ui.geometry.Size(sq, sq))
            x += sq; k++
        }
        val stops = st.map { (p, c) -> p.coerceIn(0f, 1f) to Color(c) }.toTypedArray()
        drawRect(Brush.horizontalGradient(*stops, startX = 0f, endX = size.width))
        for ((p, _) in st) drawLine(Color.Black, Offset(p * size.width, size.height * 0.6f), Offset(p * size.width, size.height), 2f)
    }
}

/** The stops of color ramp [id] in the gradient editor of the Gradient effect ([GradientStopsEditor]). */
@Composable
internal fun RampEditor(id: String, ed: NodeEd, m: Effect, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val st = rampStops(m, id).map { Gradients.Stop(it.first.coerceIn(0f, 1f), it.second) }
    // the picker and the property panel work on stored values: the stops are written out first
    fun stored() {
        val mm = ed.mod()
        val n = NodePlansProp.ramp(mm, id)
        if ((0 until n).any { "$id.c$it" !in mm.colors || "$id.s$it" !in mm.params }) ed.change(false) { x, g -> withRamp(x.copy(graph = g), id, rampStops(x, id)) }
    }
    // a finger on it is its own: the node canvas under it neither pans nor deselects
    Surface(
        modifier.fillMaxWidth().padding(8.dp).claimsCanvas().pointerInput(Unit) { detectTapGestures { } },
        shape = RoundedCornerShape(12.dp), tonalElevation = 8.dp, shadowElevation = 8.dp,
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Color ramp", fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                TextButton(onClick = onDone) { Text("Done") }
            }
            GradientStopsEditor(
                "ramp:${m.id}:$id", st,
                { list, live -> ed.change(live) { x, g -> withRamp(x.copy(graph = g), id, list.map { it.pos to it.color }) } },
                ed.commit,
                colorPath = { i -> stored(); Props.modColor(ed.elId, m.id, "$id.c$i") },
                title = { i -> "Color ramp: stop ${i + 1}" },
                onColor = ed.onColor,
                placePath = { i -> stored(); Props.modParam(ed.elId, m.id, "$id.s$i") },
            )
        }
    }
}

/**
 * An operation choice shown by its symbol (Math, Vector math): the card's field the symbol and the
 * name; open, the operations as small symbol tiles in their groups.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun OpPicker(p: Prop, v: Int, glyphs: Pair<List<String>, List<Pair<String, IntRange>>>, modifier: Modifier, compact: Boolean = false, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val sym = glyphs.first
    val accent = MaterialTheme.colorScheme.primary
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable { open = true }.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OpGlyph(sym.getOrElse(v) { "?" }, Modifier.size(width = 30.dp, height = 18.dp), accent.copy(alpha = 0.18f), accent)
            if (!compact) Text(p.options.getOrElse(v) { "?" }, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 5.dp))
            else Spacer(Modifier.weight(1f))
            Text("▾", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OpMenu(open, { open = false }, p, v, glyphs) { onPick(it); open = false }
    }
}

/** The operations as small symbol tiles in their groups ([v]: the one chosen, -1 none). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun OpMenu(open: Boolean, onDismiss: () -> Unit, p: Prop, v: Int, glyphs: Pair<List<String>, List<Pair<String, IntRange>>>, onPick: (Int) -> Unit) {
    val (sym, groups) = glyphs
    // a bar of the groups (Functions first shown); the chosen group's operations under it
    var tab by remember(open) { mutableIntStateOf(groups.indexOfFirst { it.first == "Functions" }.coerceAtLeast(0)) }
    DropdownMenu(open, onDismiss, modifier = Modifier.width(272.dp)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            groups.forEachIndexed { gi, (name, range) ->
                val on = gi == tab
                val has = v in range
                Text(
                    name + if (has && !on) " •" else "", fontSize = 11.sp, maxLines = 1,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp))
                        .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable { tab = gi }.padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        groups.getOrNull(tab)?.let { (_, range) ->
            androidx.compose.foundation.layout.FlowRow(
                Modifier.padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (i in range) {
                    if (i >= p.options.size) continue
                    val on = i == v
                    Column(
                        Modifier.size(width = 48.dp, height = 40.dp).clip(RoundedCornerShape(6.dp))
                            .background(if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest)
                            .clickable { onPick(i) }.padding(2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Text(sym.getOrElse(i) { "?" }, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, style = TightText,
                            color = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                        Text(p.options[i], fontSize = 7.sp, lineHeight = 8.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = TightText)
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** An operation's symbol in a small rounded box. */
@Composable
internal fun OpGlyph(text: String, modifier: Modifier, bg: Color, ink: Color) {
    Box(modifier.clip(RoundedCornerShape(4.dp)).background(bg), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ink, maxLines = 1, style = TightText)
    }
}
