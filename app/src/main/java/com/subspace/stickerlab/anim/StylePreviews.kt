package com.subspace.stickerlab.anim

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Shader
import android.graphics.Paint
import android.graphics.LinearGradient
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.PathMotion
import com.subspace.stickerlab.data.PathPoint
import com.subspace.stickerlab.data.RecordedMotion
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectSpecs
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TextSettings
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.Effect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import java.io.File
import kotlin.math.ceil

/**
 * The menu previews kept in the app's cache folder (one PNG strip per preview): every background
 * variation and text effect (on a sample text; the same in every project), and every other
 * effect and motion on the app's logo as a stand-in image (shown in the add menus until the
 * previews on the selected image are drawn). Settings can draw them all ahead
 * ([precalculate]) and clear them ([clear]). A new app version takes over what the last one drew
 * (Settings: [com.subspace.stickerlab.data.AppSettings.keepPreviews]), or starts a fresh cache (the drawing may have changed).
 */
object StylePreviews {
    const val THUMB = 128
    const val FRAMES = 12
    const val BG_THUMB = 72
    const val BG_FRAMES = 12
    private const val TAG = "StickerLab"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var precalcJob: Job? = null

    /** Progress of [precalculate]: done / total; null = not running. */
    private val _progress = MutableStateFlow<Pair<Int, Int>?>(null)
    val progress: StateFlow<Pair<Int, Int>?> = _progress.asStateFlow()

    /** Bytes in the cache (updated on writes and [clear]). */
    private val _bytes = MutableStateFlow(-1L)
    val bytes: StateFlow<Long> = _bytes.asStateFlow()

    private fun root(ctx: Context) = File(ctx.cacheDir, "previews")

    /** This app version's folder (older versions' folders are removed on first use). */
    @Volatile private var dirCache: File? = null
    @Synchronized
    private fun dir(ctx: Context): File {
        dirCache?.let { return it }
        val stamp = runCatching {
            val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            "${pi.longVersionCode}-${pi.lastUpdateTime}"
        }.getOrDefault("0")
        return folderFor(root(ctx), stamp, com.subspace.stickerlab.data.AppPrefs.get(ctx).settings.value.keepPreviews).also { dirCache = it }
    }

    /** Version [stamp]'s folder in [root], the only one there after this; [keep]: with what the version before it drew. */
    internal fun folderFor(root: File, stamp: String, keep: Boolean): File {
        val mine = File(root, stamp)
        if (keep && !mine.exists()) root.listFiles()?.filter { it.isDirectory }?.maxByOrNull { it.lastModified() }?.renameTo(mine)
        root.listFiles()?.filter { it.name != stamp }?.forEach { it.deleteRecursively() }
        return mine.also { it.mkdirs() }
    }

    /** The edge of the cached previews (Settings › Caching); backgrounds are drawn at [bgPx]. */
    fun px(ctx: Context): Int = com.subspace.stickerlab.data.AppPrefs.get(ctx).settings.value.cachedPreview
    private fun bgPx(ctx: Context) = (px(ctx) * BG_THUMB / THUMB).coerceAtLeast(32)

    /** This resolution's folder: previews of another resolution are removed (drawn again when needed). */
    @Volatile private var sizedCache: Pair<Int, File>? = null
    @Synchronized
    private fun sized(ctx: Context): File {
        val n = px(ctx)
        sizedCache?.takeIf { it.first == n && it.second.exists() }?.let { return it.second }
        val d = dir(ctx)
        d.listFiles()?.filter { it.name != "p$n" }?.forEach { it.deleteRecursively() }
        return File(d, "p$n").also { it.mkdirs(); sizedCache = n to it }
    }

    private fun bgFile(ctx: Context, i: Int) = File(sized(ctx), "bg_$i.png")
    private fun textFile(ctx: Context, t: EffectType) = File(sized(ctx), "text_${t.name}.png")
    private fun fxFile(ctx: Context, t: EffectType) = File(sized(ctx), "fx_${t.name}.png")
    private fun motionFile(ctx: Context, n: String) = File(sized(ctx), "mo_$n.png")

    private fun particleFile(ctx: Context, n: String) = File(sized(ctx), "px_${n.replace(' ', '_')}.png")

