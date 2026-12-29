package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.hardware.HardwareBuffer
import android.media.ImageReader
import android.util.Log

/**
 * Drawing on the GPU: drawing commands (a whole frame's display list, see [FrameRenderer]) rendered
 * off screen into an [ImageReader], then copied back into a software bitmap (for the preview, the
 * GIF encoder, the video encoder).
 *
 * Every call returns null when the GPU is off or fails; the caller then draws on the CPU. After a
 * failure (no GPU, e.g. unit tests) the GPU stays off for the session. Switch with [enabled]
 * (Settings → "GPU rendering").
 */
object GpuFx {
    private const val TAG = "GpuFx"

    /** Draw on the GPU (else always the CPU). */
    @Volatile var enabled = true
    /** Unit tests (Robolectric) have no GPU: there it is never tried. */
    @Volatile private var broken = android.os.Build.FINGERPRINT == "robolectric"
    /** Why the GPU was switched off this session ([fail]); null = it was not. Shown in the perf overlay. */
    @Volatile var failReason: String? = null
        private set

    /** Drawing straight into graphics buffers: Android 14+, and not in tests ([inTests]). */
    private val buffers: Boolean get() = android.os.Build.VERSION.SDK_INT >= 34 && images > 1

    /** Pictures a target's reader holds; 1 in tests: asked for the latest, Robolectric's reader never comes to an end with more. */
    private var images = 2

    /**
     * Tests: draw as on the GPU, with Android's own renderer in software (Robolectric in native graphics mode with
     * sdk 35; every frame goes through an [ImageReader]). Slow, so for small frames. [on] = false: back to none.
     */
    fun inTests(on: Boolean) {
        check(android.os.Build.FINGERPRINT == "robolectric")
        System.setProperty("robolectric.pixelCopyRenderMode", "hardware")
        broken = !on; failReason = null; images = if (on) 1 else 2
        synchronized(this) { targets.values.forEach { it.close() }; targets.clear() }
    }

    /** Try the GPU again after a failure (the Settings switch turned on again). */
    fun rearm() {
        if (android.os.Build.FINGERPRINT == "robolectric") return
        broken = false; failReason = null
    }

    /**
     * Read frames back by mapping the frame's buffer and copying its bytes (one memcpy) instead of
     * a GPU copy into a new bitmap (about 5 % faster per preview frame on an Adreno 750, same
     * pixels). Targets made from then on; switched off for the session if mapping fails.
     */
    @Volatile var cpuRead = true

    /** Off-screen target of one size. */
    private class Target(w: Int, h: Int, val cpu: Boolean = cpuRead) {
        val reader: ImageReader = ImageReader.newInstance(
            w, h, PixelFormat.RGBA_8888, images,
            // sampled too: the GPU copy still works if mapping fails
            HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or
                (if (cpu) HardwareBuffer.USAGE_CPU_READ_OFTEN else 0L),
        )
        /** A fresh renderer: the layer textures of the frame drawn are freed. */
        fun reset() {
            renderer.destroy()
            renderer.setContentRoot(node)
            renderer.setSurface(reader.surface)
        }
        val node = RenderNode("fx").apply { setPosition(0, 0, w, h) }
        val renderer = HardwareRenderer().apply {
            isOpaque = false
            setContentRoot(node)
            setSurface(reader.surface)
        }

        fun close() {
            runCatching { renderer.destroy() }
            runCatching { reader.close() }
            runCatching { node.discardDisplayList() }
        }
    }

    /**
     * Where the time of GPU frames goes (wall clock, ns; logged as "StickerLabPerf" every
     * [STATS_EVERY] frames): waiting for the lock, recording (without kept layers), drawing,
     * waiting for the GPU, copying back, resetting the renderer, and the kept layers ([keep]).
     */
    private object Stats {
        var frames = 0; var lockWait = 0L; var record = 0L; var sync = 0L; var fence = 0L; var copy = 0L; var reset = 0L
        var keeps = 0; var keepTime = 0L; var drops = 0
    }
    private const val STATS_EVERY = 20
    private const val SLOW_DRAW_NS = 40_000_000L

    /** A few sizes at a time (preview layer, padded layer, export), most recent last. Guarded by `this`. */
    private val targets = LinkedHashMap<Long, Target>()

