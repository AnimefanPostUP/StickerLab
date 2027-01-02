package com.subspace.stickerlab.ui.editor

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AppPrefs
import com.subspace.stickerlab.data.LabStore
import org.junit.Assert.assertTrue
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** The real editor in a test, used by touch and by the names on its parts. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w860dp-h892dp-port-mdpi", application = android.app.Application::class)
abstract class RealEditor {
    protected lateinit var root: View
    protected lateinit var prefs: AppPrefs
    internal lateinit var editor: EditorViewModel
    protected val sheet by lazy { android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888) }

    protected fun idle(n: Int = 25) = repeat(n) { Thread.sleep(10); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(32)) }

    protected fun nodes(): List<SemanticsNode> {
        val out = ArrayList<SemanticsNode>()
        fun go(v: View) {
            if (v is RootForTest) out += v.semanticsOwner.getAllSemanticsNodes(mergingEnabled = false)
            if (v is ViewGroup) for (i in 0 until v.childCount) go(v.getChildAt(i))
        }
        go(root); return out
    }
    protected fun text(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text } ?: n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString("").orEmpty()
    /** The part named [t], once it is laid out. */
    protected fun find(t: String, nth: Int = 0): SemanticsNode {
        root.draw(android.graphics.Canvas(sheet))
        repeat(80) {
            nodes().filter { text(it).startsWith(t) && !it.boundsInRoot.isEmpty }.getOrNull(nth)?.let { return it }
            // (here new parts are laid out when they are drawn)
            root.draw(android.graphics.Canvas(sheet)); idle(2)
        }
        error("no \"$t\" in " + nodes().filter { text(it).isNotEmpty() }.map { text(it) + " " + it.boundsInRoot })
    }
    protected fun click(t: String, nth: Int = 0) {
        var n: SemanticsNode? = find(t, nth)
        while (n != null && n.config.getOrNull(SemanticsActions.OnClick) == null) n = n.parent
        n!!.config[SemanticsActions.OnClick].action!!(); idle()
    }
    /** The tabs of a particle system: the upper row (the element's own ones, General, Emission…) and the lower one. */
    protected fun particleBar(): List<SemanticsNode> = listOf("General", "Forces").flatMap { name ->
        // (a row has no node of its own: its tabs are those beside this one)
        nodes().filter { text(it) == name }.mapNotNull { n -> generateSequence(n) { it.parent }.firstOrNull { it.config.getOrNull(SemanticsActions.OnClick) != null } }
            .map { t -> t.parent!!.children.filter { it.positionInRoot.y == t.positionInRoot.y && it.size.height == t.size.height } }.firstOrNull { it.size >= 7 }.orEmpty()
    }
    /** Opens the part [name] of the selected particles. */
    protected fun particlePart(name: String) {
        for (i in 0 until 80) { if (particleBar().isNotEmpty()) break; root.draw(android.graphics.Canvas(sheet)); idle(2) }
        particleBar().first { i -> generateSequence(listOf(i)) { l -> l.flatMap { it.children }.ifEmpty { null } }.flatten().any { text(it) == name } }.config[SemanticsActions.OnClick].action!!(); idle()
    }
    /** [f] in the open menu (a window of its own). */
    protected fun <T> inMenu(f: () -> T): T {
        val main = root
        val g = Class.forName("android.view.WindowManagerGlobal").getMethod("getInstance").invoke(null)!!
        @Suppress("UNCHECKED_CAST")
        val views = g.javaClass.getDeclaredField("mViews").apply { isAccessible = true }.get(g) as List<View>
        try { root = views.last(); return f() } finally { root = main }
    }
    /** [rest]: so long the finger lies still before it moves; [step]: ms from one of its 20 places to the next. */
    protected fun drag(x: Float, y: Float, dx: Float, dy: Float, rest: Long = 0, step: Long = 16) {
        val t = SystemClock.uptimeMillis()
        fun send(a: Int, k: Int) { val e = MotionEvent.obtain(t, t + k * step + if (k > 0) rest else 0, a, x + dx * k / 20, y + dy * k / 20, 0); root.dispatchTouchEvent(e); e.recycle(); idle(1) }
        send(MotionEvent.ACTION_DOWN, 0)
        // (no way = a tap, short of a long press)
        if (dx != 0f || dy != 0f) for (k in 1..20) send(MotionEvent.ACTION_MOVE, k)
        send(MotionEvent.ACTION_UP, 20); idle()
    }
    /** Sideways by [dx], then up or down by [dy], in one touch. */
    protected fun dragCorner(x: Float, y: Float, dx: Float, dy: Float) {
        val t = SystemClock.uptimeMillis()
        fun send(a: Int, k: Int) { val e = MotionEvent.obtain(t, t + k * 16L, a, x + dx * minOf(k, 10) / 10, y + dy * maxOf(k - 10, 0) / 10, 0); root.dispatchTouchEvent(e); e.recycle(); idle(1) }
        send(MotionEvent.ACTION_DOWN, 0); for (k in 1..20) send(MotionEvent.ACTION_MOVE, k); send(MotionEvent.ACTION_UP, 20); idle()
    }
    protected fun top(t: String) = find(t).boundsInRoot.top
    protected fun near(want: Float, got: Float, by: Float = 24f) = assertTrue("$got, wanted about $want", kotlin.math.abs(got - want) <= by)

    protected fun open(doc: AnimDoc = AnimDoc.NEW) {
        // (an open popup asks for frames without end)
        org.robolectric.shadows.ShadowChoreographer.setPaused(true)
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        prefs = AppPrefs.get(a)
        prefs.update { com.subspace.stickerlab.data.AppSettings() }
        val pic = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.RED) }
        val id = LabStore.create(a, pic, doc, "Test")
        // (tests at night: in the app's dark theme)
        val night = a.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
        a.setContent { if (night) com.subspace.stickerlab.ui.theme.StickerTheme { EditorScreen(id, {}) } else EditorScreen(id, {}) }
        idle(60); root = a.window.decorView
        editor = a.viewModelStore.let { v -> v.keys().firstNotNullOf { v[it] as? EditorViewModel } }
        find("Effects").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }
    }

    /** Unfolds the effect's settings (they stay unfolded from one test to the next). */
    protected fun settings() { find("Add an effect"); if (nodes().none { text(it).startsWith("Close the settings") }) click("Open the settings") }
}
