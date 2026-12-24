package com.subspace.stickerlab.ui.art

import android.graphics.Bitmap
import com.subspace.stickerlab.art.ArtBlend
import com.subspace.stickerlab.art.ArtDoc
import com.subspace.stickerlab.art.ArtGeometry
import com.subspace.stickerlab.art.ArtIds
import com.subspace.stickerlab.art.ArtKind
import com.subspace.stickerlab.art.ArtMask
import com.subspace.stickerlab.art.ArtMatrix
import com.subspace.stickerlab.art.ArtNode
import com.subspace.stickerlab.art.ArtOp
import com.subspace.stickerlab.art.ArtOutlines
import com.subspace.stickerlab.art.ArtPixels
import com.subspace.stickerlab.art.ArtPlace
import com.subspace.stickerlab.art.ArtRenderer
import com.subspace.stickerlab.art.ArtSelection
import com.subspace.stickerlab.art.ArtShape
import com.subspace.stickerlab.art.ArtShapeKind
import com.subspace.stickerlab.art.ArtShapes
import com.subspace.stickerlab.art.ArtTree
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/* What the Shape Builder does with whole parts: adding, arranging, converting, masking, the canvas. */

/** "Star 2" when there is a "Star" already. */
private fun ArtStudio.freeName(wanted: String): String {
    val taken = ArtTree.all(doc.nodes).mapTo(HashSet()) { it.title }
    if (wanted !in taken) return wanted
    return generateSequence(2) { it + 1 }.map { "$wanted $it" }.first { it !in taken }
}

/** Puts [n] in front of the selected part (into a selected open group) and selects it. */
internal fun ArtStudio.insert(n: ArtNode, live: Boolean = false) {
    val at = selected
    set { it.copy(doc = ArtTree.insert(it.doc, n, at?.id, into = at?.isGroup == true && !at.folded), selected = n.id, onMask = false, point = null) }
    draw()
    if (!live) commit()
}

/** The center of the canvas in the space a part inserted now would sit in. */
private fun ArtStudio.center(): ArtPlace {
    val x = doc.x + doc.w / 2f; val y = doc.y + doc.h / 2f
    val inv = insertSpace().inverse() ?: return ArtPlace(x, y)
    return ArtPlace(inv.x(x, y), inv.y(x, y))
}

/** Space of the list a new part goes into → canvas space. */
internal fun ArtStudio.insertSpace(): ArtMatrix {
    val trail = ArtTree.trail(doc, state.value.selected)
    val at = trail.lastOrNull()
    return ArtMatrix.ofGroups(if (at?.isGroup == true && !at.folded) trail else trail.dropLast(1))
}

fun ArtStudio.addShape(kind: ArtShapeKind) {
    val s = doc.long * 0.45f
    val h = if (kind == ArtShapeKind.LINE || kind == ArtShapeKind.WAVE) s * 0.3f else s
    set { it.copy(shapeKind = kind) }
    insert(ArtNode(name = freeName(kind.label), kind = ArtKind.SHAPE, shape = ArtShape(kind, s, h), style = state.value.style, place = center()))
}

fun ArtStudio.addGroup() = insert(ArtNode(name = freeName("Group"), kind = ArtKind.GROUP))

fun ArtStudio.addPixels(): String {
    val inv = insertSpace().inverse() ?: ArtMatrix()
    val n = ArtNode(name = freeName("Layer"), kind = ArtKind.PIXELS, pixels = canvasPixels(doc), place = ArtMatrix.place(inv))
    insert(n)
    return n.id
}

/** An imported picture as a pixel layer, fitted into the canvas. */
fun ArtStudio.addPicture(b: Bitmap, name: String = "Picture") {
    val k = (doc.w / b.width.toFloat()).coerceAtMost(doc.h / b.height.toFloat()).coerceAtMost(1f)
    val px = ArtPixels(-b.width / 2f, -b.height / 2f, b.width, b.height)
    working[px.rev] = b.copy(Bitmap.Config.ARGB_8888, true)
    insert(ArtNode(name = freeName(name), kind = ArtKind.PIXELS, pixels = px, place = center().copy(scaleX = k, scaleY = k)))
}

fun ArtStudio.duplicate() {
    val n = selected ?: return
    val copy = ArtTree.copyOf(n, freeName(n.title))
    work {
        // each copy gets pixels of its own to paint on
        val own = ownPictures(copy)
        set { it.copy(doc = ArtTree.insert(it.doc, own, n.id, into = false), selected = own.id, point = null) }
        commitNow(); draw()
    }
}

