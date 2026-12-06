package org.robolectric.annotation

@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
annotation class Config(val sdk: IntArray = [])

@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
annotation class GraphicsMode(val value: Mode) {
    enum class Mode { LEGACY, NATIVE }
}