    private fun target(w: Int, h: Int): Target {
        val key = (w.toLong() shl 32) or h.toLong()
        targets.remove(key)?.let { if (it.cpu == cpuRead) { targets[key] = it; return it } else it.close() }
        if (targets.size >= 4) targets.remove(targets.keys.first())?.close()
        return Target(w, h).also { targets[key] = it }
    }

    /**
     * How often this thread drew nodes on the GPU ([render], [keep]). Each time leaves the nodes it
     * drew empty, so a node recorded before must not be counted on once this has changed.
     */
    val drawn: ThreadLocal<IntArray> = ThreadLocal.withInitial { IntArray(1) }

    /**
     * A new [w] × [h] software bitmap with what [draw] draws (on a transparent GPU canvas), with
     * [effect] applied to all of it; null = not done (draw on the CPU instead). Calls are
     * serialized (one GPU, shared targets).
     */
    fun render(w: Int, h: Int, effect: RenderEffect? = null, draw: (Canvas) -> Unit): Bitmap? {
        drawn.get()!![0]++
        if (!enabled || broken || w <= 0 || h <= 0) return null
        if (parallel && NativeCore.available && buffers) {
            return try { renderOwn(w, h, effect, draw = draw) } catch (t: Throwable) { fail(t); null }
        }
        return try {
            val asked = System.nanoTime()
            synchronized(this) {
                val waited = System.nanoTime() - asked
                synchronized(Stats) { Stats.lockWait += waited }
                renderLocked(w, h, effect, draw)
            }
        } catch (t: Throwable) {
            fail(t)
            null
        }
    }

    /**
     * [node] ([w] × [h]) drawn into a graphics buffer of its own that stays on the GPU (a hardware
     * bitmap, see [LayerCache]); null = not done. Android 14+.
     *
     * Not under the lock of [render]: every call has its own buffer and renderer and draws only
     * the caller's nodes, so the render threads no longer wait for each other's layers (the GPU
     * still takes the requests one after the other).
     *
     * [part]: only that part of it, in a buffer as big as the part.
     */
    fun keep(node: RenderNode, w: Int, h: Int, part: android.graphics.Rect? = null): Pair<HardwareBuffer, Bitmap>? {
        if (!available || !buffers) return null
        drawn.get()!![0]++
        val t0 = System.nanoTime()
        try { return keepOwn(node, w, h, part) } finally {
            val took = System.nanoTime() - t0
            synchronized(Stats) { Stats.keeps++; Stats.keepTime += took }
        }
    }

    @androidx.annotation.RequiresApi(34)
    private fun keepOwn(node: RenderNode, w0: Int, h0: Int, part: android.graphics.Rect? = null, inTurn: Boolean = false): Pair<HardwareBuffer, Bitmap> {
        val w = part?.width() ?: w0; val h = part?.height() ?: h0
        val buffer = HardwareBuffer.create(w, h, HardwareBuffer.RGBA_8888, 1, HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT)
        var ok = false
        try {
            val root = RenderNode("keep").apply { setPosition(0, 0, w, h) }
            val c = root.beginRecording(w, h)
            try {
                c.drawColor(Color.TRANSPARENT, BlendMode.CLEAR)
                if (part != null) c.translate(-part.left.toFloat(), -part.top.toFloat())
                c.drawRenderNode(node)
            } finally {
                root.endRecording()
            }
            try { flat(node) { drawInto(buffer, root, inTurn) } } finally { root.discardDisplayList() }
            val bmp = Bitmap.wrapHardwareBuffer(buffer, ColorSpace.get(ColorSpace.Named.SRGB)) ?: throw IllegalStateException("wrap failed")
            ok = true
            return buffer to bmp
        } finally {
            if (!ok) buffer.close()
        }
    }

    /**
     * While [block] draws a picture that is [node] and nothing else: [node] is drawn straight into
     * it. As a layer of its own, like every other node, it was a texture as big as the picture,
     * then copied into it. (A node with a [RenderEffect] stays a layer, Android sees to that.)
     */
    fun <T> flat(node: RenderNode?, block: () -> T): T {
        if (node == null || !GpuFast.flat) return block()
        node.setUseCompositingLayer(false, null)
        try { return block() } finally { node.setUseCompositingLayer(true, null) }
    }