    /** Renderers at the cache's resolution (one per thread: renderers keep state). */
    private val renderers = ThreadLocal<FrameRenderer>()
    private fun renderer(ctx: Context): FrameRenderer {
        val n = px(ctx)
        renderers.get()?.takeIf { it.size == n }?.let { return it }
        return FrameRenderer(n, allowGpu = false).also { renderers.set(it) }
    }

    // ---- drawing ----------------------------------------------------------------------------

    private fun renderBg(i: Int, n: Int): List<Bitmap> {
        val bs = BgStyles
        val st = bs.get(i)
        val spec = EffectSpecs.spec(EffectType.BACKGROUND)
        fun p(k: String) = spec.param(k)?.default ?: 0f
        // into our own pixels, not through BgStyles.render: its frames sit in a shared cache
        // the editor draws from (and they must never be recycled)
        val px = IntArray(n * n)
        return List(BG_FRAMES) { f ->
            bs.renderInto(
                px, st, n, n, n / 2f, n / 2f, n.toFloat(), f / BG_FRAMES.toFloat(), 1,
                p("scale"), p("angle"), p("detail"), p("soft"), 0, st.colors[0], st.colors[1], st.colors[2],
            )
            Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888)
        }
    }

    private val sampleText = Element(
        id = "fxthumbtext", name = "Text", kind = ElementKind.TEXT,
        text = TextSettings(text = "Hey!"),
        transform = Transform(x = 0.5f, y = 0.5f, size = 0.8f),
    )
    private val noImages = ImageCache({ emptyMap() }) { 1 }

    private fun renderText(r: FrameRenderer, type: EffectType): List<Bitmap> {
        val doc = AnimDoc(version = 2, elements = listOf(sampleText.copy(mods = listOf(Effect.create(type)))))
        return List(FRAMES) { i -> r.render(noImages, doc, i, FRAMES) }
    }


    // ---- the sample elements of the add menus (shared with the editor) ---------------------

    /** Effects that need movement to show (trails, blur, bones...): drawn with a gentle hover. */
    private val moving = setOf(EffectType.TRAIL, EffectType.MOTION_BLUR, EffectType.AFTERIMAGE, EffectType.BEND, EffectType.SPEED_LINES) + com.subspace.stickerlab.anim.WarpFx.TYPES
    private val hover = MotionSettings(on = true, hover = Fx(on = true, amount = 0.5f, speed = 1, extra = 0.6f))
    private val sampleBones = BoneSystem(
        joints = listOf(Joint("j0", 0f, 0.22f), Joint("j1", 0f, 0f), Joint("j2", 0f, -0.22f)),
        bones = listOf(
            Bone("b0", "j0", "j1", stiffness = 0.35f, spring = 0.6f),
            Bone("b1", "j1", "j2", stiffness = 0.2f, spring = 0.7f),
        ),
    )
    private val samplePath = PathMotion(
        on = true,
        points = listOf(PathPoint(-0.22f, 0.12f), PathPoint(0f, -0.18f, rotation = 20f), PathPoint(0.22f, 0.12f)),
    )
    private val sampleRec = RecordedMotion(
        on = true,
        xy = (0..24).flatMap { k -> val a = k / 24.0 * 2 * Math.PI; listOf(0.5f + 0.2f * kotlin.math.cos(a).toFloat(), 0.5f + 0.12f * kotlin.math.sin(2 * a).toFloat()) },
    )

    /** [el] alone and centered, at [size], without effects or motion. */
    private fun centered(el: Element, size: Float) = el.copy(
        parentId = null, mods = emptyList(), motion = MotionSettings(),
        transform = el.transform.copy(x = 0.5f, y = 0.5f, size = size, scale = 1f, rotation = 0f, opacity = 1f),
    )

    /** The image of the add-effect menu: [el] alone and centered, 15% of the frame free on each side. */
    fun effectBase(el: Element) = centered(el, 0.7f)
    /** The image of the Add motion menu: smaller than for effects (room to move). */
    fun motionBase(el: Element) = centered(el, 0.42f)

    /** Effects that are the whole picture: shown without an image in front of them. */
    fun ownGround(type: EffectType) = type == EffectType.BACKGROUND || type == EffectType.SHAPE_PATTERN || type == EffectType.LINE_PATTERN

    /** [base] with effect [type] (not a text effect). */
    fun effectElement(base: Element, type: EffectType) = if (type != EffectType.BACKGROUND && ownGround(type)) Element(id = base.id, name = base.name, kind = ElementKind.BACKGROUND, mods = listOf(Effect.create(type))) else base.copy(
        mods = listOf(Effect.create(type)),
        motion = if (type in moving) hover else base.motion,
        boneSystem = if (type == EffectType.BEND) sampleBones else base.boneSystem,
    )

    /** [base] with motion [name]. */
    fun motionElement(base: Element, name: String) = base.copy(
        motion = when (name) {
            "path" -> MotionSettings(path = samplePath)
            "recorded" -> MotionSettings(recorded = sampleRec)
            else -> MotionSettings().added(name)
        },
    )

    /** The picture name of the sample image. */
    private const val LOGO = "__stylepreview_logo"
    @Volatile private var sampleBmp: Bitmap? = null

    /**
     * The picture the previews are drawn on: a round-cornered face filling its square, with a
     * rim, a band, eyes and a mouth, so effects have edges, colors and details to work on.
     */
    private fun sample(): Bitmap = sampleBmp ?: synchronized(this) {
        sampleBmp ?: run {
            val n = 256
            val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val body = android.graphics.Path().apply { addRoundRect(2f, 2f, n - 2f, n - 2f, 88f, 88f, android.graphics.Path.Direction.CW) }
            p.shader = LinearGradient(0f, 0f, n * 0.4f, n.toFloat(), 0xFFFFC23C.toInt(), 0xFFF0506E.toInt(), Shader.TileMode.CLAMP)
            c.drawPath(body, p)
            p.shader = null
            c.save(); c.clipPath(body)
            p.color = 0xFF2BB7A9.toInt()
            c.rotate(-18f, n / 2f, n * 0.82f); c.drawRect(-n.toFloat(), n * 0.76f, n * 2f, n * 0.92f, p)
            c.restore()
            p.color = 0x66FFFFFF; c.drawOval(30f, 22f, 112f, 64f, p)
            p.color = 0xFF26233A.toInt(); c.drawCircle(88f, 108f, 22f, p); c.drawCircle(168f, 108f, 22f, p)
            p.color = 0xFFFFFFFF.toInt(); c.drawCircle(96f, 100f, 8f, p); c.drawCircle(176f, 100f, 8f, p)
            p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = 12f
            p.color = 0xFF26233A.toInt(); c.drawArc(90f, 112f, 166f, 172f, 25f, 130f, false, p)
            p.strokeWidth = 8f; p.color = 0xFFFFFFFF.toInt(); c.drawRoundRect(6f, 6f, n - 6f, n - 6f, 84f, 84f, p)
            b.also { sampleBmp = it }
        }
    }

    private val logoElement = Element(id = "stylepreviewlogo", name = "Logo", image = LOGO)
    private fun logoSource(ctx: Context): ImageSource {
        val img = mapOf(LOGO to sample())
        val n = px(ctx)
        return ImageCache({ img }) { el -> ceil(n * el.transform.size * 1.3f).toInt() }
    }

    private fun renderEl(r: FrameRenderer, src: ImageSource, el: Element): List<Bitmap> = renderDoc(r, src, AnimDoc(version = 2, elements = shown(el)))

    /** [el] as it is shown for its effect: one that bends the scene behind an element gets [el] as that scene. */
    private fun shown(el: Element): List<Element> {
        val m = el.mods.firstOrNull { it.type == EffectType.SIM_LENS_BG } ?: return listOf(el)
        return listOf(el.copy(id = "\u0001behind", mods = emptyList()), Element(id = el.id, name = el.name, kind = ElementKind.BACKGROUND, mods = listOf(m)))
    }

    /** Motion [name] on [base] (one in depth as the camera shows it). */
    private fun renderMotion(r: FrameRenderer, src: ImageSource, base: Element, name: String): List<Bitmap> = motionElement(base, name).let { el ->
        DepthMotions.preview(name, el, base)?.let { renderDoc(r, src, it) } ?: renderEl(r, src, el)
    }

    private fun renderDoc(r: FrameRenderer, src: ImageSource, doc: AnimDoc): List<Bitmap> {
        return List(FRAMES) { i -> r.render(src, doc, i, FRAMES) }
    }

    // ---- disk -------------------------------------------------------------------------------

    private fun save(file: File, frames: List<Bitmap>) = runCatching {
        val w = frames[0].width
        val h = frames[0].height
        val strip = Bitmap.createBitmap(w * frames.size, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(strip)
        frames.forEachIndexed { k, b -> c.drawBitmap(b, (k * w).toFloat(), 0f, null) }
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.outputStream().buffered().use { strip.compress(Bitmap.CompressFormat.PNG, 100, it) }
        strip.recycle()
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        _bytes.value = -1L
    }.onFailure { Log.w(TAG, "saving preview ${file.name} failed", it) }

    private fun load(file: File, count: Int): FrameStrip? {
        if (!file.exists()) return null
        return runCatching {
            val strip = BitmapFactory.decodeFile(file.path) ?: return null
            val w = strip.width / count
            if (w <= 0 || strip.width != w * count) { file.delete(); return null }
            // kept as the one strip it is on disk (see FrameStrip)
            FrameStrip(strip.asImageBitmap(), count)
        }.getOrNull()
    }

    // ---- public -----------------------------------------------------------------------------

    /** Background variation [i]'s preview: from the cache, or drawn now (and kept). */
    fun background(ctx: Context, i: Int): FrameStrip? {
        val f = bgFile(ctx, i)
        load(f, BG_FRAMES)?.let { return it }
        val frames = runCatching { renderBg(i, bgPx(ctx)) }.getOrNull() ?: return null
        save(f, frames)
        return FrameStrip.of(frames)
    }

    /** Text effect [type]'s preview on a sample text: from the cache, or drawn now (and kept). */
    fun text(ctx: Context, type: EffectType): FrameStrip? {
        val f = textFile(ctx, type)
        load(f, FRAMES)?.let { return it }
        val frames = runCatching { renderText(renderer(ctx), type) }.getOrNull() ?: return null
        save(f, frames)
        return FrameStrip.of(frames)
    }

    /**
     * Effects whose menu preview does not depend on the selected image: text effects (drawn on a
     * sample text) and the backgrounds / patterns (they fill the frame). Their cached preview is
     * shown as it is, never drawn again on the image.
     */
    fun needsNoImage(t: EffectType) = t.isText || EffectSpecs.spec(t).group == EffectGroup.BACKGROUND

    /** The cached previews of the effects: text effects on the sample text, the others on the logo. */
    fun cachedEffects(ctx: Context): Map<EffectType, FrameStrip> =
        EffectType.entries.mapNotNull { t -> load(if (t.isText) textFile(ctx, t) else fxFile(ctx, t), FRAMES)?.let { t to it } }.toMap()

    /** A [needsNoImage] effect's preview: from the cache, or drawn now (and kept). */
    fun fixedEffect(ctx: Context, type: EffectType): FrameStrip? {
        if (type.isText) return text(ctx, type)
        val f = fxFile(ctx, type)
        load(f, FRAMES)?.let { return it }
        val frames = runCatching { renderEl(renderer(ctx), logoSource(ctx), effectElement(effectBase(logoElement), type)) }.getOrNull() ?: return null
        save(f, frames)
        return FrameStrip.of(frames)
    }

    /**
     * One frame of effect [mod] as the menu's previews show effects: on the sample image (a
     * text effect on the sample text); a background alone, with nothing in front of it.
     */
    fun variant(ctx: Context, mod: Effect): Bitmap? = runCatching {
        val alone = ownGround(mod.type)
        val el = if (alone) Element(id = "fxthumbbg", name = "Background", kind = ElementKind.BACKGROUND)
        else if (mod.type.isText) sampleText else effectElement(effectBase(logoElement), mod.type)
        val src = if (mod.type.isText || alone) noImages else logoSource(ctx)
        renderer(ctx).render(src, AnimDoc(version = 2, elements = shown(el.copy(mods = listOf(mod)))), FRAMES / 3, FRAMES)
    }.getOrNull()

    /** Motion [name]'s preview on the logo: from the cache, or drawn now (and kept). */
    fun fixedMotion(ctx: Context, name: String): FrameStrip? {
        val f = motionFile(ctx, name)
        load(f, FRAMES)?.let { return it }
        val frames = runCatching { renderMotion(renderer(ctx), logoSource(ctx), motionBase(logoElement), name) }.getOrNull() ?: return null
        save(f, frames)
        return FrameStrip.of(frames)
    }

    /** Ready-made particle system [name]'s preview ([com.subspace.stickerlab.data.ParticlePresets]): from the cache, or drawn now (and kept). */
    fun particles(ctx: Context, name: String): FrameStrip? {
        val f = particleFile(ctx, name)
        load(f, FRAMES)?.let { return it }
        val frames = runCatching { renderParticles(renderer(ctx), name) }.getOrNull() ?: return null
        save(f, frames)
        return FrameStrip.of(frames)
    }

    private fun renderParticles(r: FrameRenderer, name: String): List<Bitmap> =
        renderEl(r, noImages, com.subspace.stickerlab.data.ParticlePresets.element(name, "pxpreview").let { e ->
            // (a ring around its place: whole in the picture)
            if (e.particle("emitter") == 4f) e.copy(transform = e.transform.copy(y = 0.5f)) else e
        })

    /** The cached logo previews of the motions [names], for the Add motion menu until its own are drawn. */
    fun cachedMotions(ctx: Context, names: List<String>): Map<String, FrameStrip> =
        names.mapNotNull { n -> load(motionFile(ctx, n), FRAMES)?.let { n to it } }.toMap()

    /** Draws every preview not in the cache yet, in the background ([progress] shows how far). */
    @Synchronized
    fun precalculate(ctx0: Context) {
        if (precalcJob?.isActive == true) return
        val ctx = ctx0.applicationContext
        precalcJob = scope.launch {
            val texts = EffectType.entries.filter { it.isText }
            val effects = EffectType.entries.filter { !it.isText }
            val motions = MotionSettings.DEFAULT_ORDER
            val particles = com.subspace.stickerlab.data.ParticlePresets.names
            val total = BgStyles.size + texts.size + effects.size + motions.size + particles.size
            var done = 0
            _progress.value = 0 to total
            /** Draws [f] with [draw] unless it is there already. */
            suspend fun one(f: File, draw: () -> List<Bitmap>) {
                yield()
                if (!f.exists()) runCatching(draw).onFailure { Log.w(TAG, "preview ${f.name} failed", it) }
                    .getOrNull()?.let { fr -> save(f, fr); fr.forEach { it.recycle() } }
                _progress.value = ++done to total
            }
            try {
                val bgN = bgPx(ctx)
                for (i in 0 until BgStyles.size) one(bgFile(ctx, i)) { renderBg(i, bgN) }
                val r = FrameRenderer(px(ctx), allowGpu = false)
                for (t in texts) one(textFile(ctx, t)) { renderText(r, t) }
                val src = logoSource(ctx)
                val fxBase = effectBase(logoElement)
                for (t in effects) one(fxFile(ctx, t)) { renderEl(r, src, effectElement(fxBase, t)) }
                val moBase = motionBase(logoElement)
                for (n in motions) one(motionFile(ctx, n)) { renderMotion(r, src, moBase, n) }
                for (n in particles) one(particleFile(ctx, n)) { renderParticles(r, n) }
            } finally {
                _progress.value = null
                refreshSize(ctx)
            }
        }
    }

    /** Stops [precalculate] (what is drawn stays). */
    fun cancel() { precalcJob?.cancel() }

    /** Removes every cached preview. */
    fun clear(ctx: Context) {
        precalcJob?.cancel()
        synchronized(this) {
            root(ctx).deleteRecursively()
            dirCache = null
            sizedCache = null
        }
        _bytes.value = 0L
    }

    /** Recounts the cache's size into [bytes]. */
    fun refreshSize(ctx: Context) {
        _bytes.value = root(ctx).walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
