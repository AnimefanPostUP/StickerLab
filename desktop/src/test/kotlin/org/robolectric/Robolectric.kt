package org.robolectric

import android.app.Application
import android.content.Context
import org.junit.runners.BlockJUnit4ClassRunner
import org.junit.runners.model.FrameworkMethod
import org.junit.runners.model.Statement
import java.io.File
import java.nio.file.Files

/*
 * Just enough of Robolectric for the Android unit tests (app/src/test) to run on the desktop build:
 * they run against the desktop android.graphics (Skia) instead of Robolectric's native graphics.
 */

/** Runs the tests as plain JUnit tests, each with an empty data folder of its own (as Robolectric). */
class RobolectricTestRunner(testClass: Class<*>) : BlockJUnit4ClassRunner(testClass) {
    override fun methodBlock(method: FrameworkMethod): Statement {
        val inner = super.methodBlock(method)
        return object : Statement() {
            override fun evaluate() {
                val dir = Files.createTempDirectory("stickerlab-test").toFile()
                Context.useHome(dir)
                try { inner.evaluate() } finally { Context.useHome(null); dir.deleteRecursively() }
            }
        }
    }
}

object RuntimeEnvironment {
    private val app by lazy { Application() }

    @JvmStatic fun getApplication(): Application = app
}