    /**
     * Draw frames without the shared lock ([render]): each call records its own node, draws it
     * with a renderer of its own into a graphics buffer of its own, waits only for its own fence
     * and copies the pixels back natively ([NativeCore.copyBuffer]). The workers then overlap:
     * one records or copies while another's frame is on the GPU. Needs Android 14 and the
     * native core; else the locked path. Debug switch for A/B runs.
     */
    @Volatile var parallel = true

    /**
     * Frames on the GPU at once in the [parallel] path; recording and copying back overlap freely.
     * More at once was slower on an Adreno 750 (2: +18 %, 3: +20 % per export frame; each holds its
     * own layer textures); 1 with the others recording and copying alongside: -6 %.
     */
    @Volatile var gpuSlots = 1
        set(v) { field = v.coerceIn(1, 8); gate.slots = field }

    /**
     * The frame on screen goes first: while a [live] frame waits for the GPU, no look-ahead or
     * export frame gets in before it (they otherwise queue up to 5 frames' GPU work in front of
     * it, e.g. right after an edit, when the editor's workers redraw the loop). Debug switch.
     */
    @Volatile var livePriority = true

    /** Marks the GPU work [block] does on this thread as the frame on screen (see [livePriority]). */
    fun <T> live(block: () -> T): T {
        val prev = liveThread.get()
        liveThread.set(true)
        try { return block() } finally { liveThread.set(prev) }
    }
    private val liveThread = ThreadLocal<Boolean?>()

    /** [gpuSlots] frames on the GPU at once, the [live] ones first. */
    private class Gate(@Volatile var slots: Int) {
        private val lock = java.util.concurrent.locks.ReentrantLock(true)
        private val free = lock.newCondition()
        private var used = 0
        private var liveWaiting = 0

        fun acquire(live: Boolean) {
            lock.lock()
            try {
                if (live) liveWaiting++
                try {
                    while (used >= slots || (!live && liveWaiting > 0)) free.await()
                } finally {
                    if (live) liveWaiting--
                }
                used++
            } finally {
                lock.unlock()
            }
        }

        fun release() {
            lock.lock()
            try { used--; free.signalAll() } finally { lock.unlock() }
        }
    }
    private val gate = Gate(1)

    /** A frame's renderer is made before its turn on the chip, while the one before is drawn. Debug switch. */
    @Volatile var early = false

    /** Live frames on the chip now: all that is left of them is waiting for it. */
    private val liveDrawing = java.util.concurrent.atomic.AtomicInteger(0)

    /** The [live] frame is being drawn by the chip: other frames can be prepared meanwhile, they come after it. */
    val liveOnChip: Boolean get() = liveDrawing.get() > 0

    private fun isLive() = livePriority && liveThread.get() == true

    /** CPU-readable frame buffers by size, reused over frames (allocating 16 MB per 2048² frame is slow). */
    private val frameBuffers = HashMap<Long, ArrayDeque<HardwareBuffer>>()
    private const val KEEP_FRAME_BUFFERS = 8

    private fun frameBuffer(w: Int, h: Int): HardwareBuffer {
        val key = (w.toLong() shl 32) or h.toLong()
        synchronized(frameBuffers) { frameBuffers[key]?.removeLastOrNull()?.let { if (!it.isClosed) return it } }
        return HardwareBuffer.create(
            w, h, HardwareBuffer.RGBA_8888, 1,
            HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or HardwareBuffer.USAGE_CPU_READ_OFTEN,
        )
    }

    internal fun giveBack(b: HardwareBuffer) {
        val key = (b.width.toLong() shl 32) or b.height.toLong()
        synchronized(frameBuffers) {
            // the pool follows the current sizes: other sizes go when a new one comes in
            if (frameBuffers.keys.any { it != key }) frameBuffers.keys.filter { it != key }.forEach { k -> frameBuffers.remove(k)?.forEach { it.close() } }
            val q = frameBuffers.getOrPut(key) { ArrayDeque() }
            if (q.size < KEEP_FRAME_BUFFERS) q.addLast(b) else b.close()
        }
    }

