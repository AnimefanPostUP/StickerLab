package com.subspace.stickerlab.anim

import android.graphics.RectF
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Grabs
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.data.Props

/**
 * Which finished frames an edit leaves as they are: those in which the elements it changed are not
 * seen, neither before nor after (hidden, faded out, outside the frame), when nothing else depends
 * on them. Only what is certain counts; anything unusual = every frame is drawn again.
 */
object FrameReuse {
    /** Off: every frame is drawn again after an edit (to compare). */
    @Volatile var enabled = true

    /** Per frame: true = it looks the same in [a0] and [b0]; null = none does. */
    fun same(a0: AnimDoc, b0: AnimDoc, size: Int, src: ImageSource): BooleanArray? =
        if (!enabled) null else runCatching { compute(Migration.upgrade(a0), Migration.upgrade(b0), size, src) }.getOrNull()

    private fun compute(a: AnimDoc, b: AnimDoc, size: Int, src: ImageSource): BooleanArray? {
        val n = a.output.frames
        if (n != b.output.frames || n < 1) return null
        // moments mixed with others, live values, whole pictures read by others
        for (d in listOf(a, b)) {
            if (d.livePose != null || d.links.isNotEmpty()) return null
            if (d.elements.any { it.kind == ElementKind.FAKE_TIME || it.kind == ElementKind.FAKE_MOTION }) return null
            // (the camera's depth effects: every element's depth goes by how many there are)
            if (DepthFx.wanted(d.camera.mods)) return null
            if (Buffers.used(d)) return null
        if ((d.elements + d.camera).any { Grabs.read(it.mods).isNotEmpty() || DepthPicture.readsScene(it.mods) || Moments.watchesScene(it.mods) }) return null
        }
        val changed = changed(a, b) ?: return null
        // effects over children reach further than the one they are on
        if (com.subspace.stickerlab.data.RenderSteps.used(a) || com.subspace.stickerlab.data.RenderSteps.used(b)) return null
        for (d in listOf(a, b)) for (id in changed) d.element(id)?.let { if (!plain(it)) return null }
        // the element the camera takes as zero depth moves how all others are seen
        if (listOf(a, b).any { it.camera.zeroAt in changed }) return null
        // without them both are the same scene, in which nothing hangs on them
        val restA = without(a, changed); val restB = without(b, changed)
        if (restA != restB) return null
        if (changed.isEmpty()) return BooleanArray(n) { true }
        val alone = ElementKeys(restA)
        val ids = restA.elements.map { it.id } + restA.camera.id
        for (d in listOf(a, b)) { val k = ElementKeys(d); if (ids.any { k.key(it) != alone.key(it) }) return null }
        val out = BooleanArray(n) { i ->
            listOf(a, b).all { d -> SceneEval(d, i / n.toFloat(), size, src).let { ev -> changed.all { unseen(ev, it) } } }
        }
        return out.takeIf { o -> o.any { it } }
    }

    /** The elements that differ, or whose curves do; null = something else differs. */
    private fun changed(a: AnimDoc, b: AnimDoc): Set<String>? {
        val out = HashSet<String>()
        for (id in a.elements.map { it.id } + b.elements.map { it.id }) {
            val x = a.element(id); val y = b.element(id)
            if (x !== y && x != y) out += id
        }
        val da = a.drivers.groupBy { Props.elementOf(it.path) }; val db = b.drivers.groupBy { Props.elementOf(it.path) }
        for (id in da.keys + db.keys) if (da[id] != db[id]) out += id ?: return null
        return out
    }

    /** [d] without the elements [ids] and their curves, and without what is only for the editor. */
    private fun without(d: AnimDoc, ids: Set<String>) = d.copy(
        elements = d.elements.filter { it.id !in ids }, drivers = d.drivers.filter { Props.elementOf(it.path) !in ids },
        output = OutputSettings(frames = d.output.frames), ranges = emptyList(), freeSlides = emptyList(), steps = emptyList(), menuParts = emptyMap(), wholes = d.wholes.filter { p -> d.drivers.any { it.path == p } || d.links.any { it.target == p } }, markers = emptyList(), globals = emptyList(),
    )

    /** Drawn onto what is below it and nothing more: no container, nothing cut out of the frame or drawn after the camera. */
    private fun plain(el: Element): Boolean =
        el.kind.draws && el.mods.none { it.on && (it.blend == ModBlend.MASK || ScreenDefault.on(it, el)) }

    private fun unseen(ev: SceneEval, id: String): Boolean {
        val el = ev.doc.element(id) ?: return true
        if (!ev.doc.shown(el)) return true
        val st = ev.state(id) ?: return true
        // (as now, with the effects of FX Bundles)
        if (!plain(st.el)) return false
        if ((ev.doc.opacityOf(el) * 255).toInt() == 0) return true
        if (!el.kind.pictured) return false
        if (st.wrapX != 0f || FrameRenderer.textMods(st.el).isNotEmpty() || st.el.boneSystem.bones.isNotEmpty()) return false
        val mods = st.el.mods.filter { it.on && it.opacity > 0f }
        // (its copies may be at other depths)
        if (mods.any { it.type == EffectType.NODE_FX }) return false
        // only effects known to stay near the picture
        if (!mods.all { it.type in NEAR || (it.clip && it.spec.clip && (it.spec.group == EffectGroup.COLOR || it.spec.group == EffectGroup.FILTER)) }) return false
        val s = ev.s
        val r = RectF(ev.bounds(st))
        val room = EffectReach.of(mods, s, maxOf(r.width(), r.height()) / 2) + 0.01f * s + 2f
        r.inset(-room, -room)
        ev.filmedView(id)?.mapRect(r)
        return r.right <= 0f || r.bottom <= 0f || r.left >= s || r.top >= s
    }

    private val NEAR = setOf(EffectType.GLOW, EffectType.OUTLINE, EffectType.SHADOW, EffectType.BLUR)
}