/** [n] with new names for its pictures (drawn on from now on independently of the ones they were copied from). */
private fun ArtStudio.ownPictures(n: ArtNode): ArtNode {
    fun p(p: ArtPixels): ArtPixels {
        val next = p.copy(rev = ArtIds.new())
        working[p.rev]?.let { working[next.rev] = it.copy(Bitmap.Config.ARGB_8888, true) }
        return next
    }
    return n.copy(children = n.children.map { ownPictures(it) }, pixels = n.pixels?.let(::p), mask = n.mask?.let { it.copy(pixels = p(it.pixels)) })
}

fun ArtStudio.remove(id: String? = state.value.selected) {
    val n = ArtTree.find(doc, id) ?: return
    val list = ArtTree.siblings(doc, n.id)
    val i = list.indexOfFirst { it.id == n.id }
    val next = list.getOrNull(i - 1) ?: list.getOrNull(i + 1) ?: ArtTree.parent(doc, n.id)
    set { it.copy(doc = ArtTree.remove(it.doc, n.id), selected = next?.id, onMask = false, point = null, pen = null) }
    draw(); commit()
}

fun ArtStudio.drop(id: String, target: String, where: ArtTree.Drop) = edit { ArtTree.move(it, id, target, where) }
fun ArtStudio.step(by: Int) { state.value.selected?.let { id -> edit { ArtTree.step(it, id, by) } } }

fun ArtStudio.groupSelected() {
    val n = selected ?: return
    val g = ArtNode(name = freeName("Group"), kind = ArtKind.GROUP)
    set { it.copy(doc = ArtTree.group(it.doc, n.id, g), selected = g.id) }
    draw(); commit()
}

fun ArtStudio.ungroup() {
    val g = selected?.takeIf { it.isGroup } ?: return
    set { it.copy(doc = ArtTree.ungroup(it.doc, g.id), selected = g.children.lastOrNull()?.id) }
    draw(); commit()
}

/** The selected outline and the one below it become one shape: this one does [op] to that one. Both stay editable. */
fun ArtStudio.combineBelow(op: ArtOp) {
    val n = selected ?: return
    val list = ArtTree.siblings(doc, n.id)
    val below = list.getOrNull(list.indexOfFirst { it.id == n.id } - 1)
    if (!n.styled || below?.styled != true) return say("Needs a shape or path with another one right below it")
    // onto a combined group: one more part of it
    if (below.isGroup) {
        edit { d -> ArtTree.update(ArtTree.move(d, n.id, below.id, ArtTree.Drop.INTO), n.id) { it.copy(op = op, clip = false) } }
        return
    }
    val g = ArtNode(name = freeName("Combined"), kind = ArtKind.GROUP, combine = true, style = below.style, clip = below.clip)
    edit { d -> ArtTree.update(ArtTree.move(ArtTree.group(d, below.id, g), n.id, g.id, ArtTree.Drop.INTO), n.id) { it.copy(op = op, clip = false) } }
    set { it.copy(selected = g.id) }
}

/** The selected primitive or combined group as a free path. */
fun ArtStudio.toPath() {
    val n = selected ?: return
    val path = when {
        n.kind == ArtKind.SHAPE -> n.shape?.let { ArtShapes.outline(it) }
        n.isGroup && n.combine -> ArtOutlines.of(n)?.let { ArtGeometry.fromAndroid(it) }
        else -> null
    } ?: return
    editNode { it.copy(kind = ArtKind.PATH, path = path, shape = null, combine = false, children = emptyList()) }
    setTool(ArtTool.POINTS)
}

/** Only [nodes], sitting where the parts of the list of [id] sit. */
private fun ArtDoc.alone(id: String, nodes: List<ArtNode>): ArtDoc {
    val groups = ArtTree.trail(this, id).dropLast(1)
    val inside = groups.foldRight(nodes) { g, inner -> listOf(ArtNode(id = g.id, kind = ArtKind.GROUP, place = g.place, children = inner)) }
    return copy(nodes = inside, parallax = parallax.copy(on = false))
}

/** [d] drawn at one pixel per art unit. (On the worker.) */
internal fun ArtStudio.picture(d: ArtDoc): Bitmap =
    ArtRenderer(pixels = this).render(d, ArtRenderer.Shot(1f, state.value.time, maxFx = ArtDoc.MAX_SIZE))

/** Part [id] alone as it covers the canvas. (On the worker.) */
internal fun ArtStudio.pictureOf(id: String): Bitmap? = ArtTree.find(doc, id)?.let { n ->
    picture(doc.alone(id, listOf(n.copy(opacity = 1f, blend = ArtBlend.NORMAL, clip = false, visible = true))))
}