    /** What [read] gives: the [pixels], and the same [picture] on the GPU ([buffer] goes to [giveBack] when nothing draws it any more). */
    class Read(val pixels: Bitmap, val picture: Bitmap, val buffer: HardwareBuffer)

    /** As [render], with the picture kept on the GPU too, so it can be drawn on without an upload; null = not here (use [render]). */
    fun read(w: Int, h: Int, draw: (Canvas) -> Unit): Read? {
        if (!available || !parallel || !NativeCore.available || !buffers || w <= 0 || h <= 0) return null
        drawn.get()!![0]++
        return try {
            var kept: HardwareBuffer? = null
            val px = renderOwn(w, h, null, { kept = it }, draw)
            val hw = Bitmap.wrapHardwareBuffer(kept!!, ColorSpace.get(ColorSpace.Named.SRGB)) ?: throw IllegalStateException("wrap failed")
            Read(px, hw, kept!!)
        } catch (t: Throwable) {
            fail(t)
            null
        }
    }

    /**
     * [node] ([w] × [h]) as a finished frame to be shown: a hardware bitmap that owns its memory
     * (nothing to free), never read back. In turn with the other frames ([gate]), the [live] one
     * first. Null = not here, or it failed: [node] is empty then, record it again.
     */
    fun frame(node: RenderNode, w: Int, h: Int): Bitmap? {
        if (!available || framesBroken || !buffers) return null
        drawn.get()!![0]++
        return try {
            val (buffer, bmp) = keepOwn(node, w, h, inTurn = true)
            buffer.close() // the bitmap has its own hold on it
            bmp
        } catch (t: Throwable) {
            framesBroken = true
            Log.w(TAG, "a frame could not stay on the GPU, reading them back from now on", t)
            null
        }
    }
    @Volatile private var framesBroken = false

    /**
     * [node] drawn now as a picture that stays on the GPU, in turn with the frames ([gate]): a part of
     * a frame too big to be drawn in one go. Null = not here. Throws when the GPU failed.
     */
    fun piece(node: RenderNode, w: Int, h: Int, part: android.graphics.Rect? = null): Pair<HardwareBuffer, Bitmap>? {
        if (!available || !buffers) return null
        drawn.get()!![0]++
        return keepOwn(node, w, h, part, inTurn = true)
    }

    /** What [draw] draws put into [buffer] ([w] × [h]), in turn with the frames. Throws when the GPU failed. */
    @androidx.annotation.RequiresApi(34)
    fun into(buffer: HardwareBuffer, w: Int, h: Int, draw: (Canvas) -> Unit) {
        val root = RenderNode("into").apply { setPosition(0, 0, w, h) }
        try {
            val c = root.beginRecording(w, h)
            try { draw(c) } finally { root.endRecording() }
            drawInto(buffer, root, inTurn = true)
        } finally { root.discardDisplayList() }
    }

    /** [keep]: takes the buffer drawn into (else it is used again for the next frame). */
    @androidx.annotation.RequiresApi(34)
    private fun renderOwn(w: Int, h: Int, effect: RenderEffect?, keep: ((HardwareBuffer) -> Unit)? = null, draw: (Canvas) -> Unit): Bitmap {
        val r0 = System.nanoTime()
        val root = RenderNode("frame").apply { setPosition(0, 0, w, h); setRenderEffect(effect) }
        val c = root.beginRecording(w, h)
        try {
            c.drawColor(Color.TRANSPARENT, BlendMode.CLEAR)
            draw(c)
        } finally {
            root.endRecording()
        }
        val s0 = System.nanoTime()
        val buffer = frameBuffer(w, h)
        var back = false
        try {
            try { drawInto(buffer, root, inTurn = true) } finally { root.discardDisplayList() }
            val c0 = System.nanoTime()
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            if (!NativeCore.copyBuffer(buffer, out)) {
                out.recycle()
                throw IllegalStateException("native copy failed")
            }
            back = true
            val e0 = System.nanoTime()
            synchronized(Stats) {
                Stats.record += s0 - r0; Stats.sync += c0 - s0; Stats.copy += e0 - c0
                if (++Stats.frames == STATS_EVERY) logStats()
            }
            return out
        } finally {
            if (!back) buffer.close() else if (keep != null) keep(buffer) else giveBack(buffer)
        }
    }

