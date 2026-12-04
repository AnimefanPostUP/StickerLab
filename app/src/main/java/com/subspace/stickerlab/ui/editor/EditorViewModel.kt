package com.subspace.stickerlab.ui.editor

import android.graphics.Matrix

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.subspace.stickerlab.anim.FrameRenderer
import com.subspace.stickerlab.anim.GifExport
import com.subspace.stickerlab.anim.MatrixMath
import com.subspace.stickerlab.anim.SceneEval
import com.subspace.stickerlab.anim.StickerCache
import com.subspace.stickerlab.anim.StickerPrep
import com.subspace.stickerlab.data.Anchor
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.AnchorRef
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AppPrefs
import com.subspace.stickerlab.data.ClipEntry
import com.subspace.stickerlab.data.ClipKind
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Ids
import com.subspace.stickerlab.data.LabClipboard
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.data.LinkKind
import com.subspace.stickerlab.data.Links
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.Prefab
import com.subspace.stickerlab.data.PrefabKind
import com.subspace.stickerlab.data.PrefabRepository
import com.subspace.stickerlab.data.Prefabs
import com.subspace.stickerlab.data.BundleSettings
import com.subspace.stickerlab.data.BundleTarget
import com.subspace.stickerlab.data.PropLink
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.VisualMod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.ceil
import kotlin.math.max

/** What a tap on the preview places while the anchor mode is on. */
data class Placing(
    val kind: Kind,
    /** Anchor id, property path of an effect's anchor, or element id. */
    val id: String,
    val label: String,
) {
    enum class Kind { ANCHOR, EFFECT_ANCHOR, ELEMENT }
}

/** Marks drawn over the preview (frame coordinates 0..1). */
data class Overlay(
    val anchors: List<AnchorMark> = emptyList(),
    /** Selected element: its four corners (closed outline) and its center. */
    val selection: List<Pair<Float, Float>> = emptyList(),
    val selectionCenter: Pair<Float, Float>? = null,
    /** Effect anchors of the selected element (own points). */
    val pivots: List<AnchorMark> = emptyList(),
    /** Empties (invisible placeholders): their origin and axes. */
    val empties: List<EmptyMark> = emptyList(),
    /** Selected element inside another one: line from the parent's origin to the element. */
    val parentLine: List<Pair<Float, Float>> = emptyList(),
)

/** An Empty on the preview: origin ([x], [y]) and the ends of its local X / Y axes. */
data class EmptyMark(val x: Float, val y: Float, val ax: Float, val ay: Float, val bx: Float, val by: Float, val selected: Boolean)

data class AnchorMark(val id: String, val name: String, val x: Float, val y: Float, val color: Int, val selected: Boolean)

data class EditorUi(
    val loaded: Boolean = false,
    val doc: AnimDoc = AnimDoc(),
    val title: String = "",
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val exporting: Boolean = false,
    val progress: Float = 0f,
    /** Last saved GIF (gallery), for the share button. */
    val exportedUri: Uri? = null,
    /** A finished GIF waiting to be handed to the share sheet. */
    val shareUri: Uri? = null,
    val message: String? = null,
    /** The element the tabs edit. */
    val selectedId: String? = null,
    val selectedAnchorId: String? = null,
    /** Anchor mode: what a tap on the preview places (null = off). */
    val placing: Placing? = null,
    val showAnchors: Boolean = false,
    val importing: Boolean = false,
) {
    val selected: Element? get() = doc.element(selectedId) ?: doc.elements.lastOrNull { it.kind == ElementKind.STICKER } ?: doc.elements.lastOrNull()
}