/** A pixel layer with [b], which covers the canvas, for the list that holds [id]. (On the worker.) */
private fun ArtStudio.layer(id: String, b: Bitmap, name: String): ArtNode {
    val px = canvasPixels(doc)
    working[px.rev] = b
    val inv = ArtMatrix.ofGroups(ArtTree.trail(doc, id).dropLast(1)).inverse() ?: ArtMatrix()
    return ArtNode(name = name, kind = ArtKind.PIXELS, pixels = px, place = ArtMatrix.place(inv))
}

/** The selected part (a group: with all in it) as one pixel layer; [withFx] = its effects as they look now are painted in, else they stay on it. */
fun ArtStudio.toPixels(withFx: Boolean) {
    val id = state.value.selected ?: return
    work {
        val n = ArtTree.find(doc, id) ?: return@work
        val bare = n.copy(opacity = 1f, blend = ArtBlend.NORMAL, clip = false, visible = true, depth = 0f, fx = if (withFx) n.fx else emptyList())
        val l = layer(id, picture(doc.alone(id, listOf(bare))), n.title).copy(
            id = n.id, visible = n.visible, opacity = n.opacity, blend = n.blend, clip = n.clip, depth = n.depth,
            fx = if (withFx) emptyList() else n.fx, fxOn = n.fxOn,
        )
        set { it.copy(doc = ArtTree.update(it.doc, id) { l }, onMask = false, point = null) }
        commitNow(); draw()
    }
}

/** The selected part and the one below it as one pixel layer. */
fun ArtStudio.mergeDown() {
    val id = state.value.selected ?: return
    work {
        val list = ArtTree.siblings(doc, id)
        val i = list.indexOfFirst { it.id == id }
        val n = list.getOrNull(i) ?: return@work
        val below = list.getOrNull(i - 1) ?: return@work say("There is nothing below it")
        val pair = listOf(below.copy(blend = ArtBlend.NORMAL, clip = false, depth = 0f), n.copy(depth = 0f))
        val l = layer(id, picture(doc.alone(id, pair)), below.title).copy(blend = below.blend, clip = below.clip, depth = below.depth)
        set { it.copy(doc = ArtTree.remove(ArtTree.update(it.doc, below.id) { l }, id), selected = l.id, onMask = false, point = null) }
        commitNow(); draw()
    }
}

/** The whole drawing as it looks now as a new pixel layer in front (the parts stay, hidden with [hide]). */
fun ArtStudio.flatten(hide: Boolean) = work {
    val d = doc
    val px = canvasPixels(d)
    working[px.rev] = picture(d)
    val l = ArtNode(name = freeName("Flattened"), kind = ArtKind.PIXELS, pixels = px)
    set { u -> u.copy(doc = u.doc.copy(nodes = u.doc.nodes.map { if (hide) it.copy(visible = false) else it } + l), selected = l.id, onMask = false, point = null) }
    commitNow(); draw()
}

// ---- masks ------------------------------------------------------------------------------------

/** A mask for the selected part: from the selected area, else showing everything. Painting goes onto it from now on. */
fun ArtStudio.addMask() {
    val id = state.value.selected ?: return
    work {
        val d = doc
        val n = ArtTree.find(d, id) ?: return@work
        val space = ArtMatrix.ofGroups(ArtTree.trail(d, id).dropLast(1))
        val px = maskArea(d, space)
        val b = Bitmap.createBitmap(px.w, px.h, Bitmap.Config.ARGB_8888)
        val area = state.value.area
        if (area == null) b.eraseColor(0xFFFFFFFF.toInt()) else {
            val m = (space * ArtMatrix.move(px.x, px.y)).inverse()?.let { it * ArtMatrix.move(d.x, d.y) } ?: ArtMatrix()
            val seen = area.mapped(px.w, px.h, m).toBitmap(0xFFFFFFFF.toInt())
            android.graphics.Canvas(b).drawBitmap(seen, 0f, 0f, null)
        }
        working[px.rev] = b
        set { u ->
            u.copy(
                doc = ArtTree.update(u.doc, id) { it.copy(mask = ArtMask(pixels = px, at = n.place)) },
                onMask = true, area = null, tool = if (u.tool.brushes) u.tool else ArtTool.ERASER,
            )
        }
        commitNow(); draw()
    }
}