    /**
     * Draws [root] into [buffer] with a renderer of its own (closed after: no layer textures stay) and waits for the GPU.
     * [inTurn]: with the other frames ([gate]); only the chip's own work is done in turn, all else before.
     */
    @androidx.annotation.RequiresApi(34)
    private fun drawInto(buffer: HardwareBuffer, root: RenderNode, inTurn: Boolean = false) {
        var entered = false; var live = false
        fun enter() { live = isLive(); gate.acquire(live); entered = true; if (live) liveDrawing.incrementAndGet() }
        if (inTurn && !early) enter()
        var renderer: android.graphics.HardwareBufferRenderer? = null
        try {
            renderer = android.graphics.HardwareBufferRenderer(buffer)
            renderer.setContentRoot(root)
            val done = java.util.concurrent.CountDownLatch(1)
            var status = -1
            var fence: android.hardware.SyncFence? = null
            val request = renderer.obtainRenderRequest().setColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            if (inTurn && !entered) enter()
            request.draw({ it.run() }) { r -> status = r.status; fence = r.fence; done.countDown() }
            if (!done.await(5, java.util.concurrent.TimeUnit.SECONDS)) throw IllegalStateException("not drawn in time")
            fence?.use { f -> if (f.isValid && !f.await(java.time.Duration.ofSeconds(5))) throw IllegalStateException("GPU timed out") }
            if (status != android.graphics.HardwareBufferRenderer.RenderResult.SUCCESS) throw IllegalStateException("render status $status")
        } finally {
            // (its textures are free before the next frame needs some)
            try { renderer?.close() } finally { if (entered) { if (live) liveDrawing.decrementAndGet(); gate.release() } }
        }
    }

    /** True when frames can be drawn on the GPU (switched on, and it worked so far). */
    val available: Boolean get() = enabled && !broken

    /** Drawing on the GPU failed ([t]): the CPU from now on (this session). */
    fun fail(t: Throwable) {
        if (broken) return
        broken = true
        failReason = "${t.javaClass.simpleName}: ${t.message}".take(80)
        Log.w(TAG, "GPU rendering failed, using the CPU", t)
        synchronized(this) { targets.values.forEach { it.close() }; targets.clear() }
        synchronized(frameBuffers) { frameBuffers.values.forEach { q -> q.forEach { it.close() } }; frameBuffers.clear() }
    }

    private fun renderLocked(w: Int, h: Int, effect: RenderEffect?, draw: (Canvas) -> Unit): Bitmap {
        val t = target(w, h)
        t.node.setRenderEffect(effect)
        val r0 = System.nanoTime()
        val c = t.node.beginRecording(w, h)
        try {
            c.drawColor(Color.TRANSPARENT, BlendMode.CLEAR)
            draw(c)
        } finally {
            t.node.endRecording()
        }
        val rec = System.nanoTime() - r0
        synchronized(Stats) { Stats.record += rec }
        try {
            return drawAndRead(t)
        } finally {
            val z0 = System.nanoTime()
            // the frame's layer textures (one per element, padded ones up to 4096²) would stay
            // allocated on the GPU between frames; the app's own window then runs short of
            // graphics memory and flashes white. Everything is redrawn per frame anyway. (Keeping the
            // renderer over a few frames was ~8 % faster, but with kept layers some frames of real
            // projects then showed stale layer contents.)
            t.node.discardDisplayList()
            t.reset()
            val rs = System.nanoTime() - z0
            synchronized(Stats) { Stats.reset += rs; if (++Stats.frames == STATS_EVERY) logStats() }
        }
    }

    private fun logStats() = with(Stats) {
        fun ms(ns: Long) = ns / 1e6 / frames
        Log.d(
            "StickerLabPerf",
            "gpu frame avg ms: lock wait %.1f · record %.1f · draw %.1f · gpu wait %.1f · copy back %.1f · reset %.1f · kept layers %.1f/frame %.1f ms · dropped %d".format(
                ms(lockWait), ms(record), ms(sync), ms(fence), ms(copy), ms(reset), keeps.toDouble() / frames, ms(keepTime), drops,
            ),
        )
        drops = 0
        frames = 0; lockWait = 0; record = 0; sync = 0; fence = 0; copy = 0; reset = 0; keeps = 0; keepTime = 0
    }

