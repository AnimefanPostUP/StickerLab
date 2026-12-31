package com.subspace.stickerlab.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/** Categories of the prefab library. */
@Serializable
enum class PrefabKind(val label: String, val hint: String) {
    FX_BUNDLE("FX Bundles", "Effects and motion in an FX Bundle: added to the selected element (or the whole scene)."),
    SCENE("Scenes", "A whole scene setup. Replaces the scene; your images fill its placeholders."),
    GROUP("Groups & Empties", "Elements with their content, added at the selection. Placeholders get the selected image."),
    PARTICLES("Particles", "Particle systems, added at the selection."),
    BACKDROP("Backgrounds", "Restyles the selected Panel (or the first one), or adds a Panel at the bottom. Tune it in the Effects tab."),
    NODES("Node effects", "Node effects (graphs of the node editor): added to the selected element, or as an FX Bundle for the whole scene. Save one from the node editor."),
}

/**
 * A reusable piece of a scene ("prefab"): elements with their content, anchors and links between
 * them; a scene prefab also carries the backdrop. Images in a prefab are placeholders
 * ([Element.placeholder]): when it is used they get your images.
 */
@Serializable
data class Prefab(
    val id: String = Ids.new("pf"),
    val name: String,
    val kind: PrefabKind,
    val elements: List<Element> = emptyList(),
    val anchors: List<Anchor> = emptyList(),
    val links: List<PropLink> = emptyList(),
    /** SCENE: the backdrop. BACKDROP: the pattern of one saved before backgrounds were effects (now [elements] holds the Background). */
    val backdrop: BackdropSettings? = null,
    val builtIn: Boolean = false,
    val description: String = "",
    /** The user's words to find it by. */
    val tags: List<String> = emptyList(),
) {
    val placeholders get() = elements.count { it.placeholder }

    companion object {
        /** The tags in [text], with commas between them (each once, a "#" before one is left out). */
        fun tagsOf(text: String): List<String> = text.split(',', '\n').map { it.trim().trimStart('#').trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
    }
}

object Prefabs {

    // ---- ids -------------------------------------------------------------------------------

    /** [p]'s content with fresh ids everywhere (elements, effects, anchors, links), so it can be used again and again. */
    fun fresh(p: Prefab): Prefab {
        val map = HashMap<String, String>()
        fun nid(old: String) = map.getOrPut(old) { Ids.new(old.substringBefore('_').ifBlank { "id" }) }
        p.elements.forEach { e -> nid(e.id) }
        // (a linked element has the effect ids of the one it follows: when that one stays outside, they stay)
        p.elements.forEach { e -> if (e.linkedTo == null || e.linkedTo in map) e.mods.forEach { nid(it.id) } }
        p.anchors.forEach { nid(it.id) }
        fun m(id: String?) = id?.let { map[it] ?: it }
        fun ref(r: AnchorRef) = if (r.mode == AnchorMode.NAMED) r.copy(anchorId = m(r.anchorId) ?: r.anchorId) else r
        fun path(s: String) = s.split('/').joinToString("/") { map[it] ?: it }
        return p.copy(
            elements = p.elements.map { e ->
                var mo = e.motion
                MotionSettings.FX_NAMES.forEach { n -> mo = mo.withFx(n, mo.fx(n).let { it.copy(anchor = ref(it.anchor)) }) }
                e.copy(
                    id = map.getValue(e.id),
                    parentId = m(e.parentId),
                    linkedTo = m(e.linkedTo),
                    particleSprite = if (e.particleSprite.isBlank()) "" else m(e.particleSprite)!!,
                    particleEmitter = if (e.particleEmitter.isBlank()) "" else m(e.particleEmitter)!!,
                    mods = e.mods.map { it.copy(id = m(it.id)!!, anchor = ref(it.anchor), cutElement = m(it.cutElement), maskElement = m(it.maskElement)) },
                    motion = mo,
                )
            },
            anchors = p.anchors.map { it.copy(id = map.getValue(it.id), elementId = m(it.elementId)) },
            links = p.links.map { it.copy(id = Ids.new("ln"), source = path(it.source), target = path(it.target)) },
        )
    }

    /** Images become placeholders (pictures stay in their project). */
    private fun placeholderize(e: Element) =
        if (e.kind == ElementKind.IMAGE) e.copy(placeholder = true, image = "") else e

    // ---- capture ---------------------------------------------------------------------------

    /** The whole scene as a SCENE prefab. */
    fun captureScene(doc: AnimDoc, name: String): Prefab = Prefab(
        name = name.trim(), kind = PrefabKind.SCENE,
        elements = doc.elements.map(::placeholderize),
        anchors = doc.anchors, links = doc.links, backdrop = doc.backdrop,
    )

    /**
     * A Background (the selected one, else the first) as a BACKDROP prefab: the element with its
     * look (its effects and color adjustment) and the links inside it. Without one: the old scene backdrop.
     */
    fun captureBackdrop(doc0: AnimDoc, name: String, selectedId: String? = null): Prefab {
        val doc = Migration.upgrade(doc0)
        val el = doc.element(selectedId)?.takeIf { it.kind == ElementKind.BACKGROUND }
            ?: doc.elements.firstOrNull { it.kind == ElementKind.BACKGROUND }
            ?: return Prefab(name = name.trim(), kind = PrefabKind.BACKDROP, backdrop = doc.backdrop.copy(on = true))
        return Prefab(
            name = name.trim(), kind = PrefabKind.BACKDROP,
            elements = listOf(el.copy(parentId = null, visible = true)),
            links = doc.links.filter { Props.elementOf(it.source) == el.id && Props.elementOf(it.target) == el.id },
        )
    }

    /** Element [rootId] with everything inside it. */
    fun captureElement(doc: AnimDoc, rootId: String, name: String): Prefab? {
        val root = doc.element(rootId) ?: return null
        val inside = doc.elements.filter { doc.isInside(it.id, rootId) }
        val ids = inside.map { it.id }.toSet()
        val elements = inside.map { e ->
            val base = if (e.id == rootId) e.copy(parentId = null, transform = e.transform.copy(x = 0.5f, y = 0.5f)) else e
            placeholderize(base).copy(particleSprite = base.particleSprite.takeIf { it in ids } ?: "", particleEmitter = base.particleEmitter.takeIf { it in ids } ?: "")
        }
        val kind = when (root.kind) {
            ElementKind.FX_BUNDLE -> PrefabKind.FX_BUNDLE
            ElementKind.PARTICLES -> PrefabKind.PARTICLES
            else -> PrefabKind.GROUP
        }
        return Prefab(
            name = name.trim(), kind = kind, elements = elements,
            anchors = doc.anchors.filter { it.elementId in ids },
            links = doc.links.filter { Props.elementOf(it.source) in ids && Props.elementOf(it.target) in ids },
        )
    }

    /** Node effect [m] as a NODES prefab (an FX Bundle holding it). */
    fun captureNodes(m: Effect, name: String): Prefab = Prefab(
        name = name.trim(), kind = PrefabKind.NODES,
        elements = listOf(Element(id = Ids.new("fb"), name = name.trim(), kind = ElementKind.FX_BUNDLE, mods = listOf(m.copy(on = true)), bundle = BundleSettings(target = BundleTarget.PARENT))),
    )

    private fun nodePrefab(p: NodeDefaults.Preset) = Prefab(
        name = p.name, kind = PrefabKind.NODES, description = p.description,
        elements = listOf(Element(id = Ids.new("fb"), name = p.name, kind = ElementKind.FX_BUNDLE, mods = listOf(p.mod()), bundle = BundleSettings(target = BundleTarget.PARENT))),
    )

    // ---- use -------------------------------------------------------------------------------

    /**
     * Puts [prefab] into [doc0]. [selectedId] = the selected element (where it goes);
     * [image] = picture for placeholders (the selected / first image). Returns the new
     * document and the element to select.
     */
    fun instantiate(doc0: AnimDoc, prefab: Prefab, selectedId: String?, image: String?): Pair<AnimDoc, String?> {
        val doc = Migration.upgrade(doc0)
        // Backgrounds saved with a pattern of their own: it becomes their Background effect
        val p = fresh(prefab).let { f ->
            f.copy(elements = f.elements.map(Migration::drawingToTexture).map { e ->
                if (e.kind == ElementKind.BACKGROUND && e.pattern.on) e.copy(mods = listOf(Migration.backgroundMod(e.pattern)) + e.mods, pattern = BackdropSettings()) else e
            })
        }
        val sel = doc.element(selectedId)
        val roots = p.elements.filter { e -> p.elements.none { it.id == e.parentId } }
        return when (p.kind) {
            PrefabKind.BACKDROP -> {
                val bg = sel?.takeIf { it.kind == ElementKind.BACKGROUND } ?: doc.elements.firstOrNull { it.kind == ElementKind.BACKGROUND }
                val src = p.elements.firstOrNull { it.kind == ElementKind.BACKGROUND }
                if (src != null) {
                    // the saved Background's look: on the selected (or first) Background, else it is added at the bottom
                    if (bg == null) return doc.copy(elements = listOf(src) + doc.elements, links = doc.links + p.links) to src.id
                    fun path(s: String) = s.split('/').joinToString("/") { if (it == src.id) bg.id else it }
                    val links = p.links.map { it.copy(source = path(it.source), target = path(it.target)) }
                    // the restyled Background's old effects go, and links to them
                    val gone = bg.mods.map { it.id }.toSet()
                    fun stale(l: PropLink) = listOf(l.source, l.target).any { pth -> pth.split('/').any { it in gone } }
                    return doc.copy(
                        elements = doc.elements.map { e -> if (e.id == bg.id) e.copy(mods = src.mods, adjust = src.adjust, pattern = BackdropSettings()) else e },
                        links = doc.links.filterNot(::stale) + links,
                        globals = doc.globals.filterNot { i -> i.path.split('/').any { it in gone } },
                    ) to bg.id
                }
                val pat = (p.backdrop ?: BackdropSettings()).copy(on = true)
                if (bg != null) doc.updateElement(bg.id) { Migration.withPattern(it, pat) } to bg.id
                else {
                    val el = Migration.withPattern(Element(id = Ids.new("bg"), name = "Panel", kind = ElementKind.BACKGROUND), pat)
                    doc.copy(elements = listOf(el) + doc.elements) to el.id
                }
            }
            PrefabKind.SCENE -> {
                val mine = doc.elements.filter { it.isImage && !it.placeholder }
                    .sortedBy { if (it.id == sel?.id) 0 else 1 }
                val holders = p.elements.filter { it.placeholder }
                val used = HashSet<String>()
                val elements = p.elements.map { e ->
                    val k = holders.indexOf(e)
                    val user = mine.getOrNull(k)
                    when {
                        k < 0 -> e
                        user == null -> e
                        else -> {
                            used += user.id
                            val hasKey = e.key.on || e.mods.any { it.type == EffectType.COLOR_KEY }
                            val userKeys = user.mods.filter { it.type == EffectType.COLOR_KEY } +
                                listOfNotNull(user.key.takeIf { it.on }?.let { Migration.keyMod(it) })
                            e.copy(
                                image = user.image, name = user.name, key = KeySettings(),
                                mods = if (hasKey) e.mods else userKeys + e.mods, placeholder = false,
                            )
                        }
                    }
                }
                // images without a placeholder stay, on top
                val rest = mine.filter { it.id !in used }.map { it.copy(parentId = null) }
                val nd = doc.copy(
                    elements = elements + rest,
                    anchors = p.anchors, links = p.links,
                    backdrop = p.backdrop ?: doc.backdrop,
                )
                nd to (elements.firstOrNull { it.isImage && !it.placeholder }?.id ?: roots.firstOrNull()?.id)
            }
            PrefabKind.NODES -> {
                // the Node effects go onto the selected element; nothing selected: an FX Bundle for the whole scene
                val target = sel?.takeIf { it.id != AnimDoc.CAMERA_ID && it.kind != ElementKind.CAMERA }
                val mods = p.elements.flatMap { it.mods }
                if (target != null) doc.updateElement(target.id) { it.copy(mods = it.mods + mods) } to target.id
                else {
                    val els = NewElements.named(doc, roots.map { it.copy(parentId = null) })
                    doc.copy(elements = doc.elements + els) to els.firstOrNull()?.id
                }
            }
            PrefabKind.FX_BUNDLE -> {
                // the bundle goes into the selected element (and applies to it)
                val els = p.elements.map { e -> if (e in roots) e.copy(parentId = sel?.id?.takeIf { it != AnimDoc.CAMERA_ID }) else e }
                    .map { fill(it, image) }.let { NewElements.named(doc, it) }
                doc.copy(elements = doc.elements + els, anchors = doc.anchors + p.anchors, links = doc.links + p.links) to roots.firstOrNull()?.id
            }
            PrefabKind.GROUP, PrefabKind.PARTICLES -> {
                val container = sel?.takeIf { it.kind.isContainer }
                val parent = container?.id ?: sel?.parentId
                var els = p.elements.map { e -> if (e in roots) e.copy(parentId = parent) else e }.map { fill(it, image) }.let { NewElements.named(doc, it) }
                val probe = doc.copy(elements = doc.elements + els)
                els = els.map { e ->
                    if (e.parentId == parent && roots.any { it.id == e.id } && probe.spaceParent(e) != null) e.copy(transform = e.transform.copy(x = 0.5f, y = 0.5f)) else e
                }
                val list = doc.elements.toMutableList()
                val i = if (container != null) -1 else list.indexOfFirst { it.id == sel?.id }
                if (i < 0) list += els else list.addAll(i + 1, els)
                doc.copy(elements = list, anchors = doc.anchors + p.anchors, links = doc.links + p.links) to roots.firstOrNull()?.id
            }
        }
    }

    private fun backdrop(name: String, pattern: Pattern, a: Long, b: Long = a, speed: Int = 1, scale: Float = 0.5f, angle: Float = 30f, opacity: Float = 1f) = Prefab(
        name = name, kind = PrefabKind.BACKDROP,
        backdrop = BackdropSettings(on = true, pattern = pattern, colorA = a.toInt(), colorB = b.toInt(), speed = speed, scale = scale, angle = angle, opacity = opacity),
    )

    /** Ready-made backdrops (the scene's pattern behind everything). */
    private fun backdrops() = listOf(
        backdrop("Sunburst", Pattern.RAYS, 0xFFFFD43B, 0xFFFF922B),
        backdrop("Rainbow sweep", Pattern.RAINBOW, 0xFFFFFFFF, speed = 1, angle = 30f),
        backdrop("Pastel rainbow", Pattern.RAINBOW, 0xFFFFFFFF, speed = 1, angle = 120f, opacity = 0.45f),
        backdrop("Candy stripes", Pattern.STRIPES, 0xFFFF4D8D, 0xFFFFFFFF, angle = 45f, scale = 0.4f),
        backdrop("Warning tape", Pattern.STRIPES, 0xFFFFD000, 0xFF111111, angle = 45f, scale = 0.35f),
        backdrop("Ocean waves", Pattern.STRIPES, 0xFF1C7ED6, 0xFF66D9E8, speed = -1, angle = 0f, scale = 0.6f),
        backdrop("Sunset", Pattern.STRIPES, 0xFFFF922B, 0xFF7048E8, speed = 1, angle = 90f, scale = 0.95f),
        backdrop("Matrix rain", Pattern.STRIPES, 0xFF2B8A3E, 0xFF000000, speed = 2, angle = 90f, scale = 0.2f),
        backdrop("Retro checker", Pattern.CHECKER, 0xFF111111, 0xFFFFFFFF, scale = 0.4f, angle = 0f),
        backdrop("Lava checker", Pattern.CHECKER, 0xFFE03131, 0xFFFF922B, speed = 1, scale = 0.5f, angle = 45f),
        backdrop("Polka party", Pattern.DOTS, 0xFFFFD43B, 0xFFFF4D8D),
        backdrop("Bubblegum", Pattern.DOTS, 0xFFFFC9E3, 0xFFFF8CC6, scale = 0.3f),
        backdrop("Hypno rays", Pattern.RAYS, 0xFF7048E8, 0xFF111111, speed = 2, scale = 0.3f),
        backdrop("Disco flash", Pattern.FLASH, 0xFFFF00C8, 0xFF00E5FF, speed = 4),
        backdrop("Night sky", Pattern.SOLID, 0xFF0B1E3F),
        backdrop("Mint", Pattern.SOLID, 0xFFB2F2BB),
    )

    private fun fill(e: Element, image: String?) =
        if (e.placeholder && image != null) e.copy(image = image, placeholder = false) else e

    // ---- built-ins -------------------------------------------------------------------------

    private fun bundle(name: String, motion: MotionSettings = MotionSettings(), vararg mods: Effect, target: BundleTarget = BundleTarget.PARENT) =
        Element(id = Ids.new("fb"), name = name, kind = ElementKind.FX_BUNDLE, motion = motion, mods = mods.toList(), bundle = BundleSettings(target = target))

    private fun mod(type: EffectType, vararg params: Pair<String, Float>) = Effect.create(type).copy(params = params.toMap())

    private fun holder(name: String = "Your image", tr: Transform = Transform(), parent: String? = null, motion: MotionSettings = MotionSettings()) =
        Element(id = Ids.new("st"), name = name, kind = ElementKind.IMAGE, placeholder = true, parentId = parent, transform = tr, motion = motion)

    private fun particles(preset: String, parent: String? = null, tr: Transform? = null): Element {
        val el = ParticlePresets.element(preset, Ids.new("px"))
        return el.copy(parentId = parent, transform = tr ?: el.transform)
    }

    /**
     * An old "look" (motion / colors / key / backdrop of an image) as a prefab: an FX Bundle, or
     * a scene (placeholder + bundle + backdrop) when it needs a key or a backdrop.
     */
    fun fromLook(name: String, look: AnimDoc, builtIn: Boolean = false): Prefab? {
        val up = look.look()
        val el = up.elements.firstOrNull() ?: return null
        val b = bundle(name, el.motion, *el.mods.toTypedArray())
        return if (el.key.on || up.backdrop.on) {
            val h = holder().copy(key = el.key)
            Prefab(name = name, kind = PrefabKind.SCENE, elements = listOf(h, b.copy(parentId = h.id)), backdrop = up.backdrop, builtIn = builtIn)
        } else {
            Prefab(name = name, kind = PrefabKind.FX_BUNDLE, elements = listOf(b), builtIn = builtIn)
        }
    }

    private val M = MotionSettings()

    val BUILT_IN: List<Prefab> by lazy {
        val looks = BUILT_IN_PRESETS.mapNotNull { fromLook(it.name, it.doc, builtIn = true) }
        val fx = listOf(
            Prefab(
                name = "Cyber overdrive", kind = PrefabKind.FX_BUNDLE,
                elements = listOf(bundle("Cyber overdrive", M.copy(hover = Fx(true, 0.7f, 1, 0.5f), wobble = Fx(true, 0.25f, 2)), mod(EffectType.AFTERIMAGE), mod(EffectType.RGB_SPLIT))),
            ),
            Prefab(
                name = "Echo drift", kind = PrefabKind.FX_BUNDLE,
                elements = listOf(bundle("Echo drift", M, mod(EffectType.AFTERIMAGE, "timing" to 1f, "drift" to 0.5f, "count" to 5f, "glow" to 0.7f))),
                description = "Afterimages without motion: offset per copy.",
            ),
            Prefab(
                name = "Blur spin", kind = PrefabKind.FX_BUNDLE,
                elements = listOf(bundle("Blur spin", M.copy(spin = Fx(true, 0.6f, 1)), mod(EffectType.MOTION_BLUR, "shutter" to 0.5f))),
            ),
            Prefab(
                name = "Speed dash", kind = PrefabKind.FX_BUNDLE,
                elements = listOf(bundle("Speed dash", M.copy(dash = Fx(true, 0.5f, 1, 0.5f)), mod(EffectType.MOTION_BLUR), mod(EffectType.SPEED_LINES, "mode" to 1f))),
            ),
        )
        val groups = run {
            val orbit = Element(id = Ids.new("gr"), name = "Orbit pair", kind = ElementKind.GROUP, motion = M.copy(spin = Fx(true, 0.5f, 1)))
            val twins = Element(id = Ids.new("gr"), name = "Wobble twins", kind = ElementKind.GROUP)
            val heart = Element(id = Ids.new("gr"), name = "Image with hearts", kind = ElementKind.GROUP)
            val heartSticker = holder(parent = heart.id, tr = Transform(x = 0.5f, y = 0.5f, size = 0.6f), motion = M.copy(pulse = Fx(true, 0.4f, 2, 1f)))
            listOf(
                Prefab(
                    name = "Orbit pair", kind = PrefabKind.GROUP,
                    elements = listOf(
                        orbit,
                        holder("Image A", Transform(x = 0.3f, y = 0.5f, size = 0.34f), orbit.id),
                        holder("Image B", Transform(x = 0.7f, y = 0.5f, size = 0.34f), orbit.id),
                    ),
                    description = "An Empty that spins; two placeholders circle around it.",
                ),
                Prefab(
                    name = "Wobble twins", kind = PrefabKind.GROUP,
                    elements = listOf(
                        twins,
                        holder("Left", Transform(x = 0.3f, y = 0.5f, size = 0.4f), twins.id, M.copy(wobble = Fx(true, 0.4f, 2))),
                        holder("Right", Transform(x = 0.7f, y = 0.5f, size = 0.4f), twins.id, M.copy(wobble = Fx(true, 0.4f, 2), hover = Fx(true, 0.3f, 1))),
                    ),
                ),
                Prefab(
                    name = "Image with hearts", kind = PrefabKind.GROUP,
                    elements = listOf(heart, particles("Hearts", heart.id, Transform(x = 0.5f, y = 0.6f)), heartSticker),
                ),
                Prefab(
                    name = "FX container", kind = PrefabKind.GROUP,
                    elements = listOf(bundle("FX container", M.copy(hover = Fx(true, 0.4f, 1)), mod(EffectType.GLOW), target = BundleTarget.CHILDREN)),
                    description = "An empty FX Bundle for its content: put elements into it.",
                ),
            )
        }
        val parts = ParticleSpecs.PRESETS.map { (name, _) -> Prefab(name = name, kind = PrefabKind.PARTICLES, elements = listOf(particles(name))) }
        val scenes = run {
            val rainy = holder(motion = M.copy(hover = Fx(true, 0.3f, 1)))
            val hype = holder(motion = M.copy(bounce = Fx(true, 0.4f, 2, 0.5f)))
            val cyber = holder(motion = M.copy(hover = Fx(true, 0.6f, 1, 0.4f)))
            listOf(
                Prefab(
                    name = "Rainy mood", kind = PrefabKind.SCENE,
                    elements = listOf(rainy, bundle("Gloomy", M, mod(EffectType.ADJUST, "saturation" to -0.5f, "brightness" to -0.1f)).copy(parentId = rainy.id), particles("Rain")),
                    backdrop = BackdropSettings(on = true, pattern = Pattern.SOLID, colorA = 0xFF1B2440.toInt()),
                ),
                Prefab(
                    name = "Hype", kind = PrefabKind.SCENE,
                    elements = listOf(particles("Confetti"), hype, bundle("Hype FX", M, mod(EffectType.SPEED_LINES)).copy(parentId = hype.id)),
                    backdrop = BackdropSettings(on = true, pattern = Pattern.RAYS, colorA = 0xFFFFD43B.toInt(), colorB = 0xFFFF8A3D.toInt(), speed = 1, scale = 0.4f),
                ),
                Prefab(
                    name = "Cyber", kind = PrefabKind.SCENE,
                    elements = listOf(cyber, bundle("Cyber FX", M, mod(EffectType.AFTERIMAGE), mod(EffectType.GLOW)).copy(parentId = cyber.id)),
                    backdrop = BackdropSettings(on = true, pattern = Pattern.SOLID, colorA = 0xFF120020.toInt()),
                ),
            )
        }
        (looks + fx + groups + parts + scenes + backdrops() + NodeDefaults.presets.map(::nodePrefab)).map { it.copy(builtIn = true) }
    }
}

/** Built-in prefabs plus the user's own (prefabs.json; old looks from presets.json are taken over once). */
class PrefabRepository private constructor(context: Context) {
    private val file = File(context.filesDir, "prefabs.json")
    private val legacy = File(context.filesDir, "presets.json")
    private val serializer = ListSerializer(Prefab.serializer())
    private val _prefabs = MutableStateFlow(Prefabs.BUILT_IN + loadUser())
    val prefabs: StateFlow<List<Prefab>> = _prefabs.asStateFlow()

    private fun loadUser(): List<Prefab> = SafeFile.read(file) { LabStore.json.decodeFromString(serializer, it) } ?: runCatching {
        when {
            legacy.exists() -> LabStore.json.decodeFromString(ListSerializer(Preset.serializer()), legacy.readText())
                .mapNotNull { Prefabs.fromLook(it.name, it.doc) }
                .also { runCatching { SafeFile.store(file, LabStore.json.encodeToString(serializer, it)) } }
            else -> emptyList()
        }
    }.getOrDefault(emptyList())

    private fun store(user: List<Prefab>) {
        _prefabs.value = Prefabs.BUILT_IN + user
        runCatching { SafeFile.store(file, LabStore.json.encodeToString(serializer, user)) }
    }

    private fun user() = _prefabs.value.filter { !it.builtIn }

    /** Saves [p]; it replaces a user prefab of the same kind and name, and takes over its id and the notes it has none of. */
    @Synchronized
    fun save(p: Prefab): Prefab {
        val was = user().firstOrNull { it.name == p.name && it.kind == p.kind }
        val now = p.copy(
            id = was?.id ?: p.id, builtIn = false,
            description = p.description.ifBlank { was?.description.orEmpty() }, tags = p.tags.ifEmpty { was?.tags.orEmpty() },
        )
        store(user().filter { it.id != now.id } + now)
        return now
    }

    /** Another name, description and tags for the user's prefab [id]; it keeps its place. */
    @Synchronized
    fun describe(id: String, name: String, description: String, tags: List<String>) =
        store(user().map { if (it.id == id) it.copy(name = name, description = description, tags = tags) else it })

    fun delete(p: Prefab) = store(user().filter { it.id != p.id })

    /** The user's own prefabs (what an export or a backup holds). */
    fun userPrefabs(): List<Prefab> = user()

    /**
     * Takes [incoming] over: one of the same kind and name is replaced, the rest are added (with
     * new ids where an id is taken). [replaceAll] = the user's prefabs become exactly [incoming]
     * (a restore). Returns how many were taken over.
     */
    @Synchronized
    fun import(incoming: List<Prefab>, replaceAll: Boolean = false): Int {
        val mine = incoming.filter { !it.builtIn }
        var kept = if (replaceAll) emptyList() else user().filter { u -> mine.none { it.name == u.name && it.kind == u.kind } }
        val ids = kept.mapTo(HashSet()) { it.id }
        for (p in mine) {
            val q = if (p.id in ids) p.copy(id = Ids.new("pf")) else p
            ids += q.id; kept = kept + q
        }
        store(kept)
        return mine.size
    }

    companion object {
        @Volatile private var instance: PrefabRepository? = null

        fun get(context: Context): PrefabRepository =
            instance ?: synchronized(this) { instance ?: PrefabRepository(context.applicationContext).also { instance = it } }
    }
}