/** The rectangle of the canvas as seen from [space], no larger than a layer may be. */
private fun maskArea(d: ArtDoc, space: ArtMatrix): ArtPixels {
    val inv = space.inverse() ?: return canvasPixels(d)
    val xs = listOf(d.x, d.x + d.w); val ys = listOf(d.y, d.y + d.h)
    val pts = xs.flatMap { x -> ys.map { y -> inv.x(x, y) to inv.y(x, y) } }
    val l = floor(pts.minOf { it.first }); val t = floor(pts.minOf { it.second })
    val w = ceil(pts.maxOf { it.first } - l).toInt(); val h = ceil(pts.maxOf { it.second } - t).toInt()
    return ArtPixels(l, t, w.coerceIn(1, ArtDoc.MAX_SIZE), h.coerceIn(1, ArtDoc.MAX_SIZE))
}

fun ArtStudio.removeMask() { set { it.copy(onMask = false) }; editNode { it.copy(mask = null) } }
fun ArtStudio.paintMask(on: Boolean) = set { it.copy(onMask = on && selected?.mask != null, tool = if (on && !it.tool.brushes) ArtTool.BRUSH else it.tool) }

/** The selected part's visible pixels as the selected area. */
fun ArtStudio.areaOfPart() {
    val id = state.value.selected ?: return
    work { pictureOf(id)?.let { b -> set { it.copy(area = ArtSelection.ofAlpha(b)) } } }
}

// ---- placing and the canvas -------------------------------------------------------------------

/** Mirrors the selected part where it is. */
fun ArtStudio.flip(horizontal: Boolean) {
    val n = selected ?: return
    val b = ArtOutlines.bounds(n) ?: return
    editNode { e ->
        // about the middle of its box, which stays in place
        val m = ArtMatrix.of(e.place)
        val p = e.place.copy(scaleX = if (horizontal) -e.place.scaleX else e.place.scaleX, scaleY = if (horizontal) e.place.scaleY else -e.place.scaleY)
        val q = ArtMatrix.of(p)
        e.copy(place = p.copy(x = p.x + m.x(b.centerX(), b.centerY()) - q.x(b.centerX(), b.centerY()), y = p.y + m.y(b.centerX(), b.centerY()) - q.y(b.centerX(), b.centerY())))
    }
}

/** Puts the middle of the selected part on the middle of the canvas ([x] / [y]: in that direction). */
fun ArtStudio.centerPart(x: Boolean = true, y: Boolean = true) {
    val n = selected ?: return
    val b = ArtOutlines.bounds(n) ?: return
    val groups = ArtMatrix.ofGroups(ArtTree.trail(doc, n.id).dropLast(1))
    val w = groups * ArtMatrix.of(n.place)
    val dx = if (x) doc.x + doc.w / 2f - w.x(b.centerX(), b.centerY()) else 0f
    val dy = if (y) doc.y + doc.h / 2f - w.y(b.centerX(), b.centerY()) else 0f
    val inv = groups.inverse() ?: return
    editNode { it.copy(place = it.place.copy(x = it.place.x + inv.a * dx + inv.c * dy, y = it.place.y + inv.b * dx + inv.d * dy)) }
}

/** The canvas cut to what is drawn, with [room] of its size left around it. The element keeps its place in the scene. */
fun ArtStudio.cropCanvas(room: Float = 0.04f) = work {
    val b = picture(doc.copy(parallax = doc.parallax.copy(on = false)))
    val r = ArtSelection.ofAlpha(b).bounds ?: return@work say("Nothing is drawn yet")
    val gap = ceil(max(r.width(), r.height()) * room)
    val w = (r.width() + 2 * gap).toInt().coerceIn(ArtDoc.MIN_SIZE, ArtDoc.MAX_SIZE)
    val h = (r.height() + 2 * gap).toInt().coerceIn(ArtDoc.MIN_SIZE, ArtDoc.MAX_SIZE)
    set { u -> u.copy(doc = u.doc.copy(x = u.doc.x + r.left - gap, y = u.doc.y + r.top - gap, w = w, h = h), area = null) }
    commitNow(); draw()
}

/** Another canvas size about the same middle; the parts stay. */
fun ArtStudio.sizeCanvas(w: Int, h: Int) {
    val nw = w.coerceIn(ArtDoc.MIN_SIZE, ArtDoc.MAX_SIZE); val nh = h.coerceIn(ArtDoc.MIN_SIZE, ArtDoc.MAX_SIZE)
    edit { it.copy(x = it.x - floor((nw - it.w) / 2f), y = it.y - floor((nh - it.h) / 2f), w = nw, h = nh) }
    set { it.copy(area = null) }
}