    /** Row buffer for [readPlanes] when rows are padded. Guarded by `this` (as [render]). */
    private var rows: java.nio.ByteBuffer? = null

    /** The frame [image] (RGBA_8888, CPU-readable) copied into a new bitmap (same byte order, premultiplied). */
    private fun readPlanes(image: android.media.Image): Bitmap {
        val w = image.width; val h = image.height
        val plane = image.planes[0]
        val src = plane.buffer
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val row = w * 4
        if (plane.rowStride == row && plane.pixelStride == 4) {
            src.rewind()
            src.limit(row * h)
            out.copyPixelsFromBuffer(src)
            return out
        }
        val dst = rows?.takeIf { it.capacity() >= row * h } ?: java.nio.ByteBuffer.allocateDirect(row * h).also { rows = it }
        dst.clear()
        for (y in 0 until h) {
            src.limit(y * plane.rowStride + row)
            src.position(y * plane.rowStride)
            dst.put(src)
        }
        dst.flip()
        out.copyPixelsFromBuffer(dst)
        return out
    }

    private fun drawAndRead(t: Target): Bitmap {
        val s0 = System.nanoTime()
        var result = t.renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
        if (result and HardwareRenderer.SYNC_FRAME_DROPPED != 0) {
            // not drawn this time (the reader would hand back an older picture): a renderer kept
            // over several frames ([resetEvery]) can find its swap chain "stuffed" and skip one;
            // a fresh renderer draws
            synchronized(Stats) { Stats.drops++ }
            t.reset()
            result = t.renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
        }
        if (result and (HardwareRenderer.SYNC_LOST_SURFACE_REWARD_IF_FOUND or HardwareRenderer.SYNC_CONTEXT_IS_STOPPED or HardwareRenderer.SYNC_FRAME_DROPPED) != 0) {
            throw IllegalStateException("syncAndDraw: $result")
        }
        val image = t.reader.acquireLatestImage() ?: throw IllegalStateException("no image")
        val f0 = System.nanoTime()
        synchronized(Stats) { Stats.sync += f0 - s0 }
        // a single slow draw (the averages hide it): the GPU compiling a shader it has not seen
        // before shows up here, the first frame after an effect is added or a chain changes
        if (f0 - s0 > SLOW_DRAW_NS) Log.d("StickerLabPerf", "slow gpu frame %dx%d: draw %.1f ms (shader compile on first use?)".format(t.node.width, t.node.height, (f0 - s0) / 1e6))
        try {
            // the buffer is handed over before the GPU has finished drawing into it: reading it
            // back right away gives a blank or half drawn frame (white flashes in the preview)
            // (in tests, [inTests], there is no fence and the picture is done)
            if (images > 1) image.fence.use { if (it.isValid && !it.await(java.time.Duration.ofSeconds(2))) throw IllegalStateException("GPU frame timed out") }
            val c0 = System.nanoTime()
            synchronized(Stats) { Stats.fence += c0 - f0 }
            if (t.cpu && cpuRead) {
                val out = try { readPlanes(image) } catch (e: RuntimeException) {
                    Log.w(TAG, "mapping the frame failed, reading back on the GPU from now on", e)
                    cpuRead = false
                    null
                }
                if (out != null) {
                    val cp = System.nanoTime() - c0
                    synchronized(Stats) { Stats.copy += cp }
                    return out
                }
            }
            val hb = image.hardwareBuffer ?: throw IllegalStateException("no hardware buffer")
            try {
                val hw = Bitmap.wrapHardwareBuffer(hb, ColorSpace.get(ColorSpace.Named.SRGB)) ?: throw IllegalStateException("wrap failed")
                val out = hw.copy(Bitmap.Config.ARGB_8888, true)
                hw.recycle()
                val cp = System.nanoTime() - c0
                synchronized(Stats) { Stats.copy += cp }
                return out
            } finally {
                hb.close()
            }
        } finally {
            image.close()
        }
    }
}