/**
 * Editor state: the scene document with undo / redo (links are re-applied on every change), the
 * live preview (frames rendered on demand on one background thread and cached until the
 * document changes), the hierarchy (stickers, particle systems, groups), anchors, the clipboard
 * slots and property links, preset thumbnails and GIF export.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EditorViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    val appPrefs = AppPrefs.get(app)
    val prefabRepo = PrefabRepository(app)
    val clipboard = LabClipboard.get(app)

    private val _ui = MutableStateFlow(EditorUi())
    val ui: StateFlow<EditorUi> = _ui.asStateFlow()

    private val _frame = MutableStateFlow<ImageBitmap?>(null)
    /** The preview frame on screen. */
    val frame: StateFlow<ImageBitmap?> = _frame.asStateFlow()
    private val _overlay = MutableStateFlow(Overlay())
    val overlay: StateFlow<Overlay> = _overlay.asStateFlow()
    private val _index = MutableStateFlow(0)
    val index: StateFlow<Int> = _index.asStateFlow()
    private val _playing = MutableStateFlow(true)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()
    private val _sourceImage = MutableStateFlow<ImageBitmap?>(null)
    /** The selected sticker as imported (shown while picking a key color). */
    val sourceImage: StateFlow<ImageBitmap?> = _sourceImage.asStateFlow()
    /** Animated prefab thumbnails by prefab id. */
    private val _thumbs = MutableStateFlow<Map<String, List<ImageBitmap>>>(emptyMap())
    val thumbs: StateFlow<Map<String, List<ImageBitmap>>> = _thumbs.asStateFlow()
    private val _imageThumbs = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    /** Small pictures of the project's stickers (hierarchy). */
    val imageThumbs: StateFlow<Map<String, ImageBitmap>> = _imageThumbs.asStateFlow()

    private var dir: File? = null
    private var projectId = ""
    /** Full-size pictures (export) and preview-size ones, by file name. */
    @Volatile private var images: Map<String, Bitmap> = emptyMap()
    @Volatile private var previews: Map<String, Bitmap> = emptyMap()
    private var imagesVersion = 0
    private val history = ArrayList<AnimDoc>()
    private var historyPos = -1

    // preview rendering: one thread, so the renderer's bitmaps are never shared
    private val renderThread = Dispatchers.Default.limitedParallelism(1)
    private val renderer = FrameRenderer(PREVIEW)
    private val previewCache = StickerCache({ previews }) { el -> previewEdge(el) }
    private var cacheDoc: AnimDoc? = null
    private var cacheVersion = -1
    private var cache: Array<ImageBitmap?> = emptyArray()
    private var loop: Job? = null
    private var saveJob: Job? = null
    private var exportJob: Job? = null
    private var thumbJob: Job? = null

    private fun previewEdge(el: Element) = ceil(PREVIEW * el.transform.size * el.transform.scale.coerceAtMost(2.5f) * 1.25f).toInt()

    fun load(id: String) {
        if (dir != null) return
        val d = LabStore.dir(ctx, id)
        dir = d
        projectId = id
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val doc = LabStore.loadDoc(d)
                    val names = (LabStore.images(d) + doc.elements.map { it.image }.filter { it.isNotEmpty() }).distinct()
                    val imgs = names.mapNotNull { n -> runCatching { n to LabStore.loadImage(d, n) }.getOrNull() }.toMap()
                    Triple(imgs, doc, LabStore.meta(d))
                }
            }
            r.onSuccess { (imgs, doc, meta) ->
                setImages(imgs)
                history.clear(); history += doc; historyPos = 0
                val sel = doc.elements.lastOrNull { it.kind == ElementKind.STICKER }?.id
                _ui.update { it.copy(loaded = true, doc = doc, title = meta.title, selectedId = sel) }
                updateSourceImage()
                startLoop()
            }.onFailure { e -> _ui.update { it.copy(message = "Could not open: ${e.message}") } }
        }
    }

    private fun setImages(imgs: Map<String, Bitmap>) {
        images = imgs
        previews = imgs.mapValues { (_, b) -> StickerPrep.scaleTo(b, PREVIEW * 2) }
        _imageThumbs.value = previews.mapValues { (_, b) -> StickerPrep.scaleTo(b, 96).asImageBitmap() }
        previewCache.clear()
        imagesVersion++
    }

    private fun updateSourceImage() {
        val el = _ui.value.selected
        _sourceImage.value = el?.takeIf { it.isSticker }?.let { previews[it.image] }?.asImageBitmap()
    }

    // ---- editing --------------------------------------------------------------------------

    /** Live change (while dragging): no undo step yet. Links are applied after every change. */
    fun update(f: (AnimDoc) -> AnimDoc) {
        _ui.update { it.copy(doc = Links.apply(f(it.doc))) }
    }

    /** Ends a change: one undo step (if anything changed) and an autosave. */
    fun commit() {
        val doc = _ui.value.doc
        if (historyPos >= 0 && history[historyPos] == doc) return
        while (history.size > historyPos + 1) history.removeAt(history.lastIndex)
        history += doc
        if (history.size > MAX_HISTORY) history.removeAt(0)
        historyPos = history.lastIndex
        publishHistory()
        scheduleSave()
    }

    fun edit(f: (AnimDoc) -> AnimDoc) { update(f); commit() }

    /** Edits the selected element. */
    fun editSel(live: Boolean = false, f: (Element) -> Element) {
        val id = _ui.value.selected?.id ?: return
        if (live) update { it.updateElement(id, f) } else edit { it.updateElement(id, f) }
    }

    fun undo() {
        if (historyPos <= 0) return
        historyPos--
        _ui.update { it.copy(doc = history[historyPos]) }
        publishHistory(); scheduleSave(); updateSourceImage()
    }

    fun redo() {
        if (historyPos >= history.lastIndex) return
        historyPos++
        _ui.update { it.copy(doc = history[historyPos]) }
        publishHistory(); scheduleSave(); updateSourceImage()
    }

    private fun publishHistory() =
        _ui.update { it.copy(canUndo = historyPos > 0, canRedo = historyPos < history.lastIndex) }

    // ---- prefabs --------------------------------------------------------------------------

    /** Picture for placeholders: the selected sticker's, else the first one's. */
    private fun placeholderImage(d: AnimDoc, sel: Element?): String? =
        sel?.takeIf { it.isSticker && !it.placeholder && it.image.isNotBlank() }?.image
            ?: d.elements.firstOrNull { it.isSticker && !it.placeholder && it.image.isNotBlank() }?.image

    /** Uses prefab [p] (see [PrefabKind] for where it goes). */
    fun applyPrefab(p: Prefab) {
        val u = _ui.value
        val sel = u.selected
        val (nd, id) = Prefabs.instantiate(u.doc, p, sel?.id, placeholderImage(u.doc, sel))
        edit { nd }
        select(id)
        showMessage(
            when (p.kind) {
                PrefabKind.FX_BUNDLE -> "FX Bundle \"${p.name}\" added" + (sel?.let { " to ${it.name}" } ?: " to the scene")
                PrefabKind.SCENE -> "Scene \"${p.name}\" set up (undo to go back)"
                else -> "\"${p.name}\" added"
            },
        )
    }

    /** Saves the selected element with its content ([wholeScene] = the whole scene) as prefab [name]. */
    fun savePrefab(name: String, wholeScene: Boolean) {
        val d = _ui.value.doc
        val p = if (wholeScene) Prefabs.captureScene(d, name) else _ui.value.selected?.let { Prefabs.captureElement(d, it.id, name) }
        if (p == null) { showMessage("Select an element first"); return }
        prefabRepo.save(p)
        showMessage("Saved to ${p.kind.label}")
    }

    fun deletePrefab(p: Prefab) = prefabRepo.delete(p)

    /**
     * A new FX Bundle in the selected element (it applies to it; in a folder / empty: to its
     * content), or at the top level for the whole scene.
     */
    fun addBundle() {
        val sel = _ui.value.selected
        val b = Element(
            id = Ids.new("fb"), name = "FX Bundle", kind = ElementKind.FX_BUNDLE, parentId = sel?.id,
            bundle = BundleSettings(target = BundleTarget.PARENT),
        )
        edit { d -> d.copy(elements = d.elements + b) }
        select(b.id)
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(600)
            withContext(Dispatchers.IO) { saveNow() }
        }
    }

    private fun saveNow() {
        val d = dir ?: return
        val doc = _ui.value.doc
        runCatching { LabStore.saveDoc(d, doc) }
        // thumbnail for the home screen (own renderer: not on the preview thread)
        runCatching {
            val r = FrameRenderer(THUMB)
            val src = StickerCache({ previews }) { el -> ceil(THUMB * el.transform.size * 1.3f).toInt() }
            LabStore.saveThumb(d, r.render(src, doc, frameForThumb(doc), doc.output.frames))
        }
    }

    /** A frame that shows the effect (frame 0 is often the plain rest position). */
    private fun frameForThumb(doc: AnimDoc) = doc.output.frames / 4

    // ---- hierarchy ------------------------------------------------------------------------

    fun select(id: String?) {
        _ui.update { it.copy(selectedId = id) }
        updateSourceImage()
    }

    /** Adds another sticker from [uri] (gallery / files) as a new element above the selection. */
    fun addSticker(uri: Uri) {
        val d = dir ?: return
        if (_ui.value.importing) return
        _ui.update { it.copy(importing = true) }
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val (name, title) = LabStore.addImage(ctx, d, uri)
                    Triple(name, title, LabStore.loadImage(d, name))
                }
            }
            r.onSuccess { (name, title, bmp) ->
                withContext(renderThread) { setImages(images + (name to bmp)) }
                val n = _ui.value.doc.elements.count { it.isSticker } + 1
                val el = Element(
                    id = Ids.new("st"), name = title.ifBlank { "Sticker $n" }, kind = ElementKind.STICKER, image = name,
                    transform = Transform(size = 0.45f, x = 0.5f + 0.08f * (n % 3 - 1), y = 0.5f),
                )
                insertElement(el)
                _ui.update { it.copy(importing = false) }
            }.onFailure { e -> _ui.update { it.copy(importing = false, message = "Could not load the picture: ${e.message}") } }
        }
    }

    /**
     * A new element above the selected one, or inside it when the selection is a folder or an
     * empty. Inside a coordinate system it starts on its parent's origin.
     */
    private fun insertElement(el: Element) {
        val sel = _ui.value.selected
        edit { d ->
            val container = sel?.takeIf { !it.kind.draws }
            val parent = container?.id ?: sel?.parentId
            var e = if (el.parentId == null && parent != null) el.copy(parentId = parent) else el
            if (e.parentId != null && d.copy(elements = d.elements + e).spaceParent(e) != null) {
                e = e.copy(transform = e.transform.copy(x = 0.5f, y = 0.5f))
            }
            val list = d.elements.toMutableList()
            val i = if (container != null) -1 else d.elements.indexOfFirst { it.id == sel?.id }
            if (i < 0) list += e else list.add(i + 1, e)
            d.copy(elements = list)
        }
        select(el.id)
    }

    fun addParticles(preset: String? = null) {
        val values = ParticleSpecs.PRESETS.firstOrNull { it.first == preset }?.second ?: emptyMap()
        val colors = ParticleSpecs.PRESET_COLORS[preset]?.let { (a, b) -> mapOf("a" to a, "b" to b) } ?: emptyMap()
        insertElement(
            Element(
                id = Ids.new("px"), name = preset ?: "Particles", kind = ElementKind.PARTICLES,
                transform = Transform(x = 0.5f, y = if (values["direction"]?.let { it > 0 } == true) 0.05f else 0.6f),
                particles = values, particleColors = colors,
                motion = MotionSettings(),
            ),
        )
    }

    /** Empty placeholder: position / rotation / scale / motion for its children, no picture. */
    fun addGroup() = insertElement(Element(id = Ids.new("gr"), name = "Empty", kind = ElementKind.GROUP))

    /** Folder: only organizes (hide / fade / fold together), no coordinate system of its own. */
    fun addFolder() = insertElement(Element(id = Ids.new("fo"), name = "Folder", kind = ElementKind.FOLDER))

    /** Puts the selected element into a new folder or empty at its place. */
    fun wrapInto(id: String, kind: ElementKind) {
        val d = _ui.value.doc
        val el = d.element(id) ?: return
        val box = Element(
            id = Ids.new(when (kind) { ElementKind.FOLDER -> "fo"; ElementKind.FX_BUNDLE -> "fb"; else -> "gr" }), name = kind.label, kind = kind, parentId = el.parentId,
            bundle = BundleSettings(target = BundleTarget.CHILDREN),
            // an empty takes the element's place, so the element sits on its origin
            transform = if (kind == ElementKind.FOLDER) Transform() else Transform(x = el.transform.x, y = el.transform.y, followMove = el.transform.followMove, followScale = el.transform.followScale, followRotate = el.transform.followRotate),
        )
        edit { doc ->
            val list = doc.elements.toMutableList()
            list.add(list.indexOfFirst { it.id == id }, box)
            val withBox = doc.copy(elements = list)
            val tr = keepPlace(withBox, withBox.element(id)!!, box.id, currentEval(withBox))
            withBox.updateElement(id) { it.copy(parentId = box.id, transform = tr) }
        }
        select(box.id)
    }

    /** Duplicates [id] together with everything inside it. */
    fun duplicateElement(id: String) {
        val d = _ui.value.doc
        val src = d.element(id) ?: return
        val subtree = d.elements.filter { d.isInside(it.id, id) }
        val ids = subtree.associate { it.id to Ids.new(it.kind.name.take(2).lowercase()) }
        val copies = subtree.map { e ->
            e.copy(
                id = ids.getValue(e.id),
                name = if (e.id == id) e.name + " copy" else e.name,
                parentId = if (e.id == id) e.parentId else ids[e.parentId] ?: e.parentId,
                particleSprite = ids[e.particleSprite] ?: e.particleSprite,
                mods = e.mods.map { it.copy(id = Ids.new("fx")) },
            )
        }
        edit { doc ->
            val list = doc.elements.toMutableList()
            list.addAll(list.indexOfFirst { it.id == id } + 1, copies)
            doc.copy(elements = list)
        }
        select(ids.getValue(src.id))
    }

    /**
     * Deletes [id]. Its children move up to its parent and stay where they are on screen, or are
     * deleted too with [withContent]. Anchors on deleted elements stay where they are (in the frame).
     */
    fun deleteElement(id: String, withContent: Boolean = false) {
        val d = _ui.value.doc
        val el = d.element(id) ?: return
        val gone = if (withContent) d.elements.filter { d.isInside(it.id, id) }.map { it.id }.toSet() else setOf(id)
        val ev = currentEval(d)
        edit { doc ->
            val kept = doc.elements.filter { it.id !in gone }.map { e ->
                if (e.parentId == id) e.copy(parentId = el.parentId, transform = keepPlace(doc, e, el.parentId, ev)) else e
            }
            doc.copy(
                elements = kept,
                anchors = doc.anchors.map { a ->
                    if (a.elementId !in gone) a else {
                        val w = ev.anchorWorld(a.id)
                        a.copy(elementId = null, x = (w?.x ?: (PREVIEW / 2f)) / PREVIEW, y = (w?.y ?: (PREVIEW / 2f)) / PREVIEW)
                    }
                },
            ).let { Links.prune(it) }
        }
        if (_ui.value.selectedId in gone) select(el.parentId?.takeIf { _ui.value.doc.element(it) != null } ?: _ui.value.doc.elements.lastOrNull()?.id)
    }

    /**
     * Moves an element one step in the drawing order among its siblings (same parent; up = toward
     * the front). Its children go with it.
     */
    fun moveElement(id: String, up: Boolean) = edit { d ->
        val el = d.element(id) ?: return@edit d
        val sib = d.siblings(d.element(el.parentId)?.takeIf { !d.isInside(it.id, id) }?.id)
        val k = sib.indexOfFirst { it.id == id }
        val other = sib.getOrNull(if (up) k + 1 else k - 1) ?: return@edit d
        val list = d.elements.toMutableList()
        val i = list.indexOfFirst { it.id == id }; val j = list.indexOfFirst { it.id == other.id }
        list[i] = other; list[j] = el
        d.copy(elements = list)
    }

    /**
     * Transform of [el] that keeps it where it is on screen (position, rotation and scale) once it
     * hangs below [newParentId] (null = top level; folders count as their own parent's space).
     */
    private fun keepPlace(doc: AnimDoc, el: Element, newParentId: String?, ev0: SceneEval? = null): Transform {
        val tr = el.transform
        if (el.kind == ElementKind.FOLDER) return tr
        val ev = ev0 ?: currentEval(doc)
        val rest = ev.state(el.id)?.rest ?: return tr
        val target = doc.element(newParentId)
        val space = target?.let { if (it.kind.hasSpace) it else doc.spaceParent(it) }
        val local = Matrix(rest)
        if (space != null) {
            local.postConcat(MatrixMath.inverse(ev.anchorMatrix(space.id, tr.followMove, tr.followScale, tr.followRotate)))
        }
        val c = MatrixMath.map(local, 0f, 0f)
        val off = if (space != null) 0.5f else 0f
        return tr.copy(
            x = c.x / PREVIEW + off, y = c.y / PREVIEW + off,
            rotation = MatrixMath.rotation(local), scale = MatrixMath.scale(local).coerceAtLeast(0.01f),
        )
    }

    /** Attaches [id] to [parentId] (null = top level), keeping where it is on screen. */
    fun setParent(id: String, parentId: String?) {
        val d = _ui.value.doc
        if (parentId != null && (parentId == id || d.isInside(parentId, id))) {
            showMessage("Can't attach an element to itself or its children"); return
        }
        edit { doc ->
            doc.updateElement(id) { el -> el.copy(parentId = parentId, transform = keepPlace(doc, el, parentId)) }.let { nd ->
                // in front of its new siblings
                val list = nd.elements.toMutableList()
                val e = list.removeAt(list.indexOfFirst { it.id == id }); list += e
                nd.copy(elements = list)
            }
        }
    }

    // ---- effects (modifiers) ---------------------------------------------------------------

    fun addMod(type: ModType) {
        val el = _ui.value.selected ?: return
        editSel { it.copy(mods = it.mods + VisualMod.create(type).let { m -> if (el.kind == ElementKind.PARTICLES) m.copy(space = com.subspace.stickerlab.data.ModSpace.SYSTEM) else m }) }
    }

    fun moveMod(modId: String, up: Boolean) = editSel { el ->
        val list = el.mods.toMutableList()
        val i = list.indexOfFirst { it.id == modId }
        val j = if (up) i - 1 else i + 1
        if (i < 0 || j !in list.indices) el else { val m = list.removeAt(i); list.add(j, m); el.copy(mods = list) }
    }

    fun deleteMod(modId: String) {
        editSel { el -> el.copy(mods = el.mods.filter { it.id != modId }) }
        edit { Links.prune(it) }
    }

    fun duplicateMod(modId: String) = editSel { el ->
        val i = el.mods.indexOfFirst { it.id == modId }
        if (i < 0) el else el.copy(mods = el.mods.toMutableList().apply { add(i + 1, el.mods[i].copy(id = Ids.new("fx"))) })
    }

    // ---- anchors ----------------------------------------------------------------------------

    fun selectAnchor(id: String?) = _ui.update { it.copy(selectedAnchorId = id) }
    fun setShowAnchors(on: Boolean) = _ui.update { it.copy(showAnchors = on) }

    /** A new named anchor; attached to the selected element (at its center) unless [scene]. */
    fun addAnchor(name: String, scene: Boolean): String {
        val el = _ui.value.selected
        val a = Anchor(
            id = Ids.new("an"), name = name.ifBlank { "Anchor ${_ui.value.doc.anchors.size + 1}" },
            elementId = if (scene) null else el?.id,
            x = if (scene || el == null) 0.5f else 0f, y = if (scene || el == null) 0.5f else 0f,
            colorArgb = ANCHOR_COLORS[_ui.value.doc.anchors.size % ANCHOR_COLORS.size],
        )
        edit { it.copy(anchors = it.anchors + a) }
        _ui.update { it.copy(selectedAnchorId = a.id, placing = Placing(Placing.Kind.ANCHOR, a.id, a.name), showAnchors = true) }
        _playing.value = false
        return a.id
    }

    fun deleteAnchor(id: String) {
        edit { d ->
            d.copy(
                anchors = d.anchors.filter { it.id != id },
                // effects that used it fall back to their default point
                elements = d.elements.map { el ->
                    fun fix(r: AnchorRef) = if (r.mode == AnchorMode.NAMED && r.anchorId == id) AnchorRef() else r
                    el.copy(
                        motion = MotionSettings.FX_NAMES.fold(el.motion) { m, n -> m.withFx(n, m.fx(n).copy(anchor = fix(m.fx(n).anchor))) },
                        mods = el.mods.map { it.copy(anchor = fix(it.anchor)) },
                    )
                },
            ).let { Links.prune(it) }
        }
        _ui.update { it.copy(selectedAnchorId = null, placing = it.placing?.takeIf { p -> p.id != id }) }
    }

    /** Re-attaches an anchor to another element (or the frame), keeping its position on screen. */
    fun attachAnchor(id: String, elementId: String?) {
        val d = _ui.value.doc
        val a = d.anchor(id) ?: return
        val ev = currentEval(d)
        val w = ev.anchorWorld(id) ?: return
        val na = if (elementId == null) a.copy(elementId = null, x = w.x / PREVIEW, y = w.y / PREVIEW) else {
            val inv = MatrixMath.inverse(ev.anchorMatrix(elementId, a.followMove, a.followScale, a.followRotate))
            val l = MatrixMath.map(inv, w.x, w.y)
            a.copy(elementId = elementId, x = l.x / PREVIEW, y = l.y / PREVIEW)
        }
        edit { it.updateAnchor(id) { na } }
    }

    /** Uses anchor [anchorId] as the pivot of every motion effect of [elementId] (or stops using it). */
    fun useAnchorForMotion(anchorId: String, elementId: String, on: Boolean) = edit { d ->
        d.updateElement(elementId) { el ->
            el.copy(
                motion = MotionSettings.FX_NAMES.fold(el.motion) { m, n ->
                    val fx = m.fx(n)
                    val ref = if (on) AnchorRef(AnchorMode.NAMED, anchorId) else if (fx.anchor.anchorId == anchorId) AnchorRef() else fx.anchor
                    m.withFx(n, fx.copy(anchor = ref))
                },
            )
        }
    }

    fun startPlacing(p: Placing?) {
        _ui.update { it.copy(placing = p, showAnchors = it.showAnchors || p != null) }
        if (p != null) _playing.value = false
    }

    private fun currentEval(d: AnimDoc): SceneEval =
        FrameRenderer.eval(d, _index.value / d.output.frames.coerceAtLeast(1).toFloat(), PREVIEW, previewCache)

    /** Anchor mode: puts the current target at normalized frame position ([nx], [ny]). [final] = end of the gesture. */
    fun placeAt(nx: Float, ny: Float, final: Boolean) {
        val p = _ui.value.placing ?: return
        val d = _ui.value.doc
        val ev = currentEval(d)
        val fx = nx * PREVIEW; val fy = ny * PREVIEW
        fun local(elementId: String?, move: Boolean, scale: Boolean, rot: Boolean): Pair<Float, Float> {
            if (elementId == null || d.element(elementId) == null) return nx to ny
            val inv = MatrixMath.inverse(ev.anchorMatrix(elementId, move, scale, rot))
            val l = MatrixMath.map(inv, fx, fy)
            return l.x / PREVIEW to l.y / PREVIEW
        }
        update { doc ->
            when (p.kind) {
                Placing.Kind.ANCHOR -> {
                    val a = doc.anchor(p.id) ?: return@update doc
                    val (x, y) = local(a.elementId, a.followMove, a.followScale, a.followRotate)
                    doc.updateAnchor(a.id) { it.copy(x = x, y = y) }
                }
                Placing.Kind.EFFECT_ANCHOR -> {
                    val ref = Props.anchorRef(doc, p.id) ?: return@update doc
                    val (x, y) = local(Props.elementOf(p.id), ref.followMove, ref.followScale, ref.followRotate)
                    Props.setAnchorRef(doc, p.id, ref.copy(mode = AnchorMode.CUSTOM, x = x, y = y))
                }
                Placing.Kind.ELEMENT -> {
                    val el = doc.element(p.id) ?: return@update doc
                    val tr = el.transform
                    val space = doc.spaceParent(el)
                    val (x, y) = if (el.kind == ElementKind.FOLDER) return@update doc else if (space == null) nx to ny else {
                        val (lx, ly) = local(space.id, tr.followMove, tr.followScale, tr.followRotate)
                        lx + 0.5f to ly + 0.5f
                    }
                    doc.updateElement(el.id) { it.copy(transform = tr.copy(x = x, y = y)) }
                }
            }
        }
        if (final) commit()
    }

    // ---- clipboard ------------------------------------------------------------------------

    private fun label(path: String) = Props.label(_ui.value.doc, path)

    /** Copies the value at [path] into its clipboard slot. */
    fun copy(path: String) {
        val d = _ui.value.doc
        val e: ClipEntry? = when (Props.type(path)) {
            Props.Type.NUMBER -> Props.number(d, path)?.let { ClipEntry(ClipKind.NUMBER, label(path), path, projectId, number = it) }
            Props.Type.COLOR -> Props.color(d, path)?.let { ClipEntry(ClipKind.COLOR, label(path), path, projectId, color = it) }
            Props.Type.TEXT -> Props.text(d, path)?.let { ClipEntry(ClipKind.TEXT, label(path), path, projectId, text = it) }
            Props.Type.ANCHOR -> Props.anchorRef(d, path)?.let { r ->
                ClipEntry(ClipKind.ANCHOR, label(path), path, projectId, anchorRef = r, anchor = if (r.mode == AnchorMode.NAMED) d.anchor(r.anchorId) else null)
            }
            Props.Type.EFFECT -> {
                val el = d.element(Props.elementOf(path)); val m = el?.mod(path.substringAfterLast('/'))
                m?.let { ClipEntry(ClipKind.EFFECT, label(path), path, projectId, mods = listOf(it)) }
            }
            Props.Type.MOTION -> {
                val el = d.element(Props.elementOf(path)) ?: return
                val parts = path.split('/')
                if (parts.size >= 4) ClipEntry(ClipKind.MOTION, label(path), path, projectId, fxName = parts[3], fx = el.motion.fx(parts[3]))
                else ClipEntry(ClipKind.MOTION, label(path), path, projectId, motion = el.motion, motionSpace = el.motionSpace)
            }
            Props.Type.PARTICLES -> d.element(Props.elementOf(path))?.let {
                ClipEntry(ClipKind.PARTICLES, label(path), path, projectId, particles = it.particles, particleColors = it.particleColors)
            }
            Props.Type.OTHER -> null
        }
        if (e == null) { showMessage("Nothing to copy"); return }
        clipboard.put(e)
        showMessage("Copied: ${e.label}")
    }

    /** Copies all effects of an element as one entry. */
    fun copyAllEffects(elementId: String) {
        val el = _ui.value.doc.element(elementId) ?: return
        if (el.mods.isEmpty()) { showMessage("No effects to copy"); return }
        clipboard.put(ClipEntry(ClipKind.EFFECT, "${el.name} › all effects (${el.mods.size})", "e/$elementId", projectId, mods = el.mods))
        showMessage("Copied ${el.mods.size} effects")
    }

    fun copyAnchor(id: String) {
        val a = _ui.value.doc.anchor(id) ?: return
        clipboard.put(ClipEntry(ClipKind.ANCHOR, "Anchor ${a.name}", "", projectId, anchor = a, anchorRef = AnchorRef(AnchorMode.NAMED, a.id)))
        showMessage("Copied anchor ${a.name}")
    }

    fun copyLink(link: PropLink) {
        clipboard.put(ClipEntry(ClipKind.LINK, "Link ${label(link.source)} → …", link.source, projectId, link = link))
        showMessage("Copied link (paste it on another value)")
    }

    /** Pastes [e] onto [path] (the value / effect / motion there is overwritten). */
    fun paste(e: ClipEntry, path: String) {
        val d = _ui.value.doc
        when (e.kind) {
            ClipKind.NUMBER -> edit { Props.setNumber(it, path, Props.spec(it, path)?.clamp(e.number) ?: e.number) }
            ClipKind.COLOR -> edit { Props.setColor(it, path, e.color) }
            ClipKind.TEXT -> edit { Props.setText(it, path, e.text) }
            ClipKind.ANCHOR -> pasteAnchor(e, path)
            ClipKind.EFFECT -> {
                val elId = Props.elementOf(path) ?: return
                val modId = path.split('/').getOrNull(3)
                val m = e.mods.firstOrNull() ?: return
                if (Props.type(path) == Props.Type.EFFECT && modId != null && e.mods.size == 1) {
                    edit { it.updateElement(elId) { el -> el.updateMod(modId) { old -> m.copy(id = old.id) } } }
                } else pasteEffectsAsNew(e, elId)
            }
            ClipKind.MOTION -> {
                val elId = Props.elementOf(path) ?: return
                val parts = path.split('/')
                edit {
                    it.updateElement(elId) { el ->
                        when {
                            e.motion != null -> el.copy(motion = e.motion, motionSpace = e.motionSpace ?: el.motionSpace)
                            e.fx != null && parts.size >= 4 -> el.copy(motion = el.motion.withFx(parts[3], e.fx))
                            e.fx != null -> el.copy(motion = el.motion.withFx(e.fxName, e.fx))
                            else -> el
                        }
                    }
                }
            }
            ClipKind.PARTICLES -> {
                val elId = Props.elementOf(path) ?: return
                edit { it.updateElement(elId) { el -> el.copy(particles = e.particles, particleColors = e.particleColors) } }
            }
            ClipKind.LINK -> pasteLink(e, path)
        }
        if (d != _ui.value.doc) showMessage("Pasted ${e.label}")
    }

    /** Appends the copied effect(s) to an element (as new effects). */
    fun pasteEffectsAsNew(e: ClipEntry, elementId: String) {
        if (e.mods.isEmpty()) return
        edit { it.updateElement(elementId) { el -> el.copy(mods = el.mods + e.mods.map { m -> m.copy(id = Ids.new("fx")) }) } }
    }

    private fun pasteAnchor(e: ClipEntry, path: String) {
        var ref = e.anchorRef ?: AnchorRef()
        edit { d0 ->
            var d = d0
            // a named anchor from another project: bring it along
            if (ref.mode == AnchorMode.NAMED && d.anchor(ref.anchorId) == null) {
                val a = e.anchor
                if (a == null) ref = AnchorRef() else {
                    val na = a.copy(id = Ids.new("an"), elementId = a.elementId?.takeIf { d.element(it) != null })
                    d = d.copy(anchors = d.anchors + na)
                    ref = ref.copy(anchorId = na.id)
                }
            }
            Props.setAnchorRef(d, path, ref)
        }
    }

    // ---- links ------------------------------------------------------------------------------

    /** Links [target] to the value [e] was copied from (same project only). */
    fun linkFrom(e: ClipEntry, target: String) {
        val d = _ui.value.doc
        if (e.projectId != projectId || e.sourcePath.isEmpty() || !Props.exists(d, e.sourcePath)) {
            showMessage("The copied value is from another project: paste it instead"); return
        }
        if (!Links.compatible(e.sourcePath, target)) { showMessage("These values can't be linked"); return }
        addLink(PropLink(kind = Links.kindFor(target), source = e.sourcePath, target = target))
    }

    private fun pasteLink(e: ClipEntry, target: String) {
        val l = e.link ?: return
        val d = _ui.value.doc
        val source = if (e.projectId == projectId && Props.exists(d, l.source)) l.source else null
        if (source == null) { showMessage("The link's source is in another project"); return }
        if (!Links.compatible(source, target)) { showMessage("These values can't be linked"); return }
        addLink(l.copy(id = Ids.new("ln"), target = target, kind = Links.kindFor(target)))
    }

    fun addLink(l: PropLink) {
        edit { d -> d.copy(links = d.links.filter { it.target != l.target } + l) }
        showMessage("Linked: ${label(l.target)} ← ${label(l.source)}")
    }

    fun updateLink(id: String, live: Boolean = false, f: (PropLink) -> PropLink) {
        val g: (AnimDoc) -> AnimDoc = { d -> d.copy(links = d.links.map { if (it.id == id) f(it) else it }) }
        if (live) update(g) else edit(g)
    }

    fun removeLink(id: String) = edit { d -> d.copy(links = d.links.filter { it.id != id }) }

    // ---- playback -------------------------------------------------------------------------

    fun setPlaying(on: Boolean) { _playing.value = on }

    fun seek(i: Int) {
        _playing.value = false
        _index.value = i.coerceIn(0, _ui.value.doc.output.frames - 1)
    }

    /** Ticks at the GIF's frame rate; renders the frame due (cached while the document is unchanged). */
    private fun startLoop() {
        loop?.cancel()
        loop = viewModelScope.launch {
            var shownDoc: AnimDoc? = null
            var shownIndex = -1
            var shownSel: String? = null
            var shownAnchors = false
            var shownAnchor: String? = null
            while (isActive) {
                val start = System.nanoTime()
                val u = _ui.value
                val doc = u.doc
                val frames = doc.output.frames.coerceAtLeast(1)
                if (_index.value >= frames) _index.value = 0
                if (_playing.value && shownIndex >= 0 && shownDoc != null) {
                    _index.value = (_index.value + 1) % frames
                }
                val i = _index.value
                val showAnchors = u.showAnchors || u.placing != null
                if (doc != shownDoc || i != shownIndex || u.selectedId != shownSel || showAnchors != shownAnchors || u.selectedAnchorId != shownAnchor) {
                    val (img, ov) = withContext(renderThread) { frameAt(doc, i) to overlayAt(doc, i, u, showAnchors) }
                    if (img != null) _frame.value = img
                    _overlay.value = ov
                    shownDoc = doc; shownIndex = i; shownSel = u.selectedId; shownAnchors = showAnchors; shownAnchor = u.selectedAnchorId
                }
                val frameMs = if (_playing.value) doc.output.delayCs * 10L else 30L
                val spent = (System.nanoTime() - start) / 1_000_000
                delay(max(4L, frameMs - spent))
            }
        }
    }

    private fun frameAt(doc: AnimDoc, i: Int): ImageBitmap? {
        if (previews.isEmpty() && doc.elements.any { it.isSticker }) return null
        if (doc != cacheDoc || cacheVersion != imagesVersion) {
            cacheDoc = doc; cacheVersion = imagesVersion
            // cache only what fits comfortably (~64 MB); long animations render live
            val bytes = doc.output.frames.toLong() * PREVIEW * PREVIEW * 4
            cache = if (bytes <= 64L shl 20) arrayOfNulls(doc.output.frames) else emptyArray()
        }
        cache.getOrNull(i)?.let { return it }
        val img = renderer.render(previewCache, doc, i, doc.output.frames).asImageBitmap()
        if (i < cache.size) cache[i] = img
        return img
    }

    private fun overlayAt(doc: AnimDoc, i: Int, u: EditorUi, showAnchors: Boolean): Overlay {
        val ev = FrameRenderer.eval(doc, i / doc.output.frames.coerceAtLeast(1).toFloat(), PREVIEW, previewCache)
        val s = PREVIEW.toFloat()
        val sel = u.selected
        val corners = sel?.let { el ->
            if (el.kind == ElementKind.GROUP || el.kind == ElementKind.FX_BUNDLE) return@let emptyList<Pair<Float, Float>>()
            if (el.kind == ElementKind.FOLDER) {
                // a folder: the box around everything inside it
                val r = android.graphics.RectF()
                doc.elements.filter { it.id != el.id && it.kind.draws && doc.isInside(it.id, el.id) && doc.shown(it) }
                    .forEach { e -> ev.state(e.id)?.let { r.union(ev.bounds(it)) } }
                return@let if (r.isEmpty) emptyList() else listOf(r.left to r.top, r.right to r.top, r.right to r.bottom, r.left to r.bottom).map { (x, y) -> x / s to y / s }
            }
            val st = ev.state(el.id) ?: return@let emptyList<Pair<Float, Float>>()
            val hw = if (st.hw > 0f) st.hw else s * 0.04f; val hh = if (st.hh > 0f) st.hh else s * 0.04f
            listOf(-hw to -hh, hw to -hh, hw to hh, -hw to hh).map { (x, y) -> MatrixMath.map(st.world, x, y).let { it.x / s to it.y / s } }
        }.orEmpty()
        val center = sel?.takeIf { it.kind.hasSpace }?.let { ev.center(it.id) }?.let { it.x / s to it.y / s }
        val axis = s * 0.06f
        val empties = doc.elements.filter { (it.kind == ElementKind.GROUP || it.kind == ElementKind.FX_BUNDLE) && doc.shown(it) }.mapNotNull { e ->
            val st = ev.state(e.id) ?: return@mapNotNull null
            val o = MatrixMath.map(st.world, 0f, 0f)
            val a = MatrixMath.map(st.world, axis, 0f); val b = MatrixMath.map(st.world, 0f, axis)
            EmptyMark(o.x / s, o.y / s, a.x / s, a.y / s, b.x / s, b.y / s, e.id == sel?.id)
        }
        val parentLine = sel?.takeIf { it.kind.hasSpace }?.let { el ->
            val sp = doc.spaceParent(el) ?: return@let null
            val a = ev.center(sp.id) ?: return@let null
            val b = ev.center(el.id) ?: return@let null
            listOf(a.x / s to a.y / s, b.x / s to b.y / s)
        }.orEmpty()
        if (!showAnchors) return Overlay(selection = corners, selectionCenter = center, empties = empties, parentLine = parentLine)
        val marks = doc.anchors.mapNotNull { a ->
            ev.anchorWorld(a.id)?.let { AnchorMark(a.id, a.name, it.x / s, it.y / s, a.colorArgb, a.id == u.selectedAnchorId) }
        }
        val pivots = sel?.let { el ->
            val refs = el.motion.all().filter { it.second.on && it.second.anchor.mode == AnchorMode.CUSTOM }
                .map { (n, fx) -> Props.motionAnchor(el.id, n) to fx.anchor } +
                el.mods.filter { it.on && it.anchor.mode == AnchorMode.CUSTOM }.map { Props.modAnchor(el.id, it.id) to it.anchor }
            refs.mapNotNull { (path, ref) ->
                ev.refWorld(el, ref)?.let { AnchorMark(path, Props.label(doc, path).substringAfter("› ").substringBeforeLast(" › Anchor"), it.x / s, it.y / s, 0xFF00B0FF.toInt(), u.placing?.id == path) }
            }
        }.orEmpty()
        return Overlay(marks, corners, center, pivots, empties, parentLine)
    }

    // ---- preset thumbnails ----------------------------------------------------------------

    /** Animated thumbnails of [prefabs] with the selected sticker (each built once). */
    fun requestThumbs(prefabs: List<Prefab>) {
        if (prefabs.all { it.id in _thumbs.value }) return
        thumbJob?.cancel()
        thumbJob = viewModelScope.launch(Dispatchers.Default) {
            val r = FrameRenderer(THUMB)
            val ids = prefabs.map { it.id }.toSet()
            val have = _thumbs.value.filterKeys { it in ids }.toMutableMap()
            val u = _ui.value
            val sel = u.selected?.takeIf { it.isSticker && !it.placeholder } ?: u.doc.elements.firstOrNull { it.isSticker && !it.placeholder }
            // the selected sticker alone, centered
            val single = AnimDoc(
                version = 2, output = u.doc.output,
                elements = listOfNotNull(sel?.copy(parentId = null, mods = emptyList(), motion = com.subspace.stickerlab.data.MotionSettings(), transform = sel.transform.copy(x = 0.5f, y = 0.5f, size = 0.72f, scale = 1f, rotation = 0f, opacity = 1f))),
            )
            val src = StickerCache({ previews }) { el -> ceil(THUMB * el.transform.size * 1.3f).toInt() }
            for (p in prefabs) {
                if (p.id in have) continue
                kotlinx.coroutines.yield()
                val doc = runCatching {
                    when (p.kind) {
                        PrefabKind.FX_BUNDLE, PrefabKind.SCENE -> Prefabs.instantiate(single, p, sel?.id, sel?.image).first
                        else -> Prefabs.instantiate(AnimDoc(version = 2, output = u.doc.output), p, null, sel?.image).first
                    }
                }.getOrNull() ?: continue
                have[p.id] = List(THUMB_FRAMES) { i -> r.render(src, doc, i, THUMB_FRAMES).asImageBitmap() }
                _thumbs.value = have.toMap()
            }
        }
    }

    // ---- export ---------------------------------------------------------------------------

    /** Renders the GIF; [share] = hand it to the share sheet, else save it to the gallery. */
    fun export(share: Boolean) {
        if (images.isEmpty() && _ui.value.doc.elements.any { it.isSticker }) return
        if (_ui.value.exporting) return
        val doc = _ui.value.doc
        val imgs = images
        val name = GifExport.fileName(_ui.value.title)
        _ui.update { it.copy(exporting = true, progress = 0f) }
        exportJob = viewModelScope.launch {
            val r = withContext(Dispatchers.Default) {
                runCatching {
                    val f = GifExport.shareFile(ctx, name)
                    GifExport.write(imgs, doc, f) { p -> _ui.update { it.copy(progress = p) } }
                    if (share) GifExport.shareUri(ctx, f) to f else GifExport.saveToGallery(ctx, f, name) to f
                }
            }
            r.onSuccess { (uri, f) ->
                val kb = f.length() / 1024
                _ui.update {
                    if (share) it.copy(exporting = false, shareUri = uri)
                    else it.copy(exporting = false, exportedUri = uri, message = "GIF saved to Pictures/StickerLab ($kb KB)")
                }
            }.onFailure { e ->
                val msg = if (e is CancellationException) "Cancelled" else "Saving failed: ${e.message}"
                _ui.update { it.copy(exporting = false, message = msg) }
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        _ui.update { it.copy(exporting = false) }
    }

    fun clearShare() = _ui.update { it.copy(shareUri = null) }
    fun clearMessage() = _ui.update { it.copy(message = null) }
    fun showMessage(m: String) = _ui.update { it.copy(message = m) }

    /** Color of the selected sticker's picture at normalized ([nx], [ny]). */
    fun sampleColor(nx: Float, ny: Float): Int? {
        val el = _ui.value.selected ?: return null
        return previews[el.image]?.let { StickerPrep.sample(it, nx, ny) }
    }

    override fun onCleared() {
        saveJob?.cancel()
        if (historyPos >= 0) {
            // last changes: written even though the screen is gone
            kotlinx.coroutines.runBlocking(NonCancellable + Dispatchers.IO) { saveNow() }
        }
    }

    companion object {
        /** Preview frame edge (px). */
        const val PREVIEW = 400
        const val THUMB = 128
        const val THUMB_FRAMES = 12
        const val MAX_HISTORY = 100
        val ANCHOR_COLORS = listOf(0xFFFF4081.toInt(), 0xFF00E676.toInt(), 0xFFFFC400.toInt(), 0xFF2979FF.toInt(), 0xFFD500F9.toInt(), 0xFFFF6D00.toInt())
    }
}
